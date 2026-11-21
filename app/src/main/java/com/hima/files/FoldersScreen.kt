package com.hima.files

import android.content.Intent
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import java.io.File

class FoldersScreen(a: MainActivity, startPath: String?) : Screen(a) {

    override val title = "الفولدرات"
    var path: String = startPath ?: storageRootPath()
    private val body = col(act, act.dpf(16))
    private val scroll = ScrollView(act)
    private val crumbs = tv(act, "", 13f, C.brand)

    init {
        scroll.addView(body)
        addView(scroll)
        reload()
    }

    fun goUp(): Boolean {
        if (path == storageRootPath() || path == storageRootPath() + "/") return false
        path = File(path).parent ?: storageRootPath()
        reload()
        return true
    }

    private fun reload() {
        body.removeAllViews()
        crumbs.text = crumbText()
        body.addView(crumbs)
        body.addView(spacer(act, 10))

        val dir = File(path)
        val items = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList()
        if (items.isEmpty()) {
            body.addView(tv(act, "فولدر فاضي", 14f, C.sub))
        }
        for (f in items) body.addView(itemRow(f))

        body.addView(spacer(act, 12))
        val newF = card(act)
        val nf = row(act)
        nf.gravity = android.view.Gravity.CENTER
        nf.addView(tv(act, "+ فولدر جديد هنا", 15f, C.ink, true))
        newF.addView(nf)
        newF.setOnClickListener { createFolderDialog() }
        body.addView(newF)
        body.addView(spacer(act, 24))
    }

    private fun crumbText(): String {
        if (path == storageRootPath() || path == storageRootPath() + "/") return "التخزين الداخلي"
        val rel = path.removePrefix(storageRootPath() + "/").split("/").filter { it.isNotBlank() }
        return (listOf("التخزين الداخلي") + rel).joinToString(" › ")
    }

    private fun itemRow(f: File): View {
        val c = card(act, pad = 12)
        val r = row(act)
        val iconBg = if (f.isDirectory) C.amberSoft else C.blueSoft
        val iconColor = if (f.isDirectory) C.amber else C.blue
        val ic = tv(act, if (f.isDirectory) "▣" else "◈", 18f, iconColor, true).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = act.dpf(10).toFloat(); setColor(iconBg)
            }
            gravity = android.view.Gravity.CENTER
        }
        r.addView(ic, lp(act.dpf(42), act.dpf(42)))
        val texts = col(act)
        texts.addView(tv(act, f.name, 15f, C.ink, f.isDirectory))
        val meta = if (f.isDirectory) {
            val n = f.listFiles()?.size ?: 0
            ar("$n") + " عنصر"
        } else fmtSize(f.length())
        texts.addView(tv(act, meta, 12f, C.sub))
        r.addView(texts, lp(0, -2).apply { weight = 1f; marginStart = act.dpf(12) })
        r.addView(tv(act, "‹", 20f, C.sub))
        c.addView(r)
        c.setOnClickListener {
            if (f.isDirectory) act.show("folders", f.absolutePath)
            else fileDetails(f)
        }
        c.setOnLongClickListener { fileDetails(f); true }
        val wrap = col(act)
        wrap.addView(c)
        wrap.addView(spacer(act, 8))
        return wrap
    }

    private fun createFolderDialog() {
        val input = EditText(act).apply {
            hint = "اسم الفولدر الجديد"
            inputType = InputType.TYPE_CLASS_TEXT
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        AlertDialog.Builder(act)
            .setTitle("فولدر جديد")
            .setView(input)
            .setPositiveButton("إضافة") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    val (nf, err) = FileOps.createFolder(File(path), name)
                    if (nf != null) {
                        Toast.makeText(act, "اتعمل «$name»", Toast.LENGTH_SHORT).show()
                        reload()
                    } else Toast.makeText(act, err ?: "مقدرتش أعمل الفولدر", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun fileDetails(f: File) {
        val sheet = com.google.android.material.bottomsheet.BottomSheetDialog(act)
        val v = col(act, act.dpf(20))
        v.addView(tv(act, f.name, 18f, C.ink, true))
        v.addView(tv(act, if (f.isDirectory) "فولدر" else fmtSize(f.length()), 14f, C.sub))
        v.addView(tv(act, "المكان: " + crumbText(), 13f, C.sub))
        v.addView(spacer(act, 14))
        if (f.isFile) {
            val open = btn(act, "فتح", true, C.ink)
            open.setOnClickListener { openFile(f); sheet.dismiss() }
            v.addView(open, lp(-1, -2))
            v.addView(spacer(act, 8))
        }
        val move = btn(act, "نقل لفولدر تاني", false)
        move.setOnClickListener { sheet.dismiss(); moveDialog(f) }
        v.addView(move, lp(-1, -2))
        v.addView(spacer(act, 8))
        val ren = btn(act, "إعادة تسمية", false)
        ren.setOnClickListener { sheet.dismiss(); renameDialog(f) }
        v.addView(ren, lp(-1, -2))
        v.addView(spacer(act, 8))
        val del = btn(act, "حذف", false, C.red)
        del.setOnClickListener { sheet.dismiss(); deleteDialog(f) }
        v.addView(del, lp(-1, -2))
        v.addView(spacer(act, 10))
        sheet.setContentView(v)
        sheet.show()
    }

    private fun openFile(f: File) {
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
            "mp4" -> "video/mp4"
            "mp3" -> "audio/mpeg"
            "txt" -> "text/plain"
            "zip" -> "application/zip"
            "apk" -> "application/vnd.android.package-archive"
            "doc", "docx" -> "application/msword"
            else -> "*/*"
        }
    }

    private fun moveDialog(f: File) {
        val dirs = storageRoot().listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }?.sortedBy { it.name } ?: emptyList()
        val names = dirs.map { it.name }.toTypedArray()
        AlertDialog.Builder(act)
            .setTitle("نقل «${f.name}» إلى:")
            .setItems(names) { _, which ->
                val (ok, err) = FileOps.move(f, dirs[which])
                Toast.makeText(act, if (ok) "انتقل لـ«${dirs[which].name}»" else (err ?: "النقل فشل"), Toast.LENGTH_SHORT).show()
                reload()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun renameDialog(f: File) {
        val input = EditText(act).apply { setText(f.name); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        AlertDialog.Builder(act)
            .setTitle("إعادة تسمية")
            .setView(input)
            .setPositiveButton("حفظ") { _, _ ->
                val n = input.text.toString().trim()
                if (n.isNotEmpty() && n != f.name) {
                    val (ok, err) = FileOps.rename(f, n)
                    Toast.makeText(act, if (ok) "اتسمّى" else (err ?: "فشل"), Toast.LENGTH_SHORT).show()
                    reload()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun deleteDialog(f: File) {
        AlertDialog.Builder(act)
            .setTitle("حذف")
            .setMessage("تمسح «${f.name}»؟ مفيش تراجع بعد الحذف.")
            .setPositiveButton("امسح") { _, _ ->
                val ok = FileOps.delete(f)
                Toast.makeText(act, if (ok) "اتمسح" else "المسح فشل", Toast.LENGTH_SHORT).show()
                reload()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
