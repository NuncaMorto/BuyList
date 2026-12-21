package com.buylist.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.buylist.app.model.BuyItem
import com.buylist.app.model.ItemKind
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.ui.components.ProductThumbnail
import com.buylist.app.ui.components.SegmentedCardPosition
import com.buylist.app.ui.components.animateSegmentedCardShape
import com.buylist.app.ui.components.segmentedCardPosition
import com.buylist.app.ui.state.StockSubTab
import com.buylist.app.ui.theme.BuyListIcons
import com.buylist.app.ui.theme.ItemKindShapeBadge
import com.buylist.app.ui.theme.LocalItemKindColors
import com.buylist.app.ui.theme.segmentedListCardContainerColor
import com.buylist.app.ui.util.computeRecurrenceProgress
import com.buylist.app.ui.util.formatDatePtBr
import com.buylist.app.ui.util.formatPrice
import com.buylist.app.ui.util.formatRemainingCyclePtBr

@Composable
fun RecurringStockScreen(
    selectedSubTab: StockSubTab,
    boughtRecurringItems: List<BuyItem>,
    boughtHistoryItems: List<BuyItem>,
    archivedItems: List<BuyItem> = emptyList(),
    monthlyRecurringCostCents: Long = 0L,
    hideTotal: Boolean = false,
    listState: LazyListState,
    onSelectSubTab: (StockSubTab) -> Unit,
    onMarkDepleted: (BuyItem) -> Unit,
    onRestoreToQueue: (BuyItem) -> Unit,
    onEditItem: (BuyItem) -> Unit,
    onDeleteItem: (BuyItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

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
        item(key = "stock_editorial_header", contentType = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 6.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Estoque & Histórico",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                StockSegmentedSwitcher(
                    selectedSubTab = selectedSubTab,
                    inStockCount = boughtRecurringItems.size,
                    historyCount = boughtHistoryItems.size,
                    archivedCount = archivedItems.size,
                    onSelectSubTab = onSelectSubTab,
                )
            }
        }

        when (selectedSubTab) {
            StockSubTab.IN_STOCK -> {
                if (monthlyRecurringCostCents > 0L) {
                    item(key = "monthly_recurring_cost_card") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Custo fixo mensal estimado",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                    )
                                    Text(
                                        text = if (hideTotal) {
                                            "R$ ••••• / mês"
                                        } else {
                                            "${formatPrice(monthlyRecurringCostCents, "BRL")} / mês"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                                Icon(
                                    imageVector = BuyListIcons.RecurringCycle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }
                }

                if (boughtRecurringItems.isEmpty()) {
                    item(key = "empty_in_stock") {
                        EmptyStockCard(
                            icon = BuyListIcons.RecurringCycle,
                            title = "Nenhum recorrente em estoque",
                            detail = "Quando você comprar um item recorrente, ele fica aqui com o ciclo de reposição para voltar ao topo com 1 toque.",
                        )
                    }
                } else {
                    val count = boughtRecurringItems.size
                    itemsIndexed(
                        items = boughtRecurringItems,
                        key = { _, item -> "recurring_${item.id}" },
                    ) { index, item ->
                        RecurringStockCard(
                            item = item,
                            position = segmentedCardPosition(index = index, totalCount = count),
                            onMarkDepleted = { onMarkDepleted(item) },
                            onEdit = { onEditItem(item) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }

            StockSubTab.HISTORY -> {
                if (boughtHistoryItems.isEmpty()) {
                    item(key = "empty_history") {
                        EmptyStockCard(
                            icon = BuyListIcons.History,
                            title = "Histórico de compras vazio",
                            detail = "Necessidades e supérfluos marcados como comprados ficam registrados aqui caso queira recomprar.",
                        )
                    }
                } else {
                    val count = boughtHistoryItems.size
                    itemsIndexed(
                        items = boughtHistoryItems,
                        key = { _, item -> "history_${item.id}" },
                        contentType = { _, _ -> "history_card" },
                    ) { index, item ->
                        BoughtHistoryCard(
                            item = item,
                            position = segmentedCardPosition(index = index, totalCount = count),
                            onRestoreToQueue = { onRestoreToQueue(item) },
                            onDelete = { onDeleteItem(item) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }

            StockSubTab.ARCHIVED -> {
                if (archivedItems.isEmpty()) {
                    item(key = "empty_archived") {
                        EmptyStockCard(
                            icon = BuyListIcons.Archive,
                            title = "Nenhum item arquivado",
                            detail = "Arraste qualquer item da fila para a direita para arquivá-lo aqui — ideal para itens esgotados ou pausados.",
                        )
                    }
                } else {
                    val count = archivedItems.size
                    itemsIndexed(
                        items = archivedItems,
                        key = { _, item -> "archived_${item.id}" },
                        contentType = { _, _ -> "archived_card" },
                    ) { index, item ->
                        ArchivedItemCard(
                            item = item,
                            position = segmentedCardPosition(index = index, totalCount = count),
                            onRestoreToQueue = { onRestoreToQueue(item) },
                            onDelete = { onDeleteItem(item) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StockSegmentedSwitcher(
    selectedSubTab: StockSubTab,
    inStockCount: Int,
    historyCount: Int,
    archivedCount: Int,
    onSelectSubTab: (StockSubTab) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SegmentedPillOption(
                label = "Estoque ($inStockCount)",
                selected = selectedSubTab == StockSubTab.IN_STOCK,
                onClick = { onSelectSubTab(StockSubTab.IN_STOCK) },
                modifier = Modifier.weight(1f),
            )
            SegmentedPillOption(
                label = "Histórico ($historyCount)",
                selected = selectedSubTab == StockSubTab.HISTORY,
                onClick = { onSelectSubTab(StockSubTab.HISTORY) },
                modifier = Modifier.weight(1f),
            )
            SegmentedPillOption(
                label = "Arquivo ($archivedCount)",
                selected = selectedSubTab == StockSubTab.ARCHIVED,
                onClick = { onSelectSubTab(StockSubTab.ARCHIVED) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SegmentedPillOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "stockTabContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "stockTabContent",
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .background(container)
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecurringStockCard(
    item: BuyItem,
    position: SegmentedCardPosition,
    onMarkDepleted: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recurringColors = LocalItemKindColors.current.recurring
    val lastBoughtFormatted = formatDatePtBr(item.lastBoughtAt)
    val cycleLabel = formatRemainingCyclePtBr(
        mode = item.recurrenceMode,
        intervalDays = item.recurrenceIntervalDays,
        nextDueAt = item.nextDueAt,
    )
    val progress = computeRecurrenceProgress(
        mode = item.recurrenceMode,
        intervalDays = item.recurrenceIntervalDays,
        lastBoughtAt = item.lastBoughtAt,
        nextDueAt = item.nextDueAt,
    )

    Surface(
        onClick = onEdit,
        modifier = modifier.fillMaxWidth(),
        shape = animateSegmentedCardShape(position = position),
        color = segmentedListCardContainerColor(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProductThumbnail(
                    imageUrl = item.imageUrl,
                    contentDescription = item.title,
                    size = 68.dp,
                    cornerRadius = 16.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ItemKindShapeBadge(
                            kind = ItemKind.RECURRING,
                            size = 22.dp,
                            iconSize = 12.dp,
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val qty = item.quantity.coerceAtLeast(1)
                        val lineTotal = item.priceCents?.let { it * qty }
                        Text(
                            text = if (qty > 1) {
                                "${formatPrice(lineTotal, item.currency)} (×$qty)"
                            } else {
                                formatPrice(item.priceCents, item.currency)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (item.storeName.isNotBlank()) {
                            Text(
                                text = "• ${item.storeName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (lastBoughtFormatted != null) {
                        Text(
                            text = "Última compra: $lastBoughtFormatted",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Expressive Cycle Progress Bar (INTERVAL_DAYS) or "Reposição manual" pill (ON_DEPLETION)
            if (item.recurrenceMode == RecurrenceMode.INTERVAL_DAYS && progress != null) {
                val animatedProgress by animateFloatAsState(
                    targetValue = progress.coerceIn(0.04f, 1f),
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    label = "recurrenceProgress",
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = cycleLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = recurringColors.onContainer,
                        )
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(recurringColors.container),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(recurringColors.accent),
                        )
                    }
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = recurringColors.container,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.RecurringCycle,
                            contentDescription = null,
                            tint = recurringColors.onContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Reposição manual",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = recurringColors.onContainer,
                        )
                    }
                }
            }

            // Full-pill primary CTA
            Button(
                onClick = onMarkDepleted,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = BuyListIcons.Replay,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Acabou • Voltar ao topo",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun BoughtHistoryCard(
    item: BuyItem,
    position: SegmentedCardPosition,
    onRestoreToQueue: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lastBoughtFormatted = formatDatePtBr(item.lastBoughtAt)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = animateSegmentedCardShape(position = position),
        color = segmentedListCardContainerColor(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProductThumbnail(
                    imageUrl = item.imageUrl,
                    contentDescription = item.title,
                    size = 54.dp,
                    cornerRadius = 15.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ItemKindShapeBadge(
                            kind = item.kind,
                            size = 20.dp,
                            iconSize = 11.dp,
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val qty = item.quantity.coerceAtLeast(1)
                        val lineTotal = item.priceCents?.let { it * qty }
                        Text(
                            text = if (qty > 1) {
                                "${formatPrice(lineTotal, item.currency)} (×$qty)"
                            } else {
                                formatPrice(item.priceCents, item.currency)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (lastBoughtFormatted != null) {
                            Text(
                                text = "• Comprado em $lastBoughtFormatted",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRestoreToQueue,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = BuyListIcons.Replay,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Recomprar",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    onClick = onDelete,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.Delete,
                            contentDescription = "Excluir",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Excluir",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchivedItemCard(
    item: BuyItem,
    position: SegmentedCardPosition,
    onRestoreToQueue: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = animateSegmentedCardShape(position = position),
        color = segmentedListCardContainerColor(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProductThumbnail(
                    imageUrl = item.imageUrl,
                    contentDescription = item.title,
                    size = 54.dp,
                    cornerRadius = 15.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (item.isOutOfStock) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = "Esgotado",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (item.priceCents != null) {
                            Text(
                                text = formatPrice(item.priceCents, item.currency),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.storeName.isNotBlank()) {
                            Text(
                                text = "• ${item.storeName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRestoreToQueue,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = BuyListIcons.Replay,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Voltar à fila",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    onClick = onDelete,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.Delete,
                            contentDescription = "Excluir",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Excluir",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStockCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
