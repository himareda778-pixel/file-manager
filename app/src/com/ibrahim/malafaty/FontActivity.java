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

/** Font family and size. */
public class FontActivity extends Activity {

    private Theme th;
    private FrameLayout root;
    private BackgroundView bg;
    private LinearLayout page;

    private static final String[] FAMILY_IDS = {"default", "sans-serif-light", "sans-serif-condensed", "serif", "monospace"};
    private static final String[] FAMILY_KEYS = {"family_default", "family_light", "family_condensed", "family_serif", "family_mono"};
    private static final float[] SIZES = {0.9f, 1f, 1.12f, 1.25f};
    private static final String[] SIZE_KEYS = {"size_small", "size_normal", "size_large", "size_xlarge"};

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(App.arabic(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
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
        page.removeAllViews();
        build();
    }

    private void build() {
        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.iconButton(this, th, LineIcon.BACK, this::finish));
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        bar.addView(Ui.text(this, S.t("font_title"), 20f, th.text, true), new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(bar);
        page.addView(Ui.space(this, 1, Ui.dp(this, 16)));

        page.addView(Ui.text(this, S.t("font_family"), 12f, th.accent, true));
        page.addView(Ui.space(this, 1, Ui.dp(this, 8)));
        for (int i = 0; i < FAMILY_IDS.length; i++) {
            final String id = FAMILY_IDS[i];
            boolean selected = id.equals(Prefs.fontFamily(this));
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.roundStroke(this, selected ? Theme.alpha(th.accent, 0.16f) : th.card,
                    selected ? th.accent : th.cardStroke, 14, selected ? 1.5f : 1));
            Ui.addRipple(this, row, th, 14);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            TextView t = Ui.text(this, S.t(FAMILY_KEYS[i]), 14f, th.text, false);
            t.setTypeface(android.graphics.Typeface.create(id, android.graphics.Typeface.NORMAL));
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            if (selected) row.addView(Ui.text(this, S.t("selected"), 10f, th.accent, true));
            row.setOnClickListener(v -> {
                Prefs.setFontFamily(this, id);
                restartUi();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Ui.dp(this, 8);
            page.addView(row, lp);
        }

        page.addView(Ui.space(this, 1, Ui.dp(this, 18)));
        page.addView(Ui.text(this, S.t("font_size"), 12f, th.accent, true));
        page.addView(Ui.space(this, 1, Ui.dp(this, 8)));
        LinearLayout sizes = Ui.row(this);
        for (int i = 0; i < SIZES.length; i++) {
            final float v = SIZES[i];
            boolean selected = Math.abs(Prefs.fontScale(this) - v) < 0.01f;
            TextView chip = Ui.chip(this, th, S.t(SIZE_KEYS[i]), selected);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.leftMargin = i == 0 ? 0 : Ui.dp(this, 6);
            chip.setOnClickListener(x -> {
                Prefs.setFontScale(this, v);
                restartUi();
            });
            sizes.addView(chip, lp);
        }
        page.addView(sizes);

        page.addView(Ui.space(this, 1, Ui.dp(this, 18)));
        LinearLayout preview = Ui.card(this, th, 16, false);
        preview.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        preview.addView(Ui.text(this, S.t("font_preview"), 12f, th.sub, false));
        preview.addView(Ui.text(this, S.t("font_preview_text"), 16f, th.text, true));
        preview.addView(Ui.text(this, S.t("font_preview_sub"), 12f, th.sub, false));
        page.addView(preview);
    }
}
