package com.qx.orbit.bili.data.api

import com.google.protobuf.CodedOutputStream
import com.qx.orbit.bili.data.model.DanmakuElem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException

class DanmakuSegmentTest {
    @Test
    fun readsAcrossBuffersAndPreservesDefaultsAndUnknownFields() {
        val text = "弹".repeat(3000)
        val entry = encoded {
            writeInt64(1, 9000000000L)
            writeString(7, text)
            writeFixed64(31, 12)
            writeString(22, "animation")
        }
        val segment = encoded {
            writeByteArray(1, entry)
            writeUInt32(2, 1)
            writeByteArray(1, byteArrayOf())
        }
        val replies = DanmakuApi.parseDmSegMobileReply(segment.inputStream())
        assertEquals(listOf(DanmakuElem(id = 9000000000L, content = text, animation = "animation"), DanmakuElem()), replies.elems)
    }

    @Test
    fun rejectsAnEntryCutOffAtAFieldBoundary() {
        // The envelope promises four bytes, but only one complete two-byte field arrived.
        val truncated = byteArrayOf(10, 4, 8, 1)
        assertThrows(IOException::class.java) { DanmakuApi.parseDmSegMobileReply(truncated.inputStream()) }
    }

    private fun encoded(write: CodedOutputStream.() -> Unit): ByteArray {
        val bytes = ByteArrayOutputStream()
        CodedOutputStream.newInstance(bytes).apply {
            write()
            flush()
        }
        return bytes.toByteArray()
    }
}
