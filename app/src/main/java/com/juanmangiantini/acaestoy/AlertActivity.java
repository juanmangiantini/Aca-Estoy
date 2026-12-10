package com.juanmangiantini.acaestoy;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Pantalla completa que aparece (incluso bloqueado) cuando llega un toque o mensaje. */
public class AlertActivity extends Activity {
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Ui.lightBars(this);
        root = Ui.column(this);
        root.setFitsSystemWindows(true);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 28));
        setContentView(root);
        show(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        show(i);
    }

    private void show(Intent i) {
        Notifs.nm(this).cancel(Notifs.ALERT_ID);
        root.removeAllViews();
        String from = i.getStringExtra("from");
        if (from == null) from = Store.partnerName(this);
        String type = i.getStringExtra("type");
        String text = i.getStringExtra("text");
        long ts = i.getLongExtra("ts", System.currentTimeMillis());
        boolean toque = "toque".equals(type);
        String hour = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ts));

        View top = new View(this);
        root.addView(top, new LinearLayout.LayoutParams(1, 0, 1));

        FrameLayout orbWrap = new FrameLayout(this);
        View ring = new View(this);
        GradientDrawable rg = new GradientDrawable();
        rg.setShape(GradientDrawable.OVAL);
        rg.setStroke(Math.max(1, Ui.dp(this, 1)), 0x141C1C1E);
        ring.setBackground(rg);
        orbWrap.addView(ring, new FrameLayout.LayoutParams(Ui.dp(this, 210), Ui.dp(this, 210), Gravity.CENTER));
        FrameLayout orb = new FrameLayout(this);
        orb.setBackground(new Ui.Orb(this));
        View mark = Ui.icon(this, R.drawable.ic_mark, Ui.INK, 76);
        orb.addView(mark, new FrameLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76), Gravity.CENTER));
        orbWrap.addView(orb, new FrameLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 160), Gravity.CENTER));
        root.addView(orbWrap, Ui.lp(Ui.dp(this, 210), Ui.dp(this, 210)));
        ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(orb,
                PropertyValuesHolder.ofFloat("scaleX", 1f, 1.08f),
                PropertyValuesHolder.ofFloat("scaleY", 1f, 1.08f));
        pulse.setDuration(800);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.start();

        TextView title = Ui.title(this, toque ? from + "\nte mandó un toque" : from + "\nte escribió", 30);
        Ui.center(title);
        root.addView(title, Ui.matchWrap(this, 36));

        if (!toque && text != null && !text.isEmpty()) {
            TextView msg = Ui.text(this, text, 20, Ui.INK, 500);
            msg.setBackground(Ui.glass(this, 24));
            int p = Ui.dp(this, 20);
            msg.setPadding(p, p, p, p);
            Ui.center(msg);
            root.addView(msg, Ui.matchWrap(this, 20));
            TextView when = Ui.text(this, hour, 15, Ui.MUTED, 400);
            root.addView(when, Ui.wrap(this, 10));
        } else {
            TextView sub = Ui.text(this, "Está pensando en vos · " + hour, 17, Ui.MUTED, 400);
            root.addView(sub, Ui.wrap(this, 10));
        }

        View bottom = new View(this);
        root.addView(bottom, new LinearLayout.LayoutParams(1, 0, 1));

        LinearLayout back = Ui.iconButton(this, R.drawable.ic_stat, "Devolver toque", true);
        back.setOnClickListener(v -> {
            Net.sendUser(this, "toque", "", ok -> Toast.makeText(getApplicationContext(),
                    ok ? "Toque enviado" : "No se pudo enviar el toque", Toast.LENGTH_SHORT).show());
            finish();
        });
        root.addView(back, Ui.matchWrap(this, 0));

        LinearLayout two = Ui.row(this);
        Button reply = Ui.button(this, "Contestar", false);
        reply.setOnClickListener(v -> {
            KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            if (km.isKeyguardLocked()) {
                km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                    @Override public void onDismissSucceeded() { openMain(); }
                });
            } else {
                openMain();
            }
        });
        Button close = Ui.button(this, "Cerrar", false);
        close.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1);
        LinearLayout.LayoutParams c = new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1);
        c.leftMargin = Ui.dp(this, 12);
        two.addView(reply, a);
        two.addView(close, c);
        root.addView(two, Ui.matchWrap(this, 12));
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("focus", true));
        finish();
    }
}
