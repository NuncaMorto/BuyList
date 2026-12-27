package com.buylist.app.domain

import com.buylist.app.data.ffi.fallbackComputeMonthlyRecurringCostCents
import com.buylist.app.data.ffi.fallbackSimulateBudget
import com.buylist.app.model.BatchPriceRefreshProgress
import com.buylist.app.model.BudgetSimulation
import com.buylist.app.model.BudgetStrategy
import com.buylist.app.model.BuyItem
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.Category
import com.buylist.app.model.LinkPreviewResult
import com.buylist.app.model.MultiStoreSearchResult
import com.buylist.app.model.PriceSnapshot
import com.buylist.app.model.ProductDetails
import com.buylist.app.model.SearchSegment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface BuyListRepository {
    fun observePriorityQueue(): Flow<List<BuyItem>>
    fun observeBoughtRecurringItems(): Flow<List<BuyItem>>
    fun observeBoughtHistory(): Flow<List<BuyItem>>
    fun observeArchivedItems(): Flow<List<BuyItem>> = flowOf(emptyList())
    fun observeCategories(): Flow<List<Category>>
    fun observePriceSnapshots(): Flow<Map<Long, List<PriceSnapshot>>> = flowOf(emptyMap())

    suspend fun ensureDefaultsAndRefreshDueItems(nowEpochMs: Long = System.currentTimeMillis()): Int
    suspend fun createCategory(name: String, iconName: String, colorHex: String): Long
    suspend fun deleteCategory(categoryId: Long)
    suspend fun saveItem(draft: BuyItemDraft, nowEpochMs: Long = System.currentTimeMillis()): Long
    suspend fun deleteItem(itemId: Long)
    suspend fun archiveItem(itemId: Long, nowEpochMs: Long = System.currentTimeMillis()) {}
    suspend fun restoreDeletedItem(item: BuyItem) {}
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
    fun extractAllUrls(rawText: String): List<String> = listOfNotNull(extractSharedUrl(rawText))

    suspend fun refreshPricesBatch(
        items: List<BuyItem>,
        onProgress: (BatchPriceRefreshProgress) -> Unit = {},
        nowEpochMs: Long = System.currentTimeMillis(),
    ): BatchPriceRefreshProgress = BatchPriceRefreshProgress()

    suspend fun importUrlsBatch(
        urls: List<String>,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Int = 0

    fun simulateBudget(
        budgetCents: Long,
        strategy: BudgetStrategy,
        items: List<BuyItem>,
    ): BudgetSimulation = fallbackSimulateBudget(budgetCents, strategy, items)

    fun computeMonthlyRecurringCostCents(items: List<BuyItem>): Long =
        fallbackComputeMonthlyRecurringCostCents(items)

    suspend fun exportBackupJson(nowEpochMs: Long = System.currentTimeMillis()): String = "{}"
    suspend fun importBackupJson(rawJson: String): Result<Int> = Result.success(0)

    suspend fun searchProductsMultiStore(
        query: String,
        segment: SearchSegment = SearchSegment.ALL,
        maxPerStore: Int = 8,
    ): Result<MultiStoreSearchResult> = Result.success(
        MultiStoreSearchResult(
            query = query,
            hits = emptyList(),
            storeStatuses = emptyList(),
        ),
    )

    suspend fun fetchProductDetails(url: String): Result<ProductDetails> =
        Result.failure(UnsupportedOperationException("Not implemented"))
}
