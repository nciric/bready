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
    @Query("SELECT * FROM recipes ORDER BY updatedAt DESC, id DESC")
    fun observeAllRecipesWithDetails(): Flow<List<RecipeWithDetails>>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :recipeId")
    fun observeRecipeWithDetails(recipeId: Long): Flow<RecipeWithDetails?>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :recipeId")
    suspend fun getRecipeWithDetails(recipeId: Long): RecipeWithDetails?

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY id ASC")
    suspend fun getAllRecipesWithDetails(): List<RecipeWithDetails>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: Recipe): Long

    @Update
    suspend fun updateRecipe(recipe: Recipe)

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
            insertRecipe(
                recipe.copy(
                    createdAt = if (recipe.createdAt > 0L) recipe.createdAt else now,
                    updatedAt = now
                )
            )
        } else {
            updateRecipe(recipe.copy(updatedAt = now))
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
        for (item in items) {
            val recipeId = insertRecipe(
                item.recipe.copy(
                    id = 0L,
                    createdAt = if (item.recipe.createdAt > 0L) item.recipe.createdAt else now,
                    updatedAt = if (item.recipe.updatedAt > 0L) item.recipe.updatedAt else now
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
}
