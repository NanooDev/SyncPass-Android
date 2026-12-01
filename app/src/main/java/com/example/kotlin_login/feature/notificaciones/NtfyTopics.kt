package com.example.kotlin_login.feature.notificaciones

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Genera el topico unico de ntfy a partir del email del usuario,
 * replicando el algoritmo de hash SHA-256 (prefijo app_vibe_ y 20 caracteres hex).
 */
object NtfyTopics {

    private const val TOPIC_PREFIX = "app_vibe_"
    private const val TOPIC_HASH_LENGTH = 20

    fun generate(email: String): String {
        val normalized = email.trim().lowercase()
        if (normalized.isEmpty()) return "${TOPIC_PREFIX}default"
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hash = digest.digest(normalized.toByteArray(StandardCharsets.UTF_8))
            val hex = StringBuilder()
            for (b in hash) {
                val h = Integer.toHexString(0xff and b.toInt())
                if (h.length == 1) hex.append('0')
                hex.append(h)
            }
            TOPIC_PREFIX + hex.toString().substring(0, TOPIC_HASH_LENGTH)
        } catch (e: Exception) {
            TOPIC_PREFIX + "default"
        }
    }
}
