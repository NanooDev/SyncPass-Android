# API Endpoints (`Retrofit + OkHttp`)

## 1. Base URL y Autenticación
- **Base URL Producción:** `https://sync-pass-web-rho.vercel.app/` (configurable vía `.env` `API_BASE_URL`, fallback en `app/build.gradle.kts` y `NetworkModule.PRODUCTION_BASE_URL`).
- **Serialización:** Retrofit `3.0.0` + `converter-gson` con `@SerializedName` en `SyncPassRemoteDtos.kt`.
- **Autorización:** Los interceptores de `NetworkModule` y `TallerRemoteRepository` leen `SessionTokenHolder.bearerOrNull()` e inyectan `Authorization: Bearer <jwt>` únicamente cuando hay un JWT real de 3 segmentos (nunca `DEMO_*`). En debug, `NetworkModule` usa `HttpLoggingInterceptor.Level.HEADERS` con `redactHeader("Authorization")`.

## 2. `AuthApiService` (`data/remote/AuthApiService.kt`)
- **`POST api/auth/login`**
  - Request: `LoginRequest(username: String, password: String)` (el backend Vercel acepta `email` o `username`).
  - Response: `LoginResponse(access_token: String, token_type: String, expires_in: Long, user: UserDto?)`.
- **Flujo federado alternativo (`:cognito-auth`):**
  - Amazon Cognito OAuth2 Authorization Code + PKCE (`COGNITO_ISSUER`, `COGNITO_CLIENT_ID`, `COGNITO_REDIRECT_URI=com.example.kotlinlogin://cognito/callback`, sin client secret).

## 3. `SyncPassApiService` (`data/remote/SyncPassApiService.kt`)
- **`GET api/talleres`** → `TalleresResponseDto(exito, mensaje, datos, talleres)`
- **`POST api/talleres`**
  - Body: `CreateTallerRequestDto(name, location, date, capacity, status)` → `TalleresResponseDto`
- **`DELETE api/talleres?id={id}`** → `TalleresResponseDto`
- **`GET api/asistencias`** → `AsistenciasResponseDto(exito, mensaje, sincronizados, datos)`
- **`POST api/asistencias`**
  - Body: `SyncAsistenciasRequestDto(registros: List<AsistenciaRemoteDto>)` → `AsistenciasResponseDto`
- **`POST api/encuestas`**
  - Body: `EncuestaRequestDto(id, tallerId, rutBeneficiario, calificacionEstrellas, utilidad, comentarios, deviceId)` → `EncuestaResponseDto`
- **`GET api/usuarios`** → `UsuariosResponseDto(exito, datos: List<UsuarioRemoteDto>)`

## 4. Notificaciones Push (`feature/notificaciones/`)
- `NtfySender` / `NotificationService` consumen `BuildConfig.NTFY_BASE_URL` (`https://ntfy.sh`) sobre tópicos por usuario (`NtfyTopics.generate(email)` con prefijo `app_vibe_`).
