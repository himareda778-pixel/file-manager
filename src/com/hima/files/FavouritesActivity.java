package com.hima.files;

import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** The starred files and folders, kept as plain paths so they survive a restart. */
public final class FavouritesActivity extends BaseActivity implements EntryAdapter.Host {

    private EntryAdapter adapter;
    private TextView statusLine;

    @Override protected String screenTitle() { return "المفضلة"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected View buildBody() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        ListView list = new ListView(this);
        list.setDivider(null);
        adapter = new EntryAdapter(this, this, "list");
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View v, int pos, long id) { open(adapter.items().get(pos)); }
        });
        col.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        statusLine = Ui.note(this, "");
        col.addView(statusLine);
        load();
        return col;
    }

    private void load() {
        List<Fs.Entry> entries = new ArrayList<>();
        for (String p : Prefs.favourites(this)) {
            File f = new File(p);
            if (f.exists()) entries.add(new Fs.Entry(f));
        }
        adapter.setItems(Item.ofEntries(entries));
        statusLine.setText("الحالة: " + ArabicNum.digits(Integer.toString(entries.size())) + " عنصر في المفضلة");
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

    @Override public void onClick(Item it, int position) { open(it); }
    @Override public void onLongClick(Item it, int position) {
        Prefs.toggleFavourite(this, it.path());
        load();
        Ui.toast(this, "اتشالت من المفضلة");
    }
    @Override public boolean isSelected(String path) { return false; }
}
