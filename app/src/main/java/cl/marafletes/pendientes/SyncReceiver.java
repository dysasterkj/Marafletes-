package cl.marafletes.pendientes;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class SyncReceiver extends BroadcastReceiver {
    private static final long INTERVALO = 300000;
    static final String PREF = "mf_sync";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context c, Intent i) {
        final BroadcastReceiver.PendingResult pr = goAsync();
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { // from class: cl.marafletes.pendientes.SyncReceiver$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                SyncReceiver.lambda$onReceive$0(app, pr);
            }
        }).start();
    }

    static /* synthetic */ void lambda$onReceive$0(Context app, BroadcastReceiver.PendingResult pr) {
        try {
            revisar(app);
        } catch (Exception e) {
        } catch (Throwable th) {
            programar(app);
            SyncService.asegurar(app);
            pr.finish();
            throw th;
        }
        programar(app);
        SyncService.asegurar(app);
        pr.finish();
    }

    static void configurar(Context c, String canal, String dispositivo, boolean instantaneo, String nombre, String rol) {
        SharedPreferences p = c.getSharedPreferences(PREF, 0);
        if (!canal.equals(p.getString("canal", ""))) {
            p.edit().putString("desde", "").apply();
        }
        p.edit().putString("canal", canal).putString("dev", dispositivo).putBoolean("instantaneo", instantaneo).putString("nombre", nombre).putString("rol", rol).apply();
        programar(c);
        SyncService.asegurar(c);
    }

    static void programar(Context c) {
        String canal = c.getSharedPreferences(PREF, 0).getString("canal", "");
        AlarmManager am = (AlarmManager) c.getSystemService("alarm");
        PendingIntent pi = PendingIntent.getBroadcast(c, 77, new Intent(c, (Class<?>) SyncReceiver.class), 201326592);
        am.cancel(pi);
        if (canal.isEmpty()) {
            return;
        }
        am.setAndAllowWhileIdle(0, System.currentTimeMillis() + INTERVALO, pi);
    }

    static synchronized String tomarBandeja(Context c) {
        String b;
        synchronized (SyncReceiver.class) {
            SharedPreferences p = c.getSharedPreferences(PREF, 0);
            b = p.getString("bandeja", "[]");
            p.edit().putString("bandeja", "[]").apply();
        }
        return b;
    }

    private static void revisar(Context c) throws Exception {
        SharedPreferences p = c.getSharedPreferences(PREF, 0);
        String canal = p.getString("canal", "");
        String desde = p.getString("desde", "");
        if (canal.isEmpty()) {
            return;
        }
        if (desde.isEmpty()) {
            desde = "12h";
        }
        URL url = new URL("https://ntfy.sh/marafletes-" + canal + "/json?poll=1&since=" + URLEncoder.encode(desde, "UTF-8"));
        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setConnectTimeout(8000);
        con.setReadTimeout(8000);
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(con.getInputStream(), StandardCharsets.UTF_8));
            while (true) {
                try {
                    String linea = r.readLine();
                    if (linea == null) {
                        r.close();
                        return;
                    }
                    procesarLinea(c, linea);
                } finally {
                }
            }
        } finally {
            con.disconnect();
        }
    }

    static synchronized void procesarLinea(Context c, String linea) {
        try { procesarLinea0(c, linea); } catch (Exception e) { }
    }

    private static void procesarLinea0(Context c, String linea) throws Exception {
        synchronized (SyncReceiver.class) {
            if (linea != null) {
                if (!linea.trim().isEmpty()) {
                    JSONObject m = new JSONObject(linea);
                    if ("message".equals(m.optString("event"))) {
                        SharedPreferences p = c.getSharedPreferences(PREF, 0);
                        String id = m.optString("id");
                        String msg = m.optString("message");
                        p.edit().putString("desde", id).apply();
                        JSONArray vistos = new JSONArray(p.getString("vistos", "[]"));
                        for (int i = 0; i < vistos.length(); i++) {
                            if (id.equals(vistos.optString(i))) {
                                return;
                            }
                        }
                        vistos.put(id);
                        while (vistos.length() > 80) {
                            vistos.remove(0);
                        }
                        p.edit().putString("vistos", vistos.toString()).apply();
                        try {
                            JSONObject ev = new JSONObject(msg);
                            if (p.getString("dev", "").equals(ev.optString("dev"))) {
                                return;
                            }
                            JSONArray b = new JSONArray(p.getString("bandeja", "[]"));
                            b.put(new JSONObject().put("id", id).put("message", msg));
                            while (b.length() > 100) {
                                b.remove(0);
                            }
                            p.edit().putString("bandeja", b.toString()).apply();
                            if (MainActivity.enPrimerPlano) {
                                MainActivity.avisarPagina();
                            } else {
                                notificar(c, id, ev);
                            }
                        } catch (Exception e) {
                        }
                    }
                }
            }
        }
    }

    private static String norm(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim().toLowerCase(Locale.ROOT);
    }

    private static void notificar(Context c, String id, JSONObject ev) {
        String titulo;
        StringBuilder append;
        String str;
        SharedPreferences p = c.getSharedPreferences(PREF, 0);
        boolean jefe = "jefe".equals(p.getString("rol", "chofer"));
        String yo = norm(p.getString("nombre", ""));
        String de = ev.optString("de", "Tu compañero");
        String tipo = ev.optString("tipo");
        if ("nuevo".equals(tipo) || "editado".equals(tipo)) {
            JSONObject s = ev.optJSONObject("s");
            if (s == null) {
                return;
            }
            String chofer = s.optString("chofer", "");
            if (jefe || chofer.isEmpty() || norm(chofer).equals(yo)) {
                String det = (s.optString("cliente", "Servicio") + " · " + s.optString("fecha", "") + " " + s.optString("hora", "")).trim();
                if (jefe) {
                    if ("nuevo".equals(tipo)) {
                        append = new StringBuilder().append("📩 ").append(de);
                        str = " agregó un servicio";
                    } else {
                        append = new StringBuilder().append("✏️ ").append(de);
                        str = " actualizó un servicio";
                    }
                    titulo = append.append(str).toString();
                } else if (chofer.isEmpty()) {
                    titulo = "📩 " + de + " agregó un servicio para cualquier chofer";
                } else {
                    titulo = "📩 " + de + ("nuevo".equals(tipo) ? " te asignó un servicio" : " actualizó tu servicio");
                }
                Notifs.mostrar(c, "sync" + id, titulo, det + (jefe ? "" : "\nToca para agregarlo a tu plan."));
                return;
            }
            return;
        }
        if ("terminado".equals(tipo)) {
            Notifs.mostrar(c, "sync" + id, "✅ " + de + " terminó un servicio", ev.optString("resumen", "") + "\n¿Lo marcas como terminado también? Toca para responder.");
            return;
        }
        if ("lote".equals(tipo)) {
            JSONArray items = ev.optJSONArray("items");
            int n = items != null ? items.length() : 0;
            Notifs.mostrar(c, "synclote" + id, "🔄 " + de + " compartió " + n + " servicio(s)", "Abre la app para verlos: quedan en tu plan, en “Del equipo” o en el historial.");
        } else if ("conectado".equals(tipo)) {
            Notifs.mostrar(c, "sync" + id, "🔄 " + de + " se conectó", "Ahora pueden sincronizar sus servicios.");
        }
    }
}
