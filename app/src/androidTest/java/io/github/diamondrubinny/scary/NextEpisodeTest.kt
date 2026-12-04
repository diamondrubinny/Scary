// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary

import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.diamondrubinny.scary.core.realdebrid.RealDebrid
import io.github.diamondrubinny.scary.data.RealDebridRepository
import io.github.diamondrubinny.scary.ui.home.PlayerSession
import io.github.diamondrubinny.scary.ui.player.PLAYER_SEEK_INDICATOR_TAG
import io.github.diamondrubinny.scary.ui.player.PLAYER_TAG
import io.github.diamondrubinny.scary.ui.player.PlayerActions
import io.github.diamondrubinny.scary.ui.player.PlayerScreen
import io.github.diamondrubinny.scary.ui.theme.ScaryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * The fixes for "Skip intro never shows, and the end does not go on to the next episode": jumps with the controls
 * hidden keep jumping (that is how an intro is skipped, and learned), and an episode that opened without its next one
 * finds it with fresh lists and goes on to it at the end.
 */
@RunWith(AndroidJUnit4::class)
class NextEpisodeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int) = rule.activity.getString(id)

    private fun waitFor(matcher: SemanticsMatcher, timeoutMillis: Long = 40_000L) {
        rule.waitUntil(timeoutMillis) { rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun clip(): File {
        val clip = File(rule.activity.cacheDir, "test-clip.mp4")
        InstrumentationRegistry.getInstrumentation().context.assets.open("test-clip.mp4").use { input -> clip.outputStream().use(input::copyTo) }
        return clip
    }

    private fun episode(clip: File) = PlayerSession(
        key = "t:NEXTTEST:0",
        playable = RealDebridRepository.Playable(clip.toURI().toString(), "Nexttest.S01E01.mkv") { null },
        movieId = null,
        startAtMs = 0L,
    )

    @Test
    fun jumpsWithTheControlsHiddenKeepJumping() {
        val session = episode(clip())
        rule.runOnUiThread {
            rule.activity.setContent {
                ScaryTheme {
                    PlayerScreen(session, emptyList(), PlayerActions(onProgress = { _, _ -> }, onClose = {}, onBookmark = { true }, onRemoveBookmark = {}, onPlayNext = {}))
                }
            }
        }
        waitFor(hasTestTag(PLAYER_TAG))
        waitFor(hasText(text(R.string.player_pause)))
        // Playing, the controls hide by themselves after a few quiet seconds.
        rule.waitUntil(20_000L) { rule.onAllNodes(hasText(text(R.string.player_pause))).fetchSemanticsNodes().isEmpty() }
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT)
        waitFor(hasTestTag(PLAYER_SEEK_INDICATOR_TAG))
        // Where the film is now, and the controls stay closed (they used to open here, and the next press only moved
        // the focus among their buttons).
        rule.waitForIdle()
        assertTrue(rule.onAllNodes(hasText(text(R.string.player_pause))).fetchSemanticsNodes().isEmpty())
        // So the next press jumps again: from past 10 seconds to the end of the 20-second clip, at once (playing on by
        // itself would take several seconds more).
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT)
        rule.waitUntil(3_000L) {
            rule.onAllNodes(hasTestTag(PLAYER_SEEK_INDICATOR_TAG) and (hasText("0:19 /", substring = true) or hasText("0:20 /", substring = true)))
                .fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodes(hasText(text(R.string.player_play))).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun anEpisodeOpenedWithoutItsNextOneFindsItAndGoesOn() {
        val clip = clip()
        val session = episode(clip)
        val asked = AtomicInteger()
        val played = AtomicInteger()
        val next = RealDebrid.RdFile("t:NEXTTEST:1", "Nexttest.S01E02.mkv", 1L, "https://real-debrid.com/d/NEXT")
        rule.runOnUiThread {
            rule.activity.setContent {
                ScaryTheme {
                    PlayerScreen(
                        session,
                        emptyList(),
                        PlayerActions(
                            onProgress = { _, _ -> },
                            onClose = {},
                            onBookmark = { true },
                            onRemoveBookmark = {},
                            onPlayNext = { played.incrementAndGet() },
                            findNext = {
                                asked.incrementAndGet()
                                next
                            },
                        ),
                    )
                }
            }
        }
        waitFor(hasTestTag(PLAYER_TAG))
        // A little after the start the lists are asked for again; at the end of the 20-second clip the episode found
        // is counted down to, and played.
        rule.waitUntil(70_000L) { played.get() > 0 }
        assertEquals(1, asked.get())
        assertEquals(1, played.get())
    }
}
