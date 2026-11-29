package com.qx.orbit.bili.presentation.player

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import java.nio.ByteBuffer
import java.util.Arrays
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.ByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveDanmakuPipelineBenchmarkTest {
    private fun packet(text: String): ByteString {
        val body = text.toByteArray()
        val bytes = ByteBuffer.allocate(16 + body.size)
        bytes.putInt(16 + body.size)
        bytes.putShort(16)
        bytes.putShort(0)
        bytes.putInt(5)
        bytes.putInt(1)
        bytes.put(body)
        return ByteString.of(*bytes.array())
    }

    @Test fun syntheticTenThousandPacketBurstReportsReaderAndBackpressureCosts() = runBlocking {
        repeat(2) { measure(1_000) }
        val result = measure(10_000)
        assertTrue(result.maxBatch <= 64)
        assertEquals(result.decoded - result.droppedNormal, result.delivered.toLong())
        println("LiveDanmakuPipeline syntheticJvm packets=10000 readerP50Ns=${result.readerP50Ns} readerP95Ns=${result.readerP95Ns} readerAllocatedBytes=${result.readerAllocatedBytes} drainMs=${result.drainMs} rawHighWater=${result.rawHighWater} droppedRaw=${result.droppedRaw} droppedNormal=${result.droppedNormal} batches=${result.batches} maxBatch=${result.maxBatch}")
    }

    private data class Result(
        val readerP50Ns: Long,
        val readerP95Ns: Long,
        val readerAllocatedBytes: Long,
        val drainMs: Long,
        val rawHighWater: Int,
        val droppedRaw: Long,
        val droppedNormal: Long,
        val decoded: Long,
        val delivered: Int,
        val batches: Int,
        val maxBatch: Int,
    )

    private suspend fun measure(count: Int): Result {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val delivered = AtomicInteger()
        val batches = AtomicInteger()
        val maxBatch = AtomicInteger()
        val pipeline = LiveDanmakuPipeline(
            scope = scope,
            onBatch = {
                delivered.addAndGet(it.size)
                batches.incrementAndGet()
                maxBatch.accumulateAndGet(it.size, ::maxOf)
            },
            onOnline = {},
            onTitle = {},
            onAuthenticated = {},
            jsonParser = { text, _ -> listOf(LiveDanmakuEvent.Message(LiveDanmakuItem(text, 0xFFFFFF, 25, 1))) },
        )
        val packets = List(count) { packet("x") }
        val timings = LongArray(count)
        val bean = ManagementFactory.getThreadMXBean() as ThreadMXBean
        val allocatedBefore = bean.currentThreadAllocatedBytes
        val start = System.nanoTime()
        for (index in packets.indices) {
            val before = System.nanoTime()
            pipeline.submit(packets[index])
            timings[index] = System.nanoTime() - before
        }
        val readerAllocated = bean.currentThreadAllocatedBytes - allocatedBefore
        withTimeout(10_000) {
            while (pipeline.stats().decoded + pipeline.stats().droppedPackets < count) delay(1)
            while (delivered.get() + pipeline.stats().droppedNormal < pipeline.stats().decoded) delay(1)
        }
        val drainMs = (System.nanoTime() - start) / 1_000_000
        val stats = pipeline.stats()
        Arrays.sort(timings)
        val result = Result(
            readerP50Ns = timings[count / 2],
            readerP95Ns = timings[(count * 0.95).toInt() - 1],
            readerAllocatedBytes = readerAllocated,
            drainMs = drainMs,
            rawHighWater = stats.rawHighWater,
            droppedRaw = stats.droppedPackets,
            droppedNormal = stats.droppedNormal,
            decoded = stats.decoded,
            delivered = delivered.get(),
            batches = batches.get(),
            maxBatch = maxBatch.get(),
        )
        pipeline.close()
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        return result
    }
}
