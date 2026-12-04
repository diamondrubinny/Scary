// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.together

import io.github.diamondrubinny.scary.core.model.Movie
import kotlin.random.Random

/**
 * Brother night's "Choose together" (docs/BROTHER_NIGHT_PLAN.md, section 11): the host's TV offers a list of films,
 * each side marks the ones it wants, and the films both want are the matches. Only IMDb ids go between the TVs; each
 * shows the films from its own library.
 */
object TogetherPick {
    /** Films in one list. */
    const val COUNT = Together.MAX_PICKS

    /** The list is drawn from this many of the best-rated films, so it is worth watching and differs each time. */
    const val POOL = 300

    /**
     * A list of up to [count] films to choose from: films only (no series), with an IMDb id, none in [skip] (seen
     * already, or offered in an earlier list of this evening), drawn from the [POOL] best-rated, in an order set by
     * [seed] (the same seed gives the same list).
     */
    fun candidates(movies: List<Movie>, skip: Set<String>, seed: Long, count: Int = COUNT): List<String> =
        movies.asSequence()
            .filter { !it.isSeries && Together.isImdbId(it.imdbId) && it.imdbId !in skip && it.id !in skip && it.releaseDate == null }
            .distinctBy { it.imdbId }
            .sortedByDescending { it.imdbRating ?: 0.0 }
            .take(POOL)
            .toList()
            .shuffled(Random(seed))
            .take(count.coerceIn(0, COUNT))
            .map { it.imdbId }

    /** The films both sides want, in the list's order. */
    fun matches(candidates: List<String>, mine: Set<String>, theirs: Set<String>): List<String> =
        candidates.filter { it in mine && it in theirs }
}
