package com.motionix.studio.core.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionComparatorTest {
    @Test
    fun `detects newer semantic and versionCode updates accurately`() {
        assertTrue(UpdateVersionComparator.isRemoteNewer("1.0.0", 10000, "1.0.1", 10001))
        assertTrue(UpdateVersionComparator.isRemoteNewer("1.2.2", 0, "v1.2.10", 0))
        assertFalse(UpdateVersionComparator.isRemoteNewer("1.2.0", 10200, "1.2.0", 10200))
        assertFalse(UpdateVersionComparator.isRemoteNewer("2.0.0", 20000, "1.9.9", 10909))
    }

    @Test
    fun `extracts clean whats new bullets from markdown release body`() {
        val body = """
            ## What's New
            - Added Cyberpunk 2099 full UI theme
            * Added 4K HEVC hardware export toggle
            • Fixed timeline ripple delete audio sync
        """.trimIndent()
        val bullets = UpdateVersionComparator.extractWhatsNewBullets(body, emptyList())
        assertEquals(3, bullets.size)
        assertEquals("Added Cyberpunk 2099 full UI theme", bullets[0])
        assertEquals("Added 4K HEVC hardware export toggle", bullets[1])
        assertEquals("Fixed timeline ripple delete audio sync", bullets[2])
    }
}
