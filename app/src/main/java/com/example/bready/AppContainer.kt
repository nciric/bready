package com.example.bready

import android.content.Context
import com.example.bready.data.local.BreadyDatabase
import com.example.bready.data.repository.OfflineRecipeRepository
import com.example.bready.data.repository.RecipeRepository
import com.example.bready.data.timer.TimerAlarmScheduler
import com.example.bready.data.timer.TimerPreferences

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: BreadyDatabase by lazy {
        BreadyDatabase.getInstance(appContext)
    }

    val recipeRepository: RecipeRepository by lazy {
        OfflineRecipeRepository(database.recipeDao())
    }

    val timerPreferences: TimerPreferences by lazy {
        TimerPreferences(appContext)
    }

    val timerAlarmScheduler: TimerAlarmScheduler by lazy {
        TimerAlarmScheduler(appContext)
    }
}
