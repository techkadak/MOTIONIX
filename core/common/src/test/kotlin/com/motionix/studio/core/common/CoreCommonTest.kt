package com.motionix.studio.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.StringReader

class CoreCommonTest {
    @Test
    fun `formatDuration formats seconds centis and frame timecodes`() {
        assertEquals("01:25.50", TimeFormatters.formatDuration(85_500_000L, showFrames = false))
        assertEquals("00:02:15", TimeFormatters.formatDuration(2_500_000L, showFrames = true, fps = 30.0))
        assertEquals("01:00:00.00", TimeFormatters.formatDuration(3_600_000_000L))
    }

    @Test
    fun `snapToFrameGrid aligns timestamps cleanly`() {
        val snapped = TimeFormatters.snapToFrameGrid(1_000_000L, 30.0)
        assertEquals(1_000_000L, snapped)
        val frame30 = TimeFormatters.frameIndexToUs(15L, 30.0)
        assertEquals(500_000L, frame30)
    }

    @Test
    fun `zipSlip validation allows clean paths and blocks traversal`() {
        val root = File("/tmp/motionix_test_root")
        val safe = SecurityValidators.validateZipEntryPath(root, "luts/cinema.cube")
        assertTrue(safe.path.endsWith("luts/cinema.cube"))

        var blocked = false
        try {
            SecurityValidators.validateZipEntryPath(root, "../../etc/passwd")
        } catch (_: SecurityException) {
            blocked = true
        }
        assertTrue(blocked)
    }

    @Test
    fun `redactSensitiveText scrubs tokens and content uris`() {
        val log = "token=secret123 path=/storage/emulated/0/DCIM/vid.mp4 uri=content://media/external/video/1"
        val redacted = SecurityValidators.redactSensitiveText(log)
        assertFalse(redacted.contains("secret123"))
        assertFalse(redacted.contains("/storage/emulated/0"))
        assertFalse(redacted.contains("content://media"))
    }

    @Test
    fun `cubeLutParser validates valid 2x2x2 LUT and rejects oversized LUT`() {
        val validCube = """
            TITLE "Identity2"
            LUT_3D_SIZE 2
            0.0 0.0 0.0
            1.0 0.0 0.0
            0.0 1.0 0.0
            1.0 1.0 0.0
            0.0 0.0 1.0
            1.0 0.0 1.0
            0.0 1.0 1.0
            1.0 1.0 1.0
        """.trimIndent()
        val ok = CubeLutParser.parse(StringReader(validCube))
        assertTrue(ok is AppResult.Success)
        val lut = (ok as AppResult.Success).data
        assertEquals(2, lut.dimension)
        assertEquals(24, lut.rgbData.size)

        val huge = "LUT_3D_SIZE 128\n"
        val fail = CubeLutParser.parse(StringReader(huge))
        assertTrue(fail is AppResult.Error)
    }

    @Test
    fun `subtitleCodec roundtrips SRT and VTT safely`() {
        val cues = listOf(
            ParsedSubtitleCue(1, 500L, 2500L, "Hello MOTIONIX"),
            ParsedSubtitleCue(2, 3000L, 5200L, "Namaste Rohit Saini")
        )
        val srt = SubtitleCodec.exportSrt(cues)
        val parsedSrt = SubtitleCodec.parseSrt(srt)
        assertEquals(2, parsedSrt.size)
        assertEquals("Hello MOTIONIX", parsedSrt[0].text)

        val vtt = SubtitleCodec.exportVtt(cues)
        val parsedVtt = SubtitleCodec.parseVtt(vtt)
        assertEquals(2, parsedVtt.size)
        assertEquals(3000L, parsedVtt[1].startMs)
    }
}
