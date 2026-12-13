package org.kaziprst.bready.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY sortOrder ASC, updatedAt DESC, id DESC")
    fun observeAllRecipesWithDetails(): Flow<List<RecipeWithDetails>>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :recipeId")
    fun observeRecipeWithDetails(recipeId: Long): Flow<RecipeWithDetails?>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :recipeId")
    suspend fun getRecipeWithDetails(recipeId: Long): RecipeWithDetails?

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY sortOrder ASC, updatedAt DESC, id DESC")
    suspend fun getAllRecipesWithDetails(): List<RecipeWithDetails>

    @Query("SELECT MIN(sortOrder) FROM recipes")
    suspend fun getMinSortOrder(): Int?

    @Query("SELECT MAX(sortOrder) FROM recipes")
    suspend fun getMaxSortOrder(): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: Recipe): Long

    @Update
    suspend fun updateRecipe(recipe: Recipe)

    @Query("UPDATE recipes SET name = :name, notes = :notes, updatedAt = :updatedAt, sharedBy = :sharedBy WHERE id = :recipeId")
    suspend fun updateRecipeMetadata(
        recipeId: Long,
        name: String,
        notes: String,
        updatedAt: Long,
        sharedBy: String?
    )

    @Query("UPDATE recipes SET sortOrder = :sortOrder WHERE id = :recipeId")
    suspend fun updateRecipeSortOrder(recipeId: Long, sortOrder: Int)

    @Transaction
    suspend fun updateRecipeOrder(orderedRecipeIds: List<Long>) {
        orderedRecipeIds.forEachIndexed { index, recipeId ->
            updateRecipeSortOrder(recipeId = recipeId, sortOrder = index)
        }
    }

    @Query("DELETE FROM recipes WHERE id = :recipeId")
    suspend fun deleteRecipeById(recipeId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredients(ingredients: List<Ingredient>)

    @Query("DELETE FROM ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredientsForRecipe(recipeId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduleSteps(steps: List<ScheduleStep>)

    @Query("DELETE FROM schedule_steps WHERE recipeId = :recipeId")
    suspend fun deleteScheduleStepsForRecipe(recipeId: Long)

    @Query("SELECT * FROM schedule_steps WHERE id = :stepId")
    suspend fun getScheduleStep(stepId: Long): ScheduleStep?

    @Update
    suspend fun updateScheduleStep(step: ScheduleStep)

    @Transaction
    suspend fun saveRecipeWithDetails(
        recipe: Recipe,
        ingredients: List<Ingredient>,
        steps: List<ScheduleStep>
    ): Long {
        val now = System.currentTimeMillis()
        val recipeId = if (recipe.id == 0L) {
            val nextTopSortOrder = (getMinSortOrder() ?: 1) - 1
            insertRecipe(
                recipe.copy(
                    createdAt = if (recipe.createdAt > 0L) recipe.createdAt else now,
                    updatedAt = now,
                    sortOrder = nextTopSortOrder
                )
            )
        } else {
            updateRecipeMetadata(
                recipeId = recipe.id,
                name = recipe.name,
                notes = recipe.notes,
                updatedAt = now,
                sharedBy = recipe.sharedBy?.trim()?.takeIf { it.isNotEmpty() }
            )
            deleteIngredientsForRecipe(recipe.id)
            deleteScheduleStepsForRecipe(recipe.id)
            recipe.id
        }

        if (ingredients.isNotEmpty()) {
            insertIngredients(
                ingredients.map { it.copy(id = 0L, recipeId = recipeId) }
            )
        }

        if (steps.isNotEmpty()) {
            insertScheduleSteps(
                steps.mapIndexed { index, step ->
                    step.copy(
                        id = 0L,
                        recipeId = recipeId,
                        stepOrder = index + 1
                    )
                }
            )
        }

        return recipeId
    }

    @Transaction
    suspend fun importRecipes(items: List<RecipeWithDetails>): List<Long> {
        val insertedIds = mutableListOf<Long>()
        val now = System.currentTimeMillis()
        var nextSortOrder = (getMaxSortOrder() ?: -1) + 1
        for (item in items) {
            val recipeId = insertRecipe(
                item.recipe.copy(
                    id = 0L,
                    createdAt = if (item.recipe.createdAt > 0L) item.recipe.createdAt else now,
                    updatedAt = if (item.recipe.updatedAt > 0L) item.recipe.updatedAt else now,
                    sortOrder = nextSortOrder++
                )
            )
            if (item.ingredients.isNotEmpty()) {
                insertIngredients(item.ingredients.map { it.copy(id = 0L, recipeId = recipeId) })
            }
            if (item.scheduleSteps.isNotEmpty()) {
                insertScheduleSteps(
                    item.scheduleSteps
                        .sortedBy { it.stepOrder }
                        .mapIndexed { index, step ->
                            step.copy(id = 0L, recipeId = recipeId, stepOrder = index + 1)
                        }
                )
            }
            insertedIds.add(recipeId)
        }
        return insertedIds
    }

    @Transaction
    suspend fun applyImportOperations(
        inserts: List<RecipeWithDetails>,
        replacements: List<Pair<Long, RecipeWithDetails>>
    ): Int {
        val now = System.currentTimeMillis()
        var appliedCount = 0

        for ((existingId, item) in replacements) {
            updateRecipeMetadata(
                recipeId = existingId,
                name = item.recipe.name,
                notes = item.recipe.notes,
                updatedAt = now,
                sharedBy = item.recipe.sharedBy?.trim()?.takeIf { it.isNotEmpty() }
            )
            deleteIngredientsForRecipe(existingId)
            deleteScheduleStepsForRecipe(existingId)
            if (item.ingredients.isNotEmpty()) {
                insertIngredients(item.ingredients.map { it.copy(id = 0L, recipeId = existingId) })
            }
            if (item.scheduleSteps.isNotEmpty()) {
                insertScheduleSteps(
                    item.scheduleSteps
                        .sortedBy { it.stepOrder }
                        .mapIndexed { index, step ->
                            step.copy(id = 0L, recipeId = existingId, stepOrder = index + 1)
                        }
                )
            }
            appliedCount++
        }

        if (inserts.isNotEmpty()) {
            var nextSortOrder = (getMaxSortOrder() ?: -1) + 1
            for (item in inserts) {
                val recipeId = insertRecipe(
                    item.recipe.copy(
                        id = 0L,
                        createdAt = if (item.recipe.createdAt > 0L) item.recipe.createdAt else now,
                        updatedAt = if (item.recipe.updatedAt > 0L) item.recipe.updatedAt else now,
                        sortOrder = nextSortOrder++,
                        sharedBy = item.recipe.sharedBy?.trim()?.takeIf { it.isNotEmpty() }
                    )
                )
                if (item.ingredients.isNotEmpty()) {
                    insertIngredients(item.ingredients.map { it.copy(id = 0L, recipeId = recipeId) })
                }
                if (item.scheduleSteps.isNotEmpty()) {
                    insertScheduleSteps(
                        item.scheduleSteps
                            .sortedBy { it.stepOrder }
                            .mapIndexed { index, step ->
                                step.copy(id = 0L, recipeId = recipeId, stepOrder = index + 1)
                            }
                    )
                }
                appliedCount++
            }
        }

        return appliedCount
    }
}
