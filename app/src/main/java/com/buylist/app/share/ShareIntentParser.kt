package com.buylist.app.share

import android.content.Intent
import uniffi.buylist_core.extractUrlFromSharedText as ffiExtractUrlFromSharedText

object ShareIntentParser {
    private val urlRegex = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val trailingPunctuation = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'')

    fun extractSharedPayload(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val mimeType = intent.type
        if (mimeType != null && !mimeType.startsWith("text/", ignoreCase = true)) return null

        val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        val extraSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()

        if (extraText.isEmpty() && extraSubject.isEmpty()) return null

        if (extraText.isNotEmpty()) {
            extractUrlSafe(extraText)?.let { return it }
        }
        if (extraSubject.isNotEmpty()) {
            extractUrlSafe(extraSubject)?.let { return it }
        }
        if (extraText.isNotEmpty() && extraSubject.isNotEmpty()) {
            extractUrlSafe("$extraSubject $extraText")?.let { return it }
        }

        return extraText.ifBlank { extraSubject }.takeIf { it.isNotBlank() }
    }

    internal fun extractUrlSafe(
        text: String,
        ffiExtractor: (String) -> String? = ::ffiExtractUrlFromSharedText,
    ): String? {
        val fromFfi = try {
            ffiExtractor(text)?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
        if (fromFfi != null) {
            return fromFfi.trimEnd(*trailingPunctuation)
        }
        return urlRegex.find(text)?.value?.trimEnd(*trailingPunctuation)?.takeIf { it.isNotEmpty() }
    }
}
