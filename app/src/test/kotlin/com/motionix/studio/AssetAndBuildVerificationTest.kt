package com.motionix.studio

import com.motionix.studio.core.projectmodel.TemplateSchema
import com.motionix.studio.engine.rendering.RenderCatalog
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AssetAndBuildVerificationTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `all bundled creative templates parse cleanly and match valid effects`() {
        val tplDir = File("src/main/assets/templates")
        val files = tplDir.listFiles()?.filter { it.extension == "json" }.orEmpty()
        assertEquals(6, files.size)
        val validFxIds = RenderCatalog.effects.map { it.id }.toSet()
        files.forEach { f ->
            val tpl = json.decodeFromString<TemplateSchema>(f.readText())
            assertTrue(tpl.slots.isNotEmpty())
            tpl.project.tracks.flatMap { it.clips }.flatMap { it.effects }.forEach { fx ->
                assertTrue("Unknown effect ${fx.effectId} in ${f.name}", fx.effectId in validFxIds)
            }
        }
    }

    @Test
    fun `bundled fonts luts and sfx directories contain expected asset counts`() {
        val fonts = File("src/main/assets/fonts").listFiles()?.count { it.extension == "ttf" } ?: 0
        val luts = File("src/main/assets/luts").listFiles()?.count { it.extension == "cube" } ?: 0
        val sfx = File("src/main/assets/sfx").listFiles()?.count { it.extension == "wav" } ?: 0
        assertTrue("Expected >= 15 bundled SIL OFL fonts, found $fonts", fonts >= 15)
        assertEquals(12, luts)
        assertEquals(10, sfx)
    }
}
