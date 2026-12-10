package com.qx.orbit.bili.vision.windows

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.qx.orbit.bili.core.api.CoreVideo
import com.qx.orbit.bili.core.api.CoreVideoDetails
import com.qx.orbit.bili.core.api.WindowsBilibiliCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import rj.compose.windowsApplication

fun main() {
    WindowsBilibiliCatalog().use { catalog ->
        windowsApplication("Orbit Vision") {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFB1C8))) {
                Surface(Modifier.fillMaxSize()) {
                    WindowsVisionApp(catalog)
                }
            }
        }
    }
}

@Composable
private fun WindowsVisionApp(catalog: WindowsBilibiliCatalog) {
    var selected by remember { mutableStateOf<CoreVideo?>(null) }
    var page by remember { mutableIntStateOf(1) }
    var reload by remember { mutableIntStateOf(0) }
    var feed by remember { mutableStateOf<Result<List<CoreVideo>>?>(null) }

    LaunchedEffect(page, reload) {
        feed = null
        feed = request { catalog.loadPopular(page) }
    }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val video = selected
        if (video == null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("热门", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = { reload++ }) { Text("刷新") }
            }
            val result = feed
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    result == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    result.isFailure -> Text(result.exceptionOrNull()?.message ?: "加载失败")
                    else -> {
                        val videos = result.getOrThrow()
                        if (videos.isEmpty()) Text("没有更多视频")
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(videos, key = { it.bvid }) { item ->
                                Card(onClick = { selected = item }, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                                        Text(listOf(item.author, item.durationText, item.viewText)
                                            .filter(String::isNotBlank).joinToString(" · "))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { page-- }, enabled = page > 1) { Text("上一页") }
                Text("第 ${page} 页")
                TextButton(onClick = { page++ }, enabled = result?.getOrNull()?.isNotEmpty() == true) {
                    Text("下一页")
                }
            }
        } else {
            TextButton(onClick = { selected = null }) { Text("返回热门") }
            WindowsVideoDetails(video, catalog)
        }
    }
}

@Composable
private fun WindowsVideoDetails(video: CoreVideo, catalog: WindowsBilibiliCatalog) {
    var detail by remember(video.bvid) { mutableStateOf<Result<CoreVideoDetails>?>(null) }
    var reload by remember(video.bvid) { mutableIntStateOf(0) }
    var player by remember(video.bvid) { mutableStateOf<WindowsMpv?>(null) }
    var starting by remember(video.bvid) { mutableStateOf(false) }
    var playbackError by remember(video.bvid) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val activePlayer = player
    DisposableEffect(activePlayer) {
        onDispose { activePlayer?.close() }
    }
    LaunchedEffect(activePlayer) {
        if (activePlayer != null) {
            while (isActive && !activePlayer.hasShutdown()) delay(100)
            player = null
        }
    }
    LaunchedEffect(video.bvid, reload) {
        detail = null
        detail = request { catalog.loadDetails(video) }
    }

    Text(video.title, style = MaterialTheme.typography.headlineSmall)
    Text(video.author)
    playbackError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    val result = detail
    when {
        result == null -> CircularProgressIndicator()
        result.isFailure -> {
            Text(result.exceptionOrNull()?.message ?: "详情加载失败")
            TextButton(onClick = { reload++ }) { Text("重试") }
        }
        else -> {
            val loaded = result.getOrThrow()
            fun play(cid: Long) {
                if (starting || player != null) return
                starting = true
                playbackError = null
                scope.launch {
                    try {
                        val urls = catalog.loadPlaybackUrls(video.bvid, cid)
                        val session = WindowsMpv.open()
                        try {
                            session.play(urls)
                            player = session
                        } catch (error: Exception) {
                            session.close()
                            throw error
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        playbackError = error.message ?: "播放失败"
                    } finally {
                        starting = false
                    }
                }
            }
            val canPlay = !starting && player == null
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val cid = loaded.pages.firstOrNull()?.cid ?: loaded.video.cid
                        TextButton(onClick = { play(cid) }, enabled = canPlay && cid > 0) {
                            Text(if (starting) "正在打开" else "播放")
                        }
                        if (player != null) TextButton(onClick = { player = null }) { Text("关闭播放器") }
                    }
                }
                item { Text("${loaded.viewCount} 播放 · ${loaded.likeCount} 点赞 · ${loaded.replyCount} 评论") }
                if (loaded.description.isNotBlank()) item { Text(loaded.description) }
                if (loaded.pages.size > 1) item { Text("选集", style = MaterialTheme.typography.titleMedium) }
                if (loaded.pages.size > 1) items(loaded.pages) { page ->
                    TextButton(onClick = { play(page.cid) }, enabled = canPlay && page.cid > 0) {
                        Text("P${page.page}  ${page.part}")
                    }
                }
            }
        }
    }
}

private suspend fun <T> request(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }
