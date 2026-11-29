package com.qx.orbit.bili.util.danmaku.base

import com.qx.orbit.bili.util.SharedPreferencesUtil
import com.qx.orbit.bili.util.danmaku.dfm.DFMParser
import com.qx.orbit.bili.util.danmaku.dfm.DFMProtobufParser
import com.qx.orbit.bili.util.danmaku.dfmnext.DFMNextParser
import com.qx.orbit.bili.util.danmaku.dfmnext.DFMNextProtobufParser
import java.io.InputStream

interface DanmakuParser {
    fun load(inputStream: InputStream)
}

interface ProtobufDanmakuParser : DanmakuParser {
    fun setDanmakuSegments(segments: List<*>)
}

fun createProtobufParser(): ProtobufDanmakuParser =
    if (SharedPreferencesUtil.getString("danmaku_engine", "dfmnext") == "dfm") {
        DFMProtobufParser()
    } else {
        DFMNextProtobufParser(
            SharedPreferencesUtil.getBoolean("player_danmaku_advanced_enable", true),
            SharedPreferencesUtil.getBoolean("player_danmaku_forceR2L", false),
        )
    }

fun createXmlParser(): DanmakuParser =
    if (SharedPreferencesUtil.getString("danmaku_engine", "dfmnext") == "dfm") {
        DFMParser()
    } else {
        DFMNextParser(
            advancedEnabled = SharedPreferencesUtil.getBoolean("player_danmaku_advanced_enable", true),
            forceRightToLeftScroll = SharedPreferencesUtil.getBoolean("player_danmaku_forceR2L", false),
        )
    }

fun createEmptyParser(): DanmakuParser =
    if (SharedPreferencesUtil.getString("danmaku_engine", "dfmnext") == "dfm")
        DFMParser(empty = true) else DFMNextParser(empty = true)
