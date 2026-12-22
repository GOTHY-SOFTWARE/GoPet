package com.gothysoftware.gopet;

import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Las tareas de un día. Quien cuida las tilda; el dueño las ve cambiar en el momento. */
class Day extends Screen {
    final String mission;
    String day;
    JSONObject data;
    private int ticking;

    Day(String mission, String day) {
        this.mission = mission;
        this.day = day;
    }

    // ------------------------------------------------------------ datos

    @Override void shown() { fetch(); }
    @Override void changed(String id) { if (id == null || id.equals(mission)) fetch(); }

    void fetch() {
        String wanted = day;
        load("/missions/" + mission + "/days/" + day, fresh -> {
            // Mientras se tilda no se pisa lo que se ve; al terminar se vuelve a pedir.
            if (ticking > 0 || !wanted.equals(day)) return;
            boolean same = data != null && fresh.toString().equals(data.toString());
            data = fresh;
            if (!same) redraw();
        });
    }

    @Override void failed(Api.Problem problem) {
        // La misión se borró o lo sacaron: no queda nada para ver acá.
        if (problem.status == 404 && data != null) a.home(null);
        else super.failed(problem);
    }

    boolean editable() { return data != null && data.optBoolean("editable"); }
    boolean owner() { return data != null && data.optJSONObject("mission").optString("role").equals("owner"); }
    boolean canEdit() { return data != null && Setup.canEdit(data.optJSONObject("mission")); }

    /** Tilda o destilda: la huella cae al instante y, si falla, vuelve atrás. */
    void tick(JSONObject item, Art.Stamp stamp) {
        boolean done = item.isNull("done");
        if (Boolean.TRUE.equals(item.opt("busy"))) return;
        Api.put(item, "busy", true);
        stamp.set(done, true);
        stamp.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        ticking++;
        MainActivity activity = a;
        Api.call("PUT", "/missions/" + mission + "/days/" + data.optString("day") + "/tick", Api.json("taskId", item.optString("taskId"), "slot", item.optInt("slot"), "done", done), fresh -> {
            item.remove("busy");
            Api.put(item, "done", done ? Api.json("name", Prefs.userName(), "at", Instant.now().toString()) : JSONObject.NULL);
            // Que se termine de ver la huella antes de redibujar.
            Api.main.postDelayed(() -> { if (--ticking == 0 && !activity.isDestroyed() && activity.isTop(this)) fetch(); }, 400);
        }, problem -> {
            item.remove("busy");
            stamp.set(!done, false);
            boolean last = --ticking == 0;
            if (problem.status == 401) activity.sessionExpired();
            else if (activity.isTop(this)) {
                error(problem.getMessage());
                if (last) fetch();
            }
        });
    }

    // ------------------------------------------------------------ pantalla

    @Override void build() {
        if (data == null) {
            title("Tareas");
            return;
        }
        JSONObject m = data.optJSONObject("mission");
        barButton(canEdit() ? Art.LIST : Art.PERSON, canEdit() ? "Tareas, mascotas y quién cuida" : "Sobre la misión", () -> a.push(new Setup.Menu(mission)));
        title(m.optString("name"));

        LinearLayout nav = Ui.row(a);
        String current = data.optString("day"), today = data.optString("today");
        nav.addView(move(Art.LEFT, "Día anterior", current.compareTo(m.optString("startDay")) > 0, -1));
        TextView name = Ui.bold(a, dayName(current, today), 20, Ui.TEXT);
        name.setGravity(Gravity.CENTER);
        nav.addView(name, Ui.fill());
        nav.addView(move(Art.RIGHT, "Día siguiente", current.compareTo(today) < 0, 1));
        body.addView(nav, Ui.top(6));

        JSONArray items = data.optJSONArray("items");
        if (items.length() == 0) {
            hint(owner() ? "Todavía no hay tareas para este día." : "No hay tareas para este día.");
        } else {
            JSONObject progress = data.optJSONObject("progress");
            int done = progress.optInt("done"), total = progress.optInt("total");
            body.addView(new Art.Steps(a, done, total), Ui.lp(Ui.FULL, 14, 0, 0, 8, 0, 8));
            body.addView(Ui.text(a, done == total ? "Está todo hecho" : done + " de " + total + " hechas", 17, Ui.MUTED));
        }
        String moment = "";
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (!item.optString("moment").equals(moment)) {
                moment = item.optString("moment");
                TextView header = Ui.bold(a, momentName(moment), 20, Ui.TEXT);
                if (android.os.Build.VERSION.SDK_INT >= 28) header.setAccessibilityHeading(true);
                body.addView(header, Ui.top(24));
            }
            body.addView(row(item), Ui.top(10));
        }
        JSONArray media = data.optJSONArray("media");
        if (media.length() > 0) {
            body.addView(Ui.bold(a, "Fotos y videos del día", 20, Ui.TEXT), Ui.top(28));
            body.addView(strip(media), Ui.top(10));
        }

        if (editable()) primary("Foto o video del día", () -> a.push(new Media.Source(new Photos.Target(mission, data.optString("day"), null, 0))));
        else if (canEdit() && items.length() == 0 && current.equals(today)) primary("Agregar tareas", this::addTasks);
    }

    private void addTasks() {
        send("GET", "/missions/" + mission, null, d -> {
            JSONObject m = d.optJSONObject("mission");
            a.push(m.optJSONArray("pets").length() == 0 ? new Setup.AddPet(m, true) : new Setup.Tasks(m, true));
        });
    }

    private View move(int icon, String label, boolean enabled, int days) {
        View b = iconButton(icon, label, () -> {
            day = LocalDate.parse(data.optString("day")).plusDays(days).toString();
            if (day.equals(data.optString("today"))) day = "today";
            fetch();
        });
        if (!enabled) b.setVisibility(View.INVISIBLE);
        return b;
    }

    private View row(JSONObject item) {
        boolean done = !item.isNull("done");
        String what = item.optString("title"), who = item.optString("who");
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(12), Ui.dp(12));
        row.setMinimumHeight(Ui.dp(84));
        row.setBackground(Ui.touch(Ui.shape(Ui.SURFACE, 22, Ui.LINE, 1.5f)));
        row.addView(new Art.Icon(a, Art.kindIcon(item.optString("kind")), Ui.TEXT), Ui.lp(32, 32, 0, 0, 0, 14, 0));
        LinearLayout texts = Ui.col(a);
        texts.addView(Ui.bold(a, what, 19, Ui.TEXT));
        texts.addView(Ui.text(a, who, 16, Ui.MUTED));
        String extra = done ? doneText(item) : item.optBoolean("optional") ? "Si se puede" : "";
        String files = files(item.optJSONArray("media"));
        if (!files.isEmpty()) extra += (extra.isEmpty() ? "" : ", ") + files;
        if (!extra.isEmpty()) texts.addView(Ui.text(a, extra, 15, Ui.MUTED));
        row.addView(texts, Ui.fill());

        Art.Stamp stamp = new Art.Stamp(a, done);
        String label = what + ", " + who + ", " + item.optString("label");
        if (editable()) {
            stamp.setOnClickListener(v -> tick(item, stamp));
            stamp.setContentDescription(label);
            Ui.role(stamp, "android.widget.CheckBox", done);
        } else {
            stamp.setContentDescription(done ? "Hecha" : "Sin hacer");
        }
        row.addView(stamp, Ui.lp(58, 58, 0, 10, 0, 0, 0));
        Ui.clickable(row, () -> a.push(new Task(mission, data, item)));
        return row;
    }

    /** "2 fotos y 1 video". */
    private static String files(JSONArray media) {
        int videos = 0;
        for (int i = 0; i < media.length(); i++) if (media.optJSONObject(i).optString("type").equals("video")) videos++;
        int photos = media.length() - videos;
        String p = photos == 0 ? "" : photos == 1 ? "1 foto" : photos + " fotos", v = videos == 0 ? "" : videos == 1 ? "1 video" : videos + " videos";
        return p + (p.isEmpty() || v.isEmpty() ? "" : " y ") + v;
    }

    static String doneText(JSONObject item) {
        JSONObject done = item.optJSONObject("done");
        if (done == null) return "";
        String name = done.optString("name");
        String at = Instant.parse(done.optString("at")).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("H:mm"));
        return (name.isEmpty() ? "Hecha" : name) + " a las " + at;
    }

    static String momentName(String moment) {
        switch (moment) {
            case "morning": return "A la mañana";
            case "afternoon": return "A la tarde";
            case "evening": return "A la noche";
            default: return "En cualquier momento";
        }
    }

    static String dayName(String day, String today) {
        if (day.equals(today)) return "Hoy";
        LocalDate date = LocalDate.parse(day);
        if (date.plusDays(1).toString().equals(today)) return "Ayer";
        String s = date.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", new Locale("es", "AR")));
        return s.substring(0, 1).toUpperCase() + s.substring(1);
    }

    /** Fila de miniaturas. */
    View strip(JSONArray media) {
        LinearLayout row = Ui.row(a);
        for (int i = 0; i < media.length(); i++) {
            JSONObject file = media.optJSONObject(i);
            row.addView(Media.thumb(a, file, () -> a.push(new Media.Viewer(mission, canEdit(), file))), Ui.lp(112, 112, 0, 0, 0, 10, 0));
        }
        HorizontalScrollView scroll = new HorizontalScrollView(a);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        return scroll;
    }

    /** Una sola tarea: qué es, la huella bien grande y las fotos. */
    static final class Task extends Day {
        private final String taskId;
        private final int slot;

        Task(String mission, JSONObject data, JSONObject item) {
            super(mission, data.optString("day"));
            this.data = data;
            taskId = item.optString("taskId");
            slot = item.optInt("slot");
        }

        private JSONObject item() {
            JSONArray items = data.optJSONArray("items");
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item.optString("taskId").equals(taskId) && item.optInt("slot") == slot) return item;
            }
            return null;
        }

        @Override void build() {
            JSONObject item = item();
            if (item == null) {
                title("Esta tarea cambió");
                hint("La modificaron. Volvé a la lista para ver cómo quedó.");
                primary("Volver", () -> a.pop(1));
                return;
            }
            boolean done = !item.isNull("done");
            title(item.optString("title"));
            body.addView(Ui.bold(a, item.optString("who"), 21, Ui.TEXT), Ui.top(8));
            String when = item.optString("label") + (item.optBoolean("optional") ? ", si se puede" : "");
            body.addView(Ui.text(a, when, 18, Ui.MUTED), Ui.top(2));
            if (!item.optString("note").isEmpty()) {
                TextView note = Ui.text(a, item.optString("note"), 19, Ui.TEXT);
                note.setPadding(Ui.dp(18), Ui.dp(14), Ui.dp(18), Ui.dp(14));
                note.setBackground(Ui.shape(Ui.SURFACE, 18, Ui.LINE, 1.5f));
                body.addView(note, Ui.top(16));
            }

            LinearLayout center = Ui.col(a);
            center.setGravity(Gravity.CENTER);
            Art.Stamp stamp = new Art.Stamp(a, done);
            center.addView(stamp, Ui.lp(156, 156, 0, 0, 24, 0, 12));
            TextView state = Ui.bold(a, done ? doneText(item) : editable() ? "Tocá acá cuando esté hecha" : "Sin hacer", 18, Ui.TEXT);
            state.setGravity(Gravity.CENTER);
            center.addView(state);
            body.addView(center, Ui.lp(Ui.FULL, Ui.WRAP, 1, 0, 0, 0, 12));
            stamp.setContentDescription(done ? "Hecha" : "Sin hacer");
            if (editable()) {
                stamp.setOnClickListener(v -> tick(item, stamp));
                stamp.setContentDescription(item.optString("title") + ", " + item.optString("who"));
                Ui.role(stamp, "android.widget.CheckBox", done);
            }
            if (item.optJSONArray("media").length() > 0) body.addView(strip(item.optJSONArray("media")), Ui.top(8));
            if (editable()) primary("Mandar foto o video", () -> a.push(new Media.Source(new Photos.Target(mission, data.optString("day"), taskId, slot))));
        }
    }
}
