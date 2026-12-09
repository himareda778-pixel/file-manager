package com.hima.files

import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class AnalysisScreen(a: MainActivity, private val mode: String?) : Screen(a) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onLeave() { scope.cancel() }

    override val title = "التحليل"
    private val body = col(act, act.dpf(16))
    private val selected = HashSet<String>()

    init {
        val scroll = ScrollView(act)
        scroll.addView(body)
        addView(scroll)
    }

    override fun onShow() {
        when (mode) {
            "large" -> showLarge()
            "dupes" -> showDupes()
            else -> showMenu()
        }
    }

    private fun showMenu() {
        body.removeAllViews()
        body.addView(tv(act, "افحص التخزين واقتنص المساحة الضايعة.", 14f, C.sub))
        body.addView(spacer(act, 12))
        body.addView(menuCard("أكبر الملفات", "الملفات الأضخم على التخزين، مرتبة من الأكبر") { act.show("analysis", "large") })
        body.addView(spacer(act, 10))
        body.addView(menuCard("ملفات مكررة", "نسخ متكررة من نفس الملف بتحتل مساحة") { act.show("analysis", "dupes") })
        body.addView(spacer(act, 24))
    }

    private fun menuCard(t: String, sub: String, onTap: () -> Unit): View {
        val c = card(act)
        val v = col(act)
        v.addView(tv(act, t, 16f, C.ink, true))
        v.addView(tv(act, sub, 13f, C.sub))
        c.addView(v)
        c.setOnClickListener { onTap() }
        return c
    }

    private fun showLarge() {
        selected.clear()
        body.removeAllViews()
        body.addView(tv(act, "بيفحص الملفات…", 14f, C.sub))
        scope.launch {
            val files = withContext(Dispatchers.IO) { scanLarge() }
            body.removeAllViews()
            if (files.isEmpty()) { body.addView(tv(act, "مفيش ملفات كبيرة فوق ٥ ميجا.", 14f, C.sub)); return@launch }
            body.addView(tv(act, "أكبر " + ar("${files.size}") + " ملف:", 15f, C.ink, true))
            body.addView(spacer(act, 8))
            for (f in files) body.addView(selectRow(f))
            body.addView(spacer(act, 10))
            val del = btn(act, "احذف المحدد", true, C.red)
            del.setOnClickListener { confirmDeleteSelected() }
            body.addView(del, lp(-1, -2))
            body.addView(spacer(act, 24))
        }
    }

    private fun scanLarge(): List<File> {
        val root = storageRoot()
        val skip = setOf("Android/data", "Android/obb")
        return FileOps.scanLarge(root, 5L * 1024 * 1024) { f ->
            val rel = f.absolutePath.removePrefix(root.absolutePath + "/")
            skip.any { rel.startsWith(it) }
        }
    }

    private fun selectRow(f: File): View {
        val c = card(act, pad = 10)
        val r = row(act)
        val cb = CheckBox(act)
        cb.setOnCheckedChangeListener { _, chk -> if (chk) selected.add(f.absolutePath) else selected.remove(f.absolutePath) }
        r.addView(cb, lp(-2, -2))
        val t = col(act)
        t.addView(tv(act, f.name, 14f, C.ink, true))
        t.addView(tv(act, fmtSize(f.length()) + " · " + f.parent, 12f, C.sub))
        r.addView(t, lp(0, -2).apply { weight = 1f })
        c.addView(r)
        val wrap = col(act)
        wrap.addView(c); wrap.addView(spacer(act, 6))
        return wrap
    }

    private fun confirmDeleteSelected() {
        if (selected.isEmpty()) { Toast.makeText(act, "حدد ملفات الأول", Toast.LENGTH_SHORT).show(); return }
        AlertDialog.Builder(act)
            .setTitle("تأكيد الحذف")
            .setMessage(ar("${selected.size}") + " ملف هيتنقلوا لسلة المحذوفات. تقدر ترجّعهم منها، ومفيش مسح تلقائي.")
            .setPositiveButton("انقل للسلة") { _, _ ->
                // an item on the memory card is copied into the card's trash: gigabytes of work that froze the
                // app on the UI thread. Do it on a worker and show what is happening.
                val paths = ArrayList(selected)
                body.removeAllViews()
                body.addView(tv(act, "بننقل " + ar("${paths.size}") + " ملف للسلة…", 14f, C.sub))
                Work.run(act, { paths.count { Trash.moveToTrash(File(it)).first } }) { ok ->
                    Toast.makeText(act, "اتنقل " + ar("$ok") + " ملف للسلة", Toast.LENGTH_SHORT).show()
                    selected.clear()
                    showLarge()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun showDupes() {
        body.removeAllViews()
        body.addView(tv(act, "بدور على النسخ المكررة…", 14f, C.sub))
        scope.launch {
            val groups = withContext(Dispatchers.IO) { scanDupes() }
            body.removeAllViews()
            if (groups.isEmpty()) { body.addView(tv(act, "مفيش ملفات مكررة فوق ١ ميجا.", 14f, C.sub)); return@launch }
            body.addView(tv(act, ar("${groups.size}") + " مجموعات مكررة:", 15f, C.ink, true))
            body.addView(spacer(act, 8))
            for (g in groups) body.addView(dupeCard(g))
            body.addView(spacer(act, 24))
        }
    }

    private fun scanDupes(): List<List<File>> {
        fun excluded(f: File): Boolean {
            val rel = f.absolutePath.removePrefix(storageRootPath() + "/")
            return rel.startsWith("Android/data") || rel.startsWith("Android/obb")
        }
        return FileOps.scanDupes(storageRoot(), 1024 * 1024L, exclude = ::excluded)
    }

    private fun dupeCard(group: List<File>): View {
        val c = card(act)
        val v = col(act)
        v.addView(tv(act, group[0].name, 15f, C.ink, true))
        v.addView(tv(act, fmtSize(group[0].length()) + " × " + ar("${group.size}") + " نسخ", 13f, C.sub))
        v.addView(spacer(act, 8))
        for (f in group) v.addView(tv(act, "· " + f.parent, 12f, C.sub))
        v.addView(spacer(act, 10))
        val b = btn(act, "احتفظ بنسخة وامسح الباقي", false, C.red)
        b.setOnClickListener {
            AlertDialog.Builder(act)
                .setTitle("تأكيد")
                .setMessage("هيتحتفظ بأقدم نسخة وتتنقل " + ar("${group.size - 1}") + " نسخة لسلة المحذوفات (تقدر ترجّعها).")
                .setPositiveButton("انقل الباقي للسلة") { _, _ ->
                val r = FileOps.deleteDuplicateCopies(group)
                val msg = "اتنقل للسلة " + ar("${r.deleted}") + " نسخة" + (if (r.skipped > 0) " · اتخطّى " + ar("${r.skipped}") else "")
                Toast.makeText(act, msg, Toast.LENGTH_SHORT).show()
                showDupes()
            }
                .setNegativeButton("إلغاء", null)
                .show()
        }
        v.addView(b, lp(-1, -2))
        c.addView(v)
        val wrap = col(act)
        wrap.addView(c); wrap.addView(spacer(act, 10))
        return wrap
    }
}
