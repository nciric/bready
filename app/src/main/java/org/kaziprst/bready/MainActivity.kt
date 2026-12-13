package org.kaziprst.bready

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import org.kaziprst.bready.data.timer.NotificationHelper
import org.kaziprst.bready.ui.BreadyApp
import org.kaziprst.bready.ui.IncomingShareRequest
import org.kaziprst.bready.ui.theme.BreadyTheme

class MainActivity : ComponentActivity() {

    private var timerNavNonce by mutableIntStateOf(0)
    private var incomingShareNonce = 0
    private var incomingShareRequest by mutableStateOf<IncomingShareRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val container = (application as BreadyApplication).container
        setContent {
            BreadyTheme {
                BreadyApp(
                    container = container,
                    timerNavNonce = timerNavNonce,
                    incomingShareRequest = incomingShareRequest,
                    onIncomingShareConsumed = { incomingShareRequest = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_TIMER, false)) {
            timerNavNonce++
        }

        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri != null) {
                    incomingShareRequest = IncomingShareRequest(
                        nonce = ++incomingShareNonce,
                        uri = uri
                    )
                }
            }

            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (streamUri != null || !sharedText.isNullOrBlank()) {
                    incomingShareRequest = IncomingShareRequest(
                        nonce = ++incomingShareNonce,
                        uri = streamUri,
                        rawText = sharedText
                    )
                }
            }
        }
    }
}
