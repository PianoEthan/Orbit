package com.qx.orbit.bili.core.api

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BilibiliReplyPictureTest {

    private fun gateway(body: String) = BilibiliVideoGateway(
        OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody())
                .build()
        }.build()
    )

    private fun page(vararg replies: String) =
        """{"code":0,"data":{"replies":[${replies.joinToString(",")}],"cursor":{"is_end":true}}}"""

    @Test
    fun picturesAreNormalizedAndDeduplicated() = runBlocking {
        val reply = """{"rpid":1,"member":{"uname":"用户"},"content":{"message":"带图评论","pictures":[
            {"img_src":"//i0.hdslb.com/a.jpg"},
            {"img_src":"http://i0.hdslb.com/b.jpg"},
            {"img_src":"https://i0.hdslb.com/c.jpg"},
            {"img_src":"//i0.hdslb.com/a.jpg"},
            {"img_src":"  "}
        ]}}"""
        val parsed = gateway(page(reply)).loadReplyPage(42).replies.single()
        assertEquals(
            listOf("https://i0.hdslb.com/a.jpg", "https://i0.hdslb.com/b.jpg", "https://i0.hdslb.com/c.jpg"),
            parsed.pictures
        )
    }

    @Test
    fun repliesWithoutPicturesExposeAnEmptyList() = runBlocking {
        val reply = """{"rpid":2,"member":{"uname":"用户"},"content":{"message":"纯文字评论"}}"""
        val parsed = gateway(page(reply)).loadReplyPage(42).replies.single()
        assertTrue(parsed.pictures.isEmpty())
    }

    @Test
    fun replyThreadsCarryPicturesToo() = runBlocking {
        val body = """{"code":0,"data":{"replies":[{"rpid":3,"member":{"uname":"用户"},"content":{"message":"楼中楼","pictures":[{"img_src":"//i0.hdslb.com/t.jpg"}]}}],"page":{"count":1,"size":20}}}"""
        val thread = gateway(body).loadReplyThread(42, 9, 1, "fake-session")
        assertEquals(listOf("https://i0.hdslb.com/t.jpg"), thread.replies.single().pictures)
    }
}
