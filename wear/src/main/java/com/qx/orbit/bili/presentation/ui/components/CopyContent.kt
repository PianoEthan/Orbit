package com.qx.orbit.bili.presentation.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton

internal fun Context.copyContent(label: String, text: String) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    RoundToast.show(this, "已复制$label")
}

internal fun Context.copyContentAction(label: String, text: String) = WysActionMenuItem(
    label = "复制$label",
    icon = Icons.Default.ContentCopy,
    onClick = { copyContent(label, text) }
)

@Composable
internal fun CopyContentButton(label: String, text: String, modifier: Modifier = Modifier) {
    if (text.isBlank()) return
    val context = LocalContext.current
    IconButton(modifier = modifier, onClick = { context.copyContent(label, text) }) {
        Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "复制$label")
    }
}
