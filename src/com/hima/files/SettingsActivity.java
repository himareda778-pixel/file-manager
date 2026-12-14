package com.hima.files;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;

/**
 * Settings: text size, reduced motion, default layout. Every control here has a single apply path
 * and its current value is printed next to it, so no switch is decorative.
 */
public final class SettingsActivity extends BaseActivity {

    private LinearLayout col;

    @Override protected String screenTitle() { return "الإعدادات"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected View buildBody() {
        col = Ui.column(this);
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        fill();
        return scroller(col);
    }

    private void fill() {
        col.removeAllViews();
        col.addView(Ui.section(this, "حجم الخط"));
        LinearLayout sizes = Ui.row(this);
        final float[] options = {1f, 1.18f, 1.35f, 1.5f};
        String[] labels = {"عادي", "كبير", "أكبر", "الأكبر"};
        float current = Prefs.fontScale(this);
        for (int i = 0; i < options.length; i++) {
            final float v = options[i];
            boolean selected = Math.abs(current - v) < 0.01f;
            TextView chip = Ui.chip(this, labels[i], selected, new View.OnClickListener() {
                @Override public void onClick(View view) {
                    Prefs.setFontScale(SettingsActivity.this, v);
                    Ui.refit(root);
                    fill();
                    Ui.refit(root);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            chip.setLayoutParams(lp);
            sizes.addView(chip);
        }
        col.addView(sizes);
        col.addView(Ui.note(this, "الحالي: " + ArabicNum.percent((current - 1f) / 0.5f) + " زيادة فوق مقاس النظام. يُطبَّق على كل العناصر، حتى الأزرار والشرائح."));

        col.addView(Ui.section(this, "الحركة"));
        col.addView(toggle("تقليل الحركة", Prefs.reduceMotion(this), new Runnable() {
            @Override public void run() {
                Prefs.setReduceMotion(SettingsActivity.this, !Prefs.reduceMotion(SettingsActivity.this));
                recreate();
            }
        }));
        col.addView(Ui.note(this, "عند تشغيله تتوقف خلفية الموجات ولا توجد حركة للقائمة."));

        col.addView(Ui.section(this, "طريقة العرض الافتراضية"));
        LinearLayout modes = Ui.row(this);
        final String[] modeIds = {"list", "small", "large"};
        String[] modeLabels = {"قائمة", "مربعات صغيرة", "مربعات كبيرة"};
        String cur = Prefs.viewMode(this);
        for (int i = 0; i < modeIds.length; i++) {
            final String id = modeIds[i];
            TextView chip = Ui.chip(this, modeLabels[i], cur.equals(id), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.setViewMode(SettingsActivity.this, id);
                    fill();
                    Ui.refit(root);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            chip.setLayoutParams(lp);
            modes.addView(chip);
        }
        col.addView(modes);

        col.addView(Ui.section(this, "معلومات"));
        col.addView(link("حالة التطبيق والاختبار الذاتي", new Runnable() {
            @Override public void run() { startActivity(new Intent(SettingsActivity.this, StatusActivity.class)); }
        }));
        col.addView(link("الثيمات", new Runnable() {
            @Override public void run() { startActivity(new Intent(SettingsActivity.this, ThemesActivity.class)); }
        }));
        col.addView(link("عن التطبيق", new Runnable() {
            @Override public void run() { startActivity(new Intent(SettingsActivity.this, AboutActivity.class)); }
        }));
        col.addView(Ui.gap(this, 12));
        col.addView(Ui.note(this, "المحفوظ حاليًا: " + Prefs.human(this)));
    }

    private View toggle(String label, boolean on, final Runnable flip) {
        LinearLayout row = Ui.row(this);
        int p = Ui.dp(this, 12);
        row.setPadding(p, p, p, p);
        row.setBackground(Ui.round(this, Themes.p.card, 14f, Themes.line, 1f));
        row.addView(Ui.text(this, label, 15f, Themes.p.text, false));
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView state = Ui.text(this, on ? "مفتوح" : "مقفول", 13f, on ? Themes.p.accent : Themes.p.dim, true);
        row.addView(state);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { flip.run(); }
        });
        return row;
    }

    private View link(String label, final Runnable action) {
        LinearLayout row = Ui.row(this);
        int p = Ui.dp(this, 12);
        row.setPadding(p, p, p, p);
        row.setBackground(Ui.rowBg(this, false));
        row.addView(Ui.text(this, label, 15f, Themes.p.text, false));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return row;
    }
}
