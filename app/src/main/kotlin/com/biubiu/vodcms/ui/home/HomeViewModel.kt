package com.biubiu.vodcms.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.Source
import com.biubiu.vodcms.data.model.VodClass
import com.biubiu.vodcms.data.model.VodItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val hasSource: Boolean = false,
    val sourceId: String = "",
    val sourceTitle: String = "",
    val classes: List<VodClass> = emptyList(),
    val selectedTypeId: Int? = null,
    val page: Int = 1,
    val pageCount: Int = 0,
    val total: Int = 0,
    val items: List<VodItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

class HomeViewModel(private val app: App) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()

    private var source: Source? = null
    private var loadJob: Job? = null
    private var observedSourceId: String = ""

    init {
        viewModelScope.launch {
            app.sources.doc.collect { doc ->
                val active = doc?.let { d -> d.items.firstOrNull { it.id == d.activeId } }
                val changed = active?.id != source?.id ||
                    active?.baseUrl != source?.baseUrl ||
                    active?.from != source?.from
                if (changed) {
                    source = active
                    _state.update {
                        it.copy(
                            hasSource = active != null,
                            sourceId = active?.id.orEmpty(),
                            sourceTitle = active?.title.orEmpty(),
                            selectedTypeId = null,
                            page = 1,
                            pageCount = 0,
                            total = 0,
                            items = emptyList(),
                            error = null,
                            loading = false,
                        )
                    }
                    if (active != null) {
                        loadClasses(active)
                        load(1)
                    }
                } else if (active != null && active.title != _state.value.sourceTitle) {
                    _state.update { it.copy(sourceTitle = active.title) }
                }
            }
        }
    }

    /** 首次进入或切换数据源后返回 true；从详情/搜索返回时返回 false。 */
    fun consumeSourceChange(): Boolean {
        val current = _state.value.sourceId
        if (current == observedSourceId) return false
        observedSourceId = current
        return true
    }

    fun refresh() = load(_state.value.page.coerceAtLeast(1))

    fun selectType(typeId: Int?) {
        if (_state.value.selectedTypeId == typeId) return
        _state.update { it.copy(selectedTypeId = typeId) }
        load(1)
    }

    fun goPage(page: Int) {
        val max = _state.value.pageCount.coerceAtLeast(1)
        load(page.coerceIn(1, max))
    }

    private fun loadClasses(src: Source) {
        viewModelScope.launch {
            runCatching { app.api.fetchClasses(src) }
                .onSuccess { list -> _state.update { it.copy(classes = list) } }
        }
    }

    private fun load(page: Int) {
        val src = source ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val data = app.api.fetchList(src, page, _state.value.selectedTypeId)
                _state.update {
                    it.copy(
                        loading = false,
                        items = data.items,
                        page = data.page.coerceAtLeast(1),
                        pageCount = data.pageCount,
                        total = data.total,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "加载失败") }
            }
        }
    }
}
