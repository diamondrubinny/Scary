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
}
