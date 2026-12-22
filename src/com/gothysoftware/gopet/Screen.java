package com.gothysoftware.gopet;

import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * Una pantalla: título, contenido y, abajo, uno o dos botones. build() se llama cada vez que se
 * muestra (también al volver o al cambiar el tema), así que el estado vive en los campos.
 */
abstract class Screen {
    MainActivity a;
    LinearLayout body, footer;
    private LinearLayout bar;
    private TextView error;
    private View root;
    private int waiting;
    private int scrollY;
    private ScrollView scroll;

    abstract void build();

    /** Ya se ve: acá se piden los datos. */
    void shown() {}
    /** Cambió una misión (null = se reconectó y puede haber cambiado cualquiera). */
    void changed(String mission) {}
    void hidden() {}
    /** true si la pantalla resolvió el "atrás" por su cuenta. */
    boolean back() { return false; }

    final View render(MainActivity activity) {
        a = activity;
        LinearLayout page = Ui.col(a);
        page.setBackgroundColor(Ui.BG);
        bar = Ui.row(a);
        bar.setPadding(Ui.dp(12), Ui.dp(8), Ui.dp(12), 0);
        bar.setMinimumHeight(Ui.dp(64));
        if (a.canGoBack(this)) bar.addView(iconButton(Art.BACK, "Volver", () -> a.onBackPressed()));
        View space = new View(a);
        bar.addView(space, Ui.lp(0, 1, 1, 0, 0, 0, 0));
        page.addView(bar, Ui.lp(Ui.FULL, Ui.WRAP, 0, 0, 0, 0, 0));

        scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        body = Ui.col(a);
        body.setPadding(Ui.dp(24), Ui.dp(8), Ui.dp(24), Ui.dp(20));
        scroll.addView(body);
        page.addView(scroll, Ui.lp(Ui.FULL, 0, 1, 0, 0, 0, 0));

        footer = Ui.col(a);
        footer.setPadding(Ui.dp(24), 0, Ui.dp(24), Ui.dp(20));
        error = Ui.bold(a, "", 16, Ui.DANGER);
        error.setGravity(Gravity.CENTER);
        error.setPadding(0, Ui.dp(10), 0, 0);
        error.setVisibility(View.GONE);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        footer.addView(error);
        page.addView(footer, Ui.lp(Ui.FULL, Ui.WRAP, 0, 0, 0, 0, 0));
        root = page;
        build();
        int y = scrollY;
        if (y > 0) scroll.post(() -> scroll.scrollTo(0, y));
        return page;
    }

    /** Vuelve a dibujar con los datos nuevos, sin moverse de lugar. */
    final void redraw() {
        if (a != null && a.isTop(this)) {
            scrollY = scroll.getScrollY();
            a.refresh();
        }
    }

    // ------------------------------------------------------------ piezas

    View iconButton(int icon, String label, Runnable click) {
        LinearLayout holder = Ui.row(a);
        holder.setGravity(Gravity.CENTER);
        holder.addView(new Art.Icon(a, icon, Ui.TEXT), Ui.lp(28, 28, 0, 0, 0, 0, 0));
        holder.setMinimumWidth(Ui.dp(52));
        holder.setMinimumHeight(Ui.dp(52));
        holder.setBackground(Ui.touch(Ui.shape(Ui.BG, 26, 0, 0)));
        holder.setContentDescription(label);
        Ui.clickable(holder, click);
        return holder;
    }

    void barButton(int icon, String label, Runnable click) { bar.addView(iconButton(icon, label, click)); }

    void title(String text) { body.addView(Ui.title(a, text), Ui.top(8)); }

    void hint(String text) { body.addView(Ui.text(a, text, 18, Ui.MUTED), Ui.top(10)); }

    TextView primary(String text, Runnable click) {
        TextView b = Ui.button(a, text, true, click);
        footer.addView(b, Ui.top(12));
        return b;
    }

    TextView secondary(String text, Runnable click) {
        TextView b = Ui.button(a, text, false, click);
        footer.addView(b, Ui.top(12));
        return b;
    }

    /** Opción grande con ícono. `checked` null = lleva a otra pantalla. */
    LinearLayout option(int icon, String name, String detail, Boolean checked, Runnable click) {
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(18), Ui.dp(14), Ui.dp(16), Ui.dp(14));
        row.setMinimumHeight(Ui.dp(76));
        boolean on = Boolean.TRUE.equals(checked);
        row.setBackground(Ui.touch(Ui.shape(Ui.SURFACE, 20, on ? Ui.PRIMARY : Ui.LINE, on ? 3 : 1.5f)));
        if (icon >= 0) row.addView(new Art.Icon(a, icon, Ui.TEXT), Ui.lp(32, 32, 0, 0, 0, 16, 0));
        LinearLayout texts = Ui.col(a);
        texts.addView(Ui.bold(a, name, 19, Ui.TEXT));
        if (detail != null && !detail.isEmpty()) texts.addView(Ui.text(a, detail, 16, Ui.MUTED));
        row.addView(texts, Ui.fill());
        if (checked == null) row.addView(new Art.Icon(a, Art.RIGHT, Ui.MUTED), Ui.lp(24, 24, 0, 8, 0, 0, 0));
        else {
            Art.Stamp stamp = new Art.Stamp(a, on);
            stamp.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(stamp, Ui.lp(34, 34, 0, 10, 0, 0, 0));
        }
        Ui.clickable(row, click);
        if (checked != null) Ui.role(row, "android.widget.CheckBox", on);
        body.addView(row, Ui.top(12));
        return row;
    }

    /** Campo de texto con el teclado abierto; "listo" en el teclado hace lo mismo que el botón. */
    EditText field(String hint, String value, int type, int max, Runnable done) {
        EditText e = Ui.field(a, hint, value);
        e.setInputType(type);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        boolean multi = (type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        if (!multi) {
            e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            e.setOnEditorActionListener((v, action, event) -> {
                done.run();
                return true;
            });
        }
        body.addView(e, Ui.top(24));
        e.requestFocus();
        e.postDelayed(() -> { if (a.isTop(this)) a.getSystemService(InputMethodManager.class).showSoftInput(e, 0); }, 250);
        return e;
    }

    static final int NAME = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;

    void error(String message) {
        if (error == null) return;
        error.setText(message == null ? "" : message);
        error.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    // ------------------------------------------------------------ datos

    /** Pedido a la API desde esta pantalla. Mientras tanto no se puede tocar dos veces. */
    void send(String method, String path, JSONObject json, Api.Ok ok) {
        if (waiting > 0) return;
        waiting++;
        error(null);
        footer.setAlpha(0.5f);
        call(method, path, json, data -> { waiting--; if (footer != null) footer.setAlpha(1); ok.run(data); }, true);
    }

    /** Pedido de datos en segundo plano: no traba los botones. */
    void load(String path, Api.Ok ok) { call("GET", path, null, ok, false); }

    private void call(String method, String path, JSONObject json, Api.Ok ok, boolean blocking) {
        MainActivity activity = a;
        Api.call(method, path, json, data -> { if (!activity.isDestroyed()) ok.run(data); }, problem -> {
            if (blocking) {
                waiting--;
                footer.setAlpha(1);
            }
            if (activity.isDestroyed()) return;
            if (problem.status == 401) activity.sessionExpired();
            else if (activity.isTop(this)) failed(problem);
        });
    }

    void failed(Api.Problem problem) { error(problem.getMessage()); }

    boolean busy() { return waiting > 0; }

    Context context() { return a; }
}
