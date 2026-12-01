package com.example.kotlin_login.feature.notificaciones

import com.example.kotlin_login.BuildConfig
import com.example.kotlin_login.core.jwt.SessionTokenHolder
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Utilidad para publicar notificaciones push directamente en ntfy.sh
 * o a traves del endpoint BFF (/api/notificar).
 */
object NtfySender {

    @Volatile
    internal var ntfyBaseUrl: String = BuildConfig.NTFY_BASE_URL

    @Volatile
    internal var apiBaseUrl: String = BuildConfig.API_BASE_URL

    @Volatile
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    /**
     * Envia la notificacion directamente a ntfy.sh usando el topico derivado.
     */
    suspend fun sendPushNotification(
        email: String,
        title: String,
        message: String,
        priority: String = "high"
    ): Result<Boolean> = withContext(ioDispatcher) {
        runCatching {
            val topic = NtfyTopics.generate(email)
            val url = "${ntfyBaseUrl.trimEnd('/')}/$topic"

            val body = message.toRequestBody("text/plain; charset=utf-8".toMediaTypeOrNull())
            val request = Request.Builder()
                .url(url)
                .header("Title", title)
                .header("Priority", priority)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Error ntfy HTTP ${response.code}: ${response.message}")
                }
                true
            }
        }
    }

    /**
     * Envia la notificacion a traves del backend autenticado (/api/notificar).
     */
    suspend fun sendPushNotificationViaBff(
        email: String,
        title: String,
        message: String,
        priority: String = "high"
    ): Result<Boolean> = withContext(ioDispatcher) {
        runCatching {
            val bearer = SessionTokenHolder.bearerOrNull()
                ?: throw IllegalStateException("Se requiere sesión autenticada JWT para usar /api/notificar")
            val url = "${apiBaseUrl.trimEnd('/')}/api/notificar"
            val json = JsonObject().apply {
                addProperty("email", email)
                addProperty("title", title)
                addProperty("message", message)
                addProperty("priority", priority)
            }.toString()

            val body = json.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
            val request = Request.Builder()
                .url(url)
                .header("Authorization", bearer)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty()
                    throw IllegalStateException("Error /api/notificar HTTP ${response.code}: $errBody")
                }
                true
            }
        }
    }
}
