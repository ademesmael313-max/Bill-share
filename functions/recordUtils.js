'use strict';

/** Return the business object stored in dataJson, or the original record. */
function recordData(record) {
  if (!record || typeof record !== 'object' || !record.dataJson) return record;
  try {
    const parsed = JSON.parse(record.dataJson);
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : record;
  } catch (_) {
    return record;
  }
}

/**
 * Match either identity representation, but fail closed when they disagree.
 * A conflicting row must be reviewed rather than anonymizing another account.
 */
function accountRecordMatches(record, field, uid) {
  if (!record || typeof record !== 'object') return false;
  const parsed = recordData(record);
  const jsonValue = parsed && typeof parsed === 'object' ? parsed[field] : undefined;
  const indexedValue = record[field];
  const hasIndexed = indexedValue !== undefined && indexedValue !== null && indexedValue !== '';
  const hasJson = jsonValue !== undefined && jsonValue !== null && jsonValue !== '';
  if (hasIndexed && hasJson && indexedValue !== jsonValue) return false;
  return indexedValue === uid || jsonValue === uid;
}

module.exports = { recordData, accountRecordMatches };
