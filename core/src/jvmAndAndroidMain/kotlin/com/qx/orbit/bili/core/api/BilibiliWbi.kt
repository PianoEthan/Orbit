package com.qx.orbit.bili.core.api

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.WeakHashMap

internal class BilibiliWbiKeyStore(private val clock: () -> Long = System::currentTimeMillis) {
    private data class CachedKey(val key: String, val utcDay: Long)

    @Volatile
    private var cached: CachedKey? = null
    private val mutex = Mutex()

    suspend fun get(cookie: String, fetch: suspend (String) -> String): String {
        cached?.takeIf { it.utcDay == utcDay(clock()) }?.let { return it.key }
        return mutex.withLock {
            cached?.takeIf { it.utcDay == utcDay(clock()) }?.let { return@withLock it.key }
            val key = fetch(cookie)
            if (key.isNotEmpty()) cached = CachedKey(key, utcDay(clock()))
            key
        }
    }

    private fun utcDay(millis: Long): Long = Math.floorDiv(millis, 86_400_000L)
}

private val wbiStores = WeakHashMap<OkHttpClient, BilibiliWbiKeyStore>()

internal suspend fun OkHttpClient.signedBilibiliUrl(
    endpoint: String,
    parameters: Map<String, String>,
    cookie: String = "",
): String {
    val key = synchronized(wbiStores) {
        wbiStores.getOrPut(this) { BilibiliWbiKeyStore() }
    }.get(cookie) { session -> fetchWbiKey(session) }
    val params = (parameters + ("wts" to (System.currentTimeMillis() / 1000).toString())).toSortedMap()
    val query = params.entries.joinToString("&") { (name, value) ->
        val clean = value.filterNot { it in "!'()*" }
        "${encode(name)}=${encode(clean)}"
    }
    val digest = MessageDigest.getInstance("MD5").digest((query + key).toByteArray())
        .joinToString("") { "%02x".format(it) }
    return endpoint.toHttpUrl().newBuilder().encodedQuery("$query&w_rid=$digest").build().toString()
}

private suspend fun OkHttpClient.fetchWbiKey(cookie: String): String {
    val effectiveCookie = BilibiliDeviceFingerprint.attachIfMissing(cookie)
    val nav = getBilibiliJson("https://api.bilibili.com/x/web-interface/nav", effectiveCookie)
    val images = nav.getAsJsonObject("data")?.getAsJsonObject("wbi_img") ?: error("无法获取接口签名")
    val rawKey = listOf("img_url", "sub_url").joinToString("") {
        images.get(it).asString.substringAfterLast('/').substringBefore('.')
    }
    require(rawKey.length >= 64) { "接口签名无效" }
    return MIXIN_ORDER.map { rawKey[it] }.joinToString("")
}

private fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20").replace("%7E", "~")

private val MIXIN_ORDER = intArrayOf(
    46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
    27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
)
