package com.hima.files;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;

import java.util.Locale;

/**
 * The one place a copy or move is shown: item counter, progress, speed, ETA, cancel, then a result
 * that says exactly what happened per item. No silent failure.
 */
public final class TransferDialog extends Dialog implements Transfer.Listener {

    private final ProgressBar bar;
    private final TextView line1, line2, line3;
    private final TextView cancel;
    private Transfer.Cancel token;
    private final Runnable onDone;
    private final Activity activity;

    public static TransferDialog show(Activity a, String title, Runnable onDone) {
        TransferDialog d = new TransferDialog(a, title, onDone);
        d.show();
        return d;
    }

    private TransferDialog(Activity a, String title, Runnable onDone) {
        super(a);
        this.activity = a;
        this.onDone = onDone;
        LinearLayout box = Ui.column(a);
        box.setBackground(Ui.round(a, Themes.p.card, 20f, Themes.line, 1f));
        int p = Ui.dp(a, 18);
        box.setPadding(p, p, p, p);
        box.addView(Ui.text(a, title, 16f, Themes.p.text, true));
        box.addView(Ui.gap(a, 10));
        line1 = Ui.text(a, "جارٍ البدء…", 13f, Themes.p.dim, false);
        box.addView(line1);
        box.addView(Ui.gap(a, 8));
        bar = Ui.progress(a, Themes.p.accent);
        box.addView(bar);
        box.addView(Ui.gap(a, 8));
        line2 = Ui.text(a, "", 12f, Themes.p.dim, false);
        box.addView(line2);
        line3 = Ui.text(a, "", 12f, Themes.p.dim, false);
        box.addView(line3);
        box.addView(Ui.gap(a, 12));
        cancel = Ui.button(a, "إلغاء", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (token != null) token.cancel();
                cancel.setEnabled(false);
                line3.setText("جارٍ الإلغاء…");
            }
        });
        box.addView(cancel);
        setContentView(box);
        if (getWindow() != null) {
            getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        setCancelable(false);
    }

    public void attach(Transfer.Cancel c) { this.token = c; }

    @Override public void onProgress(Transfer.Progress p) {
        if (p.total > 0) bar.setProgress(Math.round(1000f * p.bytesDone / Math.max(1, p.bytesTotal)));
        line1.setText("ملف " + ArabicNum.digits(p.index + " / " + p.total) + " — " + p.current);
        line2.setText(ArabicNum.size(p.bytesDone) + " من " + ArabicNum.size(p.bytesTotal));
        if (p.speedBps > 0) {
            String eta = p.etaMs > 0 ? ArabicNum.digits(String.format(Locale.US, "%d", Math.max(1, p.etaMs / 1000))) + " ثانية" : "—";
            line3.setText("السرعة " + ArabicNum.size(p.speedBps) + "/ث · الباقي " + eta);
        }
    }

    @Override public void onFinished(Transfer.Report r) {
        dismiss();
        StringBuilder sb = new StringBuilder();
        sb.append("تم: ").append(ArabicNum.digits(Integer.toString(r.ok)));
        if (r.failed > 0) sb.append(" · فشل: ").append(ArabicNum.digits(Integer.toString(r.failed)));
        if (r.cancelled) sb.append(" · أُلغي");
        if (r.verified > 0) sb.append(" · تم التحقق من ").append(ArabicNum.digits(Integer.toString(r.verified)));
        if (!r.problems.isEmpty()) sb.append("\n").append(r.problems.get(0));
        Ui.toast(activity, sb.toString());
        if (onDone != null) onDone.run();
    }
}
