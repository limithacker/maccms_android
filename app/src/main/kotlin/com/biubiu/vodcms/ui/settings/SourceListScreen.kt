package com.biubiu.vodcms.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.AddResult
import com.biubiu.vodcms.data.model.Source
import com.biubiu.vodcms.ui.components.AppToast
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceListScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val doc by app.sources.doc.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Source?>(null) }
    var showImport by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Source?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("数据源设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = { showImport = true }) { Text("导入") }
                    IconButton(onClick = { showAdd = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "新增")
                    }
                },
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            val d = doc
            when {
                d == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                d.items.isEmpty() -> EmptySources(onAdd = { showAdd = true })
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(d.items, key = { it.id }) { source ->
                        SourceRow(
                            source = source,
                            active = source.id == d.activeId,
                            onActivate = {
                                scope.launch {
                                    if (source.audit && app.settings.state.value.kidMode) {
                                        app.settings.setKidMode(false)
                                        AppToast.show("青少年模式已关闭")
                                    }
                                    app.sources.activate(source.id)
                                }
                            },
                            onEdit = { editing = source },
                            onDelete = { deleting = source },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showAdd) {
        SourceEditDialog(
            initial = null,
            onDismiss = { showAdd = false },
            onSaved = { showAdd = false },
        )
    }
    editing?.let { source ->
        SourceEditDialog(
            initial = source,
            onDismiss = { editing = null },
            onSaved = { editing = null },
        )
    }
    if (showImport) {
        ImportDialog(onDismiss = { showImport = false })
    }
    deleting?.let { source ->
        ConfirmDialog(
            title = "删除数据源",
            message = "删除「${source.title}」后，该源的收藏和历史也会一起删除。确定删除？",
            confirmText = "删除",
            onConfirm = {
                scope.launch {
                    app.library.removeBySource(source.id)
                    app.sources.remove(source.id)
                    AppToast.show("已删除")
                }
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun EmptySources(onAdd: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("还没有数据源", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "添加或导入 m3u8 采集地址",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAdd) { Text("新增数据源") }
        }
    }
}

@Composable
private fun SourceRow(
    source: Source,
    active: Boolean,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        source.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (source.audit) {
                        Spacer(Modifier.width(6.dp))
                        Text("仅限成人", color = MaterialTheme.colorScheme.error, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    source.baseUrl + if (source.from.isNotBlank()) "  (${source.from})" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (active) {
                Text("已激活", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
            } else {
                TextButton(onClick = onActivate) { Text("激活") }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "修改", modifier = Modifier.height(20.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "删除", modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SourceEditDialog(initial: Source?, onDismiss: () -> Unit, onSaved: (Source) -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf(initial?.title ?: "") }
    var url by remember {
        mutableStateOf(
            initial?.let {
                if (it.from.isBlank()) it.baseUrl else "${it.baseUrl}/from/${it.from}/at/json"
            } ?: ""
        )
    }
    var audit by remember { mutableStateOf(initial?.audit ?: false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text(if (initial == null) "新增数据源" else "修改数据源") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("数据源地址") },
                    placeholder = { Text("https://host/api.php/provide/vod/from/xxx/at/json") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("青少年受限", modifier = Modifier.weight(1f))
                    Switch(checked = audit, onCheckedChange = { audit = it })
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && url.isNotBlank(),
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        val result = if (initial == null) {
                            app.sources.add(title, url, audit)
                        } else {
                            app.sources.update(initial, title, url, audit)
                        }
                        busy = false
                        when (result) {
                            is AddResult.Ok -> {
                                AppToast.show(if (initial == null) "已添加" else "已保存")
                                onSaved(result.source)
                            }
                            AddResult.Duplicate -> error = "该地址已存在"
                            is AddResult.Error -> error = result.message
                        }
                    }
                },
            ) { Text(if (busy) "校验中…" else "确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun ImportDialog(onDismiss: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text("导入数据源") },
        text = {
            Column {
                Text(
                    "填写一个 JSON 文件的地址，格式：[{\"title\":\"虎牙\",\"url\":\"https://...\"}]",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("JSON 地址") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && url.isNotBlank(),
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        val result = app.sources.importFrom(url)
                        busy = false
                        if (result.error != null) {
                            error = result.error
                        } else {
                            AppToast.show("导入 ${result.added}，跳过 ${result.skipped}，失败 ${result.failed}")
                            onDismiss()
                        }
                    }
                },
            ) { Text(if (busy) "导入中…" else "导入") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
