package com.juanmangiantini.acaestoy;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Estilo "cristal" claro con tipografía Inter. */
final class Ui {
    static final int BG = 0xFFEDEDF1;
    static final int INK = 0xFF1C1C1E;
    static final int MUTED = 0x9E1C1C1E;
    static final int OK = 0xFF2FA35A;
    static final int WAIT = 0xFFC98A12;

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    // ---- Tipografía ----
    static Typeface font(Context c, int weight) {
        int id;
        if (weight >= 800) id = R.font.inter_extrabold;
        else if (weight >= 700) id = R.font.inter_bold;
        else if (weight >= 600) id = R.font.inter_semibold;
        else if (weight >= 500) id = R.font.inter_medium;
        else id = R.font.inter_regular;
        try { return c.getResources().getFont(id); } catch (Exception e) { return Typeface.DEFAULT; }
    }

    static TextView text(Context c, String s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(font(c, weight));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, 1.3f);
        return t;
    }

    static TextView title(Context c, String s, float sp) {
        TextView t = text(c, s, sp, INK, 800);
        t.setLetterSpacing(-0.024f);
        t.setLineSpacing(0, 1.12f);
        return t;
    }

    // ---- Cristal ----
    static final class Glass extends Drawable {
        private final float radius;
        private final boolean circle;
        private final float px;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint hair = new Paint(Paint.ANTI_ALIAS_FLAG);
        int fillColor = 0x8CFFFFFF;

        Glass(Context c, float radiusDp, boolean circle) {
            this.radius = dp(c, radiusDp);
            this.circle = circle;
            this.px = Math.max(1, dp(c, 1));
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(px);
            edge.setColor(0xE6FFFFFF);
            hair.setStyle(Paint.Style.STROKE);
            hair.setStrokeWidth(Math.max(1, px * 0.6f));
            hair.setColor(0x141C1C1E);
        }

        @Override
        public void draw(Canvas cv) {
            RectF r = new RectF(getBounds());
            float rad = circle ? Math.min(r.width(), r.height()) / 2f : radius;
            RectF outer = new RectF(r);
            outer.inset(hair.getStrokeWidth() / 2f, hair.getStrokeWidth() / 2f);
            fill.setColor(fillColor);
            cv.drawRoundRect(outer, rad, rad, fill);
            sheen.setShader(new LinearGradient(0, r.top, 0, r.top + r.height() * 0.55f,
                    0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            cv.drawRoundRect(outer, rad, rad, sheen);
            cv.drawRoundRect(outer, rad, rad, hair);
            RectF inner = new RectF(outer);
            inner.inset(px, px);
            float ir = Math.max(0, rad - px);
            cv.drawRoundRect(inner, ir, ir, edge);
        }

        @Override
        public void getOutline(Outline o) {
            float rad = circle ? Math.min(getBounds().width(), getBounds().height()) / 2f : radius;
            o.setRoundRect(getBounds(), rad);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Cristal con brillo radial (botón de toque). */
    static final class Orb extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint hair = new Paint(Paint.ANTI_ALIAS_FLAG);
        Orb(Context c) {
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(dp(c, 1.2f));
            edge.setColor(0xF2FFFFFF);
            hair.setStyle(Paint.Style.STROKE);
            hair.setStrokeWidth(dp(c, 0.7f));
            hair.setColor(0x1A1C1C1E);
        }
        @Override
        public void draw(Canvas cv) {
            RectF r = new RectF(getBounds());
            float cx = r.centerX(), cy = r.centerY(), rad = Math.min(r.width(), r.height()) / 2f;
            p.setShader(new RadialGradient(r.left + r.width() * 0.35f, r.top + r.height() * 0.28f, rad * 1.3f,
                    new int[]{0xF2FFFFFF, 0x66FFFFFF}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            cv.drawCircle(cx, cy, rad - hair.getStrokeWidth(), p);
            cv.drawCircle(cx, cy, rad - hair.getStrokeWidth(), hair);
            cv.drawCircle(cx, cy, rad - hair.getStrokeWidth() - edge.getStrokeWidth(), edge);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Fondo gris perla con dos brillos suaves. */
    static final class Backdrop extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override
        public void draw(Canvas cv) {
            RectF r = new RectF(getBounds());
            cv.drawColor(BG);
            float w = r.width(), h = r.height();
            float r1 = w * 0.56f;
            p.setShader(new RadialGradient(w * 0.13f, h * 0.10f, r1, 0xBFAEB7CB, 0x00AEB7CB, Shader.TileMode.CLAMP));
            cv.drawCircle(w * 0.13f, h * 0.10f, r1, p);
            float r2 = w * 0.62f;
            p.setShader(new RadialGradient(w * 1.02f, h * 0.89f, r2, 0xCCCDC5D9, 0x00CDC5D9, Shader.TileMode.CLAMP));
            cv.drawCircle(w * 1.02f, h * 0.89f, r2, p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    static void lightBars(Activity a) {
        Window w = a.getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(BG);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        w.setBackgroundDrawable(new Backdrop());
    }

    static Drawable glass(Context c, float radiusDp) { return new Glass(c, radiusDp, false); }

    static Drawable pressable(Drawable d) {
        return new RippleDrawable(ColorStateList.valueOf(0x1A1C1C1E), d, null);
    }

    // ---- Botones ----
    static Button button(Context c, String label, boolean dark) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        b.setTypeface(font(c, 600));
        b.setTextColor(dark ? Color.WHITE : INK);
        b.setStateListAnimator(null);
        Drawable bg;
        if (dark) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(INK);
            g.setCornerRadius(dp(c, 28));
            bg = new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, null);
        } else {
            bg = pressable(new Glass(c, 28, false));
        }
        b.setBackground(bg);
        b.setPadding(dp(c, 20), 0, dp(c, 20), 0);
        b.setMinHeight(dp(c, 54));
        b.setMinimumHeight(dp(c, 54));
        b.setGravity(Gravity.CENTER);
        return b;
    }

    /** Botón con ícono y texto centrados. */
    static LinearLayout iconButton(Context c, int iconRes, String label, boolean dark) {
        LinearLayout l = row(c);
        l.setGravity(Gravity.CENTER);
        l.setMinimumHeight(dp(c, 54));
        l.setPadding(dp(c, 20), 0, dp(c, 20), 0);
        if (dark) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(INK);
            g.setCornerRadius(dp(c, 28));
            l.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, null));
        } else {
            l.setBackground(pressable(new Glass(c, 28, false)));
        }
        l.setClickable(true);
        l.setFocusable(true);
        l.addView(icon(c, iconRes, dark ? Color.WHITE : INK, 20));
        TextView t = text(c, label, 17, dark ? Color.WHITE : INK, 600);
        LinearLayout.LayoutParams tp = lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.leftMargin = dp(c, 10);
        l.addView(t, tp);
        return l;
    }

    static ImageView icon(Context c, int res, int color, int sizeDp) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(color));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    /** Botón redondo de cristal con ícono (volver, más opciones). */
    static ImageView roundGlass(Context c, int res, String desc) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(INK));
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int p = dp(c, 12);
        v.setPadding(p, p, p, p);
        v.setBackground(pressable(new Glass(c, 22, true)));
        v.setContentDescription(desc);
        v.setClickable(true);
        v.setFocusable(true);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));
        return v;
    }

    static EditText input(Context c, String hint, boolean caps) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(0x6B1C1C1E);
        e.setTextColor(INK);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        e.setTypeface(font(c, 500));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xB3FFFFFF);
        g.setCornerRadius(dp(c, 16));
        g.setStroke(Math.max(1, dp(c, 1)), 0x1A1C1C1E);
        e.setBackground(g);
        e.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        e.setMinHeight(dp(c, 50));
        e.setSingleLine(true);
        e.setInputType(caps ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        return e;
    }

    static TextView label(Context c, String s) {
        TextView t = text(c, s, 13, MUTED, 600);
        t.setLetterSpacing(0.015f);
        return t;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams matchWrap(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, topDp);
        return p;
    }

    static LinearLayout.LayoutParams wrap(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, topDp);
        return p;
    }

    static void center(TextView t) { t.setGravity(Gravity.CENTER_HORIZONTAL); }

    static View dot(Context c, int color, int sizeDp) {
        View v = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        v.setBackground(g);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }
}
