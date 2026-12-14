package com.hima.files;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * About: his name in English with the four social icons he chose, each opening the account or chat
 * directly, with the account name printed under the icon (his 2026-11-24 request).
 */
public final class AboutActivity extends BaseActivity {

    public static final String RELEASE_URL = "https://github.com/himareda778-pixel/file-manager/releases/tag/v1.0.0";

    @Override protected String screenTitle() { return "عن التطبيق"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected View buildBody() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        col.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout logo = new SquareFrame(this);
        int s = Ui.dp(this, 96);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        logo.setLayoutParams(lp);
        logo.setBackground(Ui.round(this, Themes.soft(Themes.p.accent), 24f));
        logo.addView(Ui.icon(this, R.drawable.ic_launcher_fg, 64, Themes.p.accent),
                new FrameLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64), Gravity.CENTER));
        col.addView(logo);
        col.addView(Ui.gap(this, 10));
        col.addView(Ui.text(this, "ملفاتي", 22f, Themes.p.text, true));
        col.addView(Ui.note(this, "مدير ملفات بسيط يعمل على نظام الملفات الحقيقي للهاتف."));
        col.addView(Ui.gap(this, 16));
        col.addView(Ui.text(this, "Ibrahim Reda", 20f, Themes.p.accent, true));
        col.addView(Ui.gap(this, 10));

        LinearLayout social = Ui.row(this);
        social.setGravity(Gravity.CENTER);
        social.addView(socialItem(R.drawable.ic_social_facebook, "Facebook", "https://www.facebook.com/share/1Edv6ZFFY3/"));
        social.addView(socialItem(R.drawable.ic_social_instagram, "Instagram", "https://instagram.com/ibrahimreda2215"));
        social.addView(socialItem(R.drawable.ic_social_tiktok, "TikTok", "https://www.tiktok.com/@himareda660"));
        social.addView(socialItem(R.drawable.ic_social_whatsapp, "WhatsApp", "https://wa.me/201010522958"));
        col.addView(social);
        col.addView(Ui.gap(this, 18));
        LinearLayout release = Ui.card(this);
        release.addView(Ui.text(this, "رابط الإصدار", 14f, Themes.p.text, true));
        release.addView(Ui.note(this, RELEASE_URL));
        release.addView(Ui.gap(this, 6));
        release.addView(Ui.button(this, "افتح الرابط", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!OpenWith.openUrl(AboutActivity.this, RELEASE_URL)) Ui.toast(AboutActivity.this, "لا يوجد تطبيق يفتح الرابط");
            }
        }));
        col.addView(release);
        col.addView(Ui.gap(this, 12));
        col.addView(Ui.note(this, "الإصدار " + versionName()));
        return scroller(col);
    }

    private View socialItem(int icon, String label, final String url) {
        LinearLayout item = Ui.column(this);
        item.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        item.setLayoutParams(lp);
        FrameLayout box = new FrameLayout(this);
        int s = Ui.dp(this, 48);
        box.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        box.setBackground(Ui.round(this, Themes.p.card, 16f, Themes.line, 1f));
        box.addView(Ui.icon(this, icon, 24, Themes.p.accent),
                new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24), Gravity.CENTER));
        item.addView(box);
        item.addView(Ui.gap(this, 6));
        TextView t = Ui.text(this, label, 10.5f, Themes.p.dim, false);
        t.setGravity(Gravity.CENTER);
        item.addView(t);
        item.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!OpenWith.openUrl(AboutActivity.this, url)) Ui.toast(AboutActivity.this, "لا يوجد تطبيق يفتح الرابط");
            }
        });
        item.setClickable(true);
        return item;
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "1.0.0";
        }
    }
}
