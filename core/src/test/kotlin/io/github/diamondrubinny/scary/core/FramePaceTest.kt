// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.stability.FramePace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FramePaceTest {
    @Test
    fun `a TV that keeps up keeps its moving background`() {
        val pace = FramePace(stepMs = 83)
        repeat(100) { pace.add(if (it % 10 == 0) 300 else 90) }
        assertFalse(pace.tooSlow)
    }

    @Test
    fun `frames of 150 to 350 ms, as on the owner's TV, hold it still`() {
        val pace = FramePace(stepMs = 83)
        repeat(FramePace.WINDOW - 1) { pace.add(250) }
        assertNull("Not judged before there are enough frames", pace.medianMs())
        assertFalse(pace.tooSlow)
        pace.add(350)
        assertTrue(pace.tooSlow)
        assertEquals(250L, pace.medianMs())
    }

    @Test
    fun `a pause, the screen covered or the TV asleep, is not slow drawing`() {
        val pace = FramePace(stepMs = 83)
        repeat(FramePace.WINDOW) { pace.add(if (it % 2 == 0) 90 else 60_000) }
        assertNull(pace.medianMs())
        assertFalse(pace.tooSlow)
    }
}
