# Bready Product & Engineering Specification

This document is the source of truth for **Bready**. Keep it updated whenever features, data models, or invariants intentionally change.

## 1. Product Invariants & Non-Goals
- **Application ID & Package Root:** `org.kaziprst.bready` (both `applicationId` and Kotlin `namespace` / package root; never use `com.example.*`).
- **Release Signing:** Release builds read gitignored `keystore.properties` (pointing to the upload keystore backed up in Google Drive `playstore-keys`); never commit `.jks`, `.keystore`, or `keystore.properties`.
- **Strictly Offline-First:** No `INTERNET` permission, no network calls, no cloud sign-in, no analytics, and no ads. (See [PRIVACY.md](PRIVACY.md).)
- **Free & Family-Friendly:** No monetized SDKs or offensive content.
- **No Unsolicited Database Overwrites:** Previewing scaled weights or resetting UI state must never mutate saved Room recipes unless the user explicitly saves.

## 2. Data Model (Room) & Seeding
Package: `org.kaziprst.bready.data.local`
- **`Recipe`**: `id`, `name`, `notes`, `createdAt`, `updatedAt`, `sortOrder` (`Int`, default `0`, added in Room schema v2 via `MIGRATION_1_2` which backfills existing rows in their prior `updatedAt DESC, id DESC` order), `sharedBy` (`String?`, nullable, added in Room schema v3 via `MIGRATION_2_3` to persist optional recipe attribution).
- **`Ingredient`**: `id`, `recipeId` (FK -> `Recipe.id`, `ON DELETE CASCADE`, indexed), `name`, `weightGrams` (`Double`), `isFlour` (`Boolean`).
- **`ScheduleStep`**: `id`, `recipeId` (FK -> `Recipe.id`, `ON DELETE CASCADE`, indexed), `stepOrder` (`Int`), `stageName`, `plannedDurationMinutes` (`Int`, `0` = untimed), `notes`.
- **Schema History:** Exported to `app/schemas/` via KSP (`room.schemaLocation`). Any schema change requires a proper Room `Migration` or explicit destructive-fallback decision.
- **Incremental JSON Seeding (`DatabaseSeeder` + `res/raw/seed_recipes.json`):**
  - Starter recipes are stored in `app/src/main/res/raw/seed_recipes.json` using the same `BreadyBackupPayload` JSON schema as backup/import (with an optional `seedId` per recipe, omitted from user JSON exports).
  - `RoomDatabase.Callback.onOpen` calls `DatabaseSeeder.seedMissing(db, appContext)`, which tracks applied `seedId`s in `SharedPreferences` (`bready_seeder`) so new starter recipes added in future releases are automatically seeded into existing installs without overwriting user data or resurrecting deleted recipes (`onCreate` clears tracked IDs for fresh DBs; legacy v1 installs with existing rows automatically mark `whole_wheat_sourdough` and `60_40_sourdough` as applied).
  - Currently bundles 6 starter formulas:
    1. *100% Home-Milled Whole Wheat Sourdough* (`1505g`)
    2. *60/40 Whole Wheat & White Sourdough* (`1465g`)
    3. *00 Pizza Dough (Yeast, Feeds 4)* (`1020g`, 4 × 255g balls)
    4. *00 Pizza Dough (Sourdough, Feeds 4)* (`1028g`, 4 × 257g balls)
    5. *Lepinja / Somun (Yeast, 4 Flatbreads)* (`873.5g`, 4 × ~218g flatbreads)
    6. *Lepinja / Somun (Sourdough, 4 Flatbreads)* (`870g`, 4 × ~217g flatbreads)

## 3. Core Business Logic
- **Baker's Percentages (`BakerMath`):**
  - `(ingredient.weightGrams / totalFlourWeight) * 100`.
  - When `totalFlourWeight <= 0.0`, return `null` and display `—` (never divide by zero or produce `NaN`/`Infinity`).
- **Non-Destructive Loaf Scaler (`RecipeDetailViewModel`):**
  - `targetDoughWeight` lives strictly in UI/ViewModel state, defaulting to `baseTotalDoughWeight`.
  - `scaleFactor = targetDoughWeight / baseTotalWeight`.
  - Scaled weights `< 20 g` round to `0.1 g`; weights `>= 20 g` round to the nearest whole gram.
  - Baker's percentages remain constant while scaling.
  - Includes **Reset to 1x** and **Save Scaled as New Recipe**.
- **Recipe Cloning (`RecipeRepository.cloneRecipe`):**
  - Copies recipe, ingredients, and ordered steps as `[Original Name] (Copy)` and navigates directly into `RecipeEdit` so flour ratios can be adjusted with live Baker's % updates.
- **Persistent Recipe Reordering (`RecipeListScreen`, `RecipeDao.updateRecipeOrder`):**
  - Recipes display in `ORDER BY sortOrder ASC, updatedAt DESC, id DESC`.
  - Top bar **Reorder** button enters compact title-only **Reorder Mode** (hides notes/badges/Clone/Delete/FAB), supporting both drag-handle drag-and-drop and up/down arrow buttons.
  - Changes persist immediately to Room via atomic `updateRecipeOrder` without altering `updatedAt`; editing a recipe preserves its `sortOrder`, newly created/cloned recipes appear at the top (`minSortOrder - 1`), and JSON export/import preserves order.
- **Global Bake Timer (`TimerState`, `TimerPreferences`, `TimerViewModel`):**
  - Single global timer (not coupled to individual recipe steps).
  - Persists timestamps (`startTimeMillis`, `targetEndTimeMillis`, `plannedDurationMinutes`, `totalAddedMinutes`) in `SharedPreferences` so background time survives process death.
  - Displays **Time Remaining** (or `+MM:SS` **Overtime**), **Total Elapsed**, **Finish Time** (system 12h/24h format), and **Total Time** (base + added minutes).
  - Quick-add buttons (`+5m`, `+15m`, `+30m`, `+1h`) push `targetEndTimeMillis` forward and reschedule `AlarmManager` without resetting elapsed time.
  - **Reset** restarts countdown from `now` with `plannedDurationMinutes` and clears `totalAddedMinutes`; **Stop** clears the active timer.
  - `TimerAlarmScheduler` uses exact alarms when allowed (`canScheduleExactAlarms()`) with graceful fallback to `setAndAllowWhileIdle`.
- **Backup, Sharing & Format Compatibility:**
  - `android:allowBackup="true"` with `backup_rules.xml` and `data_extraction_rules.xml`.
  - JSON export/import via Storage Access Framework (`CreateDocument` / `OpenDocument`) and `RecipeBackupSerializer` (`kotlinx.serialization.json`).
  - **Offline Peer Sharing (`.bready` files & Plain Text):**
    - Single-recipe share from `RecipeDetailScreen` (`.bready` file or formatted plain text) and multi-recipe selection share from `RecipeListScreen` (compact title-only checkbox mode) via `FileProvider` (`cacheDir/shared/`) and Android's Share Sheet (`ACTION_SEND`) — zero network permissions.
    - Optional local sender name stored in `SharedPreferences` (`bready_app_settings`, migrated from legacy `bready_share_prefs`), attached as `sharedBy` on exported payloads and persisted on imported `Recipe.sharedBy` (editable in `RecipeEditScreen`, displayed on cards and detail views).
    - `MainActivity` registers `ACTION_VIEW` (`.bready`) and `ACTION_SEND` (`application/json`, `application/octet-stream`, `text/plain`) intent filters.
  - **Collision Resolution (`RecipeImportResolver` + `ImportPreviewDialog`):**
    - All incoming `.bready` shares and JSON imports route through an interactive preview classifying each recipe as `NEW`, `IDENTICAL_DUPLICATE` (default **Skip**), or `TITLE_CONFLICT` (default **Keep Both** with smart unique naming: `"Name (Sender)"` or `"Name (2)"`, plus **Replace** preserving `id`/`sortOrder`, or **Skip**).
  - **Forward & Backward Format Compatibility:**
    - Envelope carries `app = "bready"`, `version`, `minFormatVersion`, `appVersionName`, and `appVersionCode` with `ignoreUnknownKeys = true` and `coerceInputValues = true`.
    - All future additive fields MUST be nullable or have defaults while keeping `minFormatVersion` unchanged so older app versions import newer files cleanly (showing a non-blocking newer-version notice). Only breaking changes bump `minFormatVersion`, which older versions detect upfront and report with a clear update prompt.
- **Settings & Display Unit Overrides (`SettingsRepository`, `UnitFormatter`, `SettingsScreen`):**
  - Reachable from the upper-right `⋮` overflow menu (`Routes.SETTINGS`); stored locally in `SharedPreferences` (`bready_app_settings`) as a reactive `StateFlow<AppSettings>` without modifying stored Room recipes.
  - **Sharing Profile:** Local `shareableName` + `shareNameByDefault` toggle controlling whether `ShareRecipeDialog` pre-fills the user's name automatically.
  - **Ingredient Display Units (`WeightUnit`):** `GRAMS` (default) or `KITCHEN_VOLUME` (approximate density-aware `cups / tbsp / tsp` with subtle exact-gram hint; unrecognized ingredients fall back to grams; editing always remains in canonical grams). Formatted via `AndroidIcuUnitRenderer` (`android.icu.number.NumberFormatter` / `NumberRangeFormatter` on API 30+, `android.icu.text.MeasureFormat` on API 24–29) for native locale unit names, pluralization, spacing, and decimal separators across all 6 supported locales.
  - **Split Temperature Overrides (`TemperatureUnit`):** Independent `ambientTempUnit` (`< 100°C` / `212°F`, rounded to 1°) and `ovenTempUnit` (`>= 100°C` / `212°F`, rounded to 5°), each selectable as `AS_WRITTEN`, `CELSIUS`, or `FAHRENHEIT`; simplifies dual-unit strings like `500°F (260°C)` and `500–550°F / 260–290°C` cleanly at render time and in plain-text sharing.

## 4. UI, Localization & Lint Rules
- **Theme & Backdrop:** Material 3 warm bakery light/dark palette (`BreadyTheme`) with `WheatBackdrop` behind transparent `Scaffold` containers.
- **Responsive Flow:** Always use `FlowRow` when placing badges/chips next to dynamic text (e.g., ingredient name + `Flour` tag, summary chips, weight/flour controls) so long strings or translations never clip.
- **Externalized Strings & Translations:**
  - Zero hardcoded UI strings in Compose; all UI chrome strings live in `res/values/strings.xml` (starter recipes live in `res/raw/seed_recipes.json`, which can optionally be localized per locale via `res/raw-<lang>/seed_recipes.json`).
  - Supported locales: English (`values`), Serbian Cyrillic (`values-sr`), Romanian (`values-ro`), German (`values-de`), French (`values-fr`), Italian (`values-it`), declared in `res/xml/locales_config.xml` for Android system per-app language settings.
  - Add `formatted="false"` on `<string>` entries containing literal `%` without format arguments.
  - Inside `@Composable` functions, read string resources via `stringResource(...)` or `LocalResources.current.getString(...)` (never `LocalContext.current.getString(...)`).

## 5. Verification Gate
Before finishing any change, run:
```bash
./gradlew lintDebug assembleDebug testDebugUnitTest
```
All unit tests must pass and `lintDebug` must report 0 errors.
