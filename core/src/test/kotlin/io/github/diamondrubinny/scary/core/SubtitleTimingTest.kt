// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.player.LanguagePrefs
import io.github.diamondrubinny.scary.core.player.SubtitleTiming
import io.github.diamondrubinny.scary.core.player.TrackChoice
import io.github.diamondrubinny.scary.core.player.TrackInfo
import io.github.diamondrubinny.scary.core.player.TrackKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubtitleTimingTest {
    @Test
    fun subRipLinesMoveEarlierAndNeverBeforeTheStart() {
        val srt = "1\n00:00:01,200 --> 00:00:03,000\nHello\n\n2\n01:00:10,000 --> 01:00:12,500\n<i>-->Bye</i>\n"
        val shifted = SubtitleTiming.shift(srt, "application/x-subrip", -1_500)
        assertEquals("1\n00:00:00,000 --> 00:00:01,500\nHello\n\n2\n01:00:08,500 --> 01:00:11,000\n<i>-->Bye</i>\n", shifted)
        // Later works the same way, across the hour.
        assertEquals("1\n00:00:01,000 --> 00:00:02,000\nA", SubtitleTiming.shift("1\n00:00:00,500 --> 00:00:01,500\nA", "application/x-subrip", 500))
        assertEquals("2\n01:00:00,400 --> 01:00:01,000\nA", SubtitleTiming.shift("2\n00:59:59,900 --> 01:00:00,500\nA", "application/x-subrip", 500))
    }

    @Test
    fun webVttKeepsItsShortTimesAndCueSettings() {
        val vtt = "WEBVTT\n\n00:05.000 --> 00:07.250 position:50% align:center\nHi\n\n01:00:00.000 --> 01:00:01.000\nLate"
        val shifted = SubtitleTiming.shift(vtt, "text/vtt", -2_000)
        assertEquals("WEBVTT\n\n00:03.000 --> 00:05.250 position:50% align:center\nHi\n\n00:59:58.000 --> 00:59:59.000\nLate", shifted)
    }

    @Test
    fun assDialogueTimesMoveAndTheRestStays() {
        val ass = "[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n" +
            "Dialogue: 0,0:00:10.50,0:00:12.00,Default,,0,0,0,,Hello, there\nComment: 0,0:00:10.50,0:00:12.00,Default,,0,0,0,,x"
        val shifted = SubtitleTiming.shift(ass, "text/x-ssa", -1_000)
        assertEquals(
            "[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n" +
                "Dialogue: 0,0:00:09.50,0:00:11.00,Default,,0,0,0,,Hello, there\nComment: 0,0:00:10.50,0:00:12.00,Default,,0,0,0,,x",
            shifted,
        )
    }

    @Test
    fun nothingChangesWithoutAnOffsetOrAKnownFormat() {
        assertEquals("abc", SubtitleTiming.shift("abc", "application/x-subrip", 0))
        assertEquals("00:00:01,000 --> 00:00:02,000", SubtitleTiming.shift("00:00:01,000 --> 00:00:02,000", "application/ttml+xml", -500))
    }

    @Test
    fun theButtonsStepHalfASecondAndWrapToNone() {
        assertEquals(500L, SubtitleTiming.later(0))
        assertEquals(0L, SubtitleTiming.later(5_000))
        // From earlier, "Later" goes straight to the first later step: one press undoes the direction.
        assertEquals(500L, SubtitleTiming.later(-2_000))
        assertEquals(-500L, SubtitleTiming.earlier(0))
        assertEquals(-1_000L, SubtitleTiming.earlier(-500))
        assertEquals(0L, SubtitleTiming.earlier(-5_000))
        assertEquals(-500L, SubtitleTiming.earlier(3_000))
        assertEquals(5_000L, SubtitleTiming.clamp(60_000))
        assertEquals(-5_000L, SubtitleTiming.clamp(-60_000))
    }

    private fun text(id: String, language: String?, forced: Boolean = false, sdh: Boolean = false, supported: Boolean = true) =
        TrackInfo(kind = TrackKind.TEXT, id = id, language = language, label = null, mimeType = "application/x-subrip", isForced = forced, isSdh = sdh, supported = supported)

    @Test
    fun whatDidTheySayPicksAFullTrackInTheViewersLanguage() {
        val tracks = listOf(text("1", "en", forced = true), text("2", "he", sdh = true), text("3", "he"), text("4", "fr"), text("5", "de", supported = false))
        assertEquals("3", TrackChoice.forReplay(tracks, LanguagePrefs(subtitles = "he"), "en", "en")?.id)
        // Subtitles set to off: the film's own language, never the forced track.
        assertEquals("4", TrackChoice.forReplay(tracks, LanguagePrefs(subtitles = null), "fr", "he")?.id)
        // Then the app's language, then the first full track.
        assertEquals("3", TrackChoice.forReplay(tracks, LanguagePrefs(subtitles = null), "ja", "he")?.id)
        assertEquals("3", TrackChoice.forReplay(tracks, LanguagePrefs(subtitles = "ko"), null, "ja")?.id)
        assertNull(TrackChoice.forReplay(listOf(text("1", "en", forced = true)), LanguagePrefs(), "en", "en"))
    }
}
