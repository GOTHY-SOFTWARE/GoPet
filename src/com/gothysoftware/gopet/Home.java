package com.gothysoftware.gopet;

import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

/** Inicio: las misiones, con lo que va del día. */
final class Home extends Screen {
    private JSONArray missions;
    private String last = "";
    /** Con una sola misión se entra directo al abrir la app. */
    private boolean opened;

    @Override void build() {
        boolean owner = Prefs.owner();
        // Quien no tiene misiones ve este botón abajo, en grande.
        if (owner && missions != null && missions.length() > 0) barButton(Art.QR, "Escanear un QR", () -> a.push(new Join.Scan()));
        barButton(Art.GEAR, "Ajustes", () -> a.push(new Settings()));
        if (missions == null) {
            title("Hola, " + Prefs.userName().split(" ")[0]);
            hint("Buscando tus misiones…");
            return;
        }
        if (missions.length() == 0) {
            title(owner ? "Armá tu primera misión" : "Escaneá el QR");
            hint(owner ? "Una misión es lo que hay que hacer todos los días por las mascotas. ¿Te invitaron a una? Escaneá su QR." : "Te lo muestra quien te encarga las mascotas, desde GoPet. Así ves las tareas de cada día.");
        } else {
            title(owner ? "Tus misiones" : "Tus tareas");
            for (int i = 0; i < missions.length(); i++) card(missions.optJSONObject(i));
        }
        if (owner) {
            boolean creator = false;
            for (int i = 0; i < missions.length(); i++) creator |= Setup.creator(missions.optJSONObject(i));
            primary(missions.length() == 0 ? "Crear misión" : creator ? "Crear otra misión" : "Crear una misión", () -> a.push(new Setup.MissionName()));
            if (creator) secondary("Compartir misiones", () -> a.push(new Share.Missions(null)));
            else if (missions.length() == 0) secondary("Escanear un QR", () -> a.push(new Join.Scan()));
        } else {
            primary(missions.length() == 0 ? "Escanear QR" : "Sumar otra misión", () -> a.push(new Join.Scan()));
            if (missions.length() == 0) secondary("Escribir el código", () -> a.push(new Join.Type()));
        }
    }

    private void card(JSONObject m) {
        JSONObject progress = m.optJSONObject("progress");
        int done = progress.optInt("done"), total = progress.optInt("total");
        boolean mine = m.optString("role").equals("owner");
        LinearLayout card = Ui.col(a);
        card.setPadding(Ui.dp(20), Ui.dp(18), Ui.dp(20), Ui.dp(20));
        card.setBackground(Ui.touch(Ui.shape(Ui.SURFACE, 24, Ui.LINE, 1.5f)));
        card.addView(Ui.bold(a, m.optString("name"), 22, Ui.TEXT));
        if (!mine) card.addView(Ui.text(a, "La cuidás vos", 16, Ui.MUTED));
        else if (m.optInt("carers") == 0) card.addView(Ui.text(a, "Todavía no la cuida nadie", 16, Ui.MUTED));

        JSONArray pets = m.optJSONArray("pets");
        if (pets.length() > 0) card.addView(tags(pets, 44), Ui.top(12));
        if (total > 0) {
            card.addView(new Art.Steps(a, done, total), Ui.lp(Ui.FULL, 12, 0, 0, 16, 0, 8));
            card.addView(Ui.bold(a, done == total ? "Hoy está todo hecho" : done + " de " + total + " hechas hoy", 17, Ui.TEXT));
        }
        Ui.clickable(card, () -> a.push(new Day(m.optString("id"), "today")));
        body.addView(card, Ui.top(16));
    }

    /** Fila de chapitas. */
    private HorizontalScrollView tags(JSONArray pets, int size) {
        LinearLayout row = Ui.row(a);
        for (int i = 0; i < pets.length(); i++) {
            JSONObject pet = pets.optJSONObject(i);
            row.addView(new Art.Tag(a, pet.optString("name"), pet.optString("id")), Ui.lp(size, size + 7, 0, 0, 0, 8, 0));
        }
        HorizontalScrollView scroll = new HorizontalScrollView(a);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        return scroll;
    }

    @Override void shown() { fetch(); }
    /** Si ya se pasó a otra pantalla, "atrás" se queda en el inicio. */
    @Override void hidden() { opened = true; }
    @Override void changed(String mission) { fetch(); }

    private void fetch() {
        load("/missions", data -> {
            missions = data.optJSONArray("missions");
            boolean owns = false;
            for (int i = 0; i < missions.length(); i++) owns |= missions.optJSONObject(i).optString("role").equals("owner");
            if (owns != Prefs.hasMissions()) {
                Prefs.hasMissions(owns);
                LiveService.sync(a);
            }
            if (!a.isTop(this)) return;
            if (!missions.toString().equals(last)) {
                last = missions.toString();
                redraw();
            }
            if (owns && Setup.Notify.needed(a)) a.push(new Setup.Notify(null));
            else if (!opened && missions.length() == 1) a.push(new Day(missions.optJSONObject(0).optString("id"), "today"));
            opened = true;
        });
    }

    @Override void failed(Api.Problem problem) {
        super.failed(problem);
        if (missions == null) {
            footer.removeView(retry);
            retry = primary("Probar de nuevo", () -> { error(null); fetch(); });
        }
    }

    private android.widget.TextView retry;
}
