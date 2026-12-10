package com.juanmangiantini.acaestoy;

import android.Manifest;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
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

    private TextView partnerLabel, statusLabel, permsText, avatar, hint;
    private View statusDot, permsBox;
    private LinearLayout historyList;
    private ScrollView historyScroll;
    private int lastHistoryLen = -1;
    private long lastToque = 0;
    private int insetBottom = 0, kbBottom = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Notifs.channels(this);
        Ui.lightBars(this);
        frame = new FrameLayout(this);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        // Dejamos lugar para la barra de arriba, la de abajo y el teclado (en todos los celulares).
        frame.setOnApplyWindowInsetsListener((v, ins) -> {
            int l, t, r, bot;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = ins.getInsets(WindowInsets.Type.ime());
                l = bars.left; t = bars.top; r = bars.right; bot = Math.max(bars.bottom, ime.bottom);
            } else {
                l = ins.getSystemWindowInsetLeft(); t = ins.getSystemWindowInsetTop();
                r = ins.getSystemWindowInsetRight(); bot = ins.getSystemWindowInsetBottom();
            }
            insetBottom = bot;
            v.setPadding(l, t, r, Math.max(bot, kbBottom));
            if (bot > Ui.dp(this, 120) && historyScroll != null) historyScroll.post(() -> historyScroll.fullScroll(View.FOCUS_DOWN));
            return Build.VERSION.SDK_INT >= 30 ? WindowInsets.CONSUMED : ins.consumeSystemWindowInsets();
        });
        setContentView(frame);
        // Respaldo para celulares que no avisan del teclado: medimos la parte visible de la pantalla.
        frame.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            android.graphics.Rect vis = new android.graphics.Rect();
            frame.getWindowVisibleDisplayFrame(vis);
            int screenH = frame.getRootView().getHeight();
            int kb = screenH - vis.bottom;
            int want = kb > screenH * 0.15 ? kb : 0;
            if (want != kbBottom) {
                kbBottom = want;
                frame.setPadding(frame.getPaddingLeft(), frame.getPaddingTop(), frame.getPaddingRight(), Math.max(insetBottom, kbBottom));
                if (want > 0 && historyScroll != null) historyScroll.post(() -> historyScroll.fullScroll(View.FOCUS_DOWN));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        Hub.listener = this::render;
        ListenService.start(this);
        screen = 0;
        render();
        if (Store.code(this) != null) askNotificationPermission();
        if (getIntent() != null && getIntent().getBooleanExtra("focus", false) && screen == SCREEN_MAIN) {
            getIntent().removeExtra("focus");
            openComposer();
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
        Hub.listener = null;
    }

    private void render() {
        int want = Store.code(this) == null ? SCREEN_SETUP : (Store.partnerId(this) == null ? SCREEN_WAIT : SCREEN_MAIN);
        if (want != screen) {
            screen = want;
            frame.removeAllViews();
            composer = null;
            lastHistoryLen = -1;
            if (want == SCREEN_SETUP) buildSetup();
            else if (want == SCREEN_WAIT) buildWait();
            else buildMain();
        }
        if (screen == SCREEN_MAIN) updateMain();
    }

    private LinearLayout page(int topDp) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout c = Ui.column(this);
        c.setPadding(Ui.dp(this, 24), Ui.dp(this, topDp), Ui.dp(this, 24), Ui.dp(this, 28));
        sv.addView(c, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        frame.addView(sv);
        return c;
    }

    private View grow() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, 0, 1));
        return v;
    }

    // ------------------------------------------------------------------ 1 · Bienvenida

    private void buildSetup() {
        LinearLayout c = page(40);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.icon_tile);
        logo.setContentDescription("Acá Estoy");
        LinearLayout.LayoutParams ll = Ui.lp(Ui.dp(this, 84), Ui.dp(this, 84));
        ll.gravity = Gravity.CENTER_HORIZONTAL;
        c.addView(logo, ll);
        TextView title = Ui.title(this, "Acá Estoy", 34);
        Ui.center(title);
        c.addView(title, Ui.matchWrap(this, 20));
        TextView sub = Ui.text(this, "Un toque para decirle a tu persona que estás pensando en ella, esté donde esté.", 16, Ui.MUTED, 400);
        Ui.center(sub);
        sub.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        c.addView(sub, Ui.matchWrap(this, 12));

        String bye = Store.byeNotice(this);
        if (bye != null) {
            TextView n = Ui.text(this, bye, 15, Ui.INK, 500);
            n.setBackground(Ui.glass(this, 18));
            int p = Ui.dp(this, 16);
            n.setPadding(p, p, p, p);
            c.addView(n, Ui.matchWrap(this, 20));
        }

        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.glass(this, 28));
        int cp = Ui.dp(this, 22);
        card.setPadding(cp, cp, cp, cp);
        c.addView(card, Ui.matchWrap(this, 32));

        card.addView(Ui.label(this, "Tu nombre"));
        EditText name = Ui.input(this, "Lo ve la otra persona", false);
        name.setText(Store.name(this));
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        card.addView(name, Ui.matchWrap(this, 10));
        Button create = Ui.button(this, "Crear un código nuevo", true);
        card.addView(create, Ui.matchWrap(this, 18));

        LinearLayout div = Ui.row(this);
        View l1 = new View(this); l1.setBackgroundColor(0x1F1C1C1E);
        View l2 = new View(this); l2.setBackgroundColor(0x1F1C1C1E);
        div.addView(l1, new LinearLayout.LayoutParams(0, Math.max(1, Ui.dp(this, 1)), 1));
        TextView o = Ui.text(this, "o si te pasaron uno", 13, Ui.MUTED, 400);
        o.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        div.addView(o);
        div.addView(l2, new LinearLayout.LayoutParams(0, Math.max(1, Ui.dp(this, 1)), 1));
        card.addView(div, Ui.matchWrap(this, 18));

        card.addView(Ui.label(this, "Código de vinculación"), Ui.matchWrap(this, 18));
        EditText code = Ui.input(this, "K7Q-M2X-9PA", true);
        code.setTypeface(Ui.font(this, 600));
        code.setLetterSpacing(0.15f);
        code.setFilters(new InputFilter[]{new InputFilter.LengthFilter(13)});
        card.addView(code, Ui.matchWrap(this, 10));
        Button join = Ui.button(this, "Vincular", false);
        card.addView(join, Ui.matchWrap(this, 12));

        c.addView(grow());
        TextView foot = Ui.text(this, "Solo dos celulares pueden usar cada código.", 12, Ui.MUTED, 400);
        Ui.center(foot);
        c.addView(foot, Ui.matchWrap(this, 24));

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
                if (!ok) Toast.makeText(this, "No hay conexión. Probá de nuevo en un rato.", Toast.LENGTH_LONG).show();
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

    // ------------------------------------------------------------------ 2 · Tu código

    private void buildWait() {
        LinearLayout c = page(24);
        boolean creator = Store.creator(this);
        String code = Crypto.pretty(Store.code(this));

        ImageView back = Ui.roundGlass(this, R.drawable.ic_back, "Volver");
        back.setOnClickListener(v -> cancelCode());
        c.addView(back);

        c.addView(Ui.title(this, creator ? "Tu código" : "Conectando…", 34), Ui.matchWrap(this, 28));
        c.addView(Ui.text(this, creator
                ? "Pasáselo a la otra persona. Cuando lo ponga en su app, quedan vinculados y esta pantalla cambia sola."
                : "Le avisamos a la otra persona. Si tarda, pedile que abra la app en su celular.", 16, Ui.MUTED, 400), Ui.matchWrap(this, 10));

        LinearLayout card = Ui.column(this);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.glass(this, 32));
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 34), Ui.dp(this, 20), Ui.dp(this, 30));
        TextView big = Ui.text(this, code, 34, Ui.INK, 700);
        big.setLetterSpacing(0.09f);
        big.setTextIsSelectable(true);
        card.addView(big);
        LinearLayout pill = Ui.row(this);
        GradientDrawable pg = new GradientDrawable();
        pg.setColor(0x0F1C1C1E);
        pg.setCornerRadius(Ui.dp(this, 20));
        pill.setBackground(pg);
        pill.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        pill.addView(Ui.dot(this, Ui.WAIT, 8));
        TextView pt = Ui.text(this, creator ? "Esperando a la otra persona…" : "Esperando confirmación…", 14, 0xC71C1C1E, 500);
        pt.setPadding(Ui.dp(this, 8), 0, 0, 0);
        pill.addView(pt);
        card.addView(pill, Ui.wrap(this, 18));
        c.addView(card, Ui.matchWrap(this, 32));

        if (creator) {
            LinearLayout share = Ui.iconButton(this, R.drawable.ic_share, "Compartir código", true);
            share.setOnClickListener(v -> {
                Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "Instalá Acá Estoy y poné este código: " + code);
                startActivity(Intent.createChooser(s, "Compartir código"));
            });
            c.addView(share, Ui.matchWrap(this, 20));
            LinearLayout copy = Ui.iconButton(this, R.drawable.ic_copy, "Copiar", false);
            copy.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Código", code));
                Toast.makeText(this, "Código copiado", Toast.LENGTH_SHORT).show();
            });
            c.addView(copy, Ui.matchWrap(this, 12));
        } else {
            Button again = Ui.button(this, "Volver a avisar", true);
            again.setOnClickListener(v -> Net.send(this, "hello", "", null, ok ->
                    Toast.makeText(this, ok ? "Aviso enviado" : "No hay conexión", Toast.LENGTH_SHORT).show()));
            c.addView(again, Ui.matchWrap(this, 20));
        }
        c.addView(grow());
        TextView cancel = Ui.text(this, "Cancelar", 15, 0xB31C1C1E, 500);
        cancel.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        cancel.setOnClickListener(v -> cancelCode());
        LinearLayout.LayoutParams cl = Ui.wrap(this, 16);
        cl.gravity = Gravity.CENTER_HORIZONTAL;
        c.addView(cancel, cl);
    }

    private void cancelCode() {
        Store.reset(this);
        ListenService.stop(this);
        render();
    }

    // ------------------------------------------------------------------ 3 · Inicio

    private void buildMain() {
        LinearLayout c = Ui.column(this);
        c.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
        frame.addView(c, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Encabezado
        LinearLayout head = Ui.row(this);
        avatar = Ui.text(this, "", 18, Ui.INK, 700);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(new Ui.Glass(this, 23, true));
        head.addView(avatar, Ui.lp(Ui.dp(this, 46), Ui.dp(this, 46)));
        LinearLayout names = Ui.column(this);
        names.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        partnerLabel = Ui.text(this, "", 20, Ui.INK, 700);
        partnerLabel.setLetterSpacing(-0.015f);
        partnerLabel.setSingleLine(true);
        names.addView(partnerLabel);
        LinearLayout st = Ui.row(this);
        statusDot = Ui.dot(this, Ui.OK, 7);
        st.addView(statusDot);
        statusLabel = Ui.text(this, "", 13, Ui.MUTED, 400);
        statusLabel.setPadding(Ui.dp(this, 6), 0, 0, 0);
        st.addView(statusLabel);
        names.addView(st, Ui.wrap(this, 4));
        head.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        ImageView more = Ui.roundGlass(this, R.drawable.ic_more, "Más opciones");
        more.setOnClickListener(this::showMenu);
        head.addView(more);
        c.addView(head);

        // Permisos que faltan
        LinearLayout pb = Ui.column(this);
        pb.setBackground(Ui.glass(this, 20));
        int pp = Ui.dp(this, 16);
        pb.setPadding(pp, pp, pp, pp);
        permsText = Ui.text(this, "", 14, Ui.INK, 400);
        pb.addView(permsText);
        Button fix = Ui.button(this, "Arreglar", true);
        fix.setOnClickListener(v -> fixNextPermission());
        pb.addView(fix, Ui.matchWrap(this, 12));
        permsBox = pb;
        c.addView(pb, Ui.matchWrap(this, 14));

        // Botón de toque
        FrameLayout tq = new FrameLayout(this);
        View ring1 = new View(this);
        GradientDrawable r1 = new GradientDrawable();
        r1.setShape(GradientDrawable.OVAL);
        r1.setStroke(Math.max(1, Ui.dp(this, 1)), 0x101C1C1E);
        ring1.setBackground(r1);
        tq.addView(ring1, new FrameLayout.LayoutParams(Ui.dp(this, 232), Ui.dp(this, 232), Gravity.CENTER));
        View ring2 = new View(this);
        GradientDrawable r2 = new GradientDrawable();
        r2.setShape(GradientDrawable.OVAL);
        r2.setStroke(Math.max(1, Ui.dp(this, 1)), 0x1A1C1C1E);
        ring2.setBackground(r2);
        tq.addView(ring2, new FrameLayout.LayoutParams(Ui.dp(this, 206), Ui.dp(this, 206), Gravity.CENTER));
        LinearLayout orb = Ui.column(this);
        orb.setGravity(Gravity.CENTER);
        orb.setBackground(Ui.pressable(new Ui.Orb(this)));
        orb.setClickable(true);
        orb.setFocusable(true);
        orb.setContentDescription("Mandar un toque");
        orb.addView(Ui.icon(this, R.drawable.ic_mark, Ui.INK, 64));
        TextView tl = Ui.text(this, "TOQUE", 15, Ui.INK, 700);
        tl.setLetterSpacing(0.14f);
        orb.addView(tl, Ui.wrap(this, 8));
        orb.setOnClickListener(this::sendToque);
        tq.addView(orb, new FrameLayout.LayoutParams(Ui.dp(this, 180), Ui.dp(this, 180), Gravity.CENTER));
        LinearLayout.LayoutParams tql = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 232));
        tql.topMargin = Ui.dp(this, 22);
        c.addView(tq, tql);
        hint = Ui.text(this, "", 14, Ui.MUTED, 400);
        Ui.center(hint);
        c.addView(hint, Ui.matchWrap(this, 14));

        // Historial
        historyScroll = new ScrollView(this);
        historyScroll.setBackground(Ui.glass(this, 28));
        historyScroll.setClipToOutline(true);
        historyScroll.setVerticalScrollBarEnabled(false);
        historyList = Ui.column(this);
        int hp = Ui.dp(this, 16);
        historyList.setPadding(hp, Ui.dp(this, 6), hp, hp);
        historyScroll.addView(historyList);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        hl.topMargin = Ui.dp(this, 20);
        c.addView(historyScroll, hl);

        // Escribir: abre un cuadro arriba de todo, así el teclado nunca lo tapa
        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.pressable(new Ui.Glass(this, 26, false)));
        bar.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 6), 0);
        bar.setMinimumHeight(Ui.dp(this, 56));
        bar.setClickable(true);
        bar.setFocusable(true);
        bar.setContentDescription("Escribir un mensaje");
        TextView ph = Ui.text(this, "Escribile algo…", 16, 0x6B1C1C1E, 500);
        bar.addView(ph, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        ImageView send = new ImageView(this);
        send.setImageResource(R.drawable.ic_arrow_up);
        send.setImageTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        int sp = Ui.dp(this, 13);
        send.setPadding(sp, sp, sp, sp);
        GradientDrawable sg = new GradientDrawable();
        sg.setShape(GradientDrawable.OVAL);
        sg.setColor(Ui.INK);
        send.setBackground(sg);
        send.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        bar.addView(send, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44)));
        bar.setOnClickListener(v -> openComposer());
        c.addView(bar, Ui.matchWrap(this, 14));
    }

    private View composer;

    /** Cuadro para escribir, pegado arriba de la pantalla. */
    private void openComposer() {
        if (composer != null) return;
        LinearLayout box = Ui.column(this);
        box.setBackground(new Ui.Backdrop());
        box.setClickable(true);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));

        LinearLayout top = Ui.row(this);
        TextView cancel = Ui.text(this, "Cancelar", 16, 0xB31C1C1E, 500);
        cancel.setPadding(0, Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        top.addView(cancel);
        TextView t = Ui.text(this, "Para " + Store.partnerName(this).split(" ")[0], 17, Ui.INK, 700);
        t.setGravity(Gravity.CENTER);
        top.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button go = Ui.button(this, "Enviar", true);
        go.setMinHeight(Ui.dp(this, 44));
        go.setMinimumHeight(Ui.dp(this, 44));
        go.setTextSize(15);
        go.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
        top.addView(go, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44)));
        box.addView(top);

        EditText e = Ui.input(this, "Escribile algo…", false);
        e.setBackground(new Ui.Glass(this, 22, false));
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        e.setSingleLine(false);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setMinLines(4);
        e.setMaxLines(8);
        e.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        box.addView(e, Ui.matchWrap(this, 14));

        frame.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        composer = box;
        e.requestFocus();
        e.postDelayed(() -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(e, InputMethodManager.SHOW_IMPLICIT), 150);

        cancel.setOnClickListener(v -> closeComposer(e));
        go.setOnClickListener(v -> {
            String txt = e.getText().toString().trim();
            if (txt.isEmpty()) return;
            Net.sendUser(this, "msg", txt, ok -> {
                if (!ok) Toast.makeText(this, "No se pudo enviar. ¿Tenés internet?", Toast.LENGTH_LONG).show();
            });
            closeComposer(e);
        });
    }

    private void closeComposer(EditText e) {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(e.getWindowToken(), 0);
        if (composer != null) frame.removeView(composer);
        composer = null;
    }

    @Override
    public void onBackPressed() {
        if (composer != null) {
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(composer.getWindowToken(), 0);
            frame.removeView(composer);
            composer = null;
            return;
        }
        super.onBackPressed();
    }

    private void sendToque(View v) {
        long now = System.currentTimeMillis();
        if (now - lastToque < 1500) return;
        lastToque = now;
        AnimatorSet a = new AnimatorSet();
        a.playTogether(ObjectAnimator.ofFloat(v, "scaleX", 1f, 0.9f, 1.04f, 1f),
                ObjectAnimator.ofFloat(v, "scaleY", 1f, 0.9f, 1.04f, 1f));
        a.setDuration(450);
        a.start();
        try {
            Vibrator vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            vib.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) { }
        Net.sendUser(this, "toque", "", ok -> {
            if (!ok) Toast.makeText(this, "No se pudo enviar. ¿Tenés internet?", Toast.LENGTH_LONG).show();
        });
    }

    private void updateMain() {
        String pn = Store.partnerName(this);
        partnerLabel.setText(pn);
        avatar.setText(pn.isEmpty() ? "" : pn.substring(0, 1).toUpperCase(Locale.getDefault()));
        hint.setText("Tocá para avisarle que pensás en " + pn.split(" ")[0]);
        boolean on = Hub.connected;
        ((GradientDrawable) statusDot.getBackground()).setColor(on ? Ui.OK : Ui.WAIT);
        statusLabel.setText(on ? "Conectados" : "Conectando…");

        String missing = missingPermissionsText();
        permsBox.setVisibility(missing == null ? View.GONE : View.VISIBLE);
        if (missing != null) permsText.setText(missing);

        JSONArray h = Store.history(this);
        boolean grew = h.length() != lastHistoryLen;
        lastHistoryLen = h.length();
        historyList.removeAllViews();
        if (h.length() == 0) {
            TextView e = Ui.text(this, "Acá van a aparecer los toques y mensajes.", 14, Ui.MUTED, 400);
            Ui.center(e);
            historyList.addView(e, Ui.matchWrap(this, 16));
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
        boolean toque = "toque".equals(type);
        LinearLayout row = Ui.column(this);
        row.setLayoutParams(Ui.matchWrap(this, 10));

        if ("sys".equals(type)) {
            TextView t = Ui.text(this, o.optString("x"), 13, Ui.MUTED, 500);
            Ui.center(t);
            row.addView(t);
            return row;
        }
        row.setGravity(mine ? Gravity.END : Gravity.START);
        int fg = mine ? Color.WHITE : Ui.INK;
        LinearLayout b = Ui.row(this);
        GradientDrawable bg = new GradientDrawable();
        float big = Ui.dp(this, 20), small = Ui.dp(this, 6);
        bg.setCornerRadii(mine ? new float[]{big, big, big, big, small, small, big, big}
                : new float[]{big, big, big, big, big, big, small, small});
        if (mine) bg.setColor(Ui.INK);
        else { bg.setColor(0xCCFFFFFF); bg.setStroke(Math.max(1, Ui.dp(this, 1)), 0x0F1C1C1E); }
        b.setBackground(bg);
        b.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        if (toque) {
            b.addView(Ui.icon(this, R.drawable.ic_stat, fg, 16));
            TextView t = Ui.text(this, "Toque", 15, fg, 600);
            t.setPadding(Ui.dp(this, 6), 0, 0, 0);
            b.addView(t);
        } else {
            TextView t = Ui.text(this, o.optString("x"), 15, fg, mine ? 500 : 400);
            t.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.66));
            t.setTextIsSelectable(true);
            b.addView(t);
        }
        row.addView(b, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        String meta = when(o.optLong("ts"));
        if (mine) {
            int s = o.optInt("s");
            if (s == Store.SENDING) meta += " · Enviando…";
            else if (s == Store.SENT) meta += " · Enviado";
            else if (s == Store.DELIVERED) meta += " · Le llegó";
            else meta += " · No se envió";
        }
        TextView m = Ui.text(this, meta, 11, Ui.MUTED, 400);
        m.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), 0);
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
        pm.getMenu().add(0, 4, 0, "Ver código");
        pm.getMenu().add(0, 1, 0, "Cambiar mi nombre");
        pm.getMenu().add(0, 2, 1, "Borrar historial");
        pm.getMenu().add(0, 3, 2, "Desvincular");
        pm.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) changeName();
            else if (item.getItemId() == 2) {
                Store.p(this).edit().remove("hist").commit();
                render();
            } else if (item.getItemId() == 3) confirmUnlink();
            else if (item.getItemId() == 4) showCode();
            return true;
        });
        pm.show();
    }

    private void showCode() {
        String code = Crypto.pretty(Store.code(this));
        new AlertDialog.Builder(this)
                .setTitle("Código: " + code)
                .setMessage("Si alguno de los dos reinstala la app, pone este mismo código en “Si te pasaron uno” y se vuelven a conectar.")
                .setPositiveButton("Copiar", (d, w) -> {
                    ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Código", code));
                    Toast.makeText(this, "Código copiado", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cerrar", null)
                .show();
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
        if (!notifOk()) sb.append("• Permitir notificaciones\n");
        if (!batteryOk()) sb.append("• Funcionar sin restricción de batería\n");
        if (!fullScreenOk()) sb.append("• Encender la pantalla al recibir un toque\n");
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
