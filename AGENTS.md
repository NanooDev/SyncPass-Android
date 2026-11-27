# Contexto para agentes (`AGENTS.md`)

## Comandos
- Compilar debug: `./gradlew.bat :app:assembleDebug`
- Pruebas unitarias: `./gradlew.bat :app:testDebugUnitTest`
- Reporte JaCoCo: `./gradlew.bat jacocoTestReport`
- Verificación completa: `./gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon`

## Mapa del proyecto (`com.example.kotlin_login`)
- `core/`: configuración (`BuildConfig`/`.env`), `JwtDecoder`, `SessionTokenHolder` y helpers de hardware (`LocationHardwareHelper`, `QrCameraHardwareHelper`, `ActaStorageHelper`). No importa `ui/`.
- `di/`: singletons manuales (`NetworkModule`, `DatabaseModule`, `RepositoryModule`).
- `domain/`: modelos puros (`SyncPassModels.kt`, `UserRole.kt`) e interfaz `SyncPassRepository`. No importa Retrofit, Room ni Compose.
- `data/`: `local/` (`RoomDatabaseContract`, `AppDatabase`, `SyncPassDao`, entidades), `remote/` (`AuthApiService`, `SyncPassApiService`, DTOs), `datasource/` y `repository/`.
- `ui/`: pantallas y `ViewModel` + `UiState` por perfil (`login/`, `home/`, `docente/`, `voluntario/`, `beneficiario/`, `admin/`), `components/`, `navigation/`, `theme/`.
- Documentación estándar en `docs/` (`01_SCOPE_AND_REQUIREMENTS.md` .. `DESIGN_SYSTEM.md`, `adr/`, `templates/`) y bitácora de evaluación en `AGENT.md`.

## Reglas
- Una tarea acotada por sesión; si hay duda de alcance o credenciales, pregunta antes de editar.
- No modificar `gradle/libs.versions.toml`, `compileSdk` (`37`) ni el plugin AGP (`9.3.3`) sin permiso explícito.
- No agregar `org.jetbrains.kotlin.android` (AGP 9+ ya integra Kotlin).
- No exponer secretos (`.env`, `app/keystore/*.jks`, `*.properties`); están excluidos en `.gitignore`.
- No enviar tokens `DEMO_*` al servidor: `SessionTokenHolder.bearerOrNull()` solo adjunta JWT reales de 3 segmentos en los interceptores de `NetworkModule` y `TallerRemoteRepository`.
- Prohibido llamar Retrofit o Room desde `@Composable`; la UI observa `StateFlow<*UiState>`.
- Todo cambio de lógica debe mantener/actualizar tests en `app/src/test/` usando `fakes/` y pasar `:app:testDebugUnitTest :app:assembleDebug`.
