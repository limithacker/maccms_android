package com.biubiu.vodcms

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.biubiu.vodcms.data.remote.VodApi
import com.biubiu.vodcms.data.repo.DownloadRepo
import com.biubiu.vodcms.data.repo.LibraryRepo
import com.biubiu.vodcms.data.repo.SettingsRepo
import com.biubiu.vodcms.data.repo.SourceRepo
import com.biubiu.vodcms.data.store.AppStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class App : Application() {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var store: AppStore
    lateinit var api: VodApi
    lateinit var sources: SourceRepo
    lateinit var settings: SettingsRepo
    lateinit var library: LibraryRepo
    lateinit var downloads: DownloadRepo

    override fun onCreate() {
        super.onCreate()
        store = AppStore(this)
        api = VodApi()
        sources = SourceRepo(store, api, scope)
        settings = SettingsRepo(store, scope)
        library = LibraryRepo(store, scope)
        downloads = DownloadRepo(this, store, scope)

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                downloads.pauseForBackground()
            }

            override fun onStart(owner: LifecycleOwner) {
                downloads.resumeAfterBackground()
            }
        })
    }
}
