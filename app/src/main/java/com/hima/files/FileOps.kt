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
    /** Name search under [root]: case-insensitive substring on file and folder names. Skips hidden
     *  entries and Android/data, Android/obb (Android blocks them for apps anyway). Stops at [limit]
     *  or when [cancelled]. Folders sort first, then newest first, then by name. */
    fun searchByName(root: File, query: String, limit: Int = 300, cancelled: () -> Boolean = { false }): List<File> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val out = ArrayList<File>()
        val rootPath = root.absolutePath
        fun walk(d: File) {
            if (cancelled() || out.size >= limit) return
            val kids = try { d.listFiles() } catch (e: Exception) { null } ?: return
            for (f in kids) {
                if (cancelled() || out.size >= limit) return
                if (f.name.startsWith(".")) continue
                val rel = f.absolutePath.removePrefix("$rootPath/")
                if (rel == "Android/data" || rel == "Android/obb") continue
                if (f.name.lowercase().contains(q)) out.add(f)
                if (f.isDirectory) walk(f)
            }
        }
        walk(root)
        return out.sortedWith(compareByDescending<File> { it.isDirectory }.thenByDescending { it.lastModified() }.thenBy { it.name.lowercase() })
    }


    /** True only for an existing regular file that is not a symlink. */
    fun isSafeRegularFile(f: File): Boolean = try {
        val p = f.toPath()
        Files.exists(p, LinkOption.NOFOLLOW_LINKS) &&
            Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) &&
            !Files.isSymbolicLink(p)
    } catch (e: Exception) { false }

    /**
     * Move [src] into [destDir]. Never overwrites: if an entry with the same
     * name already exists in destDir the move is refused. Files go through
     * the no-clobber link/exclusive-create path; directories move by atomic
     * same-filesystem rename, and a cross-filesystem directory move is
     * refused rather than risk a partial recursive copy.
     */
    fun move(src: File, destDir: File): Pair<Boolean, String?> {
        if (!src.exists()) return false to "الملف مش موجود"
        if (!destDir.isDirectory) return false to "الوجهة مش فولدر"
        val dest = File(destDir, src.name)
        if (src.canonicalPath == dest.canonicalPath) return false to "نفس المكان"
        if (src.isDirectory) {
            if (Files.isSymbolicLink(src.toPath())) return false to "مش بنقدر ننقل اختصارات"
            if (dest.exists()) return false to "فيه فولدر بنفس الاسم في «${destDir.name}»"
            // refuse moving a folder into itself or its own child
            if (dest.canonicalPath.startsWith(src.canonicalPath + File.separator)) return false to "مينفعش أنقل الفولدر جوه نفسه"
            return try {
                Files.move(src.toPath(), dest.toPath())
                true to null
            } catch (e: FileAlreadyExistsException) {
                false to "فيه فولدر بنفس الاسم في «${destDir.name}»"
            } catch (e: Exception) {
                false to "نقل الفولدر فشل — الأصل لسه مكانه"
            }
        }
        return moveNoClobber(src, dest, "فيه ملف بنفس الاسم في «${destDir.name}»")
    }

    /** Extension sets for the type-based category browsing (Samsung-style). */
    val categoryExts: Map<String, Set<String>> = linkedMapOf(
        "images" to setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "bmp", "svg"),
        "videos" to setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "ts"),
        "audio" to setOf("mp3", "aac", "wav", "ogg", "m4a", "flac", "opus"),
        "docs" to setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md"),
        "archives" to setOf("zip", "rar", "7z", "tar", "gz", "bz2", "apk"),
    )

    fun categoryOf(name: String): String? {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) return null
        return categoryExts.entries.firstOrNull { ext in it.value }?.key
    }

    /**
     * Symlink-safe, cycle-proof storage walk. Iterative with a visited set of
     * canonical directory paths, never follows symlinked directories, skips
     * hidden entries. Returns real regular files matching [accept].
     */
    fun safeWalk(root: File, maxResults: Int = 2000, respectNoMedia: Boolean = false, accept: (File) -> Boolean): List<File> {
        val out = ArrayList<File>()
        val seen = HashSet<String>()
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (stack.isNotEmpty() && out.size < maxResults) {
            val d = stack.removeLast()
            val canon = try { d.canonicalPath } catch (e: Exception) { continue }
            if (!seen.add(canon)) continue
            val kids = try { d.listFiles() } catch (e: Exception) { null } ?: continue
            if (respectNoMedia && kids.any { it.name == ".nomedia" }) continue
            for (k in kids) {
                if (k.name.startsWith(".")) continue
                try {
                    if (Files.isSymbolicLink(k.toPath())) continue
                    if (k.isDirectory) stack.add(k)
                    else if (k.isFile && accept(k)) out.add(k)
                } catch (e: Exception) { }
            }
        }
        return out
    }

    /** Largest files under [root], biggest first. Symlink-safe. */
    fun scanLarge(root: File, minBytes: Long, limit: Int = 50, exclude: (File) -> Boolean = { false }): List<File> =
        safeWalk(root) { it.length() >= minBytes && !exclude(it) }
            .sortedByDescending { it.length() }.take(limit)

    /** Result of a category scan: [files] newest first, [truncated] true when
     *  the walk hit its collection cap, so the UI must say results may be incomplete. */
    data class CategoryScan(val files: List<File>, val truncated: Boolean)

    /** Real device files of one [category] (key of [categoryExts]), newest first.
     *  Collects up to [collectCap] matches; sets truncated when more exist. */
    fun scanCategory(root: File, category: String, collectCap: Int = 5000, exclude: (File) -> Boolean = { false }, respectNoMedia: Boolean = false): CategoryScan {
        val exts = categoryExts[category] ?: return CategoryScan(emptyList(), false)
        val found = safeWalk(root, maxResults = collectCap + 1, respectNoMedia = respectNoMedia) { f ->
            !exclude(f) && f.name.substringAfterLast('.', "").lowercase() in exts
        }
        val truncated = found.size > collectCap
        return CategoryScan(
            found.take(collectCap).sortedByDescending { it.lastModified() },
            truncated,
        )
    }

    /**
     * Conservative no-clobber move. java.nio Files.move without
     * REPLACE_EXISTING checks-then-renames on Linux/Android (rename(2)
     * overwrites), so it is not a real no-clobber guarantee. Instead:
     * 1) hard-link dest->src: link(2) fails atomically with EEXIST if dest
     *    appears concurrently, then unlink src. Same-filesystem only.
     * 2) if linking is unsupported (cross-filesystem, FAT/sdcardfs): copy to
     *    dest with CREATE_NEW (O_EXCL, atomic refusal), then delete src.
     * Any failure leaves the original in place; a partial exclusive copy is
     * removed only while the source is still intact.
     */
    private fun moveNoClobber(src: File, dest: File, existsMsg: String): Pair<Boolean, String?> {
        if (dest.exists()) return false to existsMsg
        try {
            Files.createLink(dest.toPath(), src.toPath())
        } catch (e: FileAlreadyExistsException) {
            return false to existsMsg
        } catch (e: Exception) {
            // hard links unsupported here: exclusive-create copy fallback
            try {
                Files.newOutputStream(dest.toPath(),
                    java.nio.file.StandardOpenOption.CREATE_NEW,
                    java.nio.file.StandardOpenOption.WRITE).use { out ->
                    FileInputStream(src).use { it.copyTo(out) }
                }
            } catch (e2: FileAlreadyExistsException) {
                return false to existsMsg
            } catch (e2: Exception) {
                try { if (src.exists() && dest.exists()) dest.delete() } catch (_: Exception) {}
                return false to "النقل فشل — الأصل لسه مكانه"
            }
        }
        return try {
            Files.delete(src.toPath())
            true to null
        } catch (e: Exception) {
            // both copies exist and are identical; nothing was lost
            true to null
        }
    }

    /**
     * Rename [f] to [newName] inside its own folder. Refuses blank names,
     * names containing path separators, and any name that already exists.
     * Uses the same no-clobber strategy as [move].
     */
    fun rename(f: File, newName: String): Pair<Boolean, String?> {
        val n = newName.trim()
        if (n.isEmpty() || n == f.name) return false to null
        if (n.contains('/') || n.contains('\\')) return false to "اسم غير صالح"
        val parent = f.parentFile ?: return false to "مكان غير صالح"
        val dest = File(parent, n)
        return moveNoClobber(f, dest, "فيه حاجة بنفس الاسم")
    }

    /**
     * Copy [src] into [destDir], keeping the original. Never overwrites: a name clash gets "-1" etc.
     * Folders copy recursively (symlinks skipped, never into themselves). The size is checked after the
     * copy; on any failure the half-written copy (which this call created) is removed and the original is untouched.
     */
    fun copy(src: File, destDir: File): Pair<File?, String?> {
        if (!src.exists()) return null to "الملف مش موجود"
        if (!destDir.isDirectory) return null to "الوجهة مش فولدر"
        if (Files.isSymbolicLink(src.toPath())) return null to "مش بنقدر ننسخ اختصارات"
        if (src.isDirectory && File(destDir, src.name).canonicalPath.startsWith(src.canonicalPath + File.separator)) return null to "مينفعش أنسخ الفولدر جوه نفسه"
        if (src.isDirectory && destDir.canonicalPath == src.canonicalPath) return null to "مينفعش أنسخ الفولدر جوه نفسه"
        val target = uniqueDestination(destDir, src.name)
        return try {
            if (src.isFile) {
                Files.copy(src.toPath(), target.toPath(), java.nio.file.StandardCopyOption.COPY_ATTRIBUTES)
                if (target.length() != src.length()) throw java.io.IOException("size")
            } else {
                src.walkTopDown().onEnter { !Files.isSymbolicLink(it.toPath()) }.forEach { f ->
                    if (Files.isSymbolicLink(f.toPath())) return@forEach
                    val rel = f.relativeTo(src).path
                    val t = if (rel.isEmpty()) target else File(target, rel)
                    if (f.isDirectory) { if (!t.mkdirs() && !t.isDirectory) throw java.io.IOException("mkdir") }
                    else { Files.copy(f.toPath(), t.toPath(), java.nio.file.StandardCopyOption.COPY_ATTRIBUTES); if (t.length() != f.length()) throw java.io.IOException("size") }
                }
            }
            target to null
        } catch (e: Exception) {
            try { if (target.exists()) target.deleteRecursively() } catch (_: Exception) {}
            null to "النسخ فشل — الأصل زي ما هو"
        }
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
        // walkTopDown follows directory symlinks; without a canonical-path guard a symlink loop under storage
        // makes the scan run forever. safeWalk has the same guard.
        val seen = HashSet<String>()
        val all = try {
            root.walkTopDown()
                .onEnter { d ->
                    if (exclude(d)) return@onEnter false
                    val canon = try { d.canonicalPath } catch (e: Exception) { d.absolutePath }
                    seen.add(canon)
                }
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
                Trash.moveToTrash(f).first -> deleted++   // to the trash, never a permanent delete
                else -> { skipped++; notes.add("delete failed: ${f.name}") }
            }
        }
        if (!survivor.exists()) notes.add("WARNING: survivor missing after deletion")
        return DupeDeleteResult(deleted, skipped, survivor, notes)
    }
/** Create [name] inside [parent]; success when created or already an existing folder. */
    fun createFolder(parent: File, name: String): Pair<File?, String?> {
        val n = name.trim()
        if (n.isEmpty()) return null to "اكتب اسم الفولدر"
        if (n.contains('/') || n.contains('\\') || n == "." || n == "..") return null to "اسم غير صالح"
        val f = File(parent, n)
        if (f.exists()) return (if (f.isDirectory) f else null) to (if (f.isDirectory) null else "فيه ملف بنفس الاسم")
        return if (f.mkdirs()) f to null else null to "مقدرتش أعمل الفولدر"
    }

    /**
     * Pick a non-existing destination for [name] in [dir]: the name itself, or
     * "name-N.ext". Never returns a path that already exists, so an existing
     * download is never overwritten.
     */
    fun uniqueDestination(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        var i = 1
        while (f.exists()) {
            f = File(dir, if (ext.isEmpty()) "$base-$i" else "$base-$i.$ext")
            i++
        }
        return f
    }

    /** Strip anything that could escape the destination folder or break the filesystem. */
    fun sanitizeDownloadName(raw: String?): String {
        var n = (raw ?: "").substringBefore('?').trim()
        n = n.replace(Regex("[\\\\/\\x00-\\x1f]"), "")
        n = n.trim('.', ' ')
        if (n.isEmpty() || n == "." || n == "..") n = "download.bin"
        if (n.length > 100) {
            val ext = n.substringAfterLast('.', "")
            n = if (ext.isNotEmpty() && ext.length <= 8) n.take(95) + "." + ext else n.take(100)
        }
        return n
    }

    /** Resolve the download filename from Content-Disposition, else the URL path. */
    fun downloadNameFor(contentDisposition: String?, urlPath: String): String {
        if (contentDisposition != null) {
            Regex("filename\\*=UTF-8''([^;]+)").find(contentDisposition)?.let {
                return sanitizeDownloadName(java.net.URLDecoder.decode(it.groupValues[1], "UTF-8"))
            }
            Regex("filename=\"?([^\";]+)").find(contentDisposition)?.let {
                return sanitizeDownloadName(it.groupValues[1])
            }
        }
        return sanitizeDownloadName(urlPath.substringAfterLast('/').ifBlank { null })
    }

    /** Exact origin triplet: scheme://host:port with the default port filled in. */
    fun originOf(urlStr: String): String? {
        val u = try { java.net.URL(urlStr) } catch (e: Exception) { return null }
        val scheme = u.protocol.lowercase()
        val host = u.host?.lowercase() ?: return null
        val port = if (u.port != -1) u.port else u.defaultPort
        return "$scheme://$host:$port"
    }

    data class DownloadResult(val ok: Boolean, val file: File?, val message: String, val cancelled: Boolean = false)

    /**
     * Download [urlStr] (http/https only) into [destDir]. Follows up to 5
     * redirects, streams to a temp file, and only then moves it into its
     * final unique name, so an error or cancellation never leaves a partial
     * file behind and never overwrites anything.
     */
    fun download(
        urlStr: String,
        destDir: File,
        userAgent: String? = null,
        cookieForOrigin: Pair<String, String>? = null,
        progress: (done: Long, total: Long) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): DownloadResult {
        if (!urlStr.startsWith("http://") && !urlStr.startsWith("https://"))
            return DownloadResult(false, null, "حط رابط http/https صحيح")
        var current = urlStr
        var temp: File? = null
        try {
            var conn: java.net.HttpURLConnection? = null
            var redirects = 0
            while (true) {
                conn = java.net.URL(current).openConnection() as java.net.HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15000
                conn.readTimeout = 30000
                conn.setRequestProperty("User-Agent", userAgent ?: "Mozilla/5.0 (Linux; Android) FileManager/1.0")
                // Session cookies are attached only while the request stays on the
                // exact origin (scheme + host + port) they belong to. Any redirect
                // that changes host, port, or scheme (including an HTTPS→HTTP
                // downgrade) drops them; never forwarded, never logged.
                if (cookieForOrigin != null) {
                    if (originOf(current) == cookieForOrigin.first) {
                        conn.setRequestProperty("Cookie", cookieForOrigin.second)
                    }
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    if (++redirects > 5) { conn.disconnect(); return DownloadResult(false, null, "تحويلات كتير") }
                    val loc = conn.getHeaderField("Location")
                        ?: run { conn.disconnect(); return DownloadResult(false, null, "تحويل بدون وجهة") }
                    val next = java.net.URL(java.net.URL(current), loc).toString()
                    if (!next.startsWith("http://") && !next.startsWith("https://")) {
                        conn.disconnect(); return DownloadResult(false, null, "تحويل لبروتوكول غير مدعوم")
                    }
                    conn.disconnect()
                    current = next
                    continue
                }
                if (code !in 200..299) { conn.disconnect(); return DownloadResult(false, null, "السيرفر رد بكود $code") }
                break
            }
            val total = conn!!.contentLengthLong
            val name = downloadNameFor(conn.getHeaderField("Content-Disposition"), java.net.URL(current).path ?: "")
            // A killed download leaves a hidden .dl-*.part behind and the browser hides dot-files, so the user
            // could never see or delete it. The prefix is ours only, so sweep them before starting.
            try { destDir.listFiles()?.forEach { if (it.isFile && it.name.startsWith(".dl-") && it.name.endsWith(".part")) it.delete() } } catch (_: Exception) {}
            temp = File.createTempFile(".dl-", ".part", destDir)
            var done = 0L
            conn.inputStream.use { inp ->
                java.io.FileOutputStream(temp).use { fos ->
                    val buf = ByteArray(65536)
                    var r: Int
                    while (inp.read(buf).also { r = it } != -1) {
                        if (isCancelled()) {
                            return DownloadResult(false, null, "اتلغى", cancelled = true)
                        }
                        fos.write(buf, 0, r)
                        done += r
                        progress(done, total)
                    }
                }
            }
            if (total >= 0 && done != total) {
                return DownloadResult(false, null, "التنزيل اتقطع قبل ما يكمل")
            }
            val final = uniqueDestination(destDir, name)
            val (moved, mErr) = moveNoClobber(temp, final, "في ملف بنفس الاسم")
            if (!moved) return DownloadResult(false, null, mErr ?: "فشل حفظ الملف")
            temp = null
            return DownloadResult(true, final, final.name)
        } catch (e: Exception) {
            return DownloadResult(false, null, e.message ?: "خطأ غير معروف", cancelled = isCancelled())
        } finally {
            temp?.delete()
        }
    }
}
