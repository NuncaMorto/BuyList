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
    val descriptionPtBr: String,
) {
    STATIC_EMERALD("static_emerald", "Emerald", "Verde assinatura do BuyList"),
    STATIC_TERRACOTTA("static_terracotta", "Terracotta", "Tons quentes de cerâmica"),
    STATIC_INDIGO("static_indigo", "Indigo", "Azul profundo e contraste limpo"),
    STATIC_ROSE("static_rose", "Rose", "Rosa vibrante e expressivo"),
    STATIC_OCEAN("static_ocean", "Oceano", "Azul ciano fresco e luminoso"),
    STATIC_AMBER("static_amber", "Âmbar Solar", "Dourado mel com superfícies quentes"),
    STATIC_VIOLET("static_violet", "Violeta Ametista", "Roxo sofisticado e moderno"),
    STATIC_TEAL("static_teal", "Turquesa Profundo", "Verde-azulado calmo e equilibrado"),
    STATIC_CRIMSON("static_crimson", "Carmesim", "Vermelho rubi marcante"),
    STATIC_SAGE("static_sage", "Sálvia Botânica", "Verde oliva suave e orgânico"),
    STATIC_SLATE("static_slate", "Ardósia Grafite", "Neutro minimalista de alto contraste"),
    STATIC_SUNSET("static_sunset", "Pôr do Sol", "Coral laranja energético"),
    SYSTEM_DYNAMIC("system_dynamic", "Sistema (Material You)", "Acompanha o papel de parede do Android");

    companion object {
        val staticPalettes: List<ColorSchemeMode>
            get() = entries.filter { it != SYSTEM_DYNAMIC }

        fun fromStorageKey(value: String?): ColorSchemeMode =
            entries.firstOrNull { it.storageKey == value } ?: STATIC_EMERALD
    }
}

enum class StoreDisplayMode(
    val storageKey: String,
    val labelPtBr: String,
    val descriptionPtBr: String,
) {
    BADGE("badge", "Flag pequena", "Mostra o nome da loja em uma tag compacta"),
    BORDER_HIGHLIGHT("border_highlight", "Cor da loja", "Highlight ao redor do card na cor da loja"),
    HIDDEN("hidden", "Ocultar", "Não exibe loja nem highlight nos cards");

    companion object {
        fun fromStorageKey(value: String?): StoreDisplayMode =
            entries.firstOrNull { it.storageKey == value } ?: BADGE
    }
}

@Immutable
data class UserPreferences(
    val colorSchemeMode: ColorSchemeMode = ColorSchemeMode.STATIC_EMERALD,
    val hideQueueTotal: Boolean = false,
    val monthlyBudgetCents: Long? = null,
    val budgetStrategy: BudgetStrategy = BudgetStrategy.PRIORITY_ORDER,
    val storeDisplayMode: StoreDisplayMode = StoreDisplayMode.BADGE,
    val autoCheckIntervalMinutes: Int = DEFAULT_AUTO_CHECK_MINUTES,
) {
    companion object {
        const val DEFAULT_AUTO_CHECK_MINUTES = 15
        val SUPPORTED_AUTO_CHECK_MINUTES = listOf(0, 5, 15, 30, 60)
    }
}

interface AppPreferencesRepository {
    val preferences: StateFlow<UserPreferences>

    fun setColorSchemeMode(mode: ColorSchemeMode)
    fun setHideQueueTotal(hidden: Boolean)
    fun setMonthlyBudgetCents(cents: Long?) {}
    fun setBudgetStrategy(strategy: BudgetStrategy) {}
    fun setStoreDisplayMode(mode: StoreDisplayMode) {}
    fun setAutoCheckIntervalMinutes(minutes: Int) {}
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

    override fun setStoreDisplayMode(mode: StoreDisplayMode) {
        _preferences.update { it.copy(storeDisplayMode = mode) }
    }

    override fun setAutoCheckIntervalMinutes(minutes: Int) {
        val sanitized = if (minutes in UserPreferences.SUPPORTED_AUTO_CHECK_MINUTES) {
            minutes
        } else {
            UserPreferences.DEFAULT_AUTO_CHECK_MINUTES
        }
        _preferences.update { it.copy(autoCheckIntervalMinutes = sanitized) }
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

    override fun setStoreDisplayMode(mode: StoreDisplayMode) {
        _preferences.update { it.copy(storeDisplayMode = mode) }
        prefs.edit().putString(KEY_STORE_DISPLAY_MODE, mode.storageKey).apply()
    }

    override fun setAutoCheckIntervalMinutes(minutes: Int) {
        val sanitized = if (minutes in UserPreferences.SUPPORTED_AUTO_CHECK_MINUTES) {
            minutes
        } else {
            UserPreferences.DEFAULT_AUTO_CHECK_MINUTES
        }
        _preferences.update { it.copy(autoCheckIntervalMinutes = sanitized) }
        prefs.edit().putInt(KEY_AUTO_CHECK_MINUTES, sanitized).apply()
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
        storeDisplayMode = StoreDisplayMode.fromStorageKey(
            prefs.getString(KEY_STORE_DISPLAY_MODE, StoreDisplayMode.BADGE.storageKey),
        ),
        autoCheckIntervalMinutes = prefs.getInt(
            KEY_AUTO_CHECK_MINUTES,
            UserPreferences.DEFAULT_AUTO_CHECK_MINUTES,
        ).let { saved ->
            if (saved in UserPreferences.SUPPORTED_AUTO_CHECK_MINUTES) {
                saved
            } else {
                UserPreferences.DEFAULT_AUTO_CHECK_MINUTES
            }
        },
    )

    private companion object {
        const val PREFS_NAME = "buylist_preferences"
        const val KEY_COLOR_SCHEME_MODE = "color_scheme_mode"
        const val KEY_HIDE_QUEUE_TOTAL = "hide_queue_total"
        const val KEY_MONTHLY_BUDGET_CENTS = "monthly_budget_cents"
        const val KEY_BUDGET_STRATEGY = "budget_strategy"
        const val KEY_STORE_DISPLAY_MODE = "store_display_mode"
        const val KEY_AUTO_CHECK_MINUTES = "auto_check_interval_minutes"
    }
}
