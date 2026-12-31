package com.ghhccghk.yadeahook.hooks

import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.content.ComponentCallbacks
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import com.ghhccghk.yadeahook.BaseHook
import com.ghhccghk.yadeahook.settings.HookLogSource
import com.ghhccghk.yadeahook.settings.YadeaSettingsRepository
import com.ghhccghk.yadeahook.theme.SystemNightModeReader
import io.github.lingqiqi5211.ezhooktool.core.loadClassOrNull
import io.github.lingqiqi5211.ezhooktool.xposed.dsl.createHook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.WeakHashMap

internal class SystemNightModeHook(private val settings: YadeaSettingsRepository) :
    BaseHook(HookLogSource.THEME_NIGHT), ComponentCallbacks {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val refreshed = WeakHashMap<Activity, Int>()
    private val nativeUpdates = WeakHashMap<Activity, Boolean>()
    private val tracker = ForegroundActivityTracker(
        onResumed = ::activityResumed,
        onCreated = { refreshed[it] = generation },
    )
    private var application: Application? = null
    private var setter: Method? = null
    private var getter: Method? = null
    private var webUpdate: Method? = null
    private var webMode: Method? = null
    private var flutterUpdate: Method? = null
    private var flutterNight: FlutterNightMode? = null
    @Volatile private var previousMode: Int? = null
    private var generation = 0
    private var night = false
    private var pendingSettingRefresh = false
    @Volatile private var enabled = false
    @Volatile private var stopped = false
    @Volatile private var startupMode: Int? = null
    private val loggedWrites = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    override fun init(classLoader: ClassLoader, context: Context) {
        appContext = context.applicationContext ?: context
        val delegate = AppearanceTargets.verify(AppearanceTargets.appCompatDelegate, classLoader, ::report) ?: return
        val static = Modifier.PUBLIC or Modifier.STATIC
        val setMode = delegate.method("setDefaultNightMode", "(I)V")
        getter = delegate.method("getDefaultNightMode", "()I")
        setter = setMode
        setMode.createHook {
            intercept { chain ->
                val mode = chain.args.firstOrNull() as? Int
                if (enabled && (mode == 1 || mode == 2)) {
                    if (previousMode == -100 && startupMode == null) startupMode = mode
                    logWrite("AppCompat mode " + mode)
                    chain.proceed(arrayOf(-1))
                } else chain.proceed()
            }
        }
        for (target in listOf(AppearanceTargets.systemModelUtils, AppearanceTargets.ne6, AppearanceTargets.me6)) {
            install(target, classLoader) {
                it.method(target.methods.single().name, "()Ljava/lang/Boolean;").createHook {
                    after { param ->
                        if (enabled) param.result = SystemNightModeReader.hostIsLight(true, isNight(), false)
                    }
                }
            }
        }
        install(AppearanceTargets.fj6, classLoader) {
            overrideResult(it.method("n", "()Z"), ::isNight)
            overrideResult(it.method("o", "()Z"), ::isNight)
            blockWrite(it.method("A", "(Z)Z"), false)
            blockWrite(it.method("x", "(Z)V"))
            blockWrite(it.method("y", "(ZZ)V"))
        }
        install(AppearanceTargets.tt3, classLoader) {
            overrideResult(it.method("o0", "()Z")) { true }
            overrideResult(it.method("z", "()Z"), ::isNight)
            blockWrite(it.method("V2", "(Z)V"))
            blockWrite(it.method("W2", "(Z)V"))
        }
        install(AppearanceTargets.mainActivity, classLoader) {
            blockWrite(it.method("restoreNightModeFromSavedTheme", "()V"))
        }
        install(AppearanceTargets.webActivity, classLoader) {
            webUpdate = track(it.method("onUIModeChanged", "(Ljava/lang/String;)V"))
            val stub = loadClassOrNull("com.stub.StubApp", classLoader = classLoader)
            webMode = stub?.let { type ->
                method(type, "getString2", "(I)Ljava/lang/String;", static)
            }
        }
        install(AppearanceTargets.flutterActivity, classLoader) {
            flutterUpdate = track(it.method("H", "()V"))
            flutterNight = FlutterNightMode(classLoader, { if (enabled) isNight() else null }, {
                if (Looper.myLooper() == Looper.getMainLooper()) tracker.resumedActivity else null
            }, ::mineAttached) { message, cause ->
                logHook("THEME_NIGHT", message, cause)
            }.also { bridge -> bridge.install() }
            it.method("onConfigurationChanged", "(Landroid/content/res/Configuration;)V").createHook {
                after { param ->
                    val activity = param.thisObjectOrNull as? Activity
                    if (enabled && activity != null) {
                        main.post { refreshFlutter(activity) }
                    }
                }
            }
        }
        method(Instrumentation::class.java, "callApplicationOnCreate", "(Landroid/app/Application;)V")?.createHook {
            before { (it.args.firstOrNull() as? Application)?.let(::attach) }
        }
        method(Activity::class.java, "onConfigurationChanged", "(Landroid/content/res/Configuration;)V")?.createHook {
            after { checkConfiguration() }
        }
        (appContext as? Application)?.let(::attach)
        applySetting(settings.readFollowSystemNightMode(), refresh = false)
        scope.launch { settings.observeFollowSystemNightMode().collect { applySetting(it) } }
        report("Night mode hooks initialized")
    }

    private fun attach(app: Application) {
        if (application != null || stopped || app.packageName != appContext.packageName) return
        application = app
        tracker.register(app)
        app.registerComponentCallbacks(this)
    }

    private fun activityResumed(activity: Activity) {
        refresh(activity)
        if (enabled && flutterUpdate?.declaringClass?.isInstance(activity) == true) {
            main.post { refreshFlutter(activity) }
        }
    }

    private fun mineAttached(fragment: Any, attachment: Long) {
        if (!enabled || stopped) return
        val request = MineRefreshRequest(generation, night)
        // Run after FlutterBoost finishes the existing attach, not on a fixed timer.
        main.post {
            if (stopped || !enabled) return@post
            val activity = tracker.resumedActivity ?: return@post
            flutterNight?.refreshMine(activity, request, generation, fragment, attachment)
        }
    }

    private fun refreshFlutter(activity: Activity) {
        if (enabled && tracker.resumedActivity === activity && !activity.isFinishing && !activity.isDestroyed) {
            flutterNight?.refresh(activity, isNight())
        }
    }

    private fun applySetting(value: Boolean, refresh: Boolean = true) {
        if (stopped || value == enabled) return
        safeHook("AppCompat night mode") {
            if (value) {
                previousMode = getter?.invoke(null) as? Int
                night = isNight()
                enabled = true
                try {
                    setter?.invoke(null, -1)
                } catch (cause: Throwable) {
                    enabled = false
                    previousMode = null
                    throw cause
                }
            } else {
                enabled = false
                restoreMode()
                previousMode = null
                startupMode = null
                loggedWrites.clear()
            }
            report("Follow system: " + value)
            if (refresh) {
                val requested = ++generation
                pendingSettingRefresh = true
                main.post {
                    if (!stopped && requested == generation) {
                        tracker.resumedActivity?.let { refresh(it, true) }
                        pushHostThemeOutsideMine(if (enabled) isNight() else hostNight())
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) = checkConfiguration()
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onLowMemory() = Unit

    private fun checkConfiguration() {
        if (!enabled) return
        main.post {
            if (!enabled) return@post
            val current = isNight()
            if (current == night) return@post
            night = current
            generation++
            pendingSettingRefresh = false
            report("System dark mode: " + night)
            tracker.resumedActivity?.let { refresh(it) }
            pushHostThemeOutsideMine(night)
        }
    }

    private fun refresh(activity: Activity, settingChanged: Boolean = pendingSettingRefresh) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (blocksMainRecreate(activity)) {
            // Known Mine or an unverified tab selector: never fall through to Activity.recreate().
            // Retrying on resume also covers an Activity that temporarily had no attached surface.
            if (enabled) {
                val applied = flutterNight?.refreshMine(activity, MineRefreshRequest(generation, night), generation)
                if (applied != true && refreshed[activity] != generation) flutterNight?.reportMineSkip()
            } else if (settingChanged) {
                flutterNight?.restoreMine(activity, hostNight())
            }
            refreshed[activity] = generation
            return
        }
        if (refreshed[activity] == generation) return
        val known = refreshed.put(activity, generation) != null
        if (!known && !settingChanged) return
        safeHook(activity.javaClass.name) {
            val dark = if (enabled) night else SystemNightModeReader.isNight(activity.resources.configuration.uiMode)
            when {
                webUpdate?.declaringClass?.isInstance(activity) == true -> {
                    if (settingChanged || nativeUpdates[activity] != dark) {
                        val mode = webMode?.invoke(null, if (dark) 1162 else 68) as? String
                        webUpdate?.invoke(activity, mode ?: if (dark) "dark" else "light")
                    }
                }
                flutterUpdate?.declaringClass?.isInstance(activity) == true -> {
                    if (settingChanged || nativeUpdates[activity] != dark) flutterUpdate?.invoke(activity)
                    flutterNight?.refresh(activity, if (enabled) dark else hostNight())
                }
                activity.javaClass.name == AppearanceTargets.webActivity.name ||
                    activity.javaClass.name == AppearanceTargets.flutterActivity.name -> Unit
                settingChanged || handlesUiMode(activity) -> activity.recreate()
            }
        }
    }

    private fun blocksMainRecreate(activity: Activity): Boolean =
        activity.javaClass.name == AppearanceTargets.mainActivity.name &&
            !flutterNight?.mainTab(activity).allowsMainRecreation()

    private fun pushHostThemeOutsideMine(dark: Boolean) {
        val activity = tracker.resumedActivity
        if (activity == null || !blocksMainRecreate(activity)) flutterNight?.pushHostTheme(dark)
    }

    @Suppress("DEPRECATION")
    private fun handlesUiMode(activity: Activity): Boolean =
        activity.packageManager.getActivityInfo(activity.componentName, 0).configChanges and
            ActivityInfo.CONFIG_UI_MODE != 0

    private fun restoreMode() {
        val mode = previousMode ?: return
        // The host's setter rejects MODE_NIGHT_UNSPECIFIED (-100). Without an intercepted
        // startup value, FOLLOW_SYSTEM preserves its effective resource behavior.
        setter?.invoke(null, if (mode == -100) startupMode ?: -1 else mode)
    }

    private fun track(method: Method): Method = method.apply {
        isAccessible = true
        createHook {
            after { param ->
                val activity = param.thisObjectOrNull as? Activity
                if (enabled && activity != null && Looper.myLooper() == Looper.getMainLooper()) {
                    nativeUpdates[activity] = isNight()
                }
            }
        }
    }

    private fun blockWrite(method: Method, result: Any? = null) {
        method.createHook {
            intercept { chain ->
                if (enabled) {
                    logWrite(method.name)
                    result
                } else chain.proceed()
            }
        }
    }

    private fun overrideResult(method: Method, value: () -> Boolean) {
        method.createHook { after { if (enabled) it.result = value() } }
    }

    private fun install(target: ClassFingerprint, loader: ClassLoader, block: (VerifiedClass) -> Unit) {
        safeHook(target.name) { AppearanceTargets.verify(target, loader, ::report)?.let(block) }
    }

    private fun method(clazz: Class<*>, name: String, descriptor: String, modifiers: Int = Modifier.PUBLIC) =
        AppearanceTargets.findMethod(clazz, name, descriptor, modifiers, ::report)

    private fun isNight() = SystemNightModeReader.isNight(
        SystemNightModeReader.readUiMode { appContext.resources.configuration.uiMode },
    )

    private fun hostNight(): Boolean = when (getter?.invoke(null)) {
        1 -> false
        2 -> true
        else -> isNight()
    }

    private fun report(message: String) = logHook("THEME_NIGHT", message)

    private fun logWrite(name: String) {
        if (loggedWrites.add(name)) {
            report("Blocked host night mode write: " + name)
        }
    }

    fun shutdown() {
        stopped = true
        enabled = false
        scope.cancel()
        main.removeCallbacksAndMessages(null)
        val cleanup = Runnable {
            application?.let {
                tracker.unregister(it)
                it.unregisterComponentCallbacks(this)
            }
            application = null
            refreshed.clear()
            nativeUpdates.clear()
            safeHook("restore AppCompat mode") { restoreMode() }
            previousMode = null
        }
        if (Looper.myLooper() == Looper.getMainLooper()) cleanup.run() else main.post(cleanup)
    }
}
