package com.qx.orbit.bili.core.api

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class BilibiliHttpTest {
    @Test
    fun getErrorsPreserveStatusBusinessCodeAndRetryAfterWithoutRetry() = runBlocking {
        data class Case(val status: Int, val body: String, val retryAfter: String?, val businessCode: Int?)
        val cases = listOf(
            Case(429, """{"code":-412,"message":"blocked"}""", "7", -412),
            Case(412, "<html>blocked</html>", null, null)
        )
        for (case in cases) {
            var requests = 0
            val client = client(case.status, case.body, case.retryAfter) { requests++ }
            try {
                client.getBilibiliJson("https://api.bilibili.com/test")
                fail("Expected HTTP ${case.status} failure")
            } catch (actual: BilibiliHttpException) {
                assertEquals(case.status, actual.httpCode)
                assertEquals(case.businessCode, actual.businessCode)
                if (case.status == 429) assertEquals(7L, actual.retryAfterSeconds) else assertNull(actual.retryAfterSeconds)
            }
            assertEquals(1, requests)
        }
    }

    @Test
    fun retryAfterHttpDateIsConvertedToSeconds() = runBlocking {
        val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT")
        }
        val retryAfter = format.format(Date(System.currentTimeMillis() + 5_000L))
        val client = client(429, """{"code":-412}""", retryAfter)
        try {
            client.getBilibiliJson("https://api.bilibili.com/test")
            fail("Expected rate limit")
        } catch (actual: BilibiliHttpException) {
            val retryAfterSeconds = requireNotNull(actual.retryAfterSeconds)
            assertTrue(retryAfterSeconds in 0L..10L)
        }
    }

    @Test
    fun postRateLimitIsNotRetried() = runBlocking {
        var requests = 0
        val client = client(429, """{"code":-412}""", "3") { requests++ }
        try {
            client.postBilibiliForm("https://api.bilibili.com/test", "", mapOf("value" to "1"))
            fail("Expected rate limit")
        } catch (actual: BilibiliHttpException) {
            assertEquals(429, actual.httpCode)
            assertEquals(-412, actual.businessCode)
            assertEquals(3L, actual.retryAfterSeconds)
        }
        assertEquals(1, requests)
    }

    @Test
    fun successfulHttpResponseKeepsBusinessCodeForExistingCallers() = runBlocking {
        val client = client(200, """{"code":-412,"message":"blocked"}""", null)
        val response = client.getBilibiliJson("https://api.bilibili.com/test")
        assertEquals(-412, response.get("code").asInt)
        assertEquals("blocked", response.get("message").asString)
    }

    @Test
    fun cancellationCancelsTheCallAndPropagates() = runBlocking {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val callRef = AtomicReference<okhttp3.Call>()
        val client = OkHttpClient.Builder()
            .eventListener(object : EventListener() {
                override fun callStart(call: okhttp3.Call) {
                    callRef.set(call)
                }
            })
            .addInterceptor { chain ->
                entered.countDown()
                release.await(5, TimeUnit.SECONDS)
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(503).message("offline")
                    .body("offline".toResponseBody()).build()
            }
            .build()
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            client.getBilibiliJson("https://api.bilibili.com/test")
        }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            job.cancelAndJoin()
            assertTrue(callRef.get().isCanceled())
            assertTrue(job.isCancelled)
        } finally {
            release.countDown()
        }
    }

    private fun client(
        status: Int,
        body: String,
        retryAfter: String?,
        onRequest: () -> Unit = {}
    ): OkHttpClient = OkHttpClient.Builder().addInterceptor { chain ->
        onRequest()
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(status).message("response")
            .apply { retryAfter?.let { header("Retry-After", it) } }
            .body(body.toResponseBody())
            .build()
    }.build()
}
