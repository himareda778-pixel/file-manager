package com.hima.files

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Random

class TransferEngineTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun file(dir: File, name: String, size: Int, seed: Long = 1): File = File(dir, name).also { it.parentFile.mkdirs(); val b = ByteArray(size); Random(seed).nextBytes(b); it.writeBytes(b) }

    @Test fun copiesVerifiedAndLeavesNoPartFile() {
        val src = tmp.newFolder("s"); val dst = tmp.newFolder("d")
        val f = file(src, "a.bin", 300_000)
        val r = TransferEngine.copyAll(listOf(f), dst, TransferEngine.Cancel())
        assertTrue(r[0].ok); assertArrayEquals(f.readBytes(), File(dst, "a.bin").readBytes())
        assertEquals(listOf("a.bin"), dst.list()!!.toList())
        assertEquals(f.lastModified() / 1000, File(dst, "a.bin").lastModified() / 1000)
    }
    @Test fun neverOverwritesAndKeepsOriginal() {
        val src = tmp.newFolder("s"); val dst = tmp.newFolder("d")
        val f = file(src, "a.bin", 1000); val existing = file(dst, "a.bin", 50, seed = 9); val before = existing.readBytes()
        val r = TransferEngine.copyAll(listOf(f), dst, TransferEngine.Cancel())
        assertTrue(r[0].ok); assertEquals("a-1.bin", r[0].target!!.name)
        assertArrayEquals(before, existing.readBytes()); assertTrue(f.exists())
    }
    @Test fun cancelMidFileRemovesPartialAndKeepsOriginal() {
        val src = tmp.newFolder("s"); val dst = tmp.newFolder("d")
        val f = file(src, "big.bin", 2_000_000); val c = TransferEngine.Cancel()
        var ticks = 0
        val r = TransferEngine.copyAll(listOf(f), dst, c, clock = { (ticks++) * 300_000_000L }) { p -> if (p.done > 0) c.on = true }
        assertTrue(r[0].cancelled); assertFalse(r[0].ok)
        assertEquals(emptyList<String>(), dst.list()!!.toList()); assertTrue(f.exists()); assertEquals(2_000_000L, f.length())
    }
    @Test fun cancelBetweenFilesKeepsFinishedOnes() {
        val src = tmp.newFolder("s"); val dst = tmp.newFolder("d")
        val a = file(src, "a", 1000); val b = file(src, "b", 1000); val c = TransferEngine.Cancel()
        var n = 0
        val r = TransferEngine.copyAll(listOf(a, b), dst, c, clock = { (n++) * 300_000_000L }) { p -> if (p.name == "b") c.on = true }
        assertTrue(r[0].ok); assertTrue(r[1].cancelled); assertEquals(listOf("a"), dst.list()!!.toList())
    }
    @Test fun folderCopyIsRecursiveAndRollsBackOnCancel() {
        val src = tmp.newFolder("s"); val dst = tmp.newFolder("d")
        val root = File(src, "dir"); file(root, "x/1", 10); file(root, "x/y/2", 20); File(root, "empty").mkdirs()
        val ok = TransferEngine.copyAll(listOf(root), dst, TransferEngine.Cancel())
        assertTrue(ok[0].ok); assertEquals(30L, ok[0].bytes); assertTrue(File(dst, "dir/empty").isDirectory); assertEquals(20L, File(dst, "dir/x/y/2").length())
        val dst2 = tmp.newFolder("d2"); val c = TransferEngine.Cancel(); c.on = true
        val r = TransferEngine.copyAll(listOf(root), dst2, c)
        assertTrue(r[0].cancelled); assertEquals(0, dst2.list()!!.size)
    }
    @Test fun refusesCopyIntoItself() {
        val src = tmp.newFolder("s"); val root = File(src, "dir"); file(root, "f", 5)
        val r = TransferEngine.copyAll(listOf(root), root, TransferEngine.Cancel())
        assertFalse(r[0].ok); assertEquals(listOf("f"), root.list()!!.toList())
    }
    @Test fun etaAndSpeedMath() {
        val (rate, eta) = TransferEngine.etaSeconds(2_000_000, 10_000_000, 2_000_000_000L)
        assertEquals(1_000_000.0, rate, 1e-6); assertEquals(8L, eta)
        assertNull(TransferEngine.etaSeconds(0, 100, 1_000_000_000L).second)
        assertNull(TransferEngine.etaSeconds(10, 100, 0).second)
    }
    @Test fun progressTotalsMatchAndEndsAtTotal() {
        val src = tmp.newFolder("s"); val dst = tmp.newFolder("d")
        val a = file(src, "a", 700_000); val b = file(src, "b", 500_000); var last: TransferEngine.Progress? = null
        TransferEngine.copyAll(listOf(a, b), dst, TransferEngine.Cancel()) { last = it }
        assertEquals(1_200_000L, last!!.total); assertEquals(1_200_000L, last!!.done)
    }
    @Test fun sortByTypeGroupsExtensionsThenName() {
        val d = tmp.newFolder("t"); val fs = listOf("b.txt", "a.mp3", "c.txt", "z.apk").map { File(d, it).also { f -> f.writeText("x") } } + File(d, "folder").also { it.mkdirs() }
        assertEquals(listOf("folder", "z.apk", "a.mp3", "b.txt", "c.txt"), SortMode.apply(fs, "type").map { it.name })
    }
}
