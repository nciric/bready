package org.kaziprst.bready.data.repository

import org.kaziprst.bready.data.local.dao.RecipeDao
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep
import kotlinx.coroutines.flow.Flow

interface RecipeRepository {
    fun observeAllRecipes(): Flow<List<RecipeWithDetails>>
    fun observeRecipe(recipeId: Long): Flow<RecipeWithDetails?>
    suspend fun getRecipe(recipeId: Long): RecipeWithDetails?
    suspend fun getAllRecipes(): List<RecipeWithDetails>
    suspend fun saveRecipe(
        recipe: Recipe,
        ingredients: List<Ingredient>,
        steps: List<ScheduleStep>
    ): Long
    suspend fun deleteRecipe(recipeId: Long)
    suspend fun cloneRecipe(recipeId: Long, copiedName: String): Long?
    suspend fun appendBakeLog(
        recipeId: Long,
        stepId: Long?,
        bakeLogLine: String,
        stepLogLine: String?
    )
    suspend fun importRecipes(items: List<RecipeWithDetails>): List<Long>
    suspend fun applyImportOperations(
        inserts: List<RecipeWithDetails>,
        replacements: List<Pair<Long, RecipeWithDetails>>
    ): Int
    suspend fun updateRecipeOrder(orderedRecipeIds: List<Long>)
}

class OfflineRecipeRepository(
    private val recipeDao: RecipeDao
) : RecipeRepository {

    override fun observeAllRecipes(): Flow<List<RecipeWithDetails>> =
        recipeDao.observeAllRecipesWithDetails()

    override fun observeRecipe(recipeId: Long): Flow<RecipeWithDetails?> =
        recipeDao.observeRecipeWithDetails(recipeId)

    override suspend fun getRecipe(recipeId: Long): RecipeWithDetails? =
        recipeDao.getRecipeWithDetails(recipeId)

    override suspend fun getAllRecipes(): List<RecipeWithDetails> =
        recipeDao.getAllRecipesWithDetails()

    override suspend fun saveRecipe(
        recipe: Recipe,
        ingredients: List<Ingredient>,
        steps: List<ScheduleStep>
    ): Long = recipeDao.saveRecipeWithDetails(recipe, ingredients, steps)

    override suspend fun deleteRecipe(recipeId: Long) {
        recipeDao.deleteRecipeById(recipeId)
    }

    override suspend fun cloneRecipe(recipeId: Long, copiedName: String): Long? {
        val source = recipeDao.getRecipeWithDetails(recipeId) ?: return null
        val now = System.currentTimeMillis()
        return recipeDao.saveRecipeWithDetails(
            recipe = Recipe(
                id = 0L,
                name = copiedName,
                notes = source.recipe.notes,
                createdAt = now,
                updatedAt = now,
                sharedBy = source.recipe.sharedBy
            ),
            ingredients = source.ingredients.map { it.copy(id = 0L, recipeId = 0L) },
            steps = source.orderedSteps.map { it.copy(id = 0L, recipeId = 0L) }
        )
    }

    override suspend fun appendBakeLog(
        recipeId: Long,
        stepId: Long?,
        bakeLogLine: String,
        stepLogLine: String?
    ) {
        val existing = recipeDao.getRecipeWithDetails(recipeId) ?: return
        val updatedNotes = if (existing.recipe.notes.isBlank()) {
            bakeLogLine
        } else {
            "${existing.recipe.notes.trimEnd()}\n$bakeLogLine"
        }
        recipeDao.updateRecipe(
            existing.recipe.copy(
                notes = updatedNotes,
                updatedAt = System.currentTimeMillis()
            )
        )

        if (stepId != null && !stepLogLine.isNullOrBlank()) {
            val step = recipeDao.getScheduleStep(stepId)
            if (step != null && step.recipeId == recipeId) {
                val updatedStepNotes = if (step.notes.isBlank()) {
                    stepLogLine
                } else {
                    "${step.notes.trimEnd()}\n$stepLogLine"
                }
                recipeDao.updateScheduleStep(step.copy(notes = updatedStepNotes))
            }
        }
    }

    override suspend fun importRecipes(items: List<RecipeWithDetails>): List<Long> =
        recipeDao.importRecipes(items)

    override suspend fun applyImportOperations(
        inserts: List<RecipeWithDetails>,
        replacements: List<Pair<Long, RecipeWithDetails>>
    ): Int = recipeDao.applyImportOperations(inserts, replacements)

    override suspend fun updateRecipeOrder(orderedRecipeIds: List<Long>) {
        recipeDao.updateRecipeOrder(orderedRecipeIds)
    }
}
