package com.qx.orbit.bili.data.api

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.qx.orbit.bili.data.remote.BilibiliApiException
import com.qx.orbit.bili.data.remote.Result
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GuestReplyApiTest {
    @Test
    fun guestRequestUsesExplicitEmptyCookieAndEscapesCursorOffset() = runBlocking {
        var calls = 0
        val offset = "a\"b\\c\n"
        val page = GuestReplyApi.getRepliesPage(
            oid = 123L,
            type = ReplyApi.REPLY_TYPE_VIDEO,
            sort = 1,
            nextOffset = offset
        ) { params, cookie ->
            calls++
            assertEquals("", cookie)
            assertEquals("123", params["oid"])
            assertEquals("1", params["type"])
            assertEquals("3", params["mode"])
            val pagination = JsonParser.parseString(requireNotNull(params["pagination_str"])).asJsonObject
            assertEquals(offset, pagination.get("offset").asString)
            assertFalse(requireNotNull(params["pagination_str"]).contains('\n'))
            Result.Success(json("""
                {"code":0,"data":{
                  "upper":{"mid":9},
                  "top_replies":[
                    {"rpid":1,"member":{"mid":"2","uname":"top"},"content":{"message":"置顶"}},
                    {"rpid":2,"member":{"mid":"3","uname":"second"},"content":{"message":"第二"}}
                  ],
                  "replies":[
                    {"rpid":1,"member":{"mid":"2","uname":"duplicate"},"content":{"message":"重复"}},
                    {"rpid":3,"member":{"mid":"4","uname":"normal"},"content":{"message":"普通"}},
                    {"rpid":3,"member":{"mid":"4","uname":"duplicate"},"content":{"message":"重复"}}
                  ],
                  "cursor":{"all_count":5,"is_end":false,"pagination_reply":{"next_offset":"next-page"}}
                }}
            """))
        }

        assertEquals(1, calls)
        assertEquals(listOf(1L, 2L, 3L), page.replies.map { it.rpid })
        assertTrue(page.replies.first().isTop)
        assertEquals("next-page", page.nextOffset)
        assertTrue(page.hasMore)
    }

    @Test
    fun endedCursorHasNoNextOffsetOrMorePages() = runBlocking {
        val page = GuestReplyApi.getRepliesPage(oid = 1) { _, _ ->
            Result.Success(json("""
                {"code":0,"data":{"replies":[],"cursor":{"is_end":true,
                  "pagination_reply":{"next_offset":"ignored"}}}}
            """))
        }
        assertTrue(page.replies.isEmpty())
        assertNull(page.nextOffset)
        assertFalse(page.hasMore)
    }

    @Test
    fun replyRoutingKeepsLoggedInAndChildRepliesOnLegacyEndpoint() = runBlocking {
        val legacy = json("""{"code":0,"data":{"replies":[],"page":{"size":20,"count":0}}}""")
        var guestCalls = 0
        var legacyCalls = 0
        val guest: suspend (Long, Int, Int, String?) -> ReplyApi.ReplyPage = { oid, _, _, _ ->
            guestCalls++
            ReplyApi.ReplyPage(emptyList(), false)
        }
        val legacyRequest: suspend (Long, Long, Int, Int, Int) -> Result<JsonElement> = { oid, root, page, type, sort ->
            legacyCalls++
            assertEquals(123L, oid)
            assertEquals(0L, root)
            assertEquals(2, page)
            assertEquals(ReplyApi.REPLY_TYPE_VIDEO, type)
            assertEquals(1, sort)
            Result.Success(legacy)
        }

        ReplyApi.getRepliesPageForSession(
            oid = 123L,
            pageNumber = 2,
            sessionCookie = "SESSDATA=test",
            guestRequest = guest,
            legacyRequest = legacyRequest
        )
        assertEquals(0, guestCalls)
        assertEquals(1, legacyCalls)

        ReplyApi.getRepliesPageForSession(
            oid = 123L,
            sessionCookie = "buvid3=device-only",
            guestRequest = guest,
            legacyRequest = { _, _, _, _, _ -> error("Guest must not use legacy endpoint") }
        )
        assertEquals(1, guestCalls)

        ReplyApi.getRepliesPageForSession(
            oid = 123L,
            rpid = 456L,
            pageNumber = 3,
            sessionCookie = "buvid3=device-only",
            guestRequest = { _, _, _, _ -> error("Child replies must stay on legacy endpoint") },
            legacyRequest = { _, root, page, _, _ ->
                assertEquals(456L, root)
                assertEquals(3, page)
                Result.Success(legacy)
            }
        )
        assertFalse(ReplyApi.hasLoginCredentials("buvid3=device-only"))
        assertTrue(ReplyApi.hasLoginCredentials("SESSDATA=test"))
        assertTrue(ReplyApi.hasLoginCredentials("access_key=test"))
    }

    @Test
    fun rateLimitAndPreconditionFailuresAreNotRetried() = runBlocking {
        for (httpCode in listOf(429, 412)) {
            var calls = 0
            val failure = BilibiliApiException(-1, "HTTP $httpCode", httpCode)
            try {
                GuestReplyApi.getRepliesPage(oid = 1) { _, _ ->
                    calls++
                    Result.Error(failure)
                }
                fail("Expected HTTP $httpCode failure")
            } catch (actual: BilibiliApiException) {
                assertSame(failure, actual)
                assertEquals(httpCode, actual.httpCode)
            }
            assertEquals(1, calls)
        }
    }

    @Test
    fun cancellationIsRethrownWithoutRetry() = runBlocking {
        var calls = 0
        val cancellation = CancellationException("cancelled")
        try {
            GuestReplyApi.getRepliesPage(oid = 1) { _, _ ->
                calls++
                throw cancellation
            }
            fail("Cancellation was swallowed")
        } catch (actual: CancellationException) {
            assertEquals("cancelled", actual.message)
        }
        assertEquals(1, calls)
    }

    private fun json(value: String): JsonElement = JsonParser.parseString(value)
}
