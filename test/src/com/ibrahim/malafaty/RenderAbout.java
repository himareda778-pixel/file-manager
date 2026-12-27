package com.ibrahim.malafaty;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.FileOutputStream;

/** Renders the About screen so it can be looked at, not only asserted. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RenderAbout {

    @Test
    public void render() throws Exception {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        for (String mode : new String[]{"dark", "light"}) {
            Prefs.setNightMode(RuntimeEnvironment.getApplication(), mode);
            Activity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
            for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
            View root = a.getWindow().getDecorView();
            int w = 1080, h = 1400;
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            // the whole page, not just what fits on one screen
            android.widget.ScrollView sv = find(root);
            if (sv != null && sv.getChildAt(0) != null) {
                View page = sv.getChildAt(0);
                page.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                h = Math.max(h, page.getMeasuredHeight());
                page.layout(0, 0, w, page.getMeasuredHeight());
                root = page;
            }
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(b);
            // paint the screen background first: the app draws it behind the page, so a picture of
            // the page alone says nothing about whether the text is readable on it
            View bgView = findBackground(a.getWindow().getDecorView());
            if (bgView != null) {
                bgView.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                bgView.layout(0, 0, w, h);
                bgView.draw(canvas);
            }
            root.draw(canvas);
            FileOutputStream out = new FileOutputStream("/workspace/malafaty/shots/about_" + mode + ".png");
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            a.finish();
        }
        System.out.println("RENDERED about");
    }

    private View findBackground(View v) {
        if (v.getClass().getSimpleName().equals("BackgroundView")) return v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findBackground(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private android.widget.ScrollView find(View v) {
        if (v instanceof android.widget.ScrollView) return (android.widget.ScrollView) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.widget.ScrollView s = find(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }
}
