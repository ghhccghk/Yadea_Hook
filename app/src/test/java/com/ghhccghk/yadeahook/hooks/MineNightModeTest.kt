package com.ghhccghk.yadeahook.hooks

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MineNightModeTest {
    @Test
    fun checksBothContainersAndAllFiveTitlesIndependently() {
        val day = MineTabPalette(0xffffff, 0, 0x8c8c8e)
        val night = MineTabPalette(0x1b1c20, 0xffffff, 0x999999)
        for ((wanted, old) in listOf(day to night, night to day)) {
            assertFalse(wanted.needsBackground(wanted.background, wanted.background))
            assertTrue(wanted.needsBackground(old.background, wanted.background))
            assertTrue(wanted.needsBackground(wanted.background, old.background))
            assertTrue(wanted.needsBackground(null, null))
            repeat(5) { index ->
                val checked = index == 4
                assertFalse(wanted.needsText(checked, if (checked) wanted.selected else wanted.normal))
                assertTrue(wanted.needsText(checked, if (checked) old.selected else old.normal))
            }
        }
    }

    @Test
    fun replacesOnlyAnExactCompleteBundledPair() {
        fun icons(mode: String) = MineTabIcons(List(5) { "$mode-selected-$it" }, List(5) { "$mode-normal-$it" })
        val old = icons("dark")
        val next = icons("light")
        assertEquals(next, old.replacementFor(old.selected, old.normal, next))
        assertNull(old.replacementFor(old.selected, old.normal, old))
        assertNull(old.replacementFor(old.normal, old.selected, next))
        assertNull(old.replacementFor(old.selected, icons("custom").normal, next))
        assertNull(old.replacementFor(old.selected, old.normal, next.copy(selected = next.selected.drop(1))))
        assertNull(old.replacementFor(old.selected, old.normal, next.copy(normal = List(5) { "" })))
        assertNull(old.replacementFor(null, null, next))
    }

    @Test
    fun correctsOnlyTheBuiltInSelectorAndKeepsVehicleMetadata() {
        val stale = """{
            "userApplyThemeVo":{"themeType":3,"status":1,"version":7,"themeImageVos":[]},
            "unifiedThemeAppVO":{"configUrl":null,"themeColor":"#112233"},
            "bikeGameThemeVOList":[{"version":4}]
        }"""
        val light = checkNotNull(MineThemePayload.replaceStaleMode(stale, false))
        val expected = JsonParser.parseString(stale).asJsonObject
        expected.getAsJsonObject("userApplyThemeVo").addProperty("themeType", 0)
        assertEquals(expected, JsonParser.parseString(light))
        assertEquals(JsonParser.parseString(stale), JsonParser.parseString(MineThemePayload.replaceStaleMode(light, true)))
        assertNull(MineThemePayload.replaceStaleMode(stale, true))
        assertNull(MineThemePayload.replaceStaleMode(light, false))
        assertNull(MineThemePayload.replaceStaleMode(stale, null))
    }

    @Test
    fun leavesCustomUnknownOrMalformedThemesUntouched() {
        val rejected = listOf(
            "not a JSON payload",
            "{",
            "[]",
            """{"userApplyThemeVo":{"themeType":1}}""",
            """{"userApplyThemeVo":{"themeType":"3"}}""",
            """{"userApplyThemeVo":{"themeType":3.5}}""",
            """{"userApplyThemeVo":null}""",
            """{"userApplyThemeVo":{"themeType":3,"themeImageVos":[{}]}}""",
            """{"userApplyThemeVo":{"themeType":3,"themeImageVos":{}}}""",
            """{"userApplyThemeVo":{"themeType":3},"unifiedThemeAppVO":{"configUrl":"configured"}}""",
            """{"userApplyThemeVo":{"themeType":3},"unifiedThemeAppVO":{"configUrl":[]}}""",
        )
        for (message in rejected) {
            assertFalse(message, MineThemePayload.isDefaultMessage(message))
            assertNull(message, MineThemePayload.replaceStaleMode(message, false))
        }
    }

    @Test
    fun discardsQueuedRefreshAfterSwitchEvenWhenModeReturnsToSameValue() {
        val stale = MineRefreshRequest(4, false)
        val latest = MineRefreshRequest(6, false)
        assertNull(stale.currentMode(6, false))
        assertEquals(false, latest.currentMode(6, false))
        assertNull(latest.currentMode(6, true))
        assertNull(latest.currentMode(6, null))
        assertEquals(true, MineRefreshRequest(7, true).currentMode(7, true))
    }

    @Test
    fun mainActivityRecreatesOnlyForAPositivelyIdentifiedOtherTab() {
        assertTrue(MainTab.Other.allowsMainRecreation())
        assertFalse(MainTab.Mine.allowsMainRecreation())
        assertFalse(MainTab.Unknown.allowsMainRecreation())
        assertFalse(null.allowsMainRecreation())
    }

    @Test
    fun aFailedFlutterSendDoesNotBlockTabBarAndNeitherPathIsSentTwice() {
        val delivery = MineRefreshDelivery()
        val events = mutableListOf<Pair<MineRefreshPath, MineRefreshOutcome>>()
        var flutter = 0
        var tabBar = 0
        repeat(2) {
            delivery.dispatch({ true }, {
                flutter++
                error("channel closed")
            }, {
                tabBar++
                true
            }) { path, outcome, _ -> events += path to outcome }
        }
        assertEquals(1, flutter)
        assertEquals(1, tabBar)
        assertTrue(delivery.dispatched)
        assertEquals(listOf(
            MineRefreshPath.Flutter to MineRefreshOutcome.Failed,
            MineRefreshPath.TabBar to MineRefreshOutcome.Dispatched,
        ), events)
    }

    @Test
    fun missingTabBarFingerprintDoesNotDisableFlutter() {
        val delivery = MineRefreshDelivery()
        val events = mutableListOf<MineRefreshOutcome>()
        delivery.dispatch({ true }, { true }, null) { _, outcome, _ -> events += outcome }
        assertEquals(listOf(MineRefreshOutcome.Dispatched, MineRefreshOutcome.Skipped), events)
    }

    @Test
    fun checksGenerationAndEnabledAgainBetweenTheTwoPaths() {
        val request = MineRefreshRequest(6, false)
        var activeMode: Boolean? = false
        var tabBarCalled = false
        val delivery = MineRefreshDelivery()
        delivery.dispatch({ request.currentMode(6, activeMode) != null }, {
            activeMode = null
            true
        }, {
            tabBarCalled = true
            true
        }) { _, _, _ -> }
        assertFalse(tabBarCalled)
    }
}
