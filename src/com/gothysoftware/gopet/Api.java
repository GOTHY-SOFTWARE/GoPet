package com.gothysoftware.gopet;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Pedidos a la API de GoPet (PranaAPI, /gopet). */
final class Api {
    private Api() {}

    interface Ok { void run(JSONObject data); }
    interface Fail { void run(Problem problem); }
    interface Progress { void run(int percent); }

    /** Error con un mensaje listo para mostrar. status 0 = no hubo conexión. */
    static final class Problem extends Exception {
        final int status;
        Problem(int status, String message) { super(message); this.status = status; }
    }

    static String userAgent = "GoPet";
    static final Handler main = new Handler(Looper.getMainLooper());
    static final ExecutorService pool = Executors.newFixedThreadPool(4);

    /** Arma un objeto JSON: json("a", 1, "b", "x"). */
    static JSONObject json(Object... pairs) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i < pairs.length; i += 2) o.put((String) pairs[i], pairs[i + 1] == null ? JSONObject.NULL : pairs[i + 1]);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
        return o;
    }

    static void put(JSONObject o, String key, Object value) {
        try {
            o.put(key, value);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
    }

    static void call(String method, String path, JSONObject body, Ok ok, Fail fail) {
        pool.execute(() -> {
            try {
                JSONObject data = request(method, path, body);
                main.post(() -> ok.run(data));
            } catch (Problem e) {
                main.post(() -> fail.run(e));
            }
        });
    }

    static HttpURLConnection open(String method, String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(15000);
        c.setReadTimeout(40000);
        c.setRequestProperty("User-Agent", userAgent);
        return c;
    }

    static HttpURLConnection openApi(String method, String path) throws IOException {
        HttpURLConnection c = open(method, Config.API + path);
        if (Prefs.token() != null) c.setRequestProperty("Authorization", "Bearer " + Prefs.token());
        return c;
    }

    /** Pedido directo (fuera del hilo principal). */
    static JSONObject request(String method, String path, JSONObject body) throws Problem {
        HttpURLConnection c = null;
        try {
            c = openApi(method, path);
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setFixedLengthStreamingMode(bytes.length);
                c.getOutputStream().write(bytes);
            }
            return read(c);
        } catch (IOException e) {
            throw new Problem(0, "No hay conexión. Fijate si tenés internet y probá de nuevo.");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static JSONObject read(HttpURLConnection c) throws IOException, Problem {
        int status = c.getResponseCode();
        InputStream in = status < 400 ? c.getInputStream() : c.getErrorStream();
        String text = in == null ? "" : new String(all(in), StandardCharsets.UTF_8);
        JSONObject data;
        try {
            data = new JSONObject(text);
        } catch (JSONException e) {
            data = new JSONObject();
        }
        if (status >= 400) throw new Problem(status, data.optString("message", "El servidor no responde bien. Probá en un rato."));
        return data;
    }

    static byte[] all(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        in.close();
        return out.toByteArray();
    }

    /** Sube un archivo directo al almacenamiento con la firma que dio la API. Devuelve su identificador. */
    static String upload(JSONObject signed, File file, String mime, Progress progress) throws Problem {
        String edge = "gopet" + System.nanoTime();
        HttpURLConnection c = null;
        try {
            StringBuilder head = new StringBuilder();
            JSONObject fields = signed.getJSONObject("fields");
            for (Iterator<String> it = fields.keys(); it.hasNext(); ) {
                String key = it.next();
                head.append("--").append(edge).append("\r\nContent-Disposition: form-data; name=\"").append(key).append("\"\r\n\r\n").append(fields.get(key)).append("\r\n");
            }
            head.append("--").append(edge).append("\r\nContent-Disposition: form-data; name=\"file\"; filename=\"").append(file.getName()).append("\"\r\nContent-Type: ").append(mime).append("\r\n\r\n");
            byte[] start = head.toString().getBytes(StandardCharsets.UTF_8);
            byte[] end = ("\r\n--" + edge + "--\r\n").getBytes(StandardCharsets.UTF_8);

            c = open("POST", signed.getString("url"));
            c.setReadTimeout(120000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + edge);
            c.setFixedLengthStreamingMode(start.length + file.length() + end.length);
            DataOutputStream out = new DataOutputStream(c.getOutputStream());
            out.write(start);
            long sent = 0;
            byte[] buffer = new byte[32768];
            try (FileInputStream in = new FileInputStream(file)) {
                for (int n; (n = in.read(buffer)) > 0; ) {
                    out.write(buffer, 0, n);
                    sent += n;
                    int percent = (int) (sent * 100 / Math.max(1, file.length()));
                    main.post(() -> progress.run(percent));
                }
            }
            out.write(end);
            out.flush();
            if (c.getResponseCode() >= 400) throw new Problem(c.getResponseCode(), "No se pudo mandar el archivo. Probá de nuevo.");
            return new JSONObject(new String(all(c.getInputStream()), StandardCharsets.UTF_8)).getString("public_id");
        } catch (IOException e) {
            throw new Problem(0, "Se cortó la conexión mientras se mandaba. Probá de nuevo.");
        } catch (JSONException e) {
            throw new Problem(500, "No se pudo mandar el archivo. Probá de nuevo.");
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
