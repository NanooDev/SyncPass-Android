package com.example.kotlin_login.data.repository

import com.example.kotlin_login.core.jwt.SessionTokenHolder
import com.example.kotlin_login.domain.model.TallerEvento
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class RemoteUserItem(
    val id: String,
    val nombre: String,
    val email: String,
    val role: String,
    val activo: Boolean
)

/**
 * Repositorio remoto compartido entre SyncPass-Web y SyncPass-Android.
 * Consume la API REST (/api/talleres y /api/usuarios) conectada directamente a PostgreSQL (Supabase).
 */
object TallerRemoteRepository {

    private const val WEB_API_BASE = "https://sync-pass-web-rho.vercel.app"

    @Volatile
    internal var apiBaseUrl: String = WEB_API_BASE

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val builder = chain.request().newBuilder()
            SessionTokenHolder.bearerOrNull()?.let { bearer ->
                builder.header("Authorization", bearer)
            }
            chain.proceed(builder.build())
        }
        .build()

    val initialTalleres = listOf(
        TallerEvento(
            id = "00000000-0000-0000-0002-000000000001",
            proyectoId = "00000000-0000-0000-0001-000000000001",
            nombre = "Taller: Uso de WhatsApp y videollamadas",
            fechaHora = "15 oct, 09:00 hrs",
            lugar = "Sede Social Villa El Roble",
            cuposMaximos = 40,
            cuposOcupados = 0,
            codigoQr = "EVT-2026-001",
            estado = "En curso"
        )
    )

    suspend fun fetchTalleres(): List<TallerEvento> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${apiBaseUrl.trimEnd('/')}/api/talleres")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val bodyStr = res.body?.string().orEmpty()
                    val json = JsonParser.parseString(bodyStr).asJsonObject
                    val arr = json.getAsJsonArray("datos")
                    if (arr != null && arr.size() > 0) {
                        return@withContext parseTalleresArray(arr)
                    }
                }
            }
        }
        initialTalleres
    }

    suspend fun createTaller(
        nombre: String,
        lugar: String,
        fechaHora: String,
        cuposMaximos: Int,
        currentList: List<TallerEvento>
    ): List<TallerEvento> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JsonObject().apply {
                addProperty("name", nombre.trim())
                addProperty("location", lugar.trim())
                addProperty("date", fechaHora.trim())
                addProperty("capacity", cuposMaximos)
                addProperty("status", "Activo")
            }
            val req = Request.Builder()
                .url("${apiBaseUrl.trimEnd('/')}/api/talleres")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val json = JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject
                    val arr = json.getAsJsonArray("talleres")
                    if (arr != null && arr.size() > 0) {
                        return@withContext parseTalleresArray(arr)
                    }
                }
            }
        }
        currentList
    }

    suspend fun deleteTaller(
        tallerId: String,
        currentList: List<TallerEvento>
    ): List<TallerEvento> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${apiBaseUrl.trimEnd('/')}/api/talleres?id=$tallerId")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val json = JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject
                    val arr = json.getAsJsonArray("talleres")
                    if (arr != null) {
                        return@withContext parseTalleresArray(arr)
                    }
                }
            }
        }
        currentList.filter { it.id != tallerId }
    }

    suspend fun fetchUsuarios(): List<RemoteUserItem> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${apiBaseUrl.trimEnd('/')}/api/usuarios")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val json = JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject
                    val arr = json.getAsJsonArray("datos")
                    if (arr != null && arr.size() > 0) {
                        return@withContext parseUsuariosArray(arr)
                    }
                }
            }
        }

        listOf(
            RemoteUserItem("00000000-0000-0000-0000-000000000001", "Nelson Melo (Ficticio)", "nmelo.ficticio@duocuc.cl", "Docente / Coordinador", true),
            RemoteUserItem("00000000-0000-0000-0000-000000000002", "Mariano R. (Ficticio)", "mrodzf.ficticio@duocuc.cl", "Estudiante Voluntario", true)
        )
    }

    private fun JsonObject.str(key: String, default: String = ""): String {
        val el = get(key) ?: return default
        return if (el.isJsonPrimitive && el.asString.isNotBlank()) el.asString else default
    }

    private fun JsonObject.intVal(key: String, default: Int): Int {
        val el = get(key) ?: return default
        return if (el.isJsonPrimitive) runCatching { el.asInt }.getOrDefault(default) else default
    }

    private fun JsonObject.boolVal(key: String, default: Boolean): Boolean {
        val el = get(key) ?: return default
        return if (el.isJsonPrimitive) runCatching { el.asBoolean }.getOrDefault(default) else default
    }

    private fun parseTalleresArray(arr: JsonArray): List<TallerEvento> {
        val result = mutableListOf<TallerEvento>()
        for (i in 0 until arr.size()) {
            val elem = arr.get(i)
            if (!elem.isJsonObject) continue
            val obj = elem.asJsonObject
            val id = obj.str("id", "T-${100 + i}")
            val nombre = obj.str("name").ifBlank { obj.str("nombre", "Taller Comunitario") }
            val lugar = obj.str("location").ifBlank { obj.str("lugar", "Sede Vecinal") }
            val fechaHora = obj.str("date").ifBlank { obj.str("fechaHora", "Hoy, 15:00 hrs") }
            val cuposMax = obj.intVal("capacity", obj.intVal("cuposMaximos", 30))
            val cuposOcup = obj.intVal("attendeesCount", obj.intVal("cuposOcupados", 0))
            val estado = obj.str("status").ifBlank { obj.str("estado", "Activo") }
            val qr = obj.str("qrCode").ifBlank { "SYNCPASS-EVENT-$id" }
            result.add(
                TallerEvento(
                    id = id,
                    proyectoId = "P-1",
                    nombre = nombre,
                    fechaHora = fechaHora,
                    lugar = lugar,
                    cuposMaximos = cuposMax,
                    cuposOcupados = cuposOcup,
                    codigoQr = qr,
                    estado = estado
                )
            )
        }
        return result
    }

    private fun parseUsuariosArray(arr: JsonArray): List<RemoteUserItem> {
        val result = mutableListOf<RemoteUserItem>()
        for (i in 0 until arr.size()) {
            val elem = arr.get(i)
            if (!elem.isJsonObject) continue
            val obj = elem.asJsonObject
            val roleRaw = obj.str("role", "volunteer")
            val roleLabel = when (roleRaw.lowercase()) {
                "admin", "administrador" -> "Administrador General"
                "coordinator", "docente" -> "Docente / Coordinador"
                "volunteer", "voluntario" -> "Estudiante Voluntario"
                else -> "Beneficiario Comunitario"
            }
            result.add(
                RemoteUserItem(
                    id = obj.str("id", "usr-$i"),
                    nombre = obj.str("nombre", obj.str("email", "Usuario")),
                    email = obj.str("email", "usuario@duocuc.cl"),
                    role = roleLabel,
                    activo = obj.boolVal("activo", true)
                )
            )
        }
        return result
    }
}
