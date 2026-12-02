package cl.marafletes.pendientes;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Actualización dentro de la app, usando los "Releases" de GitHub.
 *
 * Cada compilación en GitHub Actions publica un release con tag "c<versionCode>" y el APK adjunto.
 * Al abrir la app (máx. cada 3 h) o al tocar "Buscar actualización" en Ajustes, se consulta el último
 * release; si su versionCode es mayor que el instalado, se ofrece descargar e instalar ahí mismo.
 * Como el APK se firma siempre con la misma llave, se instala encima sin borrar los datos.
 */
public class Actualizador {
    // Repo de GitHub de esta app (dueño/nombre).
    static final String REPO = "dysasterkj/Marafletes-";
    private static final long CADA = 3 * 60 * 60 * 1000L;

    private final Activity act;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean ocupado = false;

    Actualizador(Activity act) { this.act = act; }

    private SharedPreferences prefs() { return act.getSharedPreferences("actualizador", 0); }

    /** Revisión silenciosa al abrir la app. */
    void revisarAlAbrir() {
        long ultima = prefs().getLong("ultima", 0);
        if (System.currentTimeMillis() - ultima < CADA) return;
        revisar(false);
    }

    /** manual=true: muestra mensaje aunque no haya nada nuevo. */
    void revisar(final boolean manual) {
        if (ocupado) return;
        ocupado = true;
        if (manual) toast("Buscando actualización…");
        new Thread(() -> {
            try {
                JSONObject rel = new JSONObject(leer("https://api.github.com/repos/" + REPO + "/releases/latest"));
                prefs().edit().putLong("ultima", System.currentTimeMillis()).apply();
                String tag = rel.optString("tag_name", "");
                int codigo = 0;
                try { codigo = Integer.parseInt(tag.replaceAll("[^0-9]", "")); } catch (Exception ignored) { }
                String apk = null;
                JSONArray assets = rel.optJSONArray("assets");
                for (int i = 0; assets != null && i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name").endsWith(".apk")) { apk = a.optString("browser_download_url"); break; }
                }
                final int nuevo = codigo;
                final String url = apk;
                final String nombre = rel.optString("name", tag);
                final String notas = rel.optString("body", "").replaceAll("(?m)^(Co-Authored-By|Claude-Session|Signed-off-by):.*$", "").trim();
                h.post(() -> {
                    ocupado = false;
                    if (url != null && nuevo > versionActual()) ofrecer(nombre, notas, url);
                    else if (manual) toast("Ya tienes la última versión (" + nombreActual() + ")");
                });
            } catch (Exception e) {
                h.post(() -> { ocupado = false; if (manual) toast("No se pudo revisar: sin internet o GitHub no responde"); });
            }
        }).start();
    }

    private void ofrecer(String nombre, String notas, String url) {
        if (act.isFinishing()) return;
        String msg = "Hay una nueva versión: " + nombre + "\n(tienes " + nombreActual() + ")";
        if (!notas.isEmpty()) msg += "\n\n" + (notas.length() > 600 ? notas.substring(0, 600) + "…" : notas);
        msg += "\n\nTus servicios y ajustes se mantienen.";
        new AlertDialog.Builder(act)
                .setTitle("🚀 Actualización disponible")
                .setMessage(msg)
                .setPositiveButton("Actualizar", (d, w) -> descargar(url))
                .setNegativeButton("Más tarde", null)
                .show();
    }

    private void descargar(final String url) {
        // Android exige permiso para "instalar apps desconocidas" desde esta app.
        if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(act)
                    .setTitle("Falta un permiso")
                    .setMessage("Activa \"Permitir de esta fuente\" para que MF pueda instalar su actualización. Luego vuelve y toca Actualizar otra vez.")
                    .setPositiveButton("Abrir ajustes", (d, w) -> {
                        try {
                            act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + act.getPackageName())));
                        } catch (Exception ignored) { }
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
            return;
        }
        toast("Descargando actualización…");
        new Thread(() -> {
            PackageInstaller.Session sesion = null;
            try {
                PackageInstaller pi = act.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                p.setAppPackageName(act.getPackageName());
                int id = pi.createSession(p);
                sesion = pi.openSession(id);
                HttpURLConnection con = abrir(url);
                long total = con.getContentLengthLong();
                try (InputStream in = con.getInputStream(); OutputStream out = sesion.openWrite("app.apk", 0, total)) {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    sesion.fsync(out);
                } finally { con.disconnect(); }
                Intent i = new Intent(act, Resultado.class);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                PendingIntent cb = PendingIntent.getBroadcast(act, 4242, i, flags);
                sesion.commit(cb.getIntentSender());
                sesion.close();
            } catch (Exception e) {
                if (sesion != null) try { sesion.abandon(); } catch (Exception ignored) { }
                h.post(() -> toast("Falló la descarga. Intenta de nuevo con buena señal."));
            }
        }).start();
    }

    /** Recibe el estado de la instalación; si Android pide confirmación, abre la pantalla "¿Actualizar?". */
    public static class Resultado extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirmar = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirmar != null) {
                    confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try { c.startActivity(confirmar); } catch (Exception ignored) { }
                }
            } else if (st != PackageInstaller.STATUS_SUCCESS) {
                String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Toast.makeText(c, "No se instaló la actualización" + (m != null ? ": " + m : ""), Toast.LENGTH_LONG).show();
            }
        }
    }

    // ---------- utilidades ----------
    private int versionActual() {
        try { return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionCode; } catch (Exception e) { return 0; }
    }

    private String nombreActual() {
        try { return "v" + act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
    }

    private static HttpURLConnection abrir(String url) throws Exception {
        // GitHub redirige las descargas a otro servidor: se siguen las redirecciones a mano.
        for (int i = 0; i < 6; i++) {
            HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
            con.setInstanceFollowRedirects(false);
            con.setConnectTimeout(15000);
            con.setReadTimeout(30000);
            con.setRequestProperty("User-Agent", "MF-Android");
            con.setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream");
            int code = con.getResponseCode();
            if (code >= 300 && code < 400) {
                url = con.getHeaderField("Location");
                con.disconnect();
                continue;
            }
            if (code != 200) { con.disconnect(); throw new Exception("HTTP " + code); }
            return con;
        }
        throw new Exception("Demasiadas redirecciones");
    }

    private static String leer(String url) throws Exception {
        HttpURLConnection con = abrir(url);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(con.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
            return sb.toString();
        } finally { con.disconnect(); }
    }

    private void toast(String t) { Toast.makeText(act, t, Toast.LENGTH_SHORT).show(); }
}
