package com.qx.orbit.bili.util.danmaku.dfmnext

import androidx.test.runner.AndroidJUnit4
import com.qx.orbit.bili.data.model.DanmakuElem
import com.qx.orbit.bili.data.model.DmSegMobileReply
import io.github.ynotbili.dfmnext.danmaku.model.IDanmakus
import io.github.ynotbili.dfmnext.danmaku.model.SpecialDanmaku
import io.github.ynotbili.dfmnext.danmaku.model.android.AndroidDisplayer
import io.github.ynotbili.dfmnext.danmaku.model.android.DanmakuContext
import io.github.ynotbili.dfmnext.danmaku.parser.android.BiliProtobufDanmakuParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WearProtobufDanmakuParserTest {
    private fun parse(advanced: Boolean, forceRtl: Boolean, vararg elems: DanmakuElem): IDanmakus {
        val context = DanmakuContext.create()
        val displayer = AndroidDisplayer().apply {
            setSize(400, 400)
            setDensities(2f, 320, 2f)
        }
        val parser = BiliProtobufDanmakuParser().apply {
            advancedDanmakuEnabled = advanced
            forceRightToLeftScroll = forceRtl
            setConfig(context)
            setDisplayer(displayer)
            setDanmakuSegments(listOf(DmSegMobileReply(elems.toList())))
        }
        return requireNotNull(parser.getDanmakus())
    }

    @Test fun advancedSettingIsAppliedBeforeCreatingItems() {
        val payload = "[\"0\",\"0\",\"1\",\"1\",\"special text\"]"
        val enabled = parse(true, false, DanmakuElem(mode = 7, content = payload)).single()
        val disabled = parse(false, false, DanmakuElem(mode = 7, content = payload)).single()
        assertTrue(enabled is SpecialDanmaku)
        assertEquals(7, enabled.getType())
        assertEquals(1, disabled.getType())
        assertEquals("special text", disabled.text)
        assertTrue(parse(false, false, DanmakuElem(mode = 8, content = payload)).single().getType() == 1)
        assertTrue(parse(true, false, DanmakuElem(mode = 8, content = payload)).isEmpty())
    }

    @Test fun forceRtlOnlyRewritesNonSpecialItems() {
        val payload = "[\"0\",\"0\",\"1\",\"1\",\"special text\"]"
        assertEquals(1, parse(true, true, DanmakuElem(mode = 5, content = "scroll")).single().getType())
        assertEquals(7, parse(true, true, DanmakuElem(mode = 7, content = payload)).single().getType())
    }

    @Test fun oversizedAdvancedPayloadNeverReachesJsonParser() {
        val payload = "[\"" + "x".repeat(16 * 1024) + "\"]"
        assertTrue(parse(true, false, DanmakuElem(mode = 7, content = payload)).isEmpty())
        assertTrue(parse(false, false, DanmakuElem(mode = 7, content = payload)).isEmpty())
    }

    @Test fun terminalReleaseKeepsParsedResultButDropsSourceSegments() {
        val context = DanmakuContext.create()
        val displayer = AndroidDisplayer().apply {
            setSize(400, 400)
            setDensities(2f, 320, 2f)
        }
        val parser = BiliProtobufDanmakuParser().apply {
            setConfig(context)
            setDisplayer(displayer)
            setDanmakuSegments(listOf(DmSegMobileReply(listOf(DanmakuElem(content = "kept")))))
        }
        val parsed = requireNotNull(parser.getDanmakus())
        parser.release()
        assertSame(parsed, parser.getDanmakus())
        assertEquals("kept", parsed.single().text)
    }
}
