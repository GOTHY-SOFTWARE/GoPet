package com.gothysoftware.gopet;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.net.http.HttpResponseCache;
import android.provider.MediaStore;
import android.util.LruCache;
import android.widget.ImageView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;

/** Sacar, elegir, achicar y mostrar fotos y videos. */
final class Photos {
    private Photos() {}

    static final int CAMERA = 10, PICK = 11;
    private static final int SIDE = 1600;
    private static final int MAX_VIDEO = 60 * 1024 * 1024;

    /** A dónde va el archivo: una vez de una tarea o el día (taskId null). */
    static final class Target {
        final String mission, day, taskId;
        final int slot;
        boolean video;
        String file;

        Target(String mission, String day, String taskId, int slot) {
            this.mission = mission;
            this.day = day;
            this.taskId = taskId;
            this.slot = slot;
        }

        void save() { Prefs.capture(Api.json("mission", mission, "day", day, "task", taskId, "slot", slot, "video", video, "file", file).toString()); }

        static Target restore() {
            if (Prefs.capture() == null) return null;
            try {
                JSONObject o = new JSONObject(Prefs.capture());
                Target t = new Target(o.getString("mission"), o.getString("day"), o.isNull("task") ? null : o.getString("task"), o.getInt("slot"));
                t.video = o.getBoolean("video");
                t.file = o.isNull("file") ? null : o.getString("file");
                return t;
            } catch (JSONException e) {
                return null;
            }
        }

        JSONObject json(String type) {
            JSONObject o = Api.json("type", type);
            if (taskId != null) {
                Api.put(o, "taskId", taskId);
                Api.put(o, "slot", slot);
            }
            return o;
        }
    }

    /** Abre la cámara del celular. Devuelve false si no hay ninguna. */
    static boolean capture(MainActivity a, Target t, boolean video) {
        clean(a);
        File f = new File(CaptureProvider.dir(a), "gopet-" + System.currentTimeMillis() + (video ? ".mp4" : ".jpg"));
        t.video = video;
        t.file = f.getName();
        Uri uri = CaptureProvider.uri(f);
        Intent i = new Intent(video ? MediaStore.ACTION_VIDEO_CAPTURE : MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, uri);
        i.setClipData(android.content.ClipData.newRawUri(null, uri));
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (video) i.putExtra(MediaStore.EXTRA_DURATION_LIMIT, 30).putExtra(MediaStore.EXTRA_SIZE_LIMIT, (long) MAX_VIDEO);
        t.save();
        try {
            a.startActivityForResult(i, CAMERA);
            return true;
        } catch (ActivityNotFoundException e) {
            Prefs.capture(null);
            return false;
        }
    }

    /** true si la cámara dejó el archivo donde se le pidió (algunas lo guardan en la galería y devuelven dónde). */
    static boolean taken(Context c, Target t) { return t.file != null && new File(CaptureProvider.dir(c), t.file).length() > 0; }

    static void pick(MainActivity a, Target t) {
        t.file = null;
        t.save();
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        a.startActivityForResult(i, PICK);
    }

    private static void clean(Context c) {
        File[] old = CaptureProvider.dir(c).listFiles();
        if (old != null) for (File f : old) if (System.currentTimeMillis() - f.lastModified() > 60 * 60 * 1000) f.delete();
    }

    /**
     * Deja el archivo listo para mandar (fuera del hilo principal). Las fotos se achican y se
     * guardan de nuevo: así viajan rápido y no llevan la ubicación donde se sacaron.
     */
    static File prepare(Context c, Target t, Uri picked) throws Api.Problem {
        File out = new File(CaptureProvider.dir(c), "send-" + System.currentTimeMillis() + (t.video ? ".mp4" : ".jpg"));
        try {
            if (picked == null) {
                File taken = new File(CaptureProvider.dir(c), t.file);
                if (!taken.exists() || taken.length() == 0) throw new Api.Problem(0, "La cámara no guardó nada. Probá de nuevo.");
                if (t.video) out = taken;
                else shrink(() -> new FileInputStream(taken), out);
            } else {
                String type = String.valueOf(c.getContentResolver().getType(picked));
                t.video = type.startsWith("video/");
                if (!t.video && !type.startsWith("image/")) throw new Api.Problem(0, "Elegí una foto o un video.");
                if (t.video) {
                    out = new File(CaptureProvider.dir(c), out.getName().replace(".jpg", ".mp4"));
                    copy(c.getContentResolver().openInputStream(picked), out);
                } else {
                    shrink(() -> c.getContentResolver().openInputStream(picked), out);
                }
            }
        } catch (IOException | SecurityException e) {
            throw new Api.Problem(0, "No se pudo leer el archivo. Probá con otro.");
        }
        if (t.video && out.length() > MAX_VIDEO) throw new Api.Problem(0, "El video es muy pesado. Mandá uno más corto, de hasta 30 segundos.");
        return out;
    }

    private static void copy(InputStream in, File out) throws IOException, Api.Problem {
        if (in == null) throw new IOException();
        try (InputStream from = in; OutputStream to = new FileOutputStream(out)) {
            byte[] buffer = new byte[65536];
            long total = 0;
            for (int n; (n = from.read(buffer)) > 0; ) {
                to.write(buffer, 0, n);
                total += n;
                if (total > MAX_VIDEO) break; // prepare() avisa que es muy pesado
            }
        }
    }

    interface Source { InputStream open() throws IOException; }

    private static void shrink(Source source, File out) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = source.open()) { BitmapFactory.decodeStream(in, null, o); }
        if (o.outWidth <= 0) throw new IOException();
        int longest = Math.max(o.outWidth, o.outHeight);
        o.inJustDecodeBounds = false;
        o.inSampleSize = Math.max(1, Integer.highestOneBit(longest / SIDE));
        int turn = 0;
        try (InputStream in = source.open()) {
            int orientation = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            turn = orientation == ExifInterface.ORIENTATION_ROTATE_90 ? 90 : orientation == ExifInterface.ORIENTATION_ROTATE_180 ? 180 : orientation == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        } catch (IOException e) {
            // Sin datos de orientación (capturas de pantalla, PNG): va derecha.
        }
        Bitmap b;
        try (InputStream in = source.open()) { b = BitmapFactory.decodeStream(in, null, o); }
        if (b == null) throw new IOException();
        float scale = Math.min(1f, SIDE / (float) Math.max(b.getWidth(), b.getHeight()));
        Matrix m = new Matrix();
        m.postScale(scale, scale);
        m.postRotate(turn);
        Bitmap ready = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        try (OutputStream to = new FileOutputStream(out)) { ready.compress(Bitmap.CompressFormat.JPEG, 84, to); }
    }

    // ------------------------------------------------------------ mostrar

    private static final LruCache<String, Bitmap> memory = new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 8)) {
        @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount(); }
    };

    /** Guarda en el celular lo ya bajado, para no gastar datos de nuevo. */
    static void installCache(Context c) {
        try {
            HttpResponseCache.install(new File(c.getCacheDir(), "http"), 60 * 1024 * 1024);
        } catch (IOException e) {
            // Sin lugar: se baja cada vez.
        }
    }

    static void clear(Context c) {
        memory.evictAll();
        HttpResponseCache cache = HttpResponseCache.getInstalled();
        Api.pool.execute(() -> {
            try {
                if (cache != null) cache.delete();
            } catch (IOException e) {
                // Android lo borra cuando necesite lugar.
            }
            installCache(c.getApplicationContext());
        });
    }

    static void into(ImageView view, String url, int side, Runnable failed) {
        String key = side + url;
        view.setTag(key);
        Bitmap ready = memory.get(key);
        if (ready != null) {
            view.setImageBitmap(ready);
            return;
        }
        Api.pool.execute(() -> {
            Bitmap b = null;
            HttpURLConnection c = null;
            try {
                c = Api.open("GET", url);
                byte[] bytes = Api.all(c.getInputStream());
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
                o.inJustDecodeBounds = false;
                o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, Math.max(o.outWidth, o.outHeight) / side)));
                b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            } catch (IOException e) {
                // Se avisa abajo.
            } finally {
                if (c != null) c.disconnect();
            }
            Bitmap result = b;
            Api.main.post(() -> {
                if (result != null) memory.put(key, result);
                if (!key.equals(view.getTag())) return;
                if (result != null) view.setImageBitmap(result);
                else if (failed != null) failed.run();
            });
        });
    }
}
