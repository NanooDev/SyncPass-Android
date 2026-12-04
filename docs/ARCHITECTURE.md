# Architecture Blueprint (`SyncPass Móvil`)

> Para diagramas C4 detallados (Contexto C1, Contenedores C2 y Componentes C3), ver también [ARQUITECTURA.md](./ARQUITECTURA.md).

## 1. Stack Técnico Verificado (`gradle/libs.versions.toml`)
- **UI:** Jetpack Compose (Compose BOM `2026.02.01`) + Material Design 3 + fuente offline `Plus Jakarta Sans`.
- **Arquitectura:** MVVM + Clean Architecture en módulo `:app` + librería local `:cognito-auth`.
- **Persistencia local:** Contrato Room (`room-common 2.8.5`, `@Database` en `RoomDatabaseContract` v2) respaldado en disco vía `AppDatabase(storageFile)` (JSON atómico en `Context.filesDir`).
- **Red y Auth:** Retrofit `3.0.0` (`converter-gson`), OkHttp `5.5.0` (`logging-interceptor`), AppAuth `0.11.1` (Cognito PKCE).
- **Asincronía y Navegación:** Kotlin Coroutines `1.11.0` (`StateFlow`), Jetpack Navigation Compose `2.8.8`.
- **Build & Tooling:** AGP `9.3.3`, Kotlin `2.2.10`, `compileSdk = 37`, `minSdk = 28`, `targetSdk = 36`, JaCoCo `0.8.12`.

## 2. Organización de Paquetes (`app/src/main/java/com/example/kotlin_login/`)

```text
com.example.kotlin_login/
├── MainActivity.kt                      # Entry point Compose, AppAuth launchers, NotificationService
├── core/                                # Capa transversal (no conoce ui/)
│   ├── config/                          # AppConfig (.env/BuildConfig), CognitoAppConfig
│   ├── hardware/                        # LocationHardwareHelper, QrCameraHardwareHelper, ActaStorageHelper
│   └── jwt/                             # JwtDecoder, SessionUser, SessionTokenHolder
├── di/                                  # Inyección manual (object + by lazy, sin Hilt)
│   ├── DatabaseModule.kt                # AppDatabase, SyncPassDao, SyncPassLocalDataSource
│   ├── NetworkModule.kt                 # OkHttpClient (Bearer + redactHeader), Retrofit, SyncPassApiService
│   └── RepositoryModule.kt              # Bind SyncPassRepository -> SyncPassRepositoryImpl
├── domain/                              # Reglas y contratos puros (sin Retrofit ni Room)
│   ├── model/                           # SyncPassModels.kt, UserRole.kt
│   └── repository/                      # interface SyncPassRepository
├── data/                                # Implementación de datos (Offline-First)
│   ├── local/                           # RoomDatabaseContract, AppDatabase, SyncPassDao, SyncPassEntities
│   ├── remote/                          # AuthApiService, SyncPassApiService, DTOs, RetrofitClient
│   ├── datasource/                      # SyncPassLocalDataSource, SyncPassRemoteDataSource
│   └── repository/                      # AuthRepository, SyncPassRepositoryImpl, TallerRemoteRepository
├── feature/notificaciones/              # Servicio background ntfy.sh (NotificationService, NtfySender)
└── ui/                                  # Capa de presentación (View + ViewModel + UiState)
    ├── components/                      # Design System SyncPass (SyncPassCard, QrComponents, TopBar, etc.)
    ├── navigation/                      # AppNavHost, AppScreen
    ├── theme/                           # Color.kt, Type.kt, Theme.kt
    ├── login/                           # LoginScreen, LoginViewModel, LoginUiState
    ├── home/                            # HomeScreen, HomeViewModel, HomeUiState
    ├── docente/                         # DocenteScreen, DocenteViewModel, DocenteUiState
    ├── voluntario/                      # VoluntarioScreen, VoluntarioViewModel, VoluntarioUiState
    ├── beneficiario/                    # BeneficiarioScreen, BeneficiarioViewModel, BeneficiarioUiState
    └── admin/                           # AdminScreen, AdminViewModel, AdminUiState
```

## 3. Reglas de Dependencia e Importación
1. **Dirección hacia el dominio:** `ui/` → `domain/` ← `data/`. `domain/` no importa Retrofit, Room ni Compose.
2. **UI pura:** `*Screen.kt` observa `StateFlow<*UiState>` y delega eventos al `*ViewModel`; nunca instancia `OkHttpClient` ni llama a `SyncPassDao`.
3. **Autenticación HTTP centralizada:** Los headers `Authorization: Bearer` se inyectan únicamente en los interceptores de `NetworkModule` y `TallerRemoteRepository` mediante `SessionTokenHolder.bearerOrNull()`, jamás en anotaciones `@GET`/`@POST` de Retrofit.
4. **Aislamiento multi-módulo actual:** Existe el módulo separado `:cognito-auth` para encapsular `AppAuth` / Cognito PKCE; los módulos de negocio viven por capas dentro de `:app` con ruta evolutiva documentada en `docs/adr/`.
