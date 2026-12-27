package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.security.MessageDigest;
import java.security.SecureRandom;

/** Everything that is not look and feel: save location, files, language, lock, alerts, about. */
public class SettingsActivity extends Activity {

    private Theme th;
    private LinearLayout page;
    private FrameLayout root;
    private BackgroundView bg;
    private boolean rebuiltOnce = false;
    /** Test hook: the title of a row whose handler should throw, to prove the diagnostic catches it. */
    static String debugThrowRow = null;
    private static final int REQ_SAVE_FOLDER = 611;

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
        page.setPadding(Ui.dp(this, 12), Ui.statusBarHeight(this) + Ui.dp(this, 8), Ui.dp(this, 12), Ui.navBarHeight(this) + Ui.dp(this, 24));
        sv.addView(page, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        root.setLayoutDirection(Ui.dir());
        try {
            buildPage();
        } catch (Throwable t) {
            // one silent retry, then leave quietly rather than closing the app
            CrashLog.append(this, "buildPage", t);
            if (!rebuiltOnce) {
                rebuiltOnce = true;
                try { recreate(); return; } catch (Throwable ignored) { }
            }
            finish();
        }
    }

    /**
     * Applies a setting without tearing the screen down: the palette, the strings and the
     * page are rebuilt in place, so Settings stays open and the change shows where it was made.
     */
    private void restartUi() {
        // update the screen in place: the activity is never torn down, so a tap can never drop the
        // owner back to the home screen. recreate() is only the fallback when the rebuild fails.
        try {
            th = Theme.current(this);
            Ui.edgeToEdge(this, th);
            if (bg != null) bg.setColors(th.bg1, th.bg2, th.blob1, th.blob2);
            if (root != null) root.setLayoutDirection(Ui.dir());
            buildPage();
            Ui.inPlaceUpdates++;
            return;
        } catch (Throwable t) {
            CrashLog.append(this, "restartUi-inplace", t);
        }
        Ui.recreateFallbacks++;
        try {
            recreate();
        } catch (Throwable t) {
            CrashLog.append(this, "restartUi-recreate", t);
            finish();
        }
    }

    private void buildPage() {
        page.removeAllViews();

        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.iconButton(this, th, LineIcon.BACK, this::finish));
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        bar.addView(Ui.text(this, S.t("settings_title"), 20f, th.text, true), new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(bar);
        page.addView(gap(14));

        addRow(() -> sectionTitle(S.t("settings_files")));
        addRow(() -> row(LineIcon.STORAGE, S.t("settings_save_folder"), saveFolderLabel(), this::pickSaveFolder));
        page.addView(gap(8));
        page.addView(switchRow(LineIcon.EYE, S.t("settings_show_hidden"), S.t("settings_show_hidden_sub"),
                Prefs.showHidden(this), on -> {
                    Prefs.setShowHidden(this, on);
                    return true;
                }));
        page.addView(gap(8));
        addRow(() -> row(LineIcon.SORT, S.t("settings_sort"), sortLabel(), this::sortDialog));
        page.addView(gap(8));
        page.addView(switchRow(LineIcon.SORT, S.t("settings_ascending"), S.t("settings_ascending_sub"),
                Prefs.sortAsc(this), on -> {
                    Prefs.setSortAsc(this, on);
                    return true;
                }));
        page.addView(gap(8));
        addRow(() -> row(LineIcon.GRID, S.t("settings_view_home"), Prefs.gridView(this) ? S.t("view_grid") : S.t("view_list"), this::viewDialog));
        page.addView(gap(8));
        addRow(() -> row(LineIcon.STORAGE, S.t("settings_storage_style"), "circle".equals(Prefs.storageStyle(this)) ? S.t("style_circle") : S.t("style_bar"), this::storageStyleDialog));
        page.addView(gap(8));
        addRow(() -> row(LineIcon.GLOBE, S.t("settings_language"), languageLabel(), this::languageDialog));
        page.addView(gap(8));
        addRow(() -> row(LineIcon.LOCK, S.t("settings_perms"), "", this::openPermissions));
        page.addView(gap(8));
        page.addView(gap(16));

        addRow(() -> sectionTitle(S.t("settings_protection")));
        page.addView(switchRow(LineIcon.LOCK, S.t("settings_lock"), S.t("settings_lock_sub"),
                Prefs.lockEnabled(this), this::onLockToggle));
        if (Prefs.lockEnabled(this)) {
            page.addView(gap(8));
            page.addView(row(LineIcon.LOCK, S.t("settings_lock_type"),
                    "biometric".equals(Prefs.lockMode(this)) ? S.t("lock_biometric") : S.t("lock_password"), this::lockModeDialog));
            page.addView(gap(8));
            addRow(() -> row(LineIcon.LOCK, S.t("settings_change_password"), "", this::changePassword));
        }
        page.addView(gap(16));

        addRow(() -> sectionTitle(S.t("settings_alerts")));
        page.addView(switchRow(LineIcon.BELL, S.t("settings_notify"), S.t("settings_notify_sub"),
                Prefs.storageNotify(this), this::onNotifyToggle));
        if (Prefs.storageNotify(this)) {
            page.addView(gap(8));
            addRow(() -> row(LineIcon.CLOCK, S.t("settings_threshold"), S.t("settings_threshold_value", Prefs.storageThreshold(this)), this::thresholdDialog));
        }
        page.addView(gap(16));

        addRow(() -> sectionTitle(S.t("settings_motion_section")));
        page.addView(switchRow(LineIcon.PAUSE, S.t("settings_reduce_motion"), S.t("settings_reduce_motion_sub"),
                Prefs.reduceMotion(this), on -> {
                    Prefs.setReduceMotion(this, on);
                    if (bg != null) bg.setMotionEnabled(!on);
                    return true;
                }));
        page.addView(gap(16));

        addRow(() -> sectionTitle(S.t("settings_info")));
        addRow(() -> row(LineIcon.INFO, S.t("settings_error_log"), "", this::showErrorLog));
        page.addView(gap(8));
        page.addView(row(LineIcon.INFO, S.t("settings_about"), S.t("settings_about_sub", Ui.versionName(this)),
                () -> startActivity(new Intent(this, AboutActivity.class))));
    }

    private View gap(int dp) { return Ui.space(this, 1, Ui.dp(this, dp)); }

    /** Builds one row; a row that throws costs itself and nothing else. */
    private void addRow(final java.util.function.Supplier<View> maker) {
        try {
            View v = maker.get();
            if (v != null) page.addView(v);
        } catch (Throwable t) {
            CrashLog.append(this, "buildRow", t);
        }
    }

    private View sectionTitle(String s) {
        TextView t = Ui.text(this, s, 12f, th.accent, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = Ui.dp(this, 6);
        lp.bottomMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout row(int iconKind, String title, String value, final Runnable onClick) {
        LinearLayout r = Ui.row(this);
        r.setBackground(Ui.round(this, th.card, 16));
        Ui.addRipple(this, r, th, 16);
        r.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        r.addView(Ui.iconBadge(this, iconKind, 36, th.tileTop, 0xFFFFFFFF, 10),
                new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        r.addView(Ui.space(this, Ui.dp(this, 12), 1));
        r.addView(Ui.text(this, title, 14f, th.text, false), new LinearLayout.LayoutParams(0, -2, 1f));
        if (value != null && !value.isEmpty()) {
            r.addView(Ui.space(this, Ui.dp(this, 8), 1));
            TextView v = Ui.text(this, value, 12f, th.sub, false);
            v.setMaxLines(1);
            r.addView(v);
        }
        r.addView(Ui.space(this, Ui.dp(this, 6), 1));
        r.addView(Ui.text(this, "\u2039", 18f, th.sub, false));
        r.setOnClickListener(v -> {
            Ui.tap(this, title);
            Ui.guard(this, title, () -> {
                if (debugThrowRow != null && debugThrowRow.equals(title))
                    throw new IllegalStateException("row broken on purpose: " + title);
                onClick.run();
                Ui.done(this, title);
            });
        });
        return r;
    }

    private interface SwitchCb { boolean onToggle(boolean on); }

    private LinearLayout switchRow(int iconKind, String title, String sub, boolean checked, final SwitchCb cb) {
        LinearLayout r = Ui.row(this);
        r.setBackground(Ui.round(this, th.card, 16));
        r.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        r.addView(Ui.iconBadge(this, iconKind, 36, th.tileTop, 0xFFFFFFFF, 10),
                new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        r.addView(Ui.space(this, Ui.dp(this, 12), 1));
        LinearLayout col = Ui.column(this);
        col.addView(Ui.text(this, title, 14f, th.text, false));
        if (sub != null) col.addView(Ui.text(this, sub, 11f, th.sub, false));
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        final Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setThumbTintList(android.content.res.ColorStateList.valueOf(checked ? th.accent : Ui.alpha(th.sub, 0.8f)));
        sw.setTrackTintList(android.content.res.ColorStateList.valueOf(checked ? Ui.alpha(th.accent, 0.55f) : Ui.alpha(th.sub, 0.28f)));
        r.addView(sw);
        sw.setOnClickListener(v -> {
            Ui.tap(this, title);
            Ui.guard(this, title, () -> {
            final boolean on = sw.isChecked();
            boolean keep = cb.onToggle(on);
            if (!keep) sw.setChecked(!on);
            Ui.done(this, title);
            });
        });
        r.setOnClickListener(v -> {
            Ui.tap(this, title);
            Ui.guard(this, title, () -> {
                sw.setChecked(!sw.isChecked());
                boolean keep = cb.onToggle(sw.isChecked());
                if (!keep) sw.setChecked(!sw.isChecked());
                Ui.done(this, title);
            });
        });
        return r;
    }

    private AlertDialog.Builder dlg() {
        // the Activity already carries the Arabic locale from attachBaseContext, and it is the only
        // context here that owns a window token: a dialog needs that token to be shown at all
        return new AlertDialog.Builder(Ui.dialogContext(this, th));
    }

    private String saveFolderLabel() {
        String p = Prefs.saveFolder(this);
        if (p == null || p.isEmpty()) return S.t("settings_save_folder_none");
        int i = p.lastIndexOf('/');
        return i >= 0 ? p.substring(i + 1) : p;
    }

    private String sortLabel() {
        String s = Prefs.sortBy(this);
        if ("date".equals(s)) return S.t("sort_date_new").split(" \\(")[0];
        if ("size".equals(s)) return S.t("sort_size_big").split(" \\(")[0];
        if ("type".equals(s)) return S.t("sort_type");
        return S.t("sort_name_asc").split(" \\(")[0];
    }

    private String languageLabel() {
        return "en".equals(Prefs.language(this)) ? S.t("language_en") : S.t("language_ar");
    }

    private void pickSaveFolder() {
        Intent i = new Intent(this, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_PICK);
        i.putExtra(BrowserActivity.EXTRA_PATH, android.os.Environment.getExternalStorageDirectory().getAbsolutePath());
        i.putExtra(BrowserActivity.EXTRA_TITLE, S.t("save_folder_pick"));
        startActivityForResult(i, REQ_SAVE_FOLDER);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_SAVE_FOLDER && res == RESULT_OK && data != null) {
            String p = data.getStringExtra("path");
            if (p != null) {
                Prefs.setSaveFolder(this, p);
                restartUi();
            }
        }
    }

    private void sortDialog() {
        final String[] names = {S.t("sort_name_asc"), S.t("sort_name_desc"), S.t("sort_date_new"), S.t("sort_date_old"),
                S.t("sort_size_big"), S.t("sort_size_small"), S.t("sort_type")};
        dlg().setTitle(S.t("settings_sort")).setItems(names, (d, w) -> {
            switch (w) {
                case 0: Prefs.setSortBy(this, "name"); Prefs.setSortAsc(this, true); break;
                case 1: Prefs.setSortBy(this, "name"); Prefs.setSortAsc(this, false); break;
                case 2: Prefs.setSortBy(this, "date"); Prefs.setSortAsc(this, false); break;
                case 3: Prefs.setSortBy(this, "date"); Prefs.setSortAsc(this, true); break;
                case 4: Prefs.setSortBy(this, "size"); Prefs.setSortAsc(this, false); break;
                case 5: Prefs.setSortBy(this, "size"); Prefs.setSortAsc(this, true); break;
                default: Prefs.setSortBy(this, "type"); Prefs.setSortAsc(this, true); break;
            }
            restartUi();
        }).show();
    }

    private void viewDialog() {
        final String[] names = {S.t("view_grid"), S.t("view_list")};
        dlg().setTitle(S.t("settings_view")).setItems(names, (d, w) -> {
            Prefs.setGridView(this, w == 0);
            restartUi();
        }).show();
    }

    /** Grants live here once the first-run dialog has been answered. */
    private void openPermissions() {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{"android.permission.READ_MEDIA_IMAGES",
                        "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO",
                        "android.permission.POST_NOTIFICATIONS"}, 91);
            } else {
                requestPermissions(new String[]{"android.permission.READ_EXTERNAL_STORAGE",
                        "android.permission.POST_NOTIFICATIONS"}, 91);
            }
        } catch (Exception ignored) { }
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
            i.setData(android.net.Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception ignored) { }
    }

    private String viewerLabel(String kind) {
        String v = Prefs.viewerFor(this, kind);
        if (v.isEmpty()) return S.t("viewer_ask_short");
        return "app".equals(v) ? S.t("viewer_app") : S.t("viewer_device");
    }

    private void viewerDialog(String kind) {
        final String[] names = {S.t("viewer_app"), S.t("viewer_device")};
        final String[] values = {"app", "device"};
        String cur = Prefs.viewerFor(this, kind);
        int checked = "device".equals(cur) ? 1 : 0;
        dlg().setTitle(S.t("viewer_choose")).setSingleChoiceItems(names, checked, (d, w) -> {
            Prefs.setViewerFor(this, kind, values[w]);
            d.dismiss();
            restartUi();
        }).show();
    }

    private void storageStyleDialog() {
        final String[] names = {S.t("style_bar"), S.t("style_circle")};
        final String[] values = {"bar", "circle"};
        dlg().setTitle(S.t("settings_storage_style")).setItems(names, (d, w) -> {
            Prefs.setStorageStyle(this, values[w]);
            restartUi();
        }).show();
    }

    private void languageDialog() {
        final String[] names = {S.t("language_ar"), S.t("language_en")};
        final String[] values = {"ar", "en"};
        dlg().setTitle(S.t("settings_language")).setItems(names, (d, w) -> {
            Prefs.setLanguage(this, values[w]);
            S.setLang(values[w]);
            restartUi();
        }).show();
    }

    private void thresholdDialog() {
        final int[] values = {5, 10, 15, 20};
        final String[] names = {"5%", "10%", "15%", "20%"};
        dlg().setTitle(S.t("settings_threshold")).setItems(names, (d, w) -> {
            Prefs.setStorageThreshold(this, values[w]);
            restartUi();
        }).show();
    }

    // ---------------- lock ----------------

    private boolean hasBiometric() {
        PackageManager pm = getPackageManager();
        if (pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)) return true;
        if (Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_FACE)) return true;
        if (Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_IRIS)) return true;
        return false;
    }

    private boolean onLockToggle(boolean on) {
        if (on) {
            if (Prefs.lockHash(this).isEmpty()) setupPassword();
            else {
                Prefs.setLockEnabled(this, true);
                restartUi();
            }
            return false;
        }
        askPassword(S.t("lock_unlock_title"), () -> {
            Prefs.setLockEnabled(this, false);
            restartUi();
        });
        return false;
    }

    private void setupPassword() {
        final EditText p1 = new EditText(this);
        p1.setHint(S.t("password_enter"));
        p1.setSingleLine(true);
        p1.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        final EditText p2 = new EditText(this);
        p2.setHint(S.t("password_confirm"));
        p2.setSingleLine(true);
        p2.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        LinearLayout box = Ui.column(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        box.addView(Ui.text(this, S.t("password_hint"), 12f, th.sub, false));
        box.addView(p1);
        box.addView(p2);
        dlg().setTitle(S.t("password_set_title")).setView(box)
                .setPositiveButton(S.t("common_save"), (d, w) -> {
                    String a = p1.getText().toString().trim();
                    String b = p2.getText().toString().trim();
                    if (a.length() < 4) { Ui.toast(this, S.t("password_short")); return; }
                    if (!a.equals(b)) { Ui.toast(this, S.t("password_mismatch")); return; }
                    savePassword(this, a);
                    Prefs.setLockEnabled(this, true);
                    if (hasBiometric()) lockModeDialog(); else restartUi();
                })
                .setNegativeButton(S.t("common_cancel"), null)
                .show();
    }

    private void lockModeDialog() {
        final String[] names = {S.t("lock_password"), S.t("lock_biometric_sub")};
        dlg().setTitle(S.t("lock_type_title")).setItems(names, (d, w) -> {
            Prefs.setLockMode(this, w == 1 ? "biometric" : "password");
            restartUi();
        }).show();
    }

    private void changePassword() {
        askPassword(S.t("password_current"), this::setupPassword);
    }

    private void askPassword(String title, final Runnable onOk) {
        final EditText input = new EditText(this);
        input.setHint(S.t("password_enter"));
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        LinearLayout box = Ui.column(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        box.addView(input);
        dlg().setTitle(title).setView(box)
                .setPositiveButton(S.t("common_confirm"), (d, w) -> {
                    if (verifyPassword(this, input.getText().toString().trim())) onOk.run();
                    else Ui.toast(this, S.t("password_wrong"));
                })
                .setNegativeButton(S.t("common_cancel"), null)
                .show();
    }

    static void savePassword(Context c, String pwd) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String saltB64 = android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP);
        Prefs.setLockPassword(c, saltB64, hash(saltB64, pwd));
    }

    static String hash(String salt, String pwd) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((salt + ":" + pwd).getBytes("UTF-8"));
            return android.util.Base64.encodeToString(md.digest(), android.util.Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    static boolean verifyPassword(Context c, String pwd) {
        String salt = Prefs.lockSalt(c);
        String h = Prefs.lockHash(c);
        if (h.isEmpty()) return false;
        return h.equals(hash(salt, pwd));
    }

    private boolean onNotifyToggle(boolean on) {
        if (on) {
            Prefs.setStorageNotify(this, true);
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 77);
            }
            StorageJobService.schedule(this);
            StorageJobService.checkNow(this);
            Ui.toast(this, S.t("notify_on"));
        } else {
            Prefs.setStorageNotify(this, false);
            StorageJobService.cancel(this);
        }
        restartUi();
        return true;
    }

    /** Shows everything the guard caught, with a copy button, so a screenshot is enough. */
    private void showErrorLog() {
        // opt-in only: nothing on the home screen, the owner opens this when he wants it
        String header = CrashLog.lastHeader(this);
        String stack = CrashLog.lastStack(this);
        String log = CrashLog.log(this);
        String trail = CrashLog.trail(this, 15);
        StringBuilder sb = new StringBuilder();
        if (header != null && !header.isEmpty()) {
            sb.append(S.t("error_log_last")).append('\n').append(header).append('\n')
              .append(stack == null ? "" : stack).append('\n');
        }
        if (log != null && !log.isEmpty()) sb.append('\n').append(S.t("error_log_all")).append('\n').append(log).append('\n');
        if (trail != null && !trail.isEmpty()) sb.append('\n').append(S.t("error_log_trail")).append('\n').append(trail);
        String all = sb.length() == 0 ? S.t("error_log_empty") : sb.toString();
        if (log == null || log.isEmpty()) log = all;
        final String text = all;
        dlg().setTitle(S.t("settings_error_log"))
                .setMessage(text.length() > 8000 ? text.substring(0, 8000) : text)
                .setPositiveButton(S.t("common_copy"), (d, w) -> {
                    try {
                        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                getSystemService(CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("log", text));
                        Ui.toast(this, S.t("common_copied"));
                    } catch (Throwable ignored) { }
                })
                .setNegativeButton(S.t("perm_later"), null)
                .show();
    }
}
