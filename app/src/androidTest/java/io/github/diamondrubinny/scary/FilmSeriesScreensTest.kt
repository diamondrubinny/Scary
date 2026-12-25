// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.diamondrubinny.scary.core.catalog.FilmSeriesBrowse
import io.github.diamondrubinny.scary.core.model.Genre
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.ui.home.FilmSeriesPageUi
import io.github.diamondrubinny.scary.ui.home.FilmSeriesUi
import io.github.diamondrubinny.scary.ui.series.FILM_SERIES_CARD_TAG
import io.github.diamondrubinny.scary.ui.series.FILM_SERIES_PAGE_BUCKET_TAG
import io.github.diamondrubinny.scary.ui.series.FILM_SERIES_PAGE_NAME_TAG
import io.github.diamondrubinny.scary.ui.series.FILM_SERIES_PAGE_SEEN_TAG
import io.github.diamondrubinny.scary.ui.series.FILM_SERIES_STATUS_TAG
import io.github.diamondrubinny.scary.ui.series.FILM_SERIES_UPDATE_TAG
import io.github.diamondrubinny.scary.ui.series.FilmSeriesPageScreen
import io.github.diamondrubinny.scary.ui.series.FilmSeriesScreen
import io.github.diamondrubinny.scary.ui.series.filmSeriesNumberTag
import io.github.diamondrubinny.scary.ui.theme.ScaryTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The film series screens (docs/FILM_SERIES_PLAN.md), on their own: what the list and a series' page show, say to a
 * screen reader and open. Nothing is downloaded here: the test hands the screens what the view model would.
 */
@RunWith(AndroidJUnit4::class)
class FilmSeriesScreensTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int, vararg args: Any) = rule.activity.getString(id, *args)
    private fun films(count: Int) = rule.activity.resources.getQuantityString(R.plurals.people_films, count, count)
    private fun film(n: Int, year: Int, rating: Double? = null) =
        Movie(id = "cm_tt000000$n", imdbId = "tt000000$n", title = "Night $n", year = year, genre = Genre.HORROR, imdbRating = rating)

    @Test
    fun theListShowsEachSeriesWithItsFilmsAndYearsAndOpensItsPage() {
        val halloween = FilmSeriesBrowse.Entry("Q1364022", "Halloween", listOf(film(1, 1978), film(2, 1981), film(3, 2022)))
        val saw = FilmSeriesBrowse.Entry("Q1130799", "Saw", listOf(film(4, 2004), film(5, 2004)))
        val opened = mutableListOf<String>()
        val asked = mutableListOf<FilmSeriesBrowse.Sort>()
        rule.runOnUiThread { rule.activity.setContent {
            ScaryTheme {
                FilmSeriesScreen(
                    ui = FilmSeriesUi(entries = listOf(halloween, saw), loading = false),
                    onLoad = { asked += it },
                    onOpenSeries = { opened += it },
                    onUpdateCatalog = {},
                )
            }
        } }
        rule.onAllNodes(hasTestTag(FILM_SERIES_CARD_TAG)).assertCountEquals(2)
        // A card says the name, how many films would open, and their years; one year when they are all of it.
        rule.onNode(hasContentDescription("Halloween, ${films(3)}, 1978–2022")).assertExists()
        rule.onNode(hasContentDescription("Saw, ${films(2)}, 2004")).performClick()
        assertEquals(listOf("Q1130799"), opened)
        val note = rule.activity.resources.getQuantityString(R.plurals.film_series_note, 2, 2)
        rule.onNode(hasTestTag(FILM_SERIES_STATUS_TAG)).assertTextEquals(note + " " + text(R.string.people_source))
        // Another order is asked of the view model, not worked out here.
        rule.onNode(hasText(text(R.string.film_series_sort_newest)), useUnmergedTree = true).performClick()
        assertEquals(FilmSeriesBrowse.Sort.NEWEST, asked.last())
    }

    @Test
    fun aTvWithoutTheIndexOffersToFetchTheCatalog() {
        var fetched = 0
        rule.runOnUiThread { rule.activity.setContent {
            ScaryTheme {
                FilmSeriesScreen(ui = FilmSeriesUi(loading = false, missing = true), onLoad = {}, onOpenSeries = {}, onUpdateCatalog = { fetched++ })
            }
        } }
        rule.onNode(hasText(text(R.string.film_series_missing_title))).assertExists()
        rule.onAllNodes(hasTestTag(FILM_SERIES_CARD_TAG)).assertCountEquals(0)
        rule.onNode(hasTestTag(FILM_SERIES_UPDATE_TAG)).performClick()
        assertEquals(1, fetched)
    }

    @Test
    fun aSeriesPageNumbersItsFilmsAndCountsTheOnesSeen() {
        val all = listOf(film(1, 1978, 7.7), film(2, 1981), film(3, 2022))
        val page = FilmSeriesBrowse.Page("Q1364022", "Halloween", all, watched = 1)
        val opened = mutableListOf<String>()
        var added: List<Movie>? = null
        rule.runOnUiThread { rule.activity.setContent {
            ScaryTheme {
                FilmSeriesPageScreen(
                    id = "Q1364022",
                    ui = FilmSeriesPageUi("Q1364022", page),
                    onLoad = {},
                    onOpenMovie = { opened += it.id },
                    onAddAllToBucket = { added = it },
                    language = Language.EN,
                    isWatched = { it.id == all[0].id },
                )
            }
        } }
        rule.onNode(hasTestTag(FILM_SERIES_PAGE_NAME_TAG)).assertTextEquals("Halloween")
        rule.onNode(hasTestTag(FILM_SERIES_PAGE_SEEN_TAG)).assertTextEquals(text(R.string.film_series_page_seen, 1, 3))
        for (number in 1..3) rule.onNode(hasTestTag(filmSeriesNumberTag(number)), useUnmergedTree = true).assertExists()
        // A film's card says where it stands in the series before its name.
        rule.onNode(hasContentDescription(text(R.string.film_series_number, 2) + ", Night 2", substring = true)).performClick()
        assertEquals(listOf(all[1].id), opened)
        rule.onNode(hasTestTag(FILM_SERIES_PAGE_BUCKET_TAG)).performClick()
        assertEquals(all, added)
    }
}
