package com.qx.orbit.bili.vision

internal enum class PlaybackCompletion { STOP, REPEAT, NEXT }

internal fun playbackCompletion(loop: Boolean, autoNext: Boolean, currentCid: Long, cids: List<Long>): PlaybackCompletion = when {
    loop -> PlaybackCompletion.REPEAT
    autoNext && cids.indexOf(currentCid).let { it >= 0 && it < cids.lastIndex } -> PlaybackCompletion.NEXT
    else -> PlaybackCompletion.STOP
}

internal val visionPlaybackSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

internal fun supportedPlaybackSpeed(speed: Float): Float = speed.takeIf { it in visionPlaybackSpeeds } ?: 1f

internal fun playbackSwitchPosition(currentCid: Long, targetCid: Long, snapshot: Pair<Int, Long>): Pair<Int, Long> =
    if (currentCid != targetCid) 0 to 0L else snapshot

internal fun playbackSegmentPosition(positionMs: Long, durationsMs: List<Long>): Pair<Int, Long> {
    if (durationsMs.isEmpty() || durationsMs.any { it <= 0 }) return 0 to positionMs.coerceAtLeast(0)
    var remaining = positionMs.coerceAtLeast(0)
    durationsMs.forEachIndexed { index, duration ->
        if (remaining < duration || index == durationsMs.lastIndex) return index to remaining.coerceAtMost(duration)
        remaining -= duration
    }
    return 0 to 0L
}

internal class VisionTimelineCache<T : Any>(private val load: (T, Int) -> List<Long>) {
    private var token: T? = null
    private var size = -1
    private var durations: List<Long> = emptyList()
    private var prefix = LongArray(0)

    fun durations(token: T, size: Int): List<Long> {
        val safeSize = size.coerceAtLeast(0)
        if (this.token !== token || this.size != safeSize) rebuild(token, safeSize)
        return durations
    }

    fun elapsed(token: T, size: Int, segment: Int, positionMs: Long): Long {
        val values = durations(token, size)
        val prefixIndex = segment.coerceIn(0, values.size)
        return prefix[prefixIndex] + positionMs.coerceAtLeast(0)
    }

    fun invalidate() {
        token = null
        size = -1
        durations = emptyList()
        prefix = LongArray(0)
    }

    private fun rebuild(token: T, size: Int) {
        val loaded = load(token, size)
        durations = loaded
        prefix = LongArray(size + 1)
        for (index in 0 until size) prefix[index + 1] = prefix[index] + loaded.getOrElse(index) { -1L }.coerceAtLeast(0)
        this.token = token
        this.size = size
    }
}

internal fun visionElapsedPositionMs(durationsMs: List<Long>, segment: Int, positionMs: Long): Long {
    var elapsed = positionMs.coerceAtLeast(0)
    val limit = segment.coerceIn(0, durationsMs.size)
    for (index in 0 until limit) elapsed += durationsMs[index].coerceAtLeast(0)
    return elapsed
}

internal data class VisionPollingIntervals(
    val uiMs: Long?,
    val subtitleMs: Long?,
    val danmakuMs: Long?,
    val historyMs: Long?
)

internal fun visionPollingIntervals(
    foreground: Boolean,
    playing: Boolean,
    controlsVisible: Boolean,
    hasSubtitles: Boolean
): VisionPollingIntervals {
    val active = foreground && playing
    return VisionPollingIntervals(
        uiMs = if (active && (controlsVisible || hasSubtitles)) 250L else null,
        subtitleMs = if (active && hasSubtitles) 200L else null,
        danmakuMs = if (active) 100L else null,
        historyMs = if (active) 15_000L else null
    )
}

internal fun playbackShouldRun(userWantsPlayback: Boolean, foreground: Boolean, ready: Boolean): Boolean =
    userWantsPlayback && foreground && ready

internal fun seekPlaybackPosition(position: Long, delta: Long, duration: Long): Long =
    (position + delta).coerceAtLeast(0L).let { if (duration > 0) it.coerceAtMost(duration) else it }

internal data class VideoViewport(val width: Float, val height: Float)

internal fun fitVideoViewport(width: Float, height: Float, aspectRatio: Float): VideoViewport {
    if (width <= 0f || height <= 0f) return VideoViewport(0f, 0f)
    val ratio = aspectRatio.takeIf { it.isFinite() && it > 0f } ?: (16f / 9f)
    return if (width / height > ratio) VideoViewport(height * ratio, height)
    else VideoViewport(width, width / ratio)
}

internal enum class PlaybackKey {
    CONFIRM, LEFT, RIGHT, UP, DOWN, PLAY_PAUSE, PLAY, PAUSE, FAST_FORWARD, REWIND, OTHER,
}

internal enum class PlaybackKeyAction {
    PASS, SHOW_CONTROLS, TOGGLE, PLAY, PAUSE, SEEK_FORWARD, SEEK_BACKWARD,
}

internal fun playbackKeyAction(key: PlaybackKey, controlsVisible: Boolean): PlaybackKeyAction = when (key) {
    PlaybackKey.PLAY_PAUSE -> PlaybackKeyAction.TOGGLE
    PlaybackKey.PLAY -> PlaybackKeyAction.PLAY
    PlaybackKey.PAUSE -> PlaybackKeyAction.PAUSE
    PlaybackKey.FAST_FORWARD -> PlaybackKeyAction.SEEK_FORWARD
    PlaybackKey.REWIND -> PlaybackKeyAction.SEEK_BACKWARD
    PlaybackKey.LEFT -> if (controlsVisible) PlaybackKeyAction.PASS else PlaybackKeyAction.SEEK_BACKWARD
    PlaybackKey.RIGHT -> if (controlsVisible) PlaybackKeyAction.PASS else PlaybackKeyAction.SEEK_FORWARD
    PlaybackKey.CONFIRM, PlaybackKey.UP, PlaybackKey.DOWN ->
        if (controlsVisible) PlaybackKeyAction.PASS else PlaybackKeyAction.SHOW_CONTROLS
    PlaybackKey.OTHER -> PlaybackKeyAction.PASS
}
