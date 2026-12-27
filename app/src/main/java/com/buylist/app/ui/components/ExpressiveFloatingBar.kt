package com.buylist.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.buylist.app.ui.state.AppTab
import com.buylist.app.ui.theme.BuyListIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveFloatingBar(
    activeTab: AppTab,
    queueCount: Int,
    stockCount: Int,
    toolbarExpanded: Boolean,
    onSelectTab: (AppTab) -> Unit,
    onAddClick: () -> Unit,
    onPasteFromClipboard: (String?) -> Unit = { onAddClick() },
    onBatchImportClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val scrimColor = MaterialTheme.colorScheme.background
    var fabMenuExpanded by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        scrimColor.copy(alpha = 0.72f),
                        scrimColor.copy(alpha = 0.94f),
                    ),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FloatingActionButtonMenu(
                expanded = fabMenuExpanded,
                button = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HorizontalFloatingToolbar(
                            expanded = toolbarExpanded,
                            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                                toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                toolbarContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            content = {
                                FloatingNavDestination(
                                    label = "Fila",
                                    icon = BuyListIcons.QueueList,
                                    count = queueCount,
                                    selected = activeTab == AppTab.QUEUE,
                                    onClick = {
                                        fabMenuExpanded = false
                                        if (activeTab != AppTab.QUEUE) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(AppTab.QUEUE)
                                        }
                                    },
                                )
                                FloatingNavDestination(
                                    label = "Pesquisar",
                                    icon = BuyListIcons.Search,
                                    count = 0,
                                    selected = activeTab == AppTab.SEARCH,
                                    onClick = {
                                        fabMenuExpanded = false
                                        if (activeTab != AppTab.SEARCH) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(AppTab.SEARCH)
                                        }
                                    },
                                )
                                FloatingNavDestination(
                                    label = "Estoque",
                                    icon = BuyListIcons.RecurringCycle,
                                    count = stockCount,
                                    selected = activeTab == AppTab.STOCK_AND_HISTORY,
                                    onClick = {
                                        fabMenuExpanded = false
                                        if (activeTab != AppTab.STOCK_AND_HISTORY) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(AppTab.STOCK_AND_HISTORY)
                                        }
                                    },
                                )
                                FloatingNavDestination(
                                    label = "Ajustes",
                                    icon = BuyListIcons.Settings,
                                    count = 0,
                                    selected = activeTab == AppTab.SETTINGS,
                                    onClick = {
                                        fabMenuExpanded = false
                                        if (activeTab != AppTab.SETTINGS) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(AppTab.SETTINGS)
                                        }
                                    },
                                )
                            },
                        )

                        ToggleFloatingActionButton(
                            checked = fabMenuExpanded,
                            onCheckedChange = { checked ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                fabMenuExpanded = checked
                            },
                            containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                                initialColor = MaterialTheme.colorScheme.primary,
                                finalColor = MaterialTheme.colorScheme.tertiaryContainer,
                            ),
                        ) {
                            Icon(
                                imageVector = if (checkedProgress > 0.5f) BuyListIcons.Close else BuyListIcons.Add,
                                contentDescription = if (fabMenuExpanded) "Fechar menu" else "Adicionar item",
                                tint = if (checkedProgress > 0.5f) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                },
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                },
            ) {
                FloatingActionButtonMenuItem(
                    onClick = {
                        fabMenuExpanded = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPasteFromClipboard(clipboard.getText()?.text)
                    },
                    icon = { Icon(BuyListIcons.ContentPaste, contentDescription = null) },
                    text = { Text("Colar link copiado") },
                )
                FloatingActionButtonMenuItem(
                    onClick = {
                        fabMenuExpanded = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBatchImportClick()
                    },
                    icon = { Icon(BuyListIcons.Link, contentDescription = null) },
                    text = { Text("Importar vários links") },
                )
                FloatingActionButtonMenuItem(
                    onClick = {
                        fabMenuExpanded = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddClick()
                    },
                    icon = { Icon(BuyListIcons.Add, contentDescription = null) },
                    text = { Text("Novo item manual") },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingNavDestination(
    label: String,
    icon: ImageVector,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "navPillContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "navPillContent",
    )
    val badgeBgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "navBadgeBg",
    )

    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = if (selected) 11.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally(),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (count > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(badgeBgColor)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (count > 99) "99+" else count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                )
            }
        }
    }
}
