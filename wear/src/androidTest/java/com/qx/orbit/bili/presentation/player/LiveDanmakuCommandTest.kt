package com.qx.orbit.bili.presentation.player

import androidx.test.runner.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveDanmakuCommandTest {
    private fun danmaku(mode: Int = 1, text: String = "hello"): JSONObject {
        val first = JSONArray().put(25).put(mode).put(2).put(0xFFFFFF)
        val user = JSONObject().put("base", JSONObject().put("name", "sender"))
        first.put(13, JSONObject().put("url", "http://example/emote.png").put("width", 32).put("height", 32))
        first.put(15, JSONObject().put("user", user).put("extra", JSONObject()
            .put("id_str", "message-id")
            .put("emots", JSONObject().put("[doge]", JSONObject().put("url", "https://example/doge.png").put("width", 40).put("height", 40)))))
        return JSONObject().put("cmd", "DANMU_MSG").put("info", JSONArray().put(first).put(text))
    }

    private fun message(json: JSONObject, advanced: Boolean = true): LiveDanmakuItem {
        val event = parseLiveDanmakuJson(json.toString(), advanced).single() as LiveDanmakuEvent.Message
        return event.item
    }

    @Test fun danmakuMapsSenderEmotesColorModeAndStableId() {
        val item = message(danmaku())
        assertEquals("sender：hello", item.text)
        assertEquals("sender", item.senderName)
        assertEquals("message-id", item.id)
        assertEquals(1, item.type)
        assertEquals(0xFFFFFFFF.toInt(), item.color)
        assertEquals("https://example/emote.png", item.singleEmote?.url)
        assertEquals(40, item.emotes?.get("[doge]")?.width)
    }

    @Test fun advancedModesDowngradeWithoutEnteringSpecialRendering() {
        assertEquals(1, message(danmaku(mode = 7), advanced = false).type)
        assertTrue(parseLiveDanmakuJson(danmaku(mode = 8).toString(), false).isEmpty())
        assertEquals(7, message(danmaku(mode = 7), advanced = true).type)
        assertNull(parseLiveDanmakuJson(danmaku(mode = 8).toString(), true).singleOrNull())
    }

    @Test fun controlAndLowPriorityCommandsAreWhitelisted() {
        val online = parseLiveDanmakuJson(JSONObject().put("cmd", "WATCHED_CHANGE")
            .put("data", JSONObject().put("num_small", "123")).toString(), true).single()
        assertEquals(LiveDanmakuEvent.Online("123"), online)
        val title = parseLiveDanmakuJson(JSONObject().put("cmd", "ROOM_CHANGE")
            .put("data", JSONObject().put("title", "new title")).toString(), true).single()
        assertEquals(LiveDanmakuEvent.Title("new title"), title)
        val entry = message(JSONObject().put("cmd", "INTERACT_WORD").put("data", JSONObject().put("uname", "newcomer")))
        assertTrue(entry.lowPriority)
        assertEquals("newcomer 进入直播间", entry.text)
        val gift = message(JSONObject().put("cmd", "SEND_GIFT").put("data", JSONObject()
            .put("uname", "gifter").put("action", "sent").put("giftName", "rose")))
        assertTrue(gift.lowPriority)
        val notice = message(JSONObject().put("cmd", "NOTICE_MSG").put("data", JSONObject().put("msg_common", "notice")))
        assertEquals("notice", notice.text)
    }

    @Test fun malformedUnknownAndOversizedPayloadsAreDiscarded() {
        assertTrue(parseLiveDanmakuJson("{", true).isEmpty())
        assertTrue(parseLiveDanmakuJson(JSONObject().put("cmd", "UNKNOWN").toString(), true).isEmpty())
        assertTrue(parseLiveDanmakuJson(danmaku(text = "x".repeat(4097)).toString(), true).isEmpty())
    }
}
