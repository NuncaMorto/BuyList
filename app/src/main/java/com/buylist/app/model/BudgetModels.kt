package com.buylist.app.model

import androidx.compose.runtime.Immutable

enum class BudgetStrategy(val storageKey: String, val labelPtBr: String) {
    PRIORITY_ORDER("priority_order", "Prioridade"),
    ESSENTIALS_FIRST("essentials_first", "Essenciais"),
    MAX_ITEMS("max_items", "Mais itens");

    companion object {
        fun fromStorageKey(value: String?): BudgetStrategy =
            entries.firstOrNull { it.storageKey == value } ?: PRIORITY_ORDER
    }
}

enum class QueueSortMode(val labelPtBr: String) {
    MANUAL_PRIORITY("Prioridade"),
    PRICE_ASC("Menor preço"),
    PRICE_DESC("Maior preço"),
    GROUP_BY_STORE("Por loja"),
}

@Immutable
data class BudgetSimulation(
    val budgetCents: Long,
    val strategy: BudgetStrategy,
    val includedIds: Set<Long>,
    val excludedIds: Set<Long>,
    val spentCents: Long,
    val remainingCents: Long,
    val utilizationRatio: Float,
)
