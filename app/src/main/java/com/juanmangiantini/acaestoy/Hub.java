package com.juanmangiantini.acaestoy;

import android.os.Handler;
import android.os.Looper;

/** Avisos internos entre el servicio y la pantalla (mismo proceso). */
final class Hub {
    static final Handler main = new Handler(Looper.getMainLooper());
    static volatile boolean connected = false;
    static volatile Runnable listener;

    static void changed() {
        main.post(() -> {
            Runnable l = listener;
            if (l != null) l.run();
        });
    }
}
