// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary

import android.app.ActivityManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import io.github.diamondrubinny.scary.data.NetworkWatcher
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.StrictMode
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowRgb565
import coil3.request.crossfade
import io.github.diamondrubinny.scary.data.CatalogRepository
import io.github.diamondrubinny.scary.data.CinemetaRepository
import io.github.diamondrubinny.scary.data.InstalledAppsRepository
import io.github.diamondrubinny.scary.data.TvInputsRepository
import io.github.diamondrubinny.scary.data.SavedMoviesRepository
import io.github.diamondrubinny.scary.data.RegionDetector
import io.github.diamondrubinny.scary.data.SecretStore
import io.github.diamondrubinny.scary.data.TmdbRepository
import io.github.diamondrubinny.scary.data.TmdbAccountRepository
import io.github.diamondrubinny.scary.data.SettingsRepository
import io.github.diamondrubinny.scary.launch.Launcher
import io.github.diamondrubinny.scary.stability.CrashGuard
import io.github.diamondrubinny.scary.stability.HealthLog

class ScaryApplication : Application(), SingletonImageLoader.Factory {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
        HealthLog.startFreezeWatch(this)
        watchScreenOff()
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            // Debug builds only: report disk and network work on the main thread, and leaked resources, in logcat.
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build())
        }
    }

    /**
     * The screen going off ends a viewing: a movie handed to Stremio counts as watched up to then, not up to the next
     * day when SCARY is on screen again (SettingsRepository.endPendingWatch). Only while SCARY's process runs, which
     * for the home screen is nearly always; otherwise the time away is judged as before.
     */
    private fun watchScreenOff() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != Intent.ACTION_SCREEN_OFF) return
                val pending = goAsync()
                container.scope.launch {
                    try {
                        container.settingsRepository.endPendingWatch(System.currentTimeMillis())
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
        ContextCompat.registerReceiver(this, receiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    /**
     * One image loader for the whole app, tuned for TV boxes with little memory (a Mi Box S has 2 GB): a capped
     * memory cache, a disk cache so artwork shows offline, and half-size pixels (RGB_565) on low-memory devices.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val activityManager = getSystemService(ActivityManager::class.java)
        val lowMemory = activityManager == null || activityManager.isLowRamDevice || activityManager.memoryClass <= LOW_MEMORY_CLASS_MB
        return ImageLoader.Builder(this)
            // Registered explicitly rather than through ServiceLoader, so R8 shrinking can never drop it.
            .components { add(OkHttpNetworkFetcherFactory()) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(this, if (lowMemory) 0.12 else 0.2).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(DISK_CACHE_BYTES)
                    .build()
            }
            // Coil 3 ignores Cache-Control by default. Poster hosts send short lifetimes, and keeping images longer is
            // what makes the launcher work offline, so the cache-control module is deliberately not added.
            .allowRgb565(lowMemory)
            .crossfade(true)
            .build()
    }

    private companion object {
        const val LOW_MEMORY_CLASS_MB = 192
        const val DISK_CACHE_BYTES = 128L * 1024 * 1024
    }
}

/** Manual dependency wiring. Small enough that a DI framework would add more than it saves. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Work that outlives a screen, such as noting that the screen went off. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val networkWatcher = NetworkWatcher(appContext)

    /** Whether a VPN is on, and the TV's VPN apps, for the row in Settings. */
    val vpnWatcher = io.github.diamondrubinny.scary.data.VpnWatcher(appContext)

    private val secretStore = SecretStore(appContext)
    val tmdbRepository = TmdbRepository(appContext, secretStore)

    /** Asks TMDB (with the viewer's key) for the language of films whose origin is unclear (core Origin). */
    val cinemetaRepository = CinemetaRepository(appContext) { ids -> tmdbRepository.originalLanguages(ids) }

    /** The films and rows that update by themselves (docs/CATALOG_REBUILD_PLAN.md): packed in the app, then downloaded. */
    val feedRepository = io.github.diamondrubinny.scary.data.FeedRepository(appContext)
    val catalogRepository = CatalogRepository(appContext, cinemetaRepository, tmdbRepository, feedRepository)
    val appsRepository = InstalledAppsRepository(appContext)
    val tvInputsRepository = TvInputsRepository(appContext)

    /** The phone remote's server: off until the viewer turns it on. */
    val phoneRemote = io.github.diamondrubinny.scary.remote.PhoneRemoteServer(appContext)
    val settingsRepository = SettingsRepository(appContext)
    val savedMoviesRepository = SavedMoviesRepository(appContext)

    /** The AI service the viewer chose (Pollinations' free one by default), with their own keys if any. */
    val aiRepository = io.github.diamondrubinny.scary.data.AiRepository(secretStore, settingsRepository)

    /** The viewer's own TMDB account, only once they sign in. */
    val tmdbAccount = TmdbAccountRepository(appContext, secretStore, tmdbRepository, settingsRepository, savedMoviesRepository)

    /** The viewer's own Stremio account, only if they connect it (library sync; never add-ons or streams). */
    val stremio = io.github.diamondrubinny.scary.data.StremioRepository(appContext, secretStore, settingsRepository)
    /** The viewer's own Real-Debrid account, only once they connect it (the internal player). */
    val realDebrid = io.github.diamondrubinny.scary.data.RealDebridRepository(secretStore, java.io.File(appContext.cacheDir, "subtitles"))

    /** The viewer's TorBox account, a second one beside Real-Debrid (docs/TORBOX_PLAN.md). */
    val torBox = io.github.diamondrubinny.scary.data.TorBoxRepository(secretStore, java.io.File(appContext.cacheDir, "subtitles"))

    /** The viewer's own Torznab indexer, only in a build with the sources feature and once they set it. */
    val sources = io.github.diamondrubinny.scary.data.SourcesRepository(secretStore)

    /** Brother night: watching one film together on two TVs, through the relay (docs/BROTHER_NIGHT_PLAN.md). */
    val together = io.github.diamondrubinny.scary.data.TogetherRepository(appContext.getString(R.string.together_relay_url))

    /** SCARY's own WireGuard tunnel, only once the viewer gives a settings file from their VPN provider. */
    val vpn = io.github.diamondrubinny.scary.data.VpnRepository(appContext, secretStore).also { repository ->
        // With the kill switch on, nothing goes to Real-Debrid or the viewer's source while the tunnel is not up.
        realDebrid.blocked = { repository.blocked }
        torBox.blocked = { repository.blocked }
        sources.blocked = { repository.blocked }
        together.blocked = { repository.blocked }
        // In a build without the sources feature the phone cannot add one either.
        if (appContext.resources.getBoolean(R.bool.rd_sources_enabled)) {
            phoneRemote.sources = io.github.diamondrubinny.scary.remote.PhoneRemoteServer.Sources { address, key ->
                when (sources.save(address, key)) {
                    io.github.diamondrubinny.scary.data.SourcesRepository.SaveResult.SAVED -> "source_saved"
                    io.github.diamondrubinny.scary.data.SourcesRepository.SaveResult.BAD_ADDRESS -> "source_bad_address"
                    io.github.diamondrubinny.scary.data.SourcesRepository.SaveResult.BAD_KEY -> "source_bad_key"
                    io.github.diamondrubinny.scary.data.SourcesRepository.SaveResult.FULL -> "source_full"
                    io.github.diamondrubinny.scary.data.SourcesRepository.SaveResult.STORAGE -> "source_failed"
                }
            }
        }
        phoneRemote.vpnConfigs = io.github.diamondrubinny.scary.remote.PhoneRemoteServer.VpnConfigs { base64 ->
            val text = runCatching { String(android.util.Base64.decode(base64, android.util.Base64.DEFAULT), Charsets.UTF_8) }.getOrNull()
            when (text?.let { repository.install(it) }) {
                io.github.diamondrubinny.scary.data.VpnRepository.Install.OK -> "vpn_ok"
                io.github.diamondrubinny.scary.data.VpnRepository.Install.STORAGE -> "vpn_failed"
                io.github.diamondrubinny.scary.data.VpnRepository.Install.INVALID, null -> "vpn_invalid"
            }
        }
    }

    /** Subtitles found online by the film's name, for the internal player; kept in the same cache as the torrent's. */
    val subtitleRepository = io.github.diamondrubinny.scary.data.SubtitleRepository(
        io.github.diamondrubinny.scary.data.SubtitleCache(java.io.File(appContext.cacheDir, "subtitles")),
        cinemetaRepository,
    )

    /** The viewer's backup: made for the paired phone, and merged back from a file it sends. */
    val backups = io.github.diamondrubinny.scary.data.BackupRepository(
        settingsRepository, savedMoviesRepository, cinemetaRepository, catalogRepository, scope,
        appVersion = runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName }.getOrNull().orEmpty(),
    ).also { phoneRemote.backups = it }

    /** Where the viewer stopped in each of their files and the spots they marked, kept on this TV only. */
    val watchStore = io.github.diamondrubinny.scary.data.WatchStore(appContext)

    init {
        // The hand-picked library gave way to the film feed: once, every stored film id becomes the film's new one.
        catalogRepository.onLegacy = { legacy ->
            backups.legacyId = legacy::newId
            settingsRepository.migrateLegacyIds(legacy::newId)
            watchStore.migrateLegacyIds(legacy::newId)
        }
    }
    val launcher = Launcher(appContext, appsRepository)
    val regionDetector = RegionDetector(appContext)

    /** New versions from the official repository's stable release, official builds only. */
    val updateManager = io.github.diamondrubinny.scary.update.UpdateManager(appContext, settingsRepository, scope)
}
