package com.biubiu.vodcms.ui.detail

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import com.biubiu.vodcms.ui.components.CoverImage
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.DownloadRow
import com.biubiu.vodcms.data.model.DownloadStatus
import com.biubiu.vodcms.data.model.DownloadMeta
import com.biubiu.vodcms.data.model.Episode
import com.biubiu.vodcms.data.repo.downloadId
import com.biubiu.vodcms.ui.components.AppToast
import com.biubiu.vodcms.ui.settings.ConfirmDialog
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    sourceId: String,
    vodId: String,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as App
    val viewModel: DetailViewModel = viewModel(key = "detail-$sourceId-$vodId") {
        DetailViewModel(app, sourceId, vodId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by app.settings.state.collectAsStateWithLifecycle()
    val downloadRows by app.downloads.rows.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val view = LocalView.current
    val player = remember {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(app.downloads.playerDataSourceFactory))
            .build()
    }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var showAllEpisodes by remember { mutableStateOf(false) }
    val episodeGridState = rememberLazyGridState()
    var showImage by remember { mutableStateOf(false) }
    var confirmUnfavorite by remember { mutableStateOf(false) }
    var lastPosition by remember { mutableLongStateOf(0L) }
    var lastDuration by remember { mutableLongStateOf(0L) }
    var confirmCancelDownload by remember { mutableStateOf(false) }
    var showMobileDataConfirm by remember { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<DownloadMeta?>(null) }

    // 详情 ViewModel 是 Activity 级复用的：再次进入时重新同步历史进度
    LaunchedEffect(state.loading, state.detail?.id) {
        if (!state.loading && state.detail != null) {
            viewModel.refreshHistory()
        }
    }
    LaunchedEffect(state.startPosMs) {
        if (lastPosition <= 0L && state.startPosMs > 0L) {
            lastPosition = state.startPosMs
        }
    }
    LaunchedEffect(showAllEpisodes, state.currentIndex) {
        if (showAllEpisodes) {
            episodeGridState.scrollToItem(state.currentIndex)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.saveProgress(lastPosition, lastDuration)
            player.release()
            val activity = context.findActivity()
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(activity.window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    var lastFullscreen by remember { mutableStateOf(fullscreen) }
    LaunchedEffect(fullscreen, settings.fullscreen) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        val playWhenReadyBefore = player.playWhenReady
        val toggled = fullscreen != lastFullscreen
        lastFullscreen = fullscreen

        activity.requestedOrientation = when {
            !fullscreen -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            settings.fullscreen == "ccw" -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            settings.fullscreen == "none" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        val controller = WindowCompat.getInsetsController(activity.window, view)
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }

        // 全屏切换只改显示：兜底把意外的播放状态变化恢复回去
        if (toggled) {
            delay(250)
            if (player.playWhenReady != playWhenReadyBefore) {
                player.playWhenReady = playWhenReadyBefore
            }
        }
    }

    BackHandler(enabled = fullscreen) { fullscreen = false }
    BackHandler(enabled = !fullscreen) {
        viewModel.saveProgress(lastPosition, lastDuration)
        onBack()
    }

    when {
        state.loading -> FullScreenLoading()
        state.error != null -> FullScreenError(state.error ?: "加载失败") { viewModel.load() }
        state.detail == null -> FullScreenError("加载失败") { viewModel.load() }
        else -> {
            val detail = state.detail!!
            val episode = state.episodes.getOrNull(state.currentIndex)
            val episodeDownload = episode?.let { ep ->
                downloadRows.firstOrNull { it.meta.id == downloadId(sourceId, vodId, ep.index) }
            }
            val makeMeta: () -> DownloadMeta? = {
                val ep = state.episodes.getOrNull(state.currentIndex)
                val d = state.detail
                val src = state.source
                if (ep == null || d == null || src == null) null else DownloadMeta(
                    id = downloadId(sourceId, vodId, ep.index),
                    sourceId = sourceId,
                    sourceTitle = src.title,
                    vodId = vodId,
                    vodName = d.name,
                    pic = d.pic,
                    epIndex = ep.index,
                    epName = ep.name,
                    url = ep.url,
                    createdAt = System.currentTimeMillis(),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (fullscreen) Modifier else Modifier.statusBarsPadding())
            ) {
                Box(
                    modifier = (if (fullscreen) Modifier.fillMaxSize()
                    else Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                        .background(Color.Black)
                ) {
                    if (episode != null) {
                        PlayerArea(
                            player = player,
                            url = episode.url,
                            startPosMs = state.startPosMs,
                            settings = settings,
                            fullscreen = fullscreen,
                            onToggleFullscreen = { fullscreen = !fullscreen },
                            onBack = onBack,
                            onEnded = viewModel::nextEpisode,
                            hasNext = state.currentIndex + 1 < state.episodes.size,
                            onNext = viewModel::nextEpisode,
                            onProgress = { p, d ->
                                lastPosition = p
                                lastDuration = d
                                viewModel.saveProgress(p, d)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            "暂无播放源",
                            color = Color.White,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }

                if (!fullscreen) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        InfoSection(
                            detailName = detail.name,
                            pic = detail.pic,
                            remarks = detail.remarks,
                            ratio = settings.coverRatio,
                            isFavorite = state.isFavorite,
                            onToggleFavorite = {
                                if (state.isFavorite) confirmUnfavorite = true else viewModel.toggleFavorite()
                            },
                            onOpenImage = { showImage = true },
                        )

                        if (episode != null) {
                            DownloadBar(
                                episodeName = episode.name,
                                row = episodeDownload,
                                onDownload = {
                                    val meta = makeMeta()
                                    if (meta != null) {
                                        if (app.downloads.freeBytes() < 500L * 1024 * 1024) {
                                            AppToast.show("存储空间不足 500 MB")
                                        } else if (settings.wifiOnly && !isOnWifi(context)) {
                                            pendingDownload = meta
                                            showMobileDataConfirm = true
                                        } else {
                                            app.downloads.enqueue(meta)
                                            AppToast.show("开始下载")
                                        }
                                    }
                                },
                                onPause = { episodeDownload?.let { app.downloads.pause(it.meta.id) } },
                                onResume = { episodeDownload?.let { app.downloads.resume(it.meta.id) } },
                                onCancel = { confirmCancelDownload = true },
                                onRetry = { episodeDownload?.let { app.downloads.retry(it.meta.id) } },
                            )
                        }

                        if (state.history != null && state.history!!.posMs > 0) {
                            ResumeBanner(
                                text = "上次看到 ${
                                    state.episodes.getOrNull(state.currentIndex)?.name
                                        ?: state.history!!.epName
                                } ${formatDuration(state.history!!.posMs)}",
                                onRestart = { viewModel.selectEpisode(state.currentIndex, resetPosition = true) },
                            )
                        }

                        if (state.episodes.size > 1) {
                            EpisodeSection(
                                episodes = state.episodes,
                                currentIndex = state.currentIndex,
                                onSelect = { viewModel.selectEpisode(it) },
                                onMore = { showAllEpisodes = true },
                            )
                        } else if (state.episodes.isEmpty()) {
                            Text(
                                "暂无播放源",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }

            if (showAllEpisodes) {
                ModalBottomSheet(onDismissRequest = { showAllEpisodes = false }) {
                    Text(
                        "全部选集（${state.episodes.size}）",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    LazyVerticalGrid(
                        state = episodeGridState,
                        columns = GridCells.Fixed(5),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(360.dp),
                    ) {
                        items(state.episodes) { ep ->
                            EpisodeChip(
                                name = ep.name,
                                selected = ep.index == state.episodes.getOrNull(state.currentIndex)?.index,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val target = state.episodes.indexOfFirst { it.index == ep.index }
                                    if (target >= 0) viewModel.selectEpisode(target)
                                    showAllEpisodes = false
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            if (showImage) {
                ImageViewerDialog(url = detail.pic) { showImage = false }
            }

            if (showMobileDataConfirm) {
                pendingDownload?.let { meta ->
                    ConfirmDialog(
                        title = "使用移动网络下载",
                        message = "当前不是 Wi-Fi，继续下载会消耗移动数据流量。",
                        confirmText = "继续下载",
                        onConfirm = {
                            app.downloads.enqueue(meta)
                            AppToast.show("开始下载")
                            showMobileDataConfirm = false
                            pendingDownload = null
                        },
                        onDismiss = {
                            showMobileDataConfirm = false
                            pendingDownload = null
                        },
                    )
                }
            }

            if (confirmCancelDownload) {
                val ep = state.episodes.getOrNull(state.currentIndex)
                ConfirmDialog(
                    title = "取消下载",
                    message = "已下载的部分将被删除，确定取消？",
                    confirmText = "取消下载",
                    onConfirm = {
                        if (ep != null) app.downloads.cancel(downloadId(sourceId, vodId, ep.index))
                        confirmCancelDownload = false
                    },
                    onDismiss = { confirmCancelDownload = false },
                )
            }

            if (confirmUnfavorite) {
                ConfirmDialog(
                    title = "取消收藏",
                    message = "确定取消收藏「${detail.name}」？",
                    confirmText = "取消收藏",
                    onConfirm = {
                        viewModel.toggleFavorite()
                        confirmUnfavorite = false
                    },
                    onDismiss = { confirmUnfavorite = false },
                )
            }
        }
    }
}

@Composable
private fun InfoSection(
    detailName: String,
    pic: String,
    remarks: String,
    ratio: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenImage: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
        val coverWidth = maxWidth * 0.25f
        val coverHeight = coverWidth * (if (ratio == "landscape") 9f / 16f else 4f / 3f)
        Row(modifier = Modifier.fillMaxWidth().height(coverHeight)) {
            Box(
                modifier = Modifier
                    .width(coverWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenImage),
            ) {
                CoverImage(
                    url = pic,
                    contentDescription = detailName,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        detailName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (remarks.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            remarks,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onToggleFavorite) {
                        Icon(
                            if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isFavorite) "已收藏" else "收藏")
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadBar(
    episodeName: String,
    row: DownloadRow?,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (row?.status == null || row.status == DownloadStatus.COMPLETED) {
                episodeName
            } else {
                "$episodeName · ${downloadStateLabel(row)}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        when (row?.status) {
            null -> TextButton(onClick = onDownload) { Text("下载") }
            DownloadStatus.QUEUED -> {
                Text("等待中", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onCancel) { Text("取消") }
            }
            DownloadStatus.DOWNLOADING, DownloadStatus.REMOVING -> {
                Text(progressLabel(row), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onPause) { Text("暂停") }
                TextButton(onClick = onCancel) { Text("取消") }
            }
            DownloadStatus.PAUSED -> {
                Text(progressLabel(row), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onResume) { Text("继续") }
                TextButton(onClick = onCancel) { Text("取消") }
            }
            DownloadStatus.FAILED -> {
                Text("失败", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetry) { Text("重试") }
                TextButton(onClick = onCancel) { Text("取消") }
            }
            DownloadStatus.COMPLETED -> {
                Text("已下载", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun downloadStateLabel(row: DownloadRow?): String = when (row?.status) {
    null -> ""
    DownloadStatus.QUEUED -> "等待下载"
    DownloadStatus.DOWNLOADING -> "下载中"
    DownloadStatus.PAUSED -> "已暂停"
    DownloadStatus.FAILED -> "下载失败"
    DownloadStatus.COMPLETED -> "已完成"
    DownloadStatus.REMOVING -> "正在取消"
}

private fun progressLabel(row: DownloadRow): String {
    val percent = row.progress?.let { (it * 100).toInt() }
    return if (percent != null) "$percent%" else if (row.bytesDownloaded > 0) formatBytes(row.bytesDownloaded) else ""
}

internal fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes >= 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f GB", bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024)
    else -> String.format(Locale.US, "%d KB", bytes / 1024)
}

internal fun isOnWifi(context: android.content.Context): Boolean {
    val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}

@Composable
private fun ResumeBanner(text: String, onRestart: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        TextButton(onClick = onRestart) { Text("从头播放") }
    }
}

@Composable
private fun EpisodeSection(
    episodes: List<Episode>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    onMore: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("选集", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text(
                "${episodes.size} 集",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = onMore) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "全部选集")
            }
        }
        val windowSize = 12
        val start = if (episodes.size <= windowSize) {
            0
        } else {
            (currentIndex - (windowSize - 1) / 2).coerceIn(0, episodes.size - windowSize)
        }
        val visible = episodes.drop(start).take(windowSize)
        visible.chunked(6).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { ep ->
                    val index = episodes.indexOf(ep)
                    EpisodeChip(
                        name = ep.name,
                        selected = index == currentIndex,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(index) },
                    )
                }
                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun EpisodeChip(
    name: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ImageViewerDialog(url: String, onDismiss: () -> Unit) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformable = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 4f)
        offset += panChange
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    )
                    .transformable(transformable)
                    .clickable(onClick = onDismiss),
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color.White)
            }
        }
    }
}

@Composable
private fun FullScreenLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun FullScreenError(message: String, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("服务器错误", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("重试") }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val seconds = ms / 1000
    val minutes = seconds / 60
    val rest = seconds % 60
    return String.format(java.util.Locale.US, "%02d:%02d", minutes, rest)
}

private fun android.content.Context.findActivity(): android.app.Activity? {
    var ctx: android.content.Context? = this
    while (ctx is android.content.ContextWrapper) {
        if (ctx is android.app.Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
