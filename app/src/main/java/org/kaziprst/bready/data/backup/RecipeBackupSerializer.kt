package org.kaziprst.bready.data.backup

import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep
import kotlinx.serialization.json.Json

object RecipeBackupSerializer {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportToJson(
        recipes: List<RecipeWithDetails>,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val payload = BreadyBackupPayload(
            version = 1,
            exportedAtMillis = exportedAtMillis,
            recipes = recipes.map { item ->
                RecipeBackupDto(
                    name = item.recipe.name,
                    notes = item.recipe.notes,
                    createdAt = item.recipe.createdAt,
                    updatedAt = item.recipe.updatedAt,
                    ingredients = item.ingredients.map { ing ->
                        IngredientBackupDto(
                            name = ing.name,
                            weightGrams = ing.weightGrams,
                            isFlour = ing.isFlour
                        )
                    },
                    scheduleSteps = item.orderedSteps.map { step ->
                        ScheduleStepBackupDto(
                            stepOrder = step.stepOrder,
                            stageName = step.stageName,
                            plannedDurationMinutes = step.plannedDurationMinutes,
                            notes = step.notes
                        )
                    }
                )
            }
        )
        return json.encodeToString(BreadyBackupPayload.serializer(), payload)
    }

    fun importFromJson(rawJson: String): List<RecipeWithDetails> {
        val payload = json.decodeFromString(BreadyBackupPayload.serializer(), rawJson)
        val now = System.currentTimeMillis()
        return payload.recipes.mapNotNull { dto ->
            val cleanName = dto.name.trim()
            if (cleanName.isEmpty()) return@mapNotNull null

            val recipe = Recipe(
                id = 0L,
                name = cleanName,
                notes = dto.notes,
                createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
                updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now
            )
            val ingredients = dto.ingredients
                .filter { it.name.isNotBlank() && it.weightGrams >= 0.0 }
                .map { ing ->
                    Ingredient(
                        id = 0L,
                        recipeId = 0L,
                        name = ing.name.trim(),
                        weightGrams = ing.weightGrams,
                        isFlour = ing.isFlour
                    )
                }
            val steps = dto.scheduleSteps
                .filter { it.stageName.isNotBlank() }
                .sortedBy { it.stepOrder }
                .mapIndexed { index, step ->
                    ScheduleStep(
                        id = 0L,
                        recipeId = 0L,
                        stepOrder = index + 1,
                        stageName = step.stageName.trim(),
                        plannedDurationMinutes = step.plannedDurationMinutes.coerceAtLeast(1),
                        notes = step.notes
                    )
                }
            RecipeWithDetails(
                recipe = recipe,
                ingredients = ingredients,
                scheduleSteps = steps
            )
        }
    }
}
