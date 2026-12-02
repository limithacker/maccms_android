package com.biubiu.vodcms.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.Source
import com.biubiu.vodcms.data.model.VodItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val keyword: String = "",
    val loading: Boolean = false,
    val items: List<VodItem> = emptyList(),
    val error: String? = null,
    val unsupported: Boolean = false,
    val hasSource: Boolean = true,
)

class SearchViewModel(
    private val app: App,
    initialKeyword: String,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState(keyword = initialKeyword))
    val state = _state.asStateFlow()

    private var source: Source? = null
    private var started = false

    init {
        viewModelScope.launch {
            val doc = app.sources.doc.filterNotNull().first()
            source = doc.items.firstOrNull { it.id == doc.activeId }
            _state.update { it.copy(hasSource = source != null) }
            if (source != null) search(initialKeyword)
        }
    }

    fun search(keyword: String) {
        val src = source ?: return
        val kw = keyword.trim()
        if (kw.isEmpty()) return
        _state.update {
            it.copy(keyword = kw, loading = true, error = null, unsupported = false, items = emptyList())
        }
        viewModelScope.launch {
            try {
                val page = app.api.fetchSearch(src, kw)
                _state.update { it.copy(loading = false, items = page.items) }
            } catch (e: Exception) {
                val message = e.message ?: "搜索失败"
                val unsupported = message.contains("403") ||
                    message.contains("拦截") ||
                    message.contains("权限") ||
                    message.contains("未授权")
                _state.update {
                    it.copy(
                        loading = false,
                        unsupported = unsupported,
                        error = if (unsupported) null else message,
                    )
                }
            }
        }
    }
}
