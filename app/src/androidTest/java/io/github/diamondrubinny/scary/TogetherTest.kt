// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary

import androidx.activity.compose.setContent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.diamondrubinny.scary.core.together.Together
import io.github.diamondrubinny.scary.data.RealDebridRepository
import io.github.diamondrubinny.scary.data.TogetherRepository
import io.github.diamondrubinny.scary.data.TogetherRepository.Event
import io.github.diamondrubinny.scary.data.TogetherRepository.Phase
import io.github.diamondrubinny.scary.ui.home.PlayerSession
import io.github.diamondrubinny.scary.ui.player.PLAYER_TOAST_TAG
import io.github.diamondrubinny.scary.ui.player.PlayerActions
import io.github.diamondrubinny.scary.ui.player.PlayerScreen
import io.github.diamondrubinny.scary.ui.theme.ScaryTheme
import io.github.diamondrubinny.scary.ui.together.TOGETHER_BUTTON_TAG
import io.github.diamondrubinny.scary.ui.together.TOGETHER_CODE_TAG
import io.github.diamondrubinny.scary.ui.together.TOGETHER_PANEL_TAG
import io.github.diamondrubinny.scary.ui.together.TogetherLink
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Brother night in the player (docs/BROTHER_NIGHT_PLAN.md), with a room made here instead of the relay: the code is
 * shown large and read out letter by letter; what the friend does (pause, play) is done here with a message saying
 * who; what the viewer does here is told to the friend.
 */
@RunWith(AndroidJUnit4::class)
class TogetherTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun waitFor(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        rule.waitUntil(TIMEOUT_MS) { rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun theFriendsPauseAndPlayReachThisPlayerAndThisPlayersAreToldBack() {
        val clip = File(rule.activity.cacheDir, "test-clip.mp4")
        InstrumentationRegistry.getInstrumentation().context.assets.open("test-clip.mp4").use { input -> clip.outputStream().use(input::copyTo) }
        // No room yet: the button makes one, as the relay would, and its code comes back.
        val state = MutableStateFlow(TogetherRepository.State())
        val events = MutableSharedFlow<Event>(extraBufferCapacity = 8)
        val sent = CopyOnWriteArrayList<Together.Out>()
        var hosted = 0
        val link = TogetherLink(
            state,
            events,
            send = { sent += it },
            host = {
                hosted++
                state.value = TogetherRepository.State(Phase.WAITING, code = "ABCDEFGH", hosting = true)
            },
            leave = {},
        )
        val session = PlayerSession(
            key = "test:together",
            playable = RealDebridRepository.Playable(clip.toURI().toString(), "Test clip") { null },
            movieId = null,
            startAtMs = 0L,
        )
        rule.runOnUiThread { rule.activity.setContent {
            ScaryTheme {
                PlayerScreen(
                    session = session,
                    bookmarks = emptyList(),
                    actions = PlayerActions(onProgress = { _, _ -> }, onClose = {}, onBookmark = { true }, onRemoveBookmark = {}, onPlayNext = {}),
                    together = link,
                )
            }
        } }
        // The host's button makes the room and shows its code, large and read letter by letter.
        waitFor(hasTestTag(TOGETHER_BUTTON_TAG))
        rule.onNode(hasTestTag(TOGETHER_BUTTON_TAG)).performClick()
        waitFor(hasTestTag(TOGETHER_PANEL_TAG))
        assertTrue("The room was asked for", hosted == 1)
        rule.onNode(hasTestTag(TOGETHER_CODE_TAG) and hasText("ABCD EFGH")).assertExists()
        rule.onNode(hasContentDescription("A B C D E F G H")).assertExists()

        // The friend joins and presses Play: this player plays, and says who.
        rule.runOnUiThread { state.value = state.value.copy(phase = Phase.TOGETHER, peers = listOf("Avi")) }
        rule.onNode(hasText(text(R.string.together_back_to_film))).performClick()
        rule.waitForIdle()
        events.tryEmit(Event.Did("Avi", Together.Out.Play(0)))
        waitFor(hasTestTag(PLAYER_TOAST_TAG) and hasText(text(R.string.together_they_play, "Avi")))
        waitFor(hasText(text(R.string.player_pause)))

        // The friend pauses: so does this one, with the friend's name.
        events.tryEmit(Event.Did("Avi", Together.Out.Pause(500)))
        waitFor(hasTestTag(PLAYER_TOAST_TAG) and hasText(text(R.string.together_they_paused, "Avi")))
        waitFor(hasText(text(R.string.player_play)))
        // What came from the friend is not told back to them.
        assertTrue("Nothing echoed: $sent", sent.none { it is Together.Out.Play || it is Together.Out.Pause })

        // The viewer here presses Play: the friend is told, with where the film is.
        rule.onNode(hasText(text(R.string.player_play))).performClick()
        rule.waitUntil(TIMEOUT_MS) { sent.any { it is Together.Out.Play } }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
    }
}
