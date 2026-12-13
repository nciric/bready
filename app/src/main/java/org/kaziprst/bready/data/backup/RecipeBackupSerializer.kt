package org.kaziprst.bready.data.backup

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep

data class SeedRecipeEntry(
    val seedId: String,
    val recipeWithDetails: RecipeWithDetails
)

sealed class RecipeParseResult {
    data class Success(
        val recipes: List<RecipeWithDetails>,
        val sharedBy: String?,
        val sourceAppVersionName: String?,
        val isFromNewerVersion: Boolean
    ) : RecipeParseResult()

    data class UnsupportedFormatVersion(
        val requiredVersion: Int,
        val sourceAppVersionName: String?
    ) : RecipeParseResult()
}

object RecipeBackupSerializer {

    const val CURRENT_FORMAT_VERSION = 1
    const val MIN_SUPPORTED_FORMAT_VERSION = 1

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        coerceInputValues = true
    }

    fun exportToJson(
        recipes: List<RecipeWithDetails>,
        exportedAtMillis: Long = System.currentTimeMillis(),
        sharedBy: String? = null,
        appVersionName: String? = null,
        appVersionCode: Int? = null
    ): String {
        val cleanPayloadSharedBy = sharedBy?.trim()?.takeIf { it.isNotEmpty() }
        val payload = BreadyBackupPayload(
            app = "bready",
            version = CURRENT_FORMAT_VERSION,
            minFormatVersion = MIN_SUPPORTED_FORMAT_VERSION,
            appVersionName = appVersionName?.trim()?.takeIf { it.isNotEmpty() },
            appVersionCode = appVersionCode,
            exportedAtMillis = exportedAtMillis,
            sharedBy = cleanPayloadSharedBy,
            recipes = recipes.map { item ->
                val recipeSharedBy = item.recipe.sharedBy?.trim()?.takeIf { it.isNotEmpty() }
                    ?: cleanPayloadSharedBy
                RecipeBackupDto(
                    name = item.recipe.name,
                    notes = item.recipe.notes,
                    sharedBy = recipeSharedBy,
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

    fun parseShareOrBackup(
        rawJson: String,
        currentAppVersionCode: Int = Int.MAX_VALUE
    ): RecipeParseResult {
        val envelope = json.decodeFromString(BreadyFormatEnvelope.serializer(), rawJson)
        if (envelope.minFormatVersion > CURRENT_FORMAT_VERSION) {
            return RecipeParseResult.UnsupportedFormatVersion(
                requiredVersion = envelope.minFormatVersion,
                sourceAppVersionName = envelope.appVersionName
            )
        }

        val payload = decodeAndUpcast(rawJson, envelope.version)
        val now = System.currentTimeMillis()
        val payloadSharedBy = payload.sharedBy?.trim()?.takeIf { it.isNotEmpty() }
        val mapped = payload.recipes.mapNotNull { dto ->
            mapDtoToRecipeWithDetails(dto, now, fallbackSharedBy = payloadSharedBy)
        }
        val isFromNewerVersion = envelope.version > CURRENT_FORMAT_VERSION ||
            (envelope.appVersionCode != null && envelope.appVersionCode > currentAppVersionCode)

        return RecipeParseResult.Success(
            recipes = mapped,
            sharedBy = payloadSharedBy,
            sourceAppVersionName = envelope.appVersionName?.trim()?.takeIf { it.isNotEmpty() },
            isFromNewerVersion = isFromNewerVersion
        )
    }

    fun importFromJson(rawJson: String): List<RecipeWithDetails> {
        return when (val result = parseShareOrBackup(rawJson)) {
            is RecipeParseResult.Success -> result.recipes
            is RecipeParseResult.UnsupportedFormatVersion ->
                throw IllegalArgumentException(
                    "Unsupported Bready format version ${result.requiredVersion}"
                )
        }
    }

    fun importSeedEntries(rawJson: String): List<SeedRecipeEntry> {
        val payload = json.decodeFromString(BreadyBackupPayload.serializer(), rawJson)
        val now = System.currentTimeMillis()
        val payloadSharedBy = payload.sharedBy?.trim()?.takeIf { it.isNotEmpty() }
        return payload.recipes.mapNotNull { dto ->
            val details = mapDtoToRecipeWithDetails(dto, now, fallbackSharedBy = payloadSharedBy)
                ?: return@mapNotNull null
            val seedId = dto.seedId?.trim().takeUnless { it.isNullOrEmpty() }
                ?: details.recipe.name.lowercase()
            SeedRecipeEntry(seedId = seedId, recipeWithDetails = details)
        }
    }

    /**
     * Entry point for future format upcasters (e.g. v1 -> v2).
     * Additive changes stay on format version 1 and decode directly via defaults.
     */
    private fun decodeAndUpcast(rawJson: String, formatVersion: Int): BreadyBackupPayload {
        return when (formatVersion) {
            else -> json.decodeFromString(BreadyBackupPayload.serializer(), rawJson)
        }
    }

    private fun mapDtoToRecipeWithDetails(
        dto: RecipeBackupDto,
        now: Long,
        fallbackSharedBy: String?
    ): RecipeWithDetails? {
        val cleanName = dto.name.trim()
        if (cleanName.isEmpty()) return null

        val resolvedSharedBy = dto.sharedBy?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackSharedBy
        val recipe = Recipe(
            id = 0L,
            name = cleanName,
            notes = dto.notes,
            createdAt = if (dto.createdAt > 0L) dto.createdAt else now,
            updatedAt = if (dto.updatedAt > 0L) dto.updatedAt else now,
            sharedBy = resolvedSharedBy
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
                    plannedDurationMinutes = step.plannedDurationMinutes.coerceAtLeast(0),
                    notes = step.notes
                )
            }
        return RecipeWithDetails(
            recipe = recipe,
            ingredients = ingredients,
            scheduleSteps = steps
        )
    }
}
