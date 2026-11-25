package com.example.kotlin_login.core.jwt

/**
 * Mantiene en memoria el token JWT de la sesión activa para adjuntarlo
 * automáticamente en los clientes HTTP (Retrofit y OkHttp) sin enviar tokens DEMO_ al servidor.
 */
object SessionTokenHolder {
    @Volatile
    var accessToken: String? = null

    fun bearerOrNull(): String? {
        val token = accessToken?.trim().orEmpty()
        val looksLikeJwt = token.split('.').size == 3
        return if (token.isNotBlank() && !token.startsWith("DEMO_", ignoreCase = true) && looksLikeJwt) {
            "Bearer $token"
        } else {
            null
        }
    }
}
