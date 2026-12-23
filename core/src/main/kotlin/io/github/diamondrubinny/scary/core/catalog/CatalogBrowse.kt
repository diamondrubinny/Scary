// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.catalog

import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.core.model.Subgenre

/**
 * What the "Browse" screen shows (docs/NOIR2_PLAN.md): the whole catalog on this TV, narrowed by what the viewer picks
 * and put in the order they ask for. Search finds a film by its words; this is for a viewer who has no words yet, only
 * "something from the eighties, well rated, under two hours". Worked out on the TV, from what SCARY already holds:
 * nothing is asked online, and what is picked goes nowhere.
 */
object CatalogBrowse {
    enum class Sort { RATING, NEWEST, TITLE }

    /** The lowest IMDb rating let through. A film without a rating fits none of them. */
    enum class Rating(val min: Double) { SIX(6.0), SEVEN(7.0), EIGHT(8.0) }

    /** The longest a film may run, in minutes. A film whose length is unknown fits none of them. */
    enum class Length(val maxMinutes: Int) { NINETY(90), TWO_HOURS(120) }

    /**
     * What the viewer picked. [filter] is the search screen's own (films or series, a decade, how frightening, not
     * watched yet), so a value means the same on both screens; each part that is not set lets everything through.
     */
    data class Query(
        val filter: SearchFilter = SearchFilter.NONE,
        val subgenre: Subgenre? = null,
        val rating: Rating? = null,
        val length: Length? = null,
        val sort: Sort = Sort.RATING,
    ) {
        /** Something narrows the catalog (the order alone does not). */
        val active: Boolean get() = filter.active || subgenre != null || rating != null || length != null

        fun matches(movie: Movie, watched: Boolean): Boolean =
            filter.matches(movie, watched) &&
                (subgenre == null || subgenre in movie.subgenres) &&
                (rating == null || movie.imdbRating?.let { it >= rating.min } == true) &&
                (length == null || movie.runtimeMin in 1..length.maxMinutes)

        /** OK on a filter moves it to its next value, and back to "any" after the last (as on the search screen). */
        fun nextRating(): Query = copy(rating = next(rating, Rating.entries))

        fun nextLength(): Query = copy(length = next(length, Length.entries))

        /** The same picks with nothing narrowing them; the order asked for stays. */
        fun cleared(): Query = Query(sort = sort)
    }

    /** The films to show, at most [limit], and how many fit in all. */
    data class Result(val movies: List<Movie>, val total: Int)

    /** As many cards as a remote can reasonably walk; the count above them says how many fit in all. */
    const val LIMIT = 300

    /**
     * The films of [movies] that fit [query], in its order. By rating: the best rated first, films without a rating
     * last. Newest: by year, then by rating. By title: as the viewer reads it, in their language. A tie always falls
     * back to the title and then the id, so the order never changes between two visits.
     */
    fun results(
        movies: List<Movie>,
        query: Query,
        language: Language,
        limit: Int = LIMIT,
        isWatched: (Movie) -> Boolean = { false },
    ): Result {
        val fit = movies.filter { query.matches(it, isWatched(it)) }
        // The title as it sorts, worked out once for each film: comparing normalizes nothing again.
        val titled = fit.map { it to Search.normalize(it.displayTitle(language)) }
        val byTitle = compareBy<Pair<Movie, String>> { it.second }.thenBy { it.first.id }
        val order = when (query.sort) {
            Sort.RATING -> compareByDescending<Pair<Movie, String>> { it.first.imdbRating ?: NO_RATING }.then(byTitle)
            Sort.NEWEST -> compareByDescending<Pair<Movie, String>> { it.first.year }
                .thenByDescending { it.first.imdbRating ?: NO_RATING }
                .then(byTitle)
            Sort.TITLE -> byTitle
        }
        return Result(titled.sortedWith(order).take(limit.coerceAtLeast(0)).map { it.first }, fit.size)
    }

    /**
     * The subgenres worth offering: those at least one of [movies] carries, the ones with the most films first (a tie
     * in the order the library lists them), so the first chips are the ones most likely wanted.
     */
    fun subgenres(movies: List<Movie>): List<Subgenre> {
        val counts = HashMap<Subgenre, Int>()
        for (movie in movies) for (sub in movie.subgenres) counts[sub] = (counts[sub] ?: 0) + 1
        return Subgenre.entries.filter { it in counts }.sortedWith(compareByDescending<Subgenre> { counts.getValue(it) }.thenBy { it.ordinal })
    }

    private fun <T> next(current: T?, all: List<T>): T? = if (current == null) all.first() else all.getOrNull(all.indexOf(current) + 1)

    private const val NO_RATING = -1.0
}
