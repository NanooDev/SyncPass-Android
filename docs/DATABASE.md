# Database Schema (`Room + Supabase DDL`)

Contrato local definido en `app/src/main/java/com/example/kotlin_login/data/local/` y sincronizado con PostgreSQL en Supabase ([syncpass-ddl.sql](./syncpass-ddl.sql)).

## 1. Contrato Local (`RoomDatabaseContract`, `version = 2`)
Declarado en `AppDatabase.kt`:
```kotlin
@Database(
    entities = [TallerEntity::class, AsistenciaEntity::class, EncuestaEntity::class],
    version = 2,
    exportSchema = false
)
```
> **Nota técnica:** `AppDatabase` extiende `RoomDatabaseContract` e implementa `SyncPassDao` combinando listas `CopyOnWriteArrayList` en memoria con serialización JSON atómica hacia disco (`syncpass_offline_db.json` en `Context.filesDir`, inicializada vía `DatabaseModule.init(applicationContext)`), manteniendo los mappers `toDomain()` / `toEntity()` y las anotaciones `@Entity` / `@Database` listas sin KSP/kapt bajo AGP 9 (ver [ADR-0004](./adr/0004-offline-first-room-contract-and-sync.md)).

## 2. Entidades (`SyncPassEntities.kt`)

### `TallerEntity` (`tableName = "evento_taller_local"`)
- `id: String` (`@PrimaryKey`)
- `proyectoId: String`
- `nombre: String`
- `fechaHora: String`
- `lugar: String`
- `cuposMaximos: Int`
- `cuposOcupados: Int`
- `codigoQr: String`
- `estado: String`
- `latitudRecinto: Double` (default `-33.5012`)
- `longitudRecinto: Double` (default `-70.6890`)
- `radioGeofenceMetros: Int` (default `150`)
- `sincronizado: Boolean` (default `true`)

### `AsistenciaEntity` (`tableName = "registro_asistencia_local"`)
- `id: String` (`@PrimaryKey`)
- `tallerId: String`
- `rut: String` (código sintético, nunca RUT civil real)
- `nombreBeneficiario: String`
- `timestamp: Long`
- `metodo: String` (`"QR"` o `"MANUAL"`)
- `sincronizado: Boolean`
- `latitud: Double`
- `longitud: Double`
- `distanciaMetros: Int`
- `estadoValidacion: String` (`"valido"`, `"fuera_de_rango"`, `"duplicado"`)
- `deviceId: String`

### `EncuestaEntity` (`tableName = "encuesta_valoracion_local"`)
- `id: String` (`@PrimaryKey`)
- `tallerId: String`
- `rutBeneficiario: String`
- `calificacionEstrellas: Int`
- `utilidad: Int`
- `comentarios: String`
- `timestamp: Long`
- `sincronizado: Boolean`
- `deviceId: String`

## 3. DAO (`SyncPassDao.kt`)
- **Talleres:** `getAllTalleres()`, `upsertTalleres(items)`, `upsertTaller(item)`, `updateTaller(item)`, `deleteTaller(item)`, `deleteTallerById(id)`.
- **Asistencias:** `getAllAsistencias()`, `getPendingAsistencias()` (`WHERE sincronizado = 0`), `upsertAsistencia(item)`, `upsertAsistencias(items)`, `markAsistenciasSynced(ids)`.
- **Encuestas:** `getAllEncuestas()`, `getPendingEncuestas()` (`WHERE sincronizado = 0`), `upsertEncuesta(item)`, `markEncuestasSynced(ids)`.
