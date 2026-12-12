package org.kaziprst.bready.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep
import org.kaziprst.bready.data.repository.RecipeRepository
import org.kaziprst.bready.domain.BakerMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.round

data class ScaledIngredientUiModel(
    val id: Long,
    val name: String,
    val baseWeightGrams: Double,
    val scaledWeightGrams: Double,
    val bakersPercentage: Double?,
    val isFlour: Boolean
)

data class RecipeDetailUiState(
    val recipe: RecipeWithDetails? = null,
    val isLoading: Boolean = true,
    val baseTotalDoughWeight: Double = 0.0,
    val totalFlourWeight: Double = 0.0,
    val targetDoughWeightText: String = "",
    val targetDoughWeight: Double = 0.0,
    val scaleFactor: Double = 1.0,
    val scaledIngredients: List<ScaledIngredientUiModel> = emptyList(),
    val steps: List<ScheduleStep> = emptyList()
) {
    val isScaled: Boolean
        get() = abs(scaleFactor - 1.0) > 0.005
}

class RecipeDetailViewModel(
    private val repository: RecipeRepository,
    private val recipeId: Long
) : ViewModel() {

    private val customTargetWeightText = MutableStateFlow<String?>(null)
    private var lastBaseTotalWeight: Double = 0.0

    val uiState: StateFlow<RecipeDetailUiState> = combine(
        repository.observeRecipe(recipeId),
        customTargetWeightText
    ) { details, targetTextOverride ->
        if (details == null) {
            RecipeDetailUiState(recipe = null, isLoading = false)
        } else {
            val baseTotal = BakerMath.baseTotalDoughWeight(details.ingredients)
            lastBaseTotalWeight = baseTotal
            val totalFlour = BakerMath.totalFlourWeight(details.ingredients)
            val resolvedText = targetTextOverride ?: formatTargetInput(baseTotal)
            val parsedTarget = resolvedText.replace(',', '.').toDoubleOrNull()
                ?.coerceAtLeast(0.0)
                ?: baseTotal
            val factor = BakerMath.scaleFactor(parsedTarget, baseTotal)

            val scaledIngredients = details.ingredients.map { ing ->
                val rawScaled = BakerMath.scaledWeight(ing.weightGrams, factor)
                ScaledIngredientUiModel(
                    id = ing.id,
                    name = ing.name,
                    baseWeightGrams = ing.weightGrams,
                    scaledWeightGrams = BakerMath.roundScaledWeight(rawScaled),
                    bakersPercentage = BakerMath.bakersPercentage(ing.weightGrams, totalFlour),
                    isFlour = ing.isFlour
                )
            }

            RecipeDetailUiState(
                recipe = details,
                isLoading = false,
                baseTotalDoughWeight = baseTotal,
                totalFlourWeight = totalFlour,
                targetDoughWeightText = resolvedText,
                targetDoughWeight = parsedTarget,
                scaleFactor = factor,
                scaledIngredients = scaledIngredients,
                steps = details.orderedSteps
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RecipeDetailUiState()
    )

    fun updateTargetDoughWeightText(input: String) {
        customTargetWeightText.value = input
    }

    fun applyMultiplier(multiplier: Double) {
        val base = lastBaseTotalWeight
        if (base <= 0.0) return
        val newTarget = base * multiplier
        customTargetWeightText.value = formatTargetInput(newTarget)
    }

    fun resetToOneX() {
        customTargetWeightText.value = null
    }

    fun cloneRecipe(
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

    fun saveScaledAsNewRecipe(
        newRecipeName: String,
        onSaved: (Long) -> Unit
    ) {
        val current = uiState.value
        val source = current.recipe ?: return
        val now = System.currentTimeMillis()
        val scaledIngredients = current.scaledIngredients.map { item ->
            org.kaziprst.bready.data.local.entity.Ingredient(
                id = 0L,
                recipeId = 0L,
                name = item.name,
                weightGrams = item.scaledWeightGrams,
                isFlour = item.isFlour
            )
        }
        val copiedSteps = source.orderedSteps.map { step ->
            step.copy(id = 0L, recipeId = 0L)
        }
        viewModelScope.launch {
            val newId = repository.saveRecipe(
                recipe = Recipe(
                    id = 0L,
                    name = newRecipeName,
                    notes = source.recipe.notes,
                    createdAt = now,
                    updatedAt = now
                ),
                ingredients = scaledIngredients,
                steps = copiedSteps
            )
            onSaved(newId)
        }
    }

    fun deleteRecipe(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteRecipe(recipeId)
            onDeleted()
        }
    }

    private fun formatTargetInput(weight: Double): String {
        val rounded = round(weight)
        return if (rounded > 0.0 || weight == 0.0) {
            rounded.toInt().toString()
        } else {
            weight.toString()
        }
    }
}
