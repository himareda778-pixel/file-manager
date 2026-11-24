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
        onClick: (File) -> Unit, onLong: (File) -> Unit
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
            t.addView(iconView(act, res, color, if (large) 40 else 26).apply {
                background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = act.dpf(12).toFloat(); setColor(soft) }
                setPadding(act.dpf(8), act.dpf(8), act.dpf(8), act.dpf(8))
            }, lp(act.dpf(if (large) 68 else 46), act.dpf(if (large) 68 else 46)))
            t.addView(tv(act, f.name, if (large) 14f else 11f, C.ink, f.isDirectory).apply {
                gravity = android.view.Gravity.CENTER; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
            }, lpm(-1, -2, 0, act.dpf(4), 0, 0))
            t.addView(tv(act, meta(f), if (large) 12f else 10f, C.sub).apply { gravity = android.view.Gravity.CENTER; maxLines = 1 })
            val c = card(act, pad = 4)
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
