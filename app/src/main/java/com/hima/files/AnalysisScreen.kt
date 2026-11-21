package com.hima.files

import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class AnalysisScreen(a: MainActivity, private val mode: String?) : Screen(a) {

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
        body.removeAllViews()
        body.addView(tv(act, "بيفحص الملفات…", 14f, C.sub))
        CoroutineScope(Dispatchers.Main).launch {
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
        val out = ArrayList<File>()
        val skip = setOf("Android/data", "Android/obb")
        fun walk(d: File) {
            if (out.size >= 400) return
            val kids = d.listFiles() ?: return
            for (k in kids) {
                val rel = k.absolutePath.removePrefix("/sdcard/")
                if (skip.any { rel.startsWith(it) }) continue
                if (k.isDirectory) walk(k)
                else if (k.length() > 5L * 1024 * 1024) out.add(k)
            }
        }
        walk(File("/sdcard"))
        return out.sortedByDescending { it.length() }.take(50)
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
            .setMessage("حذف " + ar("${selected.size}") + " ملف نهائيًا؟ مفيش تراجع.")
            .setPositiveButton("امسح") { _, _ ->
                var ok = 0
                for (p in selected) if (File(p).delete()) ok++
                Toast.makeText(act, "اتمسح " + ar("$ok") + " ملف", Toast.LENGTH_SHORT).show()
                selected.clear()
                showLarge()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun showDupes() {
        body.removeAllViews()
        body.addView(tv(act, "بدور على النسخ المكررة…", 14f, C.sub))
        CoroutineScope(Dispatchers.Main).launch {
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
        val bySize = HashMap<Long, ArrayList<File>>()
        fun walk(d: File) {
            val kids = d.listFiles() ?: return
            for (k in kids) {
                val rel = k.absolutePath.removePrefix("/sdcard/")
                if (rel.startsWith("Android/data") || rel.startsWith("Android/obb")) continue
                if (k.isDirectory) walk(k)
                else if (k.length() > 1024 * 1024) bySize.getOrPut(k.length()) { ArrayList() }.add(k)
            }
        }
        walk(File("/sdcard"))
        val out = ArrayList<List<File>>()
        for ((_, files) in bySize) {
            if (files.size < 2) continue
            val byHash = HashMap<String, ArrayList<File>>()
            for (f in files) {
                val h = md5(f) ?: continue
                byHash.getOrPut(h) { ArrayList() }.add(f)
            }
            for ((_, dup) in byHash) if (dup.size > 1) out.add(dup.sortedBy { it.lastModified() })
        }
        return out.take(30)
    }

    private fun md5(f: File): String? = try {
        val md = MessageDigest.getInstance("MD5")
        FileInputStream(f).use { inp ->
            val buf = ByteArray(65536)
            var r: Int
            while (inp.read(buf).also { r = it } != -1) md.update(buf, 0, r)
        }
        md.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) { null }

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
                .setMessage("هيتحتفظ بأقدم نسخة ويتمسح " + ar("${group.size - 1}") + " نسخة. مفيش تراجع.")
                .setPositiveButton("امسح الباقي") { _, _ ->
                    var ok = 0
                    for (f in group.drop(1)) if (f.delete()) ok++
                    Toast.makeText(act, "اتمسح " + ar("$ok") + " نسخة", Toast.LENGTH_SHORT).show()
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
