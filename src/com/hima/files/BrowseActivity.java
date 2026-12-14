package com.hima.files;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;
import com.hima.files.core.PathGuard;
import com.hima.files.core.SortSpec;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Folder browsing over the real filesystem: create folders, open files with the system chooser,
 * select several items, copy, move, delete to trash, share, star. One back button leaves the screen
 * (each folder screen is its own page, his rule), and an unreadable folder says why.
 */
public final class BrowseActivity extends BaseActivity implements EntryAdapter.Host {

    public static final String EXTRA_PATH = "path";
    private static final int REQ_COPY = 11;
    private static final int REQ_MOVE = 12;

    private String dir;
    private String viewMode;
    private Fs.Listing listing;
    private EntryAdapter adapter;
    private ListView listView;
    private GridView gridView;
    private LinearLayout host;
    private TextView statusLine;
    private TextView selectChip;
    private final LinkedHashSet<String> selected = new LinkedHashSet<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean showHidden;

    @Override protected String screenTitle() { return "المجلدات"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected void onCreate(Bundle b) {
        dir = getIntent().getStringExtra(EXTRA_PATH);
        if (dir == null) dir = Volumes.primary(this).path;
        viewMode = Prefs.viewMode(this);
        super.onCreate(b);
    }

    @Override protected View buildBody() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);

        LinearLayout actions = Ui.row(this);
        actions.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        actions.addView(Ui.chip(this, "طريقة العرض", false, new View.OnClickListener() {
            @Override public void onClick(View v) { chooseView(); }
        }));
        actions.addView(Ui.hgap(this, 6));
        actions.addView(Ui.chip(this, "ترتيب: " + Prefs.sort(BrowseActivity.this).labelAr(), false, new View.OnClickListener() {
            @Override public void onClick(View v) { chooseSort(); }
        }));
        actions.addView(Ui.hgap(this, 6));
        actions.addView(Ui.chip(this, "مجلد جديد", false, new View.OnClickListener() {
            @Override public void onClick(View v) { newFolder(); }
        }));
        actions.addView(Ui.hgap(this, 6));
        selectChip = Ui.chip(this, "تحديد", false, new View.OnClickListener() {
            @Override public void onClick(View v) { toggleSelectMode(); }
        });
        actions.addView(selectChip);
        col.addView(actions);

        host = Ui.column(this);
        host.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        col.addView(host);

        statusLine = Ui.note(this, "");
        col.addView(statusLine);
        reload();
        return col;
    }

    private void chooseView() {
        Sheet.choose(this, "طريقة العرض", new String[]{"قائمة", "مربعات صغيرة", "مربعات كبيرة"}, new Runnable[]{
                new Runnable() { @Override public void run() { setMode("list"); } },
                new Runnable() { @Override public void run() { setMode("small"); } },
                new Runnable() { @Override public void run() { setMode("large"); } },
        });
    }

    private void setMode(String mode) {
        viewMode = mode;
        Prefs.setViewMode(this, mode);
        render();
    }

    private void chooseSort() {
        SortSpec s = Prefs.sort(this);
        final SortSpec.By[] bys = {SortSpec.By.DATE, SortSpec.By.NAME, SortSpec.By.SIZE, SortSpec.By.TYPE};
        String[] labels = new String[bys.length + 1];
        Runnable[] actions = new Runnable[bys.length + 1];
        for (int i = 0; i < bys.length; i++) {
            final SortSpec.By by = bys[i];
            labels[i] = (s.by == by ? "\u2713 " : "") + s.with(by).labelAr();
            actions[i] = new Runnable() {
                @Override public void run() {
                    SortSpec next = Prefs.sort(BrowseActivity.this).with(by);
                    Prefs.setSort(BrowseActivity.this, next);
                    reload();
                }
            };
        }
        labels[bys.length] = "اعكس الاتجاه (" + s.toggled().labelAr() + ")";
        actions[bys.length] = new Runnable() {
            @Override public void run() {
                Prefs.setSort(BrowseActivity.this, Prefs.sort(BrowseActivity.this).toggled());
                reload();
            }
        };
        Sheet.choose(this, "ترتيب", labels, actions);
    }

    private void newFolder() {
        Sheet.input(this, "مجلد جديد", "اسم المجلد", "", new Sheet.OnText() {
            @Override public void onText(String value) {
                String safe = PathGuard.safeName(value);
                if (safe == null) { Ui.toast(BrowseActivity.this, "الاسم غير صالح"); return; }
                File target = new File(dir, safe);
                boolean ok;
                try {
                    ok = target.mkdir();
                } catch (Throwable t) {
                    AppLog.fail(BrowseActivity.this, "File.mkdir(" + safe + ")", t);
                    ok = false;
                }
                if (!ok) {
                    Ui.toast(BrowseActivity.this, target.exists() ? "يوجد مجلد بالاسم نفسه" : "تعذّر إنشاء المجلد");
                    return;
                }
                reload();
            }
        });
    }

    private void toggleSelectMode() {
        if (selected.isEmpty()) {
            Ui.toast(this, "اضغط مطولًا على أي عنصر للتحديد");
            return;
        }
        selected.clear();
        renderSelectionBar();
        render();
    }

    private void reload() {
        final String target = dir;
        setTitleText(titleFor(target));
        statusLine.setText("جارٍ القراءة…");
        io.execute(new Runnable() {
            @Override public void run() {
                final Fs.Listing l = Fs.list(BrowseActivity.this, target, showHidden);
                ui.post(new Runnable() {
                    @Override public void run() {
                        listing = l;
                        render();
                    }
                });
            }
        });
    }

    private String titleFor(String path) {
        if (path == null) return "المجلدات";
        Volumes.V v = Volumes.byPath(this, path);
        if (v != null && path.equals(v.path)) return v.title();
        String name = new File(path).getName();
        return name.isEmpty() ? path : name;
    }

    private void render() {
        host.removeAllViews();
        listView = null;
        gridView = null;
        if (listing == null) { statusLine.setText(""); return; }
        if (!listing.accessible) {
            LinearLayout c = Ui.card(this);
            c.setBackground(Ui.round(this, Themes.soft(Ui.RED), 18f, Ui.RED, 1f));
            c.addView(Ui.text(this, "هذا المجلد غير متاح", 15f, Ui.RED, true));
            c.addView(Ui.note(this, listing.reason == null ? "السبب غير معروف" : listing.reason));
            c.addView(Ui.gap(this, 8));
            c.addView(Ui.button(this, "افتح إعدادات الصلاحية", false, new View.OnClickListener() {
                @Override public void onClick(View v) { startActivity(Access.allFilesIntent(BrowseActivity.this)); }
            }));
            host.addView(c);
            statusLine.setText("الحالة: غير متاح · " + Fs.displayPath(dir));
            return;
        }
        adapter = new EntryAdapter(this, this, viewMode);
        adapter.setItems(Item.ofEntries(listing.entries));

        if ("list".equals(viewMode)) {
            listView = new ListView(this);
            listView.setDivider(null);
            listView.setDividerHeight(0);
            listView.setAdapter(adapter);
            listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { open(adapter.items().get(pos)); }
            });
            listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
                @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                    select(adapter.items().get(pos)); return true;
                }
            });
            host.addView(listView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            gridView = new GridView(this);
            gridView.setNumColumns(adapter.gridColumns());
            gridView.setHorizontalSpacing(Ui.dp(this, 4));
            gridView.setVerticalSpacing(Ui.dp(this, 4));
            gridView.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            gridView.setAdapter(adapter);
            gridView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { open(adapter.items().get(pos)); }
            });
            gridView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
                @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                    select(adapter.items().get(pos)); return true;
                }
            });
            host.addView(gridView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        if (listing.entries.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, "المجلد فارغ", 14f, Themes.p.text, true));
            c.addView(Ui.note(this, listing.hidden > 0
                    ? "فيه " + ArabicNum.digits(Integer.toString(listing.hidden)) + " عنصر مخفي غير ظاهر"
                    : "لا توجد عناصر داخل هذا المجلد، وهو متاح للقراءة."));
            host.addView(c);
        }
        String status = "الحالة: متاحة · " + ArabicNum.digits(Integer.toString(listing.entries.size())) + " عنصر";
        if (listing.hidden > 0) status += " · مخفي " + ArabicNum.digits(Integer.toString(listing.hidden));
        statusLine.setText(status + " · " + Fs.displayPath(dir));
        renderSelectionBar();
    }

    private void open(Item it) {
        if (it.dir()) {
            Intent i = new Intent(this, BrowseActivity.class);
            i.putExtra(EXTRA_PATH, it.path());
            startActivity(i);
            return;
        }
        if (!OpenWith.open(this, it.path())) {
            Ui.toast(this, "لا يوجد تطبيق يفتح هذا النوع");
        }
    }

    private void select(Item it) {
        if (!selected.remove(it.path())) selected.add(it.path());
        renderSelectionBar();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void renderSelectionBar() {
        bottom.removeAllViews();
        if (selected.isEmpty()) { selectChip.setText("تحديد"); return; }
        selectChip.setText("المحدد: " + ArabicNum.digits(Integer.toString(selected.size())));
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 10));
        bar.setBackground(Ui.round(this, Themes.p.card, 18f, Themes.line, 1f));
        bar.addView(action("نسخ", new Runnable() { @Override public void run() { copyMove(false); } }));
        bar.addView(action("نقل", new Runnable() { @Override public void run() { copyMove(true); } }));
        bar.addView(action("حذف", new Runnable() { @Override public void run() { deleteSelected(); } }));
        bar.addView(action("مشاركة", new Runnable() { @Override public void run() { shareSelected(); } }));
        bar.addView(action("تمييز", new Runnable() { @Override public void run() { starSelected(); } }));
        bar.addView(action("إلغاء", new Runnable() {
            @Override public void run() { selected.clear(); renderSelectionBar(); render(); }
        }));
        bottom.addView(bar);
    }

    private View action(String label, final Runnable r) {
        TextView t = Ui.text(this, label, 13f, Themes.p.text, true);
        int p = Ui.dp(this, 8);
        t.setPadding(p, p, p, p);
        t.setBackground(Ui.round(this, Themes.track, 12f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        t.setLayoutParams(lp);
        t.setGravity(android.view.Gravity.CENTER);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { r.run(); }
        });
        return t;
    }

    private void copyMove(boolean move) {
        Intent i = new Intent(this, FolderPickerActivity.class);
        i.putExtra(FolderPickerActivity.EXTRA_START, dir);
        startActivityForResult(i, move ? REQ_MOVE : REQ_COPY);
    }

    private void deleteSelected() {
        final List<String> paths = new ArrayList<>(selected);
        Sheet.confirm(this, "حذف", "سيُنقل " + ArabicNum.digits(Integer.toString(paths.size()))
                + " عنصر إلى سلة المهملات، ويمكنك استعادته من هناك.", "انقل للمهملات", new Runnable() {
            @Override public void run() {
                int failed = 0;
                String firstProblem = null;
                for (String p : paths) {
                    String err = Trash.moveToTrash(BrowseActivity.this, p);
                    if (err != null) { failed++; if (firstProblem == null) firstProblem = err; }
                }
                selected.clear();
                if (failed > 0) Ui.toast(BrowseActivity.this, "فشل " + ArabicNum.digits(Integer.toString(failed)) + ": " + firstProblem);
                else Ui.toast(BrowseActivity.this, "تم النقل إلى سلة المهملات");
                reload();
            }
        });
    }

    private void shareSelected() {
        List<String> paths = new ArrayList<>(selected);
        if (!OpenWith.share(this, paths)) Ui.toast(this, "لا يوجد تطبيق للمشاركة");
    }

    private void starSelected() {
        for (String p : selected) Prefs.toggleFavourite(this, p);
        Ui.toast(this, "تم تحديث المفضلة");
        selected.clear();
        render();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        String target = data.getStringExtra(FolderPickerActivity.RESULT_PATH);
        if (target == null) return;
        final List<String> paths = new ArrayList<>(selected);
        selected.clear();
        renderSelectionBar();
        final boolean move = req == REQ_MOVE;
        TransferDialog d = TransferDialog.show(this, move ? "جارٍ النقل…" : "جارٍ النسخ…", new Runnable() {
            @Override public void run() { reload(); }
        });
        Transfer.Cancel c = Transfer.start(this, paths, target, move, d);
        d.attach(c);
    }

    @Override protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    @Override public void onClick(Item it, int position) { open(it); }

    @Override public void onLongClick(Item it, int position) { select(it); }

    @Override public boolean isSelected(String path) { return selected.contains(path); }
}
