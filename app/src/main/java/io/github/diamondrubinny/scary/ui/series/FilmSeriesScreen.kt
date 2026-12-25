// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.series

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.catalog.FilmSeriesBrowse
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.ui.components.EmptyState
import io.github.diamondrubinny.scary.ui.components.FocusSurface
import io.github.diamondrubinny.scary.ui.components.PosterArt
import io.github.diamondrubinny.scary.ui.components.ScaryButton
import io.github.diamondrubinny.scary.ui.components.rememberArtwork
import io.github.diamondrubinny.scary.ui.components.tryRequestFocus
import io.github.diamondrubinny.scary.ui.home.FilmSeriesUi
import io.github.diamondrubinny.scary.ui.home.SidePadding
import io.github.diamondrubinny.scary.ui.people.SortChip
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import io.github.diamondrubinny.scary.ui.theme.mixedLanguage

/** Test tags of the film series screen. */
const val FILM_SERIES_SCREEN_TAG = "filmSeriesScreen"
const val FILM_SERIES_STATUS_TAG = "filmSeriesStatus"
const val FILM_SERIES_CARD_TAG = "filmSeriesCard"
const val FILM_SERIES_UPDATE_TAG = "filmSeriesUpdate"

/** The room a series' card takes in the grid: seven in a line on a TV, as the screen was drawn. */
val SeriesCardWidth: Dp = 108.dp

/**
 * "Film series" (docs/FILM_SERIES_PLAN.md): the series the catalog's films belong to, from the film series index that
 * comes with the film catalog (names and film ids from Wikidata; nothing is asked online to show this screen). Three
 * orders; OK on a card opens that series' page. [ui] is the view model's: this screen only says which order it wants
 * through [onLoad], so the order survives a visit to a series' page.
 */
@Composable
fun FilmSeriesScreen(
    ui: FilmSeriesUi,
    onLoad: (FilmSeriesBrowse.Sort) -> Unit,
    onOpenSeries: (String) -> Unit,
    /** "Update the catalog now", offered when this TV has no film series index yet. */
    onUpdateCatalog: () -> Unit,
    /** That update is under way. */
    updating: Boolean = false,
    isLocked: (Movie) -> Boolean = { false },
    gridState: LazyGridState = rememberLazyGridState(),
    /** The series opened from this screen, if any: coming back, the focus lands on its card. */
    returnTo: String? = null,
    topBar: @Composable () -> Unit = {},
) {
    LaunchedEffect(Unit) { onLoad(ui.sort) }
    val firstFocus = remember { FocusRequester() }
    val returnFocus = remember { FocusRequester() }
    val sortFocus = remember { FocusRequester() }
    val updateFocus = remember { FocusRequester() }
    // Once there is something to stand on: the card the viewer came back from, else the first card, else the order (or
    // the one button of a TV without a list). Only then: changing the order moves no focus.
    LaunchedEffect(ui.loading, ui.missing) {
        if (ui.loading) return@LaunchedEffect
        withFrameNanos { }
        if (ui.missing) {
            updateFocus.tryRequestFocus()
        } else if (!(returnFocus.tryRequestFocus() || firstFocus.tryRequestFocus())) {
            sortFocus.tryRequestFocus()
        }
    }
    Column(Modifier.fillMaxSize().testTag(FILM_SERIES_SCREEN_TAG)) {
        topBar()
        Column(Modifier.padding(horizontal = SidePadding).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(stringResource(R.string.people_eyebrow), style = ScaryType.Eyebrow)
            BasicText(stringResource(R.string.film_series_title), style = ScaryType.Title, modifier = Modifier.semantics { heading() })
            BasicText(
                text = when {
                    ui.loading -> stringResource(R.string.film_series_loading)
                    ui.missing -> stringResource(R.string.people_source)
                    else -> pluralStringResource(R.plurals.film_series_note, ui.entries.size, ui.entries.size) + " " + stringResource(R.string.people_source)
                },
                style = ScaryType.Caption.mixedLanguage(),
                modifier = Modifier.testTag(FILM_SERIES_STATUS_TAG).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (ui.missing) {
            Missing(onUpdateCatalog, updating, updateFocus, Modifier.weight(1f))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SidePadding).padding(top = 8.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (sort in FilmSeriesBrowse.Sort.entries) {
                    val chosen = sort == ui.sort
                    SortChip(
                        label = stringResource(
                            when (sort) {
                                FilmSeriesBrowse.Sort.MOST_FILMS -> R.string.people_sort_films
                                FilmSeriesBrowse.Sort.NEWEST -> R.string.film_series_sort_newest
                                FilmSeriesBrowse.Sort.NAME -> R.string.people_sort_name
                            },
                        ),
                        selected = chosen,
                        onClick = { onLoad(sort) },
                        modifier = if (chosen) Modifier.focusRequester(sortFocus) else Modifier,
                    )
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = SeriesCardWidth),
                contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f),
                state = gridState,
            ) {
                if (!ui.loading && ui.entries.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                        EmptyState(
                            title = stringResource(R.string.film_series_empty_title),
                            body = stringResource(R.string.film_series_empty_body),
                        )
                    }
                }
                items(ui.entries, key = { it.id }) { entry ->
                    SeriesCard(
                        entry = entry,
                        onClick = { onOpenSeries(entry.id) },
                        coverLocked = isLocked(entry.cover),
                        focusRequester = when {
                            entry.id == returnTo -> returnFocus
                            entry === ui.entries.first() -> firstFocus
                            else -> null
                        },
                    )
                }
            }
        }
    }
}

/**
 * A film series: the poster of its first film under a veil, with the series' name and how many of its films would
 * open written over it, and the name and the years under it (docs/FILM_SERIES_PLAN.md). A screen reader hears the
 * name, the count and the years from the card itself; the lines under it are for the eye.
 */
@Composable
fun SeriesCard(
    entry: FilmSeriesBrowse.Entry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The first film is behind the parental lock: its real poster stays off the screen, as on its own card. */
    coverLocked: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    val films = pluralStringResource(R.plurals.people_films, entry.count, entry.count)
    val years = FilmSeriesBrowse.years(entry.firstYear, entry.lastYear)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FocusSurface(
            onClick = onClick,
            modifier = (if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .testTag(FILM_SERIES_CARD_TAG),
            borderColor = ScaryColors.Line,
            focusedScale = 1.06f,
            contentDescription = listOf(entry.name, films, years).joinToString(", "),
        ) {
            PosterArt(entry.cover, Modifier.fillMaxSize())
            rememberArtwork(entry.cover.posterUrl.takeUnless { coverLocked })?.let { request ->
                AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            // The veil: the words over the poster are read against it, whatever the poster is.
            Box(Modifier.fillMaxSize().background(ScaryColors.Scrim))
            Column(
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BasicText(
                    text = entry.name,
                    // A name may be in the viewer's language or in English: its own letters decide its direction.
                    style = ScaryType.CardTitle.copy(textAlign = TextAlign.Center, textDirection = TextDirection.Content),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                BasicText(
                    text = films,
                    style = ScaryType.Caption.copy(color = ScaryColors.Bone),
                    maxLines = 1,
                    modifier = Modifier
                        .border(1.dp, ScaryColors.Bone, RoundedCornerShape(3.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .clearAndSetSemantics { },
                )
            }
        }
        BasicText(
            text = entry.name,
            style = ScaryType.CardTitle.mixedLanguage(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics { },
        )
        BasicText(
            text = years,
            style = ScaryType.Caption.copy(color = ScaryColors.Ash),
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/** A TV whose catalog came before the film series index: says so, and offers to fetch the catalog now. */
@Composable
private fun Missing(onUpdateCatalog: () -> Unit, updating: Boolean, focus: FocusRequester, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = SidePadding),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(stringResource(R.string.film_series_missing_title), style = ScaryType.Title, modifier = Modifier.semantics { heading() })
        BasicText(
            stringResource(if (updating) R.string.catalog_status_updating else R.string.people_missing_body),
            style = ScaryType.Body.copy(color = ScaryColors.Ash),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        ScaryButton(
            text = stringResource(R.string.people_update_catalog),
            onClick = onUpdateCatalog,
            primary = true,
            focusRequester = focus,
            modifier = Modifier.testTag(FILM_SERIES_UPDATE_TAG),
        )
    }
}
