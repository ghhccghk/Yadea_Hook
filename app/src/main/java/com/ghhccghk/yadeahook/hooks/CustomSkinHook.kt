package com.ghhccghk.yadeahook.hooks

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.view.View
import android.widget.ImageView
import com.ghhccghk.yadeahook.BaseHook
import com.ghhccghk.yadeahook.settings.HookLogSource
import com.ghhccghk.yadeahook.settings.YadeaSettingsRepository
import io.github.libxposed.api.XposedModule
import io.github.lingqiqi5211.ezhooktool.xposed.dsl.createHook
import java.lang.reflect.Method
import java.lang.reflect.Modifier

internal class CustomSkinHook(
    private val module: XposedModule,
    private val settings: YadeaSettingsRepository,
) : BaseHook(HookLogSource.CUSTOM_SKIN) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var runtime: SkinRuntime? = null
    @Volatile private var lastNight: Boolean? = null
    private var hostCallDepth = 0
    private val reconcile = Runnable { runtime?.reconcile() }

    override fun init(classLoader: ClassLoader, context: Context) {
        appContext = context.applicationContext ?: context
        val cover = AppearanceTargets.verify(AppearanceTargets.appThemeCoverManager, classLoader, ::report)
        val dynamic = AppearanceTargets.verify(AppearanceTargets.dynamicStyleApplier, classLoader, ::report)
        if (cover == null && dynamic == null) return
        val pag = AppearanceTargets.verify(AppearanceTargets.pagImageView, classLoader, ::report)
        val theme = AppearanceTargets.verify(AppearanceTargets.fj6, classLoader, ::report)
        val night = theme?.method("n", "()Z")
        val singleton = theme?.field("a", "Lfj6;")
        runtime = SkinRuntime(
            appContext,
            settings,
            hostDark = {
                check(night != null && singleton != null) { "Host theme fingerprint unavailable" }
                night.invoke(singleton.get(null)) as Boolean
            },
            openFile = { ParcelFileDescriptor.AutoCloseInputStream(module.openRemoteFile(it)) },
            pausePag = pag?.method("pause", "()V"),
            report = { message, cause -> logHook("CUSTOM_SKIN", message, cause) },
        )
        protectImage("setImageDrawable", "(Landroid/graphics/drawable/Drawable;)V")
        protectImage("setImageResource", "(I)V")
        protectImage("setImageBitmap", "(Landroid/graphics/Bitmap;)V")
        if (pag != null) {
            pag.method("play", "()V").createHook {
                intercept { chain ->
                    val view = chain.thisObject as? View
                    if (view != null && runtime?.blocksPag(view) == true) null else chain.proceed()
                }
            }
            framework(View::class.java, "setVisibility", "(I)V")?.createHook {
                intercept { chain ->
                    val view = chain.thisObject as? View
                    if (view != null && chain.args.firstOrNull() == View.VISIBLE &&
                        runtime?.blocksPag(view) == true
                    ) null else chain.proceed()
                }
            }
            cover?.let { install(it, AppearanceTargets.appThemeCoverManager, dynamic = false) }
        }
        dynamic?.let { install(it, AppearanceTargets.dynamicStyleApplier, dynamic = true) }
        night?.createHook {
            after {
                val dark = it.result as? Boolean
                if (dark != null && dark != lastNight) {
                    lastNight = dark
                    scheduleReconcile()
                }
            }
        }
        framework(Activity::class.java, "onConfigurationChanged", "(Landroid/content/res/Configuration;)V")
            ?.createHook { after { scheduleReconcile() } }
        val live = runtime
        if (Looper.myLooper() == Looper.getMainLooper()) live?.start() else main.post { live?.start() }
        report("Skin hooks initialized")
    }

    private fun install(verified: VerifiedClass, fingerprint: ClassFingerprint, dynamic: Boolean) {
        for (member in fingerprint.methods) {
            val method = verified.method(member.name, member.descriptor)
            val usesPag = !dynamic && member.name != "r"
            safeHook(member.name) {
                method.createHook {
                    intercept { chain ->
                        val view = chain.args.firstOrNull() as? ImageView
                        val onMain = Looper.myLooper() == Looper.getMainLooper()
                        if (!onMain || hostCallDepth > 0 || view == null) return@intercept chain.proceed()
                        val handled = try {
                            val pag = if (usesPag) chain.args.getOrNull(1) as? View else null
                            val request = HostImageRequest(
                                method,
                                chain.thisObject,
                                chain.args.drop(if (usesPag) 2 else 1).toTypedArray(),
                                usesPag,
                            )
                            runtime?.bind(view, pag, dynamic, request) == true
                        } catch (cause: Exception) {
                            logHook("CUSTOM_SKIN", "Skin binding failed", cause)
                            false
                        }
                        if (handled) null else {
                            hostCallDepth++
                            try {
                                chain.proceed()
                            } finally {
                                hostCallDepth--
                            }
                        }
                    }
                }
            }
        }
    }

    private fun protectImage(name: String, descriptor: String) {
        safeHook(name) {
            framework(ImageView::class.java, name, descriptor)?.createHook {
                intercept { chain ->
                    val view = chain.thisObject as? ImageView
                    if (view != null && runtime?.blocksImage(view) == true) null else chain.proceed()
                }
            }
        }
    }

    private fun scheduleReconcile() {
        if (runtime == null || main.hasCallbacks(reconcile)) return
        main.post(reconcile)
    }

    private fun framework(type: Class<*>, name: String, descriptor: String): Method? =
        AppearanceTargets.findMethod(type, name, descriptor, Modifier.PUBLIC, ::report)

    private fun report(message: String) = logHook("CUSTOM_SKIN", message)

    fun shutdown() {
        val active = runtime
        runtime = null
        main.removeCallbacksAndMessages(null)
        if (Looper.myLooper() == Looper.getMainLooper()) active?.shutdown()
        else main.post { active?.shutdown() }
    }
}
