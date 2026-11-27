# ADR-0001: AGP 9 sin plugin `org.jetbrains.kotlin.android`

- **Contexto:** El proyecto utiliza Android Gradle Plugin `9.3.3` (`gradle/libs.versions.toml`) con `compileSdk = 37` y Compose BOM `2026.02.01`.
- **Decisión:** No declarar ni aplicar `org.jetbrains.kotlin.android` en el Gradle raíz ni en `app/build.gradle.kts`; usar únicamente `com.android.application` y `org.jetbrains.kotlin.plugin.compose`.
- **Consecuencias:** Evita el error de configuración *"plugin is no longer required since AGP 9.0"*. Cualquier agente IA tiene prohibido reintroducir `kotlin-android`.
