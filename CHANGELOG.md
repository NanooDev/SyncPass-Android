# Changelog — SyncPass Android (`NanooDev/SyncPass-Android`)

Todos los cambios relevantes de la aplicación móvil nativa (**Kotlin + Jetpack Compose + Material 3 + MVVM + Room + Retrofit + `:cognito-auth`**) se documentan en este archivo siguiendo el formato [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/).

---

## [2.2.0] — 2026-12-02 *(Auditoría Codex/OpenCode + Limpieza Clean Architecture)*

### Mejorado y Corregido
- **Pureza estricta `domain/` sin importar `data/`:** `RemoteUserItem` movido desde `data/repository/TallerRemoteRepository.kt` hacia `domain/model/SyncPassModels.kt`; `domain/repository/SyncPassRepository.kt` tiene **0 dependencias** hacia capas `data/` o `ui/`.
- **`QrCameraHardwareHelper.kt`:** eliminación case-insensitive de prefijos (`qr-` / `syncpass-beneficiario-`) usando `substring(...)` para evitar prefijos residuales en minúsculas.
- **`ActaStorageHelper.kt`:** escape RFC-style de comillas dobles y saltos de línea (`csvEscape`) en exportación de actas CSV (`filesDir`).
- **Verificación y AAB:** **30/30 pruebas unitarias**, **85.52% instrucciones (`11849/13856`)**, **94.69% líneas (`1676/1770`)**, **62.21% complejidad WMC (`586/942`)** y `app-release.aab` recompilado y firmado (`14.137.675` B).

---

## [2.1.0] — 2026-12-01

### Plan de Alineación con Rúbrica y Guía Final (`android-guia-final` / Clase 26-11)
- Incorporar persistencia real de sesión entre reinicios de aplicación y limpieza garantizada al cerrar sesión (`SessionPersistence` + `JwtDecoder.isTokenExpired` / `resolveRoleRoute`).
- Mantener bitácora `CHANGELOG.md` y actualizar `README.md`, `AGENT.md` y `docs/TESTING.md` con métricas finales de cobertura JaCoCo (`>85%`).

### Agregado
- `core/jwt/SessionPersistence.kt`: guarda y restaura tokens activos en `SharedPreferences` (`syncpass_session`), descartando tokens expirados o inválidos al iniciar la app y limpiando `SessionTokenHolder` en `clearToken()`.
- `SessionPersistenceTest.kt`: pruebas unitarias sobre persistencia de sesión, expiración JWT, limpieza y enrutamiento por rol.
- `CHANGELOG.md` en la raíz del repositorio para trazabilidad entre sesiones e IAs.

### Mejorado
- `JwtDecoder.kt`: incorpora `isTokenExpired()` y `resolveRoleRoute()` centralizando la resolución de rutas por rol entre `MainActivity.kt` y `AppNavHost.kt` sin duplicación.
- `AppNavHost.kt` y `MainActivity.kt`: arranque directo en la pantalla del rol persistido cuando existe token válido y limpieza total (`popUpTo(0) { inclusive = true }`) al cerrar sesión.

---

## [2.0.0] — 2026-12-01 *(Commits `763a65b`, `f4b3824`, `b9ea3c4`)*

### Arquitectura Offline-First, Seguridad y Flujos Reales (`763a65b`, `f4b3824`)
- Conexión del registro real de cuentas (`POST /api/auth/register`) y parsing de mensajes HTTP reales en `AuthRepository` / `AuthDtos` evitando errores opacos ante rechazos del backend.
- Conservación de talleres locales al refrescar sin conectividad, uso de `AppConfig.API_BASE_URL` en `RetrofitClient` y validación estricta de errores HTTP.
- Filtrado explícito en `SessionTokenHolder.bearerOrNull()` evitando el envío de tokens `DEMO_` hacia endpoints productivos (ADR-0003).

### Calidad de Software y Cobertura JaCoCo >= 85% (`b9ea3c4`)
- Reorganización de pruebas por capa (`rules/MainDispatcherRule.kt`, `fakes/`, `VoluntarioViewModelTest`, `DocenteViewModelTest`, `AdminViewModelTest`, `SyncPassRepositoryImplTest`, `TallerRemoteRepositoryTest`, `NtfySenderTest`, `SyncPassUnitTests`).
- Cobertura JaCoCo elevada por encima del **85% de instrucciones** y **94% de líneas** con `assembleDebug` y `bundleRelease` verificados.

---

## [1.0.0] — 2026-11-17

### Entrega Inicial SyncPass Prueba 3
- Implementación completa MVVM + Clean Architecture + DIP (`ui/` -> `domain/` <- `data/` + `di/` + `:cognito-auth`).
- Integración de 3 APIs nativas (`LocationHardwareHelper` Haversine `150 m`, `QrCameraHardwareHelper`, `ActaStorageHelper` CSV) y notificaciones `ntfy.sh`.
- Documentación arquitectónica C4 y de alcance en `docs/` (`01_SCOPE_AND_REQUIREMENTS.md` .. `DESIGN_SYSTEM.md`, `ARQUITECTURA.md`, `ALCANCE.md`, `MOCKUPS.md`).
