package com.buylist.app.data.repository

import com.buylist.app.data.backup.BuyListBackupManager
import com.buylist.app.data.backup.BuyListBackupPayload
import com.buylist.app.data.ffi.CoreBridge
import com.buylist.app.data.local.BuyItemDao
import com.buylist.app.data.local.BuyItemEntity
import com.buylist.app.data.local.CategoryDao
import com.buylist.app.data.local.CategoryEntity
import com.buylist.app.data.local.DefaultCategories
import com.buylist.app.data.local.PriceSnapshotDao
import com.buylist.app.data.local.PriceSnapshotEntity
import com.buylist.app.data.local.toModel
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.model.BatchPriceRefreshProgress
import com.buylist.app.model.BudgetSimulation
import com.buylist.app.model.BudgetStrategy
import com.buylist.app.model.BuyItem
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.LinkPreviewResult
import com.buylist.app.model.MultiStoreSearchResult
import com.buylist.app.model.PriceSnapshot
import com.buylist.app.model.ProductDetails
import com.buylist.app.model.SearchSegment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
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
    private val priceSnapshotDao: PriceSnapshotDao? = null,
) : BuyListRepository {

    override fun observePriorityQueue(): Flow<List<BuyItem>> =
        buyItemDao.observeActiveQueue().map { entities -> entities.map { it.toModel() } }

    override fun observeBoughtRecurringItems(): Flow<List<BuyItem>> =
        buyItemDao.observeBoughtRecurring().map { entities -> entities.map { it.toModel() } }

    override fun observeBoughtHistory(): Flow<List<BuyItem>> =
        buyItemDao.observeBoughtHistory().map { entities -> entities.map { it.toModel() } }

    override fun observeArchivedItems(): Flow<List<BuyItem>> =
        buyItemDao.observeArchivedItems().map { entities -> entities.map { it.toModel() } }

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { entities -> entities.map { it.toModel() } }

    override fun observePriceSnapshots(): Flow<Map<Long, List<PriceSnapshot>>> =
        priceSnapshotDao?.observeAll()?.map { list ->
            list.map { it.toModel() }.groupBy { it.itemId }
        } ?: flowOf(emptyMap())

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
                        targetPriceCents = draft.targetPriceCents,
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
                    recordSnapshotIfChanged(
                        itemId = existing.id,
                        priceCents = draft.priceCents,
                        currency = trimmedCurrency,
                        recordedAt = nowEpochMs,
                    )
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
                        targetPriceCents = draft.targetPriceCents,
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
                    val insertedId = buyItemDao.upsert(newEntity)
                    recordSnapshotIfChanged(
                        itemId = insertedId,
                        priceCents = draft.priceCents,
                        currency = trimmedCurrency,
                        recordedAt = nowEpochMs,
                    )
                    insertedId
                }
            }
        }

    override suspend fun deleteItem(itemId: Long) {
        withContext(ioDispatcher) {
            buyItemDao.deleteById(itemId)
        }
    }

    override suspend fun archiveItem(itemId: Long, nowEpochMs: Long) {
        withContext(ioDispatcher) {
            transactionRunner.run {
                val item = buyItemDao.getById(itemId) ?: return@run
                buyItemDao.update(
                    item.copy(
                        status = ItemStatus.ARCHIVED,
                        updatedAt = nowEpochMs,
                    ),
                )
            }
        }
    }

    override suspend fun restoreDeletedItem(item: BuyItem) {
        withContext(ioDispatcher) {
            transactionRunner.run {
                buyItemDao.upsert(
                    BuyItemEntity(
                        id = 0L,
                        title = item.title,
                        url = item.url,
                        storeName = item.storeName,
                        imageUrl = item.imageUrl,
                        priceCents = item.priceCents,
                        targetPriceCents = item.targetPriceCents,
                        currency = item.currency,
                        quantity = item.quantity.coerceIn(1, 999),
                        kind = item.kind,
                        categoryId = item.categoryId,
                        priorityRank = item.priorityRank,
                        status = item.status,
                        recurrenceMode = item.recurrenceMode,
                        recurrenceIntervalDays = item.recurrenceIntervalDays,
                        lastBoughtAt = item.lastBoughtAt,
                        nextDueAt = item.nextDueAt,
                        notes = item.notes,
                        isOutOfStock = item.isOutOfStock,
                        lastCheckedAt = item.lastCheckedAt,
                        createdAt = item.createdAt,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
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

    override fun extractAllUrls(rawText: String): List<String> =
        if (rawText.isBlank()) emptyList() else coreBridge.extractAllUrlsFromText(rawText)

    override suspend fun refreshPricesBatch(
        items: List<BuyItem>,
        onProgress: (BatchPriceRefreshProgress) -> Unit,
        nowEpochMs: Long,
    ): BatchPriceRefreshProgress = withContext(ioDispatcher) {
        val candidates = items.filter { it.url.isNotBlank() }
        if (candidates.isEmpty()) {
            val done = BatchPriceRefreshProgress(isRunning = false)
            onProgress(done)
            return@withContext done
        }

        val semaphore = Semaphore(3)
        val mutex = Mutex()
        var progress = BatchPriceRefreshProgress(isRunning = true, total = candidates.size)
        onProgress(progress)

        coroutineScope {
            candidates.map { item ->
                async {
                    semaphore.withPermit {
                        val preview = coreBridge.fetchProductPreviewFast(item.url).getOrNull()
                        val newPrice = preview?.priceCents?.takeIf { it > 0L }
                        val newImage = preview?.imageUrl?.takeIf { it.isNotBlank() }
                        var updated = false
                        var dropped = false
                        var targetHit = false
                        var becameOutOfStock = false
                        var imageRecovered = false

                        if (preview != null) {
                            val previousPrice = item.priceCents
                            val currentEntity = buyItemDao.getById(item.id)
                            if (currentEntity != null) {
                                val resolvedImage = currentEntity.imageUrl?.takeIf { it.isNotBlank() } ?: newImage
                                if (currentEntity.imageUrl.isNullOrBlank() && !resolvedImage.isNullOrBlank()) {
                                    imageRecovered = true
                                }
                                val hasMeaningfulPayload =
                                    newPrice != null ||
                                        preview.isOutOfStock ||
                                        preview.extractionSource != "url_only"
                                val nextOutOfStock = if (hasMeaningfulPayload) {
                                    preview.isOutOfStock
                                } else {
                                    currentEntity.isOutOfStock
                                }
                                if (!currentEntity.isOutOfStock && nextOutOfStock) {
                                    becameOutOfStock = true
                                }

                                val nextEntity = currentEntity.copy(
                                    priceCents = newPrice ?: currentEntity.priceCents,
                                    currency = if (newPrice != null && preview.currency.isNotBlank()) {
                                        preview.currency
                                    } else {
                                        currentEntity.currency
                                    },
                                    imageUrl = resolvedImage,
                                    isOutOfStock = nextOutOfStock,
                                    lastCheckedAt = nowEpochMs,
                                    updatedAt = if (newPrice != null || imageRecovered || nextOutOfStock != currentEntity.isOutOfStock) {
                                        nowEpochMs
                                    } else {
                                        currentEntity.updatedAt
                                    },
                                )
                                buyItemDao.update(nextEntity)

                                if (newPrice != null) {
                                    recordSnapshotIfChanged(
                                        itemId = item.id,
                                        priceCents = newPrice,
                                        currency = nextEntity.currency,
                                        recordedAt = nowEpochMs,
                                    )
                                    updated = true
                                    if (previousPrice != null && newPrice < previousPrice) {
                                        dropped = true
                                    }
                                    val target = currentEntity.targetPriceCents
                                    if (target != null && newPrice <= target) {
                                        targetHit = true
                                    }
                                } else if (imageRecovered || becameOutOfStock) {
                                    updated = true
                                }
                            }
                        }

                        mutex.withLock {
                            progress = progress.copy(
                                completed = progress.completed + 1,
                                updatedCount = progress.updatedCount + if (updated) 1 else 0,
                                priceDropsCount = progress.priceDropsCount + if (dropped) 1 else 0,
                                targetHitsCount = progress.targetHitsCount + if (targetHit) 1 else 0,
                                outOfStockCount = progress.outOfStockCount + if (becameOutOfStock) 1 else 0,
                                imagesRecoveredCount = progress.imagesRecoveredCount + if (imageRecovered) 1 else 0,
                                failedCount = progress.failedCount + if (!updated && preview == null) 1 else 0,
                            )
                            onProgress(progress)
                        }
                    }
                }
            }.awaitAll()
        }

        val finalProgress = progress.copy(isRunning = false)
        onProgress(finalProgress)
        finalProgress
    }

    override suspend fun importUrlsBatch(
        urls: List<String>,
        onProgress: (completed: Int, total: Int) -> Unit,
        nowEpochMs: Long,
    ): Int = withContext(ioDispatcher) {
        val uniqueUrls = urls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (uniqueUrls.isEmpty()) return@withContext 0

        val semaphore = Semaphore(3)
        val mutex = Mutex()
        var completed = 0
        var importedCount = 0
        onProgress(0, uniqueUrls.size)

        coroutineScope {
            uniqueUrls.map { rawUrl ->
                async {
                    semaphore.withPermit {
                        val preview = coreBridge.fetchProductPreviewFast(rawUrl).getOrNull()
                        val normalized = preview?.normalizedUrl?.ifBlank { rawUrl }
                            ?: coreBridge.normalizeProductUrl(rawUrl)
                            ?: rawUrl
                        val store = preview?.storeName?.ifBlank { coreBridge.detectStoreName(normalized) }
                            ?: coreBridge.detectStoreName(normalized)
                        val title = preview?.title?.takeIf { it.isNotBlank() }
                            ?: store.ifBlank { "Produto importado" }

                        val saved = runCatching {
                            saveItem(
                                draft = BuyItemDraft(
                                    title = title,
                                    url = normalized,
                                    storeName = store,
                                    imageUrl = preview?.imageUrl,
                                    priceCents = preview?.priceCents,
                                    currency = preview?.currency ?: "BRL",
                                    kind = ItemKind.NEED,
                                ),
                                nowEpochMs = nowEpochMs,
                            )
                        }.isSuccess

                        mutex.withLock {
                            completed += 1
                            if (saved) importedCount += 1
                            onProgress(completed, uniqueUrls.size)
                        }
                    }
                }
            }.awaitAll()
        }

        importedCount
    }

    private suspend fun recordSnapshotIfChanged(
        itemId: Long,
        priceCents: Long?,
        currency: String,
        recordedAt: Long,
    ) {
        val dao = priceSnapshotDao ?: return
        val validPrice = priceCents?.takeIf { it > 0L } ?: return
        val latest = dao.getLatestForItem(itemId)
        if (latest == null || latest.priceCents != validPrice) {
            dao.insert(
                PriceSnapshotEntity(
                    itemId = itemId,
                    priceCents = validPrice,
                    currency = currency,
                    recordedAt = recordedAt,
                ),
            )
        }
    }

    override fun simulateBudget(
        budgetCents: Long,
        strategy: BudgetStrategy,
        items: List<BuyItem>,
    ): BudgetSimulation = coreBridge.simulateBudget(budgetCents, strategy, items)

    override fun computeMonthlyRecurringCostCents(items: List<BuyItem>): Long =
        coreBridge.computeMonthlyRecurringCostCents(items)

    override suspend fun exportBackupJson(nowEpochMs: Long): String = withContext(ioDispatcher) {
        val categories = categoryDao.observeAll().first().map { it.toModel() }
        val active = buyItemDao.observeActiveQueue().first().map { it.toModel() }
        val recurring = buyItemDao.observeBoughtRecurring().first().map { it.toModel() }
        val history = buyItemDao.observeBoughtHistory().first().map { it.toModel() }
        val archived = buyItemDao.observeArchivedItems().first().map { it.toModel() }
        val allItems = (active + recurring + history + archived).distinctBy { it.id }
        val snapshots = priceSnapshotDao?.getAllSnapshot()?.map { it.toModel() }.orEmpty()

        BuyListBackupManager.encodeToJson(
            BuyListBackupPayload(
                exportedAtMs = nowEpochMs,
                categories = categories,
                items = allItems,
                priceSnapshots = snapshots,
            ),
        )
    }

    override suspend fun importBackupJson(rawJson: String): Result<Int> = withContext(ioDispatcher) {
        val payload = BuyListBackupManager.decodeFromJson(rawJson).getOrElse {
            return@withContext Result.failure(it)
        }
        runCatching {
            transactionRunner.run {
                val existingCategories = categoryDao.observeAll().first()
                val categoryIdMap = mutableMapOf<Long, Long>()

                payload.categories.forEach { cat ->
                    val existing = existingCategories.firstOrNull {
                        it.name.equals(cat.name, ignoreCase = true)
                    }
                    val targetId = existing?.id ?: categoryDao.upsert(
                        CategoryEntity(
                            name = cat.name,
                            iconName = cat.iconName,
                            colorHex = cat.colorHex,
                            sortOrder = cat.sortOrder,
                        ),
                    )
                    if (cat.id != 0L) {
                        categoryIdMap[cat.id] = targetId
                    }
                }

                val itemIdMap = mutableMapOf<Long, Long>()
                var rank = (buyItemDao.getMaxPriorityRank() ?: -1) + 1
                payload.items.forEach { item ->
                    val mappedCategoryId = item.categoryId?.let { categoryIdMap[it] }
                    val insertedId = buyItemDao.upsert(
                        BuyItemEntity(
                            id = 0L,
                            title = item.title,
                            url = item.url,
                            storeName = item.storeName,
                            imageUrl = item.imageUrl,
                            priceCents = item.priceCents,
                            targetPriceCents = item.targetPriceCents,
                            currency = item.currency,
                            quantity = item.quantity.coerceIn(1, 999),
                            kind = item.kind,
                            categoryId = mappedCategoryId,
                            priorityRank = rank++,
                            status = item.status,
                            recurrenceMode = item.recurrenceMode,
                            recurrenceIntervalDays = item.recurrenceIntervalDays,
                            lastBoughtAt = item.lastBoughtAt,
                            nextDueAt = item.nextDueAt,
                            notes = item.notes,
                            isOutOfStock = item.isOutOfStock,
                            lastCheckedAt = item.lastCheckedAt,
                            createdAt = item.createdAt,
                            updatedAt = item.updatedAt,
                        ),
                    )
                    if (item.id != 0L) {
                        itemIdMap[item.id] = insertedId
                    }
                }

                val dao = priceSnapshotDao
                if (dao != null && payload.priceSnapshots.isNotEmpty()) {
                    val mappedSnapshots = payload.priceSnapshots.mapNotNull { snap ->
                        val newItemId = itemIdMap[snap.itemId] ?: return@mapNotNull null
                        PriceSnapshotEntity(
                            itemId = newItemId,
                            priceCents = snap.priceCents,
                            currency = snap.currency,
                            recordedAt = snap.recordedAt,
                        )
                    }
                    if (mappedSnapshots.isNotEmpty()) {
                        dao.insertAll(mappedSnapshots)
                    }
                }

                payload.items.size
            }
        }
    }

    override suspend fun searchProductsMultiStore(
        query: String,
        segment: SearchSegment,
        maxPerStore: Int,
    ): Result<MultiStoreSearchResult> = coreBridge.searchProductsMultiStore(
        query = query,
        segment = segment,
        maxPerStore = maxPerStore,
    )

    override suspend fun fetchProductDetails(url: String): Result<ProductDetails> =
        coreBridge.fetchProductDetails(url)
}
