package cl.marafletes.pendientes;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class SyncService extends Service {
    private static final String CANAL_FIJO = "mf_sync_fijo";
    private static final int ID_NOTIF = 4242;
    private volatile boolean activo = false;
    private volatile HttpURLConnection con;
    private Thread hilo;

    static void asegurar(Context c) {
        boolean debe = false;
        SharedPreferences p = c.getSharedPreferences("mf_sync", 0);
        if (!p.getString("canal", "").isEmpty() && p.getBoolean("instantaneo", true)) {
            debe = true;
        }
        Intent i = new Intent(c, (Class<?>) SyncService.class);
        try {
            if (debe) {
                c.startForegroundService(i);
            } else {
                c.stopService(i);
            }
        } catch (Exception e) {
        }
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = (NotificationManager) getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CANAL_FIJO) == null) {
            NotificationChannel ch = new NotificationChannel(CANAL_FIJO, "Conexión con compañero", 1);
            ch.setDescription("Mantiene los avisos instantáneos con tu compañero");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        PendingIntent pi = PendingIntent.getActivity(this, 5, new Intent(this, (Class<?>) MainActivity.class), 201326592);
        Notification n = new Notification.Builder(this, CANAL_FIJO).setSmallIcon(R.drawable.ic_stat).setColor(-38144).setContentTitle("MF · Sincronización activa").setContentText("Recibirás al instante los servicios de tu compañero").setOngoing(true).setContentIntent(pi).build();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ID_NOTIF, n, 1073741824);
            } else {
                startForeground(ID_NOTIF, n);
            }
            if (this.hilo == null || !this.hilo.isAlive()) {
                this.activo = true;
                this.hilo = new Thread(new Runnable() { // from class: cl.marafletes.pendientes.SyncService$$ExternalSyntheticLambda0
                    @Override // java.lang.Runnable
                    public final void run() {
                        SyncService.this.escuchar();
                    }
                }, "mf-sync");
                this.hilo.start();
            }
            return 1;
        } catch (Exception e) {
            stopSelf();
            return 2;
        }
    }

    // Escucha en vivo el canal de ntfy.sh y entrega cada mensaje a SyncReceiver.
    // Si se corta, reintenta con espera creciente (3 s, 6 s, ... hasta 60 s).
    void escuchar() {
        long espera = 3000;
        while (this.activo) {
            SharedPreferences p = getSharedPreferences("mf_sync", 0);
            String canal = p.getString("canal", "");
            if (canal.isEmpty() || !p.getBoolean("instantaneo", true)) {
                stopSelf();
                return;
            }
            String desde = p.getString("desde", "");
            if (desde.isEmpty()) desde = "12h";
            try {
                URL url = new URL("https://ntfy.sh/marafletes-" + canal + "/json?since=" + URLEncoder.encode(desde, "UTF-8"));
                this.con = (HttpURLConnection) url.openConnection();
                this.con.setConnectTimeout(15000);
                this.con.setReadTimeout(120000);
                try (BufferedReader r = new BufferedReader(new InputStreamReader(this.con.getInputStream(), StandardCharsets.UTF_8))) {
                    espera = 3000;
                    String linea;
                    while (this.activo && (linea = r.readLine()) != null) {
                        SyncReceiver.procesarLinea(getApplicationContext(), linea);
                    }
                }
            } catch (Exception e) {
                // sin señal o conexión cortada: se reintenta abajo
            } finally {
                try { if (this.con != null) this.con.disconnect(); } catch (Exception ignored) { }
            }
            if (!this.activo) return;
            try {
                Thread.sleep(espera);
            } catch (InterruptedException e) {
                return;
            }
            espera = Math.min(espera * 2, 60000);
        }
    }

    @Override // android.app.Service
    public void onDestroy() {
        this.activo = false;
        try {
            if (this.con != null) {
                this.con.disconnect();
            }
        } catch (Exception e) {
        }
        if (this.hilo != null) {
            this.hilo.interrupt();
        }
        super.onDestroy();
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }
}
