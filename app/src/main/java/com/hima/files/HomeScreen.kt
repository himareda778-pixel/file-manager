package com.hima.files

import android.animation.ValueAnimator
import android.provider.MediaStore
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import java.io.File

class HomeScreen(a: MainActivity) : Screen(a) {

    companion object {
        @Volatile private var scanGen = 0
        /** Test-only deterministic storage override: Triple(total, available, free) bytes. */
        @Volatile var statOverride: StorageModel.Input? = null
    }
    override val title = "Malafaty"
    private val body = col(act, act.dpf(16))
    internal val scroll = ScrollView(act)

    init {
        val outer = col(act)
        scroll.addView(body)
        outer.addView(scroll, lp(-1, 0).apply { weight = 1f })
        outer.addView(searchBar(), lpm(-1, -2, act.dpf(16), act.dpf(8), act.dpf(16), act.dpf(16)))
        addView(outer, LayoutParams(-1, -1))
    }

    override fun onShow() {
        body.removeAllViews()
        buildTiles()
        body.addView(spacer(act, 14))
        buildStorage()
        body.addView(spacer(act, 28))
    }

    /** Bottom search bar: opens the name search (files and folders). */
    private fun searchBar(): View {
        val pal = ThemeManager.current(act)
        val c = android.widget.FrameLayout(act)
        c.background = ThemeManager.swatch(pal).also { it.cornerRadius = act.dpf(26).toFloat(); it.setStroke(act.dpf(2), pal.accent2) }
        c.setPadding(act.dpf(20), act.dpf(14), act.dpf(20), act.dpf(14))
        c.addView(tv(act, "بحث عن ملف أو فولدر", 15f, C.ink, true), android.widget.FrameLayout.LayoutParams(-1, -2))
        c.isClickable = true
        c.setOnClickListener { act.show("search") }
        return c
    }

    // منظم التنزيلات removed per user request (2026-11-21): he moves files
    // himself; the pre-download folder choice lives in متصفح التنزيل.

    private fun buildStorage() {
        val c = card(act)
        body.addView(c)
        c.setOnClickListener { act.show("folders", storageRootPath()) }
        val override = statOverride
        if (override != null) { fillStorage(c, override); return }
        // Reading storage walks every MediaStore row (three full scans) and every app's size. That must never
        // run on the UI thread: it stalled the whole app each time Home opened. Read it on a worker thread.
        val wait = col(act)
        wait.addView(tv(act, "بيقرأ التخزين…", 14f, C.sub))
        c.addView(wait)
        loadStorageAsync { input ->
            if (input == null) {
                c.removeAllViews()
                val v = col(act)
                v.addView(tv(act, "قراءة التخزين غير متاحة على هذا الجهاز", 14f, C.sub))
                c.addView(v)
            } else fillStorage(c, input)
        }
    }

    /** Test seam: the thread the storage/media scan ran on. */
    @Volatile internal var lastScanThread: Thread? = null

    /** Phase 1 (no app sizes) and phase 2 (with app sizes, only when usage access is on) both arrive on the UI thread. */
    internal fun loadStorageAsync(done: (StorageModel.Input?) -> Unit) {
        val gen = ++scanGen
        Thread {
            lastScanThread = Thread.currentThread()
            val base = try { readInput(null) } catch (e: Exception) { null }
            if (!alive(gen)) return@Thread
            act.runOnUiThread { if (alive(gen)) done(base) }
            if (base != null && hasUsageAccess()) {
                val apps = try { appsBytes() } catch (e: Exception) { null }
                if (apps != null && alive(gen)) {
                    // every field must be carried over: rebuilding with 8 of 12 dropped the memory-card figures
                    val full = StorageModel.Input(base.capacity, base.partitionTotal, base.free, base.available,
                        base.images, base.video, base.audio, apps, base.sd, base.imagesSd, base.videoSd, base.audioSd)
                    act.runOnUiThread { if (alive(gen)) done(full) }
                }
            }
        }.start()
    }

    // A newer Home build (user left and came back) supersedes older loads: their results are dropped.
    private fun alive(gen: Int) = gen == scanGen && !act.isFinishing && !act.isDestroyed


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
        // MediaStore merges the memory card into every figure; split each media type by volume (user, 2026-11-26).
        val sdRoots = Volumes.sdRoots(act)
        val (imgIn, imgSd) = querySizeSplit(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, sdRoots)
        val (vidIn, vidSd) = querySizeSplit(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, sdRoots)
        val (audIn, audSd) = querySizeSplit(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, sdRoots)
        var sd: StorageModel.Sd? = null
        for (root in sdRoots) {
            val s = try { android.os.StatFs(root) } catch (e: Exception) { null } ?: continue
            if (s.totalBytes <= 0L) continue
            sd = if (sd == null) StorageModel.Sd(s.totalBytes, s.freeBytes, s.availableBytes)
            else StorageModel.Sd(sd.partitionTotal + s.totalBytes, sd.free + s.freeBytes, sd.available + s.availableBytes)
        }
        return StorageModel.Input(capacity, stat.totalBytes, free, stat.availableBytes,
            imgIn, vidIn, audIn, apps, sd, imgSd, vidSd, audSd)
    }

    /** Sum of SIZE over a MediaStore collection, split into (internal storage, memory card) by file path. */
    private fun querySizeSplit(uri: android.net.Uri, sdRoots: List<String>): Pair<Long, Long> {
        if (sdRoots.isEmpty()) return querySize(uri) to 0L
        // DATA is deprecated and comes back null for some rows on Android 10+; VOLUME_NAME still says which
        // volume the row lives on, so a null path no longer counts card bytes as internal.
        val cols = if (android.os.Build.VERSION.SDK_INT >= 29)
            arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.VOLUME_NAME)
        else arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATA)
        return try {
            act.contentResolver.query(uri, cols, null, null, null)?.use { cur ->
                var internal = 0L; var card = 0L
                while (cur.moveToNext()) {
                    val size = cur.getLong(0)
                    val path = cur.getString(1)
                    val volume = if (cols.size > 2) cur.getString(2) else null
                    val onCard = when {
                        path != null -> Volumes.isSd(path, sdRoots)
                        volume != null -> volume != "external_primary"
                        else -> false
                    }
                    if (onCard) card += size else internal += size
                }
                internal to card
            } ?: (0L to 0L)
        } catch (e: Exception) { querySize(uri) to 0L }
    }

    private fun fillStorage(c: android.view.ViewGroup, input: StorageModel.Input) {
        c.removeAllViews()
        val r = StorageModel.compute(input)
        val v = col(act)
        // When a memory card is present its figures get their own block below; label this one as the phone's.
        if (input.sd != null) v.addView(tv(act, "الموبايل", 13f, C.sub, true))
        val head = row(act)
        head.addView(tv(act, "المستخدم " + StorageModel.fmtDec(r.used, r.unit) + " من " + StorageModel.fmtCapacity(r.capacity, r.unit), 17f, C.ink, true), lp(0, -2).apply { weight = 1f })
        head.addView(tv(act, StorageModel.fmtDec(r.available, r.unit) + " متاح", 13f, C.sub))
        v.addView(head)
        v.addView(spacer(act, 4))
        v.addView(tv(act, if (r.capacityFromDevice)
            "السعة المعلنة مقرّبة من الحجم الخام، والمستخدم = المعلنة − المتاح (جيجا عشري). «النظام والمحجوز» تقدير."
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
            lr.addView(tv(act, s.name + " " + StorageModel.fmtDec(s.bytes, r.unit), 11f, C.sub))
            v.addView(lr, lp(-1, -2))
        }
        if (r.appsUnknown) v.addView(tv(act, "حجم التطبيقات غير محسوب: فعّل «الوصول لبيانات الاستخدام» من شاشة التطبيقات، وبيدخل في «غير مصنّف» لحد ما تفعّلها", 11f, C.sub))
        if (r.overlap) v.addView(tv(act, "الفئات بتتداخل شوية (ملفات الوسائط جوه بيانات تطبيقات) فمجموعها أكبر من المستخدم", 11f, C.sub))
        // Memory card gets its own figures so it never merges into the phone's (user, 2026-11-26).
        val sd = input.sd
        if (sd != null) {
            val sr = StorageModel.computeSd(sd, input.imagesSd, input.videoSd, input.audioSd)
            v.addView(spacer(act, 14))
            v.addView(tv(act, "كارت الميموري", 13f, C.sub, true))
            val sh = row(act)
            sh.addView(tv(act, "المستخدم " + StorageModel.fmtDec(sr.used, sr.unit) + " من " + StorageModel.fmtCapacity(sr.capacity, sr.unit), 17f, C.ink, true), lp(0, -2).apply { weight = 1f })
            sh.addView(tv(act, StorageModel.fmtDec(sr.available, sr.unit) + " متاح", 13f, C.sub))
            v.addView(sh)
            v.addView(spacer(act, 10))
            val sbar = row(act)
            val sNames = listOf("صور", "فيديو", "صوت", "ملفات أخرى وغير مصنّف")
            val sCols = intArrayOf(C.blue, C.green, C.amber, C.purple)
            for (s in sr.segs) {
                val w = s.bytes.toFloat() / sr.barTotal
                if (w <= 0.005f) continue
                val idx = sNames.indexOf(s.name).coerceAtLeast(0)
                val seg = View(act).apply { setBackgroundColor(sCols[idx]) }
                sbar.addView(seg, lp(0, act.dpf(10)).apply { weight = w })
            }
            v.addView(sbar, lp(-1, -2))
            v.addView(spacer(act, 8))
            for (s in sr.segs) {
                val lr = row(act)
                lr.gravity = android.view.Gravity.CENTER_VERTICAL
                val idx = sNames.indexOf(s.name).coerceAtLeast(0)
                lr.addView(View(act).apply { setBackgroundColor(sCols[idx]) }, lp(act.dpf(10), act.dpf(10)).apply { marginEnd = act.dpf(8) })
                lr.addView(tv(act, s.name + " " + StorageModel.fmtDec(s.bytes, sr.unit), 11f, C.sub))
                v.addView(lr, lp(-1, -2))
            }
            if (sr.overlap) v.addView(tv(act, "الفئات بتتداخل شوية فمجموعها أكبر من المستخدم", 11f, C.sub))
        }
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
            Tile("التنزيلات", C.blue, "folders:$root/Download", R.drawable.ic_folder),
            Tile("الصور", C.green, "categories:images", R.drawable.ic_image),
            Tile("الفيديو", C.purple, "categories:videos", R.drawable.ic_video),
            Tile("الصوت", C.blue, "categories:audio", R.drawable.ic_audio),
            Tile("المستندات", C.amber, "categories:docs", R.drawable.ic_doc),
            Tile("أرشيف و APK", C.red, "categories:archives", R.drawable.ic_archive),
            Tile("التطبيقات", C.amber, "apps:", R.drawable.ic_apps),
            Tile("التحليل", C.red, "analysis:", R.drawable.ic_analysis),
            Tile("المفضلة", C.amber, "favorites:", R.drawable.ic_star),
            Tile("سلة المحذوفات", C.red, "trash:", R.drawable.ic_trash)
        )
        var r: LinearLayout? = null
        tiles.forEachIndexed { i, tile ->
            if (i % 3 == 0) {
                r = row(act)
                body.addView(r, lp(-1, -2))
            }
            val pal = ThemeManager.current(act)
            val t = col(act)
            t.gravity = android.view.Gravity.CENTER
            t.setPadding(act.dpf(4), 0, act.dpf(4), 0)
            val ic = iconView(act, tile.icon, tile.color, 24)
            t.addView(ic)
            // per-tile fill: each button gets its own vivid gradient from its color (like COLTON's per-theme buttons)
            fun mixc(a: Int, b: Int, k: Float) = android.graphics.Color.rgb(
                (android.graphics.Color.red(a) * (1 - k) + android.graphics.Color.red(b) * k).toInt(),
                (android.graphics.Color.green(a) * (1 - k) + android.graphics.Color.green(b) * k).toInt(),
                (android.graphics.Color.blue(a) * (1 - k) + android.graphics.Color.blue(b) * k).toInt())
            val fillTop = mixc(pal.bgTop, tile.color, 0.25f)
            val fillBottom = mixc(pal.bgBottom, tile.color, 0.70f)
            val label = tv(act, tile.name, 13f, ThemeManager.onFill(pal, mixc(fillTop, fillBottom, 0.6f)), true).apply {
                gravity = android.view.Gravity.CENTER
                textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER
            }
            t.addView(label)
            // COLTON-style button: lively themed gradient, outlined rounded square (not muted)
            val tc = android.widget.FrameLayout(act)
            tc.background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(fillTop, fillBottom)).also {
                it.cornerRadius = act.dpf(18).toFloat()
                it.setStroke(act.dpf(2), tile.color)
            }
            tc.isClickable = true
            t.gravity = android.view.Gravity.CENTER
            tc.addView(t, android.widget.FrameLayout.LayoutParams(-1, -1))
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
            val sq = SquareFrame(act)
            sq.addView(tc, android.widget.FrameLayout.LayoutParams(-1, -1))
            r!!.addView(sq, lpm(0, -2, act.dpf(5), act.dpf(5), act.dpf(5), act.dpf(5)).apply { weight = 1f })
        }
        // keep the last row's tiles the same size as the others
        repeat((3 - tiles.size % 3) % 3) { r!!.addView(View(act), lpm(0, 1, act.dpf(5), 0, act.dpf(5), 0).apply { weight = 1f }) }
    }
}

/** Frame whose height always equals its width: separate square tiles. */
class SquareFrame(ctx: android.content.Context) : android.widget.FrameLayout(ctx) {
    override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(View.MeasureSpec.getSize(w), View.MeasureSpec.EXACTLY))
}
