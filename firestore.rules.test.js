const fs = require('fs');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');

const projectId = 'hearth-rules-test';
const householdId = 'household-1';
const membershipId = `${householdId}_member-1`;
let testEnv;

beforeEach(async () => {
  testEnv = await initializeTestEnvironment({
    projectId,
    firestore: { rules: fs.readFileSync('firestore.rules', 'utf8') },
  });
  const admin = testEnv.withSecurityRulesDisabled();
  await admin.firestore().doc(`households/${householdId}`).set({
    householdId,
    dataJson: JSON.stringify({ id: householdId, name: 'Maple Street' }),
  });
  await admin.firestore().doc(`householdMembers/${membershipId}`).set({
    householdId,
    uid: 'member-1',
    memberId: 'member-record-1',
    active: true,
  });
});

afterEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.terminate();
});

function asMember() {
  return testEnv.authenticatedContext('member-1').firestore();
}

function asNonMember() {
  return testEnv.authenticatedContext('non-member').firestore();
}

test('signed-out users cannot read a household', async () => {
  await assertFails(testEnv.unauthenticatedContext().firestore()
    .doc(`households/${householdId}`).get());
});

test('a non-member is denied household and record access', async () => {
  await assertFails(asNonMember().doc(`households/${householdId}`).get());
  await assertFails(asNonMember().collection('expenses').doc('expense-1').get());
  await assertFails(asNonMember().collection('expenses')
    .where('householdId', '==', householdId).get());
});

test('an active member can read household data', async () => {
  await assertSucceeds(asMember().doc(`households/${householdId}`).get());
});

test('an active member can run the collection queries used by sync', async () => {
  const admin = testEnv.withSecurityRulesDisabled();
  await admin.firestore().collection('expenses').doc('expense-1').set({
    householdId,
    dataJson: JSON.stringify({ id: 'expense-1', title: 'Groceries' }),
  });
  await assertSucceeds(asMember().collection('expenses')
    .where('householdId', '==', householdId).get());
  await assertSucceeds(asMember().collection('householdMembers')
    .where('uid', '==', 'member-1').get());
});

test('a member can write a household record but a non-member cannot', async () => {
  const record = {
    householdId,
    dataJson: JSON.stringify({ id: 'expense-1', title: 'Groceries' }),
  };
  await assertSucceeds(asMember().collection('expenses').doc('expense-1').set(record));
  await assertFails(asNonMember().collection('expenses').doc('expense-2').set(record));
});

test('clients cannot assign member account ids', async () => {
  const placeholder = { householdId, dataJson: '{}', accountId: null };
  await assertSucceeds(asMember().collection('members').doc('placeholder-1').set(placeholder));
  await assertFails(asMember().collection('members').doc('placeholder-2').set({
    ...placeholder,
    accountId: 'member-1',
  }));
  const admin = testEnv.withSecurityRulesDisabled();
  await admin.firestore().doc('members/member-record-1').set(placeholder);
  await assertFails(asMember().doc('members/member-record-1').update({ accountId: 'member-1' }));
});

test('clients cannot forge activity actors or rewrite audit contents', async () => {
  const event = {
    householdId,
    actorUid: 'member-1',
    actorMemberId: 'member-record-1',
    action: 'UPDATED',
    entityType: 'EXPENSE',
    entityId: 'expense-1',
    summary: 'Member updated Groceries',
    createdAt: 1,
    dataJson: '{}',
  };
  await assertFails(asMember().collection('activity').doc('spoofed').set({
    ...event,
    actorUid: 'someone-else',
  }));
  await assertSucceeds(asMember().collection('activity').doc('offline-event').set({
    ...event,
    actorUid: 'offline',
    actorMemberId: '',
  }));
  const admin = testEnv.withSecurityRulesDisabled();
  await admin.firestore().doc('activity/existing-event').set(event);
  await assertFails(asMember().doc('activity/existing-event').update({ summary: 'Forged' }));
});

test('audit updates cannot change denormalized references', async () => {
  const admin = testEnv.withSecurityRulesDisabled();
  await admin.firestore().doc('choreCompletions/completion-1').set({
    householdId,
    choreId: 'chore-1',
    memberId: 'member-record-1',
    dataJson: '{}',
  });
  await admin.firestore().doc('activity/existing-event').set({
    householdId,
    actorUid: 'member-1',
    actorMemberId: 'member-record-1',
    action: 'UPDATED',
    entityType: 'EXPENSE',
    entityId: 'expense-1',
    summary: 'Member updated Groceries',
    createdAt: 1,
    dataJson: '{}',
  });

  await assertFails(asMember().doc('choreCompletions/completion-1').update({
    choreId: 'another-household-chore',
  }));
  await assertFails(asMember().doc('activity/existing-event').update({
    actorMemberId: 'another-member',
  }));
  await assertSucceeds(asMember().doc('activity/existing-event').update({
    serverUpdatedAt: 123,
  }));
});

test('clients cannot write memberships or raw invites', async () => {
  await assertFails(asMember().doc(`householdMembers/${membershipId}`).update({ active: false }));
  await assertFails(asMember().collection('invites').doc('invite-1').set({ codeHash: 'raw' }));
});

test('only the household creator can bootstrap the first membership', async () => {
  const admin = testEnv.withSecurityRulesDisabled();
  const creator = testEnv.authenticatedContext('creator').firestore();
  const other = testEnv.authenticatedContext('other').firestore();
  const newHousehold = 'household-2';
  await assertSucceeds(creator.doc(`households/${newHousehold}`).get());
  await assertSucceeds(creator.doc(`householdMembers/${newHousehold}_creator`).get());
  await assertSucceeds(creator.doc(`households/${newHousehold}`).set({
    householdId: newHousehold,
    createdByUid: 'creator',
    dataJson: '{}',
  }));
  await assertSucceeds(creator.doc(`households/${newHousehold}`).get());
  await assertFails(other.doc(`households/${newHousehold}`).get());
  await admin.firestore().collection('expenses').doc('expense-bootstrap-retry').set({
    householdId: newHousehold,
    dataJson: '{}',
  });
  await assertSucceeds(creator.collection('expenses')
    .where('householdId', '==', newHousehold).get());
  await assertFails(other.doc(`householdMembers/${newHousehold}_other`).set({
    householdId: newHousehold,
    uid: 'other',
    active: true,
  }));
  await assertSucceeds(creator.doc(`householdMembers/${newHousehold}_creator`).set({
    householdId: newHousehold,
    uid: 'creator',
    memberId: 'creator-member',
    active: true,
  }));
  await assertSucceeds(creator.collection('expenses').doc('expense-bootstrap').set({
    householdId: newHousehold,
    dataJson: '{}',
  }));
});

test('an inactive membership does not reopen bootstrap access', async () => {
  const admin = testEnv.withSecurityRulesDisabled();
  const household = 'household-inactive';
  await admin.firestore().doc(`households/${household}`).set({
    householdId: household,
    createdByUid: 'creator',
    dataJson: '{}',
  });
  await admin.firestore().doc(`householdMembers/${household}_creator`).set({
    householdId: household,
    uid: 'creator',
    active: false,
  });
  const creator = testEnv.authenticatedContext('creator').firestore();
  await assertFails(creator.doc(`households/${household}`).get());
  await assertFails(creator.collection('expenses')
    .where('householdId', '==', household).get());
});
