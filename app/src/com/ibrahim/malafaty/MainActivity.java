package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Home: storage card, six square sections, trash, device parts and the search capsule. */
public class MainActivity extends Activity {

    private Theme th;
    private Scan scan;
    private boolean hasFull = false;
    private String themeKey = "";
    private BackgroundView bg;

    private TextView storageLine, storageLine2, storagePercent, trashSub;
    private RingView storageRing;
    private SegBar storageBar, partsBar;
    private LinearLayout partsRow;
    private final TextView[] tileSizes = new TextView[6];

    private static final int[] TILE_ICON = {LineIcon.IMAGE, LineIcon.VIDEO, LineIcon.DOC, LineIcon.AUDIO, LineIcon.APPS, LineIcon.DOWNLOAD};
    private static final int[] TILE_CAT = {StorageUtils.CAT_IMAGES, StorageUtils.CAT_VIDEO, StorageUtils.CAT_DOCS, StorageUtils.CAT_AUDIO, StorageUtils.CAT_APPS, StorageUtils.CAT_DOWNLOADS};

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(App.arabic(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = Theme.current(this);
        themeKey = lookKey();
        Ui.edgeToEdge(this, th);
        build();
        permState = permissionFingerprint();
        askPermissionsFirstRun();
    }

    private String permState = "";

    /** First launch: ask for the permissions the numbers depend on, in one clear place. */
    private void askPermissionsOnce() {
        if (Prefs.permsAsked(this)) return;
        Prefs.setPermsAsked(this, true);
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle(S.t("perms_first_title"))
                    .setMessage(S.t("perms_first_body"))
                    .setPositiveButton(S.t("perms_grant"), (d, w) -> {
                        try { requestPermissions(new String[]{"android.permission.READ_MEDIA_IMAGES",
                                "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO",
                                "android.permission.POST_NOTIFICATIONS"}, 91); } catch (Throwable ignored) { }
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                                    .setData(android.net.Uri.parse("package:" + getPackageName())));
                        } catch (Throwable ignored) { }
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));
                        } catch (Throwable ignored) { }
                    })
                    .setNegativeButton(S.t("perm_later"), null)
                    .show();
        } catch (Throwable ignored) { }
    }

    /** everything that changes how the home screen looks, so a change made in Settings shows here */
    private String lookKey() {
        return Prefs.themeId(this) + "|" + Theme.current(this).id + "|" + Prefs.fontFamily(this) + "|" + Prefs.fontScale(this)
                + "|" + Prefs.reduceMotion(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!themeKey.equals(lookKey())) {
            // the palette, the mode or the font changed elsewhere: rebuild here instead of restarting
            th = Theme.current(this);
            themeKey = lookKey();
            Ui.edgeToEdge(this, th);
            build();
            refresh();
            return;
        }
        if (bg != null) bg.setMotionEnabled(!Prefs.reduceMotion(this));
        if (pendingAfterPermission != null
                && (pendingNeedsUsage ? StorageUtils.usageAccessGranted(this) : allFilesGranted())) {
            Runnable r = pendingAfterPermission;
            pendingAfterPermission = null;
            pendingNeedsUsage = false;
            r.run();
        }
        String now = permissionFingerprint();
        if (!now.equals(permState)) {
            permState = now;
            Scan.invalidate();
            hasFull = false;
        }
        updatePermissionBar();
        refresh();
    }

    private String permissionFingerprint() {
        StringBuilder sb = new StringBuilder();
        boolean all;
        try { all = Build.VERSION.SDK_INT >= 30 ? Environment.isExternalStorageManager() : true; }
        catch (Throwable t) { all = true; }
        sb.append(all ? '1' : '0');
        for (String p : new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO"}) {
            sb.append(Build.VERSION.SDK_INT >= 33
                    ? (checkSelfPermission(p) == android.content.pm.PackageManager.PERMISSION_GRANTED ? '1' : '0')
                    : '1');
        }
        return sb.toString();
    }

    /** First launch: explain and ask for the three access permissions. */
    private void askPermissionsFirstRun() {
        if (Prefs.permsAsked(this)) return;
        Prefs.setPermsAsked(this, true);
        new android.app.AlertDialog.Builder(this)
                .setTitle(S.t("perm_title"))
                .setMessage(S.t("perm_body"))
                .setPositiveButton(S.t("perm_continue"), (d, w) -> requestAccess())
                .setNegativeButton(S.t("perm_later"), null)
                .show();
    }

    private void requestAccess() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{
                    "android.permission.READ_MEDIA_IMAGES",
                    "android.permission.READ_MEDIA_VIDEO",
                    "android.permission.READ_MEDIA_AUDIO",
                    "android.permission.POST_NOTIFICATIONS"}, 91);
        } else {
            requestPermissions(new String[]{"android.permission.READ_EXTERNAL_STORAGE", "android.permission.POST_NOTIFICATIONS"}, 91);
        }
        openAllFilesIfNeeded();
    }

    private void openAllFilesIfNeeded() {
        boolean need;
        try { need = Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager(); }
        catch (Throwable t) { need = false; }
        if (!need) return;
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle(S.t("perm_all_files_title"))
                    .setMessage(S.t("perm_all_files_body"))
                    .setPositiveButton(S.t("common_allow"), (d, w) -> {
                        try {
                            Intent i = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                            i.setData(android.net.Uri.parse("package:" + getPackageName()));
                            startActivity(i);
                        } catch (Exception e) {
                            try { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
                            catch (Exception e2) { Ui.toast(this, S.t("perm_all_files_title")); }
                        }
                    })
                    .setNegativeButton(S.t("perm_later"), null)
                    .show();
        } catch (Exception ignored) { }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (bg == null) return;
        if (hasFocus) bg.resume(); else bg.pause();
    }

    @Override
    protected void onPause() {
        if (bg != null) bg.pause();
        super.onPause();
    }

    private void build() {
        FrameLayout root = new FrameLayout(this);
        bg = new BackgroundView(this);
        bg.setColors(th.bg1, th.bg2, th.blob1, th.blob2);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        LinearLayout page = Ui.column(this);
        int pad = Ui.dp(this, 16);
        page.setPadding(pad, Ui.statusBarHeight(this) + Ui.dp(this, 10), pad, Ui.navBarHeight(this) + Ui.dp(this, 96));
        sv.addView(page, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));

        page.addView(header());
        page.addView(gap(14));
        if (CrashLog.last(this) != null) {
            page.addView(crashCard());
            page.addView(gap(10));
        }
        page.addView(storageCard());
        page.addView(gap(12));
        page.addView(tileGrid());
        page.addView(gap(12));
        page.addView(trashCard());
        page.addView(gap(10));
        page.addView(partsCard());
        page.addView(gap(22));

        // The search pill belongs to the screen, not to the scrolling content: it stays pinned to
        // the bottom edge, above the navigation bar inset, and is tappable wherever the page is.
        View search = searchCapsule();
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        slp.setMargins(pad, 0, pad, Ui.navBarHeight(this) + Ui.dp(this, 12));
        root.addView(search, slp);

        homeRoot = root;
        setContentView(root);
        root.setLayoutDirection(Ui.dir());
        attachErrorStrip();
        askPermissionsOnce();
    }

    private View gap(int dp) { return Ui.space(this, 1, Ui.dp(this, dp)); }

    /**
     * Shows the last exception on the home screen itself, with nothing to press first, because the
     * screen where it happened may be the one that does not respond.
     */
    private void attachErrorStrip() {
        try {
            if (homeRoot == null) return;
            if (errorStrip != null && errorStrip.getParent() == homeRoot) homeRoot.removeView(errorStrip);
            String header = CrashLog.lastHeader(this);
            if (header == null || header.trim().isEmpty()) {
                errorStrip = null;
                // no exception, but the settings screen has been opened several times and not one
                // tap has ever reached a row: that is a touch problem, not a row problem
                if (Prefs.settingsOpens(this) >= 3 && Prefs.settingsTaps(this) == 0) {
                    LinearLayout warn = new LinearLayout(this);
                    warn.setOrientation(LinearLayout.VERTICAL);
                    warn.setBackground(Ui.round(this, 0xFF8A5A00, 14));
                    warn.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
                    Ui.addRipple(this, warn, th, 14);
                    TextView wl = Ui.text(this, S.t("warn_no_taps", Prefs.settingsOpens(this)), 12f, 0xFFFFFFFF, true);
                    wl.setMaxLines(3);
                    warn.addView(wl);
                    FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
                    wp.setMargins(Ui.dp(this, 12), Ui.statusBarHeight(this) + Ui.dp(this, 6), Ui.dp(this, 12), 0);
                    homeRoot.addView(warn, wp);
                    errorStrip = warn;
                }
                return;
            }

            LinearLayout strip = new LinearLayout(this);
            strip.setOrientation(LinearLayout.VERTICAL);
            strip.setBackground(Ui.round(this, 0xFFB3261E, 14));
            strip.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            strip.setElevation(Ui.dp(this, 8));
            Ui.addRipple(this, strip, th, 14);
            TextView line = Ui.text(this, S.t("err_strip", header), 12f, 0xFFFFFFFF, true);
            line.setMaxLines(2);
            strip.addView(line);
            strip.addView(Ui.text(this, S.t("err_strip_more"), 10f, 0xFFFFD9D6, false));
            strip.setOnClickListener(v -> showErrorOverlay());

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
            lp.setMargins(Ui.dp(this, 12), Ui.statusBarHeight(this) + Ui.dp(this, 6), Ui.dp(this, 12), 0);
            homeRoot.addView(strip, lp);
            errorStrip = strip;
        } catch (Throwable t) {
            try { CrashLog.record(this, "error-strip", "attach", t); } catch (Throwable ignored) { }
        }
    }

    /** The full stack, the recent tap trail and a way to clear it. */
    private void showErrorOverlay() {
        final FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xEE000000);
        overlay.setClickable(true);

        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.round(this, th.card, 20));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));

        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.text(this, S.t("err_title"), 15f, th.text, true), new LinearLayout.LayoutParams(0, -2, 1f));
        bar.addView(Ui.iconButton(this, th, LineIcon.BACK, () -> homeRoot.removeView(overlay)));
        card.addView(bar);

        String header = CrashLog.lastHeader(this);
        String stack = CrashLog.lastStack(this);
        String trail = CrashLog.trail(this, 12);
        TextView body = Ui.text(this, (header == null ? "" : header) + "\n\n" + (stack == null ? "" : stack)
                + "\n" + S.t("err_trail") + "\n" + (trail == null || trail.isEmpty() ? "-" : trail),
                10f, th.sub, false);
        body.setTypeface(android.graphics.Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        ScrollView sc = new ScrollView(this);
        sc.setVerticalScrollBarEnabled(true);
        sc.addView(body);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1f);
        sp.topMargin = Ui.dp(this, 10);
        card.addView(sc, sp);

        LinearLayout actions = Ui.row(this);
        TextView clear = Ui.chip(this, th, S.t("err_clear"), false);
        clear.setOnClickListener(v -> {
            CrashLog.clear(this);
            CrashLog.clearTrail(this);
            homeRoot.removeView(overlay);
            attachErrorStrip();
        });
        TextView close = Ui.chip(this, th, S.t("err_close"), true);
        close.setOnClickListener(v -> homeRoot.removeView(overlay));
        actions.addView(clear, new LinearLayout.LayoutParams(0, -2, 1f));
        actions.addView(Ui.space(this, Ui.dp(this, 8), 1));
        actions.addView(close, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = Ui.dp(this, 10);
        card.addView(actions, ap);

        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, -1);
        cp.setMargins(Ui.dp(this, 12), Ui.statusBarHeight(this) + Ui.dp(this, 12), Ui.dp(this, 12), Ui.navBarHeight(this) + Ui.dp(this, 12));
        overlay.addView(card, cp);
        homeRoot.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
    }

    private LinearLayout permStrip;
    /** The red strip that shows the last saved exception without the owner doing anything. */
    private LinearLayout errorStrip;
    private FrameLayout homeRoot;

    private View permissionStrip() {
        permStrip = new LinearLayout(this);
        permStrip.setOrientation(LinearLayout.HORIZONTAL);
        permStrip.setGravity(Gravity.CENTER_VERTICAL);
        permStrip.setLayoutDirection(Ui.dir());
        permStrip.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        permStrip.setBackground(Ui.roundStroke(this, Theme.alpha(th.accent, 0.12f), Theme.alpha(th.accent, 0.35f), 14, 1));
        permStrip.setVisibility(View.GONE);
        return permStrip;
    }

    private View header() {
        LinearLayout r = Ui.row(this);
        r.addView(Ui.iconButton(this, th, LineIcon.MENU, this::showMenu));
        r.addView(Ui.space(this, Ui.dp(this, 12), 1));
        LinearLayout col = Ui.column(this);
        col.setGravity(Ui.grav());
        col.addView(Ui.text(this, S.t("app_name"), 24f, th.text, true));
        col.addView(Ui.text(this, S.t("app_subtitle"), 11f, th.sub, false));
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        return r;
    }

    private View storageCard() {
        boolean circle = "circle".equals(Prefs.storageStyle(this));
        LinearLayout card = Ui.card(this, th, 20, false);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));

        if (circle) {
            LinearLayout row = Ui.row(this);
            storageRing = new RingView(this);
            storageRing.setColors(Ui.alpha(th.text, 0.14f), th.accent, th.text, th.sub);
            row.addView(storageRing, new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76)));
            row.addView(Ui.space(this, Ui.dp(this, 14), 1));
            LinearLayout col = Ui.column(this);
            col.setGravity(Ui.grav());
            col.addView(Ui.text(this, S.t("storage_title"), 15f, th.text, true));
            storageLine = Ui.text(this, "", 13f, th.text, true);
            col.addView(storageLine);
            storageLine2 = Ui.text(this, "", 12f, th.sub, false);
            col.addView(storageLine2);
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            card.addView(row);
            storagePercent = null;
            storageBar = null;
            return card;
        }

        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, S.t("storage_title"), 15f, th.text, true));
        head.addView(Ui.weightSpace(this));
        storagePercent = Ui.text(this, "", 11f, th.sub, false);
        head.addView(storagePercent);
        card.addView(head);

        storageLine = Ui.text(this, "", 15f, th.text, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, 10);
        card.addView(storageLine, lp);

        storageBar = new SegBar(this);
        storageBar.followLanguage();
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 8));
        bp.topMargin = Ui.dp(this, 10);
        card.addView(storageBar, bp);
        storageRing = null;
        return card;
    }

    private View tileGrid() {
        LinearLayout grid = Ui.column(this);
        for (int row = 0; row < 2; row++) {
            LinearLayout r = Ui.row(this);
            for (int i = 0; i < 3; i++) {
                final int idx = row * 3 + i;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.leftMargin = i == 0 ? 0 : Ui.dp(this, 8);
                lp.rightMargin = i == 2 ? 0 : Ui.dp(this, 8);
                r.addView(tile(idx), lp);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = row == 0 ? 0 : Ui.dp(this, 14);
            grid.addView(r, rp);
        }
        return grid;
    }

    private View tile(final int idx) {
        SquareTile t = new SquareTile(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        t.setBackground(new TileDrawable(Ui.dp(this, 20), th.tileBase, Ui.dp(this, 1.5f)));
        Ui.addRipple(this, t, th, 20);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(new BadgeDrawable(Ui.dp(this, 11), th.plateTop, th.plateBottom, Ui.dp(this, 6)));
        t.plateInset = Ui.dp(this, 6);
        LineIcon icon = new LineIcon(this).kind(TILE_ICON[idx]).color(0xEBFFFFFF);
        badge.addView(icon, new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER));
        t.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        t.badge = badge;
        t.icon = icon;

        t.setOnClickListener(v -> openTile(idx));
        return t;
    }

    private String label(int idx) {
        switch (idx) {
            case 0: return S.t("tile_images");
            case 1: return S.t("tile_video");
            case 2: return S.t("tile_docs");
            case 3: return S.t("tile_audio");
            case 4: return S.t("tile_apps");
            default: return S.t("tile_downloads");
        }
    }

    private View trashCard() {
        LinearLayout card = Ui.card(this, th, 18, true);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        card.addView(Ui.iconBadge(this, LineIcon.TRASH, 42, th.plateTop, 0xEBFFFFFF, 12),
                new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));
        card.addView(Ui.space(this, Ui.dp(this, 12), 1));
        LinearLayout col = Ui.column(this);
        col.setGravity(Ui.grav());
        col.addView(Ui.text(this, S.t("trash_title"), 15f, th.text, true));
        trashSub = Ui.text(this, "", 11f, th.sub, false);
        col.addView(trashSub);
        card.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        card.setOnClickListener(v -> startActivity(new Intent(this, TrashActivity.class)));
        return card;
    }

    private View partsCard() {
        LinearLayout card = Ui.card(this, th, 18, true);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));

        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, S.t("parts_title"), 15f, th.text, true));
        head.addView(Ui.weightSpace(this));
        head.addView(Ui.text(this, S.t("parts_hint"), 10f, th.sub, false));
        card.addView(head);

        partsBar = new SegBar(this);
        partsBar.followLanguage();
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 8));
        bp.topMargin = Ui.dp(this, 10);
        card.addView(partsBar, bp);

        partsRow = Ui.column(this);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = Ui.dp(this, 10);
        card.addView(partsRow, rp);

        card.setOnClickListener(v -> openBrowser(BrowserActivity.MODE_DIR,
                Environment.getExternalStorageDirectory().getAbsolutePath(), S.t("title_phone_files")));
        return card;
    }

    private View searchCapsule() {
        LinearLayout pill = Ui.row(this);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(Ui.roundStroke(this, Ui.alpha(th.card, th.dark ? 0.92f : 0.96f), th.cardStroke, 22, 1));
        Ui.addRipple(this, pill, th, 22);
        pill.setElevation(Ui.dp(this, 6));
        pill.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        pill.addView(new LineIcon(this).kind(LineIcon.SEARCH).color(th.accent),
                new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        TextView t = Ui.text(this, S.t("search"), 13f, th.text, true);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = Ui.dp(this, 8);
        pill.addView(t, lp);
        pill.setOnClickListener(v -> startActivity(new Intent(this, SearchActivity.class)));
        return pill;
    }

    private void showMenu() {
        MenuSheet.show(this, th, this::rebuild);
    }

    /** Rebuilds the home screen in place after a look-and-feel change. */
    private void rebuild() {
        th = Theme.current(this);
        themeKey = lookKey();
        Ui.edgeToEdge(this, th);
        build();
        refresh();
    }

    private void openTile(int idx) {
        switch (idx) {
            case 0: openBrowser(BrowserActivity.MODE_IMAGES, null, S.t("tile_images")); break;
            case 1: openBrowser(BrowserActivity.MODE_VIDEO, null, S.t("tile_video")); break;
            case 2: openBrowser(BrowserActivity.MODE_DOCS, null, S.t("tile_docs")); break;
            case 3: openBrowser(BrowserActivity.MODE_AUDIO, null, S.t("tile_audio")); break;
            case 4: openBrowser(BrowserActivity.MODE_APPS, null, S.t("tile_apps")); break;
            default: openBrowser(BrowserActivity.MODE_DIR, MediaRepo.downloadsDir().getAbsolutePath(), S.t("tile_downloads")); break;
        }
    }

    private void openBrowser(int mode, String path, String title) {
        Intent i = new Intent(this, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, mode);
        if (path != null) i.putExtra(BrowserActivity.EXTRA_PATH, path);
        i.putExtra(BrowserActivity.EXTRA_TITLE, title);
        startActivity(i);
    }

    private void refresh() {
        // the volume numbers are a cheap StatFs read: fill the card before the slow scan reports
        try {
            Scan boot = Scan.quick(this);
            if (boot != null && !boot.volumes.isEmpty()) { scan = boot; hasFull = false; applyScan(); }
        } catch (Throwable ignored) { }

        new Thread(() -> {
            Scan quick = null;
            try { quick = Scan.quick(getApplicationContext()); } catch (Exception ignored) { }
            final Scan fq = quick;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (fq != null) { scan = fq; hasFull = false; applyScan(); }
                updatePermissionBar();
            });
            Scan full = null;
            try { full = Scan.runCached(getApplicationContext()); } catch (Exception ignored) { }
            final Scan ff = full;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (ff != null) { scan = ff; hasFull = true; applyScan(); }
            });
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        Scan.invalidate();
        permState = permissionFingerprint();
        updatePermissionBar();
        refresh();
        openAllFilesIfNeeded();
    }

    private void applyScan() {
        if (scan == null || scan.volumes.isEmpty()) return;
        StorageUtils.Volume v = scan.volumes.get(0);
        long total = v.total, free = v.free, used = v.used();

        if (storageLine2 != null) {
            storageLine.setText(S.t("storage_used_short", StorageUtils.formatSize(used)));
            storageLine2.setText(S.t("storage_of_total", StorageUtils.formatSize(total)));
        } else {
            storageLine.setText(S.t("storage_used", StorageUtils.formatSize(used), StorageUtils.formatSize(total)));
        }
        float frac = (float) ((double) used / Math.max(1, total));
        if (storagePercent != null) storagePercent.setText(total > 0 ? Math.round(used * 100.0 / total) + "%" : "");
        if (storageBar != null) storageBar.set(th.track, new float[]{frac, 1f}, new int[]{th.accent, Color.TRANSPARENT});
        if (storageRing != null) storageRing.setFraction(frac);

        for (int i = 0; i < 6; i++) {
            if (tileSizes[i] != null) tileSizes[i].setText(StorageUtils.formatSize(scan.size[TILE_CAT[i]]));
        }
        if (!hasFull) return;
        trashSub.setText(scan.trashCount == 0 ? S.t("trash_empty") : S.t("trash_items", scan.trashCount));

        long appsRaw = scan.size[StorageUtils.CAT_APPS];
        long imagesRaw = scan.size[StorageUtils.CAT_IMAGES];
        long videosRaw = scan.size[StorageUtils.CAT_VIDEO];
        long docsRaw = scan.size[StorageUtils.CAT_DOCS] + scan.size[StorageUtils.CAT_DOWNLOADS];
        // an app never occupies zero bytes: a zero reading means the number is not available
        boolean appsKnown = StorageUtils.usageAccessGranted(this) && appsRaw > 0;
        long[] vals = StorageUtils.parts(v.total, v.partition, v.free, appsRaw, imagesRaw, videosRaw, docsRaw, appsKnown);
        long denom = Math.max(1, v.used());
        partsBar.set(th.track, new float[]{vals[0] / (float) denom, vals[1] / (float) denom,
                vals[2] / (float) denom, vals[3] / (float) denom, vals[4] / (float) denom,
                vals[5] / (float) denom}, SectionColors.BAR);

        partsRow.removeAllViews();
        String[] names = {S.t("parts_system"), S.t("parts_apps"), S.t("parts_images"),
                S.t("parts_video"), S.t("parts_docs"), S.t("parts_other")};
        for (int row = 0; row < 2; row++) {
            LinearLayout line = Ui.row(this);
            line.setLayoutDirection(Ui.dir());
            for (int col = 0; col < 3; col++) {
                final int idx = row * 3 + col;
                LinearLayout item = Ui.row(this);
                item.setGravity(Gravity.CENTER_VERTICAL);
                View dot = new View(this);
                dot.setBackground(Ui.round(this, SectionColors.BAR[idx], 6));
                item.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8)));
                item.addView(Ui.space(this, Ui.dp(this, 6), 1));
                LinearLayout col2 = Ui.column(this);
                col2.setGravity(Ui.grav());
                boolean unknown = idx == 1 && !appsKnown;
                col2.addView(Ui.text(this, names[idx], 10f, th.sub, false));
                col2.addView(Ui.text(this, unknown ? S.t("storage_unknown") : StorageUtils.formatSize(vals[idx]),
                        11f, unknown ? th.sub : th.text, true));
                item.addView(col2, new LinearLayout.LayoutParams(0, -2, 1f));
                item.setOnClickListener(view -> openPart(idx));
                line.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            if (row > 0) lp.topMargin = Ui.dp(this, 6);
            partsRow.addView(line, lp);
        }
    }

    private Runnable pendingAfterPermission;
    private boolean pendingNeedsUsage = false;

    private boolean allFilesGranted() {
        return StorageUtils.allFilesGranted(this);
    }

    /** A section that cannot be read must offer the permission, never a dead end. */
    private void openPart(int idx) {
        if (idx == 1 && !StorageUtils.usageAccessGranted(this)) {
            askForUsageAccess();
            return;
        }
        if (!allFilesGranted()) {
            askForAllFiles(() -> openPartNow(idx));
            return;
        }
        openPartNow(idx);
    }

    private void askForAllFiles(final Runnable after) {
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle(S.t("perm_need_all_title"))
                    .setMessage(S.t("perm_need_all_body"))
                    .setPositiveButton(S.t("perms_grant"), (d, w) -> {
                        pendingAfterPermission = after;
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                                    .setData(android.net.Uri.parse("package:" + getPackageName())));
                        } catch (Throwable ignored) { }
                    })
                    .setNegativeButton(S.t("perm_later"), null)
                    .show();
        } catch (Throwable ignored) { }
    }

    private void askForUsageAccess() {
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle(S.t("perm_need_usage_title"))
                    .setMessage(S.t("perm_need_usage_body"))
                    .setPositiveButton(S.t("perms_grant"), (d, w) -> {
                        pendingAfterPermission = () -> openPartNow(1);
                        pendingNeedsUsage = true;
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));
                        } catch (Throwable ignored) { }
                    })
                    .setNegativeButton(S.t("perm_later"), null)
                    .show();
        } catch (Throwable ignored) { }
    }

    private void openPartNow(int idx) {
        switch (idx) {
            case 0: openBrowser(BrowserActivity.MODE_DIR, Environment.getExternalStorageDirectory().getAbsolutePath() + "/Android", S.t("title_system_files")); break;
            case 1: openBrowser(BrowserActivity.MODE_DIR, Environment.getExternalStorageDirectory().getAbsolutePath() + "/Android/data", S.t("title_app_files")); break;
            case 2: openBrowser(BrowserActivity.MODE_IMAGES, null, S.t("tile_images")); break;
            default: openBrowser(BrowserActivity.MODE_DIR, Environment.getExternalStorageDirectory().getAbsolutePath(), S.t("title_other_files")); break;
        }
    }

    private void updatePermissionBar() {
        if (permStrip == null) return;
        permStrip.removeAllViews();
        permStrip.setVisibility(View.GONE);
        boolean needAll = false;
        try {
            needAll = Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager();
        } catch (Throwable ignored) { }
        if (needAll) {
            permStrip.setVisibility(View.VISIBLE);
            permStrip.addView(Ui.text(this, S.t("perm_all_files"), 11f, th.text, false),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            TextView btn = allowButton();
            btn.setOnClickListener(v -> {
                try {
                    Intent i = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                    i.setData(android.net.Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Exception e) {
                    Ui.toast(this, S.t("perm_all_files"));
                }
            });
            permStrip.addView(btn);
            return;
        }
        String[] missing = missingMediaPerms();
        if (missing.length > 0) {
            permStrip.setVisibility(View.VISIBLE);
            permStrip.addView(Ui.text(this, S.t("perm_media"), 11f, th.text, false),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            TextView btn = allowButton();
            btn.setOnClickListener(v -> requestPermissions(missing, 91));
            permStrip.addView(btn);
        }
    }

    private TextView allowButton() {
        TextView btn = Ui.text(this, S.t("common_allow"), 12f, th.dark ? 0xFF08161F : 0xFFFFFFFF, true);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(Ui.round(this, th.accent, 12));
        Ui.addRipple(this, btn, th, 12);
        btn.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        return btn;
    }

    private String[] missingMediaPerms() {
        if (Build.VERSION.SDK_INT < 33) return new String[0];
        java.util.List<String> need = new java.util.ArrayList<>();
        String[] all = {"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO"};
        for (String p : all) {
            if (checkSelfPermission(p) != android.content.pm.PackageManager.PERMISSION_GRANTED) need.add(p);
        }
        return need.toArray(new String[0]);
    }

    /** Keeps the section tiles perfectly square. */
    static class SquareTile extends LinearLayout {
        View badge, icon;
        int plateInset = 0;

        SquareTile(Context c) { super(c); }

        @Override
        protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            // the icon square is a third of the tile, and the icon 45% of that square
            if (badge != null && width > 0) {
                int bs = Math.round(width * 0.33f) + plateInset * 2;
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) badge.getLayoutParams();
                if (lp == null) lp = new LinearLayout.LayoutParams(bs, bs);
                lp.width = bs;
                lp.height = bs;
                badge.setLayoutParams(lp);
                if (icon != null) {
                    FrameLayout.LayoutParams ip = (FrameLayout.LayoutParams) icon.getLayoutParams();
                    if (ip == null) ip = new FrameLayout.LayoutParams(bs, bs, Gravity.CENTER);
                    int is = Math.round(bs * 0.45f);
                    ip.width = is;
                    ip.height = is;
                    ip.gravity = Gravity.CENTER;
                    icon.setLayoutParams(ip);
                }
            }
            super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY));
        }
    }

    /** If the previous run died, the home screen says so and shows the exact text on a tap. */
    private View crashCard() {
        LinearLayout card = Ui.card(this, th, 18, false);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        card.addView(Ui.iconBadge(this, LineIcon.INFO, 34, th.plateTop, 0xEBFFFFFF, 11),
                new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34)));
        card.addView(Ui.space(this, Ui.dp(this, 10), 1));
        LinearLayout col = Ui.column(this);
        col.setGravity(Ui.grav());
        col.addView(Ui.text(this, S.t("crash_card_title"), 13f, th.text, true));
        col.addView(Ui.text(this, S.t("crash_card_sub"), 11f, th.sub, false));
        card.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        card.setOnClickListener(v -> showCrashText());
        return card;
    }

    private void showCrashText() {
        final String text = CrashLog.last(this);
        if (text == null) return;
        try {
            new android.app.AlertDialog.Builder(this)
                    .setTitle(S.t("crash_card_title"))
                    .setMessage(text.length() > 1500 ? text.substring(0, 1500) : text)
                    .setPositiveButton(S.t("common_copy"), (d, w) -> {
                        try {
                            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                    getSystemService(CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", text));
                            Ui.toast(this, S.t("common_copied"));
                        } catch (Throwable ignored) { }
                    })
                    .setNeutralButton(S.t("crash_clear"), (d, w) -> { CrashLog.clear(this); rebuild(); })
                    .setNegativeButton(S.t("perm_later"), null)
                    .show();
        } catch (Throwable ignored) { }
    }
}
