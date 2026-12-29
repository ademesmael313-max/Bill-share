'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { recordData, accountRecordMatches } = require('./recordUtils');

test('matches an account stored only in legacy dataJson', () => {
  const record = {
    actorUid: '',
    dataJson: JSON.stringify({ actorUid: 'user-1', action: 'UPDATED' }),
  };
  assert.equal(accountRecordMatches(record, 'actorUid', 'user-1'), true);
  assert.equal(recordData(record).action, 'UPDATED');
});

test('does not match another account or a primitive JSON payload', () => {
  assert.equal(accountRecordMatches({ actorUid: 'user-2' }, 'actorUid', 'user-1'), false);
  assert.equal(accountRecordMatches({ dataJson: '"user-1"' }, 'actorUid', 'user-1'), false);
});

test('malformed JSON falls back to the indexed field', () => {
  const record = { actorUid: 'user-1', dataJson: '{not-json' };
  assert.equal(accountRecordMatches(record, 'actorUid', 'user-1'), true);
  assert.equal(recordData(record), record);
});

test('rejects conflicting indexed and legacy identities', () => {
  const record = {
    actorUid: 'user-2',
    dataJson: JSON.stringify({ actorUid: 'user-1' }),
  };
  assert.equal(accountRecordMatches(record, 'actorUid', 'user-1'), false);
  assert.equal(accountRecordMatches(record, 'actorUid', 'user-2'), false);
});
