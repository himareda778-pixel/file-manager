package com.ibrahim.malafaty;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
public class RtlProbe {
    @Test
    public void probe() {
        Activity a = org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup().get();
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        View one = new View(a); one.setLayoutParams(new LinearLayout.LayoutParams(100, 100));
        View two = new View(a); two.setLayoutParams(new LinearLayout.LayoutParams(200, 100));
        row.addView(one); row.addView(two);
        row.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY));
        row.layout(0, 0, 1000, 100);
        System.out.println("PROBE row dir=" + row.getLayoutDirection() + " child1.x=" + one.getLeft() + " child2.x=" + two.getLeft());

        LinearLayout inherit = new LinearLayout(a);
        inherit.setOrientation(LinearLayout.HORIZONTAL);
        View three = new View(a); three.setLayoutParams(new LinearLayout.LayoutParams(100, 100));
        inherit.addView(three);
        inherit.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY));
        inherit.layout(0, 0, 1000, 100);
        System.out.println("PROBE inherit dir=" + inherit.getLayoutDirection() + " child.x=" + three.getLeft());
    }
}
