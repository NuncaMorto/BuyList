package com.buylist.app.model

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

data class Category(
    val id: Long,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val sortOrder: Int = 0,
)

data class BuyItem(
    val id: Long = 0,
    val title: String,
    val url: String,
    val storeName: String,
    val imageUrl: String?,
    val priceCents: Long?,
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
    val createdAt: Long,
    val updatedAt: Long,
)

data class BuyItemDraft(
    val id: Long? = null,
    val title: String,
    val url: String,
    val storeName: String,
    val imageUrl: String?,
    val priceCents: Long?,
    val currency: String = "BRL",
    val quantity: Int = 1,
    val kind: ItemKind = ItemKind.NEED,
    val categoryId: Long? = null,
    val recurrenceMode: RecurrenceMode = RecurrenceMode.NONE,
    val recurrenceIntervalDays: Int? = null,
    val notes: String? = null,
)

data class LinkPreviewResult(
    val normalizedUrl: String,
    val storeName: String,
    val title: String?,
    val imageUrl: String?,
    val priceCents: Long?,
    val currency: String = "BRL",
    val extractionSource: String = "url_only",
    val isPartial: Boolean = true,
)
