package com.gothysoftware.gopet;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import org.json.JSONObject;

import java.util.Locale;

/** Avisos al dueño: con sonido, solo vibración o en silencio. */
final class Notices {
    private Notices() {}

    static final int CONNECTION_ID = 1;
    private static final String CONNECTION = "connection";
    private static final long[] SHORT = {0, 250, 150, 250};
    private static final long[] LONG = {0, 900, 300, 900, 300, 900};

    /**
     * Android no deja cambiar un canal ya creado, así que hay uno por combinación y se deja solo el
     * que está en uso (en los ajustes del celular se ve una sola categoría de avisos).
     */
    private static String channel(NotificationManager m) {
        int mode = Prefs.notices();
        boolean strong = Prefs.longVibration() && mode != Prefs.SILENT;
        String id = "tasks" + mode + (strong ? "long" : "");
        for (NotificationChannel old : m.getNotificationChannels()) if (old.getId().startsWith("tasks") && !old.getId().equals(id)) m.deleteNotificationChannel(old.getId());

        NotificationChannel c = new NotificationChannel(id, "Tareas", mode == Prefs.SILENT ? NotificationManager.IMPORTANCE_LOW : NotificationManager.IMPORTANCE_HIGH);
        c.setDescription("Cuando quien cuida tilda una tarea o manda una foto");
        if (mode == Prefs.SOUND) {
            c.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build());
        } else {
            c.setSound(null, null);
        }
        c.enableVibration(mode != Prefs.SILENT);
        if (mode != Prefs.SILENT) c.setVibrationPattern(strong ? LONG : SHORT);
        m.createNotificationChannel(c);
        return id;
    }

    static void show(Context c, JSONObject event) {
        post(c, event.optString("id").hashCode(), event.optString("title"), event.optString("body"), event.optString("mission"), event.isNull("day") ? "today" : event.optString("day"));
    }

    static void test(Context c) { post(c, 2, "Así van a llegar", "Bruno tildó Paseo de la mañana.", null, null); }

    private static void post(Context c, int id, String title, String body, String mission, String day) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        String channel = channel(m);
        if (!m.areNotificationsEnabled()) return;
        Intent open = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (mission != null) open.putExtra("mission", mission).putExtra("day", day);
        m.notify(id, new Notification.Builder(c, channel)
                .setSmallIcon(R.drawable.ic_notice)
                .setColor(0xFF1B5A45)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setCategory(Notification.CATEGORY_STATUS)
                .setContentIntent(PendingIntent.getActivity(c, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .setAutoCancel(true)
                .build());
        if (Prefs.speak() && Prefs.notices() == Prefs.SOUND) Api.main.post(() -> speak(c.getApplicationContext(), title + ". " + body));
    }

    static Notification connection(Context c) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CONNECTION, "Conexión", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Mantiene a GoPet atento para avisarte en el momento");
        channel.setShowBadge(false);
        m.createNotificationChannel(channel);
        return new Notification.Builder(c, CONNECTION)
                .setSmallIcon(R.drawable.ic_notice)
                .setColor(0xFF1B5A45)
                .setContentTitle("GoPet está atento")
                .setContentText("Te avisamos cuando tilden una tarea.")
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true)
                .build();
    }

    private static TextToSpeech voice;

    /** Lee el aviso en voz alta (opción de accesibilidad). Usa la voz que tenga el celular. */
    private static void speak(Context c, String text) {
        // La huella, la cámara y los signos no se leen.
        String clean = text.replaceAll("[^\\p{L}\\p{N}\\p{Punct}\\s¡¿]", "");
        if (voice != null) {
            voice.speak(clean, TextToSpeech.QUEUE_ADD, null, "aviso");
            return;
        }
        voice = new TextToSpeech(c, status -> {
            if (voice == null) return;
            if (status != TextToSpeech.SUCCESS) {
                voice = null;
                return;
            }
            if (voice.setLanguage(new Locale("es", "AR")) < 0) voice.setLanguage(new Locale("es"));
            voice.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            voice.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { close(); }
                @Override public void onError(String id) { close(); }
            });
            voice.speak(clean, TextToSpeech.QUEUE_ADD, null, "aviso");
        });
    }

    private static void close() {
        Api.main.post(() -> {
            if (voice != null && !voice.isSpeaking()) {
                voice.shutdown();
                voice = null;
            }
        });
    }
}
