package com.gothysoftware.gopet;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.PowerManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * Conexión en vivo con la API (un GET que queda abierto). La comparten la pantalla, para
 * actualizarse sola, y el servicio de avisos, para que lleguen con la app cerrada.
 * Al conectarse pide lo que se perdió desde el último aviso recibido.
 */
final class Live {
    private Live() {}

    interface Listener { void changed(String mission); }

    /** La pantalla abierta (hilo principal). */
    static Listener listener;

    private static final long[] WAITS = {1000, 2000, 5000, 15000, 30000, 60000};
    private static final Object lock = new Object();
    private static final Set<String> holders = new HashSet<>();
    private static Thread thread;
    private static HttpURLConnection current;
    private static boolean watching;

    static void acquire(Context context, String who) {
        Context app = context.getApplicationContext();
        synchronized (lock) {
            holders.add(who);
            if (!watching) {
                watching = true;
                // Al volver la señal se reconecta enseguida, sin esperar el próximo intento.
                app.getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                    @Override public void onAvailable(Network network) {
                        synchronized (lock) { lock.notifyAll(); }
                    }
                });
            }
            if (thread == null) {
                thread = new Thread(() -> loop(app), "gopet-live");
                thread.start();
            }
        }
    }

    static void release(String who) {
        synchronized (lock) {
            holders.remove(who);
            if (holders.isEmpty()) cut();
        }
    }

    /** Cierra la conexión de la cuenta actual (al salir o cambiar de cuenta). */
    static void stop() {
        synchronized (lock) {
            holders.clear();
            cut();
        }
    }

    private static void cut() {
        HttpURLConnection c = current;
        if (c != null) Api.pool.execute(c::disconnect);
        lock.notifyAll();
    }

    private static boolean wanted() {
        synchronized (lock) { return !holders.isEmpty() && Prefs.logged(); }
    }

    private static void loop(Context app) {
        int failures = 0;
        while (true) {
            synchronized (lock) {
                if (holders.isEmpty() || !Prefs.logged()) {
                    thread = null;
                    return;
                }
            }
            long started = System.currentTimeMillis();
            boolean denied = false;
            try {
                denied = !listen(app);
            } catch (IOException | Api.Problem e) {
                // Sin señal o servidor reiniciando: se vuelve a intentar.
            }
            failures = System.currentTimeMillis() - started > 60000 ? 0 : failures + 1;
            synchronized (lock) {
                current = null;
                if (denied) holders.clear();
                if (!holders.isEmpty()) {
                    try {
                        lock.wait(WAITS[Math.min(failures, WAITS.length - 1)]);
                    } catch (InterruptedException e) {
                        thread = null;
                        return;
                    }
                }
            }
        }
    }

    /** Escucha hasta que se corte. Devuelve false si la sesión ya no sirve. */
    private static boolean listen(Context app) throws IOException, Api.Problem {
        HttpURLConnection c = Api.openApi("GET", "/stream");
        c.setRequestProperty("Accept", "text/event-stream");
        c.setReadTimeout(70000); // el servidor da señales de vida cada 25 s
        synchronized (lock) { current = c; }
        try {
            if (c.getResponseCode() == 401) return false;
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
            String event = "";
            for (String line; wanted() && (line = in.readLine()) != null; ) {
                if (line.startsWith("event: ")) event = line.substring(7);
                else if (line.startsWith("data: ")) handle(app, event, line.substring(6));
            }
            return true;
        } finally {
            c.disconnect();
        }
    }

    private static void handle(Context app, String event, String data) throws Api.Problem {
        PowerManager.WakeLock awake = app.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gopet:aviso");
        awake.acquire(20000); // con la pantalla apagada, que alcance a mostrar el aviso
        try {
            JSONObject json = new JSONObject(data);
            if (event.equals("ready")) {
                catchUp(app);
                changed(null);
            } else if (event.equals("notice")) {
                receive(app, json);
            } else if (event.equals("change")) {
                changed(json.optString("mission"));
            }
        } catch (JSONException e) {
            // Mensaje de una versión más nueva: se ignora.
        } finally {
            if (awake.isHeld()) awake.release();
        }
    }

    private static void changed(String mission) {
        Api.main.post(() -> { if (listener != null) listener.changed(mission); });
    }

    private static final String NONE = "000000000000000000000000";

    /** Trae los avisos perdidos. La primera vez en este celular solo anota por dónde va. */
    static synchronized void catchUp(Context app) throws Api.Problem {
        String last = Prefs.lastEvent();
        JSONArray events = Api.request("GET", "/events" + (last.isEmpty() ? "" : "?after=" + last), null).optJSONArray("events");
        if (events == null) return;
        if (last.isEmpty()) {
            Prefs.lastEvent(events.length() == 0 ? NONE : events.optJSONObject(events.length() - 1).optString("id", NONE));
            return;
        }
        for (int i = 0; i < events.length(); i++) receive(app, events.optJSONObject(i));
    }

    /** Los identificadores crecen con el tiempo: lo que ya se mostró no se repite. */
    private static synchronized void receive(Context app, JSONObject event) {
        String id = event.optString("id");
        if (id.compareTo(Prefs.lastEvent()) <= 0) return;
        Prefs.lastEvent(id);
        Notices.show(app, event);
    }
}
