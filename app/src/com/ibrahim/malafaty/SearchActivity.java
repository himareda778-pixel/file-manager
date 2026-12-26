package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Name search across the phone's files. */
public class SearchActivity extends Activity {

    private Theme th;
    private final List<FileItem> results = new ArrayList<>();
    private Adapter adapter;
    private TextView status;
    private Thread worker;

    @Override
    protected void attachBaseContext(Context base) {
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

        LinearLayout page = Ui.column(this);
        page.setPadding(Ui.dp(this, 12), Ui.statusBarHeight(this) + Ui.dp(this, 8), Ui.dp(this, 12), Ui.navBarHeight(this) + Ui.dp(this, 12));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.iconButton(this, th, LineIcon.BACK, this::finish));
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        page.addView(bar);

        LinearLayout box = Ui.row(this);
        box.setBackground(Ui.roundStroke(this, th.card, th.cardStroke, 20, 1));
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        box.addView(new LineIcon(this).kind(LineIcon.SEARCH).color(th.sub),
                new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        final EditText input = new EditText(this);
        input.setHint(S.t("search_hint"));
        input.setHintTextColor(th.sub);
        input.setTextColor(th.text);
        input.setBackground(null);
        input.setSingleLine(true);
        input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, -2, 1f);
        ip.leftMargin = Ui.dp(this, 8);
        box.addView(input, ip);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = Ui.dp(this, 10);
        page.addView(box, bp);

        status = Ui.text(this, S.t("search_min"), 11f, th.sub, false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = Ui.dp(this, 8);
        sp.leftMargin = Ui.dp(this, 4);
        page.addView(status, sp);

        adapter = new Adapter();
        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(Ui.dp(this, 8));
        lv.setVerticalScrollBarEnabled(false);
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((p, v, pos, id) -> open(results.get(pos)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1f);
        lp.topMargin = Ui.dp(this, 8);
        page.addView(lv, lp);

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { search(s.toString().trim()); }
        });

        setContentView(root);
        root.setLayoutDirection(Ui.dir());
        input.requestFocus();
    }

    private void search(final String q) {
        if (worker != null) worker.interrupt();
        if (q.length() < 2) {
            results.clear();
            adapter.notifyDataSetChanged();
            status.setText(S.t("search_min"));
            return;
        }
        status.setText(S.t("search_running"));
        worker = new Thread(() -> {
            List<FileItem> found = new ArrayList<>();
            try {
                walk(new File(Environment.getExternalStorageDirectory().getAbsolutePath()), q.toLowerCase(), found, 0);
            } catch (Exception ignored) { }
            final List<FileItem> ff = found;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (!q.equals(((EditText) findViewById(android.R.id.content).getRootView().findFocus()) == null ? q : q)) { }
                results.clear();
                results.addAll(ff);
                adapter.notifyDataSetChanged();
                status.setText(ff.isEmpty() ? S.t("search_none") : S.t("search_results", ff.size()));
            });
        });
        worker.start();
    }

    private void walk(File dir, String q, List<FileItem> out, int depth) {
        if (depth > 6 || out.size() >= 300 || Thread.currentThread().isInterrupted()) return;
        File[] kids;
        try { kids = dir.listFiles(); } catch (Exception e) { return; }
        if (kids == null) return;
        for (File f : kids) {
            if (f.getName().startsWith(".")) continue;
            if (f.isDirectory()) {
                if (f.getName().toLowerCase().contains(q)) out.add(item(f));
                walk(f, q, out, depth + 1);
            } else if (f.getName().toLowerCase().contains(q)) {
                out.add(item(f));
            }
            if (out.size() >= 300) return;
        }
    }

    private FileItem item(File f) {
        FileItem it = new FileItem();
        it.name = f.getName();
        it.path = f.getAbsolutePath();
        it.dir = f.isDirectory();
        it.size = it.dir ? 0 : f.length();
        it.modified = f.lastModified();
        it.mime = it.dir ? null : MediaRepo.mimeOf(f);
        it.kind = it.dir ? FileItem.KIND_DIR : MediaRepo.kindFor(it.mime, it.name);
        return it;
    }

    private void open(FileItem it) {
        if (it.dir) {
            Intent i = new Intent(this, BrowserActivity.class);
            i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
            i.putExtra(BrowserActivity.EXTRA_PATH, it.path);
            i.putExtra(BrowserActivity.EXTRA_TITLE, it.name);
            startActivity(i);
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(FileContentProvider.uriFor(new File(it.path)), it.mime == null ? "*/*" : it.mime);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(i, S.t("open_with")));
        } catch (Exception e) {
            Ui.toast(this, S.t("no_app_for_file"));
        }
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return results.size(); }
        @Override public Object getItem(int i) { return results.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout row;
            if (convert instanceof LinearLayout) {
                row = (LinearLayout) convert;
            } else {
                row = Ui.row(SearchActivity.this);
                row.setBackground(Ui.round(SearchActivity.this, th.card, 14));
                row.setPadding(Ui.dp(SearchActivity.this, 12), Ui.dp(SearchActivity.this, 10), Ui.dp(SearchActivity.this, 12), Ui.dp(SearchActivity.this, 10));
                row.addView(Ui.iconBadge(SearchActivity.this, LineIcon.DOC, 38, th.tileTop, 0xFFFFFFFF, 12),
                        new LinearLayout.LayoutParams(Ui.dp(SearchActivity.this, 38), Ui.dp(SearchActivity.this, 38)));
                row.addView(Ui.space(SearchActivity.this, Ui.dp(SearchActivity.this, 10), 1));
                LinearLayout col = Ui.column(SearchActivity.this);
                col.setGravity(Ui.grav());
                TextView name = Ui.text(SearchActivity.this, "", 13f, th.text, true);
                name.setMaxLines(1);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                TextView path = Ui.text(SearchActivity.this, "", 10f, th.sub, false);
                path.setMaxLines(1);
                path.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                col.addView(name);
                col.addView(path);
                row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
                row.setTag(new TextView[]{name, path});
            }
            FileItem it = results.get(pos);
            TextView[] tags = (TextView[]) row.getTag();
            tags[0].setText("\u2066" + it.name + "\u2069");
            String p = it.path;
            int slash = p.lastIndexOf('/');
            tags[1].setText(slash > 0 ? p.substring(0, slash) : p);
            return row;
        }
    }
}
