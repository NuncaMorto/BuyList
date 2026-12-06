package com.buylist.app.data

import android.content.Context
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.model.BuyItem
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.Category
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.LinkPreviewResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import uniffi.buylist_core.detectStoreName
import uniffi.buylist_core.extractUrlFromSharedText

object AppDataGraph {
    fun createRepository(context: Context): BuyListRepository = InMemoryStubRepository()
}

private class InMemoryStubRepository : BuyListRepository {
    private val items = MutableStateFlow<List<BuyItem>>(emptyList())
    private val categories = MutableStateFlow<List<Category>>(emptyList())
    private var nextId = 1L

    override fun observePriorityQueue(): Flow<List<BuyItem>> =
        items.map { list -> list.filter { it.status == ItemStatus.ACTIVE }.sortedBy { it.priorityRank } }

    override fun observeBoughtRecurringItems(): Flow<List<BuyItem>> =
        items.map { list -> list.filter { it.status == ItemStatus.BOUGHT } }

    override fun observeBoughtHistory(): Flow<List<BuyItem>> =
        items.map { list -> list.filter { it.status == ItemStatus.BOUGHT } }

    override fun observeCategories(): Flow<List<Category>> = categories

    override suspend fun ensureDefaultsAndRefreshDueItems(nowEpochMs: Long): Int = 0

    override suspend fun saveItem(draft: BuyItemDraft, nowEpochMs: Long): Long {
        val id = draft.id ?: nextId++
        val item = BuyItem(
            id = id,
            title = draft.title,
            url = draft.url,
            storeName = draft.storeName,
            imageUrl = draft.imageUrl,
            priceCents = draft.priceCents,
            currency = draft.currency,
            kind = draft.kind,
            categoryId = draft.categoryId,
            priorityRank = items.value.size,
            recurrenceMode = draft.recurrenceMode,
            recurrenceIntervalDays = draft.recurrenceIntervalDays,
            notes = draft.notes,
            createdAt = nowEpochMs,
            updatedAt = nowEpochMs,
        )
        items.value = items.value.filterNot { it.id == id } + item
        return id
    }

    override suspend fun deleteItem(itemId: Long) {
        items.value = items.value.filterNot { it.id == itemId }
    }

    override suspend fun updatePriorityOrder(orderedItemIds: List<Long>) {
        val rankMap = orderedItemIds.withIndex().associate { (idx, id) -> id to idx }
        items.value = items.value.map { item ->
            rankMap[item.id]?.let { rank -> item.copy(priorityRank = rank) } ?: item
        }
    }

    override suspend fun markAsBought(itemId: Long, nowEpochMs: Long) {
        items.value = items.value.map { item ->
            if (item.id == itemId) item.copy(status = ItemStatus.BOUGHT, lastBoughtAt = nowEpochMs, updatedAt = nowEpochMs) else item
        }
    }

    override suspend fun markRecurringDepleted(itemId: Long, sendToTop: Boolean, nowEpochMs: Long) {
        items.value = items.value.map { item ->
            if (item.id == itemId) item.copy(status = ItemStatus.ACTIVE, updatedAt = nowEpochMs) else item
        }
    }

    override suspend fun restoreBoughtItemToQueue(itemId: Long, nowEpochMs: Long) {
        items.value = items.value.map { item ->
            if (item.id == itemId) item.copy(status = ItemStatus.ACTIVE, updatedAt = nowEpochMs) else item
        }
    }

    override suspend fun fetchLinkPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult> {
        val url = extractUrlFromSharedText(rawUrlOrSharedText) ?: rawUrlOrSharedText.trim()
        return Result.success(
            LinkPreviewResult(
                normalizedUrl = url,
                storeName = detectStoreName(url),
                title = null,
                imageUrl = null,
                priceCents = null,
            ),
        )
    }

    override fun extractSharedUrl(sharedText: String?): String? =
        sharedText?.let { extractUrlFromSharedText(it) }
}
