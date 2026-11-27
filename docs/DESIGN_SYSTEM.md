# Design System (`Jetpack Compose`)

Sistema visual minimalista de alto contraste adaptado al estilo limpio iOS / Material 3 (`ui/theme/` y `ui/components/`).

## 1. Tokens de Color (`ui/theme/Color.kt`) y Tema (`Theme.kt`)
- **Primarios:** `SyncPassIndigo` (`#4F46E5`), `SyncPassIndigoDark` (`#4338CA`), `SyncPassIndigoLight` (`#EEF2FF`), `SyncPassCyan` (`#0284C7`).
- **Estados y roles:** `SyncPassEmerald` (`#10B981`), `SyncPassAmber` (`#F59E0B`), `SyncPassRose` (`#EF4444`).
- **Superficies claras:** `SyncPassBackground` (`#F2F2F7`), `SyncPassSurface` (`#FFFFFF`), `SyncPassBorder` (`#DCDCE4`), `SyncPassTextPrimary` (`#111827`), `SyncPassTextSecondary` (`#6B7280`).
- **Soporte Dark/Light:** controlado vía `ThemeState` con superficies oscuras de alto contraste para terreno nocturno o baja iluminación.

## 2. Tipografía (`ui/theme/Type.kt`)
- Familia `SyncPassFontFamily` usando **Plus Jakarta Sans** empaquetada offline en `res/font/` (`regular`, `medium`, `semibold`, `bold`).
- Escala completa `Typography` (`headlineLarge` 28sp hasta `labelSmall` 12sp) para legibilidad rápida en terreno.

## 3. Catálogo de Componentes Reutilizables (`ui/components/`)
Las pantallas (`*Screen`) reciben su estado (`StateFlow`) y lambdas de eventos; los componentes visuales son puros:
- `AuthCard`: tarjeta contenedora del formulario de acceso y acciones Cognito/demo.
- `SyncPassTopBar`: barra superior minimalista con título, estado de rol y acción de retorno/cierre de sesión.
- `SyncPassBottomBar`: barra de navegación inferior (`SyncPassNavTab`) compartida entre roles.
- `SyncPassCard`: tarjeta base con borde fino y elevación cero estilo iOS.
- `SyncPassSegmentedControl`: selector segmentado de modo o filtro.
- `SyncPassStatusPill`: etiqueta compacta de estado (`Sincronizado`, `Pendiente`, `Offline`).
- `SyncPassKpiTile`: bloque métrico para indicadores de asistencia y quórum.
- `SyncPassOfflineCard`: tarjeta dedicada de conectividad y sincronización pendiente con alto contraste en modo oscuro.
- `SyncPassSettingsActionsCard`: bloque de acciones de tema oscuro, exportación y cuenta.
- `QrCodeView` / `QrScannerView` (`QrComponents.kt`): generador y visor/escáner QR institucional.
