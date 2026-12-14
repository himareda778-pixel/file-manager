package com.hima.files;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * The theme picker: one square tile per family, packed at the top, each with the COLTON gloss.
 * Tapping a tile applies the family with the current dark/light choice; the switch flips every tile
 * to the other variant so he can see both before choosing.
 */
public final class ThemesActivity extends BaseActivity {

    private boolean dark;
    private LinearLayout grid;

    @Override protected String screenTitle() { return "الثيمات"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected View buildBody() {
        dark = Prefs.themeDark(this);
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        LinearLayout chips = Ui.row(this);
        chips.addView(Ui.chip(this, "غامق", dark, new View.OnClickListener() {
            @Override public void onClick(View v) { dark = true; rebuild(); }
        }));
        chips.addView(Ui.hgap(this, 6));
        chips.addView(Ui.chip(this, "فاتح", !dark, new View.OnClickListener() {
            @Override public void onClick(View v) { dark = false; rebuild(); }
        }));
        col.addView(chips);
        col.addView(Ui.note(this, "نفس ثيمات COLTON بالظبط، زي ما طلبت."));
        grid = Ui.column(this);
        col.addView(grid);
        fillGrid();
        return scroller(col);
    }

    private void rebuild() {
        swapBody(buildBody());
        Ui.refit(root);
    }

    private void fillGrid() {
        grid.removeAllViews();
        List<String> families = new java.util.ArrayList<>(Themes.families().keySet());
        LinearLayout row = null;
        for (int i = 0; i < families.size(); i++) {
            if (i % 3 == 0) {
                row = Ui.row(this);
                row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
                grid.addView(row);
            }
            final String family = families.get(i);
            View tile = tile(family, Themes.families().get(family));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            tile.setLayoutParams(lp);
            row.addView(tile);
        }
    }

    private View tile(final String family, String nameAr) {
        final Themes.P t = Themes.variant(family, dark);
        SquareFrame box = new SquareFrame(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{t.bgTop, t.bgBottom});
        bg.setCornerRadius(Ui.dp(this, 20));
        box.setBackground(bg);
        box.addView(new ShineView(this, 20f), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout inner = Ui.column(this);
        inner.setGravity(Gravity.CENTER);
        TextView label = Ui.text(this, nameAr, 12.5f, t.text, true);
        label.setGravity(Gravity.CENTER);
        inner.addView(label);
        inner.addView(Ui.gap(this, 6));
        LinearLayout dots = Ui.row(this);
        dots.setGravity(Gravity.CENTER);
        dots.addView(dot(t.accent));
        dots.addView(Ui.hgap(this, 4));
        dots.addView(dot(t.accent2));
        inner.addView(dots);
        if (Prefs.themeFamily(this).equals(family)) {
            TextView mark = Ui.text(this, "مختار", 10f, t.text, false);
            mark.setGravity(Gravity.CENTER);
            inner.addView(mark);
        }
        box.addView(inner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setTheme(ThemesActivity.this, family, dark);
                recreate();
            }
        });
        box.setClickable(true);
        return box;
    }

    private View dot(int color) {
        View v = new View(this);
        int s = Ui.dp(this, 12);
        v.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        v.setBackground(Ui.round(this, color, 6f, Color.WHITE, 1f));
        return v;
    }
}
