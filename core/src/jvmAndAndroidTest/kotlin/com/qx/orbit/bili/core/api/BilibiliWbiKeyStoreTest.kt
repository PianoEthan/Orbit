package com.qx.orbit.bili.core.api

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class BilibiliWbiKeyStoreTest {
    @After
    fun tearDown() {
        BilibiliDeviceFingerprint.clear()
    }

    @Test
    fun concurrentColdStartFetchesOnlyOnce() = runBlocking {
        var calls = 0
        val store = BilibiliWbiKeyStore { 86_400_000L }
        val keys = coroutineScope {
            (1..100).map { async { store.get("") { calls++; yield(); "signed-key" } } }.awaitAll()
        }
        assertEquals(1, calls)
        assertEquals(List(100) { "signed-key" }, keys)
    }

    @Test
    fun failureEmptyAndCancellationDoNotPoisonCache() = runBlocking {
        val store = BilibiliWbiKeyStore { 86_400_000L }
        var calls = 0
        try {
            store.get("") { calls++; error("offline") }
            fail("Expected failure")
        } catch (_: IllegalStateException) {
        }
        assertEquals("", store.get("") { calls++; "" })
        val started = CompletableDeferred<Unit>()
        val job = launch {
            store.get("") {
                calls++
                started.complete(Unit)
                CompletableDeferred<String>().await()
            }
        }
        started.await()
        job.cancelAndJoin()
        assertEquals("recovered", store.get("") { calls++; "recovered" })
        assertEquals(4, calls)
    }

    @Test
    fun utcDayRolloverRefreshesKey() = runBlocking {
        var day = 0L
        var calls = 0
        val store = BilibiliWbiKeyStore({ day * 86_400_000L })
        assertEquals("day-0", store.get("") { calls++; "day-$day" })
        assertEquals("day-0", store.get("") { calls++; "unexpected" })
        day = 1
        assertEquals("day-1", store.get("") { calls++; "day-$day" })
        assertEquals(2, calls)
    }

    @Test
    fun signedUrlsReuseKeyPerClientAndAttachGuestFingerprint() = runBlocking {
        BilibiliDeviceFingerprint.cache(mapOf("buvid3" to "guest-b3"))
        val navCalls = AtomicInteger()
        val cookies = mutableListOf<String?>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            if (request.url.encodedPath.endsWith("/nav")) {
                navCalls.incrementAndGet()
                cookies += request.header("Cookie")
                """{"data":{"wbi_img":{"img_url":"https://test/${"a".repeat(32)}.png","sub_url":"https://test/${"b".repeat(32)}.png"}}}"""
            } else {
                """{"code":0,"data":{}}"""
            }.let { json ->
                Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body(json.toResponseBody()).build()
            }
        }.build()
        val first = client.signedBilibiliUrl("https://api.bilibili.com/x/test", mapOf("a" to "1"))
        val second = client.signedBilibiliUrl("https://api.bilibili.com/x/test", mapOf("a" to "2"))
        assertEquals(1, navCalls.get())
        assertEquals(listOf("buvid3=guest-b3"), cookies)
        assertTrue(first.contains("w_rid="))
        assertTrue(second.contains("a=2"))
    }
}
