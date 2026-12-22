package com.gothysoftware.gopet;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;

import org.json.JSONObject;

/** Entrar a una misión, para cuidar o del lado del dueño: se escanea el QR o se escribe el código. */
final class Join {
    private Join() {}

    static final class Scan extends Screen {
        private boolean asked;
        private Scanner scanner;

        @Override void build() {
            if (!a.has(Manifest.permission.CAMERA)) {
                title("Necesito la cámara");
                hint("Es para leer el QR que te muestran.");
                primary("Permitir la cámara", () -> {
                    // Si ya dijo que no dos veces, Android no vuelve a preguntar: se abre el ajuste.
                    if (asked && !a.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
                        a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
                        return;
                    }
                    asked = true;
                    a.ask(Manifest.permission.CAMERA, this::redraw);
                });
                secondary("Escribir el código", () -> a.replace(new Type()));
                return;
            }
            hidden(); // si había otra vista previa, se cierra
            title("Apuntá al QR");
            scanner = new Scanner(a, code -> { if (a.isTop(this)) found(code); }, () -> { if (a.isTop(this)) error("No se pudo abrir la cámara. Escribí el código."); });
            scanner.setContentDescription("Cámara. Apuntá al código QR.");
            Ui.role(scanner, "android.view.View", null);
            body.addView(scanner, Ui.lp(Ui.FULL, 0, 1, 0, 20, 0, 0));
            secondary("Escribir el código", () -> a.replace(new Type()));
        }

        private void found(String text) {
            // Cualquier otro QR (un menú, un pago) se ignora con un aviso.
            if (!text.startsWith("gopet://unirme/")) {
                error("Ese QR no es de GoPet.");
                scanner.resume();
                return;
            }
            a.replace(new Joining(text));
        }

        @Override void hidden() {
            if (scanner != null) scanner.stop();
            scanner = null;
        }
    }

    static final class Type extends Screen {
        private EditText input;

        @Override void build() {
            title("Escribí el código");
            hint("Son 8 letras y números. Están abajo del QR.");
            input = field("ABCD 2345", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 12, this::next);
            input.setGravity(Gravity.CENTER);
            input.setLetterSpacing(0.1f);
            primary("Conectarme", this::next);
        }

        private void next() {
            send("POST", "/join", Api.json("code", input.getText().toString()), data -> done(a, data));
        }
    }

    /** Conectándose con un código ya leído. */
    static final class Joining extends Screen {
        private final String code;
        private boolean started, failed;

        Joining(String code) { this.code = code; }

        @Override void build() {
            title(failed ? "No me pude conectar" : "Conectando…");
            if (failed) primary("Escanear de nuevo", () -> a.replace(new Scan()));
        }

        @Override void shown() {
            if (started) return;
            started = true;
            send("POST", "/join", Api.json("code", code), data -> done(a, data));
        }

        @Override void failed(Api.Problem problem) {
            failed = true;
            redraw();
            error(problem.getMessage());
        }
    }

    private static void done(MainActivity a, JSONObject data) {
        JSONObject mission = data.optJSONObject("mission");
        boolean owner = mission.optString("role").equals("owner");
        if (owner) {
            Prefs.hasMissions(true);
            LiveService.sync(a);
        }
        // Con varias se muestran todas; y si falta preguntar por los avisos, lo hace el inicio.
        boolean many = data.optJSONArray("missions") != null && data.optJSONArray("missions").length() > 1;
        a.home(many || owner && Setup.Notify.needed(a) ? null : new Day(mission.optString("id"), "today"));
    }
}
