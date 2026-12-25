package com.ghhccghk.yadeahook.hooks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MallProfileUiHookTest {
    @Test
    fun logsOnlyTheRoutePath() {
        assertEquals("profile/edit", flutterRoutePath("profile/edit"))
        assertEquals("/profile/edit", flutterRoutePath("/profile/edit?parameter=example#section"))
        assertEquals("/profile/edit", flutterRoutePath("/profile/edit#section?parameter=example"))
        assertEquals("/profile/edit", flutterRoutePath("app://user@example.test/profile/edit"))
    }

    @Test
    fun omitsRoutesWithoutAValidPath() {
        assertNull(flutterRoutePath(null))
        assertNull(flutterRoutePath("?parameter=example"))
        assertNull(flutterRoutePath("app://example.test#section"))
        assertNull(flutterRoutePath("opaque:example"))
        assertNull(flutterRoutePath("/profile/edit\nforged event"))
    }
}
