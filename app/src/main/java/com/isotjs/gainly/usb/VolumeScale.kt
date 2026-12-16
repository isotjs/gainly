package com.isotjs.gainly.usb

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Volume range reported by the DAC. Values are signed 16-bit integers in
 * 1/256 dB units.
 */
data class VolumeRange(val min: Int, val max: Int, val res: Int) {
    val step: Int get() = res.coerceAtLeast(1)
    val ceiling: Int get() = minOf(max, 0)
    val hasNonPositiveValue: Boolean get() = min <= ceiling
    val usable: Boolean get() = min < ceiling
}

/** Fallback range when the DAC does not answer range requests before the interface is claimed. */
fun defaultVolumeRange() = VolumeRange(-60 * 256, 0, 256)

fun initialVolumeValue(range: VolumeRange, currentRaw: Int?, lastKnownRaw: Int?): Int = when {
    !range.hasNonPositiveValue -> 0
    currentRaw != null -> snapToRange(currentRaw, range)
    lastKnownRaw != null -> snapToRange(lastKnownRaw, range)
    else -> snapToRange(range.min, range)
}

/** Snaps to the DAC's step grid and never returns positive gain. */
fun snapToRange(raw: Int, range: VolumeRange): Int {
    if (!range.hasNonPositiveValue) return 0
    val clamped = raw.coerceIn(range.min, range.ceiling)
    val steps = ((clamped - range.min).toDouble() / range.step).roundToInt()
    var value = range.min + steps * range.step
    if (value > range.ceiling) value -= range.step
    return value.coerceIn(range.min, range.ceiling)
}

fun formatDb(raw: Int): String = String.format(Locale.US, "%.2f dB", raw / 256.0)

/** Formats the 16-bit value as the two USB bytes, low byte first. */
fun formatHex(raw: Int): String =
    String.format(Locale.US, "%02X%02X", raw and 0xFF, (raw shr 8) and 0xFF)

/** Parses the same low-byte-first form shown by [formatHex]. */
fun parseHex(text: String): Int? {
    val s = text.trim()
    if (s.length != 4 || s.any { it.digitToIntOrNull(16) == null }) return null
    val value = s.substring(0, 2).toInt(16) or (s.substring(2, 4).toInt(16) shl 8)
    return if (value >= 0x8000) value - 0x10000 else value
}
