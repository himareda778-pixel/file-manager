package com.hima.files;

import android.app.Activity;
import android.app.Dialog;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Small themed dialogs (choice list, one-line input, confirm). Built from the same Ui helpers as the
 * screens so text size and theme apply here too, which the old build did not do.
 */
public final class Sheet {

    private Sheet() {}

    /** Choice sheet. */
    public static void choose(Activity a, String title, String[] labels, Runnable[] actions) {
        final Dialog d = new Dialog(a);
        LinearLayout box = Ui.column(a);
        box.setBackground(Ui.round(a, Themes.p.card, 20f, Themes.line, 1f));
        int p = Ui.dp(a, 16);
        box.setPadding(p, p, p, p);
        if (title != null && !title.isEmpty()) {
            box.addView(Ui.text(a, title, 16f, Themes.p.text, true));
            box.addView(Ui.gap(a, 8));
        }
        for (int i = 0; i < labels.length; i++) {
            final Runnable action = actions[i];
            LinearLayout row = Ui.row(a);
            int rp = Ui.dp(a, 12);
            row.setPadding(rp, rp, rp, rp);
            row.setBackground(Ui.rowBg(a, false));
            row.addView(Ui.text(a, labels[i], 15f, Themes.p.text, false));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    d.dismiss();
                    if (action != null) action.run();
                }
            });
            box.addView(row);
        }
        box.addView(Ui.gap(a, 6));
        box.addView(Ui.button(a, "إغلاق", false, new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        }));
        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    public interface OnText {
        void onText(String value);
    }

    /** One-line input (new folder name, search term). */
    public static void input(final Activity a, String title, String hint, String initial, final OnText onOk) {
        final Dialog d = new Dialog(a);
        LinearLayout box = Ui.column(a);
        box.setBackground(Ui.round(a, Themes.p.card, 20f, Themes.line, 1f));
        int p = Ui.dp(a, 16);
        box.setPadding(p, p, p, p);
        box.addView(Ui.text(a, title, 16f, Themes.p.text, true));
        box.addView(Ui.gap(a, 10));
        final EditText input = new EditText(a);
        input.setHint(hint);
        input.setText(initial);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextColor(Themes.p.text);
        input.setHintTextColor(Themes.p.dim);
        input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.spPx(a, 15f));
        input.setBackground(Ui.round(a, Themes.track, 12f, Themes.line, 1f));
        int ip = Ui.dp(a, 10);
        input.setPadding(ip, ip, ip, ip);
        box.addView(input);
        box.addView(Ui.gap(a, 12));
        LinearLayout buttons = Ui.row(a);
        buttons.addView(Ui.button(a, "تم", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String value = input.getText().toString();
                d.dismiss();
                onOk.onText(value);
            }
        }));
        buttons.addView(Ui.hgap(a, 8));
        buttons.addView(Ui.button(a, "إلغاء", false, new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        }));
        box.addView(buttons);
        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        input.requestFocus();
    }

    /** Yes/no with a plain sentence. */
    public static void confirm(final Activity a, String title, String message, String okLabel, final Runnable onOk) {
        final Dialog d = new Dialog(a);
        LinearLayout box = Ui.column(a);
        box.setBackground(Ui.round(a, Themes.p.card, 20f, Themes.line, 1f));
        int p = Ui.dp(a, 16);
        box.setPadding(p, p, p, p);
        box.addView(Ui.text(a, title, 16f, Themes.p.text, true));
        box.addView(Ui.note(a, message));
        box.addView(Ui.gap(a, 12));
        LinearLayout buttons = Ui.row(a);
        buttons.addView(Ui.button(a, okLabel, true, new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); onOk.run(); }
        }));
        buttons.addView(Ui.hgap(a, 8));
        buttons.addView(Ui.button(a, "إلغاء", false, new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        }));
        box.addView(buttons);
        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }
}
