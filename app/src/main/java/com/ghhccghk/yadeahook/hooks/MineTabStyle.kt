package com.ghhccghk.yadeahook.hooks

/** Same ordering as ja3.b(mode) -> MainActivity.applyLoveCarBottomTabTheme(). */
internal data class MineTabIcons(val selected: List<String>, val normal: List<String>) {
    fun replacementFor(checked: Any?, unchecked: Any?, desired: MineTabIcons): MineTabIcons? {
        // Never replace a custom URL list or a partial theme delivered while switching vehicles.
        if (checked != selected || unchecked != normal || this == desired) return null
        return desired.takeIf {
            listOf(selected, normal, it.selected, it.normal).all { urls ->
                urls.size == 5 && urls.all(String::isNotBlank)
            }
        }
    }
}

/**
 * The host binds the default vehicle's bundled day/night assets at Activity creation.
 * Resolve the other half of that pair without calling V()/l() (which persist the mode).
 * Scan and unified styles have no built-in pair and must not enter this path.
 */
internal class MineTabStyle private constructor(
    manager: VerifiedClass,
    mode: VerifiedClass,
    factory: VerifiedClass,
    keys: VerifiedClass,
    map: VerifiedClass,
    entry: VerifiedClass,
    image: VerifiedClass,
) {
    private val instance = manager.field("a", JvmDescriptors.of(manager.clazz))
    private val current = manager.method("v", "()" + AppearanceTargets.STYLE_MODE)
    private val ready = manager.method("E", "()Z")
    private val loadAsset = manager.method("L", "(Ljava/lang/String;)Lfa1;")
    private val plain = mode.field("d", AppearanceTargets.STYLE_MODE)
    private val bundled = mode.method("p", "()Z")
    private val colorType = mode.method("o", "()Ljava/lang/Integer;")
    private val assetPath = mode.method("l", AppearanceTargets.STYLE_PATH)
    private val companion = mode.field("a", AppearanceTargets.MODE_FACTORY)
    private val resolve = factory.method("c", "(IZ)" + AppearanceTargets.STYLE_MODE)
    private val keyOwner = keys.field("a", "Lha3;")
    private val normal = keys.method("a", "()Ljava/util/List;")
    private val selected = keys.method("b", "()Ljava/util/List;")
    private val lookup = map.method("e", "(Ljava/lang/String;)Llb6;")
    private val getImage = entry.method("i", "()Lyi2;")
    private val url = image.method("i", "()Ljava/lang/String;")
    // The six packaged variants are immutable. Called only on the UI thread.
    private val byStyle = mutableMapOf<Any, MineTabIcons>()

    fun supportsDefault(): Boolean {
        val host = instance.get(null) ?: return false
        val style = current.invoke(host) ?: return false
        return style === plain.get(null) || (bundled.invoke(style) == true && ready.invoke(host) == true)
    }

    fun replacement(night: Boolean, checked: Any?, unchecked: Any?): MineTabIcons? {
        val host = instance.get(null) ?: return null
        val style = current.invoke(host) ?: return null
        val type = colorType.invoke(style) as? Int ?: return null
        val target = resolve.invoke(companion.get(null), type, night) ?: return null
        if (target === style || resolve.invoke(companion.get(null), type, !night) !== style) return null
        val old = icons(host, style) ?: return null
        val desired = icons(host, target) ?: return null
        return old.replacementFor(checked, unchecked, desired)
    }

    private fun icons(host: Any, style: Any): MineTabIcons? {
        byStyle[style]?.let { return it }
        val path = assetPath.invoke(null, style, null, 1, null) as? String ?: return null
        val assets = loadAsset.invoke(host, path) ?: return null
        val owner = keyOwner.get(null) ?: return null
        fun read(keys: Any?): List<String> = (keys as? List<*>)?.map { key ->
            val item = lookup.invoke(assets, key)
            val source = item?.let { getImage.invoke(it) }
            (source?.let { url.invoke(it) } as? String).orEmpty()
        }.orEmpty()
        return MineTabIcons(read(selected.invoke(owner)), read(normal.invoke(owner))).also { byStyle[style] = it }
    }

    companion object {
        fun verify(check: (ClassFingerprint) -> VerifiedClass?): MineTabStyle? {
            return MineTabStyle(
                check(AppearanceTargets.tabStyles) ?: return null,
                check(AppearanceTargets.styleMode) ?: return null,
                check(AppearanceTargets.styleFactory) ?: return null,
                check(AppearanceTargets.tabKeys) ?: return null,
                check(AppearanceTargets.styleMap) ?: return null,
                check(AppearanceTargets.styleEntry) ?: return null,
                check(AppearanceTargets.styleImage) ?: return null,
            )
        }
    }
}
