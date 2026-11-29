package com.qx.orbit.bili.util

import com.qx.orbit.bili.data.model.DmSegMobileReply
import java.io.File
import java.io.IOException

internal suspend fun writeDanmakuCache(
    destination: File,
    cid: Long,
    loadSegments: suspend ((DmSegMobileReply) -> Unit) -> Boolean
): Boolean {
    val temp = File.createTempFile(destination.name, ".tmp", destination.parentFile)
    try {
        temp.bufferedWriter().use { writer ->
            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<i>\n")
            writer.write("<chatserver>chat.bilibili.com</chatserver>\n<chatid>$cid</chatid>\n")
            writer.write("<mission>0</mission>\n<maxlimit>8000</maxlimit>\n<state>0</state>\n")
            writer.write("<real_name>0</real_name>\n<source>k-v</source>\n")
            val complete = loadSegments { segment ->
                for (elem in segment.elems) {
                    val content = elem.content.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    writer.write("<d p=\"${elem.progress / 1000f},${elem.mode},${elem.fontsize},${elem.color}," +
                        "${elem.ctime},${elem.pool},${elem.midHash},${elem.id}\">$content</d>\n")
                }
            }
            if (!complete) return false
            writer.write("</i>")
        }
        if (!temp.renameTo(destination)) throw IOException("Failed to publish danmaku cache: $destination")
        return true
    } finally {
        temp.delete()
    }
}
