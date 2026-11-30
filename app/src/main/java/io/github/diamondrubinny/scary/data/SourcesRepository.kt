// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.data

import io.github.diamondrubinny.scary.core.sources.Relevance
import java.net.URI
import io.github.diamondrubinny.scary.core.realdebrid.Magnets
import io.github.diamondrubinny.scary.core.sources.TorrentFile
import android.os.SystemClock
import android.util.Log
import io.github.diamondrubinny.scary.core.sources.LanHttp
import io.github.diamondrubinny.scary.core.sources.Releases
import io.github.diamondrubinny.scary.core.sources.Socks5
import io.github.diamondrubinny.scary.core.sources.StreamAddon
import io.github.diamondrubinny.scary.core.sources.Torznab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * The viewer's own sources of releases, only once they give their addresses (docs/TORRENT_SCRAPER_PLAN.md): Torznab
 * indexers (Prowlarr, Jackett) with their keys, and stream add-ons that speak Stremio's add-on protocol (StreamAddon in
 * core); up to [MAX_SOURCES], asked together. SCARY ships no address of any indexer, add-on or site, and recommends none.
 *
 * The addresses and the keys are stored encrypted (SecretStore), are not backed up, and are sent to those addresses
 * only: over HTTPS, or over plain HTTP when the address is a private home-network one (core LanHttp), where the key
 * then travels unencrypted inside that network. The key travels in the request's address, as Torznab asks, so that
 * address is never logged. A search sends the viewer's words, the key and the TV's IP address to the source; nothing
 * about the viewer's account.
 *
 * With "search through Tor" on (docs/TOR_PLAN.md), the HTTPS requests leave through the SOCKS port of a Tor app the
 * viewer runs on this device, and the source sees a Tor address instead of the TV's. SCARY carries no Tor code. When
 * that port does not answer, the search fails: it never falls back to a direct connection.
 */
class SourcesRepository(private val secrets: SecretStore) {
    enum class SaveResult { SAVED, BAD_ADDRESS, BAD_KEY, STORAGE, FULL }

    sealed interface Search {
        data class Ready(val candidates: List<Releases.Candidate>) : Search
        data object NotConfigured : Search
        data object Unreachable : Search

        /** The indexer said no: a wrong key, or its limit reached. */
        data object Refused : Search
        data object Unreadable : Search

        /** The source is a stream add-on, which answers by film only: there is no film to ask it for. */
        data object NeedsFilm : Search

        /** "Search through Tor" is on, and no Tor app answers on this device. */
        data object TorOff : Search
    }

    /** Where the viewer's sources come from: a Torznab indexer (address and key), or a stream add-on (address only). */
    private sealed interface Config {
        val address: String

        data class Indexer(override val address: String, val apiKey: String) : Config
        data class Addon(override val address: String) : Config
    }

    @Volatile
    private var configs: List<Config> = emptyList()

    @Volatile
    private var throughTor = false

    /** The VPN's kill switch (VpnRepository): while it says so, no search leaves, as if the source were unreachable. */
    @Volatile
    var blocked: () -> Boolean = { false }
    private var cachedQuery: String? = null
    private var cached: List<Releases.Candidate>? = null
    private var cachedAt = 0L

    /**
     * The sources, to show which are set, in the order they were added. An indexer by its address without the key; an
     * add-on by its host only, since the rest of its address can hold the viewer's settings.
     */
    private val _labels = MutableStateFlow<List<String>>(emptyList())
    val labels: StateFlow<List<String>> = _labels.asStateFlow()

    /** The first source, or null when none is set. */
    private val _host = MutableStateFlow<String?>(null)
    val host: StateFlow<String?> = _host.asStateFlow()

    private val _tor = MutableStateFlow(false)

    /** Whether searches go through Tor. Off unless the viewer turns it on. */
    val tor: StateFlow<Boolean> = _tor.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) { loadNow() }

    @Volatile
    private var loaded = false

    /** What is stored, read once: a change made before that (from the phone remote) must not write over it. */
    private fun ensureLoaded() {
        if (!loaded) loadNow()
    }

    @Synchronized
    private fun loadNow() {
        val root = secrets.read(SECRET_NAME)?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }
        // Before several sources: the one source was the object itself.
        val stored = (root?.get("sources") as? JsonArray)?.mapNotNull { (it as? JsonObject)?.let(::read) }
            ?: listOfNotNull(root?.let(::read))
        use(stored.take(MAX_SOURCES), (root?.get("tor") as? JsonPrimitive)?.booleanOrNull == true)
        loaded = true
    }

    private fun read(o: JsonObject): Config? = runCatching {
        val url = (o["url"] as? JsonPrimitive)?.contentOrNull ?: return null
        if ((o["kind"] as? JsonPrimitive)?.contentOrNull == KIND_ADDON) {
            // Kept as the base address; checked again as the manifest's address it came from.
            StreamAddon.base("$url/manifest.json")?.let { Config.Addon(it) }
        } else {
            val endpoint = Torznab.endpoint(url)
            val key = (o["key"] as? JsonPrimitive)?.contentOrNull?.let(Torznab::apiKey)
            if (endpoint != null && key != null) Config.Indexer(endpoint, key) else null
        }
    }.getOrNull()

    private fun store(next: List<Config>, tor: Boolean): Boolean {
        if (next.isEmpty() && !tor) {
            secrets.remove(SECRET_NAME)
            return true
        }
        val text = buildJsonObject {
            put("tor", tor)
            put(
                "sources",
                buildJsonArray {
                    next.forEach { config ->
                        add(
                            buildJsonObject {
                                when (config) {
                                    is Config.Addon -> {
                                        put("kind", KIND_ADDON)
                                        put("url", config.address)
                                    }
                                    is Config.Indexer -> {
                                        put("url", config.address)
                                        put("key", config.apiKey)
                                    }
                                }
                            },
                        )
                    }
                },
            )
        }.toString()
        return secrets.write(SECRET_NAME, text)
    }

    /**
     * Adds a source of the viewer's, or replaces the one at the same address. An address that ends with /manifest.json
     * is a stream add-on's and takes no key; any other is a Torznab indexer's and needs one.
     */
    suspend fun save(address: String, key: String): SaveResult = withContext(Dispatchers.IO) {
        val added: Config = if (StreamAddon.isManifest(address)) {
            Config.Addon(StreamAddon.base(address) ?: return@withContext SaveResult.BAD_ADDRESS)
        } else {
            val endpoint = Torznab.endpoint(address) ?: return@withContext SaveResult.BAD_ADDRESS
            Config.Indexer(endpoint, Torznab.apiKey(key) ?: return@withContext SaveResult.BAD_KEY)
        }
        ensureLoaded()
        val current = configs
        val at = current.indexOfFirst { it.address == added.address }
        val next = when {
            at >= 0 -> current.toMutableList().also { it[at] = added }
            current.size >= MAX_SOURCES -> return@withContext SaveResult.FULL
            else -> current + added
        }
        if (!store(next, throughTor)) return@withContext SaveResult.STORAGE
        use(next, throughTor)
        SaveResult.SAVED
    }

    /** Removes the source at [index] of [labels]; with null, all of them. */
    suspend fun remove(index: Int? = null) = withContext(Dispatchers.IO) {
        ensureLoaded()
        val next = if (index == null) emptyList() else configs.filterIndexed { i, _ -> i != index }
        store(next, throughTor)
        use(next, throughTor)
    }

    suspend fun setTor(on: Boolean) = withContext(Dispatchers.IO) {
        ensureLoaded()
        if (store(configs, on)) use(configs, on)
    }

    private fun use(next: List<Config>, tor: Boolean) {
        configs = next
        throughTor = tor
        cached = null
        val labels = next.map { config ->
            when (config) {
                is Config.Indexer -> config.address.substringAfter("://")
                is Config.Addon -> Regex("^https?://([^/:]+)").find(config.address)?.groupValues?.get(1).orEmpty()
            }
        }
        _labels.value = labels
        _host.value = labels.firstOrNull()
        _tor.value = tor
    }

    /**
     * Asks all of the viewer's sources together, and puts their answers in one list. An indexer is asked for [query];
     * with a film's [imdbId], for that film first, and for the words only when that found nothing (not every indexer
     * searches by number). A stream add-on answers by film only: it is asked for [filmImdbId], and without one says
     * [Search.NeedsFilm]. The last answer is kept for [CACHE_MS], so filtering and sorting ask nothing.
     */
    suspend fun search(
        query: String,
        imdbId: String? = null,
        filmImdbId: String? = imdbId,
        /** The film or series the search is for, when it is one's own search: only its releases are kept (core Relevance). */
        wanted: Relevance.Wanted? = null,
    ): Search = withContext(Dispatchers.IO) {
        val all = configs
        if (all.isEmpty()) return@withContext Search.NotConfigured
        if (blocked()) return@withContext Search.Unreachable
        val words = Torznab.cleanQuery(query)
        val key = "${imdbId.orEmpty()}|${filmImdbId.orEmpty()}|${words.orEmpty()}|${wanted?.title.orEmpty()}|${wanted?.year ?: 0}"
        cached?.takeIf { cachedQuery == key && SystemClock.elapsedRealtime() - cachedAt < CACHE_MS }?.let { return@withContext Search.Ready(it) }
        val answers = coroutineScope { all.map { async { askOne(it, words, imdbId, filmImdbId, wanted) } }.awaitAll() }
        // A release that is only a link to a .torrent file is offered when its file can be asked for ([magnetOf]).
        val result = merge(answers).let { merged -> if (merged is Search.Ready) Search.Ready(merged.candidates.filter { it.torrentLink == null || fileAddress(it.torrentLink!!) != null }) else merged }
        (result as? Search.Ready)?.let {
            cachedQuery = key
            cached = it.candidates
            cachedAt = SystemClock.elapsedRealtime()
        }
        result
    }

    private fun askOne(config: Config, words: String?, imdbId: String?, filmImdbId: String?, wanted: Relevance.Wanted?): Search = when (config) {
        // An add-on answers for the film's number alone: what it gives is that film's, and is left as it came.
        is Config.Addon -> filmImdbId?.let { StreamAddon.movieUrl(config.address, it) }?.let(::askAddon) ?: Search.NeedsFilm
        is Config.Indexer -> {
            // An indexer answers loosely (a number it does not know brings its newest releases, a name brings every
            // film sharing a word with it): only releases that are the film, or hold every word asked for, are kept.
            // The search by words is tried when the one by number gave none of the film's releases.
            fun relevant(answer: Search): Search = if (answer !is Search.Ready) answer else Search.Ready(
                answer.candidates.filter { release ->
                    if (wanted != null) Relevance.isWanted(release.title, wanted) else words == null || Relevance.holdsWords(release.title, words)
                },
            )
            var result: Search = imdbId?.let { Torznab.movieUrl(config.address, config.apiKey, it) }?.let(::ask)?.let(::relevant) ?: Search.Ready(emptyList())
            if ((result as? Search.Ready)?.candidates?.isEmpty() != false && words != null) {
                Torznab.searchUrl(config.address, config.apiKey, words)?.let { result = relevant(ask(it)) }
            }
            result
        }
    }

    /**
     * One answer from several: every release found, if any source found one. Otherwise what went wrong, the most
     * useful to know first; then an empty list if any source answered at all.
     */
    private fun merge(answers: List<Search>): Search {
        val found = answers.filterIsInstance<Search.Ready>().flatMap { it.candidates }
        if (found.isNotEmpty()) return Search.Ready(found)
        for (failure in listOf(Search.TorOff, Search.Refused, Search.Unreachable, Search.Unreadable)) if (failure in answers) return failure
        return if (answers.any { it is Search.Ready }) Search.Ready(emptyList()) else Search.NeedsFilm
    }

    /** A stream add-on's answer for one film; the address is never logged (it can hold the viewer's settings). */
    private fun askAddon(url: String): Search = fetch(url, "application/json") { body ->
        StreamAddon.parse(body)?.let { Search.Ready(it) } ?: Search.Unreadable
    }

    private fun ask(url: String): Search = fetch(url, "application/rss+xml, application/xml", ::readFeed)

    /** One request, by the way its address asks for: at home, through Tor when the viewer turned that on, or direct. */
    private fun fetch(url: String, accept: String, read: (String) -> Search): Search {
        // A home-network address is not reachable from Tor, and has nothing to hide from: it is asked directly.
        LanHttp.target(url)?.let { return askAtHome(it, read) }
        return if (throughTor) getThroughTor(url, accept, read) else get(url, accept, read)
    }

    private fun readFeed(body: String): Search = when (val answer = Torznab.parse(body)) {
        is Torznab.Answer.Results -> Search.Ready(answer.candidates)
        is Torznab.Answer.Refused -> Search.Refused
        Torznab.Answer.Unreadable -> Search.Unreadable
    }

    /**
     * Where the .torrent file behind [link] is asked for: always at one of the viewer's own indexers, whatever host
     * the link itself names. The indexer whose host the link names is taken, or the only indexer there is; of the
     * link, only the path and what follows it are used. So an answer cannot send SCARY to an address the viewer did
     * not set up. A [FileResult.Missing] when there is no such indexer, when it is not reached over HTTPS directly (a
     * home-network address, or searches going through Tor: neither can fetch a file here), or when the link is not an
     * address.
     */
    private fun fileAddress(link: String, sameHostOnly: Boolean = false): FileAddress {
        if (throughTor) return FileAddress.None("searches go through Tor, and the file is never asked for outside it")
        val asked = runCatching { URI(link) }.getOrNull() ?: return FileAddress.None("the release's link is not an address")
        val path = asked.rawPath?.takeIf { it.startsWith("/") } ?: return FileAddress.None("the release's link has no path")
        val indexers = configs.filterIsInstance<Config.Indexer>().mapNotNull { config -> runCatching { URI(config.address) }.getOrNull() }
            .filter { it.scheme == "https" && !it.host.isNullOrBlank() }
        // The release's own link may name the indexer by another name (Jackett names the address it was set up at);
        // a redirect may not: an address on another host is another site, and SCARY does not go there.
        val home = indexers.firstOrNull { it.host.equals(asked.host, ignoreCase = true) }
            ?: (if (sameHostOnly) return FileAddress.None("the indexer sent the file on to another site (${asked.host?.take(60)})") else indexers.singleOrNull())
            ?: return FileAddress.None(if (indexers.isEmpty()) "no indexer is set up at an https address" else "the link names ${asked.host}, which is none of your indexers")
        if (LanHttp.target(home.toString()) != null) return FileAddress.None("the indexer is on the home network")
        return FileAddress.At("https://" + home.rawAuthority + path + (asked.rawQuery?.let { "?$it" }.orEmpty()))
    }

    private sealed interface FileAddress {
        data class At(val url: String) : FileAddress
        data class None(val why: String) : FileAddress
    }

    /**
     * What asking for a release's .torrent file gave: its magnet link, or why there is none, in a few technical
     * words for the screen ([Missing.why]). The words never hold the address: it holds the indexer's key.
     */
    sealed interface FileResult {
        data class Found(val magnet: Magnets.Magnet) : FileResult
        data class Missing(val why: String) : FileResult
    }

    /**
     * The magnet link of [release]. One that came with a link or a hash has it already. One that came only as a
     * .torrent file's address gets its hash from that file, asked for at the viewer's own indexer ([fileAddress]) and
     * read strictly (core TorrentFile); an indexer that answers with a redirect to a magnet link is taken at its word,
     * and one to another address is followed only back to the same indexer. The address is never logged: it holds
     * the indexer's key.
     */
    suspend fun magnetOf(release: Releases.Candidate): FileResult = withContext(Dispatchers.IO) {
        val link = release.torrentLink ?: return@withContext FileResult.Found(release.magnet)
        if (blocked()) return@withContext FileResult.Missing("the VPN is off and the kill switch holds requests")
        var address = when (val first = fileAddress(link)) {
            is FileAddress.At -> first.url
            is FileAddress.None -> return@withContext FileResult.Missing(first.why)
        }
        var hops = 0
        repeat(MAX_FILE_HOPS) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(address).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    // The indexer fetches the file from the site itself first, which can take a while.
                    readTimeout = FILE_TIMEOUT_MS
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/x-bittorrent, application/octet-stream")
                    setRequestProperty("User-Agent", "SCARY-launcher")
                }
                when (val code = connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        val bytes = connection.inputStream.use { stream ->
                            val out = ByteArrayOutputStream()
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val n = stream.read(buffer)
                                if (n < 0) break
                                out.write(buffer, 0, n)
                                if (out.size() > TorrentFile.MAX_BYTES) return@withContext FileResult.Missing("the file is larger than ${TorrentFile.MAX_BYTES / 1_048_576} MB")
                            }
                            out.toByteArray()
                        }
                        val hash = TorrentFile.infoHash(bytes)
                        return@withContext if (hash != null) {
                            FileResult.Found(Magnets.Magnet(hash, release.title.take(255)))
                        } else {
                            val type = connection.contentType?.substringBefore(';')?.trim()?.take(40)?.filter { it.isLetterOrDigit() || it in "/.+-" }
                            FileResult.Missing("the indexer answered ${type ?: "something"}, not a torrent file")
                        }
                    }
                    in REDIRECTS -> {
                        val to = connection.getHeaderField("Location") ?: return@withContext FileResult.Missing("HTTP $code without an address")
                        if (to.length > Magnets.MAX_LENGTH) return@withContext FileResult.Missing("the indexer sent a link too long to read")
                        if (to.startsWith("magnet:", ignoreCase = true)) {
                            return@withContext Magnets.parse(to)?.let { FileResult.Found(it.copy(name = it.name ?: release.title.take(255))) }
                                ?: FileResult.Missing("the indexer sent a magnet link with no hash")
                        }
                        // Anywhere else: only its path, asked for at the same indexer again.
                        val next = runCatching { URI(address).resolve(to).toString() }.getOrNull() ?: return@withContext FileResult.Missing("HTTP $code to an address that cannot be read")
                        hops++
                        address = when (val again = fileAddress(next, sameHostOnly = true)) {
                            is FileAddress.At -> again.url
                            is FileAddress.None -> return@withContext FileResult.Missing(again.why)
                        }
                    }
                    else -> return@withContext FileResult.Missing(
                        (if (hops > 0) "after $hops redirect(s), " else "") + when (code) {
                            // A password in front of the indexer (a web server's) says so in this header; the
                            // indexer's own refusal of its key does not.
                            401, 403 -> if (connection.getHeaderField("WWW-Authenticate") != null) {
                                "HTTP $code: a password in front of the indexer asked for itself"
                            } else {
                                "HTTP $code: the indexer refused its own key in the link"
                            }
                            404 -> "HTTP 404: the indexer no longer has this release"
                            in 500..599 -> "HTTP $code: the indexer could not get the file from the site"
                            else -> "HTTP $code"
                        },
                    )
                }
            } catch (e: java.net.SocketTimeoutException) {
                return@withContext FileResult.Missing("no answer within ${FILE_TIMEOUT_MS / 1000} seconds")
            } catch (e: IOException) {
                Log.w(TAG, "Torrent file request failed: ${e.javaClass.simpleName}")
                return@withContext FileResult.Missing("the indexer could not be reached (${e.javaClass.simpleName})")
            } catch (e: IllegalArgumentException) {
                return@withContext FileResult.Missing("the address could not be read")
            } finally {
                connection?.disconnect()
            }
        }
        FileResult.Missing("too many redirects")
    }

    enum class Health { OK, NOT_CONFIGURED, UNREACHABLE, REFUSED, UNREADABLE, TOR_OFF }

    /** Whether one of the viewer's sources ([label], as in [labels]) answers, and how long it took. */
    data class Check(val health: Health, val millis: Long, val label: String = "")

    /**
     * Asks each of the viewer's sources the smallest question it has (an indexer: what it can do; an add-on: its
     * manifest), at their word, to show whether the address and the key work. Nothing is searched for.
     */
    suspend fun check(): List<Check> = withContext(Dispatchers.IO) {
        val all = configs
        val names = _labels.value
        if (blocked()) return@withContext all.indices.map { Check(Health.UNREACHABLE, 0, names.getOrElse(it) { "" }) }
        coroutineScope {
            all.mapIndexed { index, config ->
                async {
                    val started = SystemClock.elapsedRealtime()
                    val health = when (checkOne(config)) {
                        is Search.Ready -> Health.OK
                        Search.Refused -> Health.REFUSED
                        Search.Unreadable -> Health.UNREADABLE
                        Search.TorOff -> Health.TOR_OFF
                        else -> Health.UNREACHABLE
                    }
                    Check(health, SystemClock.elapsedRealtime() - started, names.getOrElse(index) { "" })
                }
            }.awaitAll()
        }
    }

    private fun checkOne(config: Config): Search = when (config) {
        is Config.Addon -> fetch(StreamAddon.manifestUrl(config.address), "application/json") { body ->
            if (StreamAddon.isManifestAnswer(body)) Search.Ready(emptyList()) else Search.Unreadable
        }
        is Config.Indexer -> fetch(Torznab.capsUrl(config.address, config.apiKey), "application/xml") { body ->
            when (Torznab.capsAnswer(body)) {
                is Torznab.Answer.Results -> Search.Ready(emptyList())
                is Torznab.Answer.Refused -> Search.Refused
                Torznab.Answer.Unreadable -> Search.Unreadable
            }
        }
    }

    private fun answered(code: Int, body: String?, read: (String) -> Search): Search = when {
        code == HttpURLConnection.HTTP_UNAUTHORIZED || code == HttpURLConnection.HTTP_FORBIDDEN || code == HTTP_TOO_MANY_REQUESTS -> Search.Refused
        // A redirect is not followed: the key must not go to another address.
        code != HttpURLConnection.HTTP_OK -> Search.Unreachable
        else -> body?.let(read) ?: Search.Unreadable
    }

    /**
     * The viewer's indexer at a private home address, over plain HTTP (core LanHttp): a socket of SCARY's own, since
     * the app's cleartext rule stays closed for everything else. The address was checked when it was saved, and the
     * socket is checked again once connected: it must have reached a private address.
     */
    private fun askAtHome(target: LanHttp.Target, read: (String) -> Search): Search = try {
        Socket().use { socket ->
            socket.soTimeout = TIMEOUT_MS
            socket.connect(InetSocketAddress(InetAddress.getByName(target.host), target.port), LAN_CONNECT_MS)
            if (!socket.inetAddress.isSiteLocalAddress) return Search.Unreachable
            socket.getOutputStream().apply {
                write(LanHttp.request(target))
                flush()
            }
            val response = LanHttp.read(socket.getInputStream().buffered(), Torznab.MAX_ANSWER_BYTES)
            answered(response.code, response.body, read)
        }
    } catch (e: IOException) {
        // Only the kind of failure: the address holds the key.
        Log.w(TAG, "Home indexer request failed: ${e.javaClass.simpleName}")
        Search.Unreachable
    }

    /**
     * One HTTPS GET through the Tor app on this device (docs/TOR_PLAN.md): a socket to its SOCKS port on 127.0.0.1,
     * the source's host given to it by name (core Socks5) so the lookup happens inside Tor, then TLS to the source
     * itself over that socket, with its certificate and name checked as on any HTTPS connection. The exit sees the
     * source's host and nothing of the request. No Tor app listening is [Search.TorOff]: never a direct connection.
     */
    private fun getThroughTor(url: String, accept: String, read: (String) -> Search): Search {
        val target = Socks5.target(url) ?: return Search.Unreachable
        val proxy = Socket()
        try {
            proxy.soTimeout = TOR_TIMEOUT_MS
            try {
                proxy.connect(InetSocketAddress(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)), TOR_SOCKS_PORT), TOR_CONNECT_MS)
            } catch (e: IOException) {
                return Search.TorOff
            }
            val input = proxy.getInputStream()
            val output = proxy.getOutputStream()
            output.write(Socks5.GREETING)
            output.flush()
            // Something else listens on that port: not a Tor app.
            if (!Socks5.greeted(input)) return Search.TorOff
            output.write(Socks5.connect(target.host, target.port))
            output.flush()
            if (!Socks5.connected(input)) return Search.Unreachable
            val tls = (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(proxy, target.host, target.port, true) as SSLSocket
            tls.use {
                it.sslParameters = it.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                it.startHandshake()
                if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(target.host, it.session)) return Search.Unreachable
                it.outputStream.apply {
                    write(LanHttp.request(target.host, target.port, target.pathAndQuery, defaultPort = 443, accept = accept))
                    flush()
                }
                val response = LanHttp.read(it.inputStream.buffered(), Torznab.MAX_ANSWER_BYTES)
                return answered(response.code, response.body, read)
            }
        } catch (e: ConnectException) {
            return Search.TorOff
        } catch (e: IOException) {
            // Only the kind of failure: the address holds the key or the viewer's settings.
            Log.w(TAG, "Source request through Tor failed: ${e.javaClass.simpleName}")
            return Search.Unreachable
        } finally {
            runCatching { proxy.close() }
        }
    }

    /** One HTTPS GET, read up to the size limit and handed to [read]; redirects are not followed. */
    private fun get(url: String, accept: String, read: (String) -> Search): Search {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                // The key, or the settings in the address, must not follow a redirect to another host.
                instanceFollowRedirects = false
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "SCARY-launcher")
            }
            val code = connection.responseCode
            answered(code, if (code == HttpURLConnection.HTTP_OK) readLimited(connection) else null, read)
        } catch (e: IOException) {
            // Only the kind of failure: the address holds the key or the viewer's settings.
            Log.w(TAG, "Source request failed: ${e.javaClass.simpleName}")
            Search.Unreachable
        } finally {
            connection?.disconnect()
        }
    }

    private fun readLimited(connection: HttpURLConnection): String? = connection.inputStream.use { stream ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > Torznab.MAX_ANSWER_BYTES) return null
        }
        out.toString(Charsets.UTF_8.name())
    }

    companion object {
        /** The most sources asked together: each search goes to all of them. */
        const val MAX_SOURCES = 4

        private const val TAG = "ScarySources"
        private const val SECRET_NAME = "torznab_indexer"
        private const val KIND_ADDON = "addon"
        private const val TIMEOUT_MS = 20_000
        private const val LAN_CONNECT_MS = 8_000
        private const val CACHE_MS = 10 * 60_000L
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)

        /** A .torrent file's address may lead on once or twice (to a magnet link, usually); never further. */
        private const val MAX_FILE_HOPS = 3
        private const val FILE_TIMEOUT_MS = 45_000

        /** Where a Tor app on the device listens for SOCKS (Orbot's and Tor's own default port). */
        private const val TOR_SOCKS_PORT = 9050
        private const val TOR_CONNECT_MS = 3_000

        /** Tor is slow: a circuit and an answer through three relays take longer than a direct one. */
        private const val TOR_TIMEOUT_MS = 45_000
    }
}
