// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.series

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.catalog.FilmSeriesBrowse
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.ui.components.EmptyState
import io.github.diamondrubinny.scary.ui.components.PosterCard
import io.github.diamondrubinny.scary.ui.components.ScaryButton
import io.github.diamondrubinny.scary.ui.components.tryRequestFocus
import io.github.diamondrubinny.scary.ui.home.FilmSeriesPageUi
import io.github.diamondrubinny.scary.ui.home.SidePadding
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import io.github.diamondrubinny.scary.ui.theme.mixedLanguage
import io.github.diamondrubinny.scary.ui.theme.scaryLayout
import java.util.Locale

/** Test tags of a film series' page. */
const val FILM_SERIES_PAGE_TAG = "filmSeriesPage"
const val FILM_SERIES_PAGE_NAME_TAG = "filmSeriesPageName"
const val FILM_SERIES_PAGE_SEEN_TAG = "filmSeriesPageSeen"
const val FILM_SERIES_PAGE_BUCKET_TAG = "filmSeriesPageBucket"
fun filmSeriesNumberTag(number: Int): String = "filmSeriesNumber:$number"

private val FilmWidth = 104.dp
private val FilmGap = 14.dp

/**
 * A film series' page (docs/FILM_SERIES_PLAN.md): the catalog's films of the series, numbered in the order they came
 * out, with how many the viewer has watched, and one button that puts them all on the bucket list. Everything here is
 * on the TV already. [ui] is null, or another series', for the moment it takes to work out: the page asks for its own
 * ([onLoad]).
 */
@Composable
fun FilmSeriesPageScreen(
    id: String,
    ui: FilmSeriesPageUi?,
    onLoad: () -> Unit,
    onOpenMovie: (Movie) -> Unit,
    /** "Add them all to the bucket list", with the series' films in order. */
    onAddAllToBucket: (List<Movie>) -> Unit,
    language: Language,
    isLocked: (Movie) -> Boolean = { false },
    isWatched: (Movie) -> Boolean = { false },
    listState: LazyListState = rememberLazyListState(),
    /** The film opened from this page, if any: coming back from it, the focus lands on its card. */
    returnTo: String? = null,
    topBar: @Composable () -> Unit = {},
) {
    LaunchedEffect(id) { onLoad() }
    val shown = ui?.takeIf { it.id == id }
    val page = shown?.page
    val firstFocus = remember { FocusRequester() }
    val returnFocus = remember { FocusRequester() }
    // Once the films are there: back on the card the viewer came from, else on the first film.
    LaunchedEffect(page != null) {
        if (page == null) return@LaunchedEffect
        withFrameNanos { }
        if (!returnFocus.tryRequestFocus()) firstFocus.tryRequestFocus()
    }
    Column(Modifier.fillMaxSize().testTag(FILM_SERIES_PAGE_TAG)) {
        topBar()
        if (page == null) {
            if (shown != null && !shown.loading) {
                // Family night, the parental lock's shelves or films turned away can leave a series with one film or none.
                EmptyState(
                    title = stringResource(R.string.person_page_empty_title),
                    body = stringResource(R.string.film_series_page_empty_body),
                    modifier = Modifier.padding(horizontal = SidePadding, vertical = 24.dp),
                )
            }
        } else {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // As many films in a line as fit whole: seven on a TV, as the page was drawn; three on a phone.
                val perLine = ((maxWidth - SidePadding * 2 + FilmGap) / (FilmWidth + FilmGap)).toInt().coerceAtLeast(2)
                val lines = remember(page.films, perLine) { page.films.chunked(perLine) }
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item(key = "header") { Header(page, onAddAllToBucket) }
                    itemsIndexed(lines, key = { line, _ -> "line:$line" }) { line, films ->
                        val from = line * perLine + 1
                        FilmsLine(
                            title = stringResource(if (line == 0) R.string.film_series_page_films else R.string.film_series_page_more),
                            from = from,
                            films = films,
                            language = language,
                            onOpenMovie = onOpenMovie,
                            isLocked = isLocked,
                            isWatched = isWatched,
                            focusFor = { movie ->
                                when {
                                    movie.id == returnTo -> returnFocus
                                    movie.id == page.films.first().id -> firstFocus
                                    else -> null
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** What the series is called, how much of it the catalog holds and the viewer has seen, and the one button. */
@Composable
private fun Header(page: FilmSeriesBrowse.Page, onAddAllToBucket: (List<Movie>) -> Unit) {
    val films = pluralStringResource(R.plurals.people_films, page.films.size, page.films.size)
    val button: @Composable () -> Unit = {
        ScaryButton(
            text = stringResource(R.string.action_franchise_bucket),
            onClick = { onAddAllToBucket(page.films) },
            modifier = Modifier.testTag(FILM_SERIES_PAGE_BUCKET_TAG),
        )
    }
    val narrow = scaryLayout.narrow
    Column(Modifier.fillMaxWidth().padding(horizontal = SidePadding).padding(top = 6.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(stringResource(R.string.film_series_one), style = ScaryType.Eyebrow)
                BasicText(
                    text = page.name,
                    style = ScaryType.Display.copy(fontSize = ScaryType.Display.fontSize * 0.7f, lineHeight = ScaryType.Display.lineHeight * 0.7f).mixedLanguage(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(FILM_SERIES_PAGE_NAME_TAG).semantics { heading() },
                )
                BasicText(films + " · " + FilmSeriesBrowse.years(page.firstYear, page.lastYear), style = ScaryType.Caption.copy(color = ScaryColors.BoneDim), maxLines = 1)
                if (page.watched > 0) {
                    BasicText(
                        stringResource(R.string.film_series_page_seen, page.watched, page.films.size),
                        style = ScaryType.Caption,
                        modifier = Modifier.testTag(FILM_SERIES_PAGE_SEEN_TAG).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                BasicText(
                    stringResource(R.string.film_series_page_note) + " " + stringResource(R.string.people_source),
                    style = ScaryType.Caption.mixedLanguage(),
                )
            }
            if (!narrow) button()
        }
        if (narrow) button()
    }
}

/** One line of the page: its name, which films of the series it holds, and the films, each under its number. */
@Composable
private fun FilmsLine(
    title: String,
    from: Int,
    films: List<Movie>,
    language: Language,
    onOpenMovie: (Movie) -> Unit,
    isLocked: (Movie) -> Boolean,
    isWatched: (Movie) -> Boolean,
    focusFor: (Movie) -> FocusRequester?,
) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = SidePadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            BasicText(title, style = ScaryType.RowTitle, modifier = Modifier.semantics { heading() })
            BasicText(stringResource(R.string.film_series_page_range, from, from + films.size - 1), style = ScaryType.Caption)
        }
        // Vertical padding leaves room for the focused card to grow without clipping.
        Row(
            modifier = Modifier.padding(horizontal = SidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(FilmGap),
        ) {
            films.forEachIndexed { place, movie ->
                val number = from + place
                Column(Modifier.width(FilmWidth), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // The card itself says the number, the title, the years and "watched" to a screen reader: the
                    // lines around it are for the eye.
                    BasicText(
                        text = number.toString(),
                        style = ScaryType.RowTitle.copy(color = ScaryColors.Accent),
                        maxLines = 1,
                        modifier = Modifier.clearAndSetSemantics { testTag = filmSeriesNumberTag(number) },
                    )
                    PosterCard(
                        movie = movie,
                        onClick = { onOpenMovie(movie) },
                        onFocused = {},
                        width = FilmWidth,
                        focusRequester = focusFor(movie),
                        locked = isLocked(movie),
                        watched = isWatched(movie),
                        spokenNote = stringResource(R.string.film_series_number, number),
                    )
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
