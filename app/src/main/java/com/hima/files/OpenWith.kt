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
    val kinds = listOf("audio" to "الصوت")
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
    // Images and video always go through Android's own open-with: Malafaty, Photos, Google Photos... with "Just once / Always".
    if (kind == "images" || kind == "videos") {
        if (!openExternal(f, chooser = false)) openInAppViewer(f)
        return
    }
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

/** Content URI of [f] from the media index (images/audio/video only), or null. Used when FileProvider cannot cover the volume. */
internal fun MainActivity.mediaStoreUriFor(f: File): android.net.Uri? {
    val base = when (FileOps.categoryOf(f.name)) {
        "images" -> android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        "videos" -> android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        "audio" -> android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        else -> return null
    }
    return try {
        contentResolver.query(base, arrayOf(android.provider.MediaStore.MediaColumns._ID), "${android.provider.MediaStore.MediaColumns.DATA}=?", arrayOf(f.absolutePath), null)?.use { c ->
            if (c.moveToFirst()) android.content.ContentUris.withAppendedId(base, c.getLong(0)) else null
        }
    } catch (e: Exception) { null }
}

/** FileProvider only covers the primary storage (file_paths.xml is deliberately not widened to the whole filesystem). */
internal fun MainActivity.uriForOpen(f: File): android.net.Uri? =
    try { FileProvider.getUriForFile(this, "com.hima.files.provider", f) } catch (e: IllegalArgumentException) { mediaStoreUriFor(f) }

/** chooser=false uses Android's own resolver, which has its own "Just once / Always" buttons. */
fun MainActivity.openExternal(f: File, chooser: Boolean): Boolean {
    val uri = uriForOpen(f)
    if (uri == null) {
        Toast.makeText(this, "مقدرتش أجهّز الملف ده للفتح (ممكن يكون على كارت تخزين). جرّب تنسخه للذاكرة الداخلية.", Toast.LENGTH_LONG).show()
        return false
    }
    return try {
        val byExt = mimeOf(f.name)
        val mime = if (byExt != "*/*") byExt else (contentResolver.getType(uri)?.takeIf { it != "application/octet-stream" } ?: "*/*")
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(if (chooser) Intent.createChooser(i, "افتح بـ") else i)
        true
    } catch (e: android.content.ActivityNotFoundException) {
        Toast.makeText(this, "مفيش تطبيق يفتح النوع ده. تقدر تغيّر الاختيار من الإعدادات > فتح الملفات.", Toast.LENGTH_LONG).show()
        false
    } catch (e: Exception) {
        Toast.makeText(this, "الفتح فشل: " + (e.message ?: "خطأ غير معروف"), Toast.LENGTH_LONG).show()
        false
    }
}
