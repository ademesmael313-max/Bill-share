# Hearth — Shared Household Bills and Chore Splitter

Hearth helps roommates and families track who paid for utilities, groceries or
rent, and whose turn it is for chores. It shows fair-split balances, a
settle-up log, and recurring chores with automatic rotation.

**Business model (freemium):** Free includes one household with all core
features. Premium (Phase 7) adds additional households and exportable
PDF/CSV reports.

## Phase 1 — Foundation, domain and design scaffold (this phase)

Phase 1 delivers a runnable app shell with the full architecture, data layer,
design system and read-only screens. Expense creation, settle-up actions and
chore completion UI arrive in later phases; Firebase Auth/Firestore (Phase 6)
and Google Play Billing (Phase 7) are intentionally **not** included yet.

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
  local source of truth; DataStore preferences for theme, onboarding flag and
  active household. Repository implementations map entities ↔ domain models.
- **DI:** Hilt modules for dispatchers, database/DataStore, and repository
  bindings. `HearthApp` schedules a daily `ReminderWorker` (WorkManager).
- **Navigation:** Type-safe routes (`OnboardingRoute`, `HomeRoute`,
  `SettingsRoute`, `HouseholdRoute(householdId)`) via Navigation Compose +
  kotlinx.serialization. Start destination is Onboarding until a household
  exists, then Home.
- **Screens (MVVM/UDF, immutable UiState + StateFlow):**
  - Onboarding: create household (name + currency picker) and first member.
  - Home: total spent, per-member balances, members row, chores list.
  - Household: member list, add/remove members, currency display.
  - Settings: theme (System/Light/Dark), active household, about/version.
  - All screens include loading, empty and error states and `@Preview`s.
    All user-facing text lives in `strings.xml`.
- **Design:** Warm clay/sage/honey palette, dynamic color intentionally off,
  light + dark themes, generous spacing, deterministic member avatar tints.

### Project structure

```
app/src/main/java/com/hearth/
├── HearthApp.kt, MainActivity.kt
├── core/
│   ├── common/       Result, dispatchers, ids/time
│   ├── database/     HearthDatabase, Converters, dao/, entity/
│   └── design/       theme/ (Color, Type, Theme), component/
├── data/repository/  HouseholdRepositoryImpl, SettingsRepositoryImpl
├── di/               DispatchersModule, DatabaseModule, RepositoryModule
├── domain/
│   ├── model/        Money, CurrencyCode, Household, Member, Expense, …
│   ├── logic/        SplitCalculator, BalanceCalculator, ChoreRotation
│   └── repository/   HouseholdRepository, SettingsRepository (interfaces)
├── feature/          onboarding/, home/, household/, settings/
├── navigation/       Routes, HearthNavHost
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
   → Home shows total spent and balances → Household screen adds/removes
   members → Settings switches System/Light/Dark theme (persists across
   restarts via DataStore).
3. **Previews:** open `HomeScreen.kt`, `HouseholdScreen.kt`,
   `SettingsScreen.kt` or `OnboardingScreen.kt` in Android Studio and use the
   Compose Preview pane (light/dark).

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
