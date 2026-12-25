// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.home

import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.ui.player.ContinueCard
import io.github.diamondrubinny.scary.core.player.WatchEntry
import io.github.diamondrubinny.scary.ai.AiChip
import io.github.diamondrubinny.scary.core.catalog.Mood
import io.github.diamondrubinny.scary.core.catalog.PeopleBrowse
import io.github.diamondrubinny.scary.core.catalog.TimeBudget
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.MediaKind
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.ui.ai.labelRes
import io.github.diamondrubinny.scary.ui.ai.promptRes
import io.github.diamondrubinny.scary.ui.components.AppTileCard
import io.github.diamondrubinny.scary.ui.components.CreditLine
import io.github.diamondrubinny.scary.ui.components.DataCredit
import io.github.diamondrubinny.scary.ui.components.EmptyState
import io.github.diamondrubinny.scary.ui.components.FocusSurface
import io.github.diamondrubinny.scary.ui.components.LocalBucketNumber
import io.github.diamondrubinny.scary.ui.components.MovieMeta
import io.github.diamondrubinny.scary.ui.components.PosterCard
import io.github.diamondrubinny.scary.ui.components.ScaryButton
import io.github.diamondrubinny.scary.ui.components.TopBar
import io.github.diamondrubinny.scary.ui.components.WideMovieCard
import io.github.diamondrubinny.scary.ui.components.sidewaysFocusStaysInside
import io.github.diamondrubinny.scary.ui.components.tryRequestFocus
import io.github.diamondrubinny.scary.ui.people.PersonCard
import io.github.diamondrubinny.scary.ui.people.PersonCardWidth
import io.github.diamondrubinny.scary.ui.fx.chill
import io.github.diamondrubinny.scary.ui.theme.LocalReduceMotion
import io.github.diamondrubinny.scary.ui.theme.LocalScaryLayout
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import io.github.diamondrubinny.scary.ui.theme.mixedLanguage
import io.github.diamondrubinny.scary.ui.theme.paneWidth
import io.github.diamondrubinny.scary.ui.theme.scaryLayout
import io.github.diamondrubinny.scary.ui.trailer.AutoTrailer
import io.github.diamondrubinny.scary.ui.trailer.TrailerSettings

/** Callbacks from the home screen, grouped so the composable signature stays readable. */
/** The studios row under the moods. */
const val STUDIOS_ROW_TAG = "studiosRow"

/** The horror studios TMDB knows, with their ids; empty without the viewer's TMDB key. Given at the root, read by the moods row. */
val LocalStudios = androidx.compose.runtime.staticCompositionLocalOf<List<Pair<io.github.diamondrubinny.scary.core.tmdb.Studio, Long>>> { emptyList() }

/** The tag the remote's keys are logged under when a device is set to (the UI tests' emulator prints it). */
private const val FOCUS_LOG_TAG = "ScaryKeys"

/** An Up that took the focus to the top bar did so within this long of the press. */
private const val FOCUS_LOSS_KEY_MS = 300L

/** How many frames a lost focus is given to come back by itself before it is brought back. */
private const val FOCUS_LOSS_FRAMES = 3

class HomeActions(
    val onCardFocused: (key: String, movieId: String?) -> Unit,
    val onOpenDetails: (Movie) -> Unit,
    val onWatch: (Movie) -> Unit,
    val onTrailer: (Movie) -> Unit,
    /** Brother night: joining a friend's film by its code (docs/BROTHER_NIGHT_PLAN.md); none when null. */
    val onTogether: (() -> Unit)? = null,
    /** "Find sources" for the hero's film; offered in place of "Watch" when [HomeScreen]'s findSources is on. */
    val onFindSources: (Movie) -> Unit = {},
    val onTile: (AppTile) -> Unit,
    val onToggleEffects: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onOpenSearch: () -> Unit,
    /** Long press on a movie card: add to or remove from "My list". */
    val onToggleMyList: (Movie) -> Unit,
    val onSurprise: () -> Unit,
    /** Picks a mood in "What do you feel like tonight?", or clears it when chosen again. */
    val onMood: (Mood) -> Unit,
    val onDecade: (Int) -> Unit,
    /** OK on a studio under the moods: its horror films (TMDB, with the viewer's key). */
    val onStudio: (id: Long, name: String) -> Unit = { _, _ -> },
    /** The viewer is near the end of a row; endless online rows load their next page. */
    val onNearRowEnd: (rowKey: String) -> Unit = {},
    /** Picks a time budget in "How much time do you have?", or clears it when chosen again. */
    val onTimeBudget: (TimeBudget) -> Unit = {},
    /** Films or series. */
    val onSelectTab: (MediaKind) -> Unit = {},
    /** The bucket list's button in the top bar. */
    val onOpenBucket: () -> Unit = {},
    /** "Done" while picking films for the bucket list. */
    val onFinishPicking: () -> Unit = {},
    /** "Pick films I love" on the home screen's invitation. */
    val onOpenTastePicker: () -> Unit = {},
    /** "Not now" on that invitation. */
    val onDismissTasteInvite: () -> Unit = {},
    /** A one-press AI request on the "Ask SCARY" row (asked at once), or null for "Ask in your own words". */
    val onAsk: (AiChip?, String?) -> Unit = { _, _ -> },
    /** The top bar's profile name: "Who is watching?". */
    val onOpenProfiles: () -> Unit = {},
    /** The top bar's "Real-Debrid" word. */
    val onOpenRealDebrid: () -> Unit = {},
    /** The top bar's "People" word. */
    val onOpenPeople: () -> Unit = {},
    /** The top bar's "Browse" word. */
    val onOpenBrowse: () -> Unit = {},
    /** The top bar's "My list" word. */
    val onOpenMyList: () -> Unit = {},
    /** "Film series" on the top bar's second line. */
    val onOpenFilmSeries: () -> Unit = {},
    /** OK on a director or an actor in a row of the home screen: their page, by the people index's id. */
    val onOpenPersonPage: (String) -> Unit = {},
    /** A "Continue watching" card: plays the file from where the viewer stopped (or the spot last marked). */
    val onContinue: (WatchEntry) -> Unit = {},
    /** Holding OK on that card: it leaves the row. */
    val onForgetContinue: (WatchEntry) -> Unit = {},
    /** The menu on a "Continue watching" card: take it out of its row, and (true) count its film as watched. */
    val onFinishContinue: (ContinueItem, Boolean) -> Unit = { _, _ -> },
    /** "Not for me" in a "Continue watching" card's menu: out of the row, and not shown again. */
    val onNotForMeContinue: (ContinueItem) -> Unit = {},
)

/** The margin on both sides of every screen: 48dp on a TV, less on tablets and phones (ScaryLayout). */
val SidePadding: Dp
    @Composable @ReadOnlyComposable get() = LocalScaryLayout.current.side

/** The list of home rows, for UI tests. */
const val HOME_ROWS_TAG = "homeRows"
const val HERO_TITLE_TAG = "heroTitle"
const val HERO_FIND_SOURCES_TAG = "heroFindSources"

/** Test tag of a home row's list of cards. */
fun rowTag(rowKey: String): String = "row:$rowKey"

/** Key of the hero when it scrolls with the rows (tablets and phones). */
const val HERO_KEY = "hero"

/** Key of the credit line at the end of the home rows. */
const val CREDIT_KEY = "credit"

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    language: Language,
    listState: LazyListState,
    rowStates: (String) -> LazyListState,
    restoreKey: String?,
    resets: Int,
    actions: HomeActions,
    showSetHome: Boolean = false,
    scrollToRow: String? = null,
    onScrolledToRow: () -> Unit = {},
    trailer: TrailerSettings = TrailerSettings.Off,
    /**
     * The hero offers "Find sources" in place of "Watch" (the owner's choice, 30 Nov 2026): when sources are on and a
     * Real-Debrid or TorBox account is signed in. Without one there is nothing to find sources for, and "Watch" stays.
     */
    findSources: Boolean = false,
) {
    val heroFocus = remember { FocusRequester() }
    val restoreFocus = remember { FocusRequester() }
    // The key of a row going away from inside (the last movie of My list removed, "Not now" on the taste invitation):
    // the focus goes with it, so it moves to the hero once the row is gone.
    var heroAfterRow by remember { mutableStateOf<String?>(null) }
    val rowKeys = state.rows.map { it.key }
    LaunchedEffect(rowKeys, heroAfterRow) {
        val gone = heroAfterRow ?: return@LaunchedEffect
        if (gone !in rowKeys) {
            withFrameNanos { }
            heroFocus.tryRequestFocus()
            heroAfterRow = null
        }
    }

    // Debug intents only: bring a row into view and focus the requested card in it.
    LaunchedEffect(scrollToRow, state.loading) {
        if (scrollToRow == null || state.loading) return@LaunchedEffect
        val index = state.rows.indexOfFirst { it.key == scrollToRow }
        if (index >= 0) {
            listState.scrollToItem(index)
            withFrameNanos { }
            runCatching { restoreFocus.requestFocus() }
        }
        onScrolledToRow()
    }

    // Picking starts with "Done" focused: the banner arrives with the new state, which may come after the reset below.
    LaunchedEffect(state.picking) {
        if (!state.picking) return@LaunchedEffect
        withFrameNanos { }
        heroFocus.tryRequestFocus()
    }

    // Focus lands on "watch tonight's pick" at start and after Home; on the last card when coming back from details.
    LaunchedEffect(state.loading, resets) {
        if (state.loading) return@LaunchedEffect
        withFrameNanos { }
        // The card may be gone (removed from My list, filtered by family night, scrolled out of a mood row): then the hero.
        val restored = restoreKey != null && restoreFocus.tryRequestFocus()
        if (!restored) heroFocus.tryRequestFocus()
    }

    // While the remote is in the rows, the top of the screen gives them room: the donation code steps aside and the hero
    // drops its synopsis, so a whole row (title and cards) shows with the next one peeking below it.
    var rowsFocused by remember { mutableStateOf(false) }
    val rowsScroll = LocalBringIntoViewSpec.current
    val rowTop = with(LocalDensity.current) { RowTop.toPx() }
    val rowsPivot = remember(rowTop) { WholeRowInView(rowTop) }

    // The focus can be lost from under the remote: the library refreshes while the viewer is on this screen (new films
    // arrive, a row is put in order again), the focused card or its row is replaced, and nothing holds the focus any
    // more. The next press would then land on the first thing on the screen, a button of the top bar. So when the
    // focus is nowhere on this screen, it is brought back: to the card it was last on if that is still there, else to
    // the hero. This holds whatever came before, a key press included: a press that opens another screen takes this
    // one away with it, and one that opens a window leaves the focus here for when the window closes.
    var screenFocused by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    // When the last key was pressed; only read, never shown, so it is not state.
    val lastKeyAt = remember { longArrayOf(0L) }
    LaunchedEffect(screenFocused, state.loading) {
        if (screenFocused) {
            hadFocus = true
            return@LaunchedEffect
        }
        if (!hadFocus || state.loading) return@LaunchedEffect
        // A few frames: a card replaced by its new self often takes the focus back by itself, and a row that moved
        // has to be laid out again before one of its cards can take it.
        repeat(FOCUS_LOSS_FRAMES) { withFrameNanos { } }
        val toCard = restoreFocus.tryRequestFocus()
        val toHero = !toCard && heroFocus.tryRequestFocus()
        // Counted for Diagnostics: a focus put back on a card lands on the last film card it was on, which can be in
        // another row than the chip or tile it was lost from.
        if (toCard) io.github.diamondrubinny.scary.stability.HealthLog.countFocus(io.github.diamondrubinny.scary.stability.HealthLog.FOCUS_BACK_TO_CARD)
        if (toHero) io.github.diamondrubinny.scary.stability.HealthLog.countFocus(io.github.diamondrubinny.scary.stability.HealthLog.FOCUS_BACK_TO_TOP)
        // Why the focus was lost is not known yet: what is seen here, on a device set to log it (the UI tests are),
        // is the trace to find out from. Nothing personal: a row's key and a film's id from the library.
        if (android.util.Log.isLoggable(FOCUS_LOG_TAG, android.util.Log.DEBUG)) {
            val rowKey = state.rows.map { it.key }.filter { restoreKey?.startsWith("$it:") == true }.maxByOrNull { it.length }
            android.util.Log.d(
                FOCUS_LOG_TAG,
                "home focus lost: last=$restoreKey rowStillThere=${rowKey != null} rows=${state.rows.size} " +
                    "msSinceKey=${android.os.SystemClock.uptimeMillis() - lastKeyAt[0]} back=${if (toCard) "card" else if (toHero) "hero" else "nowhere"}",
            )
        }
    }

    // Up from the rows goes to the hero. Left to itself, the focus goes to whatever stands straight above the card:
    // from a card at the side of the screen that is a button of the top bar (Settings), over the hero's head, since
    // the hero's buttons are at the other side. The press is let through, and when it took the focus from the rows
    // to the top bar, the focus is put on the hero's button; one more Up from there reaches the top bar.
    var topBarFocused by remember { mutableStateOf(false) }
    val upFromRows = remember { booleanArrayOf(false) }
    val heroAbove = !scaryLayout.narrow && !state.picking
    LaunchedEffect(topBarFocused) {
        if (!topBarFocused || !heroAbove || !upFromRows[0]) return@LaunchedEffect
        if (android.os.SystemClock.uptimeMillis() - lastKeyAt[0] > FOCUS_LOSS_KEY_MS) return@LaunchedEffect
        upFromRows[0] = false
        val moved = heroFocus.tryRequestFocus()
        if (android.util.Log.isLoggable(FOCUS_LOG_TAG, android.util.Log.DEBUG)) android.util.Log.d(FOCUS_LOG_TAG, "home: Up from the rows reached the top bar; to the hero=$moved")
    }

    Column(
        Modifier
            .fillMaxSize()
            .onFocusChanged { screenFocused = it.hasFocus }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    lastKeyAt[0] = android.os.SystemClock.uptimeMillis()
                    upFromRows[0] = event.key == Key.DirectionUp && rowsFocused
                }
                false
            },
    ) {
        TopBar(
            onOpenSettings = actions.onOpenSettings,
            onOpenSearch = actions.onOpenSearch,
            onSurprise = actions.onSurprise,
            modifier = Modifier
                .onFocusChanged { topBarFocused = it.hasFocus }
                .padding(horizontal = SidePadding, vertical = if (rowsFocused) 12.dp else 18.dp),
            familyNight = state.familyNight,
            sleepAtMillis = state.sleepAtMillis,
            tab = state.tab,
            onSelectTab = actions.onSelectTab,
            onOpenBucket = actions.onOpenBucket,
            bucketCount = state.bucketIds.size,
            onAsk = if (state.aiEnabled) ({ actions.onAsk(null, null) }) else null,
            // Family night leaves personal files out, so their word is not offered either.
            onOpenRealDebrid = if (state.familyNight) null else actions.onOpenRealDebrid,
            onTogether = if (state.familyNight) null else actions.onTogether,
            profileName = if (state.profiles.size >= 2) {
                io.github.diamondrubinny.scary.core.profiles.Profiles.active(state.profiles, state.activeProfileId).name
                    .ifEmpty { stringResource(R.string.profile_default_name) }
            } else {
                null
            },
            onOpenProfiles = actions.onOpenProfiles,
            onOpenPeople = actions.onOpenPeople,
            onOpenBrowse = actions.onOpenBrowse,
            onOpenMyList = actions.onOpenMyList,
            onOpenFilmSeries = actions.onOpenFilmSeries,
        )
        // On a tablet or phone the hero scrolls away with the rows (first item below), so the rows get the room.
        val heroInRows = scaryLayout.narrow
        if (state.picking) {
            // Picking films for the bucket list: the hero gives way to what OK does now, and how many are in.
            PickingBanner(count = state.bucketIds.size, doneFocus = heroFocus, onDone = actions.onFinishPicking)
        } else if (!heroInRows) {
            Hero(
                movie = state.hero,
                isNightPick = state.hero != null && state.hero.id == state.nightPick?.id,
                language = language,
                primaryFocus = heroFocus,
                actions = actions,
                locked = state.hero?.let(state::isLocked) ?: false,
                trailer = trailer,
                compact = rowsFocused,
                findSources = findSources,
            )
        }
        if (state.catalogError) {
            EmptyState(
                title = stringResource(R.string.catalog_error_title),
                body = stringResource(R.string.msg_catalog_error),
                modifier = Modifier.padding(horizontal = SidePadding, vertical = 12.dp),
            )
        }
        // The focused row settles at the top of the rows, title and all; the cards inside keep the TV's own scrolling.
        CompositionLocalProvider(
            LocalBringIntoViewSpec provides rowsPivot,
            // While picking, each poster shows its place in the bucket list.
            LocalBucketNumber provides if (state.picking) state::bucketNumber else null,
        ) {
            // How long SCARY took, from opening, to draw its first rows: kept in Diagnostics, once per start.
            val startContext = androidx.compose.ui.platform.LocalContext.current
            LaunchedEffect(Unit) {
                withFrameNanos { }
                io.github.diamondrubinny.scary.stability.HealthLog.recordFirstRows(startContext)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onFocusChanged { rowsFocused = it.hasFocus }
                    .fadeTopEdge(RowsFade)
                    .testTag(HOME_ROWS_TAG),
                contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (heroInRows && !state.picking) {
                    item(key = HERO_KEY) {
                        Hero(
                            movie = state.hero,
                            isNightPick = state.hero != null && state.hero.id == state.nightPick?.id,
                            language = language,
                            primaryFocus = heroFocus,
                            actions = actions,
                            locked = state.hero?.let(state::isLocked) ?: false,
                            trailer = trailer,
                            findSources = findSources,
                        )
                    }
                }
                // Rows of one kind are built alike: telling the list lets it reuse one that scrolled away for the next.
                items(state.rows, key = { it.key }, contentType = { it::class }) { row ->
                    CompositionLocalProvider(LocalBringIntoViewSpec provides rowsScroll) {
                        Box(Modifier.bringIntoViewResponder(FromRowTitle)) {
                            HomeRowView(row, language, rowStates(row.key), restoreKey, restoreFocus, actions, state::isLocked, state::isWatched, showSetHome) {
                                heroAfterRow = row.key
                            }
                        }
                    }
                }
                item(key = CREDIT_KEY) {
                    Column(
                        Modifier.padding(horizontal = SidePadding, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CreditLine()
                        DataCredit()
                    }
                }
            }
        }
    }
}

@androidx.annotation.StringRes
private fun peopleRowTitle(role: PeopleBrowse.Role): Int =
    if (role == PeopleBrowse.Role.DIRECTOR) R.string.row_people_directors else R.string.row_people_actors

/**
 * A row of people (docs/PEOPLE_PLAN.md): the catalog's directors, or its actors, those with the most films here first.
 * OK on a card opens that person's page. The cards keep the row's place like any other card of the home screen.
 */
@Composable
private fun PeopleRowView(
    row: HomeRow.People,
    rowState: LazyListState,
    restoreKey: String?,
    restoreFocus: FocusRequester,
    actions: HomeActions,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SidePadding).padding(top = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BasicText(text = stringResource(peopleRowTitle(row.role)), style = ScaryType.RowTitle, modifier = Modifier.semantics { heading() })
            BasicText(
                stringResource(if (row.role == PeopleBrowse.Role.DIRECTOR) R.string.people_tab_directors else R.string.people_tab_actors),
                style = ScaryType.Caption,
            )
        }
        LazyRow(
            state = rowState,
            modifier = Modifier.testTag(rowTag(row.key)).sidewaysFocusStaysInside(),
            contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(row.people, key = { it.id }) { person ->
                val key = "${row.key}:${person.id}"
                PersonCard(
                    entry = person,
                    onClick = { actions.onOpenPersonPage(person.id) },
                    modifier = Modifier.width(PersonCardWidth),
                    focusRequester = restoreFocus.takeIf { key == restoreKey },
                    onFocused = { actions.onCardFocused(key, null) },
                )
            }
        }
    }
}

/** Test tag of the picking banner (bucket list). */
const val PICKING_BANNER_TAG = "pickingBanner"

/** In place of the hero while picking films for the bucket list: what OK does, how many are in, and "Done". */
@Composable
private fun PickingBanner(count: Int, doneFocus: FocusRequester, onDone: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = SidePadding, vertical = 8.dp)
            .fillMaxWidth()
            .testTag(PICKING_BANNER_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicText(
                stringResource(R.string.picking_title),
                style = ScaryType.Display.copy(fontSize = ScaryType.Display.fontSize * 0.6f),
                modifier = Modifier.semantics { heading() },
            )
            BasicText(stringResource(R.string.picking_hint), style = ScaryType.Body)
            BasicText(
                stringResource(R.string.picking_count, count),
                style = ScaryType.BodyStrong.copy(color = ScaryColors.Candle),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        ScaryButton(text = stringResource(R.string.picking_done), onClick = onDone, primary = true, focusRequester = doneFocus)
    }
}

/** Where the focused row's top (its title) settles in the rows: just below the faded top edge. */
private val RowTop = 24.dp

/** Rows scrolled past melt into the dark over this much, above the focused row's title. */
private val RowsFade = 20.dp

/**
 * A row asks the rows to show it from its title down to the focused card or chip, not the card alone: on a row with
 * two lines (moods and decades), the second line would otherwise push the title out of view.
 */
@OptIn(ExperimentalFoundationApi::class)
private object FromRowTitle : BringIntoViewResponder {
    override fun calculateRectForParent(localRect: Rect): Rect = Rect(localRect.left, 0f, localRect.right, localRect.bottom)

    // The row itself does not scroll vertically; its cards' own row handles the sideways part.
    override suspend fun bringChildIntoView(localRect: () -> Rect?) = Unit
}

/**
 * Scrolls the rows so the requested part (a row from its title down to the focus) starts [top] pixels below their
 * top, and the next row peeks in below. A part taller than the rows is scrolled just enough to show its bottom, where
 * the focus is.
 */
@OptIn(ExperimentalFoundationApi::class)
private class WholeRowInView(private val top: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        if (size <= containerSize - top) offset - top else offset + size - containerSize
}

@Composable
private fun Hero(
    movie: Movie?,
    isNightPick: Boolean,
    language: Language,
    primaryFocus: FocusRequester,
    actions: HomeActions,
    locked: Boolean,
    trailer: TrailerSettings,
    /** The rows have the focus: no synopsis and a smaller trailer, so the rows get the room. */
    compact: Boolean = false,
    findSources: Boolean = false,
) {
    if (scaryLayout.narrow) {
        // One column: the text and its buttons, full width; no trailer window beside it (and none playing by itself).
        HeroText(movie, isNightPick, language, primaryFocus, actions, Modifier.padding(horizontal = SidePadding).fillMaxWidth(), fillHeight = false, findSources = findSources)
        return
    }
    val height by animateDpAsState(
        targetValue = if (compact) HeroCompactHeight else HeroHeight,
        animationSpec = if (LocalReduceMotion.current) snap() else tween(HERO_RESIZE_MS),
        label = "heroHeight",
    )
    // The trailer window sits on the far side from the text (right in English, left in Hebrew and Arabic), so nothing
    // ever covers it, as YouTube requires.
    Row(
        modifier = Modifier
            .padding(horizontal = SidePadding)
            .fillMaxWidth()
            .height(height),
        verticalAlignment = Alignment.Bottom,
    ) {
        HeroText(movie, isNightPick, language, primaryFocus, actions, Modifier.fillMaxWidth(0.62f), showSynopsis = !compact, findSources = findSources)
        Spacer(Modifier.weight(1f))
        if (movie != null) {
            AutoTrailer(movie = movie, locked = locked, settings = trailer, playerSize = if (compact) HeroTrailerCompactSize else HeroTrailerSize)
        }
    }
}

private val HeroHeight = 212.dp

/** Title, details and buttons without the synopsis, beside the smaller trailer. */
private val HeroCompactHeight = 164.dp

private const val HERO_RESIZE_MS = 180

/** 16:9, and 608 x 342 pixels on a 1080p TV: above YouTube's 200 x 200 minimum. */
private val HeroTrailerSize = DpSize(304.dp, 171.dp)

/** 16:9 while the rows have the focus: 576 x 324 pixels at 1080p, 384 x 216 even on a 720p TV. */
private val HeroTrailerCompactSize = DpSize(288.dp, 162.dp)

@Composable
private fun HeroText(
    movie: Movie?,
    isNightPick: Boolean,
    language: Language,
    primaryFocus: FocusRequester,
    actions: HomeActions,
    modifier: Modifier,
    showSynopsis: Boolean = true,
    /** Fills the hero's fixed height (the TV layout); false in one column, where it is as tall as its text. */
    fillHeight: Boolean = true,
    findSources: Boolean = false,
) {
    Column(
        modifier = if (fillHeight) modifier.fillMaxHeight() else modifier,
        verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.Bottom),
    ) {
        if (movie == null) return@Column
        BasicText(
            text = when {
                !isNightPick -> subgenreLine(movie)
                movie.isSeries -> stringResource(R.string.night_pick_series)
                else -> stringResource(R.string.night_pick)
            },
            style = ScaryType.Eyebrow,
        )
        // The text block yields space first, so the buttons below always keep their full height,
        // even when a longer language wraps the synopsis to two lines.
        Column(
            modifier = if (fillHeight) Modifier.weight(1f, fill = false) else Modifier,
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.Bottom),
        ) {
            BasicText(
                text = movie.displayTitle(language),
                // Titles are often English inside the Hebrew UI: "28 Days Later" must not become "Days Later 28".
                style = ScaryType.Display.mixedLanguage(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = ScaryType.DisplayFit,
                // The title comes out of the dark, trembles, its light dips twice, and a smaller shiver returns every
                // few seconds (fx Chill): again for each new film. Still when effects are off or the TV removes animations.
                modifier = Modifier.semantics { heading() }.chill(movie.id).testTag(HERO_TITLE_TAG),
            )
            MovieMeta(movie)
            // The film page always has it; here it gives way to the rows while they have the focus. Only in the
            // viewer's own language (Noir 2): two English lines in a Hebrew screen read worse than the kind of horror
            // and the fear level already above, and the film's page still shows whatever text there is.
            val synopsis = if (showSynopsis) movie.synopsisIn(language) else null
            if (synopsis != null) {
                BasicText(
                    text = synopsis,
                    style = ScaryType.Body.mixedLanguage(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // On a narrow screen the buttons wrap to a second line rather than being cut.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 4.dp),
        ) {
            if (findSources) {
                ScaryButton(
                    text = stringResource(R.string.rd_sources_find),
                    onClick = { actions.onFindSources(movie) },
                    primary = true,
                    focusRequester = primaryFocus,
                    modifier = Modifier.testTag(HERO_FIND_SOURCES_TAG),
                )
            } else {
                ScaryButton(
                    text = stringResource(R.string.action_watch_app),
                    onClick = { actions.onWatch(movie) },
                    primary = true,
                    focusRequester = primaryFocus,
                )
            }
            ScaryButton(stringResource(R.string.action_trailer), onClick = { actions.onTrailer(movie) })
            ScaryButton(stringResource(R.string.action_details), onClick = { actions.onOpenDetails(movie) })
        }
    }
}

@Composable
private fun HomeRowView(
    row: HomeRow,
    language: Language,
    rowState: LazyListState,
    restoreKey: String?,
    restoreFocus: FocusRequester,
    actions: HomeActions,
    isLocked: (Movie) -> Boolean,
    isWatched: (Movie) -> Boolean,
    showSetHome: Boolean,
    /** This row is about to go away by the viewer's own action (its last film removed, or dismissed). */
    onRowGone: () -> Unit,
) {
    // The menu of a "Continue watching" card (its item, and whether it is the last of its row), while it is open.
    var continueMenu by remember { mutableStateOf<Pair<ContinueItem, Boolean>?>(null) }
    continueMenu?.let { (item, lastInRow) ->
        ContinueMenu(
            item = item,
            language = language,
            onFinish = { markWatched ->
                continueMenu = null
                if (lastInRow) onRowGone()
                actions.onFinishContinue(item, markWatched)
            },
            onNotForMe = {
                continueMenu = null
                if (lastInRow) onRowGone()
                actions.onNotForMeContinue(item)
            },
            onMyList = item.movie?.let { movie -> { continueMenu = null; actions.onToggleMyList(movie) } },
            onDismiss = { continueMenu = null },
        )
    }
    // Holding OK on a My list card removes it: the card that takes its place gets the focus, so the next one can go too.
    val neighbourFocus = remember { FocusRequester() }
    var removedAt by remember { mutableIntStateOf(-1) }
    var refocusAt by remember { mutableIntStateOf(-1) }
    if (row is HomeRow.MyList) {
        val ids = row.movies.map { it.id }
        LaunchedEffect(ids) {
            if (removedAt < 0) return@LaunchedEffect
            refocusAt = removedAt.coerceAtMost(ids.lastIndex)
            removedAt = -1
            withFrameNanos { }
            neighbourFocus.tryRequestFocus()
            refocusAt = -1
        }
    }
    if (row is HomeRow.Moods) {
        MoodsRowView(row, rowState, restoreKey, restoreFocus, actions, isLocked, isWatched)
        return
    }
    if (row is HomeRow.TimePlan) {
        TimePlanRowView(row, rowState, restoreKey, restoreFocus, actions, isLocked, isWatched)
        return
    }
    if (row is HomeRow.TasteInvite) {
        TasteInviteView(row, restoreKey, restoreFocus, actions, onRowGone)
        return
    }
    if (row is HomeRow.AskAi) {
        AskAiRowView(row, rowState, restoreKey, restoreFocus, actions)
        return
    }
    if (row is HomeRow.People) {
        PeopleRowView(row, rowState, restoreKey, restoreFocus, actions)
        return
    }
    if (row is HomeRow.Collection) {
        // Endless online rows: ask for the next page while there are still plenty of cards to go, and again each time a
        // page arrives while the viewer is still near the end, so the row keeps ahead of the remote without a pause.
        val onNearEnd by rememberUpdatedState(actions.onNearRowEnd)
        LaunchedEffect(rowState, row.key) {
            snapshotFlow { (rowState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1) to rowState.layoutInfo.totalItemsCount }
                .collect { (last, size) -> if (last >= 0 && last >= size - LOAD_AHEAD) onNearEnd(row.key) }
        }
    }
    val title = when (row) {
        is HomeRow.ContinueWatching -> stringResource(R.string.row_continue)
        is HomeRow.StremioContinue -> stringResource(R.string.row_stremio_continue)
        is HomeRow.Recent -> stringResource(R.string.row_recent)
        is HomeRow.MyList -> stringResource(R.string.row_my_list)
        is HomeRow.Apps -> stringResource(R.string.row_apps)
        is HomeRow.Collection -> row.collection.title(language)
        is HomeRow.Seasonal -> stringResource(row.season.titleRes())
        is HomeRow.Moods -> stringResource(R.string.row_moods)
        is HomeRow.TimePlan -> stringResource(R.string.row_time)
        is HomeRow.BecauseYouLoved -> stringResource(R.string.row_because_loved, row.because.displayTitle(language))
        is HomeRow.BecauseYouWatched -> stringResource(R.string.row_because_watched, row.because.displayTitle(language))
        is HomeRow.Watched -> stringResource(R.string.row_watched)
        is HomeRow.NowOut -> stringResource(R.string.row_now_out)
        is HomeRow.TasteInvite -> stringResource(R.string.taste_title)
        is HomeRow.AskAi -> stringResource(R.string.ai_title)
        is HomeRow.People -> stringResource(peopleRowTitle(row.role))
    }
    Column {
        // Noir: while the focus is in a row of films, its far end says where in the row it is ("03 / 150").
        var focusedAt by remember(row.key) { mutableIntStateOf(-1) }
        var rowFocused by remember(row.key) { mutableStateOf(false) }
        val counted = when (row) {
            is HomeRow.NowOut -> row.movies.size
            is HomeRow.Collection -> row.movies.size
            is HomeRow.BecauseYouLoved -> row.movies.size
            is HomeRow.BecauseYouWatched -> row.movies.size
            is HomeRow.Watched -> row.movies.size
            is HomeRow.Seasonal -> row.movies.size
            else -> 0
        }
        Row(
            // A little air above: the focus outline of the buttons over the first row is drawn outside them.
            modifier = Modifier.fillMaxWidth().padding(horizontal = SidePadding).padding(top = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BasicText(text = title, style = ScaryType.RowTitle, modifier = Modifier.semantics { heading() })
            // The only row a movie leaves by holding OK: say so where it matters.
            if (row is HomeRow.MyList) BasicText(stringResource(R.string.my_list_hint), style = ScaryType.Caption)
            if (row is HomeRow.ContinueWatching) BasicText(stringResource(R.string.continue_hint), style = ScaryType.Caption)
            if (counted > 0) {
                Spacer(Modifier.weight(1f))
                // Read inside the counter only: moving along a row redraws these few digits, not the row.
                RowCounter(at = { focusedAt }, shown = { rowFocused }, total = counted)
            }
        }
        LazyRow(
            state = rowState,
            modifier = Modifier.testTag(rowTag(row.key)).onFocusChanged { rowFocused = it.hasFocus }.sidewaysFocusStaysInside(),
            // Vertical padding leaves room for the focused card to grow without clipping.
            contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (row) {
                is HomeRow.ContinueWatching -> items(row.items, key = { it.entry.key }) { item ->
                    val key = "${row.key}:${item.entry.key}"
                    ContinueCard(
                        item = item,
                        language = language,
                        onClick = { actions.onContinue(item.entry) },
                        // Holding OK: "watched it" (marks the film and takes the card out), or only out of the row.
                        onLongClick = { continueMenu = item to (row.items.size == 1) },
                        onFocused = { actions.onCardFocused(key, item.movie?.id) },
                        focusRequester = restoreFocus.takeIf { key == restoreKey },
                    )
                }
                is HomeRow.StremioContinue -> items(row.items, key = { it.entry.key }) { item ->
                    val key = "${row.key}:${item.entry.key}"
                    val movie = item.movie
                    ContinueCard(
                        item = item,
                        language = language,
                        // The film's page: "Watch in SCARY Web" there opens the film, a series on the episode the viewer stopped at.
                        onClick = { movie?.let(actions.onOpenDetails) },
                        onLongClick = { continueMenu = item to (row.items.size == 1) },
                        onFocused = { actions.onCardFocused(key, movie?.id) },
                        focusRequester = restoreFocus.takeIf { key == restoreKey },
                    )
                }
                is HomeRow.Recent -> items(row.movies, key = { it.id }) { movie ->
                    val key = "${row.key}:${movie.id}"
                    WideMovieCard(
                        movie = movie,
                        locked = isLocked(movie),
                        watched = isWatched(movie),
                        onClick = { actions.onOpenDetails(movie) },
                        onLongClick = { actions.onToggleMyList(movie) },
                        onFocused = { actions.onCardFocused(key, movie.id) },
                        focusRequester = restoreFocus.takeIf { key == restoreKey },
                    )
                }
                is HomeRow.MyList -> itemsIndexed(row.movies, key = { _, movie -> movie.id }) { index, movie ->
                    val key = "${row.key}:${movie.id}"
                    PosterCard(
                        movie = movie,
                        locked = isLocked(movie),
                        watched = isWatched(movie),
                        onClick = { actions.onOpenDetails(movie) },
                        onLongClick = {
                            if (row.movies.size == 1) onRowGone() else removedAt = index
                            actions.onToggleMyList(movie)
                        },
                        onFocused = { actions.onCardFocused(key, movie.id) },
                        focusRequester = when {
                            index == refocusAt -> neighbourFocus
                            key == restoreKey -> restoreFocus
                            else -> null
                        },
                    )
                }
                is HomeRow.Apps -> items(
                    (if (showSetHome) listOf(AppTile.SetAsHome) else emptyList()) + row.tiles,
                    key = { it.key },
                ) { tile ->
                    val key = "${row.key}:${tile.key}"
                    AppTileCard(
                        tile = tile,
                        onClick = { actions.onTile(tile) },
                        onFocused = { actions.onCardFocused(key, null) },
                        focusRequester = restoreFocus.takeIf { key == restoreKey },
                    )
                }
                is HomeRow.Moods, is HomeRow.TimePlan, is HomeRow.TasteInvite, is HomeRow.AskAi, is HomeRow.People -> Unit
                is HomeRow.Collection, is HomeRow.Seasonal, is HomeRow.BecauseYouLoved, is HomeRow.BecauseYouWatched,
                is HomeRow.Watched, is HomeRow.NowOut -> itemsIndexed(
                    when (row) {
                        is HomeRow.NowOut -> row.movies
                        is HomeRow.Collection -> row.movies
                        is HomeRow.BecauseYouLoved -> row.movies
                        is HomeRow.BecauseYouWatched -> row.movies
                        is HomeRow.Watched -> row.movies
                        else -> (row as HomeRow.Seasonal).movies
                    },
                    key = { _, movie -> movie.id },
                ) { index, movie ->
                    val key = "${row.key}:${movie.id}"
                    PosterCard(
                        movie = movie,
                        locked = isLocked(movie),
                        watched = isWatched(movie),
                        onClick = { actions.onOpenDetails(movie) },
                        onLongClick = { actions.onToggleMyList(movie) },
                        onFocused = {
                            focusedAt = index
                            actions.onCardFocused(key, movie.id)
                        },
                        focusRequester = restoreFocus.takeIf { key == restoreKey },
                    )
                }
            }
        }
    }
}

/** The "03 / 150" at the far end of a row of films while the focus is in it. */
const val ROW_COUNTER_TAG = "rowCounter"

@Composable
private fun RowCounter(at: () -> Int, shown: () -> Boolean, total: Int) {
    val index = at()
    if (!shown() || index !in 0 until total) return
    BasicText(
        // Left to right in every language; a screen reader hears each card's own name, not this.
        text = "\u2066%02d / %d\u2069".format(java.util.Locale.ROOT, index + 1, total),
        style = ScaryType.Caption,
        maxLines = 1,
        modifier = Modifier.testTag(ROW_COUNTER_TAG).clearAndSetSemantics { },
    )
}

/** Rows scrolled past the top melt into the dark instead of showing as a cut strip under the hero. */
private fun Modifier.fadeTopEdge(height: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.45f to Color.Transparent,
                1f to Color.Black,
                startY = 0f,
                endY = height.toPx(),
            ),
            blendMode = BlendMode.DstIn,
        )
    }

@Composable
fun subgenreLine(movie: Movie): String {
    val genre = stringResource(movie.genre.labelRes())
    val subs = movie.subgenres.map { stringResource(it.labelRes()) }
    // A series says so first: "Series · Horror · Ghost".
    val kind = if (movie.isSeries) listOf(stringResource(R.string.series_tag)) else emptyList()
    return (kind + listOf(genre) + subs).joinToString(" · ")
}

/**
 * The shape of the home screen while the library loads: hero lines and two rows of cards, pulsing slowly
 * (about once every 1.4 seconds, far from flashing; still when motion is reduced). TalkBack hears "Loading".
 */
@Composable
fun LoadingView(modifier: Modifier = Modifier) {
    val loading = stringResource(R.string.loading)
    val pulse = if (LocalReduceMotion.current) {
        { SKELETON_ALPHA_MIN }
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val alpha = transition.animateFloat(
            initialValue = SKELETON_ALPHA_MIN,
            targetValue = SKELETON_ALPHA_MAX,
            animationSpec = infiniteRepeatable(tween(SKELETON_PULSE_MS), RepeatMode.Reverse),
            label = "skeletonAlpha",
        );
        { alpha.value }
    }
    Column(
        modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {
                contentDescription = loading
                liveRegion = LiveRegionMode.Polite
            }
            .graphicsLayer { alpha = pulse() }
            .padding(horizontal = SidePadding),
    ) {
        Spacer(Modifier.height(150.dp))
        SkeletonBlock(Modifier.width(140.dp).height(16.dp))
        Spacer(Modifier.height(14.dp))
        SkeletonBlock(Modifier.width(460.dp).height(64.dp))
        Spacer(Modifier.height(14.dp))
        SkeletonBlock(Modifier.width(380.dp).height(18.dp))
        Spacer(Modifier.height(10.dp))
        SkeletonBlock(Modifier.width(560.dp).height(18.dp))
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SkeletonBlock(Modifier.width(190.dp).height(48.dp))
            SkeletonBlock(Modifier.width(120.dp).height(48.dp))
            SkeletonBlock(Modifier.width(120.dp).height(48.dp))
        }
        Spacer(Modifier.height(40.dp))
        repeat(2) {
            SkeletonBlock(Modifier.width(180.dp).height(20.dp))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(SKELETON_CARDS) { SkeletonBlock(Modifier.width(104.dp).height(156.dp)) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SkeletonBlock(modifier: Modifier) {
    Box(modifier.background(ScaryColors.Crypt, RoundedCornerShape(4.dp)))
}

/** Cards from the end of a row at which its next page starts loading. */
private const val LOAD_AHEAD = 20

private const val SKELETON_ALPHA_MIN = 0.45f
private const val SKELETON_ALPHA_MAX = 0.9f
private const val SKELETON_PULSE_MS = 700
private const val SKELETON_CARDS = 12

/**
 * "What do you feel like tonight?": a row of mood chips, and under it the decades. Choosing a mood, a decade or
 * both shows their movies in a row below; choosing the same chip again clears it.
 */
@Composable
private fun MoodsRowView(
    row: HomeRow.Moods,
    chipState: LazyListState,
    restoreKey: String?,
    restoreFocus: FocusRequester,
    actions: HomeActions,
    isLocked: (Movie) -> Boolean,
    isWatched: (Movie) -> Boolean,
) {
    val movieState = rememberLazyListState()
    LaunchedEffect(row.selected, row.decade) { movieState.scrollToItem(0) }
    val anyChosen = row.selected != null || row.decade != null
    Column {
        BasicText(
            text = stringResource(R.string.row_moods),
            style = ScaryType.RowTitle,
            modifier = Modifier
                .padding(horizontal = SidePadding)
                .semantics { heading() },
        )
        LazyRow(
            state = chipState,
            modifier = Modifier.sidewaysFocusStaysInside(),
            contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(Mood.entries, key = { it.key }) { mood ->
                val key = "${row.key}:chip:${mood.key}"
                MoodChip(
                    label = stringResource(mood.labelRes()),
                    selected = mood == row.selected,
                    onClick = { actions.onMood(mood) },
                    onFocused = { actions.onCardFocused(key, null) },
                    focusRequester = restoreFocus.takeIf { key == restoreKey },
                )
            }
        }
        if (row.decades.isNotEmpty()) {
            BasicText(
                text = stringResource(R.string.row_decades),
                style = ScaryType.Caption,
                modifier = Modifier.padding(horizontal = SidePadding),
            )
            LazyRow(
                modifier = Modifier.sidewaysFocusStaysInside(),
                contentPadding = PaddingValues(horizontal = SidePadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(row.decades, key = { it }) { decade ->
                    val key = "${row.key}:decade:$decade"
                    MoodChip(
                        label = stringResource(R.string.decade_label, decade),
                        selected = decade == row.decade,
                        onClick = { actions.onDecade(decade) },
                        onFocused = { actions.onCardFocused(key, null) },
                        focusRequester = restoreFocus.takeIf { key == restoreKey },
                    )
                }
            }
        }
        // Horror studios TMDB knows by name (docs/TMDB_PEOPLE_STUDIOS_PLAN.md): there only with the viewer's TMDB key.
        val studios = LocalStudios.current
        if (studios.isNotEmpty()) {
            BasicText(
                text = stringResource(R.string.studios_title),
                style = ScaryType.Caption,
                modifier = Modifier.padding(horizontal = SidePadding),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = SidePadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag(STUDIOS_ROW_TAG).sidewaysFocusStaysInside(),
            ) {
                items(studios, key = { it.second }) { (studio, id) ->
                    val key = "${row.key}:studio:$id"
                    MoodChip(
                        label = studio.label,
                        selected = false,
                        onClick = { actions.onStudio(id, studio.query) },
                        onFocused = { actions.onCardFocused(key, null) },
                        focusRequester = restoreFocus.takeIf { key == restoreKey },
                    )
                }
            }
        }
        if (anyChosen && row.movies.isEmpty()) {
            // Family night or the parental limits can leave a mood with nothing to show; so can a mood and a decade
            // that share no movie.
            EmptyState(
                title = stringResource(R.string.mood_empty_title),
                body = stringResource(if (row.selected != null && row.decade != null) R.string.mood_empty_combo else R.string.mood_empty_body),
                modifier = Modifier.padding(horizontal = SidePadding, vertical = 8.dp),
            )
        }
        if (anyChosen && row.movies.isNotEmpty()) {
            LazyRow(
                state = movieState,
                modifier = Modifier.sidewaysFocusStaysInside(),
                contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(row.movies, key = { it.id }) { movie ->
                    val key = "${row.key}:${movie.id}"
                    PosterCard(
                        movie = movie,
                        locked = isLocked(movie),
                        watched = isWatched(movie),
                        onClick = { actions.onOpenDetails(movie) },
                        onLongClick = { actions.onToggleMyList(movie) },
                        onFocused = { actions.onCardFocused(key, movie.id) },
                        focusRequester = restoreFocus.takeIf { key == restoreKey },
                    )
                }
            }
        }
    }
}

/**
 * "How much time do you have?": four chips, and for the chosen one the films that fit (up to 90 minutes, up to two
 * hours), or a lineup to watch in order (a double feature, a marathon) with its total length.
 */
@Composable
private fun TimePlanRowView(
    row: HomeRow.TimePlan,
    chipState: LazyListState,
    restoreKey: String?,
    restoreFocus: FocusRequester,
    actions: HomeActions,
    isLocked: (Movie) -> Boolean,
    isWatched: (Movie) -> Boolean,
) {
    val movieState = rememberLazyListState()
    LaunchedEffect(row.selected) { movieState.scrollToItem(0) }
    val plan = row.plan
    Column {
        BasicText(
            text = stringResource(R.string.row_time),
            style = ScaryType.RowTitle,
            modifier = Modifier
                .padding(horizontal = SidePadding)
                .semantics { heading() },
        )
        LazyRow(
            state = chipState,
            modifier = Modifier.sidewaysFocusStaysInside(),
            contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(TimeBudget.entries, key = { it.key }) { budget ->
                val key = "${row.key}:chip:${budget.key}"
                MoodChip(
                    label = stringResource(budget.labelRes()),
                    selected = budget == row.selected,
                    onClick = { actions.onTimeBudget(budget) },
                    onFocused = { actions.onCardFocused(key, null) },
                    focusRequester = restoreFocus.takeIf { key == restoreKey },
                )
            }
        }
        if (plan != null && plan.movies.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.mood_empty_title),
                body = stringResource(R.string.time_empty),
                modifier = Modifier.padding(horizontal = SidePadding, vertical = 8.dp),
            )
        }
        if (plan != null && plan.movies.isNotEmpty()) {
            if (plan.budget.isLineup) {
                BasicText(
                    text = stringResource(R.string.time_lineup, hoursAndMinutes(plan.totalMinutes)),
                    style = ScaryType.Caption,
                    modifier = Modifier.padding(horizontal = SidePadding),
                )
            }
            LazyRow(
                state = movieState,
                modifier = Modifier.sidewaysFocusStaysInside(),
                contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(plan.movies, key = { _, movie -> movie.id }) { index, movie ->
                    val key = "${row.key}:${movie.id}"
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // A lineup is watched in order: the number says which comes when.
                        if (plan.budget.isLineup) {
                            BasicText(
                                text = stringResource(R.string.time_order, index + 1),
                                style = ScaryType.Label.copy(color = ScaryColors.Candle),
                            )
                        }
                        PosterCard(
                            movie = movie,
                            locked = isLocked(movie),
                            watched = isWatched(movie),
                            onClick = { actions.onOpenDetails(movie) },
                            onLongClick = { actions.onToggleMyList(movie) },
                            onFocused = { actions.onCardFocused(key, movie.id) },
                            focusRequester = restoreFocus.takeIf { key == restoreKey },
                        )
                    }
                }
            }
        }
    }
}

/** Test tag of the home screen's "Ask SCARY" row. */
const val ASK_AI_ROW_TAG = "askAiRow"

/** "Ask SCARY ✦": one press asks for something specific; the last chip opens the screen to ask in one's own words. */
@Composable
private fun AskAiRowView(
    row: HomeRow.AskAi,
    chipState: LazyListState,
    restoreKey: String?,
    restoreFocus: FocusRequester,
    actions: HomeActions,
) {
    Column(Modifier.testTag(ASK_AI_ROW_TAG)) {
        Row(
            modifier = Modifier.padding(horizontal = SidePadding),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BasicText(stringResource(R.string.ai_title), style = ScaryType.RowTitle, modifier = Modifier.semantics { heading() })
            BasicText(stringResource(R.string.ai_row_hint), style = ScaryType.Caption)
        }
        LazyRow(
            state = chipState,
            modifier = Modifier.sidewaysFocusStaysInside(),
            contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(AiChip.entries, key = { it.key }) { chip ->
                val key = "${row.key}:${chip.key}"
                val prompt = stringResource(chip.promptRes())
                MoodChip(
                    label = stringResource(chip.labelRes()),
                    selected = false,
                    onClick = { actions.onAsk(chip, prompt) },
                    onFocused = { actions.onCardFocused(key, null) },
                    focusRequester = restoreFocus.takeIf { key == restoreKey },
                )
            }
            item(key = "own") {
                val key = "${row.key}:own"
                MoodChip(
                    label = stringResource(R.string.ai_chip_own),
                    selected = true,
                    onClick = { actions.onAsk(null, null) },
                    onFocused = { actions.onCardFocused(key, null) },
                    focusRequester = restoreFocus.takeIf { key == restoreKey },
                )
            }
        }
    }
}

/** Test tag of the home screen's "What do you love?" invitation. */
const val TASTE_INVITE_TAG = "tasteInvite"

/** "What do you love?" for a viewer SCARY knows little about yet: pick a few films, or "Not now". */
@Composable
private fun TasteInviteView(
    row: HomeRow.TasteInvite,
    restoreKey: String?,
    restoreFocus: FocusRequester,
    actions: HomeActions,
    onRowGone: () -> Unit,
) {
    val pickKey = "${row.key}:pick"
    val laterKey = "${row.key}:later"
    Column(
        modifier = Modifier
            .padding(horizontal = SidePadding)
            .paneWidth(scaryLayout, 0.7f)
            .testTag(TASTE_INVITE_TAG),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicText(stringResource(R.string.taste_title), style = ScaryType.RowTitle, modifier = Modifier.semantics { heading() })
        BasicText(stringResource(R.string.taste_invite_body), style = ScaryType.Body)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 6.dp).sidewaysFocusStaysInside()) {
            ScaryButton(
                text = stringResource(R.string.taste_invite_pick),
                onClick = actions.onOpenTastePicker,
                primary = true,
                focusRequester = restoreFocus.takeIf { pickKey == restoreKey },
                modifier = Modifier.onFocusChanged { if (it.isFocused) actions.onCardFocused(pickKey, null) },
            )
            ScaryButton(
                text = stringResource(R.string.taste_invite_later),
                onClick = {
                    onRowGone()
                    actions.onDismissTasteInvite()
                },
                focusRequester = restoreFocus.takeIf { laterKey == restoreKey },
                modifier = Modifier.onFocusChanged { if (it.isFocused) actions.onCardFocused(laterKey, null) },
            )
        }
    }
}

/** 292 minutes as "4:52". */
fun hoursAndMinutes(minutes: Int): String = "%d:%02d".format(java.util.Locale.ROOT, minutes / 60, minutes % 60)

@Composable
internal fun MoodChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onFocused: () -> Unit,
    focusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    FocusSurface(
        onClick = onClick,
        onFocusChanged = { if (it) onFocused() },
        modifier = (if (focusRequester != null) modifier.focusRequester(focusRequester) else modifier)
            .semantics { this.selected = selected },
        // Noir: a chip is a word in a hairline frame. The chosen one has a bone frame and bone words (and says so to
        // TalkBack); the focus is the outline, as everywhere.
        shape = RoundedCornerShape(4.dp),
        focusedScale = 1.04f,
        containerColor = Color.Transparent,
        borderColor = if (selected) ScaryColors.Bone else ScaryColors.Line,
    ) { focused ->
        BasicText(
            text = label,
            style = ScaryType.Label.copy(color = if (focused || selected) ScaryColors.Bone else ScaryColors.Ash),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 22.dp, vertical = 10.dp),
        )
    }
}

/** Test tags of the "Continue watching" card's menu. */
const val CONTINUE_MENU_TAG = "continueMenu"
const val CONTINUE_MENU_WATCHED_TAG = "continueMenuWatched"
const val CONTINUE_MENU_REMOVE_TAG = "continueMenuRemove"
const val CONTINUE_MENU_NOT_FOR_ME_TAG = "continueMenuNotForMe"

/**
 * Holding OK on a "Continue watching" card: "Watched it" marks the film as watched and takes the card out of the row,
 * "Not for me" takes it out and marks the film so it is not shown again, "Only remove" takes it out, and My list is one
 * press away. For a card from the Stremio account the menu says that
 * nothing changes in Stremio itself; for one of the viewer's own files, that only the saved spot is forgotten.
 */
@Composable
private fun ContinueMenu(
    item: ContinueItem,
    language: Language,
    onFinish: (markWatched: Boolean) -> Unit,
    onNotForMe: () -> Unit,
    onMyList: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val first = remember { FocusRequester() }
    val fromStremio = item.entry.key.startsWith("s:")
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { first.requestFocus() }
        }
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .background(ScaryColors.Crypt, RoundedCornerShape(4.dp))
                .padding(22.dp)
                .testTag(CONTINUE_MENU_TAG),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText(
                item.movie?.displayTitle(language) ?: item.entry.name,
                style = ScaryType.Title.mixedLanguage(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            // A file with no film SCARY knows has nothing to mark as watched.
            if (item.movie != null) {
                ScaryButton(
                    stringResource(R.string.continue_menu_watched),
                    onClick = { onFinish(true) },
                    primary = true,
                    focusRequester = first,
                    modifier = Modifier.testTag(CONTINUE_MENU_WATCHED_TAG),
                )
            }
            // Started and not worth finishing: only a film SCARY knows can be marked.
            if (item.movie != null) {
                ScaryButton(
                    stringResource(R.string.continue_menu_not_for_me),
                    onClick = onNotForMe,
                    modifier = Modifier.testTag(CONTINUE_MENU_NOT_FOR_ME_TAG),
                )
            }
            ScaryButton(
                stringResource(R.string.continue_menu_remove),
                onClick = { onFinish(false) },
                focusRequester = first.takeIf { item.movie == null },
                modifier = Modifier.testTag(CONTINUE_MENU_REMOVE_TAG),
            )
            if (onMyList != null) ScaryButton(stringResource(R.string.continue_menu_my_list), onClick = onMyList)
            ScaryButton(stringResource(R.string.pin_cancel), onClick = onDismiss)
            BasicText(
                stringResource(if (fromStremio) R.string.continue_menu_note_stremio else R.string.continue_menu_note_file),
                style = ScaryType.Caption.copy(color = ScaryColors.Ash),
            )
        }
    }
}
