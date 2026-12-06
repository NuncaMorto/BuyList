package com.buylist.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder
import com.buylist.app.ui.components.AddEditItemSheet
import com.buylist.app.ui.components.ExpressiveFloatingBar
import com.buylist.app.ui.screens.PriorityQueueScreen
import com.buylist.app.ui.screens.RecurringStockScreen
import com.buylist.app.ui.state.AppTab
import com.buylist.app.ui.state.UiEffect
import com.buylist.app.ui.theme.BuyListTheme
import com.buylist.app.ui.theme.ExpressiveMotion

@Composable
fun BuyListAppRoot(
    repository: BuyListRepository,
    sharedLinkHolder: SharedLinkHolder,
) {
    BuyListTheme {
        val viewModel: MainViewModel = viewModel(
            factory = MainViewModel.factory(
                repository = repository,
                sharedLinkHolder = sharedLinkHolder,
            ),
        )
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }

        val queueListState = rememberLazyListState()
        val stockListState = rememberLazyListState()
        val activeListState = when (uiState.activeTab) {
            AppTab.QUEUE -> queueListState
            AppTab.STOCK_AND_HISTORY -> stockListState
        }
        val fabExpanded by rememberIsScrollingUpOrAtTop(activeListState)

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
                        if (result == SnackbarResult.ActionPerformed && effect.undoRestoreItemId != null) {
                            viewModel.restoreBoughtItemById(effect.undoRestoreItemId)
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            AnimatedContent(
                targetState = uiState.activeTab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    val enterSlide = slideInHorizontally(ExpressiveMotion.spatialSpring()) { width ->
                        if (forward) width / 8 else -width / 8
                    }
                    val exitSlide = slideOutHorizontally(ExpressiveMotion.spatialSpring()) { width ->
                        if (forward) -width / 8 else width / 8
                    }
                    (fadeIn(ExpressiveMotion.effectsSpring()) + enterSlide) togetherWith
                        (fadeOut(ExpressiveMotion.effectsSpring()) + exitSlide)
                },
                label = "appTabTransition",
            ) { tab ->
                when (tab) {
                    AppTab.QUEUE -> {
                        PriorityQueueScreen(
                            uiState = uiState,
                            listState = queueListState,
                            onSelectKind = viewModel::selectKindFilter,
                            onSelectCategory = viewModel::selectCategoryFilter,
                            onClearFilters = viewModel::clearFilters,
                            onOpenStockTab = { viewModel.selectTab(AppTab.STOCK_AND_HISTORY) },
                            onMoveQueueItem = viewModel::onMoveQueueItem,
                            onCommitQueueReorder = viewModel::onCommitQueueReorder,
                            onEditItem = viewModel::openEditSheet,
                            onMarkItemBought = viewModel::markItemBought,
                        )
                    }

                    AppTab.STOCK_AND_HISTORY -> {
                        RecurringStockScreen(
                            selectedSubTab = uiState.stockSubTab,
                            boughtRecurringItems = uiState.boughtRecurringItems,
                            boughtHistoryItems = uiState.boughtHistoryItems,
                            listState = stockListState,
                            onSelectSubTab = viewModel::selectStockSubTab,
                            onMarkDepleted = viewModel::markRecurringDepleted,
                            onRestoreToQueue = viewModel::restoreBoughtItem,
                            onEditItem = viewModel::openEditSheet,
                            onDeleteItem = viewModel::deleteItem,
                        )
                    }
                }
            }

            // Snackbar positioned cleanly above the floating navigation island
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
            )

            // Material 3 Expressive Floating Rounded Pill Navigation Island + Companion FAB
            ExpressiveFloatingBar(
                activeTab = uiState.activeTab,
                queueCount = uiState.totalQueueCount,
                stockCount = uiState.boughtRecurringItems.size,
                fabExpanded = fabExpanded,
                onSelectTab = viewModel::selectTab,
                onAddClick = { viewModel.openAddSheet() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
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
                onCurrencyChanged = viewModel::onSheetCurrencyChanged,
                onKindChanged = viewModel::onSheetKindChanged,
                onCategoryChanged = viewModel::onSheetCategoryChanged,
                onRecurrenceModeChanged = viewModel::onSheetRecurrenceModeChanged,
                onIntervalDaysChanged = viewModel::onSheetIntervalDaysChanged,
                onNotesChanged = viewModel::onSheetNotesChanged,
                onSave = viewModel::saveSheetItem,
                onDelete = viewModel::deleteEditingItem,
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
