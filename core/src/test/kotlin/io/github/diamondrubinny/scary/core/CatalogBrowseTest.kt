// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.catalog.CatalogBrowse
import io.github.diamondrubinny.scary.core.catalog.SearchFilter
import io.github.diamondrubinny.scary.core.model.Genre
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.MediaKind
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.core.model.Subgenre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogBrowseTest {
    private fun film(
        id: String,
        title: String,
        year: Int,
        rating: Double? = null,
        minutes: Int = 0,
        subgenres: List<Subgenre> = emptyList(),
        fear: Int? = null,
        titleHe: String = "",
        kind: MediaKind = MediaKind.MOVIE,
    ) = Movie(
        id = id, imdbId = "tt$id", title = title, titleHe = titleHe, year = year, genre = Genre.HORROR, subgenres = subgenres,
        imdbRating = rating, runtimeMin = minutes, fear = fear, kind = kind,
    )

    private val shining = film("1", "The Shining", 1980, 8.4, 146, listOf(Subgenre.PSYCHOLOGICAL, Subgenre.HAUNTED_HOUSE), fear = 4, titleHe = "הניצוץ")
    private val thing = film("2", "The Thing", 1982, 8.2, 109, listOf(Subgenre.CREATURE, Subgenre.SCI_FI), fear = 5, titleHe = "הדבר")
    private val fly = film("3", "The Fly", 1986, 7.6, 96, listOf(Subgenre.BODY, Subgenre.SCI_FI), fear = 4)
    private val halloween = film("4", "Halloween", 1978, 7.7, 91, listOf(Subgenre.SLASHER), fear = 3)
    private val unknown = film("5", "An Unrated Film", 1985)
    private val series = film("6", "Evil", 2019, 7.8, 43, listOf(Subgenre.POSSESSION), kind = MediaKind.SERIES)
    private val all = listOf(shining, thing, fly, halloween, unknown, series)

    private fun titles(query: CatalogBrowse.Query, language: Language = Language.EN, watched: Set<String> = emptySet()) =
        CatalogBrowse.results(all, query, language) { it.id in watched }.movies.map { it.title }

    @Test
    fun `with nothing picked the whole catalog shows, best rated first and unrated films last`() {
        val query = CatalogBrowse.Query()
        assertFalse(query.active)
        assertEquals(listOf("The Shining", "The Thing", "Evil", "Halloween", "The Fly", "An Unrated Film"), titles(query))
        assertEquals(6, CatalogBrowse.results(all, query, Language.EN).total)
    }

    @Test
    fun `a decade, a subgenre, a rating and a length each narrow, and together they all must fit`() {
        val eighties = CatalogBrowse.Query(filter = SearchFilter(decade = 1980))
        assertTrue(eighties.active)
        assertEquals(listOf("The Shining", "The Thing", "The Fly", "An Unrated Film"), titles(eighties))
        assertEquals(listOf("The Thing", "The Fly"), titles(CatalogBrowse.Query(subgenre = Subgenre.SCI_FI)))
        assertEquals("A film with no rating fits no rating", listOf("The Shining", "The Thing"), titles(CatalogBrowse.Query(rating = CatalogBrowse.Rating.EIGHT)))
        assertEquals("A film with no length fits no length", listOf("Evil"), titles(CatalogBrowse.Query(length = CatalogBrowse.Length.NINETY)))
        val together = CatalogBrowse.Query(SearchFilter(decade = 1980), Subgenre.SCI_FI, CatalogBrowse.Rating.SEVEN, CatalogBrowse.Length.TWO_HOURS)
        assertEquals(listOf("The Thing", "The Fly"), titles(together))
        assertEquals(listOf("The Thing", "The Fly"), titles(together.copy(filter = SearchFilter(decade = 1980, fear = SearchFilter.FearBand.INTENSE))))
        assertTrue(titles(together.copy(filter = SearchFilter(decade = 1980, fear = SearchFilter.FearBand.MEDIUM))).isEmpty())
    }

    @Test
    fun `films or series, and only what was not watched, come from the search screen's own filter`() {
        assertEquals(listOf("Evil"), titles(CatalogBrowse.Query(filter = SearchFilter(kind = MediaKind.SERIES))))
        val unwatched = CatalogBrowse.Query(filter = SearchFilter(kind = MediaKind.MOVIE, unwatchedOnly = true))
        assertEquals(listOf("The Thing", "The Fly", "An Unrated Film"), titles(unwatched, watched = setOf("1", "4")))
    }

    @Test
    fun `newest first goes by year, and by title follows the language shown`() {
        assertEquals(
            listOf("Evil", "The Fly", "An Unrated Film", "The Thing", "The Shining", "Halloween"),
            titles(CatalogBrowse.Query(sort = CatalogBrowse.Sort.NEWEST)),
        )
        assertEquals(
            listOf("An Unrated Film", "Evil", "Halloween", "The Fly", "The Shining", "The Thing"),
            titles(CatalogBrowse.Query(sort = CatalogBrowse.Sort.TITLE)),
        )
        // In Hebrew the two films with a Hebrew title sort by it: after the Latin titles, "הדבר" before "הניצוץ".
        assertEquals(
            listOf("An Unrated Film", "Evil", "Halloween", "The Fly", "The Thing", "The Shining"),
            titles(CatalogBrowse.Query(sort = CatalogBrowse.Sort.TITLE), Language.HE),
        )
    }

    @Test
    fun `the count is of every film that fits, even when fewer are shown`() {
        val result = CatalogBrowse.results(all, CatalogBrowse.Query(), Language.EN, limit = 2)
        assertEquals(listOf("The Shining", "The Thing"), result.movies.map { it.title })
        assertEquals(6, result.total)
        assertTrue(CatalogBrowse.results(all, CatalogBrowse.Query(), Language.EN, limit = 0).movies.isEmpty())
    }

    @Test
    fun `OK on rating or length moves to the next value and back to any, and clearing keeps the order`() {
        var query = CatalogBrowse.Query()
        val ratings = (1..4).map { query = query.nextRating(); query.rating }
        assertEquals(listOf(CatalogBrowse.Rating.SIX, CatalogBrowse.Rating.SEVEN, CatalogBrowse.Rating.EIGHT, null), ratings)
        val lengths = (1..3).map { query = query.nextLength(); query.length }
        assertEquals(listOf(CatalogBrowse.Length.NINETY, CatalogBrowse.Length.TWO_HOURS, null), lengths)
        val picked = CatalogBrowse.Query(SearchFilter(decade = 1980), Subgenre.GHOST, CatalogBrowse.Rating.SIX, CatalogBrowse.Length.NINETY, CatalogBrowse.Sort.NEWEST)
        val cleared = picked.cleared()
        assertFalse(cleared.active)
        assertEquals(CatalogBrowse.Sort.NEWEST, cleared.sort)
        assertNull(cleared.subgenre)
    }

    @Test
    fun `a synopsis in the viewer's own language is given only when there is one`() {
        val both = shining.copy(synopsisHe = "סופר מאבד את שפיותו.", synopsisEn = "A writer loses his mind.", synopses = mapOf("ru" to "Писатель сходит с ума."))
        assertEquals("סופר מאבד את שפיותו.", both.synopsisIn(Language.HE))
        assertEquals("A writer loses his mind.", both.synopsisIn(Language.EN))
        assertEquals("Писатель сходит с ума.", both.synopsisIn(Language.RU))
        assertNull("No Arabic text: nothing, where synopsis() falls back to English", both.synopsisIn(Language.AR))
        assertEquals("A writer loses his mind.", both.synopsis(Language.AR))
        val englishOnly = shining.copy(synopsisEn = "A writer loses his mind.")
        assertNull(englishOnly.synopsisIn(Language.HE))
        assertNull(shining.synopsisIn(Language.EN))
    }

    @Test
    fun `the subgenres offered are the ones films carry, the most common first`() {
        assertEquals(Subgenre.SCI_FI, CatalogBrowse.subgenres(all).first())
        assertFalse(Subgenre.GIALLO in CatalogBrowse.subgenres(all))
        assertEquals(7, CatalogBrowse.subgenres(all).size)
        assertTrue(CatalogBrowse.subgenres(emptyList()).isEmpty())
    }
}
