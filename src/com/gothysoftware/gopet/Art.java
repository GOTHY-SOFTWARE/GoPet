package com.gothysoftware.gopet;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import org.json.JSONArray;

/** Dibujos propios: íconos, la huella que se estampa, las chapitas y el QR. */
final class Art {
    private Art() {}

    static final int BACK = 0, GEAR = 1, CAMERA = 2, LEFT = 3, RIGHT = 4, PLUS = 5, MINUS = 6, BELL = 7, MOON = 8, LETTERS = 9,
            PERSON = 10, TRASH = 11, QR = 12, PLAY = 13, LIST = 14, DOG = 15, CAT = 16, HEART = 17, WALK = 18, FOOD = 19, WATER = 20,
            MEDICINE = 21, STAR = 22, VIBRATE = 23, MUTE = 24, SUN = 25, PHONE = 26, VIDEO = 27, PICTURES = 28, EXIT = 29, SWAP = 30, SPEAKER = 31;

    static int kindIcon(String kind) {
        switch (kind) {
            case "walk": return WALK;
            case "food": return FOOD;
            case "water": return WATER;
            case "medicine": return MEDICINE;
            default: return STAR;
        }
    }

    static int petIcon(String kind) { return kind.equals("dog") ? DOG : kind.equals("cat") ? CAT : HEART; }

    static final class Icon extends View {
        private final int icon, color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF r = new RectF();
        private final Matrix m = new Matrix();

        Icon(Context c, int icon, int color) {
            super(c);
            this.icon = icon;
            this.color = color;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        private void line(float... xy) {
            path.moveTo(xy[0], xy[1]);
            for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        }

        private void box(Canvas c, float l, float t, float ri, float b, float round) {
            r.set(l, t, ri, b);
            c.drawRoundRect(r, round, round, p);
        }

        @Override protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight()) / 24f;
            float left = (getWidth() - 24 * s) / 2, up = (getHeight() - 24 * s) / 2;
            c.save();
            c.translate(left, up);
            c.scale(s, s);
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.1f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            path.reset();
            switch (icon) {
                case BACK: line(19, 12, 5, 12); line(11, 6, 5, 12, 11, 18); break;
                case LEFT: line(14.5f, 6, 8.5f, 12, 14.5f, 18); break;
                case RIGHT: line(9.5f, 6, 15.5f, 12, 9.5f, 18); break;
                case PLUS: line(12, 5, 12, 19); line(5, 12, 19, 12); break;
                case MINUS: line(5, 12, 19, 12); break;
                case GEAR:
                    c.drawCircle(12, 12, 5.6f, p);
                    c.drawCircle(12, 12, 1.6f, p);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * i / 4;
                        line((float) (12 + 6.4 * Math.cos(a)), (float) (12 + 6.4 * Math.sin(a)), (float) (12 + 8.8 * Math.cos(a)), (float) (12 + 8.8 * Math.sin(a)));
                    }
                    break;
                case CAMERA:
                    line(8, 7, 9.5f, 4.5f, 14.5f, 4.5f, 16, 7);
                    box(c, 3, 7, 21, 19.5f, 3);
                    c.drawCircle(12, 13, 3.6f, p);
                    break;
                case VIDEO: box(c, 2.5f, 6.5f, 15.5f, 17.5f, 3); line(15.5f, 11, 21, 7.5f, 21, 16.5f, 15.5f, 13); break;
                case PICTURES:
                    box(c, 3.5f, 4.5f, 20.5f, 19.5f, 3);
                    line(4, 17, 9, 11.5f, 13, 15.5f, 15.5f, 13, 20, 17);
                    c.drawCircle(15.5f, 9, 1.2f, p);
                    break;
                case BELL:
                    path.moveTo(5, 17); path.quadTo(7, 15, 7, 10.5f); path.cubicTo(7, 3, 17, 3, 17, 10.5f); path.quadTo(17, 15, 19, 17); path.close();
                    line(10.3f, 20, 13.7f, 20);
                    break;
                case VIBRATE: box(c, 7.5f, 4, 16.5f, 20, 2.5f); line(4, 8.5f, 4, 15.5f); line(20, 8.5f, 20, 15.5f); break;
                case MUTE:
                    line(4, 9.5f, 4, 14.5f, 7.5f, 14.5f, 12, 18.5f, 12, 5.5f, 7.5f, 9.5f, 4, 9.5f);
                    line(16, 9.5f, 21, 14.5f); line(21, 9.5f, 16, 14.5f);
                    break;
                case SPEAKER:
                    line(4, 9.5f, 4, 14.5f, 7.5f, 14.5f, 12, 18.5f, 12, 5.5f, 7.5f, 9.5f, 4, 9.5f);
                    path.moveTo(15.5f, 9); path.cubicTo(17.2f, 10.8f, 17.2f, 13.2f, 15.5f, 15);
                    path.moveTo(18, 6.5f); path.cubicTo(21.2f, 9.6f, 21.2f, 14.4f, 18, 17.5f);
                    break;
                case PHONE: box(c, 7, 3, 17, 21, 2.5f); line(11, 17.8f, 13, 17.8f); break;
                case SUN:
                    c.drawCircle(12, 12, 4, p);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * i / 4;
                        line((float) (12 + 7 * Math.cos(a)), (float) (12 + 7 * Math.sin(a)), (float) (12 + 9 * Math.cos(a)), (float) (12 + 9 * Math.sin(a)));
                    }
                    break;
                case MOON: path.moveTo(19.5f, 14.5f); path.cubicTo(13, 16.5f, 8, 11, 10, 4.3f); path.cubicTo(2.5f, 6.5f, 2.5f, 17, 9.5f, 19.6f); path.cubicTo(14, 21, 18.3f, 18.3f, 19.5f, 14.5f); path.close(); break;
                case LETTERS: line(3, 18.5f, 8, 5.5f, 13, 18.5f); line(4.8f, 14, 11.2f, 14); c.drawCircle(17.8f, 15.3f, 3, p); line(21, 12, 21, 18.5f); break;
                case PERSON: c.drawCircle(12, 8, 4, p); path.moveTo(4.5f, 20); path.cubicTo(5, 13, 19, 13, 19.5f, 20); break;
                case TRASH: line(4.5f, 7, 19.5f, 7); line(9.5f, 7, 9.5f, 4, 14.5f, 4, 14.5f, 7); line(6.5f, 7, 7.5f, 20, 16.5f, 20, 17.5f, 7); break;
                case QR:
                    box(c, 4, 4, 10, 10, 1); box(c, 14, 4, 20, 10, 1); box(c, 4, 14, 10, 20, 1);
                    line(14, 14, 14, 16.5f); line(17, 17, 20, 17); line(20, 14, 20, 14.1f); line(14, 20, 16, 20); line(20, 20, 20, 20.1f);
                    break;
                case PLAY: p.setStyle(Paint.Style.FILL_AND_STROKE); line(9, 6.5f, 17.5f, 12, 9, 17.5f, 9, 6.5f); break;
                case LIST: for (int y = 7; y <= 17; y += 5) { line(9.5f, y, 20, y); line(4.6f, y, 4.7f, y); } break;
                case EXIT: line(13, 4.5f, 5, 4.5f, 5, 19.5f, 13, 19.5f); line(10.5f, 12, 20, 12); line(16, 8, 20, 12, 16, 16); break;
                case SWAP: line(4, 8.5f, 19, 8.5f); line(15, 4.5f, 19, 8.5f, 15, 12); line(20, 16, 5, 16); line(9, 12.5f, 5, 16, 9, 20); break;
                case DOG: // cabeza con orejas caídas
                    path.moveTo(7, 6.5f); path.cubicTo(10, 4.5f, 14, 4.5f, 17, 6.5f); path.lineTo(17, 13); path.cubicTo(17, 21, 7, 21, 7, 13); path.close();
                    path.moveTo(7, 6.5f); path.cubicTo(2.5f, 6, 2.5f, 12.5f, 4.3f, 14); path.lineTo(7, 11);
                    path.moveTo(17, 6.5f); path.cubicTo(21.5f, 6, 21.5f, 12.5f, 19.7f, 14); path.lineTo(17, 11);
                    line(10, 10.5f, 10, 10.6f); line(14, 10.5f, 14, 10.6f); line(11.2f, 14.5f, 12.8f, 14.5f);
                    break;
                case CAT:
                    path.moveTo(5, 4.5f); path.lineTo(9, 7.3f); path.quadTo(12, 6.5f, 15, 7.3f); path.lineTo(19, 4.5f); path.lineTo(19, 13); path.cubicTo(19, 21.5f, 5, 21.5f, 5, 13); path.close();
                    line(9.5f, 12, 9.5f, 12.1f); line(14.5f, 12, 14.5f, 12.1f); line(11.3f, 15.5f, 12.7f, 15.5f);
                    break;
                case HEART: path.moveTo(12, 19.5f); path.cubicTo(2, 13, 3.5f, 5, 8, 5); path.cubicTo(10, 5, 11.5f, 6.5f, 12, 8); path.cubicTo(12.5f, 6.5f, 14, 5, 16, 5); path.cubicTo(20.5f, 5, 22, 13, 12, 19.5f); path.close(); break;
                case WALK: // correa con mosquetón
                    r.set(3.5f, 3.5f, 11.5f, 11.5f); c.drawOval(r, p);
                    path.moveTo(10.3f, 10.3f); path.cubicTo(14, 14, 10, 18, 14, 19.5f); path.cubicTo(17, 20.5f, 18, 18, 18, 15.5f);
                    c.drawCircle(18, 13.2f, 2.3f, p);
                    break;
                case FOOD: line(3.5f, 12, 20.5f, 12, 18.5f, 19, 5.5f, 19, 3.5f, 12); path.moveTo(6.5f, 11.8f); path.cubicTo(8, 6, 16, 6, 17.5f, 11.8f); break;
                case WATER: path.moveTo(12, 3.5f); path.cubicTo(16, 8.5f, 18.5f, 11.5f, 18.5f, 14.5f); path.cubicTo(18.5f, 22.5f, 5.5f, 22.5f, 5.5f, 14.5f); path.cubicTo(5.5f, 11.5f, 8, 8.5f, 12, 3.5f); path.close(); break;
                case MEDICINE:
                    c.save(); c.rotate(45, 12, 12); box(c, 3.5f, 8, 20.5f, 16, 4); c.drawLine(12, 8, 12, 16, p); c.restore();
                    break;
                case STAR:
                    for (int i = 0; i <= 10; i++) {
                        double a = -Math.PI / 2 + Math.PI * i / 5, d = i % 2 == 0 ? 8.5 : 4;
                        float x = (float) (12 + d * Math.cos(a)), y = (float) (12.5 + d * Math.sin(a));
                        if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                    }
                    path.close();
                    break;
                default: break;
            }
            c.restore();
            // El trazo se agranda antes de dibujarlo: escalado por el lienzo sale con dientes.
            m.setScale(s, s);
            m.postTranslate(left, up);
            path.transform(m);
            p.setStrokeWidth(2.1f * s);
            c.drawPath(path, p);
        }
    }

    /** Dibuja la huella dentro de un círculo de radio r. */
    static void paw(Canvas c, Paint p, float cx, float cy, float r, float angle) {
        Matrix m = new Matrix();
        m.setTranslate(-12, -11.725f); // el centro de la huella
        m.postScale(r / 12f, r / 12f);
        m.postRotate(angle);
        m.postTranslate(cx, cy);
        Path pad = new Path();
        pad.moveTo(12, 11.2f); pad.cubicTo(9.3f, 11.2f, 6.4f, 14.2f, 6.4f, 16.9f); pad.cubicTo(6.4f, 18.8f, 7.8f, 19.8f, 9.4f, 19.8f);
        pad.cubicTo(10.4f, 19.8f, 11.1f, 19.4f, 12, 19.4f); pad.cubicTo(12.9f, 19.4f, 13.6f, 19.8f, 14.6f, 19.8f);
        pad.cubicTo(16.2f, 19.8f, 17.6f, 18.8f, 17.6f, 16.9f); pad.cubicTo(17.6f, 14.2f, 14.7f, 11.2f, 12, 11.2f); pad.close();
        pad.addOval(7.3f, 4.2f, 11.1f, 9.4f, Path.Direction.CW);
        pad.addOval(12.9f, 4.2f, 16.7f, 9.4f, Path.Direction.CW);
        pad.addOval(3.3f, 8.6f, 6.7f, 13.2f, Path.Direction.CW);
        pad.addOval(17.3f, 8.6f, 20.7f, 13.2f, Path.Direction.CW);
        pad.transform(m);
        c.drawPath(pad, p);
    }

    /** La tilde de GoPet: un hueco redondo donde se estampa una huella. */
    static final class Stamp extends View {
        private boolean done;
        private float drop = 1; // 0 = la huella en el aire, 1 = apoyada
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Stamp(Context c, boolean done) {
            super(c);
            this.done = done;
        }

        void set(boolean value, boolean animate) {
            if (value == done) return;
            done = value;
            drop = 1;
            if (done && animate) {
                android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0, 1);
                a.setDuration(320);
                a.setInterpolator(new OvershootInterpolator(2.2f));
                a.addUpdateListener(x -> { drop = (float) x.getAnimatedValue(); invalidate(); });
                a.start();
            }
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy);
            if (!done) {
                float w = Math.max(Ui.dp(2.5f), r * 0.09f);
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.SURFACE);
                c.drawCircle(cx, cy, r - w / 2, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(w);
                p.setColor(Ui.contrast ? Ui.TEXT : Ui.MUTED);
                c.drawCircle(cx, cy, r - w / 2, p);
                return;
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.PINE);
            c.drawCircle(cx, cy, r, p);
            p.setColor(Ui.BALL);
            c.drawCircle(cx, cy, r - Math.max(Ui.dp(1.5f), r * 0.05f), p);
            p.setColor(Ui.PINE);
            paw(c, p, cx, cy, r * 0.82f * (1.7f - 0.7f * drop), -12);
        }
    }

    /** Chapita de collar con la inicial de la mascota. */
    static final class Tag extends View {
        private final String letter;
        private final int color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Tag(Context c, String name, String id) {
            super(c);
            letter = initial(name);
            color = Ui.TAGS[Math.floorMod(id.hashCode(), Ui.TAGS.length)];
            setContentDescription(name);
        }

        /** "El viejo" → V. */
        private static String initial(String name) {
            String s = name.replaceFirst("(?i)^(el|la|los|las|don|doña)\\s+", "");
            return s.isEmpty() ? "?" : s.substring(0, s.offsetByCodePoints(0, 1)).toUpperCase();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), ring = w * 0.13f, r = w / 2f - ring * 0.6f, cx = w / 2f, cy = getHeight() - r;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(w * 0.05f);
            p.setColor(Ui.MUTED);
            c.drawCircle(cx, cy - r + ring * 0.05f, ring, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            c.drawCircle(cx, cy, r, p);
            p.setColor(Ui.PINE);
            p.setTypeface(Ui.BLACK);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(r * 1.05f);
            c.drawText(letter, cx, cy + r * 0.38f, p);
        }
    }

    /** Avance del día: un casillero por tarea obligatoria. */
    static final class Steps extends View {
        private final int done, total;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Steps(Context c, int done, int total) {
            super(c);
            this.done = done;
            this.total = Math.max(1, total);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas c) {
            float gap = Ui.dp(total > 16 ? 2 : 4), h = getHeight(), w = (getWidth() - gap * (total - 1)) / total;
            for (int i = 0; i < total; i++) {
                float x = i * (w + gap), r = Math.min(h, w) / 2;
                p.setStyle(Paint.Style.FILL);
                p.setColor(i < done ? (Ui.night ? Ui.BALL : Ui.PRIMARY) : Ui.LINE);
                if (i >= done && Ui.contrast) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(Ui.dp(1.5f));
                }
                c.drawRoundRect(x + 1, 1, x + w - 1, h - 1, r, r, p);
            }
        }
    }

    /** QR a partir de los cuadraditos que manda la API. Siempre negro sobre blanco, también de noche. */
    static final class QrCode extends View {
        private JSONArray rows = new JSONArray();
        private final Paint p = new Paint();

        QrCode(Context c) {
            super(c);
            setContentDescription("Código QR para sumarse");
        }

        void set(JSONArray rows) { this.rows = rows; invalidate(); }

        @Override protected void onMeasure(int w, int h) {
            int side = Math.min(MeasureSpec.getSize(w), Ui.dp(320));
            setMeasuredDimension(side, side);
        }

        @Override protected void onDraw(Canvas c) {
            float side = getWidth();
            p.setColor(0xFFFFFFFF);
            p.setAntiAlias(true);
            c.drawRoundRect(0, 0, side, side, Ui.dp(24), Ui.dp(24), p);
            int n = rows.length();
            if (n == 0) return;
            p.setAntiAlias(false);
            p.setColor(0xFF000000);
            int cell = (int) (side / (n + 8)), from = (int) (side - cell * n) / 2;
            for (int y = 0; y < n; y++) {
                String row = rows.optString(y);
                for (int x = 0; x < row.length(); x++) if (row.charAt(x) == '1') c.drawRect(from + x * cell, from + y * cell, from + (x + 1) * cell, from + (y + 1) * cell, p);
            }
        }
    }
}
