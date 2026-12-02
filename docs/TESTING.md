# Estrategia de Pruebas Unitarias y Cobertura (`TESTING.md`)

**Proyecto:** SyncPass (`SyncPass-Android` + `SyncPass-Web`)  
**Herramientas:** JUnit 4 + `kotlinx-coroutines-test` + **JaCoCo** (Android Kotlin) · **Vitest + React Testing Library + V8** (Web React TypeScript)

---

## 1. Pruebas Unitarias en Android (`app/src/test/java/com/example/kotlin_login/`)

Siguiendo la arquitectura en capas enseñada en clases (**Inversión de Dependencias + Fakes + `MainDispatcherRule`**), las pruebas unitarias están organizadas por capa en espejo a `src/main/`:

### Infraestructura de Test (`rules/` y `fakes/`)
* **[MainDispatcherRule.kt](../app/src/test/java/com/example/kotlin_login/rules/MainDispatcherRule.kt):** Regla JUnit 4 (`TestWatcher` + `@get:Rule`) que reemplaza `Dispatchers.Main` con `UnconfinedTestDispatcher` durante cada prueba para ejecutar `viewModelScope` sin requerir un dispositivo Android físico ni interfaz gráfica.
* **[FakeSyncPassRepository.kt](../app/src/test/java/com/example/kotlin_login/fakes/FakeSyncPassRepository.kt):** Implementación simulada de la interfaz de dominio `SyncPassRepository` para aislar exclusivamente la lógica de los ViewModels; incluye bandera `shouldThrowError` para validar escenarios de falla controlada.
* **[FakeSyncPassLocalDataSource.kt](../app/src/test/java/com/example/kotlin_login/fakes/FakeSyncPassLocalDataSource.kt):** Simula la persistencia local SQLite/Room (`SyncPassLocalDataSource`).
* **[FakeSyncPassRemoteDataSource.kt](../app/src/test/java/com/example/kotlin_login/fakes/FakeSyncPassRemoteDataSource.kt):** Simula los DTOs HTTP de Retrofit/Supabase (`SyncPassRemoteDataSource`) y fallos de red (`IOException`).

### Casos de Prueba Implementados por Capa

1. **[VoluntarioViewModelTest.kt](../app/src/test/java/com/example/kotlin_login/ui/voluntario/VoluntarioViewModelTest.kt)** *(3 `@Test`)*
   * **Test 1 (Estado inicial):** Verifica que `isSyncing == false`, `isOffline == false`, `pendingSyncCount == 0` y carga inicial desde `FakeSyncPassRepository`.
   * **Test 2 (Éxito Offline-First):** Valida que al escanear un código QR sin conexión se incrementa `pendingSyncCount` y al sincronizar vuelve a `0` mostrando el feedback de éxito.
   * **Test 3 (Error controlado):** Activa `fakeRepository.shouldThrowError = true` y verifica que `VoluntarioViewModel` detiene la carga (`isSyncing == false`) y expone el mensaje de error en `uiState` sin cerrar la aplicación.
2. **[DocenteViewModelTest.kt](../app/src/test/java/com/example/kotlin_login/ui/docente/DocenteViewModelTest.kt)** *(2 `@Test`)*
   * **Test 4 (Crear taller y actualizar UIState):** Verifica apertura/cierre de diálogo, actualización de lista y selección automática del taller creado.
   * **Test 5 (Error controlado al cargar talleres):** Simula falla en `FakeSyncPassRepository` y comprueba estado `isSyncing == false` + `statusMessage` de error.
3. **[SyncPassRepositoryImplTest.kt](../app/src/test/java/com/example/kotlin_login/data/repository/SyncPassRepositoryImplTest.kt)** *(3 `@Test`)*
   * **Test 6 (Transformación DTO $\rightarrow$ Entity $\rightarrow$ Dominio):** Inyecta `FakeSyncPassLocalDataSource` y `FakeSyncPassRemoteDataSource`, verifica tamaño de lista (`size == 1`), mapeo de `id`/`nombre` y respaldo local.
   * **Test 7 (Resiliencia Offline ante falla de red):** Simula excepción HTTP (`fakeRemoteDataSource.shouldFail = true`) y valida que el repositorio retorna los datos guardados localmente en Room sin perder información.
   * **Test 8 (Integridad Offline al fallar sincronización):** Verifica que `syncPendingAsistencias()` propaga el fallo de red y mantiene `sincronizado = false` (`pendingCount == 1`).
4. **[AdminViewModelTest.kt](../app/src/test/java/com/example/kotlin_login/ui/admin/AdminViewModelTest.kt)**, **[TallerRemoteRepositoryTest.kt](../app/src/test/java/com/example/kotlin_login/data/repository/TallerRemoteRepositoryTest.kt)**, **[NtfySenderTest.kt](../app/src/test/java/com/example/kotlin_login/feature/notificaciones/NtfySenderTest.kt)** y **[SessionPersistenceTest.kt](../app/src/test/java/com/example/kotlin_login/core/jwt/SessionPersistenceTest.kt)** *(Suites por capa y persistencia)*
   * Verifican métricas Admin, notificaciones push, persistencia de sesión entre reinicios y limpieza al cerrar sesión.
5. **[SyncPassUnitTests.kt](../app/src/test/java/com/example/kotlin_login/SyncPassUnitTests.kt)** *(Suite integral)*
   * Cubre adicionalmente helpers de hardware nativo (`LocationHardwareHelper` Haversine, `QrCameraHardwareHelper`, `ActaStorageHelper` CSV), `BeneficiarioViewModel`, `LoginViewModel` (login + registro), `HomeViewModel`, `JwtDecoder` y módulos DI (`NetworkModule`, `DatabaseModule`, `RepositoryModule`).

### Comando de Ejecución y Verificación (Android)
```powershell
.\gradlew.bat :app:testDebugUnitTest :app:jacocoTestReport :app:assembleDebug --console=plain
```
* **Cobertura JaCoCo verificada:** **85.52% de instrucciones (`11849/13856`)**, **94.69% de líneas (`1676/1770`)** y **62.21% de complejidad WMC (`586/942`)** (`89/92` clases), superando ampliamente el mínimo exigido (`30%`).
* **Reporte HTML JaCoCo:** `app/build/reports/jacoco/jacocoTestReport/html/index.html`

---

## 2. Pruebas Unitarias y de Seguridad en Web React + API (`SyncPass-Web`)

* **Framework Frontend / Vercel API:** Vitest + React Testing Library (`jsdom` + `@vitest-environment node` para `api/*.test.ts`) + `@vitest/coverage-v8`.
* **Cobertura medida (`npm run cover`):** **59 pruebas unitarias y de API en 18 archivos (`100% passing`)**, con **85.90% de statements** / **88.94% de líneas** globales y **100% por componente atómico** (`StatusBadge`, `MetricCard`, `WorkshopSummaryBanner`, `PageShell`, `UserCard`).
* **BFF Spring Boot (`bff/`):** `.\gradlew.bat test jacocoTestReport` (**17/17 pruebas**, `94.66%` instrucciones / `93.51%` líneas / `69.57%` complejidad WMC `96/138`).
* **Comando:**
```powershell
npm run cover
```
