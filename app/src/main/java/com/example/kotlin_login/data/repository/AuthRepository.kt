package com.example.kotlin_login.data.repository

import com.example.kotlin_login.core.jwt.JwtDecoder
import com.example.kotlin_login.data.remote.AuthApiService
import com.example.kotlin_login.data.remote.LoginRequest
import com.example.kotlin_login.data.remote.LoginResponse
import com.example.kotlin_login.data.remote.RegisterRequest
import com.example.kotlin_login.data.remote.UserDto
import com.google.gson.JsonParser
import retrofit2.HttpException
import java.io.IOException

class AuthClientException(val httpCode: Int, message: String) : IllegalStateException(message)
class AuthServerUnavailableException(val httpCode: Int, message: String) : IllegalStateException(message)
class AuthOfflineException(message: String, cause: Throwable? = null) : IllegalStateException(message, cause)

data class RegisterOutcome(
    val accessToken: String,
    val message: String,
    val requiresEmailConfirmation: Boolean
)

class AuthRepository(private val api: AuthApiService) {

    suspend fun login(username: String, password: String): Result<LoginResponse> {
        val cleanUser = username.trim()
        val remoteResult = runCatching {
            api.login(LoginRequest(username = cleanUser, password = password, email = cleanUser))
        }
        if (remoteResult.isSuccess) {
            val body = remoteResult.getOrThrow()
            val token = body.resolvedAccessToken()
            if (body.success == false || token.isBlank()) {
                return Result.failure(
                    AuthClientException(
                        401,
                        body.resolvedMessage() ?: "El servidor no devolvió una sesión válida."
                    )
                )
            }
            return Result.success(body.copy(access_token = token))
        }

        // Nunca conceder acceso DEMO si el servidor respondió con rechazo HTTP (4xx/5xx)
        val err = remoteResult.exceptionOrNull()
        if (err is HttpException) {
            return Result.failure(mapHttpException(err, isRegister = false))
        }
        // Solo permitir respaldo offline ante errores reales de conectividad/red (IOException)
        if (err !is IOException) {
            return Result.failure(
                AuthOfflineException("Error al procesar la respuesta del servidor: ${err?.message ?: "desconocido"}", err)
            )
        }

        // Respaldo offline solo cuando no hay conectividad real con el backend
        val lower = cleanUser.lowercase()
        val roleSlug = when {
            lower.contains("admin") -> "admin"
            lower.contains("voluntario") || lower.contains("alvaro") || lower.contains("estudiante") -> "volunteer"
            lower.contains("beneficiario") || lower.contains("maria") || lower.contains("vecin") -> "attendee"
            else -> "coordinator"
        }

        return Result.success(
            LoginResponse(
                success = true,
                access_token = JwtDecoder.createDemoToken(roleSlug),
                user = UserDto(id = 1, username = cleanUser, email = cleanUser)
            )
        )
    }

    suspend fun register(
        nombre: String,
        email: String,
        password: String,
        requestedRole: String = "attendee"
    ): Result<RegisterOutcome> {
        val cleanName = nombre.trim()
        val cleanEmail = email.trim().lowercase()
        val remoteResult = runCatching {
            api.register(
                RegisterRequest(
                    nombre = cleanName,
                    email = cleanEmail,
                    password = password,
                    roles = listOf(requestedRole),
                    action = "register"
                )
            )
        }
        if (remoteResult.isSuccess) {
            val body = remoteResult.getOrThrow()
            if (body.success == false) {
                return Result.failure(
                    AuthClientException(
                        400,
                        body.resolvedMessage() ?: "No se pudo completar el registro de la cuenta."
                    )
                )
            }
            val token = body.resolvedAccessToken()
            val msg = body.resolvedMessage()
                ?: if (token.isBlank()) {
                    "Cuenta creada. Revisa tu correo electrónico para confirmarla antes de iniciar sesión."
                } else {
                    "Cuenta registrada y autenticada exitosamente."
                }
            return Result.success(
                RegisterOutcome(
                    accessToken = token,
                    message = msg,
                    requiresEmailConfirmation = token.isBlank()
                )
            )
        }

        val err = remoteResult.exceptionOrNull()
        if (err is HttpException) {
            return Result.failure(mapHttpException(err, isRegister = true))
        }
        if (err is IOException) {
            return Result.failure(
                AuthOfflineException(
                    "Sin conexión a internet para crear tu cuenta en la nube. Revisa tu red o inicia sesión en modo offline.",
                    err
                )
            )
        }
        return Result.failure(
            AuthOfflineException(
                "No se pudo completar el registro (${err?.message ?: "error de comunicación"}).",
                err
            )
        )
    }

    private fun mapHttpException(err: HttpException, isRegister: Boolean): IllegalStateException {
        val code = err.code()
        val serverMsg = extractServerMessage(err)
        if (code >= 500) {
            val detalle = serverMsg?.let { " Detalle: $it" } ?: ""
            val contexto = if (isRegister) "servicio de registro o base de datos" else "servidor o base de datos"
            return AuthServerUnavailableException(
                code,
                "El $contexto no está disponible temporalmente (HTTP $code).$detalle"
            )
        }
        val defaultClientMsg = when (code) {
            400 -> "Datos inválidos o incompletos (HTTP 400)."
            401 -> "Correo o contraseña incorrectos (HTTP 401)."
            403 -> "Cuenta desactivada o sin permisos (HTTP 403)."
            409 -> "Ya existe una cuenta registrada con ese correo electrónico (HTTP 409)."
            422 -> "Los datos no cumplen las validaciones requeridas (HTTP 422)."
            else -> if (isRegister) "No se pudo crear la cuenta (HTTP $code)." else "Acceso rechazado (HTTP $code)."
        }
        return AuthClientException(code, serverMsg ?: defaultClientMsg)
    }

    private fun extractServerMessage(err: HttpException): String? = runCatching {
        val raw = err.response()?.errorBody()?.string()?.trim().orEmpty()
        if (raw.isBlank()) return@runCatching null
        if (!raw.startsWith("{")) return@runCatching raw.take(180)
        val obj = JsonParser.parseString(raw).asJsonObject
        val keys = listOf("mensaje", "message", "error_description", "msg", "error")
        for (key in keys) {
            val el = obj.get(key)
            if (el != null && el.isJsonPrimitive && el.asString.isNotBlank()) {
                return@runCatching el.asString.trim()
            }
        }
        null
    }.getOrNull()
}
