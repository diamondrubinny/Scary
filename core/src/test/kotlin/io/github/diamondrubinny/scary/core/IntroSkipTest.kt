// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.player.IntroSkip
import io.github.diamondrubinny.scary.core.player.IntroSkip.Range
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Skip intro" learned from the viewer's own jumps over the start of an episode. */
class IntroSkipTest {
    @Test
    fun `one long jump early in an episode is its intro`() {
        val tracker = IntroSkip.Tracker()
        assertEquals(Range(30_000, 115_000), tracker.jump(30_000, 115_000, clockMs = 1_000))
    }

    @Test
    fun `the remote's ten-second jumps pressed in a row are one skip`() {
        val tracker = IntroSkip.Tracker()
        // The first jump alone is too short to be an intro.
        assertNull(tracker.jump(45_000, 55_000, clockMs = 0))
        assertEquals(Range(45_000, 65_000), tracker.jump(55_500, 65_000, clockMs = 1_200))
        assertEquals(Range(45_000, 75_000), tracker.jump(65_400, 75_000, clockMs = 2_100))
        // A pause on the clock ends the chain: a new jump starts over.
        assertNull(tracker.jump(80_000, 90_000, clockMs = 20_000))
    }

    @Test
    fun `late, backward, tiny and huge jumps teach nothing`() {
        val tracker = IntroSkip.Tracker()
        assertNull(tracker.jump(20 * 60_000L, 22 * 60_000L, clockMs = 0))
        assertNull(tracker.jump(100_000, 40_000, clockMs = 10_000))
        assertNull(tracker.jump(10_000, 20_000, clockMs = 30_000))
        assertNull(tracker.jump(10_000, 30 * 60_000L, clockMs = 60_000))
    }

    @Test
    fun `the button shows over the intro and goes before its end`() {
        val range = Range(30_000, 115_000)
        assertFalse(IntroSkip.offers(range, 10_000))
        assertTrue(IntroSkip.offers(range, 29_000))
        assertTrue(IntroSkip.offers(range, 100_000))
        assertFalse(IntroSkip.offers(range, 113_000))
        assertFalse(IntroSkip.offers(null, 50_000))
    }

    @Test
    fun `intros are kept by series, and what cannot be read is dropped`() {
        assertEquals("the midnight club", IntroSkip.seriesKey("The.Midnight.Club.S01E03.1080p.mkv"))
        assertNull(IntroSkip.seriesKey("Alien.1979.1080p.mkv"))
        val ranges = linkedMapOf("the midnight club" to Range(30_000, 115_000), "hill house" to Range(0, 60_000))
        assertEquals(ranges, IntroSkip.decode(IntroSkip.encode(ranges)))
        assertEquals(mapOf("ok" to Range(0, 30_000)), IntroSkip.decode("ok\t0\t30000\nbad\tx\t1\nshort\t0\t5\n\t0\t30000"))
        assertTrue(IntroSkip.decode(null).isEmpty())
    }
}
