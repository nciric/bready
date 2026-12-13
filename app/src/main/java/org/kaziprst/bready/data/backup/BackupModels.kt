package org.kaziprst.bready.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class BreadyBackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val recipes: List<RecipeBackupDto> = emptyList()
)

@Serializable
data class RecipeBackupDto(
    val seedId: String? = null,
    val name: String,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val ingredients: List<IngredientBackupDto> = emptyList(),
    val scheduleSteps: List<ScheduleStepBackupDto> = emptyList()
)

@Serializable
data class IngredientBackupDto(
    val name: String,
    val weightGrams: Double,
    val isFlour: Boolean
)

@Serializable
data class ScheduleStepBackupDto(
    val stepOrder: Int,
    val stageName: String,
    val plannedDurationMinutes: Int,
    val notes: String = ""
)
