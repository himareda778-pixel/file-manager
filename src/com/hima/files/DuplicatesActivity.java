package com.hima.files;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;
import com.hima.files.core.DupScan;
import com.hima.files.core.PathGuard;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Duplicate finder. The walk is bounded three ways (visited ids, depth, deadline) so the hang in the
 * old build cannot come back; the screen says when a limit was hit instead of pretending it finished.
 */
public final class DuplicatesActivity extends BaseActivity {

    private LinearLayout list;
    private TextView statusLine;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected String screenTitle() { return "الملفات المكررة"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected View buildBody() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        list = Ui.column(this);
        col.addView(list);
        statusLine = Ui.note(this, "جارٍ البحث…");
        col.addView(statusLine);
        scan();
        return scroller(col);
    }

    private void scan() {
        final Volumes.V v = Volumes.primary(this);
        io.execute(new Runnable() {
            @Override public void run() {
                final DupScan.Result r = DupScan.find(tree(), v.path, DupScan.Limits.defaults(), System.currentTimeMillis());
                ui.post(new Runnable() { @Override public void run() { render(r); } });
            }
        });
    }

    private DupScan.Tree tree() {
        return new DupScan.Tree() {
            @Override public String id(String path) { return PathGuard.canonical(path); }
            @Override public List<String> children(String path) {
                List<String> out = new ArrayList<>();
                File[] kids = new File(path).listFiles();
                if (kids == null) return out;
                for (File f : kids) {
                    if (f.getName().equals("Android")) continue;
                    out.add(f.getAbsolutePath());
                }
                return out;
            }
            @Override public boolean isDir(String path) { return new File(path).isDirectory(); }
            @Override public long size(String path) { return new File(path).length(); }
        };
    }

    private void render(final DupScan.Result r) {
        list.removeAllViews();
        if (r.groups.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, "لا توجد ملفات مكررة", 15f, Themes.p.text, true));
            c.addView(Ui.note(this, "تم فحص " + ArabicNum.digits(Integer.toString(r.files)) + " ملف."));
            list.addView(c);
        }
        for (final List<String> group : r.groups) {
            long size = new File(group.get(0)).length();
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, "مجموعة " + ArabicNum.digits(Integer.toString(group.size()))
                    + " ملف بنفس الحجم (" + ArabicNum.size(size) + ")", 14f, Themes.p.text, true));
            for (String p : group) c.addView(Ui.note(this, Fs.displayPath(p)));
            c.addView(Ui.gap(this, 8));
            c.addView(Ui.button(this, "احتفظ بالأول واحذف الباقي", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Sheet.confirm(DuplicatesActivity.this, "حذف المكرر",
                            "سيُنقل " + ArabicNum.digits(Integer.toString(group.size() - 1)) + " ملف إلى سلة المهملات.",
                            "انقل للمهملات", new Runnable() {
                                @Override public void run() {
                                    int moved = 0;
                                    for (int i = 1; i < group.size(); i++) {
                                        if (Trash.moveToTrash(DuplicatesActivity.this, group.get(i)) == null) moved++;
                                    }
                                    Ui.toast(DuplicatesActivity.this, "تم نقل " + ArabicNum.digits(Integer.toString(moved)));
                                    scan();
                                }
                            });
                }
            }));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 8);
            list.addView(c, lp);
        }
        String s = "الحالة: " + ArabicNum.digits(Integer.toString(r.groups.size())) + " مجموعة · "
                + ArabicNum.digits(Integer.toString(r.files)) + " ملف";
        if (r.truncated) s += " · تم الوصول إلى الحد الأقصى، والنتيجة جزئية";
        if (r.timedOut) s += " · انتهى الوقت المسموح، والنتيجة جزئية";
        statusLine.setText(s);
    }

    @Override protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }
}
