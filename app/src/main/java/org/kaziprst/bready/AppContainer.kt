package org.kaziprst.bready

import android.content.Context
import org.kaziprst.bready.data.backup.SharePreferences
import org.kaziprst.bready.data.local.BreadyDatabase
import org.kaziprst.bready.data.repository.OfflineRecipeRepository
import org.kaziprst.bready.data.repository.RecipeRepository
import org.kaziprst.bready.data.settings.SettingsRepository
import org.kaziprst.bready.data.timer.TimerAlarmScheduler
import org.kaziprst.bready.data.timer.TimerPreferences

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

    val sharePreferences: SharePreferences by lazy {
        SharePreferences(appContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext, sharePreferences)
    }
}
