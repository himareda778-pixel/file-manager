package com.hima.files

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import java.io.File

/** List vs grid (squares) choice for category and folder views. Saved, shared by both screens. */
object ViewMode {
    private const val KEY = "view_mode"
    /** Three layouts: "list" rows, "grid" (3 per row), "large" (2 per row, bigger tiles). */
    fun mode(ctx: Context): String = ctx.getSharedPreferences("fm_settings", Context.MODE_PRIVATE).getString(KEY, "list").let { if (it == "grid" || it == "large") it!! else "list" }
    fun isGrid(ctx: Context) = mode(ctx) != "list"
    fun set(ctx: Context, m: String) { ctx.getSharedPreferences("fm_settings", Context.MODE_PRIVATE).edit().putString(KEY, m).apply() }
    private fun next(m: String) = when (m) { "list" -> "grid"; "grid" -> "large"; else -> "list" }

    /** Toggle chip: cycles list -> small squares -> large squares; the label names the layout it switches to. */
    fun toggle(act: MainActivity, onChange: () -> Unit): View {
        val m = mode(act)
        val ch = chip(act, when (next(m)) { "grid" -> "▦ مربعات"; "large" -> "▣ مربعات كبيرة"; else -> "☰ قائمة" }, C.brand, C.card)
        ch.tag = "view_toggle"
        ch.setOnClickListener { set(act, next(m)); onChange() }
        return ch
    }

    /** Square tiles, COLUMNS per row. Each tile: icon, name (2 lines), small meta line. */
    fun grid(
        act: MainActivity, files: List<File>,
        icon: (File) -> Triple<Int, Int, Int>,   // (drawable, color, soft background)
        meta: (File) -> String,
        onClick: (File) -> Unit, onLong: (File) -> Unit,
        selected: (File) -> Boolean = { false }
    ): View {
        val large = mode(act) == "large"
        val COLUMNS = if (large) 2 else 3
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        var r: LinearLayout? = null
        files.forEachIndexed { i, f ->
            if (i % COLUMNS == 0) { r = row(act); box.addView(r, lp(-1, -2)) }
            val (res, color, soft) = icon(f)
            val t = col(act)
            t.gravity = android.view.Gravity.CENTER
            t.setPadding(act.dpf(4), act.dpf(6), act.dpf(4), act.dpf(6))
            val boxDp = if (large) 84 else 56
            val img = iconView(act, res, color, if (large) 44 else 30).apply {
                background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = act.dpf(12).toFloat(); setColor(soft) }
                setPadding(act.dpf(10), act.dpf(10), act.dpf(10), act.dpf(10))
                outlineProvider = android.view.ViewOutlineProvider.BACKGROUND; clipToOutline = true
            }
            if (Thumbs.isMedia(f)) Thumbs.load(f, img, act.dpf(boxDp) * 2)
            t.addView(img, lp(act.dpf(boxDp), act.dpf(boxDp)))
            t.addView(tv(act, (if (selected(f)) "✓ " else "") + f.name, if (large) 14f else 11f, C.ink, f.isDirectory).apply {
                gravity = android.view.Gravity.CENTER; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
            }, lpm(-1, -2, 0, act.dpf(4), 0, 0))
            t.addView(tv(act, meta(f), if (large) 12f else 10f, C.sub).apply { gravity = android.view.Gravity.CENTER; maxLines = 1 })
            val c = card(act, pad = 4)
            markSelected(c, selected(f))
            c.addView(t)
            c.setOnClickListener { onClick(f) }
            c.setOnLongClickListener { onLong(f); true }
            val sq = SquareFrame(act)
            sq.addView(c, android.widget.FrameLayout.LayoutParams(-1, -1))
            r!!.addView(sq, lpm(0, -2, act.dpf(4), act.dpf(4), act.dpf(4), act.dpf(4)).apply { weight = 1f })
        }
        // pad the last row so tiles keep their size
        val rem = files.size % COLUMNS
        if (rem != 0) repeat(COLUMNS - rem) { r!!.addView(View(act), lpm(0, 1, act.dpf(4), 0, act.dpf(4), 0).apply { weight = 1f }) }
        return box
    }
}
