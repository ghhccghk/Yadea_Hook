package com.ghhccghk.yadeahook.ui

import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ghhccghk.yadeahook.settings.YadeaSettingsKeys
import com.ghhccghk.yadeahook.settings.YadeaSettingsRepository
import com.ghhccghk.yadeahook.skin.SkinAnimation
import com.ghhccghk.yadeahook.skin.SkinFiles
import io.github.lingqiqi5211.meowui.core.preference.PreferenceConnectionState
import io.github.lingqiqi5211.meowui.core.preference.PreferenceWriteResult
import io.github.lingqiqi5211.meowui.preference.currentMeowPreferenceStore
import io.github.lingqiqi5211.meowui.xposed.MeowXposedPreferenceHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AppearanceSettingsSection(modifier: Modifier = Modifier) {
    MeowXposedPreferenceHost(preferenceName = YadeaSettingsKeys.PREFERENCE_NAME) {
        val store = currentMeowPreferenceStore()
        val repository = remember(store) { YadeaSettingsRepository(store) }
        val skin by remember(repository) { repository.observeSkinSettings() }
            .collectAsState(repository.readSkinSettings())
        val follow by remember(repository) { repository.observeFollowSystemNightMode() }
            .collectAsState(repository.readFollowSystemNightMode())
        val connection by repository.connectionState.collectAsState()
        val context = LocalContext.current.applicationContext
        val scope = rememberCoroutineScope()
        var darkSlot by rememberSaveable { mutableStateOf(false) }
        var preview by rememberSaveable { mutableStateOf<String?>(null) }
        var error by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        val available = connection == PreferenceConnectionState.Connected && !busy

        fun change(action: suspend () -> Unit) {
            busy = true
            error = null
            scope.launch {
                try {
                    action()
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: OutOfMemoryError) {
                    error = "图片解码占用内存过大"
                } catch (cause: Exception) {
                    error = cause.message ?: "修改失败"
                } finally {
                    busy = false
                }
            }
        }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null && !busy) {
                val dark = darkSlot
                change {
                    val slot = withContext(Dispatchers.IO) { SkinFiles.importImage(context, uri) }
                    repository.publishSkin(dark, slot, SkinFiles.local(context, slot.token))
                }
            }
        }

        Card(modifier) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("外观", style = MaterialTheme.typography.titleLarge)
                if (connection != PreferenceConnectionState.Connected) {
                    Text("等待 LSPosed 设置连接", style = MaterialTheme.typography.bodySmall)
                }
                AppearanceSwitch("跟随系统深浅色", follow, available) {
                    change { checkSaved(repository.write(YadeaSettingsKeys.followSystemNightMode, it)) }
                }
                AppearanceSwitch("自定义皮肤", skin.enabled, available) {
                    change { checkSaved(repository.write(YadeaSettingsKeys.customSkinEnabled, it)) }
                }
                Text("支持 GIF、WebP、PNG、JPEG。每张最多 20 MB，长边最多 2160 px。单个槽位可用于两种模式。")
                for (dark in listOf(false, true)) {
                    val token = if (dark) skin.darkToken else skin.lightToken
                    Text(if (dark) "深色皮肤" else "浅色皮肤", style = MaterialTheme.typography.titleMedium)
                    Row {
                        TextButton(
                            enabled = available,
                            onClick = {
                                darkSlot = dark
                                picker.launch(arrayOf("image/*"))
                            },
                        ) { Text(if (token.isEmpty()) "导入" else "替换") }
                        if (token.isNotEmpty()) {
                            TextButton(onClick = { preview = token }) { Text("预览") }
                            TextButton(enabled = available, onClick = {
                                change { repository.publishSkin(dark, null, null) }
                            }) { Text("移除") }
                        }
                    }
                }
                AppearanceSwitch("同时覆盖动态主题图片", skin.dynamicImages, available && skin.enabled) {
                    change { checkSaved(repository.write(YadeaSettingsKeys.customSkinDynamicImages, it)) }
                }
                if (busy) Text("正在处理…")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        preview?.let { token -> SkinPreview(token) { preview = null } }
    }
}

private fun checkSaved(result: PreferenceWriteResult) {
    check(result is PreferenceWriteResult.Success) { "设置保存失败，请检查 LSPosed 连接" }
}

@Composable
private fun AppearanceSwitch(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun SkinPreview(token: String, close: () -> Unit) {
    val context = LocalContext.current.applicationContext
    var drawable by remember(token) { mutableStateOf<Drawable?>(null) }
    var error by remember(token) { mutableStateOf(false) }
    LaunchedEffect(token) {
        try {
            drawable = withContext(Dispatchers.IO) { SkinFiles.decode(SkinFiles.local(context, token), 1080) }
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            error = true
        } catch (_: OutOfMemoryError) {
            error = true
        }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("皮肤预览") },
        text = {
            val image = drawable
            if (image != null) {
                AndroidView(
                    factory = {
                        ImageView(it).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            setImageDrawable(image)
                            if (image is AnimatedImageDrawable) {
                                SkinAnimation(this, image).also { animation ->
                                    tag = animation
                                    animation.bind()
                                }
                            }
                        }
                    },
                    onReset = null,
                    onRelease = {
                        (it.tag as? SkinAnimation)?.dispose()
                        it.setImageDrawable(null)
                    },
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                )
            } else Text(if (error) "无法打开这张皮肤" else "正在加载…")
        },
        confirmButton = { TextButton(onClick = close) { Text("关闭") } },
    )
}
