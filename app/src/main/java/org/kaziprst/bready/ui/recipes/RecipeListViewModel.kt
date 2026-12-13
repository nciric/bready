package org.kaziprst.bready.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.kaziprst.bready.data.backup.RecipeBackupSerializer
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.repository.RecipeRepository
import org.kaziprst.bready.domain.BakerMath
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecipeSummaryUiModel(
    val id: Long,
    val name: String,
    val notes: String,
    val totalDoughGrams: Int,
    val totalFlourGrams: Int,
    val ingredientCount: Int,
    val stepCount: Int
)

data class RecipeListUiState(
    val recipes: List<RecipeSummaryUiModel> = emptyList(),
    val isLoading: Boolean = true
)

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

    suspend fun exportRecipesJson(): String {
        val all = repository.getAllRecipes()
        return RecipeBackupSerializer.exportToJson(all)
    }

    suspend fun importRecipesJson(rawJson: String): Int {
        val parsed = RecipeBackupSerializer.importFromJson(rawJson)
        if (parsed.isEmpty()) return 0
        repository.importRecipes(parsed)
        return parsed.size
    }

    private fun RecipeWithDetails.toSummaryUiModel(): RecipeSummaryUiModel {
        val totalDough = BakerMath.baseTotalDoughWeight(ingredients)
        val totalFlour = BakerMath.totalFlourWeight(ingredients)
        return RecipeSummaryUiModel(
            id = recipe.id,
            name = recipe.name,
            notes = recipe.notes,
            totalDoughGrams = kotlin.math.round(totalDough).toInt(),
            totalFlourGrams = kotlin.math.round(totalFlour).toInt(),
            ingredientCount = ingredients.size,
            stepCount = scheduleSteps.size
        )
    }
}
