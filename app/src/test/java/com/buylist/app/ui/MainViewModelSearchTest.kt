package com.buylist.app.ui

import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder
import com.buylist.app.model.BuyItem
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.LinkPreviewResult
import com.buylist.app.model.MultiStoreSearchResult
import com.buylist.app.model.ProductDetails
import com.buylist.app.model.ProductSpec
import com.buylist.app.model.ProductVariantOption
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.model.SearchProductHit
import com.buylist.app.model.SearchSegment
import com.buylist.app.model.SearchSortMode
import com.buylist.app.model.StoreSearchStatus
import com.buylist.app.model.formatSearchItemNotes
import com.buylist.app.ui.state.UiEffect
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelSearchTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun multiStoreSearchUpdatesResultsStatusesAndRecentQueries() = runTest {
        val repo = SearchFakeRepository().apply {
            searchProvider = { query, segment, _ ->
                Result.success(
                    MultiStoreSearchResult(
                        query = query,
                        hits = listOf(
                            sampleHit(
                                id = "1",
                                title = "Short Treino ${segment.name}",
                                url = "https://www.cea.com.br/short-1",
                                storeName = "C&A",
                                priceCents = 8990L,
                            ),
                            sampleHit(
                                id = "2",
                                title = "Short Corrida UA",
                                url = "https://www.underarmour.com.br/short-2",
                                storeName = "Under Armour",
                                priceCents = 14990L,
                            ),
                        ),
                        storeStatuses = listOf(
                            StoreSearchStatus("C&A", "cea", 1, ok = true),
                            StoreSearchStatus("Under Armour", "underarmour", 1, ok = true),
                            StoreSearchStatus("Amazon", "amazon", 0, ok = false, errorHint = "Timeout"),
                        ),
                    ),
                )
            }
        }
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.updateProductSearchQuery("short academia")
        viewModel.executeProductSearch()
        advanceUntilIdle()

        val search = viewModel.uiState.value.productSearch
        assertFalse(search.isSearching)
        assertNull(search.errorMessage)
        assertEquals("short academia", search.lastSearchedQuery)
        assertEquals(2, search.hits.size)
        assertEquals(2, search.successfulStoreCount)
        assertEquals(listOf("Amazon"), search.failedStoreNames)
        assertEquals(listOf("short academia"), search.recentQueries)

        // Changing segment with an active query automatically triggers a new search
        viewModel.selectProductSearchSegment(SearchSegment.FASHION_SPORTS)
        advanceUntilIdle()
        assertEquals(2, repo.searchCalls.size)
        assertEquals(SearchSegment.FASHION_SPORTS, repo.searchCalls.last().second)

        // Deduplicates and caps recentQueries at 8
        for (i in 1..10) {
            viewModel.executeProductSearch("termo $i")
            advanceUntilIdle()
        }
        viewModel.executeProductSearch("TERMO 5")
        advanceUntilIdle()
        val recent = viewModel.uiState.value.productSearch.recentQueries
        assertEquals(8, recent.size)
        assertEquals("TERMO 5", recent.first())
        assertEquals(1, recent.count { it.equals("termo 5", ignoreCase = true) })
    }

    @Test
    fun localFiltersByStoreSizeAndSortOrderWorkWithoutNetworkCalls() = runTest {
        val hits = listOf(
            sampleHit(
                id = "a",
                title = "Camiseta A",
                url = "https://www.cea.com.br/a",
                storeName = "C&A",
                priceCents = 12000L,
                availableSizes = listOf("G", "GG"),
            ),
            sampleHit(
                id = "b",
                title = "Camiseta B",
                url = "https://www.hering.com.br/b",
                storeName = "Hering",
                priceCents = 6990L,
                availableSizes = listOf("P", "M", "G"),
            ),
            sampleHit(
                id = "c",
                title = "Camiseta C",
                url = "https://www.cea.com.br/c",
                storeName = "C&A",
                priceCents = null,
                availableSizes = listOf("M"),
            ),
        )
        val repo = SearchFakeRepository().apply {
            searchProvider = { q, _, _ ->
                Result.success(MultiStoreSearchResult(q, hits, emptyList()))
            }
        }
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.executeProductSearch("camiseta")
        advanceUntilIdle()
        assertEquals(1, repo.searchCalls.size)

        val initial = viewModel.uiState.value.productSearch
        assertEquals(listOf("C&A" to 2, "Hering" to 1), initial.storeFilterCounts)
        assertEquals(listOf("P", "M", "G", "GG"), initial.availableSizeFilters)

        // Filter by store couples availableSizeFilters
        viewModel.selectSearchStoreFilter("C&A")
        advanceUntilIdle()
        assertEquals(listOf("a", "c"), viewModel.uiState.value.productSearch.filteredHits.map { it.id })
        assertEquals(listOf("M", "G", "GG"), viewModel.uiState.value.productSearch.availableSizeFilters)

        // Selecting a size that isn't available in the active store clears the store filter automatically
        viewModel.selectSearchSizeFilter("P")
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.productSearch.selectedStoreFilter)
        assertEquals(listOf("b"), viewModel.uiState.value.productSearch.filteredHits.map { it.id })
        assertEquals(listOf("Hering" to 1), viewModel.uiState.value.productSearch.storeFilterCounts)

        // Toggle P off clears size filter
        viewModel.selectSearchSizeFilter("P")
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.productSearch.filteredHits.size)

        // Filter by size + sort ascending (null price last) + coupled storeFilterCounts
        viewModel.selectSearchSizeFilter("G")
        viewModel.selectSearchSortMode(SearchSortMode.PRICE_ASC)
        advanceUntilIdle()
        assertEquals(listOf("b", "a"), viewModel.uiState.value.productSearch.filteredHits.map { it.id })
        assertEquals(listOf("C&A" to 1, "Hering" to 1), viewModel.uiState.value.productSearch.storeFilterCounts)

        // Clear filters + sort descending (null price last)
        viewModel.clearProductSearchFilters()
        viewModel.selectSearchSortMode(SearchSortMode.PRICE_DESC)
        advanceUntilIdle()
        assertEquals(listOf("a", "b", "c"), viewModel.uiState.value.productSearch.filteredHits.map { it.id })

        // No additional network calls were triggered by local filtering/sorting
        assertEquals(1, repo.searchCalls.size)
    }

    @Test
    fun openingDetailFetchesDetailsOnDemandAndUsesCache() = runTest {
        val amazonHit = sampleHit(
            id = "amz-1",
            title = "Short Esportivo Amazon",
            url = "https://www.amazon.com.br/dp/B0TEST123",
            storeName = "Amazon",
            priceCents = 9990L,
            needsDetailFetch = true,
        )
        val repo = SearchFakeRepository().apply {
            searchProvider = { q, _, _ ->
                Result.success(MultiStoreSearchResult(q, listOf(amazonHit), emptyList()))
            }
            detailsProvider = { url ->
                Result.success(
                    ProductDetails(
                        url = url,
                        brand = "Nike",
                        materialSummary = "100% Poliéster",
                        availableSizes = listOf("M", "G"),
                        variants = listOf(
                            ProductVariantOption("Tamanho", "M", available = true),
                            ProductVariantOption("Tamanho", "G", available = true),
                            ProductVariantOption("Cor", "Preto", available = true),
                        ),
                        specs = listOf(
                            ProductSpec("Tecido", "Dri-FIT"),
                            ProductSpec("Gênero", "Masculino"),
                        ),
                    ),
                )
            }
        }
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.executeProductSearch("short")
        advanceUntilIdle()

        // First open triggers network detail fetch
        viewModel.openSearchProductDetail(amazonHit)
        advanceUntilIdle()

        assertEquals(1, repo.detailCalls.size)
        val firstDetail = viewModel.uiState.value.productSearch.detailSheet
        assertNotNull(firstDetail)
        assertFalse(firstDetail!!.isLoadingDetails)
        assertFalse(firstDetail.hit.needsDetailFetch)
        assertEquals("Nike", firstDetail.hit.brand)
        assertEquals("100% Poliéster", firstDetail.hit.materialSummary)
        assertEquals(listOf("M", "G"), firstDetail.hit.availableSizes)
        // Single available option in "Cor" is auto-selected; "Tamanho" has 2 options so remains unselected
        assertEquals(mapOf("Cor" to "Preto"), firstDetail.selectedVariants)

        // Dismiss and re-open with original hit -> served from cache without calling repo again
        viewModel.dismissSearchProductDetail()
        viewModel.openSearchProductDetail(amazonHit)
        advanceUntilIdle()

        assertEquals(1, repo.detailCalls.size)
        val cachedDetail = viewModel.uiState.value.productSearch.detailSheet
        assertNotNull(cachedDetail)
        assertFalse(cachedDetail!!.isLoadingDetails)
        assertEquals("100% Poliéster", cachedDetail.hit.materialSummary)
    }

    @Test
    fun quickAddAndAddSelectedWithVariantPopulateNotesUrlPriceAndQueuedUrls() = runTest {
        val quickHit = sampleHit(
            id = "q1",
            title = "Creatina Monohidratada 300g",
            url = "https://www.drogariasaopaulo.com.br/creatina-300g/",
            storeName = "Drogaria São Paulo",
            priceCents = 7990L,
            materialSummary = null,
            specs = listOf(
                ProductSpec("Peso", "300g"),
                ProductSpec("Marca", "Integralmédica"),
            ),
        )
        val variantHit = sampleHit(
            id = "v1",
            title = "Tênis Corrida Pro",
            url = "https://www.olympikus.com.br/tenis-pro",
            storeName = "Olympikus",
            priceCents = 29990L,
            materialSummary = "Cabedal Knit",
            variants = listOf(
                ProductVariantOption(
                    group = "Tamanho",
                    label = "41",
                    available = true,
                    priceCents = 31990L,
                    skuUrl = "https://www.olympikus.com.br/tenis-pro?sku=41",
                ),
                ProductVariantOption(
                    group = "Tamanho",
                    label = "42",
                    available = true,
                    priceCents = 32990L,
                    skuUrl = "https://www.olympikus.com.br/tenis-pro?sku=42",
                ),
                ProductVariantOption("Cor", "Azul", available = true),
            ),
            specs = listOf(
                ProductSpec("Material", "Cabedal Knit"),
                ProductSpec("Indicado para", "Corrida"),
                ProductSpec("Pisada", "Neutra"),
            ),
        )
        val repo = SearchFakeRepository(
            initialCategories = listOf(
                Category(id = 7L, name = "Esporte", iconName = "fitness", colorHex = "#0E6B47"),
            ),
        )
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        val effects = mutableListOf<UiEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects.add(it) } }
        advanceUntilIdle()

        // Quick add
        viewModel.quickAddSearchHit(quickHit)
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.visibleQueueItems.size)
        val quickSaved = viewModel.uiState.value.visibleQueueItems.first()
        assertEquals(ItemKind.NEED, quickSaved.kind)
        assertEquals("Peso: 300g | Marca: Integralmédica", quickSaved.notes)
        assertTrue(
            viewModel.uiState.value.queuedNormalizedUrls.contains(
                "https://www.drogariasaopaulo.com.br/creatina-300g",
            ),
        )

        // Add selected variant via detail sheet
        viewModel.openSearchProductDetail(variantHit)
        viewModel.selectDetailVariant("Tamanho", "42")
        viewModel.selectDetailKind(ItemKind.WANT)
        viewModel.selectDetailCategory(7L)
        viewModel.addSelectedSearchProductToQueue()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.productSearch.detailSheet)
        assertEquals(2, viewModel.uiState.value.visibleQueueItems.size)
        val variantSaved = viewModel.uiState.value.visibleQueueItems.first { it.title == "Tênis Corrida Pro" }
        assertEquals("https://www.olympikus.com.br/tenis-pro?sku=42", variantSaved.url)
        assertEquals(32990L, variantSaved.priceCents)
        assertEquals(ItemKind.WANT, variantSaved.kind)
        assertEquals(7L, variantSaved.categoryId)
        assertEquals(
            "Cor: Azul • Tamanho: 42\nMaterial: Cabedal Knit\nIndicado para: Corrida | Pisada: Neutra",
            variantSaved.notes,
        )
        assertTrue(
            viewModel.uiState.value.queuedNormalizedUrls.contains(
                "https://www.olympikus.com.br/tenis-pro?sku=42",
            ),
        )
        assertTrue(effects.filterIsInstance<UiEffect.ShowSnackbar>().size >= 2)
    }

    @Test
    fun openAddEditFromSearchDetailPrefillsSheetStateAndClosesDetailSheet() = runTest {
        val hit = sampleHit(
            id = "e1",
            title = "Fone Bluetooth ANC",
            url = "https://www.fastshop.com.br/fone-anc",
            storeName = "Fast Shop",
            imageUrl = "https://img.example.com/fone.jpg",
            priceCents = 45990L,
            materialSummary = null,
            variants = listOf(
                ProductVariantOption(
                    group = "Cor",
                    label = "Branco",
                    available = true,
                    priceCents = 47990L,
                    skuUrl = "https://www.fastshop.com.br/fone-anc-branco",
                ),
            ),
            specs = listOf(
                ProductSpec("Conectividade", "Bluetooth 5.3"),
                ProductSpec("Bateria", "30h"),
            ),
        )
        val repo = SearchFakeRepository()
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.openSearchProductDetail(hit)
        viewModel.selectDetailKind(ItemKind.RECURRING)
        viewModel.selectDetailCategory(3L)
        viewModel.openAddEditFromSearchDetail()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.productSearch.detailSheet)
        val sheet = viewModel.uiState.value.sheetState
        assertNotNull(sheet)
        assertEquals("https://www.fastshop.com.br/fone-anc-branco", sheet!!.url)
        assertEquals("Fone Bluetooth ANC", sheet.title)
        assertEquals("Fast Shop", sheet.storeName)
        assertEquals("https://img.example.com/fone.jpg", sheet.imageUrl)
        assertEquals("479,90", sheet.priceInput)
        assertEquals(ItemKind.RECURRING, sheet.kind)
        assertEquals(RecurrenceMode.ON_DEPLETION, sheet.recurrenceMode)
        assertEquals(3L, sheet.categoryId)
        assertEquals("Cor: Branco\nConectividade: Bluetooth 5.3 | Bateria: 30h", sheet.notes)
    }

    @Test
    fun searchHitDiscountPercentAndFormatNotesDeduplicateCleanly() {
        val hit = sampleHit(
            id = "d1",
            title = "Produto Oferta",
            url = "https://example.com/p",
            storeName = "Loja",
            priceCents = 7500L,
            listPriceCents = 10000L,
        )
        assertEquals(25, hit.discountPercent)
        assertNull(hit.copy(listPriceCents = 7500L).discountPercent)
        assertNull(hit.copy(listPriceCents = 5000L).discountPercent)

        val notes = formatSearchItemNotes(
            selectedVariants = linkedMapOf("Tamanho" to "G", "Cor" to "Preto"),
            material = "92% Poliéster, 8% Elastano",
            specs = listOf(
                ProductSpec("Material", "Duplicado"),
                ProductSpec("Cor", "Duplicada"),
                ProductSpec("Modelagem", "Slim"),
                ProductSpec("modelagem", "Ignorar duplicata"),
                ProductSpec("Gênero", "Masculino"),
            ),
        )
        assertEquals(
            "Tamanho: G • Cor: Preto\nMaterial: 92% Poliéster, 8% Elastano\nModelagem: Slim | Gênero: Masculino",
            notes,
        )
    }

    @Test
    fun openingDetailPreselectsActiveSizeFilterImmediatelyAndAfterDetailFetch() = runTest {
        val vtexHit = sampleHit(
            id = "v-size",
            title = "Short Treino Pro",
            url = "https://www.cea.com.br/short-pro",
            storeName = "C&A",
            availableSizes = listOf("P", "M", "G", "GG"),
            variants = listOf(
                ProductVariantOption("Tamanho", "P", available = true),
                ProductVariantOption("Tamanho", "M", available = true),
                ProductVariantOption("Tamanho", "G", available = true),
                ProductVariantOption("Tamanho", "GG", available = false),
            ),
            needsDetailFetch = false,
        )
        val amazonHit = sampleHit(
            id = "a-size",
            title = "Short Esportivo Amazon",
            url = "https://www.amazon.com.br/dp/B0PRE1234",
            storeName = "Amazon",
            needsDetailFetch = true,
        )
        val repo = SearchFakeRepository().apply {
            searchProvider = { q, _, _ ->
                Result.success(MultiStoreSearchResult(q, listOf(vtexHit, amazonHit), emptyList()))
            }
            detailsProvider = { url ->
                Result.success(
                    ProductDetails(
                        url = url,
                        availableSizes = listOf("M", "G"),
                        variants = listOf(
                            ProductVariantOption("Tamanho", "M", available = true),
                            ProductVariantOption("Tamanho", "G", available = true),
                        ),
                    ),
                )
            }
        }
        val viewModel = MainViewModel(repo, SharedLinkHolder())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.executeProductSearch("short")
        advanceUntilIdle()
        viewModel.selectSearchSizeFilter("G")
        advanceUntilIdle()

        // Immediate pre-selection for hits that already have variants
        viewModel.openSearchProductDetail(vtexHit)
        advanceUntilIdle()
        assertEquals(
            mapOf("Tamanho" to "G"),
            viewModel.uiState.value.productSearch.detailSheet?.selectedVariants,
        )

        // Deferred pre-selection after on-demand detail fetch completes
        viewModel.dismissSearchProductDetail()
        viewModel.openSearchProductDetail(amazonHit)
        advanceUntilIdle()
        assertEquals(
            mapOf("Tamanho" to "G"),
            viewModel.uiState.value.productSearch.detailSheet?.selectedVariants,
        )
    }

    private fun sampleHit(
        id: String,
        title: String,
        url: String,
        storeName: String,
        priceCents: Long? = 10000L,
        listPriceCents: Long? = null,
        imageUrl: String? = null,
        availableSizes: List<String> = emptyList(),
        materialSummary: String? = null,
        variants: List<ProductVariantOption> = emptyList(),
        specs: List<ProductSpec> = emptyList(),
        needsDetailFetch: Boolean = false,
    ): SearchProductHit = SearchProductHit(
        id = id,
        title = title,
        url = url,
        storeName = storeName,
        storeKey = storeName.lowercase(),
        imageUrl = imageUrl,
        priceCents = priceCents,
        listPriceCents = listPriceCents,
        currency = "BRL",
        availableSizes = availableSizes,
        materialSummary = materialSummary,
        variants = variants,
        specs = specs,
        needsDetailFetch = needsDetailFetch,
    )
}

private class SearchFakeRepository(
    initialItems: List<BuyItem> = emptyList(),
    initialCategories: List<Category> = emptyList(),
) : BuyListRepository {
    private val itemsFlow = MutableStateFlow(initialItems)
    private val categoriesFlow = MutableStateFlow(initialCategories)
    private var nextId = 1L

    val searchCalls = mutableListOf<Triple<String, SearchSegment, Int>>()
    val detailCalls = mutableListOf<String>()

    var searchProvider: (String, SearchSegment, Int) -> Result<MultiStoreSearchResult> = { q, _, _ ->
        Result.success(MultiStoreSearchResult(q, emptyList(), emptyList()))
    }
    var detailsProvider: (String) -> Result<ProductDetails> = { url ->
        Result.success(ProductDetails(url = url))
    }

    override fun observePriorityQueue(): Flow<List<BuyItem>> = itemsFlow.map { items ->
        items.filter { it.status == ItemStatus.ACTIVE }.sortedBy { it.priorityRank }
    }

    override fun observeBoughtRecurringItems(): Flow<List<BuyItem>> = itemsFlow.map { emptyList() }
    override fun observeBoughtHistory(): Flow<List<BuyItem>> = itemsFlow.map { emptyList() }
    override fun observeCategories(): Flow<List<Category>> = categoriesFlow

    override suspend fun ensureDefaultsAndRefreshDueItems(nowEpochMs: Long): Int = 0
    override suspend fun createCategory(name: String, iconName: String, colorHex: String): Long = 1L
    override suspend fun deleteCategory(categoryId: Long) {}

    override suspend fun saveItem(draft: BuyItemDraft, nowEpochMs: Long): Long {
        val id = nextId++
        val item = BuyItem(
            id = id,
            title = draft.title,
            url = draft.url,
            storeName = draft.storeName,
            imageUrl = draft.imageUrl,
            priceCents = draft.priceCents,
            currency = draft.currency,
            quantity = draft.quantity,
            kind = draft.kind,
            categoryId = draft.categoryId,
            priorityRank = id.toInt(),
            status = ItemStatus.ACTIVE,
            recurrenceMode = draft.recurrenceMode,
            recurrenceIntervalDays = draft.recurrenceIntervalDays,
            notes = draft.notes,
            createdAt = nowEpochMs,
            updatedAt = nowEpochMs,
        )
        itemsFlow.value = itemsFlow.value + item
        return id
    }

    override suspend fun deleteItem(itemId: Long) {
        itemsFlow.value = itemsFlow.value.filterNot { it.id == itemId }
    }

    override suspend fun updatePriorityOrder(orderedItemIds: List<Long>) {}
    override suspend fun markAsBought(itemId: Long, nowEpochMs: Long) {}
    override suspend fun markRecurringDepleted(itemId: Long, sendToTop: Boolean, nowEpochMs: Long) {}
    override suspend fun restoreBoughtItemToQueue(itemId: Long, nowEpochMs: Long) {}

    override suspend fun fetchLinkPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult> =
        Result.failure(UnsupportedOperationException("Not used in search tests"))

    override fun extractSharedUrl(sharedText: String?): String? = null

    override suspend fun searchProductsMultiStore(
        query: String,
        segment: SearchSegment,
        maxPerStore: Int,
    ): Result<MultiStoreSearchResult> {
        searchCalls.add(Triple(query, segment, maxPerStore))
        return searchProvider(query, segment, maxPerStore)
    }

    override suspend fun fetchProductDetails(url: String): Result<ProductDetails> {
        detailCalls.add(url)
        return detailsProvider(url)
    }
}
