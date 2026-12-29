# Phase 8 security, sync, and money-math audit

**Status:** audit and source repair pass with residual findings below. Implemented source changes are distinguished from validation; this file is not a build or emulator test report.

## Severity-ranked findings and residual work

### Critical

1. **Creator bootstrap could attach a membership to an unrelated member.** `FirestoreSyncManager.uploadSnapshot` previously fell back to the first snapshot member when no member had the current account id. That could misattribute the creator and activity authorship.
   - **Implemented:** ambiguous creator/member mappings now fail closed; an existing active membership must reference the signed-in member.
   - **Validation:** Android/Firestore compilation and emulator tests remain pending.

2. **Household bootstrap is not atomic.** The household document, membership, and business records are committed in separate operations. A failure after the first commit can leave a partial household.
   - **Required fix:** use a transaction/batch with all required reads before writes, or a privileged atomic bootstrap operation; add failure/retry tests.
   - **Status:** unresolved. Fail-closed identity mapping does not make the commits atomic.

3. **Account deletion can be partially applied and needs retry testing.** Independent Firestore writes can leave inconsistent authorization/privacy state if an intermediate step fails.
   - **Implemented:** `functions/index.js` uses idempotent 400-write chunks, deletes Auth last, includes legacy account-linked members, and scans bounded document-id pages for identity stored only in `dataJson`. Conflicting indexed/JSON identities fail closed, and malformed membership-to-household links cannot anonymize an unrelated member. The client pauses/cancels tracked transport work before account/leave calls, discards account-linked pending rows only after remote confirmation, and attempts sign-out/local cleanup in `finally` blocks. Queued payloads are cleared during deletion/purge. Purge tombstones are deleted on explicit rejoin rather than requeued with empty payloads.
   - **Status:** source changes are present, but failure/retry behavior, concurrent writes, cancellation, and full callable-function behavior are untested. If local cleanup fails, transport remains paused rather than resuming a partially cleaned queue. **Account deletion and purge/rejoin are not verified complete; this is not a claim of global atomicity.**

4. **Ordinary sign-out/account switching does not partition pending writes by account.** `AuthViewModel.signOut` only signs out of Firebase Auth; outbox rows have no persistent owner/session identity. A later account can therefore observe or upload a previous account's pending snapshot.
   - **Required fix:** persist an owner/session boundary and resume only for the same account, or use a tested pause/resume design that cannot overwrite another account's queued work. Add account-switch and process-restart tests.
   - **Status:** unresolved. The account-deletion cleanup does not solve the general sign-out case.

### High

5. **Financial references are not enforced by Firestore rules.** Expense, settlement, recurring-bill, chore, away-period, and completion writes authorize the household id while business references remain inside opaque `dataJson`. A malicious member can write references to another household or forge JSON identity/audit fields.
   - **Required fix:** add structured reference fields and rules checks, or move validated writes behind privileged backend operations. Cover payer, participants, payer/recipient, assignee, member, chore, and activity actor references.
   - **Status:** unresolved.

6. **Immutable activity/completion documents need emulator verification.** Rules now use affected-key allowlists so client updates can refresh only `serverUpdatedAt`; negative tests were added for changed audit references/content.
   - **Status:** source rules/tests are present; the Firestore emulator suite has not run.

7. **Collection list/read rules are not proven query-safe.** Several rules use `resource.data.householdId` in list/read expressions while clients issue household-filtered queries. Firestore rules are not filters.
   - **Required fix:** verify every list query against the emulator and replace unsafe expressions with query-compatible membership constraints.
   - **Status:** unverified; no emulator result is available.

8. **The sync merger could resurrect records missing from one side.** A missing acknowledged row is not a deletion token, and the app uses soft deletes while Firestore rules deny hard deletes.
   - **Implemented:** snapshot validation now rejects cross-household records, duplicate record ids, incomplete acknowledged snapshots, and mismatched queued/remote household ids before merge/apply/upload. Regression tests cover missing-record deletion/resurrection and the new boundary checks.
   - **Status:** explicit hard-delete/tombstone semantics remain a product decision; incomplete snapshot behavior is fail-closed rather than a full deletion protocol.

9. **Snapshot replacement can still overwrite local state if invoked with stale or incomplete data.** `HouseholdSnapshotMapper.applyWithinTransaction` deletes and reinserts business/history tables.
   - **Implemented:** snapshot validation, Room transactions, payload/status checks, and purge guards reduce in-flight overwrite/resurrection paths. Recurring occurrence creation now uses the same financial validation as manual expenses.
   - **Status:** stale-snapshot, multi-account, and concurrent-edit behavior still needs Android/Room and sync integration tests.

### Medium

10. **Checked money operations were not consistently used.** Original `Money.plus`, negation, absolute value, split totals, and balance arithmetic could overflow.
    - **Implemented:** checked operators, BigInteger intermediates, exact balance/debt calculations, strict stored-share validation, self-settlement rejection, and safe extreme-value display fallbacks are present.
    - **Validation:** 86 isolated JVM domain tests pass. Full-project Android call-site compilation and device tests remain pending.

11. **Stored expense shares could be silently reinterpreted.** Empty shares are now the only legacy equal-split case; malformed, duplicate, negative, mismatched, or overflowing shares are rejected.
    - **Status:** implemented in domain/repository source; runtime validation remains.

12. **Onboarding authentication wiring needs lifecycle review.** `OnboardingViewModel` obtains the creator uid from `AuthRepository`, and household/member/membership creation is local-transactional.
    - **Status:** source wiring is present; Hilt, auth-state timing, remote bootstrap, and Android compilation remain unverified.

13. **Accessibility/motion changes need device verification.** Touch targets, balance descriptions, avatar contrast/font scaling, stable lazy keys, reduced motion, adaptive navigation, and large-font chart reflow were added.
    - **Status:** source changes are present; TalkBack, 200% fonts, contrast, reduced motion, and Compose UI tests have not run.

## Additional confirmed source fixes

- Added persistent `PURGED` outbox state and guarded remote application, acknowledgement, failure updates, and local changes against in-flight purge/discard races. Remote apply now re-checks pending rows inside the Room transaction and returns whether it applied. Explicit invite redemption deletes purge tombstones for a deliberate rejoin.
- Added transport generations, tracked-job cancellation, and auth-uid checks around Firebase reads/writes and Room applies. Account/leave operations pause transport first; failed remote calls resume only a previously active session, and failed local cleanup remains paused.
- Added household-id queries for member/account and activity/actor cleanup, plus pending-payload decoding for legacy identity.
- Added duplicate-id and household-boundary validation to `SyncMerger`; queued and remote snapshots are validated before transport use.
- Corrected the Firestore transaction read API, adaptive typed navigation routes, a duplicate Compose annotation, and the Compose chore journey's missing dialog confirmation.
- Corrected baseline-profile launch to `com.hearth.app/com.hearth.MainActivity`, applied the consumer/producer plugin configuration, added ProfileInstaller, and documented the `:app:generateReleaseBaselineProfile` task.
- Added dependency-free legacy record parsing tests in `functions/recordUtils.test.js`.

## Validation boundary

- **Passed:** isolated JVM domain harness — **86 tests, 0 failures**. It compiles the domain/model/logic subset and all domain tests except `Phase6SyncTest.kt`; the serialization runtime is unavailable in this sandbox, so the codec test is excluded.
- **Passed:** `node --test functions/recordUtils.test.js` — **4 tests, 0 failures**.
- **Passed:** `node --check` for `functions/index.js`, `functions/recordUtils.js`, `functions/recordUtils.test.js`, and `firestore.rules.test.js` (syntax only).
- **Passed:** XML parsing for 13 manifest/resource files and `git diff --check`.
- **Not run:** full Gradle/Android compilation, Room migration tests, Compose UI tests, Firestore emulator/rules tests, Cloud Functions integration tests, signed release/R8 builds, baseline-profile generation, or Play Store submission.
- Earlier Gradle distribution download failed with an SSL handshake; the Firestore emulator jar also could not be downloaded. No Android emulator or release artifact was produced.
- **Phase 7 Play Billing/server purchase verification remains paused and was not resumed.**
