package com.ibrahim.malafaty;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The owner's Galaxy A16 is a 128 GB phone. The 1.0.x rebuild read 105 because it only looked at the
 * StatFs data partition; 1.7.2 read 128 because it asked StorageStatsManager for the whole volume and
 * rounded it GiB-aware. These numbers come from that phone: 128 GiB volume, 105 GB partition.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class StorageCapacityTest {

    private static final long PARTITION_128GB_PHONE = 112_742_891_520L;   // StatFs on the data partition
    private static final long VOLUME_128GB_PHONE = 137_438_953_472L;      // 128 GiB, as the box says

    @Before
    public void arabic() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
    }

    @Test
    public void theWholeVolumeIsTheCapacityAndItRoundsTo128() {
        // 128 GiB on the box must print as 128 GB, not 137 and not 256
        assertEquals(128_000_000_000L, StorageUtils.roundStorageSize(VOLUME_128GB_PHONE));
        assertEquals(128_000_000_000L, StorageUtils.capacity(PARTITION_128GB_PHONE, VOLUME_128GB_PHONE));
        assertEquals("128 جيجابايت", StorageUtils.formatSize(128_000_000_000L).replace("\u2066", "").replace("\u2069", ""));
    }

    @Test
    public void withoutTheVolumeApiItFallsBackToThePartition() {
        assertEquals(PARTITION_128GB_PHONE, StorageUtils.capacity(PARTITION_128GB_PHONE, 0));
        // a volume reading smaller than the partition is not a whole-volume number: ignore it
        assertEquals(PARTITION_128GB_PHONE, StorageUtils.capacity(PARTITION_128GB_PHONE, PARTITION_128GB_PHONE - 1));
        assertEquals("113 جيجابايت", StorageUtils.formatSize(PARTITION_128GB_PHONE).replace("\u2066", "").replace("\u2069", ""));
    }

    @Test
    public void capacityIsNeverSmallerThanThePartition() {
        for (long v : new long[]{0, 1, 1L << 30, 64L << 30, 512L << 30}) {
            assertTrue("capacity(" + v + ")", StorageUtils.capacity(PARTITION_128GB_PHONE, v) >= PARTITION_128GB_PHONE);
        }
    }

    @Test
    public void theManifestAsksForUsageAccess() throws Exception {
        String manifest = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("/workspace/malafaty/app/AndroidManifest.xml")), "UTF-8");
        assertTrue("PACKAGE_USAGE_STATS is what lets getTotalBytes report 128 instead of 105",
                manifest.contains("android.permission.PACKAGE_USAGE_STATS"));
    }

    /** The four parts of the storage card must add up to exactly the used figure, with no overlap. */
    @Test
    public void thePartsAddUpToTheUsedTotal() {
        long[][] cases = {
                {0, 0, 0, 0},
                {1000, 200, 300, 100},
                {1000, 900, 900, 900},      // categories claim more than used: no negative segments
                {1000, 0, 0, 5000},
                {1, 1, 1, 1},
        };
        for (long[] c : cases) {
            long[] p = StorageUtils.parts(c[0], c[1], c[2], c[3]);
            long sum = p[0] + p[1] + p[2] + p[3];
            assertEquals("parts must sum to used for " + java.util.Arrays.toString(c), c[0], sum);
            for (long v : p) assertTrue("no negative segment", v >= 0);
        }
    }
}
