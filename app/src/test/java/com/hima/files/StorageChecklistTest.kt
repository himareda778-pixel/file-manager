package com.hima.files

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

/** One test per point of the user's storage-accuracy checklist, run against the real code. Host tests only. */
class StorageChecklistTest {
    @Rule @JvmField val tmp = TemporaryFolder()
    private fun file(p: String, n: Int): File { val f = File(tmp.root, p); f.parentFile!!.mkdirs(); f.writeBytes(ByteArray(n)); return f }
    private val GB = 1_000_000_000L

    // 1. "count only top-level files": the walk must include subfolders.
    @Test fun p1_walkIncludesSubfolders() {
        file("a.bin", 10); file("d1/b.bin", 20); file("d1/d2/c.bin", 30)
        assertEquals(60L, FileOps.safeWalk(tmp.root) { true }.sumOf { it.length() })
    }
    // 2. "counting a file twice": a symlinked dir and a symlink loop must not duplicate files.
    @Test fun p2_symlinksAndLoopsDoNotDoubleCount() {
        file("d/a.bin", 100)
        try {
            Files.createSymbolicLink(File(tmp.root, "link").toPath(), File(tmp.root, "d").toPath())
            Files.createSymbolicLink(File(tmp.root, "d/loop").toPath(), tmp.root.toPath())
        } catch (e: Exception) { return }
        val found = FileOps.safeWalk(tmp.root) { true }
        assertEquals(1, found.size)
    }
    // 3. hidden files: skipped in walks (display choice, not part of the headline).
    @Test fun p3_hiddenSkippedInWalk() {
        file("a.bin", 10); file(".h.bin", 99); file(".hid/x.bin", 99)
        assertEquals(listOf("a.bin"), FileOps.safeWalk(tmp.root) { true }.map { it.name })
    }
    // 4. unreadable dir: the walk survives and still returns the readable files.
    @Test fun p4_unreadableDirDoesNotBreakWalk() {
        file("ok.bin", 10); val d = File(tmp.root, "locked"); d.mkdirs(); File(d, "x.bin").writeBytes(ByteArray(5))
        d.setReadable(false); d.setExecutable(false)
        try { assertTrue(FileOps.safeWalk(tmp.root) { true }.any { it.name == "ok.bin" }) } finally { d.setReadable(true); d.setExecutable(true) }
    }
    // 5. headline never depends on any folder/file/category sum, nor on cache accounting.
    @Test fun p5_headlineIndependentOfCategorySums() {
        val a = StorageModel.compute(StorageModel.Input(128 * GB, 112 * GB, 58 * GB, 58 * GB, 0, 0, 0, null))
        val b = StorageModel.compute(StorageModel.Input(128 * GB, 112 * GB, 58 * GB, 58 * GB, 30 * GB, 20 * GB, 10 * GB, 40 * GB))
        val c = StorageModel.compute(StorageModel.Input(128 * GB, 112 * GB, 58 * GB, 58 * GB, 90 * GB, 90 * GB, 90 * GB, 90 * GB))
        assertEquals(a.used, b.used); assertEquals(a.used, c.used)
        assertEquals(70 * GB, a.used)
        assertTrue(c.overlap)
    }
}
