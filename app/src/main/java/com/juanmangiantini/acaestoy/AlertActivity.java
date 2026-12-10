package com.juanmangiantini.acaestoy;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Toast;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Aviso a pantalla completa (incluso bloqueado): fondo negro, ícono animado, nombre y fecha. Se cierra tocando. */
public class AlertActivity extends Activity {
    private LinearLayout root;
    private boolean sent = false;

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
        w.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        root = Ui.column(this);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);
        root.setOnClickListener(v -> finish());
        setContentView(root);
        hideBars();
        // Cuando se apaga la pantalla, el aviso se cierra: al prenderla de nuevo está el bloqueo normal.
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        show(getIntent());
    }

    /** Después de devolver el toque: todo negro, brillo al mínimo, y el celu se apaga solo. */
    private void goDark() {
        for (int k = 0; k < root.getChildCount(); k++) root.getChildAt(k).animate().alpha(0f).setDuration(600).start();
        root.postDelayed(() -> {
            Window w = getWindow();
            w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.screenBrightness = 0.01f;
            w.setAttributes(lp);
        }, 650);
    }

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { finish(); }
    };

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(screenOff); } catch (Exception ignored) { }
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    /** Pantalla entera negra: sin barra de notificaciones ni botones de navegación. */
    @SuppressWarnings("deprecation")
    private void hideBars() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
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
        sent = false;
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
        orb.setClickable(true);
        orb.setContentDescription("Devolver toque");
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
        orb.setOnClickListener(v -> {
            if (sent) return;
            sent = true;
            v.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
            pulse.cancel();
            ringPulse.cancel();
            sub.setText("Le devolviste el toque");
            Net.sendUser(this, "toque", "", ok -> {
                if (!ok) Toast.makeText(getApplicationContext(), "No se pudo devolver el toque", Toast.LENGTH_SHORT).show();
            });
            v.animate().scaleX(1.25f).scaleY(1.25f).alpha(0f).setDuration(700).start();
            ring.animate().alpha(0f).setDuration(700).start();
            root.postDelayed(this::goDark, 1600);
        });

        TextView when = Ui.text(this, date.substring(0, 1).toUpperCase() + date.substring(1), 13, 0x80FFFFFF, 400);
        Ui.center(when);
        root.addView(when, Ui.wrap(this, 6));
    }
}
