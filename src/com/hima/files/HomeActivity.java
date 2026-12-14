package com.hima.files;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;

import java.io.File;
import java.util.List;

/**
 * Home screen, built the way he described it on 2026-11-24 from a Samsung My Files screenshot:
 * a storage card that opens folder browsing, category shortcuts as full-colour square tiles in the
 * middle, the trash on its own button, and search along the bottom.
 */
public final class HomeActivity extends BaseActivity {

    private LinearLayout content;

    @Override protected String screenTitle() { return "ملفاتي"; }

    /** The app naming area carries his name, so the program itself credits him. */
    @Override protected String screenSubtitle() { return "Ibrahim Reda"; }

    @Override protected boolean wantsBack() { return false; }

    @Override protected View buildBody() {
        content = Ui.column(this);
        content.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 8));
        fill();
        buildSearchBar();
        return scroller(content);
    }

    private void fill() {
        content.removeAllViews();
        if (!Access.allFiles(this)) content.addView(accessCard());
        content.addView(Ui.section(this, "المساحة"));
        List<Volumes.V> vols = Volumes.list(this);
        for (Volumes.V v : vols) content.addView(storageCard(v));
        if (vols.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, "تعذّرت قراءة المساحة", 15f, Ui.RED, true));
            c.addView(Ui.note(this, "لا يعرض أندرويد أي مساحة قابلة للقراءة."));
            content.addView(c);
        }
        content.addView(Ui.section(this, "الأقسام"));
        content.addView(tileRows());
        content.addView(Ui.gap(this, 6));
        content.addView(toolsRow());
    }

    /** The permanent permission card: it never disappears, it changes state (defect 8). */
    private View accessCard() {
        LinearLayout c = Ui.card(this);
        c.setBackground(Ui.round(this, Themes.soft(Ui.RED), 18f, Ui.RED, 1f));
        c.addView(Ui.text(this, "محتاج صلاحية «كل الملفات»", 15f, Ui.RED, true));
        c.addView(Ui.note(this, "بدون هذه الصلاحية لا يستطيع التطبيق قراءة مجلداتك. الحالة: "
                + Access.state(Access.allFiles(this))));
        c.addView(Ui.gap(this, 8));
        c.addView(Ui.button(this, "افتح إعدادات الصلاحية", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(Access.allFilesIntent(HomeActivity.this));
                } catch (Throwable t) {
                    AppLog.fail(HomeActivity.this, "open all-files settings", t);
                    Ui.toast(HomeActivity.this, "تعذّر فتح الإعدادات");
                }
            }
        }));
        return c;
    }

    private View storageCard(final Volumes.V v) {
        LinearLayout c = Ui.card(this);
        LinearLayout top = Ui.row(this);
        top.addView(Ui.text(this, v.title(), 15f, Themes.p.text, true));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(Ui.text(this, v.measurable ? ArabicNum.capacity(v.advertisedBytes()) : "غير متاح",
                15f, Themes.p.accent, true));
        c.addView(top);
        c.addView(Ui.gap(this, 8));
        if (v.measurable) {
            android.widget.ProgressBar p = Ui.progress(this, Themes.p.accent);
            p.setProgress(Math.round(v.usedFraction() * 1000));
            c.addView(p);
            c.addView(Ui.gap(this, 6));
            LinearLayout row = Ui.row(this);
            row.addView(Ui.text(this, "المستخدم " + ArabicNum.capacity(v.usedBytes()), 12.5f, Themes.p.dim, false));
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            long free = Math.max(0, v.availableBytes());
            row.addView(Ui.text(this, "الفاضي " + ArabicNum.capacity(free), 12.5f, Themes.p.dim, false));
            c.addView(row);
            c.addView(Ui.note(this, "المصدر: StatFs في أندرويد — السعة المعلنة " + ArabicNum.capacity(v.advertisedBytes())
                    + " والمستخدم = المعلنة − الفاضي، كما في شاشة النظام."));
        } else {
            c.addView(Ui.note(this, "لا يعرض أندرويد أرقامًا لهذه الوحدة، لذلك نعرض «غير متاح» بدلًا من صفر."));
        }
        c.addView(Ui.gap(this, 8));
        c.addView(Ui.button(this, "افتح المجلدات", false, new View.OnClickListener() {
            @Override public void onClick(View view) {
                Intent i = new Intent(HomeActivity.this, BrowseActivity.class);
                i.putExtra(BrowseActivity.EXTRA_PATH, v.path);
                startActivity(i);
            }
        }));
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        c.setLayoutParams(lp);
        return c;
    }

    private View tileRows() {
        LinearLayout wrapper = Ui.column(this);
        String[][ ] tiles = {
                {"الصور", "image", "1"},
                {"الفيديو", "video", "2"},
                {"الصوتيات", "audio", "3"},
                {"المستندات", "document", "4"},
                {"التنزيلات", "download", "5"},
                {"التطبيقات", "apps", "6"},
                {"المهملات", "trash", "7"},
                {"المفضلة", "star", "8"},
                {"المكرر", "duplicates", "9"},
        };
        LinearLayout row = null;
        java.util.List<View> tileViews = new java.util.ArrayList<>();
        for (int i = 0; i < tiles.length; i++) {
            if (i % 3 == 0) {
                row = Ui.row(this);
                row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
                wrapper.addView(row);
            }
            View t = tile(tiles[i][0], tiles[i][1]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            t.setLayoutParams(lp);
            row.addView(t);
            tileViews.add(t);
        }
        Anim.stagger(this, tileViews);
        return wrapper;
    }

    private View tile(String label, final String kind) {
        SquareFrame box = new SquareFrame(this);
        int color = colorFor(kind);
        box.setBackground(Ui.round(this, color, 20f));
        box.addView(new ShineView(this, 20f), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout inner = Ui.column(this);
        inner.setGravity(Gravity.CENTER);
        inner.addView(Ui.icon(this, iconFor(kind), 30, Color.WHITE));
        inner.addView(Ui.gap(this, 6));
        TextView t = Ui.text(this, label, 13f, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        inner.addView(t);
        box.addView(inner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openTile(kind); }
        });
        box.setClickable(true);
        Anim.press(this, box);
        return box;
    }

    private int colorFor(String kind) {
        if ("image".equals(kind)) return Ui.PURPLE;
        if ("video".equals(kind)) return Ui.RED;
        if ("audio".equals(kind)) return Ui.GREEN;
        if ("document".equals(kind)) return Ui.BLUE;
        if ("download".equals(kind)) return Ui.AMBER;
        if ("apps".equals(kind)) return Ui.TEAL;
        if ("trash".equals(kind)) return Ui.PINK;
        if ("star".equals(kind)) return Color.parseColor("#CA8A04");
        return Color.parseColor("#475569");
    }

    private int iconFor(String kind) {
        if ("image".equals(kind)) return R.drawable.ic_image;
        if ("video".equals(kind)) return R.drawable.ic_video;
        if ("audio".equals(kind)) return R.drawable.ic_audio;
        if ("document".equals(kind)) return R.drawable.ic_doc;
        if ("download".equals(kind)) return R.drawable.ic_download;
        if ("apps".equals(kind)) return R.drawable.ic_apps;
        if ("trash".equals(kind)) return R.drawable.ic_trash;
        if ("star".equals(kind)) return R.drawable.ic_star;
        return R.drawable.ic_analysis;
    }

    private void openTile(String kind) {
        Intent i;
        if ("trash".equals(kind)) { i = new Intent(this, TrashActivity.class); }
        else if ("apps".equals(kind)) { i = new Intent(this, AppsActivity.class); }
        else if ("star".equals(kind)) { i = new Intent(this, FavouritesActivity.class); }
        else if ("duplicates".equals(kind)) { i = new Intent(this, DuplicatesActivity.class); }
        else {
            i = new Intent(this, MediaActivity.class);
            i.putExtra(MediaActivity.EXTRA_KIND, kind);
        }
        startActivity(i);
    }

    private View toolsRow() {
        LinearLayout row = Ui.row(this);
        row.addView(Ui.button(this, "بحث", false, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(HomeActivity.this, SearchActivity.class)); }
        }));
        row.addView(Ui.hgap(this, 8));
        row.addView(Ui.button(this, "تحديث الأرقام", false, new View.OnClickListener() {
            @Override public void onClick(View v) { fill(); Ui.refit(root); }
        }));
        return row;
    }

    /**
     * The scroll content reserves exactly the height of the bottom bar (plus a small gap) as padding,
     * measured after layout. Without it the last row of tiles can end up under the search bar when the
     * text size is large, which is a real overlap on a phone and was visible in the layout preview.
     */
    private void reserveSpaceForBottomBar() {
        if (content == null || bottom == null) return;
        final int h = bottom.getHeight();
        if (h <= 0) return;
        content.setPadding(content.getPaddingLeft(), content.getPaddingTop(), content.getPaddingRight(),
                h + Ui.dp(this, 20));
        content.requestLayout();
    }

    private void buildSearchBar() {
        bottom.removeAllViews();
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 12));
        final EditText q = new EditText(this);
        q.setHint("ابحث عن ملف أو مجلد");
        q.setHintTextColor(Themes.p.dim);
        q.setTextColor(Themes.p.text);
        q.setSingleLine(true);
        q.setBackground(Ui.round(this, Themes.p.card, 16f, Themes.line, 1f));
        int p = Ui.dp(this, 12);
        q.setPadding(p, p, p, p);
        q.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.spPx(this, 15f));
        q.setTypeface(Ui.Fonts.get(this, false));
        q.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(q);
        bar.addView(Ui.hgap(this, 8));
        TextView go = Ui.button(this, "بحث", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String text = q.getText().toString().trim();
                if (text.isEmpty()) { Ui.toast(HomeActivity.this, "اكتب اسم ملف أو مجلد"); return; }
                Intent i = new Intent(HomeActivity.this, SearchActivity.class);
                i.putExtra(SearchActivity.EXTRA_QUERY, text);
                startActivity(i);
            }
        });
        bar.addView(go);
        bottom.addView(bar);
        bottom.post(new Runnable() {
            @Override public void run() { reserveSpaceForBottomBar(); }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        // Permission state is read every time the screen comes back (defect 8: never read once).
        Themes.load(this);
        fill();
        Ui.refit(root);
        bottom.post(new Runnable() {
            @Override public void run() { reserveSpaceForBottomBar(); }
        });
    }
}
