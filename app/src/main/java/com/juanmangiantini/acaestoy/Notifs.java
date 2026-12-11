package com.juanmangiantini.acaestoy;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.net.Uri;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.media.RingtoneManager;
import android.os.PowerManager;

final class Notifs {
    static final String CH_ALERT = "alertas3";
    static final String CH_SERVICE = "servicio";
    static final int SERVICE_ID = 1;
    static final int ALERT_ID = 100;
    static final int COLOR = 0xFF1C1C1E;

    static NotificationManager nm(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    static void channels(Context c) {
        NotificationManager nm = nm(c);
        try { nm.deleteNotificationChannel("alertas2"); } catch (Exception ignored) { }
        // El sonido y la vibración los hace la app (playAlert), así no se cortan cuando se abre el aviso.
        NotificationChannel a = new NotificationChannel(CH_ALERT, "Toques y mensajes", NotificationManager.IMPORTANCE_HIGH);
        a.setDescription("Cuando la otra persona te manda un toque o un mensaje");
        a.enableVibration(false);
        a.setSound(null, null);
        a.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(a);

        NotificationChannel s = new NotificationChannel(CH_SERVICE, "Conexión", NotificationManager.IMPORTANCE_MIN);
        s.setDescription("Aviso fijo que mantiene la app escuchando");
        s.setShowBadge(false);
        nm.createNotificationChannel(s);
    }

    static PendingIntent openMain(Context c) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static Notification service(Context c) {
        String text;
        if (Store.partnerId(c) == null) text = "Esperando que la otra persona se vincule…";
        else if (Hub.connected) text = "Conectado con " + Store.partnerName(c);
        else text = "Reconectando…";
        return new Notification.Builder(c, CH_SERVICE)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(COLOR)
                .setContentTitle("Acá Estoy")
                .setContentText(text)
                .setOngoing(true)
                .setShowWhen(false)
                .setContentIntent(openMain(c))
                .build();
    }

    static void updateService(Context c) {
        try { nm(c).notify(SERVICE_ID, service(c)); } catch (Exception ignored) { }
    }

    @SuppressWarnings("deprecation")
    static void wakeScreen(Context c) {
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                    | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "acaestoy:alerta");
            wl.acquire(8000);
        } catch (Exception ignored) { }
    }

    static void alert(Context c, String from, String type, String text, long ts) {
        boolean toque = "toque".equals(type);
        String title = toque ? from + " te mandó un toque" : from;
        String body = toque ? "Está pensando en vos" : text;

        Intent full = new Intent(c, AlertActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("from", from).putExtra("type", type).putExtra("text", text).putExtra("ts", ts);
        PendingIntent fullPi = PendingIntent.getActivity(c, 1, full,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Intent back = new Intent(c, ActionReceiver.class).setAction(ActionReceiver.TOQUE_BACK);
        PendingIntent backPi = PendingIntent.getBroadcast(c, 2, back,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = new Notification.Builder(c, CH_ALERT)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(COLOR)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setCategory(Notification.CATEGORY_CALL)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setWhen(ts)
                .setShowWhen(true)
                .setAutoCancel(true)
                .setContentIntent(openMain(c))
                .setFullScreenIntent(fullPi, true)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(c, R.drawable.ic_stat), "Devolver toque", backPi).build());
        wakeScreen(c);
        playAlert(c);
        nm(c).notify(ALERT_ID, b.build());
    }

    private static Ringtone lastRingtone;

    /** Sonido y vibración del toque, según el modo del celular (normal, vibrar o silencio). */
    @SuppressWarnings("deprecation")
    static void playAlert(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            int mode = am.getRingerMode();
            if (mode == AudioManager.RINGER_MODE_SILENT) return;
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                v.vibrate(VibrationEffect.createWaveform(new long[]{0, 400, 200, 400, 200, 700}, -1), attrs);
            }
            if (mode == AudioManager.RINGER_MODE_NORMAL) {
                Ringtone r = RingtoneManager.getRingtone(c, soundUri(c));
                lastRingtone = r; // que no se libere a mitad del sonido
                if (r != null) {
                    r.setAudioAttributes(attrs);
                    r.play();
                }
            }
        } catch (Exception ignored) { }
    }

    /** El sonido propio de la app (res/raw/toque) si existe; si no, el de notificación del celular. */
    static Uri soundUri(Context c) {
        int id = c.getResources().getIdentifier("toque", "raw", c.getPackageName());
        if (id != 0) return Uri.parse("android.resource://" + c.getPackageName() + "/" + id);
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
    }

    static void simple(Context c, String title, String text) {
        Notification n = new Notification.Builder(c, CH_ALERT)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(COLOR)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setContentIntent(openMain(c))
                .build();
        nm(c).notify(ALERT_ID + 1, n);
    }
}
