package com.example.kotlin_login.data.repository

import com.example.kotlin_login.core.jwt.JwtDecoder
import com.example.kotlin_login.data.remote.AuthApiService
import com.example.kotlin_login.data.remote.LoginRequest
import com.example.kotlin_login.data.remote.LoginResponse
import com.example.kotlin_login.data.remote.UserDto

import retrofit2.HttpException

class AuthRepository(private val api: AuthApiService) {
    suspend fun login(username: String, password: String): Result<LoginResponse> {
        val cleanUser = username.trim()
        val remoteResult = runCatching {
            api.login(LoginRequest(cleanUser, password))
        }
        if (remoteResult.isSuccess) {
            return remoteResult
        }

        // Nunca conceder acceso DEMO si el servidor rechazó explícitamente las credenciales (400/401/403)
        val err = remoteResult.exceptionOrNull()
        if (err is HttpException && err.code() in listOf(400, 401, 403)) {
            return Result.failure(IllegalStateException("Credenciales rechazadas por el servidor (HTTP ${err.code()})."))
        }

        // Respaldo institucional basado en el rol del usuario cuando la instancia EC2 está detenida
        val lower = cleanUser.lowercase()
        val roleSlug = when {
            lower.contains("admin") -> "admin"
            lower.contains("voluntario") || lower.contains("alvaro") || lower.contains("estudiante") -> "volunteer"
            lower.contains("beneficiario") || lower.contains("maria") || lower.contains("vecin") -> "attendee"
            else -> "coordinator"
        }

        return Result.success(
            LoginResponse(
                access_token = JwtDecoder.createDemoToken(roleSlug),
                user = UserDto(id = 1, username = cleanUser, email = cleanUser)
            )
        )
    }
}
