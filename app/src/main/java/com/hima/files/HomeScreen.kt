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
        @Volatile var statOverride: Triple<Long, Long, Long>? = null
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
        body.addView(spacer(act, 14))
        buildOrganizer()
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

    private fun buildOrganizer() {
        val dl = File(storageRoot(), "Download")
        val latest = dl.listFiles()?.filter { it.isFile && !it.name.startsWith(".") }?.maxByOrNull { it.lastModified() }
        if (latest == null) return
        val c = card(act)
        val v = col(act)
        v.addView(tv(act, "منظم التنزيلات", 13f, C.sub))
        v.addView(spacer(act, 8))
        v.addView(tv(act, latest.name, 16f, C.ink, true))
        v.addView(tv(act, fmtSize(latest.length()) + " · في التنزيلات", 13f, C.sub))
        v.addView(spacer(act, 10))
        v.addView(tv(act, "تحب أنقله فين؟", 13f, C.ink))
        v.addView(spacer(act, 8))
        val chips = row(act)
        val targets = listOf("صور", "فيديوهات", "مستندات", "مذاكرة")
        for (t in targets) {
            val ch = chip(act, t, C.blue, C.blueSoft)
            ch.setOnClickListener { moveLatest(latest, t) }
            chips.addView(ch, lpm(-2, -2, 0, 0, act.dpf(8), 0))
        }
        v.addView(chips)
        c.addView(v)
        body.addView(c)
    }

    private fun moveLatest(f: File, folderName: String) {
        val (dest, derr) = FileOps.createFolder(storageRoot(), folderName)
        val (ok, merr) = if (dest != null) FileOps.move(f, dest) else false to derr
        act.runOnUiThread {
            body.removeAllViews()
            val done = card(act, bgColor = C.greenSoft)
            val v = col(act)
            v.addView(tv(act, "✓", 22f, C.green, true))
            v.addView(tv(act, if (ok) "انتقل بنجاح — الملف بقى في «$folderName»." else (merr ?: "مقدرتش أنقل الملف."), 15f, C.green, true))
            if (ok) {
                v.addView(spacer(act, 8))
                val open = btn(act, "افتح الفولدر", false, C.green)
                open.setOnClickListener { act.show("folders", File(storageRoot(), folderName).absolutePath) }
                v.addView(open, lp(-2, -2))
            }
            done.addView(v)
            body.addView(done)
            body.addView(spacer(act, 14))
            buildStorage()
            body.addView(spacer(act, 14))
            buildTiles()
            body.addView(spacer(act, 24))
        }
    }

    private fun buildStorage() {
        val c = card(act)
        val v = col(act)
        val (total, available, free) = statOverride ?: run {
            val stat = android.os.StatFs(storageRootPath())
            Triple(stat.totalBytes, stat.availableBytes, stat.freeBytes)
        }
        // never display invented zero capacity: a failed/empty StatFs read shows unavailable
        if (total <= 0L) {
            v.addView(tv(act, "قراءة التخزين غير متاحة على هذا الجهاز", 14f, C.sub))
            c.addView(v)
            body.addView(c)
            return
        }
        val used = total - free

        val sizes = LongArray(4) // images, video, audio, other
        sizes[0] = querySize(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        sizes[1] = querySize(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        sizes[2] = querySize(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        var other = used - sizes[0] - sizes[1] - sizes[2]
        if (other < 0) other = 0
        sizes[3] = other

        val head = row(act)
        head.addView(tv(act, "المستخدم " + ar(String.format("%.1f", used / 1073741824.0)) + " من " + ar(String.format("%.0f", total / 1073741824.0)) + " جيجا", 20f, C.ink, true), lp(0, -2).apply { weight = 1f })
        head.addView(tv(act, fmtSize(available) + " متاح", 13f, C.sub))
        v.addView(head)
        v.addView(spacer(act, 4))
        // StatFs (Android API docs): availableBytes = free and usable by apps;
        // freeBytes = free including system-reserved blocks apps can't use.
        v.addView(tv(act, "المتاح للتطبيقات: " + fmtSize(available) + " · الفاضي شامل محجوز النظام: " + fmtSize(free), 11f, C.sub))
        v.addView(spacer(act, 10))

        // segmented bar
        val bar = row(act)
        val segCols = intArrayOf(C.blue, C.green, C.amber, C.purple)
        for (i in 0..3) {
            val w = if (used > 0) sizes[i].toFloat() / used else 0f
            if (w <= 0.005f) continue
            val seg = View(act).apply { setBackgroundColor(segCols[i]) }
            bar.addView(seg, lp(0, act.dpf(10)).apply { weight = w })
        }
        v.addView(bar, lp(-1, -2))
        v.addView(spacer(act, 8))
        val legend = row(act)
        val names = arrayOf("صور", "فيديو", "صوت", "أخرى")
        for (i in 0..3) {
            if (sizes[i] <= 0) continue
            legend.addView(tv(act, names[i] + " " + fmtSize(sizes[i]), 11f, C.sub), lpm(-2, -2, 0, 0, act.dpf(10), 0))
        }
        v.addView(legend)
        c.addView(v)
        body.addView(c)

        // animate bar
        c.post {
            val anim = ValueAnimator.ofFloat(0f, 1f).setDuration(400)
            anim.addUpdateListener { c.alpha = it.animatedValue as Float }
            anim.start()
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
            Tile("التنزيلات", C.blue, "folders:$root/Download", R.drawable.ic_download),
            Tile("أحدث التنزيلات", C.blue, "recent:", R.drawable.ic_recent),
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
