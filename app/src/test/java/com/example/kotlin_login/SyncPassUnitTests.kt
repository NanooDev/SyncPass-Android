package com.example.kotlin_login

import com.example.kotlin_login.core.config.AppConfig
import com.example.kotlin_login.core.config.CognitoAppConfig
import com.example.kotlin_login.core.hardware.ActaStorageHelper
import com.example.kotlin_login.core.hardware.LocationHardwareHelper
import com.example.kotlin_login.core.hardware.QrCameraHardwareHelper
import com.example.kotlin_login.core.jwt.JwtDecoder
import com.example.kotlin_login.data.datasource.SyncPassLocalDataSourceImpl
import com.example.kotlin_login.data.datasource.SyncPassRemoteDataSource
import com.example.kotlin_login.data.datasource.SyncPassRemoteDataSourceImpl
import com.example.kotlin_login.data.local.AppDatabase
import com.example.kotlin_login.data.local.toEntity
import com.example.kotlin_login.data.remote.AsistenciaRemoteDto
import com.example.kotlin_login.data.remote.AsistenciasResponseDto
import com.example.kotlin_login.data.remote.AuthApiService
import com.example.kotlin_login.data.remote.CreateTallerRequestDto
import com.example.kotlin_login.data.remote.EncuestaRequestDto
import com.example.kotlin_login.data.remote.EncuestaResponseDto
import com.example.kotlin_login.data.remote.LoginRequest
import com.example.kotlin_login.data.remote.LoginResponse
import com.example.kotlin_login.data.remote.RegisterRequest
import com.example.kotlin_login.data.remote.SyncAsistenciasRequestDto
import com.example.kotlin_login.data.remote.SyncPassApiService
import com.example.kotlin_login.data.remote.TallerRemoteDto
import com.example.kotlin_login.data.remote.TalleresResponseDto
import com.example.kotlin_login.data.remote.UserDto
import com.example.kotlin_login.data.remote.UsuarioRemoteDto
import com.example.kotlin_login.data.remote.UsuariosResponseDto
import com.example.kotlin_login.data.repository.AuthRepository
import com.example.kotlin_login.data.repository.SyncPassRepositoryImpl
import com.example.kotlin_login.di.DatabaseModule
import com.example.kotlin_login.di.NetworkModule
import com.example.kotlin_login.di.RepositoryModule
import com.example.kotlin_login.domain.model.AsistenciaRegistro
import com.example.kotlin_login.domain.model.EncuestaSatisfaccion
import com.example.kotlin_login.domain.model.ProyectoComunitario
import com.example.kotlin_login.domain.model.RemoteUserItem
import com.example.kotlin_login.domain.model.TallerEvento
import com.example.kotlin_login.domain.model.UserRole
import com.example.kotlin_login.feature.notificaciones.NtfyTopics
import com.example.kotlin_login.ui.admin.AdminViewModel
import com.example.kotlin_login.ui.beneficiario.BeneficiarioViewModel
import com.example.kotlin_login.ui.docente.DocenteViewModel
import com.example.kotlin_login.ui.home.HomeViewModel
import com.example.kotlin_login.ui.home.HomeViewModelFactory
import com.example.kotlin_login.ui.login.LoginViewModel
import com.example.kotlin_login.ui.voluntario.VoluntarioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Base64

@OptIn(ExperimentalCoroutinesApi::class)
class SyncPassUnitTests {

    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeSyncPassApiService : SyncPassApiService {
        var talleres = mutableListOf(
            TallerRemoteDto(
                id = "00000000-0000-0000-0002-000000000001",
                nombre = "Taller: Uso de WhatsApp y videollamadas",
                lugar = "Sede Social Villa El Roble",
                fechaHora = "15 oct, 09:00 hrs",
                cuposOcupados = 5,
                cuposMaximos = 40,
                estado = "En curso",
                codigoQr = "EVT-2026-001"
            )
        )
        var asistencias = mutableListOf<AsistenciaRemoteDto>()

        override suspend fun getTalleres(): TalleresResponseDto =
            TalleresResponseDto(exito = true, datos = talleres, talleres = talleres)

        override suspend fun createTaller(request: CreateTallerRequestDto): TalleresResponseDto {
            val nuevo = TallerRemoteDto(
                id = "00000000-0000-0000-0002-000000000099",
                nombre = request.nombre,
                lugar = request.lugar,
                fechaHora = request.fechaHora,
                cuposOcupados = 0,
                cuposMaximos = request.cuposMaximos,
                estado = request.estado,
                codigoQr = "EVT-NEW-99"
            )
            talleres.add(0, nuevo)
            return TalleresResponseDto(exito = true, datos = talleres, talleres = talleres)
        }

        override suspend fun deleteTaller(id: String): TalleresResponseDto {
            talleres.removeIf { it.id == id }
            return TalleresResponseDto(exito = true, datos = talleres, talleres = talleres)
        }

        override suspend fun getAsistencias(): AsistenciasResponseDto =
            AsistenciasResponseDto(exito = true, sincronizados = asistencias.size, datos = asistencias)

        override suspend fun syncAsistencias(request: SyncAsistenciasRequestDto): AsistenciasResponseDto {
            asistencias.addAll(0, request.registros)
            return AsistenciasResponseDto(
                exito = true,
                mensaje = "Sincronizado",
                sincronizados = request.registros.size,
                datos = asistencias
            )
        }

        override suspend fun submitEncuesta(request: EncuestaRequestDto): EncuestaResponseDto =
            EncuestaResponseDto(exito = true, mensaje = "Encuesta guardada")

        override suspend fun getUsuarios(): UsuariosResponseDto =
            UsuariosResponseDto(
                exito = true,
                datos = listOf(
                    UsuarioRemoteDto("u1", "Admin", "admin@duocuc.cl", "admin", true),
                    UsuarioRemoteDto("u2", "Docente", "docente@duocuc.cl", "docente", true),
                    UsuarioRemoteDto("u3", "Voluntario", "voluntario@duocuc.cl", "estudiante_voluntario", true),
                    UsuarioRemoteDto("u4", "Vecino", "vecino@comunidad.cl", "attendee", false)
                )
            )
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `LocationHardwareHelper calcula distancia Haversine y geocerca correctamente`() {
        val cerca = LocationHardwareHelper.evaluarGeocerca(
            latitud = -33.5015,
            longitud = -70.6887
        )
        assertTrue(cerca.dentroDeGeocerca)
        assertEquals("valido", cerca.estadoValidacion)
        assertTrue(cerca.distanciaMetros in 1..150)

        val lejos = LocationHardwareHelper.evaluarGeocerca(
            latitud = -33.4400,
            longitud = -70.6500
        )
        assertFalse(lejos.dentroDeGeocerca)
        assertEquals("fuera_de_rango", lejos.estadoValidacion)
        assertTrue(lejos.distanciaMetros > 150)

        val fallback = LocationHardwareHelper.obtenerUbicacionDispositivo(null)
        assertTrue(fallback.dentroDeGeocerca)
    }

    @Test
    fun `QrCameraHardwareHelper procesa pases QR y RUT manuales`() {
        val qrBeneficiario = QrCameraHardwareHelper.procesarCodigoEscaneado("SYNCPASS-BENEFICIARIO-12345678-9")
        assertEquals("QR", qrBeneficiario.metodo)
        assertTrue(qrBeneficiario.esQrInstitucional)
        assertEquals("María González (QR)", qrBeneficiario.nombreSugerido)

        val qrBen2 = QrCameraHardwareHelper.procesarCodigoEscaneado("QR-BEN-00102")
        assertEquals("Carlos Soto (QR)", qrBen2.nombreSugerido)

        val qrBen3 = QrCameraHardwareHelper.procesarCodigoEscaneado("QR-BEN-00103")
        assertEquals("Rosa Díaz (QR)", qrBen3.nombreSugerido)

        val manual = QrCameraHardwareHelper.procesarCodigoEscaneado("18.765.432-1")
        assertEquals("MANUAL", manual.metodo)
        assertFalse(manual.esQrInstitucional)
        assertTrue(QrCameraHardwareHelper.detectarCamaraTraseraDisponible(null))
    }

    @Test
    fun `ActaStorageHelper exporta archivo CSV en almacenamiento local`() {
        val taller = TallerEvento(
            id = "EVT-TEST-01",
            proyectoId = "P-1",
            nombre = "Taller Alfabetización",
            fechaHora = "Hoy 15:00",
            lugar = "Sede Vecinal",
            cuposMaximos = 30,
            cuposOcupados = 2,
            codigoQr = "QR-EVT-1",
            estado = "En curso"
        )
        val asistencias = listOf(
            AsistenciaRegistro("1", "EVT-TEST-01", "BEN-00101", "María González")
        )
        val tmpDir = File(System.getProperty("java.io.tmpdir"), "syncpass_test_actas")
        val file = ActaStorageHelper.guardarActaEnDispositivo(null, taller, asistencias, tmpDir)
        assertTrue(file.exists())
        val content = file.readText()
        assertTrue(content.contains("ID_REGISTRO"))
        assertTrue(content.contains("María González"))
        file.delete()
    }

    @Test
    fun `SyncPassRepositoryImpl gestiona persistencia Offline-First y sincronizacion con Supabase`() = runTest {
        val db = AppDatabase()
        val local = SyncPassLocalDataSourceImpl(db.syncPassDao())
        val fakeApi = FakeSyncPassApiService()
        val remote: SyncPassRemoteDataSource = SyncPassRemoteDataSourceImpl(fakeApi)
        val repo = SyncPassRepositoryImpl(local, remote)

        // 1. Listar talleres remotos y guardar en local
        val talleres = repo.getTalleres(forceRemote = true)
        assertTrue(talleres.isNotEmpty())
        val sampleEntity = talleres.first().copy(nombre = "Taller Editado").run {
            com.example.kotlin_login.data.local.TallerEntity(
                id = id,
                proyectoId = proyectoId,
                nombre = nombre,
                fechaHora = fechaHora,
                lugar = lugar,
                cuposMaximos = cuposMaximos,
                cuposOcupados = cuposOcupados,
                codigoQr = codigoQr,
                estado = estado
            )
        }
        db.updateTaller(sampleEntity)
        db.deleteTaller(sampleEntity.copy(id = "TEMP-DEL"))

        // 2. Crear taller online y eliminar taller
        val afterCreate = repo.createTaller("Taller Ciberseguridad", "Sede Norte", "Mañana 10:00", 25, isOffline = false)
        assertTrue(afterCreate.any { it.nombre == "Taller Ciberseguridad" })
        val afterDelete = repo.deleteTaller("00000000-0000-0000-0002-000000000099")
        assertNotNull(afterDelete)

        // 3. Registrar asistencia en modo Offline (queda pendiente en Room local)
        val regOffline = repo.registrarAsistencia(
            tallerId = "00000000-0000-0000-0002-000000000001",
            rutOrCode = "BEN-00999",
            nombreBeneficiario = "Vecino Offline",
            metodo = "QR",
            latitud = -33.5015,
            longitud = -70.6887,
            distanciaMetros = 30,
            estadoValidacion = "valido",
            isOffline = true
        )
        assertFalse(regOffline.sincronizado)
        assertTrue(repo.getPendingAsistenciasCount() >= 1)

        // 4. Sincronizar pendientes hacia el servicio remoto
        val synced = repo.syncPendingAsistencias()
        assertTrue(synced >= 1)
        assertEquals(0, repo.getPendingAsistenciasCount())

        // 5. Registrar encuesta offline y sincronizarla
        val encOffline = repo.registrarEncuesta(
            tallerId = "00000000-0000-0000-0002-000000000001",
            rutBeneficiario = "BEN-00101",
            estrellas = 5,
            utilidad = 4,
            comentarios = "Excelente taller",
            isOffline = true
        )
        assertFalse(encOffline.sincronizado)
        val syncedEnc = repo.syncPendingEncuestas()
        assertEquals(1, syncedEnc)

        // 6. Obtener usuarios RBAC
        val users = repo.getUsuarios()
        assertEquals(4, users.size)
    }

    @Test
    fun `VoluntarioViewModel maneja modo offline, escaneo QR, geocerca GPS y sincronizacion`() = runTest {
        val db = AppDatabase()
        val repo = SyncPassRepositoryImpl(
            SyncPassLocalDataSourceImpl(db.syncPassDao()),
            SyncPassRemoteDataSourceImpl(FakeSyncPassApiService())
        )
        val vm = VoluntarioViewModel(repo)

        vm.onToggleOfflineMode(true)
        assertTrue(vm.uiState.value.isOffline)

        vm.onSimulateCoordinateChange(-33.5015, -70.6887)
        assertTrue(vm.uiState.value.dentroDeGeocerca)

        vm.onRefreshHardwareSensors(null)
        vm.onCodeScanned("SYNCPASS-BENEFICIARIO-12345678-9")
        assertTrue(vm.uiState.value.pendingSyncCount >= 1)

        vm.onSyncPendingClick()
        assertEquals(0, vm.uiState.value.pendingSyncCount)
    }

    @Test
    fun `DocenteViewModel crea, selecciona, elimina talleres y exporta acta CSV`() = runTest {
        val db = AppDatabase()
        val repo = SyncPassRepositoryImpl(
            SyncPassLocalDataSourceImpl(db.syncPassDao()),
            SyncPassRemoteDataSourceImpl(FakeSyncPassApiService())
        )
        val vm = DocenteViewModel(repo)

        vm.onOpenCreateDialog()
        assertTrue(vm.uiState.value.showCreateDialog)

        vm.onNewNombreChange("Taller Adulto Mayor")
        vm.onNewLugarChange("Sede Sur")
        vm.onNewFechaChange("Viernes 11:00")
        vm.onNewCuposChange("35")
        vm.onCreateTaller()

        assertFalse(vm.uiState.value.showCreateDialog)
        assertTrue(vm.uiState.value.talleres.isNotEmpty())

        val first = vm.uiState.value.talleres.first()
        vm.onSelectTaller(first)
        vm.onExportActa(null)
        assertNotNull(vm.uiState.value.statusMessage)

        vm.onDeleteTaller(first.id)
        vm.onDismissCreateDialog()
    }

    @Test
    fun `BeneficiarioViewModel y AdminViewModel gestionan estados correctamente`() = runTest {
        val db = AppDatabase()
        val repo = SyncPassRepositoryImpl(
            SyncPassLocalDataSourceImpl(db.syncPassDao()),
            SyncPassRemoteDataSourceImpl(FakeSyncPassApiService())
        )
        val benVm = BeneficiarioViewModel(repo)
        benVm.onRatingChange(5)
        benVm.onUtilityChange(4)
        benVm.onCommentsChange("Muy claro el contenido")
        benVm.onToggleOffline(false)
        benVm.onSubmitSurvey()
        assertTrue(benVm.uiState.value.surveySent)
        benVm.onResetSurvey()
        assertFalse(benVm.uiState.value.surveySent)

        val adminVm = AdminViewModel(repo)
        adminVm.syncAdminData()
        assertTrue(adminVm.uiState.value.metrics.isNotEmpty())
        assertEquals(4, adminVm.uiState.value.usersList.size)
    }

    @Test
    fun `LoginViewModel, HomeViewModel, JwtDecoder, AuthRepository y Modulos DI funcionan correctamente`() = runTest {
        // JwtDecoder Demo & Real JWT
        val demoRes = JwtDecoder.decode(JwtDecoder.createDemoToken("coordinator"))
        assertTrue(demoRes.isSuccess)
        assertEquals("profesor.coordinador@duocuc.cl", demoRes.getOrNull()?.username)

        val payloadJson = """{"username":"test@duocuc.cl","roles":["admin"],"iss":"duoc","sub":"1","iat":100,"exp":200}"""
        val encodedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(payloadJson.toByteArray())
        val realJwtRes = JwtDecoder.decode("header.$encodedPayload.sig")
        assertTrue(realJwtRes.isSuccess)
        assertEquals("test@duocuc.cl", realJwtRes.getOrNull()?.username)

        com.example.kotlin_login.core.jwt.SessionTokenHolder.accessToken = "DEMO_volunteer"
        assertTrue(com.example.kotlin_login.core.jwt.SessionTokenHolder.bearerOrNull() == null)
        com.example.kotlin_login.core.jwt.SessionTokenHolder.accessToken = "header.$encodedPayload.sig"
        assertEquals("Bearer header.$encodedPayload.sig", com.example.kotlin_login.core.jwt.SessionTokenHolder.bearerOrNull())
        com.example.kotlin_login.core.jwt.SessionTokenHolder.accessToken = null

        // HomeViewModel & Factory
        val homeVm = HomeViewModelFactory("DEMO_volunteer").create(HomeViewModel::class.java)
        assertEquals("voluntario.estudiante@duocuc.cl", homeVm.uiState.value.user?.username)

        // AuthRepository & LoginViewModel
        val fakeAuthApi = object : AuthApiService {
            override suspend fun login(body: LoginRequest): LoginResponse =
                LoginResponse(access_token = "DEMO_coordinator", user = UserDto(1, body.username, body.username))

            override suspend fun register(body: RegisterRequest): LoginResponse =
                LoginResponse(success = true, message = "Cuenta creada")
        }
        val authRepo = AuthRepository(fakeAuthApi)
        val loginVm = LoginViewModel(authRepo)
        loginVm.onUsernameChange("")
        loginVm.onPasswordChange("123")
        loginVm.onLoginClick()
        assertNotNull(loginVm.uiState.value.usernameError)

        loginVm.onUsernameChange("profesor@duocuc.cl")
        loginVm.onPasswordChange("123456")
        loginVm.onTogglePasswordVisibility()
        loginVm.onLoginClick()
        assertTrue(loginVm.uiState.value.isSuccess)
        loginVm.onErrorShown()

        // Test Registro real (/api/auth/registro) y manejo de errores 409 / 503 / offline sin confundir con Credenciales rechazadas
        var registeredPayload: RegisterRequest? = null
        val realRegApi = object : AuthApiService {
            override suspend fun login(body: LoginRequest): LoginResponse =
                throw AssertionError("Crear cuenta no debe llamar a login")
            override suspend fun register(body: RegisterRequest): LoginResponse {
                registeredPayload = body
                return LoginResponse(
                    success = true,
                    message = "Cuenta creada. Verifica tu correo electrónico antes de iniciar sesión."
                )
            }
        }
        val regVm = LoginViewModel(AuthRepository(realRegApi))
        regVm.onSetRegisterMode(true)
        regVm.onFullNameChange("Mariano Acevedo")
        regVm.onUsernameChange("mariano@duocuc.cl")
        regVm.onPasswordChange("mariano1")
        regVm.onRoleSelectedChange("volunteer")
        regVm.onLoginClick()
        assertEquals("mariano@duocuc.cl", registeredPayload?.email)
        assertEquals("Mariano Acevedo", registeredPayload?.nombre)
        assertFalse(regVm.uiState.value.isSuccess)
        assertFalse(regVm.uiState.value.isRegisterMode)
        assertTrue(regVm.uiState.value.infoMessage?.contains("Verifica tu correo") == true)

        // Test Registro cuando Supabase/servidor responde HTTP 500 o 503 -> muestra causa real, NO 'Credenciales rechazadas'
        val err500Json = """{"success":false,"mensaje":"Base de datos Supabase inaccesible por DNS"}"""
        val unavailableAuthApi = object : AuthApiService {
            override suspend fun login(body: LoginRequest): LoginResponse =
                throw retrofit2.HttpException(
                    retrofit2.Response.error<LoginResponse>(
                        503,
                        okhttp3.ResponseBody.create(null, err500Json)
                    )
                )
            override suspend fun register(body: RegisterRequest): LoginResponse =
                throw retrofit2.HttpException(
                    retrofit2.Response.error<LoginResponse>(
                        500,
                        okhttp3.ResponseBody.create(null, err500Json)
                    )
                )
        }
        val reg500Vm = LoginViewModel(AuthRepository(unavailableAuthApi))
        reg500Vm.onSetRegisterMode(true)
        reg500Vm.onFullNameChange("Mariano Acevedo")
        reg500Vm.onUsernameChange("mariano@duocuc.cl")
        reg500Vm.onPasswordChange("mariano1")
        reg500Vm.onLoginClick()
        assertFalse(reg500Vm.uiState.value.isSuccess)
        assertTrue(reg500Vm.uiState.value.loginError?.contains("no está disponible temporalmente") == true)
        assertTrue(reg500Vm.uiState.value.loginError?.contains("Supabase inaccesible por DNS") == true)
        assertFalse(reg500Vm.uiState.value.loginError?.contains("Credenciales rechazadas") == true)

        // Registro sin internet -> error explicativo, sin crear sesión DEMO falsa
        val offlineApi = object : AuthApiService {
            override suspend fun login(body: LoginRequest): LoginResponse =
                throw java.io.IOException("Network unreachable")
            override suspend fun register(body: RegisterRequest): LoginResponse =
                throw java.io.IOException("Network unreachable")
        }
        val regOfflineVm = LoginViewModel(AuthRepository(offlineApi))
        regOfflineVm.onSetRegisterMode(true)
        regOfflineVm.onFullNameChange("Mariano Acevedo")
        regOfflineVm.onUsernameChange("mariano@duocuc.cl")
        regOfflineVm.onPasswordChange("mariano1")
        regOfflineVm.onLoginClick()
        assertFalse(regOfflineVm.uiState.value.isSuccess)
        assertNotNull(regOfflineVm.uiState.value.loginError)

        // Login sin internet -> fallback offline DEMO operativo para terreno
        val loginOfflineVm = LoginViewModel(AuthRepository(offlineApi))
        loginOfflineVm.onUsernameChange("voluntario.nuevo@duocuc.cl")
        loginOfflineVm.onPasswordChange("123456")
        loginOfflineVm.onLoginClick()
        assertTrue(loginOfflineVm.uiState.value.isSuccess)
        assertEquals("DEMO_volunteer", loginOfflineVm.uiState.value.authToken)

        // Test rechazo HTTP 401: NO concede sesion DEMO cuando el servidor rechaza credenciales
        val rejectedAuthApi = object : AuthApiService {
            override suspend fun login(body: LoginRequest): LoginResponse =
                throw retrofit2.HttpException(
                    retrofit2.Response.error<LoginResponse>(
                        401,
                        okhttp3.ResponseBody.create(null, """{"success":false,"mensaje":"Correo o contraseña incorrectos."}""")
                    )
                )

            override suspend fun register(body: RegisterRequest): LoginResponse =
                throw retrofit2.HttpException(
                    retrofit2.Response.error<LoginResponse>(
                        400,
                        okhttp3.ResponseBody.create(null, """{"success":false,"mensaje":"Correo inválido"}""")
                    )
                )
        }
        val rejectedVm = LoginViewModel(AuthRepository(rejectedAuthApi))
        rejectedVm.onUsernameChange("voluntario@duocuc.cl")
        rejectedVm.onPasswordChange("wrongpass")
        rejectedVm.onLoginClick()
        assertFalse(rejectedVm.uiState.value.isSuccess)
        assertEquals("Correo o contraseña incorrectos.", rejectedVm.uiState.value.loginError)

        // Test error de parseo / excepción no-IOException: NO concede sesión DEMO
        val malformedApi = object : AuthApiService {
            override suspend fun login(body: LoginRequest): LoginResponse =
                throw com.google.gson.JsonSyntaxException("JSON malformado")

            override suspend fun register(body: RegisterRequest): LoginResponse =
                throw IllegalStateException("Unexpected payload")
        }
        val malformedVm = LoginViewModel(AuthRepository(malformedApi))
        malformedVm.onUsernameChange("voluntario@duocuc.cl")
        malformedVm.onPasswordChange("123456")
        malformedVm.onLoginClick()
        assertFalse(malformedVm.uiState.value.isSuccess)
        org.junit.Assert.assertNull(malformedVm.uiState.value.authToken)
        assertTrue(malformedVm.uiState.value.loginError?.contains("Error al procesar la respuesta del servidor") == true)

        // Domain Models, UserRole, Configs & DI Modules
        val proyecto = ProyectoComunitario("P1", "Titulo", "Desc", "Tech", "UV1", 50, "activo")
        assertEquals("P1", proyecto.id)
        val entity = EncuestaSatisfaccion("E1", "T1", "BEN-1", 5, 4, "Ok").toEntity()
        assertEquals("E1", entity.toDomain().id)
        assertEquals(UserRole.DOCENTE, UserRole.fromSlug("coordinator"))
        assertEquals(UserRole.VOLUNTARIO, UserRole.fromSlug("volunteer"))
        assertEquals(UserRole.BENEFICIARIO, UserRole.fromSlug("attendee"))
        assertEquals(UserRole.ADMIN, UserRole.fromSlug("admin"))
        assertTrue(NtfyTopics.generate("docente@duocuc.cl").startsWith("app_vibe_"))
        assertNotNull(AppConfig.apiBaseUrl)
        assertNotNull(CognitoAppConfig.config)
        assertTrue(CognitoAppConfig.isConfigured)
        assertNotNull(DatabaseModule.provideLocalDataSource())
        assertNotNull(NetworkModule.provideRemoteDataSource())
        assertNotNull(RepositoryModule.provideSyncPassRepository())

        // BeneficiarioViewModel online, offline y error
        val benRepo = com.example.kotlin_login.fakes.FakeSyncPassRepository()
        val benVm = com.example.kotlin_login.ui.beneficiario.BeneficiarioViewModel(benRepo)
        benVm.onRatingChange(4)
        benVm.onUtilityChange(5)
        benVm.onCommentsChange("Excelente actividad")
        benVm.onSubmitSurvey()
        assertTrue(benVm.uiState.value.surveySent)
        assertTrue(benVm.uiState.value.statusMessage?.contains("sincronizada con PostgreSQL") == true)
        benVm.onResetSurvey()
        assertFalse(benVm.uiState.value.surveySent)
        benVm.onToggleOffline(true)
        benVm.onSubmitSurvey()
        assertTrue(benVm.uiState.value.statusMessage?.contains("Modo Offline") == true)
        benRepo.shouldThrowError = true
        benVm.onSubmitSurvey()
        assertFalse(benVm.uiState.value.surveySent)
        assertTrue(benVm.uiState.value.statusMessage?.contains("Error al guardar encuesta") == true)

        // JwtDecoder con JWT Base64Url real + SessionUser aliases y expiración
        val futureExp = (System.currentTimeMillis() / 1000) + 3600
        val jwtJson = """{"cognito:username":"vecino@duocuc.cl","cognito:groups":["voluntario"],"exp":$futureExp}"""
        val b64Payload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(jwtJson.toByteArray())
        val decoded = JwtDecoder.decode("eyJhbGciOiJIUzI1NiJ9.$b64Payload.sig").getOrThrow()
        assertEquals("vecino@duocuc.cl", decoded.username)
        assertEquals("volunteer", decoded.primaryRole)
        assertFalse(decoded.isExpired)
        assertTrue(JwtDecoder.decode("invalid-jwt").isFailure)

        val benRoleUser = com.example.kotlin_login.core.jwt.SessionUser(username = "v", roles = listOf("beneficiario"), exp = 1)
        assertEquals("attendee", benRoleUser.primaryRole)
        assertTrue(benRoleUser.isExpired)
        val coordRoleUser = com.example.kotlin_login.core.jwt.SessionUser(username = "d", roles = listOf("coordinador"), exp = futureExp)
        assertEquals("coordinator", coordRoleUser.primaryRole)

        // LocationHardwareHelper & QrCameraHardwareHelper
        val inside = LocationHardwareHelper.evaluarGeocerca(-33.5012, -70.6890)
        assertTrue(inside.dentroDeGeocerca)
        assertEquals("valido", inside.estadoValidacion)
        val outside = LocationHardwareHelper.evaluarGeocerca(-33.4000, -70.6000)
        assertFalse(outside.dentroDeGeocerca)
        assertEquals("fuera_de_rango", outside.estadoValidacion)
        assertTrue(LocationHardwareHelper.obtenerUbicacionDispositivo(null).dentroDeGeocerca)

        assertTrue(QrCameraHardwareHelper.detectarCamaraTraseraDisponible(null))
        val parsedQr = QrCameraHardwareHelper.procesarCodigoEscaneado("SYNCPASS-BENEFICIARIO-00101")
        assertTrue(parsedQr.esQrInstitucional)
        assertEquals("QR", parsedQr.metodo)
        val parsedManual = QrCameraHardwareHelper.procesarCodigoEscaneado("18.123.456-7")
        assertFalse(parsedManual.esQrInstitucional)
        assertEquals("MANUAL", parsedManual.metodo)

        // RetrofitClient, Room Mappers (SyncPassEntitiesKt), DTOs y códigos HTTP 403/409/422 en AuthRepository
        assertNotNull(com.example.kotlin_login.data.remote.RetrofitClient.authApi)
        val tallerDomain = TallerEvento("TD-1", "P-1", "Nombre", "Hoy", "Sede", 30, 5, "QR-1", "En curso")
        assertEquals("TD-1", tallerDomain.toEntity().toDomain().id)
        val asistDomain = AsistenciaRegistro("AD-1", "TD-1", "11-1", "Ana", 100L, "QR", false, -33.5, -70.6, 10, "valido", "DEV")
        assertEquals("AD-1", asistDomain.toEntity().toDomain().id)

        val sessionUserDto = com.example.kotlin_login.data.remote.AuthSessionUserDto(id = "u-1", email = "reg@duoc.cl", name = "Reg", roles = listOf("attendee"))
        val sessionDataDto = com.example.kotlin_login.data.remote.AuthSessionDataDto(accessToken = "eyJ.reg.tok", idToken = "eyJ.reg.id", user = sessionUserDto)
        assertEquals("eyJ.reg.tok", LoginResponse(success = true, data = sessionDataDto).resolvedAccessToken())

        val statusCodesApi = object : AuthApiService {
            override suspend fun login(body: LoginRequest): LoginResponse {
                val code = if (body.username.contains("403")) 403 else if (body.username.contains("422")) 422 else 400
                throw retrofit2.HttpException(retrofit2.Response.error<LoginResponse>(code, okhttp3.ResponseBody.create(null, "Error plano")))
            }

            override suspend fun register(body: RegisterRequest): LoginResponse {
                if (body.email.contains("nested")) {
                    return LoginResponse(success = true, message = "Bienvenido", data = sessionDataDto)
                }
                if (body.email.contains("failbody")) {
                    return LoginResponse(success = false, error = "Cuenta duplicada en validación")
                }
                val code = if (body.email.contains("409")) 409 else if (body.email.contains("422")) 422 else 403
                throw retrofit2.HttpException(retrofit2.Response.error<LoginResponse>(code, okhttp3.ResponseBody.create(null, "")))
            }
        }
        val statusRepo = AuthRepository(statusCodesApi)
        assertTrue(statusRepo.login("user403@duoc.cl", "123456").isFailure)
        assertTrue(statusRepo.login("user422@duoc.cl", "123456").isFailure)
        assertTrue(statusRepo.login("user400@duoc.cl", "123456").isFailure)

        val nestedOk = statusRepo.register("Reg", "nested@duoc.cl", "123456", "attendee").getOrThrow()
        assertEquals("eyJ.reg.tok", nestedOk.accessToken)
        assertFalse(nestedOk.requiresEmailConfirmation)

        val failBody = statusRepo.register("Reg", "failbody@duoc.cl", "123456", "attendee")
        assertTrue(failBody.isFailure)
        val err409 = statusRepo.register("Reg", "409@duoc.cl", "123456", "attendee")
        assertTrue(err409.exceptionOrNull()?.message?.contains("409") == true)
        val err422 = statusRepo.register("Reg", "422@duoc.cl", "123456", "attendee")
        assertTrue(err422.exceptionOrNull()?.message?.contains("422") == true)
        val err403 = statusRepo.register("Reg", "403@duoc.cl", "123456", "attendee")
        assertTrue(err403.exceptionOrNull()?.message?.contains("403") == true)

        // Registro falla por error no-IOException + login con body.success=false o token vacío
        val nonIoRegister = statusRepo.register("Reg", "fail@duoc.cl", "123456", "attendee")
        assertTrue(nonIoRegister.isFailure)

        val badLoginBodyApi = object : AuthApiService {
            override suspend fun login(body: LoginRequest) =
                if (body.username.contains("empty")) LoginResponse(success = true, access_token = "")
                else LoginResponse(success = false, message = "Bloqueado")
            override suspend fun register(body: RegisterRequest) = LoginResponse(success = false)
        }
        val badBodyRepo = AuthRepository(badLoginBodyApi)
        assertTrue(badBodyRepo.login("empty@duoc.cl", "123456").isFailure)
        assertTrue(badBodyRepo.login("blocked@duoc.cl", "123456").isFailure)

        // DTOs restantes para cobertura completa de propiedades/serialización
        val asistDto = AsistenciaRemoteDto(id = "A1", tallerId = "T1", rut = "1-9", nombreBeneficiario = "Ana", timestamp = 1L, metodo = "QR", sincronizado = true, latitud = -33.5, longitud = -70.6, distanciaMetros = 10, estadoValidacion = "valido", deviceId = "D")
        assertEquals("A1", asistDto.copy(id = "A1").id)
        val encReq = EncuestaRequestDto(id = "E1", tallerId = "T1", rutBeneficiario = "1-9", calificacionEstrellas = 5, utilidad = 5, comentarios = "Ok")
        assertEquals("E1", encReq.id)
        val encResp = EncuestaResponseDto(exito = true, mensaje = "Ok")
        assertTrue(encResp.exito)
        val userDto = UserDto(id = 9, username = "u", email = "u@duoc.cl")
        assertEquals(9, userDto.id)
        val regReq = RegisterRequest(nombre = "N", email = "e@duoc.cl", password = "123")
        assertEquals("register", regReq.action)

        // Prefijo QR en minúsculas se remueve sin dejar "qr-" + escape CSV de comillas/saltos
        val qrLower = QrCameraHardwareHelper.procesarCodigoEscaneado("qr-00105")
        assertEquals("00105", qrLower.codigoNormalizado)
        assertTrue(qrLower.esQrInstitucional)
        val csvEsc = ActaStorageHelper.generarContenidoCsv(
            TallerEvento("T-CSV", "P1", "Taller \"Sur\"", "Hoy", "Maipú", 20, 1, "QR", "Activo"),
            listOf(AsistenciaRegistro("A-CSV", "T-CSV", "BEN-00105", "Ana\n\"Sol\"", 1L, "QR", true))
        )
        assertTrue(csvEsc.contains("\"Taller \"\"Sur\"\"\""))
        assertTrue(csvEsc.contains("\"Ana \"\"Sol\"\"\""))
    }

    @Test
    fun appDatabasePersisteRegistrosOfflineEnDiscoTrasReinicioYRepositoryModuleProveeAuthRepo() = runTest {
        val tempDir = java.nio.file.Files.createTempDirectory("syncpass_db_test").toFile()
        val dbFile = java.io.File(tempDir, "syncpass_offline_db.json")
        try {
            val firstDb = AppDatabase(storageFile = dbFile)
            firstDb.upsertTaller(
                com.example.kotlin_login.data.local.TallerEntity(
                    id = "T-DISK-1",
                    proyectoId = "P1",
                    nombre = "Taller Persistente Offline",
                    fechaHora = "Hoy",
                    lugar = "Sede Maipú",
                    cuposMaximos = 25,
                    cuposOcupados = 1,
                    codigoQr = "EVT-DISK-1",
                    estado = "Activo",
                    sincronizado = false
                )
            )
            firstDb.upsertAsistencia(
                com.example.kotlin_login.data.local.AsistenciaEntity(
                    id = "A-DISK-1",
                    tallerId = "T-DISK-1",
                    rut = "BEN-DISK-1",
                    nombreBeneficiario = "Vecino Persistido",
                    timestamp = 1790000000000L,
                    metodo = "QR",
                    sincronizado = false,
                    latitud = -33.5012,
                    longitud = -70.6890,
                    distanciaMetros = 12,
                    estadoValidacion = "valido",
                    deviceId = "ANDROID-TEST"
                )
            )
            firstDb.upsertEncuesta(
                com.example.kotlin_login.data.local.EncuestaEntity(
                    id = "E-DISK-1",
                    tallerId = "T-DISK-1",
                    rutBeneficiario = "BEN-DISK-1",
                    calificacionEstrellas = 5,
                    utilidad = 5,
                    comentarios = "Guardada sin internet",
                    timestamp = 1790000000100L,
                    sincronizado = false,
                    deviceId = "ANDROID-TEST"
                )
            )

            // Simular reinicio completo creando una nueva instancia de AppDatabase apuntando al mismo archivo
            val reopenedDb = AppDatabase(storageFile = dbFile)
            assertTrue(reopenedDb.getAllTalleres().any { it.id == "T-DISK-1" && !it.sincronizado })
            assertTrue(reopenedDb.getPendingAsistencias().any { it.id == "A-DISK-1" && !it.sincronizado })
            assertTrue(reopenedDb.getPendingEncuestas().any { it.id == "E-DISK-1" && !it.sincronizado })

            reopenedDb.markAsistenciasSynced(listOf("A-DISK-1"))
            reopenedDb.markEncuestasSynced(listOf("E-DISK-1"))
            val thirdDb = AppDatabase(storageFile = dbFile)
            assertFalse(thirdDb.getPendingAsistencias().any { it.id == "A-DISK-1" })
            assertFalse(thirdDb.getPendingEncuestas().any { it.id == "E-DISK-1" })
            assertNotNull(RepositoryModule.provideAuthRepository())
        } finally {
            dbFile.delete()
            tempDir.deleteRecursively()
        }
    }
}
