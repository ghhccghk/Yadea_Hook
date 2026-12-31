package com.ghhccghk.yadeahook.settings

/**
 * 自定义皮肤设置快照。token 为小写 SHA-256 十六进制，空串表示该槽位为空。
 *
 * 一个槽位只有在 token 与 URI 同时有效时才视为可用，避免远程同步出现半写状态时
 * 把宿主封面替换成无法读取的资源。
 */
data class SkinSettings(
    val enabled: Boolean = false,
    val lightToken: String = "",
    val darkToken: String = "",
    val lightUri: String = "",
    val darkUri: String = "",
    val dynamicImages: Boolean = false,
) {
    val lightTokenNormalized: String get() = normalizeToken(lightToken)
    val darkTokenNormalized: String get() = normalizeToken(darkToken)
    val lightUriNormalized: String get() = normalizeUri(lightUri)
    val darkUriNormalized: String get() = normalizeUri(darkUri)

    val hasLightSkin: Boolean
        get() = lightTokenNormalized.isNotEmpty() && lightUriNormalized.endsWith("/" + lightTokenNormalized)

    val hasDarkSkin: Boolean
        get() = darkTokenNormalized.isNotEmpty() && darkUriNormalized.endsWith("/" + darkTokenNormalized)

    val hasAnySkin: Boolean
        get() = hasLightSkin || hasDarkSkin

    fun normalized(): SkinSettings = copy(
        lightToken = lightTokenNormalized,
        darkToken = darkTokenNormalized,
        lightUri = lightUriNormalized,
        darkUri = darkUriNormalized,
    )

    /**
     * 根据当前颜色模式选择实际使用的槽位。
     *
     * - 总开关关闭：不使用自定义皮肤。
     * - 双槽位均有效：浅色取浅色槽，深色取深色槽。
     * - 仅一个槽位有效：浅色和深色都复用该槽位。
     * - token 或 URI 任一无效：该槽位视为无效。
     */
    fun selectedSlot(isNight: Boolean): SkinSlot? {
        if (!enabled) return null
        val light = if (hasLightSkin) {
            SkinSlot(lightTokenNormalized, lightUriNormalized)
        } else {
            null
        }
        val dark = if (hasDarkSkin) {
            SkinSlot(darkTokenNormalized, darkUriNormalized)
        } else {
            null
        }
        if (light == null && dark == null) return null
        return if (isNight) dark ?: light else light ?: dark
    }

    companion object {
        private val TOKEN_REGEX = Regex("^[0-9a-f]{64}$")
        private val URI_SCHEME_REGEX = Regex("^xposed://com\\.ghhccghk\\.yadeahook/skins/[0-9a-f]{64}$")

        fun normalizeToken(raw: String): String {
            val value = raw.trim().lowercase()
            return if (TOKEN_REGEX.matches(value)) value else ""
        }

        /** URI 标识 libxposed 模块共享文件，不接收外部文件路径。 */
        fun normalizeUri(raw: String): String {
            val value = raw.trim()
            if (value.isEmpty() || value.any { it.isWhitespace() }) return ""
            return if (URI_SCHEME_REGEX.matches(value)) value else ""
        }
    }
}

/** 一个通过 token + URI 完整性校验的自定义皮肤槽位。 */
data class SkinSlot(
    val token: String,
    val uri: String,
)
