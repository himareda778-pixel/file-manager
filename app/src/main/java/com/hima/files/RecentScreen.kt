package com.hima.files

import android.content.Intent
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** أحدث التنزيلات: the Download folder's real files, newest first. */
class RecentScreen(a: MainActivity) : Screen(a) {

    override val title = "أحدث التنزيلات"
    private val body = col(act, act.dpf(16))
    private val scroll = ScrollView(act)

    init {
        scroll.addView(body)
        addView(scroll)
    }

    override fun onShow() {
        body.removeAllViews()
        val dl = File(storageRoot(), "Download")
        val files = dl.listFiles()
            ?.filter { it.isFile && !it.name.startsWith(".") }
            ?.sortedByDescending { it.lastModified() }
            ?.take(100) ?: emptyList()
        body.addView(tv(act, ar("${files.size}") + " ملف في التنزيلات · الأحدث الأول", 13f, C.sub))
        body.addView(spacer(act, 8))
        if (files.isEmpty()) {
            val empty = card(act)
            val v = col(act)
            v.addView(tv(act, "فولدر التنزيلات فاضي", 15f, C.ink, true))
            empty.addView(v)
            body.addView(empty)
            return
        }
        for (f in files) body.addView(fileRow(f))
        body.addView(spacer(act, 24))
    }

    private fun fileRow(f: File): View {
        val c = card(act, pad = 12)
        val r = row(act)
        val ic = tv(act, "◈", 18f, C.blue, true).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = act.dpf(10).toFloat(); setColor(C.blueSoft)
            }
            gravity = android.view.Gravity.CENTER
        }
        r.addView(ic, lp(act.dpf(42), act.dpf(42)))
        val texts = col(act)
        texts.addView(tv(act, f.name, 15f, C.ink))
        val date = SimpleDateFormat("d MMM · h:mm a", Locale("ar")).format(Date(f.lastModified()))
        texts.addView(tv(act, fmtSize(f.length()) + " · " + date, 12f, C.sub))
        r.addView(texts, lp(0, -2).apply { weight = 1f; marginStart = act.dpf(12) })
        val folderBtn = tv(act, "الفولدر", 12f, C.blue, true).apply {
            setPadding(act.dpf(8), act.dpf(6), act.dpf(8), act.dpf(6))
        }
        folderBtn.setOnClickListener { act.show("folders", f.parentFile?.absolutePath ?: storageRootPath()) }
        r.addView(folderBtn, lp(-2, -2))
        c.addView(r)
        c.setOnClickListener { openFile(f) }
        val wrap = col(act)
        wrap.addView(c)
        wrap.addView(spacer(act, 8))
        return wrap
    }

    private fun openFile(f: File) {
        if (act.openInAppViewer(f)) return
        try {
            val uri = FileProvider.getUriForFile(act, "com.hima.files.provider", f)
            val mime = act.contentResolver.getType(uri) ?: "*/*"
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            act.startActivity(Intent.createChooser(i, "افتح بـ"))
        } catch (e: Exception) {
            Toast.makeText(act, "مفيش تطبيق يفتح النوع ده", Toast.LENGTH_SHORT).show()
        }
    }
}
