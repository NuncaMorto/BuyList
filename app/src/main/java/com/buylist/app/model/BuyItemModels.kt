package com.buylist.app.model

import androidx.compose.runtime.Immutable

enum class ItemKind {
    RECURRING,
    NEED,
    WANT,
}

enum class ItemStatus {
    ACTIVE,
    BOUGHT,
    ARCHIVED,
}

enum class RecurrenceMode {
    NONE,
    INTERVAL_DAYS,
    ON_DEPLETION,
}

@Immutable
data class Category(
    val id: Long,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val sortOrder: Int = 0,
)

@Immutable
data class BuyItem(
    val id: Long = 0,
    val title: String,
    val url: String,
    val storeName: String,
    val imageUrl: String?,
    val priceCents: Long?,
    val targetPriceCents: Long? = null,
    val currency: String = "BRL",
    val quantity: Int = 1,
    val kind: ItemKind,
    val categoryId: Long?,
    val priorityRank: Int,
    val status: ItemStatus = ItemStatus.ACTIVE,
    val recurrenceMode: RecurrenceMode = RecurrenceMode.NONE,
    val recurrenceIntervalDays: Int? = null,
    val lastBoughtAt: Long? = null,
    val nextDueAt: Long? = null,
    val notes: String? = null,
    val isOutOfStock: Boolean = false,
    val lastCheckedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Immutable
data class BuyItemDraft(
    val id: Long? = null,
    val title: String,
    val url: String,
    val storeName: String,
    val imageUrl: String?,
    val priceCents: Long?,
    val targetPriceCents: Long? = null,
    val currency: String = "BRL",
    val quantity: Int = 1,
    val kind: ItemKind = ItemKind.NEED,
    val categoryId: Long? = null,
    val recurrenceMode: RecurrenceMode = RecurrenceMode.NONE,
    val recurrenceIntervalDays: Int? = null,
    val notes: String? = null,
)

@Immutable
data class LinkPreviewResult(
    val normalizedUrl: String,
    val storeName: String,
    val title: String?,
    val imageUrl: String?,
    val priceCents: Long?,
    val currency: String = "BRL",
    val extractionSource: String = "url_only",
    val isPartial: Boolean = true,
    val isOutOfStock: Boolean = false,
)

@Immutable
data class PriceSnapshot(
    val id: Long = 0,
    val itemId: Long,
    val priceCents: Long,
    val currency: String = "BRL",
    val recordedAt: Long,
)

@Immutable
data class BatchPriceRefreshProgress(
    val isRunning: Boolean = false,
    val completed: Int = 0,
    val total: Int = 0,
    val updatedCount: Int = 0,
    val priceDropsCount: Int = 0,
    val targetHitsCount: Int = 0,
    val outOfStockCount: Int = 0,
    val imagesRecoveredCount: Int = 0,
    val failedCount: Int = 0,
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}
