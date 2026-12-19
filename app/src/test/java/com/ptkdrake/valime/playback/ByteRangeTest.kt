package com.ptkdrake.valime.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ByteRangeTest {
    @Test
    fun `no header asks for the whole file`() {
        assertEquals(0L to 999L, parseByteRange(null, 1000))
    }

    @Test
    fun `open and closed ranges are clamped to the file`() {
        assertEquals(100L to 999L, parseByteRange("bytes=100-", 1000))
        assertEquals(100L to 199L, parseByteRange("bytes=100-199", 1000))
        assertEquals(100L to 999L, parseByteRange("bytes=100-5000", 1000))
    }

    @Test
    fun `a suffix range reads the tail`() {
        assertEquals(900L to 999L, parseByteRange("bytes=-100", 1000))
        assertEquals(0L to 999L, parseByteRange("bytes=-5000", 1000))
    }

    @Test
    fun `unsatisfiable ranges are refused`() {
        assertNull(parseByteRange("bytes=1000-", 1000))
        assertNull(parseByteRange("bytes=500-100", 1000))
        assertNull(parseByteRange("bytes=abc", 1000))
    }
}
