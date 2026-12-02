package com.biubiu.vodcms

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.biubiu.vodcms.data.model.AddResult
import com.biubiu.vodcms.ui.components.AppToast
import com.biubiu.vodcms.ui.theme.VodcmsTheme
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VodcmsTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MainNavigation(openSources = BuildConfig.DEBUG && intent?.getBooleanExtra("open_sources", false) == true)
                }
            }
        }
        if (BuildConfig.DEBUG) dbg("onCreate action=${intent?.action}")
        handleDebugIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (BuildConfig.DEBUG) dbg("onNewIntent action=${intent.action}")
        handleDebugIntent(intent)
    }

    private fun dbg(message: String) {
        runCatching {
            File(filesDir, "debug.log").appendText(message + System.lineSeparator())
        }
    }

    /** 仅 debug 构建：方便 adb 自动化验证导入/新增，不进入正式逻辑。 */
    private fun handleDebugIntent(intent: Intent?) {
        if (!BuildConfig.DEBUG || intent == null) return
        val app = application as App
        when (intent.action) {
            ACTION_DEBUG_IMPORT -> {
                val url = intent.getStringExtra("url") ?: return
                lifecycleScope.launch {
                    val result = app.sources.importFrom(url)
                    dbg("import added=${result.added} skipped=${result.skipped} failed=${result.failed} err=${result.error}")
                    AppToast.show(
                        result.error ?: "导入 ${result.added}，跳过 ${result.skipped}，失败 ${result.failed}"
                    )
                }
            }
            ACTION_DEBUG_ADD -> {
                val url = intent.getStringExtra("url") ?: return
                val title = intent.getStringExtra("title") ?: ""
                lifecycleScope.launch {
                    dbg("add start $url")
                    val result = app.sources.add(title, url, false)
                    dbg("add result $result")
                    AppToast.show(
                        when (result) {
                            is AddResult.Ok -> "已添加 ${result.source.title}"
                            AddResult.Duplicate -> "已存在"
                            is AddResult.Error -> result.message
                        }
                    )
                }
            }
        }
    }

    companion object {
        const val ACTION_DEBUG_IMPORT = "com.biubiu.vodcms.action.DEBUG_IMPORT"
        const val ACTION_DEBUG_ADD = "com.biubiu.vodcms.action.DEBUG_ADD"
    }
}
