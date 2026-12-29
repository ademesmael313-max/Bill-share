# Hearth release checklist

## Current artifacts

- The launcher uses the existing adaptive vector icon resources and the Android 12+ framework splash resources in `app/src/main/res/values-v31/themes.xml`.
- `app/proguard-rules.pro` contains Room, Hilt/model, serialization, and annotation keep rules. Release shrinking is currently disabled in `app/build.gradle.kts`; enable and validate it only with a full Android build.
- Privacy and Data Safety drafts are in `PRIVACY_POLICY.md` and `PLAY_DATA_SAFETY.md`.

## Build and sign

Use JDK 17 and the Android SDK/Gradle dependencies in a configured development environment. From the repository root:

```sh
./gradlew :app:generateReleaseBaselineProfile
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

Profile generation requires a compatible connected device/emulator (or a configured Gradle-managed device); it has not been run in this checkout. Release shrinking is currently disabled, so enable and validate R8 before relying on minified-release profile rewriting or shipping startup-profile optimizations.

A Play App Bundle must be signed with the release keystore. Supply the keystore through your release CI secret configuration; do not commit a keystore, keystore password, key alias password, or `google-services.json` to Git. The repository does not contain release signing credentials, so no signed bundle is claimed here.

Before upload:

1. Run unit, Room migration, Compose UI, and Firestore emulator tests.
2. Review the R8 mapping/keep rules and test a minified release build.
3. Verify the launcher icon, splash, adaptive layouts, TalkBack, 200% fonts, and reduced motion on physical devices.
4. Complete the privacy policy and Play Data Safety forms from the final binary.
5. Confirm the Play Billing/server purchase-verification work remains paused unless separately authorized.
