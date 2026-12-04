// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.together

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.brand.Donation
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.core.together.Together
import io.github.diamondrubinny.scary.data.TogetherRepository
import io.github.diamondrubinny.scary.data.TogetherRepository.Phase
import io.github.diamondrubinny.scary.ui.components.FocusSurface
import io.github.diamondrubinny.scary.ui.components.PosterArt
import io.github.diamondrubinny.scary.ui.components.QrImage
import io.github.diamondrubinny.scary.ui.components.ScaryButton
import io.github.diamondrubinny.scary.ui.components.rememberArtwork
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType

const val TOGETHER_PICK_TAG = "togetherPick"
const val TOGETHER_PICK_CARD_TAG = "togetherPickCard"
const val TOGETHER_PICK_MATCH_TAG = "togetherPickMatch"
const val TOGETHER_CHOOSE_TAG = "togetherChoose"

/**
 * Brother night's "Choose together" (docs/BROTHER_NIGHT_PLAN.md, section 11): the films of the host's list, each
 * marked with OK by the viewer who wants it. What the other side marked is not shown, only the films both want; the
 * host chooses one of those, and both TVs open it. Back leaves the room.
 */
@Composable
fun TogetherPickScreen(
    state: TogetherRepository.State,
    movieOf: (String) -> Movie?,
    onToggle: (String) -> Unit,
    /** The host's "Another 30 films"; null on the friend's TV. */
    onMore: (() -> Unit)?,
    onChoose: (Movie) -> Unit,
    onLeave: () -> Unit,
    /** The page for a friend without SCARY, with the code. */
    webLink: String? = null,
) {
    val films = remember(state.candidates, movieOf) { state.candidates.mapNotNull(movieOf) }
    val matches = remember(state.matches, movieOf) { state.matches.mapNotNull(movieOf) }
    val firstCard = remember { FocusRequester() }
    val leaveFocus = remember { FocusRequester() }
    var focusedOnce by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onLeave, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // The first film once the list is there (or Leave until then), so the remote always has somewhere to be.
        LaunchedEffect(films.isNotEmpty()) {
            withFrameNanos { }
            if (films.isNotEmpty()) {
                runCatching { firstCard.requestFocus() }
                focusedOnce = true
            } else if (!focusedOnce) {
                runCatching { leaveFocus.requestFocus() }
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .background(ScaryColors.Void)
                .padding(horizontal = 40.dp, vertical = 24.dp)
                .testTag(TOGETHER_PICK_TAG),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BasicText(stringResource(R.string.together_choose_title), style = ScaryType.Title, modifier = Modifier.semantics { heading() })
                    BasicText(stringResource(R.string.together_choose_how), style = ScaryType.Caption)
                    if (state.hosting && state.peers.isEmpty() && webLink != null) WebHint(webLink)
                    BasicText(
                        statusText(state),
                        style = ScaryType.BodyStrong.copy(color = ScaryColors.Candle),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                val code = state.code
                if (state.hosting && code != null && state.peers.isEmpty() && state.problem == null) {
                    val spoken = code.toCharArray().joinToString(" ")
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BasicText(
                            Together.spaced(code),
                            style = TextStyle(color = ScaryColors.Bone, fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp),
                            modifier = Modifier.testTag(TOGETHER_CODE_TAG).semantics { contentDescription = spoken },
                        )
                    }
                    QrImage(code = remember(code, webLink) { Donation.qr(webLink ?: code) }, size = 96.dp, description = stringResource(R.string.together_qr, spoken))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (onMore != null && state.problem == null) ScaryButton(stringResource(R.string.together_choose_more), onClick = onMore)
                    ScaryButton(stringResource(R.string.together_leave), onClick = onLeave, focusRequester = leaveFocus)
                }
            }

            // The films both want: the host chooses one; the friend sees them, and who chooses.
            if (matches.isNotEmpty()) {
                BasicText(stringResource(R.string.together_choose_matches), style = ScaryType.BodyStrong, modifier = Modifier.semantics { heading() })
                if (state.hosting) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag(TOGETHER_PICK_MATCH_TAG)) {
                        items(matches, key = { it.imdbId }) { movie ->
                            ScaryButton(stringResource(R.string.together_choose_watch, movie.title), onClick = { onChoose(movie) }, primary = true)
                        }
                    }
                } else {
                    BasicText(
                        matches.joinToString(" · ") { it.title } + "\n" +
                            stringResource(R.string.together_choose_host_picks, state.peers.firstOrNull() ?: stringResource(R.string.together_default_name)),
                        style = ScaryType.Body,
                        modifier = Modifier.testTag(TOGETHER_PICK_MATCH_TAG),
                    )
                }
            } else if (films.isNotEmpty() && state.peers.isNotEmpty()) {
                BasicText(stringResource(R.string.together_choose_none), style = ScaryType.Caption)
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                itemsIndexed(films, key = { _, movie -> movie.imdbId }) { index, movie ->
                    PickCard(
                        movie = movie,
                        wanted = movie.imdbId in state.mine,
                        onClick = { onToggle(movie.imdbId) },
                        modifier = if (index == 0) Modifier.focusRequester(firstCard) else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun statusText(state: TogetherRepository.State): String {
    val friend = state.peers.firstOrNull()
    return when {
        state.problem != null -> stringResource(problemText(state.problem))
        state.phase == Phase.CONNECTING -> stringResource(R.string.together_connecting)
        state.hosting && friend == null -> stringResource(R.string.together_give_code)
        !state.hosting && state.candidates.isEmpty() -> stringResource(R.string.together_choose_waiting_list, friend ?: stringResource(R.string.together_default_name))
        friend != null -> stringResource(R.string.together_came, friend)
        else -> stringResource(R.string.together_waiting)
    }
}

/** One film of the list: its poster, and "✓ Want" in words (not only a colour) when the viewer marked it. */
@Composable
private fun PickCard(movie: Movie, wanted: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val marked = stringResource(R.string.together_choose_marked)
    val description = listOfNotNull(movie.title, movie.yearsLabel, movie.imdbRating?.let { "IMDb %.1f".format(it) }, marked.takeIf { wanted })
        .joinToString(", ")
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .testTag(TOGETHER_PICK_CARD_TAG),
        contentDescription = description,
        borderColor = if (wanted) ScaryColors.Candle else Color.Transparent,
        focusedScale = 1.06f,
    ) {
        var posterShown by remember(movie.posterUrl) { mutableStateOf(false) }
        PosterArt(movie, Modifier.fillMaxSize())
        rememberArtwork(movie.posterUrl)?.let { request ->
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { posterShown = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!posterShown) {
            BasicText(
                "${movie.title} (${movie.yearsLabel})",
                style = ScaryType.CardTitle,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            )
        }
        if (wanted) {
            BasicText(
                stringResource(R.string.together_choose_want),
                style = ScaryType.Caption.copy(color = ScaryColors.Void, fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(6.dp)
                    .background(ScaryColors.Candle, RoundedCornerShape(4.dp))
                    .border(1.dp, ScaryColors.Void, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

/** The way into "Choose together", under the join dialog's buttons. */
@Composable
fun ChooseTogetherButton(onClick: () -> Unit) {
    Box(Modifier.testTag(TOGETHER_CHOOSE_TAG)) {
        ScaryButton(stringResource(R.string.together_choose), onClick = onClick)
    }
}
