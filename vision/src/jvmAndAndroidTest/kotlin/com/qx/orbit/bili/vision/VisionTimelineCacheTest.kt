package com.qx.orbit.bili.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class VisionTimelineCacheTest {
    @Test
    fun repeatedReadsReuseDurationsAndCrossPartPrefix() {
        var loads = 0
        val cache = VisionTimelineCache<String> { _, size ->
            loads++
            List(size) { (it + 1) * 60_000L }
        }

        val first = cache.durations("timeline", 3)
        val second = cache.durations("timeline", 3)
        assertSame(first, second)
        assertEquals(1, loads)
        assertEquals(70_000L, cache.elapsed("timeline", 3, 1, 10_000L))
        assertEquals(195_000L, cache.elapsed("timeline", 3, 2, 15_000L))
        assertEquals(1, loads)
    }

    @Test
    fun invalidDurationsDoNotBreakElapsedButRemainVisibleToHistoryValidation() {
        val cache = VisionTimelineCache<String> { _, size ->
            val values = listOf(-1L, 60_000L)
            List(size) { values.getOrElse(it) { -1L } }
        }

        val durations = cache.durations("timeline", 2)
        assertEquals(listOf(-1L, 60_000L), durations)
        assertEquals(5_000L, cache.elapsed("timeline", 2, 1, 5_000L))
        assertNull(historyPositionSeconds(1, 5_000L, durations.take(1)))
        assertEquals(5L, historyPositionSeconds(0, 5_000L, emptyList()))
    }

    @Test
    fun cacheHitUsesIdentityWithoutCallingEquals() {
        val token = object {
            override fun equals(other: Any?): Boolean = error("equals must not run on the hot path")
            override fun hashCode(): Int = 0
        }
        var loads = 0
        val cache = VisionTimelineCache<Any> { _, size ->
            loads++
            List(size) { 1_000L }
        }

        cache.durations(token, 1)
        cache.durations(token, 1)
        assertEquals(1, loads)
    }

    @Test
    fun tokenSizeAndExplicitInvalidationRebuildTheCache() {
        var loads = 0
        val cache = VisionTimelineCache<String> { token, size ->
            loads++
            List(size) { token.length * 1_000L + it }
        }

        cache.durations("a", 2)
        cache.durations("b", 2)
        cache.durations("b", 3)
        cache.invalidate()
        cache.durations("b", 3)
        assertEquals(4, loads)
    }
}
