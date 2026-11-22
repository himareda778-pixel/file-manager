package com.hima.files

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import java.util.Locale

object C {
    // Themable: overwritten by ThemeManager before any screen is built.
    // Defaults below are the app's original palette (used until the user picks a theme).
    var bg = Color.parseColor("#F7F7F5")
    var bgBottom = Color.parseColor("#F7F7F5")
    var flat = true
    var card = Color.WHITE
    var ink = Color.parseColor("#1F2937")
    var sub = Color.parseColor("#6B7280")
    var line = Color.parseColor("#E5E2DC")
    var track = Color.parseColor("#EAE8E3")
    var brand = Color.parseColor("#0E7A6D")
    var brandSoft = Color.parseColor("#DBF0E8")
    var accent = Color.parseColor("#0E7A6D")
    var accent2 = Color.parseColor("#0E7A6D")
    var cardStroke = Color.parseColor("#E5E2DC")
    // Semantic accents, constant across themes:
    val amber = Color.parseColor("#B45309")
    val amberSoft = Color.parseColor("#FDE8CF")
    val green = Color.parseColor("#0E7A6D")
    val greenSoft = Color.parseColor("#DBF0E8")
    val red = Color.parseColor("#DC2626")
    val redSoft = Color.parseColor("#FEE2E2")
    val blue = Color.parseColor("#2563EB")
    val blueSoft = Color.parseColor("#DBE8FE")
    val purple = Color.parseColor("#7C3AED")
    val purpleSoft = Color.parseColor("#EDE9FE")
}

/** خط التطبيق: IBM Plex Sans Arabic (ترخيص SIL OFL 1.1) — نفس خط COLTON. */
object Fonts {
    fun regular(c: Context): Typeface = c.resources.getFont(R.font.plex_regular)
    fun bold(c: Context): Typeface = c.resources.getFont(R.font.plex_bold)
}

/** Blend [fg] over [bg] at [amount] (0..1 of fg). */
fun blend(fg: Int, bg: Int, amount: Float): Int {
    val a = amount.coerceIn(0f, 1f)
    val r = (Color.red(fg) * a + Color.red(bg) * (1 - a)).toInt()
    val g = (Color.green(fg) * a + Color.green(bg) * (1 - a)).toInt()
    val b = (Color.blue(fg) * a + Color.blue(bg) * (1 - a)).toInt()
    return Color.rgb(r, g, b)
}

fun luminance(c: Int): Double =
    0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)

/**
 * Accessibility options (إمكانية الوصول): larger text and reduced motion.
 * Read by tv()/enterAnim()/card() through the statics, mirroring how C is
 * applied once at activity start. Persisted in the same prefs file as themes.
 */
object UiPrefs {
    private const val PREFS = "fm_settings"
    private const val KEY_FONT_LARGE = "font_large"
    private const val KEY_REDUCE_MOTION = "reduce_motion"
    @Volatile var fontScale = 1f
    @Volatile var reduceMotion = false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun isFontLarge(ctx: Context) = prefs(ctx).getBoolean(KEY_FONT_LARGE, false)
    fun isReduceMotion(ctx: Context) = prefs(ctx).getBoolean(KEY_REDUCE_MOTION, false)
    fun setFontLarge(ctx: Context, large: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_FONT_LARGE, large).apply()
        fontScale = if (large) 1.18f else 1f
    }
    fun setReduceMotion(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_REDUCE_MOTION, on).apply()
        reduceMotion = on
    }
    fun applySaved(ctx: Context) {
        fontScale = if (isFontLarge(ctx)) 1.18f else 1f
        reduceMotion = isReduceMotion(ctx)
    }
}

fun ViewGroup.dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
fun Context.dpf(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

fun lp(w: Int, h: Int) = LinearLayout.LayoutParams(w, h)
fun lpm(w: Int, h: Int, l: Int, t: Int, r: Int, b: Int) = LinearLayout.LayoutParams(w, h).apply { setMargins(l, t, r, b) }

val arDigits = charArrayOf('٠','١','٢','٣','٤','٥','٦','٧','٨','٩')
fun ar(s: String): String {
    val sb = StringBuilder()
    for (ch in s) sb.append(if (ch in '0'..'9') arDigits[ch - '0'] else if (ch == '.') '٫' else if (ch == ',') '٬' else ch)
    return sb.toString()
}

fun fmtSize(b: Long): String {
    if (b < 1024) return ar("$b") + " بايت"
    val kb = b / 1024.0
    if (kb < 1024) return ar(String.format(Locale.US, "%.0f", kb)) + " كيلو"
    val mb = kb / 1024.0
    if (mb < 1024) return ar(String.format(Locale.US, "%.1f", mb)) + " ميجا"
    val gb = mb / 1024.0
    return ar(String.format(Locale.US, "%.1f", gb)) + " جيجا"
}

fun tv(ctx: Context, text: String, sp: Float = 15f, color: Int = C.ink, bold: Boolean = false): TextView =
    TextView(ctx).apply {
        // FSI..PDI bidi isolate: keeps mixed Arabic+Latin text (e.g. "تقرير.pdf")
        // from visually reordering; the first strong character sets direction,
        // so pure Arabic stays RTL and the name always precedes its suffix.
        this.text = "\u2068$text\u2069"; textSize = sp * UiPrefs.fontScale; setTextColor(color)
        typeface = if (bold) Fonts.bold(ctx) else Fonts.regular(ctx)
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }

fun col(ctx: Context, pad: Int = 0): LinearLayout =
    LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        if (pad > 0) setPadding(pad, pad, pad, pad)
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }

fun row(ctx: Context): LinearLayout =
    LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }

fun card(ctx: Context, pad: Int = 16, bgColor: Int = C.card): MaterialCardView =
    MaterialCardView(ctx).apply {
        // subtle delightful press feedback: gentle shrink, soft spring back
        setOnTouchListener { v, ev ->
            if (UiPrefs.reduceMotion) return@setOnTouchListener false
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(200)
                        .setInterpolator(android.view.animation.OvershootInterpolator(1.4f)).start()
            }
            false
        }
        radius = ctx.dpf(18).toFloat()
        cardElevation = 0f
        setCardBackgroundColor(bgColor)
        strokeWidth = 2
        strokeColor = C.cardStroke
        setContentPadding(ctx.dpf(pad), ctx.dpf(pad), ctx.dpf(pad), ctx.dpf(pad))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }

/** Gentle staggered entrance: rise + fade in with a soft overshoot. */
fun View.enterAnim(delayMs: Long = 0L) {
    if (UiPrefs.reduceMotion) return
    alpha = 0f
    translationY = 26f
    animate().alpha(1f).translationY(0f)
        .setStartDelay(delayMs).setDuration(320)
        .setInterpolator(android.view.animation.OvershootInterpolator(1.2f))
        .start()
}

/** Tinted vector icon — no font glyphs, renders identically on every device. */
fun iconView(ctx: Context, res: Int, color: Int, sizeDp: Int = 22): android.widget.ImageView =
    android.widget.ImageView(ctx).apply {
        setImageResource(res)
        setColorFilter(color)
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(ctx.dpf(sizeDp), ctx.dpf(sizeDp))
    }fun btn(ctx: Context, text: String, filled: Boolean = true, color: Int = C.brand): MaterialButton =
    MaterialButton(ctx).apply {
        this.text = text
        stylePill(this, filled, color)
        insetTop = 0; insetBottom = 0
        minHeight = ctx.dpf(48); minimumHeight = ctx.dpf(48)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = Fonts.bold(ctx)
        isAllCaps = false
    }

/** زر COLTON: متدرج accent→accent2 ممتلئ أو محدد بإطار شفاف عند filled=false. */
fun stylePill(b: MaterialButton, filled: Boolean, color: Int) {
    val ctx = b.context
    if (filled) {
        val t = ThemeManager.current(ctx)
        val from = if (color == C.brand) ThemeManager.button(t).from else color
        val to = if (color == C.brand) ThemeManager.button(t).to else blend(color, C.card, 0.30f)
        val label = if (color == C.brand) ThemeManager.button(t).label
            else listOf(C.bg, C.ink, Color.BLACK, Color.WHITE).maxByOrNull { minOf(ThemeManager.contrast(it, from), ThemeManager.contrast(it, to)) }!!
        b.background = GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT, intArrayOf(from, to)).apply { cornerRadius = ctx.dpf(24).toFloat() }
        b.setTextColor(label)
        b.strokeWidth = 0
    } else {
        b.background = GradientDrawable().apply {
            cornerRadius = ctx.dpf(24).toFloat()
            setColor(ThemeManager.withAlpha(C.card, 150))
            setStroke(ctx.dpf(2), ThemeManager.withAlpha(C.ink, 150))
        }
        b.setTextColor(C.ink)
        b.strokeWidth = 0
    }
    b.backgroundTintList = null
}

fun chip(ctx: Context, text: String, fg: Int, bgColor: Int): TextView =
    TextView(ctx).apply {
        this.text = text; textSize = 13f; setTextColor(fg)
        typeface = Fonts.bold(ctx)
        val d = GradientDrawable().apply { cornerRadius = ctx.dpf(14).toFloat(); setColor(bgColor) }
        background = d
        setPadding(ctx.dpf(12), ctx.dpf(6), ctx.dpf(12), ctx.dpf(6))
        gravity = Gravity.CENTER
    }

fun spacer(ctx: Context, h: Int): View = View(ctx).apply { layoutParams = lp(1, ctx.dpf(h)) }
fun spacerH(ctx: Context, w: Int): View = View(ctx).apply { layoutParams = lp(ctx.dpf(w), 1) }

fun progress(ctx: Context): ProgressBar =
    ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
        progressDrawable.setTint(C.amber)
        max = 100
    }

fun storageRoot(): java.io.File = android.os.Environment.getExternalStorageDirectory()
fun storageRootPath(): String = storageRoot().absolutePath
