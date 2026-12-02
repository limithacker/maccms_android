package com.biubiu.vodcms.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.biubiu.vodcms.ui.components.CoverImage
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.VodClass
import com.biubiu.vodcms.data.model.VodItem
import com.biubiu.vodcms.ui.components.AppToast
import com.biubiu.vodcms.ui.components.CompactNumberInput
import com.biubiu.vodcms.ui.components.SearchInput
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onOpenSources: () -> Unit,
    onSearch: (String) -> Unit,
    onOpenDetail: (sourceId: String, vodId: String) -> Unit,
    gridState: LazyGridState,
) {
    val app = LocalContext.current.applicationContext as App
    val viewModel: HomeViewModel = viewModel { HomeViewModel(app) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by app.settings.state.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state.sourceId) {
        if (viewModel.consumeSourceChange()) {
            gridState.scrollToItem(0)
        }
    }
    val submitSearch = {
        if (query.isBlank()) AppToast.show("请输入关键词") else onSearch(query.trim())
    }

    if (!state.hasSource) {
        NoSourceScreen(onOpenSources)
        return
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            CategoryDrawer(
                classes = state.classes,
                selectedTypeId = state.selectedTypeId,
                onClose = { scope.launch { drawerState.close() } },
                onSelect = { typeId ->
                    viewModel.selectType(typeId)
                    scope.launch { gridState.scrollToItem(0) }
                    scope.launch { drawerState.close() }
                },
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                    Icon(Icons.Filled.Menu, contentDescription = "分类")
                }
                SearchInput(
                    value = query,
                    onValueChange = { query = it },
                    onSearch = { submitSearch() },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = { submitSearch() }) {
                    Icon(Icons.Filled.Search, contentDescription = "搜索")
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.loading && state.items.isEmpty() ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    state.error != null && state.items.isEmpty() ->
                        ErrorState(state.error ?: "加载失败", onRetry = viewModel::refresh)
                    state.items.isEmpty() ->
                        EmptyState()
                    else -> VodGrid(state.items, settings.coverRatio, gridState) { item ->
                        onOpenDetail(state.sourceId, item.id)
                    }
                }
            }
            if (state.pageCount > 0) {
                PagerBar(
                    page = state.page,
                    pageCount = state.pageCount,
                    loading = state.loading,
                    onGo = { target ->
                        viewModel.goPage(target)
                        scope.launch { gridState.scrollToItem(0) }
                    },
                )
            }
        }
    }
}

@Composable
private fun VodGrid(
    items: List<VodItem>,
    ratio: String,
    gridState: LazyGridState,
    onClick: (VodItem) -> Unit,
) {
    val aspect = if (ratio == "landscape") 16f / 9f else 3f / 4f
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.id }) { item -> VodCard(item, aspect) { onClick(item) } }
    }
}

@Composable
private fun VodCard(item: VodItem, aspect: Float, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        CoverImage(
            url = item.pic,
            contentDescription = item.name,
            modifier = Modifier.fillMaxWidth().aspectRatio(aspect),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.heightIn(min = 40.dp),
        )
    }
}

@Composable
private fun PagerBar(page: Int, pageCount: Int, loading: Boolean, onGo: (Int) -> Unit) {
    var input by remember { mutableStateOf(page.toString()) }
    LaunchedEffect(page) { input = page.toString() }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$page/$pageCount", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        CompactNumberInput(
            value = input,
            onValueChange = { value -> input = value.filter { it.isDigit() }.take(5) },
        )
        TextButton(
            enabled = !loading,
            onClick = {
                val target = input.toIntOrNull()
                if (target == null || target < 1 || target > pageCount) {
                    AppToast.show("页码超出范围")
                    input = page.toString()
                } else {
                    onGo(target)
                }
            },
        ) { Text("跳转") }
        IconButton(
            enabled = !loading,
            onClick = { if (page <= 1) AppToast.show("已在第一页") else onGo(page - 1) },
        ) { Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "上一页") }
        IconButton(
            enabled = !loading,
            onClick = { if (page >= pageCount) AppToast.show("已在最后一页") else onGo(page + 1) },
        ) { Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "下一页") }
    }
}

@Composable
private fun CategoryDrawer(
    classes: List<VodClass>,
    selectedTypeId: Int?,
    onClose: () -> Unit,
    onSelect: (Int?) -> Unit,
) {
    val roots = remember(classes) { classes.filter { it.pid == 0 } }
    val selectedParent = remember(classes, selectedTypeId) {
        classes.firstOrNull { it.id == selectedTypeId }?.pid?.takeIf { it != 0 }
    }
    var parentId by remember { mutableStateOf(selectedParent ?: roots.firstOrNull()?.id) }
    LaunchedEffect(selectedParent, roots) {
        parentId = selectedParent ?: roots.firstOrNull()?.id
    }

    ModalDrawerSheet(
        modifier = Modifier.width(300.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("选择分类", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "关闭")
            }
        }
        HorizontalDivider()
        Row(modifier = Modifier.fillMaxSize()) {
            LazyColumn(modifier = Modifier.weight(0.42f)) {
                item {
                    DrawerRow(
                        text = "全部",
                        checked = selectedTypeId == null,
                        highlighted = selectedTypeId == null,
                        onClick = { onSelect(null) },
                    )
                }
                items(roots, key = { it.id }) { root ->
                    DrawerRow(
                        text = root.name,
                        checked = false,
                        highlighted = selectedParent == root.id,
                        onClick = {
                            parentId = root.id
                            if (classes.none { it.pid == root.id }) onSelect(root.id)
                        },
                    )
                }
            }
            VerticalDivider()
            LazyColumn(modifier = Modifier.weight(0.58f)) {
                val children = classes.filter { it.pid == parentId }
                if (children.isEmpty()) {
                    item {
                        Text(
                            "暂无子分类",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                items(children, key = { it.id }) { child ->
                    DrawerRow(
                        text = child.name,
                        checked = selectedTypeId == child.id,
                        highlighted = selectedTypeId == child.id,
                        onClick = { onSelect(child.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerRow(
    text: String,
    checked: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(
                if (highlighted) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (checked) Text("✓", color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun NoSourceScreen(onOpenSources: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {}) {
                Icon(Icons.Filled.Menu, contentDescription = "分类")
            }
            Text(
                "搜索影视",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("请先添加数据源", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "在设置 → 数据源设置中添加或导入 m3u8 采集地址",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onOpenSources) { Text("去添加数据源") }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("暂无数据", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("重试") }
        }
    }
}
