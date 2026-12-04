package com.qx.orbit.bili.vision

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade

private const val MAX_VISIBLE_COMMENT_PICTURES = 3
private const val COMMENT_PICTURE_SIZE_DP = 96
private const val COMMENT_PICTURE_DECODE_PX = 320

/** Thumbnail strip for pictures attached to a comment. */
@Composable
internal fun VisionCommentPictures(
    pictures: List<String>,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pictures.isEmpty()) return
    val visible = pictures.take(MAX_VISIBLE_COMMENT_PICTURES)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        visible.forEachIndexed { index, url ->
            CommentPictureTile(
                url = url,
                label = "评论图片 ${index + 1}",
                modifier = Modifier.size(COMMENT_PICTURE_SIZE_DP.dp),
                onClick = { onOpen(index) },
            )
        }
        val remaining = pictures.size - visible.size
        if (remaining > 0) {
            Text(
                text = "+$remaining",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CommentPictureTile(url: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    val context = LocalPlatformContext.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val request = remember(url, context) {
        ImageRequest.Builder(context)
            .data(visionThumbnailUrl(url, COMMENT_PICTURE_DECODE_PX))
            .bilibiliReferer()
            .crossfade(false)
            .build()
    }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.semantics { contentDescription = label },
        shape = if (focused) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (focused) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
        )
    }
}
