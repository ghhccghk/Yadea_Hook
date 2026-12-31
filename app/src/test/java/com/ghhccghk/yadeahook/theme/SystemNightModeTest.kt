package com.ghhccghk.yadeahook.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemNightModeTest {
    @Test
    fun readsOnlyNightBits() {
        val reader = SystemNightModeReader
        assertEquals(SystemNightMode.Dark, reader.fromUiMode(reader.NIGHT_YES or 3))
        assertEquals(SystemNightMode.Light, reader.fromUiMode(reader.NIGHT_NO or 3))
        assertEquals(SystemNightMode.Light, reader.fromUiMode(reader.NIGHT_UNDEFINED))
    }

    @Test
    fun hostHighModeMeansLightAndRetainsHostValueWhenDisabled() {
        val reader = SystemNightModeReader
        assertTrue(reader.hostIsLight(true, false, false))
        assertFalse(reader.hostIsLight(true, true, true))
        assertFalse(reader.hostIsLight(false, false, false))
        assertTrue(reader.hostIsLight(false, true, true))
    }
}
