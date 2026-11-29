package com.qx.orbit.bili.presentation.player

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveReconnectPolicyTest {
    @Test fun failuresBackOffToThirtySecondsWithoutGowingAttemptForever() {
        val policy = LiveReconnectPolicy(random = { 1.0 })
        assertEquals(listOf(1L, 2L, 4L, 8L, 16L, 30L, 30L, 30L), (1..8).map { policy.onFailure() / 1000 })
    }

    @Test fun jitterIsClampedAndResetRestartsTheSequence() {
        val policy = LiveReconnectPolicy(random = { -5.0 })
        assertEquals(800L, policy.onFailure())
        policy.reset()
        assertEquals(1200L, LiveReconnectPolicy(random = { 5.0 }).onFailure())
        assertEquals(800L, policy.onFailure())
    }

    @Test fun onlyStableAuthenticationResetsTheBackoff() {
        var time = 0L
        val policy = LiveReconnectPolicy(now = { time }, random = { 1.0 })
        assertEquals(1000L, policy.onFailure())
        policy.onAuthenticated()
        time = 29_999
        policy.onAuthenticated()
        assertEquals(2000L, policy.onFailure())
        policy.onAuthenticated()
        time += 30_000
        policy.onAuthenticated()
        assertEquals(1000L, policy.onFailure())
    }
}
