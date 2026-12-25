// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.catalog.CatalogException
import io.github.diamondrubinny.scary.core.catalog.People
import io.github.diamondrubinny.scary.core.model.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleTest {
    private fun imdb(n: Int) = "tt" + (1_000_000 + n)

    private fun movie(n: Int) = "cm_" + imdb(n)

    private val known = (1..500).map(::movie).toSet()

    private fun list(films: List<Int>) = films.joinToString(",") { "\"${imdb(it)}\"" }

    private fun person(n: Int, directed: List<Int> = listOf(n, n + 1, n + 2), acted: List<Int> = emptyList(), names: String = """"en":"Person $n"""") =
        """{"id":"Q$n","n":{$names},"d":[${list(directed)}],"a":[${list(acted)}]}"""

    /** An index of [count] plain directors, with [first] in front. */
    private fun index(first: List<String> = emptyList(), count: Int = 150, version: Int = 1, generated: String = "2026-12-19") =
        """{"version":$version,"source":"test","generated":"$generated","people":[${(first + (1..count).map { person(it) }).joinToString(",")}]}"""

    private fun refused(text: String) = runCatching { People.parse(text, known) }.exceptionOrNull() is CatalogException

    @Test
    fun `the index gives people with their films as movie ids, in its order`() {
        val carpenter = """{"id":"Q95008","n":{"en":"John Carpenter","he":"ג'ון קרפנטר"},"d":[${list(listOf(7, 8, 9))}],"a":[${list(listOf(9, 10))}],"born":1948}"""
        val result = People.parse(index(listOf(carpenter)), known)
        assertEquals(151, result.people.size)
        assertEquals(0, result.dropped)
        assertEquals("2026-12-19", result.generated)
        val person = result.person("Q95008")!!
        assertEquals("John Carpenter", person.name)
        assertEquals("ג'ון קרפנטר", person.nameIn(Language.HE))
        assertEquals("No Russian name: the English one", "John Carpenter", person.nameIn(Language.RU))
        assertEquals(listOf(movie(7), movie(8), movie(9)), person.directed)
        assertEquals(listOf(movie(9), movie(10)), person.acted)
        assertEquals("A film directed and acted in counts once", 4, person.filmCount)
        assertEquals(result.people.first(), person)
        assertTrue(person in result.directorsOf(movie(8)))
        assertTrue(person in result.castOf(movie(10)))
        assertTrue(result.castOf(movie(8)).none { it.id == "Q95008" })
        assertTrue(result.directorsOf("cm_tt9999999").isEmpty())
        assertTrue(person in result.directors && person in result.actors)
        assertTrue("A plain director is no actor", result.actors.none { it.id == "Q1" })
        assertNull(result.person("Q0"))
    }

    @Test
    fun `a film this TV does not have is left out, and a person left with none is dropped`() {
        val partly = person(900, directed = listOf(1, 2, 9_999))
        val none = person(901, directed = listOf(9_997, 9_998, 9_999))
        val result = People.parse(index(listOf(partly, none)), known)
        assertEquals(listOf(movie(1), movie(2)), result.person("Q900")!!.directed)
        assertNull(result.person("Q901"))
        assertEquals(1, result.dropped)
    }

    @Test
    fun `a person who breaks a rule is dropped and counted, and the rest are kept`() {
        val bad = listOf(
            """{"id":"P31","n":{"en":"No such id"},"d":[${list(listOf(1, 2, 3))}]}""",
            """{"id":"Q700","n":{"he":"בלי שם באנגלית"},"d":[${list(listOf(1, 2, 3))}]}""",
            """{"id":"Q701","n":{"en":"Name","fr":"Nom"},"d":[${list(listOf(1, 2, 3))}]}""",
            """{"id":"Q702","n":{"en":"Evil\u202eName"},"d":[${list(listOf(1, 2, 3))}]}""",
            """{"id":"Q703","n":{"en":"${"x".repeat(81)}"},"d":[${list(listOf(1, 2, 3))}]}""",
            """{"id":"Q704","n":{"en":"Not films"},"d":["nm0000001","tt1000001","tt1000002"]}""",
            """{"id":"Q705","n":{"en":"Too many"},"a":[${list((1..251).toList())}]}""",
            // The same person twice: the first stands.
            person(1),
        )
        val result = People.parse(index(bad), known)
        assertEquals(150, result.people.size)
        assertEquals(bad.size, result.dropped)
        assertEquals("Person 1", result.person("Q1")!!.name)
        for (id in 700..705) assertNull("Q$id", result.person("Q$id"))
    }

    @Test
    fun `a file that is not an index this version can use is refused whole`() {
        assertTrue("not json", refused("<html>"))
        assertTrue("another version", refused(index(version = 2)))
        assertTrue("no date", refused(index(generated = "today")))
        assertTrue("too few people", refused(index(count = People.MIN_PEOPLE - 1)))
        assertTrue("too large", refused(index() + " ".repeat(People.MAX_CHARS)))
        val crowd = """{"version":1,"generated":"2026-12-19","people":[${(1..People.MAX_PEOPLE + 1).joinToString(",") { """{"id":"Q$it"}""" }}]}"""
        assertTrue("too many people", refused(crowd))
    }

    /** A director of films 1 to 3 with extra keys, as the index's second release writes them. */
    private fun withFacts(n: Int, facts: String) = """{"id":"Q$n","n":{"en":"Person $n"},"d":[${list(listOf(1, 2, 3))}],$facts}"""

    @Test
    fun `years and the TMDB number are read where they are sure`() {
        val result = People.parse(
            index(
                listOf(
                    withFacts(901, """"b":1948,"t":11770"""),
                    withFacts(902, """"b":1939,"x":2015"""),
                    withFacts(903, """"t":77"""),
                ),
            ),
            known,
        )
        val living = result.person("Q901")!!
        assertEquals(Triple(1948, null, 11770L), Triple(living.born, living.died, living.tmdbId))
        val dead = result.person("Q902")!!
        assertEquals(Triple(1939, 2015, null), Triple(dead.born, dead.died, dead.tmdbId))
        val unknown = result.person("Q903")!!
        assertEquals(Triple(null, null, 77L), Triple(unknown.born, unknown.died, unknown.tmdbId))
        // The index's first release has none of this, and reads as it always did.
        val plain = result.person("Q1")!!
        assertEquals(Triple(null, null, null), Triple(plain.born, plain.died, plain.tmdbId))
        assertEquals(0, result.dropped)
    }

    @Test
    fun `a wrong year costs the person the years, never the person or the file`() {
        val cases = mapOf(
            // A death without one usable year takes the year of birth with it: the dead are not listed as living.
            910 to """"b":1930,"x":"2001"""",
            911 to """"b":1930,"x":1929""",
            912 to """"b":1850,"x":1990""",
            913 to """"b":1930,"x":2027""",
            914 to """"b":1930,"x":true""",
            915 to """"b":1930,"x":{"year":2001}""",
            // A death and no birth.
            916 to """"x":2001""",
            // No year of birth that can be shown.
            917 to """"b":1799""",
            918 to """"b":2027""",
            919 to """"b":"1948"""",
            920 to """"b":1948.5""",
            921 to """"b":[1948]""",
            922 to """"b":-1948""",
            // May still be seventeen when the index was built (2026): no year.
            923 to """"b":2008""",
            924 to """"b":2010,"x":2020""",
            // A year of birth alone, more than 110 years back.
            925 to """"b":1915""",
        )
        val result = People.parse(index(cases.map { (n, facts) -> withFacts(n, facts) }), known)
        for (n in cases.keys) {
            val person = result.person("Q$n")
            assertTrue("Q$n is still listed", person != null)
            assertEquals("Q$n", null to null, person!!.born to person.died)
        }
        assertEquals(0, result.dropped)
        // The edges that are fine: surely eighteen, died in the year the index was built, a life of 125 years, and a
        // year of birth alone exactly 110 years back.
        val edges = People.parse(
            index(listOf(withFacts(930, """"b":2007,"x":2026"""), withFacts(931, """"b":1800,"x":1925"""), withFacts(932, """"b":1916"""))),
            known,
        )
        assertEquals(2007 to 2026, edges.person("Q930")!!.let { it.born to it.died })
        assertEquals(1800 to 1925, edges.person("Q931")!!.let { it.born to it.died })
        assertEquals(1916 to null, edges.person("Q932")!!.let { it.born to it.died })
    }

    @Test
    fun `a TMDB number of the wrong kind is not a number`() {
        val cases = listOf(""""t":0""", """"t":-5""", """"t":"11770"""", """"t":1000000000""", """"t":1.5""", """"t":null""", """"t":{"id":1}""")
        val result = People.parse(index(cases.mapIndexed { i, facts -> withFacts(940 + i, facts) }), known)
        for (i in cases.indices) assertNull(cases[i], result.person("Q${940 + i}")!!.tmdbId)
        assertEquals(0, result.dropped)
    }
}
