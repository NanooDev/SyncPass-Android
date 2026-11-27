# Guía de Firmado AAB — SyncPass Móvil (`GUIA_FIRMADO_AAB.md`)

Registro verificable de generación y firma del Android App Bundle (`app-release.aab`) para Google Play siguiendo [FIRMAR_CON_IA.md](../FIRMAR_CON_IA.md).

## Configuración Aplicada
- **Módulo:** `:app` (`applicationId = "com.example.kotlin_login"`)
- **Gradle (`app/build.gradle.kts`):** `signingConfigs.create("upload")` lee `app/keystore/upload-keystore.properties` (sin romper `assembleDebug` si faltan credenciales locales) y se asigna en `buildTypes.release`.
- **Exclusiones en `.gitignore`:**
  - `/app/keystore/*.jks`
  - `/app/keystore/*.properties`
  - `/app/outputs/`
  - `*.apks`
  - `bundletool.jar`

## Certificado y Verificación de Firma
- **Tipo de keystore:** `JKS` (`-alias upload`, RSA 2048 bits, validez `10000` días).
- **Titular (`DN`):**
  `CN=Mariano Acevedo, OU=SyncPass, O=Mariano Acevedo, L=Santiago, ST=Santiago, C=CL, EMAILADDRESS=marianoacevedo1809@gmail.com, OID.2.5.4.20="+56932071757"`
- **Huella SHA-256 (idéntica en keystore `upload`, `app-release.aab` y `universal.apk`):**
  `F0:1E:11:10:07:BE:F4:F0:3E:DF:A1:2B:50:CB:E4:0B:62:63:BE:E9:4D:A6:D1:DC:0A:37:FC:C0:0E:E6:BB:BA`

## Artefactos Locales Generados (No Versionados)
- **AAB firmado para Google Play:** `app/build/outputs/bundle/release/app-release.aab` (`14.125.622` bytes — verificado con `jarsigner -verify`: `jar verified.` y `keytool -printcert -jarfile`).
- **APK Universal de prueba:** `app/outputs/universal.apk` (`14.610.775` bytes — generado con `bundletool-all-1.18.3.jar --mode=universal` y verificado con `apksigner verify --print-certs`).
- **Keystore y credenciales:** `app/keystore/upload-keystore.jks` y `app/keystore/upload-keystore.properties` (contraseñas aleatorias de 24 bytes fuera de Git).

> **Recordatorio:** Respalda localmente `app/keystore/upload-keystore.jks` y `app/keystore/upload-keystore.properties` en un almacenamiento seguro; sin ellos Google Play no permitirá subir actualizaciones firmadas de la app.
