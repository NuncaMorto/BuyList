package com.buylist.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.ui.state.AddEditSheetState
import com.buylist.app.ui.theme.BuyListIcons
import com.buylist.app.ui.theme.ItemKindShapeBadge
import com.buylist.app.ui.theme.LocalItemKindColors
import com.buylist.app.ui.theme.parseCategoryColor
import com.buylist.app.ui.util.formatPrice
import com.buylist.app.ui.util.labelPtBr
import com.buylist.app.ui.util.parsePriceInputToCents

private val INTERVAL_PRESETS = listOf(15, 30, 60, 90)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddEditItemSheet(
    state: AddEditSheetState,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onUrlChanged: (String) -> Unit,
    onTriggerPreview: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onStoreNameChanged: (String) -> Unit,
    onPriceChanged: (String) -> Unit,
    onTargetPriceChanged: (String) -> Unit = {},
    onCurrencyChanged: (String) -> Unit,
    onQuantityChanged: (Int) -> Unit,
    onKindChanged: (ItemKind) -> Unit,
    onCategoryChanged: (Long?) -> Unit,
    onRecurrenceModeChanged: (RecurrenceMode) -> Unit,
    onIntervalDaysChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val kindColors = LocalItemKindColors.current
    var confirmDelete by remember(state.editingItemId) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Sheet Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (state.isEditing) "Editar item" else "Novo item na fila",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = BuyListIcons.Close,
                        contentDescription = "Fechar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Card 1: Link & Preview
            SheetTonalCard {
                Text(
                    text = "Link do produto",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = state.url,
                    onValueChange = onUrlChanged,
                    placeholder = { Text("https://...") },
                    leadingIcon = {
                        Icon(
                            imageVector = BuyListIcons.Link,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        if (state.url.isNotBlank()) {
                            IconButton(onClick = { onUrlChanged("") }) {
                                Icon(
                                    imageVector = BuyListIcons.Close,
                                    contentDescription = "Limpar link",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.url.isBlank()) {
                        FilledTonalButton(
                            onClick = {
                                val pasted = clipboardManager.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotEmpty()) {
                                    onUrlChanged(pasted)
                                }
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = BuyListIcons.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Colar")
                        }
                    }

                    FilledTonalButton(
                        onClick = onTriggerPreview,
                        enabled = !state.isFetchingPreview && state.url.isNotBlank(),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buscar dados")
                    }
                }

                AnimatedVisibility(visible = state.isFetchingPreview) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ContainedLoadingIndicator()
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = linkExtractionMicrocopy(state.url),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Buscando foto, título e preço automaticamente",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = state.previewMessage != null) {
                    val container = if (state.isPartialPreview) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                    val content = if (state.isPartialPreview) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = container,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = BuyListIcons.Info,
                                contentDescription = null,
                                tint = content,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = state.previewMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = content,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }

            // Card 2: Produto & Preço
            SheetTonalCard {
                Text(
                    text = "Produto & Preço",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProductThumbnail(
                        imageUrl = state.imageUrl,
                        contentDescription = state.title.ifBlank { "Prévia do produto" },
                        size = 72.dp,
                        cornerRadius = 18.dp,
                    )
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = onTitleChanged,
                        label = { Text("Nome do produto *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                    )
                }

                OutlinedTextField(
                    value = state.storeName,
                    onValueChange = onStoreNameChanged,
                    label = { Text("Loja") },
                    placeholder = { Text("Ex.: Amazon, Mercado Livre, Shopee") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )

                OutlinedTextField(
                    value = state.targetPriceInput,
                    onValueChange = onTargetPriceChanged,
                    label = { Text("Preço alvo (opcional)") },
                    placeholder = { Text("Avisa quando chegar nesse valor") },
                    prefix = {
                        Text(
                            text = when (state.currency) {
                                "USD" -> "US$ "
                                "EUR" -> "€ "
                                else -> "R$ "
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = state.priceInput,
                        onValueChange = onPriceChanged,
                        label = { Text("Preço") },
                        placeholder = { Text("129,90") },
                        prefix = {
                            Text(
                                text = when (state.currency) {
                                    "USD" -> "US$ "
                                    "EUR" -> "€ "
                                    else -> "R$ "
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("BRL", "USD").forEach { code ->
                            val selected = state.currency == code
                            val bg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "currencyPillBg",
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "currencyPillFg",
                            )
                            Surface(
                                onClick = { onCurrencyChanged(code) },
                                shape = CircleShape,
                                color = bg,
                                border = if (selected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                } else {
                                    null
                                },
                            ) {
                                Text(
                                    text = code,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = fg,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }

                // Quantity stepper + live line total preview
                val parsedUnitPrice = remember(state.priceInput) {
                    parsePriceInputToCents(state.priceInput)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Quantidade",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.quantity > 1 && parsedUnitPrice != null) {
                            Text(
                                text = "Total: ${formatPrice(parsedUnitPrice * state.quantity, state.currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    if (state.quantity > 1) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onQuantityChanged(state.quantity - 1)
                                    }
                                },
                                enabled = state.quantity > 1,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = BuyListIcons.Remove,
                                    contentDescription = "Diminuir quantidade",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = state.quantity.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            )
                            IconButton(
                                onClick = {
                                    if (state.quantity < 999) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onQuantityChanged(state.quantity + 1)
                                    }
                                },
                                enabled = state.quantity < 999,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = BuyListIcons.Add,
                                    contentDescription = "Aumentar quantidade",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Card 3: Natureza, Recorrência, Categoria & Observações
            SheetTonalCard {
                Text(
                    text = "Natureza & Recorrência",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // 3 colored expressive kind selectors with organic MaterialShapes badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(ItemKind.RECURRING, ItemKind.NEED, ItemKind.WANT).forEach { kind ->
                        val selected = state.kind == kind
                        val colors = kindColors.forKind(kind)
                        val container by animateColorAsState(
                            targetValue = if (selected) colors.container else MaterialTheme.colorScheme.surfaceContainerHigh,
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "kindSelectorContainer",
                        )
                        val content by animateColorAsState(
                            targetValue = if (selected) colors.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "kindSelectorContent",
                        )
                        Surface(
                            onClick = { onKindChanged(kind) },
                            shape = RoundedCornerShape(18.dp),
                            color = container,
                            border = if (selected) BorderStroke(1.5.dp, colors.accent) else null,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ItemKindShapeBadge(
                                    kind = kind,
                                    size = 30.dp,
                                    iconSize = 15.dp,
                                    containerColor = if (selected) {
                                        colors.accent.copy(alpha = 0.2f)
                                    } else {
                                        colors.container
                                    },
                                    contentColor = colors.onContainer,
                                )
                                Text(
                                    text = kind.labelPtBr(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                // Animated Recurrence Configurator
                AnimatedVisibility(visible = state.kind == ItemKind.RECURRING) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = kindColors.recurring.container.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = BuyListIcons.RecurringCycle,
                                    contentDescription = null,
                                    tint = kindColors.recurring.onContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Quando repor?",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = kindColors.recurring.onContainer,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RecurrenceModePill(
                                    label = "Quando acabar",
                                    selected = state.recurrenceMode == RecurrenceMode.ON_DEPLETION,
                                    onClick = { onRecurrenceModeChanged(RecurrenceMode.ON_DEPLETION) },
                                    modifier = Modifier.weight(1f),
                                )
                                RecurrenceModePill(
                                    label = "Intervalo (dias)",
                                    selected = state.recurrenceMode == RecurrenceMode.INTERVAL_DAYS,
                                    onClick = { onRecurrenceModeChanged(RecurrenceMode.INTERVAL_DAYS) },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            AnimatedVisibility(visible = state.recurrenceMode == RecurrenceMode.INTERVAL_DAYS) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        INTERVAL_PRESETS.forEach { preset ->
                                            val isSelected = state.intervalDaysInput == preset.toString()
                                            Surface(
                                                onClick = { onIntervalDaysChanged(preset.toString()) },
                                                shape = CircleShape,
                                                color = if (isSelected) {
                                                    kindColors.recurring.accent
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                },
                                            ) {
                                                Text(
                                                    text = "${preset}d",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) {
                                                        MaterialTheme.colorScheme.surface
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = state.intervalDaysInput,
                                        onValueChange = onIntervalDaysChanged,
                                        label = { Text("Repetir a cada (dias)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Category Icon Chips
                if (categories.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Categoria",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "sheet_cat_none") {
                                val selected = state.categoryId == null
                                Surface(
                                    onClick = { onCategoryChanged(null) },
                                    shape = CircleShape,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                ) {
                                    Text(
                                        text = "Sem categoria",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }
                            items(categories, key = { it.id }) { category ->
                                val selected = state.categoryId == category.id
                                val accent = parseCategoryColor(category.colorHex)
                                Surface(
                                    onClick = { onCategoryChanged(category.id) },
                                    shape = CircleShape,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = if (selected) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                    } else {
                                        null
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = BuyListIcons.categoryIconFor(category.iconName),
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else accent,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = category.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Notes
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = onNotesChanged,
                    label = { Text("Observações (opcional)") },
                    placeholder = { Text("Tamanho, voltagem, cupom, marca preferida...") },
                    minLines = 2,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )
            }

            // Full-pill 56.dp Primary Save CTA
            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = BuyListIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (state.isEditing) "Salvar alterações" else "Salvar na fila",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Safe 2-tap confirm "Excluir item" when editing
            if (state.isEditing) {
                if (confirmDelete) {
                    Button(
                        onClick = onDelete,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Toque novamente para confirmar exclusão",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(
                            imageVector = BuyListIcons.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Excluir item",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SheetTonalCard(
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun RecurrenceModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
        },
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
        } else {
            null
        },
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
        )
    }
}

internal fun linkExtractionMicrocopy(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return "Extraindo dados do link..."

    val urlCandidate = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
        .find(trimmed)
        ?.value
        ?.lowercase()
        ?: trimmed.lowercase()

    val host = urlCandidate
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .substringBefore('?')
        .removePrefix("www.")
        .removePrefix("m.")

    return when {
        host.contains("amazon.") || host == "amzn.to" || host == "a.co" -> "Lendo link da Amazon..."
        host.contains("mercadolivre.") || host.contains("mercadolibre.") || host == "meli.la" -> "Lendo link do Mercado Livre..."
        host.contains("shopee.") || host == "shp.ee" || host.endsWith(".shp.ee") -> "Lendo link da Shopee..."
        host.contains("magazineluiza.") || host.contains("magalu.") -> "Lendo link da Magalu..."
        host.contains("kabum.") -> "Lendo link da KaBuM!..."
        host.contains("aliexpress.") -> "Lendo link do AliExpress..."
        host.contains("americanas.") -> "Lendo link da Americanas..."
        host.contains("casasbahia.") -> "Lendo link da Casas Bahia..."
        host.contains("nike.") -> "Lendo link da Nike..."
        host.contains("adidas.") -> "Lendo link da Adidas..."
        host.contains('.') && host.length >= 4 -> "Lendo link da loja..."
        else -> "Extraindo dados do link..."
    }
}
