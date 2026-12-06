package com.buylist.app.share

import android.content.Intent

object ShareIntentParser {
    fun extractSharedPayload(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        return text?.takeIf { it.isNotEmpty() }
    }
}
