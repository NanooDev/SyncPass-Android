package com.example.kotlin_login.core.jwt

import com.google.gson.Gson
import java.util.Base64

object JwtDecoder {
    private val gson = Gson()

    fun decode(accessToken: String): Result<SessionUser> = runCatching {
        if (accessToken.startsWith("DEMO_")) {
            val roleSlug = accessToken.removePrefix("DEMO_")
            return@runCatching SessionUser(
                username = when (roleSlug) {
                    "coordinator" -> "profesor.coordinador@duocuc.cl"
                    "volunteer" -> "voluntario.estudiante@duocuc.cl"
                    "attendee" -> "beneficiario.comunitario@comunidad.cl"
                    "admin" -> "admin.syncpass@duocuc.cl"
                    else -> "usuario@duocuc.cl"
                },
                roles = listOf(roleSlug),
                iss = "https://syncpass.duocuc.cl",
                sub = "demo-user-id",
                iat = System.currentTimeMillis() / 1000,
                exp = (System.currentTimeMillis() / 1000) + 86400
            )
        }
        val parts = accessToken.split(".")
        require(parts.size == 3) { "Token sin formato JWT" }
        val json = String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
        gson.fromJson(json, SessionUser::class.java)
    }

    fun createDemoToken(roleSlug: String): String = "DEMO_$roleSlug"

    fun isTokenExpired(
        accessToken: String,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
    ): Boolean {
        val user = decode(accessToken).getOrNull() ?: return true
        return user.exp > 0L && user.exp <= nowEpochSeconds
    }

    fun resolveRoleRoute(accessToken: String?): String {
        if (accessToken.isNullOrBlank()) return "login"
        val user = decode(accessToken).getOrNull() ?: return "docente"
        return when (user.roles.firstOrNull()?.lowercase()) {
            "coordinator", "coordinador", "docente" -> "docente"
            "volunteer", "voluntario" -> "voluntario"
            "attendee", "beneficiario", "alumno", "estudiante" -> "beneficiario"
            "admin", "administrador" -> "admin"
            else -> "docente"
        }
    }
}
