// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.player

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * "Match refresh rate" (docs/PLAYER_PRO_PLAN.md, item 8): a film shot at 24 frames a second judders on a TV running at
 * 60 Hz (each frame held for 2, then 3, refreshes). Media3 only asks for a rate change when it is seamless, which most
 * TVs never offer; Android lets an app ask for one of the display's own modes instead. This picks that mode: the same
 * resolution as now, at a rate that is a whole multiple of the film's (24 → 24 or 48 Hz, 25 → 50 Hz, 23.976 → 23.976
 * Hz). Null when no mode fits or the current one already does.
 */
object FrameRateMatch {
    data class Mode(val id: Int, val width: Int, val height: Int, val refreshRate: Float)

    /** How close a rate must come to a whole multiple of the film's, as a share of it (0.05%: 23.976 is not 24, 59.94 is not 60). */
    private const val TOLERANCE = 0.0005f

    fun pick(frameRate: Float, modes: List<Mode>, current: Mode): Int? {
        if (frameRate !in 10f..120f) return null
        if (multiple(current.refreshRate, frameRate) != null) return null
        return modes.asSequence()
            .filter { it.width == current.width && it.height == current.height && it.id != current.id }
            .mapNotNull { mode -> multiple(mode.refreshRate, frameRate)?.let { mode to it } }
            // The smallest multiple is the film's own rate; ties go to the higher rate (smoother menus).
            .sortedWith(compareBy<Pair<Mode, Int>>({ it.second }, { -it.first.refreshRate }))
            .firstOrNull()?.first?.id
    }

    /** The whole number of refreshes per frame when [refresh] is a multiple of [frameRate], else null. */
    private fun multiple(refresh: Float, frameRate: Float): Int? {
        val n = (refresh / frameRate).roundToInt()
        if (n < 1 || n > 5) return null
        return if (abs(refresh - frameRate * n) <= frameRate * n * TOLERANCE) n else null
    }
}
