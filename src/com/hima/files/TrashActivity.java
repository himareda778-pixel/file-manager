package com.hima.files;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** The trash: restore, delete for good, or empty everything. */
public final class TrashActivity extends BaseActivity {

    private LinearLayout list;
    private TextView statusLine;

    @Override protected String screenTitle() { return "المهملات"; }
    @Override protected boolean wantsBack() { return true; }

    @Override protected View buildBody() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        list = Ui.column(this);
        col.addView(list);
        statusLine = Ui.note(this, "");
        col.addView(statusLine);
        render();
        return scroller(col);
    }

    private void render() {
        list.removeAllViews();
        List<Trash.Item> items = Trash.list(this);
        if (items.isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, "سلة المهملات فارغة", 15f, Themes.p.text, true));
            c.addView(Ui.note(this, "أي عنصر تحذفه سيُنقل إلى هنا، ويمكنك استعادته."));
            list.addView(c);
            statusLine.setText("الحالة: ٠ عنصر");
            return;
        }
        SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy HH:mm", new Locale("ar"));
        for (final Trash.Item it : items) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.text(this, it.name, 14.5f, Themes.p.text, true));
            c.addView(Ui.note(this, (it.dir ? "مجلد" : ArabicNum.size(it.size)) + " · حُذف " + f.format(new Date(it.deletedAt))));
            c.addView(Ui.note(this, "الأصل: " + Fs.displayPath(it.originalPath)));
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 8), 0, 0);
            row.addView(Ui.button(this, "استعادة", true, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String err = Trash.restore(TrashActivity.this, it);
                    if (err != null) Ui.toast(TrashActivity.this, err);
                    else Ui.toast(TrashActivity.this, "تمت الاستعادة");
                    render();
                }
            }));
            row.addView(Ui.hgap(this, 8));
            row.addView(Ui.button(this, "احذف نهائي", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Sheet.confirm(TrashActivity.this, "حذف نهائي", "لن يعود الملف مرة أخرى.", "احذف", new Runnable() {
                        @Override public void run() {
                            Trash.purge(TrashActivity.this, it);
                            render();
                        }
                    });
                }
            }));
            c.addView(row);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 8);
            c.setLayoutParams(lp);
            list.addView(c);
        }
        list.addView(Ui.button(this, "إفراغ سلة المهملات", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sheet.confirm(TrashActivity.this, "إفراغ سلة المهملات", "كل ما داخل سلة المهملات سيُحذف نهائيًا.", "إفراغ", new Runnable() {
                    @Override public void run() {
                        Trash.emptyAll(TrashActivity.this);
                        render();
                    }
                });
            }
        }));
        statusLine.setText("الحالة: " + ArabicNum.digits(Integer.toString(items.size())) + " عنصر");
    }
}
