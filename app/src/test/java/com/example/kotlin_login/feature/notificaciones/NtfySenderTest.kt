package com.example.kotlin_login.feature.notificaciones

import com.example.kotlin_login.core.jwt.SessionTokenHolder
import com.google.gson.JsonParser
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.OutputStream
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Pruebas unitarias de NtfySender sobre servidor HTTP local en JVM.
 */
class NtfySenderTest {

    private lateinit var server: HttpServer
    private var prevNtfyUrl: String = ""
    private var prevApiUrl: String = ""
    private var prevToken: String? = null
    private val statusToReturn = AtomicInteger(200)
    private val responseBody = AtomicReference("ok")
    private val lastPath = AtomicReference("")
    private val lastAuth = AtomicReference<String?>()
    private val lastTitle = AtomicReference<String?>()
    private val lastPriority = AtomicReference<String?>()
    private val lastBody = AtomicReference("")

    @Before
    fun setup() {
        prevNtfyUrl = NtfySender.ntfyBaseUrl
        prevApiUrl = NtfySender.apiBaseUrl
        prevToken = SessionTokenHolder.accessToken
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            lastPath.set(ex.requestURI.path)
            lastAuth.set(ex.requestHeaders.getFirst("Authorization"))
            lastTitle.set(ex.requestHeaders.getFirst("Title"))
            lastPriority.set(ex.requestHeaders.getFirst("Priority"))
            lastBody.set(String(ex.requestBody.readAllBytes(), StandardCharsets.UTF_8))
            val code = statusToReturn.get()
            val bytes = responseBody.get().toByteArray(StandardCharsets.UTF_8)
            ex.sendResponseHeaders(code, bytes.size.toLong())
            ex.responseBody.use { os: OutputStream -> os.write(bytes) }
            ex.close()
        }
        server.start()
        val url = "http://127.0.0.1:${server.address.port}"
        NtfySender.ntfyBaseUrl = url
        NtfySender.apiBaseUrl = url
        SessionTokenHolder.accessToken = null
    }

    @After
    fun teardown() {
        NtfySender.ntfyBaseUrl = prevNtfyUrl
        NtfySender.apiBaseUrl = prevApiUrl
        SessionTokenHolder.accessToken = prevToken
        server.stop(0)
    }

    @Test
    fun `sendPushNotification directo envía tópico SHA256 exacto, headers Title y Priority y reporta error HTTP`() = runTest {
        val okRes = NtfySender.sendPushNotification("docente.dev@gmail.com", "Alerta Sede", "Inicio de taller", "urgent")
        assertTrue(okRes.isSuccess)
        assertEquals("/app_vibe_8e63635b0c5401804b4b", lastPath.get())
        assertEquals("Alerta Sede", lastTitle.get())
        assertEquals("urgent", lastPriority.get())
        assertEquals("Inicio de taller", lastBody.get())

        statusToReturn.set(500)
        responseBody.set("ntfy error")
        val failRes = NtfySender.sendPushNotification("docente.dev@gmail.com", "Alerta", "Fallo", "low")
        assertTrue(failRes.isFailure)
        assertEquals("low", lastPriority.get())
        assertTrue(failRes.exceptionOrNull()?.message?.contains("HTTP 500") == true)
    }

    @Test
    fun `sendPushNotificationViaBff exige JWT válido, serializa payload completo y propaga 403 sin bypass`() = runTest {
        // Sin token o token DEMO_/malformado -> falla antes de hacer HTTP
        SessionTokenHolder.accessToken = "DEMO_admin"
        val noTokenRes = NtfySender.sendPushNotificationViaBff("admin@duocuc.cl", "Tit", "Msg")
        assertTrue(noTokenRes.isFailure)
        assertTrue(noTokenRes.exceptionOrNull()?.message?.contains("sesión autenticada JWT") == true)

        SessionTokenHolder.accessToken = "eyJ.coord.ok"
        statusToReturn.set(200)
        val okBff = NtfySender.sendPushNotificationViaBff("admin@duocuc.cl", "Tit BFF", "Cuerpo real", "high")
        assertTrue(okBff.isSuccess)
        assertEquals("/api/notificar", lastPath.get())
        assertEquals("Bearer eyJ.coord.ok", lastAuth.get())
        val parsed = JsonParser.parseString(lastBody.get()).asJsonObject
        assertEquals("admin@duocuc.cl", parsed.get("email").asString)
        assertEquals("Tit BFF", parsed.get("title").asString)
        assertEquals("Cuerpo real", parsed.get("message").asString)
        assertEquals("high", parsed.get("priority").asString)

        statusToReturn.set(403)
        responseBody.set("""{"mensaje":"Requiere rol coordinador o admin"}""")
        val forbiddenBff = NtfySender.sendPushNotificationViaBff("admin@duocuc.cl", "Tit", "Msg")
        assertTrue(forbiddenBff.isFailure)
        assertTrue(forbiddenBff.exceptionOrNull()?.message?.contains("HTTP 403") == true)
    }
}
