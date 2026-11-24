package com.hima.files

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.io.File

/** تحديد المسار: navigate real directories and pick any of them as the move destination. */
class FolderPickerScreen(a: MainActivity, fileToMove: String?) : Screen(a) {

    override val title = "تحديد المسار"
    private val multi = fileToMove == "multi"
    private val copyMode = multi && PickerRequest.copy
    private val moving: List<File> = if (multi) PickerRequest.files else listOfNotNull(fileToMove?.let { File(it) })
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
        body.addView(tv(act, (if (copyMode) "انسخ " else "انقل ") + (if (moving.size == 1) "«${moving[0].name}»" else ar("${moving.size}") + " عنصر") + " إلى أي فولدر متاح:", 13f, C.sub))
        body.addView(spacer(act, 10))

        val dir = File(path)
        val dirs = dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() } ?: emptyList()
        // never offer the file's own parent chain dead-ends; FileOps enforces safety anyway
        if (dirs.isEmpty()) body.addView(tv(act, "مفيش فولدرات فرعية هنا", 14f, C.sub))
        for (d in dirs) body.addView(dirRow(d))

        body.addView(spacer(act, 10))
        val pick = btn(act, (if (copyMode) "انسخ هنا: " else "انقل هنا: ") + (if (path == storageRootPath()) "التخزين الداخلي" else File(path).name), true, C.brand)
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
        val files = moving
        if (files.isEmpty()) { act.onBackPressed(); return }
        val dest = File(path)
        val copy = copyMode
        Work.run(act, {
            files.map { f -> if (copy) { val (r, e) = FileOps.copy(f, dest); (r != null) to e } else FileOps.move(f, dest) }
        }) { res ->
            val okN = res.count { it.first }
            val bad = res.firstOrNull { !it.first }
            val verb = if (copy) "اتنسخ " else "انتقل "
            Toast.makeText(act, if (bad == null) verb + ar("$okN") else verb + ar("$okN") + "، وفشل " + ar("${res.size - okN}") + ": " + (bad.second ?: ""), Toast.LENGTH_LONG).show()
            PickerRequest.files = emptyList()
            act.onBackPressed()
        }
    }

    private fun crumbText(): String {
        if (path == storageRootPath() || path == storageRootPath() + "/") return "التخزين الداخلي"
        val rel = path.removePrefix(storageRootPath() + "/")
        return "التخزين الداخلي ‹ " + rel.split("/").joinToString(" ‹ ")
    }
}
