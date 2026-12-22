package com.gothysoftware.gopet;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/** Lo que la app recuerda: la sesión, la última notificación recibida y las opciones de la persona. */
final class Prefs {
    private Prefs() {}

    static final int SOUND = 0, VIBRATE = 1, SILENT = 2;
    static final int AUTO = 0, DAY = 1, NIGHT = 2;

    private static SharedPreferences p;

    static void init(Context c) { p = c.getSharedPreferences("gopet", Context.MODE_PRIVATE); }

    // Sesión
    static String token() { return p.getString("token", null); }
    static boolean logged() { return token() != null; }
    static String userName() { return p.getString("name", ""); }
    static String userEmail() { return p.getString("email", ""); }
    static boolean owner() { return "owner".equals(p.getString("role", "owner")); }

    static void saveUser(JSONObject user) {
        p.edit().putString("name", user.optString("name")).putString("email", user.optString("email")).putString("role", user.optString("role", "owner")).apply();
    }

    static void login(String token, JSONObject user) {
        p.edit().putString("token", token).remove("lastEvent").apply();
        saveUser(user);
    }

    /** Las opciones de aspecto y avisos quedan: son del celular, no de la cuenta. */
    static void logout() {
        p.edit().remove("token").remove("name").remove("email").remove("lastEvent").remove("capture").remove("hasMissions").apply();
    }

    /** true si es dueño de alguna misión: recién ahí hace falta la conexión de los avisos. */
    static boolean hasMissions() { return p.getBoolean("hasMissions", false); }
    static void hasMissions(boolean v) { p.edit().putBoolean("hasMissions", v).apply(); }

    static String lastEvent() { return p.getString("lastEvent", ""); }
    static void lastEvent(String id) { p.edit().putString("lastEvent", id).apply(); }

    /** QR escaneado con la cámara del celular antes de entrar a la cuenta. */
    static String invite() { return p.getString("invite", null); }
    static void invite(String code) { p.edit().putString("invite", code).apply(); }

    /** Foto o video en curso: si Android cierra la app mientras está la cámara, se retoma al volver. */
    static String capture() { return p.getString("capture", null); }
    static void capture(String json) { p.edit().putString("capture", json).commit(); }

    static boolean askedNotices() { return p.getBoolean("askedNotices", false); }
    static void askedNotices(boolean v) { p.edit().putBoolean("askedNotices", v).apply(); }

    // Opciones
    static int theme() { return p.getInt("theme", AUTO); }
    static void theme(int v) { p.edit().putInt("theme", v).apply(); }
    /** 0 normal, 1 grande, 2 muy grande (se suma al tamaño que ya tenga el celular). */
    static int textSize() { return p.getInt("textSize", 0); }
    static void textSize(int v) { p.edit().putInt("textSize", v).apply(); }
    static boolean contrast() { return p.getBoolean("contrast", false); }
    static void contrast(boolean v) { p.edit().putBoolean("contrast", v).apply(); }

    static int notices() { return p.getInt("notices", SOUND); }
    static void notices(int v) { p.edit().putInt("notices", v).apply(); }
    static boolean longVibration() { return p.getBoolean("longVibration", false); }
    static void longVibration(boolean v) { p.edit().putBoolean("longVibration", v).apply(); }
    static boolean speak() { return p.getBoolean("speak", false); }
    static void speak(boolean v) { p.edit().putBoolean("speak", v).apply(); }
}
