package com.hima.files

import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class DownloadScreen(a: MainActivity) : Screen(a) {

    override val title = "تنزيل من رابط"
    private val body = col(act, act.dpf(16))
    private var selectedDir: File = File(storageRoot(), "Download")
    private lateinit var urlInput: EditText
    private lateinit var folderList: LinearLayout
    private lateinit var statusArea: LinearLayout
    private var downloading = false

    init {
        val scroll = ScrollView(act)
        scroll.addView(body)
        addView(scroll)
        build()
    }

    override fun onShow() {
        act.pendingShareUrl?.let {
            urlInput.setText(it)
            act.pendingShareUrl = null
        }
    }

    private fun build() {
        body.removeAllViews()
        body.addView(tv(act, "وهو بينزّل فيه مباشرة.", 14f, C.sub))
        body.addView(spacer(act, 12))

        body.addView(tv(act, "رابط الملف", 14f, C.ink, true))
        body.addView(spacer(act, 6))
        val urlCard = card(act, pad = 4)
        urlInput = EditText(act).apply {
            hint = "https://…"
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setPadding(act.dpf(12), 0, act.dpf(12), 0)
        }
        urlCard.addView(urlInput)
        body.addView(urlCard)
        body.addView(spacer(act, 14))

        body.addView(tv(act, "يتحفظ فين؟", 14f, C.ink, true))
        body.addView(spacer(act, 6))
        folderList = col(act)
        body.addView(folderList)
        reloadFolders()
        body.addView(spacer(act, 14))

        val start = btn(act, "ابدأ التنزيل", true, C.green)
        start.setOnClickListener { startDownload() }
        body.addView(start, lp(-1, -2))
        body.addView(spacer(act, 12))

        statusArea = col(act)
        body.addView(statusArea)
        body.addView(spacer(act, 12))

        body.addView(tv(act, "روابط تسجيل الدخول أو المحتوى جوه الصفحات (blob) مش مضمونة. الروابط العادية http/https اللي بتفتح للكل هي اللي بتنزل.", 12f, C.sub))
        body.addView(spacer(act, 24))
    }

    private fun reloadFolders() {
        folderList.removeAllViews()
        val dirs = storageRoot().listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }?.sortedBy { it.name.lowercase() } ?: emptyList()
        for (d in dirs) {
            val rowC = card(act, pad = 12, bgColor = if (d == selectedDir) C.greenSoft else C.card)
            val r = row(act)
            r.addView(tv(act, d.name, 15f, C.ink, d == selectedDir), lp(0, -2).apply { weight = 1f })
            if (d == selectedDir) r.addView(tv(act, "✓", 16f, C.green, true))
            rowC.addView(r)
            rowC.setOnClickListener { selectedDir = d; reloadFolders() }
            folderList.addView(rowC)
            folderList.addView(spacer(act, 6))
        }
        val newRow = card(act, pad = 12)
        val nr = row(act)
        nr.gravity = android.view.Gravity.CENTER
        nr.addView(tv(act, "+ فولدر جديد", 14f, C.ink, true))
        newRow.addView(nr)
        newRow.setOnClickListener {
            val input = EditText(act).apply { hint = "اسم الفولدر"; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            androidx.appcompat.app.AlertDialog.Builder(act)
                .setTitle("فولدر جديد")
                .setView(input)
                .setPositiveButton("إضافة") { _, _ ->
                    val n = input.text.toString().trim()
                    if (n.isNotEmpty()) {
                        val nf = File(storageRoot(), n)
                        if (nf.mkdirs() || nf.exists()) { selectedDir = nf; reloadFolders() }
                    }
                }
                .setNegativeButton("إلغاء", null)
                .show()
        }
        folderList.addView(newRow)
    }

    private fun startDownload() {
        if (downloading) return
        val url = urlInput.text.toString().trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            Toast.makeText(act, "حط رابط http/https صحيح", Toast.LENGTH_SHORT).show()
            return
        }
        downloading = true
        statusArea.removeAllViews()
        val pCard = card(act)
        val pv = col(act)
        val label = tv(act, "بينزّل…", 14f, C.ink, true)
        val bar = progress(act)
        pv.addView(label)
        pv.addView(spacer(act, 8))
        pv.addView(bar, lp(-1, -2))
        pCard.addView(pv)
        statusArea.addView(pCard)

        CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) { doDownload(url, bar, label) }
            downloading = false
            statusArea.removeAllViews()
            if (result.first) {
                val done = card(act, bgColor = C.greenSoft)
                val v = col(act)
                v.addView(tv(act, "✓", 22f, C.green, true))
                v.addView(tv(act, "التنزيل خلص — الملف اتحفظ في «${selectedDir.name}».", 15f, C.green, true))
                v.addView(tv(act, result.second, 12f, C.sub))
                v.addView(spacer(act, 8))
                val open = btn(act, "افتح الفولدر", false, C.green)
                open.setOnClickListener { act.show("folders", selectedDir.absolutePath) }
                v.addView(open, lp(-2, -2))
                done.addView(v)
                statusArea.addView(done)
            } else {
                val err = card(act, bgColor = C.redSoft)
                val v = col(act)
                v.addView(tv(act, "التنزيل فشل", 15f, C.red, true))
                v.addView(tv(act, result.second, 12f, C.sub))
                err.addView(v)
                statusArea.addView(err)
            }
        }
    }

    private fun doDownload(url: String, bar: ProgressBar, label: android.widget.TextView): Pair<Boolean, String> {
        return try {
            var conn = URL(url).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) FileManager/1.0")
            conn.connect()
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location") ?: return false to "تحويل بدون وجهة"
                conn = URL(URL(url), loc).openConnection() as HttpURLConnection
                conn.connect()
            }
            if (conn.responseCode !in 200..299) return false to "السيرفر رد بكود " + ar("${conn.responseCode}")
            val total = conn.contentLengthLong
            var name = conn.getHeaderField("Content-Disposition")?.let {
                Regex("filename=\"?([^\";]+)").find(it)?.groupValues?.get(1)
            } ?: URL(url).path.substringAfterLast('/').ifBlank { "download.bin" }
            name = name.substringBefore('?')
            val out = File(selectedDir, name)
            var final = out
            var i = 1
            while (final.exists()) {
                final = File(selectedDir, name.substringBeforeLast('.') + "-$i." + name.substringAfterLast('.', "bin"))
                i++
            }
            conn.inputStream.use { inp ->
                FileOutputStream(final).use { fos ->
                    val buf = ByteArray(65536)
                    var read: Int
                    var done = 0L
                    while (inp.read(buf).also { read = it } != -1) {
                        fos.write(buf, 0, read)
                        done += read
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            CoroutineScope(Dispatchers.Main).launch { bar.progress = pct; label.text = "بينزّل… " + ar("$pct") + "٪" }
                        }
                    }
                }
            }
            true to (final.name + " · " + fmtSize(final.length()))
        } catch (e: Exception) {
            false to (e.message ?: "خطأ غير معروف")
        }
    }
}
