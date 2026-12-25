// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.catalog.People
import io.github.diamondrubinny.scary.core.catalog.PeopleBrowse
import io.github.diamondrubinny.scary.core.model.Genre
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleBrowseTest {
    private fun film(n: Int, year: Int = 1970 + n, rating: Double? = null) =
        Movie(id = "cm_tt100000$n", imdbId = "tt100000$n", title = "Film $n", year = year, genre = Genre.HORROR, imdbRating = rating)

    private val films = listOf(film(1, rating = 7.7), film(2, rating = 8.2), film(3, rating = 6.8), film(4), film(5, rating = 8.2))
    private val byId = films.associateBy { it.id }
    private fun ids(vararg n: Int) = n.map { "cm_tt100000$it" }

    private val carpenter = People.Person("Q95008", "John Carpenter", mapOf("he" to "ג'ון קרפנטר"), directed = ids(1, 2, 3), acted = ids(3, 4))
    private val craven = People.Person("Q223992", "Wes Craven", emptyMap(), directed = ids(4, 5), acted = emptyList())
    private val curtis = People.Person("Q106997", "Jamie Lee Curtis", mapOf("he" to "ג'יימי לי קרטיס"), directed = emptyList(), acted = ids(1, 3))
    private val index = People.Index(listOf(carpenter, craven, curtis), "2026-12-20", dropped = 0)
    private val all: (String) -> Boolean = { true }

    @Test
    fun `directors and actors are listed apart, with the films that would open`() {
        val directors = PeopleBrowse.entries(index, PeopleBrowse.Role.DIRECTOR, Language.EN, all, PeopleBrowse.Sort.MOST_FILMS)
        assertEquals(listOf("John Carpenter" to 3, "Wes Craven" to 2), directors.map { it.name to it.films })
        assertEquals("JC", directors.first().initials)
        val actors = PeopleBrowse.entries(index, PeopleBrowse.Role.ACTOR, Language.HE, all, PeopleBrowse.Sort.MOST_FILMS)
        assertEquals(listOf("ג'ון קרפנטר", "ג'יימי לי קרטיס"), actors.map { it.name })
        assertEquals(listOf(2, 2), actors.map { it.films })
    }

    @Test
    fun `a person none of whose films the viewer may see is not listed, and counts are of visible films`() {
        val onlyFirstTwo: (String) -> Boolean = { it in ids(1, 2) }
        val directors = PeopleBrowse.entries(index, PeopleBrowse.Role.DIRECTOR, Language.EN, onlyFirstTwo, PeopleBrowse.Sort.MOST_FILMS)
        assertEquals(listOf("John Carpenter" to 2), directors.map { it.name to it.films })
        assertTrue(PeopleBrowse.entries(index, PeopleBrowse.Role.DIRECTOR, Language.EN, { false }, PeopleBrowse.Sort.NAME).isEmpty())
    }

    @Test
    fun `sorting by name follows the language shown`() {
        val byName = PeopleBrowse.entries(index, PeopleBrowse.Role.ACTOR, Language.EN, all, PeopleBrowse.Sort.NAME)
        assertEquals(listOf("Jamie Lee Curtis", "John Carpenter"), byName.map { it.name })
    }

    @Test
    fun `a query narrows by the name shown or the English one, and a single letter is ignored`() {
        val role = PeopleBrowse.Role.DIRECTOR
        assertEquals(listOf("Wes Craven"), PeopleBrowse.entries(index, role, Language.EN, all, PeopleBrowse.Sort.NAME, "crav").map { it.name })
        assertEquals(listOf("ג'ון קרפנטר"), PeopleBrowse.entries(index, role, Language.HE, all, PeopleBrowse.Sort.NAME, "קרפנטר").map { it.name })
        assertEquals("The English name finds a person shown in Hebrew", listOf("ג'ון קרפנטר"), PeopleBrowse.entries(index, role, Language.HE, all, PeopleBrowse.Sort.NAME, "CARPENTER").map { it.name })
        assertEquals(2, PeopleBrowse.entries(index, role, Language.EN, all, PeopleBrowse.Sort.NAME, "c").size)
        assertTrue(PeopleBrowse.entries(index, role, Language.EN, all, PeopleBrowse.Sort.NAME, "nobody").isEmpty())
    }

    @Test
    fun `search finds people in either role, the ones with the most films first`() {
        val found = PeopleBrowse.find(index, "j", Language.EN, all)
        assertTrue("One letter finds nobody", found.isEmpty())
        val c = PeopleBrowse.find(index, "ca", Language.EN, all)
        assertEquals(listOf("John Carpenter"), c.map { it.name })
        assertEquals("Directed and acted in, counted once", 4, c.first().films)
        assertEquals(2, PeopleBrowse.find(index, "en", Language.EN, all).size)
        assertEquals(1, PeopleBrowse.find(index, "en", Language.EN, all, limit = 1).size)
        assertTrue(PeopleBrowse.find(index, "zz", Language.EN, all).isEmpty())
    }

    @Test
    fun `a person's page lists directed and acted films in the order asked for, and counts what was watched`() {
        val watched: (String) -> Boolean = { it in ids(1, 3) }
        val byYear = PeopleBrowse.page(carpenter, Language.HE, byId::get, PeopleBrowse.FilmSort.YEAR, watched)!!
        assertEquals("ג'ון קרפנטר", byYear.name)
        assertEquals("גק", byYear.initials)
        assertEquals(ids(3, 2, 1), byYear.directed.map { it.id })
        assertEquals(ids(4, 3), byYear.acted.map { it.id })
        assertEquals(4, byYear.total)
        assertEquals(2, byYear.watched)
        val byRating = PeopleBrowse.page(carpenter, Language.EN, byId::get, PeopleBrowse.FilmSort.RATING, watched)!!
        assertEquals(ids(2, 1, 3), byRating.directed.map { it.id })
        assertEquals("A film without a rating comes last", ids(3, 4), byRating.acted.map { it.id })
        assertNull("Nothing would open: no page", PeopleBrowse.page(carpenter, Language.EN, { null }, PeopleBrowse.FilmSort.YEAR, watched))
    }

    @Test
    fun `a name from a film's page finds its person, and that film is on their page`() {
        assertEquals("Q95008", PeopleBrowse.idOf(index, " john  CARPENTER "))
        assertEquals("The name in another language finds them too", "Q106997", PeopleBrowse.idOf(index, "ג'יימי לי קרטיס"))
        assertNull("Part of a name is not that person", PeopleBrowse.idOf(index, "John"))
        assertNull(PeopleBrowse.idOf(index, "  "))
        val page = PeopleBrowse.page(curtis, Language.EN, byId::get, PeopleBrowse.FilmSort.YEAR, { false }, alsoActed = listOf(films[4], films[0]))!!
        assertEquals("A film from a cast list joins the index's, each film once", ids(5, 3, 1), page.acted.map { it.id })
        assertTrue(page.directed.isEmpty())
    }

    @Test
    fun `sorting does not depend on the order of the index`() {
        val reversed = People.Index(listOf(curtis, craven, carpenter), "2026-12-20", dropped = 0)
        val directors = PeopleBrowse.entries(reversed, PeopleBrowse.Role.DIRECTOR, Language.EN, all, PeopleBrowse.Sort.MOST_FILMS)
        assertEquals(listOf("John Carpenter", "Wes Craven"), directors.map { it.name })
        val actors = PeopleBrowse.entries(reversed, PeopleBrowse.Role.ACTOR, Language.EN, all, PeopleBrowse.Sort.MOST_FILMS)
        assertEquals("With as many films, by name", listOf("Jamie Lee Curtis", "John Carpenter"), actors.map { it.name })
    }

    @Test
    fun `initials are the first letters of the first and the last word`() {
        assertEquals("JC", PeopleBrowse.initials("John Carpenter"))
        assertEquals("GR", PeopleBrowse.initials("George A. Romero"))
        assertEquals("גק", PeopleBrowse.initials("ג'ון קרפנטר"))
        assertEquals("GT", PeopleBrowse.initials("guillermo del toro"))
        assertEquals("C", PeopleBrowse.initials("Cher"))
        assertEquals("", PeopleBrowse.initials("  1408 "))
    }

    @Test
    fun `a person's years and TMDB number reach the card, the search and the page`() {
        val known = People.Index(
            listOf(carpenter.copy(born = 1948, tmdbId = 11770), craven.copy(born = 1939, died = 2015), curtis),
            "2026-12-25",
            dropped = 0,
        )
        val directors = PeopleBrowse.entries(known, PeopleBrowse.Role.DIRECTOR, Language.EN, all, PeopleBrowse.Sort.MOST_FILMS)
        assertEquals(listOf(Triple(1948, null, 11770L), Triple(1939, 2015, null)), directors.map { Triple(it.born, it.died, it.tmdbId) })
        val found = PeopleBrowse.find(known, "craven", Language.EN, all).single()
        assertEquals(1939 to 2015, found.born to found.died)
        val page = PeopleBrowse.page(known.person("Q95008")!!, Language.HE, byId::get, PeopleBrowse.FilmSort.YEAR, { false })!!
        assertEquals(Triple(1948, null, 11770L), Triple(page.born, page.died, page.tmdbId))
        // Somebody the index knows nothing more about stays as they were.
        val actor = PeopleBrowse.entries(known, PeopleBrowse.Role.ACTOR, Language.EN, all, PeopleBrowse.Sort.NAME).first { it.id == "Q106997" }
        assertEquals(Triple(null, null, null), Triple(actor.born, actor.died, actor.tmdbId))
    }
}
