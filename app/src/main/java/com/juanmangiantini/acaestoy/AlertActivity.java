package com.juanmangiantini.acaestoy;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Aviso a pantalla completa (incluso bloqueado): fondo negro, ícono animado, nombre y fecha. Se cierra tocando. */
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
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        w.setStatusBarColor(Color.BLACK);
        w.setNavigationBarColor(Color.BLACK);
        w.getDecorView().setSystemUiVisibility(0);
        w.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        root = Ui.column(this);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);
        root.setOnClickListener(v -> finish());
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
        boolean toque = "toque".equals(i.getStringExtra("type"));
        String text = i.getStringExtra("text");
        long ts = i.getLongExtra("ts", System.currentTimeMillis());

        FrameLayout orbWrap = new FrameLayout(this);
        View ring = new View(this);
        GradientDrawable rg = new GradientDrawable();
        rg.setShape(GradientDrawable.OVAL);
        rg.setStroke(Math.max(1, Ui.dp(this, 1)), 0x2EFFFFFF);
        ring.setBackground(rg);
        orbWrap.addView(ring, new FrameLayout.LayoutParams(Ui.dp(this, 210), Ui.dp(this, 210), Gravity.CENTER));
        FrameLayout orb = new FrameLayout(this);
        orb.setBackground(new Ui.Orb(this));
        orb.addView(Ui.icon(this, R.drawable.ic_mark, Ui.INK, 76),
                new FrameLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76), Gravity.CENTER));
        orbWrap.addView(orb, new FrameLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 160), Gravity.CENTER));
        root.addView(orbWrap, Ui.lp(Ui.dp(this, 210), Ui.dp(this, 210)));
        ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(orb,
                PropertyValuesHolder.ofFloat("scaleX", 1f, 1.08f),
                PropertyValuesHolder.ofFloat("scaleY", 1f, 1.08f));
        pulse.setDuration(800);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.start();
        ObjectAnimator ringPulse = ObjectAnimator.ofPropertyValuesHolder(ring,
                PropertyValuesHolder.ofFloat("scaleX", 0.92f, 1.04f),
                PropertyValuesHolder.ofFloat("scaleY", 0.92f, 1.04f),
                PropertyValuesHolder.ofFloat("alpha", 1f, 0.3f));
        ringPulse.setDuration(800);
        ringPulse.setRepeatCount(ValueAnimator.INFINITE);
        ringPulse.setRepeatMode(ValueAnimator.REVERSE);
        ringPulse.start();

        TextView name = Ui.text(this, from, 30, Color.WHITE, 700);
        name.setLetterSpacing(-0.02f);
        Ui.center(name);
        root.addView(name, Ui.wrap(this, 40));

        String line = toque || text == null || text.isEmpty() ? "Está pensando en vos" : text;
        TextView sub = Ui.text(this, line, 15, 0xB3FFFFFF, 400);
        Ui.center(sub);
        sub.setPadding(Ui.dp(this, 32), 0, Ui.dp(this, 32), 0);
        root.addView(sub, Ui.matchWrap(this, 10));

        String date = new SimpleDateFormat("EEEE d 'de' MMMM · HH:mm", new Locale("es", "AR")).format(new Date(ts));
        TextView when = Ui.text(this, date.substring(0, 1).toUpperCase() + date.substring(1), 13, 0x80FFFFFF, 400);
        Ui.center(when);
        root.addView(when, Ui.wrap(this, 6));
    }
}
