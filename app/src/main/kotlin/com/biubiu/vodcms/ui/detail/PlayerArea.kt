package com.biubiu.vodcms.ui.detail

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.biubiu.vodcms.data.model.Settings
import com.biubiu.vodcms.ui.components.AppToast
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PlayerArea(
    player: ExoPlayer,
    url: String,
    startPosMs: Long,
    settings: Settings,
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onBack: () -> Unit,
    onEnded: () -> Unit,
    hasNext: Boolean,
    onNext: () -> Unit,
    onProgress: (positionMs: Long, durationMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentOnEnded by rememberUpdatedState(onEnded)
    val currentOnProgress by rememberUpdatedState(onProgress)

    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    var playbackState by remember { mutableIntStateOf(Player.STATE_IDLE) }
    var overlayVisible by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var speedBoosted by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    var pausedByBackground by rememberSaveable { mutableStateOf(false) }

    // 应用退到后台（Home/切应用/锁屏/息屏）时暂停，回到前台不自动恢复
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                pausedByBackground = true
                player.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(url, startPosMs) {
        errorText = null
        playbackState = Player.STATE_IDLE
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.seekTo(startPosMs.coerceAtLeast(0))
        player.playWhenReady = !pausedByBackground
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                if (isPlaying) pausedByBackground = false
                if (!isPlaying && player.currentPosition > 0) {
                    currentOnProgress(player.currentPosition, player.duration)
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                if (state == Player.STATE_ENDED) currentOnEnded()
            }

            override fun onPlayerError(error: PlaybackException) {
                errorText = friendlyError(error)
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            position = player.currentPosition.coerceAtLeast(0)
            duration = player.duration.coerceAtLeast(0)
            playing = player.isPlaying
            playbackState = player.playbackState
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            if (player.isPlaying) currentOnProgress(player.currentPosition, player.duration)
        }
    }

    LaunchedEffect(overlayVisible, playing) {
        if (overlayVisible && playing) {
            delay(3000)
            overlayVisible = false
        }
    }

    LaunchedEffect(hint) {
        if (hint != null) {
            delay(1200)
            hint = null
        }
    }

    val exoPlayer = player
    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = exoPlayer
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    keepScreenOn = true
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { overlayVisible = !overlayVisible },
                        onDoubleTap = {
                            if (player.isPlaying) player.pause() else player.play()
                        },
                        onLongPress = {
                            if (settings.speed > 1.001f) {
                                speedBoosted = true
                                player.setPlaybackSpeed(settings.speed)
                                hint = "${formatSpeed(settings.speed)} 倍速"
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (speedBoosted) {
                                speedBoosted = false
                                player.setPlaybackSpeed(1f)
                                hint = null
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    val slop = viewConfiguration.touchSlop
                    var mode = 0 // 0 未定，1 竖向亮度/音量，2 横向快进/快退
                    var leftSide = true
                    var accumX = 0f
                    var accumY = 0f
                    var startBrightness = 0f
                    var startVolume = 0
                    var maxVolume = 1
                    var startPosition = 0L
                    var seekTarget = 0L
                    var seekDelta = 0L
                    var seekApplied = 0L

                    detectDragGestures(
                        onDragStart = { offset ->
                            leftSide = offset.x < size.width / 2f
                            accumX = 0f
                            accumY = 0f
                            mode = 0
                            startBrightness = currentBrightness(context)
                            startVolume = currentVolume(context)
                            maxVolume = maxVolume(context)
                            startPosition = player.currentPosition.coerceAtLeast(0)
                            seekTarget = startPosition
                            seekDelta = 0L
                            seekApplied = startPosition
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            accumX += dragAmount.x
                            accumY += dragAmount.y
                            if (mode == 0) {
                                val ax = abs(accumX)
                                val ay = abs(accumY)
                                if (ax > slop || ay > slop) mode = if (ax > ay) 2 else 1
                            }
                            when (mode) {
                                1 -> {
                                    val delta = -accumY / (size.height * 0.35f)
                                    if (leftSide) {
                                        val value = (startBrightness + delta).coerceIn(0.02f, 1f)
                                        setBrightness(context, value)
                                        hint = "亮度 ${(value * 100).roundToInt()}%"
                                    } else {
                                        val value = (startVolume + (delta * maxVolume)).roundToInt()
                                            .coerceIn(0, maxVolume)
                                        setVolume(context, value)
                                        hint = "音量 ${value * 100 / maxVolume}%"
                                    }
                                }
                                2 -> {
                                    val total = duration.coerceAtLeast(1L)
                                    seekDelta = (accumX / size.width * 90_000L).toLong()
                                    seekTarget = (startPosition + seekDelta).coerceIn(0L, total)
                                    if (abs(seekTarget - seekApplied) >= 800L) {
                                        player.seekTo(seekTarget)
                                        position = seekTarget
                                        seekApplied = seekTarget
                                    }
                                    hint = (if (seekDelta >= 0) "快进 +" else "快退 -") +
                                        formatTime(abs(seekDelta)) + " · " + formatTime(seekTarget)
                                }
                            }
                        },
                        onDragEnd = {
                            if (mode == 2) {
                                player.seekTo(seekTarget)
                                position = seekTarget
                            }
                            mode = 0
                        },
                        onDragCancel = { mode = 0 },
                    )
                }
        )

        val buffering = playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE

        if (overlayVisible) {
            PlayerOverlay(
                player = player,
                settings = settings,
                fullscreen = fullscreen,
                playing = playing,
                buffering = buffering,
                position = position,
                duration = duration,
                onBack = { if (fullscreen) onToggleFullscreen() else onBack() },
                onToggleFullscreen = onToggleFullscreen,
                hasNext = hasNext,
                onNext = onNext,
                onSeek = { target -> position = target; player.seekTo(target) },
            )
        }

        if (buffering && errorText == null) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp),
            )
        }

        hint?.let {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 90.dp)
                    .background(Color(0x80000000), MaterialTheme.shapes.small)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(it, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        }

        errorText?.let { message ->
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xCC000000)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("播放失败：$message", color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Row {
                        Button(onClick = {
                            errorText = null
                            player.prepare()
                            player.play()
                        }) { Text("重试") }
                        Spacer(Modifier.width(12.dp))
                        TextButton(onClick = onBack) { Text("返回", color = Color.White) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerOverlay(
    player: ExoPlayer,
    settings: Settings,
    fullscreen: Boolean,
    playing: Boolean,
    buffering: Boolean,
    position: Long,
    duration: Long,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    hasNext: Boolean,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    var preview by remember { mutableLongStateOf(-1L) }
    val speed = player.playbackParameters.speed

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(110.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(150.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    val target = if (speed > 1.001f) 1f else settings.speed.coerceIn(0.5f, 10f)
                    player.setPlaybackSpeed(target)
                }) {
                    Text(
                        if (speed > 1.001f) formatSpeed(speed) + "x" else "1.0x",
                        color = Color.White,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!buffering) {
                    IconButton(
                        onClick = { if (playing) player.pause() else player.play() },
                        modifier = Modifier.size(64.dp),
                    ) {
                        PlayPauseGlyph(playing = playing, color = Color.White)
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { if (playing) player.pause() else player.play() },
                    modifier = Modifier.size(36.dp),
                ) {
                    PlayPauseGlyph(playing = playing, color = Color.White, glyphSize = 18.dp)
                }
                IconButton(
                    onClick = {
                        if (hasNext) onNext() else AppToast.show("已经是最后一集")
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    NextGlyph(color = Color.White)
                }
                Text(
                    formatTime(if (preview >= 0) preview else position),
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                )
                VideoProgressBar(
                    position = position,
                    duration = duration,
                    onPreview = { preview = it },
                    onSeek = {
                        preview = -1
                        onSeek(it)
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                )
                Text(formatTime(duration), color = Color.White, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onToggleFullscreen) {
                    Text(if (fullscreen) "退出" else "全屏", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun VideoProgressBar(
    position: Long,
    duration: Long,
    onPreview: (Long) -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(0f) }
    val shown = if (dragging) fraction
    else if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f)
    else 0f

    Box(
        modifier = modifier
            .height(26.dp)
            .pointerInput(duration) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (duration > 0) {
                            dragging = true
                            fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            onPreview((fraction * duration).toLong())
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        if (dragging) {
                            fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                            onPreview((fraction * duration).toLong())
                        }
                    },
                    onDragEnd = {
                        if (dragging) {
                            dragging = false
                            onSeek((fraction * duration).toLong())
                        }
                    },
                    onDragCancel = { dragging = false },
                )
            }
            .pointerInput(duration) {
                detectTapGestures { offset ->
                    if (duration > 0) onSeek((offset.x / size.width * duration).toLong())
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.30f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(shown)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        if (dragging) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White,
                    radius = 7.dp.toPx(),
                    center = Offset(size.width * shown, size.height / 2f),
                )
            }
        }
    }
}

@Composable
private fun PlayPauseGlyph(playing: Boolean, color: Color, glyphSize: Dp = 30.dp) {
    Canvas(modifier = Modifier.size(glyphSize)) {
        if (playing) {
            val barWidth = size.width * 0.22f
            val gap = size.width * 0.16f
            drawRect(color, topLeft = Offset(size.width * 0.18f, 0f), size = Size(barWidth, size.height))
            drawRect(color, topLeft = Offset(size.width * 0.18f + barWidth + gap, 0f), size = Size(barWidth, size.height))
        } else {
            val path = Path().apply {
                moveTo(size.width * 0.22f, 0f)
                lineTo(size.width * 0.22f, size.height)
                lineTo(size.width * 0.95f, size.height / 2f)
                close()
            }
            drawPath(path, color)
        }
    }
}

@Composable
private fun NextGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val triangle = Path().apply {
            moveTo(size.width * 0.08f, 0f)
            lineTo(size.width * 0.08f, size.height)
            lineTo(size.width * 0.68f, size.height / 2f)
            close()
        }
        drawPath(triangle, color)
        drawRect(
            color = color,
            topLeft = Offset(size.width * 0.76f, 0f),
            size = Size(size.width * 0.18f, size.height),
        )
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun formatSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) speed.toInt().toString()
    else String.format(Locale.US, "%.1f", speed)

private fun friendlyError(error: PlaybackException): String = when (error.errorCode) {
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "地址无法访问"
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "网络连接失败"
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "网络超时"
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> "格式不支持"
    else -> "错误 ${error.errorCodeName}"
}

private fun currentBrightness(context: Context): Float {
    val activity = context.findActivity() ?: return 0.5f
    val value = activity.window.attributes.screenBrightness
    return if (value < 0f) 0.5f else value
}

private fun setBrightness(context: Context, value: Float) {
    val activity = context.findActivity() ?: return
    val attrs = activity.window.attributes
    attrs.screenBrightness = value
    activity.window.attributes = attrs
}

private fun currentVolume(context: Context): Int {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0
    return manager.getStreamVolume(AudioManager.STREAM_MUSIC)
}

private fun maxVolume(context: Context): Int {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 1
    return manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
}

private fun setVolume(context: Context, value: Int) {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    manager.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
