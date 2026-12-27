package com.buylist.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buylist.app.data.preferences.AppPreferencesRepository
import com.buylist.app.data.update.AppUpdateManager
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder
import com.buylist.app.ui.components.AddEditItemSheet
import com.buylist.app.ui.components.BatchImportSheet
import com.buylist.app.ui.components.ExpressiveFloatingBar
import com.buylist.app.ui.components.ProductSearchDetailSheet
import com.buylist.app.ui.screens.ItemDetailOverlay
import com.buylist.app.ui.screens.PriorityQueueScreen
import com.buylist.app.ui.screens.ProductSearchScreen
import com.buylist.app.ui.screens.RecurringStockScreen
import com.buylist.app.ui.screens.SettingsScreen
import com.buylist.app.ui.state.AppTab
import com.buylist.app.ui.state.UiEffect
import com.buylist.app.ui.theme.BuyListTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun BuyListAppRoot(
    repository: BuyListRepository,
    sharedLinkHolder: SharedLinkHolder,
    preferencesRepository: AppPreferencesRepository,
    updateManager: AppUpdateManager,
) {
    val viewModel: MainViewModel = viewModel(
        factory = MainViewModel.factory(
            repository = repository,
            sharedLinkHolder = sharedLinkHolder,
            preferencesRepository = preferencesRepository,
            updateManager = updateManager,
        ),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Check queue items on entering/returning to the app
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.triggerAutoCheckIfStale(force = false)
    }

    // Periodic foreground check that pauses automatically when backgrounded
    LaunchedEffect(lifecycleOwner, uiState.autoCheckIntervalMinutes) {
        val intervalMinutes = uiState.autoCheckIntervalMinutes
        if (intervalMinutes <= 0) return@LaunchedEffect
        val intervalMs = intervalMinutes * 60_000L
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(intervalMs)
                viewModel.triggerAutoCheckIfStale(force = true)
            }
        }
    }

    BuyListTheme(colorSchemeMode = uiState.colorSchemeMode) {
        val snackbarHostState = remember { SnackbarHostState() }

        val queueListState = rememberLazyListState()
        val searchListState = rememberLazyListState()
        val stockListState = rememberLazyListState()
        val settingsListState = rememberLazyListState()
        val activeListState = when (uiState.activeTab) {
            AppTab.QUEUE -> queueListState
            AppTab.SEARCH -> searchListState
            AppTab.STOCK_AND_HISTORY -> stockListState
            AppTab.SETTINGS -> settingsListState
        }
        val toolbarExpanded by rememberIsScrollingUpOrAtTop(activeListState)

        LaunchedEffect(viewModel) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is UiEffect.ShowSnackbar -> {
                        val result = snackbarHostState.showSnackbar(
                            message = effect.message,
                            actionLabel = effect.actionLabel,
                            withDismissAction = true,
                            duration = if (effect.actionLabel != null) {
                                SnackbarDuration.Long
                            } else {
                                SnackbarDuration.Short
                            },
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            when {
                                effect.undoRestoreItemId != null ->
                                    viewModel.restoreBoughtItemById(effect.undoRestoreItemId)
                                effect.undoRestoreDeletedItem != null ->
                                    viewModel.restoreDeletedItem(effect.undoRestoreDeletedItem)
                            }
                        }
                    }
                }
            }
        }

        val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
        val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        var inspectingItemId by remember { mutableStateOf<Long?>(null) }
        val inspectingItem = remember(
            inspectingItemId,
            uiState.visibleQueueItems,
            uiState.boughtRecurringItems,
            uiState.boughtHistoryItems,
            uiState.archivedItems,
        ) {
            val id = inspectingItemId ?: return@remember null
            uiState.visibleQueueItems.firstOrNull { it.id == id }
                ?: uiState.boughtRecurringItems.firstOrNull { it.id == id }
                ?: uiState.boughtHistoryItems.firstOrNull { it.id == id }
                ?: uiState.archivedItems.firstOrNull { it.id == id }
        }

        SharedTransitionLayout {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
            AnimatedContent(
                targetState = uiState.activeTab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    val enterSlide = slideInHorizontally(spatialSpec) { width ->
                        if (forward) width / 8 else -width / 8
                    }
                    val exitSlide = slideOutHorizontally(spatialSpec) { width ->
                        if (forward) -width / 8 else width / 8
                    }
                    (fadeIn(effectsSpec) + enterSlide) togetherWith
                        (fadeOut(effectsSpec) + exitSlide)
                },
                label = "appTabTransition",
            ) { tab ->
                when (tab) {
                    AppTab.QUEUE -> {
                        PriorityQueueScreen(
                            uiState = uiState,
                            listState = queueListState,
                            onToggleHideQueueTotal = viewModel::toggleHideQueueTotal,
                            onSelectKind = viewModel::selectKindFilter,
                            onSelectCategory = viewModel::selectCategoryFilter,
                            onUpdateSearchQuery = viewModel::updateSearchQuery,
                            onSelectSortMode = viewModel::selectSortMode,
                            onSetMonthlyBudgetCents = viewModel::setMonthlyBudgetCents,
                            onSelectBudgetStrategy = viewModel::setBudgetStrategy,
                            onClearFilters = viewModel::clearFilters,
                            onOpenStockTab = { viewModel.selectTab(AppTab.STOCK_AND_HISTORY) },
                            onMoveQueueItem = viewModel::onMoveQueueItem,
                            onCommitQueueReorder = viewModel::onCommitQueueReorder,
                            onInspectItem = { item -> inspectingItemId = item.id },
                            onDirectEditItem = viewModel::openEditSheet,
                            onMarkItemBought = viewModel::markItemBought,
                            onArchiveItem = viewModel::archiveItem,
                            onDeleteItem = viewModel::deleteItemFromQueue,
                            onRefreshPrices = viewModel::refreshQueuePrices,
                            onOpenBatchImport = viewModel::openBatchImportSheet,
                        )
                    }

                    AppTab.SEARCH -> {
                        ProductSearchScreen(
                            state = uiState.productSearch,
                            queuedNormalizedUrls = uiState.queuedNormalizedUrls,
                            listState = searchListState,
                            onQueryChanged = viewModel::updateProductSearchQuery,
                            onExecuteSearch = viewModel::executeProductSearch,
                            onClearSearch = viewModel::clearProductSearch,
                            onSelectSegment = viewModel::selectProductSearchSegment,
                            onSelectStoreFilter = viewModel::selectSearchStoreFilter,
                            onSelectSizeFilter = viewModel::selectSearchSizeFilter,
                            onSelectSortMode = viewModel::selectSearchSortMode,
                            onClearLocalFilters = viewModel::clearProductSearchFilters,
                            onInspectProduct = viewModel::openSearchProductDetail,
                            onQuickAdd = viewModel::quickAddSearchHit,
                        )
                    }

                    AppTab.STOCK_AND_HISTORY -> {
                        RecurringStockScreen(
                            selectedSubTab = uiState.stockSubTab,
                            boughtRecurringItems = uiState.boughtRecurringItems,
                            boughtHistoryItems = uiState.boughtHistoryItems,
                            archivedItems = uiState.archivedItems,
                            monthlyRecurringCostCents = uiState.monthlyRecurringCostCents,
                            hideTotal = uiState.hideQueueTotal,
                            listState = stockListState,
                            onSelectSubTab = viewModel::selectStockSubTab,
                            onMarkDepleted = viewModel::markRecurringDepleted,
                            onRestoreToQueue = viewModel::restoreBoughtItem,
                            onEditItem = viewModel::openEditSheet,
                            onDeleteItem = viewModel::deleteItem,
                        )
                    }

                    AppTab.SETTINGS -> {
                        SettingsScreen(
                            colorSchemeMode = uiState.colorSchemeMode,
                            storeDisplayMode = uiState.storeDisplayMode,
                            autoCheckIntervalMinutes = uiState.autoCheckIntervalMinutes,
                            categories = uiState.categories,
                            updateState = uiState.updateState,
                            currentAppVersion = uiState.currentAppVersion,
                            listState = settingsListState,
                            onSelectColorSchemeMode = viewModel::setColorSchemeMode,
                            onSelectStoreDisplayMode = viewModel::setStoreDisplayMode,
                            onSelectAutoCheckIntervalMinutes = viewModel::setAutoCheckIntervalMinutes,
                            onCreateCategory = viewModel::createCategory,
                            onDeleteCategory = viewModel::deleteCategory,
                            onCheckForUpdates = viewModel::checkForAppUpdates,
                            onDownloadAndInstallUpdate = viewModel::startAppUpdateDownload,
                            onResumePendingInstall = viewModel::resumePendingAppInstall,
                            onExportBackupJson = viewModel::exportBackupJson,
                            onImportBackupJson = viewModel::importBackupJson,
                            onShareQueueText = viewModel::buildShareableQueueText,
                        )
                    }
                }
            }

            // Snackbar positioned cleanly above the floating toolbar island
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
            )

            // Material 3 Expressive HorizontalFloatingToolbar + Companion Expressive FAB
            ExpressiveFloatingBar(
                activeTab = uiState.activeTab,
                queueCount = uiState.totalQueueCount,
                stockCount = uiState.boughtRecurringItems.size,
                toolbarExpanded = toolbarExpanded,
                onSelectTab = viewModel::selectTab,
                onAddClick = { viewModel.openAddSheet() },
                onPasteFromClipboard = viewModel::openAddSheetFromClipboard,
                onBatchImportClick = viewModel::openBatchImportSheet,
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            AnimatedVisibility(
                visible = inspectingItem != null,
                enter = fadeIn(effectsSpec) + scaleIn(initialScale = 0.94f),
                exit = fadeOut(effectsSpec) + scaleOut(targetScale = 0.94f),
            ) {
                val target = inspectingItem
                if (target != null) {
                    ItemDetailOverlay(
                        item = target,
                        category = target.categoryId?.let { id ->
                            uiState.categories.firstOrNull { it.id == id }
                        },
                        priceSnapshots = uiState.priceSnapshotsByItemId[target.id].orEmpty(),
                        animatedVisibilityScope = this,
                        onClose = { inspectingItemId = null },
                        onEdit = {
                            inspectingItemId = null
                            viewModel.openEditSheet(target)
                        },
                        onMarkBought = { viewModel.markItemBought(target) },
                    )
                }
            }
        }
        }

        val currentSheet = uiState.sheetState
        if (currentSheet != null) {
            AddEditItemSheet(
                state = currentSheet,
                categories = uiState.categories,
                onDismiss = viewModel::dismissSheet,
                onUrlChanged = viewModel::onSheetUrlChanged,
                onTriggerPreview = viewModel::triggerLinkPreview,
                onTitleChanged = viewModel::onSheetTitleChanged,
                onStoreNameChanged = viewModel::onSheetStoreNameChanged,
                onPriceChanged = viewModel::onSheetPriceInputChanged,
                onTargetPriceChanged = viewModel::onSheetTargetPriceChanged,
                onCurrencyChanged = viewModel::onSheetCurrencyChanged,
                onQuantityChanged = viewModel::onSheetQuantityChanged,
                onKindChanged = viewModel::onSheetKindChanged,
                onCategoryChanged = viewModel::onSheetCategoryChanged,
                onRecurrenceModeChanged = viewModel::onSheetRecurrenceModeChanged,
                onIntervalDaysChanged = viewModel::onSheetIntervalDaysChanged,
                onNotesChanged = viewModel::onSheetNotesChanged,
                onSave = viewModel::saveSheetItem,
                onDelete = viewModel::deleteEditingItem,
            )
        }

        val batchImport = uiState.batchImportState
        if (batchImport != null) {
            BatchImportSheet(
                state = batchImport,
                onExtractUrls = viewModel::extractUrlsForBatch,
                onDismiss = viewModel::dismissBatchImportSheet,
                onStartImport = viewModel::startBatchImport,
            )
        }

        val searchDetail = uiState.productSearch.detailSheet
        if (searchDetail != null) {
            val normalizedUrl = remember(searchDetail.hit.url) {
                MainViewModel.normalizeComparableUrl(searchDetail.hit.url)
            }
            val isAlreadyInQueue = normalizedUrl.isNotEmpty() &&
                normalizedUrl in uiState.queuedNormalizedUrls
            ProductSearchDetailSheet(
                state = searchDetail,
                categories = uiState.categories,
                isAlreadyInQueue = isAlreadyInQueue,
                onDismiss = viewModel::dismissSearchProductDetail,
                onSelectVariant = viewModel::selectDetailVariant,
                onSelectKind = viewModel::selectDetailKind,
                onSelectCategory = viewModel::selectDetailCategory,
                onAddToQueue = viewModel::addSelectedSearchProductToQueue,
                onOpenInAddEdit = viewModel::openAddEditFromSearchDetail,
            )
        }
    }
}

@Composable
private fun rememberIsScrollingUpOrAtTop(listState: LazyListState): androidx.compose.runtime.State<Boolean> {
    var previousIndex by remember(listState) { mutableIntStateOf(listState.firstVisibleItemIndex) }
    var previousScrollOffset by remember(listState) { mutableIntStateOf(listState.firstVisibleItemScrollOffset) }

    return remember(listState) {
        derivedStateOf {
            val currentIndex = listState.firstVisibleItemIndex
            val currentOffset = listState.firstVisibleItemScrollOffset
            val expanded = when {
                currentIndex == 0 && currentOffset < 24 -> true
                currentIndex != previousIndex -> previousIndex > currentIndex
                else -> previousScrollOffset >= currentOffset
            }
            previousIndex = currentIndex
            previousScrollOffset = currentOffset
            expanded
        }
    }
}
