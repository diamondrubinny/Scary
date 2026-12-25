// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import io.github.diamondrubinny.scary.core.catalog.CatalogException
import io.github.diamondrubinny.scary.core.catalog.CatalogFiles
import io.github.diamondrubinny.scary.core.catalog.FilmFeed
import io.github.diamondrubinny.scary.core.sync.RefreshPolicy
import io.github.diamondrubinny.scary.core.sync.RefreshState
import io.github.diamondrubinny.scary.core.update.Updates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * SCARY's film feed (docs/CATALOG_REBUILD_PLAN.md, core FilmFeed): every film and every home row, built each day from
 * public data and published on the repository's "film-feed" release. The newest good copy is used: the one this TV
 * downloaded, or the one packed in the app when it was built, so there are films at the first start and without a
 * network. A copy downloaded while the app runs becomes the library at the next refresh of the home screen.
 *
 * The download is a plain GET of fixed addresses (the manifest, then the files it names that changed; without one,
 * feed.json), once a day (a failed try is repeated sooner): no query, no cookie, nothing about the viewer;
 * GitHub sees the TV's IP address, as when SCARY checks for an update. Every redirect is checked (HTTPS, GitHub's own
 * hosts only), the file is read up to a size limit, and it replaces the copy kept only when the whole of it passes
 * FilmFeed's rules and it is not older than that copy.
 *
 * Since the second generation of the files (docs/CATALOG_V2_PLAN.md) the small manifest is asked for first. It names
 * the SHA-256 and sizes of the catalog, of the people index and of the film series index: a file is downloaded only
 * when it is newer than what the TV has, and used only when its bytes are the ones the manifest names (core
 * CatalogFiles). When there is no manifest, or its files are off, the first generation's feed.json serves as before.
 */
class FeedRepository(private val context: Context) {
    private val mutex = Mutex()
    private var held: FilmFeed.Result? = null

    /**
     * A newer feed downloaded since the one in use was taken up. It waits here until the library asks for it at a
     * quiet moment ([takePending]): never in the middle of the pass that downloaded it.
     */
    @Volatile private var pending: FilmFeed.Result? = null

    /** How the last downloads went: a failed one is tried again sooner than the next day ([refresh]). */
    @Volatile private var retry = RefreshState()

    /** Whether the release answered the last time it was asked ([refreshNow] tells a failure from "nothing new" by it). */
    @Volatile private var lastServed = false

    /** How an update asked for by the viewer went. */
    enum class Outcome { NEW, SAME, FAILED }

    /** Asks the release now, whatever the day's own try did: Settings → "Film catalog". */
    suspend fun refreshNow(): Outcome {
        val fresh = refresh(force = true)
        return when {
            fresh != null -> Outcome.NEW
            lastServed -> Outcome.SAME
            else -> Outcome.FAILED
        }
    }

    /** The newest good feed this TV has, in use or waiting to be taken up; for telling the viewer what it holds. */
    suspend fun newest(): FilmFeed.Result? = pending ?: load()

    /**
     * Keeps the feed in use as it is, whatever is downloaded: for the UI tests, which compare the screen with the
     * library they read at their start, on an emulator that is online.
     */
    @Volatile var frozen = false

    /**
     * The newer feed that was downloaded, to become the library now; null when there is none. SCARY is a TV's home
     * screen and stays up for weeks, so waiting for the app's next start would leave the week's films unseen.
     */
    suspend fun takePending(): FilmFeed.Result? = mutex.withLock {
        if (frozen) return@withLock null
        pending?.also {
            held = it
            pending = null
        }
    }
    private val prefs by lazy { context.getSharedPreferences("film_feed", Context.MODE_PRIVATE) }
    private val file: File get() = File(context.filesDir, FILE_NAME)
    private val secondFile: File get() = File(context.filesDir, SECOND_FILE_NAME)
    private val peopleFile: File get() = File(context.filesDir, PEOPLE_FILE_NAME)
    private val seriesFile: File get() = File(context.filesDir, SERIES_FILE_NAME)

    /**
     * The people index (core People) as last downloaded and checked against its manifest; null until one arrived.
     * Its reader decides what in it is usable: this is the text, kept whole.
     */
    suspend fun peopleText(): String? = withContext(Dispatchers.IO) {
        try {
            peopleFile.takeIf(File::exists)?.readText()
        } catch (e: IOException) {
            null
        }
    }

    /** Which people index [peopleText] gives: the SHA-256 its manifest named; null until one arrived. */
    suspend fun peopleVersion(): String? = withContext(Dispatchers.IO) {
        prefs.getString(KEY_PEOPLE_HASH, null)?.takeIf { peopleFile.exists() }
    }

    /**
     * The film series index (core FilmSeries) as last downloaded and checked against its manifest; null until one
     * arrived. Its reader decides what in it is usable: this is the text, kept whole.
     */
    suspend fun seriesText(): String? = withContext(Dispatchers.IO) {
        try {
            seriesFile.takeIf(File::exists)?.readText()
        } catch (e: IOException) {
            null
        }
    }

    /** Which film series index [seriesText] gives: the SHA-256 its manifest named; null until one arrived. */
    suspend fun seriesVersion(): String? = withContext(Dispatchers.IO) {
        prefs.getString(KEY_SERIES_HASH, null)?.takeIf { seriesFile.exists() }
    }

    /** The newest good feed on this TV; null only when neither copy can be read (the app's own would have to be broken). */
    suspend fun load(): FilmFeed.Result? = mutex.withLock {
        held ?: withContext(Dispatchers.IO) {
            val second = read("second generation", { FilmFeed.parseV2(it) }) { secondFile.takeIf(File::exists)?.readText() }
            val downloaded = read("downloaded") { file.takeIf(File::exists)?.readText() }
            val packed = read("packed") { context.assets.open(ASSET_PATH).bufferedReader().use { it.readText() } }
            // A new app may carry a newer feed than the one an old download left behind. Of two of one day, the
            // second generation's stands first: it is the one that may hold more.
            listOfNotNull(second, downloaded, packed).maxByOrNull { it.generated }
        }.also { held = it }
    }

    private inline fun read(which: String, parse: (String) -> FilmFeed.Result = { FilmFeed.parse(it) }, text: () -> String?): FilmFeed.Result? = try {
        text()?.let(parse)?.also { feed ->
            if (feed.droppedFilms > 0 || feed.droppedRows > 0) Log.w(TAG, "The $which feed: ${feed.droppedFilms} films and ${feed.droppedRows} rows dropped")
        }
    } catch (e: CatalogException) {
        Log.w(TAG, "The $which feed is not usable: ${e.problems.take(2)}")
        null
    } catch (e: IOException) {
        // No downloaded copy yet is the usual case.
        null
    }

    /**
     * Downloads the feed when the last try was a day ago or more ([force]: now). Returns the feed now waiting to be
     * taken up when a newer good one arrived, null otherwise (nothing new, no network, a file that failed the rules).
     */
    suspend fun refresh(force: Boolean = false): FilmFeed.Result? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val last = prefs.getLong(KEY_TRIED, 0)
        if (!force) {
            // The feed was served within the last day: nothing to ask for yet.
            if (now - last in 0 until REFRESH_EVERY_MS) return@withContext null
            // A download that failed (often a TV that starts before its Wi-Fi) is tried again after a minute, then
            // two, up to half an hour, like the other online sources. Until 0.6.2 a failed try counted as the day's
            // try, and that day's films waited for the next one.
            if (!RefreshPolicy.due(true, retry, now)) return@withContext null
        }
        val current = load()
        val newest = listOfNotNull(current?.generated, pending?.generated).maxOrNull()
        val fetched = fetch(newest)
        retry = RefreshPolicy.after(retry, fetched.served, now)
        lastServed = fetched.served
        if (!fetched.served) return@withContext null
        // The day counts from a file that was served, whatever is in it: a broken feed is not fetched over and over.
        prefs.edit { putLong(KEY_TRIED, now) }
        val fresh = fetched.feed ?: return@withContext null
        val text = fetched.text ?: return@withContext null
        if (newest != null && fresh.generated <= newest) return@withContext null
        keep(text, if (fetched.second) secondFile else file)
        // Not in use yet: [load] keeps giving the feed the library was built from, so everything that reads it sees
        // the same films, until the library takes this one up ([takePending]).
        pending = fresh
        fresh
    }

    /**
     * What a try brought. [served]: the release answered with a file, so the day's try is done. [feed] and its [text]:
     * a feed that passed its rules, when one came; [second] when it is the second generation's catalog.
     */
    private class Fetched(val served: Boolean, val text: String? = null, val feed: FilmFeed.Result? = null, val second: Boolean = false)

    /**
     * The newest feed the release has. The manifest first: with one, the catalog is downloaded only when it is newer
     * than [newest] (the day of what this TV has), and used only when its bytes match the manifest; the people index
     * the same way, by its hash. Without a manifest (a release that has none yet, a network fault on that file) or
     * with files that do not match it (a manifest a moment ahead of its files), the first generation's feed.json.
     */
    private fun fetch(newest: String?): Fetched {
        val manifest = get(MANIFEST_URL, CatalogFiles.MAX_MANIFEST_CHARS * 3)
            ?.let { CatalogFiles.parseManifest(it.toString(Charsets.UTF_8)) }
        if (manifest != null) {
            manifest.people?.let(::fetchPeople)
            manifest.series?.let(::fetchSeries)
            if (newest != null && manifest.generated <= newest) return Fetched(served = true)
            val text = get(CATALOG_URL, manifest.catalog.size.toInt())?.let { CatalogFiles.unpack(manifest.catalog, it) }
            val feed = read("second generation", { FilmFeed.parseV2(it) }) { text }
            if (text != null && feed != null) return Fetched(served = true, text = text, feed = feed, second = true)
            Log.w(TAG, "The second generation's catalog did not match its manifest or its rules; the first is asked for")
        }
        val text = get(FEED_URL, MAX_BYTES)?.toString(Charsets.UTF_8) ?: return Fetched(served = false)
        return Fetched(served = true, text = text, feed = read("downloaded") { text })
    }

    /** The people index, when the manifest names another one than the TV has; kept only when its bytes match. */
    private fun fetchPeople(listed: CatalogFiles.Listed) {
        if (prefs.getString(KEY_PEOPLE_HASH, null) == listed.sha256 && peopleFile.exists()) return
        val text = get(PEOPLE_URL, listed.size.toInt())?.let { CatalogFiles.unpack(listed, it) } ?: return
        if (keep(text, peopleFile)) prefs.edit { putString(KEY_PEOPLE_HASH, listed.sha256) }
    }

    /** The film series index, the same way: asked for only when the manifest names another one than the TV has. */
    private fun fetchSeries(listed: CatalogFiles.Listed) {
        if (prefs.getString(KEY_SERIES_HASH, null) == listed.sha256 && seriesFile.exists()) return
        val text = get(SERIES_URL, listed.size.toInt())?.let { CatalogFiles.unpack(listed, it) } ?: return
        if (keep(text, seriesFile)) prefs.edit { putString(KEY_SERIES_HASH, listed.sha256) }
    }

    /** Written whole or not at all: a file cut short is never left where the next start would read it. */
    private fun keep(text: String, target: File): Boolean {
        val temp = File(context.filesDir, "${target.name}.tmp")
        return try {
            temp.writeText(text)
            if (!temp.renameTo(target)) throw IOException("rename failed")
            true
        } catch (e: IOException) {
            Log.w(TAG, "A downloaded file could not be kept: ${e.javaClass.simpleName}")
            temp.delete()
            false
        }
    }

    /** One file of the release, up to [maxBytes]; null when it is not served, is larger, or the network fails. */
    private fun get(url: String, maxBytes: Int): ByteArray? {
        var current = url
        repeat(MAX_REDIRECTS + 1) {
            if (!Updates.isAllowedUrl(current)) return null
            val connection = try {
                (URL(current).openConnection() as? HttpsURLConnection) ?: return null
            } catch (e: IOException) {
                return null
            }
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty("User-Agent", "SCARY-launcher")
                when (val code = connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> return connection.inputStream.use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            if (out.size() > maxBytes) return null
                        }
                        out.toByteArray()
                    }
                    in REDIRECTS -> {
                        val location = connection.getHeaderField("Location") ?: return null
                        current = URL(URL(current), location).toString()
                    }
                    else -> {
                        Log.i(TAG, "A feed file was not served: $code")
                        return null
                    }
                }
            } catch (e: IOException) {
                Log.i(TAG, "A feed file could not be downloaded: ${e.javaClass.simpleName}")
                return null
            } finally {
                connection.disconnect()
            }
        }
        return null
    }

    private companion object {
        const val TAG = "FeedRepository"
        const val ASSET_PATH = "feed.json"
        const val FILE_NAME = "feed.json"
        const val SECOND_FILE_NAME = "catalog-v2.json"
        const val PEOPLE_FILE_NAME = "people-v1.json"
        const val SERIES_FILE_NAME = "series-v1.json"
        const val RELEASE_URL = "https://github.com/${Updates.OFFICIAL_REPOSITORY}/releases/download/film-feed"
        const val FEED_URL = "$RELEASE_URL/feed.json"
        const val MANIFEST_URL = "$RELEASE_URL/${CatalogFiles.MANIFEST_NAME}"
        const val CATALOG_URL = "$RELEASE_URL/${CatalogFiles.CATALOG_NAME}"
        const val PEOPLE_URL = "$RELEASE_URL/${CatalogFiles.PEOPLE_NAME}"
        const val SERIES_URL = "$RELEASE_URL/${CatalogFiles.SERIES_NAME}"
        const val KEY_PEOPLE_HASH = "people_sha256"
        const val KEY_SERIES_HASH = "series_sha256"
        const val KEY_TRIED = "tried_at"
        const val REFRESH_EVERY_MS = 24 * 60 * 60_000L
        const val TIMEOUT_MS = 20_000
        const val MAX_REDIRECTS = 4

        /**
         * The first generation's feed.json, in bytes, against the parser's limit in characters: UTF-8 takes up to
         * three bytes for a Hebrew or Arabic letter, so a file over this in bytes is over the limit or close.
         */
        const val MAX_BYTES = FilmFeed.MAX_CHARS * 2
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
    }
}
