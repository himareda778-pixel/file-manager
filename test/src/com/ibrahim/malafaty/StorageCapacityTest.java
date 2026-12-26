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
        assertEquals("112.7 جيجابايت", StorageUtils.formatSize(PARTITION_128GB_PHONE).replace("\u2066", "").replace("\u2069", ""));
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

    /** The four parts must add up to used, the system is the real gap, and the rest lands in "other". */
    @Test
    public void thePartsAddUpAndTheSystemIsTheRealGap() {
        long capacity = 128_000_000_000L, partition = 112_742_891_520L, free = 59_999_997_952L;
        long used = capacity - free;
        long[] p = StorageUtils.parts(capacity, partition, free, 0, 0, 0, 0, false);
        assertEquals("system = capacity - partition", capacity - partition, p[0]);
        assertEquals("the six parts add up to used", used, p[0] + p[1] + p[2] + p[3] + p[4] + p[5]);
        assertEquals("everything unclassified lands in other", partition - free, p[5]);
        assertTrue("system must be the gap, not the whole used figure", p[0] < used / 2);

        // measured categories move out of "other" and nothing double counts
        long[] q = StorageUtils.parts(capacity, partition, free, 10_000_000_000L, 4_000_000_000L, 2_000_000_000L, 0, true);
        assertEquals(capacity - partition, q[0]);
        assertEquals(10_000_000_000L, q[1]);
        assertEquals(4_000_000_000L, q[2]);
        assertEquals(2_000_000_000L, q[3]);
        assertEquals(used, q[0] + q[1] + q[2] + q[3] + q[4] + q[5]);

        // without usage access the app count is unknown, and it is not counted at all
        long[] r = StorageUtils.parts(capacity, partition, free, 10_000_000_000L, 4_000_000_000L, 2_000_000_000L, 0, false);
        assertEquals(0, r[1]);
        assertEquals(used, r[0] + r[1] + r[2] + r[3] + r[4] + r[5]);

        // hostile inputs still add up and never go negative
        long[][] cases = {{0, 0, 0, 0, 0, 0}, {1000, 2000, 500, 100, 100, 100}, {1000, 1000, 0, 900, 900, 900},
                {1000, 800, 900, 10, 10, 10}};
        for (long[] c : cases) {
            long[] v = StorageUtils.parts(c[0], c[1], c[2], c[3], c[4], c[5], 0, true);
            long sum = v[0] + v[1] + v[2] + v[3] + v[4] + v[5];
            long want = Math.max(0, c[0] - Math.max(0, c[2]));
            if (c[0] >= c[1] && c[2] <= c[1]) assertEquals("sum for " + java.util.Arrays.toString(c), want, sum);
            for (long x : v) assertTrue("no negative segment", x >= 0);
        }
    }
}
