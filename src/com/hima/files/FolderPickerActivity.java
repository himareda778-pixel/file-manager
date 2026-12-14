package com.hima.files;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/** Pick the folder to copy or move into. Browsing only; nothing is written here. */
public final class FolderPickerActivity extends BaseActivity {

    public static final String EXTRA_START = "start";
    public static final String RESULT_PATH = "picked_path";

    private String dir;
    private LinearLayout list;

    @Override protected String screenTitle() { return "اختر المجلد"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected void onCreate(Bundle b) {
        dir = getIntent().getStringExtra(EXTRA_START);
        if (dir == null) dir = Volumes.primary(this).path;
        super.onCreate(b);
    }

    @Override protected View buildBody() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        list = Ui.column(this);
        col.addView(list);
        render();
        return scroller(col);
    }

    private void render() {
        list.removeAllViews();
        setTitleText(Fs.displayPath(dir));
        LinearLayout here = Ui.row(this);
        here.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        here.setBackground(Ui.round(this, Themes.p.accent, 14f));
        TextView t = Ui.text(this, "نسخ إلى هنا", 15f, Ui.bestOn(Themes.p.accent), true);
        here.addView(t);
        here.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent out = new Intent();
                out.putExtra(RESULT_PATH, dir);
                setResult(Activity.RESULT_OK, out);
                finish();
            }
        });
        list.addView(here);
        list.addView(Ui.gap(this, 8));

        String up = Fs.parent(dir);
        if (up != null) {
            list.addView(folderRow(".. (أعلى)", up));
        }
        Fs.Listing listing = Fs.list(this, dir, false);
        if (!listing.accessible) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, "هذا المجلد غير متاح", 14f, Ui.RED, true));
            c.addView(Ui.note(this, listing.reason == null ? "السبب غير معروف" : listing.reason));
            list.addView(c);
            return;
        }
        for (Fs.Entry e : listing.entries) {
            if (e.dir) list.addView(folderRow(e.name, e.path));
        }
    }

    private View folderRow(String label, final String path) {
        LinearLayout row = Ui.row(this);
        int p = Ui.dp(this, 10);
        row.setPadding(p, p, p, p);
        row.setBackground(Ui.rowBg(this, false));
        row.addView(Ui.icon(this, R.drawable.ic_folder, 22, Themes.p.accent));
        row.addView(Ui.hgap(this, 10));
        row.addView(Ui.text(this, label, 14f, Themes.p.text, false));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dir = path; render(); }
        });
        return row;
    }
}
