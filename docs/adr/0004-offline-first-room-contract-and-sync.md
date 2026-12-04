# ADR-0004: Contrato `@Database` Room + Backing Offline-First

- **Contexto:** `RoomDatabaseContract` define las entidades `@Entity` (`TallerEntity`, `AsistenciaEntity`, `EncuestaEntity`) y el contrato `SyncPassDao` con consultas SQL y flags `sincronizado`.
- **Decisión:** Mantener la abstracción `SyncPassLocalDataSource` frente al `SyncPassRepositoryImpl` respaldada por `AppDatabase(storageFile)` (`CopyOnWriteArrayList` sincronizadas con archivo JSON atómico en `Context.filesDir` al inicializar `DatabaseModule.init(context)` en `MainActivity`, implementando `SyncPassDao`), conservando los mappers `toDomain()` / `toEntity()`.
- **Consecuencias:** Los datos offline (talleres, asistencias y encuestas pendientes) sobreviven reinicios reales de la aplicación en disco, mientras los ViewModels y tests JVM operan con total aislamiento (`storageFile = null` o archivo temporal JUnit) sin requerir Robolectric ni KSP para Room bajo AGP 9.
