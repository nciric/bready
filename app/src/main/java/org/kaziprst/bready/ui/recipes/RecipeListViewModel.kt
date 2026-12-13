package org.kaziprst.bready.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.kaziprst.bready.BuildConfig
import org.kaziprst.bready.data.backup.ImportCandidate
import org.kaziprst.bready.data.backup.RecipeBackupSerializer
import org.kaziprst.bready.data.backup.RecipeImportResolver
import org.kaziprst.bready.data.backup.RecipeParseResult
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.repository.RecipeRepository
import org.kaziprst.bready.domain.BakerMath
import org.kaziprst.bready.ui.components.PendingImportSession

data class RecipeSummaryUiModel(
    val id: Long,
    val name: String,
    val notes: String,
    val sharedBy: String?,
    val totalDoughGrams: Int,
    val totalFlourGrams: Int,
    val ingredientCount: Int,
    val stepCount: Int
)

data class RecipeListUiState(
    val recipes: List<RecipeSummaryUiModel> = emptyList(),
    val isLoading: Boolean = true
)

sealed class ImportPreviewLoadResult {
    data class Ready(val session: PendingImportSession) : ImportPreviewLoadResult()
    data object Empty : ImportPreviewLoadResult()
    data class UnsupportedFormat(
        val requiredVersion: Int,
        val sourceAppVersionName: String?
    ) : ImportPreviewLoadResult()
}

class RecipeListViewModel(
    private val repository: RecipeRepository
) : ViewModel() {

    val uiState: StateFlow<RecipeListUiState> = repository.observeAllRecipes()
        .map { list ->
            RecipeListUiState(
                recipes = list.map { item -> item.toSummaryUiModel() },
                isLoading = false
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = RecipeListUiState()
        )

    fun deleteRecipe(recipeId: Long) {
        viewModelScope.launch {
            repository.deleteRecipe(recipeId)
        }
    }

    fun reorderRecipes(orderedRecipeIds: List<Long>) {
        if (orderedRecipeIds.size < 2) return
        viewModelScope.launch {
            repository.updateRecipeOrder(orderedRecipeIds)
        }
    }

    fun cloneRecipe(
        recipeId: Long,
        copiedName: String,
        onCloned: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val newId = repository.cloneRecipe(recipeId, copiedName)
            if (newId != null) {
                onCloned(newId)
            }
        }
    }

    suspend fun getRecipesForSharing(selectedIds: List<Long>): List<RecipeWithDetails> {
        val all = repository.getAllRecipes()
        val selectedSet = selectedIds.toSet()
        return all.filter { it.recipe.id in selectedSet }
    }

    suspend fun exportRecipesJson(): String {
        val all = repository.getAllRecipes()
        return RecipeBackupSerializer.exportToJson(
            recipes = all,
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE
        )
    }

    suspend fun prepareImportPreview(rawJson: String): ImportPreviewLoadResult {
        return when (
            val parsed = RecipeBackupSerializer.parseShareOrBackup(
                rawJson = rawJson,
                currentAppVersionCode = BuildConfig.VERSION_CODE
            )
        ) {
            is RecipeParseResult.UnsupportedFormatVersion -> ImportPreviewLoadResult.UnsupportedFormat(
                requiredVersion = parsed.requiredVersion,
                sourceAppVersionName = parsed.sourceAppVersionName
            )

            is RecipeParseResult.Success -> {
                if (parsed.recipes.isEmpty()) {
                    ImportPreviewLoadResult.Empty
                } else {
                    val existing = repository.getAllRecipes()
                    val candidates = RecipeImportResolver.analyze(
                        incomingRecipes = parsed.recipes,
                        existingRecipes = existing
                    )
                    ImportPreviewLoadResult.Ready(
                        PendingImportSession(
                            candidates = candidates,
                            sourceAppVersionName = parsed.sourceAppVersionName,
                            isFromNewerVersion = parsed.isFromNewerVersion
                        )
                    )
                }
            }
        }
    }

    suspend fun applyImportCandidates(candidates: List<ImportCandidate>): Int {
        val existing = repository.getAllRecipes()
        val plan = RecipeImportResolver.buildOperations(
            candidates = candidates,
            existingRecipes = existing
        )
        if (plan.inserts.isEmpty() && plan.replacements.isEmpty()) return 0
        return repository.applyImportOperations(
            inserts = plan.inserts,
            replacements = plan.replacements
        )
    }

    private fun RecipeWithDetails.toSummaryUiModel(): RecipeSummaryUiModel {
        val totalDough = BakerMath.baseTotalDoughWeight(ingredients)
        val totalFlour = BakerMath.totalFlourWeight(ingredients)
        return RecipeSummaryUiModel(
            id = recipe.id,
            name = recipe.name,
            notes = recipe.notes,
            sharedBy = recipe.sharedBy?.trim()?.takeIf { it.isNotEmpty() },
            totalDoughGrams = kotlin.math.round(totalDough).toInt(),
            totalFlourGrams = kotlin.math.round(totalFlour).toInt(),
            ingredientCount = ingredients.size,
            stepCount = scheduleSteps.size
        )
    }
}
