package com.ghhccghk.yadeahook.hooks

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.widget.TextView
import java.util.WeakHashMap

internal data class MineTabPalette(val background: Int, val selected: Int, val normal: Int) {
    fun needsBackground(outer: Int?, inner: Int?) = outer != background || inner != background
    fun needsText(checked: Boolean, actual: Int) = actual != (if (checked) selected else normal)
}

/** Only touches the two native backgrounds and the five verified TabNormalItem instances. */
internal class MineTabBar(bottom: VerifiedClass, private val item: VerifiedClass) {
    private val container = bottom.readableField("tab_bar_container", "Landroid/view/View;")
    private val navigation = bottom.readableField("bottom_view", "Lcom/yadea/smartmoto/bottomtab/PageNavigationView;")
    private val dynamicBackground = bottom.readableField("dynamicTabContainerBg", "Ljava/lang/String;")
    private val list = bottom.readableField("list", "Ljava/util/List;")
    private val applyBackground = bottom.method("applyTabContainerBackground", "(Ljava/lang/String;)V")
    private val title = item.readableField("mTitle", "Landroid/widget/TextView;")
    private val checked = item.readableField("mChecked", "Z")
    private val checkedUrl = item.readableField("mCheckUrl", "Ljava/lang/String;")
    private val tabId = item.method("getTabId", "()I")
    private val setNormal = item.method("setTextDefaultColor", "(I)V")
    private val setSelected = item.method("setTextCheckedColor", "(I)V")
    private val setDrawable = item.method("setSelectedDrawable", "(Landroid/graphics/drawable/Drawable;)V")
    private val drawableMode = WeakHashMap<View, Boolean>()
    private val ids = listOf("tab_find", "tab_mall", "tab_vehicle", "tab_service", "tab_mine")
    private val icons = listOf("discover", "mall", "car", "service", "mine")

    private fun background(view: View?) = (view?.background as? ColorDrawable)?.color

    fun describe(tabs: View): String {
        fun bg(view: Any?) = background(view as? View)?.let { "#" + it.toUInt().toString(16).padStart(8, '0') } ?: "unknown"
        val dynamic = !(dynamicBackground.get(tabs) as? String).isNullOrBlank()
        return "dynamic=$dynamic container=${bg(container.get(tabs))} items=${bg(navigation.get(tabs))}"
    }

    fun repair(tabs: View, context: Context, night: Boolean): String? {
        val outer = container.get(tabs) as? View ?: return null
        val inner = navigation.get(tabs) as? View ?: return null
        val items = list.get(tabs) as? List<*> ?: return null
        if (items.size != ids.size) return null
        fun resource(name: String, type: String) = context.resources.getIdentifier(name, type, context.packageName)
        val titles = items.mapIndexed { index, tab ->
            if (!item.clazz.isInstance(tab) || checked.getBoolean(tab) != (index == ids.lastIndex)) return null
            val id = resource(ids[index], "id")
            if (id == 0 || tabId.invoke(tab) != id) return null
            title.get(tab) as? TextView ?: return null
        }
        fun color(name: String) = context.getColor(resource(name, "color"))
        val palette = MineTabPalette(color("color_white_1B1C20"), color("color_txt_Level1"), color("color_location"))
        val wrongBackground = palette.needsBackground(background(outer), background(inner))
        if (wrongBackground) {
            // Clear only this View's stale override so adaptTabBackground() cannot replay it.
            applyBackground.invoke(tabs, "")
            for (view in listOf(outer, inner)) {
                if (background(view) != palette.background) view.setBackgroundColor(palette.background)
            }
        }
        var corrections = 0
        items.forEachIndexed { index, tab ->
            if (palette.needsText(checked.getBoolean(tab), titles[index].currentTextColor)) {
                setNormal.invoke(tab, palette.normal)
                setSelected.invoke(tab, palette.selected)
                corrections++
            }
            // Only the checked mipmaps have night variants. Never replace a URL or PAG icon.
            val view = tab as View
            if (drawableMode[view] != night && (checkedUrl.get(tab) as? String)?.isEmpty() == true) {
                val id = resource("ic_main_bottom_view_${icons[index]}_light", "mipmap")
                if (id != 0) context.getDrawable(id)?.let {
                    setDrawable.invoke(tab, it)
                    drawableMode[view] = night
                }
            }
        }
        if (!wrongBackground && corrections == 0) return null
        return "backgroundFixed=$wrongBackground textFixed=$corrections colors=" +
            titles.joinToString(",") { it.currentTextColor.toUInt().toString(16) }
    }
}
