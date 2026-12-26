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

/**
 * Theme picker. Twelve palettes from assets/themes.json, shown as live previews.
 * No names: the colours are the label.
 */
public class ThemeActivity extends Activity {

    private Theme th;
    private LinearLayout page;
    private FrameLayout root;
    private BackgroundView bg;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(App.arabic(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme.init(this);
        th = Theme.current(this);
        Ui.edgeToEdge(this, th);
        root = new FrameLayout(this);
        bg = new BackgroundView(this);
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

    private void restartUi() {
        th = Theme.current(this);
        Ui.edgeToEdge(this, th);
        if (bg != null) bg.setColors(th.bg1, th.bg2, th.blob1, th.blob2);
        if (root != null) root.setLayoutDirection(Ui.dir());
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
                restartUi();
            });
            modes.addView(chip, lp);
        }
        page.addView(modes);
        page.addView(Ui.space(this, 1, Ui.dp(this, 18)));

        List<Theme> all = Theme.shown();
        for (int i = 0; i < all.size(); i += 2) {
            LinearLayout row = Ui.row(this);
            for (int j = 0; j < 2; j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.leftMargin = j == 0 ? 0 : Ui.dp(this, 6);
                lp.rightMargin = j == 1 ? 0 : Ui.dp(this, 6);
                if (i + j < all.size()) row.addView(preview(all.get(i + j)), lp);
                else row.addView(new View(this), lp);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = Ui.dp(this, 12);
            page.addView(row, rp);
        }
    }

    /** One palette drawn as a tiny screen: background, a card with text lines, and the accent dots. */
    private View preview(final Theme t) {
        final boolean selected = t.id.equals(Prefs.themeId(this));

        LinearLayout box = Ui.column(this);
        box.setBackground(Ui.roundStroke(this, t.bgToken,
                selected ? th.accent : t.borderToken, 20, selected ? 2.5f : 1f));
        box.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        Ui.addRipple(this, box, th, 20);

        LinearLayout inner = Ui.column(this);
        inner.setBackground(Ui.roundStroke(this, t.cardToken, t.borderToken, 14, 1));
        inner.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));

        View titleLine = new View(this);
        titleLine.setBackground(Ui.round(this, t.textToken, 3));
        inner.addView(titleLine, new LinearLayout.LayoutParams(Ui.dp(this, 78), Ui.dp(this, 7)));

        View subLine = new View(this);
        subLine.setBackground(Ui.round(this, Theme.alpha(t.textToken, 0.45f), 3));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 5));
        sp.topMargin = Ui.dp(this, 6);
        inner.addView(subLine, sp);

        View pill = new View(this);
        pill.setBackground(Ui.round(this, t.primaryToken, 6));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 12));
        pp.topMargin = Ui.dp(this, 9);
        inner.addView(pill, pp);

        box.addView(inner, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout dots = Ui.row(this);
        dots.setGravity(Gravity.CENTER_VERTICAL);
        int[] dotColors = {t.primaryToken, t.secondaryToken, t.textToken, t.borderToken};
        for (int i = 0; i < dotColors.length; i++) {
            View dot = new View(this);
            dot.setBackground(Ui.round(this, dotColors[i], 6));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(this, 12), Ui.dp(this, 12));
            dl.leftMargin = i == 0 ? 0 : Ui.dp(this, 6);
            dots.addView(dot, dl);
        }
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
        dp.topMargin = Ui.dp(this, 10);
        box.addView(dots, dp);

        box.setOnClickListener(v -> {
            Prefs.setThemeId(this, t.id);
            restartUi();
        });
        return box;
    }
}
