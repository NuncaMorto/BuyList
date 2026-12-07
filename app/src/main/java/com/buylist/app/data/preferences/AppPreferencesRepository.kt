package com.buylist.app.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import com.buylist.app.model.BudgetStrategy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ColorSchemeMode(
    val storageKey: String,
    val displayNamePtBr: String,
) {
    STATIC_EMERALD("static_emerald", "Emerald"),
    STATIC_TERRACOTTA("static_terracotta", "Terracotta"),
    STATIC_INDIGO("static_indigo", "Indigo"),
    STATIC_ROSE("static_rose", "Rose"),
    SYSTEM_DYNAMIC("system_dynamic", "Sistema (Material You)");

    companion object {
        fun fromStorageKey(value: String?): ColorSchemeMode =
            entries.firstOrNull { it.storageKey == value } ?: STATIC_EMERALD
    }
}

@Immutable
data class UserPreferences(
    val colorSchemeMode: ColorSchemeMode = ColorSchemeMode.STATIC_EMERALD,
    val hideQueueTotal: Boolean = false,
    val monthlyBudgetCents: Long? = null,
    val budgetStrategy: BudgetStrategy = BudgetStrategy.PRIORITY_ORDER,
)

interface AppPreferencesRepository {
    val preferences: StateFlow<UserPreferences>

    fun setColorSchemeMode(mode: ColorSchemeMode)
    fun setHideQueueTotal(hidden: Boolean)
    fun setMonthlyBudgetCents(cents: Long?) {}
    fun setBudgetStrategy(strategy: BudgetStrategy) {}
}

class InMemoryAppPreferencesRepository(
    initial: UserPreferences = UserPreferences(),
) : AppPreferencesRepository {
    private val _preferences = MutableStateFlow(initial)
    override val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    override fun setColorSchemeMode(mode: ColorSchemeMode) {
        _preferences.update { it.copy(colorSchemeMode = mode) }
    }

    override fun setHideQueueTotal(hidden: Boolean) {
        _preferences.update { it.copy(hideQueueTotal = hidden) }
    }

    override fun setMonthlyBudgetCents(cents: Long?) {
        _preferences.update { it.copy(monthlyBudgetCents = cents?.takeIf { v -> v > 0L }) }
    }

    override fun setBudgetStrategy(strategy: BudgetStrategy) {
        _preferences.update { it.copy(budgetStrategy = strategy) }
    }
}

class SharedPreferencesAppPreferencesRepository(
    context: Context,
) : AppPreferencesRepository {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    private val _preferences = MutableStateFlow(readInitialPreferences())
    override val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    override fun setColorSchemeMode(mode: ColorSchemeMode) {
        _preferences.update { it.copy(colorSchemeMode = mode) }
        prefs.edit().putString(KEY_COLOR_SCHEME_MODE, mode.storageKey).apply()
    }

    override fun setHideQueueTotal(hidden: Boolean) {
        _preferences.update { it.copy(hideQueueTotal = hidden) }
        prefs.edit().putBoolean(KEY_HIDE_QUEUE_TOTAL, hidden).apply()
    }

    override fun setMonthlyBudgetCents(cents: Long?) {
        val sanitized = cents?.takeIf { it > 0L }
        _preferences.update { it.copy(monthlyBudgetCents = sanitized) }
        if (sanitized == null) {
            prefs.edit().remove(KEY_MONTHLY_BUDGET_CENTS).apply()
        } else {
            prefs.edit().putLong(KEY_MONTHLY_BUDGET_CENTS, sanitized).apply()
        }
    }

    override fun setBudgetStrategy(strategy: BudgetStrategy) {
        _preferences.update { it.copy(budgetStrategy = strategy) }
        prefs.edit().putString(KEY_BUDGET_STRATEGY, strategy.storageKey).apply()
    }

    private fun readInitialPreferences(): UserPreferences = UserPreferences(
        colorSchemeMode = ColorSchemeMode.fromStorageKey(
            prefs.getString(KEY_COLOR_SCHEME_MODE, ColorSchemeMode.STATIC_EMERALD.storageKey),
        ),
        hideQueueTotal = prefs.getBoolean(KEY_HIDE_QUEUE_TOTAL, false),
        monthlyBudgetCents = if (prefs.contains(KEY_MONTHLY_BUDGET_CENTS)) {
            prefs.getLong(KEY_MONTHLY_BUDGET_CENTS, 0L).takeIf { it > 0L }
        } else {
            null
        },
        budgetStrategy = BudgetStrategy.fromStorageKey(
            prefs.getString(KEY_BUDGET_STRATEGY, BudgetStrategy.PRIORITY_ORDER.storageKey),
        ),
    )

    private companion object {
        const val PREFS_NAME = "buylist_preferences"
        const val KEY_COLOR_SCHEME_MODE = "color_scheme_mode"
        const val KEY_HIDE_QUEUE_TOTAL = "hide_queue_total"
        const val KEY_MONTHLY_BUDGET_CENTS = "monthly_budget_cents"
        const val KEY_BUDGET_STRATEGY = "budget_strategy"
    }
}
