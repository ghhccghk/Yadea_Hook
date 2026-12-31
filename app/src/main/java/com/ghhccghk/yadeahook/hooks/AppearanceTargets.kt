package com.ghhccghk.yadeahook.hooks

import io.github.lingqiqi5211.ezhooktool.core.loadClassOrNull
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/**
 * 8.8.15 外观相关宿主类的精确指纹。
 *
 * 混淆类名只能作为定位线索，真正决定是否 Hook 的是类名 + 父类 + 类修饰符 + 接口 +
 * 目标方法/字段的名称、JVM 描述符和修饰符。宿主升级导致任何一项变化时整组跳过，
 * 避免把同名但语义不同的混淆类当成 Hook 目标。
 */
internal object AppearanceTargets {
    private const val PUBLIC = Modifier.PUBLIC
    private const val PUBLIC_STATIC = Modifier.PUBLIC or Modifier.STATIC
    private const val PUBLIC_FINAL = Modifier.PUBLIC or Modifier.FINAL
    private const val PUBLIC_STATIC_FINAL = Modifier.PUBLIC or Modifier.STATIC or Modifier.FINAL
    private const val PRIVATE_FINAL = Modifier.PRIVATE or Modifier.FINAL

    private const val CONFIGURATION = "Landroid/content/res/Configuration;"
    private const val IMAGE_VIEW = "Landroid/widget/ImageView;"
    private const val PAG_IMAGE_VIEW = "Lorg/libpag/PAGImageView;"
    private const val FLUTTER_MANAGER = "Lcom/yadea/smartmoto/main/flutter/FlutterManager;"
    private const val THEME_CONFIG = "Lcom/yadea/smartmoto/vehicle/bean/ThemeConfigBean;"
    private const val THEME_CARD = "Lcom/yadea/smartmoto/vehicle/bean/ThemeConfigCard;"
    private const val THEME_VO = "Lcom/yadea/smartmoto/vehicle/bean/ThemeVo;"
    private const val SETTINGS_CHANNEL = "io.flutter.embedding.engine.systemchannels.SettingsChannel"
    private const val MESSAGE = "Lio/flutter/embedding/engine/systemchannels/SettingsChannel\$MessageBuilder;"
    private const val BRIGHTNESS = "Lio/flutter/embedding/engine/systemchannels/SettingsChannel\$PlatformBrightness;"

    val appCompatDelegate = ClassFingerprint(
        name = "androidx.appcompat.app.AppCompatDelegate",
        superName = "java.lang.Object",
        modifiers = PUBLIC or Modifier.ABSTRACT,
        fields = listOf(FieldFingerprint("sDefaultNightMode", "I", Modifier.PRIVATE or Modifier.STATIC)),
        methods = listOf(
            MethodFingerprint("setDefaultNightMode", "(I)V", PUBLIC_STATIC),
            MethodFingerprint("getDefaultNightMode", "()I", PUBLIC_STATIC),
        ),
    )

    val systemModelUtils = ClassFingerprint(
        name = "com.yadea.smartmoto.base.utils.SystemModelUtils",
        superName = "java.lang.Object",
        modifiers = PUBLIC,
        methods = listOf(
            MethodFingerprint("isSystemHighModel", "()Ljava/lang/Boolean;", PUBLIC_STATIC),
        ),
    )

    val ne6 = ClassFingerprint(
        name = "ne6",
        superName = "java.lang.Object",
        modifiers = PUBLIC,
        methods = listOf(
            MethodFingerprint("a", "()Ljava/lang/Boolean;", PUBLIC_STATIC),
        ),
        constructors = listOf(ConstructorFingerprint("()V", PUBLIC)),
        strictMembers = true,
    )

    val me6 = ClassFingerprint(
        name = "me6",
        superName = "java.lang.Object",
        modifiers = PUBLIC,
        methods = listOf(
            MethodFingerprint("a", "()Ljava/lang/Boolean;", PUBLIC_STATIC),
        ),
        constructors = listOf(ConstructorFingerprint("()V", PUBLIC)),
        strictMembers = true,
    )

    val fj6 = ClassFingerprint(
        name = "fj6",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        fields = listOf(
            FieldFingerprint("a", "Lfj6;", PUBLIC_STATIC_FINAL),
        ),
        methods = listOf(
            MethodFingerprint("n", "()Z", PUBLIC_FINAL),
            MethodFingerprint("o", "()Z", PUBLIC_FINAL),
            MethodFingerprint("A", "(Z)Z", PUBLIC_FINAL),
            MethodFingerprint("x", "(Z)V", PUBLIC_FINAL),
            MethodFingerprint("y", "(ZZ)V", PUBLIC_FINAL),
            MethodFingerprint("p", "()$THEME_CONFIG", PUBLIC_FINAL),
            MethodFingerprint("B", "(${THEME_CONFIG}Z)$THEME_CONFIG", PUBLIC_FINAL),
        ),
    )

    val tt3 = ClassFingerprint(
        name = "tt3",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        fields = listOf(
            FieldFingerprint("a", "Ltt3;", PUBLIC_STATIC_FINAL),
        ),
        methods = listOf(
            MethodFingerprint("o0", "()Z", PUBLIC_FINAL),
            MethodFingerprint("z", "()Z", PUBLIC_FINAL),
            MethodFingerprint("V2", "(Z)V", PUBLIC_FINAL),
            MethodFingerprint("W2", "(Z)V", PUBLIC_FINAL),
        ),
    )

    val appThemeCoverManager = ClassFingerprint(
        name = "com.yadea.smartmoto.vehicle.thememall.AppThemeCoverManager",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        fields = listOf(
            FieldFingerprint(
                "a",
                "Lcom/yadea/smartmoto/vehicle/thememall/AppThemeCoverManager;",
                PUBLIC_STATIC_FINAL,
            ),
        ),
        methods = listOf(
            MethodFingerprint("n", "($IMAGE_VIEW$PAG_IMAGE_VIEW)V", PUBLIC_FINAL),
            MethodFingerprint("r", "($IMAGE_VIEW" + "Z)V", PUBLIC_FINAL),
            MethodFingerprint(
                "t",
                "($IMAGE_VIEW$PAG_IMAGE_VIEW" +
                    "Lcom/yadea/smartmoto/vehicle/thememall/bean/AppThemeModeCover;)V",
                PUBLIC_FINAL,
            ),
        ),
    )

    val dynamicStyleApplier = ClassFingerprint(
        name = "com.yadea.smartmoto.vehicle.lovacar.theme.DynamicStyleApplier",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        fields = listOf(
            FieldFingerprint(
                "a",
                "Lcom/yadea/smartmoto/vehicle/lovacar/theme/DynamicStyleApplier;",
                PUBLIC_STATIC_FINAL,
            ),
        ),
        methods = listOf(
            MethodFingerprint("o", "($IMAGE_VIEW" + "Ljava/lang/String;Z)V", PUBLIC_FINAL),
            MethodFingerprint(
                "r",
                "($IMAGE_VIEW" + "Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;IZ)V",
                PUBLIC_FINAL,
            ),
        ),
    )

    val pagImageView = ClassFingerprint(
        name = "org.libpag.PAGImageView",
        superName = "android.view.View",
        modifiers = PUBLIC,
        interfaces = listOf("org.libpag.PAGAnimator\$Listener"),
        methods = listOf(
            MethodFingerprint("pause", "()V", PUBLIC),
            MethodFingerprint("play", "()V", PUBLIC),
        ),
    )

    val webActivity = ClassFingerprint(
        name = "com.yadea.smartmoto.webview.view.WebActivity",
        superName = "com.yadea.smartmoto.base.activity.MvvmBaseActivity",
        modifiers = PUBLIC,
        interfaces = listOf("f92"),
        methods = listOf(
            MethodFingerprint("onUIModeChanged", "(Ljava/lang/String;)V", Modifier.PRIVATE),
            MethodFingerprint("onConfigurationChanged", "($CONFIGURATION)V", PUBLIC),
        ),
    )

    val flutterActivity = ClassFingerprint(
        name = "com.yadea.smartmoto.main.flutter.FlutterActivity",
        superName = "com.idlefish.flutterboost.containers.FlutterBoostActivity",
        modifiers = PUBLIC_FINAL,
        methods = listOf(
            MethodFingerprint("H", "()V", PUBLIC_FINAL),
            MethodFingerprint("onConfigurationChanged", "($CONFIGURATION)V", PUBLIC),
        ),
    )

    val flutterView = ClassFingerprint(
        name = "io.flutter.embedding.android.FlutterView",
        superName = "android.widget.FrameLayout",
        modifiers = PUBLIC,
        interfaces = listOf(
            "io.flutter.plugin.mouse.MouseCursorPlugin\$MouseCursorViewDelegate",
            "io.flutter.embedding.android.KeyboardManager\$ViewDelegate",
        ),
        fields = listOf(FieldFingerprint("flutterEngine", "Lio/flutter/embedding/engine/FlutterEngine;", Modifier.PRIVATE)),
        methods = listOf(
            MethodFingerprint("sendUserSettingsToFlutter", "()V", PUBLIC),
            MethodFingerprint("isAttachedToFlutterEngine", "()Z", PUBLIC),
        ),
    )

    val flutterBoostActivity = ClassFingerprint(
        name = "com.idlefish.flutterboost.containers.FlutterBoostActivity",
        superName = "io.flutter.embedding.android.FlutterActivity",
        modifiers = PUBLIC,
        interfaces = listOf("ku1"),
        fields = listOf(FieldFingerprint("c", "Lio/flutter/embedding/android/FlutterView;", PUBLIC)),
        methods = listOf(
            MethodFingerprint("onResume", "()V", PUBLIC),
            MethodFingerprint("onConfigurationChanged", "($CONFIGURATION)V", PUBLIC),
        ),
    )

    val flutterSettings = ClassFingerprint(
        name = SETTINGS_CHANNEL + "\$MessageBuilder",
        superName = "java.lang.Object",
        modifiers = PUBLIC_STATIC,
        fields = listOf(
            FieldFingerprint("channel", "Lio/flutter/plugin/common/BasicMessageChannel;", PRIVATE_FINAL),
            FieldFingerprint("message", "Ljava/util/Map;", Modifier.PRIVATE),
        ),
        methods = listOf(
            MethodFingerprint("setPlatformBrightness", "($BRIGHTNESS)$MESSAGE", PUBLIC),
            MethodFingerprint("send", "()V", PUBLIC),
        ),
    )

    val flutterBrightness = ClassFingerprint(
        name = SETTINGS_CHANNEL + "\$PlatformBrightness",
        superName = "java.lang.Enum",
        modifiers = PUBLIC_STATIC_FINAL or 0x4000,
        fields = listOf(
            FieldFingerprint("dark", BRIGHTNESS, PUBLIC_STATIC_FINAL or 0x4000),
            FieldFingerprint("light", BRIGHTNESS, PUBLIC_STATIC_FINAL or 0x4000),
        ),
    )

    val flutterManager = ClassFingerprint(
        name = "com.yadea.smartmoto.main.flutter.FlutterManager",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        fields = listOf(
            FieldFingerprint("l", FLUTTER_MANAGER.removeSuffix(";") + "\$a;", PUBLIC_STATIC_FINAL),
            FieldFingerprint("a", "Lio/flutter/plugin/common/BasicMessageChannel;", PUBLIC),
        ),
        methods = listOf(MethodFingerprint("u0", "(Ljava/lang/String;)V", PUBLIC_FINAL)),
    )

    val flutterManagerCompanion = ClassFingerprint(
        name = flutterManager.name + "\$a",
        superName = "java.lang.Object",
        modifiers = PUBLIC_STATIC_FINAL,
        methods = listOf(MethodFingerprint("a", "()$FLUTTER_MANAGER", PUBLIC_FINAL)),
    )

    val mineThemeHelper = fj6.copy(
        methods = fj6.methods + MethodFingerprint("l", "($THEME_CONFIG)$THEME_CARD", PUBLIC_FINAL),
    )

    val themeConfig = ClassFingerprint(
        name = "com.yadea.smartmoto.vehicle.bean.ThemeConfigBean",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        interfaces = listOf("android.os.Parcelable"),
        methods = listOf(MethodFingerprint("getUserApplyThemeVo", "()$THEME_VO", PUBLIC_FINAL)),
    )

    val themeVo = ClassFingerprint(
        name = "com.yadea.smartmoto.vehicle.bean.ThemeVo",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        interfaces = listOf("android.os.Parcelable"),
        methods = listOf(MethodFingerprint("getThemeType", "()Ljava/lang/Integer;", PUBLIC_FINAL)),
    )

    val hostJson = ClassFingerprint(
        name = "u82",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        fields = listOf(FieldFingerprint("a", "Lcom/google/gson/Gson;", PUBLIC_STATIC_FINAL)),
        methods = listOf(MethodFingerprint("m", "(Ljava/lang/Object;)Ljava/lang/String;", PUBLIC_STATIC)),
    )

    val mainActivity = ClassFingerprint(
        name = "com.yadea.smartmoto.main.view.MainActivity",
        superName = "com.yadea.smartmoto.base.activity.MvvmBaseActivity",
        modifiers = PUBLIC_FINAL,
        interfaces = listOf("com.yadea.smartmoto.main.view.MainActivityLogic\$a"),
        methods = listOf(
            MethodFingerprint("restoreNightModeFromSavedTheme", "()V", PRIVATE_FINAL),
            MethodFingerprint("onConfigurationChanged", "($CONFIGURATION)V", PUBLIC),
        ),
    )

    private const val MAIN_LOGIC = "Lcom/yadea/smartmoto/main/view/MainActivityLogic;"
    private const val FRAGMENT = "Landroidx/fragment/app/Fragment;"
    private const val FLUTTER_VIEW = "Lio/flutter/embedding/android/FlutterView;"

    val mainTabOwner = mainActivity.copy(
        methods = mainActivity.methods + MethodFingerprint("getActivityLogic", "()$MAIN_LOGIC", PUBLIC_FINAL),
    )

    val mineActivity = mainTabOwner.copy(
        methods = mainTabOwner.methods + MethodFingerprint("handleThemeConfig", "($THEME_CARD)V", PRIVATE_FINAL),
    )

    private const val LIST = "Ljava/util/List;"
    const val BOTTOM_INFO = "($LIST${LIST}I$LIST$LIST$LIST$LIST)V"
    val mainBottomView = ClassFingerprint(
        name = "com.yadea.smartmoto.main.widget.MainBottomView",
        superName = "android.widget.RelativeLayout",
        modifiers = PUBLIC_FINAL,
        fields = listOf(
            FieldFingerprint("dynamicTabContainerBg", "Ljava/lang/String;", Modifier.PRIVATE),
            FieldFingerprint("tab_bar_container", "Landroid/view/View;", Modifier.PRIVATE),
            FieldFingerprint("bottom_view", "Lcom/yadea/smartmoto/bottomtab/PageNavigationView;", Modifier.PRIVATE),
            FieldFingerprint("list", LIST, PRIVATE_FINAL),
        ),
        methods = listOf(
            MethodFingerprint("createThemeAwareContext", "()Landroid/content/Context;", PRIVATE_FINAL),
            MethodFingerprint("refreshNightUi", "()V", PUBLIC_FINAL),
            MethodFingerprint("applyTabContainerBackground", "(Ljava/lang/String;)V", PUBLIC_FINAL),
            MethodFingerprint("updateBottomInfo", BOTTOM_INFO, PUBLIC_FINAL),
        ),
    )

    val tabNormalItem = ClassFingerprint(
        name = "com.yadea.smartmoto.main.widget.TabNormalItem",
        superName = "com.yadea.smartmoto.bottomtab.item.BaseTabItem",
        modifiers = PUBLIC_FINAL,
        fields = listOf(
            FieldFingerprint("mTitle", "Landroid/widget/TextView;", PRIVATE_FINAL),
            FieldFingerprint("mChecked", "Z", Modifier.PRIVATE),
            FieldFingerprint("mCheckUrl", "Ljava/lang/String;", Modifier.PRIVATE),
        ),
        methods = listOf(
            MethodFingerprint("getTabId", "()I", PUBLIC_FINAL),
            MethodFingerprint("setTextDefaultColor", "(I)V", PUBLIC_FINAL),
            MethodFingerprint("setTextCheckedColor", "(I)V", PUBLIC_FINAL),
            MethodFingerprint("setSelectedDrawable", "(Landroid/graphics/drawable/Drawable;)V", PUBLIC),
        ),
    )

    private const val IMMERSION_BAR = "Lcom/gyf/immersionbar/ImmersionBar;"

    val mineImmersionBar = ClassFingerprint(
        name = "com.gyf.immersionbar.ImmersionBar",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        interfaces = listOf("com.gyf.immersionbar.ImmersionCallback"),
        fields = listOf(FieldFingerprint("mActivity", "Landroid/app/Activity;", PRIVATE_FINAL)),
        methods = listOf(
            MethodFingerprint("navigationBarColor", "(I)$IMMERSION_BAR", PUBLIC),
            MethodFingerprint("navigationBarColorInt", "(I)$IMMERSION_BAR", PUBLIC),
        ),
    )

    val mainActivityLogic = ClassFingerprint(
        name = "com.yadea.smartmoto.main.view.MainActivityLogic",
        superName = "java.lang.Object",
        modifiers = PUBLIC,
        fields = listOf(
            FieldFingerprint("d", FRAGMENT, PUBLIC), // Mine tab
            FieldFingerprint("f", FRAGMENT, PUBLIC), // Selected tab
        ),
        methods = listOf(MethodFingerprint("H1", "(I)V", PUBLIC_FINAL)),
    )

    val flutterBoostFragment = ClassFingerprint(
        name = "com.idlefish.flutterboost.containers.FlutterBoostFragment",
        superName = "io.flutter.embedding.android.FlutterFragment",
        modifiers = PUBLIC,
        interfaces = listOf("ku1"),
        fields = listOf(FieldFingerprint("c", FLUTTER_VIEW, PUBLIC)),
        methods = listOf(
            MethodFingerprint("getUrl", "()Ljava/lang/String;", PUBLIC),
            MethodFingerprint("performAttach", "()V", Modifier.PRIVATE),
        ),
    )

    val flutterFragment = ClassFingerprint(
        name = "com.yadea.smartmoto.main.flutter.FlutterFragment",
        superName = flutterBoostFragment.name,
        modifiers = PUBLIC_FINAL,
        fields = listOf(
            FieldFingerprint("i", "Lcom/yadea/smartmoto/main/flutter/FlutterFragment\$a;", PUBLIC_STATIC_FINAL),
        ),
    )

    private const val DYNAMIC_THEME = "Lcom/yadea/smartmoto/vehicle/lovacar/theme/DynamicStyleManager;"
    private const val SCAN_AVAILABILITY = "Lcom/yadea/smartmoto/vehicle/lovacar/theme/DynamicStyleManager\$ScanThemeAvailability;"

    val dynamicThemeManager = ClassFingerprint(
        name = "com.yadea.smartmoto.vehicle.lovacar.theme.DynamicStyleManager",
        superName = "java.lang.Object",
        modifiers = PUBLIC_FINAL,
        fields = listOf(FieldFingerprint("a", DYNAMIC_THEME, PUBLIC_STATIC_FINAL)),
        methods = listOf(MethodFingerprint("A", "()$SCAN_AVAILABILITY", PUBLIC_FINAL)),
    )

    const val STYLE_MODE = "Lcom/yadea/smartmoto/vehicle/lovacar/theme/StyleConfigMode;"
    const val MODE_FACTORY = "Lcom/yadea/smartmoto/vehicle/lovacar/theme/StyleConfigMode\$a;"
    const val STYLE_PATH = "(${STYLE_MODE}Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;"

    val tabStyles = dynamicThemeManager.copy(
        methods = dynamicThemeManager.methods + listOf(
            MethodFingerprint("v", "()$STYLE_MODE", PUBLIC_FINAL),
            MethodFingerprint("E", "()Z", PUBLIC_FINAL),
            MethodFingerprint("L", "(Ljava/lang/String;)Lfa1;", PUBLIC_FINAL),
        ),
    )
    val styleMode = ClassFingerprint(
        "com.yadea.smartmoto.vehicle.lovacar.theme.StyleConfigMode", "java.lang.Enum", PUBLIC_FINAL or 0x4000,
        fields = listOf(
            FieldFingerprint("a", MODE_FACTORY, PUBLIC_STATIC_FINAL),
            FieldFingerprint("d", STYLE_MODE, PUBLIC_STATIC_FINAL or 0x4000),
        ),
        methods = listOf(
            MethodFingerprint("o", "()Ljava/lang/Integer;", PUBLIC_FINAL),
            MethodFingerprint("p", "()Z", PUBLIC_FINAL),
            MethodFingerprint("l", STYLE_PATH, PUBLIC_STATIC or 0x1000),
        ),
    )
    val styleFactory = ClassFingerprint(
        styleMode.name + "\$a", "java.lang.Object", PUBLIC_STATIC_FINAL,
        methods = listOf(MethodFingerprint("c", "(IZ)$STYLE_MODE", PUBLIC_FINAL)),
    )
    val tabKeys = ClassFingerprint(
        "ha3", "java.lang.Object", PUBLIC_FINAL,
        fields = listOf(FieldFingerprint("a", "Lha3;", PUBLIC_STATIC_FINAL)),
        methods = listOf(MethodFingerprint("a", "()$LIST", PUBLIC_FINAL), MethodFingerprint("b", "()$LIST", PUBLIC_FINAL)),
    )
    val styleMap = ClassFingerprint(
        "fa1", "java.lang.Object", PUBLIC_FINAL,
        methods = listOf(MethodFingerprint("e", "(Ljava/lang/String;)Llb6;", PUBLIC_FINAL)),
    )
    val styleEntry = ClassFingerprint(
        "lb6", "java.lang.Object", PUBLIC_FINAL,
        methods = listOf(MethodFingerprint("i", "()Lyi2;", PUBLIC_FINAL)),
    )
    val styleImage = ClassFingerprint(
        "yi2", "java.lang.Object", PUBLIC_FINAL,
        methods = listOf(MethodFingerprint("i", "()Ljava/lang/String;", PUBLIC_FINAL)),
    )

    val scanThemeAvailability = ClassFingerprint(
        name = dynamicThemeManager.name + "\$ScanThemeAvailability",
        superName = "java.lang.Enum",
        modifiers = PUBLIC_STATIC_FINAL or 0x4000,
        fields = listOf(FieldFingerprint("a", SCAN_AVAILABILITY, PUBLIC_STATIC_FINAL or 0x4000)),
    )

    fun verify(
        fingerprint: ClassFingerprint,
        classLoader: ClassLoader,
        onFailure: (String) -> Unit,
    ): VerifiedClass? {
        val clazz = try {
            loadClassOrNull(fingerprint.name, classLoader = classLoader)
        } catch (cause: Throwable) {
            null
        }
        if (clazz == null) {
            onFailure("${fingerprint.name} 未找到")
            return null
        }
        val result = try {
            fingerprint.verify(clazz)
        } catch (cause: LinkageError) {
            onFailure("${fingerprint.name} 依赖类无法加载: ${cause.message}")
            return null
        } catch (cause: Exception) {
            onFailure("${fingerprint.name} 指纹校验失败: ${cause.message}")
            return null
        }
        return when (result) {
            is ClassVerifyResult.Success -> result.verified
            is ClassVerifyResult.Failure -> {
                onFailure("${fingerprint.name} 指纹不匹配: ${result.reason}")
                null
            }
        }
    }
    /**
     * 框架类只校验目标方法本身，避免不同 Android / AppCompat 版本类结构差异导致误判。
     */
    fun findMethod(
        clazz: Class<*>,
        name: String,
        descriptor: String,
        modifiers: Int,
        onFailure: (String) -> Unit,
    ): Method? {
        val matched = try {
            clazz.declaredMethods.filter {
                it.name == name &&
                    JvmDescriptors.of(it) == descriptor &&
                    (it.modifiers and METHOD_MODIFIER_MASK) == (modifiers and METHOD_MODIFIER_MASK)
            }
        } catch (cause: Throwable) {
            onFailure("${clazz.name}#$name 反射失败: ${cause.message}")
            return null
        }
        if (matched.size != 1) {
            onFailure("${clazz.name}#$name$descriptor 命中 ${matched.size} 个方法（需要恰好 1 个）")
            return null
        }
        return matched.single()
    }
}
