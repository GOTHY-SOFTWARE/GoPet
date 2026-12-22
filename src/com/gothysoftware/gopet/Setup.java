package com.gothysoftware.gopet;

import android.content.Intent;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.TimeZone;
import java.util.TreeSet;

/** Lo que arma el dueño: la misión, las mascotas, las tareas y el QR. Un paso por pantalla. */
final class Setup {
    private Setup() {}

    static String times(int times, boolean extra) {
        if (extra) return times + " o " + (times + 1) + " veces por día";
        return times == 1 ? "Una vez por día" : times + " veces por día";
    }

    /** La persona creó la misión: además de modificarla, la comparte y la borra. */
    static boolean creator(JSONObject mission) { return mission.optString("access").equals("owner"); }
    /** La creó o la invitaron a modificarla. */
    static boolean canEdit(JSONObject mission) { return creator(mission) || mission.optString("access").equals("edit"); }

    /** Huella grande de "listo". */
    static void stamp(Screen s) {
        Art.Stamp ok = new Art.Stamp(s.a, true);
        ok.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        s.body.addView(ok, Ui.lp(120, 120, 0, 0, 20, 0, 16));
    }

    /** El QR y, abajo, el código para escribirlo a mano. `invite` null = todavía cargando. */
    static void qr(Screen s, JSONObject invite) {
        Art.QrCode qr = new Art.QrCode(s.a);
        LinearLayout holder = Ui.row(s.a);
        holder.setGravity(Gravity.CENTER);
        holder.addView(qr, Ui.lp(Ui.FULL, Ui.WRAP, 0, 0, 0, 0, 0));
        s.body.addView(holder, Ui.lp(Ui.FULL, Ui.WRAP, 0, 0, 20, 0, 0));
        if (invite == null) return;
        qr.set(invite.optJSONArray("qr"));
        String code = invite.optString("code");
        TextView t = Ui.bold(s.a, code.substring(0, 4) + " " + code.substring(4), 26, Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setLetterSpacing(0.1f);
        t.setContentDescription("Código para escribir a mano: " + code.replaceAll("(.)", "$1 "));
        s.body.addView(t, Ui.top(14));
    }

    static void send(MainActivity a, String text) {
        a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text + "\nSirve una sola vez y vence en un día."), "Mandar el código"));
    }

    static final class MissionName extends Screen {
        private EditText input;

        @Override void build() {
            title("¿Qué nombre le ponemos?");
            hint("Lo ves solo vos. A quienes invites les figura “Misión de " + Prefs.userName() + "”.");
            input = field("Nombre", "", NAME, 60, this::next);
            primary("Seguir", this::next);
        }

        private void next() {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                error("Escribí un nombre.");
                return;
            }
            send("POST", "/missions", Api.json("name", name, "tz", TimeZone.getDefault().getID()), data -> {
                Prefs.hasMissions(true);
                LiveService.sync(a);
                a.replace(new AddPet(data.optJSONObject("mission"), true));
            });
        }
    }

    /** `first`: se está armando la misión y después siguen las tareas. */
    static final class AddPet extends Screen {
        private JSONObject mission;
        private final boolean first;
        private String kind = "dog", name = "";
        private EditText input;

        AddPet(JSONObject mission, boolean first) {
            this.mission = mission;
            this.first = first;
        }

        @Override void build() {
            JSONArray pets = mission.optJSONArray("pets");
            title(pets.length() == 0 ? "¿A quién hay que cuidar?" : "¿Alguien más?");
            if (pets.length() > 0) hint("Ya están " + names(pets) + ".");
            input = field("Nombre de la mascota", name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 40, this::add);
            LinearLayout kinds = Ui.row(a);
            String[][] options = {{"dog", "Perro"}, {"cat", "Gato"}, {"other", "Otro"}};
            for (String[] o : options) {
                boolean on = o[0].equals(kind);
                boolean wide = Ui.textScale == 1; // en una línea entra con el teclado abierto
                LinearLayout chip = wide ? Ui.row(a) : Ui.col(a);
                chip.setGravity(Gravity.CENTER);
                chip.setPadding(0, Ui.dp(12), 0, Ui.dp(12));
                chip.setBackground(Ui.touch(Ui.shape(Ui.SURFACE, 18, on ? Ui.PRIMARY : Ui.LINE, on ? 3 : 1.5f)));
                chip.addView(new Art.Icon(a, Art.petIcon(o[0]), Ui.TEXT), Ui.lp(28, 28, 0, 0, 0, wide ? 6 : 0, 0));
                chip.addView(Ui.bold(a, o[1], 16, Ui.TEXT), Ui.lp(Ui.WRAP, Ui.WRAP, 0, 0, 0, 0, 0));
                Ui.clickable(chip, () -> {
                    kind = o[0];
                    name = input.getText().toString();
                    redraw();
                });
                Ui.role(chip, "android.widget.RadioButton", on);
                kinds.addView(chip, Ui.lp(0, Ui.WRAP, 1, kinds.getChildCount() == 0 ? 0 : 10, 0, 0, 0));
            }
            body.addView(kinds, Ui.top(16));
            primary("Agregar", this::add);
            if (pets.length() > 0) secondary(first ? "Ya están todos" : "Listo", this::next);
        }

        private void add() {
            String value = input.getText().toString().trim();
            if (value.isEmpty()) {
                error("Escribí el nombre.");
                return;
            }
            send("POST", "/missions/" + mission.optString("id") + "/pets", Api.json("name", value, "kind", kind), data -> {
                mission = data.optJSONObject("mission");
                name = "";
                redraw();
            });
        }

        private void next() {
            if (first) a.push(new Tasks(mission, true));
            else a.pop(1);
        }

        static String names(JSONArray pets) {
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < pets.length(); i++) s.append(i == 0 ? "" : i == pets.length() - 1 ? " y " : ", ").append(pets.optJSONObject(i).optString("name"));
            return s.toString();
        }
    }

    // ------------------------------------------------------------ tareas

    static final class Tasks extends Screen {
        private JSONObject mission;
        private final boolean first;

        Tasks(JSONObject mission, boolean first) {
            this.mission = mission;
            this.first = first;
        }

        @Override void build() {
            JSONArray tasks = mission.optJSONArray("tasks");
            title(tasks.length() == 0 ? "¿Qué hay que hacer cada día?" : "Tareas de cada día");
            if (tasks.length() == 0) hint("Paseos, comida, remedios: lo que quien cuida va a ir tildando.");
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject t = tasks.optJSONObject(i);
                String detail = t.optString("who") + "\n" + times(t.optInt("times"), t.optBoolean("extra"));
                option(Art.kindIcon(t.optString("kind")), t.optString("title"), detail, null, () -> a.push(new TaskOptions(mission, t)));
            }
            Runnable add = () -> a.push(mission.optJSONArray("pets").length() == 0 ? new AddPet(mission, false) : new TaskKind(new Draft(mission, null)));
            if (tasks.length() == 0) primary("Agregar una tarea", add);
            else {
                if (first) primary("Listo, mostrar el QR", () -> a.push(Notify.needed(a) ? new Notify(mission) : new Invite(mission, true)));
                if (first) secondary("Agregar otra", add);
                else primary("Agregar otra", add);
            }
        }

        @Override void shown() {
            load("/missions/" + mission.optString("id"), data -> {
                JSONObject fresh = data.optJSONObject("mission");
                boolean same = fresh.toString().equals(mission.toString());
                mission = fresh;
                if (!same) redraw();
            });
        }

        @Override void changed(String id) { shown(); }
    }

    static final class TaskOptions extends Screen {
        private final JSONObject mission, task;

        TaskOptions(JSONObject mission, JSONObject task) {
            this.mission = mission;
            this.task = task;
        }

        @Override void build() {
            title(task.optString("title"));
            String note = task.optString("note");
            hint(task.optString("who") + "\n" + times(task.optInt("times"), task.optBoolean("extra")) + (note.isEmpty() ? "" : "\n\n" + note));
            primary("Cambiar", () -> a.push(new TaskKind(new Draft(mission, task))));
            secondary("Borrar", () -> a.push(new Confirm("¿Borrar esta tarea?", "Deja de aparecer desde hoy. Los días anteriores quedan como están.", "Sí, borrarla",
                    s -> s.send("DELETE", "/missions/" + mission.optString("id") + "/tasks/" + task.optString("id"), null, data -> a.popTo(Tasks.class)))));
        }
    }

    /** La tarea que se está armando, a lo largo de los pasos. */
    static final class Draft {
        final JSONObject mission;
        final String id;
        String kind, title = "", note = "";
        final TreeSet<String> pets = new TreeSet<>();
        int times = 2;
        boolean extra;

        Draft(JSONObject mission, JSONObject task) {
            this.mission = mission;
            id = task == null ? null : task.optString("id");
            JSONArray from = mission.optJSONArray("pets");
            JSONArray chosen = task == null ? null : task.optJSONArray("pets");
            for (int i = 0; i < from.length(); i++) {
                String pet = from.optJSONObject(i).optString("id");
                if (chosen == null || chosen.toString().contains(pet)) pets.add(pet);
            }
            if (task == null) return;
            kind = task.optString("kind");
            if (kind.equals("other")) title = task.optString("title");
            note = task.optString("note");
            times = task.optInt("times");
            extra = task.optBoolean("extra");
        }

        Screen afterKind() { return mission.optJSONArray("pets").length() > 1 ? new TaskPets(this) : new TaskTimes(this); }
    }

    static final class TaskKind extends Screen {
        private final Draft d;

        TaskKind(Draft d) { this.d = d; }

        @Override void build() {
            title("¿Qué hay que hacer?");
            pick("walk", "Pasear");
            pick("food", "Dar de comer");
            pick("water", "Cambiar el agua");
            pick("medicine", "Dar un remedio");
            pick("other", "Otra cosa");
        }

        private void pick(String kind, String name) {
            option(Art.kindIcon(kind), name, null, d.id == null ? null : (Boolean) kind.equals(d.kind), () -> {
                d.kind = kind;
                a.push(kind.equals("other") ? new TaskTitle(d) : d.afterKind());
            });
        }
    }

    static final class TaskTitle extends Screen {
        private final Draft d;
        private EditText input;

        TaskTitle(Draft d) { this.d = d; }

        @Override void build() {
            title("¿De qué se trata?");
            input = field("Por ejemplo: cepillarlo", d.title, NAME, 60, this::next);
            primary("Seguir", this::next);
        }

        private void next() {
            d.title = input.getText().toString().trim();
            if (d.title.isEmpty()) error("Escribí la tarea.");
            else a.push(d.afterKind());
        }
    }

    static final class TaskPets extends Screen {
        private final Draft d;

        TaskPets(Draft d) { this.d = d; }

        @Override void build() {
            title("¿Para quiénes?");
            JSONArray pets = d.mission.optJSONArray("pets");
            for (int i = 0; i < pets.length(); i++) {
                JSONObject pet = pets.optJSONObject(i);
                String id = pet.optString("id");
                option(Art.petIcon(pet.optString("kind")), pet.optString("name"), null, d.pets.contains(id), () -> {
                    if (!d.pets.remove(id)) d.pets.add(id);
                    redraw();
                });
            }
            primary("Seguir", () -> {
                if (d.pets.isEmpty()) error("Elegí al menos una mascota.");
                else a.push(new TaskTimes(d));
            });
        }
    }

    static final class TaskTimes extends Screen {
        private final Draft d;

        TaskTimes(Draft d) { this.d = d; }

        @Override void build() {
            title("¿Cuántas veces por día?");
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER);
            row.addView(round(Art.MINUS, "Una menos", () -> set(d.times - 1)), Ui.lp(72, 72, 0, 0, 0, 0, 0));
            TextView n = Ui.text(a, String.valueOf(d.times), 72 / Ui.textScale, Ui.TEXT);
            n.setTypeface(Ui.BLACK);
            n.setGravity(Gravity.CENTER);
            n.setContentDescription(Setup.times(d.times, d.extra));
            n.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            row.addView(n, Ui.lp(130, Ui.WRAP, 0, 0, 0, 0, 0));
            row.addView(round(Art.PLUS, "Una más", () -> set(d.times + 1)), Ui.lp(72, 72, 0, 0, 0, 0, 0));
            body.addView(row, Ui.lp(Ui.FULL, Ui.WRAP, 0, 0, 28, 0, 20));
            option(-1, "Una más, si se puede", d.times + " o " + (d.times + 1) + " veces por día", d.extra, () -> {
                d.extra = !d.extra;
                redraw();
            });
            primary("Seguir", () -> a.push(new TaskNote(d)));
        }

        private void set(int times) {
            d.times = Math.max(1, Math.min(6, times));
            redraw();
        }

        private View round(int icon, String label, Runnable click) {
            LinearLayout b = Ui.row(a);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Ui.touch(Ui.shape(Ui.SURFACE, 36, Ui.LINE, 2)));
            b.addView(new Art.Icon(a, icon, Ui.TEXT), Ui.lp(32, 32, 0, 0, 0, 0, 0));
            b.setContentDescription(label);
            Ui.clickable(b, click);
            return b;
        }
    }

    static final class TaskNote extends Screen {
        private final Draft d;
        private EditText input;

        TaskNote(Draft d) { this.d = d; }

        @Override void build() {
            title("¿Algo para aclarar?");
            hint("Si no hace falta, dejalo vacío.");
            String example = d.kind.equals("food") ? "Por ejemplo: arroz, zanahoria y pollo" : d.kind.equals("walk") ? "Por ejemplo: siempre con correa" : d.kind.equals("medicine") ? "Por ejemplo: media pastilla" : "Una nota corta";
            input = field(example, d.note, NAME | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 300, () -> {});
            input.setMinLines(3);
            input.setGravity(Gravity.TOP);
            primary("Guardar tarea", this::save);
        }

        private void save() {
            d.note = input.getText().toString().trim();
            JSONObject json = Api.json("kind", d.kind, "title", d.kind.equals("other") ? d.title : "", "note", d.note, "pets", new JSONArray(d.pets), "times", d.times, "extra", d.extra);
            String path = "/missions/" + d.mission.optString("id") + "/tasks";
            send(d.id == null ? "POST" : "PUT", d.id == null ? path : path + "/" + d.id, json, data -> a.popTo(Tasks.class));
        }
    }

    // ------------------------------------------------------------ avisos y QR

    /** Permiso de avisos, explicado antes de que Android lo pregunte. mission null = se abrió desde el inicio. */
    static final class Notify extends Screen {
        private final JSONObject mission;

        Notify(JSONObject mission) { this.mission = mission; }

        static boolean needed(MainActivity a) { return !Prefs.askedNotices() && !a.noticesAllowed(); }

        @Override void build() {
            body.addView(new Art.Icon(a, Art.BELL, Ui.TEXT), Ui.lp(72, 72, 0, 0, 12, 0, 12));
            title("¿Te aviso cuando tilden una tarea?");
            hint("Después podés elegir si suena, vibra o llega en silencio.");
            primary("Sí, avisame", () -> a.askNotices(this::next));
            secondary("Ahora no", this::next);
        }

        private void next() {
            Prefs.askedNotices(true);
            LiveService.sync(a); // con el permiso recién dado
            if (mission == null) a.pop(1);
            else a.replace(new Invite(mission, true));
        }
    }

    static final class Invite extends Screen {
        private final JSONObject mission;
        private final boolean first;
        private final int before;
        private JSONObject invite;
        private String connected;

        Invite(JSONObject mission, boolean first) {
            this.mission = mission;
            this.first = first;
            before = mission.optJSONArray("carers").length();
        }

        @Override void build() {
            if (connected != null) {
                stamp(this);
                title(connected + " ya está conectado");
                hint("Ya ve las tareas, y te aviso cuando las tilde.");
                primary("Ver las tareas", this::finish);
                return;
            }
            title("Que escaneen este QR");
            hint("Quien cuida abre GoPet y lo escanea. Sirve una sola vez.");
            qr(this, invite);
            // El nombre de la misión lo ve solo quien la creó: no va en el mensaje.
            primary("Mandar el código", () -> { if (invite != null) Setup.send(a, "Sumate a cuidar en GoPet con este código: " + invite.optString("code")); });
            secondary(first ? "Listo" : "Volver", this::finish);
        }

        private void finish() {
            if (first || connected != null) a.home(new Day(mission.optString("id"), "today"));
            else a.pop(1);
        }

        @Override void shown() {
            if (invite == null) send("POST", "/missions/" + mission.optString("id") + "/invite", new JSONObject(), data -> {
                invite = data;
                redraw();
            });
        }

        @Override void changed(String id) {
            if (connected == null) load("/missions/" + mission.optString("id"), data -> {
                JSONArray carers = data.optJSONObject("mission").optJSONArray("carers");
                if (carers.length() <= before) return;
                connected = carers.optJSONObject(carers.length() - 1).optString("name");
                redraw();
            });
        }
    }

    // ------------------------------------------------------------ menú de la misión

    static final class Menu extends Screen {
        private final String id;
        private JSONObject mission;

        Menu(String id) { this.id = id; }

        @Override void build() {
            if (mission == null) {
                title("Misión");
                return;
            }
            title(mission.optString("name"));
            JSONArray pets = mission.optJSONArray("pets"), carers = mission.optJSONArray("carers");
            if (!mission.optString("role").equals("owner")) {
                hint("Cuidás a " + AddPet.names(pets) + ".");
                secondary("Dejar de cuidar", () -> a.push(new Confirm("¿Dejar esta misión?", "No vas a ver más sus tareas. Para volver vas a necesitar otro QR.", "Sí, dejarla",
                        s -> s.send("DELETE", "/missions/" + id + "/carers/me", null, data -> a.home(null)))));
                return;
            }
            Runnable leave = () -> a.push(new Confirm("¿Dejar esta misión?", "No la vas a ver más ni te van a llegar los avisos. Para volver vas a necesitar otro QR.", "Sí, dejarla",
                    s -> s.send("DELETE", "/missions/" + id + "/members/me", null, data -> a.home(null))));
            if (!canEdit(mission)) {
                hint((pets.length() == 0 ? "" : AddPet.names(pets) + ".\n") + "Podés mirar las tareas y te llegan los avisos.");
                if (!mission.isNull("link")) option(Art.PHONE, "Enlace para mirar", "Para verlas en la web, sin la app", null, () -> a.push(new Share.Link(id, mission)));
                secondary("Dejar de verla", leave);
                return;
            }
            int tasks = mission.optJSONArray("tasks").length();
            option(Art.LIST, "Tareas", tasks == 0 ? "Todavía no hay" : tasks == 1 ? "1 tarea" : tasks + " tareas", null, () -> a.push(new Tasks(mission, false)));
            option(Art.DOG, "Mascotas", pets.length() == 0 ? "Todavía no hay" : AddPet.names(pets), null, () -> a.push(new Pets(id)));
            option(Art.PERSON, "Quién cuida", carers.length() == 0 ? "Todavía nadie" : AddPet.names(carers), null, () -> a.push(new People(id)));
            option(Art.PHONE, "Enlace para mirar", mission.isNull("link") ? "Para verla en la web, sin la app" : "Creado", null, () -> a.push(new Share.Link(id, mission)));
            if (!creator(mission)) {
                secondary("Dejar de verla", leave);
                return;
            }
            JSONArray members = mission.optJSONArray("members");
            option(Art.HEART, "Con quién la compartís", members.length() == 0 ? "Con nadie más" : AddPet.names(members), null, () -> a.push(new Share.Members(id)));
            option(Art.TRASH, "Borrar la misión", null, null, () -> a.push(new Confirm("¿Borrar “" + mission.optString("name") + "”?", "Se borran las tareas, el historial, las fotos y los videos. No se puede deshacer.", "Sí, borrar todo",
                    s -> s.send("DELETE", "/missions/" + id, null, data -> a.home(null)))));
        }

        @Override void shown() { load("/missions/" + id, data -> { mission = data.optJSONObject("mission"); redraw(); }); }
        @Override void changed(String mission) { shown(); }
    }

    static final class Pets extends Screen {
        private final String id;
        private JSONObject mission;

        Pets(String id) { this.id = id; }

        @Override void build() {
            title("Mascotas");
            if (mission == null) return;
            JSONArray pets = mission.optJSONArray("pets");
            if (pets.length() > 0) hint("Tocá una para sacarla.");
            for (int i = 0; i < pets.length(); i++) {
                JSONObject pet = pets.optJSONObject(i);
                String name = pet.optString("name");
                option(Art.petIcon(pet.optString("kind")), name, null, null, () -> a.push(new Confirm("¿Sacar a " + name + "?", "Las tareas que eran solo para " + name + " dejan de aparecer desde hoy. Los días anteriores quedan como están.", "Sí, sacar",
                        s -> s.send("DELETE", "/missions/" + id + "/pets/" + pet.optString("id"), null, data -> a.pop(1)))));
            }
            primary("Agregar mascota", () -> a.push(new AddPet(mission, false)));
        }

        @Override void shown() { load("/missions/" + id, data -> { mission = data.optJSONObject("mission"); redraw(); }); }
    }

    static final class People extends Screen {
        private final String id;
        private JSONObject mission;

        People(String id) { this.id = id; }

        @Override void build() {
            title("Quién cuida");
            if (mission == null) return;
            JSONArray carers = mission.optJSONArray("carers");
            hint(carers.length() == 0 ? "Todavía no se conectó nadie. Mostrale el QR a quien vaya a cuidar." : "Tocá un nombre para sacarlo de la misión.");
            for (int i = 0; i < carers.length(); i++) {
                JSONObject person = carers.optJSONObject(i);
                String name = person.optString("name");
                option(Art.PERSON, name, null, null, () -> a.push(new Confirm("¿Sacar a " + name + "?", "Deja de ver las tareas en el momento. Lo que ya tildó queda.", "Sí, sacar",
                        s -> s.send("DELETE", "/missions/" + id + "/carers/" + person.optString("id"), null, data -> a.pop(1)))));
            }
            primary("Mostrar el QR", () -> a.push(new Invite(mission, false)));
        }

        @Override void shown() { load("/missions/" + id, data -> { mission = data.optJSONObject("mission"); redraw(); }); }
        @Override void changed(String mission) { shown(); }
    }
}
