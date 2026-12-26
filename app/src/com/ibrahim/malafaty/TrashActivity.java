package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ContextThemeWrapper;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Items deleted inside the app wait here until restored or removed for good. */
public class TrashActivity extends Activity {

    private Theme th;
    private final List<FileOps.TrashEntry> items = new ArrayList<>();
    private Adapter adapter;
    private TextView empty, summary;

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

        LinearLayout page = Ui.column(this);
        page.setPadding(Ui.dp(this, 12), Ui.statusBarHeight(this) + Ui.dp(this, 8), Ui.dp(this, 12), Ui.navBarHeight(this) + Ui.dp(this, 12));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.iconButton(this, th, LineIcon.BACK, this::finish));
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        LinearLayout col = Ui.column(this);
        col.addView(Ui.text(this, S.t("trash_title"), 18f, th.text, true));
        summary = Ui.text(this, "", 11f, th.sub, false);
        col.addView(summary);
        bar.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView emptyBtn = Ui.text(this, S.t("trash_empty_all"), 13f, th.accent, true);
        emptyBtn.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        emptyBtn.setOnClickListener(v -> confirmEmpty());
        bar.addView(emptyBtn);
        page.addView(bar);

        TextView hint = Ui.text(this, S.t("trash_hint"), 11f, th.sub, false);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = Ui.dp(this, 8);
        hp.leftMargin = Ui.dp(this, 4);
        page.addView(hint, hp);

        FrameLayout holder = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1f);
        lp.topMargin = Ui.dp(this, 8);
        page.addView(holder, lp);

        adapter = new Adapter();
        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(Ui.dp(this, 8));
        lv.setVerticalScrollBarEnabled(false);
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((p, v, pos, id) -> showActions(pos));
        holder.addView(lv, new FrameLayout.LayoutParams(-1, -1));

        empty = Ui.text(this, S.t("trash_empty"), 14f, th.sub, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        holder.addView(empty, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);
        root.setLayoutDirection(Ui.dir());
        load();
    }

    private AlertDialog.Builder dlg() {
        android.content.Context base = App.arabic(this);
        android.content.Context ctx = th.dark ? new ContextThemeWrapper(base, android.R.style.Theme_Material_Dialog_Alert) : new ContextThemeWrapper(base, android.R.style.Theme_Material_Light_Dialog_Alert);
        return new AlertDialog.Builder(ctx);
    }

    private void load() {
        Scan.invalidate();
        new Thread(() -> {
            final List<FileOps.TrashEntry> list = FileOps.listTrash(getApplicationContext());
            runOnUiThread(() -> {
                if (isFinishing()) return;
                items.clear();
                items.addAll(list);
                adapter.notifyDataSetChanged();
                long total = 0;
                for (FileOps.TrashEntry e : list) total += e.size;
                summary.setText(S.t("trash_items", list.size()) + " · " + StorageUtils.formatSize(total));
                empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            });
        }).start();
    }

    private void showActions(final int pos) {
        if (pos < 0 || pos >= items.size()) return;
        final FileOps.TrashEntry e = items.get(pos);
        String[] opts = {S.t("action_restore"), S.t("action_delete_forever")};
        dlg().setTitle(e.displayName()).setItems(opts, (d, w) -> {
            if (w == 0) {
                final boolean[] ok = new boolean[1];
                new Thread(() -> {
                    ok[0] = FileOps.restore(getApplicationContext(), e);
                    runOnUiThread(() -> {
                        if (isFinishing()) return;
                        Ui.toast(this, ok[0] ? S.t("restore_ok") : S.t("restore_failed"));
                        load();
                    });
                }).start();
            } else {
                confirmDelete(e);
            }
        }).show();
    }

    private void confirmDelete(final FileOps.TrashEntry e) {
        dlg().setTitle(S.t("confirm_delete_title")).setMessage(S.t("confirm_delete_message", e.displayName()))
                .setPositiveButton(S.t("action_delete"), (d, w) -> new Thread(() -> {
                    FileOps.deleteForever(getApplicationContext(), e);
                    runOnUiThread(() -> { if (!isFinishing()) load(); });
                }).start())
                .setNegativeButton(S.t("common_cancel"), null).show();
    }

    private void confirmEmpty() {
        if (items.isEmpty()) { Ui.toast(this, S.t("trash_empty")); return; }
        dlg().setTitle(S.t("confirm_empty_title")).setMessage(S.t("confirm_empty_message"))
                .setPositiveButton(S.t("trash_empty_all"), (d, w) -> new Thread(() -> {
                    FileOps.emptyTrash(getApplicationContext());
                    runOnUiThread(() -> { if (!isFinishing()) load(); });
                }).start())
                .setNegativeButton(S.t("common_cancel"), null).show();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout row;
            if (convert instanceof LinearLayout) {
                row = (LinearLayout) convert;
            } else {
                row = Ui.row(TrashActivity.this);
                row.setBackground(Ui.round(TrashActivity.this, th.card, 16));
                row.setPadding(Ui.dp(TrashActivity.this, 12), Ui.dp(TrashActivity.this, 10), Ui.dp(TrashActivity.this, 12), Ui.dp(TrashActivity.this, 10));
                row.addView(Ui.iconBadge(TrashActivity.this, LineIcon.TRASH, 44, th.shades[4], 0xFFFFFFFF, 12),
                        new LinearLayout.LayoutParams(Ui.dp(TrashActivity.this, 44), Ui.dp(TrashActivity.this, 44)));
                row.addView(Ui.space(TrashActivity.this, Ui.dp(TrashActivity.this, 12), 1));
                LinearLayout col = Ui.column(TrashActivity.this);
                TextView name = Ui.text(TrashActivity.this, "", 14f, th.text, true);
                name.setMaxLines(1);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                TextView sub = Ui.text(TrashActivity.this, "", 11f, th.sub, false);
                sub.setMaxLines(1);
                sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
                col.addView(name);
                col.addView(sub);
                row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
                row.setTag(new TextView[]{name, sub});
            }
            FileOps.TrashEntry e = items.get(pos);
            TextView[] tags = (TextView[]) row.getTag();
            tags[0].setText("\u2066" + e.displayName() + "\u2069");
            tags[1].setText(StorageUtils.formatSize(e.size) + " · " + S.t("deleted_at", StorageUtils.formatDate(e.time)));
            return row;
        }
    }
}
