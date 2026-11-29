package com.qx.orbit.bili.presentation

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.Dialog
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.qx.orbit.bili.R
import com.qx.orbit.bili.data.api.PlayerApi
import com.qx.orbit.bili.data.api.ReplyApi
import com.qx.orbit.bili.data.api.UserInfoApi
import com.qx.orbit.bili.data.cache.VideoDetailCache
import com.qx.orbit.bili.data.cache.VideoPreview
import com.qx.orbit.bili.data.model.PlayerData
import com.qx.orbit.bili.data.model.Reply
import com.qx.orbit.bili.data.model.StringUtil
import com.qx.orbit.bili.data.model.VideoCard
import com.qx.orbit.bili.data.model.VideoInfo
import com.qx.orbit.bili.data.model.Collection
import com.qx.orbit.bili.presentation.theme.ActiveDynamicTheme
import com.qx.orbit.bili.presentation.theme.extractSeedColorFromBitmap
import com.qx.orbit.bili.presentation.theme.generateWearColorSchemeFromSeed
import com.qx.orbit.bili.presentation.ui.components.CopyContentButton
import com.qx.orbit.bili.presentation.ui.components.RecommendVideoCard
import com.qx.orbit.bili.presentation.ui.components.ReplyCard
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.rememberEntranceWindow
import com.qx.orbit.bili.presentation.ui.components.staggeredEntrance
import com.qx.orbit.bili.presentation.ui.components.UserAvatar
import com.qx.orbit.bili.presentation.ui.components.UserNameText
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.util.currentCachePageIndex
import com.qx.orbit.bili.presentation.util.navigateToVideoDetail
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.presentation.util.toPreview
import com.qx.orbit.bili.presentation.viewmodel.VideoDetailViewModel
import com.qx.orbit.bili.util.SharedPreferencesUtil
import com.qx.orbit.bili.util.VideoDownloadManager
import com.qx.orbit.bili.util.formatCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import androidx.wear.compose.material3.SurfaceTransformation
import coil.request.SuccessResult
import androidx.compose.ui.graphics.lerp
import androidx.wear.compose.material3.EdgeButton
import androidx.core.net.toUri
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.wear.compose.material3.ColorScheme
import com.qx.orbit.bili.presentation.util.ReplyPaginationEffect
import kotlinx.coroutines.CancellationException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

private val videoCoverSeedCache = LruCache<String, Int>(16)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoDetailScreen(
    navController: NavHostController,
    bvid: String,
    aid: Long,
    commentRootId: Long = 0L,
    commentReplyId: Long = 0L,
    viewModel: VideoDetailViewModel = viewModel()
) {
    val vmd = viewModel
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(bvid, aid, commentRootId, commentReplyId, isResumed) {
        if (isResumed) viewModel.loadData(bvid, aid, commentRootId, commentReplyId)
    }
    
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val videoInfo by viewModel.videoInfo.collectAsState()
    LaunchedEffect(isResumed, videoInfo?.aid, videoInfo?.cids?.firstOrNull()) {
        if (isResumed) viewModel.refreshHistory()
    }
    val tags by viewModel.tags.collectAsState()
    val replies by viewModel.replies.collectAsState()
    val replyCount by viewModel.replyCount.collectAsState()
    val relatedVideos by viewModel.relatedVideos.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val replyErrorMessage by viewModel.replyErrorMessage.collectAsState()
    val isReplyLoading by viewModel.isReplyLoading.collectAsState()
    val hasMoreReplies by viewModel.hasMoreReplies.collectAsState()
    val focusedReplyId by viewModel.focusedReplyId.collectAsState()
    var showCoinDialog by remember { mutableStateOf(false) }
    var showFavDialog by remember { mutableStateOf(false) }
    var showCacheDialog by remember { mutableStateOf(false) }
    var showCachePageDialog by remember { mutableStateOf(false) }
    var showCacheCollectionDialog by remember { mutableStateOf(false) }
    var targetCollectionEpisodeForCache by remember { mutableStateOf<Collection.Episode?>(null) }
    var cachePageIndex by remember { mutableIntStateOf(0) }
    var selectedCachePageIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var isPageMultiSelect by remember { mutableStateOf(false) }
    var showPlayerSelectionDialog by remember { mutableStateOf(false) }
    var playConfig by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var showEpisodeDialog by remember { mutableStateOf(false) }
    var showCollectionDialog by remember { mutableStateOf(false) }
    var showTripleSuccessOverlay by remember { mutableStateOf(false) }
    var cacheQualities by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    var cacheAudioQualities by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    var showAudioQualitiesInCacheDialog by remember { mutableStateOf(false) }
    var isFetchingQualities by remember { mutableStateOf(false) }
    
    val emotes by viewModel.emotes.collectAsState()
    val isEmoteLoading by viewModel.isEmoteLoading.collectAsState()
    var showWriteReply by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<Reply?>(null) }
    val pagerState = rememberPagerState(
        initialPage = if (commentRootId > 0L) 1 else 0,
        pageCount = { 3 }
    )
    
    // Focus requesters for rotary input for each page
    val focusRequesters = remember { List(3) { FocusRequester() } }
    
    LaunchedEffect(pagerState.currentPage) {
        try {
            focusRequesters[pagerState.currentPage].requestFocus()
        } catch (e: Exception) {
            // Ignore focus exceptions
        }
    }
    
    val coverIdentity = videoInfo?.cover.orEmpty().replace("http://", "https://")
    var dynamicColorScheme by com.qx.orbit.bili.presentation.theme.rememberPageColorScheme(coverIdentity)
    val defaultColorScheme = MaterialTheme.colorScheme

    LaunchedEffect(coverIdentity, defaultColorScheme, isResumed) {
        if (!isResumed || coverIdentity.isBlank() || dynamicColorScheme != null) return@LaunchedEffect
        try {
            val seedColor = videoCoverSeedCache.get(coverIdentity) ?: run {
                val coverUrl = if (coverIdentity.contains("@")) coverIdentity else "${coverIdentity}@128w_128h_1c.webp"
                val request = ImageRequest.Builder(context).data(coverUrl).size(128).allowHardware(false).build()
                val result = context.imageLoader.execute(request) as? SuccessResult
                val bitmap = (result?.drawable as? BitmapDrawable)?.bitmap ?: return@LaunchedEffect
                withContext(Dispatchers.Default) { extractSeedColorFromBitmap(bitmap) }
                    ?.also { videoCoverSeedCache.put(coverIdentity, it) }
            } ?: return@LaunchedEffect
            dynamicColorScheme = withContext(Dispatchers.Default) {
                generateWearColorSchemeFromSeed(seedColor, defaultColorScheme)
            }
            ActiveDynamicTheme.colorScheme = dynamicColorScheme
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun openCacheDialogForPage(pageIndex: Int) {
        val info = videoInfo ?: return
        val cid = info.cids.getOrNull(pageIndex) ?: return
        val requestAid = info.aid.takeIf { it > 0 } ?: aid

        selectedCachePageIndices = emptySet()
        isPageMultiSelect = false
        targetCollectionEpisodeForCache = null
        cachePageIndex = pageIndex
        showCachePageDialog = false
        showCacheCollectionDialog = false
        showAudioQualitiesInCacheDialog = false
        cacheQualities = emptyList()
        cacheAudioQualities = emptyList()
        isFetchingQualities = true
        showCacheDialog = true

        viewModel.viewModelScope.launch {
            try {
                val playerData = PlayerApi.getVideoDash(
                    PlayerData(aid = requestAid, cid = cid, qn = 112)
                )
                if (cachePageIndex != pageIndex) return@launch

                val names = playerData.qnStrList
                val values = playerData.qnValueList
                cacheQualities = if (names != null && values != null && names.size == values.size) {
                    names.zip(values.toTypedArray())
                } else {
                    emptyList()
                }

                val audioQualities = mutableListOf<Pair<String, Int>>()
                playerData.dashData?.let { dash ->
                    dash.audioStreams.forEach { stream ->
                        val name = when (stream.id) {
                            30216 -> "64K"
                            30232 -> "132K"
                            30280 -> "192K"
                            else -> "${stream.id}"
                        }
                        audioQualities.add(name to stream.id)
                    }
                    if (dash.dolbyAudio != null) audioQualities.add("杜比全景声" to 30250)
                    if (dash.flacAudio != null) audioQualities.add("Hi-Res无损" to 30251)
                }
                cacheAudioQualities = audioQualities
            } catch (_: Exception) {
                if (cachePageIndex == pageIndex) {
                    cacheQualities = emptyList()
                    cacheAudioQualities = emptyList()
                    RoundToast.show(context, "获取缓存清晰度失败")
                }
            } finally {
                if (cachePageIndex == pageIndex) {
                    isFetchingQualities = false
                }
            }
        }
    }

    fun openCacheDialogForMultiPages(pages: Set<Int>) {
        val info = videoInfo ?: return
        val firstIndex = pages.firstOrNull() ?: return
        val cid = info.cids.getOrNull(firstIndex) ?: return
        val requestAid = info.aid.takeIf { it > 0 } ?: aid

        targetCollectionEpisodeForCache = null
        cachePageIndex = firstIndex
        showCachePageDialog = false
        showCacheCollectionDialog = false
        showAudioQualitiesInCacheDialog = false
        cacheQualities = emptyList()
        cacheAudioQualities = emptyList()
        isFetchingQualities = true
        showCacheDialog = true

        viewModel.viewModelScope.launch {
            try {
                val playerData = PlayerApi.getVideoDash(
                    PlayerData(aid = requestAid, cid = cid, qn = 112)
                )
                if (cachePageIndex != firstIndex) return@launch

                val names = playerData.qnStrList
                val values = playerData.qnValueList
                cacheQualities = if (names != null && values != null && names.size == values.size) {
                    names.zip(values.toTypedArray())
                } else {
                    emptyList()
                }

                val audioQualities = mutableListOf<Pair<String, Int>>()
                playerData.dashData?.let { dash ->
                    dash.audioStreams.forEach { stream ->
                        val name = when (stream.id) {
                            30216 -> "64K"
                            30232 -> "132K"
                            30280 -> "192K"
                            else -> "${stream.id}"
                        }
                        audioQualities.add(name to stream.id)
                    }
                    if (dash.dolbyAudio != null) audioQualities.add("杜比全景声" to 30250)
                    if (dash.flacAudio != null) audioQualities.add("Hi-Res无损" to 30251)
                }
                cacheAudioQualities = audioQualities
            } catch (_: Exception) {
                if (cachePageIndex == firstIndex) {
                    cacheQualities = emptyList()
                    cacheAudioQualities = emptyList()
                    RoundToast.show(context, "获取缓存清晰度失败")
                }
            } finally {
                if (cachePageIndex == firstIndex) {
                    isFetchingQualities = false
                }
            }
        }
    }

    fun openCacheDialogForCollectionEpisode(ep: Collection.Episode) {
        selectedCachePageIndices = emptySet()
        isPageMultiSelect = false
        targetCollectionEpisodeForCache = ep
        showCacheCollectionDialog = false
        showCachePageDialog = false
        showAudioQualitiesInCacheDialog = false
        cacheQualities = emptyList()
        cacheAudioQualities = emptyList()
        isFetchingQualities = true
        showCacheDialog = true

        viewModel.viewModelScope.launch {
            try {
                val playerData = PlayerApi.getVideoDash(
                    PlayerData(aid = ep.aid, cid = ep.cid, qn = 112)
                )
                if (targetCollectionEpisodeForCache != ep) return@launch

                val names = playerData.qnStrList
                val values = playerData.qnValueList
                cacheQualities = if (names != null && values != null && names.size == values.size) {
                    names.zip(values.toTypedArray())
                } else {
                    emptyList()
                }

                val audioQualities = mutableListOf<Pair<String, Int>>()
                playerData.dashData?.let { dash ->
                    dash.audioStreams.forEach { stream ->
                        val name = when (stream.id) {
                            30216 -> "64K"
                            30232 -> "132K"
                            30280 -> "192K"
                            else -> "${stream.id}"
                        }
                        audioQualities.add(name to stream.id)
                    }
                    if (dash.dolbyAudio != null) audioQualities.add("杜比全景声" to 30250)
                    if (dash.flacAudio != null) audioQualities.add("Hi-Res无损" to 30251)
                }
                cacheAudioQualities = audioQualities
            } catch (_: Exception) {
                if (targetCollectionEpisodeForCache == ep) {
                    cacheQualities = emptyList()
                    cacheAudioQualities = emptyList()
                    RoundToast.show(context, "获取缓存清晰度失败")
                }
            } finally {
                if (targetCollectionEpisodeForCache == ep) {
                    isFetchingQualities = false
                }
            }
        }
    }
    
    MaterialTheme(colorScheme = dynamicColorScheme ?: defaultColorScheme) {
    Dialog(
        visible = showCachePageDialog,
        onDismissRequest = { 
            showCachePageDialog = false
            isPageMultiSelect = false
            selectedCachePageIndices = emptySet()
        }
    ) {
        val listState = rememberTransformingLazyColumnState()
        val transformationSpec = rememberTransformationSpec()
        val isRound = LocalScreenRound.current
        val info = videoInfo
        val totalPages = info?.cids?.size ?: 0

        TransformingLazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)
        ) {
            item {
                ListHeader(
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                ) {
                    Text(
                        text = if (isPageMultiSelect) "已选 ${selectedCachePageIndices.size}/$totalPages 个分P" else "选择要缓存的分P",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (isPageMultiSelect) {
                item {
                    val isAllSelected = selectedCachePageIndices.size == totalPages && totalPages > 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = {
                                selectedCachePageIndices = if (isAllSelected) {
                                    emptySet()
                                } else {
                                    (0 until totalPages).toSet()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.filledTonalButtonColors()
                        ) {
                            Text(if (isAllSelected) "全不选" else "全选", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                isPageMultiSelect = false
                                selectedCachePageIndices = emptySet()
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.filledTonalButtonColors()
                        ) {
                            Text("取消", maxLines = 1)
                        }
                    }
                }
                if (selectedCachePageIndices.isNotEmpty()) {
                    item {
                        Button(
                            onClick = {
                                openCacheDialogForMultiPages(selectedCachePageIndices)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = ButtonDefaults.buttonColors()
                        ) {
                            Text("确定缓存 (${selectedCachePageIndices.size})", maxLines = 1)
                        }
                    }
                }
            }
            items(totalPages) { index ->
                val pageName = info?.pagenames?.getOrNull(index).orEmpty()
                    .ifBlank { "分P${index + 1}" }
                val isSelected = selectedCachePageIndices.contains(index)
                Button(
                    onClick = {
                        if (isPageMultiSelect) {
                            selectedCachePageIndices = if (isSelected) {
                                selectedCachePageIndices - index
                            } else {
                                selectedCachePageIndices + index
                            }
                        } else {
                            selectedCachePageIndices = emptySet()
                            openCacheDialogForPage(index)
                        }
                    },
                    onLongClick = {
                        if (!isPageMultiSelect) {
                            isPageMultiSelect = true
                            selectedCachePageIndices = setOf(index)
                        } else {
                            selectedCachePageIndices = if (isSelected) {
                                selectedCachePageIndices - index
                            } else {
                                selectedCachePageIndices + index
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    colors = if (isPageMultiSelect && isSelected) {
                        ButtonDefaults.buttonColors()
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    }
                ) {
                    val prefix = if (isPageMultiSelect) {
                        if (isSelected) "✓ " else "○ "
                    } else ""
                    Text(
                        text = "$prefix P${index + 1} $pageName",
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    // Cache Dialog
    Dialog(
        visible = showCacheDialog,
        onDismissRequest = { 
            showCacheDialog = false
            showAudioQualitiesInCacheDialog = false
            selectedCachePageIndices = emptySet()
            isPageMultiSelect = false
        }
    ) {
        if (isFetchingQualities) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val isRound = LocalScreenRound.current
            TransformingLazyColumn(state = listState, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp), rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)) {
                item {
                    ListHeader(
                        modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    ) {
                        val countTag = if (targetCollectionEpisodeForCache == null && selectedCachePageIndices.size > 1) " (共${selectedCachePageIndices.size}集)" else ""
                        Text(if (showAudioQualitiesInCacheDialog) "选择音质$countTag" else "选择清晰度$countTag", color = MaterialTheme.colorScheme.primary)
                    }
                }
                if (showAudioQualitiesInCacheDialog) {
                    items(cacheAudioQualities) { (name, qn) ->
                        Button(
                            onClick = {
                                val info = videoInfo
                                if (info != null) {
                                    val targetEp = targetCollectionEpisodeForCache
                                    val pagesToDownload = if (targetEp == null && selectedCachePageIndices.isNotEmpty()) {
                                        selectedCachePageIndices.sorted()
                                    } else {
                                        listOf(cachePageIndex)
                                    }

                                    pagesToDownload.forEach { pIndex ->
                                        val cid = targetEp?.cid ?: info.cids.getOrNull(pIndex) ?: return@forEach
                                        val pageName = info.pagenames.getOrNull(pIndex).orEmpty()
                                            .ifBlank { "分P${pIndex + 1}" }
                                        val isMultiPage = info.cids.size > 1
                                        val taskTitle = if (targetEp != null) {
                                            "${info.title} - ${targetEp.title}"
                                        } else if (isMultiPage) {
                                            "${info.title} - P${pIndex + 1} $pageName"
                                        } else {
                                            info.title
                                        }
                                        val fileTitle = if (targetEp != null) {
                                            "${info.title}_ep_${targetEp.aid}_${targetEp.cid}"
                                        } else if (isMultiPage) {
                                            "${info.title}_P${pIndex + 1}_$cid"
                                        } else {
                                            info.title
                                        }
                                        val safeTitle = fileTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        val duration = if (targetEp != null) {
                                            0
                                        } else {
                                            info.pageDurations.getOrNull(pIndex)
                                                ?.takeIf { it > 0 }
                                                ?: StringUtil.parseTime(info.duration)
                                        }
                                        val finalAid = targetEp?.aid ?: info.aids.getOrNull(pIndex) ?: info.aid.takeIf { it > 0 } ?: aid
                                        val finalBvid = targetEp?.bvid?.ifBlank { info.bvid.ifBlank { bvid } } ?: info.bvid.ifBlank { bvid }
                                        VideoDownloadManager.enqueue(
                                            url = "",
                                            title = taskTitle,
                                            filename = "${safeTitle}_audio.m4s",
                                            context = context,
                                            aid = finalAid,
                                            cid = cid,
                                            bvid = finalBvid,
                                            qn = qn,
                                            type = "AUDIO_AND_SUBTITLE",
                                            coverUrl = info.cover.replace("http://", "https://"),
                                            duration = duration
                                        )
                                    }
                                    if (pagesToDownload.size > 1) {
                                        RoundToast.show(context, "已添加 ${pagesToDownload.size} 个音频缓存任务")
                                    } else {
                                        RoundToast.show(context, "正在下载音频...")
                                    }
                                    showAudioQualitiesInCacheDialog = false
                                    showCacheDialog = false
                                    selectedCachePageIndices = emptySet()
                                    isPageMultiSelect = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)
                        ) {
                            Text(name)
                        }
                    }
                    item {
                        Button(
                            onClick = { showAudioQualitiesInCacheDialog = false },
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)
                        ) {
                            Text("返回")
                        }
                    }
                } else {
                    items(cacheQualities) { (name, qn) ->
                        Button(
                            onClick = {
                                val info = videoInfo
                                if (info != null) {
                                    val targetEp = targetCollectionEpisodeForCache
                                    val pagesToDownload = if (targetEp == null && selectedCachePageIndices.isNotEmpty()) {
                                        selectedCachePageIndices.sorted()
                                    } else {
                                        listOf(cachePageIndex)
                                    }

                                    pagesToDownload.forEach { pIndex ->
                                        val cid = targetEp?.cid ?: info.cids.getOrNull(pIndex) ?: return@forEach
                                        val pageName = info.pagenames.getOrNull(pIndex).orEmpty()
                                            .ifBlank { "分P${pIndex + 1}" }
                                        val isMultiPage = info.cids.size > 1
                                        val taskTitle = if (targetEp != null) {
                                            "${info.title} - ${targetEp.title}"
                                        } else if (isMultiPage) {
                                            "${info.title} - P${pIndex + 1} $pageName"
                                        } else {
                                            info.title
                                        }
                                        val fileTitle = if (targetEp != null) {
                                            "${info.title}_ep_${targetEp.aid}_${targetEp.cid}"
                                        } else if (isMultiPage) {
                                            "${info.title}_P${pIndex + 1}_$cid"
                                        } else {
                                            info.title
                                        }
                                        val safeTitle = fileTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        val duration = if (targetEp != null) {
                                            0
                                        } else {
                                            info.pageDurations.getOrNull(pIndex)
                                                ?.takeIf { it > 0 }
                                                ?: StringUtil.parseTime(info.duration)
                                        }
                                        val finalAid = targetEp?.aid ?: info.aids.getOrNull(pIndex) ?: info.aid.takeIf { it > 0 } ?: aid
                                        val finalBvid = targetEp?.bvid?.ifBlank { info.bvid.ifBlank { bvid } } ?: info.bvid.ifBlank { bvid }
                                        VideoDownloadManager.enqueue(
                                            url = "", // Will be fetched inside manager
                                            title = taskTitle,
                                            filename = "${safeTitle}_$qn.mp4",
                                            context = context,
                                            aid = finalAid,
                                            cid = cid,
                                            bvid = finalBvid,
                                            qn = qn,
                                            type = "MP4",
                                            coverUrl = info.cover.replace("http://", "https://"),
                                            duration = duration
                                        )
                                    }
                                    if (pagesToDownload.size > 1) {
                                        RoundToast.show(context, "已添加 ${pagesToDownload.size} 个视频缓存任务")
                                    } else {
                                        RoundToast.show(context, "正在下载视频...")
                                    }
                                    showCacheDialog = false
                                    selectedCachePageIndices = emptySet()
                                    isPageMultiSelect = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)
                        ) {
                            Text(name)
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                showAudioQualitiesInCacheDialog = true
                            },
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)
                        ) {
                            Text("仅音频+字幕")
                        }
                    }
                    // 换目标：默认缓存当前这集，需要别的分P/合集集数时从这里进
                    val cacheDialogInfo = videoInfo
                    if (cacheDialogInfo != null) {
                        if (cacheDialogInfo.cids.size > 1) {
                            item {
                                Button(
                                    onClick = {
                                        showCacheDialog = false
                                        selectedCachePageIndices = emptySet()
                                        isPageMultiSelect = false
                                        showCachePageDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                                    colors = ButtonDefaults.filledTonalButtonColors()
                                ) {
                                    Text("缓存其他分P")
                                }
                            }
                        }
                        if ((cacheDialogInfo.collection?.sections?.flatMap { it.episodes } ?: emptyList()).size > 1) {
                            item {
                                Button(
                                    onClick = {
                                        showCacheDialog = false
                                        showCacheCollectionDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                                    colors = ButtonDefaults.filledTonalButtonColors()
                                ) {
                                    Text("缓存合集其他集")
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    // Player Selection Dialog
    Dialog(
        visible = showPlayerSelectionDialog,
        onDismissRequest = { 
            showPlayerSelectionDialog = false 
            playConfig = null
        }
    ) {
        var tempSelectedQn by remember { mutableIntStateOf(SharedPreferencesUtil.getInt("play_qn", 16)) }
        var tempSelectedAudioQn by remember { mutableIntStateOf(SharedPreferencesUtil.getInt("play_audio_qn", 30280)) }
        var tempSelectedPlayer by remember { mutableStateOf(SharedPreferencesUtil.getString("player", "apsisPlayer")) }

        if (isFetchingQualities) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val isRound = LocalScreenRound.current
            ScreenScaffold(
                scrollState = listState,
                edgeButton = {
                    EdgeButton(
                        onClick = {
                            showPlayerSelectionDialog = false
                            playConfig = if (tempSelectedPlayer == "pureAudioPlayer") {
                                Pair(tempSelectedAudioQn, tempSelectedPlayer)
                            } else {
                                Pair(tempSelectedQn, tempSelectedPlayer)
                            }
                            val info = videoInfo ?: return@EdgeButton
                            if (info.cids.size > 1) {
                                showEpisodeDialog = true
                            } else {
                                val cidToPlay = if (info.history != null && info.cids.contains(info.history.cid)) {
                                    info.history.cid
                                } else {
                                    info.cids.firstOrNull() ?: 0L
                                }
                                val playerData = PlayerData(
                                    title = info.title,
                                    aid = aid,
                                    cid = cidToPlay,
                                    cids = info.cids,
                                    aids = info.aids,
                                    pagenames = info.pagenames,
                                    interactionHint = info.isSteinGate,
                                    type = if (info.epid > 0) PlayerData.TYPE_BANGUMI else PlayerData.TYPE_VIDEO,
                                    qn = if (tempSelectedPlayer == "pureAudioPlayer") -1 else tempSelectedQn,
                                    audioQn = if (tempSelectedPlayer == "pureAudioPlayer") tempSelectedAudioQn else -1,
                                    progress = info.history?.progress ?: 0,
                                    cover = info.cover
                                )
                                PlayerApi.jumpToPlayer(context, navController, playerData, tempSelectedPlayer)
                                playConfig = null
                            }
                        },
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("播放视频")
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                        }
                    }
                }
                ) { contentPadding ->
                TransformingLazyColumn(
                    state = listState,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = contentPadding,
                    rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)
                ) {
                    item {
                        ListHeader(
                            modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        ) {
                            Text("选择播放器", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    val players = listOf(
                        "apsisPlayer" to "Apsis Player",
                        "pureAudioPlayer" to "Apsis AudioPlayer",
                        "aliangPlayer" to "凉腕播放器"
                    )
                    items(players.size) { index ->
                        val (playerKey, playerName) = players[index]
                        val isSelected = tempSelectedPlayer == playerKey
                        Button(
                            onClick = { tempSelectedPlayer = playerKey },
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = if (isSelected) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)
                        ) {
                            Text(playerName)
                        }
                    }
                    item {
                        ListHeader(
                            modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        ) {
                            Text(if (tempSelectedPlayer == "pureAudioPlayer") "选择音质" else "选择清晰度", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (tempSelectedPlayer == "pureAudioPlayer") {
                        items(cacheAudioQualities) { (name, qn) ->
                            val isSelected = tempSelectedAudioQn == qn
                            Button(
                                onClick = { tempSelectedAudioQn = qn },
                                modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                                colors = if (isSelected) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)
                            ) {
                                Text(name)
                            }
                        }
                    } else {
                        items(cacheQualities) { (name, qn) ->
                            val isSelected = tempSelectedQn == qn
                            Button(
                                onClick = { tempSelectedQn = qn },
                                modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                                colors = if (isSelected) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)
                            ) {
                                Text(name)
                            }
                        }
                    }
                }
            }
        }
    }

    // Episode selection dialog for multi-part videos
    Dialog(
        visible = showEpisodeDialog,
        onDismissRequest = { 
            showEpisodeDialog = false
            playConfig = null
        }
    ) {
        val listState = rememberTransformingLazyColumnState()
        val transformationSpec = rememberTransformationSpec()
        val isRound = LocalScreenRound.current

        TransformingLazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)
        ) {
            item {
                ListHeader(
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                ) {
                    Text("选择分P", color = MaterialTheme.colorScheme.primary)
                }
            }
            val pagenames = videoInfo?.pagenames ?: emptyList()
            items(pagenames.size) { index ->
                val name = pagenames[index]
                Button(
                    onClick = {
                        showEpisodeDialog = false
                        val info = videoInfo ?: return@Button
                        val qn = playConfig?.first ?: SharedPreferencesUtil.getInt("play_qn", 16)
                        val playerChoice = playConfig?.second
                        val cidToPlay = info.cids.getOrNull(index) ?: info.cids.firstOrNull() ?: 0L
                        val playerData = PlayerData(
                            title = name,
                            aid = if (info.aid > 0) info.aid else aid, // Fallback to provided aid if needed
                            cid = cidToPlay,
                            cids = info.cids,
                            aids = info.aids,
                            pagenames = info.pagenames,
                            interactionHint = info.isSteinGate,
                                    type = if (info.epid > 0) PlayerData.TYPE_BANGUMI else PlayerData.TYPE_VIDEO,
                            qn = if (playerChoice == "pureAudioPlayer") -1 else qn,
                            audioQn = if (playerChoice == "pureAudioPlayer") qn else -1,
                            progress = if (info.history?.cid == cidToPlay) info.history.progress else 0,
                            cover = info.cover,
                            currentPageIndex = index
                        )
                        PlayerApi.jumpToPlayer(context, navController, playerData, playerChoice)
                        playConfig = null
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Text(text = name)
                }
            }
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    // Collection videos selection dialog
    Dialog(
        visible = showCollectionDialog,
        onDismissRequest = { showCollectionDialog = false }
    ) {
        val listState = rememberTransformingLazyColumnState()
        val transformationSpec = rememberTransformationSpec()
        val isRound = LocalScreenRound.current
        val collection = videoInfo?.collection
        val collectionEpisodes = collection?.sections?.flatMap { it.episodes } ?: emptyList()

        TransformingLazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)
        ) {
            item {
                ListHeader(
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                ) {
                    Text(collection?.title?.ifBlank { "合集视频" } ?: "合集视频", color = MaterialTheme.colorScheme.primary)
                }
            }
            items(collectionEpisodes.size) { index ->
                val ep = collectionEpisodes[index]
                val isCurrent = ep.aid == videoInfo?.aid || (ep.bvid.isNotBlank() && ep.bvid == videoInfo?.bvid)
                val epTitle = "第 ${index + 1} 集  ${ep.title}${if (isCurrent) " (当前播放)" else ""}"
                Button(
                    onClick = {
                        showCollectionDialog = false
                        if (!isCurrent) {
                            navController.navigateToVideoDetail(
                                ep.bvid.ifBlank { "0" },
                                ep.aid,
                                VideoPreview(title = ep.title, cover = ep.arc?.cover ?: "")
                            )
                        }
                    },
                    colors = if (isCurrent) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    },
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Text(text = epTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    // Cache dialog for collection episodes
    Dialog(
        visible = showCacheCollectionDialog,
        onDismissRequest = { showCacheCollectionDialog = false }
    ) {
        val listState = rememberTransformingLazyColumnState()
        val transformationSpec = rememberTransformationSpec()
        val isRound = LocalScreenRound.current
        val collection = videoInfo?.collection
        val collectionEpisodes = collection?.sections?.flatMap { it.episodes } ?: emptyList()

        TransformingLazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)
        ) {
            item {
                ListHeader(
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                ) {
                    Text("选择要缓存的合集视频", color = MaterialTheme.colorScheme.primary)
                }
            }
            items(collectionEpisodes.size) { index ->
                val ep = collectionEpisodes[index]
                val epTitle = "第 ${index + 1} 集  ${ep.title}"
                Button(
                    onClick = {
                        openCacheDialogForCollectionEpisode(ep)
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Text(text = epTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val preview = remember(bvid) { VideoDetailCache.preview(bvid) }
        if (errorMessage != null && videoInfo == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { viewModel.loadData(bvid, aid, commentRootId, commentReplyId) },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(R.drawable.bili_2233_fail),
                        contentDescription = "Error",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-15).dp)
                    )
                    Text(
                        text = "加载失败，点击重试",
                        modifier = Modifier.fillMaxWidth().offset(y = (-10).dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else if (videoInfo == null && preview == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val context = LocalContext.current
            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (page) {
                        0 -> VideoInfoPage(
                            videoInfo = videoInfo, 
                            preview = preview, 
                            tags = tags, 
                            focusRequester = focusRequesters[0],
                            onBackClick = { navController.popBackStack() },
                            onPlayClick = {
                                val info = videoInfo ?: return@VideoInfoPage
                                if (info.cids.size > 1) {
                                    showEpisodeDialog = true
                                } else {
                                    val qn = playConfig?.first ?: SharedPreferencesUtil.getInt("play_qn", 16)
                                    val playerChoice = playConfig?.second
                                    val cidToPlay = if (info.history != null && info.cids.contains(info.history.cid)) {
                                        info.history.cid
                                    } else {
                                        info.cids.firstOrNull() ?: 0L
                                    }
                                    val playerData = PlayerData(
                                        title = info.title,
                                        aid = aid,
                                        cid = cidToPlay,
                                        cids = info.cids,
                                    aids = info.aids,
                                        pagenames = info.pagenames,
                                        interactionHint = info.isSteinGate,
                                    type = if (info.epid > 0) PlayerData.TYPE_BANGUMI else PlayerData.TYPE_VIDEO,
                                        qn = if (playerChoice == "pureAudioPlayer") -1 else qn,
                                        audioQn = if (playerChoice == "pureAudioPlayer") qn else -1,
                                        progress = info.history?.progress ?: 0,
                                        cover = info.cover
                                    )
                                    PlayerApi.jumpToPlayer(context, navController, playerData, playerChoice)
                                    playConfig = null
                                }
                            },
                            onPlayLongClick = {
                                showPlayerSelectionDialog = true
                                if (cacheQualities.isEmpty()) {
                                    isFetchingQualities = true
                                    viewModel.viewModelScope.launch {
                                        val info = videoInfo
                                        if (info != null) {
                                            val pd = PlayerApi.getVideoDash(PlayerData(aid = aid, cid = info.cids.firstOrNull() ?: 0L, qn = 112))
                                            val names = pd.qnStrList
                                            val vals = pd.qnValueList
                                            if (names != null && vals != null && names.size == vals.size) {
                                                cacheQualities = names.zip(vals.toTypedArray())
                                            }
                                            val audioList = mutableListOf<Pair<String, Int>>()
                                            pd.dashData?.let { dash ->
                                                dash.audioStreams.forEach {
                                                    val name = when(it.id) {
                                                        30216 -> "64K"
                                                        30232 -> "132K"
                                                        30280 -> "192K"
                                                        else -> "${it.id}"
                                                    }
                                                    audioList.add(name to it.id)
                                                }
                                                if (dash.dolbyAudio != null) audioList.add("杜比全景声" to 30250)
                                                if (dash.flacAudio != null) audioList.add("Hi-Res无损" to 30251)
                                            }
                                            cacheAudioQualities = audioList
                                        }
                                        isFetchingQualities = false
                                    }
                                }
                            },
                            onLikeClick = { viewModel.toggleLike { success, msg -> RoundToast.show(context, msg) } },
                            onTripleClick = {
                                viewModel.doTriple { success, msg ->
                                    if (success) {
                                        showTripleSuccessOverlay = true
                                    } else {
                                        RoundToast.show(context, msg)
                                    }
                                }
                            },
                            onCoinClick = {
                                val info = videoInfo
                                if (info != null) {
                                    val maxAllowed = if (info.copyright == 2) 1 else 2
                                    val donated = info.stats?.coined ?: 0
                                    if (donated >= maxAllowed) {
                                        RoundToast.show(context, "投币数量已达上限")
                                    } else {
                                        showCoinDialog = true
                                    }
                                }
                            },
                            onFavClick = { 
                                viewModel.loadFavoriteFolders()
                                showFavDialog = true
                            },
                            onWatchLaterClick = { viewModel.addToWatchLater(context) },
                            onUpClick = { mid -> navController.navigate("user_space/$mid") },
                            onCollectionClick = { showCollectionDialog = true },
                            onCacheClick = {
                                val info = videoInfo ?: return@VideoInfoPage
                                isPageMultiSelect = false
                                selectedCachePageIndices = emptySet()
                                // 直接缓存当前这集；想换成别的分P/合集其他集，在清晰度弹窗里再切
                                openCacheDialogForPage(
                                    currentCachePageIndex(info.cids, info.history?.cid)
                                )
                            }
                        )
                        1 -> VideoCommentsPage(
                            replies = replies, 
                            replyCount = replyCount,
                            replyErrorMessage = replyErrorMessage,
                            focusedReplyId = focusedReplyId,
                            focusRequester = focusRequesters[1],
                            navController = navController,
                            onLoadMore = { viewModel.loadReplies() },
                            onClick = { reply ->
                                navController.currentBackStackEntry?.savedStateHandle?.set("reply", reply)
                                navController.navigate("reply_detail")
                            },
                            onLikeClick = { reply -> viewModel.likeReply(reply.rpid, reply.liked) },
                            onReplyClick = { reply ->
                                replyTarget = reply
                                viewModel.loadEmotes()
                                showWriteReply = true
                            },
                            onSendCommentClick = {
                                replyTarget = null
                                viewModel.loadEmotes()
                                showWriteReply = true
                            },
                            onRemove = { reply -> viewModel.removeReplyLocally(reply) },
                            onTopChanged = viewModel::updateReplyTop,
                            isPageVisible = pagerState.currentPage == 1 && pagerState.settledPage == 1,
                            isReplyLoading = isReplyLoading,
                            hasMoreReplies = hasMoreReplies
                        )
                        2 -> VideoRelatedPage(
                            relatedVideos = relatedVideos, 
                            focusRequester = focusRequesters[2],
                            navController = navController
                        )
                    }
                }
                
                HorizontalPageIndicator(
                    pagerState = pagerState,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                )
            }
            }
        }
    }
    
    WriteReplyScreen(
        visible = showWriteReply,
        targetName = replyTarget?.sender?.name,
        emotes = emotes,
        onSend = { text, images ->
            viewModel.sendReply(
                text = text,
                images = images,
                root = replyTarget?.root?.takeIf { it > 0 } ?: replyTarget?.rpid ?: 0L,
                parent = replyTarget?.rpid ?: 0L,
                onSuccess = {
                    showWriteReply = false
                },
                onError = { error ->
                    showWriteReply = false
                    RoundToast.show(context, error)
                }
            )
        },
        onClose = { showWriteReply = false }
    )
    
    var currentCoins by remember { mutableIntStateOf(-1) }
    LaunchedEffect(showCoinDialog) {
        if (showCoinDialog) {
            try {
                currentCoins = UserInfoApi.getCurrentUserCoin()
            } catch (e: Exception) {}
        }
    }
    
    Dialog(visible = showCoinDialog, onDismissRequest = { showCoinDialog = false }) {
        val remainingCoinsAllowed = remember(videoInfo) {
            val maxAllowed = if (videoInfo?.copyright == 2) 1 else 2
            val donated = videoInfo?.stats?.coined ?: 0
            (maxAllowed - donated).coerceAtLeast(0)
        }
        var selectedCoinIndex by remember { mutableIntStateOf(0) }
        val rowOffsetX by animateDpAsState(targetValue = if (remainingCoinsAllowed <= 1) 0.dp else if (selectedCoinIndex == 0) 45.dp else (-45).dp)
        
        val scaleBox1 by animateFloatAsState(targetValue = if (selectedCoinIndex == 0) 1f else 0.8f)
        val scaleBox2 by animateFloatAsState(targetValue = if (selectedCoinIndex == 1) 1f else 0.8f)
        
        val dragYDpAnim = remember { Animatable(0f) }
        val blockJumpAnim = remember { Animatable(0f) }
        var isHit by remember { mutableStateOf(false) }
        val coroutineScope = rememberCoroutineScope()
        val density = LocalDensity.current
        
        LaunchedEffect(isHit) {
            if (isHit) {
                blockJumpAnim.animateTo(-15f, tween(100))
                blockJumpAnim.animateTo(0f, tween(100))
            }
        }

        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { _, dragAmount ->
                                if (!isHit && remainingCoinsAllowed >= 2) {
                                    if (dragAmount < -10) selectedCoinIndex = 1
                                    else if (dragAmount > 10) selectedCoinIndex = 0
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.offset(x = rowOffsetX),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(80.dp).offset(y = if (selectedCoinIndex == 0) blockJumpAnim.value.dp else 0.dp).graphicsLayer { scaleX = scaleBox1; scaleY = scaleBox1 }) {
                            Image(
                                painter = painterResource(R.drawable.ic_pay_coins_box),
                                contentDescription = null,
                                modifier = Modifier.size(80.dp)
                            )
                            Image(
                                painter = painterResource(R.drawable.ic_coins_one),
                                contentDescription = null,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        if (remainingCoinsAllowed >= 2) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(80.dp).offset(y = if (selectedCoinIndex == 1) blockJumpAnim.value.dp else 0.dp).graphicsLayer { scaleX = scaleBox2; scaleY = scaleBox2 }) {
                                Image(
                                    painter = painterResource(R.drawable.ic_pay_coins_box),
                                    contentDescription = null,
                                    modifier = Modifier.size(80.dp)
                                )
                                Image(
                                    painter = painterResource(R.drawable.ic_coins_two),
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(2.dp))
                
                Image(
                    painter = painterResource(if (selectedCoinIndex == 0) R.drawable.ic_22_mario else R.drawable.ic_22_gun_sister),
                    contentDescription = "2233",
                    modifier = Modifier
                        .size(72.dp)
                        .offset(y = dragYDpAnim.value.dp)
                        .pointerInput(Unit) {
                            detectTapGestures {
                                if (!isHit) {
                                    isHit = true
                                    coroutineScope.launch {
                                        dragYDpAnim.animateTo(-30f, tween(150))
                                        viewModel.doCoin(selectedCoinIndex + 1) { success, msg -> RoundToast.show(context, msg) }
                                        dragYDpAnim.animateTo(0f, tween(150))
                                        delay(100.milliseconds)
                                        showCoinDialog = false
                                    }
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (!isHit) {
                                        coroutineScope.launch {
                                            dragYDpAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                        }
                                    }
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    if (!isHit) {
                                        val dragDp = with(density) { dragAmount.toDp().value }
                                        coroutineScope.launch {
                                            val nextY = (dragYDpAnim.value + dragDp).coerceAtMost(0f)
                                            if (nextY <= -30f && dragYDpAnim.value > -30f) {
                                                isHit = true
                                                dragYDpAnim.snapTo(-30f)
                                                viewModel.doCoin(selectedCoinIndex + 1) { success, msg -> RoundToast.show(context, msg) }
                                                dragYDpAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                                delay(100.milliseconds)
                                                showCoinDialog = false
                                            } else if (nextY > -30f) {
                                                dragYDpAnim.snapTo(nextY)
                                            }
                                        }
                                    }
                                }
                            )
                        }
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = if (currentCoins >= 0) "剩余硬币: $currentCoins" else "剩余硬币: 获取中...",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }
    }
    
    val folders by viewModel.favoriteFolders.collectAsState()
    Dialog(visible = showFavDialog, onDismissRequest = { showFavDialog = false }) {
            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val isRound = LocalScreenRound.current
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                try { focusRequester.requestFocus() } catch (e: Exception) {}
            }
            ScreenScaffold(
                scrollState = listState,
                timeText = { WysTimeText() },
                modifier = Modifier.focusRequester(focusRequester).focusable()
            ) { contentPadding ->
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    if (folders == null) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    } else if (folders!!.isEmpty()) {
                        Text("暂无收藏夹", modifier = Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.error)
                    } else {
                        TransformingLazyColumn(
                            state = listState, 
                            contentPadding = contentPadding, 
                            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item { 
                                ListHeader(
                                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                                ) { 
                                    Text("选择收藏夹", color = MaterialTheme.colorScheme.primary) 
                                } 
                            }
                            items(folders!!.size) { index ->
                                val folder = folders!![index]
                                Button(
                                    onClick = { 
                                        viewModel.doFavorite(folder.id) { success, msg -> RoundToast.show(context, msg) }
                                        showFavDialog = false 
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).adaptiveTransformedHeight(this, transformationSpec),
                                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (folder.isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (folder.isFav) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${folder.mediaCount} 个视频",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (folder.isFav) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        
        AnimatedVisibility(
            visible = showTripleSuccessOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            LaunchedEffect(showTripleSuccessOverlay) {
                if (showTripleSuccessOverlay) {
                    delay(3000)
                    showTripleSuccessOverlay = false
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showTripleSuccessOverlay = false },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.bili_2233_heart),
                        contentDescription = "Triple Success",
                        modifier = Modifier.height(100.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "三连成功，感谢推荐！",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
@Composable
fun VideoInfoPage(
    videoInfo: VideoInfo?, 
    tags: String, 
    focusRequester: FocusRequester,
    onBackClick: () -> Unit,
    onPlayClick: () -> Unit,
    onPlayLongClick: () -> Unit,
    onLikeClick: () -> Unit,
    onTripleClick: () -> Unit,
    onCoinClick: () -> Unit,
    onFavClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onCacheClick: () -> Unit,
    onUpClick: (Long) -> Unit,
    onCollectionClick: () -> Unit = {},
    preview: VideoPreview? = null
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val entranceActive = rememberEntranceWindow(trigger = videoInfo != null)
    var isDescExpanded by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val collection = videoInfo?.collection
    val collectionEpisodes = remember(collection) {
        collection?.sections?.flatMap { it.episodes } ?: emptyList()
    }
    ScreenScaffold(scrollState = listState, modifier = Modifier.focusRequester(focusRequester)) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = contentPadding
        , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)) {
            item {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .clickable { onBackClick() }
                )
            }
            val effectiveCover = (videoInfo?.cover ?: preview?.cover).orEmpty()
            if (effectiveCover.isNotEmpty()) {
                // 1. Cover Image (排除入场动画，稳如泰山)
                item {
                    val secureCover = effectiveCover.replace("http://", "https://")
                    val coverUrl = if (secureCover.contains("@")) secureCover else "${secureCover}@480w_270h_1c.webp"
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(coverUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                            .fillMaxWidth(0.95f)
                            .height(120.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .then(if (videoInfo != null) Modifier.clickable { onPlayClick() } else Modifier)
                    )
                }
            }

            val effectiveTitle = (videoInfo?.title ?: preview?.title).orEmpty()
            if (effectiveTitle.isNotEmpty()) {
                // 2. Title (排除入场动画，稳如泰山)
                item {
                    Text(
                        text = effectiveTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                            .fillMaxWidth()
                    )
                }
            }

            if (videoInfo == null) {
                // 3. 数据未到位时占位指示
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .adaptiveTransformedHeight(this, transformationSpec),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                // 3. UP Info Capsule
                item {
                    if (videoInfo.staff.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .adaptiveTransformedHeight(this, transformationSpec)
                                .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                                .fillMaxWidth()
                                .staggeredEntrance(0, enabled = entranceActive)
                        ) {
                            items(videoInfo.staff) { upInfo ->
                                Row(
                                    modifier = Modifier
                                        .then(if (videoInfo.staff.size == 1) Modifier.fillParentMaxWidth() else Modifier)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .clickable(onClick = { onUpClick(upInfo.mid) })
                                        .padding(start = 6.dp, end = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(
                                        avatarUrl = upInfo.avatar,
                                        officialRole = upInfo.official,
                                        modifier = Modifier.size(36.dp),
                                        isVip = upInfo.vip_role > 0
                                    )
                                    
                                    Spacer(Modifier.width(8.dp))
                                    
                                    val roleText = upInfo.sign.ifEmpty { "参演" }
                                    Column(verticalArrangement = Arrangement.Center) {
                                        UserNameText(
                                            name = upInfo.name,
                                            isVip = upInfo.vip_role > 0,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = roleText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                
                // 4. Small Metadata
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                            .fillMaxWidth()
                            .staggeredEntrance(3, enabled = entranceActive)
                    ) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircleOutline,
                                    contentDescription = "Views",
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = formatCount(videoInfo.stats?.view ?: 0),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    painterResource(R.drawable.ic_danmaku),
                                    contentDescription = "Danmaku",
                                    modifier = Modifier.height(14.dp),
                                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    modifier = Modifier,
                                    text = formatCount(videoInfo.stats?.danmaku ?: 0),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                                )
                            }
                            if ((videoInfo.history?.progress ?: 0) > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = "History",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "看到 ${StringUtil.toTime(videoInfo.history!!.progress)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(verticalAlignment = Alignment.CenterVertically){
                            Icon(
                                imageVector = Icons.Filled.AccessTime,
                                contentDescription = "Views",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = videoInfo.timeDesc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                clipboardManager.setText(AnnotatedString(videoInfo.bvid))
                                RoundToast.show(context, "已复制BV号: ${videoInfo.bvid}")
                            }
                        ){
                            Icon(
                                imageVector = Icons.Filled.Movie,
                                contentDescription = "Views",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = videoInfo.bvid,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                            )
                        }


                    }
                }
                
                // 5. Tags (Merged into Description)
                
                // 5.5 Description
                item {
                    if (videoInfo.description.isNotEmpty() || tags.isNotEmpty()) {
                        val description = buildAnnotatedString {
                            if (videoInfo.description.isNotEmpty()) {
                                val htmlRegex = "<a\\s+(?:[^>]*?\\s+)?href=([\"'])(.*?)\\1[^>]*>(.*?)</a>".toRegex(RegexOption.IGNORE_CASE)
                                var lastIndex = 0
                                htmlRegex.findAll(videoInfo.description).forEach { matchResult ->
                                    val start = matchResult.range.first
                                    val url = matchResult.groupValues[2]
                                    val linkText = matchResult.groupValues[3]
                                    
                                    if (start > lastIndex) {
                                        append(videoInfo.description.substring(lastIndex, start))
                                    }
                                    
                                    pushStringAnnotation(tag = "URL", annotation = url)
                                    withStyle(style = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)) {
                                        append(linkText)
                                    }
                                    pop()
                                    
                                    lastIndex = matchResult.range.last + 1
                                }
                                if (lastIndex < videoInfo.description.length) {
                                    append(videoInfo.description.substring(lastIndex))
                                }
                            }
                        }
                        val fullDesc = if (tags.isEmpty()) description else buildAnnotatedString {
                            append(description)
                            if (description.isNotEmpty()) append("\n")
                            val formattedTags = tags.split("/").joinToString(" ") { "#${it.trim()}" }
                            withStyle(style = SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                                append(formattedTags)
                            }
                        }
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .adaptiveTransformedHeight(this, transformationSpec)
                                .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                                .fillMaxWidth()
                                .staggeredEntrance(4, enabled = entranceActive)
                        ) {
                            ClickableText(
                                text = fullDesc,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                ),
                                maxLines = if (isDescExpanded) Int.MAX_VALUE else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                                onClick = { offset ->
                                    val urlAnnotations = fullDesc.getStringAnnotations(tag = "URL", start = offset, end = offset)
                                    if (urlAnnotations.isNotEmpty()) {
                                        val url = urlAnnotations.first().item
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
                                            context.startActivity(intent)
                                        } catch (e: Exception) {}
                                    } else {
                                        isDescExpanded = !isDescExpanded
                                    }
                                }
                            )
                            CopyContentButton("简介", description.text)
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(4.dp)) }
                
                // Collection Entry Card
                if (collectionEpisodes.isNotEmpty()) {
                    item {
                        val currentEpIndex = collectionEpisodes.indexOfFirst { it.aid == videoInfo.aid || (it.bvid.isNotBlank() && it.bvid == videoInfo.bvid) }
                        val epCountText = if (currentEpIndex != -1) "第 ${currentEpIndex + 1}/${collectionEpisodes.size} 集" else "共 ${collectionEpisodes.size} 集"
                        Button(
                            onClick = onCollectionClick,
                            modifier = Modifier
                                .adaptiveTransformedHeight(this, transformationSpec)
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .staggeredEntrance(5, enabled = entranceActive),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.VideoLibrary,
                                    contentDescription = "Collection",
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = "合集 · ${collection?.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = epCountText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(2.dp)) }
                }

                // 6. Play Button
                item {
                    Button(
                        onClick = { onPlayClick() },
                        onLongClick = { onPlayLongClick() },
                        modifier = Modifier
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .fillMaxWidth().padding(horizontal = 8.dp)
                            .staggeredEntrance(6, enabled = entranceActive),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        icon = {Icon(imageVector = Icons.Filled.PlayCircleOutline, contentDescription = null)},
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("播放视频")
                    }
                }
                item { Spacer(modifier = Modifier.height(1.dp)) }
                // 7. Triple Actions
                item {
                    val isLiked = videoInfo.stats?.liked == true
                    val isCoined = (videoInfo.stats?.coined ?: 0) > 0
                    val isFav = videoInfo.stats?.favoured == true
                    
                    val likeInteractionSource = remember { MutableInteractionSource() }
                    val coinInteractionSource = remember { MutableInteractionSource() }
                    val favInteractionSource = remember { MutableInteractionSource() }
                    
                    val isLikePressed by likeInteractionSource.collectIsPressedAsState()
                    val tripleProgress = remember { Animatable(0f) }
                    val view = LocalView.current
                    
                    LaunchedEffect(isLikePressed) {
                        if (isLikePressed) {
                            delay(300)
                            val vibrateJob = launch {
                                while (tripleProgress.value < 1f) {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    delay(75)
                                }
                            }
                            tripleProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 3000, easing = LinearEasing)
                            )
                            vibrateJob.cancel()
                            if (tripleProgress.value >= 1f) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                onTripleClick()
                            }
                        } else {
                            if (tripleProgress.value > 0f && tripleProgress.value < 1f) {
                                tripleProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(
                                        durationMillis = (tripleProgress.value * 1000).toInt().coerceAtLeast(100),
                                        easing = FastOutSlowInEasing
                                    )
                                )
                            } else if (tripleProgress.value >= 1f) {
                                tripleProgress.snapTo(0f)
                            }
                        }
                    }

                    // Calculate color and shake based on tripleProgress
                    val p = tripleProgress.value
                    val amplitude = if (p < 0.9f) 4f * p else 4f * (1f - p) * 10f
                    val shakeOffset = if (p > 0f && p < 1f) (kotlin.math.sin(p * Math.PI * 50) * amplitude).toFloat().dp else 0.dp
                    val blendedContainerColor = lerp(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.primary, p)
                    val blendedContentColor = lerp(MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.onPrimary, p)

                    val likeCornerRadius by animateDpAsState(if (isLiked) 16.dp else 26.dp, label = "likeShape")
                    val coinCornerRadius by animateDpAsState(if (isCoined) 16.dp else 26.dp, label = "coinShape")
                    val favCornerRadius by animateDpAsState(if (isFav) 16.dp else 26.dp, label = "favShape")

                    val baseLikeContainerColor by animateColorAsState(if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer, label = "likeColor")
                    val baseCoinContainerColor by animateColorAsState(if (isCoined) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer, label = "coinColor")
                    val baseFavContainerColor by animateColorAsState(if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer, label = "favColor")

                    val baseLikeContentColor by animateColorAsState(if (isLiked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, label = "likeContentColor")
                    val baseCoinContentColor by animateColorAsState(if (isCoined) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, label = "coinContentColor")
                    val baseFavContentColor by animateColorAsState(if (isFav) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, label = "favContentColor")
                    
                    val likeContainerColor = if (p > 0f && !isLiked) blendedContainerColor else baseLikeContainerColor
                    val coinContainerColor = if (p > 0f && !isCoined) blendedContainerColor else baseCoinContainerColor
                    val favContainerColor = if (p > 0f && !isFav) blendedContainerColor else baseFavContainerColor
                    
                    val likeContentColor = if (p > 0f && !isLiked) blendedContentColor else baseLikeContentColor
                    val coinContentColor = if (p > 0f && !isCoined) blendedContentColor else baseCoinContentColor
                    val favContentColor = if (p > 0f && !isFav) blendedContentColor else baseFavContentColor

                    ButtonGroup(
                        modifier = Modifier
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                            .fillMaxWidth()
                            .staggeredEntrance(7, enabled = entranceActive),
                    ) {
                        FilledIconButton(
                            onClick = { if (tripleProgress.value == 0f) onLikeClick() },
                            interactionSource = likeInteractionSource,
                            modifier = Modifier.animateWidth(likeInteractionSource).size(52.dp),
                            shapes = IconButtonDefaults.animatedShapes(shape = RoundedCornerShape(likeCornerRadius)),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = likeContainerColor,
                                contentColor = likeContentColor
                            )
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    painterResource(id = R.drawable.icon_like_0), 
                                    contentDescription = "Like",
                                    modifier = Modifier.offset(x = shakeOffset, y = shakeOffset)
                                )
                                Text(
                                    text = formatCount(videoInfo.stats?.like ?: 0),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
                                )
                            }
                        }
                        
                        FilledIconButton(
                            onClick = onCoinClick,
                            interactionSource = coinInteractionSource,
                            modifier = Modifier.animateWidth(coinInteractionSource).size(52.dp),
                            shapes = IconButtonDefaults.animatedShapes(shape = RoundedCornerShape(coinCornerRadius)),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = coinContainerColor,
                                contentColor = coinContentColor
                            )
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    painterResource(id = R.drawable.icon_coin_0), 
                                    contentDescription = "Coin",
                                    modifier = Modifier.offset(x = shakeOffset, y = shakeOffset)
                                )
                                Text(
                                    text = formatCount(videoInfo.stats?.coin ?: 0),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
                                )
                            }
                        }
                        
                        FilledIconButton(
                            onClick = onFavClick,
                            interactionSource = favInteractionSource,
                            modifier = Modifier.animateWidth(favInteractionSource).size(52.dp),
                            shapes = IconButtonDefaults.animatedShapes(shape = RoundedCornerShape(favCornerRadius)),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = favContainerColor,
                                contentColor = favContentColor
                            )
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    painterResource(id = R.drawable.icon_fav_0), 
                                    contentDescription = "Fav",
                                    modifier = Modifier.offset(x = shakeOffset, y = shakeOffset)
                                )
                                Text(
                                    text = formatCount(videoInfo.stats?.favorite ?: 0),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
                                )
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(1.dp)) }

                // Watch Later Button
                item {
                    val context = LocalContext.current
                    Button(
                        onClick = onWatchLaterClick,
                        modifier = Modifier
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .fillMaxWidth().padding(horizontal = 8.dp)
                            .staggeredEntrance(8, enabled = entranceActive),
                        icon = { Icon(Icons.Default.Schedule, contentDescription = "Watch Later", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface) },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Text("添加到稍后再看")
                    }
                }
                
                item { Spacer(modifier = Modifier.height(1.dp)) }
                
                // Cache Button
                item {
                    Button(
                        onClick = onCacheClick,
                        modifier = Modifier
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .fillMaxWidth().padding(horizontal = 8.dp)
                            .staggeredEntrance(9, enabled = entranceActive),
                        icon = { Icon(Icons.Default.Download, contentDescription = "Cache", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface) },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Text("缓存")
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }

            }
        }
    }
}

@Composable
fun VideoCommentsPage(
    replies: List<Reply>, 
    replyCount: Int,
    replyErrorMessage: String?,
    focusedReplyId: Long = 0L,
    focusRequester: FocusRequester,
    navController: NavHostController,
    onLoadMore: () -> Unit,
    onClick: (Reply) -> Unit,
    onLikeClick: (Reply) -> Unit,
    onReplyClick: (Reply) -> Unit,
    onSendCommentClick: () -> Unit,
    onRemove: (Reply) -> Unit,
    onTopChanged: (Reply, Boolean) -> Unit = { _, _ -> },
    isPageVisible: Boolean = true,
    isReplyLoading: Boolean = false,
    hasMoreReplies: Boolean = true
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val focusedReplyIndex = remember(replies, focusedReplyId) {
        replies.indexOfFirst { it.rpid == focusedReplyId }
    }
    val entranceActive = rememberEntranceWindow(trigger = replies.isNotEmpty())
    var focusConsumed by rememberSaveable(focusedReplyId) { mutableStateOf(false) }
    LaunchedEffect(focusedReplyId, focusedReplyIndex, isPageVisible) {
        if (isPageVisible && !focusConsumed && focusedReplyId > 0L && focusedReplyIndex >= 0) {
            listState.scrollToItem(focusedReplyIndex + 2)
            focusConsumed = true
        }
    }
    ReplyPaginationEffect(
        listState = listState,
        lastReplyId = replies.lastOrNull()?.rpid,
        enabled = isPageVisible,
        canLoad = hasMoreReplies && !isReplyLoading && replyErrorMessage == null,
        onLoadMore = onLoadMore
    )

    ScreenScaffold(scrollState = listState, modifier = Modifier.focusRequester(focusRequester)) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding
        , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)) {
            item {
                ListHeader(
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec)
                        .staggeredEntrance(0, enabled = entranceActive),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                ){
                    Text(
                        "评论(${formatCount(replyCount)})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Button(
                    onClick = onSendCommentClick,
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec)
                        .staggeredEntrance(1, enabled = entranceActive),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    icon = {Icon(imageVector = Icons.Filled.Edit, contentDescription = null)},
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("发布评论", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (replyErrorMessage != null && replies.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable { onLoadMore() },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(
                                painter = painterResource(R.drawable.bili_2233_fail),
                                contentDescription = "Error",
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-15).dp)
                            )
                            Text(
                                text = "加载失败，点击重试",
                                modifier = Modifier.fillMaxWidth().offset(y = (-10).dp),
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                items(count = replies.size, key = { replies[it].rpid }) { index ->
                    ReplyCard(
                        reply = replies[index],
                        highlighted = replies[index].rpid == focusedReplyId,
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier.animateItem().adaptiveTransformedHeight(this, transformationSpec)
                            .staggeredEntrance(index + 2, enabled = entranceActive && index < 6),
                        navController = navController,
                        replyType = ReplyApi.REPLY_TYPE_VIDEO,
                        onRemove = { onRemove(replies[index]) },
                        onTopChanged = onTopChanged,
                        onLikeClick = { onLikeClick(replies[index]) },
                        onClick = { onClick(replies[index]) },
                        onReplyClick = { onReplyClick(replies[index]) }
                    )
                }
            }
            if (replyErrorMessage != null && replies.isNotEmpty()) {
                item {
                    Text(
                        text = "加载失败，点击重试",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onLoadMore).padding(12.dp)
                    )
                }
            } else if (isReplyLoading) {
                item { CircularProgressIndicator(modifier = Modifier.size(24.dp)) }
            }
        }
    }
}

@Composable
fun VideoRelatedPage(
    relatedVideos: List<VideoCard>, 
    focusRequester: FocusRequester,
    navController: NavHostController
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val context = LocalContext.current
    val entranceActive = rememberEntranceWindow(trigger = relatedVideos.isNotEmpty())

    ScreenScaffold(scrollState = listState, modifier = Modifier.focusRequester(focusRequester)) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding
        , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)) {
            item {
                ListHeader(modifier = Modifier.staggeredEntrance(0, enabled = entranceActive)) {
                    Text(
                        "相关推荐",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            items(relatedVideos.size) { index ->
                RecommendVideoCard(
                    item = relatedVideos[index],
                    onClick = { 
                        navController.navigateToVideoDetail(
                            relatedVideos[index].bvid,
                            relatedVideos[index].aid,
                            relatedVideos[index].toPreview()
                        )
                    },
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec)
                        .staggeredEntrance(index + 1, enabled = entranceActive && index < 6),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                )
            }
        }
    }
}

/**
 * 首屏骨架：有点击处带来的预览信息时，直接画真封面 + 真标题 + 小转圈。
 *
 * 刻意复用与 [VideoInfoPage] 完全相同的容器（ScreenScaffold + TransformingLazyColumn）
 * 与相同的 item 顺序 / 修饰符，因此骨架和真实内容的位置逐像素对齐，
 * 加载完成切换时封面与标题不会跳动。
 */
@Composable
private fun VideoDetailSkeleton(preview: VideoPreview) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = contentPadding,
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)
        ) {
            // 与 VideoInfoPage 一致：顶部 20dp 热区
            item {
                Spacer(modifier = Modifier.fillMaxWidth().height(20.dp))
            }
            // 1. 封面
            item {
                val secureCover = preview.cover.replace("http://", "https://")
                val coverUrl = if (secureCover.contains("@")) secureCover else "${secureCover}@480w_270h_1c.webp"
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(coverUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .adaptiveTransformedHeight(this, transformationSpec)
                        .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                        .fillMaxWidth(0.95f)
                        .height(120.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            }
            // 2. 标题
            item {
                if (preview.title.isNotEmpty()) {
                    Text(
                        text = preview.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                            .fillMaxWidth()
                    )
                }
            }
            // 3. 加载指示，占住 UP 主胶囊的位置，避免内容到位时整页上跳
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .adaptiveTransformedHeight(this, transformationSpec),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}
