package com.juanmangiantini.acaestoy;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Servicio que queda escuchando al otro celular, aunque la app esté cerrada. */
public class ListenService extends Service {
    private volatile boolean running = false;
    private volatile HttpURLConnection current;
    private Thread worker;
    private ConnectivityManager.NetworkCallback netCb;

    static void start(Context c) {
        if (Store.code(c) == null) return;
        try {
            c.startForegroundService(new Intent(c, ListenService.class));
        } catch (Exception ignored) { }
    }

    static void stop(Context c) {
        c.stopService(new Intent(c, ListenService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Notifs.channels(this);
        goForeground();
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        netCb = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) {
                // Cambió la red (wifi ↔ datos): reconectar ya.
                if (!Hub.connected) kick();
            }
            @Override public void onLost(Network network) { kick(); }
        };
        try { cm.registerDefaultNetworkCallback(netCb); } catch (Exception ignored) { }
    }

    private void goForeground() {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifs.SERVICE_ID, Notifs.service(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING);
        } else {
            startForeground(Notifs.SERVICE_ID, Notifs.service(this));
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        goForeground();
        if (Store.code(this) == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (worker == null || !worker.isAlive()) {
            running = true;
            worker = new Thread(this::loop, "escucha");
            worker.start();
        }
        return START_STICKY;
    }

    private void kick() {
        HttpURLConnection c = current;
        if (c != null) {
            try { c.disconnect(); } catch (Exception ignored) { }
        }
    }

    private void setConnected(boolean v) {
        if (Hub.connected != v) {
            Hub.connected = v;
            Notifs.updateService(this);
            Hub.changed();
        }
    }

    private void loop() {
        long backoff = 2000;
        while (running) {
            String code = Store.code(this);
            if (code == null) break;
            String last = Store.lastId(this);
            String since = last != null ? last : String.valueOf(Store.since(this));
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(Net.SERVER + Crypto.topic(code) + "/json?since=" + since).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(90000); // ntfy manda un "keepalive" cada ~45 s
                current = c;
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
                setConnected(true);
                backoff = 2000;
                String line;
                while (running && (line = r.readLine()) != null) {
                    if (!code.equals(Store.code(this))) break;
                    handle(code, line);
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) try { c.disconnect(); } catch (Exception ignored) { }
                current = null;
            }
            setConnected(false);
            if (!running) break;
            try { Thread.sleep(backoff); } catch (InterruptedException e) { break; }
            backoff = Math.min(backoff * 2, 30000);
        }
    }

    private void handle(String code, String line) {
        PowerManager.WakeLock wl = null;
        try {
            JSONObject o = new JSONObject(line);
            if (!"message".equals(o.optString("event"))) return;
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "acaestoy:msg");
            wl.acquire(15000);
            Store.setLastId(this, o.optString("id"));
            String plain = Crypto.dec(code, o.optString("message"));
            if (plain == null) return;
            JSONObject m = new JSONObject(plain);
            String from = m.optString("f");
            if (from.isEmpty() || from.equals(Store.deviceId(this))) return;
            String type = m.optString("t");
            String name = m.optString("n").trim();
            String pid = Store.partnerId(this);

            if (pid == null) {
                if ("hello".equals(type) || "hello2".equals(type)) {
                    Store.setPartner(this, from, name);
                    Store.addSys(this, "Quedaron vinculados");
                    if ("hello".equals(type)) Net.send(this, "hello2", "", null, null);
                    Notifs.simple(this, "¡Listo, quedaron vinculados!", "Ya podés mandarle toques a " + Store.partnerName(this));
                    Notifs.updateService(this);
                    Hub.changed();
                }
                return;
            }
            if (!from.equals(pid)) {
                // Con el mismo código, un celular nuevo (por ejemplo, si la otra persona reinstaló la app)
                // reemplaza al anterior. Nunca hay más de dos.
                if ("hello".equals(type)) {
                    Store.setPartner(this, from, name);
                    Store.addSys(this, Store.partnerName(this) + " volvió a vincularse");
                    Net.send(this, "hello2", "", null, null);
                    Notifs.updateService(this);
                    Hub.changed();
                }
                return;
            }
            if (!name.isEmpty() && !name.equals(Store.p(this).getString("pname", ""))) {
                Store.setPartnerName(this, name);
                Notifs.updateService(this);
            }
            String id = m.optString("id");
            switch (type) {
                case "toque":
                case "msg": {
                    Net.send(this, "ack", "", id, null);
                    if (id.isEmpty() || Store.hasId(this, id)) return;
                    long ts = m.optLong("ts", System.currentTimeMillis());
                    String text = m.optString("x");
                    Store.add(this, id, false, type, text, ts, Store.SENT);
                    Notifs.alert(this, Store.partnerName(this), type, text, ts);
                    break;
                }
                case "ack":
                    Store.setState(this, m.optString("r"), Store.DELIVERED);
                    break;
                case "hello":
                    Net.send(this, "hello2", "", null, null);
                    break;
                case "bye": {
                    String who = Store.partnerName(this);
                    Store.reset(this);
                    Store.setByeNotice(this, who + " desvinculó la app. Para volver a conectarse, creen un código nuevo.");
                    Notifs.simple(this, "Se desvinculó " + who, "Creen un código nuevo para volver a conectarse.");
                    running = false;
                    Hub.changed();
                    Hub.main.post(() -> stopSelf());
                    return;
                }
                default:
                    return;
            }
            Hub.changed();
        } catch (Exception ignored) {
        } finally {
            if (wl != null && wl.isHeld()) wl.release();
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        kick();
        if (worker != null) worker.interrupt();
        try {
            ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(netCb);
        } catch (Exception ignored) { }
        Hub.connected = false;
        Hub.changed();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
