package com.hima.files;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.WeakHashMap;

/**
 * Every view in the app is built here, which is what makes the theme and the text size apply
 * everywhere: buttons, chips, rows, titles and dialogs all go through {@link #text}, and
 * {@link #refit} re-applies the current scale to any TextView already on screen.
 *
 * The audit found the old build skipped buttons and chips when the text size changed; that is why
 * text sizes are never set anywhere else in this codebase.
 */
public final class Ui {

    /** Semantic accents stay the same in every theme, so tiles keep their meaning. */
    public static final int PURPLE = Color.parseColor("#7C3AED");
    public static final int RED = Color.parseColor("#DC2626");
    public static final int GREEN = Color.parseColor("#0E7A6D");
    public static final int BLUE = Color.parseColor("#2563EB");
    public static final int AMBER = Color.parseColor("#B45309");
    public static final int TEAL = Color.parseColor("#0F766E");
    public static final int PINK = Color.parseColor("#BE185D");

    private static final WeakHashMap<TextView, Float> BASE_SP = new WeakHashMap<>();

    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    /** sp value already multiplied by the user's chosen text size. */
    public static float spPx(Context c, float baseSp) {
        float px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, baseSp, c.getResources().getDisplayMetrics());
        return px * Prefs.fontScale(c);
    }

    public static TextView text(Context c, CharSequence s, float baseSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        BASE_SP.put(t, baseSp);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, spPx(c, baseSp));
        t.setTextColor(color);
        t.setTypeface(Fonts.get(c, bold));
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Re-apply the saved text scale to a whole tree. Idempotent: the base size is remembered. */
    public static void refit(View v) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            Float base = BASE_SP.get(t);
            if (base == null) {
                // Not built by us: derive its base from the size it already shows.
                float current = t.getTextSize() / Prefs.fontScale(t.getContext());
                float density = t.getResources().getDisplayMetrics().scaledDensity;
                base = density > 0 ? current / density : 15f;
                BASE_SP.put(t, base);
            }
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, spPx(t.getContext(), base));
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) refit(g.getChildAt(i));
        }
    }

    public static GradientDrawable round(Context c, int fill, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable round(Context c, int fill, float radiusDp, int stroke, float strokeDp) {
        GradientDrawable d = round(c, fill, radiusDp);
        if (strokeDp > 0) d.setStroke(Math.max(1, dp(c, strokeDp)), stroke);
        return d;
    }

    /** Rounded, theme-aware card. */
    public static LinearLayout card(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(c, Themes.p.card, 18f, Themes.stroke, 1f));
        int pad = dp(c, 14);
        box.setPadding(pad, pad, pad, pad);
        return box;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static View gap(Context c, int dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, dp)));
        return v;
    }

    public static View hgap(Context c, int dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, dp), 1));
        return v;
    }

    public static ImageView icon(Context c, int resId, int sizeDp, int tint) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        iv.setColorFilter(tint);
        int s = dp(c, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(Themes.line);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.7f))));
        return v;
    }

    public static TextView chip(Context c, CharSequence label, boolean selected, View.OnClickListener onClick) {
        TextView t = text(c, label, 13.5f, selected ? Themes.p.card : Themes.p.text, selected);
        t.setGravity(Gravity.CENTER);
        int ph = dp(c, 14), pv = dp(c, 7);
        t.setPadding(ph, pv, ph, pv);
        t.setBackground(round(c, selected ? Themes.p.accent : Themes.track, 30f,
                selected ? Themes.p.accent : Themes.line, 1f));
        t.setClickable(true);
        t.setFocusable(true);
        if (onClick != null) t.setOnClickListener(onClick);
        return t;
    }

    public static TextView button(Context c, CharSequence label, boolean primary, View.OnClickListener onClick) {
        TextView t = text(c, label, 15f, primary ? bestOn(Themes.p.accent) : Themes.p.text, primary);
        t.setGravity(Gravity.CENTER);
        int ph = dp(c, 18), pv = dp(c, 12);
        t.setPadding(ph, pv, ph, pv);
        t.setBackground(primary
                ? round(c, Themes.p.accent, 14f)
                : round(c, Themes.track, 14f, Themes.line, 1f));
        t.setClickable(true);
        t.setFocusable(true);
        if (onClick != null) t.setOnClickListener(onClick);
        return t;
    }

    /** Black or white text, whichever reads on the given fill. */
    public static int bestOn(int fill) {
        double lum = 0.299 * Color.red(fill) + 0.587 * Color.green(fill) + 0.114 * Color.blue(fill);
        return lum > 150 ? Color.parseColor("#141414") : Color.WHITE;
    }

    public static ProgressBar progress(Context c, int color) {
        ProgressBar p = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        p.setMax(1000);
        p.setProgressTintList(android.content.res.ColorStateList.valueOf(color));
        p.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Themes.track));
        p.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 10)));
        return p;
    }

    public static View clickable(View v, View.OnClickListener l) {
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnClickListener(l);
        return v;
    }

    /** Row background that shows a soft pressed state in the theme colour. */
    public static android.graphics.drawable.Drawable rowBg(Context c, boolean highlighted) {
        StateListDrawable s = new StateListDrawable();
        GradientDrawable pressed = round(c, Themes.soft(Themes.p.accent), 14f);
        GradientDrawable normal = round(c, highlighted ? Themes.soft(Themes.p.accent) : Color.TRANSPARENT, 14f);
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[0], normal);
        return s;
    }

    public static RippleDrawable ripple(Context c, GradientDrawable bg, int rippleColor) {
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(rippleColor), bg, null);
    }

    public static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpm(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    /** Section heading used on the home screen and settings. */
    public static TextView section(Context c, CharSequence s) {
        TextView t = text(c, s, 13f, Themes.p.dim, true);
        t.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 6));
        return t;
    }

    /** Short, wrapped explanation line ("source of the number" notes). */
    public static TextView note(Context c, CharSequence s) {
        TextView t = text(c, s, 11.5f, Themes.p.dim, false);
        t.setLineSpacing(dp(c, 2), 1f);
        t.setPadding(dp(c, 2), dp(c, 4), dp(c, 2), 0);
        return t;
    }

    /** Fonts: IBM Plex Sans Arabic, the same family COLTON uses. */
    public static final class Fonts {
        private static Typeface regular, bold;

        public static Typeface get(Context c, boolean isBold) {
            if (isBold) {
                if (bold == null) {
                    try { bold = c.getResources().getFont(R.font.plex_bold); }
                    catch (Throwable t) { bold = Typeface.DEFAULT_BOLD; }
                }
                return bold;
            }
            if (regular == null) {
                try { regular = c.getResources().getFont(R.font.plex_regular); }
                catch (Throwable t) { regular = Typeface.DEFAULT; }
            }
            return regular;
        }
    }
}
