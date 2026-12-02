package com.biubiu.vodcms.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Source(
    val id: String,
    val title: String,
    val baseUrl: String,
    val from: String = "",
    val audit: Boolean = false,
    val createdAt: Long = 0L,
)

@Serializable
data class SourcesDoc(
    val activeId: String? = null,
    val items: List<Source> = emptyList(),
)

@Serializable
data class ImportItem(
    val title: String = "",
    val url: String = "",
    val audit: Boolean = false,
)

data class ImportResult(
    val added: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val error: String? = null,
)

sealed interface AddResult {
    data class Ok(val source: Source) : AddResult
    data object Duplicate : AddResult
    data class Error(val message: String) : AddResult
}

data class VodClass(
    val id: Int,
    val pid: Int,
    val name: String,
)

data class VodItem(
    val id: String,
    val name: String,
    val pic: String,
    val remarks: String,
)

data class VodPage(
    val page: Int,
    val pageCount: Int,
    val total: Int,
    val items: List<VodItem>,
)

@Serializable
data class Settings(
    val coverRatio: String = "portrait",
    val speed: Float = 2.0f,
    val fullscreen: String = "cw",
    val kidMode: Boolean = false,
    val wifiOnly: Boolean = true,
)

@Serializable
data class Favorite(
    val sourceId: String,
    val sourceTitle: String,
    val vodId: String,
    val name: String,
    val pic: String,
    val remarks: String = "",
    val epIndex: Int = 0,
    val epName: String = "第1集",
    val posMs: Long = 0L,
    val durationMs: Long = 0L,
    val addedAt: Long = 0L,
)

@Serializable
data class HistoryItem(
    val sourceId: String,
    val sourceTitle: String,
    val vodId: String,
    val name: String,
    val pic: String,
    val remarks: String = "",
    val epIndex: Int = 0,
    val epName: String = "第1集",
    val posMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class LibraryDoc(
    val favorites: List<Favorite> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
)

data class Episode(
    val index: Int,
    val name: String,
    val url: String,
)

data class PlayGroup(
    val flag: String,
    val episodes: List<Episode>,
)

data class VodDetail(
    val id: String,
    val name: String,
    val pic: String,
    val remarks: String,
    val groups: List<PlayGroup>,
)


@Serializable
data class DownloadMeta(
    val id: String,
    val sourceId: String,
    val sourceTitle: String,
    val vodId: String,
    val vodName: String,
    val pic: String = "",
    val coverPath: String? = null,
    val epIndex: Int = 0,
    val epName: String = "第1集",
    val url: String = "",
    val createdAt: Long = 0L,
    val attempts: Int = 0,
    val bytes: Long = 0L,
)

@Serializable
data class DownloadsDoc(
    val items: List<DownloadMeta> = emptyList(),
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    REMOVING,
}

data class DownloadRow(
    val meta: DownloadMeta,
    val status: DownloadStatus,
    val progress: Float?,
    val bytesDownloaded: Long,
    val totalBytes: Long,
)
