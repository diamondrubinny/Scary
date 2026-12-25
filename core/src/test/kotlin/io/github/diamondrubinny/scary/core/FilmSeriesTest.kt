// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.catalog.CatalogException
import io.github.diamondrubinny.scary.core.catalog.FilmSeries
import io.github.diamondrubinny.scary.core.catalog.FilmSeriesBrowse
import io.github.diamondrubinny.scary.core.model.Genre
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FilmSeriesTest {
    private fun imdb(n: Int) = "tt%07d".format(n)
    private fun id(n: Int) = "cm_" + imdb(n)
    private fun film(n: Int, year: Int) = Movie(id = id(n), imdbId = imdb(n), title = "Film $n", year = year, genre = Genre.HORROR)

    /** Twelve small series of two films each (films 101 and 102, 201 and 202…), so a file is never too small. */
    private val filler = (1..12).map { s -> Triple("Q9${s.toString().padStart(3, '0')}", "Filler $s", listOf(s * 100 + 1, s * 100 + 2)) }

    private fun entry(qid: String, en: String?, films: List<Int>, more: String = ""): String {
        val names = listOfNotNull(en?.let { "\"en\":\"$it\"" }, more.takeIf { it.isNotEmpty() }).joinToString(",")
        return """{"id":"$qid","n":{$names},"f":[${films.joinToString(",") { "\"${imdb(it)}\"" }}]}"""
    }

    private fun file(vararg entries: String, version: Int = 1, generated: String = "2026-12-26", withFiller: Boolean = true): String {
        val all = entries.toList() + if (withFiller) filler.map { entry(it.first, it.second, it.third) } else emptyList()
        return """{"version":$version,"source":"Wikidata","generated":"$generated","series":[${all.joinToString(",")}]}"""
    }

    private val known: Set<String> = ((1..20) + filler.flatMap { it.third }).map(::id).toSet()

    private val halloween = entry("Q1364022", "Halloween", listOf(1, 2, 3, 4, 5), "\"he\":\"ליל המסכות\"")
    private val saw = entry("Q1130799", "Saw", listOf(6, 7, 8))

    @Test
    fun `a series is its id, its names and the catalog's films in the file's order`() {
        val index = FilmSeries.parse(file(saw, halloween), known)
        assertEquals("The one with the most films comes first", "Halloween", index.series.first().name)
        val series = index.series("Q1364022")!!
        assertEquals("ליל המסכות", series.nameIn(Language.HE))
        assertEquals("A language Wikidata has no name in shows the English one", "Halloween", series.nameIn(Language.RU))
        assertEquals((1..5).map(::id), series.films)
        assertEquals("2026-12-26", index.generated)
        assertEquals(0, index.dropped)
        assertEquals(14, index.series.size)
    }

    @Test
    fun `a film the catalog on this TV does not hold is left out, and a series of one film is no series`() {
        val partly = known - id(2) - id(7) - id(8)
        val index = FilmSeries.parse(file(halloween, saw), partly)
        assertEquals(listOf(1, 3, 4, 5).map(::id), index.series("Q1364022")!!.films)
        assertNull("Only one of Saw's films is here", index.series("Q1130799"))
        assertEquals(1, index.dropped)
    }

    @Test
    fun `a series that breaks a rule is dropped and counted, and the others stay`() {
        val index = FilmSeries.parse(
            file(
                halloween,
                entry("X1", "No such id", listOf(6, 7)),
                entry("Q21", null, listOf(6, 7)),
                entry("Q22", "One film", listOf(6)),
                entry("Q23", "A film that is no film", listOf(6, 7)).replace(imdb(7), "tt12"),
                entry("Q24", "An unknown language", listOf(6, 7), "\"xx\":\"Nom\""),
                entry("Q25", "A name\\u202Ethat turns the line", listOf(6, 7)),
                entry("Q26", "N".repeat(81), listOf(6, 7)),
                entry("Q1364022", "Halloween again", listOf(6, 7)),
                entry("Q27", "Too many films", (1..61).toList()),
            ),
            known,
        )
        assertEquals(9, index.dropped)
        assertEquals("Halloween", index.series("Q1364022")!!.name)
        assertEquals(13, index.series.size)
    }

    @Test
    fun `a film named twice in a series counts once`() {
        val index = FilmSeries.parse(file(entry("Q30", "Twice", listOf(6, 6, 7))), known)
        assertEquals(listOf(6, 7).map(::id), index.series("Q30")!!.films)
        assertNull("Two mentions of one film are not two films", FilmSeries.parse(file(halloween, entry("Q31", "Same", listOf(6, 6))), known).series("Q31"))
    }

    @Test
    fun `a file that is off as a whole is refused`() {
        fun refused(text: String, why: String) {
            try {
                FilmSeries.parse(text, known)
                fail("Expected a refusal: $why")
            } catch (e: CatalogException) {
                assertTrue(why, e.problems.isNotEmpty())
            }
        }
        refused("not json", "not json")
        refused(file(halloween, version = 2), "another version")
        refused(file(halloween, generated = "yesterday"), "no date")
        refused(file(halloween, saw, withFiller = false), "too few series")
        refused(" ".repeat(FilmSeries.MAX_CHARS + 1), "too large")
        val tooMany = (1..FilmSeries.MAX_SERIES + 1).map { entry("Q${1000 + it}", "S$it", listOf(1, 2)) }.toTypedArray()
        refused(file(*tooMany, withFiller = false), "too many series")
    }

    @Test
    fun `a field the reader does not know is ignored`() {
        val text = file(halloween).replace("\"source\":\"Wikidata\"", "\"source\":\"Wikidata\",\"later\":{\"a\":[1,2]}")
        assertNotNull(FilmSeries.parse(text, known).series("Q1364022"))
    }

    @Test
    fun `the series of a film are found, the one with the most films first`() {
        val trilogy = entry("Q500", "Halloween, the new trilogy", listOf(4, 5))
        val index = FilmSeries.parse(file(trilogy, halloween), known)
        assertEquals(listOf("Q1364022", "Q500"), index.seriesOf(id(5)).map { it.id })
        assertTrue(index.seriesOf(id(20)).isEmpty())
    }

    private val years = mapOf(1 to 1978, 2 to 1981, 3 to 1982, 4 to 2018, 5 to 2022, 6 to 2004, 7 to 2005, 8 to 2023)
    private val films: Map<String, Movie> =
        (years.map { (n, year) -> film(n, year) } + filler.flatMap { it.third }.map { film(it, 1990) }).associateBy { it.id }
    private val everything: (String) -> Movie? = { films[it] }

    @Test
    fun `the list shows each series with the films that would open, sorted as asked`() {
        val index = FilmSeries.parse(file(saw, halloween, withFiller = true), known)
        val most = FilmSeriesBrowse.entries(index, Language.HE, everything, FilmSeriesBrowse.Sort.MOST_FILMS)
        assertEquals(listOf("ליל המסכות" to 5, "Saw" to 3), most.take(2).map { it.name to it.count })
        assertEquals(1978 to 2022, most.first().firstYear to most.first().lastYear)
        assertEquals("The first film stands for the series", id(1), most.first().cover.id)
        val newest = FilmSeriesBrowse.entries(index, Language.EN, everything, FilmSeriesBrowse.Sort.NEWEST)
        assertEquals(listOf("Saw", "Halloween"), newest.take(2).map { it.name })
        val byName = FilmSeriesBrowse.entries(index, Language.EN, everything, FilmSeriesBrowse.Sort.NAME)
        assertEquals("Filler 1", byName.first().name)
        assertEquals(listOf("Halloween", "Saw"), byName.takeLast(2).map { it.name })
    }

    @Test
    fun `a series with fewer than two films the viewer may see is not listed`() {
        val index = FilmSeries.parse(file(saw, halloween), known)
        val family: (String) -> Movie? = { movieId -> films[movieId]?.takeIf { it.id in setOf(id(1), id(2), id(6)) } }
        val listed = FilmSeriesBrowse.entries(index, Language.EN, family, FilmSeriesBrowse.Sort.MOST_FILMS)
        assertEquals(listOf("Halloween" to 2), listed.map { it.name to it.count })
        assertNull(FilmSeriesBrowse.page(index.series("Q1130799")!!, Language.EN, family) { false })
    }

    @Test
    fun `a series' page keeps the order the films came out in and counts the ones seen`() {
        val index = FilmSeries.parse(file(halloween), known)
        val page = FilmSeriesBrowse.page(index.series("Q1364022")!!, Language.HE, everything) { it in setOf(id(1), id(3)) }!!
        assertEquals("ליל המסכות", page.name)
        assertEquals((1..5).map(::id), page.films.map { it.id })
        assertEquals(2, page.watched)
        assertEquals("1978–2022", FilmSeriesBrowse.years(page.firstYear, page.lastYear))
        assertEquals("2004", FilmSeriesBrowse.years(2004, 2004))
    }

    @Test
    fun `a film's own page gets the largest series the viewer may see of it`() {
        val trilogy = entry("Q500", "Halloween, the new trilogy", listOf(4, 5))
        val index = FilmSeries.parse(file(trilogy, halloween), known)
        assertEquals("Q1364022", FilmSeriesBrowse.of(index, id(5), Language.EN, everything)!!.id)
        val onlyTheNew: (String) -> Movie? = { movieId -> films[movieId]?.takeIf { it.year >= 2018 } }
        assertEquals("Both series come to the same two films, and the first is taken", "Q1364022", FilmSeriesBrowse.of(index, id(5), Language.EN, onlyTheNew)!!.id)
        assertNull(FilmSeriesBrowse.of(index, id(20), Language.EN, everything))
        assertNull(FilmSeriesBrowse.of(index, id(1), Language.EN) { null })
    }
}
