package cl.marafletes.pendientes;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context c, Intent i) {
        Alarmas.reprogramar(c);
        WidgetMF.refrescar(c);
        SyncReceiver.programar(c);
        SyncService.asegurar(c);
    }
}
