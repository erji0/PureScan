package com.purescan.app.data.auth

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SessionState {
    data object Unauthenticated : SessionState
    data object Guest : SessionState
    data class Authenticated(
        val userId: Long,
        val username: String,
        val nickname: String
    ) : SessionState
}

class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _sessionState = MutableStateFlow(loadInitialState())
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    private fun loadInitialState(): SessionState {
        val mode = prefs.getString(KEY_MODE, MODE_NONE) ?: MODE_NONE
        return when (mode) {
            MODE_GUEST -> SessionState.Guest
            MODE_USER -> {
                val id = prefs.getLong(KEY_USER_ID, -1L)
                val username = prefs.getString(KEY_USERNAME, "").orEmpty()
                val nickname = prefs.getString(KEY_NICKNAME, "").orEmpty()
                if (id > 0L && username.isNotBlank()) {
                    SessionState.Authenticated(id, username, nickname.ifBlank { username })
                } else {
                    SessionState.Unauthenticated
                }
            }
            else -> SessionState.Unauthenticated
        }
    }

    fun saveUserSession(userId: Long, username: String, nickname: String) {
        prefs.edit()
            .putString(KEY_MODE, MODE_USER)
            .putLong(KEY_USER_ID, userId)
            .putString(KEY_USERNAME, username)
            .putString(KEY_NICKNAME, nickname)
            .apply()
        _sessionState.value = SessionState.Authenticated(userId, username, nickname)
    }

    fun enterGuestMode() {
        prefs.edit()
            .putString(KEY_MODE, MODE_GUEST)
            .remove(KEY_USER_ID)
            .remove(KEY_USERNAME)
            .remove(KEY_NICKNAME)
            .apply()
        _sessionState.value = SessionState.Guest
    }

    fun logout() {
        prefs.edit()
            .putString(KEY_MODE, MODE_NONE)
            .remove(KEY_USER_ID)
            .remove(KEY_USERNAME)
            .remove(KEY_NICKNAME)
            .apply()
        _sessionState.value = SessionState.Unauthenticated
    }

    companion object {
        private const val PREFS_NAME = "purescan_auth_session"
        private const val KEY_MODE = "session_mode"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USERNAME = "username"
        private const val KEY_NICKNAME = "nickname"
        private const val MODE_NONE = "none"
        private const val MODE_GUEST = "guest"
        private const val MODE_USER = "user"
    }
}
