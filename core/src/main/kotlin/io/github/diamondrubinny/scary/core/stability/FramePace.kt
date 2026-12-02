// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.stability

/**
 * Whether this TV draws SCARY's moving background fast enough. The background steps every [stepMs]; on a TV that
 * needs longer than that to draw one frame, every step starts the next frame before the last is done, the drawing
 * never stops, and the whole TV slows down, its remote too (the owner's TV, 2 Dec 2026: frames of 150 to 350 ms, the
 * drawing thread at 100% for minutes). From the intervals the background's clock actually got, [tooSlow] says when to
 * hold the background still: once the middle of the last [WINDOW] intervals is over [SLOW_FACTOR] steps.
 */
class FramePace(private val stepMs: Long) {
    private val intervals = ArrayDeque<Long>()

    /** One interval between two steps of the clock, in milliseconds. A pause longer than [MAX_GAP_MS] is not drawing. */
    fun add(intervalMs: Long) {
        if (intervalMs !in 0..MAX_GAP_MS) return
        intervals.addLast(intervalMs)
        while (intervals.size > WINDOW) intervals.removeFirst()
    }

    /** The middle of the intervals seen, or null before there are enough to judge. */
    fun medianMs(): Long? = if (intervals.size < WINDOW) null else intervals.sorted()[intervals.size / 2]

    val tooSlow: Boolean get() = (medianMs() ?: 0) > stepMs * SLOW_FACTOR

    companion object {
        /** About two seconds of a background stepping twelve times a second. */
        const val WINDOW = 24
        const val SLOW_FACTOR = 2.5
        const val MAX_GAP_MS = 2_000L
    }
}
