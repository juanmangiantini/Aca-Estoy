package com.juanmangiantini.acaestoy;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

final class Store {
    static final int SENDING = 0, SENT = 1, DELIVERED = 2, FAILED = -1;

    static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences("ae", Context.MODE_PRIVATE);
    }

    static synchronized String deviceId(Context c) {
        String id = p(c).getString("dev", null);
        if (id == null) {
            id = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            p(c).edit().putString("dev", id).commit();
        }
        return id;
    }

    static String name(Context c) { return p(c).getString("name", ""); }
    static void setName(Context c, String n) { p(c).edit().putString("name", n).commit(); }

    static String code(Context c) { return p(c).getString("code", null); }
    static boolean creator(Context c) { return p(c).getBoolean("creator", false); }
    static long since(Context c) { return p(c).getLong("since", 0); }
    static String lastId(Context c) { return p(c).getString("last", null); }
    static void setLastId(Context c, String id) { p(c).edit().putString("last", id).commit(); }

    static String partnerId(Context c) { return p(c).getString("pid", null); }
    static String partnerName(Context c) {
        String n = p(c).getString("pname", "");
        return n.isEmpty() ? "Tu persona" : n;
    }
    static void setPartner(Context c, String id, String name) {
        p(c).edit().putString("pid", id).putString("pname", name == null ? "" : name).commit();
    }
    static void setPartnerName(Context c, String name) {
        p(c).edit().putString("pname", name).commit();
    }

    static synchronized void startCode(Context c, String code, boolean creator) {
        p(c).edit()
                .putString("code", code)
                .putBoolean("creator", creator)
                .putLong("since", System.currentTimeMillis() / 1000 - 30)
                .remove("last").remove("pid").remove("pname").remove("hist").remove("bye")
                .commit();
    }

    static synchronized void reset(Context c) {
        p(c).edit().remove("code").remove("creator").remove("since").remove("last")
                .remove("pid").remove("pname").remove("hist").commit();
    }

    static void setByeNotice(Context c, String text) { p(c).edit().putString("bye", text).commit(); }
    static String byeNotice(Context c) { return p(c).getString("bye", null); }
    static void clearByeNotice(Context c) { p(c).edit().remove("bye").commit(); }

    // ---- Historial ----
    static synchronized JSONArray history(Context c) {
        try {
            return new JSONArray(p(c).getString("hist", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static void save(Context c, JSONArray a) {
        if (a.length() > 150) {
            JSONArray b = new JSONArray();
            for (int i = a.length() - 150; i < a.length(); i++) b.put(a.opt(i));
            a = b;
        }
        p(c).edit().putString("hist", a.toString()).commit();
    }

    static synchronized boolean hasId(Context c, String id) {
        JSONArray a = history(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return true;
        }
        return false;
    }

    static synchronized void add(Context c, String id, boolean mine, String type, String text, long ts, int state) {
        JSONArray a = history(c);
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("mine", mine);
            o.put("t", type);
            o.put("x", text == null ? "" : text);
            o.put("ts", ts);
            o.put("s", state);
            a.put(o);
        } catch (JSONException ignored) { }
        save(c, a);
    }

    static void addSys(Context c, String text) {
        add(c, UUID.randomUUID().toString(), false, "sys", text, System.currentTimeMillis(), SENT);
    }

    static synchronized void setState(Context c, String id, int state) {
        JSONArray a = history(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) {
                // Nunca bajar de "le llegó" a "enviado".
                if (o.optInt("s") == DELIVERED && state == SENT) return;
                try { o.put("s", state); } catch (JSONException ignored) { }
            }
        }
        save(c, a);
    }
}
