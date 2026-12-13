package org.kaziprst.bready.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class BreadyFormatEnvelope(
    val app: String? = null,
    val version: Int = 1,
    val minFormatVersion: Int = 1,
    val appVersionName: String? = null,
    val appVersionCode: Int? = null
)

@Serializable
data class BreadyBackupPayload(
    val app: String = "bready",
    val version: Int = RecipeBackupSerializer.CURRENT_FORMAT_VERSION,
    val minFormatVersion: Int = RecipeBackupSerializer.MIN_SUPPORTED_FORMAT_VERSION,
    val appVersionName: String? = null,
    val appVersionCode: Int? = null,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val sharedBy: String? = null,
    val recipes: List<RecipeBackupDto> = emptyList()
)

@Serializable
data class RecipeBackupDto(
    val seedId: String? = null,
    val name: String,
    val notes: String = "",
    val sharedBy: String? = null,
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
