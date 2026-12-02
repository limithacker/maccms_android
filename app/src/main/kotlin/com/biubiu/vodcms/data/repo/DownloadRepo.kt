package com.biubiu.vodcms.data.repo

import android.content.Context
import android.net.Uri
import android.os.StatFs
import androidx.media3.common.MimeTypes
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import com.biubiu.vodcms.data.model.DownloadMeta
import com.biubiu.vodcms.data.model.DownloadRow
import com.biubiu.vodcms.data.model.DownloadStatus
import com.biubiu.vodcms.data.model.DownloadsDoc
import com.biubiu.vodcms.data.store.AppStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.Executors

class DownloadRepo(
    private val context: Context,
    private val store: AppStore,
    private val scope: CoroutineScope,
    private val http: OkHttpClient = OkHttpClient(),
) {
    private val databaseProvider = StandaloneDatabaseProvider(context)

    val cache: SimpleCache = SimpleCache(
        File(context.filesDir, "download_cache"),
        NoOpCacheEvictor(),
        databaseProvider,
    )

    /** 播放器用：只读缓存，在线播放不写缓存，避免悄悄占空间。 */
    val playerDataSourceFactory: CacheDataSource.Factory = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(
            DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        )
        .setCacheWriteDataSinkFactory(null)

    private val downloadManager: DownloadManager = DownloadManager(
        context,
        databaseProvider,
        cache,
        DefaultHttpDataSource.Factory(),
        Executors.newFixedThreadPool(2),
    ).apply {
        setMaxParallelDownloads(2)
        setMinRetryCount(3)
    }

    private val downloadMap = MutableStateFlow<Map<String, Download>>(emptyMap())
    private val downloadsPaused = MutableStateFlow(true)
    private val backgroundPaused = mutableSetOf<String>()

    private val metaDoc: StateFlow<DownloadsDoc> = store.downloads
        .stateIn(scope, SharingStarted.Eagerly, DownloadsDoc())

    val rows: StateFlow<List<DownloadRow>> = combine(metaDoc, downloadMap, downloadsPaused) { doc, map, paused ->
        doc.items.map { meta ->
            val download = map[meta.id]
            DownloadRow(
                meta = meta,
                status = download?.let {
                    val raw = statusOf(it.state)
                    if (paused && (raw == DownloadStatus.QUEUED || raw == DownloadStatus.DOWNLOADING)) {
                        DownloadStatus.PAUSED
                    } else raw
                } ?: DownloadStatus.PAUSED,
                progress = download?.percentDownloaded
                    ?.takeIf { it >= 0f }
                    ?.div(100f)
                    ?.coerceIn(0f, 1f),
                bytesDownloaded = download?.bytesDownloaded ?: 0L,
                totalBytes = download?.contentLength ?: 0L,
            )
        }.sortedByDescending { it.meta.createdAt }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        downloadManager.addListener(object : DownloadManager.Listener {
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?,
            ) {
                downloadMap.update { it + (download.request.id to download) }
                when (download.state) {
                    Download.STATE_COMPLETED -> onCompleted(download)
                    Download.STATE_FAILED -> scheduleAutoRetry(download)
                    else -> Unit
                }
            }

            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                downloadMap.update { it - download.request.id }
            }
        })
        refresh()
        scope.launch {
            while (true) {
                delay(500)
                if (downloadMap.value.values.any {
                        it.state == Download.STATE_DOWNLOADING || it.state == Download.STATE_QUEUED
                    }
                ) {
                    refresh()
                }
            }
        }
        // 仅前台：上次进程退出/被杀后重新进入，一律先暂停，等用户手动继续
        rows.value.forEach { row ->
            if (row.status == DownloadStatus.DOWNLOADING || row.status == DownloadStatus.QUEUED) {
                runCatching { downloadManager.setStopReason(row.meta.id, STOP_REASON_PAUSED) }
            }
        }
    }

    fun enqueue(meta: DownloadMeta) {
        val current = rows.value.firstOrNull { it.meta.id == meta.id }
        when (current?.status) {
            DownloadStatus.COMPLETED -> return
            DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> return
            DownloadStatus.PAUSED -> {
                if (downloadMap.value.containsKey(meta.id)) {
                    runCatching { downloadManager.setStopReason(meta.id, Download.STOP_REASON_NONE) }
                    return
                }
            }
            DownloadStatus.FAILED -> {
                retry(meta.id)
                return
            }
            else -> Unit
        }

        scope.launch {
            store.editDownloads { doc ->
                doc.copy(items = doc.items.filterNot { it.id == meta.id } + meta.copy(attempts = 0))
            }
        }
        downloadManager.resumeDownloads()
        addRequest(meta)
        saveCover(meta)
    }

    fun pause(id: String) {
        backgroundPaused.remove(id)
        runCatching { downloadManager.setStopReason(id, STOP_REASON_PAUSED) }
        refresh()
    }

    fun resume(id: String) {
        backgroundPaused.remove(id)
        downloadManager.resumeDownloads()
        runCatching { downloadManager.setStopReason(id, Download.STOP_REASON_NONE) }
        refresh()
    }

    fun retry(id: String) {
        val meta = metaDoc.value.items.firstOrNull { it.id == id } ?: return
        scope.launch {
            store.editDownloads { doc ->
                doc.copy(items = doc.items.map { if (it.id == id) it.copy(attempts = 0) else it })
            }
            runCatching { downloadManager.removeDownload(id) }
            delay(400)
            downloadManager.resumeDownloads()
            addRequest(meta.copy(attempts = 0))
        }
    }

    fun cancel(id: String) = delete(id)

    fun delete(id: String) {
        val cover = metaDoc.value.items.firstOrNull { it.id == id }?.coverPath
        scope.launch {
            runCatching { downloadManager.removeDownload(id) }
            store.editDownloads { doc -> doc.copy(items = doc.items.filterNot { it.id == id }) }
            cover?.let { runCatching { File(it).delete() } }
        }
    }

    fun pauseForBackground() {
        rows.value.forEach { row ->
            if (row.status == DownloadStatus.DOWNLOADING || row.status == DownloadStatus.QUEUED) {
                backgroundPaused += row.meta.id
                runCatching { downloadManager.setStopReason(row.meta.id, STOP_REASON_PAUSED) }
            }
        }
        refresh()
    }

    fun resumeAfterBackground() {
        val ids = backgroundPaused.toList()
        backgroundPaused.clear()
        ids.forEach { id ->
            val row = rows.value.firstOrNull { it.meta.id == id }
            if (row != null && downloadMap.value.containsKey(id)) {
                runCatching { downloadManager.setStopReason(id, Download.STOP_REASON_NONE) }
            }
        }
        refresh()
    }

    fun freeBytes(): Long = runCatching {
        StatFs(context.filesDir.absolutePath).availableBytes
    }.getOrDefault(0L)

    private fun addRequest(meta: DownloadMeta) {
        val request = DownloadRequest.Builder(meta.id, Uri.parse(meta.url))
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .build()
        runCatching { downloadManager.addDownload(request) }
            .onFailure {
                scope.launch {
                    store.editDownloads { doc ->
                        doc.copy(
                            items = doc.items.map {
                                if (it.id == meta.id) it.copy(attempts = 2) else it
                            }
                        )
                    }
                }
            }
        refresh()
    }

    private fun refresh() {
        val map = mutableMapOf<String, Download>()
        runCatching {
            downloadManager.downloadIndex.getDownloads().use { cursor ->
                while (cursor.moveToNext()) {
                    val d = cursor.download
                    map[d.request.id] = d
                }
            }
        }
        downloadMap.value = map
        downloadsPaused.value = downloadManager.downloadsPaused
    }

    private fun onCompleted(download: Download) {
        val size = if (download.contentLength > 0) download.contentLength else download.bytesDownloaded
        updateMeta(download.request.id) { it.copy(bytes = size) }
    }

    private fun scheduleAutoRetry(download: Download) {
        val id = download.request.id
        val meta = metaDoc.value.items.firstOrNull { it.id == id } ?: return
        if (meta.attempts >= 2) return
        scope.launch {
            store.editDownloads { doc ->
                doc.copy(items = doc.items.map { if (it.id == id) it.copy(attempts = meta.attempts + 1) else it })
            }
            delay(1500)
            runCatching { downloadManager.removeDownload(id) }
            delay(400)
            addRequest(meta)
        }
    }

    private fun updateMeta(id: String, transform: (DownloadMeta) -> DownloadMeta) {
        scope.launch {
            store.editDownloads { doc ->
                doc.copy(items = doc.items.map { if (it.id == id) transform(it) else it })
            }
        }
    }

    private fun saveCover(meta: DownloadMeta) {
        if (meta.pic.isBlank()) return
        scope.launch(Dispatchers.IO) {
            val dir = File(context.filesDir, "download_covers").apply { mkdirs() }
            val file = File(dir, "${meta.id.hashCode()}.img")
            if (!file.exists() || file.length() == 0L) {
                runCatching {
                    http.newCall(Request.Builder().url(meta.pic).build()).execute().use { response ->
                        if (response.isSuccessful) {
                            response.body?.byteStream()?.use { input ->
                                file.outputStream().use { output -> input.copyTo(output) }
                            }
                        }
                    }
                }
            }
            if (file.exists() && file.length() > 0) {
                updateMeta(meta.id) { it.copy(coverPath = file.absolutePath) }
            }
        }
    }

    private fun statusOf(state: Int): DownloadStatus = when (state) {
        Download.STATE_QUEUED -> DownloadStatus.QUEUED
        Download.STATE_DOWNLOADING, Download.STATE_RESTARTING -> DownloadStatus.DOWNLOADING
        Download.STATE_COMPLETED -> DownloadStatus.COMPLETED
        Download.STATE_FAILED -> DownloadStatus.FAILED
        Download.STATE_REMOVING -> DownloadStatus.REMOVING
        else -> DownloadStatus.PAUSED
    }
}

private const val STOP_REASON_PAUSED = 1

fun downloadId(sourceId: String, vodId: String, epIndex: Int): String =
    "$sourceId|$vodId|$epIndex"
