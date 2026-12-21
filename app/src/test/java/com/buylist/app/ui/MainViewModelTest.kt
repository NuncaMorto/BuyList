package com.buylist.app.ui

import com.buylist.app.data.preferences.ColorSchemeMode
import com.buylist.app.data.preferences.InMemoryAppPreferencesRepository
import com.buylist.app.data.preferences.StoreDisplayMode
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder
import com.buylist.app.model.BatchPriceRefreshProgress
import com.buylist.app.model.BuyItem
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.LinkPreviewResult
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.ui.state.StockSubTab
import com.buylist.app.ui.state.UiEffect
import com.buylist.app.ui.util.computeRecurrenceProgress
import com.buylist.app.ui.util.formatPrice
import com.buylist.app.ui.util.parsePriceInputToCents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun filteringByKindAndCategoryUpdatesVisibleItemsAndSubtotal() = runTest {
        val repo = FakeBuyListRepository(
            initialCategories = listOf(
                Category(id = 1L, name = "Casa", iconName = "home", colorHex = "#2E7D32"),
                Category(id = 2L, name = "Tech", iconName = "devices", colorHex = "#1565C0"),
            ),
            initialItems = listOf(
                sampleItem(id = 1L, title = "Café", priceCents = 3500L, kind = ItemKind.RECURRING, categoryId = 1L, rank = 0),
                sampleItem(id = 2L, title = "SSD 1TB", priceCents = 42000L, kind = ItemKind.NEED, categoryId = 2L, rank = 1),
                sampleItem(id = 3L, title = "Mousepad", priceCents = null, kind = ItemKind.WANT, categoryId = 2L, rank = 2),
                sampleItem(id = 4L, title = "Lâmpada", priceCents = 4500L, kind = ItemKind.NEED, categoryId = 1L, rank = 3),
            ),
        )
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        // Unfiltered
        assertEquals(4, viewModel.uiState.value.totalVisibleCount)
        assertEquals(3, viewModel.uiState.value.pricedItemCount)
        assertEquals(50000L, viewModel.uiState.value.filteredSubtotalCents)

        // Filter by NEED
        viewModel.selectKindFilter(ItemKind.NEED)
        advanceUntilIdle()
        assertEquals(listOf(2L, 4L), viewModel.uiState.value.visibleQueueItems.map { it.id })
        assertEquals(46500L, viewModel.uiState.value.filteredSubtotalCents)
        assertEquals(2, viewModel.uiState.value.pricedItemCount)

        // Filter by NEED + Category "Casa" (1L)
        viewModel.selectCategoryFilter(1L)
        advanceUntilIdle()
        assertEquals(listOf(4L), viewModel.uiState.value.visibleQueueItems.map { it.id })
        assertEquals(4500L, viewModel.uiState.value.filteredSubtotalCents)

        // Filter by Category "Tech" (2L) + all kinds
        viewModel.selectKindFilter(null)
        viewModel.selectCategoryFilter(2L)
        advanceUntilIdle()
        assertEquals(listOf(2L, 3L), viewModel.uiState.value.visibleQueueItems.map { it.id })
        assertEquals(42000L, viewModel.uiState.value.filteredSubtotalCents)
        assertEquals(1, viewModel.uiState.value.pricedItemCount)
        assertEquals(2, viewModel.uiState.value.totalVisibleCount)
    }

    @Test
    fun quantityMultipliesSubtotalAndPersistsViaSheet() = runTest {
        val repo = FakeBuyListRepository(
            initialItems = listOf(
                sampleItem(id = 1L, title = "Lâmpada", priceCents = 2500L, kind = ItemKind.NEED, rank = 0).copy(quantity = 3),
                sampleItem(id = 2L, title = "Cabo", priceCents = 1000L, currency = "USD", kind = ItemKind.WANT, rank = 1).copy(quantity = 2),
            ),
        )
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(7500L, viewModel.uiState.value.financialSummary.primaryBrlCents)
        assertEquals(2000L, viewModel.uiState.value.financialSummary.foreignTotals.single().totalCents)

        viewModel.openAddSheet()
        viewModel.onSheetTitleChanged("Filtro de Café")
        viewModel.onSheetPriceInputChanged("12,50")
        viewModel.onSheetQuantityChanged(4)
        viewModel.saveSheetItem()
        advanceUntilIdle()

        val saved = viewModel.uiState.value.visibleQueueItems.first { it.title == "Filtro de Café" }
        assertEquals(4, saved.quantity)
        assertEquals(12500L, viewModel.uiState.value.financialSummary.primaryBrlCents)
    }

    @Test
    fun themeModeAndHideQueueTotalPersistInPreferences() = runTest {
        val repo = FakeBuyListRepository()
        val prefs = InMemoryAppPreferencesRepository()
        val viewModel = MainViewModel(repo, SharedLinkHolder(), preferencesRepository = prefs)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(ColorSchemeMode.STATIC_EMERALD, viewModel.uiState.value.colorSchemeMode)
        assertFalse(viewModel.uiState.value.hideQueueTotal)

        viewModel.setColorSchemeMode(ColorSchemeMode.SYSTEM_DYNAMIC)
        viewModel.toggleHideQueueTotal()
        advanceUntilIdle()

        assertEquals(ColorSchemeMode.SYSTEM_DYNAMIC, viewModel.uiState.value.colorSchemeMode)
        assertTrue(viewModel.uiState.value.hideQueueTotal)
        assertEquals(ColorSchemeMode.SYSTEM_DYNAMIC, prefs.preferences.value.colorSchemeMode)
        assertTrue(prefs.preferences.value.hideQueueTotal)
    }

    @Test
    fun storeDisplayModeAutoCheckAndArchiveDeleteUndoFlow() = runTest {
        val prefs = InMemoryAppPreferencesRepository()
        val item1 = sampleItem(
            id = 10L,
            title = "Mousepad XXL",
            priceCents = 7990L,
            kind = ItemKind.WANT,
            categoryId = null,
            rank = 0,
        ).copy(url = "https://shopee.com.br/mousepad-i.1.2")
        val repo = FakeBuyListRepository(initialItems = listOf(item1))
        repo.batchRefreshResultToReturn = BatchPriceRefreshProgress(
            isRunning = false,
            completed = 1,
            total = 1,
            updatedCount = 1,
            outOfStockCount = 1,
        )

        val viewModel = MainViewModel(repo, SharedLinkHolder(), preferencesRepository = prefs)
        val effects = mutableListOf<UiEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects.add(it) } }
        advanceUntilIdle()

        // New themes & preferences
        viewModel.setColorSchemeMode(ColorSchemeMode.STATIC_OCEAN)
        viewModel.setStoreDisplayMode(StoreDisplayMode.BORDER_HIGHLIGHT)
        viewModel.setAutoCheckIntervalMinutes(30)
        advanceUntilIdle()

        assertEquals(ColorSchemeMode.STATIC_OCEAN, viewModel.uiState.value.colorSchemeMode)
        assertEquals(StoreDisplayMode.BORDER_HIGHLIGHT, viewModel.uiState.value.storeDisplayMode)
        assertEquals(30, viewModel.uiState.value.autoCheckIntervalMinutes)

        // Auto-check triggers once and respects cooldown on immediate retry
        viewModel.triggerAutoCheckIfStale(force = false, nowEpochMs = 1_000_000L)
        advanceUntilIdle()
        assertEquals(1, repo.batchRefreshCalls)
        assertTrue(
            effects.filterIsInstance<UiEffect.ShowSnackbar>().any { it.message.contains("esgotou") },
        )

        viewModel.triggerAutoCheckIfStale(force = false, nowEpochMs = 1_060_000L)
        advanceUntilIdle()
        assertEquals(1, repo.batchRefreshCalls)

        viewModel.triggerAutoCheckIfStale(force = true, nowEpochMs = 1_060_000L)
        advanceUntilIdle()
        assertEquals(2, repo.batchRefreshCalls)

        // Archive & undo restore
        viewModel.archiveItem(item1)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.visibleQueueItems.size)
        assertEquals(1, viewModel.uiState.value.archivedItems.size)

        viewModel.restoreBoughtItemById(item1.id)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.visibleQueueItems.size)
        assertEquals(0, viewModel.uiState.value.archivedItems.size)

        // Delete & undo restore
        viewModel.deleteItemFromQueue(item1)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.visibleQueueItems.size)

        viewModel.restoreDeletedItem(item1)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.visibleQueueItems.size)
    }

    @Test
    fun customCategoryCreateAndDeleteUpdatesCategoriesAndClearsSelectedFilter() = runTest {
        val repo = FakeBuyListRepository(
            initialCategories = listOf(
                Category(id = 1L, name = "Mercado", iconName = "shopping_cart", colorHex = "#2E7D32"),
            ),
        )
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.createCategory(name = "Pets", iconName = "pets", colorHex = "#EF6C00")
        advanceUntilIdle()

        val pets = viewModel.uiState.value.categories.firstOrNull { it.name == "Pets" }
        assertNotNull(pets)

        viewModel.selectCategoryFilter(pets!!.id)
        advanceUntilIdle()
        assertEquals(pets.id, viewModel.uiState.value.selectedCategoryId)

        viewModel.deleteCategory(pets)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.selectedCategoryId)
        assertTrue(viewModel.uiState.value.categories.none { it.id == pets.id })
    }

    @Test
    fun multiCurrencyFinancialSummarySeparatesBrlAndForeignAndComputesKindBreakdown() = runTest {
        val repo = FakeBuyListRepository(
            initialItems = listOf(
                sampleItem(id = 1L, title = "Café", priceCents = 3500L, currency = "BRL", kind = ItemKind.RECURRING, rank = 0),
                sampleItem(id = 2L, title = "Teclado", priceCents = 25000L, currency = "BRL", kind = ItemKind.NEED, rank = 1),
                sampleItem(id = 3L, title = "Keycaps", priceCents = 4999L, currency = "USD", kind = ItemKind.WANT, rank = 2),
                sampleItem(id = 4L, title = "Cabo", priceCents = 1500L, currency = "USD", kind = ItemKind.NEED, rank = 3),
                sampleItem(id = 5L, title = "Livro", priceCents = 2000L, currency = "EUR", kind = ItemKind.WANT, rank = 4),
                sampleItem(id = 6L, title = "Sem preço", priceCents = null, currency = "BRL", kind = ItemKind.WANT, rank = 5),
            ),
        )
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val summary = viewModel.uiState.value.financialSummary
        assertEquals(28500L, summary.primaryBrlCents)
        assertEquals(5, summary.pricedItemCount)
        assertEquals(6, summary.totalVisibleCount)

        assertEquals(2, summary.foreignTotals.size)
        val eurTotal = summary.foreignTotals.first { it.currency == "EUR" }
        assertEquals(2000L, eurTotal.totalCents)
        assertEquals(1, eurTotal.itemCount)

        val usdTotal = summary.foreignTotals.first { it.currency == "USD" }
        assertEquals(6499L, usdTotal.totalCents)
        assertEquals(2, usdTotal.itemCount)

        val recurringBreakdown = summary.kindBreakdowns.first { it.kind == ItemKind.RECURRING }
        assertEquals(1, recurringBreakdown.count)
        assertEquals(3500L, recurringBreakdown.brlCents)

        val needBreakdown = summary.kindBreakdowns.first { it.kind == ItemKind.NEED }
        assertEquals(2, needBreakdown.count)
        assertEquals(25000L, needBreakdown.brlCents)

        val wantBreakdown = summary.kindBreakdowns.first { it.kind == ItemKind.WANT }
        assertEquals(3, wantBreakdown.count)
        assertEquals(0L, wantBreakdown.brlCents)
    }

    @Test
    fun dragAndDropReorderPersistsUpdatedIdOrder() = runTest {
        val repo = FakeBuyListRepository(
            initialItems = listOf(
                sampleItem(id = 10L, title = "Item A", priceCents = 1000L, kind = ItemKind.NEED, categoryId = 1L, rank = 0),
                sampleItem(id = 20L, title = "Item B", priceCents = 2000L, kind = ItemKind.WANT, categoryId = 1L, rank = 1),
                sampleItem(id = 30L, title = "Item C", priceCents = 3000L, kind = ItemKind.NEED, categoryId = 1L, rank = 2),
            ),
        )
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        // Optimistic move: move index 2 (Item C) to index 0
        viewModel.onMoveQueueItem(fromIndex = 2, toIndex = 0)
        advanceUntilIdle()
        assertEquals(listOf(30L, 10L, 20L), viewModel.uiState.value.visibleQueueItems.map { it.id })
        assertNull(repo.lastPersistedOrder)

        // Commit reorder persists to repository
        viewModel.onCommitQueueReorder()
        advanceUntilIdle()
        assertEquals(listOf(30L, 10L, 20L), repo.lastPersistedOrder)
        assertEquals(listOf(30L, 10L, 20L), viewModel.uiState.value.visibleQueueItems.map { it.id })
    }

    @Test
    fun dragAndDropWhileFilteredPreservesNonVisibleItemSlots() = runTest {
        val repo = FakeBuyListRepository(
            initialItems = listOf(
                sampleItem(id = 1L, title = "A", priceCents = 1000L, kind = ItemKind.NEED, categoryId = 1L, rank = 0),
                sampleItem(id = 2L, title = "B", priceCents = 1000L, kind = ItemKind.WANT, categoryId = 1L, rank = 1),
                sampleItem(id = 3L, title = "C", priceCents = 1000L, kind = ItemKind.NEED, categoryId = 1L, rank = 2),
            ),
        )
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectKindFilter(ItemKind.NEED)
        advanceUntilIdle()
        assertEquals(listOf(1L, 3L), viewModel.uiState.value.visibleQueueItems.map { it.id })

        // Swap the two visible NEED items (1L and 3L) while WANT item (2L) stays in slot 1
        viewModel.onMoveQueueItem(fromIndex = 0, toIndex = 1)
        viewModel.onCommitQueueReorder()
        advanceUntilIdle()

        assertEquals(listOf(3L, 2L, 1L), repo.lastPersistedOrder)
    }

    @Test
    fun sharedLinkOpensSheetFetchesPreviewPreFillsAndSavesItem() = runTest {
        val repo = FakeBuyListRepository().apply {
            previewResultProvider = {
                Result.success(
                    LinkPreviewResult(
                        normalizedUrl = "https://www.amazon.com.br/dp/B09XYZ",
                        storeName = "Amazon",
                        title = "Kindle Paperwhite 16GB",
                        imageUrl = "https://images.example.com/kindle.jpg",
                        priceCents = 79990L,
                        currency = "BRL",
                        extractionSource = "json_ld",
                        isPartial = false,
                    ),
                )
            }
        }
        val sharedLinkHolder = SharedLinkHolder()
        val viewModel = MainViewModel(repo, sharedLinkHolder)
        val effects = mutableListOf<UiEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects.add(it) } }
        advanceUntilIdle()

        sharedLinkHolder.submit("Olha esse produto https://www.amazon.com.br/dp/B09XYZ")
        advanceUntilIdle()

        assertNull(sharedLinkHolder.pendingSharedText.value)
        assertEquals(1, repo.fetchPreviewCalls.size)

        val sheet = viewModel.uiState.value.sheetState
        assertNotNull(sheet)
        assertFalse(sheet!!.isFetchingPreview)
        assertEquals("https://www.amazon.com.br/dp/B09XYZ", sheet.url)
        assertEquals("Kindle Paperwhite 16GB", sheet.title)
        assertEquals("Amazon", sheet.storeName)
        assertEquals("https://images.example.com/kindle.jpg", sheet.imageUrl)
        assertEquals("799,90", sheet.priceInput)

        // Save the item
        viewModel.saveSheetItem()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.sheetState)
        assertEquals(1, viewModel.uiState.value.visibleQueueItems.size)
        val saved = viewModel.uiState.value.visibleQueueItems.first()
        assertEquals("Kindle Paperwhite 16GB", saved.title)
        assertEquals("Amazon", saved.storeName)
        assertEquals(79990L, saved.priceCents)
        assertTrue(effects.any { it is UiEffect.ShowSnackbar && it.message.contains("salvo") })
    }

    @Test
    fun repastingSecondUrlOverwritesPreviousPreviewFields() = runTest {
        val repo = FakeBuyListRepository().apply {
            previewResultProvider = { raw ->
                if (raw.contains("first-store")) {
                    Result.success(
                        LinkPreviewResult(
                            normalizedUrl = "https://first-store.com/item-1",
                            storeName = "First Store",
                            title = "Produto Um",
                            imageUrl = "https://img.example.com/1.jpg",
                            priceCents = 10000L,
                            currency = "BRL",
                            isPartial = false,
                        ),
                    )
                } else {
                    Result.success(
                        LinkPreviewResult(
                            normalizedUrl = "https://second-store.com/item-2",
                            storeName = "Second Store",
                            title = "Produto Dois",
                            imageUrl = "https://img.example.com/2.jpg",
                            priceCents = 4999L,
                            currency = "USD",
                            isPartial = false,
                        ),
                    )
                }
            }
        }
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.openAddSheet()
        viewModel.onSheetUrlChanged("https://first-store.com/item-1")
        advanceTimeBy(500L)
        advanceUntilIdle()

        val firstSheet = viewModel.uiState.value.sheetState!!
        assertEquals("Produto Um", firstSheet.title)
        assertEquals("First Store", firstSheet.storeName)
        assertEquals("100,00", firstSheet.priceInput)
        assertEquals("BRL", firstSheet.currency)

        // Paste a second URL -> should overwrite all fields provided by the new preview
        viewModel.onSheetUrlChanged("https://second-store.com/item-2")
        advanceTimeBy(500L)
        advanceUntilIdle()

        val secondSheet = viewModel.uiState.value.sheetState!!
        assertEquals("Produto Dois", secondSheet.title)
        assertEquals("Second Store", secondSheet.storeName)
        assertEquals("https://img.example.com/2.jpg", secondSheet.imageUrl)
        assertEquals("49,99", secondSheet.priceInput)
        assertEquals("USD", secondSheet.currency)
    }

    @Test
    fun recurringItemsBoughtAndMarkedDepletedEmitEffectsAndReturnToTopOfQueue() = runTest {
        val repo = FakeBuyListRepository(
            initialItems = listOf(
                sampleItem(
                    id = 1L,
                    title = "Sabão em Pó",
                    priceCents = 2490L,
                    kind = ItemKind.RECURRING,
                    recurrenceMode = RecurrenceMode.ON_DEPLETION,
                    rank = 0,
                ),
                sampleItem(
                    id = 2L,
                    title = "Filtro de Água",
                    priceCents = 8900L,
                    kind = ItemKind.RECURRING,
                    recurrenceMode = RecurrenceMode.INTERVAL_DAYS,
                    recurrenceIntervalDays = 60,
                    rank = 1,
                ),
                sampleItem(
                    id = 3L,
                    title = "Cabo USB-C",
                    priceCents = 3990L,
                    kind = ItemKind.NEED,
                    rank = 2,
                ),
            ),
        )
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        val effects = mutableListOf<UiEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects.add(it) } }
        advanceUntilIdle()

        val soap = viewModel.uiState.value.visibleQueueItems.first { it.id == 1L }
        val filter = viewModel.uiState.value.visibleQueueItems.first { it.id == 2L }
        val cable = viewModel.uiState.value.visibleQueueItems.first { it.id == 3L }

        // Mark both recurring items as bought
        viewModel.markItemBought(soap)
        advanceUntilIdle()
        val soapEffect = effects.last() as UiEffect.ShowSnackbar
        assertTrue(soapEffect.message.contains("Acabou"))

        viewModel.markItemBought(filter)
        advanceUntilIdle()
        val filterEffect = effects.last() as UiEffect.ShowSnackbar
        assertTrue(filterEffect.message.contains("60 dias"))

        // Mark non-recurring item as bought -> emits undoable snackbar effect
        viewModel.markItemBought(cable)
        advanceUntilIdle()
        val cableEffect = effects.last() as UiEffect.ShowSnackbar
        assertEquals("Desfazer", cableEffect.actionLabel)
        assertEquals(3L, cableEffect.undoRestoreItemId)

        // Undo restore brings cable back
        viewModel.restoreBoughtItemById(3L)
        advanceUntilIdle()

        assertEquals(listOf(3L), viewModel.uiState.value.visibleQueueItems.map { it.id })
        assertEquals(setOf(1L, 2L), viewModel.uiState.value.boughtRecurringItems.map { it.id }.toSet())

        // Stock subtab switching
        viewModel.selectStockSubTab(StockSubTab.HISTORY)
        advanceUntilIdle()
        assertEquals(StockSubTab.HISTORY, viewModel.uiState.value.stockSubTab)

        // Tap "Acabou" on ON_DEPLETION item -> returns to top of queue
        val stockedSoap = viewModel.uiState.value.boughtRecurringItems.first { it.id == 1L }
        viewModel.markRecurringDepleted(stockedSoap)
        advanceUntilIdle()

        assertEquals(listOf(1L, 3L), viewModel.uiState.value.visibleQueueItems.map { it.id })
        assertEquals(listOf(2L), viewModel.uiState.value.boughtRecurringItems.map { it.id })

        // Tap "Acabou" on INTERVAL_DAYS item -> returns to top of queue
        val stockedFilter = viewModel.uiState.value.boughtRecurringItems.first { it.id == 2L }
        viewModel.markRecurringDepleted(stockedFilter)
        advanceUntilIdle()

        assertEquals(listOf(2L, 1L, 3L), viewModel.uiState.value.visibleQueueItems.map { it.id })
        assertTrue(viewModel.uiState.value.boughtRecurringItems.isEmpty())
    }

    @Test
    fun formattersHandleBrlUsdAndNullPricesCorrectly() {
        assertEquals("R$ 1.299,90", formatPrice(129990L, "BRL"))
        assertEquals("US$ 49,99", formatPrice(4999L, "USD"))
        assertEquals("Sem preço", formatPrice(null, "BRL"))

        assertEquals(12990L, parsePriceInputToCents("129,90"))
        assertEquals(129990L, parsePriceInputToCents("1.299,90"))
        assertEquals(12990L, parsePriceInputToCents("129.90"))
        assertEquals(129990L, parsePriceInputToCents("1,299.90"))
        assertEquals(5000L, parsePriceInputToCents("50"))
        assertEquals(4990L, parsePriceInputToCents("R$ 49,90"))
        assertNull(parsePriceInputToCents(""))
        assertNull(parsePriceInputToCents("abc"))
    }

    @Test
    fun computeRecurrenceProgressReturnsClampedFractionForIntervalItemsOnly() {
        val dayMs = 86_400_000L
        val boughtAt = 1_700_000_000_000L
        val dueAt = boughtAt + 30L * dayMs

        // Mid-cycle (15 of 30 days elapsed)
        val mid = computeRecurrenceProgress(
            mode = RecurrenceMode.INTERVAL_DAYS,
            intervalDays = 30,
            lastBoughtAt = boughtAt,
            nextDueAt = dueAt,
            nowEpochMs = boughtAt + 15L * dayMs,
        )
        assertNotNull(mid)
        assertEquals(0.5f, mid!!, 0.001f)

        // Overdue -> clamped to 1.0f
        val overdue = computeRecurrenceProgress(
            mode = RecurrenceMode.INTERVAL_DAYS,
            intervalDays = 30,
            lastBoughtAt = boughtAt,
            nextDueAt = dueAt,
            nowEpochMs = dueAt + 5L * dayMs,
        )
        assertEquals(1.0f, overdue!!, 0.001f)

        // Before start -> clamped to 0.0f
        val beforeStart = computeRecurrenceProgress(
            mode = RecurrenceMode.INTERVAL_DAYS,
            intervalDays = 30,
            lastBoughtAt = boughtAt,
            nextDueAt = dueAt,
            nowEpochMs = boughtAt - dayMs,
        )
        assertEquals(0.0f, beforeStart!!, 0.001f)

        // ON_DEPLETION returns null
        assertNull(
            computeRecurrenceProgress(
                mode = RecurrenceMode.ON_DEPLETION,
                intervalDays = null,
                lastBoughtAt = boughtAt,
                nextDueAt = null,
                nowEpochMs = boughtAt + 5L * dayMs,
            ),
        )
    }

    private fun sampleItem(
        id: Long,
        title: String,
        priceCents: Long?,
        kind: ItemKind,
        currency: String = "BRL",
        categoryId: Long? = null,
        rank: Int,
        recurrenceMode: RecurrenceMode = RecurrenceMode.NONE,
        recurrenceIntervalDays: Int? = null,
    ): BuyItem = BuyItem(
        id = id,
        title = title,
        url = "https://example.com/$id",
        storeName = "Loja Teste",
        imageUrl = null,
        priceCents = priceCents,
        currency = currency,
        kind = kind,
        categoryId = categoryId,
        priorityRank = rank,
        status = ItemStatus.ACTIVE,
        recurrenceMode = recurrenceMode,
        recurrenceIntervalDays = recurrenceIntervalDays,
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L,
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

private class FakeBuyListRepository(
    initialItems: List<BuyItem> = emptyList(),
    initialCategories: List<Category> = emptyList(),
) : BuyListRepository {

    private val itemsFlow = MutableStateFlow(initialItems)
    private val categoriesFlow = MutableStateFlow(initialCategories)
    private var nextId: Long = (initialItems.maxOfOrNull { it.id } ?: 0L) + 1L

    var refreshedDueCountToReturn: Int = 0
    var lastPersistedOrder: List<Long>? = null
    val fetchPreviewCalls = mutableListOf<String>()
    var previewResultProvider: (String) -> Result<LinkPreviewResult> = { raw ->
        Result.success(
            LinkPreviewResult(
                normalizedUrl = raw.trim(),
                storeName = "Loja",
                title = "Produto",
                imageUrl = null,
                priceCents = null,
            ),
        )
    }

    override fun observePriorityQueue(): Flow<List<BuyItem>> = itemsFlow.map { items ->
        items.filter { it.status == ItemStatus.ACTIVE }.sortedBy { it.priorityRank }
    }

    override fun observeBoughtRecurringItems(): Flow<List<BuyItem>> = itemsFlow.map { items ->
        items.filter { it.status == ItemStatus.BOUGHT && it.kind == ItemKind.RECURRING }
            .sortedByDescending { it.lastBoughtAt ?: 0L }
    }

    override fun observeBoughtHistory(): Flow<List<BuyItem>> = itemsFlow.map { items ->
        items.filter { it.status == ItemStatus.BOUGHT && it.kind != ItemKind.RECURRING }
            .sortedByDescending { it.lastBoughtAt ?: 0L }
    }

    override fun observeArchivedItems(): Flow<List<BuyItem>> = itemsFlow.map { items ->
        items.filter { it.status == ItemStatus.ARCHIVED }
            .sortedByDescending { it.updatedAt }
    }

    override fun observeCategories(): Flow<List<Category>> = categoriesFlow

    override suspend fun ensureDefaultsAndRefreshDueItems(nowEpochMs: Long): Int = refreshedDueCountToReturn

    override suspend fun createCategory(name: String, iconName: String, colorHex: String): Long {
        val current = categoriesFlow.value.toMutableList()
        val id = (current.maxOfOrNull { it.id } ?: 0L) + 1L
        val nextSortOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
        current.add(
            Category(
                id = id,
                name = name.trim(),
                iconName = iconName,
                colorHex = colorHex,
                sortOrder = nextSortOrder,
            ),
        )
        categoriesFlow.value = current
        return id
    }

    override suspend fun deleteCategory(categoryId: Long) {
        categoriesFlow.value = categoriesFlow.value.filterNot { it.id == categoryId }
        itemsFlow.value = itemsFlow.value.map { item ->
            if (item.categoryId == categoryId) item.copy(categoryId = null) else item
        }
    }

    override suspend fun saveItem(draft: BuyItemDraft, nowEpochMs: Long): Long {
        val current = itemsFlow.value.toMutableList()
        val existingIdx = draft.id?.let { id -> current.indexOfFirst { it.id == id } } ?: -1
        return if (existingIdx >= 0) {
            val old = current[existingIdx]
            current[existingIdx] = old.copy(
                title = draft.title,
                url = draft.url,
                storeName = draft.storeName,
                imageUrl = draft.imageUrl,
                priceCents = draft.priceCents,
                currency = draft.currency,
                quantity = draft.quantity.coerceIn(1, 999),
                kind = draft.kind,
                categoryId = draft.categoryId,
                recurrenceMode = draft.recurrenceMode,
                recurrenceIntervalDays = draft.recurrenceIntervalDays,
                notes = draft.notes,
                updatedAt = nowEpochMs,
            )
            itemsFlow.value = current
            old.id
        } else {
            val id = nextId++
            val maxRank = current.filter { it.status == ItemStatus.ACTIVE }.maxOfOrNull { it.priorityRank } ?: -1
            current.add(
                BuyItem(
                    id = id,
                    title = draft.title,
                    url = draft.url,
                    storeName = draft.storeName,
                    imageUrl = draft.imageUrl,
                    priceCents = draft.priceCents,
                    currency = draft.currency,
                    quantity = draft.quantity.coerceIn(1, 999),
                    kind = draft.kind,
                    categoryId = draft.categoryId,
                    priorityRank = maxRank + 1,
                    status = ItemStatus.ACTIVE,
                    recurrenceMode = draft.recurrenceMode,
                    recurrenceIntervalDays = draft.recurrenceIntervalDays,
                    notes = draft.notes,
                    createdAt = nowEpochMs,
                    updatedAt = nowEpochMs,
                ),
            )
            itemsFlow.value = current
            id
        }
    }

    override suspend fun deleteItem(itemId: Long) {
        itemsFlow.value = itemsFlow.value.filterNot { it.id == itemId }
    }

    override suspend fun archiveItem(itemId: Long, nowEpochMs: Long) {
        itemsFlow.value = itemsFlow.value.map { item ->
            if (item.id == itemId) {
                item.copy(status = ItemStatus.ARCHIVED, updatedAt = nowEpochMs)
            } else {
                item
            }
        }
    }

    override suspend fun restoreDeletedItem(item: BuyItem) {
        itemsFlow.value = itemsFlow.value + item
    }

    var batchRefreshCalls: Int = 0
    var batchRefreshResultToReturn: BatchPriceRefreshProgress = BatchPriceRefreshProgress()

    override suspend fun refreshPricesBatch(
        items: List<BuyItem>,
        onProgress: (BatchPriceRefreshProgress) -> Unit,
        nowEpochMs: Long,
    ): BatchPriceRefreshProgress {
        batchRefreshCalls += 1
        onProgress(batchRefreshResultToReturn)
        return batchRefreshResultToReturn
    }

    override suspend fun updatePriorityOrder(orderedItemIds: List<Long>) {
        lastPersistedOrder = orderedItemIds
        val rankById = orderedItemIds.withIndex().associate { (index, id) -> id to index }
        itemsFlow.value = itemsFlow.value.map { item ->
            val newRank = rankById[item.id]
            if (newRank != null) item.copy(priorityRank = newRank) else item
        }
    }

    override suspend fun markAsBought(itemId: Long, nowEpochMs: Long) {
        itemsFlow.value = itemsFlow.value.map { item ->
            if (item.id == itemId) {
                val nextDue = if (
                    item.kind == ItemKind.RECURRING &&
                    item.recurrenceMode == RecurrenceMode.INTERVAL_DAYS &&
                    item.recurrenceIntervalDays != null
                ) {
                    nowEpochMs + item.recurrenceIntervalDays * 86_400_000L
                } else {
                    null
                }
                item.copy(
                    status = ItemStatus.BOUGHT,
                    lastBoughtAt = nowEpochMs,
                    nextDueAt = nextDue,
                    updatedAt = nowEpochMs,
                )
            } else {
                item
            }
        }
    }

    override suspend fun markRecurringDepleted(itemId: Long, sendToTop: Boolean, nowEpochMs: Long) {
        val current = itemsFlow.value
        val minRank = current.filter { it.status == ItemStatus.ACTIVE }.minOfOrNull { it.priorityRank } ?: 0
        val maxRank = current.filter { it.status == ItemStatus.ACTIVE }.maxOfOrNull { it.priorityRank } ?: -1
        itemsFlow.value = current.map { item ->
            if (item.id == itemId) {
                item.copy(
                    status = ItemStatus.ACTIVE,
                    priorityRank = if (sendToTop) minRank - 1 else maxRank + 1,
                    nextDueAt = null,
                    updatedAt = nowEpochMs,
                )
            } else {
                item
            }
        }
    }

    override suspend fun restoreBoughtItemToQueue(itemId: Long, nowEpochMs: Long) {
        val maxRank = itemsFlow.value.filter { it.status == ItemStatus.ACTIVE }.maxOfOrNull { it.priorityRank } ?: -1
        itemsFlow.value = itemsFlow.value.map { item ->
            if (item.id == itemId) {
                item.copy(
                    status = ItemStatus.ACTIVE,
                    priorityRank = maxRank + 1,
                    updatedAt = nowEpochMs,
                )
            } else {
                item
            }
        }
    }

    override suspend fun fetchLinkPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult> {
        fetchPreviewCalls.add(rawUrlOrSharedText)
        return previewResultProvider(rawUrlOrSharedText)
    }

    override fun extractSharedUrl(sharedText: String?): String? {
        if (sharedText.isNullOrBlank()) return null
        val match = Regex("""https?://\S+""").find(sharedText)
        return match?.value
    }
}
