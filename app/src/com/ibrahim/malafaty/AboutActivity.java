package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * About: his page. A photograph of him as the man from Red Dead, the ridge he rides at sunset,
 * a wanted poster with his name on it, the three things we built together, and his accounts.
 * Everything here is his: his name, his accounts, his apps. Nothing is a company page.
 */
public class AboutActivity extends Activity {

    /** The warm gold the sunset light leaves on everything. */
    private static final int GOLD = 0xFFE3B268;
    /** The same gold as ink: on a light page the pale gold is not readable, this one is. */
    private static final int GOLD_INK = 0xFF8A5A1E;

    private Theme th;

    private static final String[][] SOCIAL = {
            {"f", "Facebook", "Ibrahim Reda", "https://www.facebook.com/share/1Edv6ZFFY3/", "#1877F2"},
            {"ig", "Instagram", "ibrahimreda2215", "https://instagram.com/ibrahimreda2215", "#E1306C"},
            {"\u266A", "TikTok", "himareda660", "https://www.tiktok.com/@himareda660", "#111111"},
            {"GH", "GitHub", "himareda778-pixel", "https://github.com/himareda778-pixel", "#24292F"},
    };

    /** The three apps we built together, in the order they happened. */
    private static final int[][] BUILT = {
            {LineIcon.STORAGE, 0},
            {LineIcon.FOLDER, 1},
            {LineIcon.GRID, 2},
    };

    @Override
    protected void attachBaseContext(android.content.Context base) {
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
        LinearLayout page = Ui.column(this);
        Ui.applyInsets(this, page, 16, 8, 16, 24);
        sv.addView(page, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        root.setLayoutDirection(Ui.dir());

        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.iconButton(this, th, "\u203A", 24f, this::finish));
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        bar.addView(Ui.text(this, S.t("about_title"), 20f, th.text, true), new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(bar);
        page.addView(gap(16));

        page.addView(hero());
        page.addView(gap(16));
        page.addView(wanted());
        page.addView(gap(14));
        page.addView(built());
        page.addView(gap(14));
        page.addView(accounts());
        page.addView(gap(14));
        page.addView(footer());
    }

    // ------------------------------------------------------------------ the photograph

    private View hero() {
        LinearLayout card = Ui.card(this, th, 22, false);
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 18));
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        // the ridge at sunset, framed like a photograph laid on the card
        // in the dark themes the photograph sinks into the card; in the light ones it keeps its
        // own warm shadow instead of washing out to white
        int scrimTo = th.dark ? Ui.alpha(th.card, 0.95f) : 0xCC2A1810;
        ArtworkView art = new ArtworkView(this, Art.trail(this), 0x00000000, scrimTo, 14);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 148));
        card.addView(art, alp);

        // his picture, set into the bottom edge of the photograph
        PortraitView portrait = new PortraitView(this, Art.portrait(this), GOLD);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(Ui.dp(this, 128), Ui.dp(this, 128));
        plp.topMargin = -Ui.dp(this, 58);
        plp.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(portrait, plp);

        TextView name = Ui.text(this, "IBRAHIM REDA", 23f, th.text, true);
        name.setTypeface(Typeface.create("serif", Typeface.BOLD));
        name.setLetterSpacing(0.14f);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = Ui.dp(this, 10);
        card.addView(name, nlp);

        View rule = new View(this);
        rule.setBackground(Ui.round(this, Ui.alpha(GOLD, 0.75f), 2));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 2));
        rlp.topMargin = Ui.dp(this, 10);
        rlp.bottomMargin = Ui.dp(this, 10);
        card.addView(rule, rlp);

        TextView dedication = Ui.text(this, S.t("about_dedication"), 12.5f, th.sub, false);
        dedication.setGravity(Gravity.CENTER);
        dedication.setLineSpacing(Ui.dp(this, 3), 1f);
        card.addView(dedication, new LinearLayout.LayoutParams(-1, -2));

        TextView from = Ui.text(this, S.t("about_from"), 12f, ink(), true);
        from.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
        flp.topMargin = Ui.dp(this, 6);
        card.addView(from, flp);
        return card;
    }

    // ------------------------------------------------------------------ the poster

    private View wanted() {
        LinearLayout card = Ui.card(this, th, 18, false);
        // a sheet of paper, warm rather than grey, so it reads as a poster and not as a panel
        card.setBackground(Ui.roundStroke(this, Theme.mix(th.card, GOLD, th.dark ? 0.07f : 0.10f),
                Ui.alpha(GOLD, 0.35f), 18, 1));
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 16));
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        card.addView(rule());
        TextView head = Ui.text(this, S.t("about_wanted"), 27f, th.text, true);
        head.setTypeface(Typeface.create("serif", Typeface.BOLD));
        head.setLetterSpacing(0.22f);
        head.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.topMargin = Ui.dp(this, 8);
        hlp.bottomMargin = Ui.dp(this, 6);
        card.addView(head, hlp);
        card.addView(rule());

        TextView who = Ui.text(this, "IBRAHIM REDA", 15f, th.text, true);
        who.setLetterSpacing(0.20f);
        who.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, -2);
        wlp.topMargin = Ui.dp(this, 10);
        card.addView(who, wlp);

        TextView charges = Ui.text(this, S.t("about_wanted_charges"), 12f, th.sub, false);
        charges.setGravity(Gravity.CENTER);
        charges.setLineSpacing(Ui.dp(this, 2), 1f);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = Ui.dp(this, 6);
        card.addView(charges, clp);

        TextView reward = Ui.text(this, S.t("about_wanted_reward"), 12f, ink(), true);
        reward.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = Ui.dp(this, 10);
        card.addView(reward, rlp);
        return card;
    }

    private View rule() {
        View v = new View(this);
        v.setBackground(Ui.round(this, Ui.alpha(GOLD, 0.45f), 1));
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));
        return v;
    }

    // ------------------------------------------------------------------ what we built

    private View built() {
        LinearLayout card = Ui.card(this, th, 18, false);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        card.setGravity(Ui.grav());

        card.addView(Ui.text(this, S.t("about_journey"), 13f, ink(), true));
        card.addView(gap(10));
        for (int[] app : BUILT) {
            LinearLayout row = Ui.row(this);
            row.addView(Ui.iconBadge(this, app[0], 34, th.tileTop, 0xFFFFFFFF, 10),
                    new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34)));
            row.addView(Ui.space(this, Ui.dp(this, 10), 1));
            LinearLayout col = Ui.column(this);
            col.setGravity(Ui.grav());
            col.addView(Ui.text(this, S.t("about_built_" + app[1]), 14f, th.text, true));
            col.addView(Ui.text(this, S.t("about_built_" + app[1] + "_sub"), 11f, th.sub, false));
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            if (app[1] > 0) lp.topMargin = Ui.dp(this, 12);
            card.addView(row, lp);
        }
        return card;
    }

    // ------------------------------------------------------------------ his accounts

    private View accounts() {
        LinearLayout card = Ui.card(this, th, 18, false);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.addView(Ui.text(this, S.t("about_accounts"), 13f, ink(), true));
        card.addView(gap(12));

        LinearLayout socials = Ui.row(this);
        socials.setGravity(Gravity.CENTER);
        for (final String[] s : SOCIAL) {
            LinearLayout item = Ui.column(this);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView badge = Ui.text(this, s[0], 17f, 0xFFFFFFFF, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.round(this, Color.parseColor(s[4]), 22));
            item.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
            TextView label = Ui.text(this, s[2], 8.5f, th.sub, false);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(1);
            label.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            item.addView(label);
            socials.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
            item.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(s[3])));
                } catch (Exception e) {
                    Ui.toast(this, S.t("cannot_open_link"));
                }
            });
        }
        card.addView(socials, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    // ------------------------------------------------------------------ the small print

    private View footer() {
        LinearLayout col = Ui.column(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(Ui.text(this, S.t("about_version_name", Ui.versionName(this)), 11f, th.sub, false));
        TextView made = Ui.text(this, S.t("about_made"), 11f, Ui.alpha(th.sub, 0.9f), false);
        made.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, 4);
        col.addView(made, lp);
        return col;
    }

    /** The gold, darkened on a light page so the small text stays readable. */
    private int ink() { return th.dark ? GOLD : GOLD_INK; }

    private View gap(int dp) { return Ui.space(this, 1, Ui.dp(this, dp)); }
}
