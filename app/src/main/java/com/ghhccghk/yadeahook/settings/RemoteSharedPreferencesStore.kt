package com.ghhccghk.yadeahook.settings

import android.content.SharedPreferences
import io.github.lingqiqi5211.meowui.core.preference.PreferenceConnectionState
import io.github.lingqiqi5211.meowui.core.preference.PreferenceKey
import io.github.lingqiqi5211.meowui.core.preference.PreferenceStore
import io.github.lingqiqi5211.meowui.core.preference.PreferenceType
import io.github.lingqiqi5211.meowui.core.preference.PreferenceWriteResult
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow

/**
 * 目标进程内实时读取 libxposed 远程设置。
 *
 * 与 XposedModulePreferenceStore 的一次性快照不同，这里保留 SharedPreferences 引用并监听变化，
 * 让 Hook 无需重启宿主即可感知模块设置更新。
 */
class RemoteSharedPreferencesStore(
    private val preferences: SharedPreferences,
) : PreferenceStore {
    private val state = MutableStateFlow<PreferenceConnectionState>(
        PreferenceConnectionState.Connected
    )

    override val connectionState: StateFlow<PreferenceConnectionState> = state

    override fun <T : Any> read(key: PreferenceKey<T>): T {
        val raw: Any? = preferences.all[key.name]
        return coerce(raw, key)
    }

    override fun <T : Any> observe(key: PreferenceKey<T>): Flow<T> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { changed, changedKey ->
            if (changed === preferences && (changedKey == null || changedKey == key.name)) {
                trySend(read(key))
            }
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(read(key))
        awaitClose {
            try {
                preferences.unregisterOnSharedPreferenceChangeListener(listener)
            } catch (_: Throwable) {
                // SharedPreferences may already be torn down.
            }
        }
    }

    internal fun observeChanges(keys: Set<String>): Flow<Unit> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in keys) trySend(Unit)
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(Unit)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    override suspend fun <T : Any> write(key: PreferenceKey<T>, value: T): PreferenceWriteResult =
        readOnlyResult()

    override suspend fun delete(key: PreferenceKey<*>): PreferenceWriteResult =
        readOnlyResult()

    override suspend fun clear(): PreferenceWriteResult =
        readOnlyResult()

    private fun readOnlyResult(): PreferenceWriteResult =
        PreferenceWriteResult.NotConnected(
            PreferenceConnectionState.Disconnected(
                IllegalStateException("目标进程只读远程设置")
            )
        )

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> coerce(raw: Any?, key: PreferenceKey<T>): T {
        if (raw == null) return key.defaultValue
        val matches = when (key.type) {
            PreferenceType.Boolean -> raw is Boolean
            PreferenceType.Int -> raw is Int
            PreferenceType.Long -> raw is Long
            PreferenceType.Float -> raw is Float
            PreferenceType.String -> raw is String
            PreferenceType.StringSet -> raw is Set<*>
        }
        return if (matches) raw as T else key.defaultValue
    }
}
