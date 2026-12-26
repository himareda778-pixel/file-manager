package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The ☰ menu: themes, font, settings. */
public class MenuSheet {

    public static void show(final Activity a, final Theme th, final Runnable onChanged) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout root = new FrameLayout(a);
        root.setPadding(Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16));
        LinearLayout card = Ui.card(a, th, 22, false);
        card.setPadding(Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12));
        card.setLayoutDirection(Ui.dir());

        TextView title = Ui.text(a, S.t("menu"), 15f, th.text, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.bottomMargin = Ui.dp(a, 6);
        tp.rightMargin = Ui.dp(a, 6);
        card.addView(title, tp);

        card.addView(entry(a, th, LineIcon.LAYERS, S.t("menu_themes"), S.t("menu_themes_sub"), () -> {
            d.dismiss();
            a.startActivity(new Intent(a, ThemeActivity.class));
        }));
        card.addView(Ui.space(a, 1, Ui.dp(a, 8)));
        card.addView(entry(a, th, LineIcon.FONT, S.t("menu_font"), S.t("menu_font_sub"), () -> {
            d.dismiss();
            a.startActivity(new Intent(a, FontActivity.class));
        }));
        card.addView(Ui.space(a, 1, Ui.dp(a, 8)));
        card.addView(entry(a, th, LineIcon.SLIDERS, S.t("menu_settings"), S.t("menu_settings_sub"), () -> {
            d.dismiss();
            a.startActivity(new Intent(a, SettingsActivity.class));
        }));

        root.addView(card, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.45f;
            w.setAttributes(lp);
        }
        d.show();
    }

    private static View entry(final Activity a, final Theme th, int icon, String title, String sub, final Runnable onClick) {
        LinearLayout r = Ui.row(a);
        r.setBackground(Ui.round(a, th.tile, 16));
        Ui.addRipple(a, r, th, 16);
        r.setPadding(Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10));
        r.addView(Ui.iconBadge(a, icon, 38, th.tileTop, 0xFFFFFFFF, 12),
                new LinearLayout.LayoutParams(Ui.dp(a, 38), Ui.dp(a, 38)));
        r.addView(Ui.space(a, Ui.dp(a, 10), 1));
        LinearLayout col = Ui.column(a);
        col.setGravity(Ui.grav());
        col.addView(Ui.text(a, title, 14f, th.text, true));
        col.addView(Ui.text(a, sub, 10f, th.sub, false));
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        r.setOnClickListener(v -> onClick.run());
        return r;
    }
}
