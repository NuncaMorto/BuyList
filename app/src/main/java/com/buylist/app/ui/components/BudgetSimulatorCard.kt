package com.buylist.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.buylist.app.model.BudgetSimulation
import com.buylist.app.model.BudgetStrategy
import com.buylist.app.ui.theme.BuyListIcons
import com.buylist.app.ui.util.formatPrice
import kotlin.math.max
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BudgetSimulatorCard(
    monthlyBudgetCents: Long?,
    strategy: BudgetStrategy,
    simulation: BudgetSimulation?,
    queueSubtotalCents: Long,
    hideTotal: Boolean,
    onSetBudgetCents: (Long?) -> Unit,
    onSelectStrategy: (BudgetStrategy) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isActive = monthlyBudgetCents != null && monthlyBudgetCents > 0L
    var expanded by remember(isActive) { mutableStateOf(isActive) }

    val maxSliderReais = remember(queueSubtotalCents) {
        val suggested = ((queueSubtotalCents / 100L) * 1.25).roundToLong()
        val rounded = ((suggested + 49L) / 50L) * 50L
        max(1_000L, rounded).coerceAtMost(50_000L).toFloat()
    }
    val currentReais = ((monthlyBudgetCents ?: 50_000L) / 100L)
        .toFloat()
        .coerceIn(50f, maxSliderReais)

    val animatedProgress by animateFloatAsState(
        targetValue = (simulation?.utilizationRatio ?: 0f).coerceIn(0f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "budgetWavyProgress",
    )
    val indicatorColor by animateColorAsState(
        targetValue = when {
            (simulation?.utilizationRatio ?: 0f) >= 0.92f -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "budgetIndicatorColor",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.Sparkle,
                            contentDescription = null,
                            tint = if (isActive) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Simulador de orçamento",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val subtitle = if (isActive && simulation != null) {
                            val budgetLabel = if (hideTotal) "R$ •••••" else formatPrice(simulation.budgetCents, "BRL")
                            val included = simulation.includedIds.size
                            val total = simulation.includedIds.size + simulation.excludedIds.size
                            "$budgetLabel · cabem $included de $total"
                        } else {
                            "Veja o que cabe no bolso agora"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Switch(
                    checked = isActive,
                    onCheckedChange = { checked ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (checked) {
                            val defaultCents = if (queueSubtotalCents > 0L) {
                                (((queueSubtotalCents / 2L) / 5_000L).coerceAtLeast(1L)) * 5_000L
                            } else {
                                50_000L
                            }
                            onSetBudgetCents(defaultCents)
                            expanded = true
                        } else {
                            onSetBudgetCents(null)
                            expanded = false
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = isActive && expanded && simulation != null,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
            ) {
                if (simulation != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearWavyProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp),
                            color = indicatorColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (hideTotal) {
                                    "Usado: R$ •••"
                                } else {
                                    "Usado: ${formatPrice(simulation.spentCents, "BRL")}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = if (hideTotal) {
                                    "Sobra: R$ •••"
                                } else {
                                    "Sobra: ${formatPrice(simulation.remainingCents, "BRL")}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Slider(
                            value = currentReais,
                            onValueChange = { value ->
                                val stepped = ((value / 25f).roundToLong() * 25L).coerceAtLeast(25L)
                                onSetBudgetCents(stepped * 100L)
                            },
                            valueRange = 25f..maxSliderReais,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // Connected ButtonGroup (M3 Expressive) for optimization strategy
                        val strategies = BudgetStrategy.entries
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                        ) {
                            strategies.forEachIndexed { index, option ->
                                val shapes = when (index) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    strategies.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                                ToggleButton(
                                    checked = strategy == option,
                                    onCheckedChange = { selected ->
                                        if (selected && strategy != option) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectStrategy(option)
                                        }
                                    },
                                    shapes = shapes,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = option.labelPtBr,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}
