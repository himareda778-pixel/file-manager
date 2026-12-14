package com.hima.files;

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

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gallery and library tabs: images, video, audio, documents, downloads. Read through MediaStore, with
 * the All / phone / memory-card filter he asked for, and the count cap stated on screen instead of a
 * silently partial list.
 */
public final class MediaActivity extends BaseActivity implements EntryAdapter.Host {

    public static final String EXTRA_KIND = "kind";

    private String kind;
    private String filter = "all";
    private EntryAdapter adapter;
    private LinearLayout host;
    private TextView statusLine;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private MediaIndex.Result result;

    @Override protected String screenTitle() {
        String k = getIntent().getStringExtra(EXTRA_KIND);
        if ("image".equals(k)) return "الصور";
        if ("video".equals(k)) return "الفيديو";
        if ("audio".equals(k)) return "الصوتيات";
        if ("document".equals(k)) return "المستندات";
        if ("download".equals(k)) return "التنزيلات";
        return "المكتبة";
    }

    @Override protected boolean wantsBack() { return true; }

    @Override protected void onCreate(android.os.Bundle b) {
        kind = getIntent().getStringExtra(EXTRA_KIND);
        if (kind == null) kind = "image";
        super.onCreate(b);
    }

    @Override protected View buildBody() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        LinearLayout chips = Ui.row(this);
        chips.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        chips.addView(filterChip("الكل", "all"));
        chips.addView(Ui.hgap(this, 6));
        chips.addView(filterChip("ذاكرة الهاتف", "primary"));
        chips.addView(Ui.hgap(this, 6));
        chips.addView(filterChip("بطاقة الذاكرة", "card"));
        col.addView(chips);
        host = Ui.column(this);
        col.addView(host, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        statusLine = Ui.note(this, "");
        col.addView(statusLine);
        load();
        return col;
    }

    private View filterChip(String label, final String value) {
        return Ui.chip(this, label, filter.equals(value), new View.OnClickListener() {
            @Override public void onClick(View v) {
                filter = value;
                swapBody(buildBody());
                Ui.refit(root);
            }
        });
    }

    private void load() {
        statusLine.setText("جارٍ القراءة من مكتبة أندرويد…");
        final Volumes.V card = Volumes.card(this);
        if ("card".equals(filter) && card == null) {
            host.removeAllViews();
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, "لا توجد بطاقة ذاكرة", 14f, Themes.p.text, true));
            c.addView(Ui.note(this, "لا يرى أندرويد بطاقة ذاكرة متصلة الآن."));
            host.addView(c);
            statusLine.setText("الحالة: لا توجد بطاقة");
            return;
        }
        io.execute(new Runnable() {
            @Override public void run() {
                final MediaIndex.Result r = MediaIndex.query(MediaActivity.this, kind, null);
                ui.post(new Runnable() {
                    @Override public void run() {
                        result = r;
                        render();
                    }
                });
            }
        });
    }

    private void render() {
        host.removeAllViews();
        if (result == null) return;
        if (result.error != null) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, "المكتبة غير متاحة", 14f, Ui.RED, true));
            c.addView(Ui.note(this, result.error));
            host.addView(c);
            statusLine.setText("الحالة: غير متاحة");
            return;
        }
        Volumes.V primary = Volumes.primary(this);
        Volumes.V card = Volumes.card(this);
        String volumePath = null;
        if ("primary".equals(filter)) volumePath = primary.path;
        else if ("card".equals(filter) && card != null) volumePath = card.path;

        List<MediaIndex.Item> items = result.items;
        if (volumePath != null) {
            List<MediaIndex.Item> filtered = new java.util.ArrayList<>();
            for (MediaIndex.Item m : items) if (m.path.startsWith(volumePath + "/")) filtered.add(m);
            items = filtered;
        }
        boolean grid = "image".equals(kind) || "video".equals(kind);
        adapter = new EntryAdapter(this, this, grid ? "large" : "list");
        adapter.setItems(Item.ofMedia(items));
        if (grid) {
            GridView gv = new GridView(this);
            gv.setNumColumns(3);
            gv.setHorizontalSpacing(Ui.dp(this, 4));
            gv.setVerticalSpacing(Ui.dp(this, 4));
            gv.setAdapter(adapter);
            gv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { open(adapter.items().get(pos)); }
            });
            host.addView(gv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            ListView lv = new ListView(this);
            lv.setDivider(null);
            lv.setAdapter(adapter);
            lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { open(adapter.items().get(pos)); }
            });
            host.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (items.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, "لا توجد عناصر هنا", 14f, Themes.p.text, true));
            c.addView(Ui.note(this, "المكتبة متاحة، لكن لا توجد عناصر من هذا النوع في التصفية الحالية."));
            host.addView(c);
        }
        String status = "الحالة: متاحة · " + ArabicNum.digits(Integer.toString(items.size())) + " عنصر";
        if (result.truncated) status += " · المكتبة أكبر من ذلك، ويُعرض أول " + ArabicNum.digits(Integer.toString(MediaIndex.CAP));
        statusLine.setText(status + " · المصدر: مكتبة أندرويد (MediaStore)");
    }

    private void open(Item it) {
        if (!OpenWith.open(this, it.path())) Ui.toast(this, "لا يوجد تطبيق يفتح هذا النوع");
    }

    @Override protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    @Override public void onClick(Item it, int position) { open(it); }
    @Override public void onLongClick(Item it, int position) { open(it); }
    @Override public boolean isSelected(String path) { return false; }
}
