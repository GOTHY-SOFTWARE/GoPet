package com.gothysoftware.gopet;

import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;

import org.json.JSONObject;

/** Registro e ingreso: rol, mail, código y (la primera vez) nombre. */
final class Entry {
    private Entry() {}

    static final class Welcome extends Screen {
        @Override void build() {
            Art.Stamp logo = new Art.Stamp(a, true);
            logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            body.addView(logo, Ui.lp(104, 104, 0, 0, 0, 0, 12));
            title("Hola, soy GoPet");
            hint(Prefs.invite() == null ? "El cuidado de las mascotas, tildado en el momento." : "Entrá a tu cuenta y te conecto con la misión del QR.");
            body.addView(new View(a), Ui.lp(1, 12, 1, 0, 0, 0, 0));
            option(Art.HEART, "Encargo el cuidado", "Armo las tareas y me avisan", null, () -> a.push(new Email("owner")));
            option(Art.WALK, "Cuido mascotas", "Tildo lo que voy haciendo", null, () -> a.push(new Email("carer")));
        }
    }

    static final class Email extends Screen {
        private final String role;
        private String email = "";

        Email(String role) { this.role = role; }

        @Override void build() {
            title("¿Cuál es tu mail?");
            hint("Te mando un código para entrar. Si es tu primera vez, te creo la cuenta.");
            EditText e = field("nombre@mail.com", email, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 254, this::next);
            e.setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS);
            input = e;
            primary("Mandame el código", this::next);
        }

        private EditText input;

        private void next() {
            email = input.getText().toString().trim();
            send("POST", "/auth/start", Api.json("email", email), data -> a.push(new Code(role, email, data.optString("challengeId"))));
        }
    }

    static final class Code extends Screen {
        private final String role, email;
        private String challenge;
        private EditText input;

        Code(String role, String email, String challenge) {
            this.role = role;
            this.email = email;
            this.challenge = challenge;
        }

        @Override void build() {
            title("Escribí el código");
            hint("Son 6 números. Te los mandé a " + email + ".");
            input = field("000000", "", InputType.TYPE_CLASS_NUMBER, 6, this::check);
            input.setGravity(Gravity.CENTER);
            input.setTypeface(Ui.BLACK);
            input.setLetterSpacing(0.3f);
            input.setTextSize(34);
            input.setContentDescription("Código de 6 números");
            input.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int i, int j, int k) {}
                @Override public void onTextChanged(CharSequence s, int i, int j, int k) {}
                @Override public void afterTextChanged(Editable s) { if (s.length() == 6) check(); }
            });
            primary("Entrar", this::check);
            secondary("Mandar otro código", () -> send("POST", "/auth/start", Api.json("email", email), data -> {
                challenge = data.optString("challengeId");
                input.setText("");
                error("Listo, te mandé otro.");
            }));
        }

        private void check() {
            String code = input.getText().toString();
            if (code.length() != 6) {
                error("Faltan números: son 6.");
                return;
            }
            verify(this, challenge, code, null, role);
        }
    }

    static final class Name extends Screen {
        private final String role, challenge, code;
        private EditText input;

        Name(String role, String challenge, String code) {
            this.role = role;
            this.challenge = challenge;
            this.code = code;
        }

        @Override void build() {
            title("¿Cómo te llamás?");
            hint(role.equals("owner") ? "Así te van a ver las personas que invites." : "Así te va a ver quien te encarga las mascotas.");
            input = field("Tu nombre", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 60, this::next);
            primary("Crear mi cuenta", this::next);
        }

        private void next() {
            String name = input.getText().toString().trim();
            if (name.length() < 2) error("Escribí tu nombre.");
            else verify(this, challenge, code, name, role);
        }
    }

    private static void verify(Screen s, String challenge, String code, String name, String role) {
        JSONObject json = Api.json("challengeId", challenge, "code", code, "role", role, "device", Build.MANUFACTURER + " " + Build.MODEL);
        if (name != null) Api.put(json, "name", name);
        MainActivity a = s.a;
        s.send("POST", "/auth/verify", json, data -> {
            if (data.optString("status").equals("needs_name")) {
                a.replace(new Name(role, challenge, code));
                return;
            }
            Prefs.login(data.optString("token"), data.optJSONObject("user"));
            a.loggedIn();
        });
    }
}
