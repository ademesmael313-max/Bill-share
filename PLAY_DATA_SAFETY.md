# Play Data Safety checklist — draft

This is a source-code checklist, not a completed Play Console declaration. The release owner must verify each answer against the final build, Firebase project, backup provider, and Play Console before submission.

| Play Data Safety area | Current source behavior | Release verification |
|---|---|---|
| Account ID | Firebase Auth UID is stored in member/membership/sync records. | Confirm the Play category and whether account ID is declared as an app-activity data type. |
| Email and name | Email/display name may be supplied by Firebase sign-in; member names are user-entered. | Confirm what the final sign-in flow actually requests and stores. |
| User-generated household/financial records | Expenses, manual settlement amounts, chores, notes, activity, and away periods are stored locally and synced to Firestore. | Confirm the appropriate Play data-type classification; do not describe these as bank/card transactions. |
| Device or other IDs | Local record ids and Firebase UIDs are generated/stored; no advertising ID is requested in source. | Confirm Play's device-identifier declaration. |
| Precise location | No location permission or location API is present. | Confirm “No” for precise location after final manifest review. |
| Contacts, photos, microphone, camera, phone | No corresponding permission or API use is present. | Confirm “No” after final manifest review. |
| Third-party sharing | Firebase Auth, Firestore, and Functions process account/household data when configured. No ad or analytics SDK is present in source. | Verify the final Firebase project and any added SDKs; declare data sharing accurately. |
| Data security | Firebase transport uses HTTPS; Firestore rules restrict household access. Room is not separately encrypted at rest. | Verify rules deployment and device encryption; do not claim end-to-end encryption. |
| Data deletion | Account deletion and leave flows are implemented; shared history may remain for other members and provider backups. | Test deletion on the final backend and describe retention accurately. |
| Data retention | No explicit retention timer is implemented; records remain until deletion/leave or provider retention completes. | Set the Play retention answer from the actual backend policy. |
| Backup | Android backup rules include the Room database and DataStore directory. | Confirm backup behavior with the device/backup provider and update the privacy policy if changed. |
| App access / account creation | Email/Google sign-in and guest/offline household use are supported. | Confirm the Play app-access and account-creation answers. |
| Data collected automatically | Sync/status metadata and local record identifiers are stored; no analytics implementation is present. | Confirm whether Play requires any additional diagnostic declaration. |

## Required before submission

- [ ] Replace privacy-policy placeholders and publish an accessible policy URL.
- [ ] Complete the Play Console Data Safety form from the final binary, not from this draft alone.
- [ ] Test account deletion, leave, invitation redemption, and backup behavior on the configured backend.
- [ ] Confirm no Play Billing purchase-verification work is included; that Phase 7 work remains paused.
- [ ] Recheck manifest permissions, Firebase SDKs, and third-party data sharing after any release change.
