package com.biubiu.vodcms.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.biubiu.vodcms.ui.components.CoverImage
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.Favorite
import com.biubiu.vodcms.data.model.HistoryItem
import com.biubiu.vodcms.ui.components.AppToast
import com.biubiu.vodcms.ui.settings.ConfirmDialog
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun FavoritesScreen(onOpenDetail: (sourceId: String, vodId: String) -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val doc by app.library.doc.collectAsStateWithLifecycle()
    val sources by app.sources.doc.collectAsStateWithLifecycle()
    val settings by app.settings.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Favorite?>(null) }

    val auditIds = remember(sources) {
        sources?.items?.filter { it.audit }?.map { it.id }?.toSet() ?: emptySet()
    }
    val favorites = doc?.favorites.orEmpty().filterNot {
        settings.kidMode && it.sourceId in auditIds
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader("收藏", "${favorites.size} 条")
        if (favorites.isEmpty()) {
            EmptyHint("暂无收藏")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(favorites, key = { it.sourceId + it.vodId }) { item ->
                    LibraryRow(
                        name = item.name,
                        pic = item.pic,
                        sourceTitle = item.sourceTitle,
                        progress = progressLabel(item.epName, item.epIndex, item.posMs),
                        actionLabel = "取消收藏",
                        onOpen = { onOpenDetail(item.sourceId, item.vodId) },
                        onAction = { pending = item },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    pending?.let { item ->
        ConfirmDialog(
            title = "取消收藏",
            message = "确定取消收藏「${item.name}」？",
            confirmText = "取消收藏",
            onConfirm = {
                scope.launch {
                    app.library.removeFavorite(item.sourceId, item.vodId)
                    AppToast.show("已取消收藏")
                }
                pending = null
            },
            onDismiss = { pending = null },
        )
    }
}

@Composable
fun HistoryScreen(onOpenDetail: (sourceId: String, vodId: String) -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val doc by app.library.doc.collectAsStateWithLifecycle()
    val sources by app.sources.doc.collectAsStateWithLifecycle()
    val settings by app.settings.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<HistoryItem?>(null) }
    var clearConfirm by remember { mutableStateOf(false) }

    val auditIds = remember(sources) {
        sources?.items?.filter { it.audit }?.map { it.id }?.toSet() ?: emptySet()
    }
    val history = doc?.history.orEmpty().filterNot {
        settings.kidMode && it.sourceId in auditIds
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader("历史", "${history.size} 条") {
            TextButton(onClick = { if (history.isNotEmpty()) clearConfirm = true }) {
                Text("清空")
            }
        }
        if (history.isEmpty()) {
            EmptyHint("暂无历史")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(history, key = { it.sourceId + it.vodId }) { item ->
                    LibraryRow(
                        name = item.name,
                        pic = item.pic,
                        sourceTitle = item.sourceTitle,
                        progress = progressLabel(item.epName, item.epIndex, item.posMs),
                        actionLabel = "删除历史",
                        onOpen = { onOpenDetail(item.sourceId, item.vodId) },
                        onAction = { pending = item },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    pending?.let { item ->
        ConfirmDialog(
            title = "删除历史",
            message = "确定删除「${item.name}」的观看记录？",
            confirmText = "删除",
            onConfirm = {
                scope.launch {
                    app.library.removeHistory(item.sourceId, item.vodId)
                    AppToast.show("已删除")
                }
                pending = null
            },
            onDismiss = { pending = null },
        )
    }

    if (clearConfirm) {
        ConfirmDialog(
            title = "清空历史记录",
            message = "确定清空全部历史记录？此操作不可恢复。",
            confirmText = "清空",
            onConfirm = {
                scope.launch {
                    app.library.clearHistory()
                    AppToast.show("已清空")
                }
                clearConfirm = false
            },
            onDismiss = { clearConfirm = false },
        )
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (action != null) action()
    }
}

@Composable
private fun LibraryRow(
    name: String,
    pic: String,
    sourceTitle: String,
    progress: String,
    actionLabel: String,
    onOpen: () -> Unit,
    onAction: () -> Unit,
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
            CoverImage(
                url = pic,
                contentDescription = name,
                modifier = Modifier.width(coverWidth).fillMaxHeight(),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        sourceTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        progress,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onAction) { Text(actionLabel) }
                }
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun progressLabel(epName: String, epIndex: Int, posMs: Long): String {
    if (posMs <= 0 && epIndex == 0) return "第1集 00:00"
    return "${epName.ifBlank { "第${epIndex + 1}集" }} ${formatTime(posMs)}"
}

private fun formatTime(ms: Long): String {
    val total = ms / 1000
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
