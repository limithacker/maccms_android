package com.biubiu.vodcms.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biubiu.vodcms.App
import com.biubiu.vodcms.BuildConfig
import com.biubiu.vodcms.ui.components.AppToast
import com.biubiu.vodcms.ui.components.CompactDecimalInput
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SettingsScreen(onSources: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val settings by app.settings.state.collectAsStateWithLifecycle()
    val doc by app.sources.doc.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val active = doc?.let { d -> d.items.firstOrNull { it.id == d.activeId } }

    var speedText by remember(settings.speed) {
        mutableStateOf(
            if (settings.speed == settings.speed.toInt().toFloat()) settings.speed.toInt().toString()
            else String.format(Locale.US, "%.1f", settings.speed)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        SectionLabel("播放")
        SettingBlock("封面比例") {
            OptionRow(
                options = listOf("portrait" to "纵向 3:4", "landscape" to "横向 16:9"),
                selected = settings.coverRatio,
                onSelect = { scope.launch { app.settings.setCoverRatio(it) } },
            )
        }
        SettingBlock("播放倍速") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CompactDecimalInput(
                    value = speedText,
                    onValueChange = { value ->
                        if (value.count { it == '.' } <= 1 && value.length <= 4) speedText = value
                    },
                )
                Spacer(Modifier.height(0.dp))
                TextButton(onClick = {
                    val value = speedText.toFloatOrNull()
                    if (value == null || value < 0.5f || value > 10f) {
                        AppToast.show("倍速范围 0.5 - 10.0")
                        speedText = String.format(Locale.US, "%.1f", settings.speed)
                    } else {
                        scope.launch { app.settings.setSpeed(value) }
                        AppToast.show("已保存")
                    }
                }) { Text("保存") }
                Text(
                    "长按画面使用该倍速",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SettingBlock("全屏方向") {
            OptionRow(
                options = listOf(
                    "cw" to "顺时针",
                    "ccw" to "逆时针",
                    "none" to "不旋转",
                ),
                selected = settings.fullscreen,
                onSelect = { scope.launch { app.settings.setFullscreen(it) } },
            )
        }

        HorizontalDivider()
        SectionLabel("内容")
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "青少年模式",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = settings.kidMode,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        if (active?.audit == true) {
                            AppToast.show("请先切换到非成人数据源")
                        } else {
                            scope.launch { app.settings.setKidMode(true) }
                        }
                    } else {
                        scope.launch { app.settings.setKidMode(false) }
                    }
                },
            )
        }

        HorizontalDivider()
        SectionLabel("下载")
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("仅 Wi-Fi 下载", style = MaterialTheme.typography.titleMedium)
                Text(
                    "移动网络开始下载前会再次确认",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = settings.wifiOnly,
                onCheckedChange = { scope.launch { app.settings.setWifiOnly(it) } },
            )
        }

        HorizontalDivider()
        SectionLabel("数据源")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onSources)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("数据源设置", style = MaterialTheme.typography.titleMedium)
                Text(
                    active?.let { "当前：${it.title}" } ?: "未添加数据源",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(">", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("关于", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(
                "影视聚合 v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingBlock(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun OptionRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val active = value == selected
            TextButton(
                onClick = { onSelect(value) },
                modifier = Modifier
                    .background(
                        if (active) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(8.dp),
                    ),
            ) {
                Text(
                    label,
                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
