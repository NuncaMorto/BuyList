package com.buylist.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buylist.app.domain.BuyListRepository
import com.buylist.app.domain.SharedLinkHolder
import com.buylist.app.ui.components.AddEditItemSheet
import com.buylist.app.ui.screens.PriorityQueueScreen
import com.buylist.app.ui.screens.RecurringStockScreen
import com.buylist.app.ui.theme.BuyListTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuyListAppRoot(
    repository: BuyListRepository,
    sharedLinkHolder: SharedLinkHolder,
) {
    BuyListTheme {
        val viewModel: MainViewModel = viewModel(
            factory = MainViewModel.factory(
                repository = repository,
                sharedLinkHolder = sharedLinkHolder,
            ),
        )
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(uiState.snackbarMessage, uiState.undoRestoreItemId) {
            val message = uiState.snackbarMessage ?: return@LaunchedEffect
            val actionLabel = uiState.snackbarActionLabel
            val undoId = uiState.undoRestoreItemId

            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                withDismissAction = true,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            viewModel.dismissSnackbar()
            if (result == SnackbarResult.ActionPerformed && undoId != null) {
                viewModel.restoreBoughtItemById(undoId)
            }
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "BuyList",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = "Fila de Prioridade • 100% Offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    NavigationBarItem(
                        selected = uiState.activeTab == AppTab.QUEUE,
                        onClick = { viewModel.selectTab(AppTab.QUEUE) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (uiState.totalQueueCount > 0) {
                                        Badge {
                                            Text(uiState.totalQueueCount.toString())
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FormatListNumbered,
                                    contentDescription = "Fila",
                                )
                            }
                        },
                        label = { Text("Fila") },
                    )

                    NavigationBarItem(
                        selected = uiState.activeTab == AppTab.STOCK_AND_HISTORY,
                        onClick = { viewModel.selectTab(AppTab.STOCK_AND_HISTORY) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (uiState.boughtRecurringItems.isNotEmpty()) {
                                        Badge {
                                            Text(uiState.boughtRecurringItems.size.toString())
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Autorenew,
                                    contentDescription = "Recorrentes",
                                )
                            }
                        },
                        label = { Text("Recorrentes") },
                    )
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.openAddSheet() },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                        )
                    },
                    text = { Text("Adicionar") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState)
            },
        ) { innerPadding ->
            when (uiState.activeTab) {
                AppTab.QUEUE -> {
                    PriorityQueueScreen(
                        uiState = uiState,
                        onSelectKind = viewModel::selectKindFilter,
                        onSelectCategory = viewModel::selectCategoryFilter,
                        onClearFilters = viewModel::clearFilters,
                        onOpenStockTab = { viewModel.selectTab(AppTab.STOCK_AND_HISTORY) },
                        onMoveQueueItem = viewModel::onMoveQueueItem,
                        onCommitQueueReorder = viewModel::onCommitQueueReorder,
                        onEditItem = viewModel::openEditSheet,
                        onDeleteItem = viewModel::deleteItem,
                        onMarkItemBought = viewModel::markItemBought,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
                AppTab.STOCK_AND_HISTORY -> {
                    RecurringStockScreen(
                        boughtRecurringItems = uiState.boughtRecurringItems,
                        boughtHistoryItems = uiState.boughtHistoryItems,
                        onMarkDepleted = viewModel::markRecurringDepleted,
                        onRestoreToQueue = viewModel::restoreBoughtItem,
                        onEditItem = viewModel::openEditSheet,
                        onDeleteItem = viewModel::deleteItem,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }

        val currentSheet = uiState.sheetState
        if (currentSheet != null) {
            AddEditItemSheet(
                state = currentSheet,
                categories = uiState.categories,
                onDismiss = viewModel::dismissSheet,
                onUrlChanged = viewModel::onSheetUrlChanged,
                onTriggerPreview = viewModel::triggerLinkPreview,
                onTitleChanged = viewModel::onSheetTitleChanged,
                onStoreNameChanged = viewModel::onSheetStoreNameChanged,
                onPriceChanged = viewModel::onSheetPriceInputChanged,
                onCurrencyChanged = viewModel::onSheetCurrencyChanged,
                onKindChanged = viewModel::onSheetKindChanged,
                onCategoryChanged = viewModel::onSheetCategoryChanged,
                onRecurrenceModeChanged = viewModel::onSheetRecurrenceModeChanged,
                onIntervalDaysChanged = viewModel::onSheetIntervalDaysChanged,
                onNotesChanged = viewModel::onSheetNotesChanged,
                onSave = viewModel::saveSheetItem,
            )
        }
    }
}
