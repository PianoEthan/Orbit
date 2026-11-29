package com.qx.orbit.bili.core.api

import java.io.ByteArrayInputStream
import java.io.EOFException
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.PushbackInputStream
import java.util.zip.GZIPInputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

internal class DanmakuSizeLimitException(val limitBytes: Long) : IOException("Danmaku stream exceeds $limitBytes bytes")

internal open class BoundedInputStream(
    input: InputStream,
    private val limitBytes: Long,
) : FilterInputStream(input) {
    var bytesRead: Long = 0
        private set

    init {
        require(limitBytes >= 0)
    }

    private fun accept(count: Int): Int {
        if (count < 0) return count
        if (count > limitBytes - bytesRead) throw DanmakuSizeLimitException(limitBytes)
        bytesRead += count
        return count
    }

    override fun read(): Int = accept(super.read())

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        accept(super.read(buffer, offset, length))

    override fun skip(count: Long): Long {
        val skipped = super.skip(minOf(count, limitBytes - bytesRead))
        if (skipped > 0) bytesRead += skipped
        if (skipped < count) throw DanmakuSizeLimitException(limitBytes)
        return skipped
    }
}

internal fun decodeBilibiliDanmakuStream(
    input: InputStream,
    maxDecompressedBytes: Long,
): InputStream {
    val source = PushbackInputStream(input, 3)
    val first = source.read()
    val second = source.read()
    if (second >= 0) source.unread(second)
    if (first >= 0) source.unread(first)
    if (first < 0) return source
    if (first == 0x1f && second == 0x8b) {
        return BoundedInputStream(GZIPInputStream(source), maxDecompressedBytes)
    }
    if (first == '<'.code || first == ' '.code || first == '\n'.code || first == '\r'.code || first == '\t'.code || isUtf8Bom(first, second)) {
        return BoundedInputStream(source, maxDecompressedBytes)
    }
    if (isZlibHeader(first, second)) return ownedInflaterStream(source, false, maxDecompressedBytes)
    return ownedInflaterStream(source, true, maxDecompressedBytes)
}

private fun ownedInflaterStream(input: InputStream, raw: Boolean, limitBytes: Long): InputStream {
    val inflater = Inflater(raw)
    return object : BoundedInputStream(InflaterInputStream(input, inflater), limitBytes) {
        override fun close() {
            try {
                super.close()
            } finally {
                inflater.end()
            }
        }
    }
}

private fun isZlibHeader(first: Int, second: Int): Boolean =
    second >= 0 && (first and 0x0f) == 8 && (first ushr 4) <= 7 && ((first shl 8) + second) % 31 == 0

private fun isUtf8Bom(first: Int, second: Int): Boolean = first == 0xef && second == 0xbb

fun decompressBilibiliDanmakuStream(bytes: ByteArray): InputStream = try {
    decodeBilibiliDanmakuStream(bytes.inputStream(), Long.MAX_VALUE)
} catch (_: IOException) {
    ByteArrayInputStream(bytes)
}

internal fun requireCompleteDanmakuStream(input: InputStream) {
    val buffer = ByteArray(8 * 1024)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) return
        if (count == 0) throw EOFException("Danmaku stream made no progress")
    }
}
