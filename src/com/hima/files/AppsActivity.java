package com.hima.files;

import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Installed apps and how much space each one takes, with the permission state shown honestly. */
public final class AppsActivity extends BaseActivity {

    private LinearLayout host;
    private TextView statusLine;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected String screenTitle() { return "التطبيقات"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected View buildBody() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        if (!Access.usageAccess(this)) {
            LinearLayout c = Ui.card(this);
            c.setBackground(Ui.round(this, Themes.soft(Ui.AMBER), 18f, Ui.AMBER, 1f));
            c.addView(Ui.text(this, "أحجام التطبيقات غير متاحة", 14.5f, Ui.AMBER, true));
            c.addView(Ui.note(this, "يحتاج أندرويد إلى صلاحية «الوصول إلى الاستخدام» لعرض حجم كل تطبيق. الحالة: مرفوض"));
            c.addView(Ui.gap(this, 8));
            c.addView(Ui.button(this, "افتح إعدادات الصلاحية", true, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { startActivity(Access.usageAccessIntent()); }
                    catch (Throwable t) { AppLog.fail(AppsActivity.this, "open usage settings", t); }
                }
            }));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 8);
            col.addView(c, lp);
        }
        host = Ui.column(this);
        col.addView(host, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        statusLine = Ui.note(this, "جارٍ قراءة التطبيقات…");
        col.addView(statusLine);
        load();
        return col;
    }

    private void load() {
        io.execute(new Runnable() {
            @Override public void run() {
                final List<Apps.App> apps = Apps.list(AppsActivity.this);
                ui.post(new Runnable() {
                    @Override public void run() { render(apps); }
                });
            }
        });
    }

    private void render(List<Apps.App> apps) {
        host.removeAllViews();
        ListView list = new ListView(this);
        list.setDivider(null);
        final List<Apps.App> data = apps;
        list.setAdapter(new android.widget.BaseAdapter() {
            @Override public int getCount() { return data.size(); }
            @Override public Object getItem(int i) { return data.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View convert, ViewGroup parent) {
                Apps.App a = data.get(i);
                LinearLayout row = Ui.row(AppsActivity.this);
                int p = Ui.dp(AppsActivity.this, 8);
                row.setPadding(p, p, p, p);
                android.widget.ImageView icon = new android.widget.ImageView(AppsActivity.this);
                int s = Ui.dp(AppsActivity.this, 34);
                icon.setLayoutParams(new LinearLayout.LayoutParams(s, s));
                if (a.icon != null) icon.setImageDrawable(a.icon);
                row.addView(icon);
                row.addView(Ui.hgap(AppsActivity.this, 10));
                LinearLayout texts = Ui.column(AppsActivity.this);
                texts.addView(Ui.text(AppsActivity.this, a.label, 14.5f, Themes.p.text, false));
                texts.addView(Ui.text(AppsActivity.this, a.sizeKnown ? ArabicNum.size(a.size) : "الحجم غير متاح",
                        11.5f, a.sizeKnown ? Themes.p.dim : Ui.AMBER, false));
                row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                return row;
            }
        });
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> p, View v, int pos, long id) {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + data.get(pos).pkg)));
                } catch (Throwable t) {
                    AppLog.fail(AppsActivity.this, "open app details", t);
                }
            }
        });
        host.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        long total = Apps.total(apps);
        statusLine.setText("الحالة: " + ArabicNum.digits(Integer.toString(apps.size())) + " تطبيق"
                + (Access.usageAccess(this) ? " · مجموع " + ArabicNum.size(total) : " · الأحجام غير متاحة")
                + " · المصدر: StorageStatsManager");
    }

    @Override protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }
}
