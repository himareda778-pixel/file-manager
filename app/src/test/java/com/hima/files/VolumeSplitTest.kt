package com.hima.files

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class VolumeSplitTest {
    private val roots = listOf("/storage/1234-5678")

    @Test fun pathsClassifyByVolume() {
        assertTrue(Volumes.isSd("/storage/1234-5678/DCIM/a.jpg", roots))
        assertTrue(Volumes.isSd("/storage/1234-5678", roots))
        assertFalse(Volumes.isSd("/storage/emulated/0/DCIM/a.jpg", roots))
        assertFalse(Volumes.isSd("/storage/1234-56789/x.jpg", roots)) // prefix trap: not the same volume
        assertFalse(Volumes.isSd("/storage/emulated/0/a.jpg", emptyList()))
    }

    @Test fun splitPartitionsFiles() {
        val files = listOf(File("/storage/emulated/0/DCIM/a.jpg"), File("/storage/1234-5678/DCIM/b.jpg"), File("/storage/emulated/0/Pictures/c.png"))
        val (internal, card) = Volumes.split(files, roots)
        assertEquals(2, internal.size)
        assertEquals(1, card.size)
        assertEquals("b.jpg", card[0].name)
    }

    @Test fun sdCardFiguresAreSeparateFromPhone() {
        val sd = StorageModel.Sd(128_000_000_000L, 60_000_000_000L, 60_000_000_000L)
        val r = StorageModel.computeSd(sd, images = 10_000_000_000L, video = 20_000_000_000L, audio = 1_000_000_000L)
        assertEquals(128_000_000_000L, r.capacity)
        assertEquals(68_000_000_000L, r.used)
        val names = r.segs.map { it.name }
        assertTrue("صور" in names && "فيديو" in names && "صوت" in names && "ملفات أخرى وغير مصنّف" in names)
        assertFalse("النظام والمحجوز (تقدير)" in names)
        assertFalse("تطبيقات" in names)
        // phone compute is untouched by the card: its segments never get the card's media
        val phone = StorageModel.compute(StorageModel.Input(128_000_000_000L, 110_000_000_000L, 40_000_000_000L, 40_000_000_000L, 5_000_000_000L, 6_000_000_000L, 1_000_000_000L, 10_000_000_000L, sd, 10_000_000_000L, 20_000_000_000L, 1_000_000_000L))
        val phoneImages = phone.segs.first { it.name == "صور" }.bytes
        assertEquals(5_000_000_000L, phoneImages)
    }
}
