package com.biubiu.vodcms

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biubiu.vodcms.ui.components.AppToast
import com.biubiu.vodcms.ui.components.ToastHost
import com.biubiu.vodcms.ui.detail.DetailScreen
import com.biubiu.vodcms.ui.downloads.DownloadsScreen
import com.biubiu.vodcms.ui.downloads.OfflineDetailScreen
import com.biubiu.vodcms.ui.home.HomeScreen
import com.biubiu.vodcms.ui.library.FavoritesScreen
import com.biubiu.vodcms.ui.library.HistoryScreen
import com.biubiu.vodcms.ui.search.SearchScreen
import com.biubiu.vodcms.ui.settings.SettingsScreen
import com.biubiu.vodcms.ui.settings.SourceListScreen
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private sealed interface Route {
    @Serializable
    data class Search(val keyword: String, val requestId: Long) : Route
    @Serializable
    data class Detail(val sourceId: String, val vodId: String) : Route
    @Serializable
    data class OfflineDetail(val sourceId: String, val vodId: String, val epIndex: Int) : Route
}

private val routeJson = Json { ignoreUnknownKeys = true }
private val routeListSaver = listSaver<List<Route>, String>(
    save = { list -> list.map { routeJson.encodeToString(Route.serializer(), it) } },
    restore = { list -> list.mapNotNull {
        runCatching { routeJson.decodeFromString(Route.serializer(), it) }.getOrNull()
    } },
)

private enum class AppTab(val label: String, val icon: ImageVector) {
    Home("主页", Icons.Filled.Home),
    Favorites("收藏", Icons.Filled.Favorite),
    History("历史", Icons.Filled.List),
    Downloads("下载", DownloadIcon),
    Settings("设置", Icons.Filled.Settings),
}

@Composable
fun MainNavigation(openSources: Boolean = false) {
    val app = LocalContext.current.applicationContext as App
    val doc by app.sources.doc.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(AppTab.Home) }
    var showSources by rememberSaveable { mutableStateOf(openSources) }
    var prompted by rememberSaveable { mutableStateOf(false) }
    var stack by rememberSaveable(stateSaver = routeListSaver) {
        mutableStateOf<List<Route>>(emptyList())
    }
    val homeGridState = rememberLazyGridState()

    val push: (Route) -> Unit = { stack = stack + it }
    val pop: () -> Unit = { if (stack.isNotEmpty()) stack = stack.dropLast(1) }

    LaunchedEffect(doc) {
        val d = doc
        if (!prompted && d != null && d.items.isEmpty()) {
            prompted = true
            AppToast.show("请先添加数据源")
            showSources = true
        }
    }

    BackHandler(enabled = showSources || stack.isNotEmpty()) {
        if (showSources) showSources = false else pop()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val route = stack.lastOrNull()) {
            null -> {
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            AppTab.entries.forEach { item ->
                                NavigationBarItem(
                                    selected = tab == item,
                                    onClick = { tab = item },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label) },
                                )
                            }
                        }
                    }
                ) { inner ->
                    Box(modifier = Modifier.fillMaxSize().padding(inner)) {
                        when (tab) {
                            AppTab.Home -> HomeScreen(
                                onOpenSources = { showSources = true },
                                onSearch = { keyword ->
                                    push(Route.Search(keyword, System.nanoTime()))
                                },
                                onOpenDetail = { sourceId, vodId ->
                                    push(Route.Detail(sourceId, vodId))
                                },
                                gridState = homeGridState,
                            )
                            AppTab.Favorites -> FavoritesScreen(
                                onOpenDetail = { sourceId, vodId ->
                                    push(Route.Detail(sourceId, vodId))
                                },
                            )
                            AppTab.History -> HistoryScreen(
                                onOpenDetail = { sourceId, vodId ->
                                    push(Route.Detail(sourceId, vodId))
                                },
                            )
                            AppTab.Downloads -> DownloadsScreen(
                                onOpen = { sourceId, vodId, epIndex ->
                                    push(Route.OfflineDetail(sourceId, vodId, epIndex))
                                },
                            )
                            AppTab.Settings -> SettingsScreen(onSources = { showSources = true })
                        }
                    }
                }
                if (showSources) {
                    SourceListScreen(onBack = { showSources = false })
                }
            }
            is Route.Search -> SearchScreen(
                initialKeyword = route.keyword,
                requestId = route.requestId,
                onBack = pop,
                onOpenDetail = { sourceId, vodId -> push(Route.Detail(sourceId, vodId)) },
            )
            is Route.Detail -> DetailScreen(
                sourceId = route.sourceId,
                vodId = route.vodId,
                onBack = pop,
            )
            is Route.OfflineDetail -> OfflineDetailScreen(
                sourceId = route.sourceId,
                vodId = route.vodId,
                initialEpIndex = route.epIndex,
                onBack = pop,
            )
        }

        ToastHost()
    }
}

private val DownloadIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Download",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(11f, 3f)
            lineTo(13f, 3f)
            lineTo(13f, 11f)
            lineTo(16.5f, 11f)
            lineTo(12f, 16f)
            lineTo(7.5f, 11f)
            lineTo(11f, 11f)
            close()
            moveTo(5f, 18f)
            lineTo(19f, 18f)
            lineTo(19f, 20f)
            lineTo(5f, 20f)
            close()
        }
    }.build()
}

@Composable
private fun Placeholder(title: String, subtitle: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
