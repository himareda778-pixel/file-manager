package com.hima.files;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Shared chrome for every screen: theme, background waves, toolbar, the left menu and insets.
 *
 * Each screen is its own Activity, so "one back button returns straight to where he came from"
 * (his 2026-11-24 rule) is simply {@code finish()} instead of walking up a path.
 */
public abstract class BaseActivity extends Activity {

    protected FrameLayout root;
    protected LinearLayout shell;
    protected LinearLayout bar;
    protected FrameLayout body;
    protected LinearLayout bottom;
    protected TextView titleView;
    protected View drawer;
    protected boolean drawerOpen;
    protected boolean showMenu = true;
    protected boolean showBack;

    protected abstract String screenTitle();

    /** Small line under the app name; the home screen puts his name here. */
    protected String screenSubtitle() { return null; }

    /** Build the screen content. Called once the chrome exists. */
    protected abstract View buildBody();

    protected boolean wantsMenu() { return true; }
    protected boolean wantsBack() { return false; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.migrateIfNeeded(this);
        Themes.load(this);
        showMenu = wantsMenu();
        showBack = wantsBack();
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(0x00000000);
            getWindow().setNavigationBarColor(Themes.p.bgTop);
        }
        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Themes.p.bgTop, Themes.p.bgBottom});
        root.setBackground(bg);
        root.addView(new Waves(this, !Prefs.reduceMotion(this)),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        root.addView(shell, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        bar = buildBar();
        shell.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        body = new FrameLayout(this);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        shell.addView(body, bodyLp);

        bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        shell.addView(bottom, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildDrawer();
        setContentView(root);
        applyInsets();

        View content = buildBody();
        if (content != null) body.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Ui.refit(root);
        Anim.enter(this, content);
    }

    private void applyInsets() {
        if (Build.VERSION.SDK_INT >= 21) {
            root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int top, bottomInset;
                    if (Build.VERSION.SDK_INT >= 30) {
                        android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                        top = i.top;
                        bottomInset = i.bottom;
                    } else {
                        top = insets.getSystemWindowInsetTop();
                        bottomInset = insets.getSystemWindowInsetBottom();
                    }
                    v.setPadding(0, top, 0, bottomInset);
                    return insets;
                }
            });
        }
    }

    protected LinearLayout buildBar() {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        if (showMenu) {
            // A three-line mark drawn as text keeps us from shipping another icon for one button.
            TextView m = Ui.text(this, "\u2630", 20f, Themes.p.text, false);
            m.setGravity(Gravity.CENTER);
            int s = Ui.dp(this, 40);
            m.setLayoutParams(new LinearLayout.LayoutParams(s, s));
            m.setBackground(Ui.round(this, Themes.track, 12f));
            m.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { toggleDrawer(); }
            });
            row.addView(m);
            row.addView(Ui.hgap(this, 8));
        }
        LinearLayout titles = Ui.column(this);
        titleView = Ui.text(this, screenTitle(), 18f, Themes.p.text, true);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titles.addView(titleView);
        String sub = screenSubtitle();
        if (sub != null && !sub.isEmpty()) {
            TextView st = Ui.text(this, sub, 11.5f, Themes.p.dim, false);
            st.setSingleLine(true);
            titles.addView(st);
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titles.setLayoutParams(tlp);
        row.addView(titles);
        if (showBack) {
            TextView back = Ui.text(this, "\u2190", 20f, Themes.p.text, false);
            back.setGravity(Gravity.CENTER);
            int s = Ui.dp(this, 40);
            back.setLayoutParams(new LinearLayout.LayoutParams(s, s));
            back.setBackground(Ui.round(this, Themes.track, 12f));
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
            row.addView(back);
        }
        return row;
    }

    protected View iconButton(int resId, View.OnClickListener l) {
        FrameLayout f = new FrameLayout(this);
        int s = Ui.dp(this, 40);
        f.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        f.setBackground(Ui.round(this, Themes.track, 12f));
        android.widget.ImageView iv = Ui.icon(this, resId, 20, Themes.p.text);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER);
        f.addView(iv, lp);
        f.setOnClickListener(l);
        f.setClickable(true);
        return f;
    }

    /** The menu holds exactly two things: themes and settings (no guide page). */
    private void buildDrawer() {
        drawer = new LinearLayout(this) {{ setOrientation(VERTICAL); }};
        LinearLayout panel = Ui.column(this);
        panel.setBackground(Ui.round(this, Themes.p.card, 0f));
        int pad = Ui.dp(this, 16);
        panel.setPadding(pad, pad, pad, pad);
        TextView head = Ui.text(this, "ملفاتي", 20f, Themes.p.text, true);
        panel.addView(head);
        panel.addView(Ui.note(this, "اختر الثيم أو الإعدادات"));
        panel.addView(Ui.gap(this, 12));
        panel.addView(drawerItem(R.drawable.ic_launcher_fg, "الثيمات", new Runnable() {
            @Override public void run() { startActivity(new Intent(BaseActivity.this, ThemesActivity.class)); }
        }));
        panel.addView(drawerItem(R.drawable.ic_analysis, "الإعدادات", new Runnable() {
            @Override public void run() { startActivity(new Intent(BaseActivity.this, SettingsActivity.class)); }
        }));
        panel.addView(drawerItem(R.drawable.ic_recent, "حالة التطبيق", new Runnable() {
            @Override public void run() { startActivity(new Intent(BaseActivity.this, StatusActivity.class)); }
        }));
        panel.addView(Ui.gap(this, 8));
        panel.addView(drawerItem(R.drawable.ic_star, "عن التطبيق", new Runnable() {
            @Override public void run() { startActivity(new Intent(BaseActivity.this, AboutActivity.class)); }
        }));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(this, 280), ViewGroup.LayoutParams.MATCH_PARENT);
        // Absolute LEFT, not START: the layout is right-to-left, and he wants the menu on the left.
        lp.gravity = Gravity.LEFT;
        ((ViewGroup) drawer).addView(panel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(drawer, lp);
        drawer.setVisibility(View.GONE);
        drawer.setTranslationX(-Ui.dp(this, 280));
        drawer.setElevation(Ui.dp(this, 12));
    }

    private View drawerItem(int icon, String label, final Runnable action) {
        LinearLayout r = Ui.row(this);
        int p = Ui.dp(this, 10);
        r.setPadding(p, p, p, p);
        r.setBackground(Ui.rowBg(this, false));
        r.addView(Ui.icon(this, icon, 20, Themes.p.accent));
        r.addView(Ui.hgap(this, 12));
        r.addView(Ui.text(this, label, 15f, Themes.p.text, false));
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeDrawer(); action.run(); }
        });
        return r;
    }

    protected void toggleDrawer() {
        if (drawerOpen) closeDrawer(); else openDrawer();
    }

    protected void openDrawer() {
        drawerOpen = true;
        drawer.setVisibility(View.VISIBLE);
        if (Prefs.reduceMotion(this)) drawer.setTranslationX(0);
        else drawer.animate().translationX(0).setDuration(180).start();
    }

    protected void closeDrawer() {
        drawerOpen = false;
        if (Prefs.reduceMotion(this)) {
            drawer.setTranslationX(-Ui.dp(this, 280));
            drawer.setVisibility(View.GONE);
        } else {
            drawer.animate().translationX(-Ui.dp(this, 280)).setDuration(160).withEndAction(new Runnable() {
                @Override public void run() { drawer.setVisibility(View.GONE); }
            }).start();
        }
    }

    @Override public void onBackPressed() {
        if (drawerOpen) { closeDrawer(); return; }
        super.onBackPressed();
    }

    /** Replace the body after a data change. */
    protected void swapBody(View v) {
        body.removeAllViews();
        if (v != null) body.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Ui.refit(root);
    }

    protected ScrollView scroller(View inner) {
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.addView(inner, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return s;
    }

    protected void setTitleText(String t) {
        if (titleView != null) titleView.setText(t);
    }
}
