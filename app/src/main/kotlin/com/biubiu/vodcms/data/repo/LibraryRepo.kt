package com.biubiu.vodcms.data.repo

import com.biubiu.vodcms.data.model.Favorite
import com.biubiu.vodcms.data.model.HistoryItem
import com.biubiu.vodcms.data.model.LibraryDoc
import com.biubiu.vodcms.data.model.Source
import com.biubiu.vodcms.data.model.VodDetail
import com.biubiu.vodcms.data.store.AppStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn

class LibraryRepo(
    private val store: AppStore,
    scope: CoroutineScope,
) {
    val doc: StateFlow<LibraryDoc?> = store.library
        .stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun isFavorite(sourceId: String, vodId: String): Boolean {
        val current = store.library.first()
        return current.favorites.any { it.sourceId == sourceId && it.vodId == vodId }
    }

    suspend fun historyOf(sourceId: String, vodId: String): HistoryItem? {
        val current = store.library.first()
        return current.history.firstOrNull { it.sourceId == sourceId && it.vodId == vodId }
    }

    suspend fun toggleFavorite(
        source: Source,
        detail: VodDetail,
        epIndex: Int,
        epName: String,
        posMs: Long,
    ): Boolean {
        var added = false
        store.editLibrary { lib ->
            val existing = lib.favorites.firstOrNull {
                it.sourceId == source.id && it.vodId == detail.id
            }
            val favorites = if (existing != null) {
                lib.favorites.filterNot { it.sourceId == source.id && it.vodId == detail.id }
            } else {
                added = true
                lib.favorites + Favorite(
                    sourceId = source.id,
                    sourceTitle = source.title,
                    vodId = detail.id,
                    name = detail.name,
                    pic = detail.pic,
                    remarks = detail.remarks,
                    epIndex = epIndex,
                    epName = epName,
                    posMs = posMs,
                    addedAt = System.currentTimeMillis(),
                )
            }
            lib.copy(favorites = favorites)
        }
        return added
    }

    suspend fun touchHistory(
        source: Source,
        detail: VodDetail,
        epIndex: Int,
        epName: String,
        posMs: Long,
        durationMs: Long,
    ) {
        store.editLibrary { lib ->
            val item = HistoryItem(
                sourceId = source.id,
                sourceTitle = source.title,
                vodId = detail.id,
                name = detail.name,
                pic = detail.pic,
                remarks = detail.remarks,
                epIndex = epIndex,
                epName = epName,
                posMs = posMs,
                durationMs = durationMs,
                updatedAt = System.currentTimeMillis(),
            )
            val history = (listOf(item) + lib.history.filterNot {
                it.sourceId == source.id && it.vodId == detail.id
            }).take(500)
            val favorites = lib.favorites.map { fav ->
                if (fav.sourceId == source.id && fav.vodId == detail.id) {
                    fav.copy(epIndex = epIndex, epName = epName, posMs = posMs)
                } else {
                    fav
                }
            }
            lib.copy(history = history, favorites = favorites)
        }
    }

    suspend fun removeFavorite(sourceId: String, vodId: String) {
        store.editLibrary { lib ->
            lib.copy(favorites = lib.favorites.filterNot {
                it.sourceId == sourceId && it.vodId == vodId
            })
        }
    }

    suspend fun removeHistory(sourceId: String, vodId: String) {
        store.editLibrary { lib ->
            lib.copy(history = lib.history.filterNot {
                it.sourceId == sourceId && it.vodId == vodId
            })
        }
    }

    suspend fun clearHistory() {
        store.editLibrary { it.copy(history = emptyList()) }
    }

    suspend fun removeBySource(sourceId: String) {
        store.editLibrary { lib ->
            lib.copy(
                favorites = lib.favorites.filterNot { it.sourceId == sourceId },
                history = lib.history.filterNot { it.sourceId == sourceId },
            )
        }
    }
}
