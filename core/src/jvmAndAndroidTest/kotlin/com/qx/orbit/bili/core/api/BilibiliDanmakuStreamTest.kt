package com.qx.orbit.bili.core.api

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.GZIPOutputStream
import org.junit.Assert.*
import org.junit.Test

class BilibiliDanmakuStreamTest {
    private val xml = "<i><d p=\"1,1,25,16777215\">弹幕测试</d></i>".toByteArray()

    private fun deflate(raw: Boolean): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, raw)
        return try {
            ByteArrayOutputStream().also { out -> DeflaterOutputStream(out, deflater).use { it.write(xml) } }.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun gzip(): ByteArray =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(xml) } }.toByteArray()

    @Test
    fun decodesPlainRawZlibGzipAndBom() {
        val bom = byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte()) + xml
        val formats = listOf(xml, bom, gzip(), deflate(true), deflate(false))
        formats.forEachIndexed { index, bytes ->
            val expected = if (index == 1) bom else xml
            assertArrayEquals("format $index", expected, decodeBilibiliDanmakuStream(bytes.inputStream(), Long.MAX_VALUE).use { it.readBytes() })
        }
    }

    @Test
    fun compressedAndDecompressedLimitsAreEnforcedWhileReading() {
        val compressed = gzip()
        val decoded = decodeBilibiliDanmakuStream(compressed.inputStream(), xml.size.toLong() - 1)
        try {
            decoded.use { it.readBytes() }
            fail("Expected decompressed limit")
        } catch (_: DanmakuSizeLimitException) {
        }
        val bounded = BoundedInputStream(compressed.inputStream(), compressed.size.toLong() - 1)
        try {
            bounded.use { it.readBytes() }
            fail("Expected compressed limit")
        } catch (_: DanmakuSizeLimitException) {
        }
    }

    @Test
    fun truncatedCompressedInputFailsInsteadOfReturningPartialXml() {
        val compressed = gzip()
        val truncated = compressed.copyOf(compressed.size - 4)
        try {
            decodeBilibiliDanmakuStream(truncated.inputStream(), Long.MAX_VALUE).use { it.readBytes() }
            fail("Expected truncated gzip failure")
        } catch (_: IOException) {
        }
    }

    @Test
    fun boundedStreamCountsSkippedBytesAndRejectsZeroProgress() {
        val bounded = BoundedInputStream(ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)), 3)
        assertEquals(2L, bounded.skip(2))
        try {
            bounded.skip(2)
            fail("Expected skip limit")
        } catch (_: DanmakuSizeLimitException) {
        }
        try {
            requireCompleteDanmakuStream(object : java.io.InputStream() {
                override fun read(): Int = 0
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = 0
            })
            fail("Expected zero-progress failure")
        } catch (_: EOFException) {
        }
    }
}
