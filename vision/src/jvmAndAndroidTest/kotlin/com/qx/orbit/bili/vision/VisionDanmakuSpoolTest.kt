package com.qx.orbit.bili.vision

import java.io.File
import java.io.InputStream
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VisionDanmakuSpoolTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun writesExactBytesAndLeavesOwnershipWithCaller() = runBlocking {
        val file = File(temporaryFolder.root, "danmaku.part")
        val spool = VisionDanmakuSpool { file }
        val delivered = spool.write("<i><d>弹幕</d></i>".byteInputStream())
        assertEquals(file, delivered)
        assertArrayEquals("<i><d>弹幕</d></i>".toByteArray(), delivered.readBytes())
    }

    @Test
    fun cancellationClosesInputAndDeletesPartialFile() = runBlocking {
        val file = File(temporaryFolder.root, "danmaku.part")
        val spool = VisionDanmakuSpool { file }
        var closed = false
        val input = object : InputStream() {
            override fun read(): Int = 1
            override fun close() { closed = true }
        }
        val job = launch { spool.write(input) }
        yield()
        job.cancelAndJoin()
        assertTrue(closed)
        assertFalse(file.exists())
    }

    @Test
    fun writeFailureLeavesNoPartialFile() = runBlocking {
        val file = File(temporaryFolder.root, "missing/danmaku.part")
        try {
            VisionDanmakuSpool { file }.write("xml".byteInputStream())
            fail("Expected write failure")
        } catch (_: Exception) {
        }
        assertFalse(file.exists())
    }
}
