// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.data

import android.os.SystemClock
import android.util.Log
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.core.player.Languages
import io.github.diamondrubinny.scary.core.player.SubtitleFiles
import io.github.diamondrubinny.scary.core.realdebrid.FileMatch
import io.github.diamondrubinny.scary.core.realdebrid.Magnets
import io.github.diamondrubinny.scary.core.realdebrid.RealDebrid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The viewer's own Real-Debrid account, only if they connect it (docs/INTERNAL_PLAYER_PLAN.md): SCARY lists the videos
 * already in it (their downloads, and torrents they added themselves) and plays them. It never searches for sources.
 * With the sources feature (docs/TORRENT_SCRAPER_PLAN.md, on since 0.6.2 unless a build turns it off) it also adds a
 * magnet link the viewer gave and deletes a torrent they chose, each after their confirmation.
 *
 * Signing in is Real-Debrid's device flow: the TV shows real-debrid.com/device and a code, the viewer approves on their
 * phone, and the TV receives credentials bound to that account. Those and the refresh token are passwords: stored
 * encrypted (SecretStore, Android Keystore), sent only to api.real-debrid.com, never logged. Download links carry access
 * too, so they are never stored or logged either. Requests stay well under Real-Debrid's limit of 250 a minute.
 */
class RealDebridRepository(
    private val secrets: SecretStore,
    /** Where subtitle files from the viewer's torrents are kept as UTF-8 text while they are in use; none in tests. */
    subtitlesDir: File? = null,
) {
    private val subtitleCache = subtitlesDir?.let(::SubtitleCache)

    /** The VPN's kill switch (VpnRepository): while it says so, no request leaves, as if Real-Debrid were unreachable. */
    @Volatile
    var blocked: () -> Boolean = { false }

    sealed interface State {
        data object SignedOut : State

        /** Waiting for the viewer to enter [userCode] at [verificationUrl]. */
        data class Waiting(val verificationUrl: String, val userCode: String) : State

        data class SignedIn(val username: String, val premium: Boolean, val expiration: String) : State

        data class Failed(val reason: Reason) : State
    }

    enum class Reason { UNREACHABLE, EXPIRED, STORAGE, SESSION_ENDED, BUSY }

    /** The account's videos, or why they could not be listed. */
    sealed interface Files {
        data class Ready(val files: List<RealDebrid.RdFile>) : Files
        data object SignedOut : Files
        data object Unreachable : Files
    }

    /** What became of a magnet link the viewer gave (the sources feature, docs/TORRENT_SCRAPER_PLAN.md). */
    sealed interface Pull {
        /** In the account and finished: its videos, ready to play. */
        data class Ready(val files: List<RealDebrid.RdFile>) : Pull

        /** In the account, and Real-Debrid is still fetching it. */
        data class Downloading(val progress: Int, val torrentId: String) : Pull

        /** [detail]: the account's own words for it ("infringing_file (35)"), when it gave any. */
        data class Failed(val reason: PullError, val detail: String? = null) : Pull
    }

    enum class PullError { UNREACHABLE, SLOTS_FULL, REFUSED, TOO_BIG, NO_VIDEO, DEAD, NOT_ALLOWED, LIMIT, NO_FILE }

    /**
     * What the player opens: a direct link, how to get the converted stream if the TV cannot play it, and how to get a
     * fresh link to the same file when this one stops working (it expired, or the server dropped it) — core
     * PlaybackRecovery. Null from either means there is none.
     */
    class Playable(
        val url: String,
        val title: String,
        private val refresh: (suspend () -> String?)? = null,
        // Last, so `Playable(url, title) { … }` still means the converted stream.
        private val transcode: suspend () -> String?,
    ) {
        suspend fun transcoded(): String? = transcode()

        /** Whether the account can give a new link to this file. */
        val canRefresh: Boolean get() = refresh != null

        suspend fun fresh(): String? = refresh?.invoke()
    }

    private data class Stored(val clientId: String, val clientSecret: String, val refreshToken: String, val username: String = "") {
        fun encode(): String = buildJsonObject {
            put("id", clientId)
            put("secret", clientSecret)
            put("refresh", refreshToken)
            put("user", username)
        }.toString()

        companion object {
            fun decode(text: String): Stored? = runCatching {
                val o = Json.parseToJsonElement(text).jsonObject
                fun field(name: String) = (o[name] as? JsonPrimitive)?.contentOrNull
                Stored(field("id") ?: return null, field("secret") ?: return null, field("refresh") ?: return null, field("user").orEmpty())
            }.getOrNull()
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val requestLock = Mutex()
    private val tokenLock = Mutex()
    private var lastRequestAt = 0L
    private var blockedUntil = 0L

    private val _state = MutableStateFlow<State>(State.SignedOut)
    val state: StateFlow<State> = _state.asStateFlow()

    private var stored: Stored? = null
    private var accessToken: String? = null
    private var accessExpiresAt = 0L
    private var loginJob: Job? = null
    private var cachedFiles: List<RealDebrid.RdFile>? = null
    private var cachedAt = 0L

    val signedIn: Boolean get() = stored != null

    /** Reads the stored account once, off the main thread, at start-up. */
    suspend fun load() = withContext(Dispatchers.IO) {
        stored = secrets.read(SECRET_NAME)?.let(Stored::decode)
        stored?.let { _state.value = State.SignedIn(it.username, premium = true, expiration = "") }
    }

    /**
     * Starts signing in: a device code from Real-Debrid, shown with its page; then the TV asks every few seconds
     * (Real-Debrid's interval) whether the viewer has approved, until they have or the code runs out.
     */
    fun startSignIn() {
        loginJob?.cancel()
        loginJob = scope.launch {
            val code = call("GET", RealDebrid.deviceCodeUrl(), auth = false)?.takeIf { it.ok }?.body?.let(RealDebrid::parseDeviceCode)
            if (code == null) {
                _state.value = State.Failed(Reason.UNREACHABLE)
                return@launch
            }
            _state.value = State.Waiting(code.verificationUrl, code.userCode)
            val deadline = SystemClock.elapsedRealtime() + code.expiresInSeconds * 1000L
            var credentials: RealDebrid.Credentials? = null
            while (isActive && credentials == null && SystemClock.elapsedRealtime() < deadline) {
                delay(code.intervalSeconds * 1000L)
                // Until the viewer approves, the endpoint answers with an error: keep asking.
                credentials = call("GET", RealDebrid.credentialsUrl(code.deviceCode), auth = false)?.takeIf { it.ok }?.body?.let(RealDebrid::parseCredentials)
            }
            if (credentials == null) {
                if (isActive) _state.value = State.Failed(Reason.EXPIRED)
                return@launch
            }
            val token = call("POST", RealDebrid.TOKEN_URL, RealDebrid.tokenForm(credentials.clientId, credentials.clientSecret, code.deviceCode), auth = false)
                ?.takeIf { it.ok }?.body?.let(RealDebrid::parseToken)
            if (token == null) {
                _state.value = State.Failed(Reason.UNREACHABLE)
                return@launch
            }
            accessToken = token.accessToken
            accessExpiresAt = SystemClock.elapsedRealtime() + (token.expiresInSeconds - 60) * 1000
            val user = call("GET", RealDebrid.USER_URL)?.takeIf { it.ok }?.body?.let(RealDebrid::parseUser)
            val toStore = Stored(credentials.clientId, credentials.clientSecret, token.refreshToken, user?.username.orEmpty())
            if (!secrets.write(SECRET_NAME, toStore.encode())) {
                accessToken = null
                _state.value = State.Failed(Reason.STORAGE)
                return@launch
            }
            stored = toStore
            cachedFiles = null
            _state.value = State.SignedIn(toStore.username, user?.premium ?: false, user?.expiration.orEmpty())
        }
    }

    fun cancelSignIn() {
        loginJob?.cancel()
        if (state.value is State.Waiting) _state.value = stored?.let { State.SignedIn(it.username, premium = true, expiration = "") } ?: State.SignedOut
    }

    /** Forgets the account on this TV (Real-Debrid keeps its own list of connected apps). */
    fun signOut() {
        loginJob?.cancel()
        secrets.remove(SECRET_NAME)
        stored = null
        accessToken = null
        cachedFiles = null
        _state.value = State.SignedOut
    }

    /** Asks for the account's name and Premium status again (for the settings screen). */
    fun refreshAccount() {
        if (stored == null) return
        scope.launch {
            val user = call("GET", RealDebrid.USER_URL)?.takeIf { it.ok }?.body?.let(RealDebrid::parseUser) ?: return@launch
            _state.value = State.SignedIn(user.username, user.premium, user.expiration)
        }
    }

    /**
     * The account's videos: downloads, then each finished torrent's video files. Kept for [CACHE_MS], so opening films
     * one after another does not ask again each time.
     */
    suspend fun files(force: Boolean = false): Files = withContext(Dispatchers.IO) {
        if (stored == null) return@withContext Files.SignedOut
        val now = SystemClock.elapsedRealtime()
        cachedFiles?.takeIf { !force && now - cachedAt < CACHE_MS }?.let { return@withContext Files.Ready(it) }
        val downloads = mutableListOf<RealDebrid.RdFile>()
        for (page in 1..MAX_PAGES) {
            val answer = call("GET", RealDebrid.downloadsUrl(page)) ?: return@withContext Files.Unreachable
            if (answer.code == HttpURLConnection.HTTP_NO_CONTENT) break
            if (!answer.ok) return@withContext if (stored == null) Files.SignedOut else Files.Unreachable
            val pageFiles = RealDebrid.parseDownloads(answer.body.orEmpty())
            downloads += pageFiles
            if (answer.total != null && page * RealDebrid.PAGE_SIZE >= answer.total) break
            if (pageFiles.isEmpty()) break
        }
        val torrents = mutableListOf<RealDebrid.RdTorrent>()
        for (page in 1..MAX_PAGES) {
            val answer = call("GET", RealDebrid.torrentsUrl(page)) ?: break
            if (!answer.ok || answer.code == HttpURLConnection.HTTP_NO_CONTENT) break
            val pageTorrents = RealDebrid.parseTorrents(answer.body.orEmpty())
            torrents += pageTorrents
            if (answer.total != null && page * RealDebrid.PAGE_SIZE >= answer.total) break
            if (pageTorrents.isEmpty()) break
        }
        // A season pack's files come from its own info; when that could not be read (Real-Debrid busy, a 429), the
        // pack is missing from this list, so the list is kept only briefly and asked for again soon.
        var incomplete = false
        val fromTorrents = torrents.flatMap { torrent ->
            RealDebrid.singleFile(torrent)?.let { listOf(it) } ?: if (torrent.links.size > 1) {
                val info = call("GET", RealDebrid.torrentInfoUrl(torrent.id))?.takeIf { it.ok }?.body
                if (info == null) incomplete = true
                RealDebrid.torrentFiles(torrent, info)
            } else {
                emptyList()
            }
        }
        // The same file can be both a download and a torrent's link: listed once.
        val all = (downloads + fromTorrents).distinctBy { it.link }
        cachedFiles = all
        cachedAt = SystemClock.elapsedRealtime() - if (incomplete) CACHE_MS - INCOMPLETE_CACHE_MS else 0L
        Files.Ready(all)
    }

    /** The viewer's files that are [movie] (FileMatch), or empty when not signed in or not reachable. */
    suspend fun filesFor(movie: Movie): List<RealDebrid.RdFile> =
        (files() as? Files.Ready)?.files?.let { FileMatch.forMovie(movie, it) }.orEmpty()

    // The sources feature: only a build made with it reaches these (docs/TORRENT_SCRAPER_PLAN.md) ------------------------

    /**
     * Adds [magnet] to the viewer's account, asks for its videos (and their subtitle files), and waits a short while:
     * a torrent Real-Debrid already holds is ready within seconds. One that fails, or holds no video, is deleted again
     * so it does not keep one of the account's active places.
     */
    suspend fun pull(magnet: Magnets.Magnet): Pull = withContext(Dispatchers.IO) {
        val added = call("POST", RealDebrid.ADD_MAGNET_URL, RealDebrid.addMagnetForm(magnet)) ?: return@withContext Pull.Failed(PullError.UNREACHABLE)
        val id = added.body?.takeIf { added.ok }?.let(RealDebrid::parseAdded)
            ?: return@withContext Pull.Failed(pullError(added), added.body?.let(RealDebrid::errorLabel))
        awaitingChoice += id
        val started = SystemClock.elapsedRealtime()
        var chosenAt = 0L
        var progress = 0
        while (SystemClock.elapsedRealtime() - started < PULL_WAIT_MS) {
            val answer = call("GET", RealDebrid.torrentInfoUrl(id))
            val status = answer?.body?.takeIf { answer.ok }?.let(RealDebrid::parseTorrentStatus)
            when (status?.state) {
                null, RealDebrid.TorrentState.CONVERTING -> Unit
                RealDebrid.TorrentState.CHOOSE_FILES -> if (chosenAt == 0L) {
                    when (choose(status)) {
                        Choice.NO_VIDEO -> return@withContext Pull.Failed(PullError.NO_VIDEO)
                        Choice.CHOSEN -> chosenAt = SystemClock.elapsedRealtime()
                        Choice.NOT_YET -> Unit
                    }
                }
                RealDebrid.TorrentState.QUEUED, RealDebrid.TorrentState.DOWNLOADING, RealDebrid.TorrentState.FINISHING -> {
                    progress = status.progress
                    // Past the choice without SCARY making it (Real-Debrid chose, or an earlier answer was lost).
                    awaitingChoice -= id
                    if (chosenAt == 0L) chosenAt = SystemClock.elapsedRealtime()
                    // Not one Real-Debrid already holds: it stays in the account and shows in the list when done.
                    if (chosenAt != 0L && SystemClock.elapsedRealtime() - chosenAt > CACHED_WAIT_MS) return@withContext Pull.Downloading(progress, id)
                }
                RealDebrid.TorrentState.READY -> {
                    awaitingChoice -= id
                    cachedFiles = null
                    val files = status.finished()?.let { RealDebrid.torrentFiles(it, answer.body) }.orEmpty()
                    return@withContext if (files.isEmpty()) Pull.Failed(PullError.NO_VIDEO) else Pull.Ready(files)
                }
                RealDebrid.TorrentState.FAILED -> {
                    deleteTorrent(id)
                    return@withContext Pull.Failed(PullError.DEAD)
                }
            }
            delay(PULL_POLL_MS)
        }
        Pull.Downloading(progress, id)
    }

    /**
     * Torrents SCARY added whose files are not chosen yet. Real-Debrid can take longer to read a magnet link than
     * [pull] waits (or the viewer leaves the screen first); a torrent left there would sit in the account for ever,
     * fetching nothing. Whoever asks about it next ([torrentStatus], [recentTorrents]) finishes the choice. Only
     * SCARY's own additions: a torrent the viewer added elsewhere and left unchosen is theirs to decide.
     */
    private val awaitingChoice: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private enum class Choice { CHOSEN, NO_VIDEO, NOT_YET }

    /** Asks for the videos of a torrent that waits for its files to be chosen; one with no video is deleted. */
    private suspend fun choose(status: RealDebrid.TorrentStatus): Choice {
        val ids = RealDebrid.filesToSelect(status.files)
        if (ids.isEmpty()) {
            deleteTorrent(status.id)
            return Choice.NO_VIDEO
        }
        val chosen = call("POST", RealDebrid.selectFilesUrl(status.id), RealDebrid.selectFilesForm(ids))
        if (chosen?.ok != true) return Choice.NOT_YET
        awaitingChoice -= status.id
        return Choice.CHOSEN
    }

    /** [status] as it stands after the choice SCARY still owed it, when it owed one. */
    private suspend fun settled(status: RealDebrid.TorrentStatus): RealDebrid.TorrentStatus {
        if (status.id !in awaitingChoice) return status
        return when (status.state) {
            RealDebrid.TorrentState.CONVERTING -> status
            RealDebrid.TorrentState.CHOOSE_FILES -> when (choose(status)) {
                Choice.CHOSEN -> status.copy(state = RealDebrid.TorrentState.QUEUED)
                Choice.NO_VIDEO -> status.copy(state = RealDebrid.TorrentState.FAILED)
                Choice.NOT_YET -> status
            }
            // Past the choice (or failed): nothing is owed any more.
            else -> status.also { awaitingChoice -= status.id }
        }
    }

    private fun pullError(answer: Answer): PullError = when (answer.body?.let(RealDebrid::errorCode)) {
        ERROR_TOO_MANY_ACTIVE -> PullError.SLOTS_FULL
        ERROR_INFRINGING -> PullError.REFUSED
        ERROR_TOO_BIG -> PullError.TOO_BIG
        ERROR_INVALID_TORRENT -> PullError.DEAD
        else -> if (answer.code == HttpURLConnection.HTTP_FORBIDDEN) PullError.NOT_ALLOWED else PullError.UNREACHABLE
    }

    /** The account's newest torrents in any state, or null when they could not be listed. */
    suspend fun recentTorrents(): List<RealDebrid.TorrentStatus>? = withContext(Dispatchers.IO) {
        val answer = call("GET", RealDebrid.RECENT_TORRENTS_URL) ?: return@withContext null
        when {
            answer.code == HttpURLConnection.HTTP_NO_CONTENT -> emptyList()
            answer.ok -> RealDebrid.parseTorrentStatuses(answer.body.orEmpty()).map { listed ->
                // The list carries no files: one that still waits for SCARY's choice is asked about by itself.
                if (listed.id in awaitingChoice && listed.state == RealDebrid.TorrentState.CHOOSE_FILES) torrentStatus(listed.id) ?: listed else listed
            }
            else -> null
        }
    }

    /** The videos of one finished torrent of the account; empty when it has none, null when it could not be asked. */
    suspend fun torrentVideos(id: String): List<RealDebrid.RdFile>? = withContext(Dispatchers.IO) {
        val answer = call("GET", RealDebrid.torrentInfoUrl(id))?.takeIf { it.ok } ?: return@withContext null
        val torrent = answer.body?.let(RealDebrid::parseTorrentStatus)?.finished() ?: return@withContext emptyList()
        RealDebrid.torrentFiles(torrent, answer.body)
    }

    /** Where one torrent of the account stands now; null when it could not be asked. */
    suspend fun torrentStatus(id: String): RealDebrid.TorrentStatus? = withContext(Dispatchers.IO) {
        call("GET", RealDebrid.torrentInfoUrl(id))?.takeIf { it.ok }?.body?.let(RealDebrid::parseTorrentStatus)?.let { settled(it) }
    }

    /**
     * Deletes one of the viewer's files from the account, at their word: a download's link, or the whole torrent a
     * torrent's file is in (Real-Debrid has no way to remove one file of a torrent). True when it is gone.
     */
    suspend fun deleteFile(file: RealDebrid.RdFile): Boolean = withContext(Dispatchers.IO) {
        val deletion = RealDebrid.deletion(file.key) ?: return@withContext false
        val answer = call("DELETE", deletion.url) ?: return@withContext false
        if (answer.ok) cachedFiles = null
        answer.ok || answer.code == HttpURLConnection.HTTP_NOT_FOUND
    }

    /**
     * Deletes all of [files] from the account, at the viewer's word: every download, and every torrent a file came
     * from. One request at a time, well under Real-Debrid's limit of requests a minute. How many could not be deleted.
     */
    suspend fun deleteFiles(files: List<RealDebrid.RdFile>): Int = withContext(Dispatchers.IO) {
        var failed = 0
        for (deletion in RealDebrid.deletions(files.map { it.key })) {
            val answer = call("DELETE", deletion.url)
            if (answer == null || !(answer.ok || answer.code == HttpURLConnection.HTTP_NOT_FOUND)) failed++
            delay(DELETE_PAUSE_MS)
        }
        cachedFiles = null
        failed
    }

    /** Deletes a torrent from the account. True when Real-Debrid says it is gone. */
    suspend fun deleteTorrent(id: String): Boolean = withContext(Dispatchers.IO) {
        val answer = call("DELETE", RealDebrid.deleteTorrentUrl(id)) ?: return@withContext false
        if (answer.ok) cachedFiles = null
        (answer.ok || answer.code == HttpURLConnection.HTTP_NOT_FOUND).also { gone -> if (gone) awaitingChoice -= id }
    }

    suspend fun activeCount(): RealDebrid.ActiveCount? = withContext(Dispatchers.IO) {
        call("GET", RealDebrid.ACTIVE_COUNT_URL)?.takeIf { it.ok }?.body?.let(RealDebrid::parseActiveCount)
    }

    /** A link to play [file]: the one Real-Debrid already generated, or a fresh one from its own link. */
    suspend fun playable(file: RealDebrid.RdFile): Playable? = withContext(Dispatchers.IO) {
        val direct = file.direct
        val unrestricted = if (direct == null) {
            call("POST", RealDebrid.UNRESTRICT_URL, RealDebrid.unrestrictForm(file.link))?.takeIf { it.ok }?.body?.let(RealDebrid::parseUnrestricted)
                ?: return@withContext null
        } else {
            null
        }
        val id = file.downloadId ?: unrestricted?.id
        Playable(
            url = direct ?: unrestricted!!.url,
            title = file.name,
            transcode = { id?.let { call("GET", RealDebrid.transcodeUrl(it))?.takeIf { a -> a.ok }?.body?.let(RealDebrid::parseTranscode) } },
            // A new download link from the torrent's own link, as for a file never played before.
            refresh = {
                withContext(Dispatchers.IO) {
                    call("POST", RealDebrid.UNRESTRICT_URL, RealDebrid.unrestrictForm(file.link))?.takeIf { it.ok }?.body
                        ?.let(RealDebrid::parseUnrestricted)?.url
                }
            },
        )
    }

    /**
     * A subtitle file of the viewer's torrent as UTF-8 text on the TV, whatever its own encoding (core SubtitleFiles):
     * fetched through Real-Debrid like the film, checked for size and form, and kept for the next time (up to
     * [SubtitleCache.MAX_FILES]). Null when it cannot be fetched or does not read as subtitles. Never run, only read.
     */
    suspend fun subtitleFile(subtitle: RealDebrid.RdSubtitle): File? = withContext(Dispatchers.IO) {
        val cache = subtitleCache ?: return@withContext null
        val mimeType = SubtitleFiles.mimeType(subtitle.name) ?: return@withContext null
        val file = cache.fileFor(subtitle.link, subtitle.name.substringAfterLast('.').lowercase())
        cache.kept(file)?.let { return@withContext it }
        val unrestricted = call("POST", RealDebrid.UNRESTRICT_URL, RealDebrid.unrestrictForm(subtitle.link))?.takeIf { it.ok }?.body
            ?.let(RealDebrid::parseUnrestricted) ?: return@withContext null
        val bytes = download(unrestricted.url) ?: return@withContext null
        val text = SubtitleFiles.decode(bytes, mimeType, Languages.fromFileName(subtitle.name)) ?: return@withContext null
        cache.keep(file, text)
    }

    /** A Real-Debrid download link's content, up to SubtitleFiles.MAX_BYTES; null for anything else. */
    private fun download(url: String): ByteArray? {
        if (!RealDebrid.isPlayableUrl(url)) return null
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = false
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.use { stream ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val n = stream.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > SubtitleFiles.MAX_BYTES) return null
                }
                out.toByteArray()
            }
        } catch (e: IOException) {
            Log.w(TAG, "Subtitle download failed: ${e.javaClass.simpleName}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    // HTTP --------------------------------------------------------------------------------------------------------------

    private class Answer(val code: Int, val body: String?, val total: Int?) {
        val ok get() = code in 200..299
    }

    /** A fresh access token from the stored refresh token, when the last one ran out. */
    private suspend fun token(): String? = tokenLock.withLock {
        accessToken?.takeIf { SystemClock.elapsedRealtime() < accessExpiresAt }?.let { return it }
        val account = stored ?: return null
        val answer = send("POST", RealDebrid.TOKEN_URL, RealDebrid.tokenForm(account.clientId, account.clientSecret, account.refreshToken), null)
            ?: return null
        val fresh = answer.body?.takeIf { answer.ok }?.let(RealDebrid::parseToken)
        if (fresh == null) {
            // The viewer removed SCARY from their Real-Debrid account (or the credentials were revoked).
            if (answer.code in 400..499) sessionEnded()
            return null
        }
        if (fresh.refreshToken != account.refreshToken) {
            val updated = account.copy(refreshToken = fresh.refreshToken)
            if (secrets.write(SECRET_NAME, updated.encode())) stored = updated
        }
        accessToken = fresh.accessToken
        accessExpiresAt = SystemClock.elapsedRealtime() + (fresh.expiresInSeconds - 60) * 1000
        fresh.accessToken
    }

    private fun sessionEnded() {
        secrets.remove(SECRET_NAME)
        stored = null
        accessToken = null
        cachedFiles = null
        _state.value = State.Failed(Reason.SESSION_ENDED)
    }

    /** One API call with the account's token (refreshed once on a 401), or null when the network failed. */
    private suspend fun call(method: String, url: String, form: String? = null, auth: Boolean = true): Answer? {
        if (!auth) return send(method, url, form, null)
        val first = send(method, url, form, token() ?: return null) ?: return null
        if (first.code != HttpURLConnection.HTTP_UNAUTHORIZED) return first
        accessToken = null
        return send(method, url, form, token() ?: return null)
    }

    private suspend fun send(method: String, url: String, form: String?, bearer: String?): Answer? = requestLock.withLock {
        // Spaced out under Real-Debrid's limit; after a 429, quiet for a while instead of trying again at once.
        if (blocked()) return null
        val now = SystemClock.elapsedRealtime()
        if (now < blockedUntil) return null
        val gap = 60_000L / RealDebrid.MAX_REQUESTS_PER_MINUTE - (now - lastRequestAt)
        if (gap > 0) delay(gap)
        lastRequestAt = SystemClock.elapsedRealtime()
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/json")
                    bearer?.let { setRequestProperty("Authorization", "Bearer $it") }
                    if (form != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                        outputStream.use { it.write(form.toByteArray()) }
                    }
                }
                val code = connection.responseCode
                if (code == HTTP_TOO_MANY_REQUESTS) blockedUntil = SystemClock.elapsedRealtime() + BACKOFF_MS
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                Answer(code, stream?.let { readLimited(it) }, connection.getHeaderField("X-Total-Count")?.toIntOrNull())
            } catch (e: IOException) {
                // Only the kind of failure, never the URL (it can hold a code) or the answer.
                Log.w(TAG, "Real-Debrid request failed: ${e.javaClass.simpleName}")
                null
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun readLimited(input: InputStream): String? = input.use { stream ->
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > MAX_BODY_BYTES) return null
        }
        out.toString(Charsets.UTF_8.name())
    }

    private companion object {
        const val TAG = "RealDebrid"
        const val SECRET_NAME = "realdebrid_account"
        const val TIMEOUT_MS = 15_000
        const val MAX_BODY_BYTES = 8 * 1024 * 1024
        const val MAX_PAGES = 4
        const val CACHE_MS = 5 * 60_000L

        /** How long a list missing some torrent's files is kept before it is asked for again. */
        const val INCOMPLETE_CACHE_MS = 20_000L
        const val BACKOFF_MS = 2 * 60_000L
        const val HTTP_TOO_MANY_REQUESTS = 429

        /** How long a pull is watched before it is left to finish in the account. */
        const val PULL_WAIT_MS = 60_000L
        const val PULL_POLL_MS = 2_000L

        /** Between two deletes of "Delete all files": at most four a second, far under 250 requests a minute. */
        const val DELETE_PAUSE_MS = 300L

        /** A torrent Real-Debrid already holds is ready well within this, once its files are chosen. */
        const val CACHED_WAIT_MS = 12_000L

        // Real-Debrid's error codes, as its documentation lists them (read 20 Nov 2026).
        const val ERROR_TOO_MANY_ACTIVE = 21
        const val ERROR_TOO_BIG = 29
        const val ERROR_INVALID_TORRENT = 30
        const val ERROR_INFRINGING = 35
    }
}
