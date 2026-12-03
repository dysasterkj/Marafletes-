# MF · MARAFLETES.CL — guía para revisar y mejorar la app

App Android para organizar los servicios del día (fletes, mudanzas y envíos): plan del día, dictado por voz,
GPS y navegación, recordatorios, historial, asistencia y gastos (pestaña **Turno**), sincronización con el
equipo y actualización automática desde la misma app.

- **Paquete:** `cl.marafletes.pendientes`
- **Versión actual:** 2.10 (versionCode 22)
- **Lenguaje:** Java (parte nativa) + HTML/CSS/JavaScript (toda la interfaz)
- **minSdk** 26 · **targetSdk/compileSdk** 35 · sin librerías externas

## Qué hay en cada carpeta

| Ruta | Qué es |
|---|---|
| `app/src/main/assets/index.html` | **Toda la interfaz y la lógica** (servicios, Turno, colación, ajustes, sincronización). Aquí se hace casi todo cambio. |
| `app/src/main/java/cl/marafletes/pendientes/` | Parte nativa en Java (ver tabla de abajo). |
| `app/src/main/res/` | Íconos, widget, atajos y textos de Android. |
| `web/` | La misma app como página web (PWA) para el jefe. Su `index.html` debe ser igual al de `assets/`. |
| `.github/workflows/compilar.yml` | Compila el APK en GitHub y publica la actualización. |
| `app/firma-mf.keystore` | Llave con la que se firma la app (ver advertencias). |

### Archivos Java

| Archivo | Para qué sirve |
|---|---|
| `MainActivity.java` | Abre la interfaz (WebView) y expone el puente `MFNative` al JavaScript: GPS, voz, alarmas, WhatsApp, fotos, permisos. |
| `Actualizador.java` | Revisa los Releases de GitHub y descarga e instala la versión nueva dentro de la app. |
| `AvisoReceiver.java` | Alarmas y recordatorios aunque la app esté cerrada. |
| `SyncService.java` / `SyncReceiver.java` | Sincronización en vivo con el equipo (canal de ntfy.sh). |
| `ArranqueReceiver.java` | Reprograma alarmas al reiniciar el teléfono. |
| `MFWidget.java` | Widget de la pantalla de inicio. |

## Cómo probarla

**Rápido, sin Android Studio:** abre `app/src/main/assets/index.html` en Chrome y activa la vista de celular
(F12 → ícono de teléfono). Funciona casi todo; lo nativo (alarmas, GPS en segundo plano, widget, actualizador)
solo funciona en el teléfono.

**En Android Studio:**
1. File → Open → elige esta carpeta (la que tiene `settings.gradle.kts`).
2. Espera que sincronice (descarga Gradle 8.11.1 la primera vez). Usa **JDK 17**.
3. Run ▶ para instalar en un teléfono por USB, o Build → Build APK(s).

**Por línea de comandos:** `./gradlew :app:assembleRelease` (en Windows: `gradlew.bat :app:assembleRelease`).
El APK queda en `app/build/outputs/apk/release/`.

## ⚠️ Importante antes de cambiar cosas

- **No cambies** `applicationId`, ni la llave `firma-mf.keystore`, ni sus claves en `app/build.gradle.kts`.
  Si cambian, la app ya no se puede actualizar encima y **se pierden los servicios guardados** en el teléfono.
- Los datos de cada usuario viven en el teléfono (localStorage del WebView). Si cambias su formato
  (por ejemplo `mf_servicios_v1` o `mf_registros_v1`), conserva compatibilidad con los datos viejos.
- Si editas `assets/index.html`, copia el mismo archivo a `web/index.html`.
- **No subas versiones al repo de GitHub sin avisar:** cada cambio que llega a `main` compila y se ofrece
  como actualización a todos los teléfonos con MF. Lo ideal es mandar los cambios a Kelvin para revisarlos.

## Cómo llega una actualización a los teléfonos

1. Se sube un cambio a la rama `main` del repo `dysasterkj/Marafletes-`.
2. GitHub Actions compila el APK y publica un Release (`c<versionCode>`), con el mensaje del cambio como notas.
3. Al abrir MF (o en Ajustes → "Buscar actualización") aparece "Actualización disponible" → Actualizar.

La versión sube sola en cada compilación de GitHub (`versionCode = 18 + número de compilación`).
