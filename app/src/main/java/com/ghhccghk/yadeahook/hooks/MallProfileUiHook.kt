package com.ghhccghk.yadeahook.hooks

import android.content.Context
import com.ghhccghk.yadeahook.BaseHook
import io.github.lingqiqi5211.ezhooktool.core.findMethod
import io.github.lingqiqi5211.ezhooktool.core.loadClassOrNull
import io.github.lingqiqi5211.ezhooktool.xposed.dsl.createHook
import java.net.URI
import java.net.URISyntaxException

class MallProfileUiHook : BaseHook() {
    override fun init(classLoader: ClassLoader, context: Context) {
        appContext = context

        for ((page, lifecycle) in MALL_PAGES) {
            hookPage(classLoader, "$MALL_PACKAGE.$page", lifecycle)
        }
        hookPage(classLoader, FLUTTER_ACTIVITY, "onResume", logFlutterRoute = true)
    }

    private fun hookPage(
        classLoader: ClassLoader,
        className: String,
        lifecycle: String,
        logFlutterRoute: Boolean = false,
    ) {
        val event = "${className.substringAfterLast('.')}#$lifecycle"
        safeHook("$className#$lifecycle") {
            val pageClass = checkNotNull(loadClassOrNull(className, classLoader = classLoader)) {
                "页面类未找到"
            }
            val method = pageClass.findMethod {
                name(lifecycle)
                paramCount(0)
                voidReturnType()
                notStatic()
            }
            check(method.declaringClass == pageClass) { "页面未声明该生命周期方法" }
            method.createHook {
                after { param ->
                    logHook(LOG_TAG) {
                        val route = if (logFlutterRoute) {
                            flutterRoutePath(invokeGetter(param.thisObjectOrNull, "getUrl") as? String)
                        } else {
                            null
                        }
                        if (route == null) event else "$event route=$route"
                    }
                }
            }
        }
    }

    private companion object {
        const val LOG_TAG = "MallProfileUi"
        const val MALL_PACKAGE = "com.yadea.smartmoto.mall.business"
        const val FLUTTER_ACTIVITY = "com.yadea.smartmoto.main.flutter.FlutterActivity"

        val MALL_PAGES = listOf(
            "home.MallFragment" to "initView",
            "home.MallTabFragment" to "onResume",
            "search.MallSearchActivity" to "initView",
            "details.MallProductDetailsActivity" to "initView",
            "profile.MallProfileActivity" to "initView",
            "order.list.MallOrderListFragment" to "onResume",
            "order.details.MallOrderDetailsActivity" to "initView",
            "address.AddressManagementActivity" to "initView",
            "address.AddressEditActivity" to "initView",
        )
    }
}

internal fun flutterRoutePath(url: String?): String? {
    val route = url?.substringBefore('?')?.substringBefore('#') ?: return null
    return try {
        URI(route).rawPath?.takeIf { it.isNotEmpty() }
    } catch (_: URISyntaxException) {
        null
    }
}
