// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.catalog.CatalogBrowse
import io.github.diamondrubinny.scary.core.catalog.SearchFilter
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.MediaKind
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.core.model.Subgenre
import io.github.diamondrubinny.scary.ui.components.CheckIcon
import io.github.diamondrubinny.scary.ui.components.EmptyState
import io.github.diamondrubinny.scary.ui.components.FocusSurface
import io.github.diamondrubinny.scary.ui.components.MovieMeta
import io.github.diamondrubinny.scary.ui.components.PosterCard
import io.github.diamondrubinny.scary.ui.components.TOUCH_TARGET
import io.github.diamondrubinny.scary.ui.components.tryRequestFocus
import io.github.diamondrubinny.scary.ui.home.SidePadding
import io.github.diamondrubinny.scary.ui.home.labelRes
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import io.github.diamondrubinny.scary.ui.theme.mixedLanguage
import io.github.diamondrubinny.scary.ui.theme.scaryLayout
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Test tags of the browse screen. */
const val BROWSE_SCREEN_TAG = "browseScreen"
const val BROWSE_COUNT_TAG = "browseCount"
const val BROWSE_FOCUSED_TAG = "browseFocused"
const val BROWSE_GRID_TAG = "browseGrid"
const val BROWSE_FILTER_KIND_TAG = "browseFilterKind"
const val BROWSE_FILTER_YEARS_TAG = "browseFilterYears"
const val BROWSE_FILTER_RATING_TAG = "browseFilterRating"
const val BROWSE_FILTER_LENGTH_TAG = "browseFilterLength"
const val BROWSE_FILTER_FEAR_TAG = "browseFilterFear"
const val BROWSE_FILTER_UNWATCHED_TAG = "browseFilterUnwatched"
const val BROWSE_FILTER_CLEAR_TAG = "browseFilterClear"
const val BROWSE_SUBGENRE_ANY_TAG = "browseSubgenreAny"
fun browseSortTag(sort: CatalogBrowse.Sort): String = "browseSort:${sort.name.lowercase()}"
fun browseSubgenreTag(subgenre: Subgenre): String = "browseSubgenre:${subgenre.name.lowercase()}"

/**
 * "Browse" (docs/NOIR2_PLAN.md): the whole catalog on this TV, narrowed by what the viewer picks (films or series, a
 * decade, a kind of horror, a rating, a length, how frightening, not watched yet) and put in the order they ask for.
 * Search finds a film by its words; this is for when there are none yet. Everything is worked out here, from the films
 * SCARY already holds: nothing is asked online and what is picked goes nowhere. On a TV the filters stand in a column
 * on the reading side and the films beside them; on a phone the filters are a line above the films.
 */
@Composable
fun BrowseScreen(
    /** The films the viewer may be shown (family night's own, none they turned away). */
    movies: List<Movie>,
    query: CatalogBrowse.Query,
    onQueryChange: (CatalogBrowse.Query) -> Unit,
    onOpenMovie: (Movie) -> Unit,
    language: Language,
    isLocked: (Movie) -> Boolean = { false },
    isWatched: (Movie) -> Boolean = { false },
    gridState: LazyGridState = rememberLazyGridState(),
    /** The film opened from this screen, if any: coming back, the focus lands on its card. */
    returnTo: String? = null,
    /** The top bar, with "Browse" as the current place. */
    topBar: @Composable () -> Unit = {},
    /** The screen's heading: "Browse the catalog", or the name of the list this grid shows ("My list"). */
    title: String = stringResource(R.string.browse_title),
    /** What to say when [movies] itself is empty (a list the viewer has put nothing in yet); null says nothing. */
    emptyTitle: String? = null,
    emptyBody: String? = null,
) {
    val latestIsWatched by rememberUpdatedState(isWatched)
    // Thousands of films are sorted off the main thread: SCARY is the home screen, and a press must never wait for it.
    val answer by produceState<Answer?>(null, movies, query, language) {
        value = withContext(Dispatchers.Default) { Answer(query, CatalogBrowse.results(movies, query, language) { latestIsWatched(it) }) }
    }
    val subgenres by produceState(emptyList<Subgenre>(), movies) {
        value = withContext(Dispatchers.Default) { CatalogBrowse.subgenres(movies) }
    }
    // A new pick's films start at the top; coming back from a film is not a new pick, and the grid stays on its card.
    var answered by remember { mutableStateOf(query) }
    LaunchedEffect(answer) {
        val shown = answer ?: return@LaunchedEffect
        if (shown.query != answered) {
            answered = shown.query
            gridState.scrollToItem(0)
        }
    }
    val filterFocus = remember { FocusRequester() }
    val firstFocus = remember { FocusRequester() }
    val returnFocus = remember { FocusRequester() }
    // Once the films are known: the card the viewer came back from, else the first card, else the first filter.
    val ready = answer != null
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        withFrameNanos { }
        if (!(returnFocus.tryRequestFocus() || firstFocus.tryRequestFocus())) filterFocus.tryRequestFocus()
    }
    // "Clear filters" leaves the screen when pressed: the focus it held goes to the first filter.
    val clear = {
        filterFocus.tryRequestFocus()
        onQueryChange(query.cleared())
    }
    // The film under the remote, named above the cards: a poster alone does not say its year or how it is rated.
    var focused by remember { mutableStateOf<Movie?>(null) }
    var gridFocused by remember { mutableStateOf(false) }

    val results = answer?.result
    val current = answer?.query == query
    val header: @Composable () -> Unit = {
        Header(
            title = title,
            total = results?.total,
            shown = results?.movies?.size ?: 0,
            focused = focused.takeIf { gridFocused },
            language = language,
            sort = query.sort,
            onSort = { onQueryChange(query.copy(sort = it)) },
        )
    }
    val kinds: @Composable () -> Unit = {
        SubgenreChips(subgenres, query.subgenre) { onQueryChange(query.copy(subgenre = it)) }
    }
    val grid: @Composable (Modifier) -> Unit = { modifier ->
        // Not laid out until the first answer is in: an empty first layout would put the grid back at its top, and
        // coming back from a film would then land on the first card instead of the one that was opened.
        if (results == null) {
            Spacer(modifier)
        } else LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = CardWidth),
            // Room at the sides for a focused card's zoom and outline, which a grid would otherwise cut.
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = modifier.onFocusChanged { gridFocused = it.hasFocus }.testTag(BROWSE_GRID_TAG),
            state = gridState,
        ) {
            if (current && results.movies.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                    if (movies.isEmpty() && emptyTitle != null && emptyBody != null) {
                        // Nothing to narrow: the list itself holds no film yet.
                        EmptyState(title = emptyTitle, body = emptyBody)
                    } else {
                        EmptyState(
                            title = stringResource(R.string.search_no_filter_results),
                            body = stringResource(R.string.search_filter_hint),
                            actionLabel = stringResource(R.string.filter_clear).takeIf { query.active },
                            onAction = clear,
                        )
                    }
                }
            }
            val list = results.movies
            items(list, key = { it.id }) { movie ->
                PosterCard(
                    movie = movie,
                    onClick = { onOpenMovie(movie) },
                    onFocused = { focused = movie },
                    width = CardWidth,
                    locked = isLocked(movie),
                    watched = isWatched(movie),
                    focusRequester = when {
                        movie.id == returnTo -> returnFocus
                        movie === list.first() -> firstFocus
                        else -> null
                    },
                )
            }
        }
    }

    Column(Modifier.fillMaxSize().testTag(BROWSE_SCREEN_TAG)) {
        topBar()
        if (scaryLayout.narrow) {
            Column(Modifier.fillMaxSize().padding(horizontal = SidePadding).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                header()
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Filters(query, onQueryChange, filterFocus, clear, Modifier)
                }
                kinds()
                grid(Modifier.weight(1f))
            }
        } else {
            Row(Modifier.fillMaxSize().padding(horizontal = SidePadding).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(
                    modifier = Modifier
                        .width(RailWidth)
                        .padding(bottom = 20.dp)
                        .background(ScaryColors.Surface, RoundedCornerShape(8.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BasicText(
                        stringResource(R.string.browse_filters),
                        style = ScaryType.RowTitle,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp).semantics { heading() },
                    )
                    Filters(query, onQueryChange, filterFocus, clear, Modifier.fillMaxWidth())
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    header()
                    kinds()
                    grid(Modifier.weight(1f))
                }
            }
        }
    }
}

/** The films for [query]: an answer still on screen while the next one is worked out says which pick it is for. */
private class Answer(val query: CatalogBrowse.Query, val result: CatalogBrowse.Result)

/**
 * The title, how many films fit, and the orders. While the remote is on a film, the line under the count is that
 * film's: its name, year, length, rating and fear, since a poster alone says none of them.
 */
@Composable
private fun Header(
    title: String,
    total: Int?,
    shown: Int,
    focused: Movie?,
    language: Language,
    sort: CatalogBrowse.Sort,
    onSort: (CatalogBrowse.Sort) -> Unit,
) {
    val count: @Composable () -> Unit = {
        BasicText(
            text = when {
                total == null -> stringResource(R.string.loading)
                total > shown -> pluralStringResource(R.plurals.browse_count, total, total) + " " + stringResource(R.string.browse_shown, shown)
                else -> pluralStringResource(R.plurals.browse_count, total, total)
            },
            style = ScaryType.Caption,
            maxLines = 1,
            modifier = Modifier.testTag(BROWSE_COUNT_TAG).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    val orders: @Composable () -> Unit = {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            for (order in CatalogBrowse.Sort.entries) {
                Chip(
                    label = stringResource(
                        when (order) {
                            CatalogBrowse.Sort.RATING -> R.string.browse_sort_rating
                            CatalogBrowse.Sort.NEWEST -> R.string.browse_sort_newest
                            CatalogBrowse.Sort.TITLE -> R.string.people_sort_name
                        },
                    ),
                    selected = order == sort,
                    onClick = { onSort(order) },
                    modifier = Modifier.testTag(browseSortTag(order)),
                )
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (scaryLayout.narrow) {
            BasicText(title, style = ScaryType.Title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            count()
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BasicText(title, style = ScaryType.Title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                count()
            }
        }
        // The orders have a line of their own on a TV too: beside the title they did not fit in English, Portuguese
        // or Russian. Should a language still be too long for the line, it scrolls sideways and nothing is cut.
        Row(Modifier.horizontalScroll(rememberScrollState())) { orders() }
        // Always there, so the films below never move when the remote steps onto one or off them.
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = FocusedLineHeight).testTag(BROWSE_FOCUSED_TAG),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (focused != null) {
                BasicText(
                    text = focused.displayTitle(language),
                    style = ScaryType.BodyStrong.mixedLanguage(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                // A phone's line is too short for the details as well: they are on the film's page, one tap away.
                if (!scaryLayout.compact) MovieMeta(focused)
            }
        }
    }
}

/**
 * The filters: OK on one moves it to its next value and back to "any", as on the search screen. Each says its value in
 * words, so nothing depends on colour; one that narrows the films is lit. "Clear filters" shows once one is set.
 */
@Composable
private fun Filters(
    query: CatalogBrowse.Query,
    onChange: (CatalogBrowse.Query) -> Unit,
    firstFocus: FocusRequester,
    onClear: () -> Unit,
    item: Modifier,
) {
    val thisYear = remember { java.time.LocalDate.now().year }
    val filter = query.filter
    val any = stringResource(R.string.browse_any)
    FilterItem(
        label = stringResource(R.string.browse_label_kind),
        value = when (filter.kind) {
            null -> any
            MediaKind.MOVIE -> stringResource(R.string.filter_kind_films)
            MediaKind.SERIES -> stringResource(R.string.filter_kind_series)
        },
        set = filter.kind != null,
        onClick = { onChange(query.copy(filter = filter.nextKind())) },
        modifier = item.focusRequester(firstFocus).testTag(BROWSE_FILTER_KIND_TAG),
    )
    FilterItem(
        label = stringResource(R.string.browse_label_years),
        value = when (val decade = filter.decade) {
            null -> any
            SearchFilter.OLDER -> stringResource(R.string.filter_years_before, ltr(SearchFilter.OLDEST_DECADE.toString()))
            else -> ltr("$decade–${decade + 9}")
        },
        set = filter.decade != null,
        onClick = { onChange(query.copy(filter = filter.nextDecade(thisYear))) },
        modifier = item.testTag(BROWSE_FILTER_YEARS_TAG),
    )
    FilterItem(
        label = stringResource(R.string.browse_label_rating),
        value = query.rating?.let { stringResource(R.string.browse_value_min, ltr(String.format(Locale.US, "%.0f", it.min))) } ?: any,
        set = query.rating != null,
        onClick = { onChange(query.nextRating()) },
        modifier = item.testTag(BROWSE_FILTER_RATING_TAG),
    )
    FilterItem(
        label = stringResource(R.string.browse_label_length),
        value = query.length?.let { stringResource(R.string.browse_length_max, it.maxMinutes) } ?: any,
        set = query.length != null,
        onClick = { onChange(query.nextLength()) },
        modifier = item.testTag(BROWSE_FILTER_LENGTH_TAG),
    )
    FilterItem(
        label = stringResource(R.string.browse_label_fear),
        value = filter.fear?.let { ltr(if (it.levels.first == it.levels.last) "${it.levels.first}" else "${it.levels.first}–${it.levels.last}") } ?: any,
        set = filter.fear != null,
        onClick = { onChange(query.copy(filter = filter.nextFear())) },
        modifier = item.testTag(BROWSE_FILTER_FEAR_TAG),
    )
    FilterItem(
        label = stringResource(R.string.browse_label_watched),
        value = if (filter.unwatchedOnly) stringResource(R.string.filter_unwatched_on) else any,
        set = filter.unwatchedOnly,
        onClick = { onChange(query.copy(filter = filter.copy(unwatchedOnly = !filter.unwatchedOnly))) },
        modifier = item.testTag(BROWSE_FILTER_UNWATCHED_TAG),
    )
    if (query.active) {
        FilterItem(
            label = stringResource(R.string.filter_clear),
            value = null,
            set = false,
            onClick = onClear,
            modifier = item.testTag(BROWSE_FILTER_CLEAR_TAG),
            quiet = true,
        )
    }
}

/**
 * One filter: what it is about and, at the far end, what it is set to. Lit (bone, on a lighter panel) when it narrows
 * the films, dim when it lets everything through; a screen reader hears "Years: 1980–1989".
 */
@Composable
private fun FilterItem(label: String, value: String?, set: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, quiet: Boolean = false) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.heightIn(min = if (scaryLayout.tv) 0.dp else TOUCH_TARGET),
        shape = RoundedCornerShape(4.dp),
        focusedScale = 1.02f,
        containerColor = if (set) ScaryColors.SurfaceHigh else Color.Transparent,
        borderColor = if (quiet) ScaryColors.Line else Color.Transparent,
        contentDescription = if (value != null) "$label: $value" else label,
    ) { focused ->
        Row(
            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText(
                text = label,
                style = ScaryType.Label.copy(color = if (set || focused || quiet) ScaryColors.Bone else ScaryColors.BoneDim),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // In the column of a TV the label takes the room and the value stands at the far end; in a phone's
                // line there is no far end, and the two stand side by side.
                modifier = if (scaryLayout.narrow) Modifier else Modifier.weight(1f),
            )
            if (value != null) {
                BasicText(
                    text = value,
                    style = ScaryType.Label.copy(color = if (set) ScaryColors.Bone else ScaryColors.Ash),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The kinds of horror the catalog holds, the most common first: one may be picked, and "Every kind" takes it off. */
@Composable
private fun SubgenreChips(subgenres: List<Subgenre>, selected: Subgenre?, onSelect: (Subgenre?) -> Unit) {
    if (subgenres.isEmpty()) return
    LazyRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        // Room for the focus outline, which is drawn outside a chip's own edge.
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "any") {
            Chip(stringResource(R.string.browse_subgenre_any), selected == null, { onSelect(null) }, Modifier.testTag(BROWSE_SUBGENRE_ANY_TAG))
        }
        items(subgenres, key = { it.name }) { subgenre ->
            Chip(stringResource(subgenre.labelRes()), subgenre == selected, { onSelect(subgenre) }, Modifier.testTag(browseSubgenreTag(subgenre)))
        }
    }
}

/**
 * One of a few choices in a line: the chosen one is filled bone with a check mark, so the choice does not rest on
 * colour alone, and says so to TalkBack.
 */
@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = if (scaryLayout.tv) 0.dp else TOUCH_TARGET)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            },
        shape = RoundedCornerShape(4.dp),
        focusedScale = 1.04f,
        containerColor = if (selected) ScaryColors.Bone else ScaryColors.Surface,
    ) { focused ->
        Row(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) CheckIcon(ScaryColors.Void)
            BasicText(
                text = label,
                style = ScaryType.Label.copy(
                    color = when {
                        selected -> ScaryColors.Void
                        focused -> ScaryColors.Bone
                        else -> ScaryColors.BoneDim
                    },
                ),
                maxLines = 1,
            )
        }
    }
}

/** Number ranges ("1980–1989", "4–5") read left to right in every language. */
private fun ltr(text: String): String = "\u2066$text\u2069"

/** A poster here is wider than in a row of the home screen: the screen is all films, and there is no hero above them. */
private val CardWidth = 116.dp
private val RailWidth = 196.dp
private val FocusedLineHeight = 28.dp
