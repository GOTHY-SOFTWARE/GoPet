package com.gothysoftware.gopet;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.TreeSet;

/**
 * Sumar a otras personas del lado del dueño: qué misiones, qué pueden hacer y el QR.
 * Quien crea la misión puede no ser el dueño de las mascotas. El nombre que le puso a la misión no
 * aparece en lo que ve o recibe la otra persona, ni en la pantalla del QR.
 */
final class Share {
    private Share() {}

    private static final String[] ACCESS = {"view", "edit"};
    private static final String[] NAMES = {"Solo mirar", "También modificar"};
    private static final String[] DETAILS = {"Ve las tareas y recibe los avisos", "Además cambia tareas, mascotas y quién cuida"};

    static String accessName(String access) { return NAMES[access.equals("edit") ? 1 : 0]; }

    /** Qué misiones comparte. `chosen`: la que ya estaba abierta, o null. */
    static final class Missions extends Screen {
        private final TreeSet<String> chosen = new TreeSet<>();
        private JSONArray missions;

        Missions(String chosen) { if (chosen != null) this.chosen.add(chosen); }

        @Override void build() {
            title("¿Qué misiones querés compartir?");
            if (missions == null) return;
            for (int i = 0; i < missions.length(); i++) {
                JSONObject m = missions.optJSONObject(i);
                String id = m.optString("id");
                option(Art.HEART, m.optString("name"), Setup.AddPet.names(m.optJSONArray("pets")), chosen.contains(id), () -> {
                    if (!chosen.remove(id)) chosen.add(id);
                    redraw();
                });
            }
            primary("Seguir", () -> {
                if (chosen.isEmpty()) error("Elegí al menos una misión.");
                else a.push(new Access(chosen));
            });
        }

        @Override void shown() {
            load("/missions", data -> {
                JSONArray all = data.optJSONArray("missions"), mine = new JSONArray();
                TreeSet<String> ids = new TreeSet<>();
                for (int i = 0; i < all.length(); i++) {
                    JSONObject m = all.optJSONObject(i);
                    if (!Setup.creator(m)) continue;
                    mine.put(m);
                    ids.add(m.optString("id"));
                }
                boolean first = missions == null;
                missions = mine;
                chosen.retainAll(ids);
                // Con una sola no hay nada que elegir.
                if (first && ids.size() == 1 && a.isTop(this)) a.replace(new Access(ids));
                else redraw();
            });
        }
    }

    static final class Access extends Screen {
        private final TreeSet<String> missions;

        Access(TreeSet<String> missions) { this.missions = new TreeSet<>(missions); }

        @Override void build() {
            title("¿Qué va a poder hacer?");
            for (int i = 0; i < 2; i++) {
                String access = ACCESS[i];
                option(i == 0 ? Art.HEART : Art.LIST, NAMES[i], DETAILS[i], null, () -> a.push(new Qr(missions, access)));
            }
            hint("Después lo podés cambiar.");
        }
    }

    static final class Qr extends Screen {
        private final TreeSet<String> missions;
        private final String access;
        private JSONObject invite;
        private String joined;

        Qr(TreeSet<String> missions, String access) {
            this.missions = missions;
            this.access = access;
        }

        private String what() {
            String can = access.equals("edit") ? "ver y modificar" : "ver";
            return can + (missions.size() == 1 ? " la misión" : " " + missions.size() + " misiones");
        }

        @Override void build() {
            if (joined != null) {
                Setup.stamp(this);
                title(joined + " ya está adentro");
                hint("Ya puede " + what() + " y le llegan los avisos.");
                primary("Listo", this::finish);
                return;
            }
            title("Que escanee este QR");
            hint("Va a poder " + what() + ". Lo escanea desde GoPet y sirve una sola vez.");
            Setup.qr(this, invite);
            primary("Mandar el código", () -> {
                if (invite != null) Setup.send(a, "Sumate en GoPet a las mascotas que organiza " + Prefs.userName() + " con este código: " + invite.optString("code"));
            });
            secondary("Listo", this::finish);
        }

        /** Vuelve a la lista de personas si se vino de ahí; si no, al inicio. */
        private void finish() { a.popTo(Members.class); }

        @Override void shown() {
            if (invite != null) {
                check();
                return;
            }
            send("POST", "/shares", Api.json("missions", new JSONArray(missions), "access", access), data -> {
                invite = data;
                redraw();
            });
        }

        @Override void changed(String id) { check(); }

        private void check() {
            if (invite == null || joined != null) return;
            load("/shares/" + invite.optString("code"), data -> {
                if (data.isNull("usedBy") || joined != null) return;
                joined = data.optString("usedBy");
                redraw();
            });
        }
    }

    /** Enlace para mirar el progreso en la web, sin cuenta ni app. */
    static final class Link extends Screen {
        private final String id;
        private JSONObject mission;

        Link(String id, JSONObject mission) {
            this.id = id;
            this.mission = mission;
        }

        @Override void build() {
            title("Enlace para mirar");
            if (mission.isNull("link")) {
                hint("Es una página web para ver las tareas, las fotos y los videos sin instalar la app.\n\nNo pide clave: la ve cualquiera que tenga el enlace.");
                primary("Crear el enlace", () -> send("POST", "/missions/" + id + "/link", null, data -> {
                    Api.put(mission, "link", data.optString("url"));
                    redraw();
                }));
                return;
            }
            String url = mission.optString("link");
            hint("Cualquiera que lo tenga ve las tareas, las fotos y los videos, sin clave. No puede cambiar nada.");
            option(Art.PHONE, "Ver la página", null, null, () -> {
                try {
                    a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (ActivityNotFoundException e) {
                    error("No hay un navegador para abrirla.");
                }
            });
            primary("Mandar el enlace", () -> a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Acá podés ver cómo va el cuidado de las mascotas: " + url), "Mandar el enlace")));
            if (Setup.canEdit(mission)) secondary("Anularlo", () -> a.push(new Confirm("¿Anular el enlace?", "Deja de andar para todos los que lo tienen. Después podés crear otro.", "Sí, anularlo",
                    s -> s.send("DELETE", "/missions/" + id + "/link", null, data -> a.pop(1)))));
        }

        @Override void shown() { load("/missions/" + id, data -> { mission = data.optJSONObject("mission"); redraw(); }); }
        @Override void changed(String mission) { shown(); }
    }

    /** Con quién se comparte una misión. */
    static final class Members extends Screen {
        private final String id;
        private JSONObject mission;

        Members(String id) { this.id = id; }

        @Override void build() {
            title("Con quién la compartís");
            if (mission == null) return;
            JSONArray members = mission.optJSONArray("members");
            if (members.length() == 0) hint("Sumá al dueño de las mascotas, a tu pareja o a quien quiera seguirlas con vos.");
            for (int i = 0; i < members.length(); i++) {
                JSONObject person = members.optJSONObject(i);
                option(Art.PERSON, person.optString("name"), accessName(person.optString("access")), null, () -> a.push(new Member(id, person)));
            }
            primary("Sumar a alguien", () -> a.push(new Missions(id)));
        }

        @Override void shown() { load("/missions/" + id, data -> { mission = data.optJSONObject("mission"); redraw(); }); }
        @Override void changed(String mission) { shown(); }
    }

    static final class Member extends Screen {
        private final String id;
        private final JSONObject person;

        Member(String id, JSONObject person) {
            this.id = id;
            this.person = person;
        }

        @Override void build() {
            String name = person.optString("name"), path = "/missions/" + id + "/members/" + person.optString("id");
            title(name);
            for (int i = 0; i < 2; i++) {
                String access = ACCESS[i];
                boolean on = access.equals(person.optString("access"));
                option(i == 0 ? Art.HEART : Art.LIST, NAMES[i], DETAILS[i], on, () -> {
                    if (!on) send("PATCH", path, Api.json("access", access), data -> {
                        Api.put(person, "access", access);
                        redraw();
                    });
                });
            }
            secondary("Dejar de compartir", () -> a.push(new Confirm("¿Dejar de compartirla con " + name + "?", "Deja de ver esta misión y de recibir los avisos en el momento.", "Sí, dejar de compartir",
                    s -> s.send("DELETE", path, null, data -> a.pop(2)))));
        }
    }
}
