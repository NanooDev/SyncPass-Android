package com.example.kotlin_login.core.jwt

import android.content.SharedPreferences

/**
 * Persiste el token de sesión activa en SharedPreferences para mantener
 * la sesión entre reinicios de la app y limpiarla explícitamente al cerrar sesión.
 */
object SessionPersistence {
    private const val KEY_ACCESS_TOKEN = "access_token"

    fun saveToken(prefs: SharedPreferences, token: String?) {
        val clean = token?.trim().orEmpty()
        if (clean.isBlank()) {
            clearToken(prefs)
        } else {
            prefs.edit().putString(KEY_ACCESS_TOKEN, clean).apply()
        }
    }

    fun loadValidToken(
        prefs: SharedPreferences,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
    ): String? {
        val stored = prefs.getString(KEY_ACCESS_TOKEN, null)?.trim().orEmpty()
        if (stored.isBlank()) return null
        if (JwtDecoder.isTokenExpired(stored, nowEpochSeconds)) {
            clearToken(prefs)
            return null
        }
        SessionTokenHolder.accessToken = stored
        return stored
    }

    fun clearToken(prefs: SharedPreferences) {
        prefs.edit().remove(KEY_ACCESS_TOKEN).apply()
        SessionTokenHolder.accessToken = null
    }
}
