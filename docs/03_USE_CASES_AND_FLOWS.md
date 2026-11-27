# Use Cases & Flows (`SyncPass Móvil`)

## CU-01: Inicio de Sesión (Cognito PKCE, API REST o Evaluación Local)
1. **Flujo Principal (Credenciales REST / Cognito):**
   - El usuario ingresa correo y contraseña en `LoginScreen` o presiona *"Continuar con Amazon Cognito"*.
   - `LoginViewModel.onLoginClick()` valida `username`, `password` (mín. 6 caracteres) y emite `LoginUiState(isLoading = true)`.
   - `AuthRepository.login()` llama a `POST api/auth/login` en `https://sync-pass-web-rho.vercel.app/` (o `CognitoAuthViewModel` ejecuta AppAuth PKCE).
   - Al obtener un JWT válido, `MainActivity` guarda el token en memoria en `SessionTokenHolder.accessToken`, inicia `NotificationService` (`ntfy.sh`) y `AppNavHost` navega al módulo según rol (`coordinator` → `Docente`, `volunteer` → `Voluntario`, `attendee` → `Beneficiario`, `admin` → `Admin`) limpiando el back stack con `popUpTo(AppScreen.Login.route) { inclusive = true }`.
2. **Caso Borde — Sin Red / Backend No Disponible:**
   - Si falla la llamada REST y no hay sesión Cognito, `AuthRepository` / `LoginViewModel` emiten un token `DEMO_<rol>` únicamente para operación local offline en Room/memoria; `SessionTokenHolder.bearerOrNull()` retorna `null`, por lo que no se envía ningún token ficticio al servidor.

## CU-02: Acreditación en Terreno Offline-First y Sincronización (`VoluntarioScreen`)
1. **Flujo Principal:**
   - El voluntario valida su posición GPS (`LocationHardwareHelper`, radio Haversine `150 m`) y escanea el código QR (`QrScannerView`) o ingresa un código manual.
   - `VoluntarioViewModel` llama a `SyncPassRepository.registrarAsistencia(...)`, que persiste primero en local (`AppDatabase` / `SyncPassDao`) con `sincronizado = !isOffline`.
   - Si está offline, `pendingSyncCount` incrementa y la asistencia se muestra como `Pendiente`.
   - Al recuperar señal y pulsar **Sincronizar**, `SyncPassRepositoryImpl.syncPendingData()` obtiene los registros con `sincronizado = 0`, los envía vía `POST api/asistencias` (`SyncAsistenciasRequestDto`) y solo si la red responde con éxito ejecuta `markAsistenciasSynced(ids)`.
2. **Caso Borde — Error de Red al Sincronizar:**
   - `runCatching` captura la excepción en `VoluntarioViewModel` / `SyncPassRepositoryImpl`; los registros permanecen con `sincronizado = false` (`Pendiente`) sin pérdida de datos y se muestra un mensaje controlado en `feedbackMessage`.

## CU-03: Creación y Eliminación de Talleres (`DocenteScreen`)
1. **Flujo Principal:**
   - El docente completa nombre, lugar, fecha/hora y cupos máximos (mínimo 1).
   - `DocenteViewModel` invoca `SyncPassRepository.createTaller(...)`, guarda localmente en `evento_taller_local` y, si está online, sincroniza con `POST api/talleres`.
   - Permite proyectar el código QR del taller (`QrCodeView`) y exportar acta local `.csv` con `ActaStorageHelper`.

## CU-04: Pase Digital y Encuesta Ciudadana (`BeneficiarioScreen`)
1. **Flujo Principal:**
   - El beneficiario exhibe su `QrCodeView` sintético para ingreso al taller.
   - Califica el taller (1 a 5 estrellas, utilidad y comentarios); `BeneficiarioViewModel` guarda `EncuestaEntity` localmente y sincroniza vía `POST api/encuestas` cuando hay conectividad.
