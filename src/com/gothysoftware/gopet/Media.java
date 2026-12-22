package com.gothysoftware.gopet;

import android.Manifest;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;

import org.json.JSONObject;

import java.io.File;

/** Mandar y ver fotos y videos. */
final class Media {
    private Media() {}

    static View thumb(MainActivity a, JSONObject file, Runnable click) {
        boolean video = file.optString("type").equals("video");
        FrameLayout box = new FrameLayout(a);
        box.setBackground(Ui.shape(Ui.SURFACE, 20, Ui.LINE, 1.5f));
        box.setClipToOutline(true);
        ImageView image = new ImageView(a);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        box.addView(image);
        if (!file.isNull("thumb")) Photos.into(image, file.optString("thumb"), 480, null);
        if (video) {
            Art.Icon play = new Art.Icon(a, Art.PLAY, Ui.PINE);
            play.setBackground(Ui.shape(Ui.BALL, 22, 0, 0));
            box.addView(play, new FrameLayout.LayoutParams(Ui.dp(44), Ui.dp(44), Gravity.CENTER));
        }
        box.setContentDescription((video ? "Video de " : "Foto de ") + file.optString("name"));
        Ui.clickable(box, click);
        return box;
    }

    static final class Source extends Screen {
        private final Photos.Target target;

        Source(Photos.Target target) { this.target = target; }

        @Override void build() {
            title("¿De dónde la mandamos?");
            option(Art.CAMERA, "Usar la cámara", null, null, () -> a.push(new Shoot(target)));
            option(Art.PICTURES, "Elegir del celular", "Una foto o un video que ya tengas", null, () -> Photos.pick(a, target));
        }
    }

    static final class Shoot extends Screen {
        private final Photos.Target target;

        Shoot(Photos.Target target) { this.target = target; }

        @Override void build() {
            title("¿Foto o video?");
            option(Art.CAMERA, "Sacar una foto", null, null, () -> open(false));
            option(Art.VIDEO, "Grabar un video", "Hasta 30 segundos", null, () -> open(true));
        }

        private void open(boolean video) {
            a.ask(Manifest.permission.CAMERA, () -> {
                if (!a.has(Manifest.permission.CAMERA)) error("Falta el permiso de la cámara. También podés elegir una foto del celular.");
                else if (!Photos.capture(a, target, video)) error("No encontré una cámara. Elegí una foto del celular.");
            });
        }
    }

    static final class Sending extends Screen {
        private final Photos.Target target;
        private final Uri picked;
        private boolean running;
        private String problem;
        private TextView percent;

        Sending(Photos.Target target, Uri picked) {
            this.target = target;
            this.picked = picked;
        }

        @Override void build() {
            title(problem != null ? "No se mandó" : target.video ? "Mandando el video…" : "Mandando la foto…");
            if (problem != null) {
                hint(problem);
                primary("Probar de nuevo", () -> {
                    problem = null;
                    redraw();
                    begin();
                });
                return;
            }
            percent = Ui.text(a, "", 64 / Ui.textScale, Ui.TEXT);
            percent.setTypeface(Ui.BLACK);
            body.addView(percent, Ui.top(24));
        }

        @Override void shown() { begin(); }

        private void begin() {
            if (running || problem != null) return;
            running = true;
            MainActivity activity = a;
            Api.pool.execute(() -> {
                File file = null;
                try {
                    file = Photos.prepare(activity, target, picked);
                    String type = target.video ? "video" : "image";
                    String path = "/missions/" + target.mission + "/days/" + target.day + "/media";
                    JSONObject signed = Api.request("POST", path + "/sign", target.json(type));
                    String id = Api.upload(signed, file, target.video ? "video/mp4" : "image/jpeg", n -> percent.setText(n + " %"));
                    JSONObject saved = target.json(type);
                    Api.put(saved, "publicId", id);
                    Api.request("POST", path, saved);
                    file.delete();
                    Api.main.post(() -> {
                        running = false;
                        if (!activity.isDestroyed() && activity.isTop(this)) finish(activity);
                    });
                } catch (Api.Problem e) {
                    Api.main.post(() -> {
                        running = false;
                        if (activity.isDestroyed()) return;
                        if (e.status == 401) activity.sessionExpired();
                        else {
                            problem = e.getMessage();
                            redraw();
                        }
                    });
                }
            });
        }

        /** Vuelve a la tarea o al día (o los abre, si Android había cerrado la app). */
        private void finish(MainActivity activity) {
            activity.popTo(Day.class);
            if (activity.isHome()) activity.push(new Day(target.mission, target.day));
        }
    }

    static final class Viewer extends Screen {
        private final String mission;
        private final boolean canEdit;
        private final JSONObject file;

        Viewer(String mission, boolean canEdit, JSONObject file) {
            this.mission = mission;
            this.canEdit = canEdit;
            this.file = file;
        }

        @Override void build() {
            boolean video = file.optString("type").equals("video");
            if (canEdit || file.optBoolean("mine")) {
                barButton(Art.TRASH, "Borrar", () -> a.push(new Confirm(video ? "¿Borrar este video?" : "¿Borrar esta foto?", "No se puede deshacer.", "Sí, borrar",
                        s -> s.send("DELETE", "/missions/" + mission + "/media/" + file.optString("id"), null, data -> a.pop(2)))));
            }
            FrameLayout box = new FrameLayout(a);
            FrameLayout.LayoutParams center = new FrameLayout.LayoutParams(Ui.FULL, Ui.WRAP, Gravity.CENTER);
            if (video) {
                VideoView v = new VideoView(a);
                MediaController controls = new MediaController(a);
                v.setMediaController(controls);
                controls.setAnchorView(box);
                v.setVideoURI(Uri.parse(file.optString("url")));
                v.setOnPreparedListener(p -> { error(null); v.start(); });
                v.setOnErrorListener((p, what, extra) -> { error("No se pudo ver el video. Probá de nuevo."); return true; });
                box.addView(v, center);
                error("Cargando el video…");
            } else {
                ImageView image = new ImageView(a);
                image.setAdjustViewBounds(true);
                image.setContentDescription("Foto de " + file.optString("name"));
                Photos.into(image, file.optString("url"), 1600, () -> error("No se pudo ver la foto. Fijate si tenés internet."));
                box.addView(image, center);
            }
            body.addView(box, Ui.lp(Ui.FULL, 0, 1, 0, 0, 0, 0));
            String name = file.optString("name");
            if (!name.isEmpty()) {
                TextView who = Ui.bold(a, "De " + name, 18, Ui.TEXT);
                who.setGravity(Gravity.CENTER);
                body.addView(who, Ui.top(14));
            }
        }
    }
}
