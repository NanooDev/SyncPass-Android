package com.example.kotlin_login.ui.admin

import com.example.kotlin_login.core.jwt.SessionTokenHolder
import com.example.kotlin_login.fakes.FakeSyncPassRepository
import com.example.kotlin_login.feature.notificaciones.NtfySender
import com.example.kotlin_login.rules.MainDispatcherRule
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.OutputStream
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var server: HttpServer
    private var prevNtfy: String = ""
    private var prevApi: String = ""
    private var prevIoDispatcher: CoroutineDispatcher = Dispatchers.IO
    private var prevToken: String? = null
    private val httpStatus = AtomicInteger(200)
    private val requestCount = AtomicInteger(0)

    @Before
    fun setup() {
        prevNtfy = NtfySender.ntfyBaseUrl
        prevApi = NtfySender.apiBaseUrl
        prevIoDispatcher = NtfySender.ioDispatcher
        prevToken = SessionTokenHolder.accessToken

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            requestCount.incrementAndGet()
            ex.requestBody.readAllBytes()
            val code = httpStatus.get()
            val bytes = if (code == 200) "ok".toByteArray(StandardCharsets.UTF_8) else "err".toByteArray(StandardCharsets.UTF_8)
            ex.sendResponseHeaders(code, bytes.size.toLong())
            ex.responseBody.use { os: OutputStream -> os.write(bytes) }
            ex.close()
        }
        server.start()
        val url = "http://127.0.0.1:${server.address.port}"
        NtfySender.ntfyBaseUrl = url
        NtfySender.apiBaseUrl = url
        NtfySender.ioDispatcher = mainDispatcherRule.testDispatcher
        SessionTokenHolder.accessToken = null
    }

    @After
    fun teardown() {
        NtfySender.ntfyBaseUrl = prevNtfy
        NtfySender.apiBaseUrl = prevApi
        NtfySender.ioDispatcher = prevIoDispatcher
        SessionTokenHolder.accessToken = prevToken
        server.stop(0)
    }

    @Test
    fun `syncAdminData carga métricas y usuarios, y maneja errores del repositorio sin crashear`() = runTest {
        val repo = FakeSyncPassRepository()
        val vm = AdminViewModel(repo)

        assertFalse(vm.uiState.value.isSyncing)
        assertEquals(repo.talleresFake.size, vm.uiState.value.talleresActivosCount)
        assertEquals(125 + repo.asistenciasFake.size, vm.uiState.value.asistenciasRegistradasCount)

        repo.shouldThrowError = true
        repo.errorMessage = "Base de datos pausada"
        vm.syncAdminData()
        assertFalse(vm.uiState.value.isSyncing)
        assertTrue(vm.uiState.value.notificationFeedback?.contains("Base de datos pausada") == true)
    }

    @Test
    fun `onSendPushNotification usa BFF con JWT, usa ntfy directo sin JWT y reporta fallo HTTP sin bypass`() = runTest {
        val repo = FakeSyncPassRepository()
        val vm = AdminViewModel(repo)

        // Con sesión JWT -> ruta BFF /api/notificar
        SessionTokenHolder.accessToken = "eyJ.admin.token"
        vm.onSendPushNotification()
        advanceUntilIdle()
        assertEquals(1, requestCount.get())
        assertTrue(vm.uiState.value.notificationFeedback?.contains("exitosamente") == true)

        // Con error 403 en BFF -> NO hace bypass a ntfy directo y muestra error
        httpStatus.set(403)
        vm.onSendPushNotification()
        advanceUntilIdle()
        assertEquals(2, requestCount.get())
        assertNotNull(vm.uiState.value.notificationFeedback)
        assertTrue(vm.uiState.value.notificationFeedback?.contains("Error al enviar") == true)

        // Sin JWT -> ruta ntfy directo exitosa cuando vuelve a 200
        SessionTokenHolder.accessToken = null
        httpStatus.set(200)
        vm.onSendPushNotification()
        advanceUntilIdle()
        assertEquals(3, requestCount.get())
        assertTrue(vm.uiState.value.notificationFeedback?.contains("exitosamente") == true)
    }
}
