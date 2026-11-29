package com.qx.orbit.bili.presentation.player

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerLoadCoordinatorTest {
    @Test
    fun mediaAndDanmakuStartTogetherAndMediaDoesNotWaitForDanmaku() = runTest {
        val coordinator = PlayerLoadCoordinator(backgroundScope)
        val danmakuStarted = CompletableDeferred<Unit>()
        val releaseDanmaku = CompletableDeferred<Unit>()
        val mediaReady = mutableListOf<String>()

        val job = coordinator.load(
            media = {
                danmakuStarted.await()
                "video"
            },
            danmaku = {
                danmakuStarted.complete(Unit)
                releaseDanmaku.await()
            },
            onMediaReady = { mediaReady += it }
        )
        runCurrent()

        assertTrue(danmakuStarted.isCompleted)
        assertEquals(listOf("video"), mediaReady)
        assertFalse(job.isCompleted)

        releaseDanmaku.complete(Unit)
        runCurrent()
        assertTrue(job.isCompleted)
    }

    @Test
    fun danmakuFailureIsolatedAndMediaStillBecomesReady() = runTest {
        val coordinator = PlayerLoadCoordinator(backgroundScope)
        val mediaReady = mutableListOf<String>()
        val failures = mutableListOf<Throwable>()

        coordinator.load(
            media = { "video" },
            danmaku = { throw IOException("offline") },
            onMediaReady = { mediaReady += it },
            onDanmakuFailure = { failures += it }
        )
        runCurrent()

        assertEquals(listOf("video"), mediaReady)
        assertEquals(1, failures.size)
        assertTrue(failures.single() is IOException)
    }

    @Test
    fun mediaFailureCancelsDanmakuAndReportsOnlyMediaFailure() = runTest {
        val coordinator = PlayerLoadCoordinator(backgroundScope)
        val danmakuCancelled = CompletableDeferred<Unit>()
        val mediaFailures = mutableListOf<Throwable>()
        val danmakuFailures = mutableListOf<Throwable>()

        coordinator.load(
            media = {
                yield()
                throw IOException("video offline")
            },
            danmaku = {
                try {
                    awaitCancellation()
                } finally {
                    danmakuCancelled.complete(Unit)
                }
            },
            onMediaReady = { error("media must not become ready") },
            onMediaFailure = { mediaFailures += it },
            onDanmakuFailure = { danmakuFailures += it }
        )
        runCurrent()

        assertTrue(danmakuCancelled.isCompleted)
        assertEquals(1, mediaFailures.size)
        assertTrue(mediaFailures.single() is IOException)
        assertTrue(danmakuFailures.isEmpty())
    }

    @Test
    fun mediaFailureCancelsSubtitleChildLaunchedByMedia() = runTest {
        val coordinator = PlayerLoadCoordinator(backgroundScope)
        val subtitleCancelled = CompletableDeferred<Unit>()

        coordinator.load(
            media = {
                launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        awaitCancellation()
                    } finally {
                        subtitleCancelled.complete(Unit)
                    }
                }
                throw IOException("video offline")
            },
            danmaku = { awaitCancellation() },
            onMediaReady = { error("media must not become ready") }
        )
        runCurrent()

        assertTrue(subtitleCancelled.isCompleted)
    }

    @Test
    fun newerLoadCancelsPreviousDanmakuAndSuppressesStaleMediaCallback() = runTest {
        val coordinator = PlayerLoadCoordinator(backgroundScope)
        val firstDanmakuCancelled = CompletableDeferred<Unit>()
        val releaseStaleMedia = CompletableDeferred<String>()
        val mediaReady = mutableListOf<String>()

        coordinator.load(
            media = {
                withContext(NonCancellable) { releaseStaleMedia.await() }
            },
            danmaku = {
                try {
                    awaitCancellation()
                } finally {
                    firstDanmakuCancelled.complete(Unit)
                }
            },
            onMediaReady = { mediaReady += it }
        )
        runCurrent()

        coordinator.load(
            media = { "new-video" },
            danmaku = {},
            onMediaReady = { mediaReady += it }
        )
        runCurrent()

        assertTrue(firstDanmakuCancelled.isCompleted)
        assertEquals(listOf("new-video"), mediaReady)

        releaseStaleMedia.complete("stale-video")
        runCurrent()
        assertEquals(listOf("new-video"), mediaReady)
    }

    @Test
    fun cancelStopsActiveLoadAndPreventsCallbacks() = runTest {
        val coordinator = PlayerLoadCoordinator(backgroundScope)
        val releaseMedia = CompletableDeferred<String>()
        var mediaCallbackCount = 0

        val job = coordinator.load(
            media = { withContext(NonCancellable) { releaseMedia.await() } },
            danmaku = { awaitCancellation() },
            onMediaReady = { mediaCallbackCount++ }
        )
        runCurrent()

        coordinator.cancel()
        releaseMedia.complete("video")
        runCurrent()

        assertTrue(job.isCancelled)
        assertEquals(0, mediaCallbackCount)
    }
}
