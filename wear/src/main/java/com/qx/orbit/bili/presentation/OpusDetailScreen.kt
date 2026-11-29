package com.qx.orbit.bili.presentation

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.qx.orbit.bili.util.fixCoverUrl
import androidx.core.net.toUri
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.qx.orbit.bili.R
import com.qx.orbit.bili.data.api.ReplyApi
import com.qx.orbit.bili.data.model.Opus
import com.qx.orbit.bili.data.model.OpusParagraph
import com.qx.orbit.bili.data.model.Reply
import com.qx.orbit.bili.presentation.theme.BiliPink
import com.qx.orbit.bili.presentation.ui.components.CopyContentButton
import com.qx.orbit.bili.presentation.ui.components.RepostDynamicDialog
import com.qx.orbit.bili.presentation.ui.components.UserAvatar
import com.qx.orbit.bili.presentation.ui.components.UserNameText
import com.qx.orbit.bili.presentation.viewmodel.OpusDetailViewModel
import com.qx.orbit.bili.util.formatCount
import androidx.core.graphics.toColorInt
import com.google.gson.Gson
import com.qx.orbit.bili.presentation.ui.components.ImageViewerDialog
import com.qx.orbit.bili.presentation.ui.components.ReplyCard
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import java.net.URLEncoder
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.compose.ui.unit.TextUnit
import androidx.compose.material3.Text

@Composable
fun OpusDetailScreen(
    opusId: Long,
    navController: NavHostController,
    commentRootId: Long = 0L,
    commentReplyId: Long = 0L,
    viewModel: OpusDetailViewModel = viewModel()
) {
    val opus by viewModel.opus.collectAsState()
    val error by viewModel.error.collectAsState()
    val actionMessage by viewModel.actionMessage.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            RoundToast.show(context, it)
            viewModel.clearActionMessage()
        }
    }
    val pagerState = rememberPagerState(
        initialPage = if (commentRootId > 0L) 1 else 0,
        pageCount = { 2 }
    )
    val focusRequesters = remember { List(2) { FocusRequester() } }
    var showWriteReply by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<Reply?>(null) }
    val emotes by viewModel.emotes.collectAsState()

    LaunchedEffect(opusId, commentRootId, commentReplyId) {
        viewModel.loadOpus(opusId, commentRootId, commentReplyId)
    }

    LaunchedEffect(pagerState.currentPage) {
        try {
            focusRequesters[pagerState.currentPage].requestFocus()
        } catch (e: Exception) {
            // Ignore focus exceptions when screen is not yet fully composed
        }
    }

    ScreenScaffold {
        val errorMsg = error
        if (opus == null && errorMsg == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (opus == null) {
            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = errorMsg ?: "加载失败",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.loadOpus(opusId, commentRootId, commentReplyId) },
                        modifier = Modifier.size(width = 80.dp, height = 32.dp)
                    ) {
                        Text("重试", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        } else {
            val item = opus!!
            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (page) {
                        0 -> OpusContentPage(item, viewModel, navController, focusRequesters[0])
                        1 -> OpusCommentsPage(
                            viewModel, navController, focusRequesters[1],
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
                            onClick = { reply ->
                                navController.currentBackStackEntry?.savedStateHandle?.set("reply", reply)
                                navController.navigate("reply_detail")
                            }
                        )
                    }
                }
                HorizontalPageIndicator(
                    pagerState = pagerState,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                )
            }
            if (showWriteReply) {
                WriteReplyScreen(
                    visible = showWriteReply,
                    targetName = replyTarget?.sender?.name,
                    emotes = emotes,
                    onSend = { text, _ ->
                        viewModel.sendReply(text, replyTarget)
                        showWriteReply = false
                    },
                    onClose = { showWriteReply = false }
                )
            }
        }
    }
}

@Composable
fun OpusContentPage(
    item: Opus,
    viewModel: OpusDetailViewModel,
    navController: NavHostController,
    focusRequester: FocusRequester
) {
    val context = LocalContext.current
    val listState = rememberTransformingLazyColumnState()
    val behavior = rememberSafeRotaryScrollableBehavior(listState)
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    var showImageDialog by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    var showRepost by rememberSaveable(item.id) { mutableStateOf(false) }
    val isDynamic = item.type == Opus.TYPE_DYNAMIC || item.type == Opus.TYPE_DYNAMIC_OLD_STYLE
    val canForward = isDynamic && item.id > 0 && item.stats?.share_disabled != true
    
    val likeInteractionSource = remember { MutableInteractionSource() }
    val favInteractionSource = remember { MutableInteractionSource() }
    val isFavoriteLoading by viewModel.isFavoriteLoading.collectAsState()

    val allImages = remember(item.topImages, item.paragraphs) {
        val list = mutableListOf<String>()
        item.topImages.forEach { imgUrl ->
            val fixedUrl = imgUrl.fixCoverUrl()
            list.add(fixedUrl)
        }
        item.paragraphs?.forEach { p ->
            if (p.type == OpusParagraph.TYPE_PIC) {
                p.pics.forEach { imgUrl ->
                    val fixedUrl = imgUrl.fixCoverUrl()
                    list.add(fixedUrl)
                }
            }
        }
        list
    }

    if (showImageDialog != null) {
        ImageViewerDialog(
            imageUrls = showImageDialog!!.first,
            initialIndex = showImageDialog!!.second,
            onDismiss = { showImageDialog = null }
        )
    }

    TransformingLazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .rotaryScrollable(behavior, focusRequester),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 32.dp)
    , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)) {
        if (item.title.isNotEmpty()) {
            item {
                ListHeader(
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    )
                }
            }
        }

        if (item.cover.isNotEmpty()) {
            item {
                val coverUrl = item.cover.fixCoverUrl()
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context).data(coverUrl).crossfade(true).build(),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp)
                        .adaptiveTransformedHeight(this, transformationSpec)
                        .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                    loading = { Box(modifier = Modifier.fillMaxSize().background(Color(0xFF2A2A2A))) },
                    error = { Box(modifier = Modifier.fillMaxSize().background(Color(0xFF2A2A2A))) }
                )
            }
        }
        
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .adaptiveTransformedHeight(this, transformationSpec)
                    .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                    .padding(vertical = 8.dp)
                    .clickable {
                        item.upInfo?.let {
                            navController.navigate("user_space/${it.mid}")
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                UserAvatar(
                    avatarUrl = item.upInfo?.avatar ?: "",
                    officialRole = item.upInfo?.official ?: 0,
                    modifier = Modifier.size(32.dp),
                    isVip = (item.upInfo?.vip_role ?: 0) > 0
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    UserNameText(
                        name = item.upInfo?.name ?: "",
                        isVip = (item.upInfo?.vip_role ?: 0) > 0,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(text = item.pubTime, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
            }
        }
        
        if (item.topImages.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec).graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                ) {
                    item.topImages.forEach { imgUrl ->
                        val fixedUrl = imgUrl.fixCoverUrl()
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(context).data(fixedUrl).crossfade(true).build(),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showImageDialog = Pair(allImages, allImages.indexOf(fixedUrl).takeIf { it >= 0 } ?: 0) },
                            contentScale = ContentScale.FillWidth,
                            loading = { Box(modifier = Modifier.fillMaxSize().background(Color(0xFF2A2A2A))) },
                            error = { Box(modifier = Modifier.fillMaxSize().background(Color(0xFF2A2A2A))) }
                        )
                    }
                }
            }
        }

        item.paragraphs?.forEach { paragraph ->
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec).graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                ) {
                    when (paragraph.type) {
                    OpusParagraph.TYPE_TEXT, OpusParagraph.TYPE_HEADING -> {
                        val inlineContentMap = mutableMapOf<String, InlineTextContent>()
                        val annotatedStr = buildAnnotatedString {
                            paragraph.textNodes.forEach { node ->
                                val weight = if (node.bold || paragraph.type == OpusParagraph.TYPE_HEADING) FontWeight.Bold else FontWeight.Normal
                                val fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal
                                val textColor = if (node.color != null) {
                                    try { Color(node.color.toColorInt()) } catch (e: Exception) { Color.Unspecified }
                                } else Color.Unspecified
                                
                                val start = length
                                
                                if (node.emoteUrl != null) {
                                    appendInlineContent(node.text, node.text)
                                    if (!inlineContentMap.containsKey(node.text)) {
                                        val sizeSp = (node.emoteSize * 18).sp
                                        inlineContentMap[node.text] = InlineTextContent(
                                            Placeholder(
                                                width = sizeSp,
                                                height = sizeSp,
                                                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                                            )
                                        ) {
                                            SubcomposeAsyncImage(
                                                model = node.emoteUrl,
                                                contentDescription = node.text,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                } else {
                                    withStyle(SpanStyle(fontWeight = weight, fontStyle = fontStyle, color = textColor)) {
                                        append(node.text)
                                    }
                                }
                                
                                if (node.jumpUrl != null) {
                                    addStringAnnotation("URL", node.jumpUrl, start, length)
                                }
                                if (node.memberId != null) {
                                    addStringAnnotation("USER", node.memberId.toString(), start, length)
                                }
                            }
                        }
                        
                        val textLayoutResult = remember { mutableStateOf<TextLayoutResult?>(null) }
                        Text(
                            text = annotatedStr,
                            inlineContent = inlineContentMap,
                            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface, lineHeight = TextUnit.Unspecified),
                            modifier = Modifier.padding(vertical = 4.dp).pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val pos = textLayoutResult.value?.getOffsetForPosition(offset) ?: -1
                                    if (pos >= 0) {
                                        val urlAnn = annotatedStr.getStringAnnotations("URL", pos, pos).firstOrNull()
                                        if (urlAnn != null) {
                                            try {
                                                val intent = Intent(Intent.ACTION_VIEW, urlAnn.item.toUri())
                                                context.startActivity(intent)
                                            } catch (_: Exception) {}
                                        }
                                        val userAnn = annotatedStr.getStringAnnotations("USER", pos, pos).firstOrNull()
                                        if (userAnn != null) {
                                            navController.navigate("user_space/${userAnn.item}")
                                        }
                                    }
                                }
                            },
                            onTextLayout = { textLayoutResult.value = it }
                        )
                    }
                    OpusParagraph.TYPE_PIC -> {
                        Column {
                            paragraph.pics.forEach { imgUrl ->
                                val fixedUrl = imgUrl.fixCoverUrl()
                                SubcomposeAsyncImage(
                                    model = ImageRequest.Builder(context).data(fixedUrl).crossfade(true).build(),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showImageDialog = Pair(allImages, allImages.indexOf(fixedUrl).takeIf { it >= 0 } ?: 0) },
                                    contentScale = ContentScale.FillWidth,
                                    loading = { Box(modifier = Modifier.fillMaxSize().background(Color(0xFF2A2A2A))) },
                                    error = { Box(modifier = Modifier.fillMaxSize().background(Color(0xFF2A2A2A))) }
                                )
                            }
                        }
                    }
                    OpusParagraph.TYPE_DIVIDER -> {
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.DarkGray))
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
                }
            }
        }

        if (isDynamic) {
            item {
                val body = remember(item.paragraphs, item.content) {
                    item.paragraphs.orEmpty()
                        .filter { it.textNodes.isNotEmpty() }
                        .joinToString("\n") { p -> p.textNodes.joinToString("") { it.text } }
                        .ifBlank { item.content }
                }
                CopyContentButton("动态正文", body, modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec))
            }
        }

        item {
            ButtonGroup(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).adaptiveTransformedHeight(this, transformationSpec).graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
            ) {
                FilledIconButton(
                    onClick = { viewModel.toggleLike() },
                    interactionSource = likeInteractionSource,
                    modifier = Modifier.animateWidth(likeInteractionSource),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (item.stats?.liked == true) BiliPink else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(painterResource(R.drawable.icon_like_0), null)
                        Text(
                            text = formatCount(item.stats?.like ?: 0),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
                        )
                    }
                }
                FilledIconButton(
                    onClick = viewModel::toggleFavorite,
                    enabled = !isFavoriteLoading && item.stats?.fav_disabled == false,
                    interactionSource = favInteractionSource,
                    modifier = Modifier.animateWidth(favInteractionSource),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (item.stats?.favoured == true) BiliPink else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(painterResource(R.drawable.icon_fav_0), if (item.stats?.favoured == true) "取消收藏" else "收藏")
                        Text(
                            text = if (isFavoriteLoading) "处理中…" else if (item.stats?.favoured == true) "已收藏" else "收藏",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
                        )
                    }
                }
                if (isDynamic) {
                    val repostInteractionSource = remember { MutableInteractionSource() }
                    FilledIconButton(
                        onClick = { showRepost = true },
                        enabled = canForward,
                        interactionSource = repostInteractionSource,
                        modifier = Modifier.animateWidth(repostInteractionSource),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.Share, contentDescription = "转发动态")
                            Text(formatCount(item.stats?.share ?: 0), style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp))
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(32.dp)) }
    }

    if (showRepost && canForward) {
        val preview = remember(item.title, item.content, item.paragraphs) {
            item.title.ifBlank { item.content }.ifBlank {
                item.paragraphs?.firstOrNull { it.textNodes.isNotEmpty() }
                    ?.textNodes?.joinToString("") { it.text }.orEmpty()
            }
        }
        RepostDynamicDialog(
            dynamicId = item.id.toString(),
            author = item.upInfo?.name.orEmpty(),
            preview = preview,
            canForward = canForward,
            onDismiss = { showRepost = false },
            onSuccess = {
                showRepost = false
                viewModel.onReposted(item.id)
            }
        )
    }
}

@Composable
fun OpusCommentsPage(
    viewModel: OpusDetailViewModel,
    navController: NavHostController,
    focusRequester: FocusRequester,
    onReplyClick: (Reply) -> Unit = {},
    onSendCommentClick: () -> Unit = {},
    onClick: (Reply) -> Unit = {}
) {
    val replies by viewModel.replies.collectAsState()
    val opus by viewModel.opus.collectAsState()
    val isReplyLoading by viewModel.isReplyLoading.collectAsState()
    val replyCount by viewModel.replyCount.collectAsState()
    val focusedReplyId by viewModel.focusedReplyId.collectAsState()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val behavior = rememberSafeRotaryScrollableBehavior(listState)
    val focusedReplyIndex = remember(replies, focusedReplyId) {
        replies.indexOfFirst { it.rpid == focusedReplyId }
    }

    LaunchedEffect(focusedReplyId, focusedReplyIndex) {
        if (focusedReplyId > 0L && focusedReplyIndex >= 0) {
            listState.animateScrollToItem(focusedReplyIndex + 2)
        }
    }

    TransformingLazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .rotaryScrollable(behavior, focusRequester),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 32.dp)
    , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState)) {
        item {
            ListHeader(
                modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
            ) {
                Text(
                    "评论(${formatCount(replyCount)})",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        item {
            Button(
                onClick = onSendCommentClick,
                modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                icon = {Icon(imageVector = Icons.Filled.Edit, contentDescription = null)},
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("发送评论", color = MaterialTheme.colorScheme.onPrimary)
            }
        }
        items(count = replies.size, key = { replies[it].rpid }) { index ->
            if (index == replies.size - 3) {
                LaunchedEffect(index) { viewModel.loadReplies() }
            }
            ReplyCard(
                reply = replies[index],
                highlighted = replies[index].rpid == focusedReplyId,
                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                modifier = Modifier.animateItem().adaptiveTransformedHeight(this, transformationSpec),
                navController = navController,
                replyType = opus?.commentType ?: ReplyApi.REPLY_TYPE_DYNAMIC,
                onRemove = { viewModel.removeReplyLocally(replies[index]) },
                onTopChanged = viewModel::updateReplyTop,
                onClick = { onClick(replies[index]) },
                onLikeClick = { viewModel.likeReply(replies[index].rpid) },
                onReplyClick = { onReplyClick(replies[index]) }
            )
        }
        if (isReplyLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }
        }
        item { Spacer(modifier = Modifier.height(32.dp)) }
    }
}
