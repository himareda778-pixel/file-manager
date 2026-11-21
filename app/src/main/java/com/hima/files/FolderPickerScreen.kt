package com.hima.files

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.io.File

/** تحديد المسار: navigate real directories and pick any of them as the move destination. */
class FolderPickerScreen(a: MainActivity, fileToMove: String?) : Screen(a) {

    override val title = "تحديد المسار"
    private val moving = fileToMove?.let { File(it) }
    private var path: String = storageRootPath()
    private val body = col(act, act.dpf(16))
    private val scroll = ScrollView(act)
    private val crumbs = tv(act, "", 13f, C.brand)

    init {
        scroll.addView(body)
        addView(scroll)
        reload()
    }

    fun goUp(): Boolean {
        if (path == storageRootPath() || path == storageRootPath() + "/") return false
        path = File(path).parent ?: storageRootPath()
        reload()
        return true
    }

    private fun reload() {
        body.removeAllViews()
        crumbs.text = crumbText()
        body.addView(crumbs)
        body.addView(spacer(act, 6))
        body.addView(tv(act, "انقل «${moving?.name ?: ""}» إلى أي فولدر متاح:", 13f, C.sub))
        body.addView(spacer(act, 10))

        val dir = File(path)
        val dirs = dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() } ?: emptyList()
        // never offer the file's own parent chain dead-ends; FileOps enforces safety anyway
        if (dirs.isEmpty()) body.addView(tv(act, "مفيش فولدرات فرعية هنا", 14f, C.sub))
        for (d in dirs) body.addView(dirRow(d))

        body.addView(spacer(act, 10))
        val pick = btn(act, "انقل هنا: " + (if (path == storageRootPath()) "التخزين الداخلي" else File(path).name), true, C.brand)
        pick.setOnClickListener { pickHere() }
        body.addView(pick, lp(-1, -2))
        body.addView(spacer(act, 24))
    }

    private fun dirRow(d: File): View {
        val c = card(act, pad = 12)
        val r = row(act)
        r.addView(iconView(act, R.drawable.ic_folder, C.amber, 18))
        val n = d.listFiles()?.size ?: 0
        r.addView(tv(act, d.name, 14f, C.ink, true), lp(0, -2).apply { weight = 1f; marginStart = act.dpf(10) })
        r.addView(tv(act, ar("$n") + " عنصر", 11f, C.sub))
        r.addView(spacerH(act, 6))
        r.addView(tv(act, "‹", 18f, C.sub))
        c.addView(r)
        c.setOnClickListener { path = d.absolutePath; reload() }
        val wrap = col(act)
        wrap.addView(c)
        wrap.addView(spacer(act, 8))
        return wrap
    }

    private fun pickHere() {
        val src = moving
        if (src == null) { act.onBackPressed(); return }
        val (ok, err) = FileOps.move(src, File(path))
        Toast.makeText(act, if (ok) "انتقل «${src.name}»" else (err ?: "النقل فشل"), Toast.LENGTH_SHORT).show()
        act.onBackPressed()
    }

    private fun crumbText(): String {
        if (path == storageRootPath() || path == storageRootPath() + "/") return "التخزين الداخلي"
        val rel = path.removePrefix(storageRootPath() + "/")
        return "التخزين الداخلي ‹ " + rel.split("/").joinToString(" ‹ ")
    }
}
