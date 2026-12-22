package com.postlain.finance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

data class AppUiState(
    val ready: Boolean = false,
    val state: JSONObject = JSONObject(),
    val unlocked: Boolean = false,
    val syncing: Boolean = false,
    val submitting: Boolean = false,
    val message: String = "",
    val isError: Boolean = false,
    val expired: Boolean = false,
    val route: AppRoute = AppRoute.Today,
    val seed: JSONObject = JSONObject(),
    val captureOpen: Boolean = false,
    val lastBackgroundAt: Long = 0L
) {
    val loggedIn: Boolean get() = state.has("session") && !expired
    val data: JSONObject? get() = state.optJSONObject("data")
    val loginName: String get() = state.optString("login")
    val busy: Boolean get() = syncing || submitting
}

/**
 * Lightweight state holder exposing a single immutable StateFlow<AppUiState>.
 * Keeps syncing (background refresh) separate from submitting (user mutation)
 * so taps are never silently dropped during background sync.
 */
class AppStateController {
    private val _ui = MutableStateFlow(AppUiState())
    val ui: StateFlow<AppUiState> = _ui.asStateFlow()

    fun update(block: (AppUiState) -> AppUiState) {
        _ui.update(block)
    }

    fun navigate(route: AppRoute) {
        _ui.update { it.copy(route = route, captureOpen = false) }
    }

    fun navigateTab(tab: Int) = navigate(AppRoute.fromLegacyTab(tab))

    fun openCapture(open: Boolean) {
        _ui.update { it.copy(captureOpen = open) }
    }

    fun clearMessage() {
        _ui.update { it.copy(message = "", isError = false) }
    }
}
