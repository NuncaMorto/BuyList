package com.buylist.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.buylist.app.data.backup.BuyListBackupManager
import com.buylist.app.data.preferences.AppPreferencesRepository
import com.buylist.app.data.preferences.ColorSchemeMode
import com.buylist.app.data.preferences.InMemoryAppPreferencesRepository
import com.buylist.app.data.preferences.StoreDisplayMode
import com.buylist.app.data.update.AppReleaseInfo
import com.buylist.app.data.update.AppUpdateManager
import com.buylist.app.data.update.NoOpAppUpdateManager
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder
import com.buylist.app.model.BatchPriceRefreshProgress
import com.buylist.app.model.BudgetStrategy
import com.buylist.app.model.BuyItem
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.PriceSnapshot
import com.buylist.app.model.QueueSortMode
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.ui.state.AddEditSheetState
import com.buylist.app.ui.state.AppTab
import com.buylist.app.ui.state.BatchImportSheetState
import com.buylist.app.ui.state.CurrencyTotal
import com.buylist.app.ui.state.KindBreakdown
import com.buylist.app.ui.state.MainUiState
import com.buylist.app.ui.state.QueueFinancialSummary
import com.buylist.app.ui.state.StockSubTab
import com.buylist.app.ui.state.UiEffect
import com.buylist.app.ui.util.formatPriceInputFromCents
import com.buylist.app.ui.util.parsePriceInputToCents
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

private data class FilterAndUiControls(
    val activeTab: AppTab = AppTab.QUEUE,
    val stockSubTab: StockSubTab = StockSubTab.IN_STOCK,
    val selectedKind: ItemKind? = null,
    val selectedCategoryId: Long? = null,
    val searchQuery: String = "",
    val sortMode: QueueSortMode = QueueSortMode.MANUAL_PRIORITY,
    val sheetState: AddEditSheetState? = null,
    val batchImportState: BatchImportSheetState? = null,
    val priceRefreshProgress: BatchPriceRefreshProgress = BatchPriceRefreshProgress(),
    val isAutoChecking: Boolean = false,
)

class MainViewModel(
    private val repository: BuyListRepository,
    private val sharedLinkHolder: SharedLinkHolder,
    private val preferencesRepository: AppPreferencesRepository = InMemoryAppPreferencesRepository(),
    private val updateManager: AppUpdateManager = NoOpAppUpdateManager(),
    private val computationDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {

    private val controls = MutableStateFlow(FilterAndUiControls())
    private val optimisticFullOrderIds = MutableStateFlow<List<Long>?>(null)

    private val _effects = Channel<UiEffect>(Channel.BUFFERED)
    val effects: Flow<UiEffect> = _effects.receiveAsFlow()

    private var previewDebounceJob: Job? = null
    private var previewFetchJob: Job? = null
    private var autoCheckJob: Job? = null
    private var lastAutoFetchedUrl: String? = null
    private var lastAutoCheckEpochMs: Long = 0L

    private val itemStreams = combine(
        repository.observePriorityQueue(),
        repository.observeBoughtRecurringItems(),
        repository.observeBoughtHistory(),
        repository.observeArchivedItems(),
    ) { queue, boughtRecurring, boughtHistory, archived ->
        ItemCollectionsSnapshot(
            queue = queue,
            boughtRecurring = boughtRecurring,
            boughtHistory = boughtHistory,
            archived = archived,
        )
    }

    private val repoStreams = combine(
        itemStreams,
        repository.observeCategories(),
        repository.observePriceSnapshots(),
    ) { items, categories, priceSnapshots ->
        RepoSnapshot(
            queue = items.queue,
            boughtRecurring = items.boughtRecurring,
            boughtHistory = items.boughtHistory,
            archived = items.archived,
            categories = categories,
            priceSnapshots = priceSnapshots,
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        repoStreams,
        controls,
        optimisticFullOrderIds,
        preferencesRepository.preferences,
        updateManager.state,
    ) { repo, ui, optimisticIds, prefs, updateState ->
        val orderedQueue = if (optimisticIds != null) {
            val byId = repo.queue.associateBy { it.id }
            val optimisticSet = optimisticIds.toHashSet()
            val reordered = optimisticIds.mapNotNull { byId[it] }
            val missing = repo.queue.filter { item -> item.id !in optimisticSet }
            reordered + missing
        } else {
            repo.queue
        }

        val query = ui.searchQuery.trim()
        val filteredQueue = orderedQueue.filter { item ->
            val kindOk = ui.selectedKind == null || item.kind == ui.selectedKind
            val categoryOk = ui.selectedCategoryId == null || item.categoryId == ui.selectedCategoryId
            val searchOk = query.isEmpty() ||
                item.title.contains(query, ignoreCase = true) ||
                item.storeName.contains(query, ignoreCase = true) ||
                (item.notes?.contains(query, ignoreCase = true) == true)
            kindOk && categoryOk && searchOk
        }

        val visibleQueue = when (ui.sortMode) {
            QueueSortMode.MANUAL_PRIORITY -> filteredQueue
            QueueSortMode.PRICE_ASC -> filteredQueue.sortedWith(
                compareBy<BuyItem> { item ->
                    item.priceCents?.let { it * item.quantity.coerceAtLeast(1) } ?: Long.MAX_VALUE
                }.thenBy { it.priorityRank },
            )
            QueueSortMode.PRICE_DESC -> filteredQueue.sortedWith(
                compareByDescending<BuyItem> { item ->
                    item.priceCents?.let { it * item.quantity.coerceAtLeast(1) } ?: Long.MIN_VALUE
                }.thenBy { it.priorityRank },
            )
            QueueSortMode.GROUP_BY_STORE -> filteredQueue.sortedWith(
                compareBy<BuyItem> { it.storeName.ifBlank { "zzz" }.lowercase(Locale.ROOT) }
                    .thenBy { it.priorityRank },
            )
        }

        val financialSummary = computeFinancialSummary(visibleQueue)
        val budgetSimulation = prefs.monthlyBudgetCents?.takeIf { it > 0L }?.let { budget ->
            repository.simulateBudget(
                budgetCents = budget,
                strategy = prefs.budgetStrategy,
                items = visibleQueue,
            )
        }
        val allRecurring = (repo.queue.filter { it.kind == ItemKind.RECURRING } + repo.boughtRecurring)
            .distinctBy { it.id }
        val monthlyRecurringCostCents = repository.computeMonthlyRecurringCostCents(allRecurring)

        MainUiState(
            activeTab = ui.activeTab,
            stockSubTab = ui.stockSubTab,
            selectedKind = ui.selectedKind,
            selectedCategoryId = ui.selectedCategoryId,
            searchQuery = ui.searchQuery,
            sortMode = ui.sortMode,
            visibleQueueItems = visibleQueue,
            fullQueueOrderIds = orderedQueue.map { it.id },
            totalQueueCount = repo.queue.size,
            boughtRecurringItems = repo.boughtRecurring,
            boughtHistoryItems = repo.boughtHistory,
            archivedItems = repo.archived,
            categories = repo.categories,
            financialSummary = financialSummary,
            monthlyBudgetCents = prefs.monthlyBudgetCents,
            budgetStrategy = prefs.budgetStrategy,
            budgetSimulation = budgetSimulation,
            monthlyRecurringCostCents = monthlyRecurringCostCents,
            priceSnapshotsByItemId = repo.priceSnapshots,
            priceRefreshProgress = ui.priceRefreshProgress,
            isAutoChecking = ui.isAutoChecking,
            batchImportState = ui.batchImportState,
            sheetState = ui.sheetState,
            colorSchemeMode = prefs.colorSchemeMode,
            hideQueueTotal = prefs.hideQueueTotal,
            storeDisplayMode = prefs.storeDisplayMode,
            autoCheckIntervalMinutes = prefs.autoCheckIntervalMinutes,
            updateState = updateState,
            currentAppVersion = updateManager.currentVersionName,
        )
    }
        .flowOn(computationDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MainUiState(currentAppVersion = updateManager.currentVersionName),
        )

    init {
        viewModelScope.launch {
            val refreshedCount = runCatching {
                repository.ensureDefaultsAndRefreshDueItems()
            }.getOrDefault(0)

            if (refreshedCount > 0) {
                val message = if (refreshedCount == 1) {
                    "1 item recorrente voltou para a fila!"
                } else {
                    "$refreshedCount itens recorrentes voltaram para a fila!"
                }
                emitSnackbar(message)
            }
        }

        viewModelScope.launch {
            sharedLinkHolder.pendingSharedText
                .filterNotNull()
                .collect { rawSharedText ->
                    sharedLinkHolder.consume()
                    val extractedUrl = repository.extractSharedUrl(rawSharedText) ?: rawSharedText.trim()
                    openAddSheet(initialUrl = extractedUrl)
                    lastAutoFetchedUrl = extractedUrl
                    fetchLinkPreviewInternal(rawInput = rawSharedText, forceOverwrite = true)
                }
        }
    }

    fun selectTab(tab: AppTab) {
        controls.update { it.copy(activeTab = tab) }
    }

    fun selectStockSubTab(tab: StockSubTab) {
        controls.update { it.copy(stockSubTab = tab) }
    }

    fun selectKindFilter(kind: ItemKind?) {
        controls.update { it.copy(selectedKind = kind) }
    }

    fun selectCategoryFilter(categoryId: Long?) {
        controls.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun clearFilters() {
        controls.update {
            it.copy(
                selectedKind = null,
                selectedCategoryId = null,
                searchQuery = "",
            )
        }
    }

    fun updateSearchQuery(query: String) {
        controls.update { it.copy(searchQuery = query) }
    }

    fun selectSortMode(mode: QueueSortMode) {
        controls.update { it.copy(sortMode = mode) }
    }

    fun setMonthlyBudgetCents(cents: Long?) {
        preferencesRepository.setMonthlyBudgetCents(cents)
    }

    fun setBudgetStrategy(strategy: BudgetStrategy) {
        preferencesRepository.setBudgetStrategy(strategy)
    }

    fun openAddSheetFromClipboard(clipboardText: String?) {
        val raw = clipboardText?.trim().orEmpty()
        if (raw.isEmpty()) {
            emitSnackbar("Área de transferência vazia.")
            openAddSheet()
            return
        }
        val extracted = repository.extractSharedUrl(raw)
        if (extracted != null) {
            openAddSheet(initialUrl = extracted)
            lastAutoFetchedUrl = extracted
            fetchLinkPreviewInternal(rawInput = raw, forceOverwrite = true)
        } else {
            openAddSheet()
            updateSheet { it.copy(title = raw.take(80)) }
        }
    }

    fun openBatchImportSheet() {
        controls.update { it.copy(batchImportState = BatchImportSheetState()) }
    }

    fun dismissBatchImportSheet() {
        controls.update { it.copy(batchImportState = null) }
    }

    fun extractUrlsForBatch(rawText: String): List<String> =
        repository.extractAllUrls(rawText)

    fun startBatchImport(urls: List<String>) {
        if (urls.isEmpty()) return
        if (controls.value.batchImportState?.isImporting == true) return

        viewModelScope.launch {
            controls.update {
                it.copy(batchImportState = BatchImportSheetState(isImporting = true, completed = 0, total = urls.size))
            }
            val imported = runCatching {
                repository.importUrlsBatch(
                    urls = urls,
                    onProgress = { completed, total ->
                        controls.update {
                            it.copy(
                                batchImportState = BatchImportSheetState(
                                    isImporting = true,
                                    completed = completed,
                                    total = total,
                                ),
                            )
                        }
                    },
                )
            }.getOrDefault(0)

            controls.update { it.copy(batchImportState = null) }
            emitSnackbar(
                if (imported == 1) "1 link importado para a fila!" else "$imported links importados para a fila!",
            )
        }
    }

    fun refreshQueuePrices(onlyVisible: Boolean = false) {
        if (controls.value.priceRefreshProgress.isRunning) return

        viewModelScope.launch {
            val sourceItems = if (onlyVisible) {
                uiState.value.visibleQueueItems
            } else {
                runCatching { repository.observePriorityQueue().first() }
                    .getOrDefault(uiState.value.visibleQueueItems)
            }
            val targets = sourceItems.filter { it.url.isNotBlank() }

            if (targets.isEmpty()) {
                emitSnackbar("Nenhum item com link para atualizar.")
                return@launch
            }

            val result = runCatching {
                repository.refreshPricesBatch(
                    items = targets,
                    onProgress = { progress ->
                        controls.update { it.copy(priceRefreshProgress = progress) }
                    },
                )
            }.getOrNull()

            controls.update { it.copy(priceRefreshProgress = BatchPriceRefreshProgress()) }
            lastAutoCheckEpochMs = System.currentTimeMillis()
            if (result != null) {
                val summary = buildString {
                    append("${result.updatedCount} ${if (result.updatedCount == 1) "item atualizado" else "itens atualizados"}")
                    if (result.priceDropsCount > 0) {
                        append(" · ${result.priceDropsCount} caiu de preço!")
                    }
                    if (result.targetHitsCount > 0) {
                        append(" · ${result.targetHitsCount} no preço alvo!")
                    }
                    if (result.outOfStockCount > 0) {
                        append(" · ${result.outOfStockCount} esgotado!")
                    }
                }
                emitSnackbar(summary)
            } else {
                emitSnackbar("Não foi possível atualizar os preços agora.")
            }
        }
    }

    fun triggerAutoCheckIfStale(
        force: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        if (controls.value.priceRefreshProgress.isRunning || controls.value.isAutoChecking) return
        val intervalMinutes = preferencesRepository.preferences.value.autoCheckIntervalMinutes
        if (!force && intervalMinutes <= 0) return

        val cooldownMs = if (intervalMinutes > 0) {
            minOf(AUTO_CHECK_MIN_COOLDOWN_MS, intervalMinutes * 60_000L)
        } else {
            AUTO_CHECK_MIN_COOLDOWN_MS
        }
        if (!force && lastAutoCheckEpochMs > 0L && (nowEpochMs - lastAutoCheckEpochMs) < cooldownMs) {
            return
        }

        autoCheckJob?.cancel()
        autoCheckJob = viewModelScope.launch {
            val queueItems = runCatching { repository.observePriorityQueue().first() }
                .getOrDefault(emptyList())
            val targets = queueItems.filter { it.url.isNotBlank() }
            if (targets.isEmpty()) {
                lastAutoCheckEpochMs = nowEpochMs
                return@launch
            }

            controls.update { it.copy(isAutoChecking = true) }
            val result = runCatching {
                repository.refreshPricesBatch(
                    items = targets,
                    nowEpochMs = nowEpochMs,
                )
            }.getOrNull()
            lastAutoCheckEpochMs = nowEpochMs
            controls.update { it.copy(isAutoChecking = false) }

            if (result != null) {
                val alerts = mutableListOf<String>()
                if (result.outOfStockCount > 0) {
                    alerts.add(
                        if (result.outOfStockCount == 1) {
                            "1 item esgotou"
                        } else {
                            "${result.outOfStockCount} itens esgotaram"
                        },
                    )
                }
                if (result.priceDropsCount > 0) {
                    alerts.add(
                        if (result.priceDropsCount == 1) {
                            "1 item caiu de preço"
                        } else {
                            "${result.priceDropsCount} itens caíram de preço"
                        },
                    )
                }
                if (result.targetHitsCount > 0) {
                    alerts.add("${result.targetHitsCount} no preço alvo!")
                }
                if (alerts.isNotEmpty()) {
                    emitSnackbar("Verificação: ${alerts.joinToString(" · ")}")
                }
            }
        }
    }

    fun setColorSchemeMode(mode: ColorSchemeMode) {
        preferencesRepository.setColorSchemeMode(mode)
    }

    fun setStoreDisplayMode(mode: StoreDisplayMode) {
        preferencesRepository.setStoreDisplayMode(mode)
    }

    fun setAutoCheckIntervalMinutes(minutes: Int) {
        preferencesRepository.setAutoCheckIntervalMinutes(minutes)
    }

    fun exportBackupJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.exportBackupJson() }
                .onSuccess { json -> onReady(json) }
                .onFailure { emitSnackbar("Não foi possível gerar o backup.") }
        }
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            repository.importBackupJson(rawJson)
                .onSuccess { count ->
                    emitSnackbar(
                        if (count == 1) "Backup restaurado (1 item)!" else "Backup restaurado ($count itens)!",
                    )
                }
                .onFailure { err ->
                    emitSnackbar(err.message ?: "Arquivo de backup inválido.")
                }
        }
    }

    fun buildShareableQueueText(): String =
        BuyListBackupManager.formatQueueForShare(uiState.value.visibleQueueItems)

    fun toggleHideQueueTotal() {
        val currentlyHidden = preferencesRepository.preferences.value.hideQueueTotal
        preferencesRepository.setHideQueueTotal(!currentlyHidden)
    }

    fun createCategory(name: String, iconName: String, colorHex: String) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            emitSnackbar("Informe um nome para a categoria.")
            return
        }
        val duplicate = uiState.value.categories.any { it.name.equals(trimmedName, ignoreCase = true) }
        if (duplicate) {
            emitSnackbar("Já existe uma categoria com esse nome.")
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.createCategory(
                    name = trimmedName,
                    iconName = iconName,
                    colorHex = colorHex,
                )
            }.onSuccess {
                emitSnackbar("Categoria \"$trimmedName\" adicionada!")
            }.onFailure {
                emitSnackbar("Não foi possível criar a categoria.")
            }
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            runCatching {
                repository.deleteCategory(category.id)
            }.onSuccess {
                controls.update { current ->
                    val nextSelected = if (current.selectedCategoryId == category.id) null else current.selectedCategoryId
                    val nextSheet = current.sheetState?.let { sheet ->
                        if (sheet.categoryId == category.id) sheet.copy(categoryId = null) else sheet
                    }
                    current.copy(
                        selectedCategoryId = nextSelected,
                        sheetState = nextSheet,
                    )
                }
                emitSnackbar("Categoria \"${category.name}\" removida.")
            }.onFailure {
                emitSnackbar("Não foi possível remover a categoria.")
            }
        }
    }

    fun checkForAppUpdates() {
        viewModelScope.launch {
            updateManager.checkForUpdates()
        }
    }

    fun startAppUpdateDownload(release: AppReleaseInfo) {
        viewModelScope.launch {
            updateManager.downloadAndInstall(release)
        }
    }

    fun resumePendingAppInstall() {
        viewModelScope.launch {
            updateManager.resumePendingInstallIfPermitted()
        }
    }

    fun onMoveQueueItem(fromIndex: Int, toIndex: Int) {
        val state = uiState.value
        val visible = state.visibleQueueItems
        if (fromIndex !in visible.indices || toIndex !in visible.indices || fromIndex == toIndex) {
            return
        }

        val currentFullIds = optimisticFullOrderIds.value ?: state.fullQueueOrderIds
        val visibleIds = visible.map { it.id }.toMutableList()
        val movedId = visibleIds.removeAt(fromIndex)
        visibleIds.add(toIndex, movedId)

        val visibleSet = visibleIds.toHashSet()
        val merged = currentFullIds.toMutableList()
        var visibleCursor = 0
        for (i in merged.indices) {
            if (merged[i] in visibleSet && visibleCursor < visibleIds.size) {
                merged[i] = visibleIds[visibleCursor++]
            }
        }
        optimisticFullOrderIds.value = merged
    }

    fun onCommitQueueReorder() {
        val pendingOrder = optimisticFullOrderIds.value ?: return
        viewModelScope.launch {
            runCatching {
                repository.updatePriorityOrder(pendingOrder)
            }
            if (optimisticFullOrderIds.value == pendingOrder) {
                optimisticFullOrderIds.value = null
            }
        }
    }

    fun moveItemUp(itemId: Long) {
        val index = uiState.value.visibleQueueItems.indexOfFirst { it.id == itemId }
        if (index > 0) {
            onMoveQueueItem(index, index - 1)
            onCommitQueueReorder()
        }
    }

    fun moveItemDown(itemId: Long) {
        val visible = uiState.value.visibleQueueItems
        val index = visible.indexOfFirst { it.id == itemId }
        if (index in 0 until visible.lastIndex) {
            onMoveQueueItem(index, index + 1)
            onCommitQueueReorder()
        }
    }

    fun openAddSheet(initialUrl: String = "") {
        previewDebounceJob?.cancel()
        previewFetchJob?.cancel()
        lastAutoFetchedUrl = null
        val defaultCategoryId = controls.value.selectedCategoryId
        val defaultKind = controls.value.selectedKind ?: ItemKind.NEED
        val defaultRecurrence = if (defaultKind == ItemKind.RECURRING) {
            RecurrenceMode.ON_DEPLETION
        } else {
            RecurrenceMode.NONE
        }
        controls.update {
            it.copy(
                sheetState = AddEditSheetState(
                    url = initialUrl,
                    kind = defaultKind,
                    categoryId = defaultCategoryId,
                    recurrenceMode = defaultRecurrence,
                ),
            )
        }
    }

    fun openEditSheet(item: BuyItem) {
        previewDebounceJob?.cancel()
        previewFetchJob?.cancel()
        lastAutoFetchedUrl = item.url.trim().takeIf { it.isNotEmpty() }
        controls.update {
            it.copy(
                sheetState = AddEditSheetState(
                    editingItemId = item.id,
                    url = item.url,
                    title = item.title,
                    storeName = item.storeName,
                    imageUrl = item.imageUrl,
                    priceInput = formatPriceInputFromCents(item.priceCents),
                    targetPriceInput = formatPriceInputFromCents(item.targetPriceCents),
                    currency = item.currency.ifBlank { "BRL" },
                    quantity = item.quantity.coerceAtLeast(1),
                    kind = item.kind,
                    categoryId = item.categoryId,
                    recurrenceMode = if (item.kind == ItemKind.RECURRING && item.recurrenceMode == RecurrenceMode.NONE) {
                        RecurrenceMode.ON_DEPLETION
                    } else {
                        item.recurrenceMode
                    },
                    intervalDaysInput = (item.recurrenceIntervalDays ?: 30).toString(),
                    notes = item.notes.orEmpty(),
                ),
            )
        }
    }

    fun dismissSheet() {
        previewDebounceJob?.cancel()
        previewFetchJob?.cancel()
        controls.update { it.copy(sheetState = null) }
    }

    fun onSheetUrlChanged(url: String) {
        updateSheet {
            it.copy(
                url = url,
                errorMessage = null,
            )
        }
        previewDebounceJob?.cancel()
        val trimmed = url.trim()
        if (looksLikeHttpUrl(trimmed) && trimmed != lastAutoFetchedUrl) {
            previewDebounceJob = viewModelScope.launch {
                delay(PREVIEW_DEBOUNCE_MS)
                lastAutoFetchedUrl = trimmed
                fetchLinkPreviewInternal(rawInput = trimmed, forceOverwrite = true)
            }
        }
    }

    fun triggerLinkPreview() {
        val currentUrl = controls.value.sheetState?.url?.trim().orEmpty()
        if (currentUrl.isEmpty()) {
            updateSheet { it.copy(errorMessage = "Cole um link para buscar os dados do produto.") }
            return
        }
        previewDebounceJob?.cancel()
        lastAutoFetchedUrl = currentUrl
        fetchLinkPreviewInternal(rawInput = currentUrl, forceOverwrite = true)
    }

    fun onSheetTitleChanged(title: String) {
        updateSheet { it.copy(title = title, errorMessage = null) }
    }

    fun onSheetStoreNameChanged(storeName: String) {
        updateSheet { it.copy(storeName = storeName, errorMessage = null) }
    }

    fun onSheetPriceInputChanged(priceInput: String) {
        updateSheet { it.copy(priceInput = priceInput, errorMessage = null) }
    }

    fun onSheetCurrencyChanged(currency: String) {
        updateSheet { it.copy(currency = currency) }
    }

    fun onSheetQuantityChanged(quantity: Int) {
        val clamped = quantity.coerceIn(1, 999)
        updateSheet { it.copy(quantity = clamped, errorMessage = null) }
    }

    fun onSheetKindChanged(kind: ItemKind) {
        updateSheet { current ->
            val nextRecurrenceMode = when {
                kind != ItemKind.RECURRING -> RecurrenceMode.NONE
                current.recurrenceMode == RecurrenceMode.NONE -> RecurrenceMode.ON_DEPLETION
                else -> current.recurrenceMode
            }
            current.copy(
                kind = kind,
                recurrenceMode = nextRecurrenceMode,
                errorMessage = null,
            )
        }
    }

    fun onSheetCategoryChanged(categoryId: Long?) {
        updateSheet { it.copy(categoryId = categoryId) }
    }

    fun onSheetRecurrenceModeChanged(mode: RecurrenceMode) {
        updateSheet { it.copy(recurrenceMode = mode, errorMessage = null) }
    }

    fun onSheetIntervalDaysChanged(daysInput: String) {
        val digitsOnly = daysInput.filter { it.isDigit() }.take(4)
        updateSheet { it.copy(intervalDaysInput = digitsOnly, errorMessage = null) }
    }

    fun onSheetNotesChanged(notes: String) {
        updateSheet { it.copy(notes = notes) }
    }

    fun onSheetTargetPriceChanged(targetPrice: String) {
        updateSheet { it.copy(targetPriceInput = targetPrice, errorMessage = null) }
    }

    fun saveSheetItem() {
        val sheet = controls.value.sheetState ?: return
        val cleanedTitle = sheet.title.trim()
        if (cleanedTitle.isEmpty()) {
            updateSheet { it.copy(errorMessage = "Informe o nome do item.") }
            return
        }

        val parsedPriceCents = if (sheet.priceInput.isBlank()) {
            null
        } else {
            val parsed = parsePriceInputToCents(sheet.priceInput)
            if (parsed == null) {
                updateSheet { it.copy(errorMessage = "Preço inválido. Use um valor como 129,90.") }
                return
            }
            parsed
        }

        val parsedTargetPriceCents = if (sheet.targetPriceInput.isBlank()) {
            null
        } else {
            val parsed = parsePriceInputToCents(sheet.targetPriceInput)
            if (parsed == null) {
                updateSheet { it.copy(errorMessage = "Preço alvo inválido. Use um valor como 99,90.") }
                return
            }
            parsed
        }

        val finalRecurrenceMode: RecurrenceMode
        val finalIntervalDays: Int?
        if (sheet.kind == ItemKind.RECURRING) {
            finalRecurrenceMode = if (sheet.recurrenceMode == RecurrenceMode.NONE) {
                RecurrenceMode.ON_DEPLETION
            } else {
                sheet.recurrenceMode
            }
            if (finalRecurrenceMode == RecurrenceMode.INTERVAL_DAYS) {
                val parsedDays = sheet.intervalDaysInput.trim().toIntOrNull()
                if (parsedDays == null || parsedDays < 1) {
                    updateSheet { it.copy(errorMessage = "Informe um intervalo válido em dias (mínimo 1).") }
                    return
                }
                finalIntervalDays = parsedDays
            } else {
                finalIntervalDays = null
            }
        } else {
            finalRecurrenceMode = RecurrenceMode.NONE
            finalIntervalDays = null
        }

        val draft = BuyItemDraft(
            id = sheet.editingItemId,
            title = cleanedTitle,
            url = sheet.url.trim(),
            storeName = sheet.storeName.trim(),
            imageUrl = sheet.imageUrl?.trim()?.takeIf { it.isNotEmpty() },
            priceCents = parsedPriceCents,
            targetPriceCents = parsedTargetPriceCents,
            currency = sheet.currency.ifBlank { "BRL" },
            quantity = sheet.quantity.coerceIn(1, 999),
            kind = sheet.kind,
            categoryId = sheet.categoryId,
            recurrenceMode = finalRecurrenceMode,
            recurrenceIntervalDays = finalIntervalDays,
            notes = sheet.notes.trim().takeIf { it.isNotEmpty() },
        )

        val wasEditing = sheet.isEditing
        viewModelScope.launch {
            runCatching {
                repository.saveItem(draft)
            }.onSuccess {
                previewDebounceJob?.cancel()
                previewFetchJob?.cancel()
                controls.update { it.copy(sheetState = null) }
                emitSnackbar(if (wasEditing) "Alterações salvas!" else "Item salvo na fila!")
            }.onFailure {
                updateSheet { it.copy(errorMessage = "Não foi possível salvar o item. Tente novamente.") }
            }
        }
    }

    fun deleteEditingItem() {
        val editingId = controls.value.sheetState?.editingItemId ?: return
        viewModelScope.launch {
            runCatching {
                repository.deleteItem(editingId)
            }.onSuccess {
                previewDebounceJob?.cancel()
                previewFetchJob?.cancel()
                controls.update { it.copy(sheetState = null) }
                emitSnackbar("Item excluído.")
            }
        }
    }

    fun markItemBought(item: BuyItem) {
        viewModelScope.launch {
            runCatching {
                repository.markAsBought(item.id)
            }.onSuccess {
                if (item.kind == ItemKind.RECURRING) {
                    val message = if (
                        item.recurrenceMode == RecurrenceMode.INTERVAL_DAYS &&
                        item.recurrenceIntervalDays != null &&
                        item.recurrenceIntervalDays > 0
                    ) {
                        "Em estoque — volta em ${item.recurrenceIntervalDays} dias ou toque em Acabou."
                    } else {
                        "Em estoque — toque em Acabou quando precisar repor."
                    }
                    emitSnackbar(message)
                } else {
                    emitSnackbar(
                        message = "Marcado como comprado",
                        actionLabel = "Desfazer",
                        undoRestoreItemId = item.id,
                    )
                }
            }
        }
    }

    fun markRecurringDepleted(item: BuyItem) {
        viewModelScope.launch {
            runCatching {
                repository.markRecurringDepleted(item.id, sendToTop = true)
            }.onSuccess {
                emitSnackbar("\"${item.title}\" voltou para o topo da fila!")
            }
        }
    }

    fun restoreBoughtItem(item: BuyItem) {
        restoreBoughtItemById(item.id, item.title)
    }

    fun restoreBoughtItemById(itemId: Long, title: String? = null) {
        viewModelScope.launch {
            runCatching {
                repository.restoreBoughtItemToQueue(itemId)
            }.onSuccess {
                val msg = if (!title.isNullOrBlank()) {
                    "\"$title\" voltou para a fila!"
                } else {
                    "Item devolvido para a fila!"
                }
                emitSnackbar(msg)
            }
        }
    }

    fun archiveItem(item: BuyItem) {
        viewModelScope.launch {
            runCatching {
                repository.archiveItem(item.id)
            }.onSuccess {
                emitSnackbar(
                    message = "\"${item.title}\" arquivado.",
                    actionLabel = "Desfazer",
                    undoRestoreItemId = item.id,
                )
            }
        }
    }

    fun deleteItemFromQueue(item: BuyItem) {
        viewModelScope.launch {
            runCatching {
                repository.deleteItem(item.id)
            }.onSuccess {
                emitSnackbar(
                    message = "\"${item.title}\" excluído.",
                    actionLabel = "Desfazer",
                    undoRestoreDeletedItem = item,
                )
            }
        }
    }

    fun restoreDeletedItem(item: BuyItem) {
        viewModelScope.launch {
            runCatching {
                repository.restoreDeletedItem(item)
            }.onSuccess {
                emitSnackbar("\"${item.title}\" restaurado!")
            }
        }
    }

    fun deleteItem(item: BuyItem) {
        viewModelScope.launch {
            runCatching {
                repository.deleteItem(item.id)
            }.onSuccess {
                emitSnackbar("Item excluído.")
            }
        }
    }

    private fun fetchLinkPreviewInternal(rawInput: String, forceOverwrite: Boolean = false) {
        previewFetchJob?.cancel()
        updateSheet {
            it.copy(
                isFetchingPreview = true,
                previewMessage = null,
                isPartialPreview = false,
                errorMessage = null,
            )
        }

        previewFetchJob = viewModelScope.launch {
            val result = repository.fetchLinkPreview(rawInput)
            result.onSuccess { preview ->
                updateSheet { current ->
                    val nextUrl = preview.normalizedUrl.ifBlank { current.url }
                    val nextTitle = if (!preview.title.isNullOrBlank() && (forceOverwrite || current.title.isBlank())) {
                        preview.title
                    } else {
                        current.title
                    }
                    val nextStore = if (preview.storeName.isNotBlank() && (forceOverwrite || current.storeName.isBlank())) {
                        preview.storeName
                    } else {
                        current.storeName
                    }
                    val nextImage = if (forceOverwrite) {
                        preview.imageUrl?.takeIf { it.isNotBlank() }
                    } else {
                        preview.imageUrl?.takeIf { it.isNotBlank() } ?: current.imageUrl
                    }
                    val nextPrice = if (preview.priceCents != null && (forceOverwrite || current.priceInput.isBlank())) {
                        formatPriceInputFromCents(preview.priceCents)
                    } else {
                        current.priceInput
                    }
                    val nextCurrency = if (preview.priceCents != null && preview.currency.isNotBlank()) {
                        preview.currency.uppercase(Locale.ROOT)
                    } else {
                        current.currency
                    }
                    val message = if (preview.isPartial) {
                        "Prévia parcial carregada. Revise ou complete os campos abaixo."
                    } else {
                        "Dados preenchidos automaticamente (${preview.storeName.ifBlank { "Link" }})."
                    }

                    current.copy(
                        url = nextUrl,
                        title = nextTitle,
                        storeName = nextStore,
                        imageUrl = nextImage,
                        priceInput = nextPrice,
                        currency = nextCurrency,
                        isFetchingPreview = false,
                        isPartialPreview = preview.isPartial,
                        previewMessage = message,
                    )
                }
            }.onFailure {
                updateSheet { current ->
                    current.copy(
                        isFetchingPreview = false,
                        isPartialPreview = true,
                        previewMessage = "Não foi possível ler os dados do link. Você pode preencher manualmente.",
                    )
                }
            }
        }
    }

    private fun updateSheet(transform: (AddEditSheetState) -> AddEditSheetState) {
        controls.update { state ->
            val currentSheet = state.sheetState ?: return@update state
            state.copy(sheetState = transform(currentSheet))
        }
    }

    private fun emitSnackbar(
        message: String,
        actionLabel: String? = null,
        undoRestoreItemId: Long? = null,
        undoRestoreDeletedItem: BuyItem? = null,
    ) {
        _effects.trySend(
            UiEffect.ShowSnackbar(
                message = message,
                actionLabel = actionLabel,
                undoRestoreItemId = undoRestoreItemId,
                undoRestoreDeletedItem = undoRestoreDeletedItem,
            ),
        )
    }

    private fun computeFinancialSummary(visibleQueue: List<BuyItem>): QueueFinancialSummary {
        var primaryBrlCents = 0L
        var pricedCount = 0
        val foreignTotalsMap = linkedMapOf<String, Pair<Long, Int>>()

        val kindCounts = IntArray(ItemKind.entries.size)
        val kindBrlCents = LongArray(ItemKind.entries.size)

        for (item in visibleQueue) {
            val kindIdx = item.kind.ordinal
            kindCounts[kindIdx]++

            val cents = item.priceCents
            if (cents != null) {
                pricedCount++
                val lineTotalCents = cents * item.quantity.coerceAtLeast(1)
                val normalizedCurrency = item.currency.trim().uppercase(Locale.ROOT).ifEmpty { "BRL" }
                if (normalizedCurrency == "BRL") {
                    primaryBrlCents += lineTotalCents
                    kindBrlCents[kindIdx] += lineTotalCents
                } else {
                    val existing = foreignTotalsMap[normalizedCurrency]
                    foreignTotalsMap[normalizedCurrency] = if (existing == null) {
                        lineTotalCents to 1
                    } else {
                        (existing.first + lineTotalCents) to (existing.second + 1)
                    }
                }
            }
        }

        val foreignTotals = foreignTotalsMap.entries
            .map { (currency, pair) ->
                CurrencyTotal(
                    currency = currency,
                    totalCents = pair.first,
                    itemCount = pair.second,
                )
            }
            .sortedBy { it.currency }

        val kindBreakdowns = listOf(ItemKind.RECURRING, ItemKind.NEED, ItemKind.WANT).map { kind ->
            KindBreakdown(
                kind = kind,
                count = kindCounts[kind.ordinal],
                brlCents = kindBrlCents[kind.ordinal],
            )
        }

        return QueueFinancialSummary(
            primaryBrlCents = primaryBrlCents,
            foreignTotals = foreignTotals,
            pricedItemCount = pricedCount,
            totalVisibleCount = visibleQueue.size,
            kindBreakdowns = kindBreakdowns,
        )
    }

    private fun looksLikeHttpUrl(text: String): Boolean {
        val match = HTTP_URL_IN_TEXT_REGEX.find(text) ?: return false
        val url = match.value
        val withoutScheme = url.substringAfter("://")
        val host = withoutScheme.substringBefore('/').substringBefore('?')
        return host.contains('.') && host.length >= 4
    }

    private data class ItemCollectionsSnapshot(
        val queue: List<BuyItem>,
        val boughtRecurring: List<BuyItem>,
        val boughtHistory: List<BuyItem>,
        val archived: List<BuyItem>,
    )

    private data class RepoSnapshot(
        val queue: List<BuyItem>,
        val boughtRecurring: List<BuyItem>,
        val boughtHistory: List<BuyItem>,
        val archived: List<BuyItem>,
        val categories: List<Category>,
        val priceSnapshots: Map<Long, List<PriceSnapshot>> = emptyMap(),
    )

    companion object {
        private const val PREVIEW_DEBOUNCE_MS = 450L
        private const val AUTO_CHECK_MIN_COOLDOWN_MS = 5 * 60_000L
        private val HTTP_URL_IN_TEXT_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

        fun factory(
            repository: BuyListRepository,
            sharedLinkHolder: SharedLinkHolder,
            preferencesRepository: AppPreferencesRepository = InMemoryAppPreferencesRepository(),
            updateManager: AppUpdateManager = NoOpAppUpdateManager(),
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(MainViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return MainViewModel(
                    repository = repository,
                    sharedLinkHolder = sharedLinkHolder,
                    preferencesRepository = preferencesRepository,
                    updateManager = updateManager,
                    computationDispatcher = Dispatchers.Default,
                ) as T
            }
        }
    }
}
