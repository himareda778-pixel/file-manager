package com.hima.files

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * In-app trash. Deleting from the UI moves the item here instead of erasing it.
 * It lives in a hidden folder on the same storage (so the move is a rename and nothing is copied or
 * lost), survives app restarts and is NEVER emptied automatically: only the user's own taps on
 * "restore", "delete forever" or "empty trash" remove anything.
 * Layout: <root>/.Malafaty-Trash/<id>/info (line 1 original path, line 2 deleted-at millis) and <id>/item/<name>.
 */
object Trash {
    const val DIR = ".Malafaty-Trash"
    @Volatile var rootBase: File? = null   // test seam
    fun root(): File = File(rootBase ?: storageRoot(), DIR)

    class Item(val dir: File, val file: File, val origPath: String, val deletedAt: Long)

    fun moveToTrash(f: File): Pair<Boolean, String?> {
        if (!f.exists()) return false to "الملف مش موجود"
        val p = f.toPath()
        if (Files.isSymbolicLink(p)) return false to "مش بنحذف اختصارات"
        val canon = try { f.canonicalPath } catch (e: Exception) { return false to "مسار غير صالح" }
        val base = try { (rootBase ?: storageRoot()).canonicalPath } catch (e: Exception) { return false to "مسار غير صالح" }
        if (canon == base) return false to "مينفعش تحذف التخزين نفسه"
        if (canon == root().canonicalPath || canon.startsWith(root().canonicalPath + File.separator)) return false to "ده جوه سلة المحذوفات"
        val id = System.currentTimeMillis().toString() + "-" + (1000 + java.util.Random().nextInt(9000))
        val d = File(root(), id)
        val itemDir = File(d, "item")
        if (!itemDir.mkdirs()) return false to "مقدرتش أجهّز السلة"
        try {
            File(d, "info").writeText(f.absolutePath + "\n" + System.currentTimeMillis() + "\n")
            Files.move(p, File(itemDir, f.name).toPath())
        } catch (e: Exception) {
            d.deleteRecursively()   // only our own just-created empty bookkeeping folder
            return false to "الحذف فشل: الملف لسه مكانه"
        }
        return true to null
    }

    fun list(): List<Item> {
        val out = ArrayList<Item>()
        val dirs = root().listFiles() ?: return out
        for (d in dirs) {
            if (!d.isDirectory) continue
            val kid = File(d, "item").listFiles()?.firstOrNull() ?: continue
            val lines = try { File(d, "info").readLines() } catch (e: Exception) { emptyList() }
            val orig = lines.getOrNull(0) ?: File(rootBase ?: storageRoot(), kid.name).absolutePath
            val at = lines.getOrNull(1)?.toLongOrNull() ?: d.lastModified()
            out.add(Item(d, kid, orig, at))
        }
        return out.sortedByDescending { it.deletedAt }
    }

    /** Put the item back where it came from (recreating the folder if needed). Never overwrites: a name clash gets "-1". */
    fun restore(item: Item): Pair<File?, String?> {
        if (!item.file.exists()) return null to "الملف مش موجود في السلة"
        val parent = File(item.origPath).parentFile ?: (rootBase ?: storageRoot())
        if (!parent.exists() && !parent.mkdirs()) return null to "مقدرتش أرجّع الفولدر الأصلي"
        val target = FileOps.uniqueDestination(parent, item.file.name)
        return try {
            Files.move(item.file.toPath(), target.toPath())
            item.dir.deleteRecursively()
            target to null
        } catch (e: Exception) { null to "الاسترجاع فشل: الملف لسه في السلة" }
    }

    fun deleteForever(item: Item): Boolean = try { item.dir.deleteRecursively() } catch (e: Exception) { false }

    fun emptyAll(): Int { var n = 0; for (i in list()) if (deleteForever(i)) n++; return n }

    fun totalBytes(): Long = list().sumOf { sizeOf(it.file) }

    fun sizeOf(f: File): Long = try {
        if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    } catch (e: Exception) { 0L }
}
