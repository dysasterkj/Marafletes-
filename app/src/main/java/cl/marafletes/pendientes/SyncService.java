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
import java.net.HttpURLConnection;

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

    /* JADX WARN: Code restructure failed: missing block: B:23:0x009f, code lost:
    
        if (r10.con != null) goto L24;
     */
    /* JADX WARN: Code restructure failed: missing block: B:24:0x00a1, code lost:
    
        r10.con.disconnect();
     */
    /* JADX WARN: Code restructure failed: missing block: B:26:0x00c4, code lost:
    
        if (r10.activo != false) goto L50;
     */
    /* JADX WARN: Code restructure failed: missing block: B:28:0x00c7, code lost:
    
        java.lang.Thread.sleep(r0);
     */
    /* JADX WARN: Code restructure failed: missing block: B:29:0x00ca, code lost:
    
        r0 = java.lang.Math.min(2 * r0, 60000L);
     */
    /* JADX WARN: Code restructure failed: missing block: B:32:0x00d7, code lost:
    
        return;
     */
    /* JADX WARN: Code restructure failed: missing block: B:35:0x00c6, code lost:
    
        return;
     */
    /* JADX WARN: Code restructure failed: missing block: B:49:0x00bf, code lost:
    
        if (r10.con == null) goto L40;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public void escuchar() {
        /*
            r10 = this;
            r0 = 3000(0xbb8, double:1.482E-320)
        L2:
            boolean r2 = r10.activo
            if (r2 == 0) goto Ldc
            java.lang.String r2 = "mf_sync"
            r3 = 0
            android.content.SharedPreferences r2 = r10.getSharedPreferences(r2, r3)
            java.lang.String r3 = "canal"
            java.lang.String r4 = ""
            java.lang.String r3 = r2.getString(r3, r4)
            boolean r5 = r3.isEmpty()
            if (r5 != 0) goto Ld8
            java.lang.String r5 = "instantaneo"
            r6 = 1
            boolean r5 = r2.getBoolean(r5, r6)
            if (r5 != 0) goto L26
            goto Ld8
        L26:
            java.lang.String r5 = "desde"
            java.lang.String r4 = r2.getString(r5, r4)
            boolean r5 = r4.isEmpty()
            if (r5 == 0) goto L34
            java.lang.String r4 = "12h"
        L34:
            java.net.URL r5 = new java.net.URL     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.lang.StringBuilder r6 = new java.lang.StringBuilder     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            r6.<init>()     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.lang.String r7 = "https://ntfy.sh/marafletes-"
            java.lang.StringBuilder r6 = r6.append(r7)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.lang.StringBuilder r6 = r6.append(r3)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.lang.String r7 = "/json?since="
            java.lang.StringBuilder r6 = r6.append(r7)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.lang.String r7 = "UTF-8"
            java.lang.String r7 = java.net.URLEncoder.encode(r4, r7)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.lang.StringBuilder r6 = r6.append(r7)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.lang.String r6 = r6.toString()     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            r5.<init>(r6)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.net.URLConnection r6 = r5.openConnection()     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.net.HttpURLConnection r6 = (java.net.HttpURLConnection) r6     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            r10.con = r6     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.net.HttpURLConnection r6 = r10.con     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            r7 = 15000(0x3a98, float:2.102E-41)
            r6.setConnectTimeout(r7)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.net.HttpURLConnection r6 = r10.con     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            r7 = 120000(0x1d4c0, float:1.68156E-40)
            r6.setReadTimeout(r7)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.io.BufferedReader r6 = new java.io.BufferedReader     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.io.InputStreamReader r7 = new java.io.InputStreamReader     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.net.HttpURLConnection r8 = r10.con     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.io.InputStream r8 = r8.getInputStream()     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.nio.charset.Charset r9 = java.nio.charset.StandardCharsets.UTF_8     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            r7.<init>(r8, r9)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            r6.<init>(r7)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            r0 = 3000(0xbb8, double:1.482E-320)
        L87:
            boolean r7 = r10.activo     // Catch: java.lang.Throwable -> La7
            if (r7 == 0) goto L9a
            java.lang.String r7 = r6.readLine()     // Catch: java.lang.Throwable -> La7
            r8 = r7
            if (r7 == 0) goto L9a
            android.content.Context r7 = r10.getApplicationContext()     // Catch: java.lang.Throwable -> La7
            cl.marafletes.pendientes.SyncReceiver.procesarLinea(r7, r8)     // Catch: java.lang.Throwable -> La7
            goto L87
        L9a:
            r6.close()     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
            java.net.HttpURLConnection r5 = r10.con
            if (r5 == 0) goto Lc2
        La1:
            java.net.HttpURLConnection r5 = r10.con
            r5.disconnect()
            goto Lc2
        La7:
            r7 = move-exception
            r6.close()     // Catch: java.lang.Throwable -> Lac
            goto Lb0
        Lac:
            r8 = move-exception
            r7.addSuppressed(r8)     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
        Lb0:
            throw r7     // Catch: java.lang.Throwable -> Lb1 java.lang.Exception -> Lbc
        Lb1:
            r5 = move-exception
            java.net.HttpURLConnection r6 = r10.con
            if (r6 == 0) goto Lbb
            java.net.HttpURLConnection r6 = r10.con
            r6.disconnect()
        Lbb:
            throw r5
        Lbc:
            r5 = move-exception
            java.net.HttpURLConnection r5 = r10.con
            if (r5 == 0) goto Lc2
            goto La1
        Lc2:
            boolean r5 = r10.activo
            if (r5 != 0) goto Lc7
            return
        Lc7:
            java.lang.Thread.sleep(r0)     // Catch: java.lang.InterruptedException -> Ld6
            r5 = 2
            long r5 = r5 * r0
            r7 = 60000(0xea60, double:2.9644E-319)
            long r0 = java.lang.Math.min(r5, r7)
            goto L2
        Ld6:
            r5 = move-exception
            return
        Ld8:
            r10.stopSelf()
            return
        Ldc:
            return
        */
        throw new UnsupportedOperationException("Method not decompiled: cl.marafletes.pendientes.SyncService.escuchar():void");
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
