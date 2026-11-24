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
