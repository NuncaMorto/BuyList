package com.buylist.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.buylist.app.model.BuyItem
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.PriceSnapshot
import com.buylist.app.ui.theme.BuyListIcons
import com.buylist.app.ui.theme.ItemKindShapeBadge
import com.buylist.app.ui.theme.LocalItemKindColors
import com.buylist.app.ui.theme.parseCategoryColor
import com.buylist.app.ui.theme.segmentedListCardContainerColor
import com.buylist.app.ui.util.formatPrice
import com.buylist.app.ui.util.formatRecurrenceBadge
import com.buylist.app.ui.util.labelPtBr

enum class SegmentedCardPosition {
    SINGLE,
    FIRST,
    MIDDLE,
    LAST,
}

fun segmentedCardPosition(index: Int, totalCount: Int): SegmentedCardPosition = when {
    totalCount <= 1 -> SegmentedCardPosition.SINGLE
    index == 0 -> SegmentedCardPosition.FIRST
    index >= totalCount - 1 -> SegmentedCardPosition.LAST
    else -> SegmentedCardPosition.MIDDLE
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun animateSegmentedCardShape(
    position: SegmentedCardPosition,
    isDragging: Boolean = false,
): RoundedCornerShape {
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val topTarget = when {
        isDragging -> 24.dp
        position == SegmentedCardPosition.SINGLE || position == SegmentedCardPosition.FIRST -> 24.dp
        else -> 4.dp
    }
    val bottomTarget = when {
        isDragging -> 24.dp
        position == SegmentedCardPosition.SINGLE || position == SegmentedCardPosition.LAST -> 24.dp
        else -> 4.dp
    }

    val topRadius by animateDpAsState(
        targetValue = topTarget,
        animationSpec = spatialSpec,
        label = "segmentedCardTopCorner",
    )
    val bottomRadius by animateDpAsState(
        targetValue = bottomTarget,
        animationSpec = spatialSpec,
        label = "segmentedCardBottomCorner",
    )

    return RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius,
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BuyItemCard(
    item: BuyItem,
    rankNumber: Int,
    category: Category?,
    position: SegmentedCardPosition,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
    onEdit: () -> Unit,
    onMarkBought: () -> Unit,
    modifier: Modifier = Modifier,
    budgetFit: Boolean? = null,
    showDragHandle: Boolean = true,
    priceSnapshots: List<PriceSnapshot> = emptyList(),
) {
    val context = LocalContext.current
    val kindColors = LocalItemKindColors.current.forKind(item.kind)
    val recurrenceBadge = if (item.kind == ItemKind.RECURRING) {
        formatRecurrenceBadge(item.recurrenceMode, item.recurrenceIntervalDays)
    } else {
        null
    }

    val cardShape = animateSegmentedCardShape(position = position, isDragging = isDragging)
    val baseContainer = segmentedListCardContainerColor()
    val elevation by animateDpAsState(
        targetValue = if (isDragging) 14.dp else 0.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "cardElevation",
    )
    val tonalElevation by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 0.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "cardTonalElevation",
    )
    val containerColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            baseContainer
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "cardContainer",
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (budgetFit == false && !isDragging) 0.56f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "cardBudgetAlpha",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isDragging -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            budgetFit == true -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else -> Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "cardBorder",
    )

    Surface(
        onClick = onEdit,
        modifier = modifier
            .fillMaxWidth()
            .alpha(cardAlpha),
        shape = cardShape,
        color = containerColor,
        shadowElevation = elevation,
        tonalElevation = tonalElevation,
        border = if (isDragging || budgetFit == true) BorderStroke(1.5.dp, borderColor) else null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 68.dp x 68.dp squircle thumbnail (16.dp) with overlaid #rankNumber pill
                Box(modifier = Modifier.size(68.dp)) {
                    ProductThumbnail(
                        imageUrl = item.imageUrl,
                        contentDescription = item.title,
                        size = 68.dp,
                        cornerRadius = 16.dp,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp),
                    ) {
                        Text(
                            text = "#$rankNumber",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    // Top metadata row: Organic MaterialShapes badge + Kind pill + Category + Store
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            ItemKindShapeBadge(
                                kind = item.kind,
                                size = 24.dp,
                                iconSize = 13.dp,
                            )
                            Surface(
                                shape = CircleShape,
                                color = kindColors.container,
                            ) {
                                Text(
                                    text = if (recurrenceBadge != null) {
                                        "${item.kind.labelPtBr()} • $recurrenceBadge"
                                    } else {
                                        item.kind.labelPtBr()
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = kindColors.onContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        if (category != null) {
                            val accentColor = parseCategoryColor(
                                colorHex = category.colorHex,
                                fallback = MaterialTheme.colorScheme.secondary,
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = BuyListIcons.categoryIconFor(category.iconName),
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (item.quantity > 1) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "×${item.quantity}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        if (budgetFit == true) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "No orçamento",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        if (item.storeName.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Text(
                                    text = item.storeName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (!item.notes.isNullOrBlank()) {
                        Text(
                            text = item.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Bottom action row: bold tabular Price on left + OpenExternal + Comprar CTA + tactile Drag handle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val safeQuantity = item.quantity.coerceAtLeast(1)
                val lineTotalCents = item.priceCents?.let { it * safeQuantity }
                val deltaPct = computePriceDeltaPercent(priceSnapshots)
                val targetHit = item.targetPriceCents != null &&
                    item.priceCents != null &&
                    item.priceCents <= item.targetPriceCents
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = formatPrice(lineTotalCents, item.currency),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (lineTotalCents != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (priceSnapshots.size >= 2) {
                            PriceSparkline(snapshots = priceSnapshots)
                        }
                    }
                    if (deltaPct != null || targetHit) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (deltaPct != null) {
                                val dropped = deltaPct < 0
                                Surface(
                                    shape = CircleShape,
                                    color = if (dropped) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                ) {
                                    Text(
                                        text = if (dropped) "$deltaPct%" else "+$deltaPct%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (dropped) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            if (targetHit) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                ) {
                                    Text(
                                        text = "Alvo!",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (safeQuantity > 1 && item.priceCents != null) {
                        Text(
                            text = "$safeQuantity × ${formatPrice(item.priceCents, item.currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (item.url.isNotBlank()) {
                        Surface(
                            onClick = { openExternalLink(context, item.url) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = BuyListIcons.OpenExternal,
                                    contentDescription = "Abrir link",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = onMarkBought,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Comprar",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (showDragHandle) {
                        Box(
                            modifier = dragHandleModifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = BuyListIcons.DragIndicator,
                                contentDescription = "Arrastar para reordenar",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProductThumbnail(
    imageUrl: String?,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = BuyListIcons.ShoppingBag,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
            modifier = Modifier.size(size * 0.42f),
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

fun openExternalLink(context: Context, rawUrl: String) {
    val normalized = rawUrl.trim().let {
        if (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)) {
            it
        } else {
            "https://$it"
        }
    }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
