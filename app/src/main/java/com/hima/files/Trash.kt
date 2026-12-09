package com.hima.files

import java.io.File
import java.nio.file.Files

/**
 * In-app trash. Deleting from the UI moves the item here instead of erasing it.
 * The trash folder lives on the SAME storage as the item, so the move is a rename and nothing is copied
 * or lost: an item on the memory card goes to the card's own trash, an item on the phone to the phone's.
 * It survives app restarts and is NEVER emptied automatically: only the user's own taps on "restore",
 * "delete forever" or "empty trash" remove anything.
 * Layout: <volume>/.Malafaty-Trash/<id>/info (line 1 original path, line 2 deleted-at millis) and <id>/item/<name>.
 */
object Trash {
    const val DIR = ".Malafaty-Trash"
    @Volatile var rootBase: File? = null   // test seam: force one trash base for every item
    /** Memory cards (or other writable volume roots) the app knows about; set from Volumes.sdRoots. */
    @Volatile var extraVolumes: List<File> = emptyList()

    private fun primary(): File = storageRoot()

    /** The storage root that contains [f]: the phone's storage, or the memory card the file sits on. */
    fun volumeBaseFor(f: File): File {
        val p = try { f.canonicalPath } catch (e: Exception) { f.absolutePath }
        var best: File? = null
        var bestLen = -1
        for (r in listOf(primary()) + extraVolumes) {
            val rp = try { r.canonicalPath } catch (e: Exception) { r.absolutePath }
            if ((p == rp || p.startsWith(rp + File.separator)) && rp.length > bestLen) { best = r; bestLen = rp.length }
        }
        return best ?: primary()
    }

    /** Trash folder that sits on the same volume as [f]. */
    fun rootFor(f: File): File = File(rootBase ?: volumeBaseFor(f), DIR)

    /** The phone storage's trash (kept for callers that only need the default). */
    fun root(): File = File(rootBase ?: primary(), DIR)

    /** Every trash folder that exists right now: the phone's plus each attached memory card's. */
    fun roots(): List<File> {
        val base = rootBase
        if (base != null) return listOf(File(base, DIR))
        val out = ArrayList<File>()
        val seen = HashSet<String>()
        for (b in listOf(primary()) + extraVolumes) {
            val t = File(b, DIR)
            val key = try { t.canonicalPath } catch (e: Exception) { t.absolutePath }
            if (seen.add(key)) out.add(t)
        }
        return out
    }

    class Item(val dir: File, val file: File, val origPath: String, val deletedAt: Long)

    fun moveToTrash(f: File): Pair<Boolean, String?> {
        if (!f.exists()) return false to "الملف مش موجود"
        val p = f.toPath()
        if (Files.isSymbolicLink(p)) return false to "مش بنحذف اختصارات"
        val canon = try { f.canonicalPath } catch (e: Exception) { return false to "مسار غير صالح" }
        val trash = rootFor(f)
        val volBase = trash.parentFile ?: primary()
        val canonVol = try { volBase.canonicalPath } catch (e: Exception) { volBase.absolutePath }
        if (canon == canonVol) return false to "مينفعش تحذف التخزين نفسه"
        val canonTrash = try { trash.canonicalPath } catch (e: Exception) { trash.absolutePath }
        if (canon == canonTrash || canon.startsWith(canonTrash + File.separator)) return false to "ده جوه سلة المحذوفات"
        // millisecond + random could collide on two deletions in the same millisecond; keep asking until free
        var d: File
        do {
            d = File(trash, System.currentTimeMillis().toString() + "-" + (1000 + java.util.Random().nextInt(9000)))
        } while (d.exists())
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
        for (r in roots()) {
            val dirs = r.listFiles() ?: continue
            for (d in dirs) {
                if (!d.isDirectory) continue
                val kid = File(d, "item").listFiles()?.firstOrNull() ?: continue
                val lines = try { File(d, "info").readLines() } catch (e: Exception) { emptyList() }
                val orig = lines.getOrNull(0) ?: File(storageRoot(), kid.name).absolutePath
                val at = lines.getOrNull(1)?.toLongOrNull() ?: d.lastModified()
                out.add(Item(d, kid, orig, at))
            }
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
