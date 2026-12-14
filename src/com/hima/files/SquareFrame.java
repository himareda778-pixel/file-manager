package com.hima.files;

import android.content.Context;
import android.widget.FrameLayout;

/** A FrameLayout that is always as tall as it is wide: the square tiles he asked for. */
public final class SquareFrame extends FrameLayout {
    public SquareFrame(Context c) { super(c); }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        super.onMeasure(wSpec, wSpec);
        int w = getMeasuredWidth();
        setMeasuredDimension(w, w);
    }
}
