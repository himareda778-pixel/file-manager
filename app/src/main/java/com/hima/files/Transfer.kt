package com.hima.files

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * Copy with real progress. Each file is written to "<name>.part" while it is copied, checked against a SHA-256 of
 * the source (the copy is read back and hashed again), and only then renamed to its final name. A cancel or
 * failure removes the half-written copy (only the one this call created) and never touches the original.
 */
object TransferEngine {
    class Cancel { @Volatile var on = false }
    data class Progress(val done: Long, val total: Long, val bytesPerSec: Double, val etaSec: Long?, val name: String)
    data class Result(val name: String, val ok: Boolean, val target: File? = null, val message: String? = null, val cancelled: Boolean = false, val bytes: Long = 0L)

    private const val BUF = 64 * 1024

    fun totalSize(files: List<File>): Long = files.sumOf { sizeOf(it) }
    private fun sizeOf(f: File): Long =
        if (Files.isSymbolicLink(f.toPath())) 0L
        else if (f.isFile) f.length()
        else f.walkTopDown().onEnter { !Files.isSymbolicLink(it.toPath()) }.filter { it.isFile && !Files.isSymbolicLink(it.toPath()) }.sumOf { it.length() }

    fun etaSeconds(done: Long, total: Long, elapsedNanos: Long): Pair<Double, Long?> {
        if (elapsedNanos <= 0 || done <= 0) return 0.0 to null
        val rate = done / (elapsedNanos / 1e9)
        return rate to (if (rate > 0) Math.ceil((total - done).coerceAtLeast(0L) / rate).toLong() else null)
    }

    fun copyAll(files: List<File>, destDir: File, cancel: Cancel, clock: () -> Long = System::nanoTime, onProgress: (Progress) -> Unit = {}): List<Result> {
        val total = totalSize(files)
        val t0 = clock()
        var done = 0L
        var lastReport = -1L; var reported = false
        fun report(name: String, force: Boolean = false) {
            val now = clock()
            if (!force && reported && now - lastReport < 200_000_000L) return
            reported = true
            lastReport = now
            val (rate, eta) = etaSeconds(done, total, now - t0)
            onProgress(Progress(done, total, rate, eta, name))
        }
        val results = ArrayList<Result>()
        for (src in files) {
            if (cancel.on) { results.add(Result(src.name, false, message = "اتلغى", cancelled = true)); continue }
            results.add(copyOne(src, destDir, cancel, { n -> done += n; report(src.name) }) { done -= it })
            report(src.name, force = true)
        }
        return results
    }

    private fun copyOne(src: File, destDir: File, cancel: Cancel, added: (Long) -> Unit, rollback: (Long) -> Unit): Result {
        if (!src.exists()) return Result(src.name, false, message = "الملف مش موجود")
        if (!destDir.isDirectory) return Result(src.name, false, message = "الوجهة مش فولدر")
        if (Files.isSymbolicLink(src.toPath())) return Result(src.name, false, message = "مش بنقدر ننسخ اختصارات")
        if (src.isDirectory && (destDir.canonicalPath == src.canonicalPath || File(destDir, src.name).canonicalPath.startsWith(src.canonicalPath + File.separator)))
            return Result(src.name, false, message = "مينفعش أنسخ الفولدر جوه نفسه")
        val target = FileOps.uniqueDestination(destDir, src.name)
        var copied = 0L
        val count: (Long) -> Unit = { copied += it; added(it) }
        return try {
            if (src.isFile) copyFile(src, target, cancel, count)
            else {
                src.walkTopDown().onEnter { !Files.isSymbolicLink(it.toPath()) }.forEach { f ->
                    if (Files.isSymbolicLink(f.toPath())) return@forEach
                    if (cancel.on) throw Cancelled()
                    val rel = f.relativeTo(src).path
                    val t = if (rel.isEmpty()) target else File(target, rel)
                    if (f.isDirectory) { if (!t.mkdirs() && !t.isDirectory) throw java.io.IOException("mkdir") }
                    else copyFile(f, t, cancel, count)
                }
            }
            Result(src.name, true, target, bytes = copied)
        } catch (e: Cancelled) {
            try { if (target.exists()) target.deleteRecursively() } catch (_: Exception) {}
            rollback(copied); Result(src.name, false, message = "اتلغى", cancelled = true)
        } catch (e: Exception) {
            try { if (target.exists()) target.deleteRecursively() } catch (_: Exception) {}
            rollback(copied); Result(src.name, false, message = if (e is VerifyFailed) "الملف المنسوخ مش مطابق للأصل، اتحذف" else "النسخ فشل — الأصل زي ما هو")
        }
    }

    private class Cancelled : RuntimeException()
    private class VerifyFailed : java.io.IOException("verify")

    private fun copyFile(src: File, target: File, cancel: Cancel, count: (Long) -> Unit) {
        val part = File(target.parentFile, target.name + ".part")
        val md = MessageDigest.getInstance("SHA-256")
        try {
            FileInputStream(src).use { input -> FileOutputStream(part).use { out ->
                val buf = ByteArray(BUF)
                while (true) {
                    if (cancel.on) throw Cancelled()
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n); md.update(buf, 0, n); count(n.toLong())
                }
                out.fd.sync()
            } }
            if (part.length() != src.length()) throw VerifyFailed()
            val want = md.digest()
            val back = MessageDigest.getInstance("SHA-256")
            FileInputStream(part).use { i -> val b = ByteArray(BUF); while (true) { val n = i.read(b); if (n < 0) break; back.update(b, 0, n) } }
            if (!MessageDigest.isEqual(want, back.digest())) throw VerifyFailed()
            part.setLastModified(src.lastModified())
            // Some card filesystems cannot rename atomically: fall back instead of reporting a failed copy
            // for a file that is actually correct.
            try {
                Files.move(part.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (e: java.io.IOException) {
                Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally { if (part.exists()) part.delete() }
    }
}

/** Past transfers, newest last, capped at 50. */
object TransferHistory {
    data class Entry(val t: Long, val name: String, val ok: Boolean, val bytes: Long, val note: String)
    private const val KEY = "transfer_history"; const val CAP = 50
    private fun p(c: Context) = c.getSharedPreferences("fm_settings", Context.MODE_PRIVATE)
    fun list(c: Context): List<Entry> = try {
        val a = JSONArray(p(c).getString(KEY, "[]"))
        (0 until a.length()).map { val o = a.getJSONObject(it); Entry(o.getLong("t"), o.getString("n"), o.getBoolean("o"), o.getLong("b"), o.optString("m")) }
    } catch (e: Exception) { emptyList() }
    fun add(c: Context, es: List<Entry>) {
        val all = (list(c) + es).takeLast(CAP)
        val a = JSONArray(); all.forEach { a.put(JSONObject().put("t", it.t).put("n", it.name).put("o", it.ok).put("b", it.bytes).put("m", it.note)) }
        p(c).edit().putString(KEY, a.toString()).apply()
    }
}
