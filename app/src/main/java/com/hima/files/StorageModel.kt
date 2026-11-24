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

    /** A whole-volume size that is an exact power of two (128 GiB = 137,438,953,472 B) is a binary-sized
     *  volume: its advertised name is the GiB count, so show every figure in binary GB. Otherwise decimal. */
    fun unitFor(capacity: Long): Long = if (capacity >= BIN_GB && (capacity and (capacity - 1)) == 0L) BIN_GB else DEC_GB

    class Input(
        val capacity: Long,        // whole volume incl. system; <= 0 or < partitionTotal when unknown
        val partitionTotal: Long,  // StatFs totalBytes of the data partition
        val free: Long,            // free bytes (incl. system reserved)
        val available: Long,       // free and usable by apps
        val images: Long,
        val video: Long,
        val audio: Long,
        val apps: Long?            // null when usage access is not granted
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
        val unit: Long = DEC_GB  // bytes per displayed GB: binary when the device reports a power-of-two volume
    )

    fun compute(i: Input): Result {
        val fromDevice = i.capacity > 0 && i.capacity >= i.partitionTotal
        val capacity = if (fromDevice) i.capacity else i.partitionTotal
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
            if (fromDevice) unitFor(capacity) else DEC_GB)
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
