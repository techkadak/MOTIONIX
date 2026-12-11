package com.motionix.studio.core.designsystem

import com.motionix.studio.core.storage.MotionixThemeId
import com.motionix.studio.core.storage.NavBarStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCatalogTest {
    @Test
    fun `all 15 full UI themes define valid specs and font assets`() {
        assertEquals(15, MotionixThemeId.entries.size)
        assertTrue(MotionixThemeId.entries.any { it == MotionixThemeId.CYBERPUNK_NEON })
        MotionixThemeId.entries.forEach { theme ->
            val spec = MotionixThemeCatalog.specFor(theme)
            assertTrue(theme.fontAsset.endsWith(".ttf"))
            assertTrue(spec.cardRadius.value >= 0f)
        }
        assertEquals(5, NavBarStyle.entries.size)
    }
}
