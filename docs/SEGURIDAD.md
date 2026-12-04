# Seguridad de XYNTRA

Tres herramientas, antes de cada versión:

| Herramienta | Qué revisa | Estado |
|---|---|---|
| **MobSF** | La app (APK): permisos, componentes, datos, conexiones, secretos | ✅ Hecho (v1.3.0) |
| **Gitleaks** | Contraseñas o llaves filtradas en las carpetas y en GitHub | ⏳ Pendiente |
| **OWASP Dependency-Check** | Librerías con vulnerabilidades conocidas (CVE) | ⏳ Pendiente |

**Metas:** 0 problemas *High* en MobSF sin explicación · 0 secretos en Gitleaks ·
0 librerías con CVE alta/crítica en Dependency-Check.

---

## MobSF — 2 dic 2026, versión 1.3.0 (code 4)

**Resultado:** 58/100 · **0 High** · 13 Warning · 2 Info · 1 Secure.
Ninguna brecha real. Se corrigieron 3 cosas y el resto queda aceptado (abajo, por qué).

### Corregido
| Aviso | Qué se hizo |
|---|---|
| `allowBackup=true` | Ahora `false`: nadie puede sacar ni modificar los datos con `adb backup` ni desde la copia de Google. El paso de datos al cambiar de teléfono (Android 12+) sigue funcionando. La compra (`premium.xml`) y los tiempos de anuncios (`ads.xml`) nunca viajan: Premium se recupera desde Google Play. |
| Sin configuración de red | Nuevo `network_security_config.xml`: prohíbe HTTP sin cifrar. Solo la versión de prueba confía en certificados del usuario (para revisar el tráfico con HTTP Toolkit/Burp/ZAP). |
| La app escribe logs | R8 elimina `Log.v/d/i` en la versión de Play. Ningún log tuvo datos sensibles. |

### Aceptado (no es una brecha)
| Aviso | Por qué se acepta |
|---|---|
| minSdk 26 (Android 8) | Decisión de alcance: subirlo a 29 deja fuera a usuarios con Android 8 y 9. La app no guarda datos sensibles que dependan de parches del sistema. |
| `SystemJobService`, `DiagnosticsReceiver`, `ProfileInstallReceiver` exportados | Son de librerías de Android (WorkManager, ProfileInstaller) y están protegidos por permisos de sistema (`BIND_JOB_SERVICE`, `DUMP`) que ninguna app normal puede obtener. |
| `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Permiso que AndroidX crea solo para proteger receptores internos. Normal. |
| Permisos "peligrosos" | Ubicación (Android lo exige para ver el nombre del WiFi y las redes cercanas), cámara (mapa de calor con realidad aumentada, se pide solo al usarlo), notificaciones (alertas). La ubicación no se usa ni se guarda. |
| Permisos de publicidad (AD_ID, ADSERVICES) | Los agrega AdMob. Declarados en Play Console (ID de publicidad y Seguridad de los datos). |
| IP Address disclosure | Son IPs públicas fijas (DNS 1.1.1.1 / 8.8.8.8 para el diagnóstico) y rangos de red local. No son secretos. |
| SQL con consultas directas | Revisado: todas las consultas usan parámetros (`?`), ninguna arma el SQL con texto del usuario. No hay inyección posible. La base guarda el inventario de la red, en el almacenamiento privado de la app. |
| "Hardcoded sensitive information" | IDs de AdMob (son públicos por diseño), nombres de preferencias y la **huella** PBKDF2 del código de revisión (no el código). No hay contraseñas ni llaves. |
| MD5 / SHA-1 / Random inseguro | Están en librerías de Google (paquetes ofuscados), no en el código de XYNTRA, y no se usan para proteger datos. |
| Portapapeles | Solo se copia la IP de un equipo, nunca contraseñas. |
| APKiD "Anti-VM" y "Resources Confusion" | Anti-VM viene de AdMob/Play Services (detectan emuladores para evitar fraude de anuncios). Resources Confusion es la reducción de recursos de R8. Normal. |
| Librerías nativas (RPATH, símbolos) | Son de ARCore y AndroidX, compiladas por Google. |
| Firma solo v2 | Correcto para minSdk 26 (v1 solo hace falta en Android 6 o anterior). |
| Tracker: Google AdMob | Declarado en la política de privacidad y en Play Console. |

### Segunda pasada (v1.3.0) — corregido
- **"Base config is configured to trust system certificates"**: se quitó `<trust-anchors>` de `base-config`. El comportamiento es el mismo (Android confía solo en los certificados del sistema), pero ya no queda declarado de forma explícita.
- **DiagnosticsReceiver (WorkManager)** y **ProfileInstallReceiver**: se quitan del manifiesto con `tools:node="remove"`. Solo sirven para depurar con adb.
- **SystemJobService** se mantiene: Android lo necesita para los escaneos automáticos y solo el sistema puede llamarlo (`BIND_JOB_SERVICE`).
- **minSdk 26** se mantiene: subirlo a 29 deja fuera a los teléfonos con Android 8 y 9, que todavía son comunes en Latinoamérica.
- **Tracker (Google AdMob)**: es la publicidad. Está declarado en la política de privacidad y en Seguridad de los datos.
- **IP Address disclosure**: es una app de escaneo de red, así que contiene IPs a propósito: rangos privados (192.168.x.x) y DNS públicos para las pruebas (8.8.8.8, 1.1.1.1). No son datos de nadie.

### "Possible hardcoded secrets" (67) — revisados uno por uno
| Qué es | Cuántos | Veredicto |
|---|---|---|
| Certificados públicos de Google/Android (hex que empieza con `3082…`) | 3 | Públicos. Play Services los usa para verificar la firma de Google. |
| Huellas SHA-256 / SHA-384 en Base64 (`…=`) | ~45 | "Pines" de certificados de librerías de Google para conexiones seguras. Públicos. |
| `258EAFA5-E914-47DA-95CA-C5AB0DC85B11` | 1 | Constante del estándar WebSocket (RFC 6455), usada por la prueba de velocidad. |
| Constantes hex cortas (`1cbd31…`, `B3EEAB…`, `8081…9f`, etc.) y `a-95ed…`, `f8L7o2…` | ~17 | De AdMob / Play Services / ARCore. No están en el código de XYNTRA. |
| `8b471e7d…` (64 hex) | 1 | **De XYNTRA**: es la **huella** PBKDF2 (60 000 iteraciones) del código de revisión, no el código. Adivinar el código a partir de la huella no es práctico, y solo daría 30 días de Premium en un teléfono. Igual se cambia el código en cada versión. |

**Resultado: ninguna contraseña, llave ni token real.**

### Limitaciones conocidas (por diseño)
- **Premium se verifica solo en el teléfono** (no hay servidor). Alguien con herramientas
  avanzadas podría forzarlo en *su propio* celular; no afecta a otros usuarios ni expone datos.
- **"http://" al router** solo se abre en el navegador; los routers de casa no tienen HTTPS.
- **El inventario de la red** (IPs, nombres, planos) se guarda sin cifrar en el almacenamiento
  privado de la app: solo la app puede leerlo (y ya no sale en copias de seguridad).

---

## Cómo repetir el análisis
1. Docker Desktop abierto ("Engine running").
2. PowerShell: `docker run -it --rm -p 8000:8000 opensecurity/mobile-security-framework-mobsf:latest`
3. Android Studio › Build › Generate Signed App Bundle / APK › **APK** › release.
4. Navegador: http://localhost:8000 (mobsf / mobsf) › arrastrar `app\release\app-release.apk`.
5. Comparar con esta tabla: lo nuevo que aparezca hay que revisarlo.

---

## Herramienta 2: Gitleaks (2 dic 2026)
Gitleaks 8.21.2 revisó **todo el historial** de los dos repositorios (los dos son públicos en GitHub).

| Repositorio | Commits | Resultado |
|---|---|---|
| Sitio (`Politicas-de-XYNTRA`) | 7 | ✅ no leaks found |
| Proyecto (`Proyecto-Escaneo-de-Redes-para-M-bil`) | 24 | ✅ no leaks found |

Revisión manual:
- Nunca se subió un `.jks`, `.keystore`, `keystore.properties` ni `local.properties`.
- La llave de firma está en `H:\Politicas de Privacidad\XYNTRA - Llave\Llaves XYNTRA`, **fuera** de los dos repositorios.
- `gradle.properties` sí se sube, pero solo tiene los IDs de AdMob, que son públicos (van dentro del APK).
- **Corregido:** la huella del código de revisión pasó de `gradle.properties` a **`secrets.properties`** (ignorado por git). Nunca llegó a subirse.
- En la carpeta, 2 avisos en `.idea/workspace.xml`: son IDs de pestañas de Android Studio (falso positivo), y `.idea/` no se sube.

Para repetir (con Docker):
```
docker run --rm -v "H:\Android\Proyecto Escaneo de Redes:/repo" zricethezav/gitleaks:latest git /repo -v
```

---

## Herramienta 3: OWASP Dependency-Check 13.0.0 (2 dic 2026)
Revisa las librerías que van dentro de la app (`releaseRuntimeClasspath`): **230 librerías**, 14 con avisos.

| Librería | Avisos | Veredicto |
|---|---|---|
| `guava 31.1-android` (la trae Play Services) | CVE-2023-2976, CVE-2020-8908 | **Real → corregido**: se fuerza Guava 33.4.8-android |
| `kotlin-stdlib-jdk7/jdk8 1.9.10` | CVE-2020-29582 | Corregido en Kotlin 1.4.21, así que no aplicaba. Igual se alinean a 2.2.10 con `kotlin-bom` |
| `androidx.sqlite` / `sqlite-framework 2.4.0` | ~37 CVE de SQLite | **Falso positivo**: es solo una capa Java; el SQLite real es el del teléfono y lo actualiza Android |
| `androidx.browser 1.8.0` | CVE-2008-7298 | **Falso positivo**: es del navegador viejo de Android (2008) |
| `play-services-appset`, `play-services-measurement-sdk-api` | CVE-2008-3891, CVE-2008-0986 | **Falso positivo**: son de Google Apps SAML y del SDK de Android anterior a la versión 1.0 |
| `kotlin-stdlib 2.2.10` | CVE-2026-53914 | Afecta la caché del **compilador** (la PC), no la app. Pendiente: Kotlin 2.4.20+ junto con la actualización del AGP |

Los falsos positivos están en `config/dependency-check-suppressions.xml`, cada uno con su explicación.

Para repetir: `.\gradlew :app:dependencyCheckAnalyze` (la llave NVD va en `secrets.properties`).
