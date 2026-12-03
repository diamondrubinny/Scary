// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.player

/**
 * "Skip intro", learned from the viewer. SCARY knows no intro times and asks no service for them: when the viewer
 * jumps over the start of an episode (one jump, or several quick ones in a row), that stretch is remembered for the
 * series, and the next episodes offer to skip it. A later skip of the same series replaces it.
 */
object IntroSkip {
    /** The intro of a series: from [startMs] to [endMs] in its episodes. */
    data class Range(val startMs: Long, val endMs: Long) {
        val lengthMs: Long get() = endMs - startMs
    }

    /** A jump counts as skipping the intro only when it starts this early in the episode. */
    const val LATEST_START_MS = 6 * 60_000L

    /** And only when, with the jumps right after it, it skips at least this much, and no more than [LONGEST_MS]. */
    const val SHORTEST_MS = 20_000L
    const val LONGEST_MS = 4 * 60_000L

    /** Jumps this close together (in time on the clock) are one skip: the remote's 10-second jumps, pressed in a row. */
    const val CHAIN_GAP_MS = 5_000L

    /** Where a chained jump may start, around where the last one landed (playback moves on between presses). */
    private const val CHAIN_SLACK_MS = 6_000L

    /** The button shows from a little before the intro, and is gone this close to its end, where skipping saves nothing. */
    private const val SHOW_BEFORE_MS = 2_000L
    private const val HIDE_BEFORE_END_MS = 3_000L

    /** Series remembered, the most recent kept. */
    const val MAX_SERIES = 200

    /**
     * Follows one episode's forward jumps. [jump] returns the intro this file now teaches, or null when the jump
     * teaches nothing (too late in the episode, backwards, too short or too long together).
     */
    class Tracker {
        private var chain: Range? = null
        private var lastAtMs = Long.MIN_VALUE

        fun jump(fromMs: Long, toMs: Long, clockMs: Long): Range? {
            if (toMs <= fromMs) {
                chain = null
                return null
            }
            val previous = chain
            val chained = previous != null && clockMs - lastAtMs <= CHAIN_GAP_MS &&
                fromMs >= previous.endMs - CHAIN_SLACK_MS && fromMs <= previous.endMs + CHAIN_SLACK_MS
            lastAtMs = clockMs
            val range = if (chained) Range(previous!!.startMs, toMs) else if (fromMs <= LATEST_START_MS) Range(fromMs, toMs) else null
            chain = range
            return range?.takeIf { it.lengthMs in SHORTEST_MS..LONGEST_MS }
        }
    }

    /** Whether "Skip intro" shows at [positionMs] of an episode whose series has [range]. */
    fun offers(range: Range?, positionMs: Long): Boolean =
        range != null && positionMs >= range.startMs - SHOW_BEFORE_MS && positionMs < range.endMs - HIDE_BEFORE_END_MS

    /** The series an episode's file belongs to, as intros are kept by; null for a film. */
    fun seriesKey(fileName: String): String? = if (Episodes.numberOf(fileName) == null) null else Episodes.seriesOf(fileName)

    /** Stored as lines of "series<TAB>start<TAB>end"; a line that is not understood is dropped. */
    fun encode(ranges: Map<String, Range>): String =
        ranges.entries.joinToString("\n") { (series, range) -> "${series.replace('\t', ' ').replace('\n', ' ')}\t${range.startMs}\t${range.endMs}" }

    fun decode(text: String?): LinkedHashMap<String, Range> {
        val out = LinkedHashMap<String, Range>()
        text?.lineSequence()?.forEach { line ->
            val parts = line.split('\t')
            if (parts.size != 3 || parts[0].isBlank()) return@forEach
            val start = parts[1].toLongOrNull() ?: return@forEach
            val end = parts[2].toLongOrNull() ?: return@forEach
            if (start < 0 || end - start !in SHORTEST_MS..LONGEST_MS) return@forEach
            out[parts[0]] = Range(start, end)
        }
        while (out.size > MAX_SERIES) out.remove(out.keys.first())
        return out
    }
}
