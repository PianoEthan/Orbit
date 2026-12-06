package com.qx.orbit.bili.presentation

import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Build
import android.view.InputDevice
import android.view.MotionEvent
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Recommend
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import com.qx.orbit.bili.presentation.util.navigateToVideoDetail
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.presentation.util.toPreview
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.PullToRefreshBox
import androidx.wear.compose.material3.PullToRefreshState
import androidx.wear.compose.material3.RevealValue
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwipeToReveal
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.rememberRevealState
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import com.qx.orbit.bili.R
import com.qx.orbit.bili.data.model.PlayerData
import com.qx.orbit.bili.data.model.Reply
import com.qx.orbit.bili.data.model.VideoCard
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.presentation.about.AboutScreen
import com.qx.orbit.bili.presentation.FollowListScreen
import com.qx.orbit.bili.presentation.viewmodel.FollowListViewModel
import com.qx.orbit.bili.presentation.viewmodel.BangumiDetailViewModel
import com.qx.orbit.bili.presentation.viewmodel.CinemaViewModel
import com.qx.orbit.bili.data.api.BangumiApi
import com.qx.orbit.bili.presentation.player.PlayerScreen
import com.qx.orbit.bili.presentation.settings.SettingLoginStatusScreen
import com.qx.orbit.bili.presentation.settings.AccountManagementScreen
import com.qx.orbit.bili.presentation.settings.SettingPreferenceScreen
import com.qx.orbit.bili.presentation.settings.SettingApsisPlayerScreen
import com.qx.orbit.bili.presentation.settings.SettingUIScreen
import com.qx.orbit.bili.presentation.settings.SettingVideoRenderScreen
import com.qx.orbit.bili.presentation.settings.SettingDanmakuEngineScreen
import com.qx.orbit.bili.presentation.settings.SettingCacheLocationScreen
import com.qx.orbit.bili.presentation.settings.OneFingerZoomTutorialScreen
import com.qx.orbit.bili.presentation.settings.SettingsScreen
import com.qx.orbit.bili.presentation.settings.SettingPlayerChooseScreen
import com.qx.orbit.bili.presentation.settings.SettingVideoQualityScreen
import com.qx.orbit.bili.presentation.settings.PlayerCustomizationScreen
import com.qx.orbit.bili.presentation.theme.OrbitTheme
import com.qx.orbit.bili.presentation.ui.components.LevelIcon
import com.qx.orbit.bili.presentation.ui.components.RecommendVideoCard
import com.qx.orbit.bili.presentation.ui.components.ShizukuActivationDialog
import com.qx.orbit.bili.presentation.ui.components.ShizukuNotInstalledDialog
import com.qx.orbit.bili.presentation.ui.components.ShizukuPermissionDialog
import com.qx.orbit.bili.presentation.ui.components.UserAvatar
import com.qx.orbit.bili.presentation.ui.components.UserNameText
import com.qx.orbit.bili.presentation.ui.components.WysAlertDialog
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.viewmodel.DynamicFeedViewModel
import com.qx.orbit.bili.presentation.viewmodel.MainViewModel
import com.qx.orbit.bili.presentation.viewmodel.ReplyDetailViewModel
import com.qx.orbit.bili.presentation.viewmodel.SearchViewModel
import com.qx.orbit.bili.presentation.viewmodel.TabMode
import com.qx.orbit.bili.presentation.viewmodel.UserSpaceViewModel
import com.qx.orbit.bili.util.AppConfig
import com.qx.orbit.bili.util.SharedPreferencesUtil
import com.qx.orbit.bili.util.ShizukuUtils
import com.qx.orbit.bili.util.VideoDownloadManager
import rikka.shizuku.Shizuku
import kotlin.math.roundToInt
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import androidx.wear.compose.material3.SurfaceTransformation
import com.qx.orbit.bili.presentation.settings.SettingPlayerEngineScreen
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.viewmodel.FavoriteFolderViewModel
import com.qx.orbit.bili.presentation.viewmodel.FavoriteDetailViewModel
import com.qx.orbit.bili.presentation.viewmodel.HistoryViewModel
import com.qx.orbit.bili.presentation.viewmodel.WatchLaterViewModel

class MainActivity : ComponentActivity() {
    private val simulatedRotaryHandlers = linkedMapOf<Int, (Float) -> Boolean>()
    private var nextSimulatedRotaryHandlerId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        window.setFlags(
            android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
            android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        CookieManager.init(this)
        SharedPreferencesUtil.init(this)
        AppConfig.init(this)
        VideoDownloadManager.init(this)
        com.qx.orbit.bili.util.LocalPlaybackHistoryStore.init(this)
        setContent {
            WearApp()
        }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_SCROLL &&
            event.isFromSource(InputDevice.SOURCE_CLASS_POINTER)
        ) {
            val delta = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
            if (delta != 0f && dispatchSimulatedRotaryInput(delta)) {
                return true
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    fun registerSimulatedRotaryHandler(handler: (Float) -> Boolean): Int {
        val id = ++nextSimulatedRotaryHandlerId
        simulatedRotaryHandlers[id] = handler
        return id
    }

    fun unregisterSimulatedRotaryHandler(id: Int) {
        simulatedRotaryHandlers.remove(id)
    }

    private fun dispatchSimulatedRotaryInput(delta: Float): Boolean {
        return simulatedRotaryHandlers.values.toList().asReversed().any { handler ->
            handler(delta)
        }
    }
}

@Composable
fun WearApp(viewModel: MainViewModel = viewModel()) {
    OrbitTheme {
        val context = LocalContext.current
        var showShizukuDialog by remember { mutableStateOf(false) }
        var showShizukuNotInstalled by remember { mutableStateOf(false) }
        var showShizukuActivation by remember { mutableStateOf(false) }

        val storagePermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val granted = permissions.entries.all { it.value }
            if (granted) {
                // Permissions granted
            }
        }

        LaunchedEffect(Unit) {
            val hasDeclined = SharedPreferencesUtil.getBoolean("shizuku_declined", false)
            val cacheLocation = SharedPreferencesUtil.getString("cache_location", "internal")
            if (cacheLocation == "external") {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        storagePermissionLauncher.launch(
                            arrayOf(
                                android.Manifest.permission.READ_EXTERNAL_STORAGE,
                                android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                            )
                        )
                    }
                } else {
                    if (!ShizukuUtils.hasManageExternalStoragePermission(context) && !hasDeclined && !ShizukuUtils.isShizukuAuthorized()) {
                        showShizukuDialog = true
                    }
                }
            }
        }

        ShizukuPermissionDialog(
            show = showShizukuDialog,
            onDismissRequest = {
                    showShizukuDialog = false
                    SharedPreferencesUtil.putBoolean("shizuku_declined", true)
            },
            context = context,
            onConfirmAuth = {
                showShizukuDialog = false
                if (!ShizukuUtils.isShizukuAvailable()) {
                    if (ShizukuUtils.getShizukuVersionName(context) != null) {
                        showShizukuActivation = true
                    } else {
                        showShizukuNotInstalled = true
                    }
                } else {
                    try {
                        Shizuku.requestPermission(0)
                    } catch (e: Exception) {
                        ShizukuUtils.openShizukuManager(context)
                    }
                }
            }
        )

        ShizukuNotInstalledDialog(show = showShizukuNotInstalled, onDismissRequest = { showShizukuNotInstalled = false })


        ShizukuActivationDialog(
            show = showShizukuActivation,
            onDismissRequest = { showShizukuActivation = false },
            context = context,
            onShowNotInstalled = { showShizukuNotInstalled = true }
        )

        // Shizuku permission listener
        LaunchedEffect(Unit) {
            val listener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    ShizukuUtils.grantManageExternalStorage(context)
                }
            }
            Shizuku.addRequestPermissionResultListener(listener)
        }

        val navController = rememberSwipeDismissableNavController()
        val currentBackStackEntry by navController.currentBackStackEntryFlow.collectAsState(initial = navController.currentBackStackEntry)
        val currentRoute = currentBackStackEntry?.destination?.route
        
        val isMiWatch5 = Build.MODEL == "M2505W1" || Build.MODEL == "M2501W1"
        val isPlayerRoute = currentRoute?.startsWith("player/") == true
        val initialAudioPlayer = remember(currentBackStackEntry) {
            com.qx.orbit.bili.presentation.util.decodePlayerRouteData(
                currentBackStackEntry?.arguments?.getString("playerDataJson").orEmpty()
            )?.audioUrl == "audio"
        }
        val audioPlayerState = remember(currentBackStackEntry) {
            currentBackStackEntry?.savedStateHandle?.getStateFlow("audioPlayerMode", initialAudioPlayer)
        }
        val isAudioPlayer = audioPlayerState?.collectAsState()?.value ?: initialAudioPlayer
        val isSwipeEnabled = com.qx.orbit.bili.presentation.util.wearSwipeEnabled(
            AppConfig.systemBackOnly, isMiWatch5, isPlayerRoute, isAudioPlayer
        )
        
        val canGoBack = remember(currentBackStackEntry) {
            navController.previousBackStackEntry != null
        }
        val backHandlerEnabled = canGoBack && !isSwipeEnabled && (!isPlayerRoute || isAudioPlayer)
        
        BackHandler(enabled = backHandlerEnabled) {
            navController.popBackStack()
        }
        
        AppScaffold(timeText = { WysTimeText() }) {
            SwipeDismissableNavHost(
                navController = navController,
                startDestination = "home",
                userSwipeEnabled = isSwipeEnabled,
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            ) {
            composable("home") {
                HomeScreen(viewModel, navController)
            }
            composable(
                "dynamic_detail/{id}?commentRootId={commentRootId}&commentReplyId={commentReplyId}",
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType },
                    navArgument("commentRootId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                    navArgument("commentReplyId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    }
                )
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getString("id") ?: ""
                DynamicDetailScreen(
                    dynamicId = id,
                    navController = navController,
                    commentRootId = backStackEntry.arguments?.getLong("commentRootId") ?: 0L,
                    commentReplyId = backStackEntry.arguments?.getLong("commentReplyId") ?: 0L
                )
            }
            composable(
                "opus_detail/{id}?commentRootId={commentRootId}&commentReplyId={commentReplyId}",
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType },
                    navArgument("commentRootId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                    navArgument("commentReplyId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    }
                )
            ) { backStackEntry ->
                val idStr = backStackEntry.arguments?.getString("id") ?: ""
                val id = idStr.toLongOrNull() ?: 0L
                OpusDetailScreen(
                    opusId = id,
                    navController = navController,
                    commentRootId = backStackEntry.arguments?.getLong("commentRootId") ?: 0L,
                    commentReplyId = backStackEntry.arguments?.getLong("commentReplyId") ?: 0L
                )
            }
            composable(
                "article_detail/{id}?commentRootId={commentRootId}&commentReplyId={commentReplyId}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("commentRootId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                    navArgument("commentReplyId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    }
                )
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getLong("id") ?: 0L
                ArticleDetailScreen(
                    articleId = id,
                    navController = navController,
                    commentRootId = backStackEntry.arguments?.getLong("commentRootId") ?: 0L,
                    commentReplyId = backStackEntry.arguments?.getLong("commentReplyId") ?: 0L
                )
            }
            composable(
                "live_room/{roomId}",
                arguments = listOf(
                    navArgument("roomId") { type = NavType.LongType }
                )
            ) { backStackEntry ->
                val roomId = backStackEntry.arguments?.getLong("roomId") ?: 0L
                LiveDetailScreen(roomId = roomId, navController = navController)
            }
            composable(
                "detail/{bvid}/{aid}?commentRootId={commentRootId}&commentReplyId={commentReplyId}",
                arguments = listOf(
                    navArgument("bvid") { type = NavType.StringType },
                    navArgument("aid") { type = NavType.LongType },
                    navArgument("commentRootId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                    navArgument("commentReplyId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    }
                )
            ) { backStackEntry ->
                val bvid = backStackEntry.arguments?.getString("bvid") ?: ""
                val aid = backStackEntry.arguments?.getLong("aid") ?: 0L
                val commentRootId = backStackEntry.arguments?.getLong("commentRootId") ?: 0L
                val commentReplyId = backStackEntry.arguments?.getLong("commentReplyId") ?: 0L
                VideoDetailScreen(
                    navController = navController,
                    bvid = bvid,
                    aid = aid,
                    commentRootId = commentRootId,
                    commentReplyId = commentReplyId
                )
            }
            composable(
                "bangumi_detail/{media_id}",
                arguments = listOf(
                    navArgument("media_id") { type = NavType.LongType }
                )
            ) { backStackEntry ->
                val mediaId = backStackEntry.arguments?.getLong("media_id") ?: 0L
                BangumiDetailScreen(navController = navController, mediaId = mediaId)
            }
                composable("cinema") {
                    val cinemaViewModel: CinemaViewModel = viewModel()
                    CinemaScreen(viewModel = cinemaViewModel, navController = navController)
                }
                composable(
                    "cinema_detail/{season_id}",
                    arguments = listOf(navArgument("season_id") { type = NavType.LongType })
                ) { entry ->
                    val seasonId = entry.arguments?.getLong("season_id") ?: 0L
                    val detailViewModel: BangumiDetailViewModel = viewModel(factory = viewModelFactory {
                        initializer {
                            BangumiDetailViewModel(
                                loadBangumi = { BangumiApi.getBangumi(it, seasonIdOnly = true) },
                                contentLabel = "影视"
                            )
                        }
                    })
                    BangumiDetailScreen(navController = navController, mediaId = seasonId, viewModel = detailViewModel)
                }
                composable("search") {
                    SearchInputScreen(navController = navController)
                }
                composable("search_result/{query}") { backStackEntry ->
                    val query = backStackEntry.arguments?.getString("query") ?: ""
                    val searchViewModel: SearchViewModel = viewModel()
                    SearchResultScreen(viewModel = searchViewModel, query = query, navController = navController)
                }
                composable("follow_list") {
                    val followListViewModel: FollowListViewModel = viewModel()
                    FollowListScreen(viewModel = followListViewModel, navController = navController)
                }
                composable("follow_cinema") {
                    val followListViewModel: FollowListViewModel = viewModel(factory = viewModelFactory {
                        initializer { FollowListViewModel(followType = 2) }
                    })
                    FollowListScreen(viewModel = followListViewModel, navController = navController)
                }
                composable(
                    "following_list/{mid}",
                    arguments = listOf(navArgument("mid") { type = NavType.LongType })
                ) { entry ->
                    FollowingListScreen(
                        mid = entry.arguments?.getLong("mid") ?: 0L,
                        navController = navController
                    )
                }
                composable("favorite_folders") {
                    val favoriteFolderViewModel: FavoriteFolderViewModel = viewModel()
                    FavoriteFoldersScreen(viewModel = favoriteFolderViewModel, navController = navController)
                }
                composable("favorite_detail/{fid}/{mid}") { backStackEntry ->
                    val fid = backStackEntry.arguments?.getString("fid")?.toLongOrNull() ?: 0L
                    val favoriteDetailViewModel: FavoriteDetailViewModel = viewModel()
                    FavoriteDetailScreen(viewModel = favoriteDetailViewModel, navController = navController, fid = fid)
                }
                composable("history") {
                    val historyViewModel: HistoryViewModel = viewModel()
                    HistoryScreen(viewModel = historyViewModel, navController = navController)
                }
            composable("watch_later") {
                val watchLaterViewModel: WatchLaterViewModel = viewModel()
                WatchLaterScreen(viewModel = watchLaterViewModel, navController = navController)
            }
            composable("message_center") {
                MessageCenterScreen(navController = navController)
            }
            composable(
                "notification/{type}?replyBatchId={replyBatchId}",
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("replyBatchId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    }
                )
            ) { backStackEntry ->
                NotificationScreen(
                    typeValue = backStackEntry.arguments?.getString("type").orEmpty(),
                    navController = navController
                )
            }
            composable(
                "private_chat/{talkerId}",
                arguments = listOf(navArgument("talkerId") { type = NavType.LongType })
            ) { backStackEntry ->
                PrivateChatScreen(
                    talkerId = backStackEntry.arguments?.getLong("talkerId") ?: 0L
                )
            }
                composable("reply_detail") { entry ->
                    var reply = entry.savedStateHandle.get<Reply>("reply")
                    if (reply == null) {
                        reply = navController.previousBackStackEntry?.savedStateHandle?.get<Reply>("reply")
                        if (reply != null) {
                            entry.savedStateHandle.set("reply", reply)
                        }
                    }
                    val replyDetailViewModel: ReplyDetailViewModel = viewModel()
                    if (reply != null) {
                        ReplyDetailScreen(reply = reply, viewModel = replyDetailViewModel, navController = navController)
                    }
                }
                composable("login") {
                    LoginScreen(
                        navController = navController,
                        onLoginSuccess = {
                            viewModel.fetchNavInfo()
                            viewModel.loadMore(reset = true)
                        }
                    )
                }
            composable(
                "player/{playerDataJson}",
                arguments = listOf(
                    navArgument("playerDataJson") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val previousEntry = remember { navController.previousBackStackEntry }
                val rawArg = backStackEntry.arguments?.getString("playerDataJson") ?: ""
                val playerData = remember(rawArg) {
                    com.qx.orbit.bili.presentation.util.decodePlayerRouteData(rawArg) ?: PlayerData(aid = 0L)
                }
                PlayerScreen(
                    initialData = playerData,
                    onAudioPlayerModeChanged = { backStackEntry.savedStateHandle["audioPlayerMode"] = it },
                    onBack = { navController.popBackStack() },
                    onDisposeAction = { epid, progress ->
                        previousEntry?.savedStateHandle?.set("updatedEpid", epid)
                        previousEntry?.savedStateHandle?.set("updatedProgress", progress)
                    }
                )
            }
            composable(
                "user_space/{mid}",
                arguments = listOf(
                    navArgument("mid") { type = NavType.LongType }
                )
            ) { backStackEntry ->
                val mid = backStackEntry.arguments?.getLong("mid") ?: 0L
                val userSpaceViewModel: UserSpaceViewModel = viewModel()
                UserSpaceScreen(mid = mid, viewModel = userSpaceViewModel, navController = navController)
            }
            composable("download_manager") {
                DownloadManagerScreen(navController = navController)
            }
            composable(
                "video_download_progress/{downloadId}",
                arguments = listOf(
                    navArgument("downloadId") { type = NavType.LongType }
                )
            ) { backStackEntry ->
                val downloadId = backStackEntry.arguments?.getLong("downloadId") ?: 0L
                VideoDownloadForegroundScreen(navController = navController, downloadId = downloadId)
            }
            composable("settings_main") {
                SettingsScreen(navController = navController)
            }
            composable("account_management") {
                AccountManagementScreen(navController = navController)
            }
            composable("settings_player_choose") {
                SettingPlayerChooseScreen(navController = navController)
            }
            composable("settings_apsis_player") {
                SettingApsisPlayerScreen(navController = navController)
            }
            composable("settings_player_customization") {
                PlayerCustomizationScreen(onBack = { navController.popBackStack() })
            }
            composable("settings_video_render") {
                SettingVideoRenderScreen(navController = navController)
            }
            composable("settings_danmaku_engine") {
                SettingDanmakuEngineScreen(navController = navController)
            }
            composable("settings_player_engine") {
                SettingPlayerEngineScreen(navController = navController)
            }
            composable("settings_video_quality") {
                SettingVideoQualityScreen(navController = navController)
            }
            composable("settings_cache_location") {
                SettingCacheLocationScreen(navController = navController)
            }
            composable("one_finger_zoom_tutorial") {
                OneFingerZoomTutorialScreen(navController = navController)
            }
            composable("settings_ui") {
                SettingUIScreen(navController = navController)
            }
            composable("settings_preference") {
                SettingPreferenceScreen(navController = navController)
            }
            composable("settings_login_status") {
                SettingLoginStatusScreen(navController = navController)
            }
            composable("about") {
                AboutScreen(navController = navController)
            }
        }
    }
    }
}

@Composable
fun HomeScreen(viewModel: MainViewModel, navController: NavHostController) {
    val currentTab by viewModel.currentTab.collectAsState()
    val videoList by viewModel.videoList.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val navInfo by viewModel.navInfo.collectAsState()
    val accountState by CookieManager.accountState.collectAsState()
    var showTabMenu by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(showTabMenu) {
        if (!showTabMenu) {
            try {
                focusRequester.requestFocus()
            } catch (e: Exception) {
                // Ignore focus exceptions
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (currentTab == TabMode.DYNAMIC) {
            val dynamicViewModel: DynamicFeedViewModel = viewModel()
            DynamicFeedScreen(
                viewModel = dynamicViewModel,
                focusRequester = focusRequester,
                navController = navController,
                onTabClick = { showTabMenu = true }
            )
        } else {
            RecommendScreen(
                currentTab = currentTab,
                videoList = videoList,
                isLoading = isLoading,
                isRefreshing = isRefreshing,
                errorMessage = errorMessage,
                focusRequester = focusRequester,
                navController = navController,
                onLoadMore = { viewModel.loadMore() },
                onRefresh = { viewModel.refresh() },
                onTabClick = { showTabMenu = true },
                onRemoveVideo = { viewModel.removeAndDislikeVideo(it) }
            )
        }

            AnimatedVisibility(
                visible = showTabMenu,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                modifier = Modifier.fillMaxSize().zIndex(1f)
            ) {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    val menuListState = rememberTransformingLazyColumnState()
                    val menuFocusRequester = remember { FocusRequester() }
                    val menuTransformationSpec = rememberTransformationSpec()
                    val isRound = LocalScreenRound.current

                    LaunchedEffect(showTabMenu) {
                        if (showTabMenu) {
                            if (navInfo == null || !navInfo!!.isLogin) {
                                viewModel.fetchNavInfo()
                            }
                            try { menuFocusRequester.requestFocus() } catch (_: Exception) {}
                        }
                    }

                    ScreenScaffold(
                        scrollState = menuListState,
                        modifier = Modifier.focusRequester(menuFocusRequester)
                    ) { contentPadding ->
                        TransformingLazyColumn(
                            state = menuListState,
                            contentPadding = contentPadding,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxSize()
                        , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(menuListState)) {
                            item {
                                ListHeader(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showTabMenu = false }
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(imageVector = Icons.Default.KeyboardArrowUp, contentDescription = "Menu", tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(1.dp))
                                        Text(text = "菜单", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            item {
                                if (navInfo != null && navInfo!!.isLogin) {
                                    Button(
                                        onClick = {
                                            showTabMenu = false
                                            navController.navigate("user_space/${navInfo!!.mid}")
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .adaptiveTransformedHeight(this, menuTransformationSpec),
                                        contentPadding = PaddingValues(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 14.dp),
                                        transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                    ) {
                                        UserAvatar(
                                            avatarUrl = navInfo!!.face ?: "",
                                            officialRole = 0,
                                            modifier = Modifier.size(36.dp),
                                            isVip = (navInfo!!.vip?.vipType ?: 0) > 0
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(verticalArrangement = Arrangement.Center) {
                                            UserNameText(
                                                name = navInfo!!.uname ?: "",
                                                isVip = (navInfo!!.vip?.vipType ?: 0) > 0,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val level = navInfo!!.level_info?.current_level ?: 0
                                            LevelIcon(
                                                level = level,
                                                isSenior = navInfo!!.is_senior_member == 1,
                                                modifier = Modifier.height(16.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            showTabMenu = false
                                            navController.navigate("login")
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .adaptiveTransformedHeight(this, menuTransformationSpec),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                    ) {
                                        Icon(imageVector = Icons.Default.AccountCircle, contentDescription = "登录")
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("登录")
                                    }
                                }
                            }
                            if (accountState.accounts.isNotEmpty()) {
                                item {
                                    Button(
                                        onClick = {
                                            showTabMenu = false
                                            navController.navigate("account_management")
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .adaptiveTransformedHeight(this, menuTransformationSpec),
                                        transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PersonAdd,
                                            modifier = Modifier.size(20.dp),
                                            contentDescription = "账号管理"
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("账号管理")
                                    }
                                }
                            }
                            item {
                                Button(
                                    onClick = {
                                        showTabMenu = false
                                        navController.navigate("search")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    Icon(imageVector = Icons.Default.Search, modifier = Modifier.size(20.dp), contentDescription = "搜索")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("搜索")
                                }
                            }
                            if (navInfo?.isLogin == true) {
                                item {
                                    Button(
                                        onClick = {
                                            showTabMenu = false
                                            navController.navigate("following_list/${navInfo!!.mid}")
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                            .adaptiveTransformedHeight(this, menuTransformationSpec),
                                        transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                    ) {
                                        Icon(Icons.Default.People, modifier = Modifier.size(20.dp), contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("关注列表")
                                    }
                                }
                                item {
                                    Button(
                                        onClick = {
                                            showTabMenu = false
                                            navController.navigate("message_center")
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .adaptiveTransformedHeight(this, menuTransformationSpec),
                                        transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mail,
                                            modifier = Modifier.size(20.dp),
                                            contentDescription = "消息中心"
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("消息")
                                    }
                                }
                            }
                            items(TabMode.entries.size) { index ->
                                val tab = TabMode.entries[index]
                                Button(
                                    onClick = {
                                        viewModel.switchTab(tab)
                                        showTabMenu = false
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    when (tab) {
                                        TabMode.RECOMMEND -> {
                                            Icon(
                                                imageVector = Icons.Default.Recommend,
                                                modifier = Modifier.size(20.dp),
                                                contentDescription = tab.title
                                            )
                                        }
                                        TabMode.POPULAR -> {
                                            Icon(
                                                imageVector = Icons.Default.LocalFireDepartment,
                                                modifier = Modifier.size(20.dp),
                                                contentDescription = tab.title
                                            )
                                        }
                                        else -> {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Article,
                                                modifier = Modifier.size(20.dp),
                                                contentDescription = tab.title
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(tab.title)
                                }
                            }
                            item {
                                Button(
                                    onClick = {
                                        showTabMenu = false
                                        navController.navigate("follow_list")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    Icon(Icons.Default.SmartDisplay, modifier = Modifier.size(20.dp), contentDescription = "追番列表")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("追番")
                                }
                            }
                            item {
                                Button(
                                    onClick = {
                                        showTabMenu = false
                                        navController.navigate("follow_cinema")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    Icon(Icons.Default.LiveTv, modifier = Modifier.size(20.dp), contentDescription = "追剧列表")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("追剧")
                                }
                            }
                            item {
                                Button(
                                    onClick = {
                                        showTabMenu = false
                                        navController.navigate("favorite_folders")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    Icon(Icons.Default.Favorite, modifier = Modifier.size(20.dp), contentDescription = "我的收藏")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("收藏")
                                }
                            }
                            item {
                                Button(
                                    onClick = {
                                        showTabMenu = false
                                        navController.navigate("history")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    Icon(Icons.Default.History, modifier = Modifier.size(20.dp), contentDescription = "历史记录")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("历史")
                                }
                            }
                            item {
                                Button(
                                    onClick = {
                                        showTabMenu = false
                                        navController.navigate("watch_later")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    Icon(Icons.Default.Schedule, modifier = Modifier.size(20.dp), contentDescription = "稍后再看")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("稍后再看")
                                }
                            }
                            item {
                                Button(
                                    onClick = {
                                        showTabMenu = false
                                        navController.navigate("download_manager")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    Icon(Icons.Default.Cached, modifier = Modifier.size(20.dp), contentDescription = "缓存管理")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("缓存")
                                }
                            }
                            item {
                                Button(
                                    onClick = {
                                        showTabMenu = false
                                        navController.navigate("settings_main")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, menuTransformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(menuTransformationSpec) else null
                                ) {
                                    Icon(imageVector = Icons.Default.Settings, modifier = Modifier.size(20.dp), contentDescription = "设置")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("设置")
                                }
                            }
                            item {
                                Spacer(modifier = Modifier.height(32.dp))
                            }
                        }
                    }
                }
            }
    }
}

@Composable
fun RecommendScreen(
    currentTab: TabMode,
    videoList: List<VideoCard>,
    isLoading: Boolean,
    isRefreshing: Boolean = false,
    errorMessage: String?,
    focusRequester: FocusRequester,
    navController: NavHostController,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit = {},
    onTabClick: () -> Unit,
    onRemoveVideo: (VideoCard) -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current

    val titleHeight = 36.dp // Used to pad the list top so first item is visible
    
    // Dynamically measure actual title area height for complete hiding
    var actualTitleHeightPx by remember { mutableFloatStateOf(0f) }
    var titleOffset by remember { mutableFloatStateOf(0f) }

    var videoToDelete by remember { mutableStateOf<VideoCard?>(null) }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = available.y
                if (actualTitleHeightPx > 0f) {
                    titleOffset = (titleOffset + delta).coerceIn(-actualTitleHeightPx, 0f)
                }
                return Offset.Zero
            }
        }
    }
    
    val layoutDirection = LocalLayoutDirection.current
    val pullToRefreshState = remember { PullToRefreshState() }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(nestedScrollConnection)) {
        PullToRefreshBox(
            state = pullToRefreshState,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            ScreenScaffold(
                scrollState = listState,
                modifier = Modifier.focusRequester(focusRequester)
            ) { contentPadding ->
            TransformingLazyColumn(
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding() + titleHeight,
                    bottom = contentPadding.calculateBottomPadding(),
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    end = contentPadding.calculateEndPadding(layoutDirection)
                ),
                state = listState
            , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)) {
                items(videoList.size, key = { index -> videoList[index].bvid }) { index ->
                    if (index == videoList.size - 1 && !isLoading) {
                        LaunchedEffect(index) {
                            onLoadMore()
                        }
                    }
                    
                    val revealState = rememberRevealState()
                    LaunchedEffect(videoToDelete) {
                        if (videoToDelete == null && revealState.currentValue != RevealValue.Covered) {
                            revealState.animateTo(RevealValue.Covered)
                        }
                    }

                    SwipeToReveal(
                        revealState = revealState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .adaptiveTransformedHeight(this, transformationSpec),
                        primaryAction = {
                            PrimaryActionButton(
                                onClick = { 
                                    if (SharedPreferencesUtil.getBoolean("confirm_dislike", true)) {
                                        videoToDelete = videoList[index]
                                    } else {
                                        onRemoveVideo(videoList[index])
                                    }
                                },
                                icon = { Icon(Icons.Default.Delete, "Dislike") },
                                text = { Text("不感兴趣") },
                                modifier = Modifier.fillMaxHeight()
                            )
                        },
                        onSwipePrimaryAction = {
                            if (SharedPreferencesUtil.getBoolean("confirm_dislike", true)) {
                                videoToDelete = videoList[index]
                            } else {
                                onRemoveVideo(videoList[index])
                            }
                        }
                    ) {
                        RecommendVideoCard(
                            item = videoList[index],
                            onClick = {
                                navController.navigateToVideoDetail(
                                    videoList[index].bvid,
                                    videoList[index].aid,
                                    videoList[index].toPreview()
                                )
                            },
                            modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                        )
                    }
                }
                if (isLoading) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (errorMessage != null) {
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
                                    modifier = Modifier.fillMaxWidth().offset(y = (-15).dp)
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
                }
            }
        }
    }
        
        // Floating Title Area
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, titleOffset.roundToInt()) }
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(MaterialTheme.colorScheme.background, Color.Transparent)
                    )
                )
                .onSizeChanged { size -> 
                    actualTitleHeightPx = size.height.toFloat() 
                }
                .padding(top = 18.dp, bottom = 12.dp)
                .clickable { onTabClick() },
            contentAlignment = Alignment.TopCenter
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.KeyboardArrowDown, contentDescription = "Menu", tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(1.dp))
                Text(text = currentTab.title, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }

    WysAlertDialog(
        show = videoToDelete != null,
        title = "确认操作",
        content = {
            Text(
                text = stringResource(R.string.clear_video_warning),
                textAlign = TextAlign.Center
            )
        },
        onDismissRequest = { videoToDelete = null },
        onConfirm = {
            videoToDelete?.let { onRemoveVideo(it) }
            videoToDelete = null
        }
    )
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun DefaultPreview() {
    // Empty preview since ViewModel is injected
}
