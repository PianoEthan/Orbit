package com.qx.orbit.bili.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import com.qx.orbit.bili.presentation.util.navigateToVideoDetail
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material3.*
import com.qx.orbit.bili.presentation.ui.components.UserAvatar
import com.qx.orbit.bili.presentation.ui.components.UserNameText
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.qx.orbit.bili.data.api.ReplyApi
import com.qx.orbit.bili.data.model.VideoCard
import com.qx.orbit.bili.presentation.ui.components.RecommendVideoCard
import com.qx.orbit.bili.R
import com.qx.orbit.bili.presentation.theme.BiliPink
import com.qx.orbit.bili.presentation.viewmodel.DynamicDetailViewModel
import com.qx.orbit.bili.util.formatCount
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import com.qx.orbit.bili.presentation.ui.components.ImageViewerDialog
import com.qx.orbit.bili.presentation.ui.components.ReplyCard
import com.qx.orbit.bili.presentation.util.parseRichText
import com.qx.orbit.bili.util.fixCoverUrl
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import androidx.wear.compose.material3.SurfaceTransformation
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.WysActionMenu
import com.qx.orbit.bili.presentation.ui.components.copyActions
import com.qx.orbit.bili.presentation.ui.components.RepostDynamicDialog
import com.qx.orbit.bili.data.model.Reply
import com.qx.orbit.bili.presentation.util.ReplyPaginationEffect

@Composable
fun DynamicDetailScreen(
    dynamicId: String,
    navController: NavHostController,
    commentRootId: Long = 0L,
    commentReplyId: Long = 0L,
    viewModel: DynamicDetailViewModel = viewModel()
) {
    val dynamic by viewModel.dynamic.collectAsState()
    val replies by viewModel.replies.collectAsState()
    val isReplyLoading by viewModel.isReplyLoading.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val emotes by viewModel.emotes.collectAsState()
    val focusedReplyId by viewModel.focusedReplyId.collectAsState()

    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val behavior = rememberSafeRotaryScrollableBehavior(listState)
    val focusRequester = remember { FocusRequester() }
    
    

    
    val context = LocalContext.current
    var showCopyMenu by remember(dynamicId) { mutableStateOf(false) }
    val copyActions = remember(dynamic, context) { dynamic?.copyActions(context).orEmpty() }
    val openCopyMenu = if (copyActions.isEmpty()) null else ({ showCopyMenu = true })
    var showImageDialog by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    var showWriteReply by remember { mutableStateOf(false) }
    var showRepost by rememberSaveable(dynamicId) { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<Reply?>(null) }

    LaunchedEffect(dynamicId, commentRootId, commentReplyId) {
        viewModel.loadDynamic(dynamicId, commentRootId, commentReplyId)
    }

    val focusedReplyIndex = remember(replies, focusedReplyId) {
        replies.indexOfFirst { it.rpid == focusedReplyId }
    }

    var focusConsumed by rememberSaveable(dynamicId, focusedReplyId) { mutableStateOf(false) }
    LaunchedEffect(focusedReplyId, focusedReplyIndex) {
        if (!focusConsumed && focusedReplyId > 0L && focusedReplyIndex >= 0) {
            listState.scrollToItem(focusedReplyIndex + 2)
            focusConsumed = true
        }
    }
    val hasMoreReplies by viewModel.hasMoreReplies.collectAsState()
    val replyError by viewModel.replyError.collectAsState()
    ReplyPaginationEffect(
        listState = listState,
        lastReplyId = replies.lastOrNull()?.rpid,
        canLoad = hasMoreReplies && !isReplyLoading && replyError == null,
        onLoadMore = { viewModel.loadReplies() }
    )

    LaunchedEffect(Unit) {
        try { focusRequester.requestFocus() } catch (e: Exception) {}
    }

    if (showImageDialog != null) {
        ImageViewerDialog(
            imageUrls = showImageDialog!!.first,
            initialIndex = showImageDialog!!.second,
            onDismiss = { showImageDialog = null }
        )
    }

    ScreenScaffold(
        scrollState = listState,
        modifier = Modifier.focusRequester(focusRequester)
    ) { contentPadding ->
        if (isLoading && dynamic == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (error != null && dynamic == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = error ?: "加载失败", color = Color.White)
            }
        } else {
            dynamic?.let { item ->
                TransformingLazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().rotaryScrollable(behavior, focusRequester),
                    contentPadding = contentPadding
                , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)) {
                    item {
                        ListHeader(
                            modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                        ) { Text("动态详情", color = MaterialTheme.colorScheme.primary) }
                    }
                    
                    item {
                        Card(
                            onClick = {},
                            onLongClick = openCopyMenu,
                            modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clickable {
                                        item.userInfo?.mid?.let { mid -> navController.navigate("user_space/$mid") }
                                    }
                                ) {
                                    UserAvatar(
                                        avatarUrl = item.userInfo?.avatar ?: "",
                                        officialRole = item.userInfo?.official ?: 0,
                                        modifier = Modifier.size(32.dp),
                                        isVip = (item.userInfo?.vip_role ?: 0) > 0
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        UserNameText(
                                            name = item.userInfo?.name ?: "Unknown",
                                            isVip = (item.userInfo?.vip_role ?: 0) > 0,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when (item.major_type) {
                                                "MAJOR_TYPE_ARCHIVE" -> "投稿了视频"
                                                "MAJOR_TYPE_LIVE_RCMD" -> "直播了"
                                                else -> "发布了动态"
                                            },
                                            fontSize = 11.sp,
                                            color = Color.Gray,
                                            maxLines = 1
                                        )
                                    }
                                }



                                if (item.title.isNotEmpty()) {
                                    Text(
                                        text = item.title,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                }

                                if (item.content.isNotEmpty() && item.content != item.archiveTitle) {
                                    val (richText, inlineContent) = parseRichText(
                                        item.content,
                                        item.emotes,
                                        item.members,
                                        emptyMap()
                                    )
                                    val textLayoutResult = remember { mutableStateOf<TextLayoutResult?>(null) }
                                    Text(
                                        text = richText,
                                        inlineContent = inlineContent,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = TextUnit.Unspecified),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(bottom = 8.dp).pointerInput(richText, navController) {
                                            detectTapGestures(onLongPress = { showCopyMenu = true }) { offset ->
                                                val pos = textLayoutResult.value?.getOffsetForPosition(offset) ?: -1
                                                if (pos >= 0) {
                                                    richText.getStringAnnotations("USER", pos, pos).firstOrNull()?.let {
                                                        navController.navigate("user_space/${it.item}")
                                                    }
                                                }
                                            }
                                        },
                                        onTextLayout = { textLayoutResult.value = it }
                                    )
                                }

                                if (item.images.isNotEmpty()) {
                                    val fixedImages = item.images.map { it.fixCoverUrl() }
                                    fixedImages.forEachIndexed { index, fixedUrl ->
                                        val finalUrl = if (!fixedUrl.contains("@")) "$fixedUrl@400w.webp" else fixedUrl
                                        AsyncImage(
                                            model = ImageRequest.Builder(context).data(finalUrl).crossfade(true).build(),
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(8.dp)).clickable { showImageDialog = Pair(fixedImages, index) },
                                            contentScale = ContentScale.FillWidth
                                        )
                                    }
                                }

                                if (item.major_type == "MAJOR_TYPE_ARCHIVE" && item.cover.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    RecommendVideoCard(
                                        item = VideoCard(
                                            title = item.archiveTitle,
                                            cover = item.cover,
                                            upName = item.userInfo?.name ?: "",
                                            view = "视频"
                                        ),
                                        onClick = {
                                            if (item.bvid.isNotEmpty() || item.comment_id > 0) {
                                                navController.navigateToVideoDetail(item.bvid, item.comment_id)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (item.major_type == "MAJOR_TYPE_LIVE_RCMD" && item.cover.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    RecommendVideoCard(
                                        item = VideoCard(
                                            title = item.archiveTitle,
                                            cover = item.cover,
                                            upName = item.userInfo?.name ?: "",
                                            view = if (item.liveState == 1) "直播中" else if (item.liveState == 2) "轮播中" else "已结束"
                                        ),
                                        onClick = {
                                            val roomId = item.bvid.toLongOrNull() ?: 0L
                                            if (roomId > 0) {
                                                navController.navigate("live_room/$roomId")
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                item.dynamic_forward?.let { forward ->
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color.DarkGray.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onLongClick = openCopyMenu,
                                                onClick = {
                                                    if (forward.major_type == "MAJOR_TYPE_ARCHIVE" && (forward.bvid.isNotEmpty() || forward.comment_id > 0)) {
                                                        navController.navigateToVideoDetail(forward.bvid, forward.comment_id)
                                                    } else if (forward.dynamicId.isNotEmpty()) {
                                                        navController.navigate("dynamic_detail/${forward.dynamicId}")
                                                    }
                                                }
                                            )
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = "@${forward.userInfo?.name ?: "已失效动态"}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF64B5F6),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        if (forward.content.isNotEmpty() && forward.content != forward.archiveTitle) {
                                            val (fwdRichText, fwdInlineContent) = parseRichText(
                                                forward.content,
                                                forward.emotes,
                                                forward.members,
                                                emptyMap()
                                            )
                                            Text(
                                                text = fwdRichText,
                                                inlineContent = fwdInlineContent,
                                                fontSize = 11.sp,
                                                color = Color.LightGray,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = TextUnit.Unspecified)
                                            )
                                        }
                                        if (forward.major_type == "MAJOR_TYPE_ARCHIVE" && forward.cover.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            RecommendVideoCard(
                                                item = VideoCard(
                                                    title = forward.archiveTitle,
                                                    cover = forward.cover,
                                                    upName = forward.userInfo?.name ?: "",
                                                    view = "视频"
                                                ),
                                                onClick = {
                                                    if (forward.bvid.isNotEmpty() || forward.comment_id > 0) {
                                                        navController.navigateToVideoDetail(forward.bvid, forward.comment_id)
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        if (forward.images.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                val fixedImages = forward.images.map { it.fixCoverUrl() }
                                                fixedImages.take(3).forEachIndexed { index, fixedImgUrl ->
                                                    val finalImgUrl = if (!fixedImgUrl.contains("@")) "$fixedImgUrl@360w_360h_1e_1c.webp" else fixedImgUrl
                                                    AsyncImage(
                                                        model = ImageRequest.Builder(context).data(finalImgUrl).crossfade(true).build(),
                                                        contentDescription = null,
                                                        modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(4.dp)).clickable { showImageDialog = Pair(fixedImages, index) },
                                                        contentScale = ContentScale.Crop
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    val isLiked = item.stats?.liked == true
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { viewModel.toggleLike() }.padding(4.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.icon_like_0),
                                            contentDescription = "Like",
                                            modifier = Modifier.size(14.dp),
                                            tint = if (isLiked) BiliPink else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        val likeCount = item.stats?.like ?: 0
                                        Text(
                                            text = formatCount(likeCount),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (isLiked) BiliPink else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable(enabled = item.canForward, onClickLabel = "转发动态") {
                                            showRepost = true
                                        }.padding(horizontal = 4.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = "转发动态",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        val shareCount = item.stats?.share ?: 0
                                        Text(
                                            text = formatCount(shareCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable {
                                            replyTarget = null
                                            viewModel.loadEmotes()
                                            showWriteReply = true
                                        }.padding(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Reply",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        val replyCount = item.stats?.reply ?: 0
                                        Text(
                                            text = formatCount(replyCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = item.pubTime,
                                        fontSize = 10.sp,
                                        color = Color.Gray,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                        }
                    }

                    if (replies.isNotEmpty()) {

                        items(count = replies.size, key = { replies[it].rpid }) { index ->
                            ReplyCard(
                                reply = replies[index],
                                highlighted = replies[index].rpid == focusedReplyId,
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                                modifier = Modifier.animateItem().adaptiveTransformedHeight(this, transformationSpec),
                                navController = navController,
                                replyType = ReplyApi.REPLY_TYPE_DYNAMIC,
                                onRemove = { viewModel.removeReplyLocally(replies[index]) },
                                onTopChanged = viewModel::updateReplyTop,
                                onLikeClick = { viewModel.likeReply(replies[index].rpid, replies[index].liked) },
                                onClick = {
                                    navController.currentBackStackEntry?.savedStateHandle?.set("reply", replies[index])
                                    navController.navigate("reply_detail")
                                },
                                onReplyClick = {
                                    replyTarget = replies[index]
                                    viewModel.loadEmotes()
                                    showWriteReply = true
                                }
                            )
                        }
                    }

                    if (isReplyLoading) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }
                    } else if (replyError != null) {
                        item {
                            Text(
                                text = "加载失败，点击重试",
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.loadReplies() }.padding(12.dp)
                            )
                        }
                    }
                    
                    item { Spacer(modifier = Modifier.height(32.dp)) }
                }
            }
        }
    }

    if (showRepost) {
        dynamic?.let { item ->
            RepostDynamicDialog(
                dynamic = item,
                onDismiss = { showRepost = false },
                onSuccess = {
                    showRepost = false
                    viewModel.onReposted()
                }
            )
        }
    }

    if (showCopyMenu && copyActions.isNotEmpty()) {
        WysActionMenu(true, "动态操作", copyActions, onDismissRequest = { showCopyMenu = false })
    }
    WriteReplyScreen(
        visible = showWriteReply,
        targetName = replyTarget?.sender?.name,
        emotes = emotes,
        onSend = { text, _ ->
            viewModel.sendReply(
                text = text,
                root = replyTarget?.rpid ?: 0L,
                parent = replyTarget?.rpid ?: 0L,
                onSuccess = { 
                    showWriteReply = false
                    replyTarget = null
                },
                onError = { error ->
                    showWriteReply = false
                    replyTarget = null
                    RoundToast.show(context, error)
                }
            )
        },
        onClose = { 
            showWriteReply = false 
            replyTarget = null
        }
    )
}
