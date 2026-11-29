package com.qx.orbit.bili.vision

import android.content.Context
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.qx.orbit.bili.core.api.BilibiliDanmakuGateway
import io.github.ynotbili.dfmnext.danmaku.model.DanmakuTimer
import io.github.ynotbili.dfmnext.danmaku.model.android.DanmakuContext
import io.github.ynotbili.dfmnext.danmaku.parser.android.AndroidFileSource
import io.github.ynotbili.dfmnext.danmaku.parser.android.BiliDanmukuParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import okhttp3.MediaType
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import kotlin.math.ceil

class VisionDanmakuStreamingBenchmarkTest {
    private class ByteResponseBody(private val bytes: ByteArray) : ResponseBody() {
        override fun contentType(): MediaType? = null
        override fun contentLength(): Long = bytes.size.toLong()
        override fun source(): BufferedSource = Buffer().write(bytes)
    }
    private data class Sample(val elapsedMs: Long, val pssKb: Long, val gcBytes: Long)

    @Test
    fun realGatewaySpoolAndParserPipelineIsBoundedAndNotSlowerThanFullBytes() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for (count in listOf(2_000, 10_000, 50_000)) {
            val xml = ("<i>" + (1..count).joinToString("") { index ->
                "<d p=\"${index / 10.0},1,25,16777215,0,0,user,$index\">弹幕性能样本 $index</d>"
            } + "</i>").toByteArray()
            val compressed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(xml) } }.toByteArray()
            val gateway = BilibiliDanmakuGateway(
                client = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
                    okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(200).message("OK").body(ByteResponseBody(compressed)).build()
                }.build(),
            )
            val oldSamples = mutableListOf<Sample>()
            val newSamples = mutableListOf<Sample>()
            repeat(5) { iteration ->
                if (iteration % 2 == 0) {
                    oldSamples += measure { assertEquals(count, parseFullBytes(gateway)) }
                    newSamples += measure { assertEquals(count, parseSpooled(gateway, context, count)) }
                } else {
                    newSamples += measure { assertEquals(count, parseSpooled(gateway, context, count)) }
                    oldSamples += measure { assertEquals(count, parseFullBytes(gateway)) }
                }
            }
            val oldMedian = oldSamples.map { it.elapsedMs }.sorted()[2]
            val newMedian = newSamples.map { it.elapsedMs }.sorted()[2]
            val oldP95 = oldSamples.map { it.elapsedMs }.sorted()[ceil(oldSamples.size * 0.95).toInt() - 1]
            val newP95 = newSamples.map { it.elapsedMs }.sorted()[ceil(newSamples.size * 0.95).toInt() - 1]
            val oldPeak = oldSamples.map { it.pssKb }.sorted()[2]
            val newPeak = newSamples.map { it.pssKb }.sorted()[2]
            val oldGcBytes = oldSamples.map { it.gcBytes }.sorted()[2]
            val newGcBytes = newSamples.map { it.gcBytes }.sorted()[2]
            Log.i("VisionDanmakuBench", "count=$count oldMedianMs=$oldMedian newMedianMs=$newMedian oldP95Ms=$oldP95 newP95Ms=$newP95 oldMedianPeakPssKb=$oldPeak newMedianPeakPssKb=$newPeak oldMedianGcBytes=$oldGcBytes newMedianGcBytes=$newGcBytes")
            assertTrue("count=$count streaming median ${newMedian}ms exceeded full-bytes ${oldMedian}ms +10%", newMedian <= oldMedian * 1.10)
            assertTrue("count=$count streaming peak PSS ${newPeak}KiB exceeded full-bytes ${oldPeak}KiB", newPeak <= oldPeak)
            assertTrue(context.cacheDir.listFiles().orEmpty().none { it.name.startsWith("orbit-dm-bench-") && it.extension == "part" })
        }
    }

    private suspend fun parseFullBytes(gateway: BilibiliDanmakuGateway): Int {
        val bytes = requireNotNull(gateway.loadXmlDanmaku(101))
        return parse(bytes.inputStream())
    }

    private suspend fun parseSpooled(gateway: BilibiliDanmakuGateway, context: Context, expected: Int): Int {
        val file = requireNotNull(gateway.withXmlDanmaku(101) { input ->
            VisionDanmakuSpool { File.createTempFile("orbit-dm-bench-", ".part", context.cacheDir) }.write(input)
        })
        return try {
            val parsed = parse(file.inputStream())
            assertEquals(expected, parsed)
            parsed
        } finally {
            assertTrue(file.delete())
        }
    }

    private suspend fun measure(block: suspend () -> Unit): Sample {
        System.gc()
        val stop = AtomicBoolean(false)
        val peak = AtomicLong(0)
        val sampler = Thread {
            while (!stop.get()) {
                peak.accumulateAndGet(Debug.getPss(), ::maxOf)
                SystemClock.sleep(5)
            }
        }
        sampler.start()
        return try {
            val gcBefore = Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull() ?: -1L
            val start = System.nanoTime()
            block()
            val elapsedMs = (System.nanoTime() - start) / 1_000_000
            val gcAfter = Debug.getRuntimeStat("art.gc.bytes-allocated")?.toLongOrNull() ?: -1L
            val gcBytes = if (gcBefore >= 0 && gcAfter >= gcBefore) gcAfter - gcBefore else -1L
            Sample(elapsedMs, peak.get(), gcBytes)
        } finally {
            stop.set(true)
            sampler.join()
        }
    }

    private fun parse(input: java.io.InputStream): Int {
        val context = DanmakuContext.create()
        val displayer = context.getDisplayer()
        displayer.setSize(1080, 1920)
        displayer.setDensities(2f, 320, 2f)
        val parser = BiliDanmukuParser()
        parser.setConfig(context).setDisplayer(displayer).setTimer(DanmakuTimer())
            .load(AndroidFileSource(input))
        val result = parser.getDanmakus()
        parser.release()
        return result?.size() ?: 0
    }
}
