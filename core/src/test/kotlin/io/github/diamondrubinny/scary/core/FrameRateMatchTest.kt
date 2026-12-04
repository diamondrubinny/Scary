// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.player.FrameRateMatch
import io.github.diamondrubinny.scary.core.player.FrameRateMatch.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameRateMatchTest {
    private val m60 = Mode(1, 3840, 2160, 60f)
    private val m5994 = Mode(2, 3840, 2160, 59.94f)
    private val m50 = Mode(3, 3840, 2160, 50f)
    private val m24 = Mode(4, 3840, 2160, 24f)
    private val m23976 = Mode(5, 3840, 2160, 23.976f)
    private val hd24 = Mode(6, 1920, 1080, 24f)
    private val modes = listOf(m60, m5994, m50, m24, m23976, hd24)

    @Test
    fun aFilmGetsAModeAtItsOwnRateInTheSameResolution() {
        assertEquals(4, FrameRateMatch.pick(24f, modes, m60))
        assertEquals(5, FrameRateMatch.pick(23.976f, modes, m60))
        assertEquals(3, FrameRateMatch.pick(25f, modes, m60))
        // 29.97 fits 59.94 (twice), not 60.
        assertEquals(2, FrameRateMatch.pick(29.97f, modes, m60))
    }

    @Test
    fun nothingChangesWhenTheTvAlreadyFitsOrNoModeDoes() {
        assertNull(FrameRateMatch.pick(30f, modes, m60))
        assertNull(FrameRateMatch.pick(24f, modes, m24))
        // A 1080p TV with no 24 Hz mode of its own resolution keeps its mode.
        assertNull(FrameRateMatch.pick(24f, listOf(Mode(7, 1920, 1080, 60f), Mode(8, 3840, 2160, 24f)), Mode(7, 1920, 1080, 60f)))
        // No rate known.
        assertNull(FrameRateMatch.pick(0f, modes, m60))
        assertNull(FrameRateMatch.pick(-1f, modes, m60))
    }
}

class PlaybackInfoTest {
    @Test
    fun theInfoScreenNamesThePictureAsTheBoxOfTheFilmWould() {
        val names = io.github.diamondrubinny.scary.core.player.TrackNames
        assertEquals("3840×2160 · HEVC · HDR10 · 23.976 fps", names.videoLine(3840, 2160, "video/hevc", 6, 23.976f))
        assertEquals("1920×1080 · H.264 · 24 fps", names.videoLine(1920, 1080, "video/avc", 3, 24f))
        assertEquals("Dolby Vision", names.videoLine(0, 0, "video/dolby-vision", -1, 0f))
        assertEquals("29.97", names.fps(29.97f))
        assertEquals("24.5 Mb/s", names.bitrate(24_500_000))
        assertEquals("850 kb/s", names.bitrate(850_000))
        assertEquals(null, names.bitrate(-1))
    }
}

class RemoteAndMemoryTest {
    @Test
    fun numberKeysJumpByTenths() {
        val keys = io.github.diamondrubinny.scary.core.player.RemoteKeys
        assertEquals(0L, keys.jumpTarget(0, 100_000))
        assertEquals(30_000L, keys.jumpTarget(3, 100_000))
        assertEquals(90_000L, keys.jumpTarget(9, 100_000))
        assertNull(keys.jumpTarget(5, 0))
        assertNull(keys.jumpTarget(10, 100_000))
    }

    @Test
    fun earlierSubtitlesAndSpeedAreKeptAcrossRestarts() {
        val tc = io.github.diamondrubinny.scary.core.player.TrackChoice
        val memory = io.github.diamondrubinny.scary.core.player.TrackMemory(subtitleDelayMs = -1_500, speed = 1.25f)
        assertEquals(memory, tc.decode(tc.encode(memory)))
        // Out of range is dropped, as any hostile value.
        assertNull(tc.decode("""{"d":-60000}"""))
        assertNull(tc.decode("""{"sp":9}"""))
        // A series' choices are stored by its name.
        val series = linkedMapOf("the haunting" to memory)
        assertEquals(series, tc.decodeAll(tc.encodeAll(series), tc::isValidSeriesKey))
        assertEquals(emptyMap<String, Any>(), tc.decodeAll(tc.encodeAll(series)))
    }
}
