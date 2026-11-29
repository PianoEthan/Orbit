package com.qx.orbit.bili.core.api

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

object BilibiliDeviceFingerprint {
    private val cached = AtomicReference<Map<String, String>>(emptyMap())

    fun cache(buvids: Map<String, String>) {
        if (buvids.isNotEmpty()) cached.set(buvids)
    }

    fun clear() {
        cached.set(emptyMap())
    }

    fun current(): Map<String, String> = cached.get()

    fun attachIfMissing(cookie: String): String {
        val buvid3 = parseCookieValue(cookie, "buvid3")
        if (buvid3.isNotBlank()) return cookie
        val currentFingerprint = cached.get()
        if (currentFingerprint.isEmpty()) return cookie
        return mergeCookieString(cookie, currentFingerprint)
    }
}

class BilibiliSessionGateway(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(16, TimeUnit.SECONDS)
        .build(),
    private val cookieProvider: () -> String = { "" },
    private val cookieSaver: (String) -> Unit = {},
    private val randomUuid: () -> UUID = UUID::randomUUID,
    private val randomSuffix: () -> Int = { (0..99_999).random() },
    private val clock: () -> Long = System::currentTimeMillis,
) : SessionGateway {
    private val sessionMutex = Mutex()

    override suspend fun initializeSession() = sessionMutex.withLock {
        val current = cookieProvider()
        val buvid3 = parseCookieValue(current, "buvid3")
        if (buvid3.isNotBlank()) return@withLock
        val fetched = fetchBuvids() ?: return@withLock
        val merged = mergeCookieString(current, fetched)
        if (merged != current) {
            cookieSaver(merged)
        }
    }

    override suspend fun refreshSession() = Unit

    suspend fun fetchBuvids(): Map<String, String>? {
        return try {
            val json = client.getBilibiliJson("https://api.bilibili.com/x/frontend/finger/spi")
            if (json.get("code")?.asInt == 0) {
                val data = json.getAsJsonObject("data")
                val b3 = data?.get("b_3")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
                val b4 = data?.get("b_4")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
                if (b3.isNotBlank()) {
                    val map = mutableMapOf("buvid3" to b3)
                    if (b4.isNotBlank()) map["buvid4"] = b4
                    BilibiliDeviceFingerprint.cache(map)
                    return map
                }
            }
            fallbackBuvid()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            fallbackBuvid()
        }
    }

    private suspend fun fallbackBuvid(): Map<String, String>? {
        return try {
            val json = client.getBilibiliJson("https://api.bilibili.com/x/web-frontend/getbuvid")
            if (json.get("code")?.asInt == 0) {
                val data = json.getAsJsonObject("data")
                val buvid = data?.get("buvid")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
                if (buvid.isNotBlank()) {
                    val map = mapOf("buvid3" to buvid)
                    BilibiliDeviceFingerprint.cache(map)
                    return map
                }
            }
            localBuvid()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            localBuvid()
        }
    }

    private fun localBuvid(): Map<String, String> {
        val suffix = randomSuffix().coerceIn(0, 99_999).toString().padStart(5, '0')
        val map = mapOf(
            "buvid3" to "${randomUuid().toString().uppercase()}$suffix" + "infoc",
            "b_nut" to (clock() / 1000).toString(),
        )
        BilibiliDeviceFingerprint.cache(map)
        return map
    }
}

class NoOpSessionGateway : SessionGateway {
    override suspend fun initializeSession() = Unit
    override suspend fun refreshSession() = Unit
}
