package com.gothysoftware.gopet;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.PowerManager;

/** Ajustes: avisos, aspecto y cuenta. */
final class Settings extends Screen {
    @Override void build() {
        title("Ajustes");
        if (Prefs.owner() || Prefs.hasMissions()) option(Art.BELL, "Avisos", NoticeMode.NAMES[Prefs.notices()], null, () -> a.push(new NoticeMode()));
        option(Ui.night ? Art.MOON : Art.SUN, "Día y noche", Theme.NAMES[Prefs.theme()], null, () -> a.push(new Theme()));
        option(Art.LETTERS, "Letra y contraste", Reading.NAMES[Prefs.textSize()], null, () -> a.push(new Reading()));
        option(Art.PERSON, "Tu cuenta", Prefs.userName(), null, () -> a.push(new Account()));
    }

    static final class NoticeMode extends Screen {
        static final String[] NAMES = {"Con sonido", "Solo vibran", "En silencio"};
        private static final int[] ICONS = {Art.BELL, Art.VIBRATE, Art.MUTE};

        @Override void build() {
            title("¿Cómo llegan los avisos?");
            for (int i = 0; i < 3; i++) {
                int mode = i;
                option(ICONS[i], NAMES[i], null, Prefs.notices() == i, () -> {
                    Prefs.notices(mode);
                    redraw();
                });
            }
            if (!a.noticesAllowed()) {
                error("Los avisos están apagados en el celular.");
                primary("Prenderlos", () -> a.startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, a.getPackageName())));
            } else {
                primary("Probar", () -> Notices.test(a));
            }
            secondary("Más opciones", () -> a.push(new NoticeMore()));
        }
    }

    static final class NoticeMore extends Screen {
        @Override void build() {
            title("Que no se te pasen");
            option(Art.VIBRATE, "Vibración larga", "Se siente mejor en el bolsillo", Prefs.longVibration(), () -> {
                Prefs.longVibration(!Prefs.longVibration());
                redraw();
            });
            option(Art.SPEAKER, "Leerlos en voz alta", "Cuando están con sonido", Prefs.speak(), () -> {
                Prefs.speak(!Prefs.speak());
                redraw();
            });
            if (!a.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(a.getPackageName())) {
                hint("Si llegan tarde, dejá que GoPet siga atento con la pantalla apagada.");
                primary("Que lleguen siempre", this::keepAlive);
            }
        }

        @SuppressLint("BatteryLife")
        private void keepAlive() {
            try {
                a.startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + a.getPackageName())));
            } catch (ActivityNotFoundException e) {
                error("Este celular no tiene esa opción.");
            }
        }
    }

    static final class Theme extends Screen {
        static final String[] NAMES = {"Como el celular", "Siempre de día", "Siempre de noche"};
        private static final int[] ICONS = {Art.PHONE, Art.SUN, Art.MOON};

        @Override void build() {
            title("Día y noche");
            for (int i = 0; i < 3; i++) {
                int theme = i;
                option(ICONS[i], NAMES[i], null, Prefs.theme() == i, () -> {
                    Prefs.theme(theme);
                    a.restyle();
                });
            }
        }
    }

    static final class Reading extends Screen {
        static final String[] NAMES = {"Letra normal", "Letra grande", "Letra muy grande"};

        @Override void build() {
            title("Letra y contraste");
            for (int i = 0; i < 3; i++) {
                int size = i;
                option(Art.LETTERS, NAMES[i], null, Prefs.textSize() == i, () -> {
                    Prefs.textSize(size);
                    a.restyle();
                });
            }
            body.addView(new android.view.View(a), Ui.lp(1, 12, 0, 0, 0, 0, 0));
            option(Art.SUN, "Más contraste", "Blanco y negro, con bordes marcados", Prefs.contrast(), () -> {
                Prefs.contrast(!Prefs.contrast());
                a.restyle();
            });
        }
    }

    static final class Account extends Screen {
        @Override void build() {
            title(Prefs.userName());
            hint(Prefs.userEmail());
            boolean owner = Prefs.owner();
            option(Art.SWAP, owner ? "Ahora voy a cuidar" : "Ahora encargo el cuidado", owner ? "Para escanear el QR de otra persona" : "Para armar misiones y seguirlas", null,
                    () -> send("PATCH", "/me", Api.json("role", owner ? "carer" : "owner"), data -> {
                        Prefs.saveUser(data.optJSONObject("user"));
                        a.home(null);
                    }));
            option(Art.EXIT, "Cerrar sesión", null, null, () -> {
                // Aunque no haya internet se sale igual.
                Runnable out = a::loggedOut;
                Api.call("POST", "/auth/logout", null, data -> out.run(), problem -> out.run());
            });
            option(Art.TRASH, "Borrar mi cuenta", null, null, () -> a.push(new Confirm("¿Borrar tu cuenta?", "Se borran tus misiones, con su historial, y las fotos y videos que mandaste. No se puede deshacer.", "Sí, borrar todo",
                    s -> s.send("DELETE", "/me", null, data -> a.loggedOut()))));
        }
    }
}
