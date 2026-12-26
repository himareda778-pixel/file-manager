package com.ibrahim.malafaty;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
public class DirTest {

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    @Test
    public void dumpDirection() {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1080, 2340);
        StringBuilder sb = new StringBuilder();
        walk(decor, 0, sb);
        System.out.println(sb);
    }

    private void walk(View v, int d, StringBuilder sb) {
        if (d > 6) return;
        String dir = v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? "RTL" : "LTR";
        sb.append("  ".repeat(d)).append(v.getClass().getSimpleName()).append(" dir=").append(dir)
          .append(" x=").append(v.getLeft()).append(" w=").append(v.getWidth());
        if (v instanceof android.widget.TextView) {
            CharSequence t = ((android.widget.TextView) v).getText();
            if (t.length() > 0) sb.append(" text=").append(t.length() > 14 ? t.subSequence(0, 14) : t);
        }
        sb.append("\n");
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), d + 1, sb);
        }
    }
}
