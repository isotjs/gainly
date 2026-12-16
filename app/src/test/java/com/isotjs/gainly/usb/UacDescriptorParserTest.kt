package com.isotjs.gainly.usb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class UacDescriptorParserTest {

    @Test
    fun `uac1 keeps the playback unit and drops the microphone unit`() {
        val topology = UacDescriptorParser.parse(uac1())!!

        assertFalse(topology.uac2)
        assertEquals(0, topology.controlInterface)
        assertEquals(1, topology.featureUnits.size)
        assertEquals(2, topology.featureUnits[0].id)
        assertEquals(listOf(1, 2), topology.featureUnits[0].volumeChannels)
    }

    @Test
    fun `uac2 reads four byte control bitmaps`() {
        val topology = UacDescriptorParser.parse(uac2())!!

        assertTrue(topology.uac2)
        assertEquals(0, topology.controlInterface)
        assertEquals(1, topology.featureUnits.size)
        assertEquals(2, topology.featureUnits[0].id)
        assertEquals(listOf(1, 2), topology.featureUnits[0].volumeChannels)
    }

    @Test
    fun `garbage returns null instead of throwing`() {
        assertNull(UacDescriptorParser.parse(null))
        assertNull(UacDescriptorParser.parse(ByteArray(0)))
        assertNull(UacDescriptorParser.parse(byteArrayOf(9, 4, 0)))
        assertNull(UacDescriptorParser.parse(byteArrayOf(200.toByte(), 36, 1, 2, 3)))
    }

    private fun uac1(): ByteArray {
        val body = ByteArrayOutputStream()
        body.write(bytes(9, 4, 0, 0, 0, 1, 1, 0, 0))
        body.write(bytes(9, 0x24, 1, 0x00, 0x01, 0, 0, 1, 1))
        body.write(bytes(12, 0x24, 2, 1, 0x01, 0x01, 0, 2, 3, 0, 0, 0))
        body.write(bytes(10, 0x24, 6, 2, 1, 1, 0x00, 0x02, 0x02, 0))
        body.write(bytes(9, 0x24, 3, 3, 0x02, 0x03, 0, 2, 0))
        body.write(bytes(12, 0x24, 2, 4, 0x01, 0x02, 0, 1, 0, 0, 0, 0))
        body.write(bytes(9, 0x24, 6, 5, 4, 1, 0x02, 0x00, 0))
        body.write(bytes(9, 0x24, 3, 6, 0x01, 0x01, 0, 5, 0))
        body.write(bytes(9, 4, 1, 0, 0, 1, 2, 0, 0))
        return wrap(body.toByteArray())
    }

    private fun uac2(): ByteArray {
        val body = ByteArrayOutputStream()
        body.write(bytes(9, 4, 0, 0, 0, 1, 1, 0x20, 0))
        body.write(bytes(9, 0x24, 1, 0x00, 0x02, 1, 0, 0, 0))
        body.write(bytes(17, 0x24, 2, 1, 0x01, 0x01, 0, 0x10, 2, 0, 0, 0, 0, 0, 0, 0, 0))
        body.write(
            bytes(
                18, 0x24, 6, 2, 1,
                0, 0, 0, 0,
                0x0C, 0, 0, 0,
                0x0C, 0, 0, 0,
                0,
            ),
        )
        body.write(bytes(12, 0x24, 3, 3, 0x02, 0x03, 0, 2, 0x10, 0, 0, 0))
        return wrap(body.toByteArray())
    }

    private fun wrap(body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(bytes(18, 1, 0, 2, 0, 0, 0, 64, 0xAC, 0x05, 0x0A, 0x11, 0, 1, 1, 2, 0, 1))
        out.write(bytes(9, 2, 0, 0, 2, 1, 0, 0x80, 50))
        out.write(body, 0, body.size)
        return out.toByteArray()
    }

    private fun bytes(vararg values: Int): ByteArray =
        ByteArray(values.size) { values[it].toByte() }
}
