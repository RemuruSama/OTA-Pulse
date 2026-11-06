package com.abhinav.otapulse.ota.zip

import com.abhinav.otapulse.ota.network.RangeHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ZipRemoteParserTest {

    @Test
    fun `parseZip64Extra extracts sizes and offsets when zip64 is at offset 0`() {
        val parser = ZipRemoteParser("https://example.com/ota.zip", RangeHttpClient(), 10000L)

        val buffer = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(0x0001.toShort()) // Header ID
        buffer.putShort(24.toShort())     // Data size
        buffer.putLong(5_000_000_000L)    // uncompressedSize
        buffer.putLong(3_000_000_000L)    // compressedSize
        buffer.putLong(1_000_000_000L)    // localHeaderOffset

        val extra = buffer.array()
        val result = parser.parseZip64Extra(
            extra = extra,
            hasUncompressed = true,
            hasCompressed = true,
            hasLocalOffset = true
        )

        assertNotNull(result)
        assertEquals(5_000_000_000L, result!!.uncompressedSize)
        assertEquals(3_000_000_000L, result.compressedSize)
        assertEquals(1_000_000_000L, result.localHeaderOffset)
    }

    @Test
    fun `parseZip64Extra extracts correctly when preceded by another extra field`() {
        val parser = ZipRemoteParser("https://example.com/ota.zip", RangeHttpClient(), 10000L)

        // Preceding extra field: 0x5455 with 5 bytes data (total = 4 + 5 = 9 bytes)
        // Followed by ZIP64 extra field: 0x0001 with 24 bytes data (total = 4 + 24 = 28 bytes)
        val totalSize = 9 + 28
        val buffer = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)

        // Field 1: 0x5455
        buffer.putShort(0x5455.toShort())
        buffer.putShort(5.toShort())
        buffer.put(byteArrayOf(1, 2, 3, 4, 5))

        // Field 2: 0x0001 (ZIP64)
        buffer.putShort(0x0001.toShort())
        buffer.putShort(24.toShort())
        buffer.putLong(9_876_543_210L)
        buffer.putLong(4_567_890_123L)
        buffer.putLong(1_234_567_890L)

        val extra = buffer.array()
        val result = parser.parseZip64Extra(
            extra = extra,
            hasUncompressed = true,
            hasCompressed = true,
            hasLocalOffset = true
        )

        assertNotNull(result)
        assertEquals(9_876_543_210L, result!!.uncompressedSize)
        assertEquals(4_567_890_123L, result.compressedSize)
        assertEquals(1_234_567_890L, result.localHeaderOffset)
    }

    @Test
    fun `parseZip64Extra returns null on empty or non-matching extra array`() {
        val parser = ZipRemoteParser("https://example.com/ota.zip", RangeHttpClient(), 10000L)

        assertNull(parser.parseZip64Extra(ByteArray(0), true, true, true))

        val buffer = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(0x5455.toShort())
        buffer.putShort(4.toShort())
        buffer.putInt(12345)
        assertNull(parser.parseZip64Extra(buffer.array(), true, true, true))
    }
}

