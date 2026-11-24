package com.hima.files

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class FileOpsTest {
    @get:Rule val tmp = TemporaryFolder()
    @org.junit.Before fun trashSeam() { Trash.rootBase = tmp.root }
    @org.junit.After fun trashSeamOff() { Trash.rootBase = null }

    private fun file(name: String, content: String, dir: File = tmp.root, mtime: Long? = null): File {
        val f = File(dir, name)
        f.parentFile?.mkdirs()
        f.writeText(content)
        if (mtime != null) f.setLastModified(mtime)
        return f
    }

    @Test fun moveSuccessPreservesContent() {
        val src = file("a.txt", "hello-world")
        val destDir = tmp.newFolder("dest")
        val (ok, err) = FileOps.move(src, destDir)
        assertTrue("move failed: $err", ok)
        assertFalse(src.exists())
        assertEquals("hello-world", File(destDir, "a.txt").readText())
    }

    @Test fun moveCollisionRefusedAndBothSurvive() {
        val src = file("a.txt", "NEW-CONTENT")
        val destDir = tmp.newFolder("dest")
        file("a.txt", "ORIGINAL-DEST", destDir)
        val (ok, err) = FileOps.move(src, destDir)
        assertFalse(ok); assertNotNull(err)
        assertEquals("NEW-CONTENT", src.readText())
        assertEquals("ORIGINAL-DEST", File(destDir, "a.txt").readText())
    }

    @Test fun renameCollisionRefusedAndBothSurvive() {
        val a = file("a.txt", "AAA")
        file("b.txt", "BBB")
        val (ok, err) = FileOps.rename(a, "b.txt")
        assertFalse(ok); assertNotNull(err)
        assertEquals("AAA", a.readText())
        assertEquals("BBB", File(tmp.root, "b.txt").readText())
    }

    @Test fun renameRejectsSeparator() {
        val a = file("a.txt", "AAA")
        val (ok, _) = FileOps.rename(a, "sub/evil.txt")
        assertFalse(ok)
        assertTrue(a.exists())
        assertFalse(File(tmp.root, "sub/evil.txt").exists())
    }

    @Test fun deleteRefusesSymlink() {
        val real = file("real.txt", "DATA")
        val link = File(tmp.root, "link.txt")
        Files.createSymbolicLink(link.toPath(), real.toPath())
        assertFalse(FileOps.delete(link))
        assertTrue(Files.isSymbolicLink(link.toPath()))
        assertEquals("DATA", real.readText())
    }

    @Test fun scanDupesGroupsOldestFirstAndSkipsSymlinks() {
        val old = file("old.bin", "SAME-CONTENT-SAME-CONTENT", mtime = 1000)
        val new = file("new.bin", "SAME-CONTENT-SAME-CONTENT", mtime = 2000)
        file("other.bin", "DIFFERENT-CONTENT-HERE!")
        val link = File(tmp.root, "link.bin")
        Files.createSymbolicLink(link.toPath(), old.toPath())
        val groups = FileOps.scanDupes(tmp.root, 1)
        assertEquals(1, groups.size)
        assertEquals(listOf(old.canonicalFile, new.canonicalFile), groups[0].map { it.canonicalFile })
    }

    @Test fun dupeDeleteKeepsOldestAndItsContent() {
        val old = file("old.bin", "PAYLOAD", mtime = 1000)
        val mid = file("mid.bin", "PAYLOAD", mtime = 2000)
        val new = file("new.bin", "PAYLOAD", mtime = 3000)
        val r = FileOps.deleteDuplicateCopies(listOf(old, mid, new))
        assertEquals(2, r.deleted); assertEquals(0, r.skipped)
        assertEquals("PAYLOAD", old.readText())
        assertFalse(mid.exists()); assertFalse(new.exists())
    }

    @Test fun dupeDeleteSkipsChangedFile() {
        val a = file("a.bin", "PAYLOAD", mtime = 1000)
        val b = file("b.bin", "PAYLOAD", mtime = 2000)
        // scan-time group built, then b changes before deletion
        b.writeText("EDITED-AFTER-SCAN")
        val r = FileOps.deleteDuplicateCopies(listOf(a, b))
        assertEquals(0, r.deleted); assertEquals(1, r.skipped)
        assertEquals("PAYLOAD", a.readText())
        assertEquals("EDITED-AFTER-SCAN", b.readText())
    }

    @Test fun dupeDeleteDedupesIdenticalPaths() {
        val a = file("a.bin", "PAYLOAD", mtime = 1000)
        val b = file("b.bin", "PAYLOAD", mtime = 2000)
        val r = FileOps.deleteDuplicateCopies(listOf(a, a, b))
        assertEquals(1, r.deleted)
        assertEquals("PAYLOAD", a.readText())
        assertFalse(b.exists())
    }

    @Test fun dupeDeleteSymlinkToSameTargetCollapses_nothingDeleted() {
        // a symlink canonicalizes to its target, so [a, link->a] is ONE file;
        // with no second distinct copy nothing may be deleted
        val a = file("a.bin", "PAYLOAD", mtime = 1000)
        val link = File(tmp.root, "link.bin")
        Files.createSymbolicLink(link.toPath(), a.toPath())
        val r = FileOps.deleteDuplicateCopies(listOf(a, link))
        assertEquals(0, r.deleted)
        assertTrue(a.exists()); assertTrue(Files.isSymbolicLink(link.toPath()))
        assertEquals("PAYLOAD", a.readText())
    }

    @Test fun dupeDeleteSkipsDanglingSymlink() {
        // scanDupes never emits symlinks; if a path became a dangling symlink
        // after the scan it must be skipped, never deleted
        val a = file("a.bin", "PAYLOAD", mtime = 1000)
        val b = file("b.bin", "PAYLOAD", mtime = 2000)
        val group = listOf(a, b)
        b.delete()
        val link = File(tmp.root, "b.bin")
        Files.createSymbolicLink(link.toPath(), File(tmp.root, "gone.bin").toPath())
        val r = FileOps.deleteDuplicateCopies(group)
        assertEquals(0, r.deleted); assertEquals(1, r.skipped)
        assertTrue(a.exists()); assertTrue(Files.isSymbolicLink(link.toPath()))
    }

    @Test fun dupeDeleteRefusesWhenSurvivorUnsafe() {
        val real = file("real.bin", "PAYLOAD", mtime = 1000)
        val link = File(tmp.root, "link.bin")
        Files.createSymbolicLink(link.toPath(), real.toPath())
        link.setLastModified(500)
        val r = FileOps.deleteDuplicateCopies(listOf(link, real))
        assertEquals(0, r.deleted)
        assertEquals("PAYLOAD", real.readText())
    }

    @Test fun cancelPathIsNoCallNoChange() {
        // Cancellation in the UI means the positive handler (FileOps.delete)
        // is never invoked; this pins the invariant that scan/build alone
        // never mutates anything.
        val a = file("a.bin", "PAYLOAD", mtime = 1000)
        val b = file("b.bin", "PAYLOAD", mtime = 2000)
        val groups = FileOps.scanDupes(tmp.root, 1)
        assertEquals(1, groups.size)
        assertTrue(a.exists()); assertTrue(b.exists())
        assertEquals("PAYLOAD", a.readText()); assertEquals("PAYLOAD", b.readText())
    }

    @Test fun moveDirectorySameVolume() {
        val srcDir = tmp.newFolder("folder-src")
        file("inner.txt", "inner-content", srcDir)
        val destDir = tmp.newFolder("dest-dir")
        val (ok, err) = FileOps.move(srcDir, destDir)
        assertTrue("folder move failed: $err", ok)
        assertFalse(srcDir.exists())
        assertEquals("inner-content", File(destDir, "folder-src/inner.txt").readText())
    }

    @Test fun moveDirectoryCollisionRefused() {
        val srcDir = tmp.newFolder("dup")
        file("inner.txt", "SRC", srcDir)
        val destDir = tmp.newFolder("dest-dup")
        File(destDir, "dup").mkdirs()
        file("keep.txt", "DEST", File(destDir, "dup"))
        val (ok, err) = FileOps.move(srcDir, destDir)
        assertFalse(ok); assertNotNull(err)
        assertTrue(srcDir.exists())
        assertEquals("DEST", File(destDir, "dup/keep.txt").readText())
    }

    @Test fun moveDirectoryIntoItselfRefused() {
        val srcDir = tmp.newFolder("self-move")
        val child = File(srcDir, "child"); child.mkdirs()
        val (ok, err) = FileOps.move(srcDir, child)
        assertFalse(ok); assertNotNull(err)
        assertTrue(File(srcDir, "child").isDirectory)
    }

    @Test fun scanLargeIgnoresSymlinkCycles() {
        val dir = tmp.newFolder("cycle")
        file("big.bin", "x".repeat(100), dir)
        // symlink the directory into itself: a recursive walker would loop forever
        Files.createSymbolicLink(File(dir, "loop").toPath(), dir.toPath())
        val files = FileOps.scanLarge(tmp.root, 10)
        assertEquals(1, files.size)
        assertEquals("big.bin", files[0].name)
    }

    @Test fun safeWalkSkipsHiddenAndSymlinkedDirs() {
        val real = tmp.newFolder("real")
        file("keep.txt", "k", real)
        val hidden = File(tmp.root, ".hidden"); hidden.mkdirs()
        file("secret.txt", "s", hidden)
        Files.createSymbolicLink(File(tmp.root, "link-to-real").toPath(), real.toPath())
        val found = FileOps.safeWalk(tmp.root) { true }
        assertEquals(listOf("keep.txt"), found.map { it.name })
    }

    @Test fun scanCategoryGroupsByExtensionNewestFirst() {
        file("old-pic.jpg", "a", mtime = 1000)
        file("new-pic.png", "bb", mtime = 2000)
        file("clip.mp4", "ccc", mtime = 1500)
        file("notes.txt", "dddd", mtime = 3000)
        val images = FileOps.scanCategory(tmp.root, "images")
        assertFalse(images.truncated)
        assertEquals(listOf("new-pic.png", "old-pic.jpg"), images.files.map { it.name })
        val videos = FileOps.scanCategory(tmp.root, "videos")
        assertEquals(listOf("clip.mp4"), videos.files.map { it.name })
        val docs = FileOps.scanCategory(tmp.root, "docs")
        assertEquals(listOf("notes.txt"), docs.files.map { it.name })
        assertTrue(FileOps.scanCategory(tmp.root, "audio").files.isEmpty())
    }

    @Test fun scanCategoryFlagsTruncationAtCap() {
        for (i in 1..5) file("pic-$i.jpg", "x", mtime = i * 1000L)
        val scan = FileOps.scanCategory(tmp.root, "images", collectCap = 3)
        // cap cuts by traversal order; the truncated flag is the honest signal
        assertTrue(scan.truncated)
        assertEquals(3, scan.files.size)
        assertTrue(scan.files.all { it.name.startsWith("pic-") })
        // within the collected set, order is newest-first
        assertEquals(scan.files.sortedByDescending { it.lastModified() }, scan.files)
    }

    @Test fun categoryOfMapsKnownExtensions() {
        assertEquals("images", FileOps.categoryOf("صورة.JPG"))
        assertEquals("archives", FileOps.categoryOf("app-release.apk"))
        assertEquals("docs", FileOps.categoryOf("تقرير.PDF"))
        assertNull(FileOps.categoryOf("no-extension"))
        assertNull(FileOps.categoryOf("weird.xyz123"))
    }
}
