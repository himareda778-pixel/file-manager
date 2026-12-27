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
        Ui.applyInsets(this, page, 12, 8, 12, 24);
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

    /**
     * Builds the screen from the declared rows, and from nothing else. There is no second place
     * where a row is written by hand, so a row that reaches the screen always has a label, a value
     * reader and an action behind it.
     */
    private void buildPage() {
        page.removeAllViews();

        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.iconButton(this, th, LineIcon.BACK, this::finish));
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        bar.addView(Ui.text(this, S.t("settings_title"), 20f, th.text, true), new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(bar);
        page.addView(gap(14));

        java.util.List<SettingRow> rows = visibleRows();
        for (int i = 0; i < rows.size(); i++) {
            SettingRow r = rows.get(i);
            if (r.isSection()) {
                if (i > 0) page.addView(gap(16));
                page.addView(sectionTitle(r.label()));
                continue;
            }
            try {
                page.addView(r.isSwitch() ? switchRow(r) : actionRow(r));
            } catch (Throwable t) {
                // one row that cannot be drawn costs itself and nothing else
                CrashLog.append(this, "buildRow", t);
            }
            if (i < rows.size() - 1) page.addView(gap(8));
        }
    }

    /** The declared table with the rows that do not belong on this screen right now left out. */
    java.util.List<SettingRow> visibleRows() {
        java.util.List<SettingRow> out = new java.util.ArrayList<>();
        for (SettingRow r : rows()) if (r.isVisible()) out.add(r);
        return out;
    }

    /**
     * The Settings screen as data, in the order it appears. Every entry carries a label key, a
     * type, a value reader, the value it shows before the owner changes anything, and an action;
     * SettingRow refuses to build one without them.
     */
    java.util.List<SettingRow> rows() {
        final java.util.List<SettingRow> t = new java.util.ArrayList<>();

        t.add(SettingRow.section("settings_files"));
        t.add(SettingRow.action("settings_save_folder", LineIcon.STORAGE,
                this::saveFolderLabel, S.t("settings_save_folder_none"), this::pickSaveFolder));
        t.add(SettingRow.toggle("settings_show_hidden", "settings_show_hidden_sub", LineIcon.EYE,
                SettingRow.onOff(() -> Prefs.showHidden(this)), false, on -> {
                    Prefs.setShowHidden(this, on);
                    return true;
                }));
        t.add(SettingRow.action("settings_sort", LineIcon.SORT,
                this::sortLabel, S.t("sort_name_asc").split(" \\(")[0], this::sortDialog));
        t.add(SettingRow.toggle("settings_ascending", "settings_ascending_sub", LineIcon.SORT,
                SettingRow.onOff(() -> Prefs.sortAsc(this)), true, on -> {
                    Prefs.setSortAsc(this, on);
                    return true;
                }));
        t.add(SettingRow.action("settings_view_home", LineIcon.GRID,
                () -> Prefs.gridView(this) ? S.t("view_grid") : S.t("view_list"),
                S.t("view_grid"), this::viewDialog));
        t.add(SettingRow.action("settings_storage_style", LineIcon.STORAGE,
                () -> "circle".equals(Prefs.storageStyle(this)) ? S.t("style_circle") : S.t("style_bar"),
                S.t("style_bar"), this::storageStyleDialog));
        t.add(SettingRow.action("settings_language", LineIcon.GLOBE,
                this::languageLabel, S.t("language_ar"), this::languageDialog));
        t.add(SettingRow.action("settings_perms", LineIcon.LOCK,
                () -> "", null, this::openPermissions));

        t.add(SettingRow.section("settings_protection"));
        t.add(SettingRow.toggle("settings_lock", "settings_lock_sub", LineIcon.LOCK,
                SettingRow.onOff(() -> Prefs.lockEnabled(this)), false, this::onLockToggle));
        t.add(SettingRow.action("settings_lock_type", LineIcon.LOCK,
                () -> "biometric".equals(Prefs.lockMode(this)) ? S.t("lock_biometric") : S.t("lock_password"),
                S.t("lock_password"), this::lockModeDialog).when(() -> Prefs.lockEnabled(this)));
        t.add(SettingRow.action("settings_change_password", LineIcon.LOCK,
                () -> "", null, this::changePassword).when(() -> Prefs.lockEnabled(this)));

        t.add(SettingRow.section("settings_alerts"));
        t.add(SettingRow.toggle("settings_notify", "settings_notify_sub", LineIcon.BELL,
                SettingRow.onOff(() -> Prefs.storageNotify(this)), false, this::onNotifyToggle));
        t.add(SettingRow.action("settings_threshold", LineIcon.CLOCK,
                () -> S.t("settings_threshold_value", Prefs.storageThreshold(this)),
                S.t("settings_threshold_value", 10), this::thresholdDialog)
                .when(() -> Prefs.storageNotify(this)));

        t.add(SettingRow.section("settings_motion_section"));
        t.add(SettingRow.toggle("settings_reduce_motion", "settings_reduce_motion_sub", LineIcon.PAUSE,
                SettingRow.onOff(() -> Prefs.reduceMotion(this)), false, on -> {
                    Prefs.setReduceMotion(this, on);
                    if (bg != null) bg.setMotionEnabled(!on);
                    return true;
                }));

        t.add(SettingRow.section("settings_info"));
        t.add(SettingRow.action("settings_error_log", LineIcon.INFO,
                () -> "", null, this::showErrorLog));
        t.add(SettingRow.action("settings_about", LineIcon.INFO,
                () -> S.t("settings_about_sub", Ui.versionName(this)), null,
                () -> startActivity(new Intent(this, AboutActivity.class))));
        return t;
    }

    private View gap(int dp) { return Ui.space(this, 1, Ui.dp(this, dp)); }

    private View sectionTitle(String s) {
        TextView t = Ui.text(this, s, 12f, th.accent, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = Ui.dp(this, 6);
        lp.bottomMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        return t;
    }

    /** A row that opens a dialog or a screen: badge, label, the value it reads, and a chevron. */
    private LinearLayout actionRow(final SettingRow r) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.round(this, th.card, 16));
        Ui.addRipple(this, row, th, 16);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        row.addView(Ui.iconBadge(this, r.icon, 36, th.tileTop, 0xFFFFFFFF, 10),
                new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        row.addView(Ui.space(this, Ui.dp(this, 12), 1));
        row.addView(Ui.text(this, r.label(), 14f, th.text, false), new LinearLayout.LayoutParams(0, -2, 1f));
        String value = r.value();
        if (!value.isEmpty()) {
            row.addView(Ui.space(this, Ui.dp(this, 8), 1));
            TextView v = Ui.text(this, value, 12f, th.sub, false);
            v.setMaxLines(1);
            row.addView(v);
        }
        row.addView(Ui.space(this, Ui.dp(this, 6), 1));
        row.addView(Ui.text(this, "\u2039", 18f, th.sub, false));
        row.setOnClickListener(v -> {
            Ui.tap(this, r.label());
            Ui.guard(this, r.label(), () -> {
                if (debugThrowRow != null && debugThrowRow.equals(r.label()))
                    throw new IllegalStateException("row broken on purpose: " + r.label());
                r.action.run();
                Ui.done(this, r.label());
            });
        });
        return row;
    }

    /** A row that is on or off: the switch is the value, and the whole row flips it. */
    private LinearLayout switchRow(final SettingRow r) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.round(this, th.card, 16));
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        row.addView(Ui.iconBadge(this, r.icon, 36, th.tileTop, 0xFFFFFFFF, 10),
                new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        row.addView(Ui.space(this, Ui.dp(this, 12), 1));
        LinearLayout col = Ui.column(this);
        col.addView(Ui.text(this, r.label(), 14f, th.text, false));
        if (r.subKey != null) col.addView(Ui.text(this, S.t(r.subKey), 11f, th.sub, false));
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        final boolean checked = r.isOn();
        final Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setThumbTintList(android.content.res.ColorStateList.valueOf(checked ? th.accent : Ui.alpha(th.sub, 0.8f)));
        sw.setTrackTintList(android.content.res.ColorStateList.valueOf(checked ? Ui.alpha(th.accent, 0.55f) : Ui.alpha(th.sub, 0.28f)));
        row.addView(sw);
        sw.setOnClickListener(v -> {
            Ui.tap(this, r.label());
            Ui.guard(this, r.label(), () -> {
                final boolean on = sw.isChecked();
                boolean keep = r.toggle.set(on);
                if (!keep) sw.setChecked(!on);
                Ui.done(this, r.label());
            });
        });
        row.setOnClickListener(v -> {
            Ui.tap(this, r.label());
            Ui.guard(this, r.label(), () -> {
                sw.setChecked(!sw.isChecked());
                boolean keep = r.toggle.set(sw.isChecked());
                if (!keep) sw.setChecked(!sw.isChecked());
                Ui.done(this, r.label());
            });
        });
        return row;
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
