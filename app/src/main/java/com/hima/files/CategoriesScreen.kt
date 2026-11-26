package com.hima.files

import android.content.Intent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Type-based category browsing (Samsung My Files style): real device files
 * grouped by kind, newest first. Rows open the file or jump to its folder.
 */
class CategoriesScreen(a: MainActivity, startCategory: String?) : Screen(a) {

    companion object {
        /** Test seam: when set, scans this root instead of the device storage. */
        @Volatile var fixtureRoot: File? = null

        class CatMeta(val name: String, val color: Int, val soft: Int, val icon: Int)

        val categories = linkedMapOf(
            "images" to CatMeta("صور", C.green, C.greenSoft, R.drawable.ic_image),
            "videos" to CatMeta("فيديو", C.purple, C.purpleSoft, R.drawable.ic_video),
            "audio" to CatMeta("صوت", C.blue, C.blueSoft, R.drawable.ic_audio),
            "docs" to CatMeta("مستندات", C.amber, C.amberSoft, R.drawable.ic_doc),
            "archives" to CatMeta("أرشيف و APK", C.red, C.redSoft, R.drawable.ic_archive),
        )
    }

    override val title = "التصنيفات"
    private var category: String = if (startCategory in categories.keys) startCategory!! else "images"
    private var shown = 300
    private var lastScan: FileOps.CategoryScan? = null
    private var sortedFiles: List<File> = emptyList()
    private var sortedMode: String = ""
    /** Memory-card filter for media categories: "all" | "phone" | "sd" (user, 2026-11-26: card must not merge with the phone). */
    private var volFilter = "all"
    private var sdRoots: List<String> = emptyList()
    private val body = col(act, act.dpf(16))
    private val scroll = ScrollView(act)
    private val chipsRow = row(act)
    private val listCol = col(act)
    private val countView = tv(act, "", 13f, C.sub)
    private val toolbarHolder = FrameLayout(act)
    private val sel = Selection()
    private val bar = SelectionBar(act, sel) { rescan() }

    init {
        scroll.addView(body)
        addView(scroll)
        addView(bar, LayoutParams(-1, -2, android.view.Gravity.BOTTOM))
        val hsv = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false }
        hsv.addView(chipsRow)
        body.addView(hsv, lp(-1, -2))
        body.addView(spacer(act, 10))
        body.addView(countView)
        body.addView(spacer(act, 6))
        body.addView(toolbarHolder, lp(-1, -2))
        body.addView(spacer(act, 8))
        body.addView(listCol)
        body.addView(spacer(act, 110))
    }

    override fun onShow() {
        buildChips()
        rescan()
    }

    private fun buildChips() {
        chipsRow.removeAllViews()
        for ((key, meta) in categories) {
            val selected = key == category
            val ch = chip(
                act, meta.name,
                if (selected) meta.color else C.sub,
                if (selected) meta.soft else C.card,
            )
            ch.setOnClickListener {
                if (category != key) {
                    category = key
                    buildChips()
                    rescan()
                }
            }
            chipsRow.addView(ch, lpm(-2, -2, 0, 0, act.dpf(8), 0))
        }
    }

    private fun refreshToolbar() {
        toolbarHolder.removeAllViews()
        toolbarHolder.addView(fileToolbar(act, sel, null) { resortAsync(category) })
        bar.update()
    }

    private fun rescan() {
        val root = fixtureRoot ?: storageRoot()
        listCol.removeAllViews()
        refreshToolbar()
        countView.text = "بيحمّل…"
        val p = progress(act)
        listCol.addView(p, lp(-2, -2))
        val cat = category
        shown = 300
        if (fixtureRoot != null) {
            // deterministic path for tests: scan on the calling thread
            sdRoots = Volumes.sdRoots(act)
            lastScan = scanFor(root, cat)
            val mode = SortMode.get(act)
            sortedFiles = if (mediaState == "index" && mode == "new") lastScan!!.files else SortMode.apply(lastScan!!.files, mode)
            sortedMode = mode
            showResults(cat)
            return
        }
        thread {
            sdRoots = Volumes.sdRoots(act)
            val scan = scanFor(root, cat)
            // Sorting a huge library (tens of thousands of files) stats every file; it must NOT run on the UI
            // thread — it froze the app until the system killed it when opening big photo/video tabs.
            val mode = SortMode.get(act)
            val sorted = if (mediaState == "index" && mode == "new") scan.files else SortMode.apply(scan.files, mode)
            act.runOnUiThread {
                if (category == cat) {
                    lastScan = scan
                    sortedFiles = sorted
                    sortedMode = mode
                    showResults(cat)
                }
            }
        }
    }

    /** Re-sort off the UI thread (sort chip changes the mode; scans keep their own sort). */
    private fun resortAsync(cat: String) {
        val scan = lastScan ?: return showResults(cat)
        val mode = SortMode.get(act)
        if (mode == sortedMode) return showResults(cat)
        thread {
            val sorted = SortMode.apply(scan.files, mode)
            act.runOnUiThread {
                if (category == cat) {
                    sortedFiles = sorted
                    sortedMode = mode
                    showResults(cat)
                }
            }
        }
    }

    /** index = MediaStore rows; empty = index readable but has none; unreadable = query failed; walk = folder scan (tests, or the user's opt-in). */
    private var mediaState = "walk"
    private val walkOptIn = HashSet<String>()
    private fun scanFor(root: File, cat: String): FileOps.CategoryScan {
        val media = MediaIndex.supports(cat)
        val useIndex = media && !walkOptIn.contains(cat) && (fixtureRoot == null || MediaIndex.testSource != null)
        if (useIndex) {
            val rows = MediaIndex.filesFor(act, cat)
            return when {
                rows == null -> { mediaState = "unreadable"; FileOps.CategoryScan(emptyList(), false) }
                rows.isEmpty() -> { mediaState = "empty"; FileOps.CategoryScan(emptyList(), false) }
                else -> { mediaState = "index"; FileOps.CategoryScan(rows, false) }
            }
        }
        mediaState = "walk"
        return try { FileOps.scanCategory(root, cat, respectNoMedia = media) } catch (e: Exception) { FileOps.CategoryScan(emptyList(), false) }
    }

    private fun mediaNotice(cat: String): View? {
        if (!MediaIndex.supports(cat)) return null
        val c = card(act, bgColor = C.amberSoft); val v = col(act)
        when (mediaState) {
            "unreadable" -> {
                v.addView(tv(act, "مقدرتش أقرا مكتبة الوسائط. اتأكد إن الوصول لكل الملفات مفعّل.", 13f, AMBER_INK_CAT, true))
                val b1 = btn(act, "افتح شاشة الوصول", false, C.brand); b1.tag = "media_access"; b1.setOnClickListener { act.openAllFilesAccessSettings() }
                val b2 = btn(act, "اعرض من فحص الفولدرات (ممكن يطلّع ملفات مش ظاهرة في المعرض)", false, C.red); b2.tag = "media_walk"
                b2.setOnClickListener { walkOptIn.add(cat); rescan() }
                v.addView(spacer(act, 8)); v.addView(b1, lp(-1, -2)); v.addView(spacer(act, 8)); v.addView(b2, lp(-1, -2))
            }
            "empty" -> v.addView(tv(act, "مكتبة الوسائط مفيهاش " + (categories[cat]?.name ?: "") + " دلوقتي. مش بعرض ملفات من فولدرات مخفية.", 13f, AMBER_INK_CAT, true))
            "walk" -> v.addView(tv(act, "العرض ده من فحص الفولدرات المباشر، مش من مكتبة الوسائط.", 13f, AMBER_INK_CAT, true))
            else -> return null
        }
        c.addView(v); return c
    }

    private fun showResults(cat: String) {
        val root = fixtureRoot ?: storageRoot()
        refreshToolbar()
        val scan = lastScan ?: return
        val baseFiles = if (sortedMode == SortMode.get(act)) sortedFiles else scan.files
        val filtered = if (MediaIndex.supports(cat) && sdRoots.isNotEmpty() && volFilter != "all")
            baseFiles.filter { Volumes.isSd(it.absolutePath, sdRoots) == (volFilter == "sd") }
        else baseFiles
        val total = filtered.size
        val shownFiles = filtered.take(shown)
        listCol.removeAllViews()
        refreshToolbar()
        mediaNotice(cat)?.let { listCol.addView(it); listCol.addView(spacer(act, 8)) }
        volumeChips(cat)?.let { listCol.addView(it); listCol.addView(spacer(act, 6)) }
        countView.text = "عرض " + ar("${shownFiles.size}") + " من " + ar("$total") + " · " + (categories[cat]?.name ?: "") + (if (MediaIndex.supports(cat)) (if (mediaState == "index") " · من مكتبة الوسائط" else if (mediaState == "walk") " · من فحص الفولدرات" else "") else "")
        if (scan.truncated) {
            val note = card(act, bgColor = C.amberSoft)
            val v = col(act)
            v.addView(tv(act, "الفحص وقف عند " + ar("$total") + " ملف — يمكن في ملفات أقدم مش ظاهرة في القايمة دي.", 13f, C.amber, true))
            note.addView(v)
            listCol.addView(note)
            listCol.addView(spacer(act, 8))
        }
        if (shownFiles.isEmpty() && (mediaState == "unreadable" || mediaState == "empty")) return
        if (shownFiles.isEmpty()) {
            val empty = card(act)
            val v = col(act)
            v.addView(tv(act, "مفيش ملفات من النوع ده ظاهرة على التخزين", 15f, C.ink, true))
            v.addView(spacer(act, 6))
            v.addView(tv(act, "لو متأكد إن عندك ملفات، راجع إن صلاحية «الوصول لكل الملفات» متفعلة للتطبيق من إعدادات النظام.", 13f, C.sub))
            empty.addView(v)
            listCol.addView(empty)
            return
        }
        if (ViewMode.isGrid(act)) {
            val m = categories[cat] ?: CatMeta("", C.blue, C.blueSoft, R.drawable.ic_file)
            listCol.addView(ViewMode.grid(act, shownFiles, { Triple(m.icon, m.color, m.soft) },
                { fmtSize(it.length()) }, { tapFile(it) },
                { if (!sel.active) act.show("folders", it.parentFile?.absolutePath ?: storageRootPath()) },
                { sel.has(it) }))
            listCol.addView(tv(act, "اضغط مطوّلًا على أي مربع لفتح فولدره", 11f, C.sub))
        } else {
            listCol.addView(tv(act, "اضغط مطوّلًا على أي ملف لفتح فولدره", 11f, C.sub))
            for (f in shownFiles) listCol.addView(fileRow(f, root))
        }
        if (total > shownFiles.size) {
            listCol.addView(spacer(act, 4))
            val more = btn(act, "عرض أكثر (" + ar("${total - shownFiles.size}") + " باقي)", false, C.brand)
            more.setOnClickListener {
                shown += 300
                showResults(cat)
            }
            listCol.addView(more, lp(-1, -2))
        }
    }

    /** «الكل / الموبايل / كارت الميموري» filter for media categories when a memory card exists. */
    private fun volumeChips(cat: String): View? {
        if (!MediaIndex.supports(cat) || sdRoots.isEmpty()) return null
        val r = row(act)
        val opts = listOf("all" to "الكل", "phone" to "الموبايل", "sd" to "كارت الميموري")
        for ((key, label) in opts) {
            val ch = chip(act, label, if (volFilter == key) C.brand else C.sub, if (volFilter == key) C.card else C.card)
            ch.tag = "vol_" + key
            ch.setOnClickListener {
                if (volFilter != key) {
                    volFilter = key
                    shown = 300
                    showResults(category)
                }
            }
            r.addView(ch, lpm(-2, -2, 0, 0, act.dpf(8), 0))
        }
        val hsv = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false }
        hsv.addView(r)
        return hsv
    }

    private fun fileRow(f: File, root: File): View {
        val meta = categories[category] ?: CatMeta("", C.blue, C.blueSoft, R.drawable.ic_file)
        val c = card(act, pad = 12)
        val r = row(act)
        val ic = iconView(act, meta.icon, meta.color, 20).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = act.dpf(10).toFloat(); setColor(meta.soft)
            }
        }
        r.addView(ic, lp(act.dpf(42), act.dpf(42)))
        val texts = col(act)
        texts.addView(tv(act, (if (sel.has(f)) "✓ " else "") + f.name, 15f, C.ink))
        val parentRel = f.parentFile?.absolutePath?.removePrefix(root.absolutePath)?.trim('/')?.ifEmpty { "التخزين" } ?: ""
        val date = SimpleDateFormat("d MMM", Locale("ar")).format(Date(f.lastModified()))
        val where = if (Volumes.isSd(f.absolutePath, sdRoots)) " · كارت الميموري" else ""
        texts.addView(tv(act, fmtSize(f.length()) + " · " + date + where, 12f, C.sub))
        texts.addView(tv(act, parentRel, 11f, C.sub))
        r.addView(texts, lp(0, -2).apply { weight = 1f; marginStart = act.dpf(12) })
        c.addView(r)
        markSelected(c, sel.has(f))
        c.setOnClickListener { tapFile(f) }
        c.setOnLongClickListener { if (!sel.active) act.show("folders", f.parentFile?.absolutePath ?: storageRootPath()); true }
        val wrap = col(act)
        wrap.addView(c)
        wrap.addView(spacer(act, 8))
        return wrap
    }

    private fun tapFile(f: File) {
        if (sel.active) { val y = scroll.scrollY; sel.toggle(f); showResults(category); scroll.post { scroll.scrollTo(0, y) } } else openFile(f)
    }

    private fun openFile(f: File) {
        act.openFileSmart(f)
    }

    private fun guessMime(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "txt" -> "text/plain"
            "zip" -> "application/zip"
            "apk" -> "application/vnd.android.package-archive"
            else -> "*/*"
        }
    }
}

private const val AMBER_INK_CAT = 0xFF3B2A00.toInt()
