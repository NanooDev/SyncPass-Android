package com.example.kotlin_login.data.repository

import com.example.kotlin_login.core.jwt.SessionTokenHolder
import com.example.kotlin_login.domain.model.TallerEvento
import com.google.gson.JsonParser
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.OutputStream
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Pruebas HTTP reales sobre TallerRemoteRepository usando com.sun.net.httpserver.HttpServer en loopback.
 * Verifica serialización JSON con Gson, encabezado Authorization Bearer y fallbacks ante HTTP 503 o JSON corrupto.
 */
class TallerRemoteRepositoryTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private var defaultBaseUrl: String = ""
    private var prevToken: String? = null
    private val lastAuthHeader = AtomicReference<String?>()
    private val lastMethod = AtomicReference<String>()
    private val lastRequestBody = AtomicReference<String>()
    private val statusCode = AtomicInteger(200)
    private val responseJson = AtomicReference("{}")

    @Before
    fun startServer() {
        defaultBaseUrl = TallerRemoteRepository.apiBaseUrl
        prevToken = SessionTokenHolder.accessToken
        SessionTokenHolder.accessToken = "eyJ.remote.repo"
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/") { exchange ->
            lastAuthHeader.set(exchange.requestHeaders.getFirst("Authorization"))
            lastMethod.set(exchange.requestMethod)
            lastRequestBody.set(String(exchange.requestBody.readAllBytes(), StandardCharsets.UTF_8))
            val code = statusCode.get()
            val bytes = responseJson.get().toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { os: OutputStream ->
                os.write(bytes)
            }
            exchange.close()
        }
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
        TallerRemoteRepository.apiBaseUrl = baseUrl
    }

    @After
    fun stopServer() {
        TallerRemoteRepository.apiBaseUrl = defaultBaseUrl
        SessionTokenHolder.accessToken = prevToken
        server.stop(0)
    }

    @Test
    fun `fetchTalleres, createTaller y deleteTaller consumen JSON real y solo envían Authorization con JWT válido`() = runTest {
        // Token malformado NO adjunta cabecera Authorization
        SessionTokenHolder.accessToken = "token-invalido-sin-puntos"
        responseJson.set("""{"exito":true,"datos":[]}""")
        val emptyResp = TallerRemoteRepository.fetchTalleres()
        assertNull(lastAuthHeader.get())
        assertEquals(TallerRemoteRepository.initialTalleres, emptyResp)

        // JWT de 3 segmentos sí adjunta Bearer
        SessionTokenHolder.accessToken = "eyJ.remote.repo"
        lastAuthHeader.set(null)
        responseJson.set(
            """
            {
              "exito": true,
              "datos": [
                {
                  "id": "T-REM-1",
                  "name": "Taller Conectado",
                  "location": "Sede Maipú",
                  "date": "Hoy 18:00",
                  "capacity": 45,
                  "attendeesCount": 12,
                  "status": "En curso",
                  "qrCode": "QR-REM-1"
                }
              ]
            }
            """.trimIndent()
        )
        val fetched = TallerRemoteRepository.fetchTalleres()
        assertEquals("GET", lastMethod.get())
        assertEquals("Bearer eyJ.remote.repo", lastAuthHeader.get())
        assertEquals(1, fetched.size)
        assertEquals("T-REM-1", fetched.first().id)
        assertEquals(45, fetched.first().cuposMaximos)
        assertEquals("QR-REM-1", fetched.first().codigoQr)

        // Create Taller: valida JSON completo enviado al backend
        statusCode.set(201)
        responseJson.set(
            """
            {
              "exito": true,
              "talleres": [
                {"id":"T-NEW","nombre":"Taller Robótica","lugar":"Sede Norte","fechaHora":"Sábado 10:00","cuposMaximos":25,"cuposOcupados":0,"estado":"Activo"}
              ]
            }
            """.trimIndent()
        )
        val afterCreate = TallerRemoteRepository.createTaller("Taller Robótica", "Sede Norte", "Sábado 10:00", 25, fetched)
        assertEquals("POST", lastMethod.get())
        val sentPayload = JsonParser.parseString(lastRequestBody.get()).asJsonObject
        assertEquals("Taller Robótica", sentPayload.get("name").asString)
        assertEquals("Sede Norte", sentPayload.get("location").asString)
        assertEquals("Sábado 10:00", sentPayload.get("date").asString)
        assertEquals(25, sentPayload.get("capacity").asInt)
        assertEquals("Activo", sentPayload.get("status").asString)
        assertEquals("T-NEW", afterCreate.first().id)
        assertEquals("SYNCPASS-EVENT-T-NEW", afterCreate.first().codigoQr)

        // Delete Taller
        statusCode.set(200)
        responseJson.set("""{"exito":true,"talleres":[]}""")
        val afterDelete = TallerRemoteRepository.deleteTaller("T-NEW", afterCreate)
        assertEquals("DELETE", lastMethod.get())
        assertTrue(afterDelete.isEmpty())
    }

    @Test
    fun `fetchUsuarios mapea roles y maneja HTTP 503 y JSON corrupto con fallbacks seguros`() = runTest {
        responseJson.set(
            """
            {
              "exito": true,
              "datos": [
                {"id":"u1","nombre":"Admin Real","email":"a@duoc.cl","role":"admin","activo":true},
                {"id":"u2","nombre":"Docente Real","email":"d@duoc.cl","role":"coordinator","activo":true},
                {"id":"u3","nombre":"Vol Real","email":"v@duoc.cl","role":"volunteer","activo":false},
                {"id":"u4","nombre":"Vecino Real","email":"b@duoc.cl","role":"attendee","activo":true}
              ]
            }
            """.trimIndent()
        )
        val users = TallerRemoteRepository.fetchUsuarios()
        assertEquals(4, users.size)
        assertEquals("Administrador General", users[0].role)
        assertEquals("Docente / Coordinador", users[1].role)
        assertEquals("Estudiante Voluntario", users[2].role)
        assertFalse(users[2].activo)
        assertEquals("Beneficiario Comunitario", users[3].role)

        // HTTP 503 y JSON corrupto retornan fallbacks controlados sin excepciones no manejadas
        statusCode.set(503)
        responseJson.set("""{corrupto""")
        assertEquals(TallerRemoteRepository.initialTalleres, TallerRemoteRepository.fetchTalleres())
        assertEquals(2, TallerRemoteRepository.fetchUsuarios().size)

        val kept = listOf(TallerEvento("L1", "P1", "Local", "Hoy", "Sede", 10, 0, "QR1", "Activo"))
        assertEquals(kept, TallerRemoteRepository.createTaller("X", "Y", "Z", 10, kept))
        assertTrue(TallerRemoteRepository.deleteTaller("L1", kept).isEmpty())
    }
}
