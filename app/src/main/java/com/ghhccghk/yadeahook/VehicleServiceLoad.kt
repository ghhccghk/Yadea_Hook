package com.ghhccghk.yadeahook

import android.content.Context
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import com.ghhccghk.yadeahook.hooks.BleAuthCaptureHook
import com.ghhccghk.yadeahook.hooks.BleConnectStateHook
import com.ghhccghk.yadeahook.hooks.CredentialExtractHook
import com.ghhccghk.yadeahook.hooks.CustomSkinHook
import com.ghhccghk.yadeahook.hooks.LoginCaptureHook
import com.ghhccghk.yadeahook.hooks.MallProfileUiHook
import com.ghhccghk.yadeahook.hooks.NaviLyricHook
import com.ghhccghk.yadeahook.hooks.NaviScreenCaptureHook
import com.ghhccghk.yadeahook.hooks.ScooterStatusHook
import com.ghhccghk.yadeahook.hooks.SpeedAlertHook
import com.ghhccghk.yadeahook.hooks.SystemNightModeHook
import com.ghhccghk.yadeahook.hooks.VehicleControlHook
import com.ghhccghk.yadeahook.hooks.VehicleDataReadHook
import com.ghhccghk.yadeahook.hooks.VehicleServiceOnNotifyDataCallBackHook
import com.ghhccghk.yadeahook.hooks.VehicleStatusHook
import com.ghhccghk.yadeahook.hooks.YadeaBleBusinessHook
import com.ghhccghk.yadeahook.provider.HookLogger
import com.ghhccghk.yadeahook.settings.HookLogSettings
import com.ghhccghk.yadeahook.settings.RemoteSharedPreferencesStore
import com.ghhccghk.yadeahook.settings.YadeaSettingsKeys
import com.ghhccghk.yadeahook.settings.YadeaSettingsRepository
import io.github.libxposed.api.XposedModule
import io.github.lingqiqi5211.ezhooktool.core.loadClassOrNull

object VehicleServiceLoad {
    private const val TAG = "YadeaHook"
    private const val TARGET_PACKAGE = "com.yadea.smartmoto"
    private const val PKG = "com.yadea.smartmoto.vehicle.service"
    private var systemNightMode: SystemNightModeHook? = null
    private var customSkin: CustomSkinHook? = null
    internal var classLoader: ClassLoader? = null
        private set

    fun initHooks(context: Context, module: XposedModule) {
        if (context.packageName != TARGET_PACKAGE) {
            Log.w(TAG, "拒绝非目标包初始化: ${context.packageName}")
            return
        }

        // 只在主进程初始化，跳过 :pushservice、:remote 等子进程
        val processName = android.app.Application.getProcessName()
        if (processName != TARGET_PACKAGE) {
            Log.d(TAG, "跳过子进程: $processName")
            return
        }

        try {
            HookLogger.start(module.getRemotePreferences(HookLogSettings.PREFERENCE_NAME))
        } catch (cause: Exception) {
            Log.w(TAG, "监听 Hook 日志设置失败", cause)
        }

        val cl = context.classLoader
        classLoader = cl
        VehicleStatusStore.init(context)
        Log.d(TAG, "开始初始化 VehicleService hooks, classLoader=$cl")

        val appearanceHooks = try {
            val repository = YadeaSettingsRepository(
                RemoteSharedPreferencesStore(module.getRemotePreferences(YadeaSettingsKeys.PREFERENCE_NAME)),
            )
            val night = SystemNightModeHook(repository).also { systemNightMode = it }
            val skin = CustomSkinHook(module, repository).also { customSkin = it }
            listOf(night, skin)
        } catch (cause: Exception) {
            Log.w(TAG, "连接外观远程设置失败", cause)
            emptyList()
        }

        val hooks = appearanceHooks + listOf(
            BleConnectStateHook(),
            VehicleControlHook(),
            VehicleStatusHook(),
            ScooterStatusHook(),
            VehicleDataReadHook(),
            VehicleServiceOnNotifyDataCallBackHook(),
            BleAuthCaptureHook(),
            YadeaBleBusinessHook(),
            CredentialExtractHook(),
            LoginCaptureHook(),
            MallProfileUiHook(),
            SpeedAlertHook(),
            NaviLyricHook(module),
            NaviScreenCaptureHook()
        )

        hooks.forEach { hook ->
            try {
                hook.init(cl, context)
                Log.d(TAG, "Hook 初始化成功: ${hook::class.simpleName}")
            } catch (e: Throwable) {
                Log.e(TAG, "Hook 初始化失败: ${hook::class.simpleName}", e)
            }
        }

        // 注册状态更新广播接收器
        try {
            ContextCompat.registerReceiver(
                context,
                StatusUpdateReceiver(),
                IntentFilter(StatusUpdateReceiver.ACTION),
                ContextCompat.RECEIVER_EXPORTED
            )
            Log.d(TAG, "StatusUpdateReceiver 已注册")
        } catch (e: Throwable) {
            Log.e(TAG, "StatusUpdateReceiver 注册失败", e)
        }
    }

    /** Stops resources that belong to the current module generation. */
    fun shutdown() {
        runCatching { customSkin?.shutdown() }.onFailure { Log.w(TAG, "停止皮肤资源失败", it) }
        runCatching { systemNightMode?.shutdown() }.onFailure { Log.w(TAG, "停止深浅色设置失败", it) }
        customSkin = null
        systemNightMode = null
        try {
            NaviLyricHook.shutdown()
        } catch (cause: Throwable) {
            Log.w(TAG, "停止歌词设置资源失败", cause)
        } finally {
            HookLogger.stop()
        }
    }

    private fun safeLoadClass(name: String, classLoader: ClassLoader): Class<*>? {
        return try {
            loadClassOrNull(name, classLoader = classLoader)
        } catch (e: Throwable) {
            Log.w(TAG, "类加载失败: $name - ${e.message}")
            null
        }
    }

    internal fun findVehicleService(classLoader: ClassLoader): Class<*>? {
        return safeLoadClass("$PKG.VehicleService", classLoader)
    }

    internal fun findCompanion(classLoader: ClassLoader): Class<*>? {
        return safeLoadClass("$PKG.VehicleService\$a", classLoader)
            ?: safeLoadClass("$PKG.a", classLoader)
    }

    internal fun findBleCallback(classLoader: ClassLoader): Class<*>? {
        return safeLoadClass("$PKG.VehicleService\$b", classLoader)
            ?: safeLoadClass("$PKG.b", classLoader)
    }
}
