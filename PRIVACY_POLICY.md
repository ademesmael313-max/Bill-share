# Hearth privacy policy — draft

**Draft date:** 2026-12-29

**Status:** draft for review before publication; replace the contact placeholder before shipping.

Hearth is an offline-first household expense, balance, settlement, and chore application. This draft describes the data behavior implemented by the current source; it is not a statement that a Play listing has been approved.

## Information you provide

- **Account information:** Firebase user ID and, when supplied by the selected sign-in method, email address and display name.
- **Household information:** household names, member names and optional avatar colors, member account links, and membership/leave state.
- **Household records:** expense titles, amounts, currencies, payers, participants, notes, recurrence data, manually recorded settlements and reversals, chores, completions, away periods, and activity summaries.
- **Preferences and local identifiers:** theme/reminder/onboarding settings, active household id, Room database records, sync state, and locally generated record ids.

Hearth does not request contacts, photos, precise location, microphone, camera, or telephone data in the current manifest. It does not initiate a bank or card payment; settlement entries are manual records only.

## How information is used and shared

Information is used to provide household tracking, synchronization, invitations, reminders, and account recovery. With Firebase configured, account and household data is processed by **Firebase Authentication, Cloud Firestore, and Cloud Functions** as service providers. Invite codes are stored as hashes by the Functions backend; raw invite codes are not intended to be client-readable Firestore documents.

The current source contains no advertising SDK or analytics event implementation. Google Play services and Android system components may process device and diagnostic information under their own policies; the app does not add precise-location or advertising identifiers.

## Local storage and backup

Room and DataStore keep household data and preferences on the device. The current backup rules include `hearth.db` and the DataStore directory in Android backup/data-extraction configuration. Household data is therefore covered by the device/backup provider's security and retention behavior. Room data is not separately encrypted by this app; use device encryption and keep the device locked.

## Retention and deletion

Shared household history is retained so other members' balances and audit records remain understandable. Leaving a household deactivates membership and anonymizes the departing member identity where applicable. The account-deletion callable attempts to anonymize the requesting user's member/activity identity, remove memberships and related invite metadata, and delete the Firebase Auth user. Local cleanup also removes account-linked pending queues and anonymizes local identity data.

Some shared records and backups may persist until their normal provider retention/deletion process completes. For questions or deletion requests, contact the app operator at **[replace with a monitored contact email]**.

## Children and changes

Hearth is intended for household organization and is not directed to children under 13. The operator should confirm the appropriate age audience before publication. This draft may be updated as features or service providers change; the effective date will be revised.
