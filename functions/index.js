const crypto = require('crypto');
const functions = require('firebase-functions');
const admin = require('firebase-admin');

admin.initializeApp();
const db = admin.firestore();
const { FieldValue, Timestamp } = admin.firestore;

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
      const member = document.data();
      return !member.accountId && !member.deletedAt && !member.archivedAt
        && !claimedMemberIds.has(document.id);
    });
    const memberRef = placeholder ? placeholder.ref : db.collection('members').doc();
    const now = Date.now();
    const oldMember = placeholder?.data() ?? {};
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
      const parsed = old.dataJson ? JSON.parse(old.dataJson) : old;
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
  const memberships = await db.collection('householdMembers').where('uid', '==', uid).get();

  for (const membership of memberships.docs) {
    const data = membership.data();
    const householdId = data.householdId;
    const memberId = data.memberId;
    const memberRef = memberId ? db.collection('members').doc(memberId) : null;
    const member = memberRef ? await memberRef.get() : null;
    const activity = await db.collection('activity').where('householdId', '==', householdId).get();
    const batch = db.batch();
    if (memberRef && member?.exists && member.data().householdId === householdId) {
      const old = member.data();
      const parsed = old.dataJson ? JSON.parse(old.dataJson) : old;
      const updated = {
        ...parsed,
        name: 'Former member',
        colorHex: null,
        accountId: 'deleted-user',
        archivedAt: parsed.archivedAt ?? Date.now(),
        updatedAt: Date.now(),
      };
      batch.set(memberRef, {
        name: 'Former member',
        colorHex: null,
        accountId: 'deleted-user',
        archivedAt: updated.archivedAt,
        updatedAt: updated.updatedAt,
        dataJson: JSON.stringify(jsonMember({ ...updated, id: memberId, householdId })),
        serverUpdatedAt: FieldValue.serverTimestamp(),
      }, { merge: true });
    }
    activity.docs.forEach((document) => {
      const old = document.data();
      const parsed = old.dataJson ? JSON.parse(old.dataJson) : old;
      if (old.actorUid !== uid && parsed.actorUid !== uid) return;
      const summary = `Former member ${String(old.action || 'updated').toLowerCase()} ${String(old.entityType || 'record').toLowerCase()}`;
      batch.set(document.ref, {
        actorUid: 'deleted-user',
        actorMemberId: memberId,
        summary,
        dataJson: JSON.stringify({ ...parsed, actorUid: 'deleted-user', actorMemberId: memberId, summary }),
        serverUpdatedAt: FieldValue.serverTimestamp(),
      }, { merge: true });
    });
    batch.delete(membership.ref);
    await batch.commit();
  }

  const ownedHouseholds = await db.collection('households').where('createdByUid', '==', uid).get();
  const createdInvites = await db.collection('invites').where('createdByUid', '==', uid).get();
  const redeemedInvites = await db.collection('invites').where('redeemedByUid', '==', uid).get();
  const cleanup = db.batch();
  const invitesToDelete = new Map();
  [...createdInvites.docs, ...redeemedInvites.docs].forEach((document) => {
    invitesToDelete.set(document.ref.path, document);
  });
  ownedHouseholds.docs.forEach((document) => cleanup.update(document.ref, {
    createdByUid: 'deleted-user',
    serverUpdatedAt: FieldValue.serverTimestamp(),
  }));
  invitesToDelete.forEach((document) => cleanup.delete(document.ref));
  cleanup.delete(db.collection('users').doc(uid));
  await cleanup.commit();
  await admin.auth().deleteUser(uid);
  return { success: true, membershipsRemoved: memberships.size, householdsDeleted: 0 };
});
