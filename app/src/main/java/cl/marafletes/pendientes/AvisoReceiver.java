package cl.marafletes.pendientes;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AvisoReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context c, Intent i) {
        if ((!i.hasExtra("entering") || i.getBooleanExtra("entering", false)) && !MainActivity.enPrimerPlano) {
            String k = i.getStringExtra("k");
            Notifs.mostrar(c, k == null ? "mf" : k, i.getStringExtra("ti"), i.getStringExtra("c"));
        }
    }
}
