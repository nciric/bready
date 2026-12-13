# Bready

An offline-first native Android bread-baking companion built with Kotlin, Jetpack Compose (Material 3), and Room.

Bready is free, contains no ads or trackers, and stores all recipes and bake logs locally on your device.

## Features

- **Pre-Seeded Starter Formulas** *(loaded incrementally from `res/raw/seed_recipes.json`)*
  - *100% Home-Milled Whole Wheat Sourdough* (1505 g total dough weight)
  - *60/40 Whole Wheat & White Sourdough* (1465 g total dough weight)
  - *00 Pizza Dough (Yeast, Feeds 4)* (1020 g total — 4 × 255 g dough balls, 65% hydration)
  - *00 Pizza Dough (Sourdough, Feeds 4)* (1028 g total — 4 × 257 g dough balls, 65.3% true hydration)
  - *Lepinja / Somun (Yeast, 4 Flatbreads)* (873.5 g total — 4 × ~218 g flatbreads, 72% hydration)
  - *Lepinja / Somun (Sourdough, 4 Flatbreads)* (870 g total — 4 × ~217 g flatbreads, 72% true hydration)
- **Baker's Percentages**
  - Automatically computes each ingredient's percentage relative to total flour weight (`(weight / totalFlour) * 100`), handling zero-flour edge cases safely.
- **Non-Destructive Loaf Scaler**
  - Scale any recipe by target dough weight or quick presets (`0.5x`, `1x`, `1.5x`, `2x`) without modifying the saved formula.
  - Rounds scaled weights to `0.1 g` under `20 g` (for salt/starter/yeast) and to the nearest whole gram at `20 g` and above.
  - Includes **Reset to 1x** and **Save Scaled as New Recipe**.
- **Recipe Cloning, Reordering & Live Formula Editor**
  - Clone any recipe into `[Name] (Copy)` and open directly in edit mode to tweak flour ratios while watching baker's percentages update live.
  - Toggle compact title-only **Reorder Mode** from the top bar to arrange recipes via drag-and-drop or up/down arrows, persisted across app launches.
- **Timestamp-Based Smart Stage Timer**
  - One-tap **Start Timer** from any schedule step, or start a standalone custom timer.
  - Persists `stageStartTimeMillis`, `targetEndTimeMillis`, and `totalAddedMinutes` so timing stays accurate across backgrounding and app restarts.
  - Displays both **Time Remaining** (or overtime) and **Total Elapsed Time**, with `+15m` / `+30m` quick-add buttons and **Finish & Log Stage** to record actual durations into your recipe and step notes.
  - Schedules `AlarmManager` notifications (with graceful fallback when exact alarms are restricted).
- **Offline Sharing, Attribution & Backup/Restore**
  - Share a single recipe (`.bready` file or formatted plain text) or select multiple recipes at once to share via WhatsApp, Messages, Email, or Quick Share — completely offline.
  - Optional **"Shared by"** attribution is saved with imported recipes and displayed on recipe cards and details.
  - Incoming `.bready` shares and JSON imports open an interactive preview that detects identical duplicates and title conflicts (**Keep Both** with smart renaming, **Replace**, or **Skip**), with forward/backward format version checks across app versions.
  - Android Auto Backup (`android:allowBackup="true"`) plus manual **Export Recipes (JSON)** and **Import Recipes (JSON)** via Storage Access Framework.
- **Settings & Display Units**
  - Configure your local shareable name and whether to include it by default when sharing.
  - Switch ingredient display between **Grams (`g`)** and approximate density-aware **Cups / tbsp / tsp** (keeping exact grams as a hint, without modifying saved recipes).
  - Set independent display overrides for **Dough & Room Temperature** (`< 100°C`) and **Oven Temperature** (`≥ 100°C`) in `As written`, `°C`, or `°F`.
- **Localized Strings**
  - Externalized resources for English (`en`), Serbian Cyrillic (`sr`), Romanian (`ro`), German (`de`), French (`fr`), and Italian (`it`), integrated with Android system per-app language settings (`locales_config.xml`).

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3, Navigation Compose
- **Persistence:** Room (`Recipe`, `Ingredient`, `ScheduleStep`) + `SharedPreferences` for active timer timestamps
- **Serialization:** `kotlinx.serialization.json`
- **Min / Target SDK:** API 24 (Android 7.0) / API 37

## Project Structure

```text
app/src/main/
├── java/org/kaziprst/bready/
│   ├── data/
│   │   ├── backup/       # JSON export/import models and serializer
│   │   ├── local/        # Room entities, DAO, database, and incremental JSON seeder
│   │   ├── repository/   # OfflineRecipeRepository
│   │   └── timer/        # Timestamp state, AlarmManager scheduler, notifications
│   ├── domain/           # Pure Kotlin BakerMath calculations
│   └── ui/
│       ├── components/   # Overflow menu, badges, subtle wheat backdrop
│       ├── recipes/      # Recipe List, Detail (+ Loaf Scaler), Create/Edit/Clone
│       ├── theme/        # Material 3 light & dark bakery color schemes
│       └── timer/        # Global Bake Timer screen & ViewModel
└── res/raw/
    └── seed_recipes.json # Pre-seeded starter recipes (JSON)
```

## Building & Testing

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build release Android App Bundle (for Google Play)
./gradlew bundleRelease
```

## Privacy

Bready has no `INTERNET` permission, no ads, no analytics, and no third-party tracking. See [PRIVACY.md](PRIVACY.md) for details.
