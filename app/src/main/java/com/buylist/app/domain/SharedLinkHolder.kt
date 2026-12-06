package com.buylist.app.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SharedLinkHolder {
    private val _pendingSharedText = MutableStateFlow<String?>(null)
    val pendingSharedText: StateFlow<String?> = _pendingSharedText.asStateFlow()

    fun submit(rawText: String?) {
        val cleaned = rawText?.trim()?.takeIf { it.isNotEmpty() } ?: return
        _pendingSharedText.value = cleaned
    }

    fun consume() {
        _pendingSharedText.value = null
    }
}
