// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.catalog

import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie

/**
 * What the people screens show (docs/PEOPLE_PLAN.md): the people index (core People) cut to the films this viewer may
 * see, in the viewer's language. A person none of whose films is visible (family night, the parental lock's shelves,
 * films the viewer turned away) is not listed at all, and a count is always of films that would open.
 */
object PeopleBrowse {
    enum class Role { DIRECTOR, ACTOR }

    enum class Sort { MOST_FILMS, NAME }

    enum class FilmSort { YEAR, RATING }

    /** The fewest letters a search inside the people screens answers to. */
    const val MIN_QUERY = 2

    /** A person as a card shows them: the name in the viewer's language, its initials, and how many films would open. */
    data class Entry(
        val id: String,
        val name: String,
        val initials: String,
        val films: Int,
        val born: Int? = null,
        val died: Int? = null,
        val tmdbId: Long? = null,
    )

    /** A person's page: the films they directed and the ones they acted in, each already in the order asked for. */
    data class Page(
        val id: String,
        val name: String,
        val initials: String,
        val directed: List<Movie>,
        val acted: List<Movie>,
        val watched: Int,
        val born: Int? = null,
        val died: Int? = null,
        val tmdbId: Long? = null,
    ) {
        /** Films in all; one both directed and acted in counts once. */
        val total: Int get() = (directed + acted).distinctBy { it.id }.size
    }

    /**
     * The directors or the actors, each with at least one film [visible] says the viewer may see. [query] narrows them
     * to names that hold it (in the viewer's language or in English); shorter than [MIN_QUERY] letters, it is ignored.
     */
    fun entries(index: People.Index, role: Role, language: Language, visible: (String) -> Boolean, sort: Sort, query: String = ""): List<Entry> {
        val wanted = Search.normalize(query).takeIf { it.length >= MIN_QUERY }
        val source = if (role == Role.DIRECTOR) index.directors else index.actors
        val found = source.mapNotNull { person ->
            val films = (if (role == Role.DIRECTOR) person.directed else person.acted).count(visible)
            val name = person.nameIn(language)
            if (films == 0 || (wanted != null && !named(person, name, wanted))) null else entry(person, name, films)
        }
        return sorted(found, sort)
    }

    /**
     * People whose name holds [query], in either role, for the search screen: those with the most films first, at
     * most [limit]. Nobody for a query shorter than [MIN_QUERY] letters.
     */
    fun find(index: People.Index, query: String, language: Language, visible: (String) -> Boolean, limit: Int = 6): List<Entry> {
        val wanted = Search.normalize(query).takeIf { it.length >= MIN_QUERY } ?: return emptyList()
        val found = index.people.mapNotNull { person ->
            val name = person.nameIn(language)
            if (!named(person, name, wanted)) return@mapNotNull null
            val films = (person.directed + person.acted).distinct().count(visible)
            if (films == 0) null else entry(person, name, films)
        }
        return sorted(found, Sort.MOST_FILMS).take(limit)
    }

    /**
     * The person's page, or null when none of their films would open for this viewer. [alsoActed] are films whose own
     * cast list names the person (the library's and the web's): the index knows the best known parts, a film's page
     * may know more, and a viewer who came from a film's cast must find that film here.
     */
    fun page(
        person: People.Person,
        language: Language,
        movie: (String) -> Movie?,
        sort: FilmSort,
        watched: (String) -> Boolean,
        alsoActed: List<Movie> = emptyList(),
    ): Page? {
        val directed = ordered(person.directed.mapNotNull(movie), sort)
        // The library and the web can hold one film under two ids: it is one film here, by its IMDb number.
        val acted = ordered((person.acted.mapNotNull(movie) + alsoActed).distinctBy { it.imdbId.ifEmpty { it.id } }, sort)
        if (directed.isEmpty() && acted.isEmpty()) return null
        val name = person.nameIn(language)
        val seen = (directed + acted).distinctBy { it.id }.count { watched(it.id) }
        return Page(person.id, name, initials(name), directed, acted, seen, person.born, person.died, person.tmdbId)
    }

    private fun entry(person: People.Person, name: String, films: Int): Entry =
        Entry(person.id, name, initials(name), films, person.born, person.died, person.tmdbId)

    /**
     * The id of the person a film's page calls [name], or null when the index knows nobody by exactly that name (in
     * any of its languages; case, accents and punctuation aside). Of two people with one name, the one with more films.
     */
    fun idOf(index: People.Index, name: String): String? {
        val wanted = Search.normalize(name)
        if (wanted.isEmpty()) return null
        return index.people.firstOrNull { person ->
            Search.normalize(person.name) == wanted || person.names.values.any { Search.normalize(it) == wanted }
        }?.id
    }

    /** As many people as a row of the home screen shows. */
    const val HOME_ROW = 20

    /**
     * Two letters for the circle a person without a photo gets: the first letter of the first and of the last word
     * ("John Carpenter" is JC, "ג'ון קרפנטר" is גק); one letter for a single word; empty when the name has no letter.
     */
    fun initials(name: String): String {
        val letters = name.split(' ', '-', '\u00A0').mapNotNull { word -> word.firstOrNull(Char::isLetter) }
        return when (letters.size) {
            0 -> ""
            1 -> letters[0].uppercase()
            else -> letters.first().uppercase() + letters.last().uppercase()
        }
    }

    private fun named(person: People.Person, shownName: String, wanted: String): Boolean =
        Search.normalize(shownName).contains(wanted) || Search.normalize(person.name).contains(wanted)

    private fun sorted(entries: List<Entry>, sort: Sort): List<Entry> {
        // The name as it is compared, worked out once for each person: a sort compares each one many times.
        val keyed = entries.map { it to Search.normalize(it.name) }
        val order = when (sort) {
            Sort.MOST_FILMS -> compareByDescending<Pair<Entry, String>> { it.first.films }.thenBy { it.second }.thenBy { it.first.id }
            Sort.NAME -> compareBy<Pair<Entry, String>> { it.second }.thenBy { it.first.id }
        }
        return keyed.sortedWith(order).map { it.first }
    }

    private fun ordered(films: List<Movie>, sort: FilmSort): List<Movie> = when (sort) {
        FilmSort.YEAR -> films.sortedWith(compareByDescending<Movie> { it.year }.thenBy { it.title })
        FilmSort.RATING -> films.sortedWith(compareByDescending<Movie> { it.imdbRating ?: 0.0 }.thenByDescending { it.year }.thenBy { it.title })
    }
}
