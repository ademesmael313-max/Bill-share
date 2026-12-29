# Hearth — Shared Household Bills and Chore Splitter

Hearth helps roommates and families track who paid for utilities, groceries or
rent, and whose turn it is for chores. It shows fair-split balances, a
settle-up log, and recurring chores with automatic rotation.

**Business model (freemium):** Free includes one household with all core
features. Premium (Phase 7) adds additional households and exportable
PDF/CSV reports.

## Phase 6 — Sign-in and multi-device sync

Phase 6 adds optional Google and email/password authentication, offline-first Room sync, expiring household invites with placeholder-member claiming, server-timestamp conflict handling, activity history, leave-household, and user-only account deletion. Firestore security rules and emulator tests are included. See [PHASE6_FIREBASE.md](PHASE6_FIREBASE.md) for console setup, data structure, bootstrap ordering, and test commands. The app remains usable offline without `google-services.json`.

## Phase 2 — Household onboarding and member management

Phase 2 adds a skippable three-page intro for bills, chores and settle-up,
with parallax hero motion. The setup step collects the household name,
roommates/family type, currency and your name, then creates the household and
first placeholder member in one Room transaction. Members have stable avatar
colors and can later be linked to accounts without changing their local identity.

The household screen supports name-only member creation, editing, archiving,
restoration and soft removal. Members with a nonzero balance are protected
from archiving/removal until their balance is settled. New members enter the
avatar stack with a spring, and the successful setup action morphs into a
checkmark. Room schema v2 includes a v1→v2 migration; household and member
records remain in Room across app restarts.

**Phase 2 acceptance check:** create a household with several members, close
and reopen the app, and confirm that the household, member names, colors,
account links and archive state are still present. The included instrumented
`HouseholdRepositoryPersistenceTest` exercises this database reopen scenario.

## Phase 1 — Foundation and design system

Phase 1 delivers a runnable app shell with the full architecture, data layer,
design system, bottom navigation and a debug component gallery. Expense
creation, settle-up actions and chore completion UI arrive in later phases.
Google Play Billing (Phase 7) is intentionally **not** included yet; optional
Firebase Auth/Firestore sync is documented in Phase 6 above.

Done when: the app launches, all four tabs switch smoothly, and the gallery
looks correct in light and dark mode.

### What was built

- **Project setup:** Gradle Kotlin DSL + version catalog
  (`gradle/libs.versions.toml`), Gradle 8.7 wrapper, AGP 8.5.2, Kotlin 2.0.20,
  KSP, Hilt, Room, DataStore, WorkManager, Navigation Compose (type-safe),
  Material 3. `minSdk 26`, `targetSdk/compileSdk 34`, Java 17.
- **Architecture:** `core/` (design, database, common), `data/`, `domain/`,
  `feature/<name>/`. UI → ViewModels → repositories (interfaces). Business
  rules are pure Kotlin in `domain/` with no Android imports.
- **Domain:** `Money` (Long minor units, never Float/Double — display uses
  `BigDecimal`), `CurrencyCode` (one currency per household), `Household`,
  `Member`, `Expense`, `Settlement`, `Chore`, `Balance`. Every record has a
  UUID, `createdAt`, `updatedAt`, `deletedAt` (soft delete).
- **Logic (unit tested):** `SplitCalculator` (equal split, remainder
  distributed one minor unit at a time so shares sum exactly),
  `BalanceCalculator` (positive = owed/creditor, negative = owes/debtor),
  `ChoreRotation` (wraps in rotation order; `nextDueAt = completedAt +
  frequencyDays`).
- **Data:** Room (`HearthDatabase`, 5 entities, 5 DAOs, `Converters`, schema
  v2 with `MIGRATION_1_2`) as the local source of truth; DataStore preferences
  for theme, dynamic color, onboarding flag and active household. Repository
  implementations map entities ↔ domain models and enforce transactional
  household creation and balance-safe member mutations.
- **DI:** Hilt modules for dispatchers, database/DataStore, and repository
  bindings. `HearthApp` schedules a daily `ReminderWorker` (WorkManager).
- **Navigation:** Type-safe routes (`OnboardingRoute`, `MainShellRoute`,
  `HomeRoute`, `BillsRoute`, `ChoresRoute`, `SettingsRoute`,
  `GalleryRoute` (debug), `HouseholdRoute(householdId)`) via Navigation
  Compose + kotlinx.serialization.
  Start destination is Onboarding until a household exists, then the main
  shell. Bottom navigation (Home, Bills, Chores, Settings) with animated
  selected icons and smooth fade transitions; household detail slides in.
  Edge-to-edge (`enableEdgeToEdge`) and predictive back
  (`android:enableOnBackInvokedCallback`).
- **Screens (MVVM/UDF, immutable UiState + StateFlow):**
  - Onboarding: three animated/skippable feature pages, then household setup
    (name, roommates/family type, currency picker) and first member.
  - Home: total spent, per-member balances, members row, chores list.
  - Bills / Chores: Phase 1 placeholders showing the shared `EmptyState`.
  - Household: animated avatar stack, member balances, name-only creation,
    edit/archive/restore/remove controls and balance-guard errors.
  - Settings: theme (System/Light/Dark), dynamic-color toggle, active
    household, about/version, and (debug only) component-gallery entry.
  - All screens include loading, empty and error states and `@Preview`s.
    All user-facing text lives in `strings.xml`.
- **Design system:**
  - Palette: warm off-white background, deep teal primary, coral accent,
    sage for "you are owed", amber-red for "you owe"; matching dark palette.
    Optional dynamic-color (Material You) toggle in Settings.
  - Type: Nunito (friendly display) + Inter (readable body), bundled in
    `res/font`; money uses tabular figures (`tnum`).
  - Tokens: spacing (4dp grid), corner radius, elevation, and motion.
  - Motion (`core/design/Motion.kt`): quick / standard / expressive spring
    and easing specs; respects the system "remove animations" setting.
  - Components: `HearthCard`, `PrimaryButton`, `MemberAvatar`,
    `AvatarStack`, `AnimatedMoneyText`, `BalanceChip`, `EmptyState`
    (animated Canvas illustration), `SkeletonLoader`.
  - Debug-only gallery (`feature/gallery/`): every component in one screen
    for light/dark verification (Settings → Component gallery).

### Project structure

```
app/src/main/java/com/hearth/
├── HearthApp.kt, MainActivity.kt
├── core/
│   ├── common/       Result, dispatchers, ids/time
│   ├── database/     HearthDatabase, Converters, dao/, entity/
│   └── design/       Motion.kt, theme/ (Color, Type, Theme, Shape, Spacing),
│                     component/ (HearthCard, PrimaryButton, MemberAvatar, …)
├── data/repository/  HouseholdRepositoryImpl, SettingsRepositoryImpl
├── di/               DispatchersModule, DatabaseModule, RepositoryModule
├── domain/
│   ├── model/        Money, CurrencyCode, Household, Member, Expense, …
│   ├── logic/        SplitCalculator, BalanceCalculator, ChoreRotation
│   └── repository/   HouseholdRepository, SettingsRepository (interfaces)
├── feature/          onboarding/, home/, bills/, chores/, household/,
│                     settings/, gallery/ (debug only)
├── navigation/       Routes, HearthNavHost, MainShell
└── worker/           ReminderWorker
app/src/test/java/com/hearth/domain/  Unit tests for logic + Money
```

### How to build and run

Requires JDK 17 and the Android SDK (API 34).

```bash
./gradlew assembleDebug          # build debug APK
./gradlew installDebug           # install on a connected device/emulator
./gradlew testDebugUnitTest      # run JVM unit tests
```

Open the project in Android Studio (Koala or newer) and run the `app`
configuration. First launch shows onboarding; create a household, then use
Home (balances/members/chores), Household (manage members) and Settings
(theme).

### How to test

1. **Unit tests:** `./gradlew testDebugUnitTest` — covers split remainder
   handling, balance signs, soft-delete filtering, rotation wrap-around,
   money formatting, household types, member colors and placeholder linking.
2. **Persistence tests:** with a device or emulator connected, run
   `./gradlew connectedDebugAndroidTest`. The Room reopen test creates a
   household with several members, edits/archives/links them, closes the
   database and verifies the records after reopening.
3. **Manual:** launch the app → skip or finish the three intro pages → create
   a household with a type, currency and your name → add several members →
   edit/archive/restore them → force-stop and reopen the app to verify the
   household and members persist → all four bottom-nav tabs switch smoothly →
   Settings switches System/Light/Dark theme and dynamic color (persists
   across restarts via DataStore) → in debug builds, open Settings →
   Component gallery and verify every component in light and dark mode.
4. **Previews:** open `HomeScreen.kt`, `HouseholdScreen.kt`,
   `SettingsScreen.kt`, `OnboardingScreen.kt` or `GalleryScreen.kt` in Android
   Studio and use the Compose Preview pane. The gallery includes explicit
   light and dark previews.

### Assumptions

- Equal split only in Phase 1; custom splits arrive with expense creation.
- Free plan = one household; the app does not yet enforce a household limit
  (no billing until Phase 7).
- `ReminderWorker` remains an opt-in reminder worker; `FirestoreSyncManager`
  handles Phase 6 synchronization independently. Room remains the UI source of truth.
- Money display uses the device locale via `NumberFormat`; storage is always
  `Long` minor units.
- Versions are current stable as of late 2024 (AGP 8.5.2, Kotlin 2.0.20,
  Compose BOM 2024.09.00, Room 2.6.1, Hilt 2.51.1, Navigation 2.8.0). If an
  API looks unfamiliar, treat it as a version-specific detail and verify
  against the docs for the pinned version.
