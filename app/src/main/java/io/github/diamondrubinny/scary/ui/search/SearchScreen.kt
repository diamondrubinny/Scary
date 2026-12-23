// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.search

import io.github.diamondrubinny.scary.core.model.MediaKind
import io.github.diamondrubinny.scary.core.catalog.SearchFilter
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import io.github.diamondrubinny.scary.ui.components.ScaryTextField
import io.github.diamondrubinny.scary.core.catalog.PeopleBrowse
import io.github.diamondrubinny.scary.ui.people.PeopleStrip
import io.github.diamondrubinny.scary.ui.theme.paneWidth
import io.github.diamondrubinny.scary.ui.theme.scaryLayout
import io.github.diamondrubinny.scary.ai.AiTask
import io.github.diamondrubinny.scary.core.ai.AiPicks
import io.github.diamondrubinny.scary.ui.ai.AiStatus
import io.github.diamondrubinny.scary.ui.components.VoiceRequestEffect
import io.github.diamondrubinny.scary.ui.components.ScaryButton

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import android.content.res.Resources
import java.util.Locale
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import io.github.diamondrubinny.scary.ui.components.tryRequestFocus
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.catalog.Search
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.ui.components.IconCircleButton
import io.github.diamondrubinny.scary.ui.components.MicIcon
import io.github.diamondrubinny.scary.ui.components.EmptyState
import io.github.diamondrubinny.scary.ui.components.PosterCard
import io.github.diamondrubinny.scary.ui.components.SearchIcon
import io.github.diamondrubinny.scary.ui.home.SidePadding
import io.github.diamondrubinny.scary.ui.home.WebSearchState
import io.github.diamondrubinny.scary.ui.home.labelRes
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType

/** Test tag of the "Smart search ✦" button. */
const val SMART_SEARCH_TAG = "smartSearch"

/** The people found by the words typed, above the films. */
const val SEARCH_PEOPLE_TAG = "searchPeople"
const val SMART_HINT_TAG = "smartHint"
const val SEARCH_FILTER_KIND_TAG = "searchFilterKind"
const val SEARCH_FILTER_YEARS_TAG = "searchFilterYears"
const val SEARCH_FILTER_FEAR_TAG = "searchFilterFear"
const val SEARCH_FILTER_UNWATCHED_TAG = "searchFilterUnwatched"
const val SEARCH_FILTER_CLEAR_TAG = "searchFilterClear"

/**
 * Offline search over the catalog. Input comes from the TV keyboard, or from the microphone button, which hands
 * over to the TV's own speech recognizer: SCARY never records audio itself and needs no microphone permission.
 */
@Composable
fun SearchScreen(
    movies: List<Movie>,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenMovie: (Movie) -> Unit,
    language: Language,
    isLocked: (Movie) -> Boolean = { false },
    isWatched: (Movie) -> Boolean = { false },
    webSearch: WebSearchState = WebSearchState(),
    onSurprise: () -> Unit = {},
    gridState: LazyGridState = rememberLazyGridState(),
    /** The movie opened from these results, if any: coming back from it, focus lands on its card. */
    returnTo: String? = null,
    /** "Smart search ✦": the AI's matches for [aiQuery] (a description, not a name); null when AI is off. */
    smart: AiTask<AiPicks>? = null,
    aiQuery: String = "",
    onSmartSearch: (query: String, labels: (Movie) -> List<String>) -> Unit = { _, _ -> },
    onAiSettings: () -> Unit = {},
    /** Narrows the results; with no text, a filter alone picks the films. */
    filter: SearchFilter = SearchFilter.NONE,
    onFilterChange: (SearchFilter) -> Unit = {},
    /** Directors and actors whose name holds the words typed (docs/PEOPLE_PLAN.md); OK opens that person's page. */
    people: List<PeopleBrowse.Entry> = emptyList(),
    onOpenPerson: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    // Searching thousands of films is kept off the main thread: on a TV, doing it at each typed letter froze the
    // screen (and SCARY is the home screen). The normalized text is built once per catalog, in the background; a
    // search coming back from a movie answers at once from it, so focus can return to that movie's card.
    val locale = resources.configuration.locales[0]
    val index by produceState(SearchIndexCache.cached(movies, locale), movies, locale) {
        value = SearchIndexCache.cached(movies, locale) ?: withContext(Dispatchers.Default) { SearchIndexCache.build(movies, locale, resources) }
    }
    val latestIsWatched by rememberUpdatedState(isWatched)
    // The answer the screen opens with (coming back from a movie: at once, so focus can return to that movie's card).
    // Worked out once: produceState reads its first value only when it starts, but as a plain argument the whole
    // library was searched again on the main thread at every recomposition (each letter, each move of the focus).
    val firstAnswer = remember {
        index?.let { LocalResults(query, it.answer(query, filter, isWatched), it, filter) } ?: LocalResults("", emptyList())
    }
    val local by produceState(firstAnswer, index, query, filter) {
        val ready = index ?: return@produceState
        if (value.query == query && value.index === ready && value.filter == filter) return@produceState
        value = LocalResults(query, withContext(Dispatchers.Default) { ready.answer(query, filter, latestIsWatched) }, ready, filter)
    }
    val results = local.movies
    // The library's answer for the query and filter on screen is known (not still being looked up).
    val localDone = local.query == query && local.filter == filter
    // A new query's answer starts at the top. The grid otherwise keeps the card it showed first in view (by key), and
    // when the library's answer comes in above cards already shown, that card ends up at the bottom of the results.
    // Coming back from a movie is not a new query: the grid stays where it was, on that movie's card.
    var answered by remember { mutableStateOf(local.query to local.filter) }
    LaunchedEffect(local.query, local.filter) {
        if (local.query to local.filter != answered) {
            answered = local.query to local.filter
            gridState.scrollToItem(0)
        }
    }
    val fieldFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val fieldInteraction = remember { MutableInteractionSource() }
    val fieldFocused by fieldInteraction.collectIsFocusedAsState()

    val voicePrompt = stringResource(R.string.voice_prompt)
    val speechIntent = remember(language, voicePrompt) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tmdbTag)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, voicePrompt)
    }
    val voiceAvailable = remember(speechIntent) { context.canHandle(speechIntent) }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrEmpty()) onQueryChange(spoken)
    }
    // The remote's search or microphone key: dictation goes straight into the search.
    VoiceRequestEffect(voiceAvailable) { voiceLauncher.launch(speechIntent) }

    val returnFocus = remember { FocusRequester() }
    val firstResultFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        // An empty search starts in the text field. Coming back from a movie keeps the query, and focus goes back to
        // that movie's card (or the first result, or the field), so the remote is never left pointing at nothing.
        // (Films picked by a filter alone, with no text, are results like any others.)
        if ((query.isEmpty() && !filter.active) || !(returnFocus.tryRequestFocus() || firstResultFocus.tryRequestFocus())) {
            fieldFocus.tryRequestFocus()
        }
    }

    Column(Modifier.fillMaxSize().padding(top = 28.dp)) {
        val searchLabel = stringResource(R.string.search_title)
        Row(
            modifier = Modifier
                .padding(horizontal = SidePadding)
                .paneWidth(scaryLayout, 0.7f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .background(ScaryColors.Surface, RoundedCornerShape(4.dp))
                    .border(2.dp, if (fieldFocused) ScaryColors.Candle else ScaryColors.Bone.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SearchIcon(ScaryColors.Ash)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        BasicText(stringResource(R.string.search_hint), style = ScaryType.Body.copy(color = ScaryColors.Ash))
                    }
                    ScaryTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        textStyle = ScaryType.BodyStrong.copy(fontSize = ScaryType.Title.fontSize),
                        cursorBrush = SolidColor(ScaryColors.Candle),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            keyboard?.hide()
                            // Straight to the results, past the filters; with none yet, one step down.
                            if (!firstResultFocus.tryRequestFocus()) focusManager.moveFocus(FocusDirection.Down)
                        }),
                        interactionSource = fieldInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(fieldFocus)
                            .semantics { contentDescription = searchLabel },
                    )
                }
            }
            if (voiceAvailable) {
                IconCircleButton(
                    contentDescription = stringResource(R.string.voice_search),
                    onClick = { runCatching { voiceLauncher.launch(speechIntent) } },
                ) { color -> MicIcon(color) }
            }
            // For a description rather than a name ("the film with the doll in the attic").
            if (smart != null && query.isNotBlank()) {
                ScaryButton(
                    text = stringResource(R.string.ai_smart_search),
                    onClick = {
                        onSmartSearch(query) { movie ->
                            (listOf(movie.genre.labelRes()) + movie.subgenres.map { it.labelRes() }).map(resources::getString)
                        }
                    },
                    modifier = Modifier.testTag(SMART_SEARCH_TAG),
                )
            }
        }

        // "Clear filters" leaves the screen when pressed: the focus it held goes to the first filter.
        val filterFocus = remember { FocusRequester() }
        val clearFilters = {
            filterFocus.tryRequestFocus()
            onFilterChange(SearchFilter.NONE)
        }
        FilterRow(filter, onFilterChange, filterFocus, clearFilters)
        // What smart search is for, where the viewer is about to type: not only names.
        if (smart != null && query.isBlank()) {
            BasicText(
                stringResource(R.string.ai_smart_hint),
                style = ScaryType.Caption.copy(color = ScaryColors.Ash),
                modifier = Modifier.padding(horizontal = SidePadding).testTag(SMART_HINT_TAG),
            )
        }

        val status = when {
            query.isBlank() && !filter.active -> pluralStringResource(R.plurals.search_prompt, movies.size, movies.size)
            results.isEmpty() && !localDone -> ""
            results.isEmpty() && filter.active -> stringResource(R.string.search_no_filter_results)
            results.isEmpty() -> stringResource(R.string.search_no_results, query.trim())
            else -> stringResource(R.string.search_count, results.size)
        }
        BasicText(
            text = status,
            style = ScaryType.Body.copy(color = ScaryColors.Ash),
            modifier = Modifier
                .padding(horizontal = SidePadding, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.weight(1f),
            state = gridState,
        ) {
            // The AI's matches for the description on screen, first: they are what the viewer just asked for.
            if (smart != null && smart !is AiTask.Idle && aiQuery == query.trim()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "ai-header") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BasicText(stringResource(R.string.ai_smart_results), style = ScaryType.RowTitle, modifier = Modifier.semantics { heading() })
                        AiStatus(smart, onRetry = { onSmartSearch(query) { emptyList() } }, onSettings = onAiSettings)
                        if (smart is AiTask.Done && smart.value.picks.isEmpty()) {
                            BasicText(smart.value.reply.ifEmpty { stringResource(R.string.ai_reply_none) }, style = ScaryType.Body)
                        }
                    }
                }
                if (smart is AiTask.Done) {
                    items(smart.value.picks, key = { "ai:" + it.movie.id }) { pick ->
                        PosterCard(
                            movie = pick.movie,
                            onClick = { onOpenMovie(pick.movie) },
                            onFocused = {},
                            locked = isLocked(pick.movie),
                            watched = isWatched(pick.movie),
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }, key = "ai-end") { BasicText(stringResource(R.string.search_library_results), style = ScaryType.RowTitle) }
                }
            }
            // People before films: a name typed is most often a way to all of that person's films, not to one of them.
            if (people.isNotEmpty() && query.isNotBlank()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "people") {
                    PeopleStrip(people, onOpenPerson, Modifier.testTag(SEARCH_PEOPLE_TAG))
                }
            }
            // Nothing in the library, and the web has nothing either (or is off): say so, and offer a way forward.
            val webDone = webSearch.query != query.trim() || !webSearch.loading
            // The web's results pass the same filter (a film from the web has no scare rating, so it fits no fear band).
            val webResults = if (filter.active) webSearch.results.filter { filter.matches(it, isWatched(it)) } else webSearch.results
            val webEmpty = webSearch.query != query.trim() || webResults.isEmpty()
            if ((query.isNotBlank() || filter.active) && localDone && results.isEmpty() && webDone && webEmpty) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                    if (filter.active) {
                        // The filters are the likely reason: the way forward is to take them off.
                        EmptyState(
                            title = stringResource(R.string.search_no_filter_results),
                            body = stringResource(R.string.search_filter_hint),
                            actionLabel = stringResource(R.string.filter_clear),
                            onAction = clearFilters,
                        )
                    } else {
                        EmptyState(
                            title = stringResource(R.string.empty_search_title),
                            body = stringResource(R.string.empty_search_body),
                            actionLabel = stringResource(R.string.surprise_me),
                            onAction = onSurprise,
                        )
                    }
                }
            }
            items(results, key = { it.id }) { movie ->
                PosterCard(
                    movie = movie,
                    onClick = { onOpenMovie(movie) },
                    onFocused = {},
                    locked = isLocked(movie),
                    watched = isWatched(movie),
                    focusRequester = when {
                        movie.id == returnTo -> returnFocus
                        movie === results.first() -> firstResultFocus
                        else -> null
                    },
                )
            }
            // Web results only for the query on screen, and without movies the library already found.
            // After the library's answer, never before it: cards are not inserted above the ones on screen.
            if (localDone && webSearch.query.isNotEmpty() && webSearch.query == query.trim()) {
                val localIds = results.mapTo(HashSet()) { it.imdbId }
                val web = webResults.filter { it.imdbId !in localIds }
                item(span = { GridItemSpan(maxLineSpan) }, key = "web-header") {
                    WebHeader(webSearch, web.isEmpty())
                }
                items(web, key = { "web:" + it.id }) { movie ->
                    PosterCard(
                        movie = movie,
                        onClick = { onOpenMovie(movie) },
                        onFocused = {},
                        locked = isLocked(movie),
                        watched = isWatched(movie),
                        focusRequester = returnFocus.takeIf { movie.id == returnTo },
                    )
                }
            }
        }
    }
}

@Composable
private fun WebHeader(state: WebSearchState, nothingNew: Boolean) {
    val note = when {
        state.loading -> stringResource(R.string.search_web_loading)
        state.failed -> stringResource(R.string.search_web_failed)
        nothingNew -> stringResource(R.string.search_web_none, state.query)
        else -> null
    }
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(
            stringResource(R.string.search_web_title),
            style = ScaryType.RowTitle,
            modifier = Modifier.semantics { heading() },
        )
        if (note != null) {
            BasicText(
                note,
                style = ScaryType.Body.copy(color = ScaryColors.Ash),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** True when some activity on the TV answers [intent]. Needs a matching <queries> entry on Android 11+. */
private fun Context.canHandle(intent: Intent): Boolean {
    val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.queryIntentActivities(intent, 0)
    }
    return matches.isNotEmpty()
}

/** The library's matches for [query], from [index]. */
private class LocalResults(val query: String, val movies: List<Movie>, val index: Search.Index? = null, val filter: SearchFilter = SearchFilter.NONE)

/** The library's answer: the text's matches, narrowed by the filter; with no text, what the filter alone picks. */
private fun Search.Index.answer(query: String, filter: SearchFilter, isWatched: (Movie) -> Boolean): List<Movie> = when {
    query.isBlank() -> if (filter.active) browse { filter.matches(it, isWatched(it)) } else emptyList()
    filter.active -> query(query) { filter.matches(it, isWatched(it)) }
    else -> query(query)
}

/** Number ranges ("1980–1989", "4–5") read left to right in every language. */
private fun ltr(text: String): String = "\u2066$text\u2069"

/**
 * The filters, under the search field: OK on one moves it to its next value and back to "any". Each says its value in
 * words, so nothing depends on colour; "Clear filters" shows once one is set.
 */
@Composable
private fun FilterRow(filter: SearchFilter, onChange: (SearchFilter) -> Unit, firstFocus: FocusRequester, onClear: () -> Unit) {
    val thisYear = remember { java.time.LocalDate.now().year }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = SidePadding).padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScaryButton(
            text = stringResource(
                when (filter.kind) {
                    null -> R.string.filter_kind_all
                    MediaKind.MOVIE -> R.string.filter_kind_films
                    MediaKind.SERIES -> R.string.filter_kind_series
                },
            ),
            onClick = { onChange(filter.nextKind()) },
            modifier = Modifier.testTag(SEARCH_FILTER_KIND_TAG),
            focusRequester = firstFocus,
        )
        ScaryButton(
            text = when (val decade = filter.decade) {
                null -> stringResource(R.string.filter_years_any)
                SearchFilter.OLDER -> stringResource(R.string.filter_years_before, ltr(SearchFilter.OLDEST_DECADE.toString()))
                else -> stringResource(R.string.filter_years, ltr("$decade–${decade + 9}"))
            },
            onClick = { onChange(filter.nextDecade(thisYear)) },
            modifier = Modifier.testTag(SEARCH_FILTER_YEARS_TAG),
        )
        ScaryButton(
            text = filter.fear?.let { stringResource(R.string.filter_fear, ltr(if (it.levels.first == it.levels.last) "${it.levels.first}" else "${it.levels.first}–${it.levels.last}")) }
                ?: stringResource(R.string.filter_fear_any),
            onClick = { onChange(filter.nextFear()) },
            modifier = Modifier.testTag(SEARCH_FILTER_FEAR_TAG),
        )
        ScaryButton(
            text = stringResource(if (filter.unwatchedOnly) R.string.filter_unwatched_on else R.string.filter_unwatched_off),
            onClick = { onChange(filter.copy(unwatchedOnly = !filter.unwatchedOnly)) },
            modifier = Modifier.testTag(SEARCH_FILTER_UNWATCHED_TAG),
        )
        if (filter.active) {
            ScaryButton(
                text = stringResource(R.string.filter_clear),
                onClick = onClear,
                modifier = Modifier.testTag(SEARCH_FILTER_CLEAR_TAG),
            )
        }
    }
}

/**
 * The last search index built, for the catalog and language it was built from. One at a time: the catalog changes
 * as online rows load, and only the newest one is searched.
 */
private object SearchIndexCache {
    private class Entry(val movies: List<Movie>, val locale: Locale?, val index: Search.Index)

    @Volatile
    private var last: Entry? = null

    fun cached(movies: List<Movie>, locale: Locale?): Search.Index? =
        last?.takeIf { it.movies === movies && it.locale == locale }?.index

    fun build(movies: List<Movie>, locale: Locale?, resources: Resources): Search.Index {
        cached(movies, locale)?.let { return it }
        // Genre names in the current language, so "רוחות" or "ghosts" both work; each name is read once.
        val names = HashMap<Int, String>()
        fun name(res: Int): String = names.getOrPut(res) { resources.getString(res) }
        val index = Search.Index(movies) { movie -> (listOf(movie.genre.labelRes()) + movie.subgenres.map { it.labelRes() }).map(::name) }
        last = Entry(movies, locale, index)
        return index
    }
}
