# MF · MARAFLETES.CL

App Android (WebView + Java) para el plan de trabajo de fletes, mudanzas y envíos.

- `app/src/main/assets/index.html` → toda la interfaz y la lógica de servicios.
- `app/src/main/java/...` → parte nativa (GPS, alarmas, sincronización, widget, actualizador).
- `web/` → versión web (PWA) para el jefe.

## Compilar y actualizar
Cada `push` a `main` compila el APK en GitHub Actions y publica un Release (`c<versionCode>`).
La app revisa los Releases al abrirse (y desde Ajustes → "Buscar actualización") y se instala encima
sin borrar datos, porque siempre se firma con `app/firma-mf.keystore` (la misma llave de Android Studio).
