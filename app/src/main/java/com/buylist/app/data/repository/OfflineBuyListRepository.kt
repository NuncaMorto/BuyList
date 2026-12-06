package com.buylist.app.data.repository

import com.buylist.app.data.ffi.CoreBridge
import com.buylist.app.data.local.BuyItemDao
import com.buylist.app.data.local.BuyItemEntity
import com.buylist.app.data.local.CategoryDao
import com.buylist.app.data.local.CategoryEntity
import com.buylist.app.data.local.DefaultCategories
import com.buylist.app.data.local.toModel
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.model.BuyItem
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.Category
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.LinkPreviewResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface TransactionRunner {
    suspend fun <T> run(block: suspend () -> T): T
}

private object DirectTransactionRunner : TransactionRunner {
    override suspend fun <T> run(block: suspend () -> T): T = block()
}

class OfflineBuyListRepository(
    private val buyItemDao: BuyItemDao,
    private val categoryDao: CategoryDao,
    private val coreBridge: CoreBridge,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val transactionRunner: TransactionRunner = DirectTransactionRunner,
) : BuyListRepository {

    override fun observePriorityQueue(): Flow<List<BuyItem>> =
        buyItemDao.observeActiveQueue().map { entities -> entities.map { it.toModel() } }

    override fun observeBoughtRecurringItems(): Flow<List<BuyItem>> =
        buyItemDao.observeBoughtRecurring().map { entities -> entities.map { it.toModel() } }

    override fun observeBoughtHistory(): Flow<List<BuyItem>> =
        buyItemDao.observeBoughtHistory().map { entities -> entities.map { it.toModel() } }

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { entities -> entities.map { it.toModel() } }

    override suspend fun ensureDefaultsAndRefreshDueItems(nowEpochMs: Long): Int =
        withContext(ioDispatcher) {
            transactionRunner.run {
                if (categoryDao.count() == 0) {
                    categoryDao.insertAll(DefaultCategories.all)
                }

                val dueItems = buyItemDao.getBoughtRecurringSnapshot()
                    .filter { item ->
                        coreBridge.isRecurringDue(
                            status = item.status,
                            recurrenceMode = item.recurrenceMode,
                            nextDueAtMs = item.nextDueAt,
                            nowEpochMs = nowEpochMs,
                        )
                    }
                    .sortedBy { it.nextDueAt ?: Long.MAX_VALUE }

                if (dueItems.isEmpty()) {
                    0
                } else {
                    var nextTopRank = (buyItemDao.getMinPriorityRank() ?: 0) - 1
                    for (item in dueItems) {
                        buyItemDao.update(
                            item.copy(
                                status = ItemStatus.ACTIVE,
                                priorityRank = nextTopRank--,
                                nextDueAt = null,
                                updatedAt = nowEpochMs,
                            ),
                        )
                    }
                    dueItems.size
                }
            }
        }

    override suspend fun createCategory(
        name: String,
        iconName: String,
        colorHex: String,
    ): Long = withContext(ioDispatcher) {
        val cleanedName = name.trim()
        require(cleanedName.isNotEmpty()) { "Category name cannot be blank" }
        val cleanedIcon = iconName.trim().ifBlank { "tag" }
        val cleanedColor = colorHex.trim().ifBlank { "#2E7D32" }

        transactionRunner.run {
            val nextSortOrder = (categoryDao.getMaxSortOrder() ?: -1) + 1
            categoryDao.upsert(
                CategoryEntity(
                    name = cleanedName,
                    iconName = cleanedIcon,
                    colorHex = cleanedColor,
                    sortOrder = nextSortOrder,
                ),
            )
        }
    }

    override suspend fun deleteCategory(categoryId: Long) {
        withContext(ioDispatcher) {
            categoryDao.deleteById(categoryId)
        }
    }

    override suspend fun saveItem(draft: BuyItemDraft, nowEpochMs: Long): Long =
        withContext(ioDispatcher) {
            val trimmedTitle = draft.title.trim()
            val trimmedUrl = draft.url.trim()
            val normalizedUrl = if (trimmedUrl.isNotEmpty()) {
                coreBridge.normalizeProductUrl(trimmedUrl) ?: trimmedUrl
            } else {
                ""
            }
            val trimmedStore = draft.storeName.trim()
            val resolvedStoreName = trimmedStore.ifBlank {
                if (normalizedUrl.isNotEmpty()) coreBridge.detectStoreName(normalizedUrl) else ""
            }
            val trimmedImageUrl = draft.imageUrl?.trim()?.takeIf { it.isNotEmpty() }
            val trimmedCurrency = draft.currency.trim().ifBlank { "BRL" }
            val safeQuantity = draft.quantity.coerceIn(1, 999)
            val trimmedNotes = draft.notes?.trim()?.takeIf { it.isNotEmpty() }

            transactionRunner.run {
                val existing = draft.id?.let { buyItemDao.getById(it) }
                if (existing != null) {
                    val updated = existing.copy(
                        title = trimmedTitle,
                        url = normalizedUrl,
                        storeName = resolvedStoreName,
                        imageUrl = trimmedImageUrl,
                        priceCents = draft.priceCents,
                        currency = trimmedCurrency,
                        quantity = safeQuantity,
                        kind = draft.kind,
                        categoryId = draft.categoryId,
                        recurrenceMode = draft.recurrenceMode,
                        recurrenceIntervalDays = draft.recurrenceIntervalDays,
                        notes = trimmedNotes,
                        updatedAt = nowEpochMs,
                    )
                    buyItemDao.update(updated)
                    existing.id
                } else {
                    val nextRank = (buyItemDao.getMaxPriorityRank() ?: -1) + 1
                    val newEntity = BuyItemEntity(
                        id = draft.id ?: 0,
                        title = trimmedTitle,
                        url = normalizedUrl,
                        storeName = resolvedStoreName,
                        imageUrl = trimmedImageUrl,
                        priceCents = draft.priceCents,
                        currency = trimmedCurrency,
                        quantity = safeQuantity,
                        kind = draft.kind,
                        categoryId = draft.categoryId,
                        priorityRank = nextRank,
                        status = ItemStatus.ACTIVE,
                        recurrenceMode = draft.recurrenceMode,
                        recurrenceIntervalDays = draft.recurrenceIntervalDays,
                        notes = trimmedNotes,
                        createdAt = nowEpochMs,
                        updatedAt = nowEpochMs,
                    )
                    buyItemDao.upsert(newEntity)
                }
            }
        }

    override suspend fun deleteItem(itemId: Long) {
        withContext(ioDispatcher) {
            buyItemDao.deleteById(itemId)
        }
    }

    override suspend fun updatePriorityOrder(orderedItemIds: List<Long>) {
        withContext(ioDispatcher) {
            buyItemDao.reorderItems(orderedItemIds)
        }
    }

    override suspend fun markAsBought(itemId: Long, nowEpochMs: Long) {
        withContext(ioDispatcher) {
            transactionRunner.run {
                val item = buyItemDao.getById(itemId) ?: return@run
                val transition = coreBridge.computeOnMarkBought(
                    kind = item.kind,
                    recurrenceMode = item.recurrenceMode,
                    intervalDays = item.recurrenceIntervalDays,
                    nowEpochMs = nowEpochMs,
                )
                buyItemDao.update(
                    item.copy(
                        status = transition.nextStatus,
                        lastBoughtAt = transition.lastBoughtAtMs ?: nowEpochMs,
                        nextDueAt = transition.nextDueAtMs,
                        updatedAt = nowEpochMs,
                    ),
                )
            }
        }
    }

    override suspend fun markRecurringDepleted(
        itemId: Long,
        sendToTop: Boolean,
        nowEpochMs: Long,
    ) {
        withContext(ioDispatcher) {
            transactionRunner.run {
                val item = buyItemDao.getById(itemId) ?: return@run
                val transition = coreBridge.computeOnDepleted(
                    kind = item.kind,
                    recurrenceMode = item.recurrenceMode,
                    nowEpochMs = nowEpochMs,
                )
                val newRank = if (sendToTop) {
                    (buyItemDao.getMinPriorityRank() ?: 0) - 1
                } else {
                    (buyItemDao.getMaxPriorityRank() ?: -1) + 1
                }
                buyItemDao.update(
                    item.copy(
                        status = transition.nextStatus,
                        priorityRank = newRank,
                        nextDueAt = null,
                        updatedAt = nowEpochMs,
                    ),
                )
            }
        }
    }

    override suspend fun restoreBoughtItemToQueue(itemId: Long, nowEpochMs: Long) {
        withContext(ioDispatcher) {
            transactionRunner.run {
                val item = buyItemDao.getById(itemId) ?: return@run
                val bottomRank = (buyItemDao.getMaxPriorityRank() ?: -1) + 1
                buyItemDao.update(
                    item.copy(
                        status = ItemStatus.ACTIVE,
                        priorityRank = bottomRank,
                        nextDueAt = null,
                        updatedAt = nowEpochMs,
                    ),
                )
            }
        }
    }

    override suspend fun fetchLinkPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult> =
        coreBridge.fetchProductPreview(rawUrlOrSharedText)

    override fun extractSharedUrl(sharedText: String?): String? =
        sharedText?.takeIf { it.isNotBlank() }?.let { coreBridge.extractUrlFromSharedText(it) }
}
