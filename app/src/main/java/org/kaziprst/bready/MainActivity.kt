package org.kaziprst.bready

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.kaziprst.bready.data.timer.NotificationHelper
import org.kaziprst.bready.ui.BreadyApp
import org.kaziprst.bready.ui.theme.BreadyTheme

class MainActivity : ComponentActivity() {

    private var timerNavNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_TIMER, false) == true) {
            timerNavNonce++
        }

        val container = (application as BreadyApplication).container
        setContent {
            BreadyTheme {
                BreadyApp(
                    container = container,
                    timerNavNonce = timerNavNonce
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_TIMER, false)) {
            timerNavNonce++
        }
    }
}
