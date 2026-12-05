package com.example.bready

import android.app.Application
import com.example.bready.data.timer.NotificationHelper

class BreadyApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureChannel(this)
    }
}
