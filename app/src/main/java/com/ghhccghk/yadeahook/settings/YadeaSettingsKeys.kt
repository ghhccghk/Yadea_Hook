package com.ghhccghk.yadeahook.settings

import io.github.lingqiqi5211.meowui.core.preference.PreferenceKey

/** Shared keys used by both the settings process and the hooked target process. */
object YadeaSettingsKeys {
    const val PREFERENCE_NAME = "yadeahook_settings"

    const val OVERLAY_ENABLED = "overlay_enabled"
    const val OVERLAY_SHOW_SOURCE = "overlay_show_source"
    const val OVERLAY_SHOW_TRANSLATION = "overlay_show_translation"
    const val OVERLAY_DENSITY = "overlay_density"
    const val OVERLAY_FONT_SCALE = "overlay_font_scale"
    const val OVERLAY_TOP = "overlay_top"
    const val OVERLAY_START = "overlay_start"
    const val OVERLAY_END = "overlay_end"
    const val OVERLAY_BACKGROUND_ALPHA = "overlay_background_alpha"
    const val OVERLAY_WIDTH_RATIO = "overlay_width_ratio"
    const val OVERLAY_FRAME_RATE = "overlay_frame_rate"

    const val FOLLOW_SYSTEM_NIGHT_MODE = "follow_system_night_mode"

    const val CUSTOM_SKIN_ENABLED = "custom_skin_enabled"
    const val CUSTOM_SKIN_LIGHT_TOKEN = "custom_skin_light_token"
    const val CUSTOM_SKIN_DARK_TOKEN = "custom_skin_dark_token"
    const val CUSTOM_SKIN_LIGHT_URI = "custom_skin_light_uri"
    const val CUSTOM_SKIN_DARK_URI = "custom_skin_dark_uri"
    const val CUSTOM_SKIN_DYNAMIC_IMAGES = "custom_skin_dynamic_images"

    val overlayEnabled = PreferenceKey.boolean(
        OVERLAY_ENABLED,
        OverlaySettingSpecs.enabled.defaultValue,
    )
    val overlayShowSource = PreferenceKey.boolean(
        OVERLAY_SHOW_SOURCE,
        OverlaySettingSpecs.showSource.defaultValue,
    )
    val overlayShowTranslation = PreferenceKey.boolean(
        OVERLAY_SHOW_TRANSLATION,
        OverlaySettingSpecs.showTranslation.defaultValue,
    )
    val overlayDensity = PreferenceKey.float(
        OVERLAY_DENSITY,
        OverlaySettingSpecs.density.defaultValue,
    )
    val overlayFontScale = PreferenceKey.float(
        OVERLAY_FONT_SCALE,
        OverlaySettingSpecs.fontScale.defaultValue,
    )
    val overlayTop = PreferenceKey.float(
        OVERLAY_TOP,
        OverlaySettingSpecs.top.defaultValue,
    )
    val overlayStart = PreferenceKey.float(
        OVERLAY_START,
        OverlaySettingSpecs.start.defaultValue,
    )
    val overlayEnd = PreferenceKey.float(
        OVERLAY_END,
        OverlaySettingSpecs.end.defaultValue,
    )
    val overlayBackgroundAlpha = PreferenceKey.float(
        OVERLAY_BACKGROUND_ALPHA,
        OverlaySettingSpecs.backgroundAlpha.defaultValue,
    )
    val overlayWidthRatio = PreferenceKey.float(
        OVERLAY_WIDTH_RATIO,
        OverlaySettingSpecs.widthRatio.defaultValue,
    )
    val overlayFrameRate = PreferenceKey.float(
        OVERLAY_FRAME_RATE,
        OverlaySettingSpecs.frameRate.defaultValue,
    )

    /** 默认关闭：开启后才由 SystemNightModeHook 强制跟随 Android 系统深浅色。 */
    val followSystemNightMode = PreferenceKey.boolean(FOLLOW_SYSTEM_NIGHT_MODE, false)

    /** 默认关闭：开启后由 CustomSkinHook 用导入的皮肤覆盖主题封面。 */
    val customSkinEnabled = PreferenceKey.boolean(CUSTOM_SKIN_ENABLED, false)
    val customSkinLightToken = PreferenceKey.string(CUSTOM_SKIN_LIGHT_TOKEN, "")
    val customSkinDarkToken = PreferenceKey.string(CUSTOM_SKIN_DARK_TOKEN, "")
    val customSkinLightUri = PreferenceKey.string(CUSTOM_SKIN_LIGHT_URI, "")
    val customSkinDarkUri = PreferenceKey.string(CUSTOM_SKIN_DARK_URI, "")
    val customSkinDynamicImages = PreferenceKey.boolean(CUSTOM_SKIN_DYNAMIC_IMAGES, false)
}
