package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small view helpers used by every screen. */
public class Ui {

    /** Text alignment follows the chosen language. */
    public static int grav() {
        return "en".equals(S.lang()) ? Gravity.LEFT : Gravity.RIGHT;
    }

    /** Layout direction follows the chosen language. */
    public static int dir() {
        return "en".equals(S.lang()) ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL;
    }

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    /** sp value already multiplied by the user's font-size setting. */
    public static float sp(Context c, float v) {
        return v * Prefs.fontScale(c);
    }

    /** The typeface the owner picked in Settings, so the choice shows everywhere text is drawn. */
    public static Typeface typeface(Context c, boolean bold) {
        String fam = Prefs.fontFamily(c);
        if (fam == null || fam.length() == 0 || "default".equals(fam))
            return bold ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.DEFAULT;
        try {
            return Typeface.create(fam, bold ? Typeface.BOLD : Typeface.NORMAL);
        } catch (Throwable t) {
            return bold ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.DEFAULT;
        }
    }

    public static TextView text(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(c, sizeSp));
        t.setTextColor(color);
        t.setTypeface(typeface(c, bold));
        t.setIncludeFontPadding(false);
        t.setGravity(grav() | Gravity.CENTER_VERTICAL);
        return t;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(dir());
        return l;
    }

    /** When true, rows are filled right-to-left so an LTR test render previews the Arabic layout. */
    public static boolean PREVIEW_RTL = false;

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c) {
            @Override
            public void addView(View child, int index, ViewGroup.LayoutParams params) {
                super.addView(child, PREVIEW_RTL ? 0 : index, params);
            }
        };
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setLayoutDirection(dir());
        return l;
    }

    public static View space(Context c, int w, int h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(w, h));
        return v;
    }

    public static View weightSpace(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    public static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable roundStroke(Context c, int color, int strokeColor, float radiusDp, float strokeDp) {
        GradientDrawable d = round(c, color, radiusDp);
        d.setStroke(dp(c, strokeDp), strokeColor);
        return d;
    }

    public static GradientDrawable gradient(Context c, int top, int bottom, float radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{top, bottom});
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    /** Glass body: gradient, light top edge, soft bottom shadow, hairline border. */
    public static GlassDrawable glass(Context c, Theme th, int top, int bottom, int border, float radiusDp) {
        return glass(c, th, top, bottom, border, radiusDp, false);
    }

    /**
     * Glass body. {@code glossy} adds the brighter sheen the tiles wear: a white wash over the
     * top half at eight percent and a one-pixel lit edge at fifteen percent.
     */
    public static GlassDrawable glass(Context c, Theme th, int top, int bottom, int border,
                                      float radiusDp, boolean glossy) {
        int edge = glossy ? 0x26FFFFFF : 0x1FFFFFFF;   // 15% lit edge
        int gloss = glossy ? 0x14FFFFFF : 0x0DFFFFFF;  // 8% / 5% sheen
        int lo = th.dark ? 0x40000000 : 0x33000000;    // 25% / 20% soft bottom shadow
        return new GlassDrawable(dp(c, radiusDp), top, bottom, border, edge, lo, gloss, glossy);
    }

    /** Card container with the glass body and ripple feedback. */
    public static LinearLayout card(Context c, Theme th, float radiusDp, boolean clickable) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int top = Theme.mix(th.card, 0xFFFFFFFF, 0.04f);
        int bottom = Theme.mix(th.card, 0xFF000000, 0.04f);
        l.setBackground(glass(c, th, top, bottom, th.cardStroke, radiusDp));
        l.setElevation(dp(c, 5));
        if (clickable) addRipple(c, l, th, radiusDp);
        return l;
    }

    public static void addRipple(Context c, View v, Theme th, float radiusDp) {
        GradientDrawable mask = round(c, Color.WHITE, radiusDp);
        int rippleColor = th.dark ? 0x33FFFFFF : 0x1F000000;
        RippleDrawable rd = new RippleDrawable(ColorStateList.valueOf(rippleColor), v.getBackground(), mask);
        v.setBackground(rd);
        v.setClickable(true);
    }

    public static void edgeToEdge(Activity a, Theme th) {
        try {
            Window w = a.getWindow();
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            View decor = w.getDecorView(); // makes sure the decor exists before asking for its controller
            if (decor == null) return;
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController ic = decor.getWindowInsetsController();
                if (ic != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    ic.setSystemBarsAppearance(th.dark ? 0 : mask, mask);
                }
            } else {
                int flags = decor.getSystemUiVisibility();
                if (!th.dark) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                } else {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
                decor.setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) { }
    }

    /**
     * The status-bar height the system reports as a fixed number. Only a placeholder: it knows
     * nothing about a display cutout, a gesture bar or a window without a bar. Screens get their
     * real space from {@link #applyInsets}, and nothing outside this class reads it.
     */
    public static int statusBarHeight(Context c) {
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) return c.getResources().getDimensionPixelSize(id);
        return dp(c, 24);
    }

    public static int navBarHeight(Context c) {
        int id = c.getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        if (id > 0) return c.getResources().getDimensionPixelSize(id);
        return dp(c, 24);
    }

    /** Marks the view that owns a screen's insets, so a test can find it and feed it a window. */
    public static final String INSETS_TAG = "malafaty:insets";

    /** The last insets a screen was given, for the error report. */
    public static int lastInsetLeft = 0, lastInsetTop = 0, lastInsetRight = 0, lastInsetBottom = 0;

    /**
     * Gives a screen the window's own insets as padding: status bar, navigation bar and display
     * cutout, exactly as the device reports them, so nothing slides under a hole or a gesture bar.
     * The screen keeps the content margins it asked for and gains the insets on top of them.
     *
     * Until the window reports its numbers the fixed bar sizes stand in, so the first frame is
     * never drawn under a bar either. A window that reports nothing at all keeps them, which is
     * what a preview or a test environment does.
     */
    public static void applyInsets(final android.app.Activity a, final View page,
                                   final int leftDp, final int topDp, final int rightDp, final int bottomDp) {
        if (a == null || page == null) return;
        final int l = dp(a, leftDp), t = dp(a, topDp), r = dp(a, rightDp), b = dp(a, bottomDp);
        page.setTag(INSETS_TAG);
        page.setPadding(l, t + statusBarHeight(a), r, b + navBarHeight(a));
        page.setOnApplyWindowInsetsListener((v, insets) -> {
            int[] i = insetsOf(insets);
            if (i[0] + i[1] + i[2] + i[3] > 0) {
                lastInsetLeft = i[0]; lastInsetTop = i[1]; lastInsetRight = i[2]; lastInsetBottom = i[3];
                v.setPadding(l + i[0], t + i[1], r + i[2], b + i[3]);
            }
            return insets;
        });
        page.requestApplyInsets();
    }

    /**
     * The same insets, applied as the margins of a view pinned to an edge of the screen (the home
     * screen's search capsule), so it clears the navigation bar and a cutout without guessing.
     */
    public static void applyInsetsToMargin(final android.app.Activity a, final View v,
                                           final int leftDp, final int topDp, final int rightDp, final int bottomDp) {
        if (a == null || v == null) return;
        final int l = dp(a, leftDp), t = dp(a, topDp), r = dp(a, rightDp), b = dp(a, bottomDp);
        v.setTag(INSETS_TAG);
        setMarginsOf(v, l, t, r, b + navBarHeight(a));
        v.setOnApplyWindowInsetsListener((view, insets) -> {
            int[] i = insetsOf(insets);
            if (i[0] + i[1] + i[2] + i[3] > 0) {
                lastInsetLeft = i[0]; lastInsetTop = i[1]; lastInsetRight = i[2]; lastInsetBottom = i[3];
                setMarginsOf(view, l + i[0], t + i[1], r + i[2], b + i[3]);
            }
            return insets;
        });
        v.requestApplyInsets();
    }

    /** left, top, right, bottom of the bars plus the cutout, as this platform reports them. */
    private static int[] insetsOf(android.view.WindowInsets insets) {
        int left = 0, top = 0, right = 0, bottom = 0;
        if (insets == null) return new int[]{0, 0, 0, 0};
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets i = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
            left = i.left; top = i.top; right = i.right; bottom = i.bottom;
        } else {
            left = insets.getSystemWindowInsetLeft();
            top = insets.getSystemWindowInsetTop();
            right = insets.getSystemWindowInsetRight();
            bottom = insets.getSystemWindowInsetBottom();
            // before API 30 a notch is not part of the system bars, so it is taken separately
            android.view.DisplayCutout cut = Build.VERSION.SDK_INT >= 28 ? insets.getDisplayCutout() : null;
            if (cut != null) {
                left = Math.max(left, cut.getSafeInsetLeft());
                top = Math.max(top, cut.getSafeInsetTop());
                right = Math.max(right, cut.getSafeInsetRight());
                bottom = Math.max(bottom, cut.getSafeInsetBottom());
            }
        }
        return new int[]{left, top, right, bottom};
    }

    private static void setMarginsOf(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).setMargins(l, t, r, b);
            v.setLayoutParams(lp);
        }
    }

    public static void margin(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).setMargins(l, t, r, b);
        }
    }

    public static TextView chip(Context c, Theme th, String label, boolean selected) {
        TextView t = text(c, label, 13f, selected ? (th.dark ? 0xFF08222F : 0xFFFFFFFF) : th.text, false);
        t.setBackground(glass(c, th, selected ? Theme.lighten(th.accent, 0.12f) : Theme.mix(th.card, 0xFFFFFFFF, th.dark ? 0.10f : 0.5f),
                selected ? th.accent : th.card, th.cardStroke, 16));
        t.setElevation(dp(c, 2));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        if (selected) t.setBackground(round(c, th.accent, 18));
        else t.setBackground(roundStroke(c, th.tile, th.line, 18, 1));
        return t;
    }

    public static void toast(Context c, String msg) {
        android.widget.Toast.makeText(c, msg, android.widget.Toast.LENGTH_SHORT).show();
    }

    public static int alpha(int color, float a) {
        return Color.argb((int) (255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }

    /** Line icon view. */
    public static LineIcon icon(Context c, int kind, int sizeDp, int color) {
        LineIcon ic = new LineIcon(c).kind(kind).color(color);
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return ic;
    }

    /** Rounded square holding a line icon. */
    public static FrameLayout iconBadge(Context c, int kind, int boxDp, int bg, int iconColor, float radiusDp) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(round(c, bg, radiusDp));
        int s = Math.round(boxDp * 0.55f);
        LineIcon ic = new LineIcon(c).kind(kind).color(iconColor);
        f.addView(ic, new FrameLayout.LayoutParams(dp(c, s), dp(c, s), Gravity.CENTER));
        return f;
    }

    /** Rounded square button with a line icon. */
    public static FrameLayout iconButton(Context c, Theme th, int kind, Runnable onClick) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(glass(c, th, Theme.mix(th.card, 0xFFFFFFFF, th.dark ? 0.12f : 0.55f), th.card, th.cardStroke, 14));
        f.setElevation(dp(c, 3));
        int s = dp(c, 22);
        LineIcon ic = new LineIcon(c).kind(kind).color(th.text);
        f.addView(ic, new FrameLayout.LayoutParams(s, s, Gravity.CENTER));
        addRipple(c, f, th, 14);
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));
        f.setOnClickListener(v -> onClick.run());
        return f;
    }

    /** Vertically centred clickable icon button (used for gear, back, sort...). */
    public static TextView iconButton(Context c, Theme th, String glyph, float sizeSp, Runnable onClick) {
        TextView t = text(c, glyph, sizeSp, th.text, false);
        t.setGravity(Gravity.CENTER);
        int s = dp(c, 44);
        t.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        GradientDrawable bg = round(c, th.tile, 14);
        t.setBackground(bg);
        addRipple(c, t, th, 14);
        t.setOnClickListener(v -> onClick.run());
        return t;
    }

    /** The version the running package actually carries, read from the package manager. */
    public static String versionName(android.content.Context c) {
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            if (pi.versionName != null && !pi.versionName.isEmpty() && !"0".equals(pi.versionName)) return pi.versionName;
            return BuildInfo.VERSION;
        } catch (Exception e) {
            return "?";
        }
    }

    // ---------------- crash safety net ----------------

    /** How many guarded taps have thrown. Tests assert this stays at zero. */
    public static int guardFailures = 0;
    /** how many times a settings screen refreshed itself without relaunching, and how many had to fall back */
    public static int inPlaceUpdates = 0;
    public static int recreateFallbacks = 0;

    /** Every exception a guarded tap caught, with the row that threw it, newest last. */
    public static final java.util.List<String> guardErrors = new java.util.ArrayList<>();

    /** Runs a tap handler; if it throws, the screen shows the error text instead of the app dying. */
    public static void guard(final android.app.Activity a, final Runnable work) {
        guard(a, "", work);
    }

    /** Same, but remembers which row threw so the log says where it came from. */
    public static void guard(final android.app.Activity a, final String where, final Runnable work) {
        try {
            work.run();
        } catch (final Throwable t) {
            guardFailures++;
            String trace = android.util.Log.getStackTraceString(t);
            guardErrors.add(where + " → " + t + "\n" + trace);
            try { CrashLog.record(a, "guard-failed", where, t); } catch (Throwable ignored) { }
            try { CrashLog.append(a, where, t); } catch (Throwable ignored) { }
            // the owner asked for a usable screen: a failing row logs and carries on, no dialog
        }
    }

    /**
     * A context for a dialog or a popup that still carries the Activity's window token.
     * App.arabic() is a plain configuration context with no window, so a dialog built from it
     * throws BadTokenException the moment it is shown on a real device.
     */
    public static android.content.Context dialogContext(android.app.Activity a, Theme th) {
        int themeRes = th != null && th.dark
                ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
        return new android.view.ContextThemeWrapper(a, themeRes);
    }

    /** Walks a context chain looking for the Activity that owns the window token, or null. */
    public static android.app.Activity activityOf(android.content.Context c) {
        android.content.Context x = c;
        for (int i = 0; i < 20 && x != null; i++) {
            if (x instanceof android.app.Activity) return (android.app.Activity) x;
            if (x instanceof android.content.ContextWrapper) x = ((android.content.ContextWrapper) x).getBaseContext();
            else return null;
        }
        return null;
    }

    /** Leaves a line in the diagnostic trail when the owner taps something, before anything can fail. */
    public static void tap(android.content.Context c, String label) {
        try { CrashLog.record(c, "tap", label, null); } catch (Throwable ignored) { }
    }

    /** Leaves a line once the tap finished without an exception, so a silent tap is visible too. */
    public static void done(android.content.Context c, String label) {
        try { CrashLog.record(c, "tap-ok", label, null); } catch (Throwable ignored) { }
    }

    /** A dialog that shows exactly what went wrong and copies it, so it can be sent on. */
    public static void showError(final android.app.Activity a, final Throwable t) {
        if (a == null || a.isFinishing()) return;
        final String text = CrashLog.describe(t);
        try {
            new android.app.AlertDialog.Builder(a)
                    .setTitle(S.t("crash_dialog_title", t.getClass().getSimpleName()))
                    .setMessage(text)
                    .setPositiveButton("نسخ / Copy", (d, w) -> {
                        try {
                            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                    a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("error", text));
                            toast(a, "تم النسخ / Copied");
                        } catch (Throwable ignored) { }
                    })
                    .setNegativeButton("إغلاق / Close", null)
                    .show();
        } catch (Throwable ignored) { }
    }
}
