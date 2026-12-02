package cl.marafletes.pendientes;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.RemoteViews;

public class WidgetMF extends AppWidgetProvider {
    private static final String PREF = "mf_widget";

    @Override // android.appwidget.AppWidgetProvider
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) {
            m.updateAppWidget(id, vista(c));
        }
    }

    static void guardar(Context c, String titulo, String linea, String extra) {
        c.getSharedPreferences(PREF, 0).edit().putString("titulo", titulo).putString("linea", linea).putString("extra", extra).apply();
        refrescar(c);
    }

    static void refrescar(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, (Class<?>) WidgetMF.class));
        for (int id : ids) {
            m.updateAppWidget(id, vista(c));
        }
    }

    private static RemoteViews vista(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREF, 0);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_mf);
        v.setTextViewText(R.id.w_titulo, p.getString("titulo", "Sin pendientes"));
        v.setTextViewText(R.id.w_linea, p.getString("linea", "Toca el micrófono para dictar un servicio"));
        v.setTextViewText(R.id.w_extra, p.getString("extra", "MARAFLETES.CL"));
        v.setOnClickPendingIntent(R.id.w_mic, abrir(c, "voz", 1));
        v.setOnClickPendingIntent(R.id.w_info, abrir(c, "plan", 2));
        return v;
    }

    private static PendingIntent abrir(Context c, String accion, int rc) {
        Intent i = new Intent(c, (Class<?>) MainActivity.class).setData(Uri.parse("mf://accion/" + accion)).putExtra("accion", accion).addFlags(805306368);
        return PendingIntent.getActivity(c, rc, i, 201326592);
    }
}
