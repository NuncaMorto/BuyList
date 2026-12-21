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

enum class AppTab {
    QUEUE,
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
