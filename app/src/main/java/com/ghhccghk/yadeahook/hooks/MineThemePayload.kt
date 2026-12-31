package com.ghhccghk.yadeahook.hooks

import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser

/** Only the two built-in theme selectors belong to system night mode. */
internal object MineThemePayload {
    fun isDefault(type: Int) = type == 0 || type == 3

    fun replaceStaleMode(message: String, night: Boolean?): String? {
        if (night == null) return null
        val root = try {
            JsonParser.parseString(message) as? JsonObject
        } catch (_: JsonParseException) {
            null
        } ?: return null
        val applied = defaultTheme(root) ?: return null
        val desired = if (night) 3 else 0
        if (applied.get("themeType").asInt == desired) return null
        applied.addProperty("themeType", desired)
        return root.toString()
    }

    fun isDefaultMessage(message: String): Boolean = try {
        (JsonParser.parseString(message) as? JsonObject)?.let(::defaultTheme) != null
    } catch (_: JsonParseException) {
        false
    }

    private fun defaultTheme(root: JsonObject): JsonObject? {
        val applied = root.get("userApplyThemeVo") as? JsonObject ?: return null
        val selector = applied.get("themeType")?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive
            ?.takeIf { it.isNumber }?.asString?.toIntOrNull() ?: return null
        if (!isDefault(selector)) return null
        val unified = root.get("unifiedThemeAppVO")
        if (unified != null && !unified.isJsonNull) {
            val configUrl = (unified as? JsonObject ?: return null).get("configUrl")
            if (configUrl != null && !configUrl.isJsonNull &&
                (!configUrl.isJsonPrimitive || !configUrl.asJsonPrimitive.isString || configUrl.asString.isNotBlank())
            ) return null
        }
        val images = applied.get("themeImageVos")
        if (images != null && !images.isJsonNull && (!images.isJsonArray || !images.asJsonArray.isEmpty)) return null
        return applied
    }
}
