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
 * About: the app, and who made it. A stranger opening this screen sees a clean page: the name,
 * the app's own line, and the accounts. Nothing private, no pictures, no personal notes.
 */
public class AboutActivity extends Activity {

    /** The warm gold the page uses for its rules and its small headings. */
    private static final int GOLD = 0xFFE3B268;
    /** The same gold as ink: on a light page the pale gold is not readable, this one is. */
    private static final int GOLD_INK = 0xFF8A5A1E;

    private Theme th;

    /** label, handle, link, brand colour, and the brand mark itself. */
    private static final Object[][] SOCIAL = {
            {"Facebook", "Ibrahim Reda", "https://www.facebook.com/share/1Edv6ZFFY3/", "#1877F2", Brand.FACEBOOK},
            {"Instagram", "ibrahimreda2215", "https://instagram.com/ibrahimreda2215", "#E1306C", Brand.INSTAGRAM},
            {"TikTok", "himareda660", "https://www.tiktok.com/@himareda660", "#111111", Brand.TIKTOK},
            {"GitHub", "himareda778-pixel", "https://github.com/himareda778-pixel", "#24292F", Brand.GITHUB},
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

        page.addView(nameCard());
        page.addView(gap(14));
        page.addView(appCard());
        page.addView(gap(14));
        page.addView(accounts());
        page.addView(gap(16));
        page.addView(footer());
    }

    // ------------------------------------------------------------------ who

    private View nameCard() {
        LinearLayout card = Ui.card(this, th, 22, false);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 24), Ui.dp(this, 18), Ui.dp(this, 22));
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView name = Ui.text(this, "IBRAHIM REDA", 23f, th.text, true);
        name.setTypeface(Typeface.create("serif", Typeface.BOLD));
        name.setLetterSpacing(0.14f);
        name.setGravity(Gravity.CENTER);
        card.addView(name, new LinearLayout.LayoutParams(-1, -2));

        View rule = new View(this);
        rule.setBackground(Ui.round(this, Ui.alpha(GOLD, 0.75f), 2));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 2));
        rlp.topMargin = Ui.dp(this, 12);
        rlp.bottomMargin = Ui.dp(this, 12);
        card.addView(rule, rlp);

        TextView role = Ui.text(this, S.t("about_role"), 12.5f, th.sub, false);
        role.setGravity(Gravity.CENTER);
        role.setLineSpacing(Ui.dp(this, 3), 1f);
        card.addView(role, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    // ------------------------------------------------------------------ the app

    private View appCard() {
        LinearLayout card = Ui.card(this, th, 22, false);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(Ui.gradient(this, 0xFF1F8FB8, 0xFF0E5C7A, 22));
        iconBox.addView(new LineIcon(this).kind(LineIcon.FOLDER).color(0xFFFFFFFF),
                new FrameLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40), Gravity.CENTER));
        card.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76)));
        card.addView(gap(12));

        card.addView(Ui.text(this, S.t("app_name"), 20f, th.text, true));
        TextView version = Ui.text(this, S.t("about_version", Ui.versionName(this)), 11.5f, th.sub, false);
        version.setGravity(Gravity.CENTER);
        card.addView(version);

        TextView desc = Ui.text(this, S.t("about_desc"), 12f, th.sub, false);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = Ui.dp(this, 10);
        card.addView(desc, dlp);
        return card;
    }

    // ------------------------------------------------------------------ his accounts

    private View accounts() {
        LinearLayout card = Ui.card(this, th, 18, false);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.addView(Ui.text(this, S.t("about_accounts"), 13f, ink(), true));
        card.addView(gap(12));

        LinearLayout socials = Ui.row(this);
        socials.setGravity(Gravity.CENTER);
        for (final Object[] s : SOCIAL) {
            LinearLayout item = Ui.column(this);
            item.setGravity(Gravity.CENTER_HORIZONTAL);

            // the brand mark itself, white on the brand colour: a real logo, not a letter
            FrameLayout badge = new FrameLayout(this);
            badge.setBackground(Ui.round(this, Color.parseColor((String) s[3]), 22));
            int inner = Ui.dp(this, 24);
            badge.addView(new BrandMark(this, (Integer) s[4]),
                    new FrameLayout.LayoutParams(inner, inner, Gravity.CENTER));
            item.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));

            TextView label = Ui.text(this, (String) s[1], 8.5f, th.sub, false);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(1);
            label.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            item.addView(label);

            socials.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
            item.setOnClickListener(v -> {
                Ui.tap(this, (String) s[0]);
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse((String) s[2])));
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
        TextView made = Ui.text(this, S.t("about_made"), 11f, Ui.alpha(th.sub, 0.9f), false);
        made.setGravity(Gravity.CENTER);
        col.addView(made);
        return col;
    }

    /** One brand mark, white, inside the coloured circle. */
    private static final class BrandMark extends View {
        private final int kind;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        BrandMark(android.content.Context c, int kind) {
            super(c);
            this.kind = kind;
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float size = Math.min(getWidth(), getHeight());
            Brand.draw(c, kind, (getWidth() - size) / 2f, (getHeight() - size) / 2f, size, 0xFFFFFFFF, paint);
        }
    }

    /** The gold, darkened on a light page so the small text stays readable. */
    private int ink() { return th.dark ? GOLD : GOLD_INK; }

    private View gap(int dp) { return Ui.space(this, 1, Ui.dp(this, dp)); }
}
