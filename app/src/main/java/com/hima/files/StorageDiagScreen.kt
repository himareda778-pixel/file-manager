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
        fun lines(r: Raw): List<String> {
            val out = ArrayList<String>()
            fun row(name: String, v: Long?) {
                out.add(if (v == null) "$name: غير متاح" else "$name: $v بايت  =  ${gb(v, 1e9)} GB عشري  =  ${gb(v, 1073741824.0)} GiB ثنائي")
            }
            row("StorageStatsManager.getTotalBytes (السعة)", r.ssTotal)
            row("StorageStatsManager.getFreeBytes (المتاح)", r.ssFree)
            row("StatFs.getTotalBytes (قسم البيانات)", r.statTotal)
            row("StatFs.getFreeBytes", r.statFree)
            row("StatFs.getAvailableBytes", r.statAvail)
            if (r.ssTotal != null && r.ssFree != null) {
                val used = r.ssTotal - r.ssFree
                out.add("المستخدم = السعة − المتاح: $used بايت  =  ${gb(used, 1e9)} GB عشري  =  ${gb(used, 1073741824.0)} GiB ثنائي")
                val pow2 = r.ssTotal > 0 && (r.ssTotal and (r.ssTotal - 1)) == 0L
                out.add("السعة قوة اثنين بالضبط (حجم ثنائي)؟ " + if (pow2) "نعم" else "لا")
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
        for (l in lines(raw)) { body.addView(tv(act, l, 13f, C.ink).apply { textDirection = android.view.View.TEXT_DIRECTION_LTR; gravity = android.view.Gravity.START }); body.addView(spacer(act, 8)) }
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
