// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.model.Genre
import io.github.diamondrubinny.scary.core.model.MediaKind
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.core.together.TogetherPick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Brother night's "Choose together": the list to choose from, and the films both want. */
class TogetherPickTest {
    private fun film(n: Int, rating: Double = 7.0, kind: MediaKind = MediaKind.MOVIE, imdb: String = "tt${1000000 + n}") =
        Movie(id = "m$n", imdbId = imdb, title = "Film $n", year = 2000, genre = Genre.HORROR, imdbRating = rating, kind = kind)

    @Test
    fun `the list holds films only, each once, none seen or offered before`() {
        val movies = (1..40).map { film(it) } +
            film(41, kind = MediaKind.SERIES) +
            film(42, imdb = "") +
            film(1)
        val list = TogetherPick.candidates(movies, skip = setOf("tt1000002", "m3"), seed = 7)
        assertEquals(TogetherPick.COUNT, list.size)
        assertEquals(list.size, list.toSet().size)
        assertFalse("tt1000041" in list)
        assertFalse("tt1000002" in list)
        assertFalse("tt1000003" in list)
        assertTrue(list.all { it.startsWith("tt") })
    }

    @Test
    fun `the same evening gives the same list, another seed another order`() {
        val movies = (1..100).map { film(it) }
        assertEquals(TogetherPick.candidates(movies, emptySet(), 1), TogetherPick.candidates(movies, emptySet(), 1))
        assertNotEquals(TogetherPick.candidates(movies, emptySet(), 1), TogetherPick.candidates(movies, emptySet(), 2))
    }

    @Test
    fun `the list is drawn from the best rated`() {
        val movies = (1..TogetherPick.POOL).map { film(it, rating = 8.0) } + (1..50).map { film(1000 + it, rating = 3.0) }
        assertTrue(TogetherPick.candidates(movies, emptySet(), 3).none { it.removePrefix("tt").toInt() > 1000000 + TogetherPick.POOL })
    }

    @Test
    fun `matches are the films both want, in the list's order`() {
        val list = listOf("tt1", "tt2", "tt3", "tt4")
        assertEquals(listOf("tt2", "tt4"), TogetherPick.matches(list, setOf("tt4", "tt2", "tt1"), setOf("tt2", "tt4", "tt3")))
        assertEquals(emptyList<String>(), TogetherPick.matches(list, setOf("tt1"), emptySet()))
    }
}
