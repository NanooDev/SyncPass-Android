package com.example.kotlin_login.data.repository

import com.example.kotlin_login.data.local.TallerEntity
import com.example.kotlin_login.fakes.FakeSyncPassLocalDataSource
import com.example.kotlin_login.fakes.FakeSyncPassRemoteDataSource
import com.example.kotlin_login.rules.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Pruebas unitarias de SyncPassRepositoryImpl inyectando fakes de ambas fuentes de datos:
 * FakeSyncPassLocalDataSource (simulando Room) y FakeSyncPassRemoteDataSource (simulando Retrofit).
 */
class SyncPassRepositoryImplTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeLocalDataSource: FakeSyncPassLocalDataSource
    private lateinit var fakeRemoteDataSource: FakeSyncPassRemoteDataSource
    private lateinit var repository: SyncPassRepositoryImpl

    @Before
    fun setup() {
        fakeLocalDataSource = FakeSyncPassLocalDataSource()
        fakeRemoteDataSource = FakeSyncPassRemoteDataSource()
        repository = SyncPassRepositoryImpl(
            localDataSource = fakeLocalDataSource,
            remoteDataSource = fakeRemoteDataSource
        )
    }

    @Test
    fun `test 6 - getTalleres transforma DTO remoto en entidades locales y modelos de dominio`() = runTest {
        val result = repository.getTalleres(forceRemote = true)

        assertEquals(1, result.size)
        assertEquals("REM-T-01", result.first().id)
        assertEquals("Taller Remoto Supabase", result.first().nombre)
        assertEquals(1, fakeLocalDataSource.talleres.size)
        assertTrue(result.first().sincronizado)
    }

    @Test
    fun `test 7 - cuando falla RemoteDataSource en modo offline el repositorio retorna cache local sin perder datos`() = runTest {
        fakeLocalDataSource.saveTaller(
            TallerEntity(
                id = "LOC-99",
                proyectoId = "P-1",
                nombre = "Taller Guardado en Room",
                fechaHora = "Hoy 20:00",
                lugar = "Sede Villa El Roble",
                cuposMaximos = 30,
                cuposOcupados = 10,
                codigoQr = "EVT-LOC-99",
                estado = "En curso",
                sincronizado = false
            )
        )
        fakeRemoteDataSource.shouldFail = true

        val result = repository.getTalleres(forceRemote = true)

        assertEquals(1, result.size)
        assertEquals("LOC-99", result.first().id)
        assertEquals("Taller Guardado en Room", result.first().nombre)
        assertFalse(result.first().sincronizado)
    }

    @Test
    fun `test 8 - syncPendingAsistencias no marca sincronizados los registros si falla RemoteDataSource`() = runTest {
        repository.registrarAsistencia(
            tallerId = "T-OFF-1",
            rutOrCode = "BEN-90001",
            nombreBeneficiario = "Vecino Prueba",
            metodo = "QR",
            latitud = -33.5012,
            longitud = -70.6890,
            distanciaMetros = 15,
            estadoValidacion = "valido",
            isOffline = true
        )
        assertEquals(1, repository.getPendingAsistenciasCount())

        fakeRemoteDataSource.shouldFail = true
        val syncResult = runCatching { repository.syncPendingAsistencias() }

        assertTrue(syncResult.isFailure)
        assertEquals(1, repository.getPendingAsistenciasCount())
        assertFalse(fakeLocalDataSource.asistencias.first().sincronizado)
    }

    @Test
    fun `test 9 - CRUD completo de talleres, asistencias, encuestas y usuarios en SyncPassRepositoryImpl`() = runTest {
        // createTaller offline y luego online
        val afterOfflineCreate = repository.createTaller("Taller Offline", "Sede Norte", "Hoy 19:00", 20, isOffline = true)
        assertTrue(afterOfflineCreate.any { it.nombre == "Taller Offline" && !it.sincronizado })

        val afterOnlineCreate = repository.createTaller("Taller Nube", "Sede Sur", "Mañana", 35, isOffline = false)
        assertTrue(afterOnlineCreate.any { it.nombre == "Taller Nube" })

        // deleteTaller online
        val afterDelete = repository.deleteTaller("REM-T-NEW")
        assertFalse(afterDelete.any { it.id == "REM-T-NEW" })

        // syncPendingAsistencias exitosa marca registros como sincronizados
        repository.registrarAsistencia("T1", "11.111.111-1", "Juan", "MANUAL", -33.5, -70.6, 12, "valido", isOffline = true)
        assertEquals(1, repository.getPendingAsistenciasCount())
        val syncedAsist = repository.syncPendingAsistencias()
        assertEquals(1, syncedAsist)
        assertEquals(0, repository.getPendingAsistenciasCount())
        assertTrue(repository.getAsistencias(forceRemote = false).any { it.rut == "11.111.111-1" && it.sincronizado })

        // registrarEncuesta offline + syncPendingEncuestas parcial/completa
        val encOff = repository.registrarEncuesta("T1", "11.111.111-1", 5, 4, "Muy útil", isOffline = true)
        assertFalse(encOff.sincronizado)
        assertEquals(1, repository.syncPendingEncuestas())
        assertEquals(0, repository.syncPendingEncuestas())

        val encOn = repository.registrarEncuesta("T1", "22.222.222-2", 4, 5, "Excelente", isOffline = false)
        assertEquals(4, encOn.calificacionEstrellas)

        // getUsuarios con fallback cuando remoteDataSource retorna lista vacía o falla
        val users = repository.getUsuarios()
        assertEquals(2, users.size)

        // createTaller(isOffline = false) y deleteTaller ante falla remota caen a respaldo local sin perder datos
        fakeRemoteDataSource.shouldFail = true
        val createdFallback = repository.createTaller("Taller Red Caida", "Sede Norte", "Hoy 21:00", 25, isOffline = false)
        assertTrue(createdFallback.any { it.nombre == "Taller Red Caida" && !it.sincronizado })

        val deletedLocal = repository.deleteTaller(createdFallback.first { it.nombre == "Taller Red Caida" }.id)
        assertFalse(deletedLocal.any { it.nombre == "Taller Red Caida" })
    }

    @Test
    fun `test 10 - getUsuarios mapea todos los roles remotos cuando RemoteDataSource retorna usuarios`() = runTest {
        val customRemote = object : com.example.kotlin_login.data.datasource.SyncPassRemoteDataSource by fakeRemoteDataSource {
            override suspend fun getUsuarios() = com.example.kotlin_login.data.remote.UsuariosResponseDto(
                exito = true,
                datos = listOf(
                    com.example.kotlin_login.data.remote.UsuarioRemoteDto("u1", "Admin", "a@duoc.cl", "administrador", true),
                    com.example.kotlin_login.data.remote.UsuarioRemoteDto("u2", "Docente", "d@duoc.cl", "docente", true),
                    com.example.kotlin_login.data.remote.UsuarioRemoteDto("u3", "Vol", "v@duoc.cl", "estudiante_voluntario", false),
                    com.example.kotlin_login.data.remote.UsuarioRemoteDto("u4", "Vecino", "vec@duoc.cl", "attendee", true)
                )
            )
        }
        val repoWithUsers = SyncPassRepositoryImpl(fakeLocalDataSource, customRemote)
        val users = repoWithUsers.getUsuarios()
        assertEquals(4, users.size)
        assertEquals("Administrador General", users[0].role)
        assertEquals("Docente / Coordinador", users[1].role)
        assertEquals("Estudiante Voluntario", users[2].role)
        assertEquals("Beneficiario Comunitario", users[3].role)

        // getTalleres/getAsistencias con parámetros por defecto de interfaz + cache hit y fallback remoto
        val ifaceRepo: com.example.kotlin_login.domain.repository.SyncPassRepository = repository
        fakeRemoteDataSource.shouldFail = false
        fakeRemoteDataSource.remoteAsistencias.add(
            com.example.kotlin_login.data.remote.AsistenciaRemoteDto("REM-A1", "REM-T-01", "19-9", "Carlos", 10L, "QR", true, -33.5, -70.6, 15, "valido", "DEV")
        )
        assertTrue(ifaceRepo.getTalleres().isNotEmpty())
        assertTrue(ifaceRepo.getAsistencias(forceRemote = true).any { it.id == "REM-A1" })
        assertTrue(ifaceRepo.getAsistencias().isNotEmpty())

        fakeRemoteDataSource.shouldFail = true
        val offlineAsist = repository.registrarAsistencia("T-1", "17-7", "Luis", "MANUAL", -33.5, -70.6, 5, "valido", isOffline = false)
        assertFalse(offlineAsist.sincronizado)
        assertEquals(0, repository.syncPendingEncuestas())
    }
}
