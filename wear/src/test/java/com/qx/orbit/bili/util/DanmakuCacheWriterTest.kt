package com.qx.orbit.bili.util

import com.qx.orbit.bili.data.model.DanmakuElem
import com.qx.orbit.bili.data.model.DmSegMobileReply
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DanmakuCacheWriterTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun publishesOnlyCompleteSegmentsInOrder() = runBlocking {
        val cache = folder.newFile("video.danmaku.xml")
        cache.writeText("previous")
        val first = DmSegMobileReply(listOf(DanmakuElem(id = 1, content = "<&>")))
        assertFalse(writeDanmakuCache(cache, 42) { emit ->
            emit(first)
            false
        })
        assertEquals("previous", cache.readText())

        assertTrue(writeDanmakuCache(cache, 42) { emit ->
            emit(first)
            emit(DmSegMobileReply(listOf(DanmakuElem(id = 2, content = "第二条"))))
            true
        })
        assertTrue(cache.readText().endsWith(
            "<d p=\"0.0,1,25,0,0,0,,1\">&lt;&amp;&gt;</d>\n<d p=\"0.0,1,25,0,0,0,,2\">第二条</d>\n</i>"
        ))
        assertEquals(listOf(cache), folder.root.listFiles()!!.toList())
    }
}
