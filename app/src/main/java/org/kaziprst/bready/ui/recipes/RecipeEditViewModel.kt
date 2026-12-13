package org.kaziprst.bready.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.ScheduleStep
import org.kaziprst.bready.data.repository.RecipeRepository
import org.kaziprst.bready.domain.BakerMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditableIngredient(
    val localKey: Long,
    val name: String = "",
    val weightText: String = "",
    val isFlour: Boolean = false
) {
    val parsedWeight: Double
        get() = weightText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
}

data class EditableScheduleStep(
    val localKey: Long,
    val stageName: String = "",
    val durationText: String = "",
    val notes: String = ""
) {
    val parsedDurationMinutes: Int
        get() = durationText.toIntOrNull()?.coerceAtLeast(0) ?: 0
}

enum class EditValidationError {
    NAME_REQUIRED,
    INGREDIENT_REQUIRED
}

data class RecipeEditUiState(
    val recipeId: Long? = null,
    val name: String = "",
    val notes: String = "",
    val sharedBy: String = "",
    val ingredients: List<EditableIngredient> = emptyList(),
    val steps: List<EditableScheduleStep> = emptyList(),
    val totalFlourWeight: Double = 0.0,
    val totalDoughWeight: Double = 0.0,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val validationError: EditValidationError? = null
) {
    fun bakersPercentageFor(ingredient: EditableIngredient): Double? =
        BakerMath.bakersPercentage(ingredient.parsedWeight, totalFlourWeight)
}

class RecipeEditViewModel(
    private val repository: RecipeRepository,
    private val recipeId: Long?
) : ViewModel() {

    private var nextKey = 1L
    private fun nextLocalKey(): Long = nextKey++

    private val _uiState = MutableStateFlow(
        RecipeEditUiState(
            recipeId = recipeId,
            isLoading = recipeId != null
        )
    )
    val uiState: StateFlow<RecipeEditUiState> = _uiState.asStateFlow()

    private var originalCreatedAt: Long = 0L

    init {
        if (recipeId != null) {
            loadRecipe(recipeId)
        } else {
            _uiState.update {
                recalculate(
                    it.copy(
                        ingredients = listOf(
                            EditableIngredient(localKey = nextLocalKey(), isFlour = true),
                            EditableIngredient(localKey = nextLocalKey(), isFlour = false)
                        ),
                        steps = listOf(
                            EditableScheduleStep(localKey = nextLocalKey(), durationText = "60")
                        )
                    )
                )
            }
        }
    }

    private fun loadRecipe(id: Long) {
        viewModelScope.launch {
            val loaded = repository.getRecipe(id)
            if (loaded == null) {
                _uiState.update { it.copy(isLoading = false) }
                return@launch
            }
            originalCreatedAt = loaded.recipe.createdAt
            _uiState.update {
                recalculate(
                    RecipeEditUiState(
                        recipeId = loaded.recipe.id,
                        name = loaded.recipe.name,
                        notes = loaded.recipe.notes,
                        sharedBy = loaded.recipe.sharedBy.orEmpty(),
                        ingredients = loaded.ingredients.map { ing ->
                            EditableIngredient(
                                localKey = nextLocalKey(),
                                name = ing.name,
                                weightText = formatEditableNumber(ing.weightGrams),
                                isFlour = ing.isFlour
                            )
                        },
                        steps = loaded.orderedSteps.map { step ->
                            EditableScheduleStep(
                                localKey = nextLocalKey(),
                                stageName = step.stageName,
                                durationText = step.plannedDurationMinutes.toString(),
                                notes = step.notes
                            )
                        },
                        isLoading = false
                    )
                )
            }
        }
    }

    fun updateName(name: String) {
        _uiState.update { it.copy(name = name, validationError = null) }
    }

    fun updateNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun updateSharedBy(sharedBy: String) {
        _uiState.update { it.copy(sharedBy = sharedBy) }
    }

    fun addIngredient() {
        _uiState.update { state ->
            recalculate(
                state.copy(
                    ingredients = state.ingredients + EditableIngredient(localKey = nextLocalKey()),
                    validationError = null
                )
            )
        }
    }

    fun removeIngredient(localKey: Long) {
        _uiState.update { state ->
            recalculate(
                state.copy(
                    ingredients = state.ingredients.filterNot { it.localKey == localKey },
                    validationError = null
                )
            )
        }
    }

    fun updateIngredient(
        localKey: Long,
        name: String? = null,
        weightText: String? = null,
        isFlour: Boolean? = null
    ) {
        _uiState.update { state ->
            val updated = state.ingredients.map { item ->
                if (item.localKey == localKey) {
                    item.copy(
                        name = name ?: item.name,
                        weightText = weightText ?: item.weightText,
                        isFlour = isFlour ?: item.isFlour
                    )
                } else {
                    item
                }
            }
            recalculate(state.copy(ingredients = updated, validationError = null))
        }
    }

    fun addStep() {
        _uiState.update { state ->
            state.copy(
                steps = state.steps + EditableScheduleStep(
                    localKey = nextLocalKey(),
                    durationText = "30"
                )
            )
        }
    }

    fun removeStep(localKey: Long) {
        _uiState.update { state ->
            state.copy(steps = state.steps.filterNot { it.localKey == localKey })
        }
    }

    fun moveStep(index: Int, delta: Int) {
        _uiState.update { state ->
            val target = index + delta
            if (index !in state.steps.indices || target !in state.steps.indices) return@update state
            val mutable = state.steps.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            state.copy(steps = mutable)
        }
    }

    fun updateStep(
        localKey: Long,
        stageName: String? = null,
        durationText: String? = null,
        notes: String? = null
    ) {
        _uiState.update { state ->
            state.copy(
                steps = state.steps.map { item ->
                    if (item.localKey == localKey) {
                        item.copy(
                            stageName = stageName ?: item.stageName,
                            durationText = durationText ?: item.durationText,
                            notes = notes ?: item.notes
                        )
                    } else {
                        item
                    }
                }
            )
        }
    }

    fun saveRecipe(onSaved: (Long) -> Unit) {
        val current = _uiState.value
        val trimmedName = current.name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(validationError = EditValidationError.NAME_REQUIRED) }
            return
        }

        val validIngredients = current.ingredients
            .filter { it.name.isNotBlank() && it.parsedWeight > 0.0 }
            .map { ing ->
                Ingredient(
                    id = 0L,
                    recipeId = current.recipeId ?: 0L,
                    name = ing.name.trim(),
                    weightGrams = ing.parsedWeight,
                    isFlour = ing.isFlour
                )
            }

        if (validIngredients.isEmpty()) {
            _uiState.update { it.copy(validationError = EditValidationError.INGREDIENT_REQUIRED) }
            return
        }

        val validSteps = current.steps
            .filter { it.stageName.isNotBlank() }
            .mapIndexed { index, step ->
                ScheduleStep(
                    id = 0L,
                    recipeId = current.recipeId ?: 0L,
                    stepOrder = index + 1,
                    stageName = step.stageName.trim(),
                    plannedDurationMinutes = step.parsedDurationMinutes,
                    notes = step.notes.trim()
                )
            }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val savedId = repository.saveRecipe(
                recipe = Recipe(
                    id = current.recipeId ?: 0L,
                    name = trimmedName,
                    notes = current.notes.trim(),
                    createdAt = if (originalCreatedAt > 0L) originalCreatedAt else now,
                    updatedAt = now,
                    sharedBy = current.sharedBy.trim().takeIf { it.isNotEmpty() }
                ),
                ingredients = validIngredients,
                steps = validSteps
            )
            _uiState.update { it.copy(isSaving = false) }
            onSaved(savedId)
        }
    }

    private fun recalculate(state: RecipeEditUiState): RecipeEditUiState {
        val weightPairs = state.ingredients.map { it.parsedWeight to it.isFlour }
        val totalFlour = BakerMath.totalFlourWeightFromWeights(weightPairs)
        val totalDough = state.ingredients.sumOf { it.parsedWeight }
        return state.copy(
            totalFlourWeight = totalFlour,
            totalDoughWeight = totalDough
        )
    }

    private fun formatEditableNumber(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            value.toString()
        }
    }
}
