package com.music.audify.recognition.mappers

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class ByteArrayTest {
    @Test
    fun convertsEveryLittleEndianPcmSample() {
        val pcm = byteArrayOf(
            0x01, 0x00,
            0x34, 0x12,
            0x00, 0x80.toByte(),
            0xFF.toByte(), 0x7F,
        )

        assertArrayEquals(shortArrayOf(1, 0x1234, Short.MIN_VALUE, Short.MAX_VALUE), pcm.toShortArray())
    }
}
