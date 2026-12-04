# XYNTRA – Pendientes para la próxima versión

Lista de cosas para hacer antes de subir la siguiente actualización a Google Play.

## Ya programado para la versión 3 (falta compilar y probar)

- [x] **Cámara (realidad aumentada)**: reintenta sola 2 veces si falla o queda en negro; recién ahí
      le muestra al usuario "Reintentar".
- [x] **Nombre de la red (SSID)**: en Android 12+ la app recibía el nombre tapado aunque tuviera
      permiso. Ahora lo lee de la forma correcta y, si falta el permiso, el permiso preciso o la
      ubicación está apagada, Inicio muestra un aviso con el botón que lo resuelve.
- [x] **Redes guardadas sin nombre**: al empezar a leer el nombre, sus datos pasan a la red con
      nombre (no aparece como "Red nueva" ni se pierde el historial).
- [x] **Vigilancia de la red en segundo plano**: ahora reconoce tu red aunque Android oculte el nombre.
- [x] **Política de privacidad**: actualizada (ubicación también para leer el nombre del WiFi).
      Subir `docs\sitio` a GitHub (GitKraken: Stage → Commit → Push).
- [x] **Exportar reporte (PDF/CSV)** ahora es gratis (con anuncio corto al abrir, como las demás).
- [x] **Alertas de cada equipo** ahora son gratis y se revisan al escanear a mano.
- [ ] Play Console: pegar las descripciones nuevas de `docs\play` (ES y EN) en la ficha.
- [ ] Play Console › Detalles de acceso: actualizar el texto (los reportes ya no son Premium) junto
      con el código de revisión nuevo.
- [ ] Probar en un teléfono con **Android 12 o superior**: que aparezca el nombre del WiFi.
- [ ] Probar la cámara AR en el teléfono donde fallaba a la primera.

## Nuevas herramientas Premium (programadas, falta probar)

- [x] **Vigilancia de la red** ahora es gratis (anuncio corto al abrir desde Herramientas).
- [x] **Mapa de red** (Premium): diagrama con Internet, el router al centro y cada equipo.
- [x] **Plano de tu casa** (Premium): paredes, puertas, ventanas, ambientes y equipos; varios pisos;
      las paredes también se ven en el mapa de calor y el router colocado se usa allí.
- [ ] Probar el plano: dibujar paredes, deshacer, borrar, cambiar tamaño y ver el mapa de calor.
- [ ] Probar el mapa de red con muchos equipos (acercar, alejar, tocar un equipo).
- [ ] Sacar 2 capturas nuevas (mapa de red y plano) para la ficha de Play Store.
- [x] Mapa de red: mover equipos y el router, retroceder/avanzar, líneas rectas o diagonales.
- [x] Plano: unir paredes en las puntas (L y T), mover/estirar paredes, borrar solo un tramo,
      zoom con dos dedos, deshacer junto al plano.

## Versión 4 (programado, falta compilar y probar)

- [x] Inicio: se ven todos los equipos conectados; el botón despliega solo los desconectados.
- [x] Detalle del equipo: el usuario puede escribir el fabricante/modelo y la MAC (base de datos v10).
- [x] **Revisión de tu red** (Premium): junta el Diagnóstico de conexión (antes gratis) y la
      Revisión de seguridad en una sola herramienta con pestañas Seguridad y Conexión.
- [x] **Analizador de canales WiFi** (gratis): redes vecinas, gráfico por canal y canal recomendado.
- [ ] Probar el analizador en 2,4 y 5 GHz (con ubicación apagada, sin permiso y con muchas redes).
- [x] Subido versionCode a 4 (versionName 1.3.0).
- [x] **Anuncios Premium:** herramientas Premium con video (15 min libres); si no hay video, anuncio normal;
      si no hay ninguno, entra sin tiempo libre. Invitación a Premium más rara (cada 6 anuncios).
- [x] **Planes:** suscripción `xyntra_premium` con planes base `mensual` (US$2) y `anual` (US$10). Sin "de por vida".
- [ ] AdMob: crear el bloque de anuncios **Bonificado (Rewarded)** y poner su ID en `gradle.properties`
      como `ADMOB_REWARDED_ID=ca-app-pub-.../...`.
- [ ] Play Console › Monetiza › Suscripciones: crear `xyntra_premium` con los planes `mensual` y `anual`.
- [ ] Probar: herramienta Premium sin Premium (video → 15 min → otro video al volver a entrar).
- [ ] Play Console: pegar las descripciones nuevas de `docs\play` (el diagnóstico ya no figura como gratis).
- [ ] Detalles de acceso: mencionar "Revisión de tu red" en lugar de "Revisión de seguridad".
- [ ] Ideas para después: analizador de canales WiFi, Wake-on-LAN, pedir calificación, Crashlytics, copia de seguridad.

## Avisos de Play Console (Prueba y lanza › Para tu próxima versión)

- [x] **androidx.fragment desactualizado (1.1.0)** — agregado fragment-ktx 1.8.9: viene dentro de otra librería (anuncios o ARCore).
      Agregar la versión nueva directamente en `app/build.gradle.kts`
      (`androidx.fragment:fragment-ktx` 1.8.x) para que reemplace a la vieja.
- [ ] **Pantalla de borde a borde (Android 15+)**: la app ya usa `enableEdgeToEdge`. Revisar en un
      teléfono con Android 15 o 16 que nada quede tapado por la barra de estado o la de navegación.
- [ ] **Símbolos de depuración (código nativo)**: activar
      `ndk { debugSymbolLevel = "SYMBOL_TABLE" }` en el bloque `release` para que Play muestre
      reportes de fallos más claros.

## En cada actualización

- [ ] Subir `versionCode` (+1) y `versionName` en `app/build.gradle.kts`.
      (Versión 3 ya preparada: versionCode 3, versionName 1.2.0. La próxima será 4.)
- [ ] Pedirle a Claude un **código de revisión nuevo** y actualizarlo en Play Console
      (Contenido de la app › Detalles de acceso).
- [ ] Generar el `.aab` firmado con la misma llave (`xyntra-upload.jks`).
- [ ] Escribir las notas de la versión en `<en-US>` y `<es-419>`.

## Más adelante (no urgente)

- [ ] Actualizar Android Gradle Plugin (AGP) con calma, después de publicar en producción.
- [ ] Retomar capturas de Play Store con la app en español.
- [ ] Cuando haya ingresos: sacar RUC y revisar con un contador; si quedas en un régimen con IGV,
      actualizar "Información fiscal" en el perfil de pagos.
- [ ] Al publicar en producción: vincular la app en AdMob (Apps › XYNTRA › Agregar tienda).

## Seguridad (después de publicar la v4)
- Actualizar el plugin de Android (AGP) y Kotlin a 2.4.20 o más (CVE-2026-53914, afecta solo la compilación).
- Volver a correr MobSF, Gitleaks y Dependency-Check antes de cada versión (ver docs/SEGURIDAD.md).
