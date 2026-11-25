package com.hima.files

import android.os.StatFs
import android.os.storage.StorageManager
import android.widget.ScrollView
import java.util.Locale

/** Raw capacity numbers exactly as Android returns them, so a mismatch with other apps can be traced to a source. No files, names or private data. */
class StorageDiagScreen(a: MainActivity) : Screen(a) {
    override val title = "تشخيص المساحة"

    class Raw(val statTotal: Long?, val statFree: Long?, val statAvail: Long?, val ssTotal: Long?, val ssFree: Long?)

    companion object {
        @Volatile var testRaw: Raw? = null
        fun gb(b: Long, unit: Double) = String.format(Locale.US, "%.2f", b / unit)
        /** Each entry: Arabic label, then LTR value lines (bytes / GB / GiB), so no mixed-direction text. */
        fun entries(r: Raw): List<Pair<String, List<String>>> {
            val out = ArrayList<Pair<String, List<String>>>()
            fun row(label: String, v: Long?) {
                out.add(label to (if (v == null) listOf("n/a") else listOf("$v bytes", "${gb(v, 1e9)} GB (decimal)", "${gb(v, 1073741824.0)} GiB (binary)")))
            }
            row("السعة (StorageStatsManager total)", r.ssTotal)
            row("المتاح (StorageStatsManager free)", r.ssFree)
            row("قسم البيانات (StatFs total)", r.statTotal)
            row("StatFs free", r.statFree)
            row("StatFs available", r.statAvail)
            if (r.ssTotal != null && r.ssFree != null) {
                val used = r.ssTotal - r.ssFree
                row("المستخدم = السعة − المتاح", used)
                val pow2 = r.ssTotal > 0 && (r.ssTotal and (r.ssTotal - 1)) == 0L
                out.add("السعة قوة اثنين بالضبط (حجم ثنائي)؟" to listOf(if (pow2) "YES" else "NO"))
                val nom = StorageModel.roundStorageSize(r.ssTotal)
                out.add("السعة المعلنة اللي التطبيق بيعرضها (تقريب)" to listOf("$nom bytes", "${gb(nom, 1e9)} GB (decimal)"))
                out.add("المستخدم المعروض = المعلنة − المتاح" to listOf("${gb((nom - r.ssFree).coerceAtLeast(0L), 1e9)} GB (decimal)"))
            }
            return out
        }
    }

    init {
        val scroll = ScrollView(act)
        val body = col(act, act.dpf(16))
        scroll.addView(body); addView(scroll)
        body.addView(tv(act, "الأرقام دي خام زي ما أندرويد بيرجّعها من غير تقريب. قارنها بالمستخدم في «ملفاتي» أو الإعدادات، والصور اللي تبعتها تكفي. مفيش أسماء ملفات ولا بيانات شخصية.", 13f, C.sub))
        body.addView(spacer(act, 12))
        val raw = testRaw ?: read()
        for ((label, vals) in entries(raw)) {
            body.addView(tv(act, label, 13f, C.sub))
            val v = tv(act, vals.joinToString("\n"), 15f, C.ink, true).apply { textDirection = android.view.View.TEXT_DIRECTION_LTR; gravity = android.view.Gravity.START; typeface = android.graphics.Typeface.MONOSPACE }
            body.addView(v); body.addView(spacer(act, 10))
        }
    }

    private fun read(): Raw {
        var st: Long? = null; var sf: Long? = null; var sa: Long? = null; var tt: Long? = null; var tf: Long? = null
        try { val s = StatFs(storageRootPath()); st = s.totalBytes; sf = s.freeBytes; sa = s.availableBytes } catch (e: Exception) { }
        try {
            val m = act.getSystemService(android.app.usage.StorageStatsManager::class.java)
            tt = m.getTotalBytes(StorageManager.UUID_DEFAULT); tf = m.getFreeBytes(StorageManager.UUID_DEFAULT)
        } catch (e: Exception) { }
        return Raw(st, sf, sa, tt, tf)
    }
}
