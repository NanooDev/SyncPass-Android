package com.example.kotlin_login.docs.templates

/**
 * Plantilla de UiState inmutable / ADT para nuevas pantallas en SyncPass.
 * Evita banderas contradictorias y habilita `when` exhaustivo en Jetpack Compose.
 */
sealed interface RecursoUiState {
    data object Loading : RecursoUiState
    data class Content(val items: List<RecursoModel>, val isSyncing: Boolean = false) : RecursoUiState
    data class Error(val message: String) : RecursoUiState
}
