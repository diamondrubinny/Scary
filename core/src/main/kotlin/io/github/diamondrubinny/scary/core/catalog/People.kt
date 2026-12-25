// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.catalog

import io.github.diamondrubinny.scary.core.cinemeta.Cinemeta
import io.github.diamondrubinny.scary.core.model.Language
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * The people index (docs/CATALOG_V2_PLAN.md, tools/catalog/build_people.py): the directors and actors of the
 * catalog's films, from Wikidata, so "films by this director" and "films with this actor" need no key. A person is
 * Wikidata's id (two people of one name stay two), a name in the languages Wikidata has, and the catalog's films they
 * directed and acted in. Since the index's second release a person may also have the year they were born, the year
 * they died, and their number at TMDB (docs/PEOPLE_PHOTOS_PLAN.md): years only, and no photo or address of one (with
 * the viewer's own TMDB key the TV asks TMDB for the photo itself). Public facts about public work, and nothing else.
 *
 * The file comes from the network, so it is read as untrusted, whole: one too large, of another version or with too
 * few people is refused ([CatalogException]). Inside a good file a person who breaks a rule is dropped and counted,
 * and a film the catalog on this TV does not hold is left out of a person's lists (the two files may be a day apart).
 */
object People {
    const val SUPPORTED_VERSION = 1

    /** About twenty times the first index: growth is not refused, a runaway file is. */
    const val MAX_CHARS = 8_000_000
    const val MIN_PEOPLE = 100
    const val MAX_PEOPLE = 8_000
    const val MAX_PERSON_FILMS = 250
    private const val MAX_NAME = 80
    const val MIN_YEAR = 1800

    /** Nobody lived longer; a "life" beyond it is a wrong entry, and shows no years at all. */
    const val MAX_LIFE = 125

    /** No year of birth for a person who may be younger than this in the year the index was built. */
    const val MIN_AGE_FOR_YEAR = 18

    /** A year of birth with no year of death is shown only this far back: nobody knows of every death. */
    const val MAX_AGE_ALONE = 110
    private const val MAX_TMDB_ID = 999_999_999L
    private val idPattern = Regex("^Q[1-9]\\d{0,11}$")
    private val imdbPattern = Regex("^tt\\d{7,8}$")
    private val datePattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val languages = Language.entries.map { it.code }.toSet()
    private val json = Json { ignoreUnknownKeys = true }

    /** A director, an actor, or both; [directed] and [acted] hold movie ids of the catalog, best known first. */
    data class Person(
        val id: String,
        val name: String,
        /** The name in other languages, by language code; English is [name]. */
        val names: Map<String, String>,
        val directed: List<String>,
        val acted: List<String>,
        /** The year the person was born, when the index is sure of it. */
        val born: Int? = null,
        /** The year the person died; never without [born]. */
        val died: Int? = null,
        /** The person's number at TMDB, to ask TMDB for their photo with the viewer's own key. */
        val tmdbId: Long? = null,
    ) {
        fun nameIn(language: Language): String = names[language.code] ?: name

        /** How many of the catalog's films this person has a part in; one they both directed and acted in counts once. */
        val filmCount: Int get() = (directed + acted).distinct().size
    }

    /** The people, those with the most films first, the day the index was built (ISO), and how many were dropped. */
    class Index(val people: List<Person>, val generated: String, val dropped: Int) {
        private val byId: Map<String, Person> = people.associateBy { it.id }
        private val directorsByMovie: Map<String, List<Person>> by lazy { byMovie { it.directed } }
        private val castByMovie: Map<String, List<Person>> by lazy { byMovie { it.acted } }

        /** Those who directed at least one film here, and those who acted in one, each in the index's order. */
        val directors: List<Person> by lazy { people.filter { it.directed.isNotEmpty() } }
        val actors: List<Person> by lazy { people.filter { it.acted.isNotEmpty() } }

        fun person(id: String): Person? = byId[id]

        fun directorsOf(movieId: String): List<Person> = directorsByMovie[movieId].orEmpty()

        fun castOf(movieId: String): List<Person> = castByMovie[movieId].orEmpty()

        private fun byMovie(films: (Person) -> List<String>): Map<String, List<Person>> {
            val map = HashMap<String, MutableList<Person>>()
            for (person in people) for (movieId in films(person)) map.getOrPut(movieId) { ArrayList() }.add(person)
            return map
        }
    }

    @Serializable
    private data class IndexFile(val version: Int = 0, val generated: String = "", val people: List<Entry> = emptyList())

    @Serializable
    private data class Entry(
        val id: String = "",
        @SerialName("n") val names: Map<String, String> = emptyMap(),
        @SerialName("d") val directed: List<String> = emptyList(),
        @SerialName("a") val acted: List<String> = emptyList(),
        // Read as they come: a year or a number of the wrong kind costs the person that fact, never the whole file.
        @SerialName("b") val born: JsonElement? = null,
        @SerialName("x") val died: JsonElement? = null,
        @SerialName("t") val tmdb: JsonElement? = null,
    )

    /**
     * Parses [text], keeping of each person's films only those in [knownMovieIds] (the catalog in use). Throws
     * [CatalogException] when the file as a whole is not an index this version can use.
     */
    fun parse(text: String, knownMovieIds: Set<String>): Index {
        if (text.length > MAX_CHARS) throw CatalogException(listOf("people index too large: ${text.length} characters"))
        val file = try {
            json.decodeFromString(IndexFile.serializer(), text)
        } catch (e: IllegalArgumentException) {
            throw CatalogException(listOf("malformed people json: ${e.message}"))
        }
        if (file.version != SUPPORTED_VERSION) throw CatalogException(listOf("unsupported people version ${file.version}"))
        if (!datePattern.matches(file.generated)) throw CatalogException(listOf("people index without a date"))
        if (file.people.size > MAX_PEOPLE) throw CatalogException(listOf("people index with too many people"))
        val seen = HashSet<String>()
        var dropped = 0
        // No year lies after the day the index was built.
        val builtIn = file.generated.take(4).toInt()
        val people = file.people.mapNotNull { entry ->
            toPerson(entry, knownMovieIds, builtIn)?.takeIf { seen.add(entry.id) } ?: run {
                dropped++
                null
            }
        }
        if (people.size < MIN_PEOPLE) throw CatalogException(listOf("people index with too few people: ${people.size}"))
        return Index(people, file.generated, dropped)
    }

    private fun toPerson(entry: Entry, knownMovieIds: Set<String>, builtIn: Int): Person? {
        if (!idPattern.matches(entry.id)) return null
        if (entry.names.keys.any { it !in languages }) return null
        val names = entry.names.mapValues { (_, name) -> clean(name) ?: return null }
        val english = names[Language.EN.code] ?: return null
        if (entry.directed.size > MAX_PERSON_FILMS || entry.acted.size > MAX_PERSON_FILMS) return null
        val directed = movieIds(entry.directed, knownMovieIds) ?: return null
        val acted = movieIds(entry.acted, knownMovieIds) ?: return null
        // Nobody is listed for films this TV does not have.
        if (directed.isEmpty() && acted.isEmpty()) return null
        val (born, died) = years(entry.born.whole(), entry.died.whole(), entry.died != null, builtIn)
        val tmdbId = entry.tmdb.whole()?.takeIf { it in 1..MAX_TMDB_ID }
        return Person(entry.id, english, names - Language.EN.code, directed, acted, born, died, tmdbId)
    }

    /**
     * The years to show, or none, by the rules the index is built with (tools/catalog/build_people.py): a year of birth
     * from [MIN_YEAR] on, of a person surely [MIN_AGE_FOR_YEAR] in the year the index was built; a year of death only
     * beside one, for a life of 0 to [MAX_LIFE] years. A death that is there but is no such year takes the year of birth
     * with it, and a year of birth more than [MAX_AGE_ALONE] years back is not shown alone: either would list the dead
     * among the living.
     */
    private fun years(born: Long?, died: Long?, hasDeath: Boolean, builtIn: Int): Pair<Int?, Int?> {
        val birth = born?.takeIf { it >= MIN_YEAR && it < builtIn - MIN_AGE_FOR_YEAR }?.toInt() ?: return null to null
        if (!hasDeath) return if (birth >= builtIn - MAX_AGE_ALONE) birth to null else null to null
        val death = died?.takeIf { it in birth..minOf(builtIn, birth + MAX_LIFE) }?.toInt() ?: return null to null
        return birth to death
    }

    /** A whole number written as a number ("1948" in quotes, 1948.5 and true are not). */
    private fun JsonElement?.whole(): Long? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull

    /** The films as movie ids, known ones only; null when one of them is no IMDb id at all. */
    private fun movieIds(imdbIds: List<String>, known: Set<String>): List<String>? {
        if (imdbIds.any { !imdbPattern.matches(it) }) return null
        return imdbIds.asSequence().map { Cinemeta.ID_PREFIX + it }.filter { it in known }.distinct().toList()
    }

    /** One line of plain text, or null: no control or bidirectional-override characters, within the name's length. */
    private fun clean(text: String): String? {
        if (text.any { it.isISOControl() || it in BIDI_CONTROLS }) return null
        val trimmed = text.trim()
        return trimmed.takeIf { it.isNotEmpty() && it.length <= MAX_NAME }
    }

    private val BIDI_CONTROLS = setOf('\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '\u2066', '\u2067', '\u2068', '\u2069')
}
