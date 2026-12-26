package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Theme picker: six palettes plus light / dark / automatic. */
public class ThemeActivity extends Activity {

    private Theme th;
    private LinearLayout page;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(App.arabic(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = Theme.current(this);
        Ui.edgeToEdge(this, th);
        FrameLayout root = new FrameLayout(this);
        BackgroundView bg = new BackgroundView(this);
        bg.setColors(th.bg1, th.bg2, th.blob1, th.blob2);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        page = Ui.column(this);
        page.setPadding(Ui.dp(this, 16), Ui.statusBarHeight(this) + Ui.dp(this, 8), Ui.dp(this, 16), Ui.navBarHeight(this) + Ui.dp(this, 24));
        sv.addView(page, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        root.setLayoutDirection(Ui.dir());
        build();
    }

    private void build() {
        page.removeAllViews();
        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.iconButton(this, th, LineIcon.BACK, this::finish));
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        bar.addView(Ui.text(this, S.t("themes_title"), 20f, th.text, true), new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(bar);
        page.addView(Ui.space(this, 1, Ui.dp(this, 14)));

        page.addView(Ui.text(this, S.t("themes_mode"), 12f, th.accent, true));
        page.addView(Ui.space(this, 1, Ui.dp(this, 8)));
        LinearLayout modes = Ui.row(this);
        String[] names = {S.t("mode_auto"), S.t("mode_light"), S.t("mode_dark")};
        String[] values = {"auto", "light", "dark"};
        for (int i = 0; i < 3; i++) {
            final String v = values[i];
            boolean selected = v.equals(Prefs.nightMode(this));
            TextView chip = Ui.chip(this, th, names[i], selected);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.leftMargin = i == 0 ? 0 : Ui.dp(this, 6);
            chip.setOnClickListener(x -> {
                Prefs.setNightMode(this, v);
                recreate();
            });
            modes.addView(chip, lp);
        }
        page.addView(modes);
        page.addView(Ui.space(this, 1, Ui.dp(this, 16)));

        page.addView(Ui.text(this, S.t("themes_color"), 12f, th.accent, true));
        page.addView(Ui.space(this, 1, Ui.dp(this, 8)));

        List<Theme> all = Theme.all();
        for (int i = 0; i < all.size(); i += 2) {
            LinearLayout row = Ui.row(this);
            for (int j = 0; j < 2; j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.leftMargin = j == 0 ? 0 : Ui.dp(this, 5);
                lp.rightMargin = j == 1 ? 0 : Ui.dp(this, 5);
                if (i + j < all.size()) row.addView(themeCard(all.get(i + j)), lp);
                else row.addView(new View(this), lp);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = Ui.dp(this, 10);
            page.addView(row, rp);
        }
    }

    private View themeCard(final Theme t) {
        boolean selected = t.id.equals(Prefs.themeId(this));
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.gradient(this, t.tileTop, t.tileBottom, 18));
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        card.setGravity(Ui.grav());
        Ui.addRipple(this, card, th, 18);

        TextView name = Ui.text(this, t.name, 15f, 0xFFFFFFFF, true);
        card.addView(name);
        TextView mark = Ui.text(this, selected ? S.t("selected") : " ", 10f, 0xD9FFFFFF, false);
        card.addView(mark);

        LinearLayout dots = Ui.row(this);
        int[] dotsColors = {t.accent, Theme.lighten(t.accent, 0.5f), 0xFFFFFFFF};
        for (int i = 0; i < dotsColors.length; i++) {
            View dot = new View(this);
            dot.setBackground(Ui.round(this, dotsColors[i], 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 12), Ui.dp(this, 12));
            lp.leftMargin = i == 0 ? 0 : Ui.dp(this, 6);
            dots.addView(dot, lp);
        }
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
        dp.topMargin = Ui.dp(this, 10);
        card.addView(dots, dp);

        card.setOnClickListener(v -> {
            Prefs.setThemeId(this, t.id);
            recreate();
        });
        return card;
    }
}
