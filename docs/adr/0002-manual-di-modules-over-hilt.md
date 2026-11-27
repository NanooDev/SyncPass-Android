# ADR-0002: Módulos DI Manuales (`di/`) en lugar de Hilt

- **Contexto:** Los tests unitarios y compilaciones en aula/evaluación requieren ejecución rápida sin generación adicional de anotaciones KSP/Hilt mientras `:app` concentra las pantallas de rol.
- **Decisión:** Mantener inversión de dependencias (DIP) con la interfaz `SyncPassRepository` en `domain/repository/` e implementar singletons lazy en `di/DatabaseModule.kt`, `di/NetworkModule.kt` y `di/RepositoryModule.kt`.
- **Consecuencias:** Permite inyectar fakes directamente en los constructores de `*ViewModel` (`SyncPassUnitTests.kt`, `VoluntarioViewModelTest.kt`, `DocenteViewModelTest.kt`) sin acoplamiento de test runners. Si la app crece hacia multi-módulo puro por features, se podrá migrar `di/` a Hilt sin cambiar la firma de `domain/`.
