# SyncPass Móvil — Sistema de Acreditación y Evaluación Territorial

> **Institución:** Duoc UC • Escuela de Informática y Telecomunicaciones  
> **Asignatura:** DSY1105 · Desarrollo de Aplicaciones Móviles  
> **Integrantes (Dupla de Trabajo):**  
> - Mariano Acevedo ([@NanooDev](https://github.com/NanooDev) · `marianoacevedo1809@gmail.com`)  
> - Álvaro León (`alv.leon@duocuc.cl`)  
> **Versión:** 2.0.0

---

## 1. Descripción del Proyecto

**SyncPass Móvil** es la aplicación nativa para Android desarrollada en **Kotlin y Jetpack Compose** bajo arquitectura **MVVM + Clean Architecture** y diseño **Offline-First** para el ecosistema de **Vinculación con el Medio de Duoc UC**. Permite coordinar talleres comunitarios, acreditar beneficiarios mediante códigos QR y geocerca GPS Haversine (`150 m`) sin conexión a internet y sincronizar registros por lotes hacia **Supabase PostgreSQL** vía BFF HTTPS.

## Tech Stack
- **UI:** Jetpack Compose (BOM `2026.02.01`) + Material Design 3 + fuente offline `Plus Jakarta Sans`.
- **Arquitectura:** MVVM + Clean Architecture (`ui/` → `domain/` ← `data/`) + Singletons DIP (`di/`) + módulo `:cognito-auth`.
- **Base de Datos / Offline:** Contrato Room `@Database` (`RoomDatabaseContract` v2) + SQLite/PostgreSQL DDL.
- **Red y Auth:** Retrofit `3.0.0` (`Gson`) + OkHttp `5.5.0` + AppAuth `0.11.1` (Amazon Cognito PKCE) + `SessionTokenHolder` Bearer.
- **Navegación y Tests:** Navigation Compose `2.8.8`, Coroutines `1.11.0`, JUnit 4 + `fakes/` + JaCoCo.

---

## 2. Arquitectura de Software (`com.example.kotlin_login`)

```text
app/src/main/java/com/example/kotlin_login/
├── core/                   # Config (.env/BuildConfig), JwtDecoder, SessionTokenHolder y Hardware Helpers (GPS/QR/CSV)
├── di/                     # DatabaseModule, NetworkModule, RepositoryModule (@Singleton lazy)
├── domain/                 # Modelos de dominio e interfaz SyncPassRepository
├── data/                   # local/ (Room contract + entidades), remote/ (Retrofit + DTOs), datasource/ y repository/
├── feature/notificaciones/ # Servicio ntfy.sh en segundo plano
├── ui/                     # Screens, ViewModels, UiStates, Design System (components/, theme/, navigation/)
└── MainActivity.kt         # Entry point Compose, AppAuth PKCE y ciclo de sesión
```

---

## 3. Documentación Técnica (`docs/` y Contexto IA)

Estructura estándar de especificación y arquitectura del proyecto:

- [**`CHANGELOG.md`**](./CHANGELOG.md): Bitácora cronológica de versiones, refactorizaciones y auditorías técnicas.
- [**`AGENTS.md`**](./AGENTS.md) y [**`AGENT.md`**](./AGENT.md): Contexto portátil para agentes IA, reglas estrictas, comandos y bitácora de prompts.
- [**`FIRMAR_CON_IA.md`**](./FIRMAR_CON_IA.md) y [**`docs/GUIA_FIRMADO_AAB.md`**](./docs/GUIA_FIRMADO_AAB.md): Guía e historial verificado de firma AAB (`bundleRelease` + `universal.apk`).
- [**`docs/01_SCOPE_AND_REQUIREMENTS.md`**](./docs/01_SCOPE_AND_REQUIREMENTS.md): Alcance (*In-Scope / Out-of-Scope*), Requerimientos Funcionales y No Funcionales.
- [**`docs/02_BUSINESS_RULES.md`**](./docs/02_BUSINESS_RULES.md): Reglas de negocio, validaciones de formulario, geocerca y seguridad JWT.
- [**`docs/03_USE_CASES_AND_FLOWS.md`**](./docs/03_USE_CASES_AND_FLOWS.md): Casos de uso principales y casos borde (*offline/red*).
- [**`docs/ARCHITECTURE.md`**](./docs/ARCHITECTURE.md) y [**`docs/ARQUITECTURA.md`**](./docs/ARQUITECTURA.md): Blueprint MVVM/Clean Architecture y diagramas C4 Mermaid.
- [**`docs/DATA_FLOW.md`**](./docs/DATA_FLOW.md): Estrategia Offline-First, `SyncPassRepositoryImpl` y flujo del token Bearer.
- [**`docs/DATABASE.md`**](./docs/DATABASE.md) y [**`docs/syncpass-ddl.sql`**](./docs/syncpass-ddl.sql): Entidades/DAO de Room y modelo relacional Supabase.
- [**`docs/API_ENDPOINTS.md`**](./docs/API_ENDPOINTS.md): Contratos REST (`https://sync-pass-web-rho.vercel.app/`), Cognito PKCE y `ntfy.sh`.
- [**`docs/DESIGN_SYSTEM.md`**](./docs/DESIGN_SYSTEM.md): Paleta cromática, tipografía y componentes modulares Compose.
- [**`docs/adr/`**](./docs/adr/) y [**`docs/templates/`**](./docs/templates/): Decisiones de arquitectura registradas (ADRs) y plantillas por capa.

<details>
<summary>Documentos adicionales de cátedra y evaluación</summary>

- [`docs/ALCANCE.md`](./docs/ALCANCE.md) · [`docs/MOCKUPS.md`](./docs/MOCKUPS.md) · [`docs/TESTING.md`](./docs/TESTING.md) · [`docs/GUIA_DEFENSA_PRUEBA3_PREGUNTAS.md`](./docs/GUIA_DEFENSA_PRUEBA3_PREGUNTAS.md)
- [`docs/05_identidad_visual_y_colores.md`](./docs/05_identidad_visual_y_colores.md) · [`docs/06_roles_y_pantallas_syncpass.md`](./docs/06_roles_y_pantallas_syncpass.md) · [`docs/07_explicacion_cognito_app_client.md`](./docs/07_explicacion_cognito_app_client.md)
- [`docs/08_plan_despliegue_ec2_api.md`](./docs/08_plan_despliegue_ec2_api.md) · [`docs/09_integracion_trello_automatizacion.md`](./docs/09_integracion_trello_automatizacion.md) · [`docs/10_guia_colaboracion_dupla_git.md`](./docs/10_guia_colaboracion_dupla_git.md)

</details>

---

## 4. Compilación y Pruebas

```bash
./gradlew :app:testDebugUnitTest :app:jacocoTestReport :app:assembleDebug
```

## 5. Matriz de Roles Implementados (RBAC)

1. **Docente / Coordinador (`DocenteScreen`):** Gestión de talleres, quórum, QR de evento y exportación de acta CSV.
2. **Estudiante Voluntario (`VoluntarioScreen`):** Escáner QR, geocerca GPS (`150 m`), modo Offline-First y sincronización por lote.
3. **Beneficiario Comunitario (`BeneficiarioScreen`):** Pase digital QR personal y encuesta inmediata de satisfacción.
4. **Administrador General (`AdminScreen`):** Indicadores globales, usuarios RBAC y notificaciones push `ntfy.sh`.
