package com.isotjs.gainly.usb

import org.junit.Assert.assertEquals
import org.junit.Test

class UacRequestCodeTest {

    @Test
    fun `current request code follows UAC version`() {
        assertEquals(0x81, currentRequestCode(uac2 = false))
        assertEquals(0x01, currentRequestCode(uac2 = true))
    }

    @Test
    fun `UAC2 range request uses RANGE`() {
        assertEquals(0x02, UAC2_RANGE_REQUEST_CODE)
    }
}
