package com.example.kotlin_login.docs.templates

/**
 * Plantilla de Repositorio Offline-First en SyncPass:
 * 1) Persiste/lee desde LocalDataSource primero.
 * 2) Sincroniza con RemoteDataSource dentro de runCatching cuando hay red.
 */
class RecursoRepositoryImpl(
    private val isOfflineProvider: () -> Boolean
) {
    suspend fun syncOrSaveLocally(item: RecursoModel): Result<RecursoModel> = runCatching {
        // 1. Guardar localmente con sincronizado = !isOfflineProvider()
        // 2. Si está online, enviar por SyncPassRemoteDataSource y marcar sincronizado = true
        item
    }
}
