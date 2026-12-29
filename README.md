# Hearth — Shared Household Bills and Chore Splitter

Hearth helps roommates and families track who paid for utilities, groceries or
rent, and whose turn it is for chores. It shows fair-split balances, a
settle-up log, and recurring chores with automatic rotation.

**Business model (freemium):** Free includes one household with all core
features. Premium (Phase 7) adds additional households and exportable
PDF/CSV reports.

## Phase 1 — Foundation and design system (this phase)

Phase 1 delivers a runnable app shell with the full architecture, data layer,
design system, bottom navigation and a debug component gallery. Expense
creation, settle-up actions and chore completion UI arrive in later phases;
Firebase Auth/Firestore (Phase 6) and Google Play Billing (Phase 7) are
intentionally **not** included yet.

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
- **Data:** Room (`HearthDatabase`, 5 entities, 5 DAOs, `Converters`) as the
  local source of truth; DataStore preferences for theme, dynamic color,
  onboarding flag and active household. Repository implementations map
  entities ↔ domain models.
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
  - Onboarding: create household (name + currency picker) and first member.
  - Home: total spent, per-member balances, members row, chores list.
  - Bills / Chores: Phase 1 placeholders showing the shared `EmptyState`.
  - Household: member list, add/remove members, currency display.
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
   handling, balance signs, soft-delete filtering, rotation wrap-around and
   money formatting.
2. **Manual:** launch the app → onboarding creates a household + first member
   → all four bottom-nav tabs switch smoothly → Household screen adds/removes
   members → Settings switches System/Light/Dark theme and dynamic color
   (persists across restarts via DataStore) → in debug builds, open
   Settings → Component gallery and verify every component in light and dark
   mode (toggle theme in Settings).
3. **Previews:** open `HomeScreen.kt`, `HouseholdScreen.kt`,
   `SettingsScreen.kt`, `OnboardingScreen.kt` or `GalleryScreen.kt` in Android
   Studio and use the Compose Preview pane. The gallery includes explicit
   light and dark previews.

### Assumptions

- Equal split only in Phase 1; custom splits arrive with expense creation.
- Free plan = one household; the app does not yet enforce a household limit
  (no billing until Phase 7).
- `ReminderWorker` is scheduled but does no sync work until Phase 6 (no
  Firebase yet). Room remains the single source of truth.
- Money display uses the device locale via `NumberFormat`; storage is always
  `Long` minor units.
- Versions are current stable as of late 2024 (AGP 8.5.2, Kotlin 2.0.20,
  Compose BOM 2024.09.00, Room 2.6.1, Hilt 2.51.1, Navigation 2.8.0). If an
  API looks unfamiliar, treat it as a version-specific detail and verify
  against the docs for the pinned version.
