# Business Rules (`SyncPass Móvil`)

Reglas lógicas y validaciones obligatorias que aplican los `ViewModel`, `Repository` y helpers de `SyncPass-Android`.

- **RN-01 (Validación de Login y Registro en `LoginViewModel` / `LoginUiState`):**
  - `username` no puede estar en blanco ni vacío tras `.trim()`.
  - `password` requiere al menos **6 caracteres** (`password.length >= 6`).
  - En modo registro (`isRegisterMode = true`), `fullName` tampoco puede estar en blanco.
  - `LoginUiState.canSubmit` deshabilita el botón principal en `LoginScreen` cuando cualquiera de esas condiciones falla o mientras `isLoading == true`.

- **RN-02 (Bloqueo de Doble Petición):**
  - Mientras `isLoading == true` (`LoginViewModel`, `DocenteViewModel`, `AdminViewModel`) o `isSyncing == true` (`VoluntarioViewModel`), no se deben disparar solicitudes duplicadas de login ni sincronización.

- **RN-03 (Aislamiento de Tokens de Demostración y JWT en `SessionTokenHolder`):**
  - El acceso rápido de evaluación (`DEMO_coordinator`, `DEMO_volunteer`, `DEMO_attendee`, `DEMO_admin`) y el fallback offline de `AuthRepository` solo habilitan navegación/uso local en el dispositivo.
  - `SessionTokenHolder.bearerOrNull()` exige que el token no sea vacío, no comience con `DEMO_` (case-insensitive) y tenga formato JWT de 3 segmentos (`header.payload.signature`) antes de adjuntar `Authorization: Bearer <token>`.

- **RN-04 (Validación de Geocerca GPS por Haversine):**
  - En `LocationHardwareHelper` y `VoluntarioViewModel`, cada acreditación evalúa la distancia en metros respecto a las coordenadas del taller (`radioGeofenceMetros = 150` por defecto).
  - Si `distanciaMetros <= 150`, `estadoValidacion = "valido"`; si supera el radio, se marca como `"fuera_de_rango"` sin perder la trazabilidad del intento.

- **RN-05 (Persistencia Offline-First y Bandera `sincronizado`):**
  - Toda asistencia o encuesta creada en modo sin red (`isOffline = true`) se guarda primero en almacenamiento local con `sincronizado = false`.
  - Solo tras una sincronización remota exitosa (`syncPendingRecords`), los registros pasan a `sincronizado = true` (`markAsistenciasSynced` / `markEncuestasSynced`).

- **RN-06 (Privacidad y Datos Sintéticos):**
  - Está prohibido almacenar RUTs reales de vecinos o información clínica/sensible; se utilizan identificadores sintéticos (`BEN-XXXXX`).

- **RN-07 (Seguridad de Llaves y Firmado de Release):**
  - Los archivos `.env`, `app/keystore/*.jks` y `app/keystore/*.properties` jamás se versionan en Git (ver [FIRMAR_CON_IA.md](../FIRMAR_CON_IA.md)).
