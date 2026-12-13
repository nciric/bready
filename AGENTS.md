# AI Coding Agent Instructions for Bready

1. **Read [SPEC.md](SPEC.md) first** before planning or modifying code in this repository.
2. **Respect Core Invariants:**
   - Keep the app strictly offline-first (do not add `INTERNET` permission, ads, or analytics).
   - Keep `BakerMath` safe against zero-flour and zero-weight edge cases.
   - Keep `LoafScaler` non-destructive in ViewModel state.
3. **Compose & Resource Conventions:**
   - Never use `LocalContext.current.getString(...)` in `@Composable`; use `stringResource(...)` or `LocalResources.current`.
   - Use `FlowRow` for badges/chips next to variable-length text so long names (e.g., *Home-Milled Whole Wheat Flour*) never clip tags.
   - Update all 6 `strings.xml` files (`values`, `values-sr` in Cyrillic, `values-ro`, `values-de`, `values-fr`, `values-it`) whenever adding or changing user-facing UI strings, and add `formatted="false"` to literal `%` strings.
   - Add or update pre-seeded starter recipes in `app/src/main/res/raw/seed_recipes.json` (each with a unique `seedId`) rather than hardcoding text in Kotlin or duplicating it across `strings.xml`.
   - Keep `.bready` / JSON backup format changes additive (nullable/defaulted DTO fields, `minFormatVersion` unchanged unless truly breaking) so older and newer app versions remain compatible.
4. **Update Documentation:** If you intentionally change architecture, entities, or features, update `SPEC.md` (and `README.md` if user-facing).
5. **Verify Before Finishing:** Run `./gradlew lintDebug assembleDebug testDebugUnitTest` and confirm 0 lint errors and all tests passing.
