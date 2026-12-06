package com.buylist.app.data.ffi

import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.LinkPreviewResult
import com.buylist.app.model.RecurrenceMode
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

data class RecurrenceTransitionResult(
    val nextStatus: ItemStatus,
    val lastBoughtAtMs: Long?,
    val nextDueAtMs: Long?,
)

interface CoreBridge {
    suspend fun fetchProductPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult>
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
) : CoreBridge {

    override suspend fun fetchProductPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult> =
        withContext(ioDispatcher) {
            runCatching {
                ffiFetchProductPreview(rawUrlOrSharedText).toModel()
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
