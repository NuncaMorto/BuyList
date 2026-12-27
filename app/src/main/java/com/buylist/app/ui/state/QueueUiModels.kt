package com.buylist.app.ui.state

import androidx.compose.runtime.Immutable
import com.buylist.app.data.preferences.ColorSchemeMode
import com.buylist.app.data.preferences.StoreDisplayMode
import com.buylist.app.data.preferences.UserPreferences
import com.buylist.app.data.update.AppUpdateState
import com.buylist.app.model.BatchPriceRefreshProgress
import com.buylist.app.model.BudgetSimulation
import com.buylist.app.model.BudgetStrategy
import com.buylist.app.model.BuyItem
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.PriceSnapshot
import com.buylist.app.model.QueueSortMode
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.model.SearchProductHit
import com.buylist.app.model.SearchSegment
import com.buylist.app.model.SearchSortMode
import com.buylist.app.model.StoreSearchStatus
import java.util.Locale

enum class AppTab {
    QUEUE,
    SEARCH,
    STOCK_AND_HISTORY,
    SETTINGS,
}

enum class StockSubTab {
    IN_STOCK,
    HISTORY,
    ARCHIVED,
}

@Immutable
data class CurrencyTotal(
    val currency: String,
    val totalCents: Long,
    val itemCount: Int,
)

@Immutable
data class KindBreakdown(
    val kind: ItemKind,
    val count: Int,
    val brlCents: Long,
)

@Immutable
data class QueueFinancialSummary(
    val primaryBrlCents: Long = 0L,
    val foreignTotals: List<CurrencyTotal> = emptyList(),
    val pricedItemCount: Int = 0,
    val totalVisibleCount: Int = 0,
    val kindBreakdowns: List<KindBreakdown> = emptyList(),
)

@Immutable
data class AddEditSheetState(
    val editingItemId: Long? = null,
    val url: String = "",
    val title: String = "",
    val storeName: String = "",
    val imageUrl: String? = null,
    val priceInput: String = "",
    val targetPriceInput: String = "",
    val currency: String = "BRL",
    val quantity: Int = 1,
    val kind: ItemKind = ItemKind.NEED,
    val categoryId: Long? = null,
    val recurrenceMode: RecurrenceMode = RecurrenceMode.NONE,
    val intervalDaysInput: String = "30",
    val notes: String = "",
    val isFetchingPreview: Boolean = false,
    val previewMessage: String? = null,
    val isPartialPreview: Boolean = false,
    val errorMessage: String? = null,
) {
    val isEditing: Boolean get() = editingItemId != null
}

@Immutable
data class BatchImportSheetState(
    val isImporting: Boolean = false,
    val completed: Int = 0,
    val total: Int = 0,
)

@Immutable
data class ProductSearchDetailState(
    val hit: SearchProductHit,
    val isLoadingDetails: Boolean = false,
    val detailsError: String? = null,
    val selectedVariants: Map<String, String> = emptyMap(),
    val selectedKind: ItemKind = ItemKind.NEED,
    val selectedCategoryId: Long? = null,
)

@Immutable
data class ProductSearchState(
    val query: String = "",
    val lastSearchedQuery: String = "",
    val segment: SearchSegment = SearchSegment.ALL,
    val isSearching: Boolean = false,
    val errorMessage: String? = null,
    val hits: List<SearchProductHit> = emptyList(),
    val storeStatuses: List<StoreSearchStatus> = emptyList(),
    val selectedStoreFilter: String? = null,
    val selectedSizeFilter: String? = null,
    val sortMode: SearchSortMode = SearchSortMode.RELEVANCE,
    val recentQueries: List<String> = emptyList(),
    val detailSheet: ProductSearchDetailState? = null,
) {
    val storeFilterCounts: List<Pair<String, Int>>
        get() {
            val sizeFilter = selectedSizeFilter?.trim()?.takeIf { it.isNotEmpty() }
            return hits
                .filter { it.storeName.isNotBlank() && matchesSize(it, sizeFilter) }
                .groupingBy { it.storeName }
                .eachCount()
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase(Locale.ROOT) })
                .map { it.key to it.value }
        }

    val availableSizeFilters: List<String>
        get() {
            val storeFilter = selectedStoreFilter?.trim()?.takeIf { it.isNotEmpty() }
            val seen = mutableSetOf<String>()
            val sizes = mutableListOf<String>()
            for (hit in hits) {
                if (storeFilter != null && !hit.storeName.equals(storeFilter, ignoreCase = true)) {
                    continue
                }
                for (rawSize in hit.availableSizes) {
                    val trimmed = rawSize.trim()
                    if (trimmed.isEmpty()) continue
                    if (seen.add(trimmed.lowercase(Locale.ROOT))) {
                        sizes.add(trimmed)
                    }
                }
            }
            return sizes.sortedWith(SIZE_COMPARATOR)
        }

    val filteredHits: List<SearchProductHit>
        get() {
            val storeFilter = selectedStoreFilter?.trim()?.takeIf { it.isNotEmpty() }
            val sizeFilter = selectedSizeFilter?.trim()?.takeIf { it.isNotEmpty() }
            val filtered = hits.filter { hit ->
                val storeOk = storeFilter == null || hit.storeName.equals(storeFilter, ignoreCase = true)
                val sizeOk = matchesSize(hit, sizeFilter)
                storeOk && sizeOk
            }
            return when (sortMode) {
                SearchSortMode.RELEVANCE -> filtered
                SearchSortMode.PRICE_ASC -> filtered.sortedWith(
                    compareBy<SearchProductHit> { it.priceCents ?: Long.MAX_VALUE },
                )
                SearchSortMode.PRICE_DESC -> filtered.sortedWith(
                    compareByDescending<SearchProductHit> { it.priceCents ?: Long.MIN_VALUE },
                )
            }
        }

    fun matchesSize(hit: SearchProductHit, sizeFilter: String?): Boolean {
        val target = sizeFilter?.trim()?.takeIf { it.isNotEmpty() } ?: return true
        return hit.availableSizes.any { it.trim().equals(target, ignoreCase = true) } ||
            hit.variants.any {
                it.available &&
                    it.group.contains("tam", ignoreCase = true) &&
                    it.label.trim().equals(target, ignoreCase = true)
            }
    }

    val successfulStoreCount: Int
        get() = if (storeStatuses.isNotEmpty()) {
            storeStatuses.count { it.ok && it.hitCount > 0 }
        } else {
            hits.mapNotNull { it.storeName.takeIf { name -> name.isNotBlank() } }.distinct().size
        }

    val failedStoreNames: List<String>
        get() = storeStatuses.filter { !it.ok }.map { it.storeName }

    companion object {
        private val APPAREL_SIZE_ORDER = listOf(
            "PP", "XS", "P", "S", "M", "G", "L", "GG", "XL", "XG", "XGG", "XXL", "XXG", "EG", "EGG", "3XL",
        ).withIndex().associate { (idx, label) -> label to idx }

        private val SIZE_COMPARATOR = Comparator<String> { a, b ->
            val aUpper = a.trim().uppercase(Locale.ROOT)
            val bUpper = b.trim().uppercase(Locale.ROOT)
            val aApparel = APPAREL_SIZE_ORDER[aUpper]
            val bApparel = APPAREL_SIZE_ORDER[bUpper]
            val aNum = aUpper.replace(',', '.').toDoubleOrNull()
            val bNum = bUpper.replace(',', '.').toDoubleOrNull()
            when {
                aApparel != null && bApparel != null -> aApparel.compareTo(bApparel)
                aApparel != null -> -1
                bApparel != null -> 1
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1
                bNum != null -> 1
                else -> aUpper.compareTo(bUpper)
            }
        }
    }
}

@Immutable
data class MainUiState(
    val activeTab: AppTab = AppTab.QUEUE,
    val stockSubTab: StockSubTab = StockSubTab.IN_STOCK,
    val selectedKind: ItemKind? = null,
    val selectedCategoryId: Long? = null,
    val searchQuery: String = "",
    val sortMode: QueueSortMode = QueueSortMode.MANUAL_PRIORITY,
    val visibleQueueItems: List<BuyItem> = emptyList(),
    val fullQueueOrderIds: List<Long> = emptyList(),
    val totalQueueCount: Int = 0,
    val boughtRecurringItems: List<BuyItem> = emptyList(),
    val boughtHistoryItems: List<BuyItem> = emptyList(),
    val archivedItems: List<BuyItem> = emptyList(),
    val categories: List<Category> = emptyList(),
    val financialSummary: QueueFinancialSummary = QueueFinancialSummary(),
    val monthlyBudgetCents: Long? = null,
    val budgetStrategy: BudgetStrategy = BudgetStrategy.PRIORITY_ORDER,
    val budgetSimulation: BudgetSimulation? = null,
    val monthlyRecurringCostCents: Long = 0L,
    val priceSnapshotsByItemId: Map<Long, List<PriceSnapshot>> = emptyMap(),
    val priceRefreshProgress: BatchPriceRefreshProgress = BatchPriceRefreshProgress(),
    val isAutoChecking: Boolean = false,
    val batchImportState: BatchImportSheetState? = null,
    val sheetState: AddEditSheetState? = null,
    val productSearch: ProductSearchState = ProductSearchState(),
    val queuedNormalizedUrls: Set<String> = emptySet(),
    val colorSchemeMode: ColorSchemeMode = ColorSchemeMode.STATIC_EMERALD,
    val hideQueueTotal: Boolean = false,
    val storeDisplayMode: StoreDisplayMode = StoreDisplayMode.BADGE,
    val autoCheckIntervalMinutes: Int = UserPreferences.DEFAULT_AUTO_CHECK_MINUTES,
    val updateState: AppUpdateState = AppUpdateState.Idle,
    val currentAppVersion: String = "0.1.0",
) {
    val filteredSubtotalCents: Long get() = financialSummary.primaryBrlCents
    val pricedItemCount: Int get() = financialSummary.pricedItemCount
    val totalVisibleCount: Int get() = financialSummary.totalVisibleCount
    val outOfStockQueueCount: Int get() = visibleQueueItems.count { it.isOutOfStock }
    val hasActiveFilter: Boolean
        get() = selectedKind != null || selectedCategoryId != null || searchQuery.isNotBlank()
}

sealed interface UiEffect {
    data class ShowSnackbar(
        val message: String,
        val actionLabel: String? = null,
        val undoRestoreItemId: Long? = null,
        val undoRestoreDeletedItem: BuyItem? = null,
    ) : UiEffect
}
