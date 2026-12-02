package cl.marafletes.pendientes;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;

final class Notifs {
    static final String CANAL = "mf_avisos";

    private Notifs() {
    }

    static void crearCanal(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CANAL) != null) {
            return;
        }
        NotificationChannel ch = new NotificationChannel(CANAL, "Recordatorios de servicios", 4);
        ch.setDescription("Avisos de llegada, inicio, término y siguiente servicio");
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 300, 150, 300});
        ch.setSound(RingtoneManager.getDefaultUri(2), new AudioAttributes.Builder().setUsage(10).build());
        nm.createNotificationChannel(ch);
    }

    static void mostrar(Context c, String tag, String titulo, String cuerpo) {
        crearCanal(c);
        Intent i = new Intent(c, (Class<?>) MainActivity.class).putExtra("accion", "plan").addFlags(805306368);
        PendingIntent pi = PendingIntent.getActivity(c, tag.hashCode(), i, 201326592);
        Notification n = new Notification.Builder(c, CANAL).setSmallIcon(R.drawable.ic_stat).setColor(-38144).setContentTitle(titulo).setContentText(cuerpo).setStyle(new Notification.BigTextStyle().bigText(cuerpo)).setCategory("reminder").setAutoCancel(true).setContentIntent(pi).build();
        try {
            ((NotificationManager) c.getSystemService(NotificationManager.class)).notify(tag.hashCode(), n);
        } catch (SecurityException e) {
        }
    }
}
