package com.biubiu.vodcms.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.Episode
import com.biubiu.vodcms.data.model.HistoryItem
import com.biubiu.vodcms.data.model.Source
import com.biubiu.vodcms.data.model.VodDetail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val source: Source? = null,
    val detail: VodDetail? = null,
    val episodes: List<Episode> = emptyList(),
    val currentIndex: Int = 0,
    val startPosMs: Long = 0L,
    val isFavorite: Boolean = false,
    val history: HistoryItem? = null,
)

class DetailViewModel(
    private val app: App,
    private val sourceId: String,
    private val vodId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val doc = app.sources.doc.filterNotNull().first()
            val source = doc.items.firstOrNull { it.id == sourceId }
            if (source == null) {
                _state.update { it.copy(loading = false, error = "数据源已删除") }
                return@launch
            }
            try {
                val detail = app.api.fetchDetail(source, vodId)
                val group = pickGroup(detail)
                val episodes = group?.episodes.orEmpty()
                val history = app.library.historyOf(source.id, detail.id)
                val index = history?.let { h ->
                    episodes.indexOfFirst { it.index == h.epIndex }.takeIf { it >= 0 }
                } ?: 0
                val favorite = app.library.isFavorite(source.id, detail.id)
                _state.update {
                    it.copy(
                        loading = false,
                        source = source,
                        detail = detail,
                        episodes = episodes,
                        currentIndex = index,
                        startPosMs = history?.posMs ?: 0L,
                        isFavorite = favorite,
                        history = history,
                    )
                }
                if (episodes.isNotEmpty()) {
                    app.library.touchHistory(
                        source = source,
                        detail = detail,
                        epIndex = episodes[index].index,
                        epName = episodes[index].name,
                        posMs = history?.posMs ?: 0L,
                        durationMs = 0L,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "加载失败") }
            }
        }
    }

    /**
     * 复用的 ViewModel 再次进入详情时，重新读取历史进度。
     * 不重新请求详情，只同步 currentIndex / startPosMs / history。
     */
    fun refreshHistory() {
        val s = _state.value
        val source = s.source ?: return
        val detail = s.detail ?: return
        if (s.episodes.isEmpty()) return
        viewModelScope.launch {
            val history = app.library.historyOf(source.id, detail.id) ?: return@launch
            val index = s.episodes.indexOfFirst { it.index == history.epIndex }
                .takeIf { it >= 0 } ?: s.currentIndex
            if (index == s.currentIndex && history.posMs == s.startPosMs && history == s.history) {
                return@launch
            }
            _state.update {
                it.copy(currentIndex = index, startPosMs = history.posMs, history = history)
            }
        }
    }

    fun selectEpisode(index: Int, resetPosition: Boolean = true) {
        val s = _state.value
        val episode = s.episodes.getOrNull(index) ?: return
        _state.update {
            it.copy(
                currentIndex = index,
                startPosMs = if (resetPosition) 0L else it.startPosMs,
            )
        }
        val source = s.source ?: return
        val detail = s.detail ?: return
        viewModelScope.launch {
            app.library.touchHistory(
                source = source,
                detail = detail,
                epIndex = episode.index,
                epName = episode.name,
                posMs = if (resetPosition) 0L else s.startPosMs,
                durationMs = 0L,
            )
        }
    }

    fun nextEpisode() {
        val s = _state.value
        if (s.currentIndex + 1 < s.episodes.size) {
            selectEpisode(s.currentIndex + 1)
        }
    }

    fun toggleFavorite() {
        val s = _state.value
        val source = s.source ?: return
        val detail = s.detail ?: return
        val episode = s.episodes.getOrNull(s.currentIndex)
        viewModelScope.launch {
            val added = app.library.toggleFavorite(
                source = source,
                detail = detail,
                epIndex = episode?.index ?: 0,
                epName = episode?.name ?: "第1集",
                posMs = 0L,
            )
            _state.update { it.copy(isFavorite = added) }
        }
    }

    fun saveProgress(positionMs: Long, durationMs: Long) {
        val s = _state.value
        val source = s.source ?: return
        val detail = s.detail ?: return
        val episode = s.episodes.getOrNull(s.currentIndex) ?: return
        if (positionMs <= 0) return
        viewModelScope.launch {
            app.library.touchHistory(
                source = source,
                detail = detail,
                epIndex = episode.index,
                epName = episode.name,
                posMs = positionMs,
                durationMs = durationMs,
            )
        }
    }

    private fun pickGroup(detail: VodDetail) =
        detail.groups.firstOrNull { it.flag.contains("m3u8", ignoreCase = true) }
            ?: detail.groups.firstOrNull { group ->
                group.episodes.any { it.url.contains(".m3u8", ignoreCase = true) }
            }
}
