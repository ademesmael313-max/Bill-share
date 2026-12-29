# Phase 6 — Firebase sign-in and sync

## Console setup

1. Create a Firebase project named **Hearth** and choose a unique project ID.
2. Register an Android app with package name `com.hearth.app`. The current debug variant adds `.debug`; either register `com.hearth.app.debug` too and combine its client in the same `google-services.json`, or remove that suffix for a single-package setup.
3. Enable **Authentication → Sign-in method → Google** and **Email/Password**. Add the debug/release SHA-1 and SHA-256 certificates when prompted for Google sign-in.
4. Create **Cloud Firestore** in Native mode and choose a region close to the household members.
5. Set up Cloud Functions and the Firebase CLI emulators. Deploying Functions requires Firebase billing.
6. Put the downloaded `google-services.json` at `app/google-services.json`. It is intentionally ignored by Git. Rebuild after adding it; the Gradle build then enables the Google Services plugin and reads the web OAuth client ID for Google sign-in.

No Firebase credentials are included in this repository. The app remains usable offline when the file is absent; the sync screen explains that configuration is missing. Set the `INVITE_LINK` Functions environment variable to your owned invite-link base URL; the default is `https://hearth.app/invite`. If you change the host, also update the invite intent-filter host in `AndroidManifest.xml`.

## Data and local state

Firestore collections are `households`, `householdMembers`, `members`, `expenses`, `recurringBills`, `settlements`, `chores`, `awayPeriods`, `choreCompletions`, `activity`, `invites`, and optionally `users` for profiles. Business records contain a `dataJson` domain payload plus indexed `householdId` and `serverUpdatedAt` metadata. Memberships use the deterministic id `householdId_uid` so security rules can check active membership directly.

For a household created offline, the first upload commits the household document, then creates the creator's membership, and only then uploads member/financial records. This ordering is required by the security rules.

Room is still the UI source of truth. Room v6 adds `sync_mutations` (one coalesced pending snapshot per household), `sync_metadata` (last server timestamp per record), `sync_state` (last acknowledged snapshot), `activity_events`, and `household_memberships`. Successful repository writes enqueue snapshots; remote application writes directly to Room and does not create another outbox entry.

## Security and privileged operations

`firestore.rules` requires an active household membership for household data. Clients cannot write memberships or raw invites. Cloud Functions in `functions/index.js` create and redeem expiring invite codes, claim a placeholder member, deactivate membership on leave, and delete/anonymize only the requesting user's account data. Leaving or deleting an account never deletes the household or other users' financial history. Account deletion signs out the requesting session, discards its queued uploads, and anonymizes only that user's local member/activity identity; it does not purge shared household tables. Household-wide deletion requires a separate explicit administrator flow and confirmation.

## Emulator rule tests

Install the root npm dependencies and Firebase CLI, then run:

```sh
npm install
npx firebase emulators:exec --project hearth-rules-test --only firestore,auth "npm run test:rules:inner"
```

For the simpler package script, use `npm run test:rules`; it uses the isolated `hearth-rules-test` emulator project. Copy `.firebaserc.example` to `.firebaserc` and set your real project ID only when deploying. The tests cover signed-out denial, non-member denial, member access, record writes, and privileged-only membership/invite writes. Android/Room annotation processing and a real two-device Firebase test still need to be run in a configured Android development environment.
