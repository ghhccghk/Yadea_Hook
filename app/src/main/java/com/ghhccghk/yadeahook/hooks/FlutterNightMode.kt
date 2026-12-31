package com.ghhccghk.yadeahook.hooks

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import io.github.lingqiqi5211.ezhooktool.xposed.dsl.createHook
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.WeakHashMap

/** Updates both the Flutter embedding and the host's theme state on its shared engine. */
internal class FlutterNightMode(
    private val loader: ClassLoader,
    private val activeMode: () -> Boolean?,
    private val foreground: () -> Activity?,
    private val onMineAttached: (Any, Long) -> Unit,
    private val report: (String, Throwable?) -> Unit,
) {
    private var refreshView: ((Activity, Boolean) -> Unit)? = null
    private var sendHostTheme: ((Boolean) -> Boolean)? = null
    private val brightnessOverride = ThreadLocal<Boolean>()
    private var lastTheme: Boolean? = null
    private var lastViewBrightness: Boolean? = null
    private var selectedTab: ((Activity) -> Pair<MainTab, Any?>)? = null
    private data class MineSurface(val fragment: Any, val view: View)
    private data class MineDeliveryKey(val request: MineRefreshRequest, val attachment: Long)
    private var mineSurface: ((Activity, Any?) -> MineSurface?)? = null
    private var makeMineSnapshot: ((Boolean) -> Any?)? = null
    private var sendMineFlutter: ((Any, () -> Boolean) -> Boolean)? = null
    private var refreshMineTabBar: ((Activity, Any, Boolean, Boolean, () -> Boolean) -> Boolean)? = null
    private var mineView: WeakReference<View>? = null
    private var mineDeliveryKey: MineDeliveryKey? = null
    private var mineDelivery = MineRefreshDelivery()
    private var mineOverrideOwner: WeakReference<Activity>? = null
    private val mineAttachments = WeakHashMap<Any, Long>()
    private var nextMineAttachment = 0L
    private var reportedMineSkip = false

    fun install() {
        safely("Main tab selection") { installMainTabSelection() }
        safely("Flutter settings channel") { installPlatformBrightness() }
        safely("Flutter theme channel") { installHostTheme() }
    }

    private fun installPlatformBrightness() {
        val view = verify(AppearanceTargets.flutterView) ?: return
        val settings = verify(AppearanceTargets.flutterSettings) ?: return
        val brightness = verify(AppearanceTargets.flutterBrightness) ?: return
        val container = verify(AppearanceTargets.flutterBoostActivity) ?: return
        val flutterView = container.field("c", JvmDescriptors.of(view.clazz))
        val send = view.method("sendUserSettingsToFlutter", "()V")
        val attached = view.method("isAttachedToFlutterEngine", "()Z")
        val brightnessType = JvmDescriptors.of(brightness.clazz)
        val dark = brightness.field("dark", brightnessType)
        val light = brightness.field("light", brightnessType)
        settings.method("setPlatformBrightness", "(${brightnessType})" + JvmDescriptors.of(settings.clazz)).createHook {
            intercept { chain ->
                val mode = brightnessOverride.get() ?: activeMode()
                val value = if (mode != null) try {
                    (if (mode) dark else light).get(null)
                } catch (_: ReflectiveOperationException) {
                    null
                } else null
                if (value == null || value == chain.args.firstOrNull()) chain.proceed()
                else chain.proceed(arrayOf(value))
            }
        }
        refreshView = { activity, night ->
            val target = flutterView.get(activity) as? View
                ?: activity.window?.peekDecorView()?.findViewOfType(view.clazz)
            target?.let {
                if (attached.invoke(target) == true) {
                    brightnessOverride.set(night)
                    try {
                        send.invoke(target)
                    } finally {
                        brightnessOverride.remove()
                    }
                    if (lastViewBrightness != night) {
                        lastViewBrightness = night
                        report("Flutter platform brightness sent: dark=" + night, null)
                    }
                }
            }
        }
    }

    private fun installHostTheme() {
        val manager = verify(AppearanceTargets.flutterManager) ?: return
        val companion = verify(AppearanceTargets.flutterManagerCompanion) ?: return
        val theme = verify(AppearanceTargets.fj6) ?: return
        val config = verify(AppearanceTargets.themeConfig) ?: return
        val vo = verify(AppearanceTargets.themeVo) ?: return
        val json = verify(AppearanceTargets.hostJson) ?: return
        val getManager = companion.method("a", "()" + JvmDescriptors.of(manager.clazz))
        val managerCompanion = manager.field("l", JvmDescriptors.of(companion.clazz))
        val channel = manager.field("a", "Lio/flutter/plugin/common/BasicMessageChannel;")
        val send = manager.method("u0", "(Ljava/lang/String;)V")
        val helper = theme.field("a", "Lfj6;")
        val configType = JvmDescriptors.of(config.clazz)
        val read = theme.method("p", "()" + configType)
        val withNight = theme.method("B", "(${configType}Z)" + configType)
        val currentTheme = config.method("getUserApplyThemeVo", "()" + JvmDescriptors.of(vo.clazz))
        val themeType = vo.method("getThemeType", "()Ljava/lang/Integer;")
        val serialize = json.method("m", "(Ljava/lang/Object;)Ljava/lang/String;")
        sendHostTheme = push@{ night ->
            val instance = getManager.invoke(managerCompanion.get(null)) ?: return@push false
            if (channel.get(instance) == null) return@push false
            val themeHelper = helper.get(null) ?: return@push false
            val existing = read.invoke(themeHelper)
            val type = existing?.let { currentTheme.invoke(it) }?.let { themeType.invoke(it) as? Int }
            if (type != null && type != 0 && type != 3) return@push false
            // p() reads a fresh deserialized copy. B() adjusts the copy without writing preferences.
            val configForFlutter = withNight.invoke(themeHelper, existing, night)
            send.invoke(instance, serialize.invoke(null, configForFlutter))
            true
        }
        safely("Mine theme bridge") {
            installMineBridge({
                serialize.invoke(null, it) as? String
            }, {
                currentTheme.invoke(it) != null
            }, {
                getManager.invoke(managerCompanion.get(null))?.takeIf { channel.get(it) != null }
            }, send = send, read = {
                read.invoke(helper.get(null))
            }, withNight = { snapshot, dark ->
                withNight.invoke(helper.get(null), snapshot, dark)
            })
        }
    }

    private fun installMainTabSelection() {
        val activity = verify(AppearanceTargets.mainTabOwner) ?: return
        val logic = verify(AppearanceTargets.mainActivityLogic) ?: return
        val getLogic = activity.method("getActivityLogic", "()" + JvmDescriptors.of(logic.clazz))
        val fragmentType = "Landroidx/fragment/app/Fragment;"
        val mine = logic.field("d", fragmentType)
        val current = logic.field("f", fragmentType)
        selectedTab = select@{ host ->
            if (!activity.clazz.isInstance(host)) return@select MainTab.Unknown to null
            val tabs = getLogic.invoke(host) ?: return@select MainTab.Unknown to null
            val selected = current.get(tabs) ?: return@select MainTab.Unknown to null
            if (selected === mine.get(tabs)) MainTab.Mine to selected else MainTab.Other to null
        }
    }

    fun mainTab(activity: Activity): MainTab {
        var tab = MainTab.Unknown
        safely("Main tab selection") { tab = selectedTab?.invoke(activity)?.first ?: MainTab.Unknown }
        return tab
    }

    private fun installMineBridge(
        serialize: (Any) -> String?,
        hasAppliedTheme: (Any) -> Boolean,
        managerWithChannel: () -> Any?,
        send: Method,
        read: () -> Any?,
        withNight: (Any?, Boolean) -> Any?,
    ) {
        if (selectedTab == null) return
        val fragment = verify(AppearanceTargets.flutterFragment) ?: return
        val boost = verify(AppearanceTargets.flutterBoostFragment) ?: return
        val flutterView = verify(AppearanceTargets.flutterView) ?: return
        val dynamic = verify(AppearanceTargets.dynamicThemeManager) ?: return
        val scan = verify(AppearanceTargets.scanThemeAvailability) ?: return
        val scanType = JvmDescriptors.of(scan.clazz)
        val view = boost.field("c", JvmDescriptors.of(flutterView.clazz))
        val route = boost.method("getUrl", "()Ljava/lang/String;")
        val attached = flutterView.method("isAttachedToFlutterEngine", "()Z")
        val getDynamic = dynamic.field("a", JvmDescriptors.of(dynamic.clazz))
        val getScan = dynamic.method("A", "()$scanType")
        val noScanTheme = scan.field("a", scanType)
        fun isDefaultSnapshot(snapshot: Any) = serialize(snapshot)?.let(MineThemePayload::isDefaultMessage) == true

        fun readDefaultSnapshot(): Any? {
            // p() deserializes a private copy. A missing theme uses the host's default constructor.
            val existing = read()
            val snapshot = if (existing == null || !hasAppliedTheme(existing)) {
                withNight(existing, false)
            } else existing
            if (snapshot == null) return null
            return snapshot.takeIf(::isDefaultSnapshot)
        }

        mineSurface = resolve@{ host, expectedFragment ->
            if (host.isDestroyed || host.isFinishing) return@resolve null
            val mineTab = selectedTab?.invoke(host)?.second ?: return@resolve null
            if ((expectedFragment != null && expectedFragment !== mineTab) ||
                !fragment.clazz.isInstance(mineTab) || route.invoke(mineTab) != "/mineHome") return@resolve null
            val surface = view.get(mineTab) as? View ?: return@resolve null
            if (!surface.isAttachedToWindow || !surface.isShown || surface.windowVisibility != View.VISIBLE ||
                attached.invoke(surface) != true) return@resolve null
            val unavailable = noScanTheme.get(null) ?: return@resolve null
            if (getScan.invoke(getDynamic.get(null)) !== unavailable) return@resolve null
            MineSurface(mineTab, surface)
        }
        send.createHook {
            intercept { chain ->
                var replacement: String? = null
                safely("Mine theme payload") {
                    val mode = activeMode() ?: return@safely
                    val payload = chain.args.firstOrNull() as? String ?: return@safely
                    val corrected = MineThemePayload.replaceStaleMode(payload, mode) ?: return@safely
                    val host = foreground() ?: return@safely
                    if (mineSurface?.invoke(host, null) == null || readDefaultSnapshot() == null) return@safely
                    val latest = activeMode() ?: return@safely
                    replacement = if (latest == mode) corrected else MineThemePayload.replaceStaleMode(payload, latest)
                    if (replacement != null) report("Mine: corrected stale Flutter theme, dark=$latest", null)
                }
                val corrected = replacement
                if (corrected == null) chain.proceed() else chain.proceed(arrayOf(corrected))
            }
        }
        boost.method("performAttach", "()V").createHook {
            after { param ->
                if (!param.hasThrowable && Looper.myLooper() == Looper.getMainLooper() && activeMode() != null) {
                    val target = param.thisObjectOrNull?.takeIf(fragment.clazz::isInstance) ?: return@after
                    val attachment = ++nextMineAttachment
                    mineAttachments[target] = attachment
                    onMineAttached(target, attachment)
                }
            }
        }
        makeMineSnapshot = { night -> readDefaultSnapshot()?.let { withNight(it, night) } }
        sendMineFlutter = sendTheme@{ snapshot, stillCurrent ->
            val instance = managerWithChannel() ?: return@sendTheme false
            val message = serialize(snapshot) ?: return@sendTheme false
            if (!stillCurrent()) return@sendTheme false
            send.invoke(instance, message)
            true
        }
        safely("Mine tab bar installation") {
            installMineTabBar { readDefaultSnapshot() != null }
        }
        safely("Mine Android nav installation") {
            installMineWindowNav { readDefaultSnapshot() != null }
        }
    }

    private fun installMineTabBar(isDefaultTheme: () -> Boolean) {
        val activity = verify(AppearanceTargets.mineActivity) ?: return
        val helper = verify(AppearanceTargets.mineThemeHelper) ?: return
        val bottom = verify(AppearanceTargets.mainBottomView) ?: return
        val bar = MineTabBar(bottom, verify(AppearanceTargets.tabNormalItem) ?: return)
        val styles = MineTabStyle.verify(::verify) ?: return
        val helperInstance = helper.field("a", "Lfj6;")
        val configType = "Lcom/yadea/smartmoto/vehicle/bean/ThemeConfigBean;"
        val cardType = "Lcom/yadea/smartmoto/vehicle/bean/ThemeConfigCard;"
        val toCard = helper.method("l", "($configType)$cardType")
        val notifyMain = activity.method("handleThemeConfig", "($cardType)V").apply { isAccessible = true }
        var scopedHost: Activity? = null
        var scopedContext: Context? = null
        var scopedNight: Boolean? = null

        fun eligible(tabs: View, night: Boolean): Boolean {
            if (Looper.myLooper() != Looper.getMainLooper()) return false
            val host = foreground() ?: return false
            if (!tabs.isAttachedToWindow || tabs.rootView !== host.window.peekDecorView()?.rootView) return false
            if (scopedHost === host) return scopedNight == night && activeMode() == night
            return mineSurface?.invoke(host, null) != null && isDefaultTheme() &&
                styles.supportsDefault() && activeMode() == night
        }

        bottom.method("createThemeAwareContext", "()Landroid/content/Context;").createHook {
            after { param ->
                safely("Mine bottom tab colors") {
                    // updateBottomInfo() makes ten lookups. Only reuse our validated scope;
                    // standalone host refreshes are checked once at refreshNightUi() exit.
                    if (param.hasThrowable || scopedContext == null) return@safely
                    val night = activeMode() ?: return@safely
                    val tabs = param.thisObjectOrNull as? View ?: return@safely
                    if (eligible(tabs, night)) param.result = scopedContext
                }
            }
        }
        bottom.method("updateBottomInfo", AppearanceTargets.BOTTOM_INFO).createHook {
            intercept { chain ->
                var icons: MineTabIcons? = null
                safely("Mine tab icons") {
                    val night = activeMode() ?: return@safely
                    val tabs = chain.thisObject as? View ?: return@safely
                    if (chain.args[2] != 4 || !eligible(tabs, night)) return@safely
                    val pair = styles.replacement(night, chain.args[0], chain.args[1]) ?: return@safely
                    if (activeMode() != night || foreground()?.let { mineSurface?.invoke(it, null) } == null) return@safely
                    icons = pair
                    report("Mine tab icons: paired dark=$night", null)
                }
                val replacement = icons
                if (replacement == null) chain.proceed() else chain.proceed(arrayOf(
                    replacement.selected, replacement.normal, chain.args[2], chain.args[3],
                    chain.args[4], chain.args[5], chain.args[6],
                ))
            }
        }
        // Both MainActivity theme paths finish with refreshNightUi(). Work after it, not on a timer.
        bottom.method("refreshNightUi", "()V").createHook {
            after { param ->
                safely("Mine tab verification") {
                    if (param.hasThrowable) return@safely
                    val night = activeMode() ?: return@safely
                    val tabs = param.thisObjectOrNull as? View ?: return@safely
                    if (!eligible(tabs, night)) return@safely
                    val context = scopedContext ?: explicitNightContext(tabs.context, night)
                    bar.repair(tabs, context, night)?.let { report("Mine tab check: dark=$night $it", null) }
                }
            }
        }
        refreshMineTabBar = refresh@{ host, snapshot, night, overrideColors, stillCurrent ->
            if (!styles.supportsDefault()) return@refresh false
            val card = toCard.invoke(helperInstance.get(null), snapshot)
            if (card == null || !stillCurrent()) return@refresh false
            scopedContext = if (overrideColors) explicitNightContext(host, night) else null
            scopedNight = night.takeIf { overrideColors }
            scopedHost = host
            try {
                notifyMain.invoke(host, card)
            } finally {
                scopedHost = null
                scopedContext = null
                scopedNight = null
            }
            safely("Mine bar diagnostics") {
                val tabs = host.window.peekDecorView()?.findViewOfType(bottom.clazz)
                report("Mine app tabs: dark=$night ${tabs?.let(bar::describe) ?: "missing"}", null)
                logMineWindow(host, night)
            }
            true
        }
    }

    private fun installMineWindowNav(isDefaultTheme: () -> Boolean) {
        val bar = verify(AppearanceTargets.mineImmersionBar) ?: return
        val owner = bar.readableField("mActivity", "Landroid/app/Activity;")
        val descriptor = "(I)" + JvmDescriptors.of(bar.clazz)
        val setColor = bar.method("navigationBarColorInt", descriptor)
        bar.method("navigationBarColor", descriptor).createHook {
            after { param ->
                safely("Mine Android nav color") {
                    if (param.hasThrowable) return@safely
                    val night = activeMode() ?: return@safely
                    val host = foreground() ?: return@safely
                    val instance = param.thisObjectOrNull ?: return@safely
                    if (owner.get(instance) !== host || mineSurface?.invoke(host, null) == null) return@safely
                    val resource = param.args.firstOrNull() as? Int ?: return@safely
                    // initWindow() passes this named resource to ImmersionBar. Correct its lookup
                    // only when the Activity's resources actually resolve the wrong color.
                    val background = host.resources.getIdentifier("block_color_background", "color", host.packageName)
                    if (background == 0 || resource != background) return@safely
                    val original = host.getColor(resource)
                    val desired = explicitNightContext(host, night).getColor(resource)
                    if (original == desired || !isDefaultTheme() || activeMode() != night) return@safely
                    setColor.invoke(instance, desired)
                    report("Mine Android nav resource: ${original.argb()} → ${desired.argb()}", null)
                }
            }
        }
    }

    /** Same route and engine; no Activity or Fragment recreation. */
    fun refreshMine(
        activity: Activity,
        request: MineRefreshRequest,
        generation: Int,
        reattached: Any? = null,
        expectedAttachment: Long? = null,
    ): Boolean {
        var applied = false
        safely("Mine theme refresh") {
            if (foreground() !== activity) return@safely
            val night = request.currentMode(generation, activeMode()) ?: return@safely
            val surface = mineSurface?.invoke(activity, reattached) ?: return@safely
            val attachment = mineAttachments[surface.fragment] ?: 0
            if (expectedAttachment != null && expectedAttachment != attachment) return@safely
            val key = MineDeliveryKey(request, attachment)
            if (mineView?.get() !== surface.view || mineDeliveryKey != key) {
                mineView = WeakReference(surface.view)
                mineDeliveryKey = key
                mineDelivery = MineRefreshDelivery()
            }
            dispatchMine(mineDelivery, activity, night, overrideColors = true) {
                request.currentMode(generation, activeMode()) == night &&
                    foreground() === activity &&
                    (mineAttachments[surface.fragment] ?: 0) == attachment &&
                    mineSurface?.invoke(activity, reattached)?.view === surface.view
            }
            applied = mineDelivery.dispatched
            if (applied) mineOverrideOwner = WeakReference(activity)
        }
        return applied
    }

    fun reportMineSkip() {
        if (!reportedMineSkip) {
            reportedMineSkip = true
            report("Mine: in-place refresh unavailable; kept the current page", null)
        }
    }

    /** Restore the host mode using the same default-only bridge, without reloading Mine. */
    fun restoreMine(activity: Activity, night: Boolean) {
        safely("Restore Mine theme") {
            if (mineOverrideOwner?.get() !== activity) return@safely
            val surface = mineSurface?.invoke(activity, null) ?: return@safely
            mineOverrideOwner = null
            dispatchMine(MineRefreshDelivery(), activity, night, overrideColors = false) {
                activeMode() == null && foreground() === activity &&
                    mineSurface?.invoke(activity, null)?.view === surface.view
            }
        }
    }

    private fun dispatchMine(
        delivery: MineRefreshDelivery,
        activity: Activity,
        night: Boolean,
        overrideColors: Boolean,
        stillCurrent: () -> Boolean,
    ) {
        // Lazily share one validated, in-memory theme between both routes. No preferences write.
        val snapshot = lazy {
            var config: Any? = null
            safely("Mine default theme snapshot") { config = makeMineSnapshot?.invoke(night) }
            config
        }
        delivery.dispatch(stillCurrent,
            flutter = sendMineFlutter?.let { send -> { snapshot.value?.let { send(it, stillCurrent) } == true } },
            tabBar = refreshMineTabBar?.let { refresh ->
                { snapshot.value?.let { refresh(activity, it, night, overrideColors, stillCurrent) } == true }
            },
        ) { path, outcome, cause ->
            if (path == MineRefreshPath.Flutter && outcome == MineRefreshOutcome.Dispatched) lastTheme = night
            report("Mine ${path.name}: ${outcome.name}, dark=$night", cause)
        }
    }

    private fun explicitNightContext(context: Context, night: Boolean): Context {
        val config = Configuration()
        val mask = Configuration.UI_MODE_NIGHT_MASK
        config.uiMode = (context.resources.configuration.uiMode and mask.inv()) or
            (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        return context.createConfigurationContext(config)
    }

    @Suppress("DEPRECATION")
    private fun logMineWindow(host: Activity, night: Boolean) {
        val window = host.window
        val legacy = (window.peekDecorView()?.systemUiVisibility ?: 0) and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR != 0
        val darkIcons = if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.systemBarsAppearance?.let {
                it and WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS != 0
            } ?: legacy
        } else legacy
        report("Mine Android nav: dark=$night color=${window.navigationBarColor.argb()} darkIcons=$darkIcons", null)
    }

    private fun Int.argb() = "#" + toUInt().toString(16).padStart(8, '0')

    fun refresh(activity: Activity, night: Boolean) {
        safely("Flutter platform brightness") {
            refreshView?.invoke(activity, night)
        }
        pushHostTheme(night)
    }

    fun pushHostTheme(night: Boolean) {
        if (lastTheme == night) return
        safely("Flutter host theme") {
            if (sendHostTheme?.invoke(night) == true) {
                lastTheme = night
                report("Flutter host theme sent: dark=" + night, null)
            }
        }
    }

    private fun verify(target: ClassFingerprint) =
        AppearanceTargets.verify(target, loader) { report(it, null) }

    private inline fun safely(name: String, block: () -> Unit) {
        try {
            block()
        } catch (cause: Exception) {
            report(name + " failed", cause)
        } catch (cause: LinkageError) {
            report(name + " failed", cause)
        }
    }

    private fun View.findViewOfType(type: Class<*>): View? {
        if (type.isInstance(this)) return this
        if (this is ViewGroup) {
            for (index in 0 until childCount) {
                getChildAt(index).findViewOfType(type)?.let { return it }
            }
        }
        return null
    }
}
