package com.buylist.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder
import com.buylist.app.model.BuyItem
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.ui.theme.formatPriceInputFromCents
import com.buylist.app.ui.theme.parsePriceInputToCents
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    QUEUE,
    STOCK_AND_HISTORY,
}

data class AddEditSheetState(
    val editingItemId: Long? = null,
    val url: String = "",
    val title: String = "",
    val storeName: String = "",
    val imageUrl: String? = null,
    val priceInput: String = "",
    val currency: String = "BRL",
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

data class SnackbarPayload(
    val message: String,
    val actionLabel: String? = null,
    val undoRestoreItemId: Long? = null,
)

data class MainUiState(
    val activeTab: AppTab = AppTab.QUEUE,
    val selectedKind: ItemKind? = null,
    val selectedCategoryId: Long? = null,
    val visibleQueueItems: List<BuyItem> = emptyList(),
    val totalQueueCount: Int = 0,
    val boughtRecurringItems: List<BuyItem> = emptyList(),
    val boughtHistoryItems: List<BuyItem> = emptyList(),
    val categories: List<Category> = emptyList(),
    val filteredSubtotalCents: Long = 0L,
    val pricedItemCount: Int = 0,
    val totalVisibleCount: Int = 0,
    val sheetState: AddEditSheetState? = null,
    val snackbarMessage: String? = null,
    val snackbarActionLabel: String? = null,
    val undoRestoreItemId: Long? = null,
)

private data class FilterAndUiControls(
    val activeTab: AppTab = AppTab.QUEUE,
    val selectedKind: ItemKind? = null,
    val selectedCategoryId: Long? = null,
    val sheetState: AddEditSheetState? = null,
    val snackbar: SnackbarPayload? = null,
)

class MainViewModel(
    private val repository: BuyListRepository,
    private val sharedLinkHolder: SharedLinkHolder,
) : ViewModel() {

    private val controls = MutableStateFlow(FilterAndUiControls())
    private val optimisticFullOrderIds = MutableStateFlow<List<Long>?>(null)

    @Volatile
    private var latestQueueSnapshot: List<BuyItem> = emptyList()

    private var previewDebounceJob: Job? = null
    private var previewFetchJob: Job? = null
    private var lastAutoFetchedUrl: String? = null

    private val repoStreams = combine(
        repository.observePriorityQueue(),
        repository.observeBoughtRecurringItems(),
        repository.observeBoughtHistory(),
        repository.observeCategories(),
    ) { queue, boughtRecurring, boughtHistory, categories ->
        latestQueueSnapshot = queue
        RepoSnapshot(
            queue = queue,
            boughtRecurring = boughtRecurring,
            boughtHistory = boughtHistory,
            categories = categories,
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        repoStreams,
        controls,
        optimisticFullOrderIds,
    ) { repo, ui, optimisticIds ->
        val orderedQueue = if (optimisticIds != null) {
            val byId = repo.queue.associateBy { it.id }
            val reordered = optimisticIds.mapNotNull { byId[it] }
            val missing = repo.queue.filter { item -> item.id !in optimisticIds.toSet() }
            reordered + missing
        } else {
            repo.queue
        }

        val visibleQueue = orderedQueue.filter { item ->
            val kindOk = ui.selectedKind == null || item.kind == ui.selectedKind
            val categoryOk = ui.selectedCategoryId == null || item.categoryId == ui.selectedCategoryId
            kindOk && categoryOk
        }

        val subtotalCents = visibleQueue.sumOf { it.priceCents ?: 0L }
        val pricedCount = visibleQueue.count { it.priceCents != null }

        MainUiState(
            activeTab = ui.activeTab,
            selectedKind = ui.selectedKind,
            selectedCategoryId = ui.selectedCategoryId,
            visibleQueueItems = visibleQueue,
            totalQueueCount = repo.queue.size,
            boughtRecurringItems = repo.boughtRecurring,
            boughtHistoryItems = repo.boughtHistory,
            categories = repo.categories,
            filteredSubtotalCents = subtotalCents,
            pricedItemCount = pricedCount,
            totalVisibleCount = visibleQueue.size,
            sheetState = ui.sheetState,
            snackbarMessage = ui.snackbar?.message,
            snackbarActionLabel = ui.snackbar?.actionLabel,
            undoRestoreItemId = ui.snackbar?.undoRestoreItemId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MainUiState(),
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
                showSnackbar(message)
            }
        }

        viewModelScope.launch {
            sharedLinkHolder.pendingSharedText
                .filterNotNull()
                .collect { rawSharedText ->
                    sharedLinkHolder.consume()
                    val extractedUrl = repository.extractSharedUrl(rawSharedText) ?: rawSharedText.trim()
                    openAddSheet(initialUrl = extractedUrl)
                    fetchLinkPreviewInternal(rawInput = rawSharedText)
                }
        }
    }

    fun selectTab(tab: AppTab) {
        controls.update { it.copy(activeTab = tab) }
    }

    fun selectKindFilter(kind: ItemKind?) {
        controls.update { it.copy(selectedKind = kind) }
    }

    fun selectCategoryFilter(categoryId: Long?) {
        controls.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun clearFilters() {
        controls.update { it.copy(selectedKind = null, selectedCategoryId = null) }
    }

    fun onMoveQueueItem(fromIndex: Int, toIndex: Int) {
        val visible = uiState.value.visibleQueueItems
        if (fromIndex !in visible.indices || toIndex !in visible.indices || fromIndex == toIndex) {
            return
        }

        val currentFullIds = optimisticFullOrderIds.value ?: latestQueueSnapshot.map { it.id }
        val visibleIds = visible.map { it.id }.toMutableList()
        val movedId = visibleIds.removeAt(fromIndex)
        visibleIds.add(toIndex, movedId)

        val visibleSet = visibleIds.toSet()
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
                    currency = item.currency.ifBlank { "BRL" },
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
                fetchLinkPreviewInternal(rawInput = trimmed)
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
        fetchLinkPreviewInternal(rawInput = currentUrl)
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
            currency = sheet.currency.ifBlank { "BRL" },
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
                controls.update {
                    it.copy(
                        sheetState = null,
                        snackbar = SnackbarPayload(
                            message = if (wasEditing) "Alterações salvas!" else "Item salvo na fila!",
                        ),
                    )
                }
            }.onFailure {
                updateSheet { it.copy(errorMessage = "Não foi possível salvar o item. Tente novamente.") }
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
                    showSnackbar(message)
                } else {
                    showSnackbar(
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
                showSnackbar("\"${item.title}\" voltou para o topo da fila!")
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
                showSnackbar(msg)
            }
        }
    }

    fun deleteItem(item: BuyItem) {
        viewModelScope.launch {
            runCatching {
                repository.deleteItem(item.id)
            }.onSuccess {
                showSnackbar("Item excluído.")
            }
        }
    }

    fun dismissSnackbar() {
        controls.update { it.copy(snackbar = null) }
    }

    private fun fetchLinkPreviewInternal(rawInput: String) {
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
                    val nextTitle = if (current.title.isBlank() && !preview.title.isNullOrBlank()) {
                        preview.title
                    } else {
                        current.title
                    }
                    val nextStore = if (current.storeName.isBlank() && preview.storeName.isNotBlank()) {
                        preview.storeName
                    } else {
                        current.storeName
                    }
                    val nextImage = preview.imageUrl?.takeIf { it.isNotBlank() } ?: current.imageUrl
                    val nextPrice = if (current.priceInput.isBlank() && preview.priceCents != null) {
                        formatPriceInputFromCents(preview.priceCents)
                    } else {
                        current.priceInput
                    }
                    val nextCurrency = if (preview.priceCents != null && preview.currency.isNotBlank()) {
                        preview.currency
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

    private fun showSnackbar(
        message: String,
        actionLabel: String? = null,
        undoRestoreItemId: Long? = null,
    ) {
        controls.update {
            it.copy(
                snackbar = SnackbarPayload(
                    message = message,
                    actionLabel = actionLabel,
                    undoRestoreItemId = undoRestoreItemId,
                ),
            )
        }
    }

    private fun looksLikeHttpUrl(text: String): Boolean {
        if (!text.startsWith("http://", ignoreCase = true) && !text.startsWith("https://", ignoreCase = true)) {
            return false
        }
        val withoutScheme = text.substringAfter("://")
        val host = withoutScheme.substringBefore('/').substringBefore('?')
        return host.contains('.') && host.length >= 4
    }

    private data class RepoSnapshot(
        val queue: List<BuyItem>,
        val boughtRecurring: List<BuyItem>,
        val boughtHistory: List<BuyItem>,
        val categories: List<Category>,
    )

    companion object {
        private const val PREVIEW_DEBOUNCE_MS = 450L

        fun factory(
            repository: BuyListRepository,
            sharedLinkHolder: SharedLinkHolder,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(MainViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return MainViewModel(
                    repository = repository,
                    sharedLinkHolder = sharedLinkHolder,
                ) as T
            }
        }
    }
}
