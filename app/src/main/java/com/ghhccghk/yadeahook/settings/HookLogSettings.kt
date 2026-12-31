package com.ghhccghk.yadeahook.settings

import io.github.lingqiqi5211.meowui.core.preference.PreferenceKey

internal object HookLogSettings {
    const val PREFERENCE_NAME = "yadeahook_log_settings"
    val enabled = PreferenceKey.boolean("enabled", true)
}

enum class HookLogSource(keyName: String, internal val title: String) {
    BLE_CONNECTION("ble_connection", "BleConnectStateHook"),
    BLE_NOTIFICATION("ble_notification", "VehicleServiceOnNotifyDataCallBackHook"),
    VEHICLE_CONTROL("vehicle_control", "VehicleControlHook"),
    VEHICLE_STATUS("vehicle_status", "VehicleStatusHook"),
    SCOOTER_STATUS("scooter_status", "ScooterStatusHook"),
    VEHICLE_DATA("vehicle_data", "VehicleDataReadHook"),
    SPEED_ALERT("speed_alert", "SpeedAlertHook"),
    NAVI_LYRIC("navi_lyric", "NaviLyricHook"),
    NAVI_CAPTURE("navi_capture", "NaviScreenCaptureHook"),
    THEME_NIGHT("theme_night", "SystemNightModeHook"),
    CUSTOM_SKIN("custom_skin", "CustomSkinHook"),
    OTHER("other", "其余 Hook 类");

    internal val key = PreferenceKey.boolean(keyName, true)
}
