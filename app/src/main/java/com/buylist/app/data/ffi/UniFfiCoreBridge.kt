package com.buylist.app.data.ffi

import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.LinkPreviewResult
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.share.ShareIntentParser
import com.buylist.app.share.SharedTextHints
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.buylist_core.ItemKind as FfiItemKind
import uniffi.buylist_core.ItemStatus as FfiItemStatus
import uniffi.buylist_core.ProductPreview as FfiProductPreview
import uniffi.buylist_core.RecurrenceMode as FfiRecurrenceMode
import uniffi.buylist_core.RecurrenceTransition as FfiRecurrenceTransition
import uniffi.buylist_core.computeOnDepleted as ffiComputeOnDepleted
import uniffi.buylist_core.computeOnMarkBought as ffiComputeOnMarkBought
import uniffi.buylist_core.detectStoreName as ffiDetectStoreName
import uniffi.buylist_core.extractUrlFromSharedText as ffiExtractUrlFromSharedText
import uniffi.buylist_core.fetchProductPreview as ffiFetchProductPreview
import uniffi.buylist_core.isRecurringDue as ffiIsRecurringDue
import uniffi.buylist_core.normalizeProductUrl as ffiNormalizeProductUrl
import uniffi.buylist_core.parseProductHtml as ffiParseProductHtml

data class RecurrenceTransitionResult(
    val nextStatus: ItemStatus,
    val lastBoughtAtMs: Long?,
    val nextDueAtMs: Long?,
)

interface CoreBridge {
    suspend fun fetchProductPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult>
    suspend fun parseProductHtml(url: String, html: String): Result<LinkPreviewResult>
    fun extractUrlFromSharedText(sharedText: String): String?
    fun normalizeProductUrl(rawInput: String): String?
    fun detectStoreName(url: String): String
    fun computeOnMarkBought(
        kind: ItemKind,
        recurrenceMode: RecurrenceMode,
        intervalDays: Int?,
        nowEpochMs: Long,
    ): RecurrenceTransitionResult
    fun computeOnDepleted(
        kind: ItemKind,
        recurrenceMode: RecurrenceMode,
        nowEpochMs: Long,
    ): RecurrenceTransitionResult
    fun isRecurringDue(
        status: ItemStatus,
        recurrenceMode: RecurrenceMode,
        nextDueAtMs: Long?,
        nowEpochMs: Long,
    ): Boolean
}

class UniFfiCoreBridge(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val fallbackHtmlFetcher: PageHtmlFallbackFetcher? = null,
) : CoreBridge {

    override suspend fun fetchProductPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult> =
        withContext(ioDispatcher) {
            val hints = ShareIntentParser.extractSharedHints(rawUrlOrSharedText) { text ->
                ffiExtractUrlFromSharedText(text)
            }
            val normalizedInput = runCatching { ffiNormalizeProductUrl(rawUrlOrSharedText) }.getOrNull()

            val layer1Result = runCatching {
                ffiFetchProductPreview(rawUrlOrSharedText).toModel()
            }

            var current = layer1Result.getOrNull()
            val targetUrlForFallback = current?.normalizedUrl?.takeIf { it.isNotBlank() }
                ?: normalizedInput

            if (fallbackHtmlFetcher != null &&
                targetUrlForFallback != null &&
                !isLoopbackUrl(targetUrlForFallback) &&
                (current == null || needsWebViewFallback(current))
            ) {
                val snapshot = runCatching {
                    fallbackHtmlFetcher.fetchRenderedPage(targetUrlForFallback)
                }.getOrNull()

                if (snapshot != null && snapshot.finalUrl.isNotBlank()) {
                    val layer2 = runCatching {
                        ffiParseProductHtml(snapshot.finalUrl, snapshot.html).toModel()
                    }.getOrNull()
                    if (layer2 != null) {
                        current = if (current == null) {
                            layer2
                        } else {
                            mergePreviews(primary = current, secondary = layer2)
                        }
                    }
                }
            }

            if (current != null) {
                Result.success(applySharedTextHints(current, hints))
            } else {
                layer1Result
            }
        }

    override suspend fun parseProductHtml(url: String, html: String): Result<LinkPreviewResult> =
        withContext(ioDispatcher) {
            runCatching {
                ffiParseProductHtml(url, html).toModel()
            }
        }

    override fun extractUrlFromSharedText(sharedText: String): String? =
        ffiExtractUrlFromSharedText(sharedText)

    override fun normalizeProductUrl(rawInput: String): String? =
        runCatching { ffiNormalizeProductUrl(rawInput) }.getOrNull()

    override fun detectStoreName(url: String): String =
        ffiDetectStoreName(url)

    override fun computeOnMarkBought(
        kind: ItemKind,
        recurrenceMode: RecurrenceMode,
        intervalDays: Int?,
        nowEpochMs: Long,
    ): RecurrenceTransitionResult {
        val unsignedInterval = intervalDays?.also {
            require(it >= 0) { "intervalDays must be non-negative" }
        }?.toUInt()
        return ffiComputeOnMarkBought(
            kind = kind.toFfi(),
            recurrenceMode = recurrenceMode.toFfi(),
            intervalDays = unsignedInterval,
            nowEpochMs = nowEpochMs,
        ).toModel()
    }

    override fun computeOnDepleted(
        kind: ItemKind,
        recurrenceMode: RecurrenceMode,
        nowEpochMs: Long,
    ): RecurrenceTransitionResult =
        ffiComputeOnDepleted(
            kind = kind.toFfi(),
            recurrenceMode = recurrenceMode.toFfi(),
            nowEpochMs = nowEpochMs,
        ).toModel()

    override fun isRecurringDue(
        status: ItemStatus,
        recurrenceMode: RecurrenceMode,
        nextDueAtMs: Long?,
        nowEpochMs: Long,
    ): Boolean =
        ffiIsRecurringDue(
            status = status.toFfi(),
            recurrenceMode = recurrenceMode.toFfi(),
            nextDueAtMs = nextDueAtMs,
            nowEpochMs = nowEpochMs,
        )
}

internal fun ItemKind.toFfi(): FfiItemKind = when (this) {
    ItemKind.RECURRING -> FfiItemKind.RECURRING
    ItemKind.NEED -> FfiItemKind.NEED
    ItemKind.WANT -> FfiItemKind.WANT
}

internal fun ItemStatus.toFfi(): FfiItemStatus = when (this) {
    ItemStatus.ACTIVE -> FfiItemStatus.ACTIVE
    ItemStatus.BOUGHT -> FfiItemStatus.BOUGHT
    ItemStatus.ARCHIVED -> FfiItemStatus.ARCHIVED
}

internal fun FfiItemStatus.toModel(): ItemStatus = when (this) {
    FfiItemStatus.ACTIVE -> ItemStatus.ACTIVE
    FfiItemStatus.BOUGHT -> ItemStatus.BOUGHT
    FfiItemStatus.ARCHIVED -> ItemStatus.ARCHIVED
}

internal fun RecurrenceMode.toFfi(): FfiRecurrenceMode = when (this) {
    RecurrenceMode.NONE -> FfiRecurrenceMode.NONE
    RecurrenceMode.INTERVAL_DAYS -> FfiRecurrenceMode.INTERVAL_DAYS
    RecurrenceMode.ON_DEPLETION -> FfiRecurrenceMode.ON_DEPLETION
}

internal fun FfiProductPreview.toModel(): LinkPreviewResult =
    LinkPreviewResult(
        normalizedUrl = normalizedUrl,
        storeName = storeName,
        title = title,
        imageUrl = imageUrl,
        priceCents = priceCents,
        currency = currency,
        extractionSource = extractionSource,
        isPartial = isPartial,
    )

internal fun FfiRecurrenceTransition.toModel(): RecurrenceTransitionResult =
    RecurrenceTransitionResult(
        nextStatus = nextStatus.toModel(),
        lastBoughtAtMs = lastBoughtAtMs,
        nextDueAtMs = nextDueAtMs,
    )

internal fun needsWebViewFallback(preview: LinkPreviewResult): Boolean =
    preview.title.isNullOrBlank() ||
        preview.imageUrl.isNullOrBlank() ||
        preview.priceCents == null

internal fun mergePreviews(
    primary: LinkPreviewResult,
    secondary: LinkPreviewResult,
): LinkPreviewResult {
    val primaryIsShort = isShortenerUrl(primary.normalizedUrl)
    val secondaryIsShort = isShortenerUrl(secondary.normalizedUrl)

    val resolvedUrl = if (primaryIsShort && !secondaryIsShort) {
        secondary.normalizedUrl
    } else {
        primary.normalizedUrl.ifBlank { secondary.normalizedUrl }
    }
    val resolvedStore = if (primaryIsShort && !secondaryIsShort) {
        secondary.storeName.ifBlank { primary.storeName }
    } else {
        primary.storeName.ifBlank { secondary.storeName }
    }

    val title = primary.title?.takeIf { it.isNotBlank() } ?: secondary.title?.takeIf { it.isNotBlank() }
    val imageUrl = primary.imageUrl?.takeIf { it.isNotBlank() } ?: secondary.imageUrl?.takeIf { it.isNotBlank() }
    val priceCents = primary.priceCents ?: secondary.priceCents
    val currency = when {
        primary.priceCents != null -> primary.currency
        secondary.priceCents != null -> secondary.currency
        else -> primary.currency.ifBlank { secondary.currency }
    }.ifBlank { "BRL" }

    val extractionSource = when {
        primary.extractionSource != "url_only" &&
            !primary.title.isNullOrBlank() &&
            primary.priceCents != null -> primary.extractionSource
        secondary.extractionSource != "url_only" -> "webview_${secondary.extractionSource}"
        else -> primary.extractionSource
    }
    val isPartial = title.isNullOrBlank() || priceCents == null

    return LinkPreviewResult(
        normalizedUrl = resolvedUrl,
        storeName = resolvedStore,
        title = title,
        imageUrl = imageUrl,
        priceCents = priceCents,
        currency = currency,
        extractionSource = extractionSource,
        isPartial = isPartial,
    )
}

internal fun applySharedTextHints(
    preview: LinkPreviewResult,
    hints: SharedTextHints,
): LinkPreviewResult {
    val title = preview.title?.takeIf { it.isNotBlank() } ?: hints.titleHint
    val priceCents = preview.priceCents ?: hints.priceCentsHint
    val currency = when {
        preview.priceCents != null -> preview.currency
        hints.priceCentsHint != null && !hints.currencyHint.isNullOrBlank() -> hints.currencyHint
        else -> preview.currency
    }.ifBlank { "BRL" }

    val extractionSource = if (preview.extractionSource == "url_only" && (title != null || priceCents != null)) {
        "share_text_hint"
    } else {
        preview.extractionSource
    }

    return preview.copy(
        title = title,
        priceCents = priceCents,
        currency = currency,
        extractionSource = extractionSource,
        isPartial = title.isNullOrBlank() || priceCents == null,
    )
}

private fun isLoopbackUrl(url: String): Boolean {
    val host = url.substringAfter("://", "")
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore(':')
        .lowercase()
    return host == "127.0.0.1" || host == "localhost" || host == "[::1]" || host == "::1"
}

private fun isShortenerUrl(url: String): Boolean {
    val host = url.substringAfter("://", "")
        .substringBefore('/')
        .substringBefore('?')
        .lowercase()
    return host == "s.shopee.com.br" ||
        host == "shp.ee" ||
        host.endsWith(".shp.ee") ||
        host == "a.aliexpress.com" ||
        host == "s.click.aliexpress.com" ||
        host == "amzn.to" ||
        host == "a.co" ||
        host == "meli.la"
}
