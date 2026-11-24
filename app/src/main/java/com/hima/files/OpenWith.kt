package com.hima.files

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import java.io.File

/** How to open images / audio / video: ask each time, inside Malafaty, or in an installed app. */
object OpenPrefs {
    const val ASK = "ask"; const val INTERNAL = "internal"; const val EXTERNAL = "external"
    val kinds = listOf("images" to "الصور", "audio" to "الصوت", "videos" to "الفيديو")
    private fun p(c: Context) = c.getSharedPreferences("fm_settings", Context.MODE_PRIVATE)
    fun get(c: Context, kind: String): String = p(c).getString("open_$kind", ASK).let { if (it == INTERNAL || it == EXTERNAL) it!! else ASK }
    fun set(c: Context, kind: String, v: String) { p(c).edit().putString("open_$kind", v).apply() }
    fun resetAll(c: Context) { val e = p(c).edit(); kinds.forEach { e.remove("open_${it.first}") }; e.apply() }
    fun label(v: String) = when (v) { INTERNAL -> "جوه Malafaty"; EXTERNAL -> "تطبيق تاني"; else -> "اسألني كل مرة" }
    fun next(v: String) = when (v) { ASK -> INTERNAL; INTERNAL -> EXTERNAL; else -> ASK }
}

fun guessMimeOf(name: String): String = mimeOf(name)

/** Open [f]. Images/audio/video follow the saved choice; the first time (or "ask") the user picks, once or always. */
fun MainActivity.openFileSmart(f: File) {
    val kind = FileOps.categoryOf(f.name)
    if (kind != "images" && kind != "audio" && kind != "videos") { openExternal(f, chooser = true); return }
    when (OpenPrefs.get(this, kind)) {
        OpenPrefs.INTERNAL -> { openInAppViewer(f); return }
        OpenPrefs.EXTERNAL -> { if (!openExternal(f, chooser = false)) { OpenPrefs.set(this, kind, OpenPrefs.ASK); Toast.makeText(this, "رجّعت اختيار الفتح لـ «اسألني كل مرة»", Toast.LENGTH_LONG).show() }; return }
    }
    val names = OpenPrefs.kinds.first { it.first == kind }.second
    val opts = arrayOf("جوه Malafaty (المرة دي بس)", "جوه Malafaty (دايمًا)", "تطبيق تاني على الموبايل (المرة دي بس)", "تطبيق تاني على الموبايل (دايمًا)")
    AlertDialog.Builder(this).setTitle("افتح $names بـ").setItems(opts) { d, i ->
        d.dismiss()
        when (i) {
            0 -> openInAppViewer(f)
            1 -> { OpenPrefs.set(this, kind, OpenPrefs.INTERNAL); openInAppViewer(f) }
            2 -> openExternal(f, chooser = true)
            else -> { if (openExternal(f, chooser = false)) OpenPrefs.set(this, kind, OpenPrefs.EXTERNAL) }
        }
    }.setNegativeButton("إلغاء", null).show()
}

/** chooser=false uses Android's own resolver, which has its own "Just once / Always" buttons. */
fun MainActivity.openExternal(f: File, chooser: Boolean): Boolean {
    return try {
        val uri = FileProvider.getUriForFile(this, "com.hima.files.provider", f)
        val byExt = mimeOf(f.name)
        val mime = if (byExt != "*/*") byExt else (contentResolver.getType(uri)?.takeIf { it != "application/octet-stream" } ?: "*/*")
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(if (chooser) Intent.createChooser(i, "افتح بـ") else i)
        true
    } catch (e: Exception) {
        Toast.makeText(this, "مفيش تطبيق يفتح النوع ده. تقدر تغيّر الاختيار من الإعدادات > فتح الملفات.", Toast.LENGTH_LONG).show()
        false
    }
}
