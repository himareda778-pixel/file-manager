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
        toolbarHolder.addView(fileToolbar(act, sel, null) { showResults(category) })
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
            lastScan = try { FileOps.scanCategory(root, cat) } catch (e: Exception) { FileOps.CategoryScan(emptyList(), false) }
            showResults(cat)
            return
        }
        thread {
            val scan = try {
                FileOps.scanCategory(root, cat)
            } catch (e: Exception) {
                FileOps.CategoryScan(emptyList(), false)
            }
            act.runOnUiThread {
                if (category == cat) {
                    lastScan = scan
                    showResults(cat)
                }
            }
        }
    }

    private fun showResults(cat: String) {
        val root = fixtureRoot ?: storageRoot()
        refreshToolbar()
        val scan = lastScan ?: return
        val total = scan.files.size
        val shownFiles = SortMode.apply(scan.files, SortMode.get(act)).take(shown)
        listCol.removeAllViews()
        refreshToolbar()
        countView.text = "عرض " + ar("${shownFiles.size}") + " من " + ar("$total") + " · " + (categories[cat]?.name ?: "")
        if (scan.truncated) {
            val note = card(act, bgColor = C.amberSoft)
            val v = col(act)
            v.addView(tv(act, "الفحص وقف عند " + ar("$total") + " ملف — يمكن في ملفات أقدم مش ظاهرة في القايمة دي.", 13f, C.amber, true))
            note.addView(v)
            listCol.addView(note)
            listCol.addView(spacer(act, 8))
        }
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
        texts.addView(tv(act, fmtSize(f.length()) + " · " + date, 12f, C.sub))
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
        if (act.openInAppViewer(f)) return
        try {
            val uri = FileProvider.getUriForFile(act, "com.hima.files.provider", f)
            val mime = act.contentResolver.getType(uri) ?: guessMime(f.name)
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            act.startActivity(Intent.createChooser(i, "افتح بـ"))
        } catch (e: Exception) {
            Toast.makeText(act, "مفيش تطبيق يفتح النوع ده", Toast.LENGTH_SHORT).show()
        }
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
