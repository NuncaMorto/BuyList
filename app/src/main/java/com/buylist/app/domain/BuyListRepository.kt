package com.buylist.app.domain

import com.buylist.app.model.BuyItem
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.Category
import com.buylist.app.model.LinkPreviewResult
import kotlinx.coroutines.flow.Flow

interface BuyListRepository {
    fun observePriorityQueue(): Flow<List<BuyItem>>
    fun observeBoughtRecurringItems(): Flow<List<BuyItem>>
    fun observeBoughtHistory(): Flow<List<BuyItem>>
    fun observeCategories(): Flow<List<Category>>

    suspend fun ensureDefaultsAndRefreshDueItems(nowEpochMs: Long = System.currentTimeMillis()): Int
    suspend fun createCategory(name: String, iconName: String, colorHex: String): Long
    suspend fun deleteCategory(categoryId: Long)
    suspend fun saveItem(draft: BuyItemDraft, nowEpochMs: Long = System.currentTimeMillis()): Long
    suspend fun deleteItem(itemId: Long)
    suspend fun updatePriorityOrder(orderedItemIds: List<Long>)
    suspend fun markAsBought(itemId: Long, nowEpochMs: Long = System.currentTimeMillis())
    suspend fun markRecurringDepleted(
        itemId: Long,
        sendToTop: Boolean = true,
        nowEpochMs: Long = System.currentTimeMillis(),
    )
    suspend fun restoreBoughtItemToQueue(itemId: Long, nowEpochMs: Long = System.currentTimeMillis())
    suspend fun fetchLinkPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult>
    fun extractSharedUrl(sharedText: String?): String?
}
