package com.hima.files.core;

/**
 * Storage arithmetic, deliberately Android-free so it can be unit tested on a desktop JVM.
 *
 * Why this exists (defect 13 in the mistakes log): a 128 GB phone reported "137 GB" and the used
 * figure disagreed with Samsung My Files. The cause was mixing decimal marketing capacity with
 * binary GiB, and reporting a raw fs number as if it were the whole truth. The rule we follow now:
 *   - the capacity we show is the advertised decimal capacity of the volume (128 GB), found by
 *     rounding the real filesystem size up to the nearest size vendors actually sell;
 *   - the used figure is (advertised bytes - bytes actually free), which is what the system UI shows;
 *   - the source of every number is printed on the screen next to it.
 */
public final class StorageMath {
    public static final long KIB = 1024L;
    public static final long MIB = 1024L * 1024L;
    public static final long GIB = 1024L * 1024L * 1024L;

    /** Capacities in decimal GB that a vendor actually ships. */
    private static final long[] SHIPPED_GB = {2, 4, 8, 16, 32, 64, 128, 256, 512, 1024, 2048, 4096};

    private StorageMath() {}

    /** Advertised capacity in decimal GB for a volume whose filesystem reports fsTotalBytes. */
    public static long advertisedGb(long fsTotalBytes) {
        if (fsTotalBytes <= 0) return 0;
        double gib = fsTotalBytes / (double) GIB;
        for (long gb : SHIPPED_GB) {
            double asGib = gb * 1e9 / GIB;
            if (asGib >= gib - 0.6) return gb;
        }
        return Math.max(1, Math.round(fsTotalBytes / 1e9));
    }

    /** Advertised capacity in bytes (decimal GB -> bytes). */
    public static long advertisedBytes(long fsTotalBytes) {
        return advertisedGb(fsTotalBytes) * 1_000_000_000L;
    }

    /** Used bytes as the system shows them: advertised capacity minus what is free. */
    public static long usedBytes(long fsTotalBytes, long availableBytes) {
        long total = advertisedBytes(fsTotalBytes);
        if (total <= 0) return 0;
        long used = total - Math.max(0, availableBytes);
        return Math.max(0, Math.min(total, used));
    }

    /** Used fraction 0..1, safe for any input (no NaN, no divide by zero). */
    public static float usedFraction(long fsTotalBytes, long availableBytes) {
        long total = advertisedBytes(fsTotalBytes);
        if (total <= 0) return 0f;
        float f = usedBytes(fsTotalBytes, availableBytes) / (float) total;
        if (Float.isNaN(f)) return 0f;
        return Math.max(0f, Math.min(1f, f));
    }

    public static double toGib(long bytes) {
        return bytes / (double) GIB;
    }
}
