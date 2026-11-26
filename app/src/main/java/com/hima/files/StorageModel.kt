package com.hima.files

import java.util.Locale

/**
 * Device storage breakdown, same idea as Android Settings / Samsung My Files.
 *
 * Old algorithm (<= 1.4.5) used StatFs on the shared-storage path only. That reports the
 * size of the userdata PARTITION in GiB (1024^3): a 128 GB phone reads about 105 because the
 * system partitions are not in it and GiB is smaller than GB. "Used" excluded the system, and
 * everything not photo/video/audio was lumped into one "other" bucket.
 *
 * New algorithm (no claim of exact parity with any vendor app):
 *  - capacity  = StorageStatsManager.getTotalBytes (whole volume, what the box says: 128 GB),
 *                falling back to the StatFs partition size when the API is not readable.
 *  - used      = capacity - free (the system counts as used, like Samsung).
 *  - system    = capacity - partition size. This is a RESIDUAL, not a measured OS size: getTotalBytes is
 *                documented as the advertised retail size (for display), so the gap also holds reserved
 *                partitions and rounding up to the advertised capacity. Labeled as an estimate.
 *  - photos / video / audio from MediaStore, apps from StorageStats (needs usage access),
 *    and the remainder is shown as "unclassified", never hidden or invented.
 *  - sizes are decimal (1 GB = 1,000,000,000 bytes) in this card, as Android and Samsung show them.
 */
object StorageModel {
    const val DEC_GB = 1_000_000_000L
    const val BIN_GB = 1L shl 30

    /**
     * The advertised ("box") size of a volume, in decimal bytes: 128 for a 128 GB phone. Port of the GiB-aware
     * FileUtils.roundStorageSize (the e/OS fix for AOSP bug b/268571529, https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/e390ee1960985623cb793fbc1aa63bc979f07f56):
     * some volumes report their size in GiB (128 GiB = 137,438,953,472 B), and the box says 128 GB, so that size
     * rounds to 128,000,000,000, not to 256 GB. Stock AOSP rounds it up to the next decimal power and gets 256.
     */
    fun roundStorageSize(size: Long): Long {
        var v = 1L; var kilo = 1L; var kibi = 1L
        while (v * kibi < size) {
            v = v shl 1
            if (v > 512) { v = 1; kibi *= 1024; kilo *= 1000 }
        }
        return v * kilo
    }

    class Input(
        val capacity: Long,        // whole volume incl. system; <= 0 or < partitionTotal when unknown
        val partitionTotal: Long,  // StatFs totalBytes of the data partition
        val free: Long,            // free bytes (incl. system reserved)
        val available: Long,       // free and usable by apps
        val images: Long,          // MediaStore sums, INTERNAL storage only
        val video: Long,
        val audio: Long,
        val apps: Long?,           // null when usage access is not granted
        // Memory card (user, 2026-11-26: the card must not be merged into the phone's figures)
        val sd: Sd? = null,
        val imagesSd: Long = 0,
        val videoSd: Long = 0,
        val audioSd: Long = 0
    )

    class Seg(val name: String, val bytes: Long)

    class Result(
        val capacity: Long,
        val used: Long,
        val free: Long,
        val available: Long,
        val capacityFromDevice: Boolean,
        val segs: List<Seg>,        // positive-size segments in display order
        val barTotal: Long,         // denominator for bar fractions
        val overlap: Boolean,       // classified categories exceeded used (they overlap)
        val appsUnknown: Boolean,
        val unit: Long = DEC_GB  // always decimal now; kept for callers
    )

    fun compute(i: Input): Result {
        val fromDevice = i.capacity > 0 && i.capacity >= i.partitionTotal
        // Advertised size in decimal bytes, so used = advertised - free is in the same units as the figures Samsung/Android Settings print.
        val capacity = if (fromDevice) roundStorageSize(i.capacity) else i.partitionTotal
        val free = i.free.coerceIn(0L, capacity)
        val used = (capacity - free).coerceAtLeast(0L)
        val system = if (fromDevice) (capacity - i.partitionTotal).coerceAtLeast(0L) else 0L
        val apps = i.apps ?: 0L
        val classified = i.images + i.video + i.audio + apps + system
        val rest = used - classified
        val overlap = rest < 0
        val other = if (overlap) 0L else rest
        val all = listOf(
            Seg("صور", i.images), Seg("فيديو", i.video), Seg("صوت", i.audio),
            Seg("تطبيقات", apps), Seg("النظام والمحجوز (تقدير)", system), Seg("ملفات أخرى وغير مصنّف", other)
        ).filter { it.bytes > 0 }
        return Result(capacity, used, free, i.available, fromDevice, all,
            maxOf(used, classified, 1L), overlap, i.apps == null,
            DEC_GB)
    }

    /** Memory card raw stats (StatFs on the card's mount root). */
    class Sd(val partitionTotal: Long, val free: Long, val available: Long)

    /** Memory card figures: same advertised-size idea, but no system/apps segments — just media and the rest. */
    fun computeSd(sd: Sd, images: Long, video: Long, audio: Long): Result {
        val capacity = roundStorageSize(sd.partitionTotal)
        val free = sd.free.coerceIn(0L, capacity)
        val used = (capacity - free).coerceAtLeast(0L)
        val classified = images + video + audio
        val overlap = classified > used
        val rest = if (overlap) 0L else used - classified
        val segs = listOf(
            Seg("صور", images), Seg("فيديو", video), Seg("صوت", audio), Seg("ملفات أخرى وغير مصنّف", rest)
        ).filter { it.bytes > 0 }
        return Result(capacity, used, free, sd.available, true, segs, maxOf(used, classified, 1L), overlap, false, DEC_GB)
    }

    fun fmtDec(b: Long, unit: Long = DEC_GB): String {
        val d = b.toDouble()
        val k = if (unit == BIN_GB) 1024.0 else 1000.0
        return when {
            b >= unit -> ar(String.format(Locale.US, "%.1f", d / unit)) + " جيجا"
            b >= (k * k).toLong() -> ar(String.format(Locale.US, "%.0f", d / (k * k))) + " ميجا"
            b >= k.toLong() -> ar(String.format(Locale.US, "%.0f", d / k)) + " كيلو"
            else -> ar("$b") + " بايت"
        }
    }

    fun fmtCapacity(b: Long, unit: Long = DEC_GB): String = ar(String.format(Locale.US, "%.0f", b.toDouble() / unit)) + "\u00A0جيجا"
}
