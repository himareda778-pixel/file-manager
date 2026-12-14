package com.hima.files;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.List;

/**
 * The motion the old build had, kept in one place: screens fade and rise in, tiles arrive one after
 * another, and a pressed tile shrinks slightly. Every entry point checks "reduce motion" first, so
 * the setting really stops all of it (that toggle did nothing in 1.4.1).
 */
public final class Anim {

    private Anim() {}

    public static void enter(Context c, View v) {
        if (v == null || Prefs.reduceMotion(c)) return;
        v.setAlpha(0f);
        v.setTranslationY(Ui.dp(c, 14));
        v.animate().alpha(1f).translationY(0f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    /** Tiles arrive in order, 40 ms apart, like the old home screen. */
    public static void stagger(Context c, List<View> views) {
        if (views == null) return;
        boolean calm = Prefs.reduceMotion(c);
        for (int i = 0; i < views.size(); i++) {
            View v = views.get(i);
            if (v == null) continue;
            if (calm) { v.setAlpha(1f); v.setTranslationY(0f); continue; }
            v.setAlpha(0f);
            v.setTranslationY(Ui.dp(c, 18));
            v.animate().alpha(1f).translationY(0f).setDuration(260).setStartDelay(40L * i)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    /** Press feedback for tiles and cards. */
    public static void press(final Context c, final View v) {
        if (v == null) return;
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent e) {
                if (Prefs.reduceMotion(c)) return false;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }
}
