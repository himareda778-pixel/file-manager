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
        val typed = try {
            ctx.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), selection, null, "date_modified DESC")?.use { fromCursor(it) }
        } catch (e: Exception) { null }
        // Valid typed results are never replaced. Only when the typed collection is unreadable or empty do we try
        // MediaStore.Files, which all-files access is documented to cover, with the same filters.
        if (!typed.isNullOrEmpty()) return typed
        val viaFiles = filesTable(ctx, category)
        return when {
            viaFiles != null && viaFiles.isNotEmpty() -> viaFiles
            typed != null -> typed          // typed readable but empty, Files table adds nothing
            else -> viaFiles                // typed failed: Files result (possibly empty) or null if that failed too
        }
    }

    private fun filesTable(ctx: Context, category: String): List<File>? {
        val type = when (category) {
            "images" -> MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
            "videos" -> MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
            else -> MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO
        }
        var sel = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        if (category == "audio") sel += " AND ${MediaStore.Audio.Media.IS_RINGTONE}=0 AND ${MediaStore.Audio.Media.IS_NOTIFICATION}=0 AND ${MediaStore.Audio.Media.IS_ALARM}=0"
        return try {
            val filesUri = MediaStore.Files.getContentUri("external")
            val proj = arrayOf(MediaStore.MediaColumns.DATA)
            val c = if (android.os.Build.VERSION.SDK_INT >= 30) {
                // Say explicitly that pending (still being written) and trashed items are excluded, instead of relying on defaults.
                val q = android.os.Bundle().apply {
                    putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, sel)
                    putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(type.toString()))
                    putStringArray(android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf("date_modified"))
                    putInt(android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION, android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
                    putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_EXCLUDE)
                }
                ctx.contentResolver.query(filesUri, proj, q, null)
            } else ctx.contentResolver.query(filesUri, proj, sel, arrayOf(type.toString()), "date_modified DESC")
            c?.use { fromCursor(it) }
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
