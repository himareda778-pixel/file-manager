package com.hima.files

import android.animation.ValueAnimator
import android.provider.MediaStore
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import java.io.File

class HomeScreen(a: MainActivity) : Screen(a) {

    companion object {
        /** Test-only deterministic storage override: Triple(total, available, free) bytes. */
        @Volatile var statOverride: StorageModel.Input? = null
    }
    override val title = "Malafaty"
    private val body = col(act, act.dpf(16))
    private val scroll = ScrollView(act)

    init {
        scroll.addView(body)
        addView(scroll)
    }

    override fun onShow() {
        body.removeAllViews()
        buildStorage()
        body.addView(spacer(act, 14))
        buildBrowse()
        body.addView(spacer(act, 14))
        buildTiles()
        body.addView(spacer(act, 24))
    }

    /** Device-first browsing: the real top-level directories of the storage
     *  root, tappable into the folder browser. This is the foundation the
     *  user asked for — the actual phone file tree, not a dashboard. */
    private fun buildBrowse() {
        val root = storageRoot()
        val dirs = root.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() } ?: emptyList()
        val c = card(act)
        val v = col(act)
        val head = row(act)
        head.gravity = android.view.Gravity.CENTER_VERTICAL
        head.addView(tv(act, "تصفح الجهاز", 16f, C.ink, true), lp(0, -2).apply { weight = 1f })
        val all = tv(act, "كل الملفات", 13f, C.brand, true)
        all.setOnClickListener { act.show("folders", storageRootPath()) }
        head.addView(all, lp(-2, -2))
        v.addView(head)
        v.addView(spacer(act, 8))
        if (dirs.isEmpty()) {
            v.addView(tv(act, "مفيش فولدرات ظاهرة — راجع صلاحية الوصول لكل الملفات من إعدادات النظام", 13f, C.sub))
        }
        for (d in dirs.take(8)) {
            val r = row(act)
            r.gravity = android.view.Gravity.CENTER_VERTICAL
            r.addView(iconView(act, R.drawable.ic_folder, C.amber, 18))
            val tt = col(act)
            tt.addView(tv(act, d.name, 14f, C.ink, true))
            val n = d.listFiles()?.size ?: 0
            tt.addView(tv(act, ar("$n") + " عنصر", 11f, C.sub))
            r.addView(tt, lp(0, -2).apply { weight = 1f; marginStart = act.dpf(10) })
            r.addView(tv(act, "‹", 18f, C.sub))
            r.setOnClickListener { act.show("folders", d.absolutePath) }
            v.addView(r, lp(-1, -2))
            v.addView(spacer(act, 6))
        }
        c.addView(v)
        body.addView(c)
    }

    // منظم التنزيلات removed per user request (2026-11-21): he moves files
    // himself; the pre-download folder choice lives in متصفح التنزيل.

    private fun buildStorage() {
        val c = card(act)
        body.addView(c)
        val override = statOverride
        if (override != null) { fillStorage(c, override); return }
        val base = readInput(null) ?: run {
            val v = col(act)
            v.addView(tv(act, "قراءة التخزين غير متاحة على هذا الجهاز", 14f, C.sub))
            c.addView(v); return
        }
        fillStorage(c, base)
        if (hasUsageAccess()) {
            Thread {
                val apps = try { appsBytes() } catch (e: Exception) { null }
                if (apps != null) act.runOnUiThread { fillStorage(c, readInput(apps) ?: base) }
            }.start()
        }
    }

    private fun hasUsageAccess(): Boolean = try {
        val ops = act.getSystemService(android.app.AppOpsManager::class.java)
        val mode = if (android.os.Build.VERSION.SDK_INT >= 29)
            ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), act.packageName)
        else @Suppress("DEPRECATION") ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), act.packageName)
        mode == android.app.AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) { false }

    /** user-installed apps: code + data; system apps: only their data (their code is in the system partition). */
    private fun appsBytes(): Long {
        val stats = act.getSystemService(android.app.usage.StorageStatsManager::class.java)
        val pm = act.packageManager
        var sum = 0L
        for (ai in pm.getInstalledApplications(0)) {
            val system = ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0 &&
                ai.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0
            try {
                val s = stats.queryStatsForPackage(android.os.storage.StorageManager.UUID_DEFAULT, ai.packageName, android.os.Process.myUserHandle())
                sum += if (system) s.dataBytes else s.appBytes + s.dataBytes
            } catch (e: Exception) { }
        }
        return sum
    }

    private fun readInput(apps: Long?): StorageModel.Input? {
        val stat = try { android.os.StatFs(storageRootPath()) } catch (e: Exception) { return null }
        if (stat.totalBytes <= 0L) return null
        var capacity = 0L; var free = stat.freeBytes
        try {
            val ssm = act.getSystemService(android.app.usage.StorageStatsManager::class.java)
            capacity = ssm.getTotalBytes(android.os.storage.StorageManager.UUID_DEFAULT)
            free = ssm.getFreeBytes(android.os.storage.StorageManager.UUID_DEFAULT)
        } catch (e: Exception) { }
        return StorageModel.Input(capacity, stat.totalBytes, free, stat.availableBytes,
            querySize(MediaStore.Images.Media.EXTERNAL_CONTENT_URI),
            querySize(MediaStore.Video.Media.EXTERNAL_CONTENT_URI),
            querySize(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI), apps)
    }

    private fun fillStorage(c: android.view.ViewGroup, input: StorageModel.Input) {
        c.removeAllViews()
        val r = StorageModel.compute(input)
        val v = col(act)
        val head = row(act)
        head.addView(tv(act, "المستخدم " + StorageModel.fmtDec(r.used) + " من " + StorageModel.fmtCapacity(r.capacity), 17f, C.ink, true), lp(0, -2).apply { weight = 1f })
        head.addView(tv(act, StorageModel.fmtDec(r.available) + " متاح", 13f, C.sub))
        v.addView(head)
        v.addView(spacer(act, 4))
        v.addView(tv(act, if (r.capacityFromDevice)
            "السعة المعلنة للجهاز كما يرجعها أندرويد. «النظام والمحجوز» تقدير: الفرق بين السعة وقسم البيانات، وفيه أقسام محجوزة وتقريب. الحجم بالجيجا العشري."
        else "تعذّرت قراءة سعة الجهاز الكلية، المعروض هو قسم البيانات فقط (من غير النظام)", 11f, C.sub))
        v.addView(spacer(act, 10))
        val bar = row(act)
        val segCols = intArrayOf(C.blue, C.green, C.amber, C.red, C.sub, C.purple)
        val names = listOf("صور", "فيديو", "صوت", "تطبيقات", "النظام والمحجوز (تقدير)", "ملفات أخرى وغير مصنّف")
        for (s in r.segs) {
            val w = s.bytes.toFloat() / r.barTotal
            if (w <= 0.005f) continue
            val seg = View(act).apply { setBackgroundColor(segCols[names.indexOf(s.name).coerceAtLeast(0)]) }
            bar.addView(seg, lp(0, act.dpf(10)).apply { weight = w })
        }
        v.addView(bar, lp(-1, -2))
        v.addView(spacer(act, 8))
        for (s in r.segs) {
            val lr = row(act)
            lr.gravity = android.view.Gravity.CENTER_VERTICAL
            lr.addView(View(act).apply { setBackgroundColor(segCols[names.indexOf(s.name).coerceAtLeast(0)]) }, lp(act.dpf(10), act.dpf(10)).apply { marginEnd = act.dpf(8) })
            lr.addView(tv(act, s.name + " " + StorageModel.fmtDec(s.bytes), 11f, C.sub))
            v.addView(lr, lp(-1, -2))
        }
        if (r.appsUnknown) v.addView(tv(act, "حجم التطبيقات غير محسوب: فعّل «الوصول لبيانات الاستخدام» من شاشة التطبيقات، وبيدخل في «غير مصنّف» لحد ما تفعّلها", 11f, C.sub))
        if (r.overlap) v.addView(tv(act, "الفئات بتتداخل شوية (ملفات الوسائط جوه بيانات تطبيقات) فمجموعها أكبر من المستخدم", 11f, C.sub))
        c.addView(v)
        if (!UiPrefs.reduceMotion) {
            c.post {
                val anim = ValueAnimator.ofFloat(0f, 1f).setDuration(400)
                anim.addUpdateListener { c.alpha = it.animatedValue as Float }
                anim.start()
            }
        }
    }

    private fun querySize(uri: android.net.Uri): Long {
        return try {
            act.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.SIZE), null, null, null)?.use { cur ->
                var s = 0L
                while (cur.moveToNext()) s += cur.getLong(0)
                s
            } ?: 0L
        } catch (e: Exception) { 0L }
    }

    private fun buildTiles() {
        val root = storageRootPath()
        data class Tile(val name: String, val color: Int, val route: String, val icon: Int)
        val tiles = listOf(
            Tile("متصفح التنزيل", C.brand, "browser:", R.drawable.ic_download),
            Tile("التنزيلات", C.blue, "folders:$root/Download", R.drawable.ic_folder),
            Tile("الصور", C.green, "categories:images", R.drawable.ic_image),
            Tile("الفيديو", C.purple, "categories:videos", R.drawable.ic_video),
            Tile("الصوت", C.blue, "categories:audio", R.drawable.ic_audio),
            Tile("المستندات", C.amber, "categories:docs", R.drawable.ic_doc),
            Tile("أرشيف و APK", C.red, "categories:archives", R.drawable.ic_archive),
            Tile("كل الملفات", C.brand, "folders:$root", R.drawable.ic_folder),
            Tile("التطبيقات", C.amber, "apps:", R.drawable.ic_apps),
            Tile("التحليل", C.red, "analysis:", R.drawable.ic_analysis)
        )
        var r: LinearLayout? = null
        tiles.forEachIndexed { i, tile ->
            if (i % 3 == 0) {
                r = row(act)
                body.addView(r, lp(-1, -2))
            }
            val t = col(act)
            t.gravity = android.view.Gravity.CENTER
            t.setPadding(0, act.dpf(16), 0, act.dpf(16))
            val ic = iconView(act, tile.icon, tile.color, 24)
            t.addView(ic)
            val label = tv(act, tile.name, 13f, C.ink, true).apply {
                gravity = android.view.Gravity.CENTER
                textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER
            }
            t.addView(label)
            val tc = card(act, pad = 0)
            tc.addView(t)
            tc.setOnClickListener {
                val (screen, arg) = tile.route.split(":", limit = 2).let { it[0] to it.getOrNull(1) }
                when (screen) {
                    "folders" -> {
                        val f = File(arg!!); if (!f.exists()) f.mkdirs()
                        act.show("folders", arg)
                    }
                    else -> act.show(screen, arg)
                }
            }
            tc.enterAnim((i * 45).toLong())
            r!!.addView(tc, lpm(0, -2, act.dpf(3), act.dpf(3), act.dpf(3), act.dpf(3)).apply { weight = 1f })
        }
    }
}
