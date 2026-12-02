package com.biubiu.vodcms.data.repo

import com.biubiu.vodcms.core.SourceUrl
import com.biubiu.vodcms.data.model.AddResult
import com.biubiu.vodcms.data.model.ImportItem
import com.biubiu.vodcms.data.model.ImportResult
import com.biubiu.vodcms.data.model.Source
import com.biubiu.vodcms.data.model.SourcesDoc
import com.biubiu.vodcms.data.remote.JsonIn
import com.biubiu.vodcms.data.remote.VodApi
import com.biubiu.vodcms.data.remote.bool
import com.biubiu.vodcms.data.remote.str
import com.biubiu.vodcms.data.store.AppStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.JsonObject
import java.net.URI
import java.util.UUID

class SourceRepo(
    private val store: AppStore,
    private val api: VodApi,
    scope: CoroutineScope,
) {

    val doc: StateFlow<SourcesDoc?> = store.sources
        .map { it as SourcesDoc? }
        .stateIn(scope, SharingStarted.Eagerly, null)

    fun active(): Source? {
        val d = doc.value ?: return null
        return d.items.firstOrNull { it.id == d.activeId }
    }

    fun keyOf(source: Source): String = SourceUrl.key(source.baseUrl, source.from)

    suspend fun add(rawTitle: String, rawUrl: String, audit: Boolean): AddResult {
        val parsed = SourceUrl.parse(rawUrl).getOrElse {
            return AddResult.Error(it.message ?: "地址格式不正确")
        }
        val current = store.sources.first()
        if (current.items.any { SourceUrl.key(it.baseUrl, it.from) == SourceUrl.key(parsed.baseUrl, parsed.from) }) {
            return AddResult.Duplicate
        }
        val source = Source(
            id = UUID.randomUUID().toString(),
            title = rawTitle.trim().ifBlank { defaultTitle(parsed.baseUrl) },
            baseUrl = parsed.baseUrl,
            from = parsed.from,
            audit = audit,
            createdAt = System.currentTimeMillis(),
        )
        val error = api.validate(source)
        if (error != null) return AddResult.Error(error)
        store.editSources { d ->
            d.copy(
                activeId = d.activeId ?: source.id,
                items = d.items + source,
            )
        }
        return AddResult.Ok(source)
    }

    suspend fun update(source: Source, rawTitle: String, rawUrl: String, audit: Boolean): AddResult {
        val parsed = SourceUrl.parse(rawUrl).getOrElse {
            return AddResult.Error(it.message ?: "地址格式不正确")
        }
        val current = store.sources.first()
        val key = SourceUrl.key(parsed.baseUrl, parsed.from)
        if (current.items.any { it.id != source.id && SourceUrl.key(it.baseUrl, it.from) == key }) {
            return AddResult.Duplicate
        }
        val updated = source.copy(
            title = rawTitle.trim().ifBlank { defaultTitle(parsed.baseUrl) },
            baseUrl = parsed.baseUrl,
            from = parsed.from,
            audit = audit,
        )
        val error = api.validate(updated)
        if (error != null) return AddResult.Error(error)
        store.editSources { d ->
            d.copy(items = d.items.map { if (it.id == updated.id) updated else it })
        }
        return AddResult.Ok(updated)
    }

    suspend fun remove(id: String) {
        store.editSources { d ->
            val left = d.items.filterNot { it.id == id }
            d.copy(
                items = left,
                activeId = if (d.activeId == id) left.firstOrNull()?.id else d.activeId,
            )
        }
    }

    suspend fun activate(id: String) {
        store.editSources { it.copy(activeId = id) }
    }

    suspend fun importFrom(rawUrl: String): ImportResult {
        val text = try {
            api.fetchText(rawUrl.trim())
        } catch (e: Exception) {
            return ImportResult(error = e.message ?: "无法下载 JSON")
        }
        val array = JsonIn.parseArray(text) ?: return ImportResult(error = "不是有效的 JSON 数组")
        val current = store.sources.first()
        val existing = current.items.map { SourceUrl.key(it.baseUrl, it.from) }.toMutableSet()
        val newcomers = mutableListOf<Source>()
        var skipped = 0
        var failed = 0
        for (element in array) {
            val obj = element as? JsonObject ?: run { failed++; continue }
            val item = ImportItem(
                title = obj.str("title"),
                url = obj.str("url"),
                audit = obj.bool("audit"),
            )
            val parsed = SourceUrl.parse(item.url).getOrNull()
            if (parsed == null) {
                failed++
                continue
            }
            val key = SourceUrl.key(parsed.baseUrl, parsed.from)
            if (!existing.add(key)) {
                skipped++
                continue
            }
            newcomers += Source(
                id = UUID.randomUUID().toString(),
                title = item.title.ifBlank { defaultTitle(parsed.baseUrl) },
                baseUrl = parsed.baseUrl,
                from = parsed.from,
                audit = item.audit,
                createdAt = System.currentTimeMillis(),
            )
        }
        if (newcomers.isNotEmpty()) {
            store.editSources { d ->
                d.copy(
                    activeId = d.activeId ?: newcomers.first().id,
                    items = d.items + newcomers,
                )
            }
        }
        return ImportResult(added = newcomers.size, skipped = skipped, failed = failed)
    }

    private fun defaultTitle(baseUrl: String): String =
        runCatching { URI(baseUrl).host }.getOrNull()?.removePrefix("www.") ?: "数据源"
}
