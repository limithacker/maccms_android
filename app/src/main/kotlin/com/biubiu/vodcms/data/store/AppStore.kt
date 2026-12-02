package com.biubiu.vodcms.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.biubiu.vodcms.data.model.DownloadsDoc
import com.biubiu.vodcms.data.model.LibraryDoc
import com.biubiu.vodcms.data.model.Settings
import com.biubiu.vodcms.data.model.SourcesDoc
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.io.IOException

val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "vodcms")

class AppStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val sourcesKey = stringPreferencesKey("sources")
    private val settingsKey = stringPreferencesKey("settings")
    private val libraryKey = stringPreferencesKey("library")
    private val downloadsKey = stringPreferencesKey("downloads")

    private val data: Flow<Preferences> = context.appDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    val sources: Flow<SourcesDoc> = data.map { prefs ->
        prefs[sourcesKey]?.let { raw ->
            runCatching { json.decodeFromString<SourcesDoc>(raw) }.getOrNull()
        } ?: SourcesDoc()
    }

    val settings: Flow<Settings> = data.map { prefs ->
        prefs[settingsKey]?.let { raw ->
            runCatching { json.decodeFromString<Settings>(raw) }.getOrNull()
        } ?: Settings()
    }

    val library: Flow<LibraryDoc> = data.map { prefs ->
        prefs[libraryKey]?.let { raw ->
            runCatching { json.decodeFromString<LibraryDoc>(raw) }.getOrNull()
        } ?: LibraryDoc()
    }

    val downloads: Flow<DownloadsDoc> = data.map { prefs ->
        prefs[downloadsKey]?.let { raw ->
            runCatching { json.decodeFromString<DownloadsDoc>(raw) }.getOrNull()
        } ?: DownloadsDoc()
    }

    suspend fun editSources(transform: (SourcesDoc) -> SourcesDoc) {
        context.appDataStore.edit { prefs ->
            val current = prefs[sourcesKey]?.let { raw ->
                runCatching { json.decodeFromString<SourcesDoc>(raw) }.getOrNull()
            } ?: SourcesDoc()
            prefs[sourcesKey] = json.encodeToString(SourcesDoc.serializer(), transform(current))
        }
    }

    suspend fun editSettings(transform: (Settings) -> Settings) {
        context.appDataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let { raw ->
                runCatching { json.decodeFromString<Settings>(raw) }.getOrNull()
            } ?: Settings()
            prefs[settingsKey] = json.encodeToString(Settings.serializer(), transform(current))
        }
    }

    suspend fun editDownloads(transform: (DownloadsDoc) -> DownloadsDoc) {
        context.appDataStore.edit { prefs ->
            val current = prefs[downloadsKey]?.let { raw ->
                runCatching { json.decodeFromString<DownloadsDoc>(raw) }.getOrNull()
            } ?: DownloadsDoc()
            prefs[downloadsKey] = json.encodeToString(DownloadsDoc.serializer(), transform(current))
        }
    }

    suspend fun editLibrary(transform: (LibraryDoc) -> LibraryDoc) {
        context.appDataStore.edit { prefs ->
            val current = prefs[libraryKey]?.let { raw ->
                runCatching { json.decodeFromString<LibraryDoc>(raw) }.getOrNull()
            } ?: LibraryDoc()
            prefs[libraryKey] = json.encodeToString(LibraryDoc.serializer(), transform(current))
        }
    }
}
