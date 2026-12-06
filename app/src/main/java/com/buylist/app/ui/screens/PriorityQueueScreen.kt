package com.buylist.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.buylist.app.model.BuyItem
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.ui.MainUiState
import com.buylist.app.ui.components.BuyItemCard
import com.buylist.app.ui.theme.LocalItemKindColors
import com.buylist.app.ui.theme.formatPrice
import com.buylist.app.ui.theme.parseCategoryColor
import com.buylist.app.ui.theme.pluralLabelPtBr

@Composable
fun PriorityQueueScreen(
    uiState: MainUiState,
    onSelectKind: (ItemKind?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenStockTab: () -> Unit,
    onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit,
    onCommitQueueReorder: () -> Unit,
    onEditItem: (BuyItem) -> Unit,
    onDeleteItem: (BuyItem) -> Unit,
    onMarkItemBought: (BuyItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "financial_summary") {
            FinancialSummaryCard(
                subtotalCents = uiState.filteredSubtotalCents,
                totalVisibleCount = uiState.totalVisibleCount,
                pricedItemCount = uiState.pricedItemCount,
                stockedRecurringCount = uiState.boughtRecurringItems.size,
                hasActiveFilter = uiState.selectedKind != null || uiState.selectedCategoryId != null,
                onOpenStockTab = onOpenStockTab,
            )
        }

        item(key = "filter_rows") {
            FilterChipsSection(
                selectedKind = uiState.selectedKind,
                selectedCategoryId = uiState.selectedCategoryId,
                categories = uiState.categories,
                onSelectKind = onSelectKind,
                onSelectCategory = onSelectCategory,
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
            itemsIndexed(
                items = uiState.visibleQueueItems,
                key = { _, item -> item.id },
            ) { index, item ->
                val isDragging = draggingItemId == item.id
                val dragHandleModifier = Modifier.pointerInput(item.id) {
                    detectDragGestures(
                        onDragStart = {
                            draggingItemId = item.id
                            draggingDeltaY = 0f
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
                                }
                            } else if (dragAmount.y < 0f && currentIdx > 0) {
                                val prevItem = itemsNow[currentIdx - 1]
                                val prevInfo = visibleInfos.firstOrNull { it.key == prevItem.id }
                                if (prevInfo != null && draggedCenterY < prevInfo.offset + prevInfo.size / 2f) {
                                    latestOnMove(currentIdx, currentIdx - 1)
                                    draggingDeltaY -= (prevInfo.offset - currentInfo.offset)
                                }
                            }
                        },
                    )
                }

                BuyItemCard(
                    item = item,
                    rankNumber = index + 1,
                    category = item.categoryId?.let { categoriesById[it] },
                    isDragging = isDragging,
                    dragHandleModifier = dragHandleModifier,
                    onEdit = { onEditItem(item) },
                    onDelete = { onDeleteItem(item) },
                    onMarkBought = { onMarkItemBought(item) },
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) draggingDeltaY else 0f
                            scaleX = if (isDragging) 1.015f else 1f
                            scaleY = if (isDragging) 1.015f else 1f
                        },
                )
            }
        }
    }
}

@Composable
private fun FinancialSummaryCard(
    subtotalCents: Long,
    totalVisibleCount: Int,
    pricedItemCount: Int,
    stockedRecurringCount: Int,
    hasActiveFilter: Boolean,
    onOpenStockTab: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (hasActiveFilter) "Subtotal filtrado" else "Subtotal da fila",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                ) {
                    val countLabel = if (totalVisibleCount == 1) "1 item" else "$totalVisibleCount itens"
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = formatPrice(subtotalCents, "BRL"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )

            val missingPriceCount = totalVisibleCount - pricedItemCount
            if (missingPriceCount > 0) {
                Text(
                    text = if (missingPriceCount == 1) {
                        "1 item sem preço informado"
                    } else {
                        "$missingPriceCount itens sem preço informado"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                )
            }

            if (stockedRecurringCount > 0) {
                Surface(
                    onClick = onOpenStockTab,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Autorenew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (stockedRecurringCount == 1) {
                                "1 recorrente em estoque • Ver"
                            } else {
                                "$stockedRecurringCount recorrentes em estoque • Ver"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChipsSection(
    selectedKind: ItemKind?,
    selectedCategoryId: Long?,
    categories: List<Category>,
    onSelectKind: (ItemKind?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
) {
    val kindColors = LocalItemKindColors.current

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Row 1: Type filter
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "kind_all") {
                FilterChip(
                    selected = selectedKind == null,
                    onClick = { onSelectKind(null) },
                    label = { Text("Todos") },
                )
            }
            items(
                items = listOf(ItemKind.RECURRING, ItemKind.NEED, ItemKind.WANT),
                key = { it.name },
            ) { kind ->
                val colors = kindColors.forKind(kind)
                FilterChip(
                    selected = selectedKind == kind,
                    onClick = { onSelectKind(if (selectedKind == kind) null else kind) },
                    label = { Text(kind.pluralLabelPtBr()) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.container,
                        selectedLabelColor = colors.onContainer,
                    ),
                )
            }
        }

        // Row 2: Category filter
        if (categories.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "category_all") {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Todas") },
                    )
                }
                items(
                    items = categories,
                    key = { it.id },
                ) { category ->
                    val dotColor = parseCategoryColor(category.colorHex)
                    FilterChip(
                        selected = selectedCategoryId == category.id,
                        onClick = {
                            onSelectCategory(if (selectedCategoryId == category.id) null else category.id)
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        },
                        label = { Text(category.name) },
                    )
                }
            }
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
            .padding(top = 18.dp),
        shape = RoundedCornerShape(20.dp),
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
                    Icons.Rounded.FilterListOff
                } else {
                    Icons.Rounded.ShoppingCartCheckout
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = if (hasItemsInQueue) {
                    "Nenhum item com esses filtros"
                } else {
                    "Sua fila de compras está vazia"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (hasItemsInQueue) {
                    "Tente escolher outro tipo ou categoria para visualizar seus itens."
                } else {
                    "Compartilhe um link de qualquer loja ou toque em + Adicionar para montar sua fila."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (hasItemsInQueue) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = onClearFilters) {
                    Text("Limpar filtros")
                }
            }
        }
    }
}
