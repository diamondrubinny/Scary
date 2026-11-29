// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.links

import java.net.URLEncoder

/** Known package names. Verify against the installed app on the device (see docs/XIAOMI_SETUP.md). */
object KnownPackages {
    const val STREMIO = "com.stremio.one"

    /**
     * SCARY Web, the owner's own app for watching (github.com/diamondrubinny/stremio-scary; its package name as its
     * build file gives it). "Watch in SCARY Web" opens it, and nothing else: by the owner's decision (29 Nov 2026)
     * Stremio is no longer opened in its place, also where it is on the TV and SCARY Web is not.
     */
    const val SCARY_WEB = "io.github.diamondrubinny.scary.web"
    const val PLAY_STORE = "com.android.vending"
    const val YOUTUBE_TV = "com.google.android.youtube.tv"

    /** Order of the pinned tiles at the start of the apps row. */
    val PINNED = listOf(SCARY_WEB, STREMIO, PLAY_STORE, YOUTUBE_TV)
}

object Links {
    /**
     * Where SCARY Web is to be had when it is not on the TV: the newest build its repository published, as a file
     * (by the owner's decision, 29 Nov 2026). The address never changes; GitHub answers it with the latest release's
     * APK. A fixed address of this project's owner; nothing is added to it.
     */
    const val SCARY_WEB_APK = "https://github.com/diamondrubinny/stremio-scary/releases/latest/download/scary-web.apk"

    private val imdbPattern = Regex("^tt\\d{7,8}$")
    private val packagePattern = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

    /**
     * A movie's detail page, as Stremio's own link to it. SCARY Web takes the same path under its own scheme
     * ([forApp]); callers fall back to opening the app.
     */
    fun stremioMovie(imdbId: String): String {
        require(imdbPattern.matches(imdbId)) { "invalid IMDb id" }
        return "stremio:///detail/movie/$imdbId/$imdbId"
    }

    /** A series' page in Stremio, where its seasons and episodes are listed. Like [stremioMovie], to verify on the device. */
    fun stremioSeries(imdbId: String): String {
        require(imdbPattern.matches(imdbId)) { "invalid IMDb id" }
        return "stremio:///detail/series/$imdbId"
    }

    private val episodePattern = Regex("^(tt\\d{7,8}):\\d{1,2}:\\d{1,3}$")

    /**
     * An episode's page in Stremio ("tt0944947:1:2": season 1, episode 2), where its sources are listed. The video id
     * is Stremio's own form for episodes; like the other links it is not documented and must be verified on the device.
     */
    fun stremioEpisode(videoId: String): String {
        val match = episodePattern.matchEntire(videoId) ?: throw IllegalArgumentException("invalid episode id")
        return "stremio:///detail/series/${match.groupValues[1]}/$videoId"
    }

    /**
     * Whether [packageName] only stands in for a browser: Android TV ships "framework package stubs" that take a web
     * link and show nothing but a short "no app can do this" note. Opening a page with one opens nothing.
     */
    fun isBrowserStub(packageName: String): Boolean = packageName.endsWith(".frameworkpackagestubs")

    /** The scheme of SCARY Web: its links are Stremio's own paths under a scheme of its own. */
    const val SCARY_WEB_SCHEME = "scaryweb"

    /**
     * [link] (one of the "stremio:" links above) as the app [packageName] takes it: SCARY Web answers to its own
     * scheme, so that it never claims Stremio's links when both are on the TV; the path is the same.
     */
    fun forApp(link: String, packageName: String): String =
        if (packageName == KnownPackages.SCARY_WEB && link.startsWith("stremio:")) SCARY_WEB_SCHEME + link.removePrefix("stremio") else link

    fun playStoreMarket(packageName: String): String {
        require(packagePattern.matches(packageName)) { "invalid package name" }
        return "market://details?id=$packageName"
    }

    fun playStoreWeb(packageName: String): String {
        require(packagePattern.matches(packageName)) { "invalid package name" }
        return "https://play.google.com/store/apps/details?id=$packageName"
    }

    private val youtubePattern = Regex("^[A-Za-z0-9_-]{11}$")

    /** A movie's IMDb page, for "open on your phone" (a QR code on the movie page). */
    fun imdbTitle(imdbId: String): String {
        require(imdbPattern.matches(imdbId)) { "invalid IMDb id" }
        return "https://www.imdb.com/title/$imdbId/"
    }

    fun youTubeVideo(videoId: String): String {
        require(youtubePattern.matches(videoId)) { "invalid YouTube id" }
        return "https://www.youtube.com/watch?v=$videoId"
    }

    fun youTubeTrailerSearch(title: String, year: Int): String = youTubeSearch("$title $year trailer")

    fun youTubeSearch(query: String): String = "https://www.youtube.com/results?search_query=" + urlEncode(query)

    /**
     * Form encoding (spaces as +) that works on every Android version: URLEncoder.encode(String, Charset) only exists
     * from Android 13 and crashed SCARY on older TVs, so the charset is named instead.
     */
    fun urlEncode(text: String): String = URLEncoder.encode(text, "UTF-8")
}
