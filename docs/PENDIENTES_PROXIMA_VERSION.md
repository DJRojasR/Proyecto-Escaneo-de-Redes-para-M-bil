# XYNTRA – Pendientes

Actualizado: 2 dic 2026. (La lista anterior quedó en `PENDIENTES_anterior_2dic.md`.)

---

## 1. Para terminar la versión 4 (1.3.0) — antes de subirla

### Compilar y probar en el celular
- [ ] Volver a correr `.\gradlew :app:dependencyCheckAnalyze` → debe salir sin avisos (confirma Guava 33.4.8).
- [ ] Generar el APK release, instalarlo y probar:
  - [ ] Campana de **Vigilancia** arriba en Inicio (gris apagada / azul encendida).
  - [ ] **Analizador de canales** en 2,4 y 5 GHz (también sin permiso y con la ubicación apagada).
  - [ ] **Revisión de tu red** (pestañas Seguridad y Conexión).
  - [ ] Editar fabricante y MAC de un equipo.
  - [ ] Anuncios: herramienta gratis → anuncio → 10 min; herramienta Premium → video → 15 min.
  - [ ] Compra de prueba (mensual y anual) con una cuenta de "license tester".
  - [ ] El **código de revisión** sigue funcionando (ahora se lee de `secrets.properties`).
- [ ] Pasar ese APK por **MobSF** otra vez → deberían ser 10 avisos medios (antes 13).

### AdMob
- [ ] Crear el bloque **Bonificado (Rewarded)** y poner su ID en `gradle.properties`:
      `ADMOB_REWARDED_ID=ca-app-pub-.../...` (sin esto, las Premium usan el anuncio normal).

### Play Console
- [ ] **Monetiza › Suscripciones**: crear `xyntra_premium` con planes base `mensual` (US$2) y `anual` (US$10).
- [ ] Agregar los **license testers** (para probar compras sin pagar).
- [ ] **Ficha de la tienda**: subir ícono 512, gráfico 1024×500 y capturas `docs\play\capturas_v3` (ES y EN);
      pegar las descripciones nuevas de `docs\play`.
- [ ] **Detalles de acceso**: código de revisión nuevo + mencionar "Revisión de tu red".
- [ ] Generar el `.aab` firmado (versionCode 4) y subirlo a **Prueba cerrada** con notas `<es-419>` y `<en-US>`.

### Copias de seguridad (tú)
- [ ] Copiar `secrets.properties` a `Llaves XYNTRA` junto a la llave de firma.

---

## 2. Producción (≈ 9 de diciembre)
- [ ] Cumplir los 14 días con 12 testers activos → pedir acceso a **Producción**.
- [ ] Al publicar: vincular la app en **AdMob** (Apps › XYNTRA › Agregar tienda).

---

## 3. Próxima versión (5) — después de publicar en producción

### Mantenimiento y seguridad
- [ ] Actualizar el plugin de Android (**AGP**) y **Kotlin a 2.4.20+** (CVE-2026-53914, solo afecta la compilación).
- [ ] **Símbolos de depuración nativos**: `ndk { debugSymbolLevel = "SYMBOL_TABLE" }` en `release`.
- [ ] Revisar **borde a borde** en un teléfono con Android 15 o 16.
- [ ] Revisar **Android vitals** en Play Console (fallos y ANR de usuarios reales).

### Ideas de funciones
- [ ] **Pedir calificación** dentro de la app (In-App Review de Google), después de varios escaneos.
- [ ] **Wake-on-LAN**: encender una PC de la red desde el celular.
- [ ] **Copia de seguridad** de nombres, planos y redes (exportar/importar un archivo).

---

## En cada actualización
- [ ] Subir `versionCode` (+1) y `versionName`.
- [ ] Pedirle a Claude un **código de revisión nuevo** (se guarda en `secrets.properties`).
- [ ] Correr las 3 herramientas de seguridad (ver `docs/SEGURIDAD.md`): MobSF, Gitleaks, Dependency-Check.
- [ ] Firmar con la misma llave (`Llaves XYNTRA`).
- [ ] Notas de la versión en `<es-419>` y `<en-US>`.

## Más adelante (no urgente)
- [ ] Cuando haya ingresos: sacar RUC y revisar con un contador (IGV / "Información fiscal" en pagos).
