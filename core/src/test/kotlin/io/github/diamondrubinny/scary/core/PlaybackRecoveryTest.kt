// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.player.PlaybackRecovery
import io.github.diamondrubinny.scary.core.player.PlaybackRecovery.Action
import io.github.diamondrubinny.scary.core.player.PlaybackRecovery.Kind
import io.github.diamondrubinny.scary.core.player.PlaybackRecovery.Reason
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackRecoveryTest {
    @Test
    fun `failures are told apart by Media3's code and the server's answer`() {
        assertEquals(Kind.NETWORK, PlaybackRecovery.kindOf(2001, null)) // connection failed
        assertEquals(Kind.NETWORK, PlaybackRecovery.kindOf(2002, null)) // connection timeout
        assertEquals(Kind.NETWORK, PlaybackRecovery.kindOf(2004, 503)) // the server had a bad moment
        assertEquals(Kind.NETWORK, PlaybackRecovery.kindOf(1003, null))
        for (status in listOf(401, 403, 404, 410)) assertEquals("$status", Kind.LINK, PlaybackRecovery.kindOf(2004, status))
        assertEquals(Kind.FORMAT, PlaybackRecovery.kindOf(4001, null)) // decoder could not start
        assertEquals(Kind.FORMAT, PlaybackRecovery.kindOf(4005, null)) // format unsupported
        assertEquals(Kind.FORMAT, PlaybackRecovery.kindOf(3003, null))
        assertEquals(Kind.FORMAT, PlaybackRecovery.kindOf(5001, null)) // audio track could not start
        assertEquals(Kind.OTHER, PlaybackRecovery.kindOf(3001, null)) // broken container: maybe cut short, tried again first
        assertEquals(Kind.OTHER, PlaybackRecovery.kindOf(1000, null))
    }

    @Test
    fun `a dropped network plays on after growing pauses, asks for a fresh link half way, then gives up`() {
        val steps = (0 until 6).map { PlaybackRecovery.next(Kind.NETWORK, it, canConvert = true, canRefresh = true) }
        assertEquals(Action.Retry(1_000, 1), steps[0])
        assertEquals(Action.Retry(2_000, 2), steps[1])
        assertEquals(Action.FreshLink(3), steps[2])
        assertEquals(Action.Retry(8_000, 4), steps[3])
        assertEquals(Action.Retry(15_000, 5), steps[4])
        assertEquals(Action.GiveUp(Reason.NETWORK), steps[5])
        // Never the converted stream for the network: it would not help, and Real-Debrid's is lower quality.
        assertEquals(Action.Retry(4_000, 3), PlaybackRecovery.next(Kind.NETWORK, 2, canConvert = true, canRefresh = false))
    }

    @Test
    fun `an expired link gets a fresh one, and without a way to one is tried twice`() {
        assertEquals(Action.FreshLink(1), PlaybackRecovery.next(Kind.LINK, 0, canConvert = true, canRefresh = true))
        assertEquals(Action.GiveUp(Reason.LINK), PlaybackRecovery.next(Kind.LINK, PlaybackRecovery.MAX_ATTEMPTS, canConvert = true, canRefresh = true))
        assertEquals(Action.Retry(1_000, 1), PlaybackRecovery.next(Kind.LINK, 0, canConvert = false, canRefresh = false))
        assertEquals(Action.Retry(2_000, 2), PlaybackRecovery.next(Kind.LINK, 1, canConvert = false, canRefresh = false))
        assertEquals(Action.GiveUp(Reason.LINK), PlaybackRecovery.next(Kind.LINK, 2, canConvert = false, canRefresh = false))
    }

    @Test
    fun `a file the TV cannot decode goes to the converted stream once, and TorBox says so at once`() {
        assertEquals(Action.Converted, PlaybackRecovery.next(Kind.FORMAT, 0, canConvert = true, canRefresh = true))
        assertEquals(Action.GiveUp(Reason.FORMAT), PlaybackRecovery.next(Kind.FORMAT, 0, canConvert = false, canRefresh = true))
        assertEquals(Action.Retry(1_000, 1), PlaybackRecovery.next(Kind.OTHER, 0, canConvert = true, canRefresh = true))
        assertEquals(Action.Converted, PlaybackRecovery.next(Kind.OTHER, 1, canConvert = true, canRefresh = true))
        assertEquals(Action.GiveUp(Reason.OTHER), PlaybackRecovery.next(Kind.OTHER, 1, canConvert = false, canRefresh = true))
    }

    @Test
    fun `a minute of good playing starts the count again`() {
        assertEquals(3, PlaybackRecovery.attemptsAfterCalm(3, 59_999))
        assertEquals(0, PlaybackRecovery.attemptsAfterCalm(3, 60_000))
    }
}
