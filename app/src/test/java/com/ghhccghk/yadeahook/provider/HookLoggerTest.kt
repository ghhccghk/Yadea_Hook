package com.ghhccghk.yadeahook.provider

import android.content.SharedPreferences
import android.content.Context
import com.ghhccghk.yadeahook.BaseHook
import com.ghhccghk.yadeahook.settings.HookLogSource
import com.ghhccghk.yadeahook.settings.HookLogSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class HookLoggerTest {
    @Test
    fun masterSwitchRestoresClassSelections() {
        val disabledSource = HookLogSource.BLE_CONNECTION
        val enabledSource = HookLogSource.BLE_NOTIFICATION
        val remote = TestPreferences(mapOf(disabledSource.key.name to false))

        HookLogger.start(remote.preferences)
        try {
            assertFalse(HookLogger.isEnabled(disabledSource))
            assertTrue(HookLogger.isEnabled(enabledSource))

            remote.set(HookLogSettings.enabled.name, false)
            assertFalse(HookLogger.isEnabled(enabledSource))

            remote.set(HookLogSettings.enabled.name, true)
            assertFalse(HookLogger.isEnabled(disabledSource))
            assertTrue(HookLogger.isEnabled(enabledSource))

            remote.set(disabledSource.key.name, true)
            assertTrue(HookLogger.isEnabled(disabledSource))
        } finally {
            HookLogger.stop()
        }
        assertFalse(remote.hasListener)
    }

    @Test
    fun disabledClassSkipsBothLogPaths() {
        val source = HookLogSource.VEHICLE_DATA
        val remote = TestPreferences(mapOf(source.key.name to false))
        val hook = object : BaseHook(source) {
            override fun init(classLoader: ClassLoader, context: Context) = Unit

            fun emitLogs() {
                logHook("Test") { error("Should skip formatting the message") }
                logcat { error("Should skip writing to Logcat") }
            }
        }

        HookLogger.start(remote.preferences)
        try {
            hook.emitLogs()
        } finally {
            HookLogger.stop()
        }
    }

    private class TestPreferences(initialValues: Map<String, Boolean>) {
        private val values = initialValues.toMutableMap()
        private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null
        val hasListener get() = listener != null
        val preferences = Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getAll" -> values.toMap()
                "registerOnSharedPreferenceChangeListener" -> {
                    listener = args!!.single() as SharedPreferences.OnSharedPreferenceChangeListener
                    null
                }
                "unregisterOnSharedPreferenceChangeListener" -> {
                    check(listener === args!!.single())
                    listener = null
                    null
                }
                else -> error("Unexpected SharedPreferences method: ${method.name}")
            }
        } as SharedPreferences

        fun set(key: String, value: Boolean) {
            values[key] = value
            listener?.onSharedPreferenceChanged(preferences, key)
        }
    }
}
