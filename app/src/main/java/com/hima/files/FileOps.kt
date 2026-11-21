package com.hima.files

import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest

/**
 * Pure-JVM file operations with explicit collision, symlink and revalidation
 * guards. Every destructive entry point is here so it can be fixture-tested
 * on disposable temp directories without a device.
 */
object FileOps {

    /** True only for an existing regular file that is not a symlink. */
    fun isSafeRegularFile(f: File): Boolean = try {
        val p = f.toPath()
        Files.exists(p, LinkOption.NOFOLLOW_LINKS) &&
            Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) &&
            !Files.isSymbolicLink(p)
    } catch (e: Exception) { false }

    /**
     * Move [src] into [destDir]. Never overwrites: if a file with the same
     * name already exists in destDir the move is refused and both files are
     * left untouched. Returns (ok, user-facing error or null).
     */
    fun move(src: File, destDir: File): Pair<Boolean, String?> {
        if (!src.exists()) return false to "الملف مش موجود"
        if (!destDir.isDirectory) return false to "الوجهة مش فولدر"
        val dest = File(destDir, src.name)
        if (dest.exists()) return false to "فيه ملف بنفس الاسم في «${destDir.name}»"
        if (src.canonicalPath == dest.canonicalPath) return false to "نفس المكان"
        return if (src.renameTo(dest)) true to null else false to "النقل فشل"
    }

    /**
     * Rename [f] to [newName] inside its own folder. Refuses blank names,
     * names containing path separators, and any name that already exists.
     */
    fun rename(f: File, newName: String): Pair<Boolean, String?> {
        val n = newName.trim()
        if (n.isEmpty() || n == f.name) return false to null
        if (n.contains('/') || n.contains('\\')) return false to "اسم غير صالح"
        val parent = f.parentFile ?: return false to "مكان غير صالح"
        val dest = File(parent, n)
        if (dest.exists()) return false to "فيه حاجة بنفس الاسم"
        return if (f.renameTo(dest)) true to null else false to "فشل التسمية"
    }

    /** Delete one file/folder after the caller's confirm dialog. Symlinks refused. */
    fun delete(f: File): Boolean = try {
        if (Files.isSymbolicLink(f.toPath())) false
        else if (!f.exists()) false
        else if (f.isDirectory) f.deleteRecursively() else f.delete()
    } catch (e: Exception) { false }

    fun md5(f: File): String? = try {
        val md = MessageDigest.getInstance("MD5")
        FileInputStream(f).use { inp ->
            val buf = ByteArray(65536)
            var r: Int
            while (inp.read(buf).also { r = it } != -1) md.update(buf, 0, r)
        }
        md.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) { null }

    /**
     * Find duplicate groups under [root] (files >= [minBytes], same size then
     * same MD5). Symlinks are never followed. Each group is sorted oldest
     * first so group[0] is the copy kept by [deleteDuplicateCopies].
     */
    fun scanDupes(root: File, minBytes: Long, maxGroups: Int = 30, exclude: (File) -> Boolean = { false }): List<List<File>> {
        val all = try {
            root.walkTopDown()
                .onEnter { d -> !exclude(d) }
                .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) && it.length() >= minBytes && !exclude(it) }
                .toList()
        } catch (e: Exception) { return emptyList() }
        val out = ArrayList<List<File>>()
        val bySize = all.groupBy { it.length() }
        for ((_, files) in bySize) {
            if (files.size < 2) continue
            val byHash = HashMap<String, ArrayList<File>>()
            for (f in files) {
                val h = md5(f) ?: continue
                byHash.getOrPut(h) { ArrayList() }.add(f)
            }
            for ((_, dup) in byHash) {
                if (dup.size > 1) out.add(dup.sortedBy { it.lastModified() })
            }
        }
        return out.take(maxGroups)
    }

    data class DupeDeleteResult(val deleted: Int, val skipped: Int, val kept: File?, val notes: List<String>)

    /**
     * Delete all copies in [group] except the oldest. Before every single
     * deletion the file is revalidated: still exists, still a regular
     * non-symlink file, and its content still hashes to the group's hash
     * (a file that changed since the scan is skipped, never deleted).
     * Identical paths in the input are deduped so the survivor can never
     * also appear as a deletion target. If the survivor itself fails
     * revalidation, nothing is deleted.
     */
    fun deleteDuplicateCopies(group: List<File>): DupeDeleteResult {
        val notes = ArrayList<String>()
        val distinct = group.mapNotNull {
            try { it.canonicalFile } catch (e: Exception) { null }
        }.distinctBy { it.absolutePath }
        if (distinct.size < 2) return DupeDeleteResult(0, 0, distinct.firstOrNull(), listOf("no distinct copies"))

        val survivor = distinct.first()
        if (!isSafeRegularFile(survivor)) {
            return DupeDeleteResult(0, distinct.size - 1, null, listOf("survivor failed revalidation, nothing deleted"))
        }
        val survivorHash = md5(survivor)
            ?: return DupeDeleteResult(0, distinct.size - 1, null, listOf("survivor unreadable, nothing deleted"))

        var deleted = 0
        var skipped = 0
        for (f in distinct.drop(1)) {
            when {
                !isSafeRegularFile(f) -> { skipped++; notes.add("skipped unsafe: ${f.name}") }
                md5(f) != survivorHash -> { skipped++; notes.add("skipped changed: ${f.name}") }
                f.delete() -> deleted++
                else -> { skipped++; notes.add("delete failed: ${f.name}") }
            }
        }
        if (!survivor.exists()) notes.add("WARNING: survivor missing after deletion")
        return DupeDeleteResult(deleted, skipped, survivor, notes)
    }
}
