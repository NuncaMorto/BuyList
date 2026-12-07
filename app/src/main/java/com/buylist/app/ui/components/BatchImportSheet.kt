package com.buylist.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.buylist.app.ui.state.BatchImportSheetState
import com.buylist.app.ui.theme.BuyListIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BatchImportSheet(
    state: BatchImportSheetState,
    onExtractUrls: (String) -> List<String>,
    onDismiss: () -> Unit,
    onStartImport: (List<String>) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    var rawText by remember { mutableStateOf("") }
    val detectedUrls = remember(rawText) { onExtractUrls(rawText) }

    val progressFraction by animateFloatAsState(
        targetValue = if (state.total > 0) {
            (state.completed.toFloat() / state.total.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "batchImportProgress",
    )

    ModalBottomSheet(
        onDismissRequest = { if (!state.isImporting) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Importar vários links",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (!state.isImporting) {
                    IconButton(onClick = onDismiss) {
                        Icon(BuyListIcons.Close, contentDescription = "Fechar")
                    }
                }
            }

            Text(
                text = "Cole uma mensagem do WhatsApp ou lista de links. O motor Rust extrai cada URL e busca título, foto e preço em paralelo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                enabled = !state.isImporting,
                minLines = 4,
                maxLines = 7,
                placeholder = {
                    Text("https://amazon.com.br/...\nhttps://mercadolivre.com.br/...")
                },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = {
                        clipboard.getText()?.text?.let { pasted ->
                            rawText = if (rawText.isBlank()) pasted else "$rawText\n$pasted"
                        }
                    },
                    enabled = !state.isImporting,
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = BuyListIcons.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Colar")
                }

                Surface(
                    shape = CircleShape,
                    color = if (detectedUrls.isNotEmpty()) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Text(
                        text = when (detectedUrls.size) {
                            0 -> "Nenhum link detectado"
                            1 -> "1 link detectado"
                            else -> "${detectedUrls.size} links detectados"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (detectedUrls.isNotEmpty()) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            if (state.isImporting) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ContainedLoadingIndicator(modifier = Modifier.size(40.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Processando ${state.completed} de ${state.total} links...",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            LinearWavyProgressIndicator(
                                progress = { progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp),
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onStartImport(detectedUrls) },
                enabled = detectedUrls.isNotEmpty() && !state.isImporting,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = if (state.isImporting) {
                        "Importando..."
                    } else {
                        "Importar ${detectedUrls.size} ${if (detectedUrls.size == 1) "link" else "links"}"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
