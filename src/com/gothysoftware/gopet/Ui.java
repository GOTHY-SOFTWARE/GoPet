package com.gothysoftware.gopet;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Aspecto de GoPet: verde de plaza y amarillo pelota de tenis. El amarillo se guarda para la huella
 * (lo hecho) y, de noche, para el botón principal.
 */
final class Ui {
    private Ui() {}

    static int BG, SURFACE, LINE, TEXT, MUTED, PRIMARY, ON_PRIMARY, DANGER;
    static final int BALL = 0xFFDCEB4A, PINE = 0xFF14342B;
    /** Colores de las chapitas de las mascotas (siempre con letra PINE). */
    static final int[] TAGS = {0xFF8CCBF2, 0xFFFFA48F, 0xFFFFD25E, 0xFFC9B3F7, 0xFF8FDDB8, 0xFFE9C79B};

    static boolean night, contrast;
    static float density = 3f, textScale = 1f;

    static void load(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        textScale = new float[]{1f, 1.2f, 1.4f}[Prefs.textSize()];
        contrast = Prefs.contrast();
        int system = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        night = Prefs.theme() == Prefs.NIGHT || (Prefs.theme() == Prefs.AUTO && system == Configuration.UI_MODE_NIGHT_YES);
        if (night) {
            BG = 0xFF0F2620; SURFACE = 0xFF19392F; LINE = 0xFF3A6455; TEXT = 0xFFEDF6EF; MUTED = 0xFFAECABE;
            PRIMARY = BALL; ON_PRIMARY = PINE; DANGER = 0xFFFFB4A8;
        } else {
            BG = 0xFFEAF2EC; SURFACE = 0xFFFFFFFF; LINE = 0xFFB9CEC2; TEXT = PINE; MUTED = 0xFF4A675C;
            PRIMARY = 0xFF1B5A45; ON_PRIMARY = 0xFFFFFFFF; DANGER = 0xFFB3261E;
        }
        if (contrast && night) {
            BG = SURFACE = 0xFF000000; LINE = TEXT = MUTED = 0xFFFFFFFF; DANGER = 0xFFFFC9C0;
        } else if (contrast) {
            BG = SURFACE = 0xFFFFFFFF; LINE = TEXT = MUTED = 0xFF000000; PRIMARY = 0xFF003D29; DANGER = 0xFF8C0009;
        }
    }

    static int dp(float v) { return Math.round(v * density); }

    static GradientDrawable shape(int color, float radius, int line, float width) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (width > 0) g.setStroke(dp(width), line);
        return g;
    }

    static Drawable touch(GradientDrawable content) {
        return new RippleDrawable(ColorStateList.valueOf(night ? 0x33FFFFFF : 0x2214342B), content, null);
    }

    static final Typeface BLACK = Typeface.create("sans-serif-black", Typeface.NORMAL);
    static final Typeface BOLD = Typeface.create("sans-serif-medium", Typeface.BOLD);

    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * textScale);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.12f);
        return t;
    }

    static TextView bold(Context c, CharSequence s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(BOLD);
        return t;
    }

    /** Título de pantalla: una sola idea, bien grande. */
    static TextView title(Context c, CharSequence s) {
        // Con letra muy grande el título crece menos: si no, ocupa media pantalla.
        TextView t = text(c, s, 32 * (1 + (textScale - 1) * 0.4f) / textScale, TEXT);
        t.setTypeface(BLACK);
        t.setLetterSpacing(-0.02f);
        t.setLineSpacing(0, 1.0f);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        return t;
    }

    static TextView button(Context c, CharSequence s, boolean primary, Runnable click) {
        TextView t = bold(c, s, 18, primary ? ON_PRIMARY : TEXT);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(62));
        t.setPadding(dp(20), dp(12), dp(20), dp(12));
        t.setBackground(touch(primary ? shape(PRIMARY, 31, 0, 0) : shape(BG, 31, LINE, 2)));
        clickable(t, click);
        return t;
    }

    /** Toque + "botón" para los lectores de pantalla. */
    static void clickable(View v, Runnable click) {
        v.setOnClickListener(x -> click.run());
        v.setFocusable(true);
        role(v, "android.widget.Button", null);
    }

    /** Le dice a TalkBack qué es una vista propia y, si se puede marcar, si está marcada. */
    static void role(View v, String className, Boolean checked) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(className);
                if (checked != null) {
                    info.setCheckable(true);
                    info.setChecked(checked);
                }
            }
        });
    }

    static EditText field(Context c, String hint, String value) {
        EditText e = new EditText(c);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22 * textScale);
        e.setTextColor(TEXT);
        e.setHintTextColor(contrast ? MUTED : (MUTED & 0xFFFFFF) | 0xB0000000);
        e.setHint(hint);
        e.setText(value);
        e.setSelection(e.length());
        e.setMinHeight(dp(66));
        e.setPadding(dp(18), dp(12), dp(18), dp(12));
        e.setBackground(shape(SURFACE, 16, LINE, 2));
        e.setOnFocusChangeListener((v, focus) -> v.setBackground(shape(SURFACE, 16, focus ? PRIMARY : LINE, focus ? 3 : 2)));
        return e;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT, FULL = ViewGroup.LayoutParams.MATCH_PARENT;

    static LinearLayout.LayoutParams lp(int w, int h, float weight, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w > 0 ? dp(w) : w, h > 0 ? dp(h) : h, weight);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    static LinearLayout.LayoutParams top(int margin) { return lp(FULL, WRAP, 0, 0, margin, 0, 0); }
    static LinearLayout.LayoutParams fill() { return lp(0, WRAP, 1, 0, 0, 0, 0); }
}
