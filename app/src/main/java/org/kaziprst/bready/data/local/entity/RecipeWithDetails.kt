package org.kaziprst.bready.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class RecipeWithDetails(
    @Embedded
    val recipe: Recipe,
    @Relation(
        parentColumn = "id",
        entityColumn = "recipeId"
    )
    val ingredients: List<Ingredient>,
    @Relation(
        parentColumn = "id",
        entityColumn = "recipeId"
    )
    val scheduleSteps: List<ScheduleStep>
) {
    val orderedSteps: List<ScheduleStep>
        get() = scheduleSteps.sortedBy { it.stepOrder }
}
