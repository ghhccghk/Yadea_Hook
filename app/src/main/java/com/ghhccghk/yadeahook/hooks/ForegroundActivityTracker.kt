package com.ghhccghk.yadeahook.hooks

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.lang.ref.WeakReference

/**
 * 只跟踪当前处于 resumed 状态的 Activity，供深浅色切换时定位需要刷新的前台页面。
 * 所有回调都在主线程执行，调用方需保证在主线程访问。
 */
internal class ForegroundActivityTracker(
    private val onResumed: (Activity) -> Unit = {},
    private val onDestroyed: (Activity) -> Unit = {},
    private val onCreated: (Activity) -> Unit = {},
) : Application.ActivityLifecycleCallbacks {
    private var resumedRef: WeakReference<Activity>? = null

    val resumedActivity: Activity?
        get() = resumedRef?.get()

    fun register(application: Application) {
        application.registerActivityLifecycleCallbacks(this)
    }

    fun unregister(application: Application) {
        try {
            application.unregisterActivityLifecycleCallbacks(this)
        } catch (_: Throwable) {
            // Application 可能已进入销毁流程，忽略重复注销异常。
        }
        resumedRef = null
    }

    override fun onActivityResumed(activity: Activity) {
        resumedRef = WeakReference(activity)
        onResumed(activity)
    }

    override fun onActivityPaused(activity: Activity) {
        if (resumedRef?.get() === activity) {
            resumedRef = null
        }
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (resumedRef?.get() === activity) {
            resumedRef = null
        }
        onDestroyed(activity)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = onCreated(activity)
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
