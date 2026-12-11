package com.motionix.studio.engine.rendering

import org.junit.Assert.assertTrue
import org.junit.Test

class RenderCatalogTest {
    @Test
    fun `render catalog exposes non-empty shaders transitions and cinematic looks`() {
        assertTrue(RenderCatalog.effects.size >= 18)
        assertTrue(RenderCatalog.transitions.size >= 15)
        assertTrue(RenderCatalog.cinematicLooks.size >= 10)
        assertTrue(GlShaderLibrary.FRAGMENT_CLIP_PROCESS.contains("sampler3D uLut3D"))
        assertTrue(GlShaderLibrary.FRAGMENT_TRANSITION.contains("uFromTex"))
    }
}
