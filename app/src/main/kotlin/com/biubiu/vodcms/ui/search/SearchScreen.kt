package com.biubiu.vodcms.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.biubiu.vodcms.ui.components.CoverImage
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.VodItem
import com.biubiu.vodcms.ui.components.SearchInput
import com.biubiu.vodcms.ui.components.AppToast

@Composable
fun SearchScreen(
    initialKeyword: String,
    requestId: Long,
    onBack: () -> Unit,
    onOpenDetail: (sourceId: String, vodId: String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as App
    val viewModel: SearchViewModel = viewModel { SearchViewModel(app) }
    LaunchedEffect(requestId) {
        viewModel.start(initialKeyword, requestId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val doc by app.sources.doc.collectAsStateWithLifecycle()
    val activeSourceId = doc?.activeId.orEmpty()

    var query by rememberSaveable(initialKeyword) { mutableStateOf(initialKeyword) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
            }
            SearchInput(
                value = query,
                onValueChange = { query = it },
                onSearch = {
                    if (query.isBlank()) AppToast.show("请输入关键词") else viewModel.search(query)
                },
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    if (query.isBlank()) AppToast.show("请输入关键词") else viewModel.search(query)
                },
            ) { Text("搜索") }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.unsupported -> Message("该数据源不支持搜索")
                state.error != null -> ErrorMessage(state.error ?: "搜索失败") { viewModel.search(query) }
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.items.isEmpty() -> Message("未找到相关内容")
                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    val resultSourceId = state.sourceId ?: activeSourceId
                    items(state.items, key = { it.id }) { item ->
                        SearchRow(item, state.sourceTitle.orEmpty()) {
                            onOpenDetail(resultSourceId, item.id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchRow(item: VodItem, sourceName: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        CoverImage(
            url = item.pic,
            contentDescription = item.name,
            modifier = Modifier.fillMaxWidth(0.33f).aspectRatio(3f / 4f),
        )
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                item.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (sourceName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    sourceName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.remarks.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    item.remarks,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErrorMessage(message: String, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("重试") }
        }
    }
}
