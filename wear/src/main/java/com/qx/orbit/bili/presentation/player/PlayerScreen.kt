package com.qx.orbit.bili.presentation.player

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.SurfaceTexture
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.Dialog
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.android.horologist.annotations.ExperimentalHorologistApi
import com.google.android.horologist.audio.ui.material3.VolumeScreen
import com.qx.orbit.bili.BuildConfig
import com.qx.orbit.bili.R
import com.qx.orbit.bili.data.api.CookiesApi
import com.qx.orbit.bili.data.api.DanmakuApi
import com.qx.orbit.bili.data.api.LiveApi
import com.qx.orbit.bili.data.api.PlayerApi
import com.qx.orbit.bili.data.model.PlayerData
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.data.remote.HttpClient
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.MainActivity
import com.qx.orbit.bili.presentation.theme.extractSeedColorFromBitmap
import com.qx.orbit.bili.presentation.theme.generateWearColorSchemeFromSeed
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.WysAlertDialog
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.ui.components.findActivity
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.presentation.viewmodel.EmoteInline
import com.qx.orbit.bili.presentation.viewmodel.PlayerViewModel
import com.qx.orbit.bili.service.PlayerForegroundService
import com.qx.orbit.bili.util.SharedPreferencesUtil
import com.qx.orbit.bili.util.TextureViewProbe
import com.qx.orbit.bili.util.VideoDownloadManager
import com.qx.orbit.bili.util.danmaku.base.DanmakuConfig
import com.qx.orbit.bili.util.danmaku.base.createDanmaku
import com.qx.orbit.bili.util.danmaku.base.createDanmakuConfig
import com.qx.orbit.bili.util.danmaku.base.createDanmakuPlayer
import com.qx.orbit.bili.util.danmaku.base.createEmptyParser
import com.qx.orbit.bili.util.danmaku.base.createProtobufParser
import com.qx.orbit.bili.util.danmaku.base.createXmlParser
import com.qx.orbit.bili.util.PlayerConfig
import com.qx.orbit.bili.util.player.OrbitPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.WebSocket
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * 免登录试看 1080P 只以 DASH 形式下发，需要 Media3 合并音视频轨才能实际生效。
 */
private fun needsGuestDash(data: PlayerData): Boolean =
    data.type != PlayerData.TYPE_LOCAL && data.qn >= 64 &&
        PlayerConfig.isTryLookEnabled() && !CookieManager.getCookie().contains("SESSDATA")

@Suppress("unused")
@OptIn(ExperimentalHorologistApi::class)
@SuppressLint("DefaultLocale")
@Composable
fun PlayerScreen(
    initialData: PlayerData,
    onBack: () -> Unit,
    onDisposeAction: (epid: Long, progress: Long) -> Unit = { _, _ -> },
    viewModel: PlayerViewModel = viewModel(),
    onAudioPlayerModeChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    viewModel.initPlayer(context, initialData.interactionHint, needsGuestDash(initialData))
    LaunchedEffect(initialData) {
        viewModel.open(initialData)
    }
    var backPressedTime by remember { mutableLongStateOf(0L) }
    var isExiting by remember { mutableStateOf(false) }
    var lastTitleClickTime by remember { mutableStateOf(0L) }
    var isAudioOnlyMode by remember { mutableStateOf(initialData.audioUrl == "audio") }
    var lastSeekTimestamp by remember { mutableLongStateOf(0L) }
    var lastDanmakuSyncTimestamp by remember { mutableLongStateOf(0L) }
    var lastSpeedChangeTimestamp by remember { mutableLongStateOf(0L) }
    var liveWebSocket by remember { mutableStateOf<WebSocket?>(null) }
    var liveClientListener by remember { mutableStateOf<PlayerDanmuClientListener?>(null) }
    var liveReconnectTrigger by remember { mutableIntStateOf(0) }
    var liveReconnectNeeded by remember { mutableStateOf(false) }
    var liveDanmuHostIndex by remember { mutableIntStateOf(0) }

    val interactionScreenState = remember(viewModel) {
        viewModel.interaction.state.map { state ->
            state.copy(session = state.session.copy(question = state.session.question?.let { question ->
                question.copy(remainingMs = question.remainingMs?.let { 0L })
            }))
        }.distinctUntilChanged()
    }
    val playbackInteractionState by interactionScreenState.collectAsState(initial = viewModel.interaction.state.value)
    val isAudioPlayer = (isAudioOnlyMode || initialData.audioUrl == "audio") && !playbackInteractionState.blocksEpisodes
    LaunchedEffect(isAudioPlayer) {
        onAudioPlayerModeChanged(isAudioPlayer)
    }
    BackHandler(enabled = !isAudioPlayer) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - backPressedTime < 2000) {
            isExiting = true
            onBack()
        } else {
            backPressedTime = currentTime
            RoundToast.show(context, "再按一次返回键退出")
        }
    }
    val scope = rememberCoroutineScope()
    
    var playerData by remember { mutableStateOf(initialData) }
    val vmPlayerData by viewModel.playerData.collectAsState()
    LaunchedEffect(vmPlayerData) {
        if (vmPlayerData.aid != 0L || vmPlayerData.type == PlayerData.TYPE_LOCAL) playerData = vmPlayerData
    }
    val interactionState = playbackInteractionState
    val interactionRequest by viewModel.interaction.request.collectAsState()
    val interactionBlocked = interactionState.blocksControls
    val interactionDefaultList = LocalScreenRound.current
    var interactionList by remember(interactionState.session.generation, interactionState.session.visitId, interactionState.session.question?.index, interactionDefaultList) {
        mutableStateOf(interactionDefaultList)
    }
    LaunchedEffect(interactionBlocked) {
        if (interactionBlocked) viewModel.setLongPressSpeedUp(false)
    }
    LaunchedEffect(interactionState.interactive) {
        if (interactionState.interactive && isAudioOnlyMode) {
            isAudioOnlyMode = false
            RoundToast.show(context, "互动视频暂不支持纯音频，请在前台选择剧情")
        }
    }
    val isLive = playerData.type == PlayerData.TYPE_LIVE
    val isLocal = playerData.type == PlayerData.TYPE_LOCAL
    var showDanmaku by remember { mutableStateOf(SharedPreferencesUtil.getBoolean("player_danmaku_default_show", true)) }
    val isPlaying by viewModel.isPlaying.collectAsState()
    
    val controlLayout = remember { loadPlayerControlLayout() }
    val leftTopBtnAction = controlLayout.leftTop
    val leftBottomBtnAction = controlLayout.leftBottom
    val rightTopBtnAction = controlLayout.rightTop
    val rightBottomBtnAction = controlLayout.rightBottom
    
    val subtitleLinks by viewModel.subtitleLinks.collectAsState()
    var showSubtitleDialog by remember { mutableStateOf(false) }
    
    var showVolumeScreen by remember { mutableStateOf(false) }
    var showMoreDialog by remember { mutableStateOf(false) }
    var showEpisodeDialog by remember { mutableStateOf(false) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val rotaryVolumeEnabled = remember {
        SharedPreferencesUtil.getBoolean(
            PLAYER_ROTARY_VOLUME_ENABLED_KEY,
            DEFAULT_PLAYER_ROTARY_VOLUME_ENABLED
        )
    }
    val volumeGuardEnabled = remember {
        SharedPreferencesUtil.getBoolean(
            PLAYER_VOLUME_GUARD_ENABLED_KEY,
            DEFAULT_PLAYER_VOLUME_GUARD_ENABLED
        )
    }
    val muteOnStartEnabled = remember {
        SharedPreferencesUtil.getBoolean(
            PLAYER_MUTE_ON_START_ENABLED_KEY,
            DEFAULT_PLAYER_MUTE_ON_START_ENABLED
        )
    }
    val volumeState = rememberPlayerVolumeState(
        guardEnabled = volumeGuardEnabled,
        playbackStartVolumeLimitPercent = if (muteOnStartEnabled) {
            PLAYER_MUTE_ON_START_VOLUME_PERCENT
        } else {
            null
        }
    )
    val simulatedRotaryHost = remember(context) { context.findActivity() as? MainActivity }
    
    val isAutoLandscape = remember { SharedPreferencesUtil.getBoolean("player_autolandscape", false) }
    val isSoftRotate = remember { SharedPreferencesUtil.getBoolean("player_softrotate", false) }
    val enabledRotateSteps = remember {
        val saved = SharedPreferencesUtil.getString("player_softrotate_steps", "0,90,180,270")
        val parsed = saved.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in listOf(0, 90, 180, 270) }
            .sorted()
        if (parsed.isNotEmpty()) parsed else listOf(0, 90, 180, 270)
    }
    val initialRotateAngle = remember(isAutoLandscape, enabledRotateSteps) {
        if (isAutoLandscape) {
            if (90 in enabledRotateSteps) 90
            else if (270 in enabledRotateSteps) 270
            else enabledRotateSteps.first()
        } else {
            val savedDeg = SharedPreferencesUtil.getFloat("player_softrotate_deg", 0f).toInt()
            if (savedDeg in enabledRotateSteps) savedDeg
            else enabledRotateSteps.first()
        }
    }
    var cumulativeRotation by remember { mutableFloatStateOf(initialRotateAngle.toFloat()) }
    var softRotateDegrees by remember { mutableFloatStateOf(initialRotateAngle.toFloat()) }
    var currentSystemAngle by remember { mutableIntStateOf(initialRotateAngle) }
    val isRound = LocalScreenRound.current

    DisposableEffect(isAutoLandscape, isSoftRotate) {
        val activity = context.findActivity()
        val originalOrientation = try { activity?.requestedOrientation } catch (_: Exception) { null }
        if (!isSoftRotate && activity != null) {
            activity.requestedOrientation = if (isAutoLandscape) {
                requestedOrientationForAngle(initialRotateAngle)
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            if (!isSoftRotate && activity != null && originalOrientation != null) {
                activity.requestedOrientation = originalOrientation
            }
        }
    }

    val isPrepared by viewModel.isPrepared.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val bufferingRevision by viewModel.bufferingRevision.collectAsState()
    var showControls by remember { mutableStateOf(true) }
    var interactionCounter by remember { mutableIntStateOf(0) }
    var currentProgress by remember { mutableLongStateOf(viewModel.currentProgress.value) }
    val currentProgressProvider = remember { { currentProgress } }
    val vmCurrentProgress by viewModel.currentProgress.collectAsState()
    val totalDuration by viewModel.totalDuration.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val subtitles by viewModel.subtitles.collectAsState()
    val currentSubtitleId by viewModel.currentSubtitleId.collectAsState()
    val videoWidth by viewModel.videoWidth.collectAsState()
    val videoHeight by viewModel.videoHeight.collectAsState()

    var dragProgress by remember { mutableFloatStateOf(-1f) }
    var seekSession by remember { mutableStateOf<DistanceSeekSession?>(null) }
    var seekPreview by remember { mutableStateOf(PlayerSeekPreview(0L, 0L)) }
    var playerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var seekBarCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val density = LocalDensity.current.density
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    var danmakuReady by remember { mutableStateOf(false) }
    var danmakuStarted by remember { mutableStateOf(false) }
    var danmakuSeekRevision by remember { mutableIntStateOf(0) }
    val foregroundVideo = isForeground && !isAudioPlayer && !isExiting
    val runDanmaku = shouldRunDanmaku(
        foregroundVideo, showDanmaku, isPrepared && danmakuReady,
        isPlaying, dragProgress >= 0f, isLoading
    )
    val latestDanmakuGate by rememberUpdatedState<() -> Boolean>({
        shouldRunDanmaku(
            isForeground && !isAudioPlayer && !isExiting,
            showDanmaku, viewModel.isPrepared.value && danmakuReady,
            viewModel.isPlaying.value, dragProgress >= 0f, viewModel.isLoading.value
        )
    })
    val isLongPressSpeedUp by viewModel.isLongPressSpeedUp.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val effectiveSpeed by viewModel.effectiveSpeed.collectAsState()

    LaunchedEffect(isLive, playerData.timeStamp) {
        if (isLive) viewModel.startLiveElapsedTimer(playerData.timeStamp)
    }

    val mediaPlayer = viewModel.player
    val danmakuPlayer = remember { createDanmakuPlayer(context) }
    val playerLoadCoordinator = remember(scope) { PlayerLoadCoordinator(scope) }
    var danmakuConfig by remember { mutableStateOf<DanmakuConfig?>(null) }

    DisposableEffect(simulatedRotaryHost, volumeState, rotaryVolumeEnabled, interactionBlocked) {
        val handlerId = if (rotaryVolumeEnabled && !interactionBlocked) {
            simulatedRotaryHost?.registerSimulatedRotaryHandler { rawDelta ->
                val delta = -rawDelta * ROTARY_VOLUME_INPUT_SCALE
                if (delta == 0f) false else {
                    volumeState.adjustByDelta(delta)
                    interactionCounter++
                    true
                }
            }
        } else {
            null
        }
        onDispose {
            if (handlerId != null) {
                simulatedRotaryHost?.unregisterSimulatedRotaryHandler(handlerId)
            }
        }
    }

    val mediaSession = remember {
        MediaSession(context, "OrbitPlayer").apply {
            isActive = true
        }
    }
    val latestPlayerData by rememberUpdatedState(playerData)

    val audioFocusListener = remember { AudioManager.OnAudioFocusChangeListener { } }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(audioFocusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusListener)
        }
    }

    DisposableEffect(Unit) {
        val callback = object : MediaSession.Callback() {
            override fun onPlay() {
                viewModel.play()
            }

            override fun onPause() {
                viewModel.pause()
                danmakuPlayer.pause()
            }

            override fun onSeekTo(pos: Long) {
                if (!viewModel.isPrepared.value || viewModel.isLive || viewModel.totalDuration.value <= 0) return
                lastSeekTimestamp = System.currentTimeMillis()
                viewModel.seekTo(pos)
                if (latestDanmakuGate()) danmakuPlayer.seekTo(viewModel.currentProgress.value)
            }
            
            override fun onSkipToNext() = viewModel.switchToNextEpisode()

            override fun onSkipToPrevious() = viewModel.switchToPreviousEpisode()
        }
        mediaSession.setCallback(callback)
        onDispose {
            val stopIntent = Intent(context, PlayerForegroundService::class.java).apply {
                action = "STOP"
            }
            try {
                context.startService(stopIntent)
            } catch (e: Exception) {}
            
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(1001)
            mediaSession.isActive = false
            mediaSession.release()
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusListener)
        }
    }

    var mediaArt by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(playerData.cover) {
        mediaArt = null
        if (playerData.cover.isNotEmpty()) {
            try {
                val request = ImageRequest.Builder(context)
                    .data(playerData.cover.replace("http://", "https://"))
                    .size(512)
                    .build()
                val result = context.imageLoader.execute(request)
                if (result is SuccessResult) {
                    mediaArt = (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                }
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(isPlaying, isPrepared, playerData.title, totalDuration, mediaArt) {
        if (isPrepared) {
            val metadataBuilder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, playerData.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "Orbit")
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, playerData.title)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, "Orbit")
                .putString(MediaMetadata.METADATA_KEY_ALBUM, "Orbit")
                .putLong(MediaMetadata.METADATA_KEY_DURATION, totalDuration)
                
            mediaArt?.let { bitmap ->
                metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, bitmap)
                metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bitmap)
            }
            mediaSession.setMetadata(metadataBuilder.build())
            
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val channel = NotificationChannel("orbit_player", "播放控制", NotificationManager.IMPORTANCE_LOW)
                notificationManager.createNotificationChannel(channel)
            }
            val activityClass = context.findActivity()?.javaClass
            val pendingIntent = if (activityClass != null) {
                val intent = Intent(context, activityClass).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            } else null
            
            val builder = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                Notification.Builder(context, "orbit_player")
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context)
            }
            builder.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(playerData.title)
                .setContentText(if (isPlaying) "正在播放" else "已暂停")
                .setOngoing(isPlaying)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC).style = Notification.MediaStyle().setMediaSession(mediaSession.sessionToken)
            if (pendingIntent != null) {
                builder.setContentIntent(pendingIntent)
            }
            val intent = Intent(context, PlayerForegroundService::class.java).apply {
                putExtra("title", playerData.title)
                putExtra("isPlaying", isPlaying)
                putExtra("token", mediaSession.sessionToken)
            }
            if (SharedPreferencesUtil.getBoolean("player_background", false)) {
                try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            } else {
                notificationManager.notify(1001, builder.build())
            }
        }
    }

    LaunchedEffect(isPrepared, isPlaying, effectiveSpeed, interactionBlocked, interactionState.blocksEpisodes) {
        if (!isPrepared) return@LaunchedEffect
        suspend fun publishPlaybackState() {
            val sessionPosition = try { viewModel.player.currentPosition } catch (_: Exception) { viewModel.currentProgress.value }
            val spec = playerPlaybackStateSpec(
                positionMs = sessionPosition,
                isPlaying = isPlaying,
                speed = effectiveSpeed,
                canSeek = !interactionBlocked,
                canSkipEpisodes = !interactionState.blocksEpisodes
            )
            val playbackState = PlaybackState.Builder()
                .setActions(spec.actions)
                .setState(spec.state, spec.positionMs, spec.speed, SystemClock.elapsedRealtime())
                .build()
            mediaSession.setPlaybackState(playbackState)
        }
        publishPlaybackState()
        if (isPlaying) {
            while (isActive) {
                delay(1000)
                publishPlaybackState()
            }
        }
    }

    var surfaceHolder by remember { mutableStateOf<SurfaceHolder?>(null) }
    var textureSurface by remember { mutableStateOf<Surface?>(null) }
    val isTextureViewOk = remember { mutableIntStateOf(SharedPreferencesUtil.getInt("isTextureViewOk", 0)) }
    val showTextureDialog = remember { mutableStateOf(false) }
    val probeFailedThisSession = remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var scaleMode by remember { mutableStateOf(PlayerScaleMode.Standard) }
    var videoViewportSize by remember { mutableStateOf(IntSize.Zero) }

    val useTextureView = remember { SharedPreferencesUtil.getBoolean("player_texture_view", true) }
    val effectiveUseTexture = useTextureView && isTextureViewOk.intValue != -1

    // Prefs 已记录 TextureView 不可用 → 弹 dialog（允许 retry）
    LaunchedEffect(Unit) {
        if (useTextureView && isTextureViewOk.intValue == -1) {
            showTextureDialog.value = true
        }
    }

    LaunchedEffect(interactionCounter, isPlaying, dragProgress >= 0f, isForeground) {
        if (interactionCounter > 0 || !isPlaying || dragProgress >= 0f) showControls = true
        if (isPlaying && dragProgress < 0f && isForeground) {
            delay(3.seconds)
            showControls = false
        }
    }

    LaunchedEffect(runDanmaku, showDanmaku, foregroundVideo, danmakuReady, bufferingRevision, danmakuSeekRevision) {
        if (showDanmaku && foregroundVideo) danmakuPlayer.show() else danmakuPlayer.hide()
        if (latestDanmakuGate()) {
            danmakuPlayer.setSpeed(viewModel.effectiveSpeed.value)
            val position = viewModel.readPosition()
            if (!danmakuStarted) {
                danmakuPlayer.start(position)
                danmakuStarted = true
            } else {
                val diff = kotlin.math.abs(danmakuPlayer.getCurrentTime() - position)
                if (diff > 1500L) {
                    danmakuPlayer.seekTo(position)
                    lastDanmakuSyncTimestamp = System.currentTimeMillis()
                }
                danmakuPlayer.resume()
            }
        } else {
            danmakuPlayer.pause()
        }
    }

    LaunchedEffect(isPlaying, isPrepared, isForeground, showControls, isAudioPlayer, subtitles, runDanmaku, effectiveSpeed) {
        if (isPrepared && isForeground && (showControls || isAudioPlayer || subtitles.isNotEmpty() || runDanmaku)) {
            do {
                val position = viewModel.readPosition()
                viewModel.recordLocalProgress(position)
                if (showControls || isAudioPlayer) currentProgress = position
                if (subtitles.isNotEmpty()) viewModel.updateCurrentSubtitle(position)
                val now = System.currentTimeMillis()
                if (latestDanmakuGate() && !isLive &&
                    now - lastSeekTimestamp > 1500L &&
                    now - lastSpeedChangeTimestamp > 1500L &&
                    now - lastDanmakuSyncTimestamp > 3000L
                ) {
                    val diff = kotlin.math.abs(danmakuPlayer.getCurrentTime() - position)
                    val syncThreshold = (1800L * effectiveSpeed).toLong().coerceAtLeast(1800L)
                    if (diff > syncThreshold) {
                        danmakuPlayer.seekTo(position)
                        lastDanmakuSyncTimestamp = now
                    }
                }
                if (isPlaying) delay(250.milliseconds)
            } while (isActive && isPlaying)
        }
    }

    LaunchedEffect(vmCurrentProgress, isForeground) {
        if (isPrepared && !isPlaying && isForeground) {
            currentProgress = vmCurrentProgress
            viewModel.updateCurrentSubtitle(currentProgress)
        }
    }

    LaunchedEffect(isLoading) {
        if (isLoading) viewModel.startBufferSpeedLoop()
    }
    LaunchedEffect(interactionBlocked) {
        if (interactionBlocked) {
            showSubtitleDialog = false
            showMoreDialog = false
            showEpisodeDialog = false
            showVolumeScreen = false
            seekSession = null
            dragProgress = -1f
            viewModel.setLongPressSpeedUp(false)
        }
    }

    var lastLoadId by remember { mutableStateOf<Pair<Any?, Boolean>?>(null) }
    var mediaLoadGeneration by remember { mutableLongStateOf(0L) }
    val currentVideoKey = when {
        playerData.type == PlayerData.TYPE_VIDEO -> interactionRequest?.let { it.epoch to it.revision }
        isLive -> playerData.aid
        isLocal -> playerData.videoUrl
        else -> playerData.cid
    }

    LaunchedEffect(currentVideoKey, isAudioOnlyMode) {
        val generation = ++mediaLoadGeneration
        val request = if (playerData.type == PlayerData.TYPE_VIDEO) interactionRequest else null
        val playerData = request?.data ?: playerData
        fun currentLoad() = !isExiting && generation == mediaLoadGeneration &&
            (request == null || viewModel.interaction.accepts(request))
        val loadId = Pair(currentVideoKey, isAudioOnlyMode)
        if (isPrepared && lastLoadId == loadId) return@LaunchedEffect
        playerLoadCoordinator.cancel()
        val reloading = isPrepared && lastLoadId?.first == currentVideoKey
        if (reloading) viewModel.pendingSeekTo(viewModel.readPosition())
        dragProgress = -1f
        seekSession = null
        danmakuReady = false
        danmakuStarted = false
        danmakuPlayer.pause()
        danmakuPlayer.removeAllDanmakus(true)
        viewModel.setSubtitles(emptyArray())
        viewModel.setSubtitleLinks(emptyArray())
        viewModel.setCurrentSubtitleId(0)
        if (playerData.type == PlayerData.TYPE_VIDEO && request == null) return@LaunchedEffect
        viewModel.beginPlaybackPreparation()
        danmakuPlayer.setOnReadyListener { if (currentLoad()) danmakuReady = true }
        lastLoadId = loadId

        val danmakuTextScale = SharedPreferencesUtil.getFloat("player_danmaku_textsize", 1.0f) * 0.8f
        val resolvedLocalPath = if (isLocal) {
            val file = File(playerData.videoUrl)
            if (!file.exists()) {
                val alt1 = File(playerData.videoUrl.replace(" ", "+"))
                val alt2 = File(playerData.videoUrl.replace("+", " "))
                if (alt1.exists()) alt1.absolutePath
                else if (alt2.exists()) alt2.absolutePath
                else playerData.videoUrl
            } else playerData.videoUrl
        } else playerData.videoUrl
        val timedVideoDanmaku = !isAudioPlayer && !isLive
        val config = createDanmakuConfig().apply {
            val duplicateMergingEnabled = if (timedVideoDanmaku) {
                SharedPreferencesUtil.getBoolean("player_danmaku_mergeduplicate", false)
            } else {
                true
            }
            setDuplicateMerging(duplicateMergingEnabled)
            setSpecialDanmakuVisibility(SharedPreferencesUtil.getBoolean("player_danmaku_advanced_enable", true))
            if (timedVideoDanmaku) {
                val allowOverlap = SharedPreferencesUtil.getBoolean("player_danmaku_allowoverlap", true)
                if (!allowOverlap) {
                    preventOverlapping(mapOf(1 to true, 5 to true, 4 to true, 6 to true))
                }
                val maxLines = SharedPreferencesUtil.getInt("player_danmaku_maxline", 0)
                if (maxLines > 0) {
                    setMaximumLines(mapOf(1 to maxLines, 5 to maxLines, 4 to maxLines, 6 to maxLines))
                }
            }
            setScaleTextSize(danmakuTextScale)
            setDanmakuTransparency(0.4f)
        }
        danmakuConfig = config
        danmakuPlayer.enableDrawingCache(false)

        try {
            if (!isLocal && !CookieManager.getCookie().contains("buvid3")) {
                CookiesApi.checkCookies()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            if (currentLoad()) {
                request?.let { viewModel.interaction.mediaFailed(it, "网络请求失败，请重试") }
                viewModel.setError("网络请求失败")
                viewModel.setLoading(false)
            }
            return@LaunchedEffect
        }

        playerLoadCoordinator.load(
            media = {
                val result = if (isLive || isLocal) {
                    playerData
                } else {
                    val isInteractive = requiresInteractivePlayback(playerData, interactionState.interactive, request?.token != null)
                    val media3Selected = !BuildConfig.HAS_IJK ||
                        SharedPreferencesUtil.getString("player_engine", "ijk") == "media3" || isInteractive
                    val requestDash = SharedPreferencesUtil.getBoolean("player_request_dash", false)
                    val guestDash = needsGuestDash(playerData)
                    val shouldUseDash = isAudioOnlyMode || isInteractive || guestDash || (media3Selected && requestDash)
                    if (playerData.type == PlayerData.TYPE_BANGUMI) {
                        PlayerApi.getBangumi(playerData, forceMp4 = !shouldUseDash)
                    } else if (shouldUseDash) {
                        PlayerApi.getVideoDash(playerData)
                    } else {
                        PlayerApi.getVideo(playerData)
                    }
                }
                if (!currentLoad()) return@load
                if (!isLive && !isLocal) viewModel.setData(result)

                if (!isLive) {
                    launch {
                        try {
                            val links = when {
                                isLocal -> viewModel.discoverLocalSubtitles(resolvedLocalPath)
                                request?.token != null -> request.metadata.subtitleLinks.toTypedArray()
                                else -> PlayerApi.getSubtitleLinks(playerData.aid, playerData.cid)
                            }
                            if (!currentLoad()) return@launch
                            viewModel.setSubtitleLinks(links)
                            if (links.isNotEmpty() && SharedPreferencesUtil.getBoolean("player_subtitle_default_show", false)) {
                                val link = links.firstOrNull { !it.isAI } ?: links.first()
                                val subs = viewModel.loadSubtitleFromPath(link.url)
                                if (!currentLoad()) return@launch
                                viewModel.setSubtitles(subs)
                                viewModel.setCurrentSubtitleId(link.id)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {}
                    }
                }

                if (result.videoUrl.isNotEmpty() || result.audioUrl.isNotEmpty()) {
                mediaPlayer.reset()
                val useAudioOnlySource = !isLocal && isAudioOnlyMode && result.audioUrl.isNotEmpty()
                if (useAudioOnlySource) {
                    // Media3 would otherwise merge the DASH video track back in, defeating
                    // background audio-only mode and continuing video decode off-screen.
                    mediaPlayer.setDashData(null, result.audioUrl, "")
                } else {
                    mediaPlayer.setDashData(result.dashData, result.videoUrl, result.audioUrl)
                }
                mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "enable-accurate-seek", 1)
                mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "allowed_extensions", "ALL")
                mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "protocol_whitelist", "file,http,https,tcp,tls,crypto")
                if (!isLocal) {
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "user_agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.6261.95 Safari/537.36")
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "headers", "Referer: https://www.bilibili.com")
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "reconnect", 1)
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "reconnect_at_eof", 1)
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "reconnect_streamed", 1)
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "reconnect_delay_max", 2)
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "dns_cache_clear", 1)
                }
                if (isLive) {
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_FORMAT, "live直播延时", 1)
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "packet-buffering", 0)
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "infbuf", 1)
                }
                if (BuildConfig.HAS_IJK) {
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "vn", if (useAudioOnlySource) 1 else 0)
                    val useMediaCodec = SharedPreferencesUtil.getBoolean("player_mediacodec", true)
                    if (!useAudioOnlySource && useMediaCodec) {
                        mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "mediacodec", 1)
                        mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "mediacodec-auto-rotate", 1)
                        mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "mediacodec-handle-resolution-change", 1)
                        mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "framedrop", 1)
                    } else if (!useAudioOnlySource) {
                        mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "mediacodec", 0)
                    }
                }
                if (useAudioOnlySource) {
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "max-buffer-size", 1024 * 1024)
                    mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "enable-accurate-seek", 0)
                }
                val rawPlayUrl = if (!isLocal && isAudioOnlyMode && result.audioUrl.isNotEmpty()) result.audioUrl else result.videoUrl
                val playUrl = if (isLocal) {
                    val file = File(rawPlayUrl)
                    if (!file.exists()) {
                        val alt1 = File(rawPlayUrl.replace(" ", "+"))
                        val alt2 = File(rawPlayUrl.replace("+", " "))
                        if (alt1.exists()) alt1.absolutePath
                        else if (alt2.exists()) alt2.absolutePath
                        else rawPlayUrl
                    } else rawPlayUrl
                } else rawPlayUrl
                mediaPlayer.dataSource = playUrl
                if (effectiveUseTexture) {
                    if (textureSurface != null) {
                        mediaPlayer.setSurface(textureSurface)
                    }
                } else {
                    if (surfaceHolder != null) {
                        mediaPlayer.setDisplay(surfaceHolder)
                    }
                }
                mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "loop",
                    if (!viewModel.interaction.state.value.interactive && SharedPreferencesUtil.getBoolean("player_loop", false)) 1 else 0)
                var hasPrepared = false
                var hasCompleted = false
                mediaPlayer.setOnPreparedListener {
                    if (hasPrepared || !currentLoad()) return@setOnPreparedListener
                    if (request != null && !viewModel.prepareInteractionMedia(request, reloading)) return@setOnPreparedListener
                    hasPrepared = true
                    volumeState.enforcePlaybackStartGuard()
                    danmakuReady = danmakuPlayer.isReady()
                    viewModel.onPrepared()
                }
                mediaPlayer.setOnCompletionListener {
                    if (!currentLoad() || !hasPrepared || hasCompleted &&
                        (viewModel.interaction.state.value.interactive || !viewModel.isPlaying.value)) return@setOnCompletionListener
                    hasCompleted = true
                    viewModel.onCompletion()
                }
                mediaPlayer.setOnVideoSizeChangedListener { _, width, height, _, _ ->
                    if (currentLoad()) viewModel.onVideoSizeChanged(width, height)
                }
                mediaPlayer.setOnErrorListener { _, what, extra ->
                    if (currentLoad()) {
                        request?.let { viewModel.interaction.mediaFailed(it, "播放器错误: $what，请重试") }
                        viewModel.onError(what, extra)
                        danmakuPlayer.pause()
                    }
                    true
                }
                mediaPlayer.setOnInfoListener { _, what, _ ->
                    if (currentLoad()) viewModel.onInfo(what, 0)
                    true
                }
                mediaPlayer.prepareAsync()
            } else {
                request?.let { viewModel.interaction.mediaFailed(it, "无法获取视频地址，请重试") }
                viewModel.setError("无法获取视频地址")
                viewModel.setLoading(false)
            }
            },
            danmaku = {
                when {
                    !isAudioPlayer && !isLive && !isLocal -> {
                        val segments = DanmakuApi.getVideoDanmakuSegments(playerData.aid, playerData.cid)
                        if (!currentLoad()) return@load
                        val parser = createProtobufParser().apply { setDanmakuSegments(segments) }
                        danmakuReady = false
                        danmakuStarted = false
                        danmakuPlayer.prepare(parser, config)
                    }
                    !isAudioPlayer && isLocal -> {
                        var xmlFile = VideoDownloadManager.localDanmakuFileFor(resolvedLocalPath)
                        if (xmlFile == null) {
                            VideoDownloadManager.ensureLocalDanmakuCache(
                                aid = playerData.aid,
                                cid = playerData.cid,
                                videoPath = resolvedLocalPath
                            )
                            xmlFile = VideoDownloadManager.localDanmakuFileFor(resolvedLocalPath)
                        }
                        if (!currentLoad()) return@load
                        val parser = if (xmlFile != null) {
                            createXmlParser().apply { load(xmlFile.inputStream()) }
                        } else {
                            createEmptyParser()
                        }
                        danmakuReady = false
                        danmakuStarted = false
                        danmakuPlayer.prepare(parser, config)
                    }
                    else -> {
                        danmakuReady = false
                        danmakuStarted = false
                        danmakuPlayer.prepare(createEmptyParser(), config)
                    }
                }
            },
            onMediaFailure = {
                if (currentLoad()) {
                    request?.let { request -> viewModel.interaction.mediaFailed(request, "网络请求失败，请重试") }
                    viewModel.setError("网络请求失败")
                    viewModel.setLoading(false)
                }
            },
            onDanmakuFailure = {
                if (currentLoad()) {
                    danmakuReady = false
                    danmakuStarted = false
                    danmakuPlayer.prepare(createEmptyParser(), config)
                }
            }
        )
    }

    // Live danmaku WebSocket connection
    LaunchedEffect(playerData.aid) { liveDanmuHostIndex = 0 }
    LaunchedEffect(runDanmaku) {
        if (runDanmaku && liveReconnectNeeded) {
            liveReconnectNeeded = false
            liveReconnectTrigger++
        }
    }
    LaunchedEffect(isLive, isPrepared, runDanmaku, liveReconnectTrigger, playerData.aid) {
        if (isLive && isPrepared && runDanmaku) {
            try {
                val danmuInfo = LiveApi.getDanmuInfo(playerData.aid)
                val host = danmuInfo?.host_list?.getOrNull(liveDanmuHostIndex)
                val token = danmuInfo?.token
                if (host != null && token != null) {
                    val url = "wss://${host.host}:${host.wss_port}/sub"
                    val buvid = CookieManager.getCookie().split("; ")
                        .find { it.startsWith("buvid3=") }?.substringAfter("=") ?: ""
                    val mid = CookieManager.getMid()
                    val showDanmakuSender = SharedPreferencesUtil.getBoolean("player_danmaku_showsender", true)
                    val liveDanmakuDensityScale = context.resources.displayMetrics.density - 0.6f

                    val callback = object : PlayerCallback {
                        private fun publish(items: List<LiveDanmakuItem>) {
                            if (isExiting || !latestDanmakuGate()) return
                            val config = danmakuConfig ?: return
                            val currentTime = danmakuPlayer.getCurrentTime()
                            val itemTime = if (currentTime > 0) currentTime + 100 else 100
                            val renderedItems = items.mapNotNull { item ->
                                try {
                                    val rendered = createDanmaku(config, item.type) ?: return@mapNotNull null
                                    val displayText = if (!showDanmakuSender && item.senderName.isNotEmpty()) {
                                        item.text.removePrefix("${item.senderName}：")
                                    } else item.text
                                    rendered.text = displayText
                                    rendered.padding = 5
                                    rendered.priority = 1
                                    rendered.textColor = item.color
                                    rendered.textSize = item.textSize * liveDanmakuDensityScale
                                    rendered.time = itemTime
                                    rendered.isLive = true
                                    if (item.borderColor != 0) rendered.borderColor = item.borderColor
                                    if (item.id.isNotEmpty()) rendered.userHash = item.id
                                    if (item.singleEmote != null) rendered.obj = item.singleEmote
                                    else if (item.emotes != null) rendered.obj = item.emotes
                                    rendered
                                } catch (_: Exception) {
                                    null
                                }
                            }
                            if (renderedItems.isNotEmpty()) danmakuPlayer.addDanmakuBatch(renderedItems)
                        }

                        override fun addDanmaku(text: String, color: Int, textSize: Int, type: Int, borderColor: Int, senderName: String, emotes: Map<String, EmoteInline>?, singleEmote: EmoteInline?, id: String) {
                            publish(listOf(LiveDanmakuItem(
                                text, color, textSize, type, borderColor, senderName,
                                emotes?.mapValues { (_, emote) -> LiveDanmakuEmote(emote.url, emote.width, emote.height) },
                                singleEmote?.let { LiveDanmakuEmote(it.url, it.width, it.height) }, id,
                            )))
                        }

                        override fun addDanmakuBatch(items: List<LiveDanmakuItem>) {
                            publish(items)
                        }

                        override var onlineNumber: String = ""
                        override fun updateTitle(title: String) {}
                    }

                    val listener = PlayerDanmuClientListener(
                        roomId = playerData.aid,
                        uid = mid,
                        buvid = buvid,
                        key = token,
                        callback = callback,
                        onReconnectRequest = { delayMillis ->
                            liveReconnectNeeded = false
                            scope.launch {
                                delay(delayMillis)
                                if (latestDanmakuGate()) {
                                    val hostCount = danmuInfo.host_list?.size ?: 0
                                    if (hostCount > 1) liveDanmuHostIndex = (liveDanmuHostIndex + 1) % hostCount
                                    liveReconnectTrigger++
                                } else {
                                    liveReconnectNeeded = true
                                }
                            }
                        },
                        onAuthenticated = { liveDanmuHostIndex = 0 },
                        advancedEnabled = SharedPreferencesUtil.getBoolean("player_danmaku_advanced_enable", true),
                    )

                    val request = Request.Builder()
                        .url(url)
                        .header("Cookie", CookieManager.getCookie())
                        .header("Origin", "https://live.bilibili.com")
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.6261.95 Safari/537.36")
                        .build()
                    liveClientListener?.close()
                    liveClientListener = listener
                    liveWebSocket?.cancel()
                    liveReconnectNeeded = false
                    liveWebSocket = HttpClient.client.newWebSocket(request, listener)
                    Log.d("BiliApi", "PlayerScreen danmaku WS connecting to $url, uid=$mid, roomid=${playerData.aid}")
                }
            } catch (_: Exception) {}
            finally {
                liveClientListener?.close()
                liveWebSocket?.cancel()
                liveClientListener = null
                liveWebSocket = null
            }
        }
    }

    LaunchedEffect(effectiveSpeed, danmakuReady) {
        lastSpeedChangeTimestamp = System.currentTimeMillis()
        if (danmakuReady) {
            try { danmakuPlayer.setSpeed(effectiveSpeed) } catch (_: Exception) {}
        }
    }

    LaunchedEffect(foregroundVideo) {
        if (!foregroundVideo) {
            viewModel.setLongPressSpeedUp(false)
            seekSession = null
            dragProgress = -1f
        }
    }

    val view = LocalView.current
    DisposableEffect(view, foregroundVideo, isPrepared, isPlaying) {
        view.keepScreenOn = foregroundVideo && isPrepared && isPlaying
        onDispose { view.keepScreenOn = false }
    }

    var wasBackgroundAudioOnlyToggled by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.setLongPressSpeedUp(false)
            } else if (event == Lifecycle.Event.ON_STOP) {
                isForeground = false
                view.keepScreenOn = false
                viewModel.setLongPressSpeedUp(false)
                danmakuPlayer.pause()
                seekSession = null
                dragProgress = -1f
                val activity = context.findActivity()
                val activityLifecycle = (activity as? LifecycleOwner)?.lifecycle
                val goingBackground = activity != null && !activity.isFinishing &&
                    activityLifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == false
                viewModel.setForeground(false)
                val backgroundAllowed = !viewModel.interaction.state.value.interactive && !isExiting && goingBackground &&
                    SharedPreferencesUtil.getBoolean("player_background", false)
                viewModel.setPlaybackAllowed(backgroundAllowed)
                if (backgroundAllowed) {
                    val audioOnly = SharedPreferencesUtil.getBoolean("player_background_audio_only", false)
                    if (audioOnly && !viewModel.isLive && !isAudioOnlyMode && latestPlayerData.audioUrl != "audio") {
                        viewModel.pendingSeekTo(viewModel.savePosition())
                        isAudioOnlyMode = true
                        wasBackgroundAudioOnlyToggled = true
                    } else {
                        mediaPlayer.setSurface(null)
                    }
                } else if (viewModel.isPlaying.value) {
                    viewModel.pause()
                }
            } else if (event == Lifecycle.Event.ON_START) {
                isForeground = true
                viewModel.setForeground(true)
                viewModel.setPlaybackAllowed(true)
                if (wasBackgroundAudioOnlyToggled) {
                    viewModel.pendingSeekTo(viewModel.savePosition())
                    isAudioOnlyMode = false
                    wasBackgroundAudioOnlyToggled = false
                } else {
                    if (effectiveUseTexture) {
                        if (textureSurface != null) mediaPlayer.setSurface(textureSurface)
                    } else {
                        if (surfaceHolder != null) mediaPlayer.setDisplay(surfaceHolder)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            isExiting = true
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    
    DisposableEffect(Unit) {
        onDispose {
            isExiting = true
            mediaLoadGeneration++
            playerLoadCoordinator.cancel()
            viewModel.interaction.close(viewModel.savePosition())
            viewModel.setLongPressSpeedUp(false)
            view.keepScreenOn = false

            val currentPosMs = viewModel.savePosition()
            if (playerData.type == PlayerData.TYPE_LOCAL) {
                com.qx.orbit.bili.util.LocalPlaybackHistoryStore.saveProgress(
                    cid = playerData.cid,
                    localUri = playerData.videoUrl,
                    progressMs = currentPosMs,
                    durationMs = totalDuration,
                    force = true,
                )
            } else if (!isLive) {
                val currentPosSeconds = currentPosMs / 1000
                onDisposeAction(playerData.epid, currentPosSeconds)
            }

            liveClientListener?.close()
            liveClientListener = null
            liveWebSocket?.cancel()
            liveWebSocket = null

            try {
                mediaPlayer.setSurface(null)
                mediaPlayer.setDisplay(null)
                textureSurface?.release()
                textureSurface = null
                surfaceHolder = null
            } catch (_: Exception) {}

            try {
                danmakuPlayer.pause()
                danmakuPlayer.enableDrawingCache(false)
                danmakuPlayer.removeAllDanmakus(true)
                danmakuPlayer.release()
            } catch (_: Exception) {}

            viewModel.release()
            mediaArt = null
        }
    }

    if (isAudioPlayer) {
        AudioPlayerScreen(
            viewModel = viewModel,
            playerData = playerData,
            mediaPlayer = mediaPlayer,
            audioManager = audioManager,
            isPlaying = isPlaying,
            currentProgressProvider = currentProgressProvider,
            totalDuration = totalDuration,
            currentSubtitleId = currentSubtitleId,
            playbackSpeed = playbackSpeed,
            subtitleLinks = subtitleLinks,
            onBack = { isExiting = true; onBack() }
        )
        return
    }

    // Cumulative angle for smooth clockwise-only animation (avoids 270°→0° going backwards)
    val animatedRotation by animateFloatAsState(
        targetValue = cumulativeRotation,
        animationSpec = tween(durationMillis = 300, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "rotation"
    )
    val scaleModeMultiplier by animateFloatAsState(
        targetValue = calculatePlayerScaleMultiplier(
            viewSize = videoViewportSize,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            scaleMode = scaleMode
        ),
        animationSpec = tween(durationMillis = 250),
        label = "threeStageScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemGestureExclusion()
            .layout { measurable, constraints ->
                val isRotatedLayout = isSoftRotate && ((cumulativeRotation.toInt() % 180) != 0)
                val placeable = if (isRotatedLayout) {
                    measurable.measure(Constraints.fixed(constraints.maxHeight, constraints.maxWidth))
                } else {
                    measurable.measure(constraints)
                }
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(
                        (constraints.maxWidth - placeable.width) / 2,
                        (constraints.maxHeight - placeable.height) / 2
                    )
                }
            }
            .graphicsLayer {
                rotationZ = if (isSoftRotate) animatedRotation else 0f
            }
            .background(Color.Black)
            .onGloballyPositioned { playerCoordinates = it }
            .then(if (interactionBlocked) Modifier else Modifier.playerGestures(
                PlayerGestureCallbacks(
                    zoomEnabled = SharedPreferencesUtil.getBoolean("player_scale", true),
                    oneFingerZoomEnabled = SharedPreferencesUtil.getBoolean("player_one_finger_zoom", false),
                    canPan = scale > 1.05f && !showControls,
                    canSeek = isPrepared && !isLive && totalDuration > 0L && scale <= 1.05f,
                    canLongPress = foregroundVideo && isPrepared && isPlaying && !showControls && !isLive &&
                        scale <= 1.05f && SharedPreferencesUtil.getBoolean("player_longclick", true),
                    onTap = {
                        if (showControls) showControls = false else interactionCounter++
                    },
                    onDoubleTap = {
                        if (scale > 1f || offsetX != 0f || offsetY != 0f) {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            viewModel.togglePlayPause()
                        }
                        interactionCounter++
                    },
                    onLongPress = { enabled ->
                        viewModel.setLongPressSpeedUp(enabled && System.currentTimeMillis() - backPressedTime > 1000L)
                    },
                    onTransform = { pan, zoom ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        val allowMove = zoom == 1f || SharedPreferencesUtil.getBoolean("player_doublemove", true)
                        val maxX = videoViewportSize.width * (scale - 1f) / 2f
                        val maxY = videoViewportSize.height * (scale - 1f) / 2f
                        offsetX = (offsetX + if (allowMove) pan.x else 0f).coerceIn(-maxX, maxX)
                        offsetY = (offsetY + if (allowMove) pan.y else 0f).coerceIn(-maxY, maxY)
                    },
                    onSeekStart = {
                        val root = playerCoordinates
                        val bar = seekBarCoordinates
                        val rootWidth = root?.size?.width?.toFloat() ?: (200f * density)
                        val rootHeight = root?.size?.height?.toFloat() ?: (200f * density)
                        val barWidth = if (bar?.isAttached == true && root?.isAttached == true) {
                            root.localBoundingBoxOf(bar, clipBounds = false).width
                        } else {
                            (120f * density).coerceAtMost(rootWidth * 0.7f)
                        }
                        val position = viewModel.readPosition().coerceIn(0L, totalDuration)
                        seekSession = DistanceSeekSession(totalDuration, position, barWidth).also {
                            seekPreview = it.preview
                        }
                        dragProgress = position.toFloat() / totalDuration
                        danmakuPlayer.pause()
                        interactionCounter++
                    },
                    onSeekDrag = { dx, position ->
                        val root = playerCoordinates
                        val bar = seekBarCoordinates
                        val distance: Float
                        if (bar?.isAttached == true && root?.isAttached == true) {
                            val bounds = root.localBoundingBoxOf(bar, clipBounds = false)
                            val distanceX = max(0f, max(bounds.left - position.x, position.x - bounds.right))
                            val distanceY = max(0f, max(bounds.top - position.y, position.y - bounds.bottom))
                            distance = sqrt(distanceX * distanceX + distanceY * distanceY) / density
                        } else {
                            val rootWidth = root?.size?.width?.toFloat() ?: (200f * density)
                            val rootHeight = root?.size?.height?.toFloat() ?: (200f * density)
                            val barHalfWidth = (60f * density)
                            val barBottomY = rootHeight - (24f * density)
                            val barTopY = barBottomY - (6f * density)
                            val barLeft = (rootWidth / 2f) - barHalfWidth
                            val barRight = (rootWidth / 2f) + barHalfWidth
                            val distanceX = max(0f, max(barLeft - position.x, position.x - barRight))
                            val distanceY = max(0f, max(barTopY - position.y, position.y - barBottomY))
                            distance = sqrt(distanceX * distanceX + distanceY * distanceY) / density
                        }
                        seekSession?.let { session ->
                            val target = session.drag(dx, distance)
                            dragProgress = (target.toFloat() / totalDuration).coerceIn(0f, 1f)
                            seekPreview = session.preview
                        }
                    },
                    onSeekEnd = { commit ->
                        if (commit && isPrepared && !isLive && totalDuration > 0) {
                            seekSession?.let {
                                lastSeekTimestamp = System.currentTimeMillis()
                                currentProgress = it.targetMs
                                viewModel.seekTo(it.targetMs)
                            }
                        }
                        seekSession = null
                        dragProgress = -1f
                        danmakuSeekRevision++
                        interactionCounter++
                    }
                )
            ))
            .onRotaryScrollEvent {
                if (interactionBlocked) {
                    false
                } else if (rotaryVolumeEnabled) {
                    val delta = -it.verticalScrollPixels * ROTARY_VOLUME_INPUT_SCALE
                    if (delta != 0f) {
                        volumeState.adjustByDelta(delta)
                        interactionCounter++
                        true
                    } else {
                        false
                    }
                } else if (isPrepared && !isLive && totalDuration > 0L && dragProgress < 0f) {
                    viewModel.seekBy(it.verticalScrollPixels * 100)?.let { target ->
                        lastSeekTimestamp = System.currentTimeMillis()
                        currentProgress = target
                        if (latestDanmakuGate()) danmakuPlayer.seekTo(target)
                        interactionCounter++
                    }
                    true
                } else {
                    false
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { videoViewportSize = it }
                .graphicsLayer(
                    scaleX = scale * scaleModeMultiplier,
                    scaleY = scale * scaleModeMultiplier,
                    translationX = offsetX,
                    translationY = offsetY
                ),
            contentAlignment = Alignment.Center
        ) {
            // Video Surface - fit within round screen safe area by default
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (useTextureView && isTextureViewOk.intValue == 0) {
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                TextureViewProbe.probe(this) { ok ->
                                    SharedPreferencesUtil.putInt("isTextureViewOk", if (ok) 1 else -1)
                                    isTextureViewOk.intValue = if (ok) 1 else -1
                                    if (!ok) {
                                        probeFailedThisSession.value = true
                                        showTextureDialog.value = true
                                    }
                                }
                            }
                        },
                        modifier = Modifier.size(1.dp)
                    )
                }

                key(useTextureView, isTextureViewOk.intValue) {
                AndroidView(
                    factory = { ctx ->
                        if (effectiveUseTexture) {
                            TextureView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT
                                ).apply {
                                    gravity = Gravity.CENTER
                                }
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                                        textureSurface?.release()
                                        val s = Surface(surface)
                                        textureSurface = s
                                        mediaPlayer.setSurface(s)
                                    }

                                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
                                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                        mediaPlayer.setSurface(null)
                                        textureSurface?.release()
                                        textureSurface = null
                                        return true
                                    }

                                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                                }
                            }
                        } else {
                            SurfaceView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT
                                ).apply {
                                    gravity = Gravity.CENTER
                                }
                                holder.addCallback(object : SurfaceHolder.Callback {
                                    override fun surfaceCreated(h: SurfaceHolder) {
                                        surfaceHolder = h
                                        mediaPlayer.setDisplay(h)
                                    }
                                    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, height: Int) {}
                                    override fun surfaceDestroyed(h: SurfaceHolder) {
                                        surfaceHolder = null
                                        mediaPlayer.setDisplay(null)
                                    }
                                })
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .aspectRatio(
                            ratio = if (videoWidth > 0 && videoHeight > 0) videoWidth / videoHeight else 16f / 9f,
                            matchHeightConstraintsFirst = videoHeight > videoWidth
                        ),
                    onRelease = {
                        try {
                            mediaPlayer.setSurface(null)
                            mediaPlayer.setDisplay(null)
                        } catch (_: Exception) {}
                    }
                )
                }
            }
        }

        // DanmakuView outside scaling container to prevent scaling with video
        AndroidView(
            factory = { danmakuPlayer.view },
            modifier = if (isRound) { Modifier.fillMaxSize().padding(vertical = 16.dp) } else { Modifier.fillMaxSize() },
            onRelease = {
                try {
                    danmakuPlayer.enableDrawingCache(false)
                    danmakuPlayer.removeAllDanmakus(true)
                } catch (_: Exception) {}
            }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                }
        )

        PlayerLoadingOverlay(
            viewModel = viewModel,
            modifier = Modifier.align(Alignment.Center)
        )

        if (isLongPressSpeedUp) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.FastForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "倍速播放中",
                    color = Color.White,
                    fontSize = 11.sp
                )
            }
        }

        PlayerSubtitleOverlay(
            viewModel = viewModel,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        errorMessage?.let {
            Text(
                text = it,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        PlayerVolumeOverlay(
            state = volumeState,
            modifier = Modifier.align(Alignment.Center)
        )

        AnimatedVisibility(
            visible = showControls && !interactionBlocked,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
            ) {
                Text(
                    text = playerData.title,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp)
                        .padding(horizontal = 36.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            val currentTime = System.currentTimeMillis()
                            if (currentTime - lastTitleClickTime < 2000) {
                                isExiting = true
                                onBack()
                            } else {
                                lastTitleClickTime = currentTime
                                RoundToast.show(context, "再次点击退出播放")
                            }
                        }
                        .basicMarquee()
                )
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                ) {
                    val renderCustomButton = @Composable { action: Int, modifier: Modifier ->
                        when (action) {
                            PLAYER_ACTION_DANMAKU -> {
                                IconButton(
                                    onClick = { showDanmaku = !showDanmaku },
                                    modifier = modifier.size(36.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(if (showDanmaku) R.drawable.ic_danmaku_inline_switch_v2_on else R.drawable.ic_danmaku_inline_switch_v2_off),
                                        contentDescription = "Toggle Danmaku",
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                            PLAYER_ACTION_SPEED -> {
                                if (!isLive) {
                                    IconButton(
                                        onClick = {
                                            val newSpeed = when (playbackSpeed) {
                                                1.0f -> 1.5f
                                                1.5f -> 2.0f
                                                2.0f -> 0.5f
                                                else -> 1.0f
                                            }
                                            viewModel.setSpeed(newSpeed)
                                        },
                                        modifier = modifier.size(36.dp)
                                    ) {
                                        val iconRes = when (playbackSpeed) {
                                            0.5f -> R.drawable.speed_0_5x
                                            1.5f -> R.drawable.speed_1_5x
                                            2.0f -> R.drawable.speed_2x
                                            else -> R.drawable.speed_1x
                                        }
                                        Icon(
                                            painter = painterResource(iconRes),
                                            contentDescription = "Playback Speed",
                                            tint = Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                            PLAYER_ACTION_VOLUME -> {
                                IconButton(
                                    onClick = { showVolumeScreen = true },
                                    modifier = modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Default.VolumeUp,
                                        contentDescription = "Volume",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            PLAYER_ACTION_SUBTITLE -> {
                                IconButton(
                                    onClick = { showSubtitleDialog = true },
                                    modifier = modifier.size(36.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_subtitle_setting),
                                        contentDescription = "Subtitle Settings",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            PLAYER_ACTION_ROTATE -> {
                                IconButton(
                                    onClick = {
                                        if (isSoftRotate) {
                                            val currentNorm = ((cumulativeRotation.toInt() % 360) + 360) % 360
                                            val currentIndex = enabledRotateSteps.indexOf(currentNorm)
                                            val nextTargetAngle = if (currentIndex != -1) {
                                                enabledRotateSteps[(currentIndex + 1) % enabledRotateSteps.size]
                                            } else {
                                                enabledRotateSteps.firstOrNull { it > currentNorm } ?: enabledRotateSteps.first()
                                            }
                                            var diff = nextTargetAngle - (currentNorm % 360)
                                            if (diff <= 0) diff += 360
                                            cumulativeRotation += diff
                                            softRotateDegrees = ((cumulativeRotation % 360f) + 360f) % 360f
                                            SharedPreferencesUtil.putFloat("player_softrotate_deg", softRotateDegrees)
                                        } else {
                                            val activity = context.findActivity()
                                            val currentIndex = enabledRotateSteps.indexOf(currentSystemAngle)
                                            val nextTargetAngle = if (currentIndex != -1) {
                                                enabledRotateSteps[(currentIndex + 1) % enabledRotateSteps.size]
                                            } else {
                                                enabledRotateSteps.firstOrNull { it > currentSystemAngle } ?: enabledRotateSteps.first()
                                            }
                                            currentSystemAngle = nextTargetAngle
                                            activity?.requestedOrientation =
                                                requestedOrientationForAngle(nextTargetAngle)
                                        }
                                        interactionCounter++
                                    },
                                    modifier = modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ScreenRotation,
                                        contentDescription = "Rotate Screen",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            PLAYER_ACTION_SCALE -> {
                                val scaleAction = scaleMode.toggleAction()
                                IconButton(
                                    onClick = {
                                        scaleMode = scaleMode.next()
                                        scale = 1f
                                        offsetX = 0f
                                        offsetY = 0f
                                        interactionCounter++
                                    },
                                    modifier = modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = scaleAction.icon,
                                        contentDescription = scaleAction.contentDescription,
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (leftTopBtnAction != 0 || leftBottomBtnAction != 0) {
                        Column(
                            modifier = Modifier.align(Alignment.CenterStart).offset(x = (-16).dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (leftTopBtnAction != 0) renderCustomButton(leftTopBtnAction, Modifier)
                            if (leftBottomBtnAction != 0) renderCustomButton(leftBottomBtnAction, Modifier)
                        }
                    }

                    IconButton(
                        onClick = {
                            viewModel.togglePlayPause()
                        },
                        modifier = Modifier.align(Alignment.Center).size(48.dp)
                    ) {
                        Icon(
                            imageVector = (if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow),
                            contentDescription = "Play/Pause",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(42.dp)
                        )
                    }

                    if (rightTopBtnAction != 0 || rightBottomBtnAction != 0) {
                        Column(
                            modifier = Modifier.align(Alignment.CenterEnd).offset(x = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (rightTopBtnAction != 0) renderCustomButton(rightTopBtnAction, Modifier)
                            if (rightBottomBtnAction != 0) renderCustomButton(rightBottomBtnAction, Modifier)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = (showControls || dragProgress >= 0f) && !interactionBlocked,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            PlayerBottomProgressBar(
                isLive = isLive,
                timeStamp = playerData.timeStamp,
                dragProgress = dragProgress,
                totalDuration = totalDuration,
                currentProgressProvider = currentProgressProvider,
                viewModel = viewModel,
                onPositioned = { seekBarCoordinates = it },
                modifier = Modifier
            )
        }

        AnimatedVisibility(
            visible = dragProgress >= 0f && !isLive && totalDuration > 0L,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            // The last valid preview remains visible while this overlay fades out.
            val targetMs = seekPreview.targetMs
            val deltaSec = seekPreview.deltaMs / 1000
            val deltaText = if (deltaSec >= 0) "+${deltaSec}s" else "${deltaSec}s"

            Box(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${formatPlayerTime(targetMs)} / ${formatPlayerTime(totalDuration)}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = deltaText,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        
        if (!interactionList) {
            Box(
                modifier = Modifier.fillMaxSize().graphicsLayer(
                    scaleX = scale * scaleModeMultiplier,
                    scaleY = scale * scaleModeMultiplier,
                    translationX = offsetX,
                    translationY = offsetY
                ),
                contentAlignment = Alignment.Center
            ) {
                InteractionChoiceAnchors(
                    state = interactionState,
                    onChoose = { index ->
                        interactionState.session.question?.let { question ->
                            viewModel.chooseInteraction(question.index, index, interactionState.session.visitId, interactionState.session.generation)
                        }
                    },
                    modifier = Modifier.size(
                        (interactionContentSize(videoViewportSize.width.toFloat(), videoViewportSize.height.toFloat(), videoWidth, videoHeight).width / density).dp,
                        (interactionContentSize(videoViewportSize.width.toFloat(), videoViewportSize.height.toFloat(), videoWidth, videoHeight).height / density).dp
                    )
                )
            }
        }
        InteractionChoiceOverlay(
            coordinator = viewModel.interaction,
            showList = interactionList,
            onShowList = { interactionList = it },
            onChoose = { index ->
                interactionState.session.question?.let { question ->
                    viewModel.chooseInteraction(question.index, index, interactionState.session.visitId, interactionState.session.generation)
                }
            },
            onRetry = { viewModel.interaction.retry() },
            onRestart = { viewModel.interaction.restart() }
        )

        Dialog(
            visible = showVolumeScreen && !interactionBlocked,
            onDismissRequest = { showVolumeScreen = false }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            if (dragAmount > 0) {
                                audioManager.adjustStreamVolume(
                                    AudioManager.STREAM_MUSIC,
                                    AudioManager.ADJUST_LOWER,
                                    0
                                )
                            } else if (dragAmount < 0) {
                                audioManager.adjustStreamVolume(
                                    AudioManager.STREAM_MUSIC,
                                    AudioManager.ADJUST_RAISE,
                                    0
                                )
                            }
                        }
                    }
            ) {
                VolumeScreen(
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // TextureView 兼容性提示 dialog
        if (showTextureDialog.value && isTextureViewOk.intValue != 1) {
            val canRetry = !probeFailedThisSession.value
            WysAlertDialog(
                show = true,
                onDismissRequest = { showTextureDialog.value = false },
                title = "渲染引擎提示",
                content = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("您的设备不支持 TextureView，建议切换到 SurfaceView")
                        if (canRetry) {
                            Spacer(modifier = Modifier.height(8.dp))
                            androidx.wear.compose.material3.Button(onClick = {
                                showTextureDialog.value = false
                                probeFailedThisSession.value = false
                                isTextureViewOk.intValue = 0
                                SharedPreferencesUtil.putInt("isTextureViewOk", 0)
                            }) { Text("重试检测") }
                        }
                    }
                },
                onConfirm = {
                    SharedPreferencesUtil.putBoolean("player_texture_view", false)
                    showTextureDialog.value = false
                }
            )
        }

        Dialog(
            visible = showSubtitleDialog,
            onDismissRequest = { showSubtitleDialog = false }
        ) {
            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val isRound = LocalScreenRound.current

                TransformingLazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                    item {
                        ListHeader {
                            Text(text = "选择字幕", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    
                    item {
                        val isSelected = currentSubtitleId == 0L
                        Button(
                            onClick = {
                                viewModel.setSubtitles(emptyArray())
                                viewModel.setCurrentSubtitleId(0L)
                                showSubtitleDialog = false
                            },
                            colors = if (isSelected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                            icon = {
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                }
                            },
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                        ) {
                            Text(text = "关闭字幕")
                        }
                    }

                    itemsIndexed(subtitleLinks.toList()) { _, link ->
                        val isSelected = currentSubtitleId == link.id
                        Button(
                            onClick = {
                                if (link.url.isEmpty()) return@Button
                                val subtitleGeneration = mediaLoadGeneration
                                scope.launch {
                                    try {
                                        val subs = if (link.url.startsWith("/") && !link.url.startsWith("//")) {
                                            viewModel.loadSubtitleFromPath(link.url)
                                        } else {
                                            PlayerApi.getSubtitle(link.url)
                                        }
                                        if (subtitleGeneration != mediaLoadGeneration) return@launch
                                        viewModel.setSubtitles(subs)
                                        viewModel.setCurrentSubtitleId(link.id)
                                    } catch (e: Exception) {
                                        android.widget.Toast.makeText(context, "加载字幕失败: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                    showSubtitleDialog = false
                                }
                            },
                            colors = if (isSelected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                            icon = {
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                }
                            },
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                        ) {
                            Text(text = link.lang)
                        }
                    }
                    item { Spacer(modifier = Modifier.height(32.dp)) }
                }
            }

        Dialog(
            visible = showMoreDialog,
            onDismissRequest = { showMoreDialog = false }
        ) {
            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val isRound = LocalScreenRound.current

            TransformingLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item { Spacer(modifier = Modifier.height(16.dp)) }
                item {
                    ListHeader {
                        Text(text = "更多选项", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                // Episode selection
                if (playerData.cids.size > 1 && !interactionState.blocksEpisodes) {
                    item {
                        androidx.wear.compose.material3.Button(
                            onClick = {
                                showMoreDialog = false
                                showEpisodeDialog = true
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                        ) {
                            Text(text = "选集 (当前: P${playerData.currentPageIndex + 1})")
                        }
                    }
                }
                // Playback speed
                item {
                    androidx.wear.compose.material3.Button(
                        onClick = {
                            val newSpeed = when (playbackSpeed) {
                                1.0f -> 1.5f; 1.5f -> 2.0f; 2.0f -> 0.5f; else -> 1.0f
                            }
                            viewModel.setSpeed(newSpeed)
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                    ) {
                        Text(text = "倍速: ${playbackSpeed}x")
                    }
                }
                // Loop toggle
                item {
                    val isLooping = remember { mutableStateOf(SharedPreferencesUtil.getBoolean("player_loop", false)) }
                    androidx.wear.compose.material3.Button(
                        onClick = {
                            if (viewModel.interaction.state.value.blocksEpisodes) {
                                RoundToast.show(context, "互动视频不支持循环播放")
                                return@Button
                            }
                            isLooping.value = !isLooping.value
                            SharedPreferencesUtil.putBoolean("player_loop", isLooping.value)
                            mediaPlayer.setOption(OrbitPlayer.OPT_CATEGORY_PLAYER, "loop", if (isLooping.value) 1 else 0)
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                    ) {
                        Text(text = if (isLooping.value) "循环播放: 开" else "循环播放: 关")
                    }
                }
                item { Spacer(modifier = Modifier.height(32.dp)) }
            }
        }

        Dialog(
            visible = showEpisodeDialog,
            onDismissRequest = { showEpisodeDialog = false }
        ) {
            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val isRound = LocalScreenRound.current

            TransformingLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item { Spacer(modifier = Modifier.height(16.dp)) }
                item {
                    ListHeader {
                        Text(
                            text = "选集 (共${playerData.cids.size}集)",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                items(playerData.cids.size) { index ->
                    val isSelected = index == playerData.currentPageIndex
                    val pageName = playerData.pagenames.getOrNull(index).orEmpty().ifBlank { "分P${index + 1}" }
                    androidx.wear.compose.material3.Button(
                        onClick = {
                            viewModel.switchToEpisode(index)
                            showEpisodeDialog = false
                        },
                        colors = if (isSelected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                    ) {
                        Text(
                            text = "P${index + 1} $pageName",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(32.dp)) }
            }
        }
    }
}

private fun requestedOrientationForAngle(angle: Int): Int = when (angle) {
    90 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    180 -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
    270 -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
    else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
}

private enum class PlayerScaleMode {
    Standard,
    Expanded,
    Shrunk;

    fun next(): PlayerScaleMode = when (this) {
        Standard -> Expanded
        Expanded -> Shrunk
        Shrunk -> Standard
    }
}

private data class PlayerScaleToggleAction(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val contentDescription: String
)

private fun PlayerScaleMode.toggleAction(): PlayerScaleToggleAction = when (this) {
    PlayerScaleMode.Standard -> PlayerScaleToggleAction(
        icon = Icons.Filled.Fullscreen,
        contentDescription = "放大"
    )
    PlayerScaleMode.Expanded -> PlayerScaleToggleAction(
        icon = Icons.Filled.PanoramaFishEye,
        contentDescription = "缩小"
    )
    PlayerScaleMode.Shrunk -> PlayerScaleToggleAction(
        icon = Icons.Filled.FullscreenExit,
        contentDescription = "标准"
    )
}

private fun calculatePlayerScaleMultiplier(
    viewSize: IntSize,
    videoWidth: Float,
    videoHeight: Float,
    scaleMode: PlayerScaleMode
): Float {
    if (viewSize.width <= 0 || viewSize.height <= 0 || videoWidth <= 0f || videoHeight <= 0f) {
        return 1f
    }
    val viewWidth = viewSize.width.toFloat()
    val viewHeight = viewSize.height.toFloat()
    val viewAspect = viewWidth / viewHeight
    val videoAspect = videoWidth / videoHeight
    val contentWidth: Float
    val contentHeight: Float
    if (videoAspect > viewAspect) {
        contentWidth = viewWidth
        contentHeight = viewWidth / videoAspect
    } else {
        contentHeight = viewHeight
        contentWidth = viewHeight * videoAspect
    }
    return when (scaleMode) {
        PlayerScaleMode.Standard -> 1f
        PlayerScaleMode.Expanded -> max(
            viewWidth / contentWidth.coerceAtLeast(1f),
            viewHeight / contentHeight.coerceAtLeast(1f)
        )
        PlayerScaleMode.Shrunk -> {
            val diagonal = sqrt(contentWidth * contentWidth + contentHeight * contentHeight)
            if (diagonal > 0f) {
                (min(viewWidth, viewHeight) / diagonal).coerceAtMost(1f)
            } else {
                1f
            }
        }
    }
}

internal fun formatPlayerTime(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).coerceAtLeast(0L)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    else "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
}

@Composable
private fun PlayerLoadingOverlay(
    viewModel: PlayerViewModel,
    modifier: Modifier = Modifier
) {
    val isLoading by viewModel.isLoading.collectAsState()
    val bufferSpeed by viewModel.bufferSpeed.collectAsState()
    if (isLoading) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
            if (bufferSpeed.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = bufferSpeed,
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun PlayerSubtitleOverlay(
    viewModel: PlayerViewModel,
    modifier: Modifier = Modifier
) {
    val currentSubtitle by viewModel.currentSubtitle.collectAsState()
    currentSubtitle?.let { text ->
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = modifier
                .padding(bottom = 40.dp, start = 8.dp, end = 8.dp)
                .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PlayerBottomProgressBar(
    isLive: Boolean,
    timeStamp: Long,
    dragProgress: Float,
    totalDuration: Long,
    currentProgressProvider: () -> Long,
    viewModel: PlayerViewModel,
    onPositioned: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.padding(bottom = 16.dp)
    ) {
        if (isLive) {
            val liveElapsedSeconds by viewModel.liveElapsedSeconds.collectAsState()
            Text(
                text = if (timeStamp > 0) "直播 ${formatPlayerTime(liveElapsedSeconds * 1000)}"
                else "直播中",
                color = Color.White,
                fontSize = 12.sp
            )
        } else {
            val currentProgress = currentProgressProvider()
            val displayProgress = if (dragProgress >= 0f) dragProgress else (currentProgress.toFloat() / totalDuration.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val displayTimeMs = if (dragProgress >= 0f) (dragProgress * totalDuration).toLong() else currentProgress

            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(6.dp)
                    .onGloballyPositioned { onPositioned(it) }
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.3f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayProgress)
                        .fillMaxHeight()
                        .background(Color.White)
                )
            }
            Text(
                text = "${formatPlayerTime(displayTimeMs)} / ${formatPlayerTime(totalDuration)}",
                color = Color.White,
                fontSize = 12.sp
            )
        }
    }
}
