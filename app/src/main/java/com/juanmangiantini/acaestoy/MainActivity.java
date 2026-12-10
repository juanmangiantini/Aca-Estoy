package com.juanmangiantini.acaestoy;

import android.Manifest;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int SCREEN_SETUP = 1, SCREEN_WAIT = 2, SCREEN_MAIN = 3;
    private int screen = 0;
    private FrameLayout frame;

    // Pantalla principal
    private TextView partnerLabel, statusLabel, permsText;
    private View statusDot, permsBox;
    private LinearLayout historyList;
    private ScrollView historyScroll;
    private EditText msgInput;
    private int lastHistoryLen = -1;
    private long lastToque = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Notifs.channels(this);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.BG);
        setContentView(frame);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Hub.listener = this::render;
        ListenService.start(this);
        screen = 0;
        render();
        if (Store.code(this) != null) askNotificationPermission();
        if (getIntent() != null && getIntent().getBooleanExtra("focus", false) && msgInput != null) {
            getIntent().removeExtra("focus");
            msgInput.requestFocus();
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(msgInput, 0);
        }
        Notifs.nm(this).cancel(Notifs.ALERT_ID);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (Hub.listener != null) Hub.listener = null;
    }

    private void render() {
        int want = Store.code(this) == null ? SCREEN_SETUP : (Store.partnerId(this) == null ? SCREEN_WAIT : SCREEN_MAIN);
        if (want != screen) {
            screen = want;
            frame.removeAllViews();
            lastHistoryLen = -1;
            if (want == SCREEN_SETUP) buildSetup();
            else if (want == SCREEN_WAIT) buildWait();
            else buildMain();
        }
        if (screen == SCREEN_MAIN) updateMain();
    }

    // ------------------------------------------------------------------ Configuración

    private ScrollView page(LinearLayout content) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        int p = Ui.dp(this, 24);
        content.setPadding(p, Ui.dp(this, 48), p, p);
        sv.addView(content, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        frame.addView(sv);
        return sv;
    }

    private void buildSetup() {
        LinearLayout c = Ui.column(this);
        page(c);
        TextView logo = Ui.text(this, "💛", 64, Ui.TEXT, false);
        Ui.center(logo);
        c.addView(logo);
        TextView title = Ui.text(this, "Acá Estoy", 34, Ui.TEXT, true);
        Ui.center(title);
        c.addView(title, Ui.matchWrap(this, 4));
        TextView sub = Ui.text(this, "Un botón para avisarle a tu persona que estás pensando en ella, esté donde esté.", 16, Ui.MUTED, false);
        Ui.center(sub);
        c.addView(sub, Ui.matchWrap(this, 8));

        String bye = Store.byeNotice(this);
        if (bye != null) {
            TextView n = Ui.text(this, bye, 15, Ui.TEXT, false);
            n.setBackground(Ui.round(this, Ui.CARD2, 16));
            int p = Ui.dp(this, 14);
            n.setPadding(p, p, p, p);
            c.addView(n, Ui.matchWrap(this, 20));
        }

        c.addView(Ui.text(this, "¿Cómo te llamás?", 15, Ui.MUTED, true), Ui.matchWrap(this, 32));
        EditText name = Ui.input(this, "Tu nombre (lo ve la otra persona)", false);
        name.setText(Store.name(this));
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        c.addView(name, Ui.matchWrap(this, 8));

        c.addView(Ui.text(this, "Si sos la primera persona", 15, Ui.MUTED, true), Ui.matchWrap(this, 28));
        Button create = Ui.button(this, "Crear un código nuevo", true);
        c.addView(create, Ui.matchWrap(this, 8));

        c.addView(Ui.text(this, "Si te pasaron un código", 15, Ui.MUTED, true), Ui.matchWrap(this, 28));
        EditText code = Ui.input(this, "Ej: K7Q-M2X-9PA", true);
        code.setFilters(new InputFilter[]{new InputFilter.LengthFilter(13)});
        c.addView(code, Ui.matchWrap(this, 8));
        Button join = Ui.button(this, "Vincular", false);
        c.addView(join, Ui.matchWrap(this, 10));

        create.setOnClickListener(v -> {
            if (!saveName(name)) return;
            Store.clearByeNotice(this);
            Store.startCode(this, Crypto.newCode(), true);
            ListenService.start(this);
            askNotificationPermission();
            render();
        });
        join.setOnClickListener(v -> {
            if (!saveName(name)) return;
            String k = Crypto.clean(code.getText().toString());
            if (k.length() != 9) {
                Toast.makeText(this, "El código tiene 9 letras y números. Revisalo.", Toast.LENGTH_LONG).show();
                return;
            }
            Store.clearByeNotice(this);
            Store.startCode(this, k, false);
            ListenService.start(this);
            Net.send(this, "hello", "", null, ok -> {
                if (!ok) Toast.makeText(this, "No hay conexión. Lo vuelvo a intentar cuando abras la app.", Toast.LENGTH_LONG).show();
            });
            askNotificationPermission();
            render();
        });
    }

    private boolean saveName(EditText e) {
        String n = e.getText().toString().trim();
        if (n.isEmpty()) {
            Toast.makeText(this, "Poné tu nombre así la otra persona sabe que sos vos.", Toast.LENGTH_LONG).show();
            e.requestFocus();
            return false;
        }
        Store.setName(this, n);
        return true;
    }

    private void buildWait() {
        LinearLayout c = Ui.column(this);
        page(c);
        boolean creator = Store.creator(this);
        String code = Crypto.pretty(Store.code(this));

        TextView title = Ui.text(this, creator ? "Tu código" : "Conectando…", 28, Ui.TEXT, true);
        Ui.center(title);
        c.addView(title);

        TextView big = Ui.text(this, code, 40, Ui.ACCENT2, true);
        big.setLetterSpacing(0.08f);
        big.setTextIsSelectable(true);
        Ui.center(big);
        big.setBackground(Ui.round(this, Ui.CARD, 24));
        int p = Ui.dp(this, 22);
        big.setPadding(p, p, p, p);
        c.addView(big, Ui.matchWrap(this, 20));

        TextView how = Ui.text(this, creator
                ? "Pasale este código a la otra persona. Cuando lo ponga en su app (en “Si te pasaron un código”), quedan vinculados y esta pantalla cambia sola."
                : "Le avisamos a la otra persona. Si tarda, pedile que abra la app en su celular.", 16, Ui.MUTED, false);
        Ui.center(how);
        c.addView(how, Ui.matchWrap(this, 16));

        if (creator) {
            Button share = Ui.button(this, "Compartir código", true);
            share.setOnClickListener(v -> {
                Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "Instalá Acá Estoy y en “Si te pasaron un código” poné: " + code);
                startActivity(Intent.createChooser(s, "Compartir código"));
            });
            c.addView(share, Ui.matchWrap(this, 28));
        } else {
            Button again = Ui.button(this, "Volver a avisar", true);
            again.setOnClickListener(v -> Net.send(this, "hello", "", null, ok ->
                    Toast.makeText(this, ok ? "Aviso enviado" : "No hay conexión", Toast.LENGTH_SHORT).show()));
            c.addView(again, Ui.matchWrap(this, 28));
        }
        Button cancel = Ui.button(this, "Cancelar", false);
        cancel.setOnClickListener(v -> {
            Store.reset(this);
            ListenService.stop(this);
            render();
        });
        c.addView(cancel, Ui.matchWrap(this, 12));
    }

    // ------------------------------------------------------------------ Principal

    private void buildMain() {
        LinearLayout c = Ui.column(this);
        int p = Ui.dp(this, 18);
        c.setPadding(p, Ui.dp(this, 28), p, p);
        frame.addView(c, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Encabezado
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout names = Ui.column(this);
        partnerLabel = Ui.text(this, "", 24, Ui.TEXT, true);
        names.addView(partnerLabel);
        LinearLayout st = new LinearLayout(this);
        st.setGravity(Gravity.CENTER_VERTICAL);
        statusDot = new View(this);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        statusDot.setBackground(dot);
        st.addView(statusDot, Ui.lp(Ui.dp(this, 9), Ui.dp(this, 9)));
        statusLabel = Ui.text(this, "", 13, Ui.MUTED, false);
        LinearLayout.LayoutParams sl = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.leftMargin = Ui.dp(this, 6);
        st.addView(statusLabel, sl);
        names.addView(st);
        head.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView more = Ui.text(this, "⋯", 28, Ui.TEXT, true);
        more.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 6), 0);
        more.setOnClickListener(this::showMenu);
        head.addView(more);
        c.addView(head);

        // Permisos que faltan
        LinearLayout pb = Ui.column(this);
        pb.setBackground(Ui.round(this, Ui.CARD2, 16));
        int pp = Ui.dp(this, 14);
        pb.setPadding(pp, pp, pp, pp);
        permsText = Ui.text(this, "", 14, Ui.TEXT, false);
        pb.addView(permsText);
        Button fix = Ui.button(this, "Arreglar", true);
        fix.setOnClickListener(v -> fixNextPermission());
        pb.addView(fix, Ui.matchWrap(this, 10));
        permsBox = pb;
        c.addView(pb, Ui.matchWrap(this, 12));

        // Botón grande
        FrameLayout btnWrap = new FrameLayout(this);
        TextView big = Ui.text(this, "💛\nTOQUE", 26, 0xFF2A1018, true);
        big.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Ui.ACCENT2, Ui.ACCENT});
        circle.setShape(GradientDrawable.OVAL);
        big.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), circle, null));
        big.setElevation(Ui.dp(this, 10));
        int size = Ui.dp(this, 190);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
        btnWrap.addView(big, bl);
        big.setOnClickListener(v -> sendToque(v));
        LinearLayout.LayoutParams wl = Ui.matchWrap(this, 16);
        wl.bottomMargin = Ui.dp(this, 12);
        c.addView(btnWrap, wl);

        // Historial
        historyScroll = new ScrollView(this);
        historyList = Ui.column(this);
        historyList.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        historyScroll.addView(historyList);
        c.addView(historyScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // Escribir mensaje
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        msgInput = Ui.input(this, "Escribile algo…", false);
        msgInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        msgInput.setSingleLine(false);
        msgInput.setMaxLines(4);
        msgInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        msgInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        bar.addView(msgInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button send = Ui.button(this, "Enviar", true);
        LinearLayout.LayoutParams sp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.leftMargin = Ui.dp(this, 8);
        bar.addView(send, sp);
        send.setOnClickListener(v -> sendMessage());
        c.addView(bar, Ui.matchWrap(this, 10));
    }

    private void sendToque(View v) {
        long now = System.currentTimeMillis();
        if (now - lastToque < 1500) return;
        lastToque = now;
        AnimatorSet a = new AnimatorSet();
        a.playTogether(ObjectAnimator.ofFloat(v, "scaleX", 1f, 0.88f, 1.06f, 1f),
                ObjectAnimator.ofFloat(v, "scaleY", 1f, 0.88f, 1.06f, 1f));
        a.setDuration(450);
        a.start();
        try {
            Vibrator vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            vib.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) { }
        Net.sendUser(this, "toque", "", ok -> {
            if (!ok) Toast.makeText(this, "No se pudo enviar. ¿Tenés internet?", Toast.LENGTH_LONG).show();
        });
    }

    private void sendMessage() {
        String t = msgInput.getText().toString().trim();
        if (t.isEmpty()) return;
        msgInput.setText("");
        Net.sendUser(this, "msg", t, ok -> {
            if (!ok) Toast.makeText(this, "No se pudo enviar. ¿Tenés internet?", Toast.LENGTH_LONG).show();
        });
    }

    private void updateMain() {
        partnerLabel.setText(Store.partnerName(this));
        boolean on = Hub.connected;
        ((GradientDrawable) statusDot.getBackground()).setColor(on ? Ui.OK : 0xFFE0A030);
        statusLabel.setText(on ? "Conectado" : "Conectando…");

        String missing = missingPermissionsText();
        permsBox.setVisibility(missing == null ? View.GONE : View.VISIBLE);
        if (missing != null) permsText.setText(missing);

        JSONArray h = Store.history(this);
        boolean grew = h.length() != lastHistoryLen;
        lastHistoryLen = h.length();
        historyList.removeAllViews();
        if (h.length() == 0) {
            TextView e = Ui.text(this, "Tocá el corazón para avisarle que estás pensando en " + Store.partnerName(this) + ".", 14, Ui.MUTED, false);
            Ui.center(e);
            historyList.addView(e, Ui.matchWrap(this, 12));
        }
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i);
            if (o != null) historyList.addView(bubble(o));
        }
        if (grew) historyScroll.post(() -> historyScroll.fullScroll(View.FOCUS_DOWN));
    }

    private View bubble(JSONObject o) {
        String type = o.optString("t");
        boolean mine = o.optBoolean("mine");
        long ts = o.optLong("ts");
        LinearLayout row = Ui.column(this);
        LinearLayout.LayoutParams rl = Ui.matchWrap(this, 8);
        row.setLayoutParams(rl);

        if ("sys".equals(type)) {
            TextView t = Ui.text(this, o.optString("x"), 13, Ui.MUTED, false);
            Ui.center(t);
            row.addView(t);
            return row;
        }
        row.setGravity(mine ? Gravity.END : Gravity.START);
        String body = "toque".equals(type) ? "💛 Toque" : o.optString("x");
        TextView t = Ui.text(this, body, 16, mine ? 0xFF2A1018 : Ui.TEXT, "toque".equals(type));
        t.setBackground(Ui.round(this, mine ? Ui.ACCENT : Ui.CARD, 18));
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        t.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.78));
        t.setTextIsSelectable(!"toque".equals(type));
        row.addView(t, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        String meta = when(ts);
        if (mine) {
            int s = o.optInt("s");
            if (s == Store.SENDING) meta += " · Enviando…";
            else if (s == Store.SENT) meta += " · Enviado";
            else if (s == Store.DELIVERED) meta += " · Le llegó ✓✓";
            else meta += " · No se envió";
        }
        TextView m = Ui.text(this, meta, 11, Ui.MUTED, false);
        m.setPadding(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), 0);
        row.addView(m);
        return row;
    }

    private String when(long ts) {
        Calendar a = Calendar.getInstance();
        Calendar b = Calendar.getInstance();
        b.setTimeInMillis(ts);
        boolean today = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
        return new SimpleDateFormat(today ? "HH:mm" : "dd/MM HH:mm", Locale.getDefault()).format(new Date(ts));
    }

    private void showMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Cambiar mi nombre");
        pm.getMenu().add(0, 2, 1, "Borrar historial");
        pm.getMenu().add(0, 3, 2, "Desvincular");
        pm.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) changeName();
            else if (item.getItemId() == 2) {
                Store.p(this).edit().remove("hist").commit();
                render();
            } else if (item.getItemId() == 3) confirmUnlink();
            return true;
        });
        pm.show();
    }

    private void changeName() {
        EditText e = new EditText(this);
        e.setText(Store.name(this));
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        new AlertDialog.Builder(this)
                .setTitle("Tu nombre")
                .setView(e)
                .setPositiveButton("Guardar", (d, w) -> {
                    String n = e.getText().toString().trim();
                    if (!n.isEmpty()) {
                        Store.setName(this, n);
                        Net.send(this, "hello", "", null, null);
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void confirmUnlink() {
        new AlertDialog.Builder(this)
                .setTitle("¿Desvincular?")
                .setMessage("Dejan de estar conectados y se borra el historial. Para volver a conectarse van a tener que crear un código nuevo.")
                .setPositiveButton("Desvincular", (d, w) -> {
                    Net.send(this, "bye", "", null, ok -> { });
                    // Esperamos un instante para que salga el aviso antes de borrar el código.
                    Hub.main.postDelayed(() -> {
                        Store.reset(this);
                        ListenService.stop(this);
                        render();
                    }, 1500);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ------------------------------------------------------------------ Permisos

    private static boolean askedNotif = false;

    private void askNotificationPermission() {
        if (askedNotif) return;
        askedNotif = true;
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        render();
    }

    private boolean notifOk() {
        return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean batteryOk() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        return pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private boolean fullScreenOk() {
        if (Build.VERSION.SDK_INT < 34) return true;
        return ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).canUseFullScreenIntent();
    }

    private String missingPermissionsText() {
        StringBuilder sb = new StringBuilder();
        if (!notifOk()) sb.append("• Permitir notificaciones (si no, no te llegan los toques)\n");
        if (!batteryOk()) sb.append("• Dejar que funcione sin restricción de batería (para que llegue con la app cerrada)\n");
        if (!fullScreenOk()) sb.append("• Permitir que se encienda la pantalla al recibir un toque\n");
        if (sb.length() == 0) return null;
        return "Para que todo llegue bien falta:\n" + sb.toString().trim();
    }

    private void fixNextPermission() {
        try {
            if (!notifOk()) {
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            } else if (!batteryOk()) {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
            } else if (!fullScreenOk()) {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
            }
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        }
    }
}
