package com.qx.orbit.bili.presentation.player

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.Deflater
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.ByteString
import okio.ByteString.Companion.decodeBase64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveDanmakuPipelineTest {
    private fun packet(action: Int, version: Int = 0, body: ByteArray = byteArrayOf()): ByteString {
        val bytes = ByteBuffer.allocate(16 + body.size)
        bytes.putInt(16 + body.size)
        bytes.putShort(16)
        bytes.putShort(version.toShort())
        bytes.putInt(action)
        bytes.putInt(1)
        bytes.put(body)
        return ByteString.of(*bytes.array())
    }

    private fun zlib(body: ByteArray): ByteArray {
        val deflater = Deflater()
        return try {
            deflater.setInput(body)
            deflater.finish()
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(1024)
            while (!deflater.finished()) output.write(buffer, 0, deflater.deflate(buffer))
            output.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun TestPipeline(
        scope: kotlinx.coroutines.test.TestScope,
        parser: ((String, Boolean) -> List<LiveDanmakuEvent>)? = null,
    ): TestPipeline {
        val dispatcher = StandardTestDispatcher(scope.testScheduler)
        val batches = mutableListOf<List<LiveDanmakuItem>>()
        val online = mutableListOf<String>()
        val titles = mutableListOf<String>()
        var authentications = 0
        val pipeline = LiveDanmakuPipeline(
            scope = scope,
            onBatch = { batches += it },
            onOnline = { online += it },
            onTitle = { titles += it },
            onAuthenticated = { authentications++ },
            jsonParser = parser ?: { text, _ -> listOf(LiveDanmakuEvent.Message(LiveDanmakuItem(text, 0xFFFFFF, 25, 1))) },
            decodeDispatcher = dispatcher,
            now = scope.testScheduler::currentTime,
        )
        return TestPipeline(pipeline, batches, online, titles) { authentications }
    }

    private data class TestPipeline(
        val pipeline: LiveDanmakuPipeline,
        val batches: MutableList<List<LiveDanmakuItem>>,
        val online: MutableList<String>,
        val titles: MutableList<String>,
        val authentications: () -> Int,
    )

    @Test fun invalidPacketsAreRejectedBeforeEnteringTheQueue() = runTest {
        val fixture = TestPipeline(this)
        assertFalse(fixture.pipeline.submit(packet(5).substring(0, 15)))
        val malformed = packet(5).toByteArray().also { it[0] = 15 }
        assertFalse(fixture.pipeline.submit(ByteString.of(*malformed)))
        assertEquals(0L, fixture.pipeline.stats().submitted)
        fixture.pipeline.close()
    }

    @Test fun plainAndZlibPacketsAreBatchedAtOneHundredMilliseconds() = runTest {
        val fixture = TestPipeline(this)
        fixture.pipeline.submit(packet(5, 0, "first".toByteArray()))
        fixture.pipeline.submit(packet(5, 1, "version-one".toByteArray()))
        fixture.pipeline.submit(packet(5, 2, zlib(packet(5, 0, "second".toByteArray()).toByteArray())))
        runCurrent()
        assertTrue(fixture.batches.isEmpty())
        advanceTimeBy(99)
        runCurrent()
        assertTrue(fixture.batches.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("first", "version-one", "second"), fixture.batches.single().map { it.text })
        fixture.pipeline.close()
    }

    @Test fun brotliPacketsUseTheSameBoundedDecoder() = runTest {
        val fixture = TestPipeline(this)
        val body = requireNotNull("Cw2AAAAAGwAQAAAAAAAFAAAAAXsiY21kIjoiWCJ9Aw==".decodeBase64()).toByteArray()
        fixture.pipeline.submit(packet(5, 3, body))
        runCurrent()
        advanceTimeBy(100)
        runCurrent()
        assertEquals(1, fixture.batches.sumOf { it.size })
        fixture.pipeline.close()
    }

    @Test fun controlPacketsCoalesceToTheLatestValue() = runTest {
        val fixture = TestPipeline(this)
        repeat(20) {
            fixture.pipeline.submit(packet(3, body = ByteBuffer.allocate(4).putInt(it).array()))
            fixture.pipeline.submit(packet(8))
        }
        runCurrent()
        assertEquals(0, fixture.online.size)
        advanceTimeBy(100)
        runCurrent()
        assertEquals(listOf("19"), fixture.online)
        assertEquals(1, fixture.authentications())
        fixture.pipeline.close()
    }

    @Test fun rawOverflowDropsOldestPacketsAndReportsHighWater() = runTest {
        val fixture = TestPipeline(this)
        repeat(140) { assertTrue(fixture.pipeline.submit(packet(5, body = "$it".toByteArray()))) }
        runCurrent()
        val stats = fixture.pipeline.stats()
        assertEquals(140L, stats.submitted)
        assertEquals(128, stats.rawHighWater)
        assertEquals(12L, stats.droppedPackets)
        advanceTimeBy(500)
        runCurrent()
        assertEquals((12..139).map { it.toString() }, fixture.batches.flatten().map { it.text })
        fixture.pipeline.close()
    }

    @Test fun batchesNeverExceedSixtyFourItems() = runTest {
        val fixture = TestPipeline(this)
        repeat(100) { fixture.pipeline.submit(packet(5, body = "$it".toByteArray())) }
        runCurrent()
        advanceTimeBy(500)
        runCurrent()
        assertEquals(listOf(64, 36), fixture.batches.map { it.size })
        fixture.pipeline.close()
    }

    @Test fun normalOverflowDropsOldestAndLowOverflowDropsNewest() = runTest {
        val normalFixture = TestPipeline(this) { _, _ ->
            (1..600).map { LiveDanmakuEvent.Message(LiveDanmakuItem("$it", 0xFFFFFF, 25, 1)) }
        }
        normalFixture.pipeline.submit(packet(5, body = "burst".toByteArray()))
        runCurrent()
        assertEquals(512, normalFixture.pipeline.stats().normalHighWater)
        assertEquals(88L, normalFixture.pipeline.stats().droppedNormal)
        normalFixture.pipeline.close()

        val lowFixture = TestPipeline(this) { _, _ ->
            (1..200).map { LiveDanmakuEvent.Message(LiveDanmakuItem("$it", 0xFFFFFF, 25, 1, lowPriority = true)) }
        }
        lowFixture.pipeline.submit(packet(5, body = "burst".toByteArray()))
        runCurrent()
        assertEquals(128, lowFixture.pipeline.stats().lowHighWater)
        assertEquals(72L, lowFixture.pipeline.stats().droppedLow)
        lowFixture.pipeline.close()
    }

    @Test fun rawByteBudgetRejectsPacketsBeyondFourMegabytes() = runTest {
        val fixture = TestPipeline(this)
        val body = ByteArray(300_000)
        repeat(14) { fixture.pipeline.submit(packet(5, body = body)) }
        runCurrent()
        assertEquals(13, fixture.pipeline.stats().rawHighWater)
        assertEquals(1L, fixture.pipeline.stats().droppedPackets)
        fixture.pipeline.close()
    }

    @Test fun closeDiscardsQueuedPacketsAndPreventsLateCallbacks() = runTest {
        val fixture = TestPipeline(this)
        fixture.pipeline.submit(packet(5, body = "late".toByteArray()))
        fixture.pipeline.submit(packet(3, body = ByteBuffer.allocate(4).putInt(10).array()))
        fixture.pipeline.close()
        advanceTimeBy(1000)
        runCurrent()
        assertTrue(fixture.batches.isEmpty())
        assertTrue(fixture.online.isEmpty())
        assertFalse(fixture.pipeline.submit(packet(5, body = "closed".toByteArray())))
    }

    @Test fun boundedQueueEnforcesOrderPriorityAndDropPolicy() = runTest {
        val queue = BoundedLiveQueue<String>(2, maxBytes = 5, dropOldest = true) { it.length }
        assertTrue(queue.offer("a"))
        assertTrue(queue.offer("bb"))
        assertTrue(queue.offer("ccc"))
        assertEquals(1L, queue.droppedCount)
        assertEquals(2, queue.highWaterCount)
        val output = mutableListOf<String>()
        queue.drain(5, output)
        assertEquals(listOf("bb", "ccc"), output)

        val low = BoundedLiveQueue<String>(2, dropOldest = false)
        assertTrue(low.offer("one"))
        assertTrue(low.offer("two"))
        assertFalse(low.offer("three"))
        low.drain(5, output)
        assertEquals(listOf("bb", "ccc", "one", "two"), output)
        assertEquals(1L, low.droppedCount)
    }
}
