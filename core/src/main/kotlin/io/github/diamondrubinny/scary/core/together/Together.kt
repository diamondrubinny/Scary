// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.together

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.math.abs

/**
 * Brother night (docs/BROTHER_NIGHT_PLAN.md): two TVs watch one film together, each from the viewer's own source. This
 * is what they say to each other through the relay (tools/sync-server, whose src/protocol.ts holds the same rules;
 * keep the two in step), read strictly, and how a TV keeps in step with the other.
 *
 * Only the film's IMDb id, an optional name and release hash, a display name, and where the film is go through the
 * relay. Never a file, a link, an account or a key.
 */
object Together {
    /** Letters and digits that read and type well on a remote: no 0/O, 1/I/L. */
    const val CODE_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    const val CODE_LENGTH = 8
    const val MAX_NAME = 24
    const val MAX_TITLE = 120
    const val MAX_MESSAGE_CHARS = 1024

    /** Films in one list to choose from, and wanted of it. */
    const val MAX_PICKS = 30
    private const val MAX_POSITION_MS = 12L * 60 * 60 * 1000

    /** How far apart the two TVs may be before the one behind jumps to the other's place. */
    const val MAX_DRIFT_MS = 2_000L

    /** How often each TV says where it is while the film plays. */
    const val POSITION_EVERY_MS = 5_000L

    private val code = Regex("^[$CODE_ALPHABET]{$CODE_LENGTH}$")
    private val imdb = Regex("^tt\\d{7,9}$")
    private val hash = Regex("^[0-9a-f]{40}$")
    private val json = Json { ignoreUnknownKeys = true }

    data class Film(val imdbId: String, val title: String? = null, val hash: String? = null)

    /** What a TV sends. */
    sealed interface Out {
        /** A room for [film], or, with none, a room where the film is chosen together ([Candidates], [Likes], [Choose]). */
        data class Create(val name: String, val film: Film?) : Out
        data class Join(val code: String, val name: String) : Out
        data object Ready : Out
        data class Play(val atMs: Long) : Out
        data class Pause(val atMs: Long) : Out
        data class Seek(val toMs: Long) : Out
        data class Position(val atMs: Long, val playing: Boolean) : Out
        data object Buffering : Out
        data object Leave : Out

        /** Choosing together: the host's films to choose from (IMDb ids, at most [MAX_PICKS]); a new list starts over. */
        data class Candidates(val ids: List<String>) : Out

        /** The films one side wants, of the list (at most [MAX_PICKS]); each message replaces the last. */
        data class Likes(val ids: List<String>) : Out

        /** The film both chose: the room is for it from now on. */
        data class Choose(val film: Film) : Out
    }

    /** What the relay sends. */
    sealed interface In {
        data class Created(val code: String) : In
        /** The room's film, or null in a room where it is chosen together. */
        data class Joined(val film: Film?, val names: List<String>) : In
        data class PeerJoined(val name: String) : In
        data class PeerLeft(val name: String) : In
        data class Relayed(val from: String, val message: Out) : In
        data class Failed(val error: Error) : In
    }

    enum class Error { BAD_MESSAGE, NO_ROOM, FULL, TOO_MANY, NOT_IN_ROOM }

    /** A code as the viewer typed it, spaces and dashes gone and upper case; null when it cannot be one. */
    fun normalizeCode(text: String): String? {
        if (text.length > 32) return null
        val cleaned = text.filterNot { it.isWhitespace() || it == '-' }.uppercase()
        return cleaned.takeIf(code::matches)
    }

    /** "ABCD EFGH": a code in two halves, as it is shown and read out. */
    /**
     * The Brother night page for a friend without SCARY (a phone, then AirPlay to an Apple TV), served by the relay at
     * [relayUrl]: "https://<relay>/together", with [code] after "#" (never sent to a server that way), or null when
     * the relay's address is not a wss:// one.
     */
    fun webLink(relayUrl: String, code: String? = null): String? {
        val match = Regex("^wss://([a-z0-9.-]{1,253}(?::\\d{1,5})?)/sync$").find(relayUrl.lowercase()) ?: return null
        val base = "https://${match.groupValues[1]}/together"
        return if (code != null && normalizeCode(code) != null) "$base#${normalizeCode(code)}" else base
    }

    fun spaced(code: String): String = if (code.length == CODE_LENGTH) code.substring(0, 4) + " " + code.substring(4) else code

    /** One line of plain text: no control or format characters (direction overrides among them), trimmed. */
    fun cleanText(value: String?, max: Int): String? {
        val text = value?.filter { c -> !Character.isISOControl(c) && Character.getType(c) != Character.FORMAT.toInt() }
            ?.replace(Regex("\\s+"), " ")?.trim()
        return text?.takeIf { it.isNotEmpty() && it.length <= max }
    }

    fun encode(message: Out): String = when (message) {
        is Out.Create -> buildJsonObject {
            put("t", "create")
            put("name", message.name)
            message.film?.let { put("film", filmJson(it)) }
        }
        is Out.Join -> buildJsonObject {
            put("t", "join")
            put("code", message.code)
            put("name", message.name)
        }
        Out.Ready -> buildJsonObject { put("t", "ready") }
        Out.Buffering -> buildJsonObject { put("t", "buffering") }
        Out.Leave -> buildJsonObject { put("t", "leave") }
        is Out.Play -> buildJsonObject {
            put("t", "play")
            put("at", message.atMs)
        }
        is Out.Pause -> buildJsonObject {
            put("t", "pause")
            put("at", message.atMs)
        }
        is Out.Seek -> buildJsonObject {
            put("t", "seek")
            put("to", message.toMs)
        }
        is Out.Position -> buildJsonObject {
            put("t", "position")
            put("at", message.atMs)
            put("playing", message.playing)
        }
        is Out.Candidates -> buildJsonObject {
            put("t", "candidates")
            put("ids", JsonArray(message.ids.map(::JsonPrimitive)))
        }
        is Out.Likes -> buildJsonObject {
            put("t", "likes")
            put("ids", JsonArray(message.ids.map(::JsonPrimitive)))
        }
        is Out.Choose -> buildJsonObject {
            put("t", "choose")
            put("film", filmJson(message.film))
        }
    }.toString()

    private fun filmJson(film: Film): JsonObject = buildJsonObject {
        put("imdb", film.imdbId)
        film.title?.let { put("title", it) }
        film.hash?.let { put("hash", it) }
    }

    /** What the relay sent, or null when it breaks any rule (it is dropped then, never acted on). */
    fun decode(text: String): In? {
        if (text.length > MAX_MESSAGE_CHARS * 2) return null
        val obj = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return null
        return when (obj.string("t")) {
            "created" -> obj.string("code")?.let(::normalizeCode)?.let { In.Created(it) }
            "joined" -> {
                // No film: a room where it is chosen together. A film that breaks a rule drops the message.
                val film = obj["film"]?.let { film(it) ?: return null }
                val names = runCatching { obj["names"]!!.jsonArray.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.let { n -> cleanText(n, MAX_NAME) } } }.getOrNull() ?: return null
                In.Joined(film, names.take(8))
            }
            "peer_joined" -> cleanText(obj.string("name"), MAX_NAME)?.let { In.PeerJoined(it) }
            "peer_left" -> cleanText(obj.string("name"), MAX_NAME)?.let { In.PeerLeft(it) }
            "relay" -> {
                val from = cleanText(obj.string("from"), MAX_NAME) ?: return null
                val inner = obj["m"] as? JsonObject ?: return null
                relayed(inner)?.let { In.Relayed(from, it) }
            }
            "error" -> when (obj.string("e")) {
                "bad_message" -> In.Failed(Error.BAD_MESSAGE)
                "no_room" -> In.Failed(Error.NO_ROOM)
                "full" -> In.Failed(Error.FULL)
                "too_many" -> In.Failed(Error.TOO_MANY)
                "not_in_room" -> In.Failed(Error.NOT_IN_ROOM)
                else -> null
            }
            else -> null
        }
    }

    /** Only what one TV may tell another: never a room's creation or a join, which only the relay acts on. */
    private fun relayed(m: JsonObject): Out? = when (m.string("t")) {
        "ready" -> Out.Ready
        "buffering" -> Out.Buffering
        "leave" -> Out.Leave
        "play" -> m.position("at")?.let { Out.Play(it) }
        "pause" -> m.position("at")?.let { Out.Pause(it) }
        "seek" -> m.position("to")?.let { Out.Seek(it) }
        "position" -> {
            val at = m.position("at") ?: return null
            val playing = (m["playing"] as? JsonPrimitive)?.booleanOrNull ?: return null
            Out.Position(at, playing)
        }
        "candidates" -> ids(m["ids"])?.let { Out.Candidates(it) }
        "likes" -> ids(m["ids"])?.let { Out.Likes(it) }
        "choose" -> film(m["film"])?.let { Out.Choose(it) }
        else -> null
    }

    /** A list of IMDb ids, each once, at most [MAX_PICKS]; null when anything in it breaks a rule. */
    private fun ids(value: JsonElement?): List<String>? {
        val array = value as? JsonArray ?: return null
        if (array.size > MAX_PICKS) return null
        val out = array.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.contentOrNull?.takeIf(imdb::matches) ?: return null }
        return out.takeIf { it.distinct().size == it.size }
    }

    /** Whether [id] can be sent as a film to choose (an IMDb id). */
    fun isImdbId(id: String): Boolean = imdb.matches(id)

    private fun film(value: JsonElement?): Film? {
        val obj = value as? JsonObject ?: return null
        val id = obj.string("imdb")?.takeIf(imdb::matches) ?: return null
        val title = obj.string("title")?.let { cleanText(it, MAX_TITLE) ?: return null }
        val releaseHash = obj.string("hash")?.lowercase()?.let { if (hash.matches(it)) it else return null }
        return Film(id, title, releaseHash)
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    private fun JsonObject.position(key: String): Long? =
        (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull?.takeIf { it in 0..MAX_POSITION_MS }

    /**
     * Where this TV should be, given where the other one said it was [theirMs], how long ago that was [ageMs], and
     * whether it was playing: null when the two are close enough ([MAX_DRIFT_MS]), else the place to jump to. A TV
     * that is playing is assumed to have gone on since it spoke.
     */
    fun catchUp(mineMs: Long, theirMs: Long, theirsPlaying: Boolean, ageMs: Long): Long? {
        val theirsNow = if (theirsPlaying) theirMs + ageMs.coerceIn(0, POSITION_EVERY_MS * 2) else theirMs
        return theirsNow.takeIf { abs(it - mineMs) > MAX_DRIFT_MS }
    }
}
