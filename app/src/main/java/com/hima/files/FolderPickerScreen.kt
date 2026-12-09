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
        if (copy) { copyWithProgress(files, dest); return }
        Work.run(act, { files.map { f -> FileOps.move(f, dest) } }) { res ->
            val okN = res.count { it.first }
            val bad = res.firstOrNull { !it.first }
            Toast.makeText(act, if (bad == null) "انتقل " + ar("$okN") else "انتقل " + ar("$okN") + "، وفشل " + ar("${res.size - okN}") + ": " + (bad.second ?: ""), Toast.LENGTH_LONG).show()
            PickerRequest.files = emptyList()
            act.onBackPressed()
        }
    }

    /** Copy with a progress dialog: percent, speed, time left, cancel. Each file is verified (SHA-256) before it appears under its final name. */
    private fun copyWithProgress(files: List<File>, dest: File) {
        val cancel = TransferEngine.Cancel()
        val bar = android.widget.ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal).apply { max = 1000 }
        val info = tv(act, "…", 14f, C.ink)
        val box = col(act, act.dpf(20)); box.addView(info); box.addView(spacer(act, 8)); box.addView(bar)
        val dlg = android.app.AlertDialog.Builder(act).setTitle("بنسخ الملفات").setView(box).setCancelable(false)
            .setNegativeButton("إلغاء", null).create()
        // the default button dismisses the dialog at once, so the copy kept running with nothing on screen:
        // keep it up, disable the button and say what is happening until finish() closes it
        dlg.setOnShowListener {
            dlg.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).setOnClickListener { b ->
                cancel.on = true
                b.isEnabled = false
                info.text = "بنلغي… هيقف بعد الجزء الحالي"
            }
        }
        dlg.show()
        fun finish(res: List<TransferEngine.Result>) {
            TransferHistory.add(act, res.map { TransferHistory.Entry(System.currentTimeMillis(), it.name, it.ok, it.bytes, it.message ?: "") })
            runCatching { dlg.dismiss() }
            val okN = res.count { it.ok }; val bad = res.firstOrNull { !it.ok }
            Toast.makeText(act, "اتنسخ " + ar("$okN") + (if (bad != null) "، وفشل/اتلغى " + ar("${res.size - okN}") + ": " + (bad.message ?: "") else ""), Toast.LENGTH_LONG).show()
            PickerRequest.files = emptyList()
            act.onBackPressed()
        }
        val work = {
            TransferEngine.copyAll(files, dest, cancel) { p ->
                act.runOnUiThread {
                    bar.progress = if (p.total > 0) (p.done * 1000 / p.total).toInt() else 0
                    val eta = p.etaSec?.let { " · باقي " + ar(if (it >= 60) "${it / 60} د" else "$it ث") } ?: ""
                    info.text = p.name + "\n" + fmtSize(p.done) + " / " + fmtSize(p.total) + " · " + fmtSize(p.bytesPerSec.toLong()) + "/ث" + eta
                }
            }
        }
        if (Work.inlineForTests) finish(work()) else Thread { val r = work(); act.runOnUiThread { finish(r) } }.start()
    }

    private fun crumbText(): String {
        if (path == storageRootPath() || path == storageRootPath() + "/") return "التخزين الداخلي"
        val rel = path.removePrefix(storageRootPath() + "/")
        return "التخزين الداخلي ‹ " + rel.split("/").joinToString(" ‹ ")
    }
}
