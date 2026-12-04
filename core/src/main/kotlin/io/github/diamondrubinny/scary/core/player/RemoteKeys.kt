// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.player

/** The remote's number keys in the player (docs/PLAYER_PRO_PLAN.md, item 16). */
object RemoteKeys {
    /** Where number [digit] jumps in a film of [durationMs]: 1 to 9 to 10% to 90% of it, 0 to the start. Null when the length is not known. */
    fun jumpTarget(digit: Int, durationMs: Long): Long? {
        if (digit !in 0..9 || durationMs <= 0) return null
        return durationMs * digit / 10
    }
}
