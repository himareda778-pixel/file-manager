package com.hima.files;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Search by file or folder name, walking the volume on a background thread with hard limits. */
public final class SearchActivity extends BaseActivity implements EntryAdapter.Host {

    public static final String EXTRA_QUERY = "query";
    private static final int MAX_RESULTS = 400;
    private static final int MAX_DIRS = 20000;

    private EditText field;
    private EntryAdapter adapter;
    private ListView list;
    private TextView statusLine;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Override protected String screenTitle() { return "بحث"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected View buildBody() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);

        LinearLayout bar = Ui.row(this);
        bar.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        field = new EditText(this);
        field.setHint("اسم ملف أو مجلد");
        field.setSingleLine(true);
        field.setTextColor(Themes.p.text);
        field.setHintTextColor(Themes.p.dim);
        field.setBackground(Ui.round(this, Themes.p.card, 14f, Themes.line, 1f));
        int p = Ui.dp(this, 10);
        field.setPadding(p, p, p, p);
        field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.spPx(this, 15f));
        field.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String q0 = getIntent().getStringExtra(EXTRA_QUERY);
        if (q0 != null) field.setText(q0);
        bar.addView(field);
        bar.addView(Ui.hgap(this, 6));
        bar.addView(Ui.button(this, "ابحث", true, new View.OnClickListener() {
            @Override public void onClick(View v) { search(field.getText().toString()); }
        }));
        col.addView(bar);

        list = new ListView(this);
        list.setDivider(null);
        adapter = new EntryAdapter(this, this, "list");
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View v, int pos, long id) { open(adapter.items().get(pos)); }
        });
        col.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        statusLine = Ui.note(this, "اكتب الاسم ثم اضغط «بحث»");
        col.addView(statusLine);
        if (q0 != null && !q0.trim().isEmpty()) {
            field.post(new Runnable() { @Override public void run() { search(field.getText().toString()); } });
        }
        return col;
    }

    private void open(Item it) {
        if (it.dir()) {
            android.content.Intent i = new android.content.Intent(this, BrowseActivity.class);
            i.putExtra(BrowseActivity.EXTRA_PATH, it.path());
            startActivity(i);
        } else {
            OpenWith.open(this, it.path());
        }
    }

    private void search(String query) {
        final String q = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        if (q.isEmpty()) { statusLine.setText("اكتب الاسم أولًا"); return; }
        if (running.getAndSet(true)) return;
        statusLine.setText("جارٍ البحث…");
        final Volumes.V primary = Volumes.primary(this);
        io.execute(new Runnable() {
            @Override public void run() {
                final List<Fs.Entry> found = new ArrayList<>();
                int[] dirs = {0};
                walk(new File(primary.path), q, found, dirs, 0);
                ui.post(new Runnable() {
                    @Override public void run() {
                        running.set(false);
                        adapter.setItems(Item.ofEntries(found));
                        statusLine.setText("نتيجة: " + ArabicNum.digits(Integer.toString(found.size()))
                                + (found.size() >= MAX_RESULTS ? " (حد أقصى، ضيّق نطاق البحث)" : "")
                                + " · تم فحص " + ArabicNum.digits(Integer.toString(dirs[0])) + " مجلد");
                    }
                });
            }
        });
    }

    private void walk(File dir, String q, List<Fs.Entry> out, int[] dirs, int depth) {
        if (out.size() >= MAX_RESULTS || dirs[0] >= MAX_DIRS || depth > 24) return;
        dirs[0]++;
        File[] kids;
        try { kids = dir.listFiles(); } catch (Throwable t) { return; }
        if (kids == null) return;
        for (File f : kids) {
            if (out.size() >= MAX_RESULTS) return;
            String name = f.getName();
            if (name.startsWith(".")) continue;
            if (name.toLowerCase(java.util.Locale.ROOT).contains(q)) out.add(new Fs.Entry(f));
            if (f.isDirectory() && !name.equals("Android")) walk(f, q, out, dirs, depth + 1);
        }
    }

    @Override protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    @Override public void onClick(Item it, int position) { open(it); }
    @Override public void onLongClick(Item it, int position) { open(it); }
    @Override public boolean isSelected(String path) { return false; }
}
