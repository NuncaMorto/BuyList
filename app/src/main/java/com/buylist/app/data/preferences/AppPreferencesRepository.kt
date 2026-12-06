package com.buylist.app.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ColorSchemeMode(val storageKey: String) {
    STATIC_EMERALD("static_emerald"),
    SYSTEM_DYNAMIC("system_dynamic");

    companion object {
        fun fromStorageKey(value: String?): ColorSchemeMode =
            entries.firstOrNull { it.storageKey == value } ?: STATIC_EMERALD
    }
}

@Immutable
data class UserPreferences(
    val colorSchemeMode: ColorSchemeMode = ColorSchemeMode.STATIC_EMERALD,
    val hideQueueTotal: Boolean = false,
)

interface AppPreferencesRepository {
    val preferences: StateFlow<UserPreferences>

    fun setColorSchemeMode(mode: ColorSchemeMode)
    fun setHideQueueTotal(hidden: Boolean)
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

    private fun readInitialPreferences(): UserPreferences = UserPreferences(
        colorSchemeMode = ColorSchemeMode.fromStorageKey(
            prefs.getString(KEY_COLOR_SCHEME_MODE, ColorSchemeMode.STATIC_EMERALD.storageKey),
        ),
        hideQueueTotal = prefs.getBoolean(KEY_HIDE_QUEUE_TOTAL, false),
    )

    private companion object {
        const val PREFS_NAME = "buylist_preferences"
        const val KEY_COLOR_SCHEME_MODE = "color_scheme_mode"
        const val KEY_HIDE_QUEUE_TOTAL = "hide_queue_total"
    }
}
