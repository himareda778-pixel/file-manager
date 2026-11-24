package com.hima.files

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class TrashCopyTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var base: File
    @Before fun setUp() { base = tmp.newFolder("storage"); Trash.rootBase = base }
    @After fun tearDown() { Trash.rootBase = null }
    private fun file(rel: String, text: String): File = File(base, rel).also { it.parentFile.mkdirs(); it.writeText(text) }

    @Test fun trashThenRestoreReturnsSameContentToSamePlace() {
        val f = file("docs/a.txt", "hello")
        val (ok, err) = Trash.moveToTrash(f)
        assertTrue(err, ok); assertFalse(f.exists())
        val items = Trash.list(); assertEquals(1, items.size)
        assertEquals("hello", items[0].file.readText())
        val (r, e) = Trash.restore(items[0])
        assertNotNull(e, r); assertEquals(f.absolutePath, r!!.absolutePath)
        assertEquals("hello", f.readText()); assertEquals(0, Trash.list().size)
    }
    @Test fun restoreRecreatesMissingParent() {
        val f = file("gone/x/a.txt", "1"); Trash.moveToTrash(f); File(base, "gone").deleteRecursively()
        val (r, _) = Trash.restore(Trash.list()[0]); assertNotNull(r); assertEquals("1", f.readText())
    }
    @Test fun restoreNeverOverwritesANewerFileOfTheSameName() {
        val f = file("a.txt", "old"); Trash.moveToTrash(f); file("a.txt", "new")
        val (r, _) = Trash.restore(Trash.list()[0])
        assertEquals("new", f.readText()); assertEquals("old", r!!.readText()); assertEquals("a-1.txt", r.name)
    }
    @Test fun foldersGoToTrashWithContentsAndComeBack() {
        file("d/sub/a.txt", "A"); file("d/b.txt", "B")
        assertTrue(Trash.moveToTrash(File(base, "d")).first)
        assertFalse(File(base, "d").exists())
        Trash.restore(Trash.list()[0])
        assertEquals("A", File(base, "d/sub/a.txt").readText()); assertEquals("B", File(base, "d/b.txt").readText())
    }
    @Test fun trashIsNeverEmptiedByItselfAndOnlyDeleteForeverRemoves() {
        val f = file("a.txt", "x"); Trash.moveToTrash(f)
        Trash.list(); Trash.totalBytes(); Trash.list()
        assertEquals(1, Trash.list().size)
        assertTrue(Trash.deleteForever(Trash.list()[0])); assertEquals(0, Trash.list().size)
    }
    @Test fun refusesStorageRootTrashItselfSymlinkAndMissing() {
        assertFalse(Trash.moveToTrash(base).first)
        file("a.txt", "x"); Trash.moveToTrash(File(base, "a.txt"))
        assertFalse(Trash.moveToTrash(Trash.root()).first)
        assertFalse(Trash.moveToTrash(File(base, "nope")).first)
        val target = file("real.txt", "r"); val link = File(base, "ln.txt")
        try { Files.createSymbolicLink(link.toPath(), target.toPath()) } catch (e: Exception) { return }
        assertFalse(Trash.moveToTrash(link).first); assertEquals("r", target.readText())
    }
    @Test fun copyKeepsOriginalAndContent() {
        val f = file("a.txt", "data"); val d = tmp.newFolder("dest")
        val (r, e) = FileOps.copy(f, d); assertNotNull(e, r)
        assertEquals("data", f.readText()); assertEquals("data", File(d, "a.txt").readText())
    }
    @Test fun copyNameClashGetsSuffixAndKeepsBoth() {
        val f = file("a.txt", "new"); val d = tmp.newFolder("dest"); File(d, "a.txt").writeText("old")
        val (r, _) = FileOps.copy(f, d)
        assertEquals("old", File(d, "a.txt").readText()); assertEquals("new", r!!.readText()); assertEquals("a-1.txt", r.name)
    }
    @Test fun folderCopyRecursesAndLeavesSource() {
        file("d/s/a.txt", "A"); file("d/b.txt", "B"); val dest = tmp.newFolder("dest")
        val (r, e) = FileOps.copy(File(base, "d"), dest); assertNotNull(e, r)
        assertEquals("A", File(dest, "d/s/a.txt").readText()); assertEquals("B", File(dest, "d/b.txt").readText())
        assertEquals("A", File(base, "d/s/a.txt").readText())
    }
    @Test fun copyIntoItselfRefused() {
        file("d/a.txt", "A"); val (r, e) = FileOps.copy(File(base, "d"), File(base, "d/sub").also { it.mkdirs() })
        assertNull(r); assertNotNull(e); assertFalse(File(base, "d/sub/d").exists())
    }
    @Test fun sortModes() {
        val a = file("b.txt", "1234").also { it.setLastModified(3000) }
        val b = file("a.txt", "12").also { it.setLastModified(1000) }
        val c = file("c.txt", "123456").also { it.setLastModified(2000) }
        val dir = File(base, "zdir").also { it.mkdirs(); it.setLastModified(500) }
        val l = listOf(a, b, c, dir)
        assertEquals(listOf("b.txt", "c.txt", "a.txt", "zdir"), SortMode.apply(l, "new").map { it.name })
        assertEquals(listOf("zdir", "a.txt", "c.txt", "b.txt"), SortMode.apply(l, "old").map { it.name })
        assertEquals(listOf("a.txt", "b.txt", "c.txt", "zdir"), SortMode.apply(l, "name").map { it.name })
        assertEquals(listOf("c.txt", "b.txt", "a.txt", "zdir"), SortMode.apply(l, "size").map { it.name })
        assertEquals("zdir", SortMode.apply(l, "new", foldersFirst = true)[0].name)
    }
}
