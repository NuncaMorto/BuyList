package com.buylist.app.ui.screens

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.buylist.app.model.BuyItem
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.ui.components.BuyItemCard
import com.buylist.app.ui.components.segmentedCardPosition
import com.buylist.app.ui.state.MainUiState
import com.buylist.app.ui.state.QueueFinancialSummary
import com.buylist.app.ui.theme.BuyListIcons
import com.buylist.app.ui.theme.LocalItemKindColors
import com.buylist.app.ui.theme.parseCategoryColor
import com.buylist.app.ui.util.formatPrice
import com.buylist.app.ui.util.pluralLabelPtBr

@Composable
fun PriorityQueueScreen(
    uiState: MainUiState,
    listState: LazyListState,
    useDynamicColor: Boolean,
    onToggleDynamicColor: () -> Unit,
    onSelectKind: (ItemKind?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenStockTab: () -> Unit,
    onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit,
    onCommitQueueReorder: () -> Unit,
    onEditItem: (BuyItem) -> Unit,
    onMarkItemBought: (BuyItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val categoriesById = remember(uiState.categories) {
        uiState.categories.associateBy { it.id }
    }

    var draggingItemId by remember { mutableStateOf<Long?>(null) }
    var draggingDeltaY by remember { mutableFloatStateOf(0f) }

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
        item(key = "editorial_header") {
            EditorialQueueHeader(
                useDynamicColor = useDynamicColor,
                onToggleDynamicColor = onToggleDynamicColor,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        item(key = "financial_summary") {
            ExpressiveFinancialHeroCard(
                summary = uiState.financialSummary,
                stockedRecurringCount = uiState.boughtRecurringItems.size,
                hasActiveFilter = uiState.hasActiveFilter,
                onOpenStockTab = onOpenStockTab,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        item(key = "filter_rails") {
            ExpressiveFilterRails(
                selectedKind = uiState.selectedKind,
                selectedCategoryId = uiState.selectedCategoryId,
                categories = uiState.categories,
                onSelectKind = onSelectKind,
                onSelectCategory = onSelectCategory,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        if (uiState.visibleQueueItems.isEmpty()) {
            item(key = "empty_state") {
                QueueEmptyState(
                    hasItemsInQueue = uiState.totalQueueCount > 0,
                    onClearFilters = onClearFilters,
                )
            }
        } else {
            val totalCount = uiState.visibleQueueItems.size
            itemsIndexed(
                items = uiState.visibleQueueItems,
                key = { _, item -> item.id },
            ) { index, item ->
                val isDragging = draggingItemId == item.id
                val position = segmentedCardPosition(index = index, totalCount = totalCount)
                val dragHandleModifier = Modifier.pointerInput(item.id) {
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

                val itemPlacementModifier = if (isDragging) {
                    Modifier
                } else {
                    Modifier.animateItem()
                }

                BuyItemCard(
                    item = item,
                    rankNumber = index + 1,
                    category = item.categoryId?.let { categoriesById[it] },
                    position = position,
                    isDragging = isDragging,
                    dragHandleModifier = dragHandleModifier,
                    onEdit = { onEditItem(item) },
                    onMarkBought = { onMarkItemBought(item) },
                    modifier = itemPlacementModifier
                        .zIndex(if (isDragging) 2f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) draggingDeltaY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        },
                )
            }
        }
    }
}

@Composable
private fun EditorialQueueHeader(
    useDynamicColor: Boolean,
    onToggleDynamicColor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "BuyList",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Surface(
                onClick = onToggleDynamicColor,
                shape = CircleShape,
                color = if (useDynamicColor) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = BuyListIcons.Palette,
                        contentDescription = "Alternar tema dinâmico",
                        tint = if (useDynamicColor) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (useDynamicColor) "Material You" else "Emerald",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (useDynamicColor) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        } else {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = "Offline • Local",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                Text(
                    text = if (hasActiveFilter) "Subtotal filtrado" else "Subtotal da fila",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                )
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

            Text(
                text = formatPrice(summary.primaryBrlCents, "BRL"),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )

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
                                text = "+ ${formatPrice(foreign.totalCents, foreign.currency)}",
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
private fun ExpressiveFilterRails(
    selectedKind: ItemKind?,
    selectedCategoryId: Long?,
    categories: List<Category>,
    onSelectKind: (ItemKind?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val kindColors = LocalItemKindColors.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Row 1: Official Material 3 Expressive Connected ButtonGroup + ToggleButton
        ButtonGroup(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            KIND_FILTER_OPTIONS.forEachIndexed { index, option ->
                val isSelected = selectedKind == option.kind
                val shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    KIND_FILTER_OPTIONS.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
                val checkedContainer = if (option.kind != null) {
                    kindColors.forKind(option.kind).container
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
                val checkedContent = if (option.kind != null) {
                    kindColors.forKind(option.kind).onContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                }

                ToggleButton(
                    checked = isSelected,
                    onCheckedChange = {
                        val next = if (option.kind == null) {
                            null
                        } else if (selectedKind == option.kind) {
                            null
                        } else {
                            option.kind
                        }
                        onSelectKind(next)
                    },
                    shapes = shapes,
                    colors = ToggleButtonDefaults.toggleButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkedContainerColor = checkedContainer,
                        checkedContentColor = checkedContent,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // Row 2: Category Full-Pills with real vector icons
        if (categories.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "category_all") {
                    ExpressiveFilterPill(
                        label = "Todas",
                        selected = selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                    )
                }
                items(
                    items = categories,
                    key = { it.id },
                ) { category ->
                    val selected = selectedCategoryId == category.id
                    val accentColor = parseCategoryColor(
                        colorHex = category.colorHex,
                        fallback = MaterialTheme.colorScheme.secondary,
                    )
                    ExpressiveFilterPill(
                        label = category.name,
                        selected = selected,
                        leadingIcon = {
                            Icon(
                                imageVector = BuyListIcons.categoryIconFor(category.iconName),
                                contentDescription = null,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    accentColor
                                },
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        onClick = {
                            onSelectCategory(if (selected) null else category.id)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedBorderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val container by animateColorAsState(
        targetValue = if (selected) selectedContainerColor else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "filterPillContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "filterPillContent",
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) selectedBorderColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) {
                leadingIcon()
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = content,
                maxLines = 1,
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
