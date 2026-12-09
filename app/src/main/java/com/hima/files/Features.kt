package com.hima.files

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** User-selectable ordering for file lists. Saved. Default newest first. */
object SortMode {
    private const val KEY = "sort_mode"
    val modes = listOf("new" to "الأحدث", "old" to "الأقدم", "name" to "الاسم", "size" to "الحجم", "type" to "النوع")
    fun get(ctx: Context): String = ctx.getSharedPreferences("fm_settings", Context.MODE_PRIVATE).getString(KEY, "new").let { v -> if (modes.any { it.first == v }) v!! else "new" }
    fun set(ctx: Context, m: String) { ctx.getSharedPreferences("fm_settings", Context.MODE_PRIVATE).edit().putString(KEY, m).apply() }
    fun label(m: String) = modes.first { it.first == m }.second

    private class K(val f: File, val m: Long, val s: Long, val d: Boolean, val n: String)
    /** Stats each file once (a comparator that calls lastModified() hits the disk O(n log n) times). */
    fun apply(files: List<File>, mode: String, foldersFirst: Boolean = false): List<File> {
        val ks = files.map { K(it, it.lastModified(), if (it.isFile) it.length() else 0L, it.isDirectory, it.name.lowercase()) }
        val cmp: Comparator<K> = when (mode) {
            "old" -> compareBy<K> { it.m }.thenBy { it.n }
            "name" -> compareBy<K> { it.n }
            "size" -> compareByDescending<K> { it.s }.thenBy { it.n }
            "type" -> compareBy<K> { if (it.d) "" else it.n.substringAfterLast('.', "") }.thenBy { it.n }
            else -> compareByDescending<K> { it.m }.thenBy { it.n }
        }
        val c2 = if (foldersFirst) compareByDescending<K> { it.d }.then(cmp) else cmp
        return ks.sortedWith(c2).map { it.f }
    }
}

/** Favorite folders (paths), saved. */
object FavStore {
    private const val KEY = "fav_folders"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("fm_settings", Context.MODE_PRIVATE)
    fun list(ctx: Context): List<String> = (prefs(ctx).getStringSet(KEY, emptySet()) ?: emptySet()).toList().sortedBy { File(it).name.lowercase() }
    fun has(ctx: Context, path: String) = (prefs(ctx).getStringSet(KEY, emptySet()) ?: emptySet()).contains(path)
    fun toggle(ctx: Context, path: String): Boolean {
        val s = HashSet(prefs(ctx).getStringSet(KEY, emptySet()) ?: emptySet())
        val added = if (s.contains(path)) { s.remove(path); false } else { s.add(path); true }
        prefs(ctx).edit().putStringSet(KEY, s).apply()
        return added
    }
}

/** Run slow file work off the UI thread (tests run it inline). */
/** Folder child count, computed off the UI thread so big folders don't stall the list. */
fun lazyCount(act: MainActivity, dir: File, into: android.widget.TextView) {
    into.text = ""
    Work.run(act, { dir.list()?.size ?: 0 }) { n -> into.text = ar("$n") + " عنصر" }
}

object Work {
    @Volatile var inlineForTests = false
    /** A small fixed pool. One raw Thread per row started up to 150 threads on a full folder page, which can
     *  end in "unable to create native thread" on a low-end phone. Daemon threads: they never hold the app. */
    private val pool: java.util.concurrent.ExecutorService by lazy {
        java.util.concurrent.Executors.newFixedThreadPool(4) { r ->
            Thread(r, "fm-work").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
        }
    }
    fun <T> run(act: MainActivity, work: () -> T, done: (T) -> Unit) {
        if (inlineForTests) { done(work()); return }
        pool.execute {
            try { val r = work(); act.runOnUiThread { done(r) } } catch (e: Exception) { }
        }
    }
}

fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "pdf" -> "application/pdf"
    "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"; "gif" -> "image/gif"; "webp" -> "image/webp"
    "mp4" -> "video/mp4"; "mkv" -> "video/x-matroska"; "webm" -> "video/webm"; "3gp" -> "video/3gpp"
    "mp3" -> "audio/mpeg"; "wav" -> "audio/wav"; "m4a" -> "audio/mp4"; "ogg" -> "audio/ogg"; "flac" -> "audio/flac"
    "txt" -> "text/plain"; "csv" -> "text/csv"
    "zip" -> "application/zip"; "apk" -> "application/vnd.android.package-archive"
    "doc" -> "application/msword"; "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "xls" -> "application/vnd.ms-excel"; "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    "ppt" -> "application/vnd.ms-powerpoint"; "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    else -> "*/*"
}

/** Share files out to other apps (folders can't be shared; the caller is told). */
fun shareFiles(act: MainActivity, files: List<File>) {
    val ok = files.filter { FileOps.isSafeRegularFile(it) }
    if (ok.isEmpty()) { Toast.makeText(act, "الفولدرات مش بتتشارك، اختار ملفات", Toast.LENGTH_SHORT).show(); return }
    if (ok.size < files.size) Toast.makeText(act, "اتشاركت الملفات بس، الفولدرات اتخطّت", Toast.LENGTH_SHORT).show()
    try {
        val uris = ArrayList(ok.map { FileProvider.getUriForFile(act, "com.hima.files.provider", it) })
        val types = ok.map { mimeOf(it.name) }.distinct()
        val type = if (types.size == 1) types[0] else if (types.all { it.substringBefore('/') == types[0].substringBefore('/') }) types[0].substringBefore('/') + "/*" else "*/*"
        val i = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            this.type = type
            if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris[0]) else putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = android.content.ClipData.newRawUri("", uris[0]).also { c -> for (u in uris.drop(1)) c.addItem(android.content.ClipData.Item(u)) }
        }
        act.startActivity(Intent.createChooser(i, "شارك").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(act, "مقدرتش أشارك الملف", Toast.LENGTH_SHORT).show()
    }
}

/** Real photo/video previews for the square layouts. Decoded off the UI thread, cached, falls back to the type icon. */
object Thumbs {
    @Volatile var inlineForTests = false
    private val cache = object : android.util.LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
    private val imgExt = FileOps.categoryExts["images"]!! - "svg" - "heic"
    private val vidExt = FileOps.categoryExts["videos"]!!
    fun isMedia(f: File): Boolean { val e = f.extension.lowercase(); return f.isFile && (e in imgExt || e in vidExt) }

    fun decode(f: File, px: Int): Bitmap? = try {
        val e = f.extension.lowercase()
        if (e in imgExt) {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, o)
            var s = 1
            while (o.outWidth / (s * 2) >= px && o.outHeight / (s * 2) >= px) s *= 2
            BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
        } else {
            val r = android.media.MediaMetadataRetriever()
            try { r.setDataSource(f.absolutePath); r.getFrameAtTime(0, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC) } finally { try { r.release() } catch (_: Exception) {} }
        }
    } catch (e: Throwable) { null }

    /** Returns true if a cached/inline bitmap was applied immediately. */
    fun load(f: File, v: ImageView, px: Int) {
        val key = f.absolutePath + "|" + f.lastModified()
        v.tag = key
        fun apply(b: Bitmap) {
            v.clearColorFilter(); v.setPadding(0, 0, 0, 0)
            v.scaleType = ImageView.ScaleType.CENTER_CROP
            val rd = androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(v.resources, b)
            rd.cornerRadius = v.resources.displayMetrics.density * 12f
            v.background = null; v.clipToOutline = false
            v.setImageDrawable(rd)
        }
        cache.get(key)?.let { apply(it); return }
        val job = Runnable {
            val b = decode(f, px)
            if (b != null) {
                cache.put(key, b)
                v.post { if (v.tag == key) apply(b) }
            }
        }
        if (inlineForTests) job.run() else pool.execute(job)
    }
}

/** Multi-select state shared by the folders and categories screens. */
class Selection {
    var active = false
    val items = LinkedHashSet<String>()
    fun has(f: File) = items.contains(f.absolutePath)
    fun toggle(f: File) { if (!items.remove(f.absolutePath)) items.add(f.absolutePath) }
    fun clear() { items.clear(); active = false }
    fun files(): List<File> = items.map { File(it) }.filter { it.exists() }
}

/** What the folder picker should do with the chosen files (set just before opening the picker). */
object PickerRequest {
    @Volatile var files: List<File> = emptyList()
    @Volatile var copy = false
}

/** Bar shown while selecting: move, copy, share, delete (to trash). */
class SelectionBar(private val act: MainActivity, private val sel: Selection, private val onDone: () -> Unit) : LinearLayout(act) {
    private val count = tv(act, "", 13f, C.ink, true)
    init {
        orientation = VERTICAL
        tag = "selection_bar"
        setPadding(act.dpf(10), act.dpf(8), act.dpf(10), act.dpf(10))
        background = android.graphics.drawable.GradientDrawable().apply { setColor(C.card); setStroke(act.dpf(1), C.cardStroke); cornerRadii = floatArrayOf(act.dpf(18).toFloat(), act.dpf(18).toFloat(), act.dpf(18).toFloat(), act.dpf(18).toFloat(), 0f, 0f, 0f, 0f) }
        addView(count, lpm(-1, -2, act.dpf(6), 0, act.dpf(6), act.dpf(4)))
        val r = row(act)
        fun b(label: String, color: Int, tagName: String, action: () -> Unit) {
            val bt = btn(act, label, false, color)
            bt.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
            bt.minHeight = act.dpf(40); bt.minimumHeight = act.dpf(40)
            bt.setPadding(act.dpf(2), 0, act.dpf(2), 0)
            bt.tag = tagName
            bt.setOnClickListener { if (sel.items.isEmpty()) Toast.makeText(act, "اختار ملف الأول", Toast.LENGTH_SHORT).show() else action() }
            r.addView(bt, lpm(0, -2, act.dpf(2), 0, act.dpf(2), 0).apply { weight = 1f })
        }
        b("نقل", C.brand, "sel_move") { PickerRequest.files = sel.files(); PickerRequest.copy = false; sel.clear(); act.show("picker", "multi") }
        b("نسخ", C.brand, "sel_copy") { PickerRequest.files = sel.files(); PickerRequest.copy = true; sel.clear(); act.show("picker", "multi") }
        b("مشاركة", C.blue, "sel_share") { shareFiles(act, sel.files()) }
        b("حذف", C.red, "sel_delete") { confirmTrash() }
        addView(r, lp(-1, -2))
        update()
    }
    fun update() {
        visibility = if (sel.active) View.VISIBLE else View.GONE
        count.text = "تم تحديد " + ar("${sel.items.size}")
    }
    private fun confirmTrash() {
        val files = sel.files()
        AlertDialog.Builder(act).setTitle("حذف").setMessage("هتتنقل " + ar("${files.size}") + " عنصر لسلة المحذوفات. تقدر ترجّعهم منها، ومفيش مسح تلقائي.")
            .setPositiveButton("انقل للسلة") { _, _ -> trashAll(act, files) { sel.clear(); onDone() } }
            .setNegativeButton("إلغاء", null).show()
    }
}

fun trashAll(act: MainActivity, files: List<File>, done: () -> Unit) {
    Work.run(act, { files.map { it to Trash.moveToTrash(it) } }) { res ->
        val okN = res.count { it.second.first }
        val bad = res.firstOrNull { !it.second.first }
        Toast.makeText(act, if (bad == null) "اتنقل " + ar("$okN") + " للسلة" else "اتنقل " + ar("$okN") + "، وفشل " + ar("${res.size - okN}") + ": " + (bad.second.second ?: ""), Toast.LENGTH_LONG).show()
        done()
    }
}

/** Chips row: layout, sort, select (and favorite for a folder). */
fun fileToolbar(act: MainActivity, sel: Selection, favPath: String?, onChange: () -> Unit): View {
    val hs = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false }
    val r = row(act)
    fun add(v: View) { r.addView(v, lpm(-2, -2, 0, 0, act.dpf(8), 0)) }
    add(ViewMode.toggle(act, onChange))
    add(chip(act, "⇅ " + SortMode.label(SortMode.get(act)), C.brand, C.card).apply {
        tag = "sort_chip"
        setOnClickListener {
            val cur = SortMode.get(act)
            AlertDialog.Builder(act).setTitle("ترتيب حسب")
                .setSingleChoiceItems(SortMode.modes.map { it.second }.toTypedArray(), SortMode.modes.indexOfFirst { it.first == cur }) { d, i ->
                    SortMode.set(act, SortMode.modes[i].first); d.dismiss(); onChange()
                }.show()
        }
    })
    add(chip(act, if (sel.active) "✕ إلغاء التحديد" else "☑ تحديد", if (sel.active) C.red else C.brand, C.card).apply {
        tag = "select_chip"
        setOnClickListener { if (sel.active) sel.clear() else sel.active = true; onChange() }
    })
    if (favPath != null) {
        val fav = FavStore.has(act, favPath)
        add(chip(act, if (fav) "★ في المفضلة" else "☆ مفضلة", if (fav) C.amber else C.brand, C.card).apply {
            tag = "fav_chip"
            setOnClickListener { val added = FavStore.toggle(act, favPath); Toast.makeText(act, if (added) "اتضاف للمفضلة" else "اتشال من المفضلة", Toast.LENGTH_SHORT).show(); onChange() }
        })
    }
    hs.addView(r)
    return hs
}

fun markSelected(c: com.google.android.material.card.MaterialCardView, on: Boolean) {
    if (on) { c.strokeColor = C.brand; c.strokeWidth = (c.resources.displayMetrics.density * 3).toInt() }
}

/** المفضلة: favorite folders. */
class FavoritesScreen(a: MainActivity) : Screen(a) {
    override val title = "المفضلة"
    private val body = col(act, act.dpf(16))
    init { val s = ScrollView(act); s.addView(body); addView(s) }
    override fun onShow() {
        body.removeAllViews()
        val favs = FavStore.list(act)
        if (favs.isEmpty()) body.addView(tv(act, "مفيش فولدرات في المفضلة. افتح أي فولدر واضغط «☆ مفضلة».", 14f, C.sub))
        for (p in favs) {
            val d = File(p)
            val c = card(act, pad = 12)
            val r = row(act); r.gravity = Gravity.CENTER_VERTICAL
            r.addView(iconView(act, R.drawable.ic_folder, C.amber, 22))
            val t = col(act)
            t.addView(tv(act, d.name + if (!d.isDirectory) " (مش موجود)" else "", 15f, C.ink, true))
            t.addView(tv(act, d.absolutePath.removePrefix(storageRootPath()).ifEmpty { "/" }, 11f, C.sub))
            r.addView(t, lp(0, -2).apply { weight = 1f; marginStart = act.dpf(10) })
            r.addView(tv(act, "★", 22f, C.amber, true).apply {
                tag = "fav_remove"
                setPadding(act.dpf(10), act.dpf(4), act.dpf(10), act.dpf(4))
                setOnClickListener { FavStore.toggle(act, p); onShow() }
            })
            c.addView(r)
            c.setOnClickListener { if (d.isDirectory) act.show("folders", p) else Toast.makeText(act, "الفولدر ده مش موجود", Toast.LENGTH_SHORT).show() }
            body.addView(c); body.addView(spacer(act, 8))
        }
        body.addView(spacer(act, 24))
    }
}

/** سلة المحذوفات: restore or delete forever, only by the user's own tap. */
class TrashScreen(a: MainActivity) : Screen(a) {
    override val title = "سلة المحذوفات"
    private val body = col(act, act.dpf(16))
    init { val s = ScrollView(act); s.addView(body); addView(s) }
    override fun onShow() { reload() }

    private fun reload() {
        body.removeAllViews()
        val items = Trash.list()
        body.addView(tv(act, "الملفات هنا محفوظة لحد ما تمسحها بنفسك. مفيش مسح تلقائي.", 12f, C.sub))
        body.addView(spacer(act, 8))
        if (items.isEmpty()) { body.addView(tv(act, "السلة فاضية", 15f, C.ink, true)); return }
        body.addView(tv(act, ar("${items.size}") + " عنصر · " + fmtSize(Trash.totalBytes()), 13f, C.ink, true))
        body.addView(spacer(act, 8))
        val empty = btn(act, "تفريغ السلة", false, C.red)
        empty.tag = "trash_empty"
        empty.setOnClickListener {
            AlertDialog.Builder(act).setTitle("تفريغ السلة").setMessage("هتمسح " + ar("${items.size}") + " عنصر نهائيًا. مفيش تراجع بعد كده.")
                .setPositiveButton("امسح الكل نهائيًا") { _, _ -> val n = Trash.emptyAll(); Toast.makeText(act, "اتمسح " + ar("$n"), Toast.LENGTH_SHORT).show(); reload() }
                .setNegativeButton("إلغاء", null).show()
        }
        body.addView(empty, lp(-1, -2))
        body.addView(spacer(act, 10))
        for (item in items) body.addView(itemRow(item))
        body.addView(spacer(act, 24))
    }

    private fun itemRow(item: Trash.Item): View {
        val c = card(act, pad = 12)
        val v = col(act)
        v.addView(tv(act, item.file.name, 15f, C.ink, true))
        val date = SimpleDateFormat("d MMM HH:mm", Locale("ar")).format(Date(item.deletedAt))
        v.addView(tv(act, (if (item.file.isDirectory) "" else fmtSize(Trash.sizeOf(item.file)) + " · ") + "اتحذف " + date, 12f, C.sub))
        v.addView(tv(act, "كان في: " + (File(item.origPath).parent ?: "").removePrefix(storageRootPath()).ifEmpty { "/" }, 11f, C.sub))
        v.addView(spacer(act, 8))
        val r = row(act)
        val back = btn(act, "استرجاع", true, C.brand); back.tag = "trash_restore"
        back.setOnClickListener {
            val (f, err) = Trash.restore(item)
            Toast.makeText(act, if (f != null) "اترجّع في " + (f.parent ?: "").removePrefix(storageRootPath()).ifEmpty { "/" } else (err ?: "فشل"), Toast.LENGTH_LONG).show(); reload()
        }
        val del = btn(act, "حذف نهائي", false, C.red); del.tag = "trash_delete"
        del.setOnClickListener {
            AlertDialog.Builder(act).setTitle("حذف نهائي").setMessage("تمسح «${item.file.name}» نهائيًا؟ مفيش تراجع.")
                .setPositiveButton("امسح") { _, _ -> Toast.makeText(act, if (Trash.deleteForever(item)) "اتمسح" else "المسح فشل", Toast.LENGTH_SHORT).show(); reload() }
                .setNegativeButton("إلغاء", null).show()
        }
        r.addView(back, lpm(0, -2, 0, 0, act.dpf(6), 0).apply { weight = 1f })
        r.addView(del, lp(0, -2).apply { weight = 1f })
        v.addView(r, lp(-1, -2))
        c.addView(v)
        return c.let { w -> col(act).also { cc -> cc.addView(w); cc.addView(spacer(act, 8)) } }
    }
}
