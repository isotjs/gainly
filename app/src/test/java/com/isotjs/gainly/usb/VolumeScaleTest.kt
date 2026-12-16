package com.isotjs.gainly.usb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeScaleTest {

    @Test
    fun `hex input matches the bytes sent to the DAC`() {
        assertEquals(-2560, parseHex("00F6"))
        assertEquals("00F6", formatHex(-2560))
        assertEquals(0, parseHex("0000"))
        assertNull(parseHex("F6"))
        assertNull(parseHex("00FG"))
    }

    @Test
    fun `snap follows the reported step`() {
        val range = VolumeRange(-60 * 256, 0, 256)

        assertEquals(-2560, snapToRange(-2559, range))
        assertEquals(-2560, snapToRange(-2580, range))
    }

    @Test
    fun `positive gain is never requested`() {
        val range = VolumeRange(-60 * 256, 6 * 256, 256)

        assertEquals(0, snapToRange(6 * 256, range))
        assertEquals(0, range.ceiling)
        assertEquals(-256, snapToRange(-256, range))
    }

    @Test
    fun `unknown current level starts at the quietest setting`() {
        val range = VolumeRange(-60 * 256, 0, 256)

        assertEquals(range.min, initialVolumeValue(range, null, null))
        assertEquals(-10 * 256, initialVolumeValue(range, null, -10 * 256))
    }

    @Test
    fun `positive-only ranges cannot produce positive gain`() {
        val range = VolumeRange(256, 5 * 256, 256)

        assertFalse(range.hasNonPositiveValue)
        assertFalse(range.usable)
        assertEquals(0, range.ceiling)
        assertEquals(0, snapToRange(range.max, range))
        assertEquals(0, initialVolumeValue(range, null, null))
    }

    @Test
    fun `values stay inside the range`() {
        val range = VolumeRange(-60 * 256, 0, 128)

        assertEquals(-60 * 256, snapToRange(-100 * 256, range))
        assertTrue(snapToRange(-100 * 256, range) >= range.min)
    }
}
