package com.juanmangiantini.acaestoy;

import android.content.Context;

import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Envía mensajes cifrados por ntfy.sh (servicio gratuito de notificaciones). */
final class Net {
    static final String SERVER = "https://ntfy.sh/";
    static final ExecutorService EX = Executors.newSingleThreadExecutor();

    interface Done { void done(boolean ok); }

    static void post(String topic, String body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(SERVER + topic).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestProperty("Content-Type", "text/plain; charset=utf-8");
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            try (OutputStream o = c.getOutputStream()) { o.write(b); }
            int code = c.getResponseCode();
            if (code / 100 != 2) throw new IOException("HTTP " + code);
        } finally {
            c.disconnect();
        }
    }

    /** Mensaje de sistema (hola, recibido, chau). */
    static void send(Context ctx, String type, String text, String ref, Done done) {
        Context app = ctx.getApplicationContext();
        String id = UUID.randomUUID().toString();
        sendRaw(app, id, type, text, ref, done);
    }

    private static void sendRaw(Context app, String id, String type, String text, String ref, Done done) {
        String code = Store.code(app);
        String myName = Store.name(app);
        String dev = Store.deviceId(app);
        EX.execute(() -> {
            boolean ok = false;
            if (code != null) {
                for (int attempt = 0; attempt < 3 && !ok; attempt++) {
                    try {
                        JSONObject m = new JSONObject();
                        m.put("v", 1);
                        m.put("f", dev);
                        m.put("n", myName);
                        m.put("t", type);
                        m.put("x", text == null ? "" : text);
                        m.put("id", id);
                        if (ref != null) m.put("r", ref);
                        m.put("ts", System.currentTimeMillis());
                        post(Crypto.topic(code), Crypto.enc(code, m.toString()));
                        ok = true;
                    } catch (Exception e) {
                        try { Thread.sleep(1500L * (attempt + 1)); } catch (InterruptedException ignored) { }
                    }
                }
            }
            final boolean result = ok;
            if (done != null) Hub.main.post(() -> done.done(result));
        });
    }

    /** Toque o mensaje escrito por la persona: queda en el historial con su estado. */
    static void sendUser(Context ctx, String type, String text, Done done) {
        Context app = ctx.getApplicationContext();
        String id = UUID.randomUUID().toString();
        Store.add(app, id, true, type, text, System.currentTimeMillis(), Store.SENDING);
        Hub.changed();
        sendRaw(app, id, type, text, null, ok -> {
            Store.setState(app, id, ok ? Store.SENT : Store.FAILED);
            Hub.changed();
            if (done != null) done.done(ok);
        });
    }
}
