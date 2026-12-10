package com.juanmangiantini.acaestoy;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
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
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        root.setGravity(Gravity.CENTER);
        int pad = Ui.dp(this, 28);
        root.setPadding(pad, pad, pad, pad);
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

        TextView heart = Ui.text(this, toque ? "💛" : "💬", 96, Ui.TEXT, false);
        Ui.center(heart);
        root.addView(heart);
        ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(heart,
                PropertyValuesHolder.ofFloat("scaleX", 1f, 1.18f),
                PropertyValuesHolder.ofFloat("scaleY", 1f, 1.18f));
        pulse.setDuration(650);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.start();

        TextView title = Ui.text(this, toque ? from + "\nte mandó un toque" : from + " te escribió", 28, Ui.TEXT, true);
        Ui.center(title);
        root.addView(title, Ui.matchWrap(this, 24));

        if (!toque && text != null && !text.isEmpty()) {
            TextView msg = Ui.text(this, text, 22, Ui.TEXT, false);
            msg.setBackground(Ui.round(this, Ui.CARD, 22));
            int p = Ui.dp(this, 20);
            msg.setPadding(p, p, p, p);
            Ui.center(msg);
            root.addView(msg, Ui.matchWrap(this, 20));
        } else {
            TextView sub = Ui.text(this, "Está pensando en vos", 17, Ui.MUTED, false);
            Ui.center(sub);
            root.addView(sub, Ui.matchWrap(this, 8));
        }

        TextView when = Ui.text(this, new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ts)), 14, Ui.MUTED, false);
        Ui.center(when);
        root.addView(when, Ui.matchWrap(this, 12));

        Button back = Ui.button(this, "💛  Devolver toque", true);
        back.setOnClickListener(v -> {
            Net.sendUser(this, "toque", "", ok -> Toast.makeText(getApplicationContext(),
                    ok ? "💛 Toque enviado" : "No se pudo enviar el toque", Toast.LENGTH_SHORT).show());
            finish();
        });
        root.addView(back, Ui.matchWrap(this, 36));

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
        root.addView(reply, Ui.matchWrap(this, 12));

        Button close = Ui.button(this, "Cerrar", false);
        close.setOnClickListener(v -> finish());
        root.addView(close, Ui.matchWrap(this, 12));
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("focus", true));
        finish();
    }
}
