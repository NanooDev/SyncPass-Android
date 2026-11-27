# Guía: generar un AAB firmado (Android App Bundle)

Video tutorial generado con Remotion: `video-tutorial/out/app-signing-tutorial.mp4` (90 s, con glosario de conceptos; proyecto y fuente en `video-tutorial/`).

Para que un agente de IA ejecute la firma y pregunte los datos que falten si no es para ti: **`FIRMAR_CON_IA.md`**.

Objetivo: generar `app/build/outputs/bundle/release/app-release.aab`, firmado con una clave de subida (`upload key`), listo para subir a Google Play.

> **Importante**
> - Esta guía asume que la app nunca se ha publicado. Si ya está dada de alta en Google Play, debes usar el upload key existente: generar uno nuevo puede bloquear las actualizaciones.
> - Con Play App Signing, la clave que firmará los APK instalados por los usuarios la guarda Google. La clave de esta guía solo firma el AAB que subes.
> - Haz una copia de seguridad de `app/keystore/` y de las contraseñas. Si se pierden, Google no puede cambiar el upload key de forma sencilla.

## Requisitos

- JDK 17 o superior (`java -version`). En este proyecto hay JDK 21.
- Android SDK con plataforma 37 y build-tools 37 instalados.
- Gradle Wrapper incluido (`./gradlew`).
- `keytool` y `jarsigner` (incluidos en el JDK).

## Paso 1 — Crear el keystore de subida

Desde la raíz del proyecto:

```bash
mkdir -p app/keystore
export STORE_PASS="$(openssl rand -base64 24)"
export KEY_PASS="$(openssl rand -base64 24)"

keytool -genkeypair -v \
  -keystore app/keystore/upload-keystore.jks \
  -storetype JKS \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$STORE_PASS" -keypass "$KEY_PASS" \
  -dname "CN=Claudio Rojas, OU=AppFirmada, O=Claudio Rojas, L=Santiago, ST=Santiago, C=CL, EMAILADDRESS=claudio.dcv@gmail.com, OID.2.5.4.20=\+56932270562"
```

Usa contraseñas largas y distintas: el formato `JKS` se indica explícitamente porque el valor por defecto de `keytool` es `PKCS12`, que no permite contraseñas distintas para el keystore y para la clave (avisa e ignora `-keypass`). El alias debe ser `upload` (el que se usa más abajo).

Datos del titular: nombre en `CN`, ciudad/región en `L`/`ST`, país `C=CL`, correo en `EMAILADDRESS` y teléfono en `OID.2.5.4.20` (atributo X.500 `telephoneNumber`). El `+` va escapado (`\+`) porque `keytool` lo usa como separador de RDN; al listar el certificado se muestra entre comillas, pero el valor guardado es `+56932270562`.

## Paso 2 — Guardar las credenciales fuera del control de versiones

```bash
cat > app/keystore/upload-keystore.properties <<EOF
storeFile=keystore/upload-keystore.jks
storePassword=$STORE_PASS
keyAlias=upload
keyPassword=$KEY_PASS
EOF
```

Añade a `.gitignore` (el `.jks` y el `.properties` nunca deben subirse):

```gitignore
/app/keystore/*.jks
/app/keystore/*.properties
```

La ruta `storeFile` es relativa al módulo `app`, por eso empieza con `keystore/`.

## Paso 3 — Configurar la firma en `app/build.gradle.kts`

Añade el import de `java.util.Properties` y, dentro del bloque `android`, la lectura del archivo, el `signingConfigs` y la referencia desde `buildTypes.release`:

```kotlin
import java.util.Properties

android {
    val keystorePropertiesFile = file("keystore/upload-keystore.properties")
    val keystoreProperties = Properties()
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
    }

    signingConfigs {
        create("upload") {
            storeFile = file(
                keystoreProperties.getProperty("storeFile", "keystore/upload-keystore.jks")
            )
            storePassword = keystoreProperties.getProperty("storePassword", "")
            keyAlias = keystoreProperties.getProperty("keyAlias", "upload")
            keyPassword = keystoreProperties.getProperty("keyPassword", "")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("upload")
            // ... el resto de la configuración existente (optimization, etc.)
        }
    }
}
```

Los valores por defecto vacíos permiten seguir compilando debug sin credenciales; el build de release fallará con un mensaje de contraseña incorrecta si falta el archivo de propiedades.

## Paso 4 — Generar el bundle firmado

```bash
./gradlew bundleRelease
```

Resultado esperado: `BUILD SUCCESSFUL` y el archivo `app/build/outputs/bundle/release/app-release.aab`.

## Paso 5 — Verificar la firma

```bash
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
keytool -list -v -keystore app/keystore/upload-keystore.jks -alias upload
keytool -printcert -jarfile app/build/outputs/bundle/release/app-release.aab
```

`jarsigner` debe terminar con `jar verified`. Los avisos de cadena no validada y de firma sin timestamp son normales en un certificado autofirmado de subida.

Para comparar el certificado, usa `keytool -printcert -jarfile`: `jarsigner -verify` confirma la firma pero no imprime la huella SHA-256 del certificado en este JDK. Las líneas `SHA256:` de `keytool -list` (keystore) y de `keytool -printcert -jarfile` (AAB) deben ser idénticas.

## Paso 6 — Subir a Google Play (cuando corresponda)

Consola de Google Play → Producción → Crear versión → subir `app-release.aab`. En la primera subida se activa Play App Signing; en las siguientes, Google exige que el certificado de subida sea el mismo.

## Paso 7 (opcional) — Probar en un teléfono Android

El `.aab` no se instala directamente: es un formato para Google Play. Para probarlo en un dispositivo, genera un APK universal desde el bundle:

```bash
curl -fsSL -o bundletool.jar \
  https://github.com/google/bundletool/releases/download/1.18.3/bundletool-all-1.18.3.jar
export STORE_PASS="$(grep '^storePassword=' app/keystore/upload-keystore.properties | cut -d= -f2-)"
export KEY_PASS="$(grep '^keyPassword=' app/keystore/upload-keystore.properties | cut -d= -f2-)"

java -jar bundletool.jar build-apks \
  --bundle=app/build/outputs/bundle/release/app-release.aab \
  --output=appfirmada.apks --mode=universal \
  --ks=app/keystore/upload-keystore.jks \
  --ks-pass=pass:"$STORE_PASS" --ks-key-alias=upload --key-pass=pass:"$KEY_PASS"

unzip -o -j appfirmada.apks universal.apk -d app/outputs
adb install -r app/outputs/universal.apk
```

Si en el teléfono ya está instalada la versión debug, desinstálala antes: tiene otra firma y Android rechazará la actualización (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`).

Para una prueba rápida sin firma de release también puedes instalar directamente `app/build/outputs/apk/debug/app-debug.apk`.

## Correcciones aplicadas durante la ejecución

- **Paso 1 — keystore PKCS12**: la primera ejecución creó un keystore PKCS12 y `keytool` ignoró `-keypass` (`Different store and key passwords not supported`). Corrección: añadir `-storetype JKS` al comando `keytool` y regenerar el keystore junto con `upload-keystore.properties`. Repetido desde el paso 1.
- **Paso 5 — huella del certificado**: `jarsigner -verify` validó la firma, pero no mostró la huella SHA-256 para comparar con el keystore. Corrección: usar `keytool -printcert -jarfile <aab>` y comparar esa huella con la de `keytool -list -v -keystore ... -alias upload`. Repetido el paso 5.
- **Paso 1 — datos del titular**: el primer certificado tenía los datos genéricos de la plantilla. Corrección: regenerar el keystore con `CN=Claudio Rojas, L=Santiago, ST=Santiago, C=CL, EMAILADDRESS=claudio.dcv@gmail.com` y teléfono en `OID.2.5.4.20`; luego repetir el build del AAB y del APK universal. El `+` del teléfono debe escaparse como `\+` porque `keytool` lo interpreta como separador.

## Resultado de referencia de la guía

- AAB firmado: `app/build/outputs/bundle/release/app-release.aab` (~1,8 MB).
- Titular del certificado: `CN=Claudio Rojas, OU=AppFirmada, O=Claudio Rojas, L=Santiago, ST=Santiago, C=CL, EMAILADDRESS=claudio.dcv@gmail.com, OID.2.5.4.20="+56932270562"`.
- Verificación: `jar verified`; huella SHA-256 del AAB e igual a la del alias `upload`: `39:7A:17:07:B9:BE:F7:B0:FA:A2:3E:A9:A2:36:72:A6:19:62:A7:6E:5F:C3:D2:20:CA:EF:11:6E:9D:0A:03:64`.
- Contraseñas generadas aleatoriamente y guardadas solo en `app/keystore/upload-keystore.properties` (ignorado por Git).
- `./gradlew assembleDebug` sigue funcionando después de añadir la firma de release.
- APK universal generado y verificado: `app/outputs/universal.apk` (firmado con el mismo certificado `upload` que el AAB; probado e iniciado correctamente en el emulador).

---

# Agente: firmar una app Android y generar un AAB

Instrucción para un asistente de IA. Cópiala en tu agente (`AGENTS.md`, `CLAUDE.md`, etc.) o pégala en la conversación cuando quieras firmar una app. **No inventes datos: si faltan, pregunta.**

## Objetivo

Generar `app/build/outputs/bundle/release/app-release.aab`, firmado con una `upload key`, y dejar constancia verificable de la firma. Opcionalmente generar un APK universal para probar en un dispositivo.

## 0. ¿Es para ti (perfil por defecto)?

Antes de ejecutar nada, pregunta una sola vez:

> ¿Este proyecto es para ti (Claudio Rojas / AppFirmada) o es para otra persona/app?

### Si responde que sí

Usa estos valores sin volver a preguntar:

| Variable | Valor por defecto |
| --- | --- |
| nombre | Claudio Rojas |
| email | claudio.dcv@gmail.com |
| telefono (solo dígitos, sin `+`) | 56932270562 |
| ciudad (L) | Santiago |
| region (ST) | Santiago |
| pais (C) | CL |
| organizacion (O) | Claudio Rojas |
| unidad (OU) | AppFirmada |
| applicationId | com.viajando.appfirmada |
| alias | upload |
| keystore | app/keystore/upload-keystore.jks |

DN resultante: `CN=Claudio Rojas, OU=AppFirmada, O=Claudio Rojas, L=Santiago, ST=Santiago, C=CL, EMAILADDRESS=claudio.dcv@gmail.com, OID.2.5.4.20="+56932270562"`

### Si responde que no, o hay duda

Entra en **modo entrevista (sección 1)**. No asumas ningún dato del perfil anterior.

## 1. Modo entrevista

Pregunta solo lo que haga falta. Puedes hacer todas las preguntas en un bloque, pero no continúes hasta tener respuestas.

### Datos del titular del certificado

- Nombre y apellido (va en `CN`).
- Correo electrónico (`EMAILADDRESS`).
- Teléfono con código de país. Guárdalo sin el `+` en la variable `telefono` (el `+` se añade escapado en el comando).
- Ciudad (`L`), región/estado (`ST`) y país (`C`, dos letras; por ejemplo `CL`).
- Organización (`O`) y unidad (`OU`). Si no hay, usar el nombre para `O` y `Desarrollo` para `OU`, o permitir omitirlos.

### Datos de la app y de la clave

- Nombre de la app y `applicationId` (léelo de `app/build.gradle.kts`; si no coincide con lo que dice el usuario, confirma cuál usar).
- ¿La app ya está publicada en Google Play?
  - **Sí**: no generes una clave nueva. Pide la ruta del keystore existente, el alias y las contraseñas. Mejor: pide al usuario que coloque él mismo `app/keystore/upload-keystore.properties` y tú solo léelo. Detente si no están: regenerar la clave rompería las actualizaciones.
  - **No**: genera una clave nueva.
- ¿Contraseñas aleatorias o proporcionadas por el usuario? Por defecto, aleatorias con `openssl rand -base64 24`.
- Alias del keystore (por defecto `upload`).
- Ruta del keystore (por defecto `app/keystore/upload-keystore.jks`).
- Vigencia en días (por defecto `10000`) y algoritmo (por defecto `RSA 2048`).
- ¿Generar también APK universal para prueba? Por defecto, sí.

### Confirmación obligatoria

Muestra un resumen y pide confirmación explícita antes de tocar archivos:

```text
Titular:      CN=<nombre>, L=<ciudad>, ST=<region>, C=<pais>
Contacto:     <email> / +<telefono>
App:          <applicationId>
Clave:        <nueva | existente> en <keystore>, alias <alias>
Salidas:      app-release.aab [+ universal.apk]
¿Confirmas? (sí/no)
```

Si no confirma, no ejecutes nada.

## 2. Procedimiento automático

Trabaja desde la raíz del proyecto Android. Usa siempre `./gradlew`.

### Paso A — Comprobar entorno

```bash
java -version
adb devices
ls app/build.gradle.kts
```

Si falta la plataforma del SDK indicada en `compileSdk`, instálala antes con `sdkmanager` o avisa al usuario.

### Paso B — Generar el keystore (solo si es clave nueva)

```bash
mkdir -p app/keystore
export STORE_PASS="$(openssl rand -base64 24)"   # o el valor dado por el usuario
export KEY_PASS="$(openssl rand -base64 24)"

keytool -genkeypair -v \
  -keystore "{{keystore}}" \
  -storetype JKS \
  -alias "{{alias}}" \
  -keyalg RSA -keysize 2048 -validity {{validez}} \
  -storepass "$STORE_PASS" -keypass "$KEY_PASS" \
  -dname "CN={{nombre}}, OU={{unidad}}, O={{organizacion}}, L={{ciudad}}, ST={{region}}, C={{pais}}, EMAILADDRESS={{email}}, OID.2.5.4.20=\+{{telefono}}"
```

Reglas:
- `-storetype JKS` es obligatorio si se quieren contraseñas distintas. Con `PKCS12`, `keytool` ignora `-keypass` y avisa.
- El `+` del teléfono se escribe como `\+`; si el usuario no da teléfono, omite todo el fragmento `, OID.2.5.4.20=...`.
- Nunca imprimas `$STORE_PASS` ni `$KEY_PASS` en la salida ni en logs.

### Paso C — Credenciales y `.gitignore`

```bash
cat > app/keystore/upload-keystore.properties <<EOF
storeFile={{ruta_relativa_al_keystore_desde_app}}
storePassword=$STORE_PASS
keyAlias={{alias}}
keyPassword=$KEY_PASS
EOF
```

Asegúrate de que `.gitignore` contenga:

```gitignore
/app/keystore/*.jks
/app/keystore/*.properties
```

La ruta `storeFile` es relativa al módulo `app`, por ejemplo `keystore/upload-keystore.jks`.

### Paso D — Configurar Gradle

Añade a `app/build.gradle.kts`:

```kotlin
import java.util.Properties

android {
    val keystorePropertiesFile = file("keystore/upload-keystore.properties")
    val keystoreProperties = Properties()
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
    }

    signingConfigs {
        create("upload") {
            storeFile = file(
                keystoreProperties.getProperty("storeFile", "keystore/upload-keystore.jks")
            )
            storePassword = keystoreProperties.getProperty("storePassword", "")
            keyAlias = keystoreProperties.getProperty("keyAlias", "upload")
            keyPassword = keystoreProperties.getProperty("keyPassword", "")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("upload")
            // conservar optimization / minify existentes
        }
    }
}
```

No reemplaces la configuración existente: solo añade lo nuevo.

### Paso E — Build y verificación

```bash
./gradlew bundleRelease

jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
keytool -list -v -keystore "{{keystore}}" -alias "{{alias}}" \
  -storepass "$STORE_PASS"
keytool -printcert -jarfile app/build/outputs/bundle/release/app-release.aab
```

Comprueba:
- `BUILD SUCCESSFUL`.
- `jar verified`.
- Que las líneas `SHA256:` del keystore y del AAB sean idénticas. `jarsigner` no imprime la huella: usa `keytool -printcert -jarfile` para eso.

### Paso F — APK universal (si se pidió)

```bash
java -jar bundletool.jar build-apks \
  --bundle=app/build/outputs/bundle/release/app-release.aab \
  --output=appfirmada.apks --mode=universal \
  --ks="{{keystore}}" \
  --ks-pass=pass:"$STORE_PASS" \
  --ks-key-alias="{{alias}}" \
  --key-pass=pass:"$KEY_PASS"

unzip -o -j appfirmada.apks universal.apk -d app/outputs
adb install -r app/outputs/universal.apk
```

Si no está `bundletool.jar`, descárgalo de https://github.com/google/bundletool/releases (se usó 1.18.3).

### Paso G — No romper el debug

```bash
./gradlew assembleDebug
```

### Paso H — Actualizar documentación

Si el titular cambió respecto al perfil por defecto, actualiza `GUIA_FIRMADO_AAB.md` con los nuevos datos del certificado y la nueva huella. No dejes datos de Claudio en una app de otra persona.

## 3. Reglas de seguridad (no negociables)

- Nunca muestres contraseñas en la respuesta, en `echo`, en `--info` ni en capturas. Solo guárdalas en `app/keystore/upload-keystore.properties`.
- Si la app ya está publicada, exige el keystore existente. No generes uno nuevo aunque el usuario insista sin entender el riesgo; explica que bloquearía las actualizaciones.
- Haz una copia de seguridad de `app/keystore/` y recuérdalo al usuario.
- Verifica que los secretos estén en `.gitignore` antes de terminar.
- Usa `./gradlew`, no un Gradle global.
- Si el titular no es el usuario dueño del proyecto, pregunta; no reutilices el perfil por defecto "por conveniencia".
- Al terminar, reporta la huella SHA-256 y el DN del certificado, nunca las contraseñas.

## 4. Fallos conocidos y corrección

| Síntoma | Corrección |
| --- | --- |
| `Different store and key passwords not supported` | Añadir `-storetype JKS` y regenerar. |
| `jarsigner` no muestra SHA-256 | Usar `keytool -printcert -jarfile <aab>`. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Desinstalar la versión con otra firma antes de instalar. |
| `compileSdk` no instalado | Instalar la plataforma con `sdkmanager "platforms;android-XX"`. |
| `configuration cache` viejo | Gradle lo invalida al cambiar `build.gradle.kts` o el `.properties`. |
| El AAB no se instala en el móvil | Es normal: convertirlo con `bundletool --mode=universal`. |

## 5. Salida esperada del agente

Al terminar, responde con algo como:

```text
Firmado ✅
- AAB: app/build/outputs/bundle/release/app-release.aab
- Universal APK: app/outputs/universal.apk (si aplica)
- Titular: CN=..., L=..., ST=..., C=..., EMAILADDRESS=...
- SHA-256: ...
- Verificación: jar verified + huellas coincidentes
- Debug: BUILD SUCCESSFUL
- Secretos: en app/keystore/ y excluidos por .gitignore
Recordatorio: guarda una copia del keystore y las contraseñas.
```
