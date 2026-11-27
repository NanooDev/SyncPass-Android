# Data Flow (`Estrategia Offline-First`)

## 1. Single Source of Truth (SSOT)
En SyncPass, la interfaz Compose (`*Screen`) nunca consulta directamente la red ni la base de datos:
```text
@Composable (*Screen)
   ▲ observa StateFlow<*UiState> / envía eventos onAlgo(...)
*ViewModel
   ▲ llama funciones suspend / recibe modelos de dominio
SyncPassRepository (domain/repository)
   ├── SyncPassLocalDataSource ──▶ SyncPassDao / AppDatabase (lectura prioritaria y cola pendiente)
   └── SyncPassRemoteDataSource ─▶ SyncPassApiService (Retrofit + OkHttp + SessionTokenHolder)
```

## 2. Flujo de Lectura y Escritura Offline-First (`SyncPassRepositoryImpl`)
- **Lectura (`getTalleres`, `getAsistencias`):**
  1. Si `forceRemote = true`, intenta descargar desde `SyncPassRemoteDataSource` (dentro de `runCatching` para tolerar fallos de red).
  2. Si llegan datos remotos válidos, los convierte a entidades (`toEntity()`) y actualiza la caché local (`localDataSource.saveTalleres(...)` / `saveAsistencias(...)`).
  3. Siempre retorna la fuente local transformada a dominio (`localDataSource.get...().map { it.toDomain() }`).
- **Escritura en Terreno (`registrarAsistencia`, `enviarEncuesta`, `createTaller`):**
  1. Construye la entidad con `UUID`, marca `sincronizado = !isOffline` y la persiste primero localmente (`upsertAsistencia` / `upsertEncuesta` / `upsertTaller`).
  2. Si `!isOffline`, intenta enviarla inmediatamente al BFF (`SyncPassRemoteDataSource`); si la respuesta falla o el usuario está offline, permanece con `sincronizado = false`.
- **Sincronización por Lote (`syncPendingData`):**
  1. Consulta `getPendingAsistencias()` y `getPendingEncuestas()` (`WHERE sincronizado = 0`).
  2. Convierte los registros a DTOs y los envía a `/api/asistencias` (`SyncAsistenciasRequestDto`) y `/api/encuestas`.
  3. Solo marca los registros como `sincronizado = 1` (`markAsistenciasSynced` / `markEncuestasSynced`) después de confirmarse la petición remota.

## 3. Flujo del Token de Sesión (Sin `runBlocking` en Red)
1. Al completar login por Cognito PKCE o `/api/auth/login`, `MainActivity` actualiza `token` y en `LaunchedEffect(token)` asigna `SessionTokenHolder.accessToken = currentToken`.
2. Los interceptores de `NetworkModule` y `TallerRemoteRepository` leen `SessionTokenHolder.bearerOrNull()` en memoria (`@Volatile`) y solo añaden `Authorization: Bearer <token>` si es un JWT real de 3 segmentos (nunca si comienza con `DEMO_`).
3. Al cerrar sesión (`onLogout`), `SessionTokenHolder.accessToken` se limpia a `null` de inmediato.
