package com.biubiu.vodcms.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biubiu.vodcms.App
import com.biubiu.vodcms.data.model.Source
import com.biubiu.vodcms.data.model.VodItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val keyword: String = "",
    val loading: Boolean = false,
    val items: List<VodItem> = emptyList(),
    val error: String? = null,
    val unsupported: Boolean = false,
    val hasSource: Boolean = true,
    val sourceId: String? = null,
    val sourceTitle: String? = null,
)

class SearchViewModel(
    private val app: App,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state = _state.asStateFlow()

    private var source: Source? = null
    private var requestSeq = 0
    private var lastRequestId: Long? = null
    private var pendingSearch = false

    init {
        viewModelScope.launch {
            app.sources.doc.filterNotNull().collect { doc ->
                val previous = source
                val next = doc.items.firstOrNull { it.id == doc.activeId }
                source = next
                _state.update {
                    it.copy(hasSource = next != null, sourceId = next?.id, sourceTitle = next?.title)
                }

                if (next?.id != previous?.id) {
                    // 切源只作废旧结果并取消在途请求，不自动重搜；等用户再点搜索
                    requestSeq++
                    _state.update {
                        it.copy(items = emptyList(), loading = false, error = null, unsupported = false)
                    }
                    if (previous == null && next != null && pendingSearch && _state.value.keyword.isNotBlank()) {
                        pendingSearch = false
                        search(_state.value.keyword)
                    } else {
                        pendingSearch = false
                    }
                }
            }
        }
    }

    /** 每次从首页进入搜索页调用一次；requestId 相同表示从详情返回，不重复搜索。 */
    fun start(keyword: String, requestId: Long) {
        if (lastRequestId == requestId) return
        lastRequestId = requestId
        val kw = keyword.trim()
        requestSeq++
        _state.update {
            it.copy(keyword = kw, items = emptyList(), loading = false, error = null, unsupported = false)
        }
        if (kw.isEmpty()) return
        if (source == null) {
            pendingSearch = true
        } else {
            search(kw)
        }
    }

    fun search(keyword: String) {
        val src = source ?: return
        val kw = keyword.trim()
        if (kw.isEmpty()) return
        val seq = ++requestSeq
        _state.update {
            it.copy(keyword = kw, loading = true, error = null, unsupported = false, items = emptyList())
        }
        viewModelScope.launch {
            try {
                val page = app.api.fetchSearch(src, kw)
                if (seq != requestSeq) return@launch
                _state.update { it.copy(loading = false, items = page.items) }
            } catch (e: Exception) {
                if (seq != requestSeq) return@launch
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
