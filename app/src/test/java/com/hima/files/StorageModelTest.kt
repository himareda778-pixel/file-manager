package com.hima.files

import org.junit.Assert.*
import org.junit.Test

class StorageModelTest {
    private val GB = 1_000_000_000L
    @Test fun phone128ReadsAs128NotPartitionSize() {
        val r = StorageModel.compute(StorageModel.Input(128 * GB, 105 * GB, 40 * GB, 38 * GB, 14 * GB, 9 * GB, 3 * GB, 21 * GB))
        assertEquals(128 * GB, r.capacity)
        assertEquals(88 * GB, r.used)
        assertTrue(r.capacityFromDevice)
        // system = 128-105 = 23 GB measured, other = 88-14-9-3-21-23 = 18
        assertEquals(23 * GB, r.segs.first { it.name.startsWith("النظام") }.bytes)
        assertEquals(18 * GB, r.segs.first { it.name.startsWith("ملفات أخرى") }.bytes)
        assertEquals(r.used, r.segs.sumOf { it.bytes })
    }
    @Test fun withoutDeviceCapacityFallsBackToPartitionAndSaysSo() {
        val r = StorageModel.compute(StorageModel.Input(0, 105 * GB, 40 * GB, 38 * GB, 10 * GB, 0, 0, null))
        assertFalse(r.capacityFromDevice)
        assertEquals(105 * GB, r.capacity)
        assertEquals(65 * GB, r.used)
        assertTrue(r.appsUnknown)
        assertNull(r.segs.firstOrNull { it.name.startsWith("النظام") })
    }
    @Test fun overlappingCategoriesNeverGoNegative() {
        val r = StorageModel.compute(StorageModel.Input(64 * GB, 52 * GB, 40 * GB, 38 * GB, 20 * GB, 0, 0, 20 * GB))
        assertTrue(r.overlap)
        assertTrue(r.segs.all { it.bytes > 0 })
        assertTrue(r.barTotal >= r.segs.sumOf { it.bytes })
    }
    @Test fun freeNeverExceedsCapacity() {
        val r = StorageModel.compute(StorageModel.Input(64 * GB, 52 * GB, 90 * GB, 38 * GB, 0, 0, 0, 0))
        assertEquals(0L, r.used)
    }
    @Test fun capacityLabelIsDecimalGB() {
        assertEquals(ar("128") + "\u00A0جيجا", StorageModel.fmtCapacity(128 * GB))
    }
}

class StorageUnitTest {
    private val GB = 1_000_000_000L
    @Test fun gibSizedVolumeShowsAdvertisedDecimalSizeAndDecimalUsed() {
        val cap = 128L shl 30 // 137,438,953,472 bytes: what the handset reported (128 GiB)
        val free = 58_700_000_000L
        val r = StorageModel.compute(StorageModel.Input(cap, 105L shl 30, free, free, 0, 0, 0, null))
        assertEquals(128 * GB, r.capacity)
        assertEquals(128 * GB - free, r.used)
        assertEquals(StorageModel.DEC_GB, r.unit)
        assertEquals(ar("128") + "\u00A0جيجا", StorageModel.fmtCapacity(r.capacity, r.unit))
        assertEquals(ar("69.3") + " جيجا", StorageModel.fmtDec(r.used, r.unit))
    }
    @Test fun roundStorageSizeIsGibAware() {
        val gib = 1L shl 30
        assertEquals(128 * GB, StorageModel.roundStorageSize(128 * gib))
        assertEquals(256 * GB, StorageModel.roundStorageSize(128 * gib + 1))
        assertEquals(128 * GB, StorageModel.roundStorageSize(128 * GB))
        assertEquals(128 * GB, StorageModel.roundStorageSize(119 * GB))
        assertEquals(64 * GB, StorageModel.roundStorageSize(64 * gib))
        assertEquals(256 * GB, StorageModel.roundStorageSize(256 * gib))
        assertEquals(512 * GB, StorageModel.roundStorageSize(256 * gib + 1))
        assertEquals(1000 * GB, StorageModel.roundStorageSize(1013077688320L)) // b/268571529
        assertEquals(1000 * GB, StorageModel.roundStorageSize(512 * gib + 1))
        assertEquals(32 * GB, StorageModel.roundStorageSize(32 * GB - 1))
        // independent example from the evolution-x review (stock AOSP gives 128 GB for this 64 GB card)
        assertEquals(64 * GB, StorageModel.roundStorageSize(64087916544L))
    }
    @Test fun incompatibleInputsKeepInvariants() {
        val gib = 1L shl 30
        val cases = listOf(
            StorageModel.Input(128 * gib, 135_000_000_000L, 58 * GB, 50 * GB, 30 * GB, 30 * GB, 30 * GB, 40 * GB), // partition > advertised
            StorageModel.Input(128 * gib, 100 * GB, 300 * GB, 300 * GB, 0, 0, 0, null),                           // free > total
            StorageModel.Input(128 * gib, 100 * GB, -5, -5, 0, 0, 0, 0),                                          // negative free
            StorageModel.Input(120 * GB, 100 * GB, 20 * GB, 20 * GB, 10 * GB, 0, 0, 5 * GB),                      // non power of two
            StorageModel.Input(0, 100 * GB, 20 * GB, 20 * GB, 10 * GB, 0, 0, 5 * GB),                             // unknown capacity
            StorageModel.Input(50 * GB, 100 * GB, 20 * GB, 20 * GB, 10 * GB, 0, 0, 5 * GB)                        // capacity < partition
        )
        for (i in cases) {
            val r = StorageModel.compute(i)
            assertTrue(r.used in 0..r.capacity)
            assertTrue(r.segs.all { it.bytes > 0 })
            if (!r.overlap) assertEquals(r.used, r.segs.sumOf { it.bytes })
            assertEquals(StorageModel.DEC_GB, r.unit)
        }
        assertEquals(128 * GB, StorageModel.compute(cases[3].let { StorageModel.Input(120 * GB, it.partitionTotal, it.free, it.available, 0, 0, 0, null) }).capacity)
        assertFalse(StorageModel.compute(cases[4]).capacityFromDevice)
    }
}

class SearchByNameTest {
    @org.junit.Rule @JvmField val tmp = org.junit.rules.TemporaryFolder()
    @Test fun findsFilesAndFoldersByNameSkipsHiddenAndAndroidData() {
        val root = tmp.root
        java.io.File(root, "Docs/Invoice").mkdirs()
        java.io.File(root, "Docs/invoice-2026.pdf").writeText("x")
        java.io.File(root, "Docs/notes.txt").writeText("invoice inside the content only")
        java.io.File(root, ".hidden").mkdirs(); java.io.File(root, ".hidden/invoice.txt").writeText("x")
        java.io.File(root, "Android/data/app").mkdirs(); java.io.File(root, "Android/data/app/invoice.db").writeText("x")
        val r = FileOps.searchByName(root, " INVOICE ")
        assertEquals(listOf("Invoice", "invoice-2026.pdf"), r.map { it.name })
        assertTrue(r[0].isDirectory)
        assertTrue(FileOps.searchByName(root, "").isEmpty())
        assertEquals(1, FileOps.searchByName(root, "invoice", limit = 1).size)
    }

    @Test fun resultsAreNewestFirstWithinFoldersThenFiles() {
        val root = tmp.root
        val old = java.io.File(root, "zz-old-qry.txt").apply { writeText("x"); setLastModified(1_000_000_000_000L) }
        val new = java.io.File(root, "aa-new-qry.txt").apply { writeText("x"); setLastModified(1_700_000_000_000L) }
        val dOld = java.io.File(root, "qry-dold").apply { mkdirs(); setLastModified(1_100_000_000_000L) }
        val dNew = java.io.File(root, "qry-dnew").apply { mkdirs(); setLastModified(1_600_000_000_000L) }
        // lastModified of a dir changes when files are created inside; set again after creation
        dOld.setLastModified(1_100_000_000_000L); dNew.setLastModified(1_600_000_000_000L)
        assertEquals(listOf("qry-dnew", "qry-dold", "aa-new-qry.txt", "zz-old-qry.txt"), FileOps.searchByName(root, "qry").map { it.name })
    }
}
