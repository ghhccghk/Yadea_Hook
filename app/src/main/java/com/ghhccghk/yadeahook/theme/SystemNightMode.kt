package com.ghhccghk.yadeahook.theme

import android.content.res.Configuration
import android.content.res.Resources

/** Android 系统真实深浅色状态。 */
enum class SystemNightMode {
    Light,
    Dark,
}

object SystemNightModeReader {
    const val NIGHT_MASK = Configuration.UI_MODE_NIGHT_MASK
    const val NIGHT_YES = Configuration.UI_MODE_NIGHT_YES
    const val NIGHT_NO = Configuration.UI_MODE_NIGHT_NO
    const val NIGHT_UNDEFINED = Configuration.UI_MODE_NIGHT_UNDEFINED

    /**
     * UI_MODE_NIGHT_YES 视为深色；NO / UNDEFINED 视为浅色。
     * 该函数与 Android 框架解耦，方便单元测试。
     */
    fun fromUiMode(uiMode: Int): SystemNightMode =
        if ((uiMode and NIGHT_MASK) == NIGHT_YES) SystemNightMode.Dark else SystemNightMode.Light

    fun isNight(uiMode: Int): Boolean = fromUiMode(uiMode) == SystemNightMode.Dark

    /** 读取系统全局配置；失败返回 null，由调用方回退到宿主 Application 配置。 */
    fun readSystemUiMode(): Int? = try {
        Resources.getSystem().configuration.uiMode
    } catch (_: Throwable) {
        null
    }

    /** 优先读取 Resources.getSystem()，失败时回退到 fallback 的 uiMode。 */
    fun readUiMode(fallback: () -> Int): Int =
        readSystemUiMode() ?: try {
            fallback()
        } catch (_: Throwable) {
            NIGHT_UNDEFINED
        }

    fun read(fallback: () -> Int): SystemNightMode = fromUiMode(readUiMode(fallback))

    internal fun hostIsLight(followSystem: Boolean, systemNight: Boolean, hostIsLight: Boolean): Boolean =
        if (followSystem) !systemNight else hostIsLight
}
