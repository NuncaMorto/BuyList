package com.buylist.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.buylist.app.share.ShareIntentParser
import com.buylist.app.ui.BuyListAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as BuyListApplication
        if (savedInstanceState == null) {
            ShareIntentParser.extractSharedRawText(intent)?.let { payload ->
                app.sharedLinkHolder.submit(payload)
            }
        }

        setContent {
            BuyListAppRoot(
                repository = app.repository,
                sharedLinkHolder = app.sharedLinkHolder,
                preferencesRepository = app.preferencesRepository,
                updateManager = app.updateManager,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val app = application as BuyListApplication
        ShareIntentParser.extractSharedRawText(intent)?.let { payload ->
            app.sharedLinkHolder.submit(payload)
        }
    }
}
