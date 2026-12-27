package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ContextThemeWrapper;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One screen for every list: folders, media categories and installed apps. */
public class BrowserActivity extends Activity {

    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_PATH = "path";
    public static final String EXTRA_TITLE = "title";

    public static final int MODE_DIR = 0;
    public static final int MODE_IMAGES = 1;
    public static final int MODE_VIDEO = 2;
    public static final int MODE_AUDIO = 3;
    public static final int MODE_DOCS = 4;
    public static final int MODE_APPS = 5;
    public static final int MODE_PICK = 6;

    private Theme th;
    private int mode = MODE_DIR;
    private String title = "";
    private String path;
    private boolean grid;

    private final List<FileItem> items = new ArrayList<>();
    private ItemAdapter adapter;
    private GridView gridView;
    private ListView listView;
    private TextView empty, emptyAction, subtitle, hint;
    private LinearLayout emptyBox;
    private FrameLayout holder;

    private String sortBy;
    private boolean sortAsc;
    private final java.util.ArrayList<String> stack = new java.util.ArrayList<>();
    private boolean hadMediaPerm = true;
    private android.view.View backButton;
    private String themeKey = "";

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(App.arabic(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = Theme.current(this);
        Ui.edgeToEdge(this, th);
        mode = getIntent().getIntExtra(EXTRA_MODE, MODE_DIR);
        path = getIntent().getStringExtra(EXTRA_PATH);
        title = getIntent().getStringExtra(EXTRA_TITLE);
        if (title == null) title = S.t("browser_default_title");
        themeKey = th.id;
        hadMediaPerm = hasMediaPermission();
        grid = "grid".equals(Prefs.viewMode(this, sectionKey()));
        sortBy = Prefs.sortBy(this);
        sortAsc = Prefs.sortAsc(this);
        build();
        updateBackVisibility();
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!themeKey.equals(Theme.current(this).id)) {
            recreate();
            return;
        }
        boolean now = hasMediaPermission();
        if (now != hadMediaPerm) {
            hadMediaPerm = now;
            Scan.invalidate();
        }
        load();
    }

    /** The section this screen shows, so its view mode is remembered apart from the others. */
    private String sectionKey() {
        switch (mode) {
            case MODE_IMAGES: return "images";
            case MODE_VIDEO: return "video";
            case MODE_AUDIO: return "audio";
            case MODE_DOCS: return "docs";
            case MODE_APPS: return "apps";
            case MODE_PICK: return "pick";
            default: return "folders";
        }
    }

    private void build() {
        FrameLayout root = new FrameLayout(this);
        BackgroundView bg = new BackgroundView(this);
        bg.setColors(th.bg1, th.bg2, th.blob1, th.blob2);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = Ui.column(this);
        Ui.applyInsets(this, page, 12, 8, 12, 12);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        // top bar
        LinearLayout bar = Ui.row(this);
        backButton = Ui.iconButton(this, th, LineIcon.BACK, this::goUp);
        bar.addView(backButton);
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        LinearLayout titles = Ui.column(this);
        TextView t1 = Ui.text(this, title, 18f, th.text, true);
        subtitle = Ui.text(this, "", 11f, th.sub, false);
        titles.addView(t1);
        titles.addView(subtitle);
        bar.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));
        bar.addView(Ui.iconButton(this, th, LineIcon.SORT, this::showSortDialog));
        bar.addView(Ui.space(this, Ui.dp(this, 8), 1));
        bar.addView(Ui.iconButton(this, th, grid ? LineIcon.LIST : LineIcon.GRID, () -> {
            grid = !grid;
            // saved for this section only: music can stay rows while videos stay a grid
            Prefs.setViewMode(this, sectionKey(), grid ? "grid" : "list");
            rebuildContent();
            load();
        }));
        if (mode == MODE_DIR || mode == MODE_PICK) {
            bar.addView(Ui.space(this, Ui.dp(this, 8), 1));
            bar.addView(Ui.iconButton(this, th, LineIcon.PLUS, this::newFolderDialog));
        }
        page.addView(bar);

        hint = Ui.text(this, "", 11f, th.sub, false);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = Ui.dp(this, 8);
        hp.leftMargin = Ui.dp(this, 4);
        page.addView(hint, hp);

        holder = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1f);
        lp.topMargin = Ui.dp(this, 6);
        page.addView(holder, lp);

        empty = Ui.text(this, "", 14f, th.sub, false);
        empty.setGravity(Gravity.CENTER);

        // the empty screen is a card with a way forward, never a dead end
        emptyBox = Ui.column(this);
        emptyBox.setGravity(Gravity.CENTER);
        emptyBox.setVisibility(View.GONE);
        emptyBox.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        emptyAction = Ui.text(this, "", 13f, th.dark ? 0xFF08222F : 0xFFFFFFFF, true);
        emptyAction.setGravity(Gravity.CENTER);
        emptyAction.setBackground(Ui.round(this, th.accent, 18));
        emptyAction.setPadding(Ui.dp(this, 18), Ui.dp(this, 11), Ui.dp(this, 18), Ui.dp(this, 11));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
        alp.topMargin = Ui.dp(this, 16);
        alp.gravity = Gravity.CENTER_HORIZONTAL;
        emptyAction.setVisibility(View.GONE);
        emptyBox.addView(emptyAction, alp);

        adapter = new ItemAdapter();
        rebuildContent();

        if (mode == MODE_PICK) {
            TextView pick = Ui.text(this, S.t("browser_pick"), 15f, th.dark ? 0xFF08161F : 0xFFFFFFFF, true);
            pick.setGravity(Gravity.CENTER);
            pick.setBackground(Ui.round(this, th.accent, 16));
            Ui.addRipple(this, pick, th, 16);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 50));
            pp.topMargin = Ui.dp(this, 10);
            page.addView(pick, pp);
            pick.setOnClickListener(v -> {
                Intent out = new Intent();
                out.putExtra("path", path);
                setResult(RESULT_OK, out);
                finish();
            });
        }
        setContentView(root);
        root.setLayoutDirection(Ui.dir());
    }

    private void rebuildContent() {
        holder.removeAllViews();
        if (grid) {
            gridView = new GridView(this);
            gridView.setNumColumns(3);
            gridView.setHorizontalSpacing(Ui.dp(this, 10));
            gridView.setVerticalSpacing(Ui.dp(this, 10));
            gridView.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            gridView.setVerticalScrollBarEnabled(false);
            gridView.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            gridView.setAdapter(adapter);
            gridView.setOnItemClickListener((p, v, pos, id) -> onItemClick(pos));
            gridView.setOnItemLongClickListener((p, v, pos, id) -> { showActions(items.get(pos)); return true; });
            holder.addView(gridView, new FrameLayout.LayoutParams(-1, -1));
        } else {
            listView = new ListView(this);
            listView.setDivider(null);
            listView.setDividerHeight(Ui.dp(this, 8));
            listView.setVerticalScrollBarEnabled(false);
            listView.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            listView.setAdapter(adapter);
            listView.setOnItemClickListener((p, v, pos, id) -> onItemClick(pos));
            listView.setOnItemLongClickListener((p, v, pos, id) -> { showActions(items.get(pos)); return true; });
            holder.addView(listView, new FrameLayout.LayoutParams(-1, -1));
        }
        holder.addView(emptyBox, new FrameLayout.LayoutParams(-1, -1));
    }

    private String hintText() {
        switch (mode) {
            case MODE_APPS: return S.t("browser_hint_apps");
            case MODE_PICK: return S.t("browser_hint_pick");
            default: return S.t("browser_hint");
        }
    }

    private void load() {
        if (hint != null) hint.setText(hintText());
        final String p = path;
        new Thread(() -> {
            List<FileItem> list = new ArrayList<>();
            try {
                switch (mode) {
                    case MODE_DIR:
                        list = MediaRepo.dir(getApplicationContext(), p == null ? null : new File(p), Prefs.showHidden(getApplicationContext()));
                        break;
                    case MODE_PICK: {
                        List<FileItem> dirs = MediaRepo.dir(getApplicationContext(), p == null ? null : new File(p), Prefs.showHidden(getApplicationContext()));
                        for (FileItem it : dirs) if (it.dir) list.add(it);
                        break;
                    }
                    case MODE_IMAGES: list = MediaRepo.images(getApplicationContext()); break;
                    case MODE_VIDEO: list = MediaRepo.videos(getApplicationContext()); break;
                    case MODE_AUDIO: list = MediaRepo.audio(getApplicationContext()); break;
                    case MODE_DOCS: list = MediaRepo.documents(getApplicationContext()); break;
                    case MODE_APPS: list = MediaRepo.apps(getApplicationContext()); break;
                }
            } catch (Exception ignored) { }
            sortList(list);
            final List<FileItem> fl = list;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                items.clear();
                items.addAll(fl);
                adapter.notifyDataSetChanged();
                updateSubtitle();
                empty.setText(emptyText());
                empty.setOnClickListener(null);
                empty.setClickable(false);
                emptyAction.setOnClickListener(null);
                emptyAction.setVisibility(View.GONE);
                emptyBox.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                if (items.isEmpty()) offerWayForward();
            });
        }).start();
    }

    /**
     * What to do about an empty screen. A folder the app may not read because the All-files
     * permission is missing offers the permission itself; a folder Android protects from every
     * app offers the folder above it. Nothing here is a card that only says no.
     */
    private void offerWayForward() {
        if (mode == MODE_DIR && path != null && !new File(path).canRead()) {
            if (!StorageUtils.allFilesGranted(this)) {
                empty.setText(emptyText() + "\n" + S.t("browser_need_all"));
                button(S.t("browser_grant_all"), this::openAllFilesSettings);
                return;
            }
            File up = new File(path).getParentFile();
            if (up != null && up.canRead()) {
                empty.setText(emptyText() + "\n" + S.t("browser_unreadable_why"));
                button(S.t("browser_open_parent"), () -> { path = up.getAbsolutePath(); load(); });
            }
            return;
        }
        boolean needsPerm = mode != MODE_DIR && mode != MODE_PICK && mode != MODE_APPS && !hasMediaPermission();
        if (needsPerm) {
            empty.setText(emptyText() + "\n" + S.t("common_allow"));
            empty.setClickable(true);
            empty.setOnClickListener(v -> requestPermissions(new String[]{
                    "android.permission.READ_MEDIA_IMAGES",
                    "android.permission.READ_MEDIA_VIDEO",
                    "android.permission.READ_MEDIA_AUDIO"}, 92));
        }
    }

    private void button(String label, final Runnable action) {
        emptyAction.setText(label);
        emptyAction.setVisibility(View.VISIBLE);
        emptyAction.setOnClickListener(v -> {
            Ui.tap(this, label);
            Ui.guard(this, label, action);
        });
    }

    /** The phone's own screen for "All files access", for this app only. */
    private void openAllFilesSettings() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                    .setData(android.net.Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Throwable ignored) { }
        }
    }

    private String emptyText() {
        if (mode == MODE_APPS) return S.t("browser_no_apps");
        if (mode == MODE_DIR && path != null) {
            File f = new File(path);
            if (!f.exists()) return S.t("browser_missing");
            if (!f.canRead()) return S.t("browser_unreadable");
        }
        if (mode != MODE_DIR && mode != MODE_PICK && !hasMediaPermission()) {
            return S.t("browser_media_perm");
        }
        return S.t("browser_empty");
    }

    private boolean hasMediaPermission() {
        if (android.os.Build.VERSION.SDK_INT < 33) return true;
        return checkSelfPermission("android.permission.READ_MEDIA_IMAGES") == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission("android.permission.READ_MEDIA_VIDEO") == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission("android.permission.READ_MEDIA_AUDIO") == PackageManager.PERMISSION_GRANTED;
    }

    private void updateSubtitle() {
        long total = 0;
        for (FileItem it : items) total += it.size;
        String s = S.t("browser_count", items.size());
        if (total > 0) s += " · " + StorageUtils.formatSize(total);
        subtitle.setText(s);
    }

    private void sortList(List<FileItem> list) {
        Collections.sort(list, (a, b) -> {
            if (a.dir != b.dir) return a.dir ? -1 : 1;
            int c;
            if ("date".equals(sortBy)) c = Long.compare(a.modified, b.modified);
            else if ("size".equals(sortBy)) c = Long.compare(a.size, b.size);
            else if ("type".equals(sortBy)) c = a.kind == b.kind ? a.name.compareToIgnoreCase(b.name) : Integer.compare(a.kind, b.kind);
            else c = a.name.compareToIgnoreCase(b.name);
            return sortAsc ? c : -c;
        });
    }

    private int iconKind(FileItem it) {
        switch (it.kind) {
            case FileItem.KIND_DIR: return LineIcon.FOLDER;
            case FileItem.KIND_IMAGE: return LineIcon.IMAGE;
            case FileItem.KIND_VIDEO: return LineIcon.VIDEO;
            case FileItem.KIND_AUDIO: return LineIcon.AUDIO;
            case FileItem.KIND_APP: return LineIcon.APPS;
            case FileItem.KIND_DOC: return LineIcon.DOC;
            default: return LineIcon.DOC;
        }
    }

    private int glyphColor(FileItem it) {
        switch (it.kind) {
            case FileItem.KIND_DIR: return th.shades[1];
            case FileItem.KIND_IMAGE: return th.shades[2];
            case FileItem.KIND_VIDEO: return th.shades[0];
            case FileItem.KIND_AUDIO: return th.shades[3];
            case FileItem.KIND_APP: return th.shades[5];
            default: return th.shades[4];
        }
    }

    private class ItemAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            FileItem it = items.get(pos);
            if (grid) {
                LinearLayout cell = convert instanceof LinearLayout ? (LinearLayout) convert : buildGridCell();
                bindGrid(cell, it);
                return cell;
            }
            LinearLayout row = convert instanceof LinearLayout ? (LinearLayout) convert : buildRow();
            bindRow(row, it);
            return row;
        }
    }

    private LinearLayout buildGridCell() {
        LinearLayout cell = Ui.column(this);
        FrameLayout thumb = new FrameLayout(this);
        thumb.setBackground(Ui.round(this, th.tile, 16));
        thumb.setClipToOutline(true);
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        LineIcon g = new LineIcon(this).kind(LineIcon.DOC).color(0xFFFFFFFF);
        int gs = Ui.dp(this, 34);
        thumb.addView(img);
        thumb.addView(g, new FrameLayout.LayoutParams(gs, gs, Gravity.CENTER));
        cell.addView(thumb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 96)));
        TextView name = Ui.text(this, "", 12f, th.text, false);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = Ui.dp(this, 6);
        cell.addView(name, np);
        TextView size = Ui.text(this, "", 10f, th.sub, false);
        cell.addView(size);
        cell.setTag(new Object[]{img, g, name, size});
        return cell;
    }

    private LinearLayout buildRow() {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.round(this, th.card, 16));
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        FrameLayout icon = new FrameLayout(this);
        icon.setBackground(Ui.round(this, th.tile, 12));
        icon.setClipToOutline(true);
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.addView(img, new FrameLayout.LayoutParams(-1, -1));
        LineIcon g = new LineIcon(this).kind(LineIcon.DOC).color(0xFFFFFFFF);
        int gi = Ui.dp(this, 22);
        icon.addView(g, new FrameLayout.LayoutParams(gi, gi, Gravity.CENTER));
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        row.addView(Ui.space(this, Ui.dp(this, 12), 1));
        LinearLayout col = Ui.column(this);
        TextView name = Ui.text(this, "", 14f, th.text, true);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView sub = Ui.text(this, "", 11f, th.sub, false);
        col.addView(name);
        col.addView(sub);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        row.setTag(new Object[]{img, g, name, sub});
        return row;
    }

    private void bindGrid(LinearLayout cell, FileItem it) {
        Object[] tags = (Object[]) cell.getTag();
        ImageView img = (ImageView) tags[0];
        LineIcon g = (LineIcon) tags[1];
        TextView name = (TextView) tags[2];
        TextView size = (TextView) tags[3];
        boolean media = it.kind == FileItem.KIND_IMAGE || it.kind == FileItem.KIND_VIDEO;
        name.setVisibility(media ? View.GONE : View.VISIBLE);
        size.setVisibility(media ? View.GONE : View.VISIBLE);
        name.setText("\u2066" + it.name + "\u2069");
        size.setText(it.dir ? S.t("browser_folder") : StorageUtils.formatSize(it.size));
        bindIcon(img, g, it, 96);
    }

    private void bindRow(LinearLayout row, FileItem it) {
        Object[] tags = (Object[]) row.getTag();
        ImageView img = (ImageView) tags[0];
        LineIcon g = (LineIcon) tags[1];
        TextView name = (TextView) tags[2];
        TextView sub = (TextView) tags[3];
        name.setText("\u2066" + it.name + "\u2069");
        String s;
        if (it.dir) s = S.t("browser_folder");
        else s = StorageUtils.formatSize(it.size) + (it.modified > 0 ? " · " + StorageUtils.formatDate(it.modified) : "");
        sub.setText(s);
        bindIcon(img, g, it, 44);
    }

    private void bindIcon(ImageView img, LineIcon g, FileItem it, int pxDp) {
        img.setImageDrawable(null);
        img.setVisibility(View.GONE);
        g.setVisibility(View.VISIBLE);
        g.kind(iconKind(it)).color(0xFFFFFFFF);
        g.setBackgroundColor(glyphColor(it));
        if (it.icon != null) {
            img.setImageDrawable(it.icon);
            img.setVisibility(View.VISIBLE);
            g.setVisibility(View.GONE);
            return;
        }
        if ((it.kind == FileItem.KIND_IMAGE || it.kind == FileItem.KIND_VIDEO) && it.uri != null) {
            final String key = it.uri.toString();
            img.setTag(key);
            Bitmap b = ThumbLoader.cached(key);
            if (b != null) {
                img.setImageBitmap(b);
                img.setVisibility(View.VISIBLE);
                g.setVisibility(View.GONE);
                return;
            }
            ThumbLoader.load(this, key, it.uri, Ui.dp(this, pxDp), (k, bm) -> {
                if (k.equals(img.getTag())) {
                    img.setImageBitmap(bm);
                    img.setVisibility(View.VISIBLE);
                    g.setVisibility(View.GONE);
                }
            });
        }
    }

    private AlertDialog.Builder dlg() {
        // the Activity already carries the Arabic locale from attachBaseContext, and it is the only
        // context here that owns a window token: a dialog needs that token to be shown at all
        return new AlertDialog.Builder(Ui.dialogContext(this, th));
    }

    private void onItemClick(int pos) {
        if (pos < 0 || pos >= items.size()) return;
        FileItem it = items.get(pos);
        if (it.dir) {
            if (isProtected(it.path)) { showProtected(); return; }
            if (mode == MODE_PICK || mode == MODE_DIR) {
                if (path != null) stack.add(path);
                path = it.path;
                updateBackVisibility();
                load();
            }
            return;
        }
        openFile(it);
    }

    /** Android 11+ keeps these two shut for every app, so a tap explains instead of failing. */
    private boolean isProtected(String p) {
        if (p == null) return false;
        String s = p.replace('\\', '/');
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s.endsWith("/Android/data") || s.endsWith("/Android/obb");
    }

    private void showProtected() {
        dlg().setTitle(S.t("browser_protected_title"))
                .setMessage(S.t("browser_protected_body"))
                .setPositiveButton(S.t("common_done"), null)
                .show();
    }

    /** One level up at a time; at the top level the arrow is hidden and back leaves the screen. */
    private void goUp() {
        if (!stack.isEmpty()) {
            path = stack.remove(stack.size() - 1);
            updateBackVisibility();
            load();
            return;
        }
        finish();
    }

    private void updateBackVisibility() {
        // always visible: the first screen of a section needs a way back to the card it came from,
        // and at the top of the history it closes the section.
        if (backButton == null) return;
        backButton.setVisibility(View.VISIBLE);
    }

    @Override
    public void onBackPressed() {
        if ((mode == MODE_PICK || mode == MODE_DIR) && !stack.isEmpty()) {
            goUp();
            return;
        }
        super.onBackPressed();
    }

    private void openFile(FileItem it) {
        // the owner wants the phone's own picker for every file, with no in-app viewer in between
        openExternally(it);
    }

    /** image | video | audio, or null when the file is not something a viewer shows. */
    private String viewerKind(FileItem it) {
        if (it.kind == FileItem.KIND_IMAGE) return "image";
        if (it.kind == FileItem.KIND_VIDEO) return "video";
        if (it.kind == FileItem.KIND_AUDIO) return "audio";
        return null;
    }

    /** First time a file is opened the app asks which viewer to use, then remembers it. */
    private void askViewer(final FileItem it, final String kind) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(S.t("viewer_ask_title"))
                .setPositiveButton(S.t("viewer_app"), (d, w) -> {
                    Prefs.setViewerFor(this, kind, "app");
                    openWithViewer(it, "app");
                })
                .setNegativeButton(S.t("viewer_device"), (d, w) -> {
                    Prefs.setViewerFor(this, kind, "device");
                    openWithViewer(it, "device");
                })
                .show();
    }

    private void openWithViewer(FileItem it, String which) {
        if ("app".equals(which)) {
            try {
                ViewerActivity.open(this, it.uri != null ? it.uri.toString() : it.path, it.mime, it.name);
            } catch (Exception e) {
                Ui.toast(this, S.t("cannot_open"));
            }
            return;
        }
        openExternally(it);
    }

    private void openExternally(FileItem it) {
        try {
            if (it.kind == FileItem.KIND_APP) {
                Intent launch = getPackageManager().getLaunchIntentForPackage(it.packageName);
                if (launch != null) startActivity(launch);
                else Ui.toast(this, S.t("no_app_launch"));
                return;
            }
            Intent i;
            if (it.uri != null) {
                i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(it.uri, it.mime == null ? "*/*" : it.mime);
            } else {
                File f = new File(it.path);
                if (!f.exists()) { Ui.toast(this, S.t("file_missing")); return; }
                i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(FileContentProvider.uriFor(f), it.mime == null ? "*/*" : it.mime);
            }
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, S.t("open_with")));
        } catch (ActivityNotFoundException e) {
            Ui.toast(this, S.t("no_app_for_file"));
        } catch (Exception e) {
            Ui.toast(this, S.t("cannot_open"));
        }
    }

    private void showActions(final FileItem it) {
        List<String> opts = new ArrayList<>();
        if (it.kind == FileItem.KIND_APP) {
            opts.add(S.t("action_open"));
            opts.add(S.t("action_app_info"));
        } else if (it.dir) {
            opts.add(S.t("action_open"));
            opts.add(S.t("action_rename"));
            opts.add(S.t("action_copy"));
            opts.add(S.t("action_move"));
            opts.add(S.t("action_delete"));
        } else {
            opts.add(S.t("action_open"));
            opts.add(S.t("action_share"));
            opts.add(S.t("action_rename"));
            opts.add(S.t("action_copy"));
            opts.add(S.t("action_move"));
            opts.add(S.t("action_delete"));
            opts.add(S.t("action_info"));
        }
        final String[] arr = opts.toArray(new String[0]);
        dlg().setTitle(it.name).setItems(arr, (d, which) -> {
            String a = arr[which];
            if (a.equals(S.t("action_open"))) {
                if (it.dir) {
                    if (path != null) stack.add(path);
                    path = it.path;
                    updateBackVisibility();
                    load();
                } else openFile(it);
            }
            else if (a.equals(S.t("action_share"))) shareItem(it);
            else if (a.equals(S.t("action_rename"))) renameDialog(it);
            else if (a.equals(S.t("action_copy"))) pickDestination(it, false);
            else if (a.equals(S.t("action_move"))) pickDestination(it, true);
            else if (a.equals(S.t("action_delete"))) deleteDialog(it);
            else if (a.equals(S.t("action_info"))) detailsDialog(it);
            else if (a.equals(S.t("action_app_info"))) {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + it.packageName)));
                } catch (Exception e) { Ui.toast(this, S.t("app_details_failed")); }
            }
        }).show();
    }

    private void shareItem(FileItem it) {
        try {
            Uri u = it.uri != null ? it.uri : FileContentProvider.uriFor(new File(it.path));
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(it.mime == null ? "*/*" : it.mime);
            i.putExtra(Intent.EXTRA_STREAM, u);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, S.t("share_with")));
        } catch (Exception e) {
            Ui.toast(this, S.t("cannot_share"));
        }
    }

    private void renameDialog(final FileItem it) {
        if (it.path == null) { Ui.toast(this, S.t("cannot_edit")); return; }
        final EditText input = new EditText(this);
        input.setText(it.name);
        input.setSingleLine(true);
        input.setSelection(input.getText().length());
        input.setTextColor(th.text);
        dlg().setTitle(S.t("rename_title")).setView(input)
                .setPositiveButton(S.t("common_save"), (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty() || name.equals(it.name)) return;
                    File src = new File(it.path);
                    File dst = new File(src.getParentFile(), name);
                    if (dst.exists()) { Ui.toast(this, S.t("name_exists")); return; }
                    final File fsrc = src, fdst = dst;
                    Ui.toast(this, S.t("working"));
                    FileTask.run(this, "rename " + it.path, () -> {
                        boolean ok;
                        try {
                            ok = fsrc.renameTo(fdst);
                            if (!ok) ok = FileOps.move(fsrc, fdst);
                        } catch (Exception e) {
                            return FileTask.Result.failed(e.getClass().getSimpleName() + ": " + e.getMessage());
                        }
                        return ok ? FileTask.Result.done() : FileTask.Result.failed(S.t("rename_failed"));
                    }, r -> {
                        if (r.ok) {
                            FileOps.rescan(this, fdst.getAbsolutePath());
                            Ui.toast(this, S.t("rename_ok"));
                            load();
                        } else {
                            Ui.toast(this, r.reason);
                        }
                    });
                })
                .setNegativeButton(S.t("common_cancel"), null)
                .show();
    }

    private void newFolderDialog() {
        if (path == null) { Ui.toast(this, S.t("cannot_edit")); return; }
        final EditText input = new EditText(this);
        input.setHint(S.t("new_folder_hint"));
        input.setSingleLine(true);
        input.setTextColor(th.text);
        dlg().setTitle(S.t("browser_new_folder")).setView(input)
                .setPositiveButton(S.t("common_create"), (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    File dir = new File(path, name);
                    if (dir.exists()) { Ui.toast(this, S.t("name_exists")); return; }
                    if (dir.mkdirs()) { Ui.toast(this, S.t("folder_created")); load(); }
                    else Ui.toast(this, S.t("folder_failed"));
                })
                .setNegativeButton(S.t("common_cancel"), null)
                .show();
    }

    private void deleteDialog(final FileItem it) {
        Scan.invalidate();
        if (it.path == null) { Ui.toast(this, S.t("cannot_delete")); return; }
        dlg().setTitle(S.t("delete_title")).setMessage(S.t("delete_message", it.name))
                .setPositiveButton(S.t("action_delete"), (d, w) -> {
                    final String target = it.path;
                    Ui.toast(this, S.t("working"));
                    FileTask.run(this, "delete " + target, () -> {
                        boolean ok = FileOps.moveToTrash(getApplicationContext(), new File(target));
                        return ok ? FileTask.Result.done() : FileTask.Result.failed(S.t("delete_failed"));
                    }, r -> {
                        Ui.toast(this, r.ok ? S.t("deleted_ok") : r.reason);
                        if (r.ok) load();
                    });
                })
                .setNegativeButton(S.t("common_cancel"), null)
                .show();
    }

    private void detailsDialog(FileItem it) {
        String msg = S.t("details_name") + ": " + it.name
                + "\n" + S.t("details_path") + ": " + (it.path == null ? "-" : it.path)
                + "\n" + S.t("details_size") + ": " + StorageUtils.formatSize(it.size)
                + "\n" + S.t("details_modified") + ": " + (it.modified > 0 ? StorageUtils.formatDateTime(it.modified) : "-")
                + "\n" + S.t("details_type") + ": " + (it.mime == null ? S.t("browser_folder") : it.mime);
        dlg().setTitle(S.t("details_title")).setMessage(msg).setPositiveButton(S.t("common_done"), null).show();
    }

    private void pickDestination(FileItem it, boolean move) {
        Intent i = new Intent(this, BrowserActivity.class);
        i.putExtra(EXTRA_MODE, MODE_PICK);
        i.putExtra(EXTRA_PATH, android.os.Environment.getExternalStorageDirectory().getAbsolutePath());
        i.putExtra(EXTRA_TITLE, move ? S.t("move_to") : S.t("copy_to"));
        startActivityForResult(i, REQ_PICK);
        pendingItem = it;
        pendingMove = move;
    }

    private static final int REQ_PICK = 501;
    private FileItem pendingItem;
    private boolean pendingMove;

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null && pendingItem != null) {
            final String dest = data.getStringExtra("path");
            final FileItem it = pendingItem;
            final boolean move = pendingMove;
            pendingItem = null;
            if (dest == null || it.path == null) return;
            final File target = new File(dest, new File(it.path).getName());
            new Thread(() -> {
                boolean ok;
                try {
                    if (move) ok = FileOps.move(new File(it.path), target);
                    else ok = FileOps.copyRecursive(new File(it.path), FileOps.uniqueTarget(new File(dest), new File(it.path).getName()));
                } catch (Exception e) { ok = false; }
                final boolean fok = ok;
                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    Ui.toast(this, fok ? (move ? S.t("moved_ok") : S.t("copied_ok")) : S.t("op_failed"));
                    if (fok) {
                        FileOps.rescan(this, target.getAbsolutePath());
                        load();
                    }
                });
            }).start();
        }
    }

    private void showSortDialog() {
        final String[] labels = {S.t("sort_name_asc"), S.t("sort_name_desc"), S.t("sort_date_new"), S.t("sort_date_old"),
                S.t("sort_size_big"), S.t("sort_size_small"), S.t("sort_type")};
        dlg().setTitle(S.t("browser_sort")).setItems(labels, (d, w) -> {
            switch (w) {
                case 0: sortBy = "name"; sortAsc = true; break;
                case 1: sortBy = "name"; sortAsc = false; break;
                case 2: sortBy = "date"; sortAsc = false; break;
                case 3: sortBy = "date"; sortAsc = true; break;
                case 4: sortBy = "size"; sortAsc = false; break;
                case 5: sortBy = "size"; sortAsc = true; break;
                default: sortBy = "type"; sortAsc = true; break;
            }
            Prefs.setSortBy(this, sortBy);
            Prefs.setSortAsc(this, sortAsc);
            load();
        }).show();
    }
}
