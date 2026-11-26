package com.hima.files

import android.content.Context
import android.os.Environment

/**
 * Internal shared storage vs removable memory card locations.
 * MediaStore indexes BOTH and reports their files merged; the user asked (2026-11-26) that the app
 * tell them apart, so every media size and media list is split by which volume the file lives on.
 */
object Volumes {
    /** Test seam: replaces SD-card detection. */
    @Volatile var sdRootsOverride: List<String>? = null

    fun internalRoot(): String = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')

    /** Mount roots of removable/shared volumes other than the internal one (e.g. /storage/1234-5678). */
    fun sdRoots(ctx: Context): List<String> {
        sdRootsOverride?.let { return it }
        val out = LinkedHashSet<String>()
        try {
            val dirs = ctx.getExternalFilesDirs(null)
            for (i in 1 until dirs.size) {
                val p = dirs[i]?.absolutePath ?: continue
                val cut = p.indexOf("/Android/")
                out.add((if (cut > 0) p.substring(0, cut) else p).trimEnd('/'))
            }
        } catch (e: Exception) { }
        out.remove(internalRoot())
        return out.toList()
    }

    fun isSd(path: String, roots: List<String>): Boolean = roots.any { path == it || path.startsWith("$it/") }

    /** Split files into (on internal storage, on memory card). */
    fun split(files: List<java.io.File>, roots: List<String>): Pair<List<java.io.File>, List<java.io.File>> =
        files.partition { !isSd(it.absolutePath, roots) }
}
