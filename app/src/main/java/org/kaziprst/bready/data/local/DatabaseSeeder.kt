package org.kaziprst.bready.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import org.kaziprst.bready.R
import org.kaziprst.bready.data.backup.RecipeBackupSerializer
import org.kaziprst.bready.data.backup.SeedRecipeEntry

object DatabaseSeeder {

    private const val PREFS_NAME = "bready_seeder"
    private const val KEY_APPLIED_SEED_IDS = "applied_seed_ids"

    /**
     * Seed IDs that shipped in v1 (before JSON-backed incremental seeding existed).
     * Used to avoid duplicating those two starter loaves when upgrading an existing v1 install.
     */
    internal val LEGACY_V1_SEED_IDS = setOf(
        "whole_wheat_sourdough",
        "60_40_sourdough"
    )

    fun resetAppliedSeeds(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_APPLIED_SEED_IDS)
            .apply()
    }

    fun seedMissing(db: SupportSQLiteDatabase, context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedIds = prefs.getStringSet(KEY_APPLIED_SEED_IDS, emptySet()).orEmpty()

        val rawJson = context.resources.openRawResource(R.raw.seed_recipes)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

        val seedEntries = RecipeBackupSerializer.importSeedEntries(rawJson)
        if (seedEntries.isEmpty()) return

        val effectiveApplied = storedIds.toMutableSet()
        if (effectiveApplied.isEmpty() && hasExistingRecipes(db)) {
            effectiveApplied.addAll(LEGACY_V1_SEED_IDS)
        }

        val pending = seedEntries.filter { it.seedId !in effectiveApplied }
        if (pending.isEmpty()) {
            if (effectiveApplied.size != storedIds.size) {
                prefs.edit().putStringSet(KEY_APPLIED_SEED_IDS, effectiveApplied.toSet()).apply()
            }
            return
        }

        val existingNames = loadExistingRecipeNames(db)
        var nextSortOrder = loadMaxSortOrder(db) + 1
        val now = System.currentTimeMillis()

        db.beginTransaction()
        try {
            pending.forEachIndexed { index, entry ->
                val normalizedName = entry.recipeWithDetails.recipe.name.trim().lowercase()
                if (normalizedName !in existingNames) {
                    insertSeedEntry(
                        db = db,
                        entry = entry,
                        timestamp = now - index * 1000L,
                        sortOrder = nextSortOrder++
                    )
                    existingNames.add(normalizedName)
                }
                effectiveApplied.add(entry.seedId)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        prefs.edit().putStringSet(KEY_APPLIED_SEED_IDS, effectiveApplied.toSet()).apply()
    }

    private fun hasExistingRecipes(db: SupportSQLiteDatabase): Boolean {
        db.query("SELECT 1 FROM recipes LIMIT 1").use { cursor ->
            return cursor.moveToFirst()
        }
    }

    private fun loadMaxSortOrder(db: SupportSQLiteDatabase): Int {
        db.query("SELECT COALESCE(MAX(sortOrder), -1) FROM recipes").use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else -1
        }
    }

    private fun loadExistingRecipeNames(db: SupportSQLiteDatabase): MutableSet<String> {
        val names = mutableSetOf<String>()
        db.query("SELECT name FROM recipes").use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0)?.trim()?.lowercase()
                if (!name.isNullOrEmpty()) {
                    names.add(name)
                }
            }
        }
        return names
    }

    private fun insertSeedEntry(
        db: SupportSQLiteDatabase,
        entry: SeedRecipeEntry,
        timestamp: Long,
        sortOrder: Int
    ) {
        val details = entry.recipeWithDetails
        val recipeValues = ContentValues().apply {
            put("name", details.recipe.name)
            put("notes", details.recipe.notes)
            put("createdAt", timestamp)
            put("updatedAt", timestamp)
            put("sortOrder", sortOrder)
        }
        val recipeId = db.insert("recipes", SQLiteDatabase.CONFLICT_REPLACE, recipeValues)

        for (ingredient in details.ingredients) {
            val ingValues = ContentValues().apply {
                put("recipeId", recipeId)
                put("name", ingredient.name)
                put("weightGrams", ingredient.weightGrams)
                put("isFlour", if (ingredient.isFlour) 1 else 0)
            }
            db.insert("ingredients", SQLiteDatabase.CONFLICT_REPLACE, ingValues)
        }

        for (step in details.orderedSteps) {
            val stepValues = ContentValues().apply {
                put("recipeId", recipeId)
                put("stepOrder", step.stepOrder)
                put("stageName", step.stageName)
                put("plannedDurationMinutes", step.plannedDurationMinutes)
                put("notes", step.notes)
            }
            db.insert("schedule_steps", SQLiteDatabase.CONFLICT_REPLACE, stepValues)
        }
    }
}
