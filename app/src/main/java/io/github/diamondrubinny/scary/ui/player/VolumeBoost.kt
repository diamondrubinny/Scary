// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.player

import android.media.audiofx.LoudnessEnhancer
import android.util.Log

/**
 * "Louder" (docs/PLAYER_PRO_PLAN.md, item 10): a film mixed quietly, or a TV whose loudest is not loud enough, gets up
 * to [STEPS_MB] more gain, by Android's own loudness enhancer on the player's audio session (it raises the level and
 * keeps peaks from clipping). Audio sent untouched to an amplifier (passthrough of Dolby or DTS) does not go through
 * it; on such a setup it changes nothing.
 */
class VolumeBoost private constructor(private val effect: LoudnessEnhancer) {
    fun release() {
        runCatching { effect.release() }
    }

    companion object {
        /** The steps the button goes through, in millibels (0 is off): +3 dB, +6 dB, +9 dB. */
        val STEPS_MB = intArrayOf(0, 300, 600, 900)

        /** On for [audioSessionId] at [gainMb], or null when off or the TV refuses (no effect, or the session is gone). */
        fun start(audioSessionId: Int, gainMb: Int): VolumeBoost? {
            if (gainMb <= 0 || audioSessionId <= 0) return null
            return try {
                val effect = LoudnessEnhancer(audioSessionId)
                effect.setTargetGain(gainMb)
                effect.enabled = true
                VolumeBoost(effect)
            } catch (e: RuntimeException) {
                Log.w("ScaryPlayer", "Volume boost unavailable: ${e.javaClass.simpleName}")
                null
            }
        }
    }
}
