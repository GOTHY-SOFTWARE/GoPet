package com.gothysoftware.gopet;

/** Pregunta antes de algo que no se puede deshacer. */
final class Confirm extends Screen {
    interface Action { void run(Confirm screen); }

    private final String question, detail, label;
    private final Action action;

    Confirm(String question, String detail, String label, Action action) {
        this.question = question;
        this.detail = detail;
        this.label = label;
        this.action = action;
    }

    @Override void build() {
        title(question);
        hint(detail);
        android.widget.TextView yes = primary(label, () -> action.run(this));
        yes.setBackground(Ui.touch(Ui.shape(Ui.DANGER, 31, 0, 0)));
        yes.setTextColor(Ui.night ? 0xFF3B0A05 : 0xFFFFFFFF);
        secondary("No, volver", () -> a.pop(1));
    }
}
