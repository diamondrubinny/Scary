// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.catalog

import io.github.diamondrubinny.scary.core.cinemeta.Cinemeta
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The film series index (docs/FILM_SERIES_PLAN.md, tools/catalog/build_series.py): the film series the catalog's
 * films belong to (Halloween, Saw, Friday the 13th), from Wikidata, so "the whole series" needs no key. A series is
 * Wikidata's id, a name in the languages Wikidata has, and the catalog's films in it in the order they came out.
 * Series of films only: a television series is a [Movie] of its own kind and has no part here.
 *
 * The file comes from the network, so it is read as untrusted, whole: one too large, of another version or with too
 * few series is refused ([CatalogException]). Inside a good file a series that breaks a rule is dropped and counted,
 * and a film the catalog on this TV does not hold is left out of a series (the two files may be a day apart); a
 * series left with fewer than [MIN_FILMS] films is no series here.
 */
object FilmSeries {
    const val SUPPORTED_VERSION = 1

    /** Many times the size a few hundred series come to: growth is not refused, a runaway file is. */
    const val MAX_CHARS = 4_000_000
    const val MIN_SERIES = 10
    const val MAX_SERIES = 3_000

    /** The same limits the builder keeps a series to (build_series.py). */
    const val MIN_FILMS = 2
    const val MAX_FILMS = 60
    private const val MAX_NAME = 80

    private val idPattern = Regex("^Q[1-9]\\d{0,11}$")
    private val imdbPattern = Regex("^tt\\d{7,8}$")
    private val datePattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val languages = Language.entries.map { it.code }.toSet()
    private val json = Json { ignoreUnknownKeys = true }

    /** One series: [name] is the English one, [names] the other languages, [films] movie ids in the order they came out. */
    data class Series(val id: String, val name: String, val names: Map<String, String>, val films: List<String>) {
        fun nameIn(language: Language): String = names[language.code] ?: name
    }

    /** The series, those with the most films first, the day the index was built (ISO), and how many were dropped. */
    class Index(val series: List<Series>, val generated: String, val dropped: Int) {
        private val byId: Map<String, Series> = series.associateBy { it.id }
        private val byMovie: Map<String, List<Series>> by lazy {
            val map = HashMap<String, MutableList<Series>>()
            for (one in series) for (movieId in one.films) map.getOrPut(movieId) { ArrayList() }.add(one)
            map
        }

        fun series(id: String): Series? = byId[id]

        /** The series a film is part of, in the index's order: the one with the most films first. */
        fun seriesOf(movieId: String): List<Series> = byMovie[movieId].orEmpty()
    }

    @Serializable
    private data class IndexFile(val version: Int = 0, val generated: String = "", val series: List<Entry> = emptyList())

    @Serializable
    private data class Entry(
        val id: String = "",
        @SerialName("n") val names: Map<String, String> = emptyMap(),
        @SerialName("f") val films: List<String> = emptyList(),
    )

    /**
     * Parses [text], keeping of each series' films only those in [knownMovieIds] (the catalog in use). Throws
     * [CatalogException] when the file as a whole is not an index this version can use.
     */
    fun parse(text: String, knownMovieIds: Set<String>): Index {
        if (text.length > MAX_CHARS) throw CatalogException(listOf("series index too large: ${text.length} characters"))
        val file = try {
            json.decodeFromString(IndexFile.serializer(), text)
        } catch (e: IllegalArgumentException) {
            throw CatalogException(listOf("malformed series json: ${e.message}"))
        }
        if (file.version != SUPPORTED_VERSION) throw CatalogException(listOf("unsupported series version ${file.version}"))
        if (!datePattern.matches(file.generated)) throw CatalogException(listOf("series index without a date"))
        if (file.series.size > MAX_SERIES) throw CatalogException(listOf("series index with too many series"))
        val seen = HashSet<String>()
        var dropped = 0
        val series = file.series.mapNotNull { entry ->
            toSeries(entry, knownMovieIds)?.takeIf { seen.add(entry.id) } ?: run {
                dropped++
                null
            }
        }
        if (series.size < MIN_SERIES) throw CatalogException(listOf("series index with too few series: ${series.size}"))
        // The builder's order, held to here too: the series with the most films first, whatever the file's order was.
        val ordered = series.sortedWith(compareByDescending<Series> { it.films.size }.thenBy { it.name }.thenBy { it.id })
        return Index(ordered, file.generated, dropped)
    }

    private fun toSeries(entry: Entry, knownMovieIds: Set<String>): Series? {
        if (!idPattern.matches(entry.id)) return null
        if (entry.names.keys.any { it !in languages }) return null
        val names = entry.names.mapValues { (_, name) -> clean(name) ?: return null }
        val english = names[Language.EN.code] ?: return null
        if (entry.films.size !in MIN_FILMS..MAX_FILMS) return null
        if (entry.films.any { !imdbPattern.matches(it) }) return null
        val films = entry.films.asSequence().map { Cinemeta.ID_PREFIX + it }.filter { it in knownMovieIds }.distinct().toList()
        // Two films make a series; one film left of a series is only that film.
        if (films.size < MIN_FILMS) return null
        return Series(entry.id, english, names - Language.EN.code, films)
    }

    /** One line of plain text, or null: no control or bidirectional-override characters, within the name's length. */
    private fun clean(text: String): String? {
        if (text.any { it.isISOControl() || it in BIDI_CONTROLS }) return null
        val trimmed = text.trim()
        return trimmed.takeIf { it.isNotEmpty() && it.length <= MAX_NAME }
    }

    private val BIDI_CONTROLS = setOf(
        '\u200E', '\u200F', '\u061C', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '\u2066', '\u2067', '\u2068', '\u2069',
    )
}

/**
 * What the film series screens show (docs/FILM_SERIES_PLAN.md): the series index (core [FilmSeries]) cut to the films
 * this viewer may see, in the viewer's language. A series with fewer than two films the viewer may see (family night,
 * the parental lock's shelves, films the viewer turned away) is not listed at all, and a count is always of films
 * that would open.
 */
object FilmSeriesBrowse {
    enum class Sort { MOST_FILMS, NEWEST, NAME }

    /** A series as a card shows it: the name in the viewer's language, the films that would open, and their years. */
    data class Entry(val id: String, val name: String, val films: List<Movie>) {
        val count: Int get() = films.size
        val firstYear: Int get() = films.minOf { it.year }
        val lastYear: Int get() = films.maxOf { it.year }

        /** The film whose artwork stands for the series: the first one. */
        val cover: Movie get() = films.first()
    }

    /** A series' page: its films in the order they came out, and how many of them the viewer has seen. */
    data class Page(val id: String, val name: String, val films: List<Movie>, val watched: Int) {
        val firstYear: Int get() = films.minOf { it.year }
        val lastYear: Int get() = films.maxOf { it.year }
    }

    /** The series with at least [FilmSeries.MIN_FILMS] films [movie] gives (the films this viewer may see). */
    fun entries(index: FilmSeries.Index, language: Language, movie: (String) -> Movie?, sort: Sort): List<Entry> {
        val found = index.series.mapNotNull { entry(it, language, movie) }
        // The name as it is compared, worked out once for each series: a sort compares each one many times.
        val keyed = found.map { it to Search.normalize(it.name) }
        val order = when (sort) {
            Sort.MOST_FILMS -> compareByDescending<Pair<Entry, String>> { it.first.count }.thenBy { it.second }.thenBy { it.first.id }
            Sort.NEWEST -> compareByDescending<Pair<Entry, String>> { it.first.lastYear }.thenBy { it.second }.thenBy { it.first.id }
            Sort.NAME -> compareBy<Pair<Entry, String>> { it.second }.thenBy { it.first.id }
        }
        return keyed.sortedWith(order).map { it.first }
    }

    /** The series' page, or null when fewer than two of its films would open for this viewer. */
    fun page(series: FilmSeries.Series, language: Language, movie: (String) -> Movie?, watched: (String) -> Boolean): Page? {
        val films = series.films.mapNotNull(movie)
        if (films.size < FilmSeries.MIN_FILMS) return null
        return Page(series.id, series.nameIn(language), films, films.count { watched(it.id) })
    }

    /**
     * The series to show on a film's own page: of the series the film is part of, the one with the most films that
     * would open for this viewer (the whole "Halloween" before one trilogy inside it); null when there is none.
     */
    fun of(index: FilmSeries.Index, movieId: String, language: Language, movie: (String) -> Movie?): Entry? =
        index.seriesOf(movieId).mapNotNull { entry(it, language, movie) }.maxByOrNull { it.count }

    /** "1978–2022" for a series, "2004" when every film is of one year. */
    fun years(firstYear: Int, lastYear: Int): String = if (firstYear == lastYear) "$firstYear" else "$firstYear–$lastYear"

    private fun entry(series: FilmSeries.Series, language: Language, movie: (String) -> Movie?): Entry? {
        val films = series.films.mapNotNull(movie)
        return if (films.size < FilmSeries.MIN_FILMS) null else Entry(series.id, series.nameIn(language), films)
    }
}
