package com.buylist.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.buylist.app.model.BudgetStrategy
import com.buylist.app.model.BuyItem
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.QueueSortMode
import com.buylist.app.ui.components.BudgetSimulatorCard
import com.buylist.app.ui.components.BuyItemCard
import com.buylist.app.ui.components.segmentedCardPosition
import com.buylist.app.ui.state.MainUiState
import com.buylist.app.ui.state.QueueFinancialSummary
import com.buylist.app.ui.theme.BuyListIcons
import com.buylist.app.ui.theme.LocalItemKindColors
import com.buylist.app.ui.theme.parseCategoryColor
import com.buylist.app.ui.util.formatPrice
import com.buylist.app.ui.util.pluralLabelPtBr

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PriorityQueueScreen(
    uiState: MainUiState,
    listState: LazyListState,
    onToggleHideQueueTotal: () -> Unit,
    onSelectKind: (ItemKind?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onSelectSortMode: (QueueSortMode) -> Unit,
    onSetMonthlyBudgetCents: (Long?) -> Unit,
    onSelectBudgetStrategy: (BudgetStrategy) -> Unit,
    onClearFilters: () -> Unit,
    onOpenStockTab: () -> Unit,
    onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit,
    onCommitQueueReorder: () -> Unit,
    onInspectItem: (BuyItem) -> Unit,
    onDirectEditItem: (BuyItem) -> Unit,
    onMarkItemBought: (BuyItem) -> Unit,
    onArchiveItem: (BuyItem) -> Unit = {},
    onDeleteItem: (BuyItem) -> Unit = {},
    onRefreshPrices: (onlyVisible: Boolean) -> Unit = {},
    onOpenBatchImport: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val categoriesById = remember(uiState.categories) {
        uiState.categories.associateBy { it.id }
    }

    var draggingItemId by remember { mutableStateOf<Long?>(null) }
    var draggingDeltaY by remember { mutableFloatStateOf(0f) }
    var shoppingDayMode by remember { mutableStateOf(false) }
    var boughtInSessionCount by remember { mutableStateOf(0) }

    val latestItems by rememberUpdatedState(uiState.visibleQueueItems)
    val latestOnMove by rememberUpdatedState(onMoveQueueItem)
    val latestOnCommit by rememberUpdatedState(onCommitQueueReorder)

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 124.dp + navBarBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item(key = "editorial_header", contentType = "header") {
            EditorialQueueHeader(
                isRefreshingPrices = uiState.priceRefreshProgress.isRunning || uiState.isAutoChecking,
                hasItemsWithLinks = uiState.visibleQueueItems.any { it.url.isNotBlank() } || uiState.totalQueueCount > 0,
                onRefreshAllPrices = { onRefreshPrices(false) },
                onRefreshVisiblePrices = { onRefreshPrices(true) },
                onOpenBatchImport = onOpenBatchImport,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        if (uiState.priceRefreshProgress.isRunning) {
            item(key = "price_refresh_banner", contentType = "banner") {
                val progress = uiState.priceRefreshProgress
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ContainedLoadingIndicator(modifier = Modifier.size(38.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Atualizando preços (${progress.completed}/${progress.total})...",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            LinearWavyProgressIndicator(
                                progress = { progress.fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp),
                            )
                        }
                    }
                }
            }
        }

        if (uiState.outOfStockQueueCount > 0 && !shoppingDayMode) {
            item(key = "out_of_stock_banner", contentType = "banner") {
                val count = uiState.outOfStockQueueCount
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.OutOfStock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (count == 1) {
                                "1 item esgotado · Arraste para a direita para arquivar ou esquerda para excluir."
                            } else {
                                "$count itens esgotados · Arraste para a direita para arquivar ou esquerda para excluir."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        item(key = "mode_switcher", contentType = "switcher") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                ToggleButton(
                    checked = !shoppingDayMode,
                    onCheckedChange = { selected ->
                        if (selected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            shoppingDayMode = false
                        }
                    },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Planejar", style = MaterialTheme.typography.labelLarge)
                }
                ToggleButton(
                    checked = shoppingDayMode,
                    onCheckedChange = { selected ->
                        if (selected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            shoppingDayMode = true
                        }
                    },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = BuyListIcons.ShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Dia de Compras", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (shoppingDayMode) {
            item(key = "shopping_day_banner") {
                val remaining = uiState.visibleQueueItems.size
                val sessionTotal = (boughtInSessionCount + remaining).coerceAtLeast(1)
                val progress = boughtInSessionCount.toFloat() / sessionTotal.toFloat()
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Modo Dia de Compras",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "$boughtInSessionCount comprados · $remaining faltam",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        LinearWavyProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                        )
                        Text(
                            text = "Deslize qualquer item para a direita para marcar como comprado.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                        )
                    }
                }
            }
        }

        item(key = "financial_summary") {
            ExpressiveFinancialHeroCard(
                summary = uiState.financialSummary,
                stockedRecurringCount = uiState.boughtRecurringItems.size,
                hasActiveFilter = uiState.hasActiveFilter,
                hideQueueTotal = uiState.hideQueueTotal,
                onToggleHideQueueTotal = onToggleHideQueueTotal,
                onOpenStockTab = onOpenStockTab,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        item(key = "budget_simulator") {
            BudgetSimulatorCard(
                monthlyBudgetCents = uiState.monthlyBudgetCents,
                strategy = uiState.budgetStrategy,
                simulation = uiState.budgetSimulation,
                queueSubtotalCents = uiState.financialSummary.primaryBrlCents,
                hideTotal = uiState.hideQueueTotal,
                onSetBudgetCents = onSetMonthlyBudgetCents,
                onSelectStrategy = onSelectBudgetStrategy,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        item(key = "search_and_sort") {
            QueueSearchAndSortRow(
                searchQuery = uiState.searchQuery,
                sortMode = uiState.sortMode,
                onUpdateSearchQuery = onUpdateSearchQuery,
                onSelectSortMode = onSelectSortMode,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        item(key = "filter_selectors") {
            CompactFilterSelectors(
                selectedKind = uiState.selectedKind,
                selectedCategoryId = uiState.selectedCategoryId,
                categories = uiState.categories,
                hasActiveFilter = uiState.hasActiveFilter,
                onSelectKind = onSelectKind,
                onSelectCategory = onSelectCategory,
                onClearFilters = onClearFilters,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        if (uiState.visibleQueueItems.isEmpty()) {
            item(key = "empty_state") {
                if (shoppingDayMode && boughtInSessionCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(MaterialShapes.Sunny.toShape())
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = BuyListIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Text(
                                text = "Compras concluídas!",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Você finalizou $boughtInSessionCount ${if (boughtInSessionCount == 1) "item" else "itens"} nesta sessão.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                            )
                            OutlinedButton(
                                onClick = {
                                    shoppingDayMode = false
                                    boughtInSessionCount = 0
                                },
                                shape = CircleShape,
                            ) {
                                Text("Voltar para Planejar")
                            }
                        }
                    }
                } else {
                    QueueEmptyState(
                        hasItemsInQueue = uiState.totalQueueCount > 0,
                        onClearFilters = onClearFilters,
                    )
                }
            }
        } else if (shoppingDayMode) {
            val totalCount = uiState.visibleQueueItems.size
            val simulation = uiState.budgetSimulation
            itemsIndexed(
                items = uiState.visibleQueueItems,
                key = { _, item -> "shop_${item.id}" },
                contentType = { _, _ -> "shopping_card" },
            ) { index, item ->
                val dismissState = rememberSwipeToDismissBoxState()
                val budgetFit = simulation?.let { item.id in it.includedIds }
                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromEndToStart = false,
                    onDismiss = { value ->
                        if (value == SwipeToDismissBoxValue.StartToEnd) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            boughtInSessionCount += 1
                            onMarkItemBought(item)
                        }
                    },
                    backgroundContent = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = BuyListIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Comprado!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    },
                    modifier = Modifier.animateItem(),
                ) {
                    BuyItemCard(
                        item = item,
                        rankNumber = index + 1,
                        category = item.categoryId?.let { categoriesById[it] },
                        position = segmentedCardPosition(index = index, totalCount = totalCount),
                        isDragging = false,
                        dragHandleModifier = Modifier,
                        onEdit = { onInspectItem(item) },
                        onDirectEdit = { onDirectEditItem(item) },
                        onMarkBought = {
                            boughtInSessionCount += 1
                            onMarkItemBought(item)
                        },
                        storeDisplayMode = uiState.storeDisplayMode,
                        budgetFit = budgetFit,
                        showDragHandle = false,
                        priceSnapshots = uiState.priceSnapshotsByItemId[item.id].orEmpty(),
                    )
                }
            }
        } else if (uiState.sortMode == QueueSortMode.GROUP_BY_STORE) {
            val grouped = uiState.visibleQueueItems.groupBy { it.storeName.ifBlank { "Sem loja" } }
            val simulation = uiState.budgetSimulation
            grouped.forEach { (store, storeItems) ->
                val storeTotalCents = storeItems.sumOf { item ->
                    val unit = item.priceCents ?: 0L
                    if (unit > 0L && item.currency.equals("BRL", ignoreCase = true)) {
                        unit * item.quantity.coerceAtLeast(1)
                    } else {
                        0L
                    }
                }
                item(key = "store_header_$store", contentType = "store_header") {
                    StoreGroupHeader(
                        storeName = store,
                        itemCount = storeItems.size,
                        subtotalCents = storeTotalCents,
                        hideTotal = uiState.hideQueueTotal,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                }
                itemsIndexed(
                    items = storeItems,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "queue_card" },
                ) { index, item ->
                    val budgetFit = simulation?.let { item.id in it.includedIds }
                    QueueSwipeActionWrapper(
                        enabled = true,
                        onArchive = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onArchiveItem(item)
                        },
                        onDelete = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDeleteItem(item)
                        },
                        modifier = Modifier.animateItem(),
                    ) {
                        BuyItemCard(
                            item = item,
                            rankNumber = item.priorityRank + 1,
                            category = item.categoryId?.let { categoriesById[it] },
                            position = segmentedCardPosition(index = index, totalCount = storeItems.size),
                            isDragging = false,
                            dragHandleModifier = Modifier,
                            onEdit = { onInspectItem(item) },
                            onDirectEdit = { onDirectEditItem(item) },
                            onMarkBought = { onMarkItemBought(item) },
                            storeDisplayMode = uiState.storeDisplayMode,
                            budgetFit = budgetFit,
                            showDragHandle = false,
                            priceSnapshots = uiState.priceSnapshotsByItemId[item.id].orEmpty(),
                        )
                    }
                }
            }
        } else {
            val totalCount = uiState.visibleQueueItems.size
            val canDrag = uiState.sortMode == QueueSortMode.MANUAL_PRIORITY
            val simulation = uiState.budgetSimulation
            itemsIndexed(
                items = uiState.visibleQueueItems,
                key = { _, item -> item.id },
                contentType = { _, _ -> "queue_card" },
            ) { index, item ->
                val isDragging = canDrag && draggingItemId == item.id
                val position = segmentedCardPosition(index = index, totalCount = totalCount)
                val budgetFit = simulation?.let { item.id in it.includedIds }
                val dragHandleModifier = if (canDrag) {
                    Modifier.pointerInput(item.id) {
                        detectDragGestures(
                            onDragStart = {
                                draggingItemId = item.id
                                draggingDeltaY = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = {
                                draggingItemId = null
                                draggingDeltaY = 0f
                                latestOnCommit()
                            },
                            onDragCancel = {
                                draggingItemId = null
                                draggingDeltaY = 0f
                                latestOnCommit()
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                draggingDeltaY += dragAmount.y

                                val itemsNow = latestItems
                                val currentIdx = itemsNow.indexOfFirst { it.id == item.id }
                                if (currentIdx == -1) return@detectDragGestures

                                val visibleInfos = listState.layoutInfo.visibleItemsInfo
                                val currentInfo = visibleInfos.firstOrNull { it.key == item.id }
                                    ?: return@detectDragGestures
                                val draggedCenterY = currentInfo.offset + currentInfo.size / 2f + draggingDeltaY

                                if (dragAmount.y > 0f && currentIdx < itemsNow.lastIndex) {
                                    val nextItem = itemsNow[currentIdx + 1]
                                    val nextInfo = visibleInfos.firstOrNull { it.key == nextItem.id }
                                    if (nextInfo != null && draggedCenterY > nextInfo.offset + nextInfo.size / 2f) {
                                        latestOnMove(currentIdx, currentIdx + 1)
                                        draggingDeltaY -= (nextInfo.offset - currentInfo.offset)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else if (dragAmount.y < 0f && currentIdx > 0) {
                                    val prevItem = itemsNow[currentIdx - 1]
                                    val prevInfo = visibleInfos.firstOrNull { it.key == prevItem.id }
                                    if (prevInfo != null && draggedCenterY < prevInfo.offset + prevInfo.size / 2f) {
                                        latestOnMove(currentIdx, currentIdx - 1)
                                        draggingDeltaY -= (prevInfo.offset - currentInfo.offset)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                }

                val itemPlacementModifier = if (isDragging) {
                    Modifier
                } else {
                    Modifier.animateItem()
                }

                QueueSwipeActionWrapper(
                    enabled = draggingItemId == null,
                    onArchive = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onArchiveItem(item)
                    },
                    onDelete = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDeleteItem(item)
                    },
                    modifier = itemPlacementModifier
                        .zIndex(if (isDragging) 2f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) draggingDeltaY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        },
                ) {
                    BuyItemCard(
                        item = item,
                        rankNumber = index + 1,
                        category = item.categoryId?.let { categoriesById[it] },
                        position = position,
                        isDragging = isDragging,
                        dragHandleModifier = dragHandleModifier,
                        onEdit = { onInspectItem(item) },
                        onDirectEdit = { onDirectEditItem(item) },
                        onMarkBought = { onMarkItemBought(item) },
                        storeDisplayMode = uiState.storeDisplayMode,
                        budgetFit = budgetFit,
                        showDragHandle = canDrag,
                        priceSnapshots = uiState.priceSnapshotsByItemId[item.id].orEmpty(),
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueSwipeActionWrapper(
    enabled: Boolean,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState()

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = enabled,
        enableDismissFromEndToStart = enabled,
        onDismiss = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onArchive()
                SwipeToDismissBoxValue.EndToStart -> onDelete()
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val isArchive = direction == SwipeToDismissBoxValue.StartToEnd
            val bgColor by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.tertiaryContainer
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                    SwipeToDismissBoxValue.Settled -> MaterialTheme.colorScheme.surfaceContainerLow
                },
                label = "queueSwipeBg",
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (isArchive) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.Archive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            text = "Arquivar",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Excluir",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Icon(
                            imageVector = BuyListIcons.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        },
        modifier = modifier,
    ) {
        content()
    }
}

@Composable
private fun QueueSearchAndSortRow(
    searchQuery: String,
    sortMode: QueueSortMode,
    onUpdateSearchQuery: (String) -> Unit,
    onSelectSortMode: (QueueSortMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onUpdateSearchQuery,
            placeholder = {
                Text(
                    text = "Buscar produto ou loja...",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = BuyListIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onUpdateSearchQuery("") }) {
                        Icon(
                            imageVector = BuyListIcons.Close,
                            contentDescription = "Limpar busca",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f),
        )

        Box {
            Surface(
                onClick = { sortMenuExpanded = true },
                shape = CircleShape,
                color = if (sortMode == QueueSortMode.MANUAL_PRIORITY) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = sortMode.labelPtBr,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (sortMode == QueueSortMode.MANUAL_PRIORITY) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = BuyListIcons.ExpandMore,
                        contentDescription = "Ordenar fila",
                        tint = if (sortMode == QueueSortMode.MANUAL_PRIORITY) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
            ) {
                QueueSortMode.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.labelPtBr,
                                fontWeight = if (option == sortMode) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            sortMenuExpanded = false
                            onSelectSortMode(option)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StoreGroupHeader(
    storeName: String,
    itemCount: Int,
    subtotalCents: Long,
    hideTotal: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = storeName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = if (itemCount == 1) "1 item" else "$itemCount itens",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        if (subtotalCents > 0L) {
            Text(
                text = if (hideTotal) "R$ •••" else formatPrice(subtotalCents, "BRL"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditorialQueueHeader(
    isRefreshingPrices: Boolean,
    hasItemsWithLinks: Boolean,
    onRefreshAllPrices: () -> Unit,
    onRefreshVisiblePrices: () -> Unit,
    onOpenBatchImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var splitMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Fila de Compras",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Box {
            SplitButtonLayout(
                leadingButton = {
                    SplitButtonDefaults.LeadingButton(
                        onClick = onRefreshAllPrices,
                        enabled = !isRefreshingPrices && hasItemsWithLinks,
                    ) {
                        Icon(
                            imageVector = BuyListIcons.RecurringCycle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = if (isRefreshingPrices) "Sync..." else "Preços",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                trailingButton = {
                    SplitButtonDefaults.TrailingButton(
                        checked = splitMenuExpanded,
                        onCheckedChange = { splitMenuExpanded = it },
                    ) {
                        Icon(
                            imageVector = BuyListIcons.ExpandMore,
                            contentDescription = "Mais ações de preço",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
            )

            DropdownMenu(
                expanded = splitMenuExpanded,
                onDismissRequest = { splitMenuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Atualizar preços filtrados") },
                    enabled = !isRefreshingPrices && hasItemsWithLinks,
                    onClick = {
                        splitMenuExpanded = false
                        onRefreshVisiblePrices()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Importar vários links") },
                    onClick = {
                        splitMenuExpanded = false
                        onOpenBatchImport()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpressiveFinancialHeroCard(
    summary: QueueFinancialSummary,
    stockedRecurringCount: Int,
    hasActiveFilter: Boolean,
    hideQueueTotal: Boolean,
    onToggleHideQueueTotal: () -> Unit,
    onOpenStockTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kindColors = LocalItemKindColors.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (hasActiveFilter) "Subtotal filtrado" else "Subtotal da fila",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                    )
                    IconButton(
                        onClick = onToggleHideQueueTotal,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = if (hideQueueTotal) {
                                BuyListIcons.VisibilityOff
                            } else {
                                BuyListIcons.Visibility
                            },
                            contentDescription = if (hideQueueTotal) {
                                "Mostrar valor total da fila"
                            } else {
                                "Esconder valor total da fila"
                            },
                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                ) {
                    val countLabel = if (summary.totalVisibleCount == 1) {
                        "1 item"
                    } else {
                        "${summary.totalVisibleCount} itens"
                    }
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            AnimatedContent(
                targetState = hideQueueTotal,
                label = "queueTotalVisibility",
            ) { hidden ->
                Text(
                    text = if (hidden) "R$ •••••" else formatPrice(summary.primaryBrlCents, "BRL"),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            // Secondary foreign currency pills
            if (summary.foreignTotals.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    summary.foreignTotals.forEach { foreign ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
                        ) {
                            Text(
                                text = if (hideQueueTotal) {
                                    "+ ${foreign.currency} ••••"
                                } else {
                                    "+ ${formatPrice(foreign.totalCents, foreign.currency)}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // 3-segment proportional bar for Recorrentes / Necessidades / Supérfluos
            val nonZeroBreakdowns = summary.kindBreakdowns.filter { it.count > 0 }
            if (nonZeroBreakdowns.isNotEmpty()) {
                val totalBrl = nonZeroBreakdowns.sumOf { it.brlCents }
                val useBrlWeights = totalBrl > 0L

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    nonZeroBreakdowns.forEach { segment ->
                        val weight = if (useBrlWeights) {
                            if (segment.brlCents > 0L) segment.brlCents.toFloat() else (totalBrl * 0.04f)
                        } else {
                            segment.count.toFloat()
                        }
                        if (weight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(kindColors.forKind(segment.kind).accent),
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    nonZeroBreakdowns.forEach { segment ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(kindColors.forKind(segment.kind).accent),
                            )
                            Text(
                                text = "${segment.kind.pluralLabelPtBr()} (${segment.count})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }

            val missingPriceCount = summary.totalVisibleCount - summary.pricedItemCount
            if (missingPriceCount > 0) {
                Text(
                    text = if (missingPriceCount == 1) {
                        "1 item sem preço informado"
                    } else {
                        "$missingPriceCount itens sem preço informado"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.76f),
                )
            }

            if (stockedRecurringCount > 0) {
                Surface(
                    onClick = onOpenStockTab,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.RecurringCycle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (stockedRecurringCount == 1) {
                                "1 recorrente em estoque • Ver"
                            } else {
                                "$stockedRecurringCount recorrentes em estoque • Ver"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
    }
}

private data class KindFilterOption(
    val kind: ItemKind?,
    val label: String,
)

private val KIND_FILTER_OPTIONS = listOf(
    KindFilterOption(kind = null, label = "Todos"),
    KindFilterOption(kind = ItemKind.RECURRING, label = "Recorrentes"),
    KindFilterOption(kind = ItemKind.NEED, label = "Necessidades"),
    KindFilterOption(kind = ItemKind.WANT, label = "Supérfluos"),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CompactFilterSelectors(
    selectedKind: ItemKind?,
    selectedCategoryId: Long?,
    categories: List<Category>,
    hasActiveFilter: Boolean,
    onSelectKind: (ItemKind?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kindColors = LocalItemKindColors.current
    var kindMenuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }

    val selectedKindOption = KIND_FILTER_OPTIONS.firstOrNull { it.kind == selectedKind }
        ?: KIND_FILTER_OPTIONS.first()
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Selector 1: Kind dropdown
        Box(modifier = Modifier.weight(1f)) {
            val isKindActive = selectedKind != null
            val kindContainer by animateColorAsState(
                targetValue = if (selectedKind != null) {
                    kindColors.forKind(selectedKind).container
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "kindSelectorContainer",
            )
            val kindContent by animateColorAsState(
                targetValue = if (selectedKind != null) {
                    kindColors.forKind(selectedKind).onContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "kindSelectorContent",
            )

            FilterSelectorButton(
                label = if (isKindActive) selectedKindOption.label else "Tipo: Todos",
                selected = isKindActive,
                containerColor = kindContainer,
                contentColor = kindContent,
                borderColor = if (selectedKind != null) {
                    kindColors.forKind(selectedKind).accent.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                },
                onClick = { kindMenuExpanded = true },
            )

            DropdownMenu(
                expanded = kindMenuExpanded,
                onDismissRequest = { kindMenuExpanded = false },
                shape = RoundedCornerShape(18.dp),
            ) {
                KIND_FILTER_OPTIONS.forEach { option ->
                    val isSelected = selectedKind == option.kind
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = BuyListIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            kindMenuExpanded = false
                            onSelectKind(option.kind)
                        },
                    )
                }
            }
        }

        // Selector 2: Category dropdown
        Box(modifier = Modifier.weight(1f)) {
            val isCategoryActive = selectedCategory != null
            val categoryContainer by animateColorAsState(
                targetValue = if (isCategoryActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "categorySelectorContainer",
            )
            val categoryContent by animateColorAsState(
                targetValue = if (isCategoryActive) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "categorySelectorContent",
            )

            FilterSelectorButton(
                label = selectedCategory?.name ?: "Categoria",
                selected = isCategoryActive,
                containerColor = categoryContainer,
                contentColor = categoryContent,
                borderColor = if (isCategoryActive) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                },
                leadingIcon = {
                    val iconVector = if (selectedCategory != null) {
                        BuyListIcons.categoryIconFor(selectedCategory.iconName)
                    } else {
                        BuyListIcons.Tag
                    }
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = categoryContent,
                        modifier = Modifier.size(16.dp),
                    )
                },
                onClick = { categoryMenuExpanded = true },
            )

            DropdownMenu(
                expanded = categoryMenuExpanded,
                onDismissRequest = { categoryMenuExpanded = false },
                shape = RoundedCornerShape(18.dp),
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Todas as categorias",
                            fontWeight = if (selectedCategoryId == null) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    trailingIcon = if (selectedCategoryId == null) {
                        {
                            Icon(
                                imageVector = BuyListIcons.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        categoryMenuExpanded = false
                        onSelectCategory(null)
                    },
                )
                categories.forEach { category ->
                    val isSelected = selectedCategoryId == category.id
                    val accentColor = parseCategoryColor(
                        colorHex = category.colorHex,
                        fallback = MaterialTheme.colorScheme.secondary,
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = BuyListIcons.categoryIconFor(category.iconName),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        text = {
                            Text(
                                text = category.name,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = BuyListIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            categoryMenuExpanded = false
                            onSelectCategory(category.id)
                        },
                    )
                }
            }
        }

        AnimatedVisibility(visible = hasActiveFilter) {
            Surface(
                onClick = onClearFilters,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = BuyListIcons.Close,
                        contentDescription = "Limpar filtros",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterSelectorButton(
    label: String,
    selected: Boolean,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = BuyListIcons.ExpandMore,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun QueueEmptyState(
    hasItemsInQueue: Boolean,
    onClearFilters: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (hasItemsInQueue) {
                    BuyListIcons.FilterOff
                } else {
                    BuyListIcons.ShoppingBag
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = if (hasItemsInQueue) {
                    "Nenhum item com esses filtros"
                } else {
                    "Sua fila de compras está vazia"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (hasItemsInQueue) {
                    "Tente escolher outro tipo ou categoria para visualizar seus itens."
                } else {
                    "Compartilhe um link de qualquer loja ou toque em + para montar sua fila."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (hasItemsInQueue) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onClearFilters,
                    shape = CircleShape,
                ) {
                    Text("Limpar filtros")
                }
            }
        }
    }
}
