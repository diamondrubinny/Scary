// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.launch

import android.content.pm.PackageManager
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.net.Uri
import androidx.core.net.toUri
import android.provider.Settings
import android.util.Log
import io.github.diamondrubinny.scary.core.links.KnownPackages
import io.github.diamondrubinny.scary.core.links.Links
import io.github.diamondrubinny.scary.core.links.StreamingApps
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.data.InstalledAppsRepository
import io.github.diamondrubinny.scary.data.TvInput

sealed interface LaunchResult {
    data object Opened : LaunchResult
    data class OpenedStoreInstead(val appLabel: String) : LaunchResult
    /** The app is not installed and its own page was opened in a browser. */
    data class OpenedPageInstead(val appLabel: String) : LaunchResult
    /** The app is not installed and this TV has no browser for its page: the viewer is told the [address] to open elsewhere. */
    data class PageElsewhere(val appLabel: String, val address: String) : LaunchResult
    /** The app opened, but not on the movie: the viewer searches there for [movieTitle]. */
    data class OpenedAppOnly(val movieTitle: String, val appLabel: String = Launcher.WATCH_APP_LABEL) : LaunchResult
    data class Failed(val targetLabel: String) : LaunchResult
}

/** Every way the launcher leaves for another app. All failures are caught and reported, never thrown. */
class Launcher(
    private val context: Context,
    private val apps: InstalledAppsRepository,
) {

    fun launchApp(packageName: String, label: String): LaunchResult {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(packageName) ?: pm.getLaunchIntentForPackage(packageName)
        return if (intent != null && start(intent)) LaunchResult.Opened else LaunchResult.Failed(label)
    }

    /**
     * The film's page in SCARY Web. A series opens on the episode the viewer stopped at ([episodeId], Stremio's own id
     * for it) when that is known, else on its page, where its seasons and episodes are; when the app does not take
     * the episode's link, the series' page is tried before the app alone. Without SCARY Web on the TV the viewer is
     * led to its newest build ([offerWatchApp]), whatever other app is there.
     */
    fun openInWatchApp(movie: Movie, episodeId: String? = null): LaunchResult {
        val app = KnownPackages.SCARY_WEB
        if (!apps.isInstalled(app)) return offerWatchApp(WATCH_APP_LABEL)
        val links = when {
            !movie.isSeries -> listOf(Links.stremioMovie(movie.imdbId))
            episodeId != null && episodeId.startsWith(movie.imdbId + ":") ->
                listOfNotNull(runCatching { Links.stremioEpisode(episodeId) }.getOrNull(), Links.stremioSeries(movie.imdbId))
            else -> listOf(Links.stremioSeries(movie.imdbId))
        }
        for (link in links) {
            if (start(Intent(Intent.ACTION_VIEW, Links.forApp(link, app).toUri()).setPackage(app))) return LaunchResult.Opened
        }
        return when (launchApp(app, WATCH_APP_LABEL)) {
            LaunchResult.Opened -> LaunchResult.OpenedAppOnly(movie.title)
            else -> LaunchResult.Failed(WATCH_APP_LABEL)
        }
    }

    /**
     * One of the TV's own inputs: an HDMI input opens on its passthrough channel, the tuner on its channels, through the
     * TV's own Live TV app. When that app takes neither (some makers use their own), the input's app opens instead.
     */
    fun openInput(input: TvInput): LaunchResult {
        val uri = if (input.kind == TvInput.Kind.TUNER) {
            TvContract.buildChannelsUriForInput(input.id)
        } else {
            TvContract.buildChannelUriForPassthroughInput(input.id)
        }
        if (start(Intent(Intent.ACTION_VIEW, uri))) return LaunchResult.Opened
        return launchApp(input.packageName, input.label)
    }

    fun openTrailer(movie: Movie): LaunchResult {
        // The exact trailer when Cinemeta supplied one, otherwise a YouTube search.
        val link = movie.trailerYoutubeId?.let { runCatching { Links.youTubeVideo(it) }.getOrNull() }
            ?: Links.youTubeTrailerSearch(movie.title, movie.year)
        val uri = link.toUri()
        val viaApp = Intent(Intent.ACTION_VIEW, uri).setPackage(KnownPackages.YOUTUBE_TV)
        if (apps.isInstalled(KnownPackages.YOUTUBE_TV) && start(viaApp)) return LaunchResult.Opened
        return if (start(Intent(Intent.ACTION_VIEW, uri))) LaunchResult.Opened else LaunchResult.Failed(YOUTUBE_LABEL)
    }

    /**
     * Whether [searchIn] can hand [packageName] the movie's title: YouTube through its results page, other apps through
     * a search request (ACTION_SEARCH). Kept in step with [searchIn], so the button says "Search" only when it does.
     */
    fun canSearchIn(packageName: String): Boolean {
        if (packageName == KnownPackages.YOUTUBE_TV) {
            val results = Intent(Intent.ACTION_VIEW, Links.youTubeSearch("scary").toUri()).setPackage(packageName)
            if (resolves(results)) return true
        }
        return resolves(Intent(Intent.ACTION_SEARCH).setPackage(packageName))
    }

    /**
     * Looks for the movie in another app: its own search when it has one, YouTube's results page for YouTube, and
     * otherwise just opens the app and says what to search for. Only the title (and for YouTube the year) is passed.
     */
    fun searchIn(packageName: String, label: String, movie: Movie): LaunchResult {
        val query = StreamingApps.query(movie.title)
        if (packageName == KnownPackages.YOUTUBE_TV) {
            val results = Intent(Intent.ACTION_VIEW, Links.youTubeSearch(StreamingApps.youTubeQuery(movie.title, movie.year)).toUri())
                .setPackage(packageName)
            if (start(results)) return LaunchResult.Opened
        }
        val search = Intent(Intent.ACTION_SEARCH)
            .setPackage(packageName)
            .putExtra(SearchManager.QUERY, query)
        if (start(search)) return LaunchResult.Opened
        return when (launchApp(packageName, label)) {
            LaunchResult.Opened -> LaunchResult.OpenedAppOnly(query, label)
            else -> LaunchResult.Failed(label)
        }
    }

    /** Google TV's own search, which lists the apps on this TV that have the movie. */
    fun canSearchEverywhere(): Boolean = resolves(Intent(GLOBAL_SEARCH))

    fun searchEverywhere(movie: Movie, label: String): LaunchResult {
        val intent = Intent(GLOBAL_SEARCH).putExtra(SearchManager.QUERY, StreamingApps.query(movie.title))
        return if (start(intent)) LaunchResult.Opened else LaunchResult.Failed(label)
    }

    private fun resolves(intent: Intent): Boolean = try {
        // MATCH_DEFAULT_ONLY: startActivity with an implicit intent only reaches activities with CATEGORY_DEFAULT.
        context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).isNotEmpty()
    } catch (e: RuntimeException) {
        false
    }

    /**
     * Where to get SCARY Web when it is not on the TV: the newest build its repository published, which a browser
     * downloads. It is not in Google Play. A TV often has no browser: then the viewer is told the address, to open on
     * a phone or a computer. SCARY itself downloads and installs nothing here.
     */
    private fun offerWatchApp(label: String): LaunchResult {
        val file = Intent(Intent.ACTION_VIEW, Links.SCARY_WEB_APK.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        return if (hasBrowserFor(file) && start(file)) LaunchResult.OpenedPageInstead(label) else LaunchResult.PageElsewhere(label, Links.SCARY_WEB_APK.removePrefix("https://"))
    }

    fun openStoreFor(packageName: String, label: String): LaunchResult {
        if (packageName == KnownPackages.SCARY_WEB) return offerWatchApp(label)
        val market = Intent(Intent.ACTION_VIEW, Links.playStoreMarket(packageName).toUri())
        val web = Intent(Intent.ACTION_VIEW, Links.playStoreWeb(packageName).toUri())
        return if (start(market) || start(web)) LaunchResult.OpenedStoreInstead(label) else LaunchResult.Failed(label)
    }

    fun openAppInfo(packageName: String, label: String): LaunchResult {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        return if (start(intent)) LaunchResult.Opened else LaunchResult.Failed(label)
    }

    fun openSystemSettings(label: String): LaunchResult =
        if (start(Intent(Settings.ACTION_SETTINGS))) LaunchResult.Opened else LaunchResult.Failed(label)

    /**
     * Whether a real browser would take [page]. A TV without one still answers the link with a stand-in that opens
     * nothing (seen on the owner's TV, 28 Nov 2026: "opening its download page", and no page), so starting it proves nothing.
     */
    private fun hasBrowserFor(page: Intent): Boolean {
        val taker = context.packageManager.resolveActivity(page, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo ?: return false
        return !Links.isBrowserStub(taker.packageName)
    }

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        Log.i(TAG, "No activity for ${intent.action} ${intent.`package` ?: ""}")
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "Not allowed to start ${intent.action} ${intent.`package` ?: ""}")
        false
    }

    companion object {
        private const val TAG = "Launcher"
        /** The name of the app films are watched in, as its own launcher entry gives it. A name, so not translated. */
        const val WATCH_APP_LABEL = "SCARY Web"
        private const val GLOBAL_SEARCH = "android.search.action.GLOBAL_SEARCH"
        private const val YOUTUBE_LABEL = "YouTube"
    }
}
