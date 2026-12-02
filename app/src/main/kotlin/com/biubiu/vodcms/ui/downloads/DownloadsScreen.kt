package com.biubiu.vodcms.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.DownloadRow
import com.biubiu.vodcms.data.model.DownloadStatus
import com.biubiu.vodcms.ui.components.AppToast
import com.biubiu.vodcms.ui.components.CoverImage
import com.biubiu.vodcms.ui.settings.ConfirmDialog
import java.io.File
import java.util.Locale

@Composable
fun DownloadsScreen(
    onOpen: (sourceId: String, vodId: String, epIndex: Int) -> Unit,
) {
    val app = LocalContext.current.applicationContext as App
    val rows by app.downloads.rows.collectAsStateWithLifecycle()
    var cancelTarget by remember { mutableStateOf<DownloadRow?>(null) }
    var deleteTarget by remember { mutableStateOf<DownloadRow?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("下载", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${rows.size} 条",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (rows.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("暂无下载", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "在视频详情页点击「下载」即可离线观看",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(rows, key = { it.meta.id }) { row ->
                    DownloadRowItem(
                        row = row,
                        onOpen = {
                            if (row.status == DownloadStatus.COMPLETED) {
                                onOpen(row.meta.sourceId, row.meta.vodId, row.meta.epIndex)
                            }
                        },
                        onPause = { app.downloads.pause(row.meta.id) },
                        onResume = { app.downloads.resume(row.meta.id) },
                        onRetry = { app.downloads.retry(row.meta.id) },
                        onCancel = { cancelTarget = row },
                        onDelete = { deleteTarget = row },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    cancelTarget?.let { row ->
        ConfirmDialog(
            title = "取消下载",
            message = "已下载的部分将被删除，确定取消「${row.meta.vodName} ${row.meta.epName}」？",
            confirmText = "取消下载",
            onConfirm = {
                app.downloads.cancel(row.meta.id)
                AppToast.show("已取消")
                cancelTarget = null
            },
            onDismiss = { cancelTarget = null },
        )
    }

    deleteTarget?.let { row ->
        ConfirmDialog(
            title = "删除下载",
            message = "已下载的视频文件将一并删除，且不可恢复。",
            confirmText = "删除",
            onConfirm = {
                app.downloads.delete(row.meta.id)
                AppToast.show("已删除")
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun DownloadRowItem(
    row: DownloadRow,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        val coverWidth = maxWidth * 0.33f
        val coverHeight = coverWidth * 4f / 3f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(coverHeight)
                .clickable(onClick = onOpen),
        ) {
            DownloadCover(row = row, modifier = Modifier.width(coverWidth).fillMaxHeight())
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        row.meta.vodName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${row.meta.epName} · ${row.meta.sourceTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        statusText(row),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.status == DownloadStatus.DOWNLOADING || row.status == DownloadStatus.PAUSED) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { row.progress ?: 0f },
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (row.status) {
                        DownloadStatus.QUEUED -> {
                            TextButton(onClick = onCancel) { Text("取消") }
                        }
                        DownloadStatus.DOWNLOADING, DownloadStatus.REMOVING -> {
                            TextButton(onClick = onPause) { Text("暂停") }
                            TextButton(onClick = onCancel) { Text("取消") }
                        }
                        DownloadStatus.PAUSED -> {
                            TextButton(onClick = onResume) { Text("继续") }
                            TextButton(onClick = onCancel) { Text("取消") }
                        }
                        DownloadStatus.FAILED -> {
                            TextButton(onClick = onRetry) { Text("重试") }
                            TextButton(onClick = onCancel) { Text("取消") }
                        }
                        DownloadStatus.COMPLETED -> {
                            TextButton(onClick = onDelete) { Text("删除") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadCover(row: DownloadRow, modifier: Modifier = Modifier) {
    val path = row.meta.coverPath
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (path != null && File(path).exists()) {
            AsyncImage(
                model = File(path),
                contentDescription = row.meta.vodName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CoverImage(
                url = row.meta.pic,
                contentDescription = row.meta.vodName,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun statusText(row: DownloadRow): String = when (row.status) {
    DownloadStatus.QUEUED -> "等待下载"
    DownloadStatus.DOWNLOADING -> progressText(row)
    DownloadStatus.PAUSED -> "已暂停 · ${progressText(row)}"
    DownloadStatus.FAILED -> "下载失败"
    DownloadStatus.COMPLETED -> "已下载 · ${formatSize(row.meta.bytes)}"
    DownloadStatus.REMOVING -> "正在取消"
}

private fun progressText(row: DownloadRow): String {
    val percent = row.progress?.let { (it * 100).toInt() }
    val size = formatSize(row.bytesDownloaded)
    return when {
        percent != null && size.isNotBlank() -> "$percent% · $size"
        percent != null -> "$percent%"
        size.isNotBlank() -> size
        else -> "准备中"
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes >= 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f GB", bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024)
    else -> String.format(Locale.US, "%d KB", bytes / 1024)
}
