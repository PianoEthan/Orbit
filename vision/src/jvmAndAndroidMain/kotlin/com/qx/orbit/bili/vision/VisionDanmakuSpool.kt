package com.qx.orbit.bili.vision

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield

internal class VisionDanmakuSpool(
    private val createTempFile: () -> File,
) {
    suspend fun write(input: InputStream): File {
        val file = createTempFile()
        var delivered = false
        try {
            input.use { source ->
                FileOutputStream(file).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        yield()
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (count == 0) throw IOException("Danmaku stream made no progress")
                        output.write(buffer, 0, count)
                    }
                    output.flush()
                }
            }
            delivered = true
            return file
        } finally {
            if (!delivered) file.delete()
        }
    }
}
