// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.catalog.PeopleBrowse
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.ui.components.EmptyState
import io.github.diamondrubinny.scary.ui.components.PosterCard
import io.github.diamondrubinny.scary.ui.components.ScaryButton
import io.github.diamondrubinny.scary.ui.components.tryRequestFocus
import io.github.diamondrubinny.scary.ui.home.PersonPageUi
import io.github.diamondrubinny.scary.ui.home.SidePadding
import io.github.diamondrubinny.scary.ui.person.PERSON_SCREEN_TAG
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import io.github.diamondrubinny.scary.ui.theme.mixedLanguage
import io.github.diamondrubinny.scary.ui.theme.scaryLayout
import java.util.Locale

/** Test tags of a person's page. Its root carries [PERSON_SCREEN_TAG]: it is the person's screen wherever it is opened from. */
const val PERSON_PAGE_NAME_TAG = "personPageName"
const val PERSON_PAGE_DIRECTED_TAG = "personPageDirected"
const val PERSON_PAGE_ACTED_TAG = "personPageActed"
const val PERSON_PAGE_MORE_TAG = "personPageMore"

private val FilmWidth = 104.dp
private val PageAvatar = 96.dp

/** Where a person's page was left, so a visit to one of its films comes back to the same place. */
class PersonPageScroll {
    val page = LazyListState()
    val directed = LazyListState()
    val acted = LazyListState()
}

/**
 * A director's or an actor's page (docs/PEOPLE_PLAN.md): the films of the catalog they directed and the ones they
 * acted in, newest first or best rated first, with how many the viewer has watched. Everything here is on the TV
 * already; with the viewer's TMDB key, [onMoreFromTmdb] leads to their films beyond the catalog. [ui] is null, or
 * another person's, for the moment it takes to work out: the page asks for its own ([onLoad]).
 */
@Composable
fun PersonPageScreen(
    id: String,
    ui: PersonPageUi?,
    /** Asks for this person's page; with an order, in that order. */
    onLoad: (PeopleBrowse.FilmSort?) -> Unit,
    onOpenMovie: (Movie) -> Unit,
    language: Language,
    isLocked: (Movie) -> Boolean = { false },
    isWatched: (Movie) -> Boolean = { false },
    scroll: PersonPageScroll = remember { PersonPageScroll() },
    /** The film opened from this page, if any: coming back from it, the focus lands on its card. */
    returnTo: String? = null,
    /** With the viewer's TMDB key: the person's films beyond the catalog. None when null. */
    onMoreFromTmdb: ((String) -> Unit)? = null,
    /** The top bar, with "People" as the current place. */
    topBar: @Composable () -> Unit = {},
) {
    LaunchedEffect(id) { onLoad(null) }
    val shown = ui?.takeIf { it.id == id }
    val page = shown?.page
    val sort = shown?.sort ?: PeopleBrowse.FilmSort.YEAR
    val firstFocus = remember { FocusRequester() }
    val returnFocus = remember { FocusRequester() }
    // Once the films are there: back on the card the viewer came from, else on the first one. A new order keeps the
    // focus where it is, on its chip.
    LaunchedEffect(page != null) {
        if (page == null) return@LaunchedEffect
        withFrameNanos { }
        if (!returnFocus.tryRequestFocus()) firstFocus.tryRequestFocus()
    }
    Column(Modifier.fillMaxSize().testTag(PERSON_SCREEN_TAG)) {
        topBar()
        if (page == null) {
            if (shown != null && !shown.loading) {
                // Family night, the parental lock's shelves or films turned away can leave a person with nothing to show.
                EmptyState(
                    title = stringResource(R.string.person_page_empty_title),
                    body = stringResource(R.string.person_page_empty_body),
                    modifier = Modifier.padding(horizontal = SidePadding, vertical = 24.dp),
                )
            }
        } else {
            val first = (page.directed.firstOrNull() ?: page.acted.firstOrNull())?.id
            val focusFor: (Movie, Boolean) -> FocusRequester? = { movie, firstRow ->
                when {
                    movie.id == returnTo -> returnFocus
                    firstRow && movie.id == first -> firstFocus
                    else -> null
                }
            }
            LazyColumn(state = scroll.page, modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                item(key = "header") { Header(page, sort, onLoad, onMoreFromTmdb) }
                if (page.directed.isNotEmpty()) {
                    item(key = "directed") {
                        FilmsRow(
                            title = stringResource(R.string.person_page_directed),
                            films = page.directed,
                            state = scroll.directed,
                            language = language,
                            onOpenMovie = onOpenMovie,
                            isLocked = isLocked,
                            isWatched = isWatched,
                            focusFor = { movie -> focusFor(movie, true) },
                            tag = PERSON_PAGE_DIRECTED_TAG,
                        )
                    }
                }
                if (page.acted.isNotEmpty()) {
                    item(key = "acted") {
                        FilmsRow(
                            title = stringResource(R.string.person_page_acted),
                            films = page.acted,
                            state = scroll.acted,
                            language = language,
                            onOpenMovie = onOpenMovie,
                            isLocked = isLocked,
                            isWatched = isWatched,
                            // A film they both directed and acted in is in both rows: the focus goes to the upper one.
                            focusFor = { movie -> if (page.directed.any { it.id == movie.id }) null else focusFor(movie, page.directed.isEmpty()) },
                            tag = PERSON_PAGE_ACTED_TAG,
                        )
                    }
                }
            }
        }
    }
}

/** Who this is, how much of them the catalog holds, and the two orders. */
@Composable
private fun Header(
    page: PeopleBrowse.Page,
    sort: PeopleBrowse.FilmSort,
    onSort: (PeopleBrowse.FilmSort?) -> Unit,
    onMoreFromTmdb: ((String) -> Unit)?,
) {
    val roles = listOfNotNull(
        stringResource(R.string.people_role_director).takeIf { page.directed.isNotEmpty() },
        stringResource(R.string.people_role_actor).takeIf { page.acted.isNotEmpty() },
    ).joinToString(" · ")
    val films = pluralStringResource(R.plurals.person_page_films, page.total, page.total)
    val count = if (page.watched > 0) films + " · " + stringResource(R.string.person_page_watched, page.watched) else films
    val orders: @Composable () -> Unit = {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SortChip(stringResource(R.string.person_page_sort_year), sort == PeopleBrowse.FilmSort.YEAR, { onSort(PeopleBrowse.FilmSort.YEAR) })
            SortChip(stringResource(R.string.person_page_sort_rating), sort == PeopleBrowse.FilmSort.RATING, { onSort(PeopleBrowse.FilmSort.RATING) })
            if (onMoreFromTmdb != null) {
                ScaryButton(
                    text = stringResource(R.string.person_page_more_tmdb),
                    onClick = { onMoreFromTmdb(page.name) },
                    modifier = Modifier.testTag(PERSON_PAGE_MORE_TAG),
                )
            }
        }
    }
    val narrow = scaryLayout.narrow
    Column(Modifier.fillMaxWidth().padding(horizontal = SidePadding).padding(top = 6.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Avatar(page.initials, if (narrow) 64.dp else PageAvatar, ringed = false, photoUrl = rememberPersonPhoto(page.tmdbId))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(roles, style = ScaryType.Eyebrow)
                BasicText(
                    text = page.name,
                    style = ScaryType.Display.copy(fontSize = ScaryType.Display.fontSize * 0.7f, lineHeight = ScaryType.Display.lineHeight * 0.7f).mixedLanguage(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(PERSON_PAGE_NAME_TAG).semantics { heading() },
                )
                val years = personYears(page.born, page.died)
                val yearsSpoken = personYearsSpoken(page.born, page.died)
                if (years != null && yearsSpoken != null) {
                    BasicText(
                        years,
                        style = ScaryType.Caption.copy(color = ScaryColors.BoneDim),
                        maxLines = 1,
                        modifier = Modifier.testTag(PERSON_YEARS_TAG).semantics { contentDescription = yearsSpoken },
                    )
                }
                BasicText(count, style = ScaryType.Caption, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                BasicText(
                    stringResource(if (onMoreFromTmdb != null) R.string.person_page_note_tmdb else R.string.person_page_note),
                    style = ScaryType.Caption.mixedLanguage(),
                )
            }
            if (!narrow) orders()
        }
        if (narrow) orders()
    }
}

/** One row of the page: its name, how many films it holds, and the films with their year and rating under each. */
@Composable
private fun FilmsRow(
    title: String,
    films: List<Movie>,
    state: LazyListState,
    language: Language,
    onOpenMovie: (Movie) -> Unit,
    isLocked: (Movie) -> Boolean,
    isWatched: (Movie) -> Boolean,
    focusFor: (Movie) -> FocusRequester?,
    tag: String,
) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = SidePadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            BasicText(title, style = ScaryType.RowTitle, modifier = Modifier.semantics { heading() })
            BasicText(pluralStringResource(R.plurals.people_films, films.size, films.size), style = ScaryType.Caption)
        }
        LazyRow(
            state = state,
            modifier = Modifier.testTag(tag),
            // Vertical padding leaves room for the focused card to grow without clipping.
            contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(films, key = { _, movie -> movie.id }) { _, movie ->
                Column(Modifier.width(FilmWidth), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PosterCard(
                        movie = movie,
                        onClick = { onOpenMovie(movie) },
                        onFocused = {},
                        width = FilmWidth,
                        focusRequester = focusFor(movie),
                        locked = isLocked(movie),
                        watched = isWatched(movie),
                    )
                    // The card itself says the title, the years and "watched" to a screen reader: these lines are for the eye.
                    BasicText(
                        text = movie.displayTitle(language),
                        style = ScaryType.CardTitle.mixedLanguage(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                    val rating = movie.imdbRating?.let { stringResource(R.string.imdb_rating, String.format(Locale.US, "%.1f", it)) }
                    BasicText(
                        text = listOfNotNull(movie.yearsLabel, rating).joinToString(" · "),
                        style = ScaryType.Caption.copy(color = ScaryColors.Ash),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                }
            }
        }
    }
}
