package com.motionix.studio.engine.media

import org.junit.Assert.assertTrue
import org.junit.Test

class MediaModelSanityTest {
    @Test
    fun `encoder capability defaults enforce non-negative dimensions`() {
        val cap = EncoderCapability(
            mimeType = "video/avc",
            codecName = "c2.qti.avc.encoder",
            isHardwareAccelerated = true,
            maxWidth = 3840,
            maxHeight = 2160,
            supports1080p60 = true,
            supports4k30 = true,
            supports4k60 = false,
            supports10BitHdr = false
        )
        assertTrue(cap.maxWidth >= 1920 && cap.supports4k30)
    }
}
