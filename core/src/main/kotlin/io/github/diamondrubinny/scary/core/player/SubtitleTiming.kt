// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.player

import java.util.Locale

/**
 * When subtitles show (docs/PLAYER_PRO_PLAN.md, section C). The player could only hold subtitles back ("later"), by
 * waiting with each line. Subtitles that come too late need the opposite, and a line cannot be shown before the film
 * hands it over; so for subtitle files (from the torrent or found online) the times in the file itself are moved
 * earlier ([shift]). Subtitles inside the video file cannot be moved earlier this way.
 */
object SubtitleTiming {
    const val STEP_MS = 500L
    const val MAX_LATER_MS = 5_000L
    const val MAX_EARLIER_MS = 5_000L

    /** The "Later" button: half a second more, and from the most back to none. */
    fun later(delayMs: Long): Long = if (delayMs >= MAX_LATER_MS) 0L else (delayMs + STEP_MS).coerceAtLeast(STEP_MS)

    /** The "Earlier" button: half a second earlier, and from the most back to none. */
    fun earlier(delayMs: Long): Long = if (delayMs <= -MAX_EARLIER_MS) 0L else (delayMs - STEP_MS).coerceAtMost(-STEP_MS)

    /** A remembered delay, kept within what the buttons reach (an older or a damaged value). */
    fun clamp(delayMs: Long): Long = delayMs.coerceIn(-MAX_EARLIER_MS, MAX_LATER_MS)

    // SubRip "00:01:02,345", WebVTT "00:01:02.345" or "01:02.345": hours optional in WebVTT.
    private val CUE_TIME = Regex("(?:(\\d{1,3}):)?(\\d{2}):(\\d{2})([.,])(\\d{3})")
    // ASS/SSA "0:01:02.34" (centiseconds), in the Start and End fields of a Dialogue line.
    private val ASS_DIALOGUE = Regex("^(Dialogue:[^,]*,)(\\d+:\\d{2}:\\d{2}\\.\\d{2}),(\\d+:\\d{2}:\\d{2}\\.\\d{2}),")
    private val ASS_TIME = Regex("(\\d+):(\\d{2}):(\\d{2})\\.(\\d{2})")

    /**
     * [text] (a subtitle file of [mimeType], as [SubtitleFiles.FORMATS] names them) with every line [offsetMs] later
     * (earlier when negative). A time before the film's start becomes 0, so the first lines are not lost: they show
     * at the start, briefly. Anything that is not a time stays as it is. Unknown formats come back unchanged.
     */
    fun shift(text: String, mimeType: String?, offsetMs: Long): String {
        if (offsetMs == 0L) return text
        return when (mimeType) {
            "application/x-subrip", "text/vtt" -> text.split('\n').joinToString("\n") { line ->
                if (!line.contains("-->")) line else shiftCueLine(line, offsetMs)
            }
            "text/x-ssa" -> text.split('\n').joinToString("\n") { line ->
                val m = ASS_DIALOGUE.find(line) ?: return@joinToString line
                m.groupValues[1] + assTime(m.groupValues[2], offsetMs) + "," + assTime(m.groupValues[3], offsetMs) + "," + line.substring(m.range.last + 1)
            }
            else -> text
        }
    }

    /** "00:01:02,345 --> 00:01:04,000 position:50%": the two times moved, the rest (WebVTT cue settings) kept. */
    private fun shiftCueLine(line: String, offsetMs: Long): String {
        val arrow = line.indexOf("-->")
        val start = CUE_TIME.find(line.substring(0, arrow)) ?: return line
        val end = CUE_TIME.find(line, arrow) ?: return line
        return line.substring(0, start.range.first) + cueTime(start, offsetMs) +
            line.substring(start.range.last + 1, end.range.first) + cueTime(end, offsetMs) +
            line.substring(end.range.last + 1)
    }

    private fun cueTime(m: MatchResult, offsetMs: Long): String {
        val (h, mi, sec, sep, ms) = m.destructured
        val total = ((h.toLongOrNull() ?: 0L) * 3_600_000 + mi.toLong() * 60_000 + sec.toLong() * 1_000 + ms.toLong() + offsetMs).coerceAtLeast(0)
        val hours = total / 3_600_000
        val rest = "%02d:%02d%s%03d".format(Locale.ROOT, total / 60_000 % 60, total / 1_000 % 60, sep, total % 1_000)
        // WebVTT may leave the hours out; they come back when the time needs them.
        return if (h.isNotEmpty() || hours > 0) "%02d:%s".format(Locale.ROOT, hours, rest) else rest
    }

    private fun assTime(value: String, offsetMs: Long): String {
        val (h, mi, s, cs) = ASS_TIME.matchEntire(value)?.destructured ?: return value
        val total = (h.toLong() * 3_600_000 + mi.toLong() * 60_000 + s.toLong() * 1_000 + cs.toLong() * 10 + offsetMs).coerceAtLeast(0)
        return "%d:%02d:%02d.%02d".format(Locale.ROOT, total / 3_600_000, total / 60_000 % 60, total / 1_000 % 60, total % 1_000 / 10)
    }
}
