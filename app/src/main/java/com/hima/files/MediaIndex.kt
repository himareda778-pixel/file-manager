package com.hima.files

import android.content.Context
import android.database.Cursor
import android.provider.MediaStore
import java.io.File

/**
 * The same index the Gallery and Music apps read (MediaStore). It honours .nomedia, so folders those apps
 * hide (WhatsApp statuses, caches) stay out, and it finds songs wherever they live. A direct folder walk
 * is the fallback when the index is empty or unreadable.
 */
object MediaIndex {
    /** Test seam: replaces the MediaStore query. */
    @Volatile var testSource: ((String) -> List<File>?)? = null

    fun supports(category: String) = category == "images" || category == "videos" || category == "audio"

    fun filesFor(ctx: Context, category: String): List<File>? {
        testSource?.let { return it(category) }
        if (!supports(category)) return null
        val (uri, selection) = when (category) {
            "images" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to null
            "videos" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to null
            else -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to
                "${MediaStore.Audio.Media.IS_RINGTONE}=0 AND ${MediaStore.Audio.Media.IS_NOTIFICATION}=0 AND ${MediaStore.Audio.Media.IS_ALARM}=0"
        }
        return try {
            ctx.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), selection, null, "date_modified DESC")?.use { fromCursor(it) }
        } catch (e: Exception) { null }
    }

    /** Rows of a one-column (DATA) cursor -> existing, visible regular files. */
    fun fromCursor(c: Cursor): List<File> {
        val out = ArrayList<File>()
        val seen = HashSet<String>()
        val idx = 0
        while (c.moveToNext()) {
            val p = c.getString(idx) ?: continue
            if (!seen.add(p) || !visible(p)) continue
            val f = File(p)
            if (f.isFile) out.add(f)
        }
        return out
    }

    fun visible(path: String): Boolean {
        val parts = path.split('/')
        if (parts.any { it.startsWith(".") && it.isNotEmpty() }) return false
        return !path.contains("/Android/data/") && !path.contains("/Android/obb/")
    }
}
