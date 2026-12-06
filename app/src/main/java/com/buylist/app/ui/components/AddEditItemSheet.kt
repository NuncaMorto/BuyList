package com.buylist.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.ui.AddEditSheetState
import com.buylist.app.ui.theme.labelPtBr
import com.buylist.app.ui.theme.parseCategoryColor

private val INTERVAL_PRESETS = listOf(15, 30, 60, 90)

@OptIn(ExperimentalMaterial3Api::class)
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
    onCurrencyChanged: (String) -> Unit,
    onKindChanged: (ItemKind) -> Unit,
    onCategoryChanged: (Long?) -> Unit,
    onRecurrenceModeChanged: (RecurrenceMode) -> Unit,
    onIntervalDaysChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSave: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (state.isEditing) "Editar item" else "Adicionar à fila",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // URL input + Buscar button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = state.url,
                    onValueChange = onUrlChanged,
                    label = { Text("Link do produto") },
                    placeholder = { Text("https://...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )

                FilledTonalButton(
                    onClick = onTriggerPreview,
                    enabled = !state.isFetchingPreview && state.url.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Buscar prévia",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Buscar")
                }
            }

            AnimatedVisibility(visible = state.isFetchingPreview) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp)),
                )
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
                    shape = RoundedCornerShape(12.dp),
                    color = container,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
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

            AnimatedVisibility(visible = state.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }

            // Thumbnail + Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProductThumbnail(
                    imageUrl = state.imageUrl,
                    contentDescription = state.title.ifBlank { "Prévia do produto" },
                    size = 64.dp,
                )
                OutlinedTextField(
                    value = state.title,
                    onValueChange = onTitleChanged,
                    label = { Text("Nome do produto *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
            }

            // Store
            OutlinedTextField(
                value = state.storeName,
                onValueChange = onStoreNameChanged,
                label = { Text("Loja") },
                placeholder = { Text("Ex.: Amazon, Mercado Livre, Shopee") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            // Price + Currency toggle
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
                            text = if (state.currency == "USD") "US$ " else "R$ ",
                            fontWeight = FontWeight.Medium,
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BRL", "USD").forEach { code ->
                        FilterChip(
                            selected = state.currency == code,
                            onClick = { onCurrencyChanged(code) },
                            label = { Text(code) },
                        )
                    }
                }
            }

            // ItemKind selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tipo de compra",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val kinds = listOf(ItemKind.RECURRING, ItemKind.NEED, ItemKind.WANT)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    kinds.forEachIndexed { index, kind ->
                        SegmentedButton(
                            selected = state.kind == kind,
                            onClick = { onKindChanged(kind) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = kinds.size),
                            label = {
                                Text(
                                    text = kind.labelPtBr(),
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                }
            }

            // Recurrence section (only when ItemKind.RECURRING)
            AnimatedVisibility(visible = state.kind == ItemKind.RECURRING) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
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
                                imageVector = Icons.Rounded.Autorenew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Recorrência",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = state.recurrenceMode == RecurrenceMode.ON_DEPLETION,
                                onClick = { onRecurrenceModeChanged(RecurrenceMode.ON_DEPLETION) },
                                label = { Text("Quando acabar") },
                            )
                            FilterChip(
                                selected = state.recurrenceMode == RecurrenceMode.INTERVAL_DAYS,
                                onClick = { onRecurrenceModeChanged(RecurrenceMode.INTERVAL_DAYS) },
                                label = { Text("Intervalo em dias") },
                            )
                        }

                        AnimatedVisibility(visible = state.recurrenceMode == RecurrenceMode.INTERVAL_DAYS) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    INTERVAL_PRESETS.forEach { preset ->
                                        FilterChip(
                                            selected = state.intervalDaysInput == preset.toString(),
                                            onClick = { onIntervalDaysChanged(preset.toString()) },
                                            label = { Text("${preset}d") },
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = state.intervalDaysInput,
                                    onValueChange = onIntervalDaysChanged,
                                    label = { Text("Repetir a cada (dias)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Categories
            if (categories.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Categoria",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(key = "cat_none") {
                            FilterChip(
                                selected = state.categoryId == null,
                                onClick = { onCategoryChanged(null) },
                                label = { Text("Sem categoria") },
                            )
                        }
                        items(categories, key = { it.id }) { category ->
                            val dotColor = parseCategoryColor(category.colorHex)
                            FilterChip(
                                selected = state.categoryId == category.id,
                                onClick = { onCategoryChanged(category.id) },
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
                shape = RoundedCornerShape(14.dp),
            )

            // Save button
            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(
                    text = if (state.isEditing) "Salvar alterações" else "Salvar na fila",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
