package com.example.kotlin_login.ui.docente

import com.example.kotlin_login.fakes.FakeSyncPassRepository
import com.example.kotlin_login.rules.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Pruebas unitarias de DocenteViewModel usando MainDispatcherRule y FakeSyncPassRepository.
 */
class DocenteViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeRepository: FakeSyncPassRepository
    private lateinit var viewModel: DocenteViewModel

    @Before
    fun setup() {
        fakeRepository = FakeSyncPassRepository()
        viewModel = DocenteViewModel(fakeRepository)
    }

    @Test
    fun `test 4 - crear taller actualiza lista de UIState y cierra dialogo mediante FakeRepository`() {
        viewModel.onOpenCreateDialog()
        assertTrue(viewModel.uiState.value.showCreateDialog)

        viewModel.onNewNombreChange("Taller Alfabetización Lo Espejo")
        viewModel.onNewLugarChange("Sede Vecinal N°14")
        viewModel.onNewFechaChange("Viernes 19:00 hrs")
        viewModel.onNewCuposChange("35")
        viewModel.onCreateTaller()

        val state = viewModel.uiState.value
        assertFalse(state.showCreateDialog)
        assertFalse(state.isSyncing)
        assertEquals(2, state.talleres.size)
        assertEquals("Taller Alfabetización Lo Espejo", state.talleres.first().nombre)
        assertNotNull(state.selectedTaller)
    }

    @Test
    fun `test 5 - cuando falla la sincronizacion de talleres UIState informa error controlado y detiene carga`() {
        fakeRepository.shouldThrowError = true
        fakeRepository.errorMessage = "Error de red simulado"

        viewModel.syncTalleres(showFeedback = true)

        val state = viewModel.uiState.value
        assertFalse(state.isSyncing)
        assertNotNull(state.statusMessage)
        assertTrue(state.statusMessage?.contains("Error al cargar talleres") == true)
        assertTrue(state.statusMessage?.contains("Error de red simulado") == true)
    }

    @Test
    fun `test 6 - borrar taller y manejar errores al crear o eliminar mantienen estado seguro`() {
        viewModel.onSelectTaller(fakeRepository.talleresFake.first())
        viewModel.onDismissCreateDialog()
        assertFalse(viewModel.uiState.value.showCreateDialog)

        // Campos vacíos no crean ni cierran innecesariamente
        viewModel.onNewNombreChange(" ")
        viewModel.onCreateTaller()

        // Error al crear
        fakeRepository.shouldThrowError = true
        fakeRepository.errorMessage = "Fallo creación"
        viewModel.onNewNombreChange("Taller Fallo")
        viewModel.onNewLugarChange("Sede 1")
        viewModel.onCreateTaller()
        assertTrue(viewModel.uiState.value.statusMessage?.contains("Error al crear taller") == true)

        // Éxito al borrar y error al borrar
        fakeRepository.shouldThrowError = false
        viewModel.onDeleteTaller("T-FAKE-01")
        assertTrue(viewModel.uiState.value.statusMessage?.contains("eliminado") == true)

        fakeRepository.shouldThrowError = true
        fakeRepository.errorMessage = "Error FK 409"
        viewModel.onDeleteTaller("T-FAKE-01")
        assertTrue(viewModel.uiState.value.statusMessage?.contains("Error al eliminar taller") == true)
    }
}
