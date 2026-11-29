package com.qx.orbit.bili.presentation.player

import kotlin.random.Random

internal class LiveReconnectPolicy(
    private val now: () -> Long = System::currentTimeMillis,
    private val random: () -> Double = { Random.nextDouble(0.8, 1.2) },
) {
    private var attempt = 0
    private var authenticatedAt: Long? = null

    @Synchronized
    fun onAuthenticated() {
        if (authenticatedAt == null) authenticatedAt = now()
        val stableFor = now() - requireNotNull(authenticatedAt)
        if (stableFor >= 30_000L) reset()
    }

    @Synchronized
    fun onFailure(): Long {
        authenticatedAt = null
        val baseSeconds = minOf(1L shl minOf(attempt, 5), 30L)
        attempt = (attempt + 1).coerceAtMost(5)
        return ((baseSeconds * 1000.0 * random().coerceIn(0.8, 1.2)).toLong())
    }

    @Synchronized
    fun reset() {
        attempt = 0
        authenticatedAt = null
    }
}
