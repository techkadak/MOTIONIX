package com.motionix.studio.core.common

data class ParsedSubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

object SubtitleCodec {
    private val timeRegex = Regex(
        "^(?:(\\d{1,2}):)?(\\d{2}):(\\d{2})[,.](\\d{3})\\s*-->\\s*(?:(\\d{1,2}):)?(\\d{2}):(\\d{2})[,.](\\d{3})"
    )
    private val htmlTagRegex = Regex("<[^>]+>")

    fun parseSrt(content: String): List<ParsedSubtitleCue> = parseInternal(content, isVtt = false)

    fun parseVtt(content: String): List<ParsedSubtitleCue> = parseInternal(content, isVtt = true)

    fun exportSrt(cues: List<ParsedSubtitleCue>): String {
        val sb = StringBuilder()
        cues.sortedBy { it.startMs }.forEachIndexed { i, cue ->
            sb.append(i + 1).append('\n')
            sb.append(formatTimestamp(cue.startMs, ',')).append(" --> ").append(formatTimestamp(cue.endMs, ',')).append('\n')
            sb.append(cue.text.trim()).append("\n\n")
        }
        return sb.toString()
    }

    fun exportVtt(cues: List<ParsedSubtitleCue>): String {
        val sb = StringBuilder("WEBVTT\n\n")
        cues.sortedBy { it.startMs }.forEach { cue ->
            sb.append(formatTimestamp(cue.startMs, '.')).append(" --> ").append(formatTimestamp(cue.endMs, '.')).append('\n')
            sb.append(cue.text.trim()).append("\n\n")
        }
        return sb.toString()
    }

    private fun parseInternal(raw: String, isVtt: Boolean): List<ParsedSubtitleCue> {
        val cleaned = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
        val blocks = cleaned.split(Regex("\n\\s*\n"))
        val result = mutableListOf<ParsedSubtitleCue>()
        var seq = 1
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            if (isVtt && (lines[0].startsWith("WEBVTT") || lines[0].startsWith("NOTE") || lines[0].startsWith("STYLE"))) {
                continue
            }
            val timeLineIndex = lines.indexOfFirst { timeRegex.containsMatchIn(it.trim()) }
            if (timeLineIndex < 0) continue
            val match = timeRegex.find(lines[timeLineIndex].trim()) ?: continue
            val startMs = extractMs(match, 1)
            val endMs = extractMs(match, 5).coerceAtLeast(startMs + 100L)
            val bodyLines = lines.drop(timeLineIndex + 1)
            if (bodyLines.isEmpty()) continue
            val text = bodyLines.joinToString("\n") { htmlTagRegex.replace(it, "") }.trim()
            if (text.isNotEmpty()) {
                result.add(ParsedSubtitleCue(seq++, startMs, endMs, text))
            }
        }
        return result.sortedBy { it.startMs }
    }

    private fun extractMs(match: MatchResult, groupOffset: Int): Long {
        val h = match.groupValues[groupOffset].toLongOrNull() ?: 0L
        val m = match.groupValues[groupOffset + 1].toLongOrNull() ?: 0L
        val s = match.groupValues[groupOffset + 2].toLongOrNull() ?: 0L
        val ms = match.groupValues[groupOffset + 3].toLongOrNull() ?: 0L
        return ((h * 3600L + m * 60L + s) * 1000L) + ms
    }

    private fun formatTimestamp(totalMs: Long, millisSep: Char): String {
        val safe = totalMs.coerceAtLeast(0L)
        val ms = safe % 1000L
        val totalSec = safe / 1000L
        val s = totalSec % 60L
        val m = (totalSec / 60L) % 60L
        val h = totalSec / 3600L
        return "%02d:%02d:%02d%c%03d".format(h, m, s, millisSep, ms)
    }
}
