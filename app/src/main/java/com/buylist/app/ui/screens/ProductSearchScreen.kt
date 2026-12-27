package com.buylist.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.buylist.app.model.SearchProductHit
import com.buylist.app.model.SearchSegment
import com.buylist.app.model.SearchSortMode
import com.buylist.app.ui.MainViewModel
import com.buylist.app.ui.components.ProductThumbnail
import com.buylist.app.ui.components.openExternalLink
import com.buylist.app.ui.state.ProductSearchState
import com.buylist.app.ui.theme.BuyListIcons
import com.buylist.app.ui.theme.LocalBuyListDarkTheme
import com.buylist.app.ui.theme.storeBrandColor
import com.buylist.app.ui.util.formatPrice
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

private val SUGGESTION_QUERIES = listOf(
    "Short masculino academia",
    "Tênis corrida masculino",
    "Camiseta dry fit",
    "Fone bluetooth",
    "Creatina",
    "Airfryer",
)

private data class SegmentChipMeta(
    val segment: SearchSegment,
    val label: String,
    val icon: ImageVector,
)

private val SEGMENT_OPTIONS = listOf(
    SegmentChipMeta(SearchSegment.ALL, "Tudo", BuyListIcons.Sparkle),
    SegmentChipMeta(SearchSegment.FASHION_SPORTS, "Moda & Esporte", BuyListIcons.Checkroom),
    SegmentChipMeta(SearchSegment.TECH_HOME, "Tech & Casa", BuyListIcons.Devices),
    SegmentChipMeta(SearchSegment.HEALTH_GROCERY, "Saúde", BuyListIcons.MedicalServices),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProductSearchScreen(
    state: ProductSearchState,
    queuedNormalizedUrls: Set<String>,
    listState: LazyListState,
    onQueryChanged: (String) -> Unit,
    onExecuteSearch: (String?) -> Unit,
    onClearSearch: () -> Unit,
    onSelectSegment: (SearchSegment) -> Unit,
    onSelectStoreFilter: (String?) -> Unit,
    onSelectSizeFilter: (String?) -> Unit,
    onSelectSortMode: (SearchSortMode) -> Unit,
    onClearLocalFilters: () -> Unit,
    onInspectProduct: (SearchProductHit) -> Unit,
    onQuickAdd: (SearchProductHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val submitSearch: (String?) -> Unit = { overrideQuery ->
        focusManager.clearFocus()
        keyboardController?.hide()
        onExecuteSearch(overrideQuery)
    }

    val storeCounts = remember(state.hits, state.selectedSizeFilter) { state.storeFilterCounts }
    val sizeFilters = remember(state.hits, state.selectedStoreFilter) { state.availableSizeFilters }
    val filteredHits = remember(
        state.hits,
        state.selectedStoreFilter,
        state.selectedSizeFilter,
        state.sortMode,
    ) {
        state.filteredHits
    }
    val hasLocalFilter = state.selectedStoreFilter != null ||
        state.selectedSizeFilter != null ||
        state.sortMode != SearchSortMode.RELEVANCE
    val failedStores = remember(state.storeStatuses) { state.failedStoreNames }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = 128.dp + navBarBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Editorial header
        item(key = "search_header", contentType = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Explorar lojas",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Compare preços, tamanhos e ficha técnica",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Prominent search input + compact Buscar button
        item(key = "search_bar", contentType = "search_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChanged,
                    placeholder = {
                        Text(
                            text = "Ex: short masculino academia, creatina...",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = BuyListIcons.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        if (state.query.isNotEmpty() || state.lastSearchedQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onClearSearch()
                                },
                            ) {
                                Icon(
                                    imageVector = BuyListIcons.Close,
                                    contentDescription = "Limpar pesquisa",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { submitSearch(null) },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier.weight(1f),
                )

                Button(
                    onClick = { submitSearch(null) },
                    enabled = !state.isSearching,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier.height(54.dp),
                ) {
                    Text(
                        text = "Buscar",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        // Segment selector row
        item(key = "segment_chips", contentType = "segments") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(SEGMENT_OPTIONS, key = { it.segment.name }) { option ->
                    val selected = state.segment == option.segment
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onSelectSegment(option.segment)
                        },
                        label = {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        ),
                    )
                }
            }
        }

        // Main body states
        when {
            state.isSearching -> {
                item(key = "loading_card", contentType = "loading") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SearchLoadingCard(query = state.query)
                    }
                }
            }

            state.errorMessage != null -> {
                item(key = "error_card", contentType = "error") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SearchMessageCard(
                            icon = BuyListIcons.Info,
                            title = "Não foi possível concluir a busca",
                            message = state.errorMessage,
                            primaryActionLabel = "Tentar novamente",
                            onPrimaryAction = {
                                val retryTerm = state.query.ifBlank { state.lastSearchedQuery }
                                submitSearch(retryTerm)
                            },
                        )
                    }
                }
            }

            state.hits.isEmpty() && state.lastSearchedQuery.isBlank() -> {
                item(key = "initial_explore", contentType = "initial") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        InitialSearchExploreSection(
                            recentQueries = state.recentQueries,
                            onPickQuery = { term ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                submitSearch(term)
                            },
                        )
                    }
                }
            }

            state.hits.isEmpty() && state.lastSearchedQuery.isNotBlank() -> {
                item(key = "empty_results", contentType = "empty") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SearchMessageCard(
                            icon = BuyListIcons.Search,
                            title = "Nenhum produto encontrado",
                            message = "Não encontramos ofertas para \"${state.lastSearchedQuery}\" nas lojas consultadas agora. Tente um termo mais amplo ou outro segmento.",
                            primaryActionLabel = "Tentar novamente",
                            onPrimaryAction = { submitSearch(state.lastSearchedQuery) },
                        )
                    }
                }
            }

            else -> {
                // Summary & local filter chips
                item(key = "results_summary_and_filters", contentType = "filters") {
                    ResultsHeaderAndFilters(
                        totalHitsCount = state.hits.size,
                        filteredHitsCount = filteredHits.size,
                        storeCounts = storeCounts,
                        sizeFilters = sizeFilters,
                        selectedStoreFilter = state.selectedStoreFilter,
                        selectedSizeFilter = state.selectedSizeFilter,
                        sortMode = state.sortMode,
                        failedStoreNames = failedStores,
                        hasLocalFilter = hasLocalFilter,
                        onSelectStoreFilter = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectStoreFilter(it)
                        },
                        onSelectSizeFilter = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectSizeFilter(it)
                        },
                        onSelectSortMode = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectSortMode(it)
                        },
                        onClearLocalFilters = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClearLocalFilters()
                        },
                    )
                }

                if (filteredHits.isEmpty()) {
                    item(key = "filtered_empty", contentType = "empty") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SearchMessageCard(
                                icon = BuyListIcons.FilterOff,
                                title = "Nenhum item com esses filtros",
                                message = "Ajuste a loja ou o tamanho selecionado para ver as ${state.hits.size} ofertas encontradas.",
                                primaryActionLabel = "Limpar filtros",
                                onPrimaryAction = onClearLocalFilters,
                                secondaryActionLabel = "Tentar novamente",
                                onSecondaryAction = { submitSearch(state.lastSearchedQuery) },
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredHits,
                        key = { "${it.storeKey}_${it.id}" },
                        contentType = { "search_result_card" },
                    ) { hit ->
                        val isAlreadyInQueue = remember(hit.url, queuedNormalizedUrls) {
                            val normalized = MainViewModel.normalizeComparableUrl(hit.url)
                            normalized.isNotEmpty() && normalized in queuedNormalizedUrls
                        }
                        SearchResultCard(
                            hit = hit,
                            isAlreadyInQueue = isAlreadyInQueue,
                            onClick = { onInspectProduct(hit) },
                            onQuickAdd = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onQuickAdd(hit)
                            },
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .animateItem(),
                        )
                    }
                }
            }
        }

        // External stores footer after a search finishes
        if (state.lastSearchedQuery.isNotBlank() && !state.isSearching) {
            item(key = "external_stores_footer", contentType = "footer") {
                ExternalStoresFooterCard(
                    query = state.lastSearchedQuery,
                    onOpenMercadoLivre = {
                        val slug = toSearchSlug(state.lastSearchedQuery)
                        openExternalLink(context, "https://lista.mercadolivre.com.br/$slug")
                    },
                    onOpenShopee = {
                        val encoded = URLEncoder.encode(state.lastSearchedQuery.trim(), "UTF-8")
                        openExternalLink(context, "https://shopee.com.br/search?keyword=$encoded")
                    },
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InitialSearchExploreSection(
    recentQueries: List<String>,
    onPickQuery: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (recentQueries.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = BuyListIcons.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Buscas recentes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    recentQueries.forEach { term ->
                        Surface(
                            onClick = { onPickQuery(term) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = BuyListIcons.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = term,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = BuyListIcons.Sparkle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Sugestões para explorar",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SUGGESTION_QUERIES.forEach { suggestion ->
                    Surface(
                        onClick = { onPickQuery(suggestion) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    ) {
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = BuyListIcons.ShoppingBag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Busca simultânea em várias lojas",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Consultamos lojas brasileiras ao mesmo tempo para comparar preços, ver tamanhos disponíveis, material e especificações técnicas direto no app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchLoadingCard(query: String) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ContainedLoadingIndicator(modifier = Modifier.size(52.dp))
            Text(
                text = "Consultando lojas...",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (query.isNotBlank()) {
                Text(
                    text = "Buscando \"$query\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SearchMessageCard(
    icon: ImageVector,
    title: String,
    message: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Button(
                    onClick = onPrimaryAction,
                    shape = CircleShape,
                ) {
                    Text(
                        text = primaryActionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        shape = CircleShape,
                    ) {
                        Text(
                            text = secondaryActionLabel,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultsHeaderAndFilters(
    totalHitsCount: Int,
    filteredHitsCount: Int,
    storeCounts: List<Pair<String, Int>>,
    sizeFilters: List<String>,
    selectedStoreFilter: String?,
    selectedSizeFilter: String?,
    sortMode: SearchSortMode,
    failedStoreNames: List<String>,
    hasLocalFilter: Boolean,
    onSelectStoreFilter: (String?) -> Unit,
    onSelectSizeFilter: (String?) -> Unit,
    onSelectSortMode: (SearchSortMode) -> Unit,
    onClearLocalFilters: () -> Unit,
) {
    val isDark = LocalBuyListDarkTheme.current
    val storeCount = storeCounts.size
    val offerWord = if (filteredHitsCount == 1) "oferta" else "ofertas"
    val storeWord = if (storeCount == 1) "loja" else "lojas"
    val summaryText = if (filteredHitsCount != totalHitsCount) {
        "$filteredHitsCount de $totalHitsCount $offerWord em $storeCount $storeWord"
    } else {
        "$filteredHitsCount $offerWord em $storeCount $storeWord"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (failedStoreNames.isNotEmpty()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = if (failedStoreNames.size == 1) {
                            "1 loja indisponível"
                        } else {
                            "${failedStoreNames.size} lojas indisponíveis"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }

        // Store filter chips
        val allStoreTotal = remember(storeCounts, totalHitsCount) {
            storeCounts.sumOf { it.second }.takeIf { it > 0 } ?: totalHitsCount
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            item(key = "store_all") {
                val selected = selectedStoreFilter == null
                FilterChip(
                    selected = selected,
                    onClick = { onSelectStoreFilter(null) },
                    label = {
                        Text(
                            text = "Todas ($allStoreTotal)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    ),
                )
            }
            items(storeCounts, key = { "store_${it.first}" }) { (storeName, count) ->
                val selected = selectedStoreFilter.equals(storeName, ignoreCase = true)
                val dotColor = remember(storeName, isDark) { storeBrandColor(storeName, isDark) }
                FilterChip(
                    selected = selected,
                    onClick = { onSelectStoreFilter(storeName) },
                    label = {
                        Text(
                            text = "$storeName ($count)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    },
                    leadingIcon = if (dotColor != null) {
                        {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }
                    } else {
                        null
                    },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    ),
                )
            }
        }

        // Sort + dynamic size filters
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(
                items = listOf(
                    SearchSortMode.RELEVANCE to "Relevância",
                    SearchSortMode.PRICE_ASC to "Menor preço",
                    SearchSortMode.PRICE_DESC to "Maior preço",
                ),
                key = { "sort_${it.first.name}" },
            ) { (mode, label) ->
                val selected = sortMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSortMode(mode) },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    ),
                )
            }

            if (sizeFilters.isNotEmpty()) {
                item(key = "size_divider") {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .width(1.dp)
                            .height(22.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    )
                }
                items(sizeFilters, key = { "size_$it" }) { sizeLabel ->
                    val selected = selectedSizeFilter.equals(sizeLabel, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectSizeFilter(sizeLabel) },
                        label = {
                            Text(
                                text = "Tam. $sizeLabel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        ),
                    )
                }
            }

            if (hasLocalFilter) {
                item(key = "clear_local_filters") {
                    FilterChip(
                        selected = false,
                        onClick = onClearLocalFilters,
                        label = {
                            Text(
                                text = "Limpar",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = BuyListIcons.FilterOff,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        border = null,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchResultCard(
    hit: SearchProductHit,
    isAlreadyInQueue: Boolean,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalBuyListDarkTheme.current
    val storeColor = remember(hit.storeName, isDark) {
        storeBrandColor(hit.storeName, isDark)
    }
    val discount = hit.discountPercent
    val showBrand = remember(hit.brand, hit.storeName) {
        val brand = hit.brand?.trim()
        !brand.isNullOrEmpty() && !brand.equals(hit.storeName.trim(), ignoreCase = true)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = storeColor?.let { BorderStroke(1.dp, it.copy(alpha = 0.28f)) },
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ProductThumbnail(
                    imageUrl = hit.imageUrl,
                    contentDescription = hit.title,
                    size = 92.dp,
                    cornerRadius = 18.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    // Top metadata row: store badge + brand + rating
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hit.storeName.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    if (storeColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(storeColor),
                                        )
                                    }
                                    Text(
                                        text = hit.storeName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (showBrand) {
                            Text(
                                text = hit.brand.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (hit.rating != null && hit.rating > 0f) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = BuyListIcons.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp),
                                )
                                val ratingStr = formatRatingPtBr(hit.rating)
                                val countPart = hit.reviewCount?.takeIf { it > 0 }?.let { " ($it)" }.orEmpty()
                                Text(
                                    text = "$ratingStr$countPart",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Text(
                        text = hit.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    // Price line + crossed list price + discount pill
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatPrice(hit.priceCents, hit.currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (hit.priceCents != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                        if (hit.listPriceCents != null &&
                            hit.priceCents != null &&
                            hit.listPriceCents > hit.priceCents
                        ) {
                            Text(
                                text = formatPrice(hit.listPriceCents, hit.currency),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    textDecoration = TextDecoration.LineThrough,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                maxLines = 1,
                            )
                        }
                        if (discount != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "-$discount%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }

                    if (!hit.installmentsText.isNullOrBlank()) {
                        Text(
                            text = hit.installmentsText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Bottom strip: dynamic attributes + quick add / in queue pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val hasSizes = hit.availableSizes.isNotEmpty()
                    val hasMaterial = !hit.materialSummary.isNullOrBlank()
                    if (hasSizes) {
                        val sizeSummary = remember(hit.availableSizes) {
                            val shown = hit.availableSizes.take(5).joinToString(" · ")
                            val extra = hit.availableSizes.size - 5
                            if (extra > 0) "Tam: $shown +$extra" else "Tam: $shown"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                        ) {
                            Text(
                                text = sizeSummary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (hasMaterial) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = hit.materialSummary.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (!hasSizes && !hasMaterial && hit.specs.isNotEmpty()) {
                        hit.specs.take(3).forEach { spec ->
                            val chipLabel = if (spec.value.length <= 16) {
                                "${spec.key}: ${spec.value}"
                            } else {
                                spec.value
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = chipLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                if (isAlreadyInQueue) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = BuyListIcons.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Na fila",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onQuickAdd),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = BuyListIcons.Add,
                                contentDescription = "Adicionar à fila",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Adicionar",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExternalStoresFooterCard(
    query: String,
    onOpenMercadoLivre: () -> Unit,
    onOpenShopee: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Quer comparar também fora daqui?",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Abrir busca por \"$query\" no navegador ou app:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenMercadoLivre,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "Mercado Livre",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = BuyListIcons.OpenExternal,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                }
                OutlinedButton(
                    onClick = onOpenShopee,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "Shopee",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = BuyListIcons.OpenExternal,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Text(
                text = "Compartilhe qualquer link de lá direto pro BuyList",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun toSearchSlug(query: String): String {
    val normalized = Normalizer.normalize(query.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
    val withoutAccents = normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    return withoutAccents
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifEmpty { "ofertas" }
}

internal fun formatRatingPtBr(rating: Float): String {
    return String.format(Locale.forLanguageTag("pt-BR"), "%.1f", rating)
}
