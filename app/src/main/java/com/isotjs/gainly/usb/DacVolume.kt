package com.isotjs.gainly.usb

internal const val UAC1_GET_CUR_REQUEST_CODE = 0x81
internal const val UAC2_CUR_REQUEST_CODE = 0x01
internal const val UAC2_RANGE_REQUEST_CODE = 0x02

internal fun currentRequestCode(uac2: Boolean): Int =
    if (uac2) UAC2_CUR_REQUEST_CODE else UAC1_GET_CUR_REQUEST_CODE

/** One volume channel of a Feature Unit. Channel 0 is the master channel. */
data class Target(val unit: Int, val channel: Int)

data class DacInfo(
    val uac2: Boolean,
    val acInterface: Int,
    val targets: List<Target>,
    val range: VolumeRange?,
    val currentRaw: Int?,
    val fallbackTargets: Boolean,
)

data class ApplyResult(
    val verified: Boolean,
    val reset: Boolean,
    val appliedRaw: Int,
    val range: VolumeRange,
    val message: String,
)

/**
 * Talks to one USB DAC over the Android USB host API. All calls are blocking
 * and must stay off the main thread.
 *
 * Writes first go out as device-addressed requests. Linux allows those
 * without claiming the interface, so the kernel audio driver stays attached
 * and playback is not interrupted. If the DAC does not answer, Gainly claims
 * the AudioControl interface and sends interface-addressed requests. A plain
 * claim leaves audio alone. A forced claim detaches the kernel driver, so
 * Gainly releases the interface and resets the USB port so the kernel binds
 * the driver again.
 */
class DacVolume private constructor(
    val device: android.hardware.usb.UsbDevice,
    private val connection: android.hardware.usb.UsbDeviceConnection,
    private val acInterface: Int,
    private val uac2: Boolean,
    private val targets: List<Target>,
    private val fallbackTargets: Boolean,
) : java.io.Closeable {

    fun probe(): DacInfo = DacInfo(
        uac2 = uac2,
        acInterface = acInterface,
        targets = targets,
        range = readRange(RECIPIENT_DEVICE),
        currentRaw = targets.firstOrNull()?.let { readCurrent(it, RECIPIENT_DEVICE) },
        fallbackTargets = fallbackTargets,
    )

    fun apply(desiredRaw: Int): ApplyResult {
        if (targets.isEmpty()) {
            return failed(
                desiredRaw,
                VolumeRange(0, 0, 1),
                "This device exposes no playback volume control.",
            )
        }
        val quietRange = readRange(RECIPIENT_DEVICE)
        if (quietRange != null && !quietRange.hasNonPositiveValue) {
            return failed(
                0,
                quietRange,
                "This DAC reports no volume setting at or below 0 dB. No change was made.",
            )
        }
        // Without a readable range, write the exact value rather than snap to
        // a guessed grid. Read-back verification catches a clamped write.
        val quietTarget = quietRange?.let { snapToRange(desiredRaw, it) }
            ?: desiredRaw.coerceIn(Short.MIN_VALUE.toInt(), 0)
        if (writeAndVerify(quietTarget, RECIPIENT_DEVICE, quietRange)) {
            val range = quietRange ?: VolumeRange(
                min = minOf(quietTarget, defaultVolumeRange().min),
                max = 0,
                res = 1,
            )
            return ApplyResult(
                verified = true,
                reset = false,
                appliedRaw = quietTarget,
                range = range,
                message = "Applied ${formatDb(quietTarget)}. Audio should not be interrupted.",
            )
        }

        val intf = findInterface(device, acInterface)
            ?: return failed(
                quietTarget,
                quietRange ?: defaultVolumeRange(),
                "The AudioControl interface was not found.",
            )
        // A plain claim succeeds when no kernel driver owns the interface.
        // Only a forced claim detaches snd-usb-audio and needs the reset below.
        val forced = !connection.claimInterface(intf, false)
        if (forced && !connection.claimInterface(intf, true)) {
            return failed(
                quietTarget,
                quietRange ?: defaultVolumeRange(),
                "Could not claim the USB audio interface. Replug the DAC and try again.",
            )
        }

        var verified = false
        var noNonPositiveSetting = false
        var applied = quietTarget
        var range = quietRange ?: defaultVolumeRange()
        var resetOk = true
        try {
            range = readRange(RECIPIENT_INTERFACE) ?: range
            if (!range.hasNonPositiveValue) {
                noNonPositiveSetting = true
                applied = 0
            } else {
                applied = snapToRange(desiredRaw, range)
                verified = writeAndVerify(applied, RECIPIENT_INTERFACE, range)
            }
        } finally {
            connection.releaseInterface(intf)
            if (forced) resetOk = NativeUsb.reset(connection.fileDescriptor)
        }

        val message = when {
            noNonPositiveSetting && forced && !resetOk ->
                "This DAC reports no volume setting at or below 0 dB. No change was made, and the USB reset failed. Replug the DAC if sound stops."

            noNonPositiveSetting && forced ->
                "This DAC reports no volume setting at or below 0 dB. No change was made. The USB audio interface was reset."

            noNonPositiveSetting ->
                "This DAC reports no volume setting at or below 0 dB. No change was made."

            verified && !forced ->
                "Applied ${formatDb(applied)}. Audio should not be interrupted."

            verified && resetOk ->
                "Applied ${formatDb(applied)}. The USB driver was reset. Sound should return in a few seconds; restart playback if needed."

            verified ->
                "Applied ${formatDb(applied)}, but the USB reset failed. Replug the DAC if sound stops."

            forced && !resetOk ->
                "The DAC did not accept ${formatDb(applied)}, and the USB reset failed. Replug the DAC if sound stops."

            else -> "The DAC did not accept ${formatDb(applied)}."
        }
        return ApplyResult(
            verified = verified,
            reset = forced,
            appliedRaw = applied,
            range = range,
            message = message,
        )
    }

    override fun close() {
        connection.close()
    }

    private fun writeAndVerify(raw: Int, recipient: Int, range: VolumeRange?): Boolean {
        for (target in targets) {
            if (!write(target, raw, recipient)) return false
        }
        val tolerance = ((range?.res ?: 1) / 2).coerceAtLeast(1)
        for (target in targets) {
            val current = readCurrent(target, recipient) ?: return false
            if (kotlin.math.abs(current - raw) > tolerance) return false
        }
        return true
    }

    private fun readRange(recipient: Int): VolumeRange? {
        val target = targets.firstOrNull() ?: return null
        return if (uac2) readRangeUac2(target, recipient) else readRangeUac1(target, recipient)
    }

    private fun readRangeUac1(target: Target, recipient: Int): VolumeRange? {
        val min = readShort(GET_MIN, target, recipient) ?: return null
        val max = readShort(GET_MAX, target, recipient) ?: return null
        if (min > max) return null
        val res = readShort(GET_RES, target, recipient)?.takeIf { it > 0 } ?: 1
        return VolumeRange(min, max, res)
    }

    private fun readRangeUac2(target: Target, recipient: Int): VolumeRange? {
        val head = ByteArray(2)
        val headBytes = control(
            READ or recipient,
            UAC2_RANGE_REQUEST_CODE,
            value(target),
            index(target),
            head,
            head.size,
        )
        if (headBytes != 2) return readSingleRangeUac2(target, recipient)

        val count = le16(head, 0)
        if (count !in 1..8) return null

        val buffer = ByteArray(2 + count * 6)
        val bytes = control(
            READ or recipient,
            UAC2_RANGE_REQUEST_CODE,
            value(target),
            index(target),
            buffer,
            buffer.size,
        )
        if (bytes != buffer.size) return readSingleRangeUac2(target, recipient)

        var min = Int.MAX_VALUE
        var max = Int.MIN_VALUE
        var res = Int.MAX_VALUE
        for (i in 0 until count) {
            val base = 2 + i * 6
            min = minOf(min, s16(buffer, base))
            max = maxOf(max, s16(buffer, base + 2))
            val step = s16(buffer, base + 4)
            if (step > 0) res = minOf(res, step)
        }
        if (min > max) return null
        return VolumeRange(min, max, if (res == Int.MAX_VALUE) 1 else res)
    }

    /** Some firmware answers only when the request asks for a full range block. */
    private fun readSingleRangeUac2(target: Target, recipient: Int): VolumeRange? {
        val buffer = ByteArray(8)
        val bytes = control(
            READ or recipient,
            UAC2_RANGE_REQUEST_CODE,
            value(target),
            index(target),
            buffer,
            buffer.size,
        )
        if (bytes < 8 || le16(buffer, 0) < 1) return null
        val min = s16(buffer, 2)
        val max = s16(buffer, 4)
        if (min > max) return null
        return VolumeRange(min, max, s16(buffer, 6).coerceAtLeast(1))
    }

    private fun readCurrent(target: Target, recipient: Int): Int? {
        val buffer = ByteArray(2)
        val count = control(
            READ or recipient,
            currentRequestCode(uac2),
            value(target),
            index(target),
            buffer,
            buffer.size,
        )
        return if (count == 2) s16(buffer, 0) else null
    }

    private fun readShort(request: Int, target: Target, recipient: Int): Int? {
        val buffer = ByteArray(2)
        val count = control(READ or recipient, request, value(target), index(target), buffer, buffer.size)
        return if (count == 2) s16(buffer, 0) else null
    }

    private fun write(target: Target, raw: Int, recipient: Int): Boolean {
        val data = byteArrayOf((raw and 0xFF).toByte(), ((raw shr 8) and 0xFF).toByte())
        return control(WRITE or recipient, SET_CUR, value(target), index(target), data, data.size) == 2
    }

    private fun control(
        requestType: Int,
        request: Int,
        value: Int,
        index: Int,
        buffer: ByteArray,
        length: Int,
    ): Int = connection.controlTransfer(requestType, request, value, index, buffer, length, TIMEOUT_MS)

    private fun value(target: Target): Int = (CONTROL_VOLUME shl 8) or target.channel

    private fun index(target: Target): Int = (target.unit shl 8) or (acInterface and 0xFF)

    private fun failed(raw: Int, range: VolumeRange, message: String) = ApplyResult(
        verified = false,
        reset = false,
        appliedRaw = raw,
        range = range,
        message = message,
    )

    companion object {
        private const val TIMEOUT_MS = 750
        private const val RECIPIENT_DEVICE = 0x00
        private const val RECIPIENT_INTERFACE = 0x01
        private const val WRITE = 0x00 or 0x20
        private const val READ = 0x80 or 0x20
        private const val CONTROL_VOLUME = 0x02
        private const val SET_CUR = 0x01
        private const val GET_MIN = 0x82
        private const val GET_MAX = 0x83
        private const val GET_RES = 0x84
        private const val LEGACY_UNIT = 2

        fun open(
            manager: android.hardware.usb.UsbManager,
            device: android.hardware.usb.UsbDevice,
        ): DacVolume? {
            val connection = manager.openDevice(device) ?: return null
            val topology = UacDescriptorParser.parse(connection.rawDescriptors)
            val acInterface = topology?.controlInterface?.takeIf { it >= 0 }
                ?: findControlInterface(device)
            if (acInterface == null) {
                connection.close()
                return null
            }
            val parsedTargets = topology?.featureUnits.orEmpty()
                .flatMap { unit ->
                    when {
                        unit.volumeChannels.isEmpty() -> emptyList()
                        0 in unit.volumeChannels -> listOf(Target(unit.id, 0))
                        else -> unit.volumeChannels.map { Target(unit.id, it) }
                    }
                }
            // Only fall back to unit 2 when descriptor parsing fails. A parsed
            // topology with no playback Feature Unit is a microphone or another
            // device with no playback volume to set.
            val fallback = topology == null
            val targets = if (fallback) {
                listOf(Target(LEGACY_UNIT, 1), Target(LEGACY_UNIT, 2))
            } else {
                parsedTargets
            }
            return DacVolume(
                device = device,
                connection = connection,
                acInterface = acInterface,
                uac2 = topology?.uac2 == true,
                targets = targets,
                fallbackTargets = fallback,
            )
        }

        private fun findControlInterface(device: android.hardware.usb.UsbDevice): Int? {
            var firstAudio: Int? = null
            for (i in 0 until device.interfaceCount) {
                val intf = device.getInterface(i)
                if (intf.interfaceClass != android.hardware.usb.UsbConstants.USB_CLASS_AUDIO) continue
                if (intf.alternateSetting == 0 && intf.interfaceSubclass == 1) return intf.id
                if (firstAudio == null) firstAudio = intf.id
            }
            return firstAudio
        }

        private fun findInterface(
            device: android.hardware.usb.UsbDevice,
            number: Int,
        ): android.hardware.usb.UsbInterface? {
            for (i in 0 until device.interfaceCount) {
                val intf = device.getInterface(i)
                if (intf.id == number && intf.alternateSetting == 0) return intf
            }
            return null
        }

        private fun le16(buffer: ByteArray, offset: Int): Int =
            (buffer[offset].toInt() and 0xFF) or ((buffer[offset + 1].toInt() and 0xFF) shl 8)

        private fun s16(buffer: ByteArray, offset: Int): Int =
            le16(buffer, offset).toShort().toInt()
    }
}
