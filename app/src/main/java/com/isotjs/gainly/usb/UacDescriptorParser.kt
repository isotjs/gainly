package com.isotjs.gainly.usb

/** A Feature Unit that can change the playback volume. */
data class FeatureUnit(val id: Int, val volumeChannels: List<Int>)

/**
 * The parts of a USB Audio Class descriptor tree that Gainly needs.
 *
 * [controlInterface] is the AudioControl interface number. [featureUnits]
 * contains only units on the playback path, so a DAC's microphone controls
 * are left alone.
 */
data class UacTopology(
    val uac2: Boolean,
    val controlInterface: Int,
    val featureUnits: List<FeatureUnit>,
)

/**
 * Parses AudioControl descriptors from the raw configuration descriptor.
 *
 * UAC 1.0 uses one-byte control bitmaps. UAC 2.0 uses four-byte bitmaps with
 * two bits (read, write) per control selector.
 */
object UacDescriptorParser {

    private const val TYPE_CONFIG = 0x02
    private const val TYPE_INTERFACE = 0x04
    private const val TYPE_CS_INTERFACE = 0x24

    private const val AC_HEADER = 0x01
    private const val AC_INPUT_TERMINAL = 0x02
    private const val AC_OUTPUT_TERMINAL = 0x03
    private const val AC_MIXER_UNIT = 0x04
    private const val AC_SELECTOR_UNIT = 0x05
    private const val AC_FEATURE_UNIT = 0x06
    private const val AC_PROCESSING_UNIT = 0x07
    private const val AC_EXTENSION_UNIT = 0x08

    private const val TERM_USB_STREAMING = 0x0101
    private const val CONTROL_VOLUME = 0x02

    fun parse(raw: ByteArray?): UacTopology? {
        if (raw == null || raw.size < 4) return null

        val inputTypes = HashMap<Int, Int>()
        val outputTypes = HashMap<Int, Int>()
        val sources = HashMap<Int, IntArray>()
        val featureUnits = ArrayList<FeatureUnit>()

        var version = 0
        var acInterface = -1
        var inAudioControl = false
        var seenConfig = false

        var offset = 0
        while (offset + 2 <= raw.size) {
            val length = raw.u8(offset)
            if (length < 2 || offset + length > raw.size) break
            val type = raw.u8(offset + 1)

            if (type == TYPE_CONFIG && seenConfig) break
            when (type) {
                TYPE_CONFIG -> seenConfig = true
                TYPE_INTERFACE -> {
                    if (length >= 9) {
                        val number = raw.u8(offset + 2)
                        val alt = raw.u8(offset + 3)
                        val clazz = raw.u8(offset + 5)
                        val subclass = raw.u8(offset + 6)
                        inAudioControl = clazz == 1 && subclass == 1 && alt == 0
                        if (inAudioControl && acInterface < 0) acInterface = number
                    } else {
                        inAudioControl = false
                    }
                }

                TYPE_CS_INTERFACE -> if (inAudioControl && length >= 3) {
                    when (raw.u8(offset + 2)) {
                        AC_HEADER -> {
                            if (length >= 5) {
                                version = raw.u8(offset + 3) or (raw.u8(offset + 4) shl 8)
                            }
                        }

                        AC_INPUT_TERMINAL -> {
                            if (length >= 6) {
                                inputTypes[raw.u8(offset + 3)] = raw.le16(offset + 4)
                            }
                        }

                        AC_OUTPUT_TERMINAL -> {
                            if (length >= 8) {
                                val id = raw.u8(offset + 3)
                                outputTypes[id] = raw.le16(offset + 4)
                                sources[id] = intArrayOf(raw.u8(offset + 7))
                            }
                        }

                        AC_MIXER_UNIT, AC_SELECTOR_UNIT -> {
                            if (length >= 5) {
                                val id = raw.u8(offset + 3)
                                val pins = raw.u8(offset + 4).coerceAtMost(length - 5)
                                sources[id] = IntArray(pins) { raw.u8(offset + 5 + it) }
                            }
                        }

                        AC_PROCESSING_UNIT, AC_EXTENSION_UNIT -> {
                            if (length >= 7) {
                                val id = raw.u8(offset + 3)
                                val pins = raw.u8(offset + 6).coerceAtMost(length - 7)
                                sources[id] = IntArray(pins) { raw.u8(offset + 7 + it) }
                            }
                        }

                        AC_FEATURE_UNIT -> {
                            parseFeatureUnit(raw, offset, length, version, sources)
                                ?.let(featureUnits::add)
                        }
                    }
                }
            }
            offset += length
        }

        if (acInterface < 0) return null
        val uac2 = version in 0x0200..0x02FF
        val playback = featureUnits.filter { unit ->
            reachesUsbInputStream(unit.id, sources, inputTypes) ||
                    feedsNonUsbOutput(unit.id, sources, outputTypes)
        }
        return UacTopology(uac2, acInterface, playback)
    }

    private fun parseFeatureUnit(
        raw: ByteArray,
        offset: Int,
        length: Int,
        version: Int,
        sources: HashMap<Int, IntArray>,
    ): FeatureUnit? {
        if (length < 7) return null
        val id = raw.u8(offset + 3)
        val source = raw.u8(offset + 4)
        sources[id] = intArrayOf(source)

        val channels = ArrayList<Int>()
        if (version in 0x0200..0x02FF) {
            val count = (length - 6) / 4
            for (channel in 0 until count) {
                val index = offset + 5 + channel * 4
                if (index >= offset + length) break
                val access = (raw.u8(index) shr 2) and 0x03
                if (access == 0x03) channels.add(channel)
            }
        } else {
            val controlSize = raw.u8(offset + 5)
            if (controlSize > 0) {
                val count = (length - 7) / controlSize
                for (channel in 0 until count) {
                    val index = offset + 6 + channel * controlSize
                    if (index + controlSize > offset + length) break
                    if ((raw.u8(index) and CONTROL_VOLUME) != 0) channels.add(channel)
                }
            }
        }
        return FeatureUnit(id, channels)
    }

    private fun reachesUsbInputStream(
        startId: Int,
        sources: Map<Int, IntArray>,
        inputTypes: Map<Int, Int>,
    ): Boolean {
        val seen = HashSet<Int>()
        val pending = ArrayDeque<Int>()
        pending.add(startId)
        while (pending.isNotEmpty()) {
            val id = pending.removeLast()
            if (!seen.add(id)) continue
            if (inputTypes[id] == TERM_USB_STREAMING) return true
            sources[id]?.forEach { pending.add(it) }
        }
        return false
    }

    private fun feedsNonUsbOutput(
        unitId: Int,
        sources: Map<Int, IntArray>,
        outputTypes: Map<Int, Int>,
    ): Boolean {
        for ((outputId, terminalType) in outputTypes) {
            if (terminalType == TERM_USB_STREAMING) continue
            val seen = HashSet<Int>()
            val pending = ArrayDeque<Int>()
            sources[outputId]?.forEach { pending.add(it) }
            while (pending.isNotEmpty()) {
                val id = pending.removeLast()
                if (id == unitId) return true
                if (!seen.add(id)) continue
                sources[id]?.forEach { pending.add(it) }
            }
        }
        return false
    }

    private fun ByteArray.u8(index: Int): Int = this[index].toInt() and 0xFF

    private fun ByteArray.le16(index: Int): Int = u8(index) or (u8(index + 1) shl 8)
}
