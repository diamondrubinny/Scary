// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.together

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.focusRequester
import io.github.diamondrubinny.scary.ui.theme.dialogWidth
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.brand.Donation
import io.github.diamondrubinny.scary.core.together.Together
import io.github.diamondrubinny.scary.data.TogetherRepository
import io.github.diamondrubinny.scary.data.TogetherRepository.Event
import io.github.diamondrubinny.scary.data.TogetherRepository.Phase
import io.github.diamondrubinny.scary.ui.components.QrImage
import io.github.diamondrubinny.scary.ui.components.ScaryButton
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

const val TOGETHER_PANEL_TAG = "togetherPanel"
const val TOGETHER_CODE_TAG = "togetherCode"
const val TOGETHER_BUTTON_TAG = "togetherButton"

/** What the player needs of Brother night: the room, what the other TV does, and how to answer. */
class TogetherLink(
    val state: StateFlow<TogetherRepository.State>,
    val events: SharedFlow<Event>,
    val send: (Together.Out) -> Unit,
    /** Makes a room for the film playing; null when it has no IMDb id (a file SCARY knows no film for). */
    val host: (() -> Unit)?,
    val leave: () -> Unit,
    /** The page for a friend without SCARY, for a code; null where there is none. */
    val webLink: (String?) -> String? = { null },
)

/** The code a friend types, large, in two halves, with what happens next. */
@Composable
fun TogetherPanel(
    state: TogetherRepository.State,
    onLeave: () -> Unit,
    onClose: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    /** The page for a friend without SCARY, with the code; the QR code opens it on a phone. */
    webLink: String? = null,
) {
    Column(
        modifier
            .widthIn(max = 560.dp)
            .background(ScaryColors.Crypt.copy(alpha = 0.96f), RoundedCornerShape(4.dp))
            .border(1.dp, ScaryColors.Candle.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(24.dp)
            .testTag(TOGETHER_PANEL_TAG),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BasicText(stringResource(R.string.together_title), style = ScaryType.Title, modifier = Modifier.semantics { heading() })
        val code = state.code
        val status = when {
            state.problem != null -> stringResource(problemText(state.problem))
            state.phase == Phase.CONNECTING -> stringResource(R.string.together_connecting)
            state.peers.isNotEmpty() -> stringResource(R.string.together_joined, state.peers.joinToString(", "))
            else -> stringResource(R.string.together_waiting)
        }
        if (code != null && state.hosting) {
            BasicText(stringResource(R.string.together_give_code), style = ScaryType.Body)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                // Read out letter by letter, so a screen reader does not say it as a word.
                val spoken = code.toCharArray().joinToString(" ")
                BasicText(
                    Together.spaced(code),
                    style = TextStyle(color = ScaryColors.Bone, fontSize = 48.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp),
                    modifier = Modifier.testTag(TOGETHER_CODE_TAG).semantics { contentDescription = spoken },
                )
                QrImage(code = remember(code, webLink) { Donation.qr(webLink ?: code) }, size = 120.dp, description = stringResource(R.string.together_qr, spoken))
            }
            webLink?.let { WebHint(it) }
        }
        BasicText(status, style = ScaryType.BodyStrong, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        BasicText(stringResource(R.string.together_note), style = ScaryType.Caption)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ScaryButton(stringResource(R.string.together_back_to_film), onClick = onClose, primary = true, focusRequester = focusRequester)
            if (state.active) ScaryButton(stringResource(R.string.together_leave), onClick = onLeave)
        }
    }
}

/** "Friend without SCARY (an iPhone, an Apple TV)? Scan the code, or open … on a phone." */
@Composable
fun WebHint(link: String) {
    BasicText(
        stringResource(R.string.together_web_hint, link.substringAfter("https://").substringBefore('#')),
        style = ScaryType.Caption,
        modifier = Modifier.testTag(TOGETHER_WEB_TAG),
    )
}

const val TOGETHER_WEB_TAG = "togetherWeb"

fun problemText(problem: TogetherRepository.Problem): Int = when (problem) {
    TogetherRepository.Problem.UNREACHABLE -> R.string.together_problem_unreachable
    TogetherRepository.Problem.NO_ROOM -> R.string.together_problem_no_room
    TogetherRepository.Problem.FULL -> R.string.together_problem_full
    TogetherRepository.Problem.TOO_MANY -> R.string.together_problem_too_many
    TogetherRepository.Problem.BAD_CODE -> R.string.together_problem_bad_code
    TogetherRepository.Problem.BLOCKED -> R.string.together_problem_blocked
    TogetherRepository.Problem.OLD_RELAY -> R.string.together_problem_old_relay
}

/**
 * Keeps this player in step with the other TV while the room has both: what the viewer does here (play, pause, a
 * jump, the film stopping to load) is told to the other, and what the other does is done here, with a short message.
 * What arrives from the other TV is applied without being told back ([applying]).
 */
@Composable
fun TogetherSync(player: Player, link: TogetherLink, state: TogetherRepository.State, say: (String) -> Unit) {
    // The words, resolved here (the configuration's own), with their names filled in when something happens.
    val words = TogetherWords(
        came = stringResource(R.string.together_came, "%1\$s"),
        left = stringResource(R.string.together_left, "%1\$s"),
        play = stringResource(R.string.together_they_play, "%1\$s"),
        paused = stringResource(R.string.together_they_paused, "%1\$s"),
        jumped = stringResource(R.string.together_they_jumped, "%1\$s", "%2\$s"),
        waitingFor = stringResource(R.string.together_waiting_for, "%1\$s"),
        ready = stringResource(R.string.together_ready, "%1\$s"),
    )
    val latestWords by rememberUpdatedState(words)
    val latestSay by rememberUpdatedState(say)
    val together = state.phase == Phase.TOGETHER
    val applying = remember { booleanArrayOf(false) }

    fun apply(action: () -> Unit) {
        applying[0] = true
        try {
            action()
        } finally {
            applying[0] = false
        }
    }

    // What the viewer does here.
    androidx.compose.runtime.DisposableEffect(player, together) {
        if (!together) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            var wasBuffering = false

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (applying[0] || reason != Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) return
                val at = player.currentPosition.coerceAtLeast(0)
                link.send(if (playWhenReady) Together.Out.Play(at) else Together.Out.Pause(at))
            }

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                if (applying[0] || reason != Player.DISCONTINUITY_REASON_SEEK) return
                link.send(Together.Out.Seek(newPosition.positionMs.coerceAtLeast(0)))
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_BUFFERING && player.playWhenReady) {
                    wasBuffering = true
                    link.send(Together.Out.Buffering)
                } else if (playbackState == Player.STATE_READY && wasBuffering) {
                    wasBuffering = false
                    // Loaded again: the other TV, which waited, goes on from here.
                    if (player.playWhenReady) link.send(Together.Out.Play(player.currentPosition.coerceAtLeast(0)))
                }
            }
        }
        player.addListener(listener)
        // A friend who just came in waits, paused, for the host to start; the host hears that they are ready.
        if (!state.hosting) {
            apply { player.pause() }
            link.send(Together.Out.Ready)
        }
        onDispose { player.removeListener(listener) }
    }

    // Where this TV is, now and then, so the other can keep within two seconds.
    LaunchedEffect(player, together) {
        while (together) {
            delay(Together.POSITION_EVERY_MS)
            link.send(Together.Out.Position(player.currentPosition.coerceAtLeast(0), player.playWhenReady))
        }
    }

    // What the other TV does.
    LaunchedEffect(player, link) {
        link.events.collect { event ->
            // What the relay says arrives on its connection's thread; the player answers only on the main one
            // (build 556's test: "Player is accessed on the wrong thread").
            withContext(Dispatchers.Main.immediate) {
            when (event) {
                is Event.Came -> latestSay(latestWords.came.format(event.name))
                is Event.Left -> latestSay(latestWords.left.format(event.name))
                is Event.Did -> when (val what = event.what) {
                    is Together.Out.Play -> {
                        apply {
                            if (kotlin.math.abs(player.currentPosition - what.atMs) > Together.MAX_DRIFT_MS) player.seekTo(what.atMs)
                            player.play()
                        }
                        latestSay(latestWords.play.format(event.from))
                    }
                    is Together.Out.Pause -> {
                        apply {
                            player.pause()
                            if (kotlin.math.abs(player.currentPosition - what.atMs) > Together.MAX_DRIFT_MS) player.seekTo(what.atMs)
                        }
                        latestSay(latestWords.paused.format(event.from))
                    }
                    is Together.Out.Seek -> {
                        apply { player.seekTo(what.toMs) }
                        latestSay(latestWords.jumped.format(event.from, clockText(what.toMs)))
                    }
                    is Together.Out.Position -> {
                        // Quietly, and only the place: the one behind catches up. Playing or paused changes only by what
                        // a viewer did (play, pause), never by a position, or two TVs could keep undoing each other.
                        if (what.playing == player.playWhenReady) {
                            Together.catchUp(player.currentPosition, what.atMs, what.playing, ageMs = 0)?.let { to -> apply { player.seekTo(to) } }
                        }
                    }
                    Together.Out.Buffering -> {
                        apply { player.pause() }
                        latestSay(latestWords.waitingFor.format(event.from))
                    }
                    Together.Out.Ready -> latestSay(latestWords.ready.format(event.from))
                    Together.Out.Leave -> latestSay(latestWords.left.format(event.from))
                    // Choosing together happens before the film plays (TogetherPickScreen), never in the player.
                    is Together.Out.Create, is Together.Out.Join, is Together.Out.Candidates, is Together.Out.Likes, is Together.Out.Choose -> Unit
                }
            }
            }
        }
    }
}

private class TogetherWords(
    val came: String,
    val left: String,
    val play: String,
    val paused: String,
    val jumped: String,
    val waitingFor: String,
    val ready: String,
)

private fun clockText(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

const val TOGETHER_JOIN_TAG = "togetherJoin"
const val TOGETHER_JOIN_FIELD_TAG = "togetherJoinField"

/** A friend's code, typed with the remote (or a keyboard), and what came of it. */
@Composable
fun TogetherJoinDialog(
    state: TogetherRepository.State,
    onJoin: (String) -> Unit,
    onDismiss: () -> Unit,
    /** "Choose together": a room made here without a film, to choose it with the friend; null where it is not offered. */
    onChooseTogether: (() -> Unit)? = null,
) {
    var input by remember { mutableStateOf("") }
    val fieldFocus = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val label = stringResource(R.string.together_join_hint)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { fieldFocus.requestFocus() }
        }
        Column(
            modifier = Modifier
                .dialogWidth(520.dp)
                .background(ScaryColors.Crypt, RoundedCornerShape(4.dp))
                .border(1.dp, ScaryColors.Bone.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                // The TV keyboard can cover the lower half of the screen: keep everything reachable.
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .testTag(TOGETHER_JOIN_TAG),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText(stringResource(R.string.together_join_title), style = ScaryType.Title, modifier = Modifier.semantics { heading() })
            BasicText(stringResource(R.string.together_note), style = ScaryType.Body)
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(ScaryColors.Void, RoundedCornerShape(4.dp))
                    .border(2.dp, if (focused) ScaryColors.Candle else ScaryColors.Bone.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (input.isEmpty()) BasicText(label, style = ScaryType.Body.copy(color = ScaryColors.Ash))
                io.github.diamondrubinny.scary.ui.components.ScaryTextField(
                    value = input,
                    onValueChange = { typed -> input = typed.filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.take(16).uppercase() },
                    // Codes are Latin: left to right in every layout.
                    textStyle = ScaryType.Title.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr, letterSpacing = 4.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(ScaryColors.Candle),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii,
                        imeAction = androidx.compose.ui.text.input.ImeAction.Go,
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { onJoin(input) }),
                    interactionSource = interaction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(fieldFocus)
                        .testTag(TOGETHER_JOIN_FIELD_TAG)
                        .semantics { contentDescription = label },
                )
            }
            val status = when {
                state.problem != null -> stringResource(problemText(state.problem))
                state.phase == Phase.CONNECTING -> stringResource(R.string.together_connecting)
                else -> ""
            }
            BasicText(
                status,
                style = ScaryType.BodyStrong.copy(color = ScaryColors.Candle),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ScaryButton(stringResource(R.string.together_join), onClick = { onJoin(input) }, primary = true)
                ScaryButton(stringResource(R.string.pin_cancel), onClick = onDismiss)
            }
            if (onChooseTogether != null) ChooseTogetherButton(onChooseTogether)
        }
    }
}
