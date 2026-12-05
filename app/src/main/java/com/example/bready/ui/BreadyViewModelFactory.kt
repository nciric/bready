package com.example.bready.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.bready.AppContainer
import com.example.bready.ui.recipes.RecipeDetailViewModel
import com.example.bready.ui.recipes.RecipeEditViewModel
import com.example.bready.ui.recipes.RecipeListViewModel
import com.example.bready.ui.timer.TimerViewModel

class BreadyViewModelFactory(
    private val container: AppContainer,
    private val appContext: Context,
    private val recipeId: Long? = null
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(RecipeListViewModel::class.java) -> {
                RecipeListViewModel(container.recipeRepository) as T
            }
            modelClass.isAssignableFrom(RecipeDetailViewModel::class.java) -> {
                RecipeDetailViewModel(
                    repository = container.recipeRepository,
                    recipeId = requireNotNull(recipeId)
                ) as T
            }
            modelClass.isAssignableFrom(RecipeEditViewModel::class.java) -> {
                RecipeEditViewModel(
                    repository = container.recipeRepository,
                    recipeId = recipeId
                ) as T
            }
            modelClass.isAssignableFrom(TimerViewModel::class.java) -> {
                TimerViewModel(
                    repository = container.recipeRepository,
                    timerPreferences = container.timerPreferences,
                    alarmScheduler = container.timerAlarmScheduler,
                    appContext = appContext
                ) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
