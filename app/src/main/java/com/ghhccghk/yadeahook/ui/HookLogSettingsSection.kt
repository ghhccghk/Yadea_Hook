package com.ghhccghk.yadeahook.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.ghhccghk.yadeahook.settings.HookLogSource
import com.ghhccghk.yadeahook.settings.HookLogSettings
import io.github.lingqiqi5211.meowui.component.MeowPreferenceSection
import io.github.lingqiqi5211.meowui.component.MeowSwitchPreference
import io.github.lingqiqi5211.meowui.core.MeowUiStyle
import io.github.lingqiqi5211.meowui.core.preference.PreferenceConnectionState
import io.github.lingqiqi5211.meowui.core.preference.PreferenceWriteResult
import io.github.lingqiqi5211.meowui.preference.rememberMeowPreferenceConnectionState
import io.github.lingqiqi5211.meowui.theme.MeowTheme
import io.github.lingqiqi5211.meowui.xposed.MeowXposedPreferenceHost

@Composable
internal fun HookLogSettingsSection(modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var writeFailed by remember { mutableStateOf(false) }

    MeowXposedPreferenceHost(
        preferenceName = HookLogSettings.PREFERENCE_NAME,
        onWriteResult = { writeFailed = it != PreferenceWriteResult.Success },
    ) {
        val connection by rememberMeowPreferenceConnectionState()
        val connected = connection == PreferenceConnectionState.Connected

        MeowTheme(
            style = MeowUiStyle.MaterialExpressive,
            darkTheme = isSystemInDarkTheme(),
            dynamicColor = true,
        ) {
            Column(modifier = modifier.fillMaxWidth()) {
                MeowPreferenceSection(title = "Hook 日志") {
                    MeowSwitchPreference(
                        key = HookLogSettings.enabled,
                        title = "输出 Hook 日志",
                        summary = "控制 Hook 类写入 Logcat 和模块日志页的新日志",
                        enabled = connected,
                    )
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) "收起 Hook 类" else "按 Hook 类选择")
                    }
                    if (expanded) {
                        HookLogSource.entries.forEach { source ->
                            MeowSwitchPreference(
                                key = source.key,
                                title = source.title,
                                enabled = connected,
                            )
                        }
                    }
                }

                val status = when {
                    connection == PreferenceConnectionState.Connecting -> "正在连接远程设置"
                    !connected -> "未连接 Xposed 服务，当前无法保存"
                    writeFailed -> "日志设置保存失败，请重试"
                    else -> null
                }
                if (status != null) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (connection == PreferenceConnectionState.Connecting) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
            }
        }
    }
}
