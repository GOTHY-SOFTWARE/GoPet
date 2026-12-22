package com.gothysoftware.gopet;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsetsController;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/** Única actividad: una pila de pantallas. */
public final class MainActivity extends Activity {
    private final List<Screen> stack = new ArrayList<>();
    private FrameLayout holder;
    private boolean visible;
    private Runnable afterPermission;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ui.load(this);
        holder = new FrameLayout(this);
        setContentView(holder);
        paintBars();
        start();
        handle(getIntent());
        // Si Android cerró la app con la cámara abierta, la foto se retoma en onActivityResult.
    }

    /** Primera pantalla según haya sesión o no. */
    void start() {
        stack.clear();
        push(Prefs.logged() ? new Home() : new Entry.Welcome());
    }

    private void handle(Intent intent) {
        if (intent == null) return;
        Uri link = intent.getData();
        if (link != null && "gopet".equals(link.getScheme()) && link.getLastPathSegment() != null) {
            intent.setData(null);
            Prefs.invite(link.getLastPathSegment());
            if (Prefs.logged()) joinPending();
        }
        String mission = intent.getStringExtra("mission");
        if (mission != null && Prefs.logged()) {
            String day = intent.getStringExtra("day");
            intent.removeExtra("mission");
            start();
            push(new Day(mission, day == null ? "today" : day));
        }
    }

    /** Usa el QR que se escaneó antes de entrar (o con la cámara común). */
    boolean joinPending() {
        String code = Prefs.invite();
        if (code == null) return false;
        Prefs.invite(null);
        push(new Join.Joining(code));
        return true;
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
    }

    // ------------------------------------------------------------ navegación

    boolean isTop(Screen s) { return !stack.isEmpty() && top() == s; }
    boolean canGoBack(Screen s) { return stack.size() > 1 && stack.get(0) != s; }
    boolean isHome() { return stack.size() == 1; }
    private Screen top() { return stack.get(stack.size() - 1); }

    void push(Screen s) {
        if (!stack.isEmpty()) top().hidden();
        stack.add(s);
        show(1);
    }

    /** Cambia la pantalla actual por otra (el "atrás" no vuelve a esta). */
    void replace(Screen s) {
        top().hidden();
        stack.remove(stack.size() - 1);
        stack.add(s);
        show(1);
    }

    /** Vuelve `count` pantallas. */
    void pop(int count) {
        top().hidden();
        for (int i = 0; i < count && stack.size() > 1; i++) stack.remove(stack.size() - 1);
        show(-1);
    }

    /** Vuelve hasta la última pantalla de ese tipo (o al inicio). */
    void popTo(Class<? extends Screen> type) {
        int count = 0;
        for (int i = stack.size() - 1; i > 0 && !type.isInstance(stack.get(i)); i--) count++;
        pop(count);
    }

    /** Inicio y, encima, otra pantalla: para terminar un recorrido. */
    void home(Screen then) {
        top().hidden();
        while (stack.size() > 1) stack.remove(stack.size() - 1);
        if (then == null) show(-1);
        else {
            stack.add(then);
            show(1);
        }
    }

    private void show(int direction) {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(holder.getWindowToken(), 0);
        View next = top().render(this);
        holder.removeAllViews();
        holder.addView(next);
        next.setTranslationX(Ui.dp(28) * direction);
        next.setAlpha(0.3f);
        next.animate().translationX(0).alpha(1).setDuration(170).start();
        top().shown();
    }

    /** Redibuja la pantalla actual en el lugar. */
    void refresh() {
        View next = top().render(this);
        holder.removeAllViews();
        holder.addView(next);
    }

    @Override public void onBackPressed() {
        if (top().back()) return;
        if (stack.size() > 1) pop(1);
        else super.onBackPressed();
    }

    // ------------------------------------------------------------ aspecto

    /** Aplica día/noche, letra y contraste al momento. */
    void restyle() {
        Ui.load(this);
        paintBars();
        refresh();
    }

    @SuppressWarnings("deprecation")
    private void paintBars() {
        getWindow().getDecorView().setBackgroundColor(Ui.BG);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        if (Build.VERSION.SDK_INT >= 30) {
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(Ui.night ? 0 : light, light);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(Ui.night ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        restyle();
    }

    // ------------------------------------------------------------ conexión en vivo

    @Override protected void onStart() {
        super.onStart();
        visible = true;
        // Al volver, la cámara se abre de nuevo (o se nota el permiso recién dado).
        if (top() instanceof Join.Scan) refresh();
        Live.listener = mission -> { if (visible) top().changed(mission); };
        if (Prefs.logged()) {
            Live.acquire(this, "screen");
            LiveService.sync(this);
        }
    }

    @Override protected void onStop() {
        visible = false;
        Live.release("screen");
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (!stack.isEmpty()) top().hidden();
        super.onDestroy();
    }

    void loggedIn() {
        Live.acquire(this, "screen");
        LiveService.sync(this);
        start();
        joinPending();
    }

    void loggedOut() {
        Live.stop();
        Prefs.logout();
        LiveService.sync(this);
        getSystemService(NotificationManager.class).cancelAll();
        Photos.clear(this);
        start();
    }

    void sessionExpired() {
        if (!Prefs.logged()) return;
        loggedOut();
        top().error("Tu sesión venció. Entrá de nuevo.");
    }

    // ------------------------------------------------------------ permisos y cámara

    boolean has(String permission) { return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED; }

    /** Pide un permiso y sigue, lo hayan dado o no (quien llama vuelve a preguntar con has()). */
    void ask(String permission, Runnable then) {
        if (has(permission)) {
            then.run();
            return;
        }
        afterPermission = then;
        requestPermissions(new String[]{permission}, 1);
    }

    boolean noticesAllowed() { return getSystemService(NotificationManager.class).areNotificationsEnabled(); }

    void askNotices(Runnable then) {
        if (Build.VERSION.SDK_INT >= 33) ask(Manifest.permission.POST_NOTIFICATIONS, then);
        else then.run();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        Runnable then = afterPermission;
        afterPermission = null;
        if (then != null) then.run();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        Photos.Target target = Photos.Target.restore();
        Prefs.capture(null);
        if (result != RESULT_OK || target == null) return;
        Uri picked = data != null && (request == Photos.PICK || !Photos.taken(this, target)) ? data.getData() : null;
        if (request == Photos.PICK && picked == null) return;
        push(new Media.Sending(target, picked));
    }
}
