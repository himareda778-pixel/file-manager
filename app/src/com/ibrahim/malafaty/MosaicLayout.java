package com.ibrahim.malafaty;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/** Fixed-span mosaic used for the home tiles. */
public class MosaicLayout extends ViewGroup {

    private static class Spec {
        View v; int col, row, cs, rs;
    }

    private final List<Spec> specs = new ArrayList<>();
    private int gap, rowHeight;
    private final int cols = 4;
    private int rows = 1;

    public MosaicLayout(Context c, int gapPx, int rowHeightPx) {
        super(c);
        gap = gapPx;
        rowHeight = rowHeightPx;
        setLayoutDirection(Ui.dir());
    }

    public void add(View v, int col, int row, int colSpan, int rowSpan) {
        Spec s = new Spec();
        s.v = v; s.col = col; s.row = row; s.cs = colSpan; s.rs = rowSpan;
        specs.add(s);
        rows = Math.max(rows, row + rowSpan);
        addView(v);
    }

    private int cellW(int width) {
        return (width - gap * (cols - 1)) / cols;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int width = MeasureSpec.getSize(wSpec);
        int cw = cellW(width);
        for (Spec s : specs) {
            int w = cw * s.cs + gap * (s.cs - 1);
            int h = rowHeight * s.rs + gap * (s.rs - 1);
            s.v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        }
        int height = rows * rowHeight + gap * (rows - 1);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = r - l;
        int cw = cellW(width);
        boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        for (Spec s : specs) {
            int w = cw * s.cs + gap * (s.cs - 1);
            int h = rowHeight * s.rs + gap * (s.rs - 1);
            int x = s.col * (cw + gap);
            if (rtl) x = width - x - w;
            int y = s.row * (rowHeight + gap);
            s.v.layout(x, y, x + w, y + h);
        }
    }
}
