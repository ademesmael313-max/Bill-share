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

test('a member can write a household record but a non-member cannot', async () => {
  const record = {
    householdId,
    dataJson: JSON.stringify({ id: 'expense-1', title: 'Groceries' }),
  };
  await assertSucceeds(asMember().collection('expenses').doc('expense-1').set(record));
  await assertFails(asNonMember().collection('expenses').doc('expense-2').set(record));
});

test('clients cannot write memberships or raw invites', async () => {
  await assertFails(asMember().doc(`householdMembers/${membershipId}`).update({ active: false }));
  await assertFails(asMember().collection('invites').doc('invite-1').set({ codeHash: 'raw' }));
});

test('only the household creator can bootstrap the first membership', async () => {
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
