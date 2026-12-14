package com.hima.files;

import android.content.pm.PackageManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;
import com.hima.files.core.StorageMath;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Status: the screen the checklist demands. Permissions with their real state, where each number
 * comes from, the last error, the last failed system call, and a self-test that actually calls the
 * APIs instead of only proving our own functions.
 */
public final class StatusActivity extends BaseActivity {

    private LinearLayout col;
    private LinearLayout testResults;

    @Override protected String screenTitle() { return "حالة التطبيق"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected View buildBody() {
        col = Ui.column(this);
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        fill();
        return scroller(col);
    }

    private void fill() {
        col.removeAllViews();
        col.addView(Ui.section(this, "الصلاحيات"));
        col.addView(permRow("كل الملفات", Access.allFiles(this), new Runnable() {
            @Override public void run() { startActivity(Access.allFilesIntent(StatusActivity.this)); }
        }));
        col.addView(permRow("قراءة الصور", Access.media(this, "image"), null));
        col.addView(permRow("قراءة الفيديو", Access.media(this, "video"), null));
        col.addView(permRow("قراءة الصوتيات", Access.media(this, "audio"), null));
        col.addView(permRow("الوصول للاستخدام (أحجام التطبيقات)", Access.usageAccess(this), new Runnable() {
            @Override public void run() { startActivity(Access.usageAccessIntent()); }
        }));

        col.addView(Ui.section(this, "المساحات"));
        for (Volumes.V v : Volumes.list(this)) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, v.title() + " — " + (v.measurable ? ArabicNum.capacity(v.advertisedBytes()) : "غير متاح"),
                    14f, Themes.p.text, true));
            c.addView(Ui.note(this, v.path));
            if (v.measurable) {
                c.addView(Ui.note(this, "المعلنة " + ArabicNum.capacity(v.advertisedBytes())
                        + " · المستخدم " + ArabicNum.capacity(v.usedBytes())
                        + " · الفاضي " + ArabicNum.capacity(v.availableBytes())));
                c.addView(Ui.note(this, "المصدر: StatFs — السعة الحقيقية " + ArabicNum.digits(String.format(java.util.Locale.US, "%.1f", StorageMath.toGib(v.totalBytes))) + " GiB"));
            }
            col.addView(c);
        }

        col.addView(Ui.section(this, "المهملات"));
        col.addView(Ui.note(this, Trash.describe(this)));

        col.addView(Ui.section(this, "الثيم والخط"));
        col.addView(Ui.note(this, Prefs.human(this)));

        col.addView(Ui.section(this, "آخر خطأ"));
        String last = AppLog.lastError(this);
        col.addView(Ui.note(this, last == null ? "لا توجد أخطاء مسجلة" : last));

        col.addView(Ui.section(this, "النظام"));
        col.addView(Ui.note(this, Access.androidVersion() + " · " + Access.device()));
        col.addView(Ui.note(this, "إصدار التطبيق: " + versionName()));

        col.addView(Ui.section(this, "الاختبار الذاتي"));
        testResults = Ui.column(this);
        col.addView(testResults);
        col.addView(Ui.button(this, "شغّل الاختبار", true, new View.OnClickListener() {
            @Override public void onClick(View v) { runSelfTest(); }
        }));
        col.addView(Ui.gap(this, 8));
        col.addView(Ui.button(this, "امسح سجل الأخطاء", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                AppLog.clear(StatusActivity.this);
                fill();
                Ui.refit(root);
            }
        }));
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            AppLog.fail(this, "PackageManager.getPackageInfo", t);
            return "غير معروف";
        }
    }

    private View permRow(String label, boolean granted, final Runnable fix) {
        LinearLayout row = Ui.row(this);
        int p = Ui.dp(this, 12);
        row.setPadding(p, p, p, p);
        row.setBackground(Ui.round(this, Themes.p.card, 14f, Themes.line, 1f));
        row.addView(Ui.text(this, label, 14f, Themes.p.text, false));
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        row.addView(Ui.text(this, Access.state(granted), 13f, granted ? Ui.GREEN : Ui.RED, true));
        if (!granted && fix != null) {
            row.addView(Ui.hgap(this, 8));
            row.addView(Ui.chip(this, "افتح", true, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { fix.run(); } catch (Throwable t) { AppLog.fail(StatusActivity.this, "open settings", t); }
                }
            }));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 6);
        row.setLayoutParams(lp);
        return row;
    }

    /**
     * Real calls against the platform, each with its own pass/fail line. They run off the main
     * thread because they touch MediaStore and the filesystem; the result is posted back.
     */
    private void runSelfTest() {
        testResults.removeAllViews();
        testResults.addView(Ui.note(this, "جارٍ التنفيذ…"));
        final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        final java.util.concurrent.ExecutorService io = java.util.concurrent.Executors.newSingleThreadExecutor();
        io.execute(new Runnable() {
            @Override public void run() {
                final List<String[]> rows = collectChecks();
                ui.post(new Runnable() {
                    @Override public void run() {
                        renderChecks(rows);
                        io.shutdown();
                    }
                });
            }
        });
    }

    private List<String[]> collectChecks() {
        List<String[]> rows = new ArrayList<>();
        rows.add(check("صلاحية كل الملفات", Access.allFiles(this),
                Access.allFiles(this) ? "ممنوحة" : "مرفوضة — ستظهر المجلدات بحالة «غير متاح»"));
        Volumes.V primary = Volumes.primary(this);
        rows.add(check("قراءة مساحة الهاتف", primary != null && primary.measurable,
                primary != null && primary.measurable
                        ? ArabicNum.capacity(primary.advertisedBytes()) + " / مستخدم " + ArabicNum.capacity(primary.usedBytes())
                        : "StatFs رجّع صفر"));
        Volumes.V card = Volumes.card(this);
        rows.add(check("بطاقة الذاكرة", true, card == null ? "لا توجد بطاقة متصلة (ليس خطأ)" : card.path));
        rows.add(check("الكتابة في المهملات", trashWritable(), "اختبار كتابة وحذف ملف مؤقت"));
        rows.add(check("حفظ الإعدادات", prefsRoundTrip(), "كتابة وقراءة قيمة تجريبية"));
        rows.add(check("الثيم مطبّق", Themes.p != null && Themes.p.accent != 0, Themes.p == null ? "لا يوجد ثيم" : Themes.p.nameAr));
        float base = 15f;
        float plain = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, base,
                getResources().getDisplayMetrics());
        float scaled = Ui.spPx(this, base);
        boolean scaleOk = Math.abs(scaled - plain * Prefs.fontScale(this)) < 0.5f;
        rows.add(check("حجم الخط متطبق", scaleOk, "مقاس ١٥ = " + Math.round(scaled) + "px × " + Prefs.fontScale(this)));
        MediaIndex.Result media = MediaIndex.query(this, "image", null);
        rows.add(check("قراءة مكتبة الصور", media.error == null,
                media.error == null ? ArabicNum.digits(Integer.toString(media.items.size())) + " صورة" : media.error));
        boolean provider = getPackageManager().resolveContentProvider(MfProvider.AUTHORITY, 0) != null;
        rows.add(check("مزوّد الملفات مسجّل", provider, provider ? "content://" + MfProvider.AUTHORITY : "غير موجود"));
        boolean player = resolvePlayer();
        rows.add(check("مشغل الفيديو مسجّل", player, player ? "PlayerActivity" : "لا يوجد intent filter"));
        return rows;
    }

    private void renderChecks(List<String[]> rows) {
        testResults.removeAllViews();
        for (String[] r : rows) {
            LinearLayout row = Ui.row(this);
            int p = Ui.dp(this, 10);
            row.setPadding(p, p, p, p);
            boolean ok = "1".equals(r[0]);
            row.setBackground(Ui.round(this, Themes.soft(ok ? Ui.GREEN : Ui.RED), 12f));
            row.addView(Ui.text(this, ok ? "\u2713" : "\u2715", 15f, ok ? Ui.GREEN : Ui.RED, true));
            row.addView(Ui.hgap(this, 8));
            LinearLayout texts = Ui.column(this);
            texts.addView(Ui.text(this, r[1], 13.5f, Themes.p.text, true));
            texts.addView(Ui.text(this, r[2], 11f, Themes.p.dim, false));
            row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 6);
            testResults.addView(row, lp);
        }
        Ui.refit(root);
    }

    private String[] check(String name, boolean ok, String detail) {
        return new String[]{ok ? "1" : "0", name, detail};
    }

    private boolean trashWritable() {
        try {
            File dir = Trash.trashDir(this, Volumes.primary(this).path);
            File probe = new File(dir, ".selftest");
            FileOutputStream out = new FileOutputStream(probe);
            out.write(new byte[]{1, 2, 3});
            out.close();
            boolean ok = probe.length() == 3;
            boolean deleted = probe.delete();
            return ok && deleted;
        } catch (Throwable t) {
            AppLog.fail(this, "self-test: trash writable", t);
            return false;
        }
    }

    private boolean prefsRoundTrip() {
        try {
            String marker = "selftest-" + System.currentTimeMillis();
            Prefs.setLastError(this, marker);
            boolean ok = marker.equals(Prefs.lastError(this));
            Prefs.setLastError(this, AppLog.lastFailedCall());
            return ok;
        } catch (Throwable t) {
            AppLog.fail(this, "self-test: prefs", t);
            return false;
        }
    }

    private boolean resolvePlayer() {
        try {
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_VIEW);
            i.setType("video/mp4");
            i.setPackage(getPackageName());
            return getPackageManager().resolveActivity(i, 0) != null;
        } catch (Throwable t) {
            AppLog.fail(this, "self-test: player", t);
            return false;
        }
    }
}
