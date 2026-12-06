package com.buylist.app.share

import android.content.Intent
import com.buylist.app.ui.util.parsePriceInputToCents
import uniffi.buylist_core.extractUrlFromSharedText as ffiExtractUrlFromSharedText

data class SharedTextHints(
    val url: String?,
    val titleHint: String?,
    val priceCentsHint: Long?,
    val currencyHint: String?,
)

object ShareIntentParser {
    private val urlRegex = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val trailingPunctuation = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'')
    private val priceInTextRegex = Regex(
        """(?i)(?:por\s+)?(R\$|US\$|€|£)\s*(\d{1,3}(?:[.,]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)""",
    )
    private val leadingShareChatterPatterns = listOf(
        Regex("""^(?:[\p{So}\p{Cn}\s]*)acabei\s+de\s+encontrar\s+isso\s+no\s+aliexpress\s*[:!\-–—]*\s*""", RegexOption.IGNORE_CASE),
        Regex("""^(?:[\p{So}\p{Cn}\s]*)olha\s+o\s+que\s+(?:eu\s+)?encontrei\s+n[ao]\s+(?:shopee|mercado\s+livre|amazon|aliexpress)(?:\s+brasil)?\s*[:!\-–—]*\s*""", RegexOption.IGNORE_CASE),
        Regex("""^(?:[\p{So}\p{Cn}\s]*)confira\s+(?:este\s+produto|isso|esta\s+oferta)?\s*(?:n[ao]\s+(?:shopee|mercado\s+livre|amazon|aliexpress)(?:\s+brasil)?)?\s*[:!\-–—]*\s*""", RegexOption.IGNORE_CASE),
        Regex("""^(?:[\p{So}\p{Cn}\s]*)oferta\s+imperd[íi]vel\s+n[ao]\s+(?:shopee|mercado\s+livre|amazon|aliexpress)(?:\s+brasil)?\s*[:!\-–—]*\s*""", RegexOption.IGNORE_CASE),
        Regex("""^(?:[\p{So}\p{Cn}\s]*)(?:veja|d[áa]\s+uma\s+olhada(?:\s+nisso)?)\s*[:!\-–—]*\s*""", RegexOption.IGNORE_CASE),
    )
    private val trailingShareChatterPatterns = listOf(
        Regex("""\s*[-|!:,]?\s*n[ao]\s+(?:shopee(?:\s+brasil)?|aliexpress|amazon(?:\.com\.br)?|mercado\s+livre)\s*[!.]*$""", RegexOption.IGNORE_CASE),
        Regex("""\s*corre\s+antes\s+que\s+acabe[!.]*$""", RegexOption.IGNORE_CASE),
    )
    private val genericStoreNames = setOf(
        "shopee",
        "shopee brasil",
        "aliexpress",
        "aliexpress brasil",
        "amazon",
        "amazon brasil",
        "mercado livre",
        "mercadolivre",
    )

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

    /**
     * Preserves the full shared text (EXTRA_SUBJECT + EXTRA_TEXT) so product title/price
     * hints sent by apps like AliExpress and Shopee are not discarded before preview fetching.
     */
    fun extractSharedRawText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val mimeType = intent.type
        if (mimeType != null && !mimeType.startsWith("text/", ignoreCase = true)) return null

        val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        val extraSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        if (extraText.isEmpty() && extraSubject.isEmpty()) return null

        return when {
            extraSubject.isEmpty() -> extraText
            extraText.isEmpty() -> extraSubject
            extraText.contains(extraSubject, ignoreCase = true) -> extraText
            extraSubject.contains(extraText, ignoreCase = true) -> extraSubject
            else -> "$extraSubject $extraText"
        }.trim().takeIf { it.isNotEmpty() }
    }

    fun extractSharedHints(
        rawText: String,
        ffiExtractor: (String) -> String? = ::ffiExtractUrlFromSharedText,
    ): SharedTextHints {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return SharedTextHints(url = null, titleHint = null, priceCentsHint = null, currencyHint = null)
        }

        val url = extractUrlSafe(trimmed, ffiExtractor)
        var remainder = if (url != null) {
            trimmed.replace(url, " ")
        } else {
            trimmed
        }

        var priceCentsHint: Long? = null
        var currencyHint: String? = null
        val priceMatch = priceInTextRegex.find(remainder)
        if (priceMatch != null) {
            val symbol = priceMatch.groupValues[1]
            val amount = priceMatch.groupValues[2]
            val parsedCents = parsePriceInputToCents(amount)
            if (parsedCents != null && parsedCents > 0L) {
                priceCentsHint = parsedCents
                currencyHint = when {
                    symbol.equals("US$", ignoreCase = true) -> "USD"
                    symbol == "€" -> "EUR"
                    symbol == "£" -> "GBP"
                    else -> "BRL"
                }
                remainder = remainder.removeRange(priceMatch.range)
            }
        }

        var cleaned = remainder.replace(Regex("""\s+"""), " ").trim()
        // Strip common Portuguese/marketplace sharing prefixes repeatedly
        var changed = true
        while (changed && cleaned.isNotEmpty()) {
            changed = false
            for (pattern in leadingShareChatterPatterns) {
                val next = pattern.replaceFirst(cleaned, "").trim()
                if (next != cleaned) {
                    cleaned = next
                    changed = true
                }
            }
            for (pattern in trailingShareChatterPatterns) {
                val next = pattern.replaceFirst(cleaned, "").trim()
                if (next != cleaned) {
                    cleaned = next
                    changed = true
                }
            }
        }

        cleaned = cleaned
            .trimStart(':', '-', '|', '!', '.', ',', '–', '—', ' ')
            .trimEnd(':', '-', '|', '!', '.', ',', '–', '—', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()

        val titleHint = cleaned
            .takeIf { it.length >= 4 }
            ?.takeUnless { it.lowercase() in genericStoreNames }

        return SharedTextHints(
            url = url,
            titleHint = titleHint,
            priceCentsHint = priceCentsHint,
            currencyHint = currencyHint,
        )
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
