# Scope & Requirements (`SyncPass Móvil`)

## Alcance (Scope)

### In-Scope (Implementado en fase actual)
- **Autenticación y RBAC:** Login con credenciales contra `/api/auth/login`, flujo federado AWS Cognito Hosted UI + PKCE (`cognito-auth`) y acceso directo por rol de evaluación (`DEMO_*` solo local en dispositivo).
- **Gestión territorial offline-first:** Creación/listado de talleres comunitarios (`Docente`), acreditación de asistentes por escáner QR o RUT sintético manual con validación de geocerca GPS Haversine de `150 m` (`Voluntario`), pase QR personal y encuesta ciudadana de satisfacción (`Beneficiario`), y panel de métricas/usuarios + avisos push `ntfy` (`Admin`).
- **Persistencia y sincronización:** Almacenamiento local con bandera `sincronizado` y envío por lotes hacia `https://sync-pass-web-rho.vercel.app/api/*` (conectado a Supabase PostgreSQL).
- **Hardware nativo y exportación:** GPS (`LocationManager`), cámara trasera QR (`CameraManager`) y exportación de actas `.csv` (`ActaStorageHelper`).

### Out-of-Scope (Excluido intencionalmente en esta etapa)
- Almacenamiento de RUTs o datos civiles reales de vecinos (se exigen códigos sintéticos tipo `BEN-00101`).
- Autenticación biométrica local (huella/FaceID) o recuperación autogestionada de contraseña dentro de la app móvil.
- Sincronización en segundo plano con `WorkManager` programado (la sincronización es explícita bajo control del usuario en terreno).

## Requerimientos Funcionales (RF)
- **RF-01:** Autenticar usuarios (`POST api/auth/login` o Cognito PKCE) y enrutar en `AppNavHost` según rol (`coordinator`, `volunteer`, `attendee`, `admin`).
- **RF-02:** Listar, crear y eliminar talleres comunitarios (`TallerEvento`) sincronizados con `/api/talleres`.
- **RF-03:** Generar códigos QR institucionales para eventos (`EVT-XXXX`) y pases de beneficiario (`SYNCPASS-BENEFICIARIO-XXXX`).
- **RF-04:** Registrar asistencias en terreno vía cámara QR o ingreso manual con validación de geocerca GPS ($\le 150\text{ m}$ respecto al recinto).
- **RF-05:** Operar sin internet (`isOffline = true`) guardando talleres, asistencias y encuestas localmente con `sincronizado = false`, y sincronizar registros pendientes por lote (`POST api/asistencias`).
- **RF-06:** Registrar encuestas de valoración (1 a 5 estrellas, utilidad y comentarios) hacia `POST api/encuestas`.
- **RF-07:** Exportar actas locales de asistencia en formato `.csv` y recibir/enviar alertas operativas vía `ntfy.sh`.

## Requerimientos No Funcionales (RNF)
- **RNF-01 (Disponibilidad Offline-First):** Las operaciones de acreditación en terreno no deben bloquearse ni perder datos ante ausencia de conectividad móvil.
- **RNF-02 (Arquitectura en Capas y DIP):** Separación estricta `ui` (`*Screen` + `*ViewModel` + `*UiState`) → `domain` (`SyncPassRepository` + modelos) ← `data` (`SyncPassRepositoryImpl` + `DataSource` + `Room`/`Retrofit`), con singletons en `di/`.
- **RNF-03 (Seguridad y Credenciales):** Comunicación sobre HTTPS, secretos fuera de Git (`.env` y `app/keystore/` ignorados), sin envío de tokens `DEMO_*` en cabeceras `Authorization` (`SessionTokenHolder.bearerOrNull()`) y ocultamiento de cabecera `Authorization` en logs (`redactHeader`).
- **RNF-04 (Calidad y Testing):** Suite unitaria JUnit 4 + `kotlinx-coroutines-test` con fakes por interfaz (`FakeSyncPassLocalDataSource`, `FakeSyncPassRemoteDataSource`, `FakeSyncPassRepository`) y reporte JaCoCo $> 30\%$.
- **RNF-05 (Privacidad Ética):** Uso estricto de identificadores sintéticos de beneficiarios en base local y remota.
