package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Credit screen: app info and Ibrahim Reda's own links. */
public class AboutActivity extends Activity {

    private Theme th;

    private static final String[][] SOCIAL = {
            {"f", "Facebook", "Ibrahim Reda", "https://www.facebook.com/share/1Edv6ZFFY3/", "#1877F2"},
            {"ig", "Instagram", "ibrahimreda2215", "https://instagram.com/ibrahimreda2215", "#E1306C"},
            {"\u266A", "TikTok", "himareda660", "https://www.tiktok.com/@himareda660", "#111111"},
            {"\u2706", "WhatsApp", "+20 101 052 2958", "https://wa.me/201010522958", "#25D366"}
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
        page.setPadding(Ui.dp(this, 16), Ui.statusBarHeight(this) + Ui.dp(this, 8), Ui.dp(this, 16), Ui.navBarHeight(this) + Ui.dp(this, 24));
        sv.addView(page, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        root.setLayoutDirection(Ui.dir());

        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.iconButton(this, th, "\u203A", 24f, this::finish));
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        bar.addView(Ui.text(this, S.t("about_title"), 20f, th.text, true), new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(bar);
        page.addView(Ui.space(this, 1, Ui.dp(this, 18)));

        LinearLayout card = Ui.card(this, th, 22, false);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 22));
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(Ui.gradient(this, 0xFF1F8FB8, 0xFF0E5C7A, 22));
        iconBox.addView(new LineIcon(this).kind(LineIcon.FOLDER).color(0xFFFFFFFF),
                new FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44), Gravity.CENTER));
        card.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 84)));
        card.addView(Ui.space(this, 1, Ui.dp(this, 12)));
        card.addView(Ui.text(this, S.t("app_name"), 22f, th.text, true));
        card.addView(Ui.text(this, S.t("about_version", Ui.versionName(this)), 12f, th.sub, false));
        card.addView(Ui.space(this, 1, Ui.dp(this, 10)));
        TextView desc = Ui.text(this, S.t("about_desc"), 12f, th.sub, false);
        desc.setGravity(Gravity.CENTER);
        card.addView(desc);
        page.addView(card);
        page.addView(Ui.space(this, 1, Ui.dp(this, 18)));

        LinearLayout devCard = Ui.card(this, th, 22, false);
        devCard.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        devCard.setGravity(Gravity.CENTER_HORIZONTAL);
        devCard.addView(Ui.text(this, S.t("about_developer"), 11f, th.sub, false));
        devCard.addView(Ui.text(this, "Ibrahim Reda", 20f, th.text, true));
        devCard.addView(Ui.space(this, 1, Ui.dp(this, 14)));

        LinearLayout socials = Ui.row(this);
        socials.setGravity(Gravity.CENTER);
        for (final String[] s : SOCIAL) {
            LinearLayout item = Ui.column(this);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView badge = Ui.text(this, s[0], 18f, 0xFFFFFFFF, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.round(this, Color.parseColor(s[4]), 22));
            item.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
            TextView label = Ui.text(this, s[2], 9f, th.sub, false);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(1);
            item.addView(label);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            socials.addView(item, lp);
            item.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(s[3])));
                } catch (Exception e) {
                    Ui.toast(this, S.t("cannot_open_link"));
                }
            });
        }
        devCard.addView(socials, new LinearLayout.LayoutParams(-1, -2));
        page.addView(devCard);
    }
}
