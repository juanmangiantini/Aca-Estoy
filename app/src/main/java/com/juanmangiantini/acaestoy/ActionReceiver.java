package com.juanmangiantini.acaestoy;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

public class ActionReceiver extends BroadcastReceiver {
    static final String TOQUE_BACK = "com.juanmangiantini.acaestoy.TOQUE_BACK";

    @Override
    public void onReceive(Context c, Intent i) {
        if (!TOQUE_BACK.equals(i.getAction())) return;
        Notifs.nm(c).cancel(Notifs.ALERT_ID);
        Context app = c.getApplicationContext();
        Net.sendUser(app, "toque", "", ok ->
                Toast.makeText(app, ok ? "💛 Toque enviado" : "No se pudo enviar el toque", Toast.LENGTH_SHORT).show());
    }
}
