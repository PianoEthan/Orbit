package com.qx.orbit.bili.data.api

import com.google.gson.JsonParser
import com.qx.orbit.bili.data.model.MessageCard
import com.qx.orbit.bili.presentation.notificationTargetRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyBatchTest {
    @Test
    fun groupedNotificationOpensItsCardIdInsteadOfThePreviewComment() {
        val item = JsonParser.parseString(
            """{"native_uri":"bilibili://comment/msg_fold/1/42/0/9000000001"}"""
        ).asJsonObject
        val notice = JsonParser.parseString("""{"id":12,"counts":3,"is_multi":1}""").asJsonObject
        val batch = MessageApi.parseReplyBatch(notice, item)
        assertEquals(MessageCard.ReplyBatch(9000000001L, 3, true), batch)
        assertEquals("notification/reply?replyBatchId=9000000001", notificationTargetRoute(MessageCard(
            sourceId = 99, targetUri = "https://www.bilibili.com/video/av42#reply99", replyBatch = batch
        )))

        item.remove("native_uri")
        assertEquals(12L, MessageApi.parseReplyBatch(notice, item)?.id)
        assertNull(MessageApi.parseReplyBatch(JsonParser.parseString("""{"id":12,"counts":1}""").asJsonObject, item))
    }

    @Test
    fun detailKeepsEachReplyAndUsesTheBatchCursor() {
        val data = JsonParser.parseString("""
            {
              "replies":[
                {"rpid":99,"oid":42,"type":1,"root":8,"parent":8,"ctime":1700000000,
                 "member":{"mid":"1","uname":"甲"},"content":{"message":"收到"}},
                {"rpid":98,"oid":42,"type":1,"root":8,"parent":8,"ctime":1700000000,
                 "member":{"mid":"2","uname":"乙"},"content":{"message":"收到"}}
              ],
              "subject":{"uri":"https://www.bilibili.com/video/av42#reply99"},
              "cursor":{"next":8000000000,"is_end":false}
            }
        """.trimIndent()).asJsonObject
        val (cursor, replies) = MessageApi.parseReplyBatchPage(data, null)
        assertEquals(listOf(99L, 98L), replies.map { it.id })
        assertEquals(listOf("甲", "乙"), replies.map { it.user.single().name })
        assertTrue(notificationTargetRoute(replies.last())!!.endsWith("?commentRootId=8&commentReplyId=98"))
        assertEquals(8000000000L, cursor.id)
        assertFalse(cursor.is_end)

        val lastPage = JsonParser.parseString("""{"replies":[],"cursor":{"is_end":true}}""").asJsonObject
        assertTrue(MessageApi.parseReplyBatchPage(lastPage, cursor.id).first.is_end)
    }
}
