package org.kaziprst.bready.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import org.kaziprst.bready.R

object DatabaseSeeder {

    data class SeedIngredient(
        val nameRes: Int,
        val weightGrams: Double,
        val isFlour: Boolean
    )

    data class SeedStep(
        val stepOrder: Int,
        val stageNameRes: Int,
        val plannedDurationMinutes: Int,
        val notesRes: Int
    )

    private val sharedSteps = listOf(
        SeedStep(1, R.string.seed_step1_name, 240, R.string.seed_step1_notes),
        SeedStep(2, R.string.seed_step2_name, 60, R.string.seed_step2_notes),
        SeedStep(3, R.string.seed_step3_name, 5, R.string.seed_step3_notes),
        SeedStep(4, R.string.seed_step4_name, 270, R.string.seed_step4_notes),
        SeedStep(5, R.string.seed_step5_name, 870, R.string.seed_step5_notes),
        SeedStep(6, R.string.seed_step6_name, 45, R.string.seed_step6_notes),
        SeedStep(7, R.string.seed_step7_name, 20, R.string.seed_step7_notes),
        SeedStep(8, R.string.seed_step8_name, 15, R.string.seed_step8_notes)
    )

    fun seed(db: SupportSQLiteDatabase, context: Context) {
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            insertRecipe(
                db = db,
                context = context,
                nameRes = R.string.seed_recipe1_name,
                notesRes = R.string.seed_recipe1_notes,
                timestamp = now,
                ingredients = listOf(
                    SeedIngredient(R.string.seed_ing_whole_wheat, 750.0, isFlour = true),
                    SeedIngredient(R.string.seed_ing_water, 580.0, isFlour = false),
                    SeedIngredient(R.string.seed_ing_starter, 160.0, isFlour = false),
                    SeedIngredient(R.string.seed_ing_salt, 15.0, isFlour = false)
                )
            )

            insertRecipe(
                db = db,
                context = context,
                nameRes = R.string.seed_recipe2_name,
                notesRes = R.string.seed_recipe2_notes,
                timestamp = now - 1000L,
                ingredients = listOf(
                    SeedIngredient(R.string.seed_ing_whole_wheat, 450.0, isFlour = true),
                    SeedIngredient(R.string.seed_ing_white_flour, 300.0, isFlour = true),
                    SeedIngredient(R.string.seed_ing_water, 540.0, isFlour = false),
                    SeedIngredient(R.string.seed_ing_starter, 160.0, isFlour = false),
                    SeedIngredient(R.string.seed_ing_salt, 15.0, isFlour = false)
                )
            )

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun insertRecipe(
        db: SupportSQLiteDatabase,
        context: Context,
        nameRes: Int,
        notesRes: Int,
        timestamp: Long,
        ingredients: List<SeedIngredient>
    ) {
        val recipeValues = ContentValues().apply {
            put("name", context.getString(nameRes))
            put("notes", context.getString(notesRes))
            put("createdAt", timestamp)
            put("updatedAt", timestamp)
        }
        val recipeId = db.insert("recipes", SQLiteDatabase.CONFLICT_REPLACE, recipeValues)

        for (ingredient in ingredients) {
            val ingValues = ContentValues().apply {
                put("recipeId", recipeId)
                put("name", context.getString(ingredient.nameRes))
                put("weightGrams", ingredient.weightGrams)
                put("isFlour", if (ingredient.isFlour) 1 else 0)
            }
            db.insert("ingredients", SQLiteDatabase.CONFLICT_REPLACE, ingValues)
        }

        for (step in sharedSteps) {
            val stepValues = ContentValues().apply {
                put("recipeId", recipeId)
                put("stepOrder", step.stepOrder)
                put("stageName", context.getString(step.stageNameRes))
                put("plannedDurationMinutes", step.plannedDurationMinutes)
                put("notes", context.getString(step.notesRes))
            }
            db.insert("schedule_steps", SQLiteDatabase.CONFLICT_REPLACE, stepValues)
        }
    }
}
