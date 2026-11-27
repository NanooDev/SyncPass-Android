# ADR-0004: Contrato `@Database` Room + Backing Offline-First

- **Contexto:** `RoomDatabaseContract` define las entidades `@Entity` (`TallerEntity`, `AsistenciaEntity`, `EncuestaEntity`) y el contrato `SyncPassDao` con consultas SQL y flags `sincronizado`.
- **Decisión:** Mantener la abstracción `SyncPassLocalDataSource` frente al `SyncPassRepositoryImpl` respaldada por `AppDatabase` (`CopyOnWriteArrayList` implementando `SyncPassDao`), conservando los mappers `toDomain()` / `toEntity()`.
- **Consecuencias:** Los ViewModels y tests JVM operan con total aislamiento sin requerir contexto Robolectric ni kapt/KSP para Room en CI. Pendiente como evolución futura: conectar `Room.databaseBuilder(...)` con SQLite persistente en disco sin alterar `SyncPassLocalDataSource` ni `SyncPassRepository`.
