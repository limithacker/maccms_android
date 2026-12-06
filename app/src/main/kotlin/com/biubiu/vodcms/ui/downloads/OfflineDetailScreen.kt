package com.biubiu.vodcms.ui.downloads

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil3.compose.AsyncImage
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.DownloadRow
import com.biubiu.vodcms.data.model.DownloadStatus
import com.biubiu.vodcms.ui.detail.PlayerArea
import java.io.File

@Composable
fun OfflineDetailScreen(
    sourceId: String,
    vodId: String,
    initialEpIndex: Int,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as App
    val context = LocalContext.current
    val view = LocalView.current
    val rows by app.downloads.rows.collectAsStateWithLifecycle()
    val settings by app.settings.state.collectAsStateWithLifecycle()

    val episodes = remember(rows) {
        rows.filter {
            it.status == DownloadStatus.COMPLETED &&
                it.meta.sourceId == sourceId &&
                it.meta.vodId == vodId
        }.sortedBy { it.meta.epIndex }
    }
    var index by rememberSaveable {
        mutableIntStateOf(
            episodes.indexOfFirst { it.meta.epIndex == initialEpIndex }.coerceAtLeast(0)
        )
    }
    LaunchedEffect(episodes.size) {
        if (index > episodes.lastIndex) index = episodes.lastIndex.coerceAtLeast(0)
    }

    val player = remember {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(app.downloads.playerDataSourceFactory))
            .build()
    }
    var fullscreen by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            player.release()
            context.findActivity()?.let { activity ->
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(activity.window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(fullscreen, settings.fullscreen) {
        val activity = context.findActivity() ?: return@LaunchedEffect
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
    }

    BackHandler(enabled = fullscreen) { fullscreen = false }
    BackHandler(enabled = !fullscreen) { onBack() }

    if (episodes.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("下载不存在")
                Spacer(Modifier.height(12.dp))
                Text("返回", modifier = Modifier.clickable(onClick = onBack))
            }
        }
        return
    }

    val current = episodes.getOrNull(index) ?: episodes.first()
    val meta = current.meta
    val coverFile = meta.coverPath?.let { File(it) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (fullscreen) Modifier else Modifier.statusBarsPadding())
    ) {
        Box(
            modifier = (if (fullscreen) Modifier.fillMaxSize()
            else Modifier.fillMaxWidth().aspectRatio(16f / 9f)).background(Color.Black)
        ) {
            PlayerArea(
                player = player,
                url = meta.url,
                startPosMs = 0L,
                settings = settings,
                fullscreen = fullscreen,
                onToggleFullscreen = { fullscreen = !fullscreen },
                onBack = onBack,
                onEnded = { if (index + 1 < episodes.size) index += 1 },
                hasNext = index + 1 < episodes.size,
                onNext = { if (index + 1 < episodes.size) index += 1 },
                onProgress = { _, _ -> },
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (!fullscreen) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(90.dp)
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    if (coverFile != null && coverFile.exists()) {
                        AsyncImage(
                            model = coverFile,
                            contentDescription = meta.vodName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        meta.vodName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        meta.sourceTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "已下载 ${episodes.size} 集",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("已下载的集", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    "${episodes.size} 集",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                episodes.chunked(5).forEach { chunk ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        chunk.forEach { ep ->
                            val selected = ep.meta.id == meta.id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable { index = episodes.indexOf(ep) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    ep.meta.epName,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        repeat(5 - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

private fun android.content.Context.findActivity(): android.app.Activity? {
    var ctx: android.content.Context? = this
    while (ctx is android.content.ContextWrapper) {
        if (ctx is android.app.Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
