const crypto = require('crypto');
const functions = require('firebase-functions');
const admin = require('firebase-admin');

admin.initializeApp();
const db = admin.firestore();
const { FieldValue, Timestamp } = admin.firestore;
const { recordData, accountRecordMatches } = require('./recordUtils');

const INVITE_TTL_MS = 7 * 24 * 60 * 60 * 1000;
const INVITE_LINK = process.env.INVITE_LINK || 'https://hearth.app/invite';

function requireAuth(context) {
  if (!context.auth) {
    throw new functions.https.HttpsError('unauthenticated', 'Sign in required');
  }
  return context.auth;
}

function requiredString(value, name) {
  if (typeof value !== 'string' || !value.trim()) {
    throw new functions.https.HttpsError('invalid-argument', `${name} is required`);
  }
  return value.trim();
}

function membershipRef(uid, householdId) {
  return db.collection('householdMembers').doc(`${householdId}_${uid}`);
}

async function requireMembership(uid, householdId) {
  const snapshot = await membershipRef(uid, householdId).get();
  if (!snapshot.exists || snapshot.data().active !== true) {
    throw new functions.https.HttpsError('permission-denied', 'Active household membership required');
  }
  return snapshot;
}

function hashCode(code) {
  return crypto.createHash('sha256').update(code.trim().uppercase()).digest('hex');
}

function jsonMember(member) {
  return {
    id: member.id,
    householdId: member.householdId,
    name: member.name,
    colorHex: member.colorHex ?? null,
    createdAt: member.createdAt,
    updatedAt: member.updatedAt,
    deletedAt: member.deletedAt ?? null,
    accountId: member.accountId ?? null,
    archivedAt: member.archivedAt ?? null,
  };
}

function householdName(householdSnapshot) {
  const data = householdSnapshot.data() || {};
  if (data.name) return data.name;
  if (data.dataJson) {
    try {
      return JSON.parse(data.dataJson).name || null;
    } catch (_) {
      return null;
    }
  }
  return null;
}

/**
 * Legacy rows did not always denormalize account identity onto the document.
 * Firestore cannot query inside dataJson, so use bounded document-id pages and
 * check both representations. Only matching rows are retained in memory.
 */
async function findAccountRecords(collection, field, uid) {
  const matches = new Map();
  let cursor = null;
  while (true) {
    let query = db.collection(collection).orderBy('__name__').limit(400);
    if (cursor) query = query.startAfter(cursor);
    const page = await query.get();
    page.docs.forEach((document) => {
      const data = document.data();
      if (accountRecordMatches(data, field, uid)) {
        matches.set(document.ref.path, document);
      }
    });
    if (page.size < 400) return [...matches.values()];
    cursor = page.docs[page.docs.length - 1];
  }
}

/** Commit idempotent writes in bounded batches; a retry can safely resume. */
async function commitOperations(operations) {
  const chunkSize = 400;
  for (let index = 0; index < operations.length; index += chunkSize) {
    const batch = db.batch();
    operations.slice(index, index + chunkSize).forEach((operation) => operation(batch));
    await batch.commit();
  }
}

function activityData(event) {
  return {
    householdId: event.householdId,
    actorUid: event.actorUid,
    actorMemberId: event.actorMemberId,
    action: event.action,
    entityType: event.entityType,
    entityId: event.entityId,
    summary: event.summary,
    createdAt: event.createdAt,
    dataJson: JSON.stringify({ ...event, serverTimestamp: null }),
    serverTimestamp: FieldValue.serverTimestamp(),
  };
}

function newActivity({ householdId, uid, memberId, action, entityType, entityId, summary }) {
  return {
    id: db.collection('activity').doc().id,
    householdId,
    actorUid: uid,
    actorMemberId: memberId,
    action,
    entityType,
    entityId,
    summary,
    createdAt: Date.now(),
  };
}

exports.createInvite = functions.https.onCall(async (data, context) => {
  const auth = requireAuth(context);
  const householdId = requiredString(data?.householdId, 'householdId');
  await requireMembership(auth.uid, householdId);

  // Hex avoids ambiguous characters and is safe to type or copy into a link.
  const code = crypto.randomBytes(24).toString('hex').toUpperCase();
  const expiresAt = Date.now() + INVITE_TTL_MS;
  const inviteRef = db.collection('invites').doc();
  await inviteRef.set({
    householdId,
    codeHash: hashCode(code),
    expiresAt: Timestamp.fromMillis(expiresAt),
    status: 'OPEN',
    createdByUid: auth.uid,
    createdAt: FieldValue.serverTimestamp(),
  });
  return {
    householdId,
    code,
    link: `${INVITE_LINK}?code=${encodeURIComponent(code)}`,
    expiresAt,
  };
});

exports.redeemInvite = functions.https.onCall(async (data, context) => {
  const auth = requireAuth(context);
  const code = requiredString(data?.code, 'code').toUpperCase();
  const inviteQuery = db.collection('invites').where('codeHash', '==', hashCode(code)).limit(1);
  const inviteSnapshot = await inviteQuery.get();
  if (inviteSnapshot.empty) {
    throw new functions.https.HttpsError('not-found', 'Invite not found');
  }
  const inviteRef = inviteSnapshot.docs[0].ref;

  let redemption;
  await db.runTransaction(async (transaction) => {
    // All reads happen before writes, as required by Firestore transactions.
    const invite = await transaction.get(inviteRef);
    const inviteData = invite.data();
    if (!invite.exists || inviteData?.status !== 'OPEN') {
      throw new functions.https.HttpsError('failed-precondition', 'Invite is no longer active');
    }
    const expiresAt = inviteData.expiresAt?.toMillis?.() ?? 0;
    if (expiresAt <= Date.now()) {
      throw new functions.https.HttpsError('deadline-exceeded', 'Invite has expired');
    }
    const householdId = inviteData.householdId;
    const householdRef = db.collection('households').doc(householdId);
    const memberQuery = db.collection('members').where('householdId', '==', householdId);
    const memberSnapshot = await transaction.get(memberQuery);
    const householdMembersSnapshot = await transaction.get(
      db.collection('householdMembers').where('householdId', '==', householdId),
    );
    const claimedMemberIds = new Set(
      householdMembersSnapshot.docs.map((document) => document.data().memberId).filter(Boolean),
    );
    const memberRefForMembership = membershipRef(auth.uid, householdId);
    const existingMembership = await transaction.get(memberRefForMembership);
    const household = await transaction.get(householdRef);
    if (!household.exists) {
      throw new functions.https.HttpsError('not-found', 'Household not found');
    }
    if (existingMembership.exists && existingMembership.data().active === true) {
      throw new functions.https.HttpsError('already-exists', 'You are already a household member');
    }

    const placeholder = memberSnapshot.docs.find((document) => {
      const data = document.data();
      const member = recordData(data);
      const accountId = data.accountId ?? member.accountId;
      const deletedAt = data.deletedAt ?? member.deletedAt;
      const archivedAt = data.archivedAt ?? member.archivedAt;
      return !accountId && !deletedAt && !archivedAt
        && !claimedMemberIds.has(document.id);
    });
    const memberRef = placeholder ? placeholder.ref : db.collection('members').doc();
    const now = Date.now();
    const placeholderData = placeholder?.data() ?? {};
    const oldMember = { ...placeholderData, ...recordData(placeholderData) };
    const displayName = auth.token.name
      || auth.token.email?.split('@')[0]
      || 'Household member';
    const member = {
      id: memberRef.id,
      householdId,
      name: placeholder ? oldMember.name : displayName,
      colorHex: placeholder ? oldMember.colorHex ?? null : null,
      createdAt: placeholder ? oldMember.createdAt : now,
      updatedAt: now,
      deletedAt: null,
      accountId: auth.uid,
      archivedAt: null,
    };
    const memberRecord = {
      ...member,
      dataJson: JSON.stringify(jsonMember(member)),
      serverUpdatedAt: FieldValue.serverTimestamp(),
    };
    transaction.set(memberRef, memberRecord, { merge: true });
    transaction.set(memberRefForMembership, {
      householdId,
      uid: auth.uid,
      memberId: memberRef.id,
      role: 'MEMBER',
      active: true,
      joinedAt: Timestamp.fromMillis(now),
      leftAt: null,
      serverUpdatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
    transaction.update(inviteRef, {
      status: 'REDEEMED',
      redeemedByUid: auth.uid,
      redeemedMemberId: memberRef.id,
      redeemedAt: FieldValue.serverTimestamp(),
    });
    const event = newActivity({
      householdId,
      uid: auth.uid,
      memberId: memberRef.id,
      action: 'JOINED',
      entityType: 'HOUSEHOLD',
      entityId: householdId,
      summary: `${displayName} joined the household`,
    });
    transaction.set(db.collection('activity').doc(event.id), activityData(event));
    redemption = {
      householdId,
      memberId: memberRef.id,
      householdName: householdName(household),
    };
  });
  return redemption;
});

exports.leaveHousehold = functions.https.onCall(async (data, context) => {
  const auth = requireAuth(context);
  const householdId = requiredString(data?.householdId, 'householdId');
  const membershipRefForUser = membershipRef(auth.uid, householdId);
  await db.runTransaction(async (transaction) => {
    const membership = await transaction.get(membershipRefForUser);
    if (!membership.exists || membership.data().active !== true) {
      throw new functions.https.HttpsError('permission-denied', 'Active membership required');
    }
    const memberId = membership.data().memberId;
    const memberRef = memberId ? db.collection('members').doc(memberId) : null;
    const member = memberRef ? await transaction.get(memberRef) : null;
    const now = Date.now();
    transaction.update(membershipRefForUser, {
      active: false,
      leftAt: FieldValue.serverTimestamp(),
      serverUpdatedAt: FieldValue.serverTimestamp(),
    });
    if (memberRef && member?.exists && member.data().householdId === householdId) {
      const old = member.data();
      const parsed = recordData(old);
      const departedId = 'departed-' + crypto.createHash('sha256').update(auth.uid).digest('hex').slice(0, 16);
      const updated = {
        ...parsed,
        accountId: departedId,
        archivedAt: parsed.archivedAt ?? now,
        updatedAt: now,
      };
      transaction.set(memberRef, {
        accountId: departedId,
        archivedAt: updated.archivedAt,
        updatedAt: now,
        dataJson: JSON.stringify(jsonMember({ ...updated, id: memberId, householdId })),
        serverUpdatedAt: FieldValue.serverTimestamp(),
      }, { merge: true });
    }
    const event = newActivity({
      householdId,
      uid: auth.uid,
      memberId,
      action: 'LEFT',
      entityType: 'HOUSEHOLD',
      entityId: householdId,
      summary: 'A member left the household',
    });
    transaction.set(db.collection('activity').doc(event.id), activityData(event));
  });
  return { success: true };
});

exports.deleteAccount = functions.https.onCall(async (_data, context) => {
  const auth = requireAuth(context);
  const uid = auth.uid;
  const [memberships, linkedMembers, activity, ownedHouseholds, createdInvites, redeemedInvites] =
    await Promise.all([
      db.collection('householdMembers').where('uid', '==', uid).get(),
      findAccountRecords('members', 'accountId', uid),
      findAccountRecords('activity', 'actorUid', uid),
      db.collection('households').where('createdByUid', '==', uid).get(),
      db.collection('invites').where('createdByUid', '==', uid).get(),
      db.collection('invites').where('redeemedByUid', '==', uid).get(),
    ]);

  // Include legacy account-linked members even when their membership row is
  // missing. Member updates are queued before membership deletion so a retry
  // can always rediscover any row that has not yet been anonymized.
  const memberRefs = new Map();
  const membershipHouseholds = new Map();
  memberships.docs.forEach((membership) => {
    const data = membership.data();
    const memberId = data.memberId;
    if (memberId) {
      memberRefs.set(memberId, db.collection('members').doc(memberId));
      membershipHouseholds.set(memberId, data.householdId || '');
    }
  });
  linkedMembers.forEach((document) => {
    memberRefs.set(document.id, document.ref);
    membershipHouseholds.delete(document.id);
  });
  const operations = [];
  for (const [memberId, memberRef] of memberRefs) {
    const member = await memberRef.get();
    if (!member.exists) continue;
    const old = member.data();
    const parsed = recordData(old);
    const expectedHouseholdId = membershipHouseholds.get(memberId);
    const memberHouseholdId = old.householdId || parsed.householdId;
    // A malformed membership must never anonymize a member from another
    // household. Directly linked legacy members have no membership constraint.
    if (expectedHouseholdId !== undefined && memberHouseholdId !== expectedHouseholdId) continue;
    const now = Date.now();
    const updated = {
      ...parsed,
      id: memberId,
      householdId: old.householdId || parsed.householdId,
      name: 'Former member',
      colorHex: null,
      accountId: 'deleted-user',
      archivedAt: parsed.archivedAt ?? now,
      updatedAt: now,
    };
    operations.push((batch) => batch.set(memberRef, {
      name: 'Former member',
      colorHex: null,
      accountId: 'deleted-user',
      archivedAt: updated.archivedAt,
      updatedAt: updated.updatedAt,
      dataJson: JSON.stringify(jsonMember(updated)),
      serverUpdatedAt: FieldValue.serverTimestamp(),
    }, { merge: true }));
  }

  activity.forEach((document) => {
    const old = document.data();
    const parsed = recordData(old);
    if (!accountRecordMatches(old, 'actorUid', uid)) return;
    const action = old.action ?? parsed.action;
    const entityType = old.entityType ?? parsed.entityType;
    const summary = `Former member ${String(action || 'updated').toLowerCase()} ${String(entityType || 'record').toLowerCase()}`;
    operations.push((batch) => batch.set(document.ref, {
      actorUid: 'deleted-user',
      actorMemberId: '',
      summary,
      dataJson: JSON.stringify({
        ...parsed,
        action,
        entityType,
        actorUid: 'deleted-user',
        actorMemberId: '',
        summary,
      }),
      serverUpdatedAt: FieldValue.serverTimestamp(),
    }, { merge: true }));
  });

  memberships.docs.forEach((document) => {
    operations.push((batch) => batch.delete(document.ref));
  });
  ownedHouseholds.docs.forEach((document) => {
    operations.push((batch) => batch.update(document.ref, {
      createdByUid: 'deleted-user',
      serverUpdatedAt: FieldValue.serverTimestamp(),
    }));
  });
  const invitesToDelete = new Map();
  [...createdInvites.docs, ...redeemedInvites.docs].forEach((document) => {
    invitesToDelete.set(document.ref.path, document);
  });
  invitesToDelete.forEach((document) => {
    operations.push((batch) => batch.delete(document.ref));
  });
  operations.push((batch) => batch.delete(db.collection('users').doc(uid)));

  await commitOperations(operations);
  // Auth deletion is last: a failed Firestore step remains retryable with the
  // same signed-in user instead of leaving a partially cleaned active account.
  await admin.auth().deleteUser(uid);
  return { success: true, membershipsRemoved: memberships.size, householdsDeleted: 0 };
});
