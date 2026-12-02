package cl.marafletes.pendientes;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;

final class Alarmas {
    private static final String PREF = "mf_alarmas";
    private static final long VIGENCIA_GEO = 50400000;

    private Alarmas() {
    }

    static synchronized void sincronizar(Context c, String json) {
        synchronized (Alarmas.class) {
            SharedPreferences p = c.getSharedPreferences(PREF, 0);
            try {
                JSONObject viejo = new JSONObject(p.getString("estado", "{}"));
                JSONObject nuevo = new JSONObject(json);
                cancelar(c, viejo);
                registrar(c, nuevo);
                p.edit().putString("estado", json).apply();
            } catch (Exception e) {
            }
        }
    }

    static void reprogramar(Context c) {
        try {
            registrar(c, new JSONObject(c.getSharedPreferences(PREF, 0).getString("estado", "{}")));
        } catch (Exception e) {
        }
    }

    private static PendingIntent pi(Context c, String tipo, String k, String titulo, String cuerpo) {
        Intent i = new Intent(c, (Class<?>) AvisoReceiver.class).setData(Uri.parse("mf://" + tipo + "/" + Uri.encode(k))).putExtra("k", k).putExtra("ti", titulo).putExtra("c", cuerpo);
        int flags = ("geo".equals(tipo) ? 33554432 : 67108864) | 134217728;
        return PendingIntent.getBroadcast(c, 0, i, flags);
    }

    private static void registrar(Context c, JSONObject o) throws Exception {
        AlarmManager am;
        int n;
        int n2;
        AlarmManager am2 = (AlarmManager) c.getSystemService("alarm");
        long ahora = System.currentTimeMillis();
        JSONArray al = o.optJSONArray("alarmas");
        if (al != null) {
            int n3 = 0;
            while (n3 < al.length()) {
                JSONObject a = al.getJSONObject(n3);
                long t = a.getLong("t");
                if (t <= ahora) {
                    n2 = n3;
                } else {
                    n2 = n3;
                    PendingIntent p = pi(c, "alarma", a.getString("k"), a.optString("ti"), a.optString("c"));
                    if (Build.VERSION.SDK_INT < 31 || am2.canScheduleExactAlarms()) {
                        am2.setExactAndAllowWhileIdle(0, t, p);
                    } else {
                        am2.setAndAllowWhileIdle(0, t, p);
                    }
                }
                n3 = n2 + 1;
            }
        }
        JSONArray geo = o.optJSONArray("geo");
        if (geo != null && c.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") == 0) {
            LocationManager lm = (LocationManager) c.getSystemService("location");
            int n4 = 0;
            while (n4 < geo.length()) {
                JSONObject g = geo.getJSONObject(n4);
                try {
                    am = am2;
                    try {
                        n = n4;
                        try {
                            lm.addProximityAlert(g.getDouble("lat"), g.getDouble("lon"), (float) g.optDouble("r", 200.0d), VIGENCIA_GEO, pi(c, "geo", g.getString("k"), g.optString("ti"), g.optString("c")));
                        } catch (SecurityException e) {
                        }
                    } catch (SecurityException e2) {
                        n = n4;
                    }
                } catch (SecurityException e3) {
                    am = am2;
                    n = n4;
                }
                n4 = n + 1;
                am2 = am;
            }
        }
    }

    private static void cancelar(Context c, JSONObject o) throws Exception {
        AlarmManager am = (AlarmManager) c.getSystemService("alarm");
        JSONArray al = o.optJSONArray("alarmas");
        if (al != null) {
            for (int n = 0; n < al.length(); n++) {
                PendingIntent p = pi(c, "alarma", al.getJSONObject(n).getString("k"), "", "");
                am.cancel(p);
                p.cancel();
            }
        }
        JSONArray geo = o.optJSONArray("geo");
        if (geo != null) {
            LocationManager lm = (LocationManager) c.getSystemService("location");
            for (int n2 = 0; n2 < geo.length(); n2++) {
                PendingIntent p2 = pi(c, "geo", geo.getJSONObject(n2).getString("k"), "", "");
                try {
                    lm.removeProximityAlert(p2);
                } catch (Exception e) {
                }
                p2.cancel();
            }
        }
    }
}
