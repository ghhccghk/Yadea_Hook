package com.ghhccghk.yadeahook.provider

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import com.ghhccghk.yadeahook.settings.HookLogSource
import com.ghhccghk.yadeahook.settings.HookLogSettings
import io.github.lingqiqi5211.meowui.core.preference.PreferenceKey

object HookLogger {
    const val ACTION = "com.ghhccghk.yadeahook.LOG"
    private const val TAG = "YadeaHook"
    private const val THROTTLE_MS = 500L
    private var lastMsg = ""
    private var lastTime = 0L

    @Volatile
    private var settings = LogSettings()
    private var preferences: SharedPreferences? = null
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { changed, _ ->
        synchronized(this) {
            if (preferences === changed) refreshSettings(changed)
        }
    }

    @Synchronized
    internal fun start(preferences: SharedPreferences) {
        stop()
        this.preferences = preferences
        try {
            preferences.registerOnSharedPreferenceChangeListener(listener)
        } finally {
            refreshSettings(preferences)
        }
    }

    @Synchronized
    internal fun stop() {
        val current = preferences
        preferences = null
        try {
            current?.unregisterOnSharedPreferenceChangeListener(listener)
        } catch (cause: Exception) {
            Log.w(TAG, "停止监听 Hook 日志设置失败", cause)
        }
    }

    private fun refreshSettings(preferences: SharedPreferences) {
        try {
            val values = preferences.all
            fun isChecked(key: PreferenceKey<Boolean>): Boolean =
                values[key.name] as? Boolean ?: key.defaultValue

            settings = LogSettings(
                enabled = isChecked(HookLogSettings.enabled),
                disabledSources = HookLogSource.entries.filterNot { isChecked(it.key) }.toSet(),
            )
        } catch (cause: Exception) {
            Log.w(TAG, "读取 Hook 日志设置失败", cause)
        }
    }

    internal fun isEnabled(source: HookLogSource): Boolean {
        val current = settings
        return current.enabled && source !in current.disabledSources
    }

    internal fun log(
        context: Context?,
        source: HookLogSource,
        tag: String,
        message: String,
        cause: Throwable? = null,
    ) {
        if (!isEnabled(source)) return
        if (cause == null) {
            Log.d(TAG, "$tag $message")
        } else {
            Log.e(TAG, "$tag $message", cause)
        }
        if (context == null) return

        try {
            val now = System.currentTimeMillis()
            val key = "${source.name}|$tag|$message"
            if (key == lastMsg && now - lastTime < THROTTLE_MS) return
            lastMsg = key
            lastTime = now
            context.sendBroadcast(Intent(ACTION).apply {
                putExtra("tag", tag)
                putExtra("msg", message)
                putExtra("ts", now)
                setPackage("com.ghhccghk.yadeahook")
            })
        } catch (_: Throwable) { }
    }

    private data class LogSettings(
        val enabled: Boolean = true,
        val disabledSources: Set<HookLogSource> = emptySet(),
    )
}
