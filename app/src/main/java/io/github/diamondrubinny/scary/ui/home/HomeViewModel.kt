// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.home

import io.github.diamondrubinny.scary.core.catalog.FeedCatalog
import io.github.diamondrubinny.scary.core.player.Episodes
import android.os.SystemClock
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.diamondrubinny.scary.AppContainer
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.ai.AiAssistant
import io.github.diamondrubinny.scary.ai.AiChip
import io.github.diamondrubinny.scary.ai.AiContext
import io.github.diamondrubinny.scary.core.ai.AiProvider
import io.github.diamondrubinny.scary.core.apps.AppOrdering
import io.github.diamondrubinny.scary.core.catalog.AutoWatched
import io.github.diamondrubinny.scary.core.catalog.BucketList
import io.github.diamondrubinny.scary.core.catalog.BucketReturn
import io.github.diamondrubinny.scary.core.catalog.CatalogException
import io.github.diamondrubinny.scary.core.catalog.Categories
import io.github.diamondrubinny.scary.core.tmdb.TmdbCategory
import io.github.diamondrubinny.scary.core.catalog.Decades
import io.github.diamondrubinny.scary.core.catalog.FamilyNight
import io.github.diamondrubinny.scary.core.catalog.FearStats
import io.github.diamondrubinny.scary.core.catalog.Mood
import io.github.diamondrubinny.scary.core.catalog.NightPick
import io.github.diamondrubinny.scary.core.catalog.PendingWatch
import io.github.diamondrubinny.scary.core.catalog.HomeRowChoices
import io.github.diamondrubinny.scary.core.catalog.OriginFilter
import io.github.diamondrubinny.scary.core.catalog.CatalogBrowse
import io.github.diamondrubinny.scary.core.catalog.FilmSeriesBrowse
import io.github.diamondrubinny.scary.core.catalog.PeopleBrowse
import io.github.diamondrubinny.scary.core.catalog.Personalize
import io.github.diamondrubinny.scary.core.catalog.Recommender
import io.github.diamondrubinny.scary.core.catalog.Reminders
import io.github.diamondrubinny.scary.core.catalog.Search
import io.github.diamondrubinny.scary.core.catalog.SearchFilter
import io.github.diamondrubinny.scary.core.catalog.Season
import io.github.diamondrubinny.scary.core.catalog.Similar
import io.github.diamondrubinny.scary.core.catalog.TimeBudget
import io.github.diamondrubinny.scary.core.catalog.TimePlan
import io.github.diamondrubinny.scary.core.cinemeta.Cinemeta
import io.github.diamondrubinny.scary.core.cinemeta.CinemetaMeta
import io.github.diamondrubinny.scary.core.links.KnownPackages
import io.github.diamondrubinny.scary.core.links.ResolvedCountry
import io.github.diamondrubinny.scary.core.links.StreamingApps
import io.github.diamondrubinny.scary.core.model.Catalog
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.MediaKind
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.core.profiles.Profiles
import io.github.diamondrubinny.scary.core.realdebrid.FileMatch
import io.github.diamondrubinny.scary.core.realdebrid.Magnets
import io.github.diamondrubinny.scary.core.realdebrid.RealDebrid
import io.github.diamondrubinny.scary.core.security.ParentalGate
import io.github.diamondrubinny.scary.core.security.PinHasher
import io.github.diamondrubinny.scary.core.security.PinLockout
import io.github.diamondrubinny.scary.core.tmdb.RegionOffers
import io.github.diamondrubinny.scary.core.tmdb.WatchProvider
import io.github.diamondrubinny.scary.data.AiRepository
import io.github.diamondrubinny.scary.data.BackupRepository
import io.github.diamondrubinny.scary.data.CatalogRepository
import io.github.diamondrubinny.scary.data.CinemetaRepository
import io.github.diamondrubinny.scary.data.InstalledApp
import io.github.diamondrubinny.scary.data.InstalledAppsRepository
import io.github.diamondrubinny.scary.data.LauncherPrefs
import io.github.diamondrubinny.scary.data.OnlinePage
import io.github.diamondrubinny.scary.data.Rating
import io.github.diamondrubinny.scary.data.RealDebridRepository
import io.github.diamondrubinny.scary.data.StremioRepository
import io.github.diamondrubinny.scary.data.SubtitleRepository
import io.github.diamondrubinny.scary.core.stremio.StremioItem
import io.github.diamondrubinny.scary.core.stremio.ContinueDismissals
import io.github.diamondrubinny.scary.core.stremio.Stremio
import io.github.diamondrubinny.scary.data.WatchStore
import io.github.diamondrubinny.scary.core.player.WatchHistory
import io.github.diamondrubinny.scary.core.player.LanguagePrefs
import io.github.diamondrubinny.scary.core.player.WatchEntry
import io.github.diamondrubinny.scary.data.RegionDetector
import io.github.diamondrubinny.scary.data.SavedMoviesRepository
import io.github.diamondrubinny.scary.data.SettingsRepository
import io.github.diamondrubinny.scary.data.TmdbAccountRepository
import io.github.diamondrubinny.scary.data.TmdbKeyResult
import io.github.diamondrubinny.scary.data.TmdbRepository
import io.github.diamondrubinny.scary.data.TvInput
import io.github.diamondrubinny.scary.data.TvInputsRepository
import io.github.diamondrubinny.scary.launch.LaunchResult
import io.github.diamondrubinny.scary.launch.Launcher
import io.github.diamondrubinny.scary.remote.PhoneRemoteServer
import java.io.IOException
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class HomeViewModel(
    private val catalogRepository: CatalogRepository,
    private val appsRepository: InstalledAppsRepository,
    private val settings: SettingsRepository,
    private val launcher: Launcher,
    private val tmdb: TmdbRepository,
    private val savedMovies: SavedMoviesRepository,
    private val cinemeta: CinemetaRepository,
    private val regionDetector: RegionDetector,
    private val tvInputs: TvInputsRepository,
    /** Signals that the TV's network is back, to fetch online rows that failed or are old. */
    private val networkBack: Flow<Unit> = emptyFlow(),
    /** The viewer's TMDB account, when they sign in; null in tests that do not need it. */
    private val tmdbAccount: TmdbAccountRepository? = null,
    /** AI services (Pollinations' free one by default, or the viewer's own keys); null in tests that do not need it. */
    private val aiRepository: AiRepository? = null,
    /** The viewer's own Real-Debrid account, for the internal player; null in tests that do not need it. */
    private val realDebrid: RealDebridRepository? = null,
    private val watchStore: WatchStore? = null,
    /** The viewer's own Stremio account, when they connect it; null in tests that do not need it. */
    private val stremio: StremioRepository? = null,
    /** Subtitles found online by the film's name, for the internal player; null in tests that do not need it. */
    private val subtitleRepository: SubtitleRepository? = null,
    /** The viewer's backup, made and restored from the phone remote; null in tests that do not need it. */
    private val backups: BackupRepository? = null,
    private val today: () -> LocalDate = LocalDate::now,
    /** The viewer's own indexer (the sources feature); null in tests that do not need it. */
    private val sources: io.github.diamondrubinny.scary.data.SourcesRepository? = null,
    /** Whether a VPN is on, and the TV's VPN apps; null in tests that do not need it. */
    private val vpn: io.github.diamondrubinny.scary.data.VpnWatcher? = null,
    /** SCARY's own WireGuard tunnel; null in tests that do not need it. */
    private val tunnel: io.github.diamondrubinny.scary.data.VpnRepository? = null,
    /** The viewer's TorBox account, a second one beside Real-Debrid; null in tests that do not need it. */
    private val torBox: io.github.diamondrubinny.scary.data.TorBoxRepository? = null,
    /** Brother night's room (docs/BROTHER_NIGHT_PLAN.md); null in tests that do not need it. */
    val together: io.github.diamondrubinny.scary.data.TogetherRepository? = null,
) : ViewModel() {

    private sealed interface CatalogState {
        data object Loading : CatalogState
        data object Error : CatalogState
        data class Ready(val catalog: Catalog) : CatalogState
    }

    private val catalog = MutableStateFlow<CatalogState>(CatalogState.Loading)
    private val installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())

    /** The TV's own inputs (HDMI, antenna), refreshed with the apps; none on streaming boxes. */
    private val inputs = MutableStateFlow<List<TvInput>>(emptyList())

    /** "How much time do you have?": the chosen budget, or null. */
    private val timeBudget = MutableStateFlow<TimeBudget?>(null)
    private val heroId = MutableStateFlow<String?>(null)
    private val mood = MutableStateFlow<Mood?>(null)
    private val decade = MutableStateFlow<Int?>(null)

    /** The home screen's tab: films or series. */
    private val tab = MutableStateFlow(MediaKind.MOVIE)

    /** Picking films for the bucket list from the home rows. */
    private val picking = MutableStateFlow(false)

    /** The home screen's choices that rebuild its rows. */
    private data class HomeChoices(val mood: Mood?, val decade: Int?, val budget: TimeBudget?, val tab: MediaKind, val picking: Boolean)

    /** Pages of endless online rows loaded while scrolling, by row id. In memory only; gone when SCARY restarts. */
    private val extraPages = MutableStateFlow<Map<String, List<CinemetaMeta>>>(emptyMap())
    private val language = MutableStateFlow(Language.HE)

    /** The UI language; online text (TMDB) is fetched in it. */
    fun setLanguage(value: Language) {
        language.value = value
    }
    private val sessionUnlocked = MutableStateFlow(false)
    private var unlockedAtMillis = 0L
    private var unlockExpiry: Job? = null
    private var latestPrefs: LauncherPrefs? = null
    private val _pinDialog = MutableStateFlow<PinDialogState?>(null)
    val pinDialog: StateFlow<PinDialogState?> = _pinDialog.asStateFlow()

    private val backStack = MutableStateFlow<List<Screen>>(listOf(Screen.Home))
    private val _message = MutableStateFlow<UserMessage?>(null)
    private val _homeResets = MutableStateFlow(0)

    /** Key of the last focused home card, used to restore focus when returning from another screen. */
    var lastFocusedKey: String? = null
        private set

    private val _scrollToRow = MutableStateFlow<String?>(null)

    /** A home row to bring into view, then focus [lastFocusedKey] in it. Set only by debug intents. */
    val scrollToRow: StateFlow<String?> = _scrollToRow.asStateFlow()

    /** Debug builds only (via MainActivity): shows [rowKey] with the card [focusKey] focused, for screenshots. */
    fun debugShowRow(rowKey: String, focusKey: String?) {
        lastFocusedKey = focusKey
        _scrollToRow.value = rowKey
    }

    fun onScrolledToRow() {
        _scrollToRow.value = null
    }

    val message: StateFlow<UserMessage?> = _message.asStateFlow()
    val homeResets: StateFlow<Int> = _homeResets.asStateFlow()

    val screen: StateFlow<Screen> = backStack
        .map { it.last() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Screen.Home)

    /**
     * The catalog as shown: online pages loaded while scrolling merged in, filtered for family night. Rebuilt only when
     * one of those changes, and off the main thread: with endless rows it can hold thousands of movies.
     */
    private val shownCatalog: StateFlow<CatalogState> = combine(
        catalog,
        extraPages,
        settings.prefs.map { it.onlineEnabled to it.familyNight }.distinctUntilChanged(),
    ) { state, extras, (online, family) ->
        // The id lookup is built here, off the main thread, not at the first movie page or card that asks.
        if (state is CatalogState.Ready) CatalogState.Ready(shown(state.catalog, extras, online, family).also { it.movie("") }) else state
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, CatalogState.Loading)

    /** The internal player's watch history (resume spots and bookmarks), kept on this TV only. */
    val watchHistory: StateFlow<List<WatchEntry>> = watchStore?.entries ?: MutableStateFlow(emptyList())

    /** The languages the internal player chooses by itself (English unless the viewer changes them). */
    val playerLanguages: StateFlow<LanguagePrefs> = watchStore?.languages ?: MutableStateFlow(LanguagePrefs())

    fun setPlayerLanguages(prefs: LanguagePrefs) {
        watchStore?.setLanguages(prefs)
    }

    /** Whether the player may look for subtitles online by the film's name (see WatchStore.onlineSubtitles). */
    val playerOnlineSubtitles: StateFlow<Boolean> = watchStore?.onlineSubtitles ?: MutableStateFlow(true)

    fun setPlayerOnlineSubtitles(on: Boolean) {
        watchStore?.setOnlineSubtitles(on)
    }

    /** The viewer's Stremio library as last read (empty when not connected). */
    val stremioLibrary: StateFlow<List<StremioItem>> = stremio?.library ?: MutableStateFlow(emptyList())

    /** Everything on the home screen except the hero; moving between cards does not rebuild it. */
    private val homeBase: Flow<HomeUiState> = combine(
        shownCatalog,
        // The Stremio items shown on the home screen: without those the viewer took out of its continue row.
        combine(installedApps, inputs, watchHistory, stremioLibrary, watchStore?.stremioDismissed ?: MutableStateFlow(emptyMap())) { a, i, w, st, gone ->
            HomeSources(a, i, w, ContinueDismissals.visible(st, gone))
        },
        combine(mood, decade, timeBudget, tab, picking) { m, d, t, k, p -> HomeChoices(m, d, t, k, p) },
        settings.prefs,
        sessionUnlocked,
    ) { catalogState, (apps, tvInputList, history, stremioItems), choices, prefs, unlocked ->
        val tiles = appTiles(apps, prefs, tvInputList)
        val drawer = drawerApps(apps, prefs)
        when (catalogState) {
            CatalogState.Loading -> HomeUiState(loading = true, effectsEnabled = prefs.effectsEnabled)
            CatalogState.Error -> HomeUiState(
                loading = false,
                catalogError = true,
                rows = listOf(HomeRow.Apps(tiles)),
                effectsEnabled = prefs.effectsEnabled,
                drawer = drawer,
                nightMaxFear = prefs.nightMaxFear,
            )
            is CatalogState.Ready -> buildState(catalogState.catalog, tiles, drawer, choices, prefs, unlocked, history, stremioItems)
        }.copy(
            parentalEnabled = prefs.parentalEnabled,
            lockFromFear = prefs.lockFromFear,
            sessionUnlocked = unlocked,
            soundsEnabled = prefs.soundsEnabled,
            onlineEnabled = prefs.onlineEnabled,
            myListIds = prefs.myListIds.toSet(),
            familyNight = prefs.familyNight,
            seasonalRows = prefs.seasonalRows,
            watchedIds = prefs.watchedIds.toSet(),
            autoWatched = prefs.autoWatched,
            hideWatched = prefs.hideWatched,
            hideOrigins = prefs.hideOrigins,
            hiddenRows = prefs.hiddenRows,
            remindedIds = prefs.reminders.mapTo(HashSet()) { it.id },
            trailerAutoplay = prefs.trailerAutoplay,
            trailerSound = prefs.trailerSound,
            trailerIntroSeen = prefs.trailerIntroSeen,
            lovedIds = prefs.lovedIds.toSet(),
            dislikedIds = prefs.dislikedIds.toSet(),
            profiles = prefs.profiles,
            activeProfileId = prefs.activeProfileId,
            // On until SleepTimerReceiver has paused playback and cleared it (or a restart of the TV dropped the alarm).
            sleepAtMillis = prefs.sleepAtMillis,
            tab = choices.tab,
            picking = choices.picking,
            bucketIds = prefs.bucketIds,
            recentCount = prefs.recentIds.size,
            autoUpdateCheck = prefs.autoUpdateCheck,
            aiEnabled = prefs.aiEnabled && aiRepository != null,
            aiProvider = prefs.aiProvider,
            aiModels = prefs.aiModels,
            aiCustomUrl = prefs.aiCustomUrl,
            aiShareTaste = prefs.aiShareTaste,
            aiHomeRow = prefs.aiHomeRow,
            lastDebrid = io.github.diamondrubinny.scary.data.DebridAccounts.Service.entries.firstOrNull { it.name == prefs.lastDebrid },
        )
    }.flowOn(Dispatchers.Default)

    /** The home screen: the base above, with the focused card's movie as the hero (tonight's pick otherwise). */
    /** The directors and the actors a row of the home screen shows. */
    private data class HomePeople(val directors: List<PeopleBrowse.Entry>, val actors: List<PeopleBrowse.Entry>)

    /**
     * The people rows (docs/PEOPLE_PLAN.md): from the people index, counted over the films this viewer may see, so
     * family night and films turned away change who is shown. Null until there is an index; worked out again when the
     * films on screen change, and the rows only change when the people do.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val homePeople: Flow<HomePeople?> = flow<HomePeople?> {
        emit(null)
        emitAll(
            combine(shownCatalog, settings.prefs.map { it.dislikedIds }.distinctUntilChanged(), language) { catalogState, disliked, spoken ->
                Triple((catalogState as? CatalogState.Ready)?.catalog, disliked, spoken)
            }.mapLatest { (shown, disliked, spoken) ->
                if (shown == null) return@mapLatest null
                val index = catalogRepository.people() ?: return@mapLatest null
                withContext(Dispatchers.Default) {
                    val film = filmFinder(shown, disliked.toHashSet())
                    val visible = { id: String -> film(id) != null }
                    HomePeople(
                        PeopleBrowse.entries(index, PeopleBrowse.Role.DIRECTOR, spoken, visible, PeopleBrowse.Sort.MOST_FILMS).take(PeopleBrowse.HOME_ROW),
                        PeopleBrowse.entries(index, PeopleBrowse.Role.ACTOR, spoken, visible, PeopleBrowse.Sort.MOST_FILMS).take(PeopleBrowse.HOME_ROW),
                    )
                }
            },
        )
    }.distinctUntilChanged()

    /**
     * The home screen's rows with the people rows among them: the directors after the second row of films, the actors
     * three rows further down (at the end, on a home screen with fewer rows). Films only, not while picking films for
     * the bucket list, and not a row of two or three names, which would say more about the index than about horror.
     */
    private fun withPeopleRows(state: HomeUiState, people: HomePeople?): HomeUiState {
        if (people == null || state.loading || state.catalogError || state.picking || state.tab != MediaKind.MOVIE) return state
        val directors = people.directors.takeIf { it.size >= MIN_PEOPLE_ROW && HomeRowChoices.DIRECTORS !in state.hiddenRows }
        val actors = people.actors.takeIf { it.size >= MIN_PEOPLE_ROW && HomeRowChoices.ACTORS !in state.hiddenRows }
        if (directors == null && actors == null) return state
        val rows = ArrayList<HomeRow>(state.rows.size + 2)
        var collections = 0
        for (row in state.rows) {
            rows += row
            if (row !is HomeRow.Collection) continue
            collections++
            if (collections == DIRECTORS_AFTER_ROW && directors != null) rows += HomeRow.People(PeopleBrowse.Role.DIRECTOR, directors)
            if (collections == ACTORS_AFTER_ROW && actors != null) rows += HomeRow.People(PeopleBrowse.Role.ACTOR, actors)
        }
        if (collections < DIRECTORS_AFTER_ROW && directors != null) rows += HomeRow.People(PeopleBrowse.Role.DIRECTOR, directors)
        if (collections < ACTORS_AFTER_ROW && actors != null) rows += HomeRow.People(PeopleBrowse.Role.ACTOR, actors)
        return state.copy(rows = rows)
    }

    val uiState: StateFlow<HomeUiState> = combine(combine(homeBase, homePeople) { base, people -> withPeopleRows(base, people) }, heroId) { base, hero ->
        val focused = hero?.let { id -> (shownCatalog.value as? CatalogState.Ready)?.catalog?.movie(id) }
        if (focused == null || base.loading) base else base.copy(hero = focused)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState())

    private var appsJob: Job? = null
    private var nextMessageId = 0L

    /** "Look again": SCARY is back on screen. Online data that is missing or old is then fetched. */
    private val refreshRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /**
     * When to check online data again: back on screen, network back, and every [REFRESH_CHECK_MS] while SCARY stays
     * in front for hours. A check fetches only what is missing, old (a day) or due for a retry ([RefreshPolicy]).
     */
    private val refreshSignals: Flow<Unit> = merge(
        refreshRequests,
        networkBack,
        flow {
            while (true) {
                delay(REFRESH_CHECK_MS)
                emit(Unit)
            }
        },
    )

    private fun loadCatalog() {
        viewModelScope.launch {
            // Only the TMDB key and the films kept from online rows are needed before the catalog; the accounts (each an
            // encrypted read from the Keystore, slow on some TVs) load alongside instead of holding the rows back.
            // Where a start's seconds go, for Diagnostics (HealthLog.mark): this is where SCARY's own loading begins.
            io.github.diamondrubinny.scary.stability.HealthLog.mark(io.github.diamondrubinny.scary.stability.HealthLog.MARK_APP)
            // Before any row is built: whether Arab and Indian films stay hidden (the viewer's choice in Settings).
            OriginFilter.enabled = settings.prefs.first().hideOrigins
            io.github.diamondrubinny.scary.stability.HealthLog.mark(io.github.diamondrubinny.scary.stability.HealthLog.MARK_SETTINGS)
            tmdb.load()
            savedMovies.load()
            io.github.diamondrubinny.scary.stability.HealthLog.mark(io.github.diamondrubinny.scary.stability.HealthLog.MARK_KEYS)
            launch {
                tmdbAccount?.load()
                watchTmdbAccount()
            }
            launch { realDebrid?.load() }
            launch { torBox?.load() }
            // A TorBox account connected just now: its files join the list without the viewer asking again.
            launch {
                var waiting = false
                torBox?.state?.collect { now ->
                    if (waiting && now is RealDebridRepository.State.SignedIn) {
                        _rdMatches.value = null
                        loadRealDebridFiles(force = true)
                    }
                    waiting = now is RealDebridRepository.State.Waiting
                }
            }
            launch { sources?.load() }
            launch { tunnel?.load() }
            launch {
                stremio?.load()
                watchStremio()
            }
            val online = settings.prefs.map { it.onlineEnabled }.distinctUntilChanged()
            // The full index comes in the background, after the library is on screen.
            launch {
                indexMovies.value = catalogRepository.loadIndex()
                // A newer feed taken up while the app runs brings its films too.
                catalogRepository.films.collect { films -> if (films.isNotEmpty()) indexMovies.value = films }
            }
            val index = indexMovies.combine(enrichedIndex) { films, enriched -> films to enriched }
            catalogRepository.catalog(online, tmdb.keyMask.map { it != null }, language, refreshSignals)
                .combine(savedMovies.items) { catalog, saved -> catalog to saved }
                .combine(online) { (catalog, saved), isOnline -> withSaved(catalog, saved, isOnline) to isOnline }
                .combine(index) { (catalog, isOnline), (films, enriched) -> withIndex(catalog, films, enriched, isOnline) }
                // Thousands of films are merged per update: off the main thread.
                .flowOn(Dispatchers.Default)
                .catch { e ->
                    when (e) {
                        is CatalogException -> Log.e(TAG, "Bundled catalog is invalid: ${e.problems.take(5)}")
                        is IOException -> Log.e(TAG, "Bundled catalog could not be read", e)
                        else -> throw e
                    }
                    catalog.value = CatalogState.Error
                }
                .collect {
                    io.github.diamondrubinny.scary.stability.HealthLog.mark(io.github.diamondrubinny.scary.stability.HealthLog.MARK_ROWS)
                    catalog.value = CatalogState.Ready(it)
                }
        }
    }

    /**
     * Adds movies the viewer kept from online rows or web search, so My list and Recently opened keep them after
     * they leave the popular rows. With online data off their image URLs are dropped, so nothing loads from the web.
     */
    private fun withSaved(catalog: Catalog, saved: List<CinemetaMeta>, online: Boolean): Catalog {
        if (saved.isEmpty()) return catalog
        val known = catalog.movies.mapTo(HashSet()) { it.imdbId }
        val extra = saved.asSequence()
            .filter { it.imdbId !in known }
            .mapNotNull(Cinemeta::toMovie)
            .map { if (online) it else it.copy(posterUrl = null, backgroundUrl = null, logoUrl = null) }
            .toList()
        return if (extra.isEmpty()) catalog else catalog.copy(movies = catalog.movies + extra)
    }

    /** The full horror index (core HorrorIndex): empty until read, and if it cannot be. */
    private val indexMovies = MutableStateFlow<List<Movie>>(emptyList())

    /** Index films opened once, filled in from Cinemeta (synopsis, length, cast, trailers), by movie id. */
    private val enrichedIndex = MutableStateFlow<Map<String, Movie>>(emptyMap())

    /**
     * Adds the full index after everything else: search finds thousands of films, offline too, and a decade, "More like
     * this" and Ask SCARY choose from all of them. With online data on, each shows Cinemeta's poster for its IMDb id;
     * off, nothing loads from the web. Films already shown (library, online rows, saved) are not added twice.
     */
    private fun withIndex(catalog: Catalog, films: List<Movie>, enriched: Map<String, Movie>, online: Boolean): Catalog {
        if (films.isEmpty()) return catalog
        val known = catalog.movies.mapTo(HashSet()) { it.imdbId }
        val extra = films.asSequence()
            .filter { it.imdbId !in known }
            .map { enriched[it.id] ?: it }
            .map {
                if (online) it.copy(posterUrl = it.posterUrl ?: Cinemeta.posterUrl(it.imdbId)) else it.copy(posterUrl = null, backgroundUrl = null, logoUrl = null)
            }
            .toList()
        // The library's subgenre rows go on with index films of that subgenre (slashers, zombies…), best known first.
        val collections = catalog.collections.map { collection ->
            val subgenre = Categories.subgenreOfRow(collection.id) ?: return@map collection
            val have = collection.movieIds.toHashSet()
            val more = extra.asSequence().filter { subgenre in it.subgenres && it.id !in have }.take(INDEX_PER_ROW).map { it.id }.toList()
            if (more.isEmpty()) collection else collection.copy(movieIds = collection.movieIds + more)
        }
        // A film of the feed that an online row brought first keeps what the feed knows of it (its names, its fear
        // level, that it is the library's own): the online row's copy carries none of that.
        val own = films.associateBy { it.imdbId }
        val shown = catalog.movies.map { movie -> own[movie.imdbId]?.takeIf { it !== movie }?.let { FeedCatalog.withOwnFields(movie, it) } ?: movie }
        return catalog.copy(movies = shown + extra, collections = collections)
    }

    /**
     * An index film comes with no synopsis: the first time it is opened (online), its details come from Cinemeta. Only
     * its IMDb id leaves the TV, as for every online row.
     */
    private fun fillInIndexFilm(movieId: String) {
        if (latestPrefs?.onlineEnabled != true || movieId in enrichedIndex.value) return
        val film = indexMovies.value.firstOrNull { it.id == movieId } ?: return
        viewModelScope.launch {
            val meta = cinemeta.meta(film.imdbId, film.kind) ?: return@launch
            enrichedIndex.update { it + (movieId to Cinemeta.enrich(film, meta)) }
        }
    }

    fun refreshApps() {
        if (appsJob?.isActive == true) return
        appsJob = viewModelScope.launch {
            val apps = appsRepository.load()
            installedApps.value = apps
            inputs.value = tvInputs.load()
            _watchOptions.value = withContext(Dispatchers.IO) {
                apps.mapNotNull { app ->
                    StreamingApps.match(app.packageName, app.label)?.let {
                        WatchOption(app.packageName, app.label, launcher.canSearchIn(app.packageName))
                    }
                }.sortedBy { it.label.lowercase() }
            }
            _canSearchEverywhere.value = withContext(Dispatchers.IO) { launcher.canSearchEverywhere() }
        }
    }

    private val _watchOptions = MutableStateFlow<List<WatchOption>>(emptyList())

    /** Streaming apps on this TV, for "Search in …" on movie pages. Refreshed with the app list. */
    val watchOptions: StateFlow<List<WatchOption>> = _watchOptions.asStateFlow()

    private val _canSearchEverywhere = MutableStateFlow(false)

    /** Whether this TV has a system-wide search (Google TV) that lists where a movie is. */
    val canSearchEverywhere: StateFlow<Boolean> = _canSearchEverywhere.asStateFlow()

    fun searchIn(movie: Movie, app: WatchOption) = guard(movie, GatedAction.SearchIn(movie, app))

    private sealed interface RentPhase {
        data object Hidden : RentPhase
        data object NeedsKey : RentPhase
        data object NoCountry : RentPhase
        data class Loading(val country: String) : RentPhase
        data class Loaded(val offers: RegionOffers) : RentPhase
    }

    private val rentPhase = MutableStateFlow<Pair<String, RentPhase>?>(null)
    private var rentJob: Job? = null

    /** Rent, buy and subscription offers for the open movie page, matched to the apps on this TV. */
    val rentOrBuy: StateFlow<RentOrBuyUi?> = combine(rentPhase, _watchOptions) { phase, options ->
        phase?.let { (movieId, p) -> RentOrBuyUi(movieId, p.toUi(options)) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The country rent and buy offers are for: the one chosen in settings, or the device's. */
    val rentCountry: StateFlow<ResolvedCountry?> = settings.prefs
        .map { regionDetector.resolve(it.rentBuyCountry) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _person = MutableStateFlow<PersonUi?>(null)
    private var personJob: Job? = null

    /** The films of the actor whose screen is open; null until worked out. */
    val person: StateFlow<PersonUi?> = _person.asStateFlow()

    /**
     * OK on an actor's name on a film's page. Someone the people index knows by that name gets their page (what they
     * directed, what they acted in); anyone else, the films whose cast names them.
     */
    fun openPerson(name: String) {
        val clean = name.trim().take(MAX_PERSON_NAME)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val index = catalogRepository.people()
            val id = if (index == null) null else withContext(Dispatchers.Default) { PeopleBrowse.idOf(index, clean) }
            push(if (id != null) Screen.PersonPage(id, clean) else Screen.Person(clean))
        }
    }

    /**
     * The actor's films, for their screen: at once, the films SCARY holds whose cast names them; then, with the
     * viewer's TMDB key and online data on, their films from TMDB too. Not on family night, where only the library
     * is shown. The screen asks again when it comes back to the front, so each actor's screen shows its own films.
     */
    fun loadPerson(name: String) {
        if (_person.value?.name == name) return
        personJob?.cancel()
        _person.value = null
        personJob = viewModelScope.launch {
            val prefs = settings.prefs.first()
            val shown = visibleCatalog()?.movies.orEmpty()
            val watched = prefs.watchedIds.toHashSet()
            val disliked = prefs.dislikedIds.toHashSet()
            val local = withContext(Dispatchers.Default) {
                Similar.byActor(shown.filter { it.id !in disliked }, name) { it.id in watched }
            }
            val askTmdb = prefs.onlineEnabled && !prefs.familyNight && tmdb.keyMask.value != null
            _person.value = PersonUi(name, local, loading = askTmdb, fromTmdb = false)
            if (!askTmdb) return@launch
            val found = tmdb.personFilms(name, language.value)
            if (found == null) {
                _person.value = PersonUi(name, local, loading = false, fromTmdb = false)
                return@launch
            }
            val known = shown.associateBy { it.imdbId }
            // A film SCARY holds is shown as it holds it; the others as TMDB describes them.
            val more = found.films.mapNotNull { meta -> known[meta.imdbId] ?: Cinemeta.toMovie(meta) }.filter { it.id !in disliked }
            webMovies = webMovies + more.filter { it.imdbId !in known }.associateBy { it.id }
            val all = (local + more).distinctBy { it.imdbId }.sortedWith(compareBy<Movie>({ it.id in watched }, { -it.year }, { it.title }))
            _person.value = PersonUi(name, all, loading = false, fromTmdb = true)
        }
    }

    private val _filmPeople = MutableStateFlow<Pair<String, io.github.diamondrubinny.scary.data.TmdbRepository.FilmPeople>?>(null)
    private var filmPeopleJob: Job? = null

    /** The actors (with their photos) and the companies of the film whose page is open, by its id; null until TMDB answered. */
    val filmPeople: StateFlow<Pair<String, io.github.diamondrubinny.scary.data.TmdbRepository.FilmPeople>?> = _filmPeople.asStateFlow()

    /**
     * Asks TMDB for the opened film's actors and companies (docs/TMDB_PEOPLE_STUDIOS_PLAN.md): only with the viewer's
     * key and online data on, and not on family night, where a film's page leads nowhere beyond the library.
     */
    private fun findFilmPeople(movieId: String) {
        if (_filmPeople.value?.first == movieId) return
        filmPeopleJob?.cancel()
        _filmPeople.value = null
        val prefs = latestPrefs ?: return
        if (!prefs.onlineEnabled || prefs.familyNight || tmdb.keyMask.value == null) return
        val imdbId = movieById(movieId)?.imdbId?.takeIf { it.isNotBlank() } ?: return
        filmPeopleJob = viewModelScope.launch {
            tmdb.filmPeople(imdbId)?.let { _filmPeople.value = movieId to it }
        }
    }

    /** The photos of actors whose cards the viewer saw, by name: the actor's own screen shows it too. In memory only. */
    private val personPhotos = HashMap<String, String>()

    fun personPhoto(name: String): String? = personPhotos[name.trim()]

    /** OK on an actor's card on a film's page. */
    fun openPerson(actor: io.github.diamondrubinny.scary.core.tmdb.CastMember) {
        actor.photoUrl?.let { personPhotos[actor.name.trim().take(MAX_PERSON_NAME)] = it }
        openPerson(actor.name)
    }

    // People (docs/PEOPLE_PLAN.md): directors and actors from the people index, cut to the films this viewer may see.

    private val _people = MutableStateFlow(PeopleUi())
    private var peopleJob: Job? = null

    /** The people screen's list; [PeopleUi.loading] until the index was read once. */
    val people: StateFlow<PeopleUi> = _people.asStateFlow()

    /** "People" on the top bar. */
    fun openPeople() = pushPlace(Screen.People)

    private val _browseQuery = MutableStateFlow(CatalogBrowse.Query())

    /** What the Browse screen is narrowed to and ordered by; kept while SCARY runs, like the search's filter. */
    val browseQuery: StateFlow<CatalogBrowse.Query> = _browseQuery.asStateFlow()

    fun setBrowseQuery(query: CatalogBrowse.Query) {
        _browseQuery.value = query
    }

    /** "Browse" on the top bar. */
    fun openBrowse() = pushPlace(Screen.Browse)

    /** "My list" on the top bar. */
    fun openMyList() = pushPlace(Screen.MyList)

    /**
     * Finds a film the people index names among the films on screen: by its id, or by its IMDb number where the
     * library holds the same film under an id of its own. A film the viewer turned away is nobody's. Builds a table of
     * every film on screen: call it off the main thread.
     */
    private fun filmFinder(shown: Catalog?, disliked: Set<String>): (String) -> Movie? {
        if (shown == null) return { null }
        val byImdb = shown.movies.associateBy { it.imdbId }
        return { id -> (shown.movie(id) ?: byImdb[id.removePrefix(Cinemeta.ID_PREFIX)])?.takeIf { it.id !in disliked } }
    }

    /**
     * Works out the people screen's list: when it opens, and again when the tab, the order or the words asked for
     * change. A film the viewer may not see (family night, a film turned away) counts for nobody.
     */
    fun loadPeople(
        role: PeopleBrowse.Role = _people.value.role,
        sort: PeopleBrowse.Sort = _people.value.sort,
        query: String = _people.value.query,
    ) {
        val asked = query.take(MAX_PERSON_NAME)
        _people.update { it.copy(role = role, sort = sort, query = asked) }
        peopleJob?.cancel()
        peopleJob = viewModelScope.launch {
            val index = catalogRepository.people()
            if (index == null) {
                _people.update { it.copy(entries = emptyList(), total = 0, loading = false, missing = true) }
                return@launch
            }
            val prefs = settings.prefs.first()
            val shown = visibleCatalog()
            val spoken = language.value
            val entries = withContext(Dispatchers.Default) {
                val film = filmFinder(shown, prefs.dislikedIds.toHashSet())
                PeopleBrowse.entries(index, role, spoken, { id -> film(id) != null }, sort, asked)
            }
            _people.update { it.copy(entries = entries, total = index.people.size, loading = false, missing = false) }
        }
    }

    private val _personPage = MutableStateFlow<PersonPageUi?>(null)
    private var personPageJob: Job? = null

    /** The page of the director or actor whose screen is open; null until asked for. */
    val personPage: StateFlow<PersonPageUi?> = _personPage.asStateFlow()

    /** OK on a person's card. [id] is the people index's own (a Wikidata id): anything else opens nothing. */
    fun openPersonPage(id: String) {
        if (PERSON_ID.matches(id)) push(Screen.PersonPage(id))
    }

    /** "More from TMDB" on a person's page: their films beyond the catalog, by name, with the viewer's TMDB key. */
    fun openPersonByName(name: String) {
        val clean = name.trim().take(MAX_PERSON_NAME)
        if (clean.isNotEmpty()) push(Screen.Person(clean))
    }

    /**
     * The person's films for their page, in the order asked for; the page asks again when it comes back to the front.
     * [knownAs] is the name a film's page called them by: films whose own cast list says it are theirs too.
     */
    fun loadPersonPage(id: String, sort: PeopleBrowse.FilmSort? = null, knownAs: String? = null) {
        val before = _personPage.value?.takeIf { it.id == id }
        val order = sort ?: before?.sort ?: PeopleBrowse.FilmSort.YEAR
        personPageJob?.cancel()
        _personPage.value = PersonPageUi(id, order, before?.page, loading = true)
        personPageJob = viewModelScope.launch {
            val person = catalogRepository.people()?.person(id)
            val prefs = settings.prefs.first()
            val shown = visibleCatalog()
            val watched = prefs.watchedIds.toHashSet()
            val spoken = language.value
            val page = if (person == null) null else withContext(Dispatchers.Default) {
                val disliked = prefs.dislikedIds.toHashSet()
                val candidates = shown?.movies.orEmpty().filter { it.id !in disliked }
                val named = (listOfNotNull(knownAs, person.name) + person.names.values).distinct()
                val alsoActed = named.flatMap { Similar.byActor(candidates, it) }
                PeopleBrowse.page(person, spoken, filmFinder(shown, disliked), order, { it in watched }, alsoActed)
            }
            _personPage.value = PersonPageUi(id, order, page, loading = false)
        }
    }

    // Film series (docs/FILM_SERIES_PLAN.md): the series the catalog's films belong to, cut to the films this viewer may see.

    private val _filmSeries = MutableStateFlow(FilmSeriesUi())
    private var filmSeriesJob: Job? = null

    /** The film series screen's list; [FilmSeriesUi.loading] until the index was read once. */
    val filmSeries: StateFlow<FilmSeriesUi> = _filmSeries.asStateFlow()

    /** "Film series" on the top bar's second line. */
    fun openFilmSeries() = pushPlace(Screen.FilmSeriesList)

    /**
     * Works out the film series screen's list: when it opens, and again when the order asked for changes. A film the
     * viewer may not see (family night, a film turned away) is in no series, and a series left with one film is none.
     */
    fun loadFilmSeries(sort: FilmSeriesBrowse.Sort = _filmSeries.value.sort) {
        _filmSeries.update { it.copy(sort = sort) }
        filmSeriesJob?.cancel()
        filmSeriesJob = viewModelScope.launch {
            val index = catalogRepository.filmSeries()
            if (index == null) {
                _filmSeries.update { it.copy(entries = emptyList(), loading = false, missing = true) }
                return@launch
            }
            val prefs = settings.prefs.first()
            val shown = visibleCatalog()
            val spoken = language.value
            val entries = withContext(Dispatchers.Default) {
                FilmSeriesBrowse.entries(index, spoken, filmFinder(shown, prefs.dislikedIds.toHashSet()), sort)
            }
            _filmSeries.update { it.copy(entries = entries, loading = false, missing = false) }
        }
    }

    private val _filmSeriesPage = MutableStateFlow<FilmSeriesPageUi?>(null)
    private var filmSeriesPageJob: Job? = null

    /** The page of the film series whose screen is open; null until asked for. */
    val filmSeriesPage: StateFlow<FilmSeriesPageUi?> = _filmSeriesPage.asStateFlow()

    /** OK on a series' card. [id] is the film series index's own (a Wikidata id): anything else opens nothing. */
    fun openFilmSeriesPage(id: String) {
        if (PERSON_ID.matches(id)) push(Screen.FilmSeriesPage(id))
    }

    /** The series' films for its page, in the order they came out; the page asks again when it comes back to the front. */
    fun loadFilmSeriesPage(id: String) {
        val before = _filmSeriesPage.value?.takeIf { it.id == id }
        filmSeriesPageJob?.cancel()
        _filmSeriesPage.value = FilmSeriesPageUi(id, before?.page, loading = true)
        filmSeriesPageJob = viewModelScope.launch {
            val series = catalogRepository.filmSeries()?.series(id)
            val prefs = settings.prefs.first()
            val shown = visibleCatalog()
            val watched = prefs.watchedIds.toHashSet()
            val spoken = language.value
            val page = if (series == null) null else withContext(Dispatchers.Default) {
                FilmSeriesBrowse.page(series, spoken, filmFinder(shown, prefs.dislikedIds.toHashSet())) { it in watched }
            }
            _filmSeriesPage.value = FilmSeriesPageUi(id, page, loading = false)
        }
    }

    private val _catalogStatus = MutableStateFlow(CatalogStatusUi())

    /** The film catalog on this TV and how the last "update now" went, for Settings. */
    val catalogStatus: StateFlow<CatalogStatusUi> = _catalogStatus.asStateFlow()

    /** Settings is on screen: reads what the catalog on this TV holds. */
    fun loadCatalogStatus() {
        viewModelScope.launch {
            val info = catalogRepository.feedInfo()
            _catalogStatus.update { it.copy(generated = info?.generated, films = info?.films ?: 0, people = info?.people ?: 0) }
        }
    }

    /** Settings → "Film catalog": asks for the newest catalog now, whatever the day's own try did. */
    fun updateCatalogNow() {
        if (latestPrefs?.onlineEnabled == false) return show(R.string.msg_refresh_offline)
        if (_catalogStatus.value.phase == CatalogStatusUi.Phase.UPDATING) return
        _catalogStatus.update { it.copy(phase = CatalogStatusUi.Phase.UPDATING) }
        viewModelScope.launch {
            val outcome = catalogRepository.updateFeedNow()
            val info = catalogRepository.feedInfo()
            val phase = when (outcome) {
                io.github.diamondrubinny.scary.data.FeedRepository.Outcome.NEW -> CatalogStatusUi.Phase.UPDATED
                io.github.diamondrubinny.scary.data.FeedRepository.Outcome.SAME -> CatalogStatusUi.Phase.UP_TO_DATE
                io.github.diamondrubinny.scary.data.FeedRepository.Outcome.FAILED -> CatalogStatusUi.Phase.FAILED
            }
            _catalogStatus.value = CatalogStatusUi(info?.generated, info?.films ?: 0, info?.people ?: 0, phase)
            // A newer catalog becomes the library at the home screen's next refresh: ask for one now.
            if (phase == CatalogStatusUi.Phase.UPDATED) refreshRequests.tryEmit(Unit)
        }
    }

    /**
     * The horror studios under the moods, with the ids TMDB gave for their names: asked for only with the viewer's
     * key and online data on, and not on family night. Empty otherwise, and the row is not shown.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val studios: StateFlow<List<Pair<io.github.diamondrubinny.scary.core.tmdb.Studio, Long>>> =
        combine(tmdb.keyMask, settings.prefs.map { it.onlineEnabled && !it.familyNight }.distinctUntilChanged()) { key, allowed -> key != null && allowed }
            .distinctUntilChanged()
            .mapLatest { ask -> if (ask) tmdb.studios() else emptyList() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _company = MutableStateFlow<PersonUi?>(null)
    private var companyJob: Job? = null

    /** The horror films of the company whose screen is open ([PersonUi.name] is "<id>": the screen's own key); null until worked out. */
    val company: StateFlow<PersonUi?> = _company.asStateFlow()

    /**
     * A person's photo for their card and page (docs/PEOPLE_PHOTOS_PLAN.md), asked of TMDB like everything else from
     * it: only with online data on, never on family night, and only with the viewer's own key (the repository's check).
     */
    suspend fun personPhotoOf(tmdbId: Long): String? = if (mayShowPersonPhotos()) tmdb.personPhoto(tmdbId) else null

    /** The same photo when the TV already remembers it, without asking anyone; null under the same conditions. */
    fun knownPersonPhoto(tmdbId: Long): String? = if (mayShowPersonPhotos()) tmdb.knownPersonPhoto(tmdbId) else null

    private fun mayShowPersonPhotos(): Boolean = latestPrefs?.let { it.onlineEnabled && !it.familyNight } == true

    /** OK on a company on a film's page, or on a studio of the home row. */
    fun openCompany(id: Long, name: String) {
        if (latestPrefs?.familyNight == true || id <= 0) return
        push(Screen.Company(id, name.trim().take(MAX_PERSON_NAME)))
    }

    /** The company's horror films from TMDB, for its screen; a film SCARY holds is shown as it holds it. */
    fun loadCompany(id: Long) {
        val key = id.toString()
        if (_company.value?.name == key) return
        companyJob?.cancel()
        _company.value = PersonUi(key, emptyList(), loading = true, fromTmdb = true)
        companyJob = viewModelScope.launch {
            val prefs = settings.prefs.first()
            val found = if (prefs.onlineEnabled && !prefs.familyNight) tmdb.companyFilms(id, language.value) else null
            val shown = visibleCatalog()?.movies.orEmpty()
            val known = shown.associateBy { it.imdbId }
            val disliked = prefs.dislikedIds.toHashSet()
            val films = found.orEmpty().mapNotNull { meta -> known[meta.imdbId] ?: Cinemeta.toMovie(meta) }.filter { it.id !in disliked }.distinctBy { it.imdbId }
            webMovies = webMovies + films.filter { it.imdbId !in known }.associateBy { it.id }
            _company.value = PersonUi(key, films, loading = false, fromTmdb = true)
        }
    }

    private val _franchise = MutableStateFlow<FranchiseUi?>(null)
    private var franchiseJob: Job? = null

    /** The whole series of the film whose page is open, in order; null while unknown, or when it stands alone. */
    val franchise: StateFlow<FranchiseUi?> = _franchise.asStateFlow()

    /**
     * The series the film belongs to (films only). TMDB is asked first, with the viewer's key and online data on, and
     * not on family night, where only the library is shown. Where TMDB is not asked, or knows no series, the catalog's
     * own film series index answers (docs/FILM_SERIES_PLAN.md): nothing is asked of anyone, and only films this
     * viewer may see are in it. The page calls it again when the key or online data change.
     */
    fun loadFranchise(movie: Movie, language: Language) {
        val prefs = latestPrefs
        if (movie.isSeries || prefs == null) {
            franchiseJob?.cancel()
            _franchise.value = null
            return
        }
        val online = prefs.onlineEnabled && !prefs.familyNight && tmdb.keyMask.value != null
        // What may show comes first: a series TMDB gave must not stay on family night, with online data off or
        // after the key is removed, so it is kept only while TMDB may still be asked. One from the catalog's index is
        // worked out again each time the page opens: family night or a film turned away since then changes what
        // is in it, and the index is already in memory.
        if (_franchise.value?.let { it.movieId == movie.id && it.language == language && it.seriesId == null && online } == true) return
        franchiseJob?.cancel()
        _franchise.value = null
        val disliked = prefs.dislikedIds.toHashSet()
        franchiseJob = viewModelScope.launch {
            val shown = visibleCatalog()
            if (online) {
                val found = tmdb.franchise(movie.imdbId, language)
                val known = shown?.movies.orEmpty().associateBy { it.imdbId }
                // A film the library holds is shown as the library has it; the others as TMDB describes them.
                val movies = found?.films.orEmpty().mapNotNull { meta -> known[meta.imdbId] ?: Cinemeta.toMovie(meta) }
                if (found != null && movies.size >= 2) {
                    webMovies = webMovies + movies.filter { it.imdbId !in known }.associateBy { it.id }
                    _franchise.value = FranchiseUi(movie.id, found.name, movies, language)
                    return@launch
                }
            }
            val index = catalogRepository.filmSeries() ?: return@launch
            val entry = withContext(Dispatchers.Default) {
                // The index names films by their IMDb number, whatever id the library gives this one.
                FilmSeriesBrowse.of(index, Cinemeta.ID_PREFIX + movie.imdbId, language, filmFinder(shown, disliked))
            } ?: return@launch
            _franchise.value = FranchiseUi(movie.id, entry.name, entry.films, language, seriesId = entry.id)
        }
    }

    /**
     * "Add them all to the bucket list": the series' films that are out, in order, after what the list holds, until
     * it is full. Films the parental lock covers are left out.
     */
    fun addFranchiseToBucket(movies: List<Movie>, language: Language) {
        val prefs = latestPrefs ?: return
        val day = today()
        val wanted = movies.filter { film ->
            !film.isSeries && film.comingOn(day) == null && !ParentalGate.isLocked(prefs.parentalEnabled, isSessionUnlocked(), prefs.lockFromFear, film)
        }
        viewModelScope.launch {
            val before = settings.prefs.first().bucketIds
            val after = settings.updateBucket { current -> (current + wanted.map { it.id }.filter { it !in current }).take(BucketList.MAX_SIZE) }
            val added = wanted.filter { it.id in after && it.id !in before }
            val keep = keptOnline()
            for (film in added) savedMovies.save(film, language, keep)
            when {
                added.isNotEmpty() -> show(R.string.msg_franchise_bucket, added.size.toString())
                after.size >= BucketList.MAX_SIZE -> show(R.string.msg_bucket_full, BucketList.MAX_SIZE.toString())
                else -> show(R.string.msg_franchise_bucket_none)
            }
        }
    }

    /** Loads the offers for a movie page. The page calls it again when the key, the country or online data change. */
    fun loadRentOrBuy(movie: Movie) {
        rentJob?.cancel()
        rentJob = viewModelScope.launch {
            val prefs = settings.prefs.first()
            val country = withContext(Dispatchers.Default) { regionDetector.resolve(prefs.rentBuyCountry) }?.code
            val early = when {
                !prefs.onlineEnabled -> RentPhase.Hidden
                tmdb.keyMask.value == null -> RentPhase.NeedsKey
                country == null -> RentPhase.NoCountry
                else -> null
            }
            if (early != null || country == null) {
                rentPhase.value = movie.id to (early ?: RentPhase.NoCountry)
                return@launch
            }
            rentPhase.value = movie.id to RentPhase.Loading(country)
            val all = tmdb.watchProviders(movie.imdbId)
            // A failed request hides the section quietly: the movie page itself still works.
            rentPhase.value = movie.id to
                if (all == null) RentPhase.Hidden else RentPhase.Loaded(all[country] ?: RegionOffers(country, emptyList(), null))
        }
    }

    private fun RentPhase.toUi(options: List<WatchOption>): RentOrBuyState = when (this) {
        RentPhase.Hidden -> RentOrBuyState.Hidden
        RentPhase.NeedsKey -> RentOrBuyState.NeedsKey
        RentPhase.NoCountry -> RentOrBuyState.NoCountry
        is RentPhase.Loading -> RentOrBuyState.Loading(country)
        is RentPhase.Loaded -> RentOrBuyState.Ready(
            country = offers.country,
            rentOrBuy = offers.rentOrBuy.map { offer(it, options) },
            included = offers.included.map { offer(it, options) },
            link = offers.link,
        )
    }

    /** Search in the store's app when it is here, open its store page when it is known, otherwise nothing to open. */
    private fun offer(provider: WatchProvider, options: List<WatchOption>): ProviderOffer {
        val app = StreamingApps.matchProvider(provider.name)
        val installed = app?.let { known -> options.firstOrNull { StreamingApps.match(it.packageName, it.label)?.key == known.key } }
        val action = when {
            installed != null -> OfferAction.Search(installed)
            app != null && app.packages.isNotEmpty() -> OfferAction.Store(app.packages.first())
            else -> OfferAction.None
        }
        return ProviderOffer(provider, action)
    }

    fun openOffer(movie: Movie, offer: ProviderOffer) {
        when (val action = offer.action) {
            is OfferAction.Search -> searchIn(movie, action.option)
            is OfferAction.Store -> report(launcher.openStoreFor(action.packageName, offer.provider.name))
            OfferAction.None -> Unit
        }
    }

    /** Null follows the device again. */
    fun setRentBuyCountry(code: String?) {
        viewModelScope.launch { settings.setRentBuyCountry(code) }
    }

    fun rentCountries(language: Language): List<String> = regionDetector.countries(language)

    /** What "Automatic" would pick: the device's country, ignoring the one chosen in settings. */
    fun detectedCountry(): String? = regionDetector.resolve(null)?.code

    fun countryName(code: String, language: Language): String = regionDetector.displayName(code, language)

    fun searchEverywhere(movie: Movie) = guard(movie, GatedAction.SearchEverywhere(movie))

    private fun buildState(
        all: Catalog,
        tiles: List<AppTile>,
        drawer: List<DrawerApp>,
        choices: HomeChoices,
        prefs: LauncherPrefs,
        unlocked: Boolean,
        history: List<WatchEntry> = emptyList(),
        stremioItems: List<StremioItem> = emptyList(),
    ): HomeUiState {
        // The tab shows its own kind only: films, or series. Search (state.movies) still finds both.
        val catalog = all.ofKind(choices.tab)
        val selectedMood = choices.mood
        val selectedDecade = choices.decade
        val budget = choices.budget
        val films = choices.tab == MediaKind.MOVIE
        // Tonight's pick is one not seen yet, as long as any is left, and never one marked "not for me".
        val watched = prefs.watchedIds.toHashSet()
        val disliked = prefs.dislikedIds.toHashSet()
        val liked = catalog.movies.filter { it.id !in disliked }.ifEmpty { catalog.movies }
        val nightPick = NightPick.pick(liked.filter { it.id !in watched }, today(), prefs.nightMaxFear)
            ?: NightPick.pick(liked, today(), prefs.nightMaxFear)
        val isLocked = { movie: Movie -> ParentalGate.isLocked(prefs.parentalEnabled, unlocked, prefs.lockFromFear, movie) }
        // Sorted by what the viewer watches (Personalize): in rows for finding something new, films already seen go to
        // the end, or out with "hide watched"; the rows of the kind they watch most come first. Their own lists
        // (recently opened, My list) stay as they made them.
        val hideWatched = prefs.hideWatched
        // A film marked "Not for me" is not shown in these rows again. It can still be found by searching for it, and
        // un-marked on its page; the viewer's own lists (recently opened, My list, watched) keep it.
        fun unseenFirst(movies: List<Movie>): List<Movie> {
            val wanted = movies.filter { it.id !in disliked }
            return if (hideWatched) wanted.filter { it.id !in watched } else Personalize.watchedLast(wanted) { it.id in watched }
        }
        val taste = Personalize.taste(all::movie, prefs.watchedIds, prefs.lovedIds, prefs.dislikedIds)
        val seenOrLoved = watched + prefs.lovedIds
        // Rows the viewer turned off in Settings are not built at all.
        val off = prefs.hiddenRows
        val rows = buildList {
            // The viewer's own files stopped halfway or marked: never on family night, and with the parental lock on,
            // only once the PIN was given (personal files have no fear level).
            if (!prefs.familyNight && (!prefs.parentalEnabled || unlocked)) {
                val going = WatchHistory.continueWatching(history).map { ContinueItem(it, it.movieId?.let(all::movie)) }
                if (going.isNotEmpty() && HomeRowChoices.CONTINUE !in off) add(HomeRow.ContinueWatching(going))
            }
            // What the viewer stopped in the middle of in Stremio: films SCARY knows (family night's catalog when it is
            // on), none the parental lock covers.
            if (stremioItems.isNotEmpty() && HomeRowChoices.STREMIO !in off) {
                val byImdb = all.movies.associateBy { it.imdbId }
                val going = Stremio.continueWatching(stremioItems).mapNotNull { item ->
                    val movie = byImdb[item.imdbId]?.takeUnless(isLocked) ?: return@mapNotNull null
                    val at = maxOf(item.lastWatched, item.modified)
                    ContinueItem(WatchEntry(STREMIO_ENTRY_PREFIX + item.imdbId, movie.title, movie.id, item.offsetMs, item.durationMs, at), movie)
                }
                if (going.isNotEmpty()) add(HomeRow.StremioContinue(going))
            }
            // "Remind me": the films whose day has come. One whose release moved to a later day waits for it; one the
            // viewer has watched since has done its job.
            if (prefs.reminders.isNotEmpty() && HomeRowChoices.NOW_OUT !in off) {
                val day = today()
                // The day the catalog gives the film now, when it holds one: a release that moved is waited for.
                val current = Reminders.withDays(prefs.reminders) { id ->
                    catalog.movie(id)?.releaseDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.toEpochDay()
                }
                val out = Reminders.due(current, day.toEpochDay()).mapNotNull(catalog::movie)
                    .filter { it.comingOn(day) == null && it.id !in watched }
                if (out.isNotEmpty()) add(HomeRow.NowOut(out))
            }
            val recent = prefs.recentIds.mapNotNull(catalog::movie)
            if (recent.isNotEmpty() && HomeRowChoices.RECENT !in off) add(HomeRow.Recent(recent))
            add(HomeRow.Apps(tiles))
            // A new viewer: until a few films are watched or loved, the rows cannot follow their taste. Ask once.
            if (!taste.known && !prefs.tasteInviteDismissed && !prefs.familyNight) add(HomeRow.TasteInvite)
            if (prefs.aiEnabled && prefs.aiHomeRow && aiRepository != null) add(HomeRow.AskAi)
            if (films && prefs.seasonalRows) Season.activeOn(today()).forEach { season ->
                val movies = unseenFirst(season.pick(catalog.movies))
                if (movies.isNotEmpty()) add(HomeRow.Seasonal(season, movies))
            }
            val myList = prefs.myListIds.mapNotNull(catalog::movie)
            if (myList.isNotEmpty() && HomeRowChoices.MY_LIST !in off) add(HomeRow.MyList(myList))
            // Moods, decades, time plans and recommendations are about films: a series has no single length or year.
            if (films) {
                val loved = Recommender.becauseYouLoved(catalog.movies, prefs.lovedIds, exclude = watched + disliked, isLocked = isLocked)
                val suggest = HomeRowChoices.BECAUSE !in off
                if (suggest) loved?.let { add(HomeRow.BecauseYouLoved(it.because, it.movies)) }
                // Not the same films twice: "Because you watched" skips the loved row's seed and its films.
                Recommender.becauseYouWatched(
                    catalog.movies,
                    prefs.watchedIds,
                    exclude = disliked + prefs.lovedIds + loved?.movies?.map { it.id }.orEmpty(),
                    skipSeeds = setOfNotNull(loved?.because?.id),
                    isLocked = isLocked,
                )?.takeIf { suggest }?.let { add(HomeRow.BecauseYouWatched(it.because, it.movies)) }
                if (HomeRowChoices.MOODS !in off) add(
                    HomeRow.Moods(
                        selected = selectedMood,
                        movies = unseenFirst(Decades.pick(catalog.movies, selectedMood, selectedDecade)),
                        decade = selectedDecade,
                        decades = Decades.available(catalog.movies),
                    ),
                )
                if (HomeRowChoices.TIME !in off) add(
                    HomeRow.TimePlan(
                        selected = budget,
                        plan = budget?.let { TimePlan.plan(catalog.movies, it, today(), exclude = disliked, watched = watched, isLocked = isLocked) },
                    ),
                )
            }
            if (hideWatched && HomeRowChoices.WATCHED !in off) {
                val seen = prefs.watchedIds.mapNotNull(catalog::movie)
                if (seen.isNotEmpty()) add(HomeRow.Watched(seen))
            }
            // Family night can empty a row; an empty row is not shown.
            val collections = catalog.collections
                .map { collection -> collection to catalog.moviesOf(collection) }
                .filter { (collection, movies) -> movies.isNotEmpty() && HomeRowChoices.collectionKey(collection.id) !in off }
            val online = Cinemeta.onlineCollectionId("")
            val ordered = Personalize.byTaste(collections, taste) { (_, movies) -> Personalize.rowScore(movies, taste, seenOrLoved) }
            // Each film once down the screen: a film from the web only in the first row that reaches it; library films
            // keep their places in the categories they were chosen for. Then, inside each row, the films from the web
            // that fit the viewer's taste best come first.
            Personalize.withoutRepeats(ordered) { collection, movie -> movie.curated && !collection.id.startsWith(online) }
                .forEach { (collection, movies) ->
                    val shown = unseenFirst(Personalize.byTasteInRow(movies, taste))
                    if (shown.isNotEmpty()) add(HomeRow.Collection(collection, shown))
                }
        }
        return HomeUiState(
            loading = false,
            nightPick = nightPick,
            hero = nightPick,
            rows = rows,
            effectsEnabled = prefs.effectsEnabled,
            drawer = drawer,
            nightMaxFear = prefs.nightMaxFear,
            movies = all.movies,
        )
    }

    private fun appTiles(apps: List<InstalledApp>, prefs: LauncherPrefs, tvInputList: List<TvInput>): List<AppTile> {
        val installed = AppOrdering.order(apps, InstalledApp::packageName, InstalledApp::label, prefs.pinned, prefs.hidden)
            .map { AppTile.Installed(it) }
        val watchAppInstalled = apps.any { it.packageName == KnownPackages.SCARY_WEB }
        val suggestions = if (watchAppInstalled) {
            emptyList()
        } else {
            listOf(AppTile.Suggestion(KnownPackages.SCARY_WEB, Launcher.WATCH_APP_LABEL))
        }
        // A TV's own inputs come first: on a TV with screen, the HDMI devices and the antenna are where many evenings start.
        return tvInputList.map { AppTile.Input(it) } + suggestions + installed + AppTile.AllApps + AppTile.SystemSettings
    }

    private fun drawerApps(apps: List<InstalledApp>, prefs: LauncherPrefs): List<DrawerApp> =
        AppOrdering.order(apps, InstalledApp::packageName, InstalledApp::label, prefs.pinned)
            .map { DrawerApp(it, pinned = it.packageName in prefs.pinned, hidden = it.packageName in prefs.hidden) }

    /** "More like this" for one movie page, worked out from that catalog. */
    class SimilarFor(val movieId: String, val catalog: Catalog, val movies: List<Movie>, val byDirector: List<Movie> = emptyList())

    /**
     * "More like this" for the open movie page, worked out off the main thread: it scores the whole catalog (thousands
     * of films since the full index), which on a TV froze the page each time the catalog or a setting changed, such as
     * pressing "Watch". Worked out again only when the movie, the catalog or the viewer's taste changes. Films marked
     * "not for me" are never in it; among films alike, those that fit the viewer's taste go first, and the ones they
     * watched go last.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val similar: StateFlow<SimilarFor?> = combine(
        screen.map { (it as? Screen.Details)?.movieId }.distinctUntilChanged(),
        shownCatalog,
        settings.prefs.map { Triple(it.watchedIds, it.lovedIds, it.dislikedIds) }.distinctUntilChanged(),
    ) { movieId, catalogState, taste -> Triple(movieId, (catalogState as? CatalogState.Ready)?.catalog, taste) }
        .mapLatest { (movieId, shown, taste) ->
            if (movieId == null || shown == null) return@mapLatest null
            val movie = shown.movie(movieId) ?: webMovieIfAllowed(movieId) ?: return@mapLatest null
            val (watchedIds, lovedIds, dislikedIds) = taste
            val disliked = dislikedIds.toHashSet()
            val watched = watchedIds.toHashSet()
            val candidates = shown.movies.filter { it.kind == movie.kind && it.id !in disliked }
            val viewerTaste = Personalize.taste(shown::movie, watchedIds, lovedIds, dislikedIds)
            val bonus: (Movie) -> Double = if (viewerTaste.known) {
                { TASTE_WEIGHT * viewerTaste.score(it).coerceIn(-TASTE_CAP, TASTE_CAP) / TASTE_CAP }
            } else {
                { 0.0 }
            }
            SimilarFor(
                movieId,
                shown,
                Similar.find(candidates, movie, bonus = bonus) { it.id in watched },
                // The director's other films, from everything SCARY holds (the library, the rows and the offline index).
                Similar.byDirector(candidates, movie) { it.id in watched },
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * The movie page, from composition: cheap, a lookup only. "More like this" is [similar]'s, for this movie (empty
     * for the moment it takes to work out, the last one while the catalog changes under an open page).
     */
    fun details(movieId: String, similarFor: SimilarFor?): MovieDetails? {
        val shown = visibleCatalog() ?: return null
        val movie = shown.movie(movieId) ?: webMovieIfAllowed(movieId) ?: return null
        val forThis = similarFor?.takeIf { it.movieId == movieId }
        return MovieDetails(movie, forThis?.movies.orEmpty(), forThis?.byDirector.orEmpty())
    }

    /** The catalog as the viewer may see it: with pages loaded while scrolling, and on family night only gentle movies. */
    private fun visibleCatalog(): Catalog? = (shownCatalog.value as? CatalogState.Ready)?.catalog

    /** The catalog with the pages loaded while scrolling, then filtered for family night. */
    private fun shown(catalog: Catalog, extras: Map<String, List<CinemetaMeta>>, online: Boolean, familyNight: Boolean): Catalog {
        val extended = if (!online) {
            catalog
        } else {
            extras.entries.fold(catalog) { acc, (key, metas) ->
                val collectionId = when {
                    key.startsWith(CATEGORY_PREFIX) -> key.removePrefix(CATEGORY_PREFIX)
                    key.startsWith(TMDB_CATEGORY_PREFIX) -> key.removePrefix(TMDB_CATEGORY_PREFIX)
                    else -> Cinemeta.onlineCollectionId(key)
                }
                Cinemeta.extend(acc, collectionId, metas)
            }
        }
        return if (familyNight) FamilyNight.filter(extended) else extended
    }

    /** An endless row's place: [next] is its next page (a Cinemeta cursor or a TMDB page), null at its end. */
    private class RowPaging(var next: Int?, var loading: Boolean = false)

    private val paging = HashMap<String, RowPaging>()

    /** Library rows TMDB did not answer for while scrolling: they go on from Cinemeta until SCARY restarts. */
    private val tmdbUnanswered = HashSet<String>()

    /**
     * The viewer is near the end of a home row: every online row (Cinemeta's, and TMDB's with a key) loads its next
     * page, with no cap but the catalog's own end; rows that walk back through the years go on from year to year.
     * Pages without a single movie the row keeps (a year page of comedies) are skipped, a few at a time. Offline,
     * nothing happens, and the next scroll tries again.
     */
    fun onNearRowEnd(rowKey: String) {
        if (latestPrefs?.onlineEnabled == false || latestPrefs?.familyNight == true) return
        val collectionId = rowKey.removePrefix("collection:").takeIf { it != rowKey } ?: return
        // A library category goes on past its films from the daily pool. With a TMDB key, rows TMDB has a filter for
        // go on with its results first (kept under "tcat:<id>"); when TMDB has no more, or does not answer, the row goes
        // on from Cinemeta's catalogs (CategoryPaging, kept under "cat:<id>").
        if (collectionId in Categories.ids) {
            val tmdbKey = TMDB_CATEGORY_PREFIX + collectionId
            val tmdbDone = paging[tmdbKey]?.next == null && tmdbKey in paging
            if (tmdb.hasKey && TmdbCategory.of(collectionId) != null && !tmdbDone && collectionId !in tmdbUnanswered) {
                loadMore(tmdbKey, start = 1) { page ->
                    tmdb.loadCategoryPage(collectionId, page, language.value).also { if (it == null) tmdbUnanswered += collectionId }
                }
            } else {
                loadMore(CATEGORY_PREFIX + collectionId, start = 0) { cursor -> cinemeta.loadCategoryPage(collectionId, cursor) }
            }
            return
        }
        val rowId = collectionId.removePrefix(Cinemeta.onlineCollectionId("")).takeIf { it != collectionId } ?: return
        val fromTmdb = cinemeta.endlessStart(rowId) == null
        val start = cinemeta.endlessStart(rowId) ?: tmdb.endlessStart(rowId) ?: return
        loadMore(rowId, start) { cursor -> if (fromTmdb) tmdb.loadPage(rowId, cursor, language.value) else cinemeta.loadPage(rowId, cursor) }
    }

    /**
     * Loads the next pages of the row kept under [key] in [extraPages], from [start]: pages until one brings films
     * not on the home screen yet (each film shows once down the screen), skipping up to [MAX_EMPTY_PAGES] at a time.
     */
    private fun loadMore(key: String, start: Int, load: suspend (Int) -> OnlinePage?) {
        val rowId = key
        val state = paging.getOrPut(rowId) { RowPaging(start) }
        if (state.loading || state.next == null) return
        if (extraPages.value[rowId].orEmpty().size >= Cinemeta.MAX_ENDLESS_ROW_MOVIES) {
            state.next = null
            return
        }
        state.loading = true
        viewModelScope.launch {
            try {
                var found = emptyList<CinemetaMeta>()
                var attempts = 0
                // Films already on the home screen do not count: rows show each film once, and a page of them would
                // leave the row as it was, with nothing to scroll to.
                val onScreen = uiState.value.rows.flatMapTo(HashSet()) { row ->
                    (row as? HomeRow.Collection)?.movies?.map { it.imdbId }.orEmpty()
                }
                while (found.isEmpty() && attempts < MAX_EMPTY_PAGES) {
                    val cursor = state.next ?: break
                    val page = load(cursor) ?: return@launch
                    attempts++
                    state.next = page.next
                    found = page.movies.filterNot { it.imdbId in onScreen }
                }
                if (found.isNotEmpty()) {
                    extraPages.update { pages ->
                        val merged = (pages[rowId].orEmpty() + found).distinctBy { it.imdbId }.take(Cinemeta.MAX_ENDLESS_ROW_MOVIES)
                        pages + (rowId to merged)
                    }
                }
            } finally {
                state.loading = false
            }
        }
    }

    /** Movies from web search open only outside family night (they have no fear level to check). */
    private fun webMovieIfAllowed(id: String): Movie? =
        if (latestPrefs?.familyNight == true) null else webMovies[id]

    fun onCardFocused(key: String, movieId: String?) {
        lastFocusedKey = key
        if (movieId != null) heroId.value = movieId
    }

    fun openDetails(movieId: String) = guard(movieById(movieId), GatedAction.Details(movieId))

    fun openAllApps() = push(Screen.AllApps)

    fun openSettings() = guard(null, GatedAction.Settings)

    fun openSearch() = push(Screen.Search)

    private val _voiceRequested = MutableStateFlow(false)

    /** The remote's search or voice key was pressed: the text field on screen starts dictation once it is shown. */
    val voiceRequested: StateFlow<Boolean> = _voiceRequested.asStateFlow()

    /**
     * The remote's search or voice key, on remotes that hand it to the app (many send it straight to the TV's assistant,
     * which no app can take over): dictation into Ask SCARY or search when one is open, otherwise search with dictation.
     */
    fun voiceKey() {
        val current = backStack.value.last()
        if (current !is Screen.Ask && current != Screen.Search) push(Screen.Search)
        _voiceRequested.value = true
    }

    fun voiceHandled() {
        _voiceRequested.value = false
    }

    fun openDocument(kind: DocumentKind) = push(Screen.Document(kind))

    private val _searchQuery = MutableStateFlow("")

    /** Kept here so the query survives a trip to a movie's details and back. */
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun setSearchQuery(text: String) {
        _searchQuery.value = text.take(MAX_QUERY_LENGTH)
        scheduleWebSearch(_searchQuery.value)
    }

    /**
     * Directors and actors whose name holds the words typed into Search (docs/PEOPLE_PLAN.md): from the people index
     * on this TV, so nothing is asked online, and only people with a film this viewer may see.
     */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val searchPeople: StateFlow<List<PeopleBrowse.Entry>> = _searchQuery
        .debounce(SEARCH_PEOPLE_DEBOUNCE_MS)
        .mapLatest { query ->
            if (query.trim().length < PeopleBrowse.MIN_QUERY) return@mapLatest emptyList<PeopleBrowse.Entry>()
            val index = catalogRepository.people() ?: return@mapLatest emptyList<PeopleBrowse.Entry>()
            val prefs = settings.prefs.first()
            val shown = visibleCatalog()
            val spoken = language.value
            withContext(Dispatchers.Default) {
                val film = filmFinder(shown, prefs.dislikedIds.toHashSet())
                PeopleBrowse.find(index, query, spoken, { id -> film(id) != null })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _searchFilter = MutableStateFlow(SearchFilter.NONE)

    /** What narrows the search (films or series, years, fear, not watched yet); kept like the query. */
    val searchFilter: StateFlow<SearchFilter> = _searchFilter.asStateFlow()

    fun setSearchFilter(filter: SearchFilter) {
        _searchFilter.value = filter
    }

    private val _webSearch = MutableStateFlow(WebSearchState())

    /** Results from Cinemeta's search for the current query, shown under the library results. */
    val webSearch: StateFlow<WebSearchState> = _webSearch.asStateFlow()

    /** Movies from the latest web search, so their pages open even though they are not in the catalog. */
    @Volatile
    private var webMovies: Map<String, Movie> = emptyMap()
    private var webJob: Job? = null

    private fun scheduleWebSearch(query: String) {
        val q = query.trim()
        // The same query again (focus moving around, coming back from a movie) keeps the search already done.
        if (_webSearch.value.query == q && !_webSearch.value.failed && q.isNotEmpty()) return
        webJob?.cancel()
        val online = latestPrefs?.onlineEnabled ?: false
        val family = latestPrefs?.familyNight ?: false
        if (!online || family || Cinemeta.searchUrl(q) == null) {
            _webSearch.value = WebSearchState()
            return
        }
        _webSearch.value = WebSearchState(query = q, loading = true)
        webJob = viewModelScope.launch {
            // Wait for the typing to settle, so one search goes out per query rather than per letter.
            delay(WEB_SEARCH_DELAY_MS)
            val known = (catalog.value as? CatalogState.Ready)?.catalog ?: return@launch
            val results = cinemeta.search(q, known)
            if (results != null) webMovies = webMovies + results.associateBy { it.id }
            _webSearch.value = if (results == null) WebSearchState(q, failed = true) else WebSearchState(q, results = results)
        }
    }

    /** "Surprise me": a random curated movie within tonight's fear level that the parental lock allows. */
    fun surprise() {
        val shown = visibleCatalog() ?: return
        val prefs = latestPrefs ?: return
        val watched = prefs.watchedIds.toHashSet()
        fun surpriseFrom(movies: List<Movie>) = NightPick.surprise(
            movies = movies,
            maxFear = prefs.nightMaxFear,
            random = Random.Default,
            exclude = heroId.value,
            isLocked = { ParentalGate.isLocked(prefs.parentalEnabled, isSessionUnlocked(), prefs.lockFromFear, it) },
            watched = watched,
        )
        // With a mood or a decade chosen, the surprise comes from those movies; the whole library when none of them fits.
        // Never a film marked "not for me".
        val disliked = prefs.dislikedIds.toHashSet()
        // From the tab on screen: a film, or a series.
        val candidates = shown.movies.filter { it.kind == tab.value && it.id !in disliked }
        val chosen = if (tab.value == MediaKind.MOVIE) Decades.pick(candidates, mood.value, decade.value) else candidates
        val pick = surpriseFrom(chosen) ?: surpriseFrom(candidates)
        if (pick == null) show(R.string.msg_surprise_none) else openDetails(pick.id)
    }

    private fun push(screen: Screen) {
        backStack.update { if (it.last() == screen) it else it + screen }
    }

    /**
     * Opens a place of the top bar (People, Browse, My list). Going from one of them straight to another replaces it,
     * so Back from a place is the screen the viewer was on before the places, not a walk back through each of them.
     */
    private fun pushPlace(place: Screen) {
        backStack.update { stack ->
            val under = if (stack.size > 1 && stack.last() in BAR_PLACES) stack.dropLast(1) else stack
            if (under.last() == place) under else under + place
        }
    }

    /**
     * Replaces every screen with [stack] (Home, a profile switch, the lock closing, a search from the phone). A film
     * that was playing ends with its screen: a session left behind without one kept every later film from opening
     * until SCARY was started again (0.6.2), and kept the ambient sound off.
     */
    private fun resetStack(stack: List<Screen>) {
        if (Screen.Player !in stack) onPlayerClosed()
        backStack.value = stack
    }

    /**
     * Puts [session] on screen. The player's screen is on top afterwards, once, wherever it stood before: a new file
     * over the one playing (the next episode) changes the session only, and a session whose screen is gone, or lies
     * under another screen, is not trusted to be showing.
     */
    private fun showPlayer(session: PlayerSession) {
        _player.value = session
        backStack.update { stack -> if (stack.last() == Screen.Player) stack else stack.filterNot { it == Screen.Player } + Screen.Player }
    }

    /** Returns false when already on the home screen, so Back does nothing there. */
    fun back(): Boolean {
        // Back during the shiver screen cancels opening the movie, and stays on this screen.
        if (_launching.value != null) {
            cancelLaunch()
            return true
        }
        // Back while picking films ends the picking and shows the bucket list.
        if (picking.value && backStack.value.last() == Screen.Home) {
            finishPicking()
            return true
        }
        if (backStack.value.size <= 1) return false
        if (backStack.value.last() == Screen.Player) onPlayerClosed()
        backStack.update { it.dropLast(1) }
        return true
    }

    /** Bumped whenever dialogs are closed, so PIN or TMDB work still running cannot act afterwards. */
    private var dialogGeneration = 0L

    private val _launching = MutableStateFlow<LaunchingState?>(null)

    /** Set while the shiver screen shows, just before another app opens a movie. */
    val launching: StateFlow<LaunchingState?> = _launching.asStateFlow()
    private var launchJob: Job? = null

    /**
     * Shows the movie's title shivering for a moment, then opens it in [appLabel]. Shorter and still when motion is
     * reduced. Home cancels it; the screen clears once the other app is in front.
     */
    private fun launchWithShiver(movie: Movie, appLabel: String, open: () -> LaunchResult) {
        launchJob?.cancel()
        val generation = dialogGeneration
        _launching.value = LaunchingState(movie, appLabel)
        val motion = latestPrefs?.effectsEnabled != false && settings.systemAnimationsOn()
        val job = viewModelScope.launch {
            try {
                delay(if (motion) LAUNCH_SHIVER_MS else LAUNCH_STILL_MS)
                if (generation != dialogGeneration) return@launch
                val result = open()
                report(result)
                // Only when the movie itself opened (or a search for it): an app that merely opened says nothing about it.
                if (result is LaunchResult.Opened) rememberWatching(movie)
                // Kept a little longer, so the dark screen covers the moment the other app takes to appear.
                delay(LAUNCH_CLEAR_MS)
            } finally {
                // Whatever ends it (done, cancelled, or a dialog closed meanwhile), the dark screen goes with it,
                // unless a newer launch has taken its place.
                if (launchJob === coroutineContext[Job]) _launching.value = null
            }
        }
        launchJob = job
    }

    /**
     * Remembers the movie now playing elsewhere, so the return to SCARY can mark it as watched. A coroutine of its own:
     * leaving SCARY cancels the launch job right after this.
     */
    private fun rememberWatching(movie: Movie) {
        // From the bucket list only if this very film was started from it: the return then asks about the next one.
        val fromBucket = bucketLaunch == movie.id
        bucketLaunch = null
        viewModelScope.launch {
            settings.setPendingWatch(PendingWatch(movie.id, System.currentTimeMillis()))
            settings.setBucketPlaying(movie.id.takeIf { fromBucket })
        }
    }

    /**
     * SCARY is on screen again. If a movie was handed to another app and the time away looks like a viewing, it is
     * marked as watched (when the viewer allows it), and a message says so and how to undo it.
     */
    fun onResumed() {
        // Back on the trailer question put it off only while SCARY stayed in front.
        trailerIntroPutOff = false
        refreshRequests.tryEmit(Unit)
        viewModelScope.launch {
            val pending = settings.takePendingWatch() ?: return@launch
            val prefs = settings.prefs.first()
            val catalog = (shownCatalog.first { it !is CatalogState.Loading } as? CatalogState.Ready)?.catalog
            val movie = catalog?.movie(pending.movieId) ?: webMovieIfAllowed(pending.movieId)
            // Up to the screen going off, when the TV was switched off after the film (SettingsRepository.endPendingWatch).
            val away = pending.awayMillis(System.currentTimeMillis())
            // Back from a bucket-list film: ask about the next one, every time.
            if (prefs.bucketPlaying == pending.movieId) {
                settings.setBucketPlaying(null)
                if (movie != null) offerNextInBucket(movie, finished = BucketReturn.finished(away, movie.runtimeMin))
            }
            // A series is never marked by itself: coming back after an episode is not the end of it.
            if (!prefs.autoWatched || pending.movieId in prefs.watchedIds || movie?.isSeries == true) return@launch
            if (!AutoWatched.counts(away, movie?.runtimeMin ?: 0)) return@launch
            if (settings.setWatched(pending.movieId, watched = true) && movie != null) {
                show(R.string.msg_auto_watched, movie.displayTitle(language.value))
            }
        }
    }

    // The viewer's TMDB account ------------------------------------------------------------------------------------

    /** Signed in or not, waiting for approval, syncing: for the account's screen and the settings row. */
    val tmdbAccountState: StateFlow<TmdbAccountRepository.State> =
        tmdbAccount?.state ?: MutableStateFlow(TmdbAccountRepository.State.SignedOut)

    /** The lists as the last sync left them: changes the sync makes itself do not start another. */
    private var syncedLists: Pair<List<String>, List<String>>? = null

    /**
     * Keeps the account in step: after signing in, when SCARY is back on screen (at most every [ACCOUNT_SYNC_GAP_MS]),
     * and shortly after My list or "Loved it" changes here. A key added or deleted updates what the account can do.
     */
    @OptIn(FlowPreview::class)
    private fun watchTmdbAccount() {
        val account = tmdbAccount ?: return
        viewModelScope.launch { tmdb.keyMask.collect { account.onKeyChanged() } }
        viewModelScope.launch { refreshRequests.collect { syncTmdbAccount(ACCOUNT_SYNC_GAP_MS) } }
        viewModelScope.launch {
            settings.prefs.map { it.myListIds to it.lovedIds }
                .distinctUntilChanged()
                .debounce(ACCOUNT_SYNC_DEBOUNCE_MS)
                .collect { lists -> if (lists != syncedLists) syncTmdbAccount(0) }
        }
    }

    private suspend fun syncTmdbAccount(minGapMs: Long) {
        // The account syncs with the first profile only: another viewer's lists are theirs and stay on the TV.
        if (!settings.prefs.first().isFirstProfile) return
        val account = tmdbAccount ?: return
        if (account.state.value !is TmdbAccountRepository.State.SignedIn) return
        val full = (catalog.value as? CatalogState.Ready)?.catalog ?: return
        val result = account.sync(full, language.value, minGapMs) ?: return
        val prefs = settings.prefs.first()
        syncedLists = prefs.myListIds to prefs.lovedIds
        if (result.addedToMyList + result.addedToLoved + result.addedToWatched > 0) show(R.string.msg_tmdb_synced)
    }

    fun openTmdbAccount() = push(Screen.TmdbAccount)

    // The viewer's Stremio account --------------------------------------------------------------------------------------

    val stremioState: StateFlow<StremioRepository.State> =
        stremio?.state ?: MutableStateFlow(StremioRepository.State.SignedOut)

    /** My list and Watched as the last Stremio sync left them: changes the sync makes itself do not start another. */
    private var stremioSynced: Pair<List<String>, List<String>>? = null

    private fun watchStremio() {
        if (stremio == null) return
        // A first sync once the catalog is there (the sync needs it to know SCARY's films).
        viewModelScope.launch {
            catalog.first { it is CatalogState.Ready }
            syncStremio(0)
        }
        viewModelScope.launch { refreshRequests.collect { syncStremio(ACCOUNT_SYNC_GAP_MS) } }
        viewModelScope.launch {
            settings.prefs.map { it.myListIds to it.watchedIds }
                .distinctUntilChanged()
                .debounce(ACCOUNT_SYNC_DEBOUNCE_MS)
                .collect { lists -> if (lists != stremioSynced) syncStremio(0) }
        }
    }

    private suspend fun syncStremio(minGapMs: Long) {
        // As with TMDB: the first profile only.
        if (!settings.prefs.first().isFirstProfile) return
        val account = stremio ?: return
        if (!account.signedIn) return
        val full = (catalog.value as? CatalogState.Ready)?.catalog ?: return
        val result = account.sync(full, minGapMs) ?: return
        val prefs = settings.prefs.first()
        stremioSynced = prefs.myListIds to prefs.watchedIds
        if (result.addedToMyList + result.addedToWatched > 0) show(R.string.msg_stremio_synced)
    }

    fun openStremioAccount() = push(Screen.StremioAccount)

    fun startStremioSignIn() {
        stremio?.startSignIn { viewModelScope.launch { syncStremio(0) } }
    }

    fun cancelStremioSignIn() {
        stremio?.cancelSignIn()
    }

    fun stremioSyncNow() {
        viewModelScope.launch { syncStremio(0) }
    }

    fun stremioSignOut() {
        viewModelScope.launch {
            stremio?.signOut()
            stremioSynced = null
            show(R.string.stremio_signed_out_message)
        }
    }

    // Real-Debrid and the internal player -------------------------------------------------------------------------------

    /** Both of the viewer's accounts as one: each file and torrent goes to the account that holds it. */
    private val debrid: io.github.diamondrubinny.scary.data.DebridAccounts? =
        if (realDebrid == null && torBox == null) null else io.github.diamondrubinny.scary.data.DebridAccounts(realDebrid, torBox)

    val realDebridState: StateFlow<RealDebridRepository.State> =
        realDebrid?.state ?: MutableStateFlow(RealDebridRepository.State.SignedOut)

    private val _rdFiles = MutableStateFlow<RdFilesState>(RdFilesState.Idle)
    val rdFiles: StateFlow<RdFilesState> = _rdFiles.asStateFlow()

    /** The catalog's title index for recognising files, built once per catalog (off the main thread). */
    private var fileIndex: Pair<Catalog, FileMatch.Index>? = null

    private fun indexOf(catalog: Catalog): FileMatch.Index =
        fileIndex?.takeIf { it.first === catalog }?.second ?: FileMatch.Index(catalog.movies).also { fileIndex = catalog to it }

    /**
     * The film or series each of the viewer's files is, by file key: what the viewer said ([WatchStore.fileFilms]),
     * else the one film the file's name fits (two that fit are none: the viewer decides). Files that are none are absent.
     */
    val rdFileFilms: StateFlow<Map<String, Movie>> = combine(
        _rdFiles,
        shownCatalog,
        watchStore?.fileFilms ?: MutableStateFlow(emptyMap()),
    ) { files, state, corrections ->
        val catalog = (state as? CatalogState.Ready)?.catalog
        if (files !is RdFilesState.Ready || catalog == null) {
            emptyMap()
        } else {
            val index = indexOf(catalog)
            buildMap {
                for (file in files.files) {
                    val said = corrections[file.key]
                    val movie = when {
                        said == "" -> null
                        said != null -> catalog.movie(said)
                        else -> index.find(file.name).singleOrNull()
                    }
                    if (movie != null) put(file.key, movie)
                }
            }
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** Films a file may be, for the viewer to choose from when correcting its guess: the nearest titles first. */
    suspend fun rdFileCandidates(file: RealDebrid.RdFile): List<Movie> = withContext(Dispatchers.Default) {
        val catalog = visibleCatalog() ?: return@withContext emptyList()
        val index = indexOf(catalog)
        (index.find(file.name) + index.similar(file.name)).distinctBy { it.id }.take(CANDIDATES_SHOWN)
    }

    /** The viewer's word on which film a file is: a film id, "" for "not a film in the library", null to let SCARY guess. */
    fun setRdFileFilm(file: RealDebrid.RdFile, movieId: String?) {
        watchStore?.setFileFilm(file.key, movieId)
    }

    /** The viewer's files that are the film on screen, by movie id (the movie page's "Play from Real-Debrid"). */
    private val _rdMatches = MutableStateFlow<Pair<String, List<RealDebrid.RdFile>>?>(null)
    val rdMatches: StateFlow<Pair<String, List<RealDebrid.RdFile>>?> = _rdMatches.asStateFlow()

    private val _player = MutableStateFlow<PlayerSession?>(null)
    val player: StateFlow<PlayerSession?> = _player.asStateFlow()

    /** "Continue from 1:12:40, or from the start?" for a file with a saved spot. */
    private val _resumeChoice = MutableStateFlow<ResumeChoice?>(null)
    val resumeChoice: StateFlow<ResumeChoice?> = _resumeChoice.asStateFlow()

    /** The viewer's TorBox account (docs/TORBOX_PLAN.md); it connects as Real-Debrid does, so its state is the same type. */
    val torBoxState: StateFlow<RealDebridRepository.State> =
        torBox?.state ?: MutableStateFlow(RealDebridRepository.State.SignedOut)

    /** Real-Debrid's screen → TorBox account. Reached only from that screen, which the parental lock already guards. */
    fun openTorBox() {
        if (backStack.value.last() != Screen.RealDebrid) return
        push(Screen.TorBox)
        torBox?.refreshAccount()
    }

    fun torBoxSignIn() {
        torBox?.startSignIn()
    }

    fun torBoxCancelSignIn() {
        torBox?.cancelSignIn()
    }

    fun torBoxSignOut() {
        torBox?.signOut()
        // What was watched from the account goes with it; its files leave the list and the film pages at once.
        watchStore?.clear()
        _rdMatches.value = null
        if (debrid?.signedIn == true) loadRealDebridFiles(force = true) else _rdFiles.value = RdFilesState.Idle
    }

    /** Files already counted as watched in this player session (near the end), so it is said once. */
    private val markedWatched = HashSet<String>()

    /** Settings → Real-Debrid. Family night leaves personal files out, as it does every film without a fear level. */
    fun openRealDebrid() {
        if (latestPrefs?.familyNight == true) return show(R.string.rd_family_night)
        guard(null, GatedAction.RealDebrid)
    }

    fun realDebridSignIn() {
        realDebrid?.startSignIn()
    }

    fun realDebridCancelSignIn() {
        realDebrid?.cancelSignIn()
    }

    fun realDebridSignOut() {
        realDebrid?.signOut()
        // What was watched from the account goes with it.
        watchStore?.clear()
        _rdMatches.value = null
        // A TorBox account still connected keeps its files in the list.
        if (debrid?.signedIn == true) loadRealDebridFiles(force = true) else _rdFiles.value = RdFilesState.Idle
        show(R.string.rd_signed_out_message)
    }

    fun loadRealDebridFiles(force: Boolean = false) {
        val repository = debrid ?: return
        if (!repository.signedIn) return
        viewModelScope.launch {
            _rdFiles.value = RdFilesState.Loading
            _rdFiles.value = when (val files = repository.files(force)) {
                // A series' episodes together and in order, whichever torrents they came in (core Episodes).
                is RealDebridRepository.Files.Ready -> RdFilesState.Ready(Episodes.ordered(files.files) { Episodes.Item(it.key, it.name) })
                RealDebridRepository.Files.SignedOut -> RdFilesState.Idle
                RealDebridRepository.Files.Unreachable -> RdFilesState.Unreachable
            }
        }
    }

    // The sources feature (docs/TORRENT_SCRAPER_PLAN.md): only a build made with it shows the way in ---------------------

    private val _rdTorrents = MutableStateFlow(RdTorrentsState())
    val rdTorrents: StateFlow<RdTorrentsState> = _rdTorrents.asStateFlow()

    /** Real-Debrid → "Add a torrent". Personal files, so family night leaves it out and the parental lock asks. */
    fun openRdTorrents() {
        if (latestPrefs?.familyNight == true) return show(R.string.rd_family_night)
        if (debrid?.signedIn != true) return
        guard(null, GatedAction.RdTorrents)
    }

    fun refreshRdTorrents() {
        val repository = debrid ?: return
        viewModelScope.launch {
            val torrents = repository.recentTorrents()
            val active = repository.activeCount()
            // A season added an episode at a time is listed in the episodes' order.
            val listed = torrents?.let { all -> Episodes.ordered(all) { Episodes.Item("t:${it.id}:0", it.name) } }
            _rdTorrents.update { it.copy(torrents = listed ?: it.torrents.orEmpty(), unreachable = torrents == null, active = active ?: it.active) }
        }
    }

    /**
     * A release the viewer chose from their source. One that came as a .torrent file's address has that file asked
     * for at their own indexer first, for its hash (SourcesRepository.magnetOf); nothing is added without it.
     */
    fun pullRelease(release: io.github.diamondrubinny.scary.core.sources.Releases.Candidate, service: io.github.diamondrubinny.scary.data.DebridAccounts.Service? = null) {
        if (release.torrentLink == null) return pullMagnet(release.magnet.uri, service)
        val from = sources ?: return
        if (_rdTorrents.value.pull == RdPullState.Working) return
        _rdTorrents.update { it.copy(pull = RdPullState.Working) }
        pullWatch?.cancel()
        pullWatch = viewModelScope.launch {
            when (val file = from.magnetOf(release)) {
                is io.github.diamondrubinny.scary.data.SourcesRepository.FileResult.Missing ->
                    _rdTorrents.update { it.copy(pull = RdPullState.Failed(RealDebridRepository.PullError.NO_FILE, file.why)) }
                is io.github.diamondrubinny.scary.data.SourcesRepository.FileResult.Found -> {
                    _rdTorrents.update { it.copy(pull = RdPullState.Idle) }
                    pullMagnet(file.magnet.uri, service)
                }
            }
        }
    }

    /** The viewer's magnet link: added to their account, and played in SCARY's player as soon as it is ready. */
    /** The last magnet link sent, for "Add to the other account instead" after a refusal. */
    private var lastPull: String? = null

    /**
     * After one account refused a release, the viewer chose to add it to [service] instead. Never done without that
     * choice: one account's refusal is not a reason to use the other.
     */
    fun pullAgainTo(service: io.github.diamondrubinny.scary.data.DebridAccounts.Service) {
        val text = lastPull ?: return
        _rdTorrents.update { it.copy(pull = RdPullState.Idle) }
        pullMagnet(text, service)
    }

    fun pullMagnet(text: String, service: io.github.diamondrubinny.scary.data.DebridAccounts.Service? = null) {
        val repository = debrid ?: return
        if (_rdTorrents.value.pull == RdPullState.Working) return
        val magnet = Magnets.parse(text)
        if (magnet == null) {
            _rdTorrents.update { it.copy(pull = RdPullState.Invalid) }
            return
        }
        _rdTorrents.update { it.copy(pull = RdPullState.Working) }
        lastPull = text
        // The account chosen is offered first next time (a quick OK then goes where it went before).
        if (service != null) viewModelScope.launch { settings.setLastDebrid(service.name) }
        pullWatch?.cancel()
        pullWatch = viewModelScope.launch {
            // The account it goes to, as DebridAccounts.pull picks it, so a refusal names the right one.
            val target = service ?: repository.services.firstOrNull()
            val result = repository.pull(magnet, service)
            _rdTorrents.update {
                it.copy(
                    pull = when (result) {
                        is RealDebridRepository.Pull.Ready -> RdPullState.Idle
                        is RealDebridRepository.Pull.Downloading -> RdPullState.Downloading(result.progress)
                        is RealDebridRepository.Pull.Failed -> RdPullState.Failed(result.reason, result.detail, target)
                    },
                )
            }
            refreshRdTorrents()
            // Still on the screen the viewer asked from: a film must not start over something they moved on to.
            val screen = backStack.value.last()
            if (result is RealDebridRepository.Pull.Ready && (screen == Screen.RdTorrents || screen is Screen.RdSources)) {
                // Asked from a film's page: the file is that film, for its subtitles and "Continue watching".
                firstToPlay(result.files)?.let { playRealDebrid(it, movieId = (screen as? Screen.RdSources)?.movieId) }
            }
            if (result is RealDebridRepository.Pull.Downloading) playWhenFetched(repository, result.torrentId)
        }
    }

    /**
     * The file a torrent that just arrived starts with: a season's first episode not yet watched to the end (core
     * Episodes.whereToStart; the player then goes on episode after episode), else its main file, as for a film.
     */
    private fun firstToPlay(files: List<RealDebrid.RdFile>): RealDebrid.RdFile? =
        Episodes.whereToStart(files.map { Episodes.Item(it.key, it.name) }, ::finished)?.let { start -> files.firstOrNull { it.key == start.key } }
            ?: RealDebrid.mainFile(files)

    /** "… could not prepare this file", naming the account it is in (TorBox's with what TorBox answered). */
    private fun showPlayFailed(service: io.github.diamondrubinny.scary.data.DebridAccounts.Service, problem: String? = null) {
        when {
            service == io.github.diamondrubinny.scary.data.DebridAccounts.Service.REAL_DEBRID -> show(R.string.rd_play_failed)
            problem != null -> show(R.string.tb_play_failed_because, problem)
            else -> show(R.string.tb_play_failed)
        }
    }

    private fun serviceOfTorrent(id: String): io.github.diamondrubinny.scary.data.DebridAccounts.Service =
        if (io.github.diamondrubinny.scary.core.torbox.TorBox.parseStatusId(id) != null) io.github.diamondrubinny.scary.data.DebridAccounts.Service.TORBOX
        else io.github.diamondrubinny.scary.data.DebridAccounts.Service.REAL_DEBRID

    /** Whether the viewer watched [key] to the end (past the credits), by SCARY's own history of their files. */
    fun finished(key: String): Boolean {
        val entry = watchStore?.entry(key) ?: return false
        return entry.durationMs > 0 && entry.positionMs >= entry.durationMs * WatchHistory.FINISHED_FRACTION
    }

    /** The pull being waited for, so a new one (or leaving the screens) ends the wait. */
    private var pullWatch: Job? = null

    /**
     * A torrent Real-Debrid did not hold already: its progress is shown while the viewer stays on the screens they
     * asked from, and the film starts in SCARY's player by itself when Real-Debrid has it. Leaving the screens ends the
     * wait (the torrent stays in the account and plays from the list); so does [PULL_WATCH_MS].
     */
    private suspend fun playWhenFetched(repository: io.github.diamondrubinny.scary.data.DebridAccounts, torrentId: String) {
        val started = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - started < PULL_WATCH_MS) {
            delay(PULL_WATCH_POLL_MS)
            val screen = backStack.value.last()
            if (screen != Screen.RdTorrents && screen !is Screen.RdSources) return
            val status = repository.torrentStatus(torrentId) ?: continue
            when (status.state) {
                RealDebrid.TorrentState.READY -> {
                    _rdTorrents.update { it.copy(pull = RdPullState.Idle) }
                    refreshRdTorrents()
                    val file = repository.torrentVideos(torrentId)?.let(::firstToPlay)
                    if (file == null) showPlayFailed(serviceOfTorrent(torrentId)) else playRealDebrid(file, movieId = (screen as? Screen.RdSources)?.movieId)
                    return
                }
                RealDebrid.TorrentState.FAILED -> {
                    repository.deleteTorrent(torrentId)
                    _rdTorrents.update { it.copy(pull = RdPullState.Failed(RealDebridRepository.PullError.DEAD, service = serviceOfTorrent(torrentId))) }
                    refreshRdTorrents()
                    return
                }
                else -> _rdTorrents.update { it.copy(pull = RdPullState.Downloading(status.progress)) }
            }
        }
    }

    /** One of the viewer's files, deleted from their Real-Debrid account at their word (after a second "yes"). */
    fun deleteRdFile(file: RealDebrid.RdFile) {
        val repository = debrid ?: return
        viewModelScope.launch {
            val deleted = repository.deleteFile(file)
            show(if (deleted) R.string.rd_file_deleted else R.string.rd_file_delete_failed)
            if (deleted) {
                _rdMatches.value = null
                loadRealDebridFiles(force = true)
            }
        }
    }

    private var deletingAllRdFiles = false

    /** Every file in the viewer's list, deleted from their Real-Debrid account at their word (after two more "yes"). */
    fun deleteAllRdFiles() {
        val repository = debrid ?: return
        val files = (_rdFiles.value as? RdFilesState.Ready)?.files.orEmpty()
        if (files.isEmpty() || deletingAllRdFiles) return
        deletingAllRdFiles = true
        show(R.string.rd_delete_all_working)
        viewModelScope.launch {
            try {
                val failed = repository.deleteFiles(files)
                show(if (failed == 0) R.string.rd_delete_all_done else R.string.rd_delete_all_partial)
                _rdMatches.value = null
                loadRealDebridFiles(force = true)
            } finally {
                deletingAllRdFiles = false
            }
        }
    }

    /** The host of the viewer's indexer, or null when none is set. */
    val indexerHost: StateFlow<String?> = sources?.host ?: MutableStateFlow(null)

    private val _rdSearch = MutableStateFlow<RdSearchState>(RdSearchState.Idle)
    val rdSearch: StateFlow<RdSearchState> = _rdSearch.asStateFlow()

    /** "Search your indexer", from the torrents screen (already behind the parental lock). */
    fun openRdSources() {
        if (backStack.value.last() != Screen.RdTorrents) return
        _rdSearch.value = RdSearchState.Idle
        _rdTorrents.update { it.copy(pull = RdPullState.Idle) }
        push(Screen.RdSources())
    }

    /** "Find sources" on a film's page. The film's fear level decides whether the parental lock asks. */
    fun openSourcesFor(movie: Movie) {
        if (latestPrefs?.familyNight == true) return show(R.string.rd_family_night)
        if (debrid?.signedIn != true) return
        guard(movie, GatedAction.RdSourcesFor(movie))
    }

    /** The words a film is searched by when its number finds nothing: its original title and, for a film, its year. */
    fun sourceQuery(movieId: String): String =
        movieById(movieId)?.let { if (it.isSeries) it.title else "${it.title} ${it.year}" }.orEmpty()

    fun searchSources(query: String) {
        val repository = sources ?: return
        if (_rdSearch.value == RdSearchState.Loading) return
        // On a film's own search, with the words untouched, the film's IMDb number is asked for first.
        val film = (backStack.value.last() as? Screen.RdSources)?.movieId?.let(::movieById)
        val filmImdbId = film?.takeIf { !it.isSeries }?.imdbId?.takeIf { it.isNotBlank() }
        val own = film != null && query.trim() == sourceQuery(film.id)
        val imdbId = filmImdbId?.takeIf { own }
        // The film's own search shows only that film's releases; words the viewer typed are searched as words.
        val wanted = film?.takeIf { own }?.let { io.github.diamondrubinny.scary.core.sources.Relevance.Wanted(it.title, it.year, it.isSeries) }
        _rdSearch.value = RdSearchState.Loading
        viewModelScope.launch {
            // A stream add-on answers by film only, whatever the words say: it is asked for the page's film.
            _rdSearch.value = when (val result = repository.search(query, imdbId, filmImdbId, wanted)) {
                io.github.diamondrubinny.scary.data.SourcesRepository.Search.NeedsFilm -> RdSearchState.NeedsFilm
                is io.github.diamondrubinny.scary.data.SourcesRepository.Search.Ready -> RdSearchState.Ready(result.candidates)
                io.github.diamondrubinny.scary.data.SourcesRepository.Search.NotConfigured -> RdSearchState.Idle
                io.github.diamondrubinny.scary.data.SourcesRepository.Search.Unreachable -> RdSearchState.Unreachable
                io.github.diamondrubinny.scary.data.SourcesRepository.Search.Refused -> RdSearchState.Refused
                io.github.diamondrubinny.scary.data.SourcesRepository.Search.Unreadable -> RdSearchState.Unreadable
                io.github.diamondrubinny.scary.data.SourcesRepository.Search.TorOff -> RdSearchState.TorOff
            }
        }
    }

    /** Saves the indexer's address and key; the answer says what was wrong with them, if anything. */
    suspend fun saveIndexer(address: String, key: String): io.github.diamondrubinny.scary.data.SourcesRepository.SaveResult =
        sources?.save(address, key) ?: io.github.diamondrubinny.scary.data.SourcesRepository.SaveResult.STORAGE

    /** Whether each of the viewer's sources answers, and how fast: asked only when they press "Check the sources". */
    suspend fun checkSource(): List<io.github.diamondrubinny.scary.data.SourcesRepository.Check> = sources?.check().orEmpty()

    /** The viewer's sources, as they are shown: never a key. */
    val sourceLabels: StateFlow<List<String>> = sources?.labels ?: MutableStateFlow(emptyList())

    /** Whether searches go through the Tor app on this TV (docs/TOR_PLAN.md). */
    val sourcesThroughTor: StateFlow<Boolean> = sources?.tor ?: MutableStateFlow(false)

    fun setSourcesThroughTor(on: Boolean) {
        viewModelScope.launch {
            sources?.setTor(on)
            _rdSearch.value = RdSearchState.Idle
        }
    }

    /** Removes one source (its place in [sourceLabels]), or all of them with null. */
    fun removeSource(index: Int?) {
        viewModelScope.launch {
            sources?.remove(index)
            _rdSearch.value = RdSearchState.Idle
        }
    }

    fun removeIndexer() = removeSource(null)

    /** A finished torrent from the list, in the internal player. */
    fun playRdTorrent(id: String) {
        val repository = debrid ?: return
        viewModelScope.launch {
            val file = repository.torrentVideos(id)?.let(RealDebrid::mainFile)
            if (file == null) showPlayFailed(serviceOfTorrent(id)) else playRealDebrid(file, movieId = null)
        }
    }

    fun deleteRdTorrent(id: String) {
        val repository = debrid ?: return
        viewModelScope.launch {
            show(if (repository.deleteTorrent(id)) R.string.rd_torrent_deleted else R.string.rd_torrent_delete_failed)
            refreshRdTorrents()
        }
    }

    /** Looks through the viewer's own files for the film being opened; nothing is searched for anywhere else. */
    private fun findRealDebridFiles(movieId: String) {
        _rdMatches.value = null
        val repository = debrid ?: return
        val prefs = latestPrefs ?: return
        if (!repository.signedIn || !prefs.onlineEnabled || prefs.familyNight) return
        val movie = movieById(movieId) ?: return
        viewModelScope.launch {
            val matches = repository.filesFor(movie)
            if (matches.isNotEmpty()) _rdMatches.value = movieId to matches
        }
    }

    fun playRealDebrid(file: RealDebrid.RdFile, movieId: String?, startAtMs: Long? = null) {
        if (latestPrefs?.familyNight == true) return show(R.string.rd_family_night)
        // A file played from the Real-Debrid screen is the film SCARY (or the viewer) says it is, so its subtitles and
        // its place under "Continue watching" belong to that film.
        guard(null, GatedAction.PlayRealDebrid(file, movieId ?: rdFileFilms.value[file.key]?.id, startAtMs))
    }

    /** A file chosen to play: with a saved spot, the viewer picks where to start; otherwise from the start. */
    private fun startPlaying(file: RealDebrid.RdFile, movieId: String?, startAtMs: Long?) {
        val saved = watchStore?.entry(file.key)?.positionMs ?: 0L
        when {
            startAtMs != null -> play(file, movieId, startAtMs)
            saved > 0 -> _resumeChoice.value = ResumeChoice(file, movieId, saved)
            else -> play(file, movieId, 0L)
        }
    }

    /** "Continue from …" ([fromSpot]) or "From the start". */
    fun answerResume(fromSpot: Boolean) {
        val choice = _resumeChoice.value ?: return
        _resumeChoice.value = null
        play(choice.file, choice.movieId, if (fromSpot) choice.positionMs else 0L)
    }

    fun dismissResume() {
        _resumeChoice.value = null
    }

    /** The files behind the playing session's "Episodes" list; their links never leave this class. */
    private var episodeFiles: List<RealDebrid.RdFile> = emptyList()

    private fun play(file: RealDebrid.RdFile, movieId: String?, startAtMs: Long) {
        val repository = debrid ?: return
        viewModelScope.launch {
            val playable = repository.playable(file)
            if (playable == null) {
                showPlayFailed(repository.serviceOf(file), repository.torBoxLinkProblem())
                return@launch
            }
            movieId?.let { settings.pushRecent(it) }
            // The file is in the history from the start, so a spot can be marked at once.
            val old = watchStore?.entry(file.key)
            watchStore?.update { WatchHistory.progress(it, file.key, file.name, movieId, startAtMs, old?.durationMs ?: 0L, System.currentTimeMillis()) }
            // The next episode by its number (core Episodes), in this torrent or in another one of the same series,
            // in either account; for a film in parts, the next part.
            val all = (repository.files() as? RealDebridRepository.Files.Ready)?.files.orEmpty()
            val items = all.map { Episodes.Item(it.key, it.name) }
            val playing = Episodes.Item(file.key, file.name)
            val next = Episodes.next(playing, items)?.let { item -> all.firstOrNull { it.key == item.key } }
            // The player's "Episodes" list: the same series' episodes, in order, with how far each was watched.
            episodeFiles = Episodes.siblings(playing, items).mapNotNull { item -> if (item.key == file.key) file else all.firstOrNull { it.key == item.key } }
            val episodes = episodeFiles.map { other ->
                val number = Episodes.numberOf(other.name)
                val seen = watchStore?.entry(other.key)
                val watched = if (seen != null && seen.durationMs > 0) (seen.positionMs.toFloat() / seen.durationMs).coerceIn(0f, 1f) else 0f
                PlayerEpisode(other.key, other.name, number?.season ?: 0, number?.episode ?: 0, watched)
            }
            // The film SCARY knows this file for (its IMDb id is exact); else the file's name is read when subtitles are searched.
            val film = movieId?.let(::movieById)
            val online = subtitleRepository?.source(file.name, film?.imdbId?.takeIf { it.isNotBlank() }, film?.isSeries ?: false)
            // The rest of the season may not be in the account yet: the player offers to look for it.
            val more = Episodes.seasonQuery(file.name, film?.takeIf { it.isSeries }?.title)
            val session = PlayerSession(file.key, playable, movieId, startAtMs, next, file.subtitles, repository::subtitleFile, online, episodes, more)
            showPlayer(session)
        }
    }

    /**
     * The player's position, saved now and then and when it closes; near the end the film counts as watched. The file
     * is named by the player that reports it ([key], [movieId]), not looked up in the session on screen: a player says
     * its last word as it closes, and by then the session is gone (the spot of the last seconds was lost) or is
     * already the next episode's (the old episode's spot was written over the new one's).
     */
    fun onPlayerProgress(key: String, movieId: String?, positionMs: Long, durationMs: Long) {
        watchStore?.update { WatchHistory.progress(it, key, "", movieId, positionMs, durationMs, System.currentTimeMillis()) }
        if (movieId == null) return
        if (durationMs > 0 && positionMs >= durationMs * WatchHistory.FINISHED_FRACTION && markedWatched.add(key)) {
            viewModelScope.launch { settings.setWatched(movieId, watched = true) }
        }
    }

    /**
     * "Mark this spot" in the player. A spot within a few seconds of one already marked is that one; either way the
     * spot is marked now. False only when there is no history to mark it in.
     */
    fun addBookmark(positionMs: Long): Boolean {
        val session = _player.value ?: return false
        val store = watchStore ?: return false
        store.update { WatchHistory.addBookmark(it, session.key, positionMs, System.currentTimeMillis()) }
        return store.entry(session.key) != null
    }

    fun removeBookmark(positionMs: Long) {
        val session = _player.value ?: return
        watchStore?.update { WatchHistory.removeBookmark(it, session.key, positionMs) }
    }

    /**
     * The next episode (or the next part of a film), from where the viewer stopped in it (or its start). It belongs to
     * the same series as the one that just played, so its subtitles and "Continue watching" stay with that series.
     */
    fun playNext() {
        val session = _player.value ?: return
        val next = session.next ?: lateNext?.takeIf { it.first == session.key }?.second ?: return
        play(next, rdFileFilms.value[next.key]?.id ?: session.movieId, watchStore?.entry(next.key)?.positionMs ?: 0L)
    }

    /** The next episode found after the player opened (by [findNext]), with the key of the file it follows. */
    private var lateNext: Pair<String, RealDebrid.RdFile>? = null

    /**
     * The next episode when the player opened without one: the account's lists are kept for a few minutes, so an
     * episode added since (from "Find sources", or still downloading then) was not in them. They are asked for again
     * here, fresh. Null when there is still none, or the file is no episode.
     */
    suspend fun findNext(): RealDebrid.RdFile? {
        val session = _player.value ?: return null
        session.next?.let { return it }
        lateNext?.takeIf { it.first == session.key }?.let { return it.second }
        val repository = debrid ?: return null
        val all = (repository.files(force = true) as? RealDebridRepository.Files.Ready)?.files ?: return null
        // The player may have moved on while the lists were read.
        if (_player.value?.key != session.key) return null
        val playing = Episodes.Item(session.key, session.playable.title)
        val next = Episodes.next(playing, all.map { Episodes.Item(it.key, it.name) })?.let { item -> all.firstOrNull { it.key == item.key } }
        if (next != null) lateNext = session.key to next
        return next
    }

    /**
     * An episode chosen in the player's "Episodes" list: from where the viewer stopped in it, or from its start when
     * it was watched to the end.
     */
    fun playEpisode(key: String) {
        val session = _player.value ?: return
        if (key == session.key) return
        val file = episodeFiles.firstOrNull { it.key == key } ?: return
        val seen = watchStore?.entry(key)
        val finished = seen != null && seen.durationMs > 0 && seen.positionMs >= seen.durationMs * WatchHistory.FINISHED_FRACTION
        play(file, rdFileFilms.value[key]?.id ?: session.movieId, if (finished) 0L else seen?.positionMs ?: 0L)
    }

    /**
     * "Find more episodes" in the player's list: the player closes and the viewer's sources are searched for the
     * season ("Show S01"). Nothing is added to the account until the viewer picks a release. The parental lock was
     * already passed to play this series; family night still keeps sources closed.
     */
    fun findMoreEpisodes() {
        val session = _player.value ?: return
        val query = session.moreEpisodesQuery ?: return
        if (latestPrefs?.familyNight == true) return show(R.string.rd_family_night)
        val movieId = session.movieId?.takeIf { movieById(it)?.isSeries == true }
        onPlayerClosed()
        _rdSearch.value = RdSearchState.Idle
        _rdTorrents.update { it.copy(pull = RdPullState.Idle) }
        backStack.update { stack -> (if (stack.last() == Screen.Player) stack.dropLast(1) else stack) + Screen.RdSources(movieId, query) }
        if (indexerHost.value != null) searchSources(query)
    }

    /** The film a Brother night room is made for: the one playing, when SCARY knows its IMDb id. */
    fun togetherFilm(movieId: String?): io.github.diamondrubinny.scary.core.together.Together.Film? {
        val movie = movieId?.let(::movieById) ?: return null
        return movie.imdbId.takeIf { Regex("^tt\\d{7,9}$").matches(it) }?.let {
            io.github.diamondrubinny.scary.core.together.Together.Film(it, io.github.diamondrubinny.scary.core.together.Together.cleanText(movie.title, io.github.diamondrubinny.scary.core.together.Together.MAX_TITLE))
        }
    }

    /**
     * "Choose together" (docs/BROTHER_NIGHT_PLAN.md, section 11): the list the host's TV offers, from the films shown
     * here (films only, none seen, none the parental lock covers, none offered earlier this evening: [skip]).
     */
    fun togetherCandidates(seed: Long, skip: Set<String>): List<String> {
        val catalog = visibleCatalog() ?: return emptyList()
        val prefs = latestPrefs
        val watched = uiState.value.watchedIds
        val open = catalog.movies.filter { prefs == null || !ParentalGate.isLocked(prefs.parentalEnabled, isSessionUnlocked(), prefs.lockFromFear, it) }
        return io.github.diamondrubinny.scary.core.together.TogetherPick.candidates(open, skip + watched, seed)
    }

    /** A film of a "Choose together" list, by its IMDb id, as this TV shows it; null when its library lacks it. */
    fun togetherMovie(imdbId: String): Movie? = visibleCatalog()?.movies?.firstOrNull { it.imdbId == imdbId && !it.isSeries }

    /** The host chose a film together with the friend: its page opens here, to play it from this viewer's account. */
    fun openChosenFilm(movie: Movie) = openDetails(movie.id)

    /**
     * A friend's room was joined: their film's page opens here, with what to do next. Its sources are this viewer's
     * own; nothing is added to their account without their choice.
     */
    fun openTogetherFilm(film: io.github.diamondrubinny.scary.core.together.Together.Film, host: String) {
        show(R.string.together_joined_play, host)
        openDetails(Cinemeta.ID_PREFIX + film.imdbId)
    }

    fun onPlayerClosed() {
        episodeFiles = emptyList()
        _player.value = null
        markedWatched.clear()
    }

    /**
     * A card under "Continue watching", the movie page's "Continue from", or the Real-Debrid screen's list: the file is
     * looked up in the account again (its link is never kept), and plays from the saved spot, or the last spot marked.
     */
    fun continueWatching(entry: WatchEntry) {
        if (latestPrefs?.familyNight == true) return show(R.string.rd_family_night)
        val repository = debrid ?: return
        if (!repository.signedIn) return show(R.string.rd_continue_signed_out)
        viewModelScope.launch {
            when (val files = repository.files()) {
                is RealDebridRepository.Files.Ready -> {
                    val file = files.files.firstOrNull { it.key == entry.key }
                    if (file == null) {
                        watchStore?.update { WatchHistory.forget(it, entry.key) }
                        show(R.string.rd_file_gone)
                    } else {
                        val start = entry.positionMs.takeIf { it > 0 }
                            ?: entry.bookmarks.maxByOrNull { it.createdAt }?.positionMs
                            ?: 0L
                        playRealDebrid(file, entry.movieId, start)
                    }
                }
                RealDebridRepository.Files.SignedOut -> show(R.string.rd_continue_signed_out)
                RealDebridRepository.Files.Unreachable -> show(R.string.rd_unreachable)
            }
        }
    }

    /** Holding OK on a "Continue watching" card: it leaves the row (and its bookmarks go). */
    fun forgetWatching(entry: WatchEntry) {
        watchStore?.update { WatchHistory.forget(it, entry.key) }
        show(R.string.continue_removed)
    }

    /**
     * The menu on a "Continue watching" card (holding OK): the card leaves its row, and with [markWatched] its film
     * also counts as watched. A file of the viewer's own is forgotten (its saved spot goes with it); an item from the
     * Stremio account is only hidden here until it is played again, and stays as it is in Stremio.
     */
    fun finishContinue(item: ContinueItem, markWatched: Boolean) {
        val entry = item.entry
        if (entry.key.startsWith(STREMIO_ENTRY_PREFIX)) {
            watchStore?.dismissStremio(entry.key.removePrefix(STREMIO_ENTRY_PREFIX), System.currentTimeMillis())
        } else {
            watchStore?.update { WatchHistory.forget(it, entry.key) }
        }
        val movie = item.movie
        if (markWatched && movie != null) {
            // As on the film's page: marked, and a film from the web keeps its details so it can be shown as watched.
            viewModelScope.launch {
                settings.setWatched(movie.id, watched = true)
                savedMovies.save(movie, language.value, keptOnline())
            }
            show(R.string.continue_watched_removed)
        } else {
            show(R.string.continue_removed)
        }
    }

    /**
     * "Not for me" in the menu of a "Continue watching" card: for a film started and not worth finishing. The card
     * leaves its row as with "Only remove", and its film is marked "Not for me", so it is not suggested or shown in
     * the rows again. A file of the viewer's own stays in their account.
     */
    fun notForMeContinue(item: ContinueItem) {
        val movie = item.movie ?: return finishContinue(item, markWatched = false)
        val entry = item.entry
        if (entry.key.startsWith(STREMIO_ENTRY_PREFIX)) {
            watchStore?.dismissStremio(entry.key.removePrefix(STREMIO_ENTRY_PREFIX), System.currentTimeMillis())
        } else {
            watchStore?.update { WatchHistory.forget(it, entry.key) }
        }
        viewModelScope.launch {
            // Set, never toggled: a film already marked stays marked.
            settings.setRating(movie.id, Rating.NOT_FOR_ME)
            savedMovies.save(movie, language.value, keptOnline())
        }
        show(R.string.continue_not_for_me_removed)
    }

    /** "Clear watch history" on the Real-Debrid screen. */
    fun clearWatchHistory() {
        watchStore?.clear()
        show(R.string.rd_history_cleared)
    }

    /** The player's own settings that outlast a film: subtitle size, picture, night sound. */
    val playerSettings: WatchStore? get() = watchStore

    /** UI tests: plays a local file in the internal player, as a Real-Debrid file would. */
    @androidx.annotation.VisibleForTesting
    internal fun playForTest(session: PlayerSession) {
        watchStore?.update { WatchHistory.progress(it, session.key, session.playable.title, session.movieId, session.startAtMs, 0L, System.currentTimeMillis()) }
        showPlayer(session)
    }

    fun startTmdbSignIn() {
        tmdbAccount?.startSignIn { viewModelScope.launch { syncTmdbAccount(0) } }
    }

    fun cancelTmdbSignIn() {
        tmdbAccount?.cancelSignIn()
    }

    fun signOutOfTmdb() {
        viewModelScope.launch {
            tmdbAccount?.signOut()
            show(R.string.msg_tmdb_signed_out)
        }
    }

    fun syncTmdbNow() {
        viewModelScope.launch { syncTmdbAccount(0) }
    }

    /** Marks a movie as watched or not, from its page, and says which. Not PIN-gated: it opens nothing. */
    fun toggleWatched(movie: Movie, language: Language) {
        viewModelScope.launch {
            val watched = movie.id !in settings.prefs.first().watchedIds
            settings.setWatched(movie.id, watched)
            if (watched) savedMovies.save(movie, language, keptOnline())
            show(if (watched) R.string.msg_marked_watched else R.string.msg_unmarked_watched, movie.displayTitle(language))
        }
    }

    fun toggleAutoWatched() {
        viewModelScope.launch { settings.setAutoWatched(!settings.prefs.first().autoWatched) }
    }

    /**
     * Settings: Arab and Indian films hidden (as SCARY comes) or shown. Hidden takes effect at once; shown needs the
     * films read again, which starts right away.
     */
    fun toggleHiddenOrigins() {
        viewModelScope.launch {
            val hide = !settings.prefs.first().hideOrigins
            settings.setHideOrigins(hide)
            OriginFilter.enabled = hide
            // Pages loaded while scrolling are kept in memory: those too lose what is hidden now.
            if (hide) extraPages.update { pages -> pages.mapValues { (_, metas) -> OriginFilter.visible(metas) } }
            catalogRepository.askForFreshAll()
            refreshRequests.tryEmit(Unit)
            show(if (hide) R.string.msg_origins_hidden else R.string.msg_origins_shown)
        }
    }

    /** What the phone remote did with the viewer's backup, said on the TV; a restore can change the hidden films. */
    private fun onBackupEvent(event: BackupRepository.Event) {
        when (event) {
            BackupRepository.Event.Saved -> show(R.string.msg_backup_sent)
            is BackupRepository.Event.Restored -> {
                if (event.originsChanged) {
                    if (OriginFilter.enabled) extraPages.update { pages -> pages.mapValues { (_, metas) -> OriginFilter.visible(metas) } }
                    refreshRequests.tryEmit(Unit)
                }
                val added = event.added.myList + event.added.watched + event.added.rated + event.added.bucket
                if (added > 0) show(R.string.msg_restore_done, added.toString()) else show(R.string.msg_restore_nothing)
            }
        }
    }

    fun toggleHideWatched() {
        viewModelScope.launch { settings.setHideWatched(!settings.prefs.first().hideWatched) }
    }

    private fun cancelLaunch() {
        launchJob?.cancel()
        launchJob = null
        _launching.value = null
        bucketLaunch = null
    }

    fun onHomePressed() {
        // Home always lands on a clean home screen: no dialog left floating over it.
        dialogGeneration++
        cancelLaunch()
        _pinDialog.value = null
        _tmdbDialog.value = null
        _trailerIntro.value = false
        // Home lands on a clean screen. Coming back from SCARY Web with Home, this runs before onResumed asks its question.
        _bucketPrompt.value = null
        resetStack(listOf(Screen.Home))
        heroId.value = null
        lastFocusedKey = null
        picking.value = false
        _homeResets.update { it + 1 }
    }

    /** Adds or removes a movie from "My list" and says which happened. Not PIN-gated: it opens nothing. */
    fun toggleMyList(movie: Movie, language: Language) {
        viewModelScope.launch {
            val added = settings.toggleMyList(movie.id)
            if (Log.isLoggable(KEY_LOG_TAG, Log.DEBUG)) Log.d(KEY_LOG_TAG, "My list: ${movie.id} added=$added")
            if (added) savedMovies.save(movie, language, keptOnline())
            show(if (added) R.string.msg_my_list_added else R.string.msg_my_list_removed, movie.displayTitle(language))
        }
    }

    /** IMDb ids of the online movies on My list and Recently opened: their saved details must stay. */
    private suspend fun keptOnline(): Set<String> {
        val prefs = settings.prefs.first()
        return (prefs.myListIds + prefs.recentIds + prefs.bucketIds + prefs.reminders.map { it.id }).filter { it.startsWith(Cinemeta.ID_PREFIX) }.mapTo(HashSet()) { it.removePrefix(Cinemeta.ID_PREFIX) }
    }

    fun watch(movie: Movie) {
        bucketLaunch = null
        guard(movie, GatedAction.Watch(movie))
    }

    fun trailer(movie: Movie) = guard(movie, GatedAction.Trailer(movie))

    private fun movieById(id: String): Movie? = visibleCatalog()?.movie(id) ?: webMovieIfAllowed(id)

    /** Runs [action] now, or asks for the PIN first when the parental lock covers it. */
    private fun guard(movie: Movie?, action: GatedAction) {
        // Until the settings are read (the first moments after a start) nobody knows whether a lock is set. The action
        // waits for them and is judged then, instead of running as if there were no lock.
        val prefs = latestPrefs ?: run {
            viewModelScope.launch {
                val read = settings.prefs.first()
                if (latestPrefs == null) latestPrefs = read
                guard(movie, action)
            }
            return
        }
        val needsPin = ParentalGate.needsPin(prefs.parentalEnabled, isSessionUnlocked(), prefs.lockFromFear, movie)
        if (needsPin) _pinDialog.value = PinDialogState(PinStep.Verify(action)) else perform(action)
    }

    private fun perform(action: GatedAction) {
        when (action) {
            is GatedAction.Details -> {
                fillInIndexFilm(action.movieId)
                findRealDebridFiles(action.movieId)
                findFilmPeople(action.movieId)
                push(Screen.Details(action.movieId))
            }
            is GatedAction.Watch -> {
                viewModelScope.launch {
                    settings.pushRecent(action.movie.id)
                    savedMovies.save(action.movie, language.value, keptOnline())
                }
                // A series the viewer stopped in the middle of in Stremio opens on that episode.
                val episode = stremioLibrary.value.firstOrNull { it.imdbId == action.movie.imdbId }?.takeIf { it.offsetMs > 0 }?.videoId
                launchWithShiver(action.movie, Launcher.WATCH_APP_LABEL) { launcher.openInWatchApp(action.movie, episode) }
            }
            is GatedAction.Trailer -> report(launcher.openTrailer(action.movie))
            is GatedAction.SearchIn -> {
                viewModelScope.launch {
                    settings.pushRecent(action.movie.id)
                    // Online movies are kept, so Recently opened still finds them after they leave the online rows.
                    savedMovies.save(action.movie, language.value, keptOnline())
                }
                launchWithShiver(action.movie, action.app.label) {
                    launcher.searchIn(action.app.packageName, action.app.label, action.movie)
                }
            }
            is GatedAction.SearchEverywhere -> launchWithShiver(action.movie, GOOGLE_TV_LABEL) {
                launcher.searchEverywhere(action.movie, GOOGLE_TV_LABEL)
            }
            GatedAction.Settings -> push(Screen.Settings)
            GatedAction.RealDebrid -> {
                push(Screen.RealDebrid)
                realDebrid?.refreshAccount()
                loadRealDebridFiles()
            }
            is GatedAction.RdSourcesFor -> {
                _rdSearch.value = RdSearchState.Idle
                _rdTorrents.update { it.copy(pull = RdPullState.Idle) }
                push(Screen.RdSources(action.movie.id))
                if (indexerHost.value != null) searchSources(sourceQuery(action.movie.id))
            }
            GatedAction.RdTorrents -> {
                _rdTorrents.value = RdTorrentsState()
                push(Screen.RdTorrents)
                refreshRdTorrents()
            }
            is GatedAction.PlayRealDebrid -> startPlaying(action.file, action.movieId, action.startAtMs)
            is GatedAction.SwitchProfile -> switchProfile(action.profileId)
            is GatedAction.EditProfile -> changeProfiles(action.change)
        }
    }

    // VPN: SCARY is none, it only says whether one is on and opens the viewer's own VPN app ----------------------------

    /** True while the TV has a VPN network on. */
    val vpnActive: StateFlow<Boolean> = vpn?.active ?: MutableStateFlow(false)

    /** The VPN apps to offer; asked when the row is pressed, since apps come and go. */
    fun vpnApps(): List<io.github.diamondrubinny.scary.data.VpnWatcher.VpnApp> = vpn?.apps().orEmpty()

    /** Settings → VPN, with one app: it opens. With none, the viewer is told; with several, the screen asks which. */
    fun openVpnApp(app: io.github.diamondrubinny.scary.data.VpnWatcher.VpnApp? = null) {
        val chosen = app ?: vpnApps().singleOrNull()
        if (chosen == null) show(R.string.vpn_none_installed) else report(launcher.launchApp(chosen.packageName, chosen.label))
    }

    /** SCARY's own tunnel (docs/VPN_PLAN.md): its settings, and whether it is up. */
    val tunnelState: StateFlow<io.github.diamondrubinny.scary.data.VpnRepository.State> =
        tunnel?.state ?: MutableStateFlow(io.github.diamondrubinny.scary.data.VpnRepository.State.None)

    val vpnKillSwitch: StateFlow<Boolean> = tunnel?.killSwitch ?: MutableStateFlow(false)

    /** What Android wants shown before SCARY may open a VPN, the first time; null when the viewer already agreed. */
    fun vpnConsent(): android.content.Intent? = tunnel?.consentIntent()

    fun connectVpn() {
        viewModelScope.launch { tunnel?.connect() }
    }

    fun disconnectVpn() {
        viewModelScope.launch { tunnel?.disconnect() }
    }

    fun removeVpnSettings() {
        viewModelScope.launch { tunnel?.remove() }
    }

    fun setVpnKillSwitch(on: Boolean) {
        tunnel?.setKillSwitch(on)
    }

    // Profiles (docs/PROFILES_PLAN.md) --------------------------------------------------------------------------------

    /** "Who is watching?", from the top bar, the settings, or by itself at start when the TV has several viewers. */
    fun openProfiles() = push(Screen.Profiles)

    /**
     * The viewer chose a profile. Leaving a gentle one asks for the PIN every time, when one is set: the unlock a
     * parent gave a while ago must not let a child walk out of it.
     */
    fun chooseProfile(id: String) {
        val prefs = latestPrefs ?: return
        when {
            id == prefs.activeProfileId -> resetStack(listOf(Screen.Home))
            prefs.activeProfile.gentle && prefs.parentalEnabled -> _pinDialog.value = PinDialogState(PinStep.Verify(GatedAction.SwitchProfile(id)))
            else -> switchProfile(id)
        }
    }

    private fun switchProfile(id: String) {
        viewModelScope.launch {
            settings.setActiveProfile(id)
            // Another person is at the TV: what the PIN opened for the last one closes.
            unlockExpiry?.cancel()
            unlockExpiry = null
            sessionUnlocked.value = false
            _rdMatches.value = null
            resetStack(listOf(Screen.Home))
        }
    }

    /** Adding, changing or removing a profile: with a PIN set, it is asked first (a child must not un-gentle theirs). */
    fun editProfiles(change: ProfileChange) {
        val action = GatedAction.EditProfile(change)
        if (latestPrefs?.parentalEnabled == true) _pinDialog.value = PinDialogState(PinStep.Verify(action)) else perform(action)
    }

    private fun changeProfiles(change: ProfileChange) {
        viewModelScope.launch {
            when (change) {
                is ProfileChange.Add -> if (settings.addProfile(change.name, change.colour, change.gentle) == null) show(R.string.profile_bad_name)
                is ProfileChange.Update -> if (!settings.updateProfile(change.id, change.name, change.colour, change.gentle)) show(R.string.profile_bad_name)
                is ProfileChange.Remove -> if (settings.removeProfile(change.id)) {
                    watchStore?.removeProfile(Profiles.suffix(change.id))
                    show(R.string.profile_removed)
                }
            }
        }
    }

    private fun isSessionUnlocked(): Boolean {
        if (sessionUnlocked.value && !ParentalGate.stillUnlocked(unlockedAtMillis, System.currentTimeMillis())) {
            sessionUnlocked.value = false
        }
        return sessionUnlocked.value
    }

    /** Called when the launcher leaves the screen: the next protected action asks for the PIN again. */
    fun onBackgrounded() {
        unlockExpiry?.cancel()
        unlockExpiry = null
        sessionUnlocked.value = false
        // The other app is in front (or SCARY was left before it opened): coming back shows SCARY, not the shiver
        // screen, and nothing opens by surprise later.
        cancelLaunch()
    }

    fun startPinSetup() {
        _pinDialog.value = PinDialogState(PinStep.Create)
    }

    fun dismissPin() {
        dialogGeneration++
        _pinDialog.value = null
        bucketLaunch = null
    }

    fun submitPin(pin: String) {
        val dialog = _pinDialog.value ?: return
        if (dialog.busy) return
        when (val step = dialog.step) {
            PinStep.Create -> _pinDialog.value = if (PinHasher.isValidFormat(pin)) {
                PinDialogState(PinStep.Confirm(pin))
            } else {
                dialog.copy(error = R.string.pin_error_format)
            }
            is PinStep.Confirm -> {
                if (pin != step.firstEntry) {
                    _pinDialog.value = PinDialogState(PinStep.Create, error = R.string.pin_error_mismatch)
                    return
                }
                _pinDialog.value = dialog.copy(busy = true)
                val generation = dialogGeneration
                viewModelScope.launch {
                    val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin) }
                    if (generation != dialogGeneration) return@launch
                    settings.setPin(hash)
                    unlockSession()
                    _pinDialog.value = null
                    show(R.string.msg_pin_set)
                }
            }
            is PinStep.Verify -> verify(pin, step.action, dialog)
        }
    }

    private fun verify(pin: String, action: GatedAction, dialog: PinDialogState) {
        val prefs = latestPrefs ?: return
        val stored = prefs.pinHash
        if (stored == null) {
            // The lock was turned off while the dialog was open.
            _pinDialog.value = null
            perform(action)
            return
        }
        val now = System.currentTimeMillis()
        if (PinLockout.remainingWaitMillis(prefs.lockout, now) > 0) {
            // The wait itself (lockedUntilMillis) is what the dialog shows, counting down.
            _pinDialog.value = dialog.copy(error = null, lockedUntilMillis = prefs.lockout.lockedUntilMillis)
            return
        }
        _pinDialog.value = dialog.copy(busy = true, error = null)
        val generation = dialogGeneration
        viewModelScope.launch {
            val ok = withContext(Dispatchers.Default) { PinHasher.verify(pin, stored) }
            // A wrong PIN still counts toward the lockout even if the dialog was closed meanwhile.
            if (ok && generation != dialogGeneration) return@launch
            if (ok) {
                settings.setLockout(PinLockout.onSuccess())
                unlockSession()
                _pinDialog.value = null
                perform(action)
            } else {
                val next = PinLockout.onFailure(prefs.lockout, System.currentTimeMillis())
                settings.setLockout(next)
                if (generation != dialogGeneration) return@launch
                _pinDialog.value = dialog.copy(
                    busy = false,
                    error = if (next.lockedUntilMillis > 0) null else R.string.pin_error_wrong,
                    lockedUntilMillis = next.lockedUntilMillis,
                )
            }
        }
    }

    private fun unlockSession() {
        unlockedAtMillis = System.currentTimeMillis()
        sessionUnlocked.value = true
        // The unlock ends on its own after the window, even if nobody touches the remote: locked movies hide their art
        // again, and open settings close.
        unlockExpiry?.cancel()
        unlockExpiry = viewModelScope.launch {
            delay(ParentalGate.UNLOCK_WINDOW_MS)
            lockSession()
        }
    }

    /** Ends the PIN unlock. Settings need the PIN, so when the lock is on they close as well. */
    private fun lockSession() {
        unlockExpiry?.cancel()
        unlockExpiry = null
        sessionUnlocked.value = false
        if (latestPrefs?.parentalEnabled == true && Screen.Settings in backStack.value) {
            resetStack(listOf(Screen.Home))
        }
    }

    fun turnOffParental() {
        viewModelScope.launch {
            settings.clearPin()
            show(R.string.msg_pin_removed)
        }
    }

    fun cycleLockLevel() {
        val current = latestPrefs?.lockFromFear ?: SettingsRepository.DEFAULT_LOCK_FROM_FEAR
        viewModelScope.launch { settings.setLockFromFear(current % SettingsRepository.MAX_FEAR + 1) }
    }

    /** "…a1b2" when a TMDB key is saved, null otherwise. */
    val tmdbKeyMask: StateFlow<String?> = tmdb.keyMask

    private val _tmdbDialog = MutableStateFlow<TmdbDialogState?>(null)
    val tmdbDialog: StateFlow<TmdbDialogState?> = _tmdbDialog.asStateFlow()

    fun openTmdbDialog() {
        _tmdbDialog.value = TmdbDialogState()
    }

    fun dismissTmdbDialog() {
        dialogGeneration++
        _tmdbDialog.value = null
    }

    fun submitTmdbKey(input: String) {
        if (_tmdbDialog.value?.busy == true) return
        _tmdbDialog.value = TmdbDialogState(busy = true)
        val generation = dialogGeneration
        viewModelScope.launch {
            val result = tmdb.setKey(input)
            // A key that was verified is kept; only the dialog update is skipped if it was closed meanwhile.
            if (generation != dialogGeneration) return@launch
            if (result == TmdbKeyResult.SAVED) {
                _tmdbDialog.value = null
                show(R.string.msg_tmdb_saved)
            } else {
                _tmdbDialog.value = TmdbDialogState(result = result)
            }
        }
    }

    fun clearTmdbKey() {
        viewModelScope.launch {
            tmdb.clearKey()
            _tmdbDialog.value = null
            show(R.string.msg_tmdb_deleted)
        }
    }

    /** When the online rows were last read (wall clock), for Settings; null before any were. */
    val filmsReadAt: StateFlow<Long?> = cinemeta.rowsReadAt

    private var askedFreshAt = 0L

    /**
     * "Refresh films now" in Settings: the online rows are read again at once. Not more than once in two minutes, so a
     * held key does not hammer the service; the row's "last read" time changes when the new rows are in.
     */
    fun refreshFilmsNow() {
        if (latestPrefs?.onlineEnabled == false) return show(R.string.msg_refresh_offline)
        val now = android.os.SystemClock.elapsedRealtime()
        if (askedFreshAt != 0L && now - askedFreshAt < REFRESH_NOW_EVERY_MS) return show(R.string.msg_refresh_recent)
        askedFreshAt = now
        catalogRepository.askForFreshRows()
        refreshRequests.tryEmit(Unit)
        show(R.string.msg_refreshing)
    }

    fun toggleOnline() {
        val enabled = !(latestPrefs?.onlineEnabled ?: true)
        viewModelScope.launch { settings.setOnlineEnabled(enabled) }
    }

    private val _launcherStatus = MutableStateFlow(LauncherStatus(isDefaultHome = true, homeButtonServiceOn = false))

    /** Whether SCARY is the home screen, and whether the Home button service is on. Refreshed on every resume. */
    val launcherStatus: StateFlow<LauncherStatus> = _launcherStatus.asStateFlow()

    fun updateLauncherStatus(status: LauncherStatus) {
        _launcherStatus.value = status
    }

    fun showMessage(@StringRes text: Int) = show(text)

    fun toggleSounds() {
        val enabled = !(latestPrefs?.soundsEnabled ?: false)
        viewModelScope.launch { settings.setSoundsEnabled(enabled) }
    }

    fun openTile(tile: AppTile, settingsLabel: String) {
        when (tile) {
            is AppTile.Installed -> report(launcher.launchApp(tile.app.packageName, tile.app.label))
            is AppTile.Suggestion -> report(launcher.openStoreFor(tile.packageName, tile.label))
            is AppTile.Input -> report(launcher.openInput(tile.input))
            AppTile.AllApps -> openAllApps()
            AppTile.SetAsHome -> Unit // Needs an Activity result; ScaryRoot handles it.
            AppTile.SystemSettings -> report(launcher.openSystemSettings(settingsLabel))
        }
    }

    fun launchApp(app: InstalledApp) = report(launcher.launchApp(app.packageName, app.label))

    fun openAppInfo(app: InstalledApp) = report(launcher.openAppInfo(app.packageName, app.label))

    fun togglePinned(app: InstalledApp) {
        viewModelScope.launch { settings.togglePinned(app.packageName) }
    }

    fun movePinned(app: InstalledApp, delta: Int) {
        viewModelScope.launch { settings.movePinned(app.packageName, delta) }
    }

    fun toggleHidden(app: InstalledApp) {
        viewModelScope.launch { settings.toggleHidden(app.packageName) }
    }

    fun setNightMaxFear(level: Int) {
        viewModelScope.launch { settings.setNightMaxFear(level) }
    }

    fun toggleEffects() {
        viewModelScope.launch {
            val enabled = !settings.prefs.first().effectsEnabled
            settings.setEffectsEnabled(enabled)
            show(if (enabled) R.string.msg_effects_on else R.string.msg_effects_off)
        }
    }

    private val _trailerIntro = MutableStateFlow(false)

    /** The first-time explanation of trailers that play by themselves, before any of them reaches YouTube. */
    val trailerIntro: StateFlow<Boolean> = _trailerIntro.asStateFlow()

    private val _trailerAudible = MutableStateFlow(false)

    /** A trailer is playing with sound: the ambient sounds step aside meanwhile. */
    val trailerAudible: StateFlow<Boolean> = _trailerAudible.asStateFlow()

    // Back on the explanation puts it off until SCARY comes back to the front, rather than asking on every movie.
    private var trailerIntroPutOff = false

    fun requestTrailerIntro() {
        if (latestPrefs?.trailerIntroSeen != true && !trailerIntroPutOff) _trailerIntro.value = true
    }

    /** [play]: keep trailers playing by themselves; false turns them off. Either way the question is not asked again. */
    fun answerTrailerIntro(play: Boolean) {
        _trailerIntro.value = false
        viewModelScope.launch {
            settings.answerTrailerIntro(play)
            if (!play) show(R.string.msg_trailers_off)
        }
    }

    /** Debug builds (CI screenshots and tests): the explanation, whatever was answered before. */
    fun debugShowTrailerIntro() {
        _trailerIntro.value = true
    }

    /** Debug builds (CI screenshots): trailers on or off as if answered, so screenshots never catch one playing. */
    fun debugSetTrailers(enabled: Boolean) {
        viewModelScope.launch { settings.answerTrailerIntro(enabled) }
    }

    /** Back on the explanation: nothing plays, and it is asked again once SCARY comes back to the front. */
    fun dismissTrailerIntro() {
        trailerIntroPutOff = true
        _trailerIntro.value = false
    }

    fun setTrailerAudible(audible: Boolean) {
        _trailerAudible.value = audible
    }

    /** Changing the setting by hand also answers the first-time question. */
    fun toggleTrailerAutoplay() {
        viewModelScope.launch { settings.answerTrailerIntro(!settings.prefs.first().trailerAutoplay) }
    }

    fun toggleTrailerSound() {
        viewModelScope.launch { settings.setTrailerSound(!settings.prefs.first().trailerSound) }
    }

    fun toggleSeasonalRows() {
        viewModelScope.launch {
            settings.setSeasonalRows(!settings.prefs.first().seasonalRows)
        }
    }

    /**
     * Turning family night on also ends any PIN unlock, so turning it off again (in Settings) asks for the PIN.
     * Without a PIN, anyone can turn it off; the setting's note says so.
     */
    fun toggleFamilyNight() {
        viewModelScope.launch {
            val prefs = settings.prefs.first()
            val enabled = !prefs.familyNight
            settings.setFamilyNight(enabled)
            // With a PIN, family night is for handing over the remote: settings close, so turning it off (or removing
            // the lock) asks for the PIN again. Without one, the setting's note says anyone can turn it off.
            if (enabled) lockSession()
            _webSearch.value = WebSearchState()
            show(if (enabled) R.string.msg_family_on else R.string.msg_family_off)
        }
    }

    /** Picks a time budget, or clears it when the same one is chosen again. */
    fun toggleTimeBudget(selected: TimeBudget) {
        timeBudget.update { if (it == selected) null else selected }
    }

    /** "Loved it" on a film's page; pressed again, it is taken back. */
    fun toggleLoved(movie: Movie, language: Language) = rate(movie, Rating.LOVED, language)

    /** "Not for me" on a film's page: it is no longer suggested; pressed again, it is taken back. */
    fun toggleNotForMe(movie: Movie, language: Language) = rate(movie, Rating.NOT_FOR_ME, language)

    /**
     * OK on a poster in "What do you love?": loved, or taken back. No message for each pick: the screen's count and the
     * heart on the poster say it, and TalkBack reads both.
     */
    fun toggleLovedQuietly(movie: Movie) = rate(movie, Rating.LOVED, quiet = true)

    fun openTastePicker() = push(Screen.TastePicker)

    fun openHomeRows() = push(Screen.HomeRows)

    /**
     * Settings → Home screen rows: the fixed kinds, then every row the catalog holds now (films' and series'), each
     * with whether it shows ([off] holds the keys of the rows turned off).
     */
    fun rowChoices(off: Set<String>): List<RowChoice> {
        val fixed = listOf(
            HomeRowChoices.CONTINUE to R.string.row_continue, HomeRowChoices.STREMIO to R.string.row_stremio_continue,
            HomeRowChoices.NOW_OUT to R.string.row_now_out,
            HomeRowChoices.RECENT to R.string.row_recent, HomeRowChoices.MY_LIST to R.string.row_my_list,
            HomeRowChoices.BECAUSE to R.string.home_rows_because, HomeRowChoices.MOODS to R.string.row_moods,
            HomeRowChoices.TIME to R.string.row_time, HomeRowChoices.WATCHED to R.string.row_watched,
            HomeRowChoices.DIRECTORS to R.string.row_people_directors, HomeRowChoices.ACTORS to R.string.row_people_actors,
        ).map { (key, title) -> RowChoice(key, title, null, key !in off) }
        val collections = visibleCatalog()?.collections.orEmpty().distinctBy { it.id }.map { collection ->
            val key = HomeRowChoices.collectionKey(collection.id)
            RowChoice(key, null, collection, key !in off)
        }
        return fixed + collections
    }

    /** "Compact home screen": My list, Watched and the mood and time rows off together, or back on together. */
    fun toggleCompactHome() {
        viewModelScope.launch { settings.setHiddenRows(HomeRowChoices.compactToggled(settings.prefs.first().hiddenRows)) }
    }

    /** A row turned on or off; null turns every row back on. */
    fun toggleHomeRow(key: String?) {
        viewModelScope.launch {
            settings.setHiddenRows(if (key == null) emptySet() else HomeRowChoices.toggled(settings.prefs.first().hiddenRows, key))
        }
    }

    /** "Not now" on the home screen's invitation; settings still offer the picker. */
    fun dismissTasteInvite() {
        viewModelScope.launch { settings.setTasteInviteDismissed(true) }
    }

    /** "Done" in the picker: back where it was opened, saying the rows now follow the picks (once there are enough). */
    fun finishTastePicker() {
        val loved = latestPrefs?.lovedIds?.size ?: 0
        back()
        if (loved >= Personalize.MIN_HISTORY) show(R.string.msg_taste_sorted) else if (loved > 0) show(R.string.msg_taste_few)
    }

    /**
     * The picker's posters for one tab: the library's own (chosen by hand, so known) best rated first, then popular ones
     * from the web in the order they came. Films marked "Not for me" stay out; family night's limits apply as everywhere.
     */
    fun tasteCandidates(kind: MediaKind): List<Movie> {
        val catalog = (shownCatalog.value as? CatalogState.Ready)?.catalog ?: return emptyList()
        val disliked = latestPrefs?.dislikedIds?.toHashSet().orEmpty()
        val state = uiState.value
        val ofKind = catalog.ofKind(kind).movies.filter { it.id !in disliked && !state.isLocked(it) }
        val (curated, online) = ofKind.partition { it.curated }
        return (curated.sortedByDescending { it.imdbRating ?: 0.0 } + online).take(MAX_TASTE_CANDIDATES)
    }

    /** "Look for updates by itself" in settings. */
    fun toggleAutoUpdateCheck() {
        viewModelScope.launch {
            val prefs = settings.prefs.first()
            settings.setAutoUpdateCheck(!prefs.autoUpdateCheck)
        }
    }

    // AI --------------------------------------------------------------------------------------------------------------

    /** The four AI features (see AiAssistant); null only in tests built without AI. */
    val ai: AiAssistant? = aiRepository?.let { repository -> AiAssistant(repository, settings, viewModelScope, ::aiContext) }

    /**
     * What the AI may choose from now: what this screen may show (family night, the parental lock and "Not for me"
     * applied), the current tab's kind first, and the taste worked out on the TV. The open chat is off while the
     * parental lock or family night is on.
     */
    private fun aiContext(): AiContext? {
        val shown = visibleCatalog() ?: return null
        val prefs = latestPrefs ?: return null
        val state = uiState.value
        val disliked = prefs.dislikedIds.toHashSet()
        val everything = shown.movies.filter { it.id !in disliked && !state.isLocked(it) }
        return AiContext(
            shelf = everything.filter { it.kind == tab.value }.ifEmpty { everything },
            everything = everything,
            taste = Personalize.taste(shown::movie, prefs.watchedIds, prefs.lovedIds, prefs.dislikedIds),
            watched = prefs.watchedIds.toHashSet(),
            language = language.value,
            chatBlocked = prefs.familyNight || prefs.parentalEnabled,
        )
    }

    /** "Ask SCARY" (the top bar's button, or a chip on the home screen: asked at once). */
    fun openAsk(chip: AiChip? = null, query: String? = null, chat: Boolean = false) {
        if (chip != null && query != null) ai?.recommend(query, chip)
        push(Screen.Ask(chat))
    }

    /** Suggestions or chat on the "Ask SCARY" screen: the same place in the back stack. */
    fun setAskTab(chat: Boolean) {
        backStack.update { stack -> if (stack.last() is Screen.Ask) stack.dropLast(1) + Screen.Ask(chat) else stack }
    }

    fun setAiEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setAiEnabled(enabled) }
    }

    fun setAiProvider(provider: AiProvider) {
        viewModelScope.launch { settings.setAiProvider(provider) }
    }

    fun setAiModel(provider: AiProvider, model: String?) {
        viewModelScope.launch { settings.setAiModel(provider, model) }
    }

    fun setAiShareTaste(enabled: Boolean) {
        viewModelScope.launch { settings.setAiShareTaste(enabled) }
    }

    fun setAiHomeRow(enabled: Boolean) {
        viewModelScope.launch { settings.setAiHomeRow(enabled) }
    }

    /** A custom OpenAI-compatible address; false when it is not plain HTTPS. */
    fun setAiCustomUrl(input: String): Boolean {
        val url = AiProvider.customChatUrl(input) ?: return false
        viewModelScope.launch {
            settings.setAiCustomUrl(url)
            settings.setAiModel(AiProvider.CUSTOM, null)
        }
        return true
    }

    suspend fun aiModels(provider: AiProvider): List<String> = aiRepository?.models(provider).orEmpty()

    fun aiKeyMask(provider: AiProvider): String? = aiRepository?.keyMask(provider)

    /** A key typed on the TV: checked with the service, then kept (and that service chosen). */
    suspend fun saveAiKey(provider: AiProvider, key: String): AiRepository.KeyResult {
        val result = aiRepository?.saveKey(provider, key) ?: return AiRepository.KeyResult.STORAGE
        if (result == AiRepository.KeyResult.SAVED) {
            settings.setAiProvider(provider)
            show(R.string.msg_ai_key_saved, provider.displayName)
        }
        return result
    }

    fun deleteAiKey(provider: AiProvider) {
        aiRepository?.deleteKey(provider)
        show(R.string.msg_ai_key_deleted)
    }

    fun deleteAllAiKeys() {
        aiRepository?.deleteAllKeys()
        viewModelScope.launch { settings.setAiProvider(AiProvider.DEFAULT) }
        show(R.string.msg_ai_keys_deleted)
    }

    /** A key pasted on the phone ("service\nkey"); the phone gets the outcome. */
    suspend fun remoteAiKey(input: String): String {
        val provider = AiProvider.fromKey(input.substringBefore('\n').trim())
            ?.takeIf { it.needsKey || it == AiProvider.CUSTOM } ?: return "ai_invalid"
        return when (saveAiKey(provider, input.substringAfter('\n', ""))) {
            AiRepository.KeyResult.SAVED -> "ai_saved"
            AiRepository.KeyResult.INVALID -> "ai_invalid"
            AiRepository.KeyResult.REJECTED -> "ai_rejected"
            AiRepository.KeyResult.UNREACHABLE -> "ai_unreachable"
            AiRepository.KeyResult.STORAGE -> "ai_storage"
        }
    }

    /** "Clear recently opened" in settings. Watched, My list and the ratings stay. */
    fun clearRecent() {
        viewModelScope.launch {
            settings.clearRecent()
            show(R.string.msg_recent_cleared)
        }
    }

    private fun rate(movie: Movie, rating: Rating, language: Language? = null, quiet: Boolean = false) {
        viewModelScope.launch {
            val prefs = settings.prefs.first()
            val current = when (movie.id) {
                in prefs.lovedIds -> Rating.LOVED
                in prefs.dislikedIds -> Rating.NOT_FOR_ME
                else -> null
            }
            val next = rating.takeIf { it != current }
            settings.setRating(movie.id, next)
            if (!quiet) show(
                when (next) {
                    Rating.LOVED -> R.string.msg_loved
                    Rating.NOT_FOR_ME -> R.string.msg_not_for_me
                    null -> R.string.msg_rating_cleared
                },
            )
        }
    }

    /** The sleep timer was started (ending at [endsAtMillis]) or turned off (null), by ScaryRoot through SleepTimer. */
    fun setSleepAt(endsAtMillis: Long?) {
        viewModelScope.launch { settings.setSleepAt(endsAtMillis) }
    }

    fun openStats() = push(Screen.Stats)

    // Phone remote --------------------------------------------------------------------------------------------------

    fun openPhoneRemote() = push(Screen.PhoneRemote)

    /** The phone's Back: closes the dialog on top, if any (dialogs have windows of their own, out of a key's reach). */
    fun closeTopDialog(): Boolean = when {
        _bucketPrompt.value != null -> { dismissBucketPrompt(); true }
        _pinDialog.value != null -> { dismissPin(); true }
        _tmdbDialog.value != null -> { dismissTmdbDialog(); true }
        _trailerIntro.value -> { dismissTrailerIntro(); true }
        else -> false
    }

    /**
     * A search typed on the phone: the TV shows it on its search screen, and the phone gets the matches to open (the
     * library's at once, the web's when they arrive, within a few seconds). Family night's limits apply, as on the TV.
     */
    suspend fun remoteSearch(text: String): List<PhoneRemoteServer.Result> {
        val query = text.trim().take(MAX_QUERY_LENGTH)
        resetStack(listOf(Screen.Home, Screen.Search))
        // The TV shows what the phone lists: a filter left on from an earlier search would hide some of it.
        _searchFilter.value = SearchFilter.NONE
        setSearchQuery(query)
        val library = withContext(Dispatchers.Default) { Search.query(uiState.value.movies, query, limit = REMOTE_RESULTS) }
        val web = withTimeoutOrNull(REMOTE_WEB_WAIT_MS) {
            webSearch.first { it.query == query.trim() && !it.loading }
        }?.results.orEmpty()
        val lang = language.value
        return (library + web).distinctBy { it.id }.take(REMOTE_RESULTS)
            .map { PhoneRemoteServer.Result(it.id, it.displayTitle(lang), it.yearsLabel) }
    }

    /** A film or series picked on the phone; false when SCARY does not know it (or no longer shows it). */
    fun remoteOpen(id: String): Boolean {
        if (movieById(id) == null) return false
        openDetails(id)
        return true
    }

    /** A TMDB key pasted on the phone: checked and stored as from the key dialog; the phone gets the outcome. */
    suspend fun remoteTmdbKey(input: String): String = when (tmdb.setKey(input)) {
        TmdbKeyResult.SAVED -> {
            _tmdbDialog.value = null
            show(R.string.msg_tmdb_saved)
            "tmdb_saved"
        }
        TmdbKeyResult.INVALID_FORMAT -> "tmdb_invalid"
        TmdbKeyResult.REJECTED -> "tmdb_rejected"
        TmdbKeyResult.UNREACHABLE -> "tmdb_unreachable"
        TmdbKeyResult.STORAGE_FAILED -> "tmdb_storage"
    }

    /** Films or series on the home screen. The rows start again from the top and the hero shows the tab's pick. */
    fun selectTab(kind: MediaKind) {
        if (tab.value == kind) return
        tab.value = kind
        heroId.value = null
        lastFocusedKey = null
    }

    // Bucket list -----------------------------------------------------------------------------------------------------

    private val _bucketPrompt = MutableStateFlow<BucketPrompt?>(null)

    /** The question shown on coming back from a bucket-list film; null when there is none. */
    val bucketPrompt: StateFlow<BucketPrompt?> = _bucketPrompt.asStateFlow()

    /** The bucket list's screen, or picking straight away while it is empty. */
    fun openBucket() {
        if (latestPrefs?.bucketIds.isNullOrEmpty()) {
            startPicking()
        } else {
            picking.value = false
            push(Screen.Bucket)
        }
    }

    /** Picking mode on the films tab: OK on a poster adds or removes it. Back or "Done" shows the list. */
    fun startPicking() {
        tab.value = MediaKind.MOVIE
        resetStack(listOf(Screen.Home))
        heroId.value = null
        lastFocusedKey = null
        picking.value = true
        _homeResets.update { it + 1 }
    }

    fun finishPicking() {
        picking.value = false
        resetStack(listOf(Screen.Home, Screen.Bucket))
    }

    /** A film in or out of the bucket list. Not a series (it has no end), and not a locked film. */
    /**
     * "Remind me" on a film that is not out yet: it will show in "Now out" once its day comes. A second press takes
     * the reminder off (also after the film is out, which takes it out of the row).
     */
    fun toggleReminder(movie: Movie, language: Language) {
        val title = movie.displayTitle(language)
        viewModelScope.launch {
            val current = settings.prefs.first().reminders
            val has = current.any { it.id == movie.id }
            val day = movie.comingOn(today())?.toEpochDay()
            // Already out and no reminder: there is nothing to wait for.
            if (!has && day == null) return@launch
            if (!has && Reminders.pruned(current, today().toEpochDay()).size >= Reminders.MAX) {
                show(R.string.msg_remind_full, Reminders.MAX.toString())
                return@launch
            }
            if (settings.toggleReminder(movie.id, day ?: 0L, today().toEpochDay())) {
                // Its details are kept, so it can be shown after it leaves the coming-soon row.
                savedMovies.save(movie, language, keptOnline())
                show(R.string.msg_remind_set, title)
            } else {
                show(R.string.msg_remind_off, title)
            }
        }
    }

    fun toggleBucket(movie: Movie, language: Language) {
        val title = movie.displayTitle(language)
        if (movie.isSeries) {
            show(R.string.msg_bucket_films_only)
            return
        }
        val prefs = latestPrefs
        if (prefs != null && ParentalGate.isLocked(prefs.parentalEnabled, isSessionUnlocked(), prefs.lockFromFear, movie)) {
            show(R.string.msg_bucket_locked, title)
            return
        }
        viewModelScope.launch {
            val before = settings.prefs.first().bucketIds
            if (movie.id !in before && before.size >= BucketList.MAX_SIZE) {
                show(R.string.msg_bucket_full, BucketList.MAX_SIZE.toString())
                return@launch
            }
            val after = settings.updateBucket { BucketList.toggle(it, movie.id) }
            val place = after.indexOf(movie.id)
            when {
                place >= 0 -> {
                    savedMovies.save(movie, language, keptOnline())
                    show(R.string.msg_bucket_added, title, (place + 1).toString())
                }
                // Not in before, still not in: the list filled up in between.
                movie.id !in before -> show(R.string.msg_bucket_full, BucketList.MAX_SIZE.toString())
                else -> show(R.string.msg_bucket_removed, title)
            }
        }
    }

    /** A film of the bucket list as it may be shown now (family night hides some); null when it is not available. */
    fun bucketMovie(id: String): Movie? = movieById(id)

    fun moveInBucket(id: String, by: Int) {
        viewModelScope.launch { settings.updateBucket { BucketList.move(it, id, by) } }
    }

    fun removeFromBucket(id: String) {
        viewModelScope.launch { settings.updateBucket { BucketList.remove(it, id) } }
    }

    fun clearBucket() {
        viewModelScope.launch {
            settings.updateBucket { emptyList() }
            settings.setBucketPlaying(null)
        }
        show(R.string.msg_bucket_cleared)
    }

    /** Opens the first film of the list in SCARY Web (through the PIN when it is locked); the rest follow on return. */
    fun startBucket() {
        val first = latestPrefs?.bucketIds.orEmpty().firstNotNullOfOrNull(::movieById)
        if (first == null) show(R.string.msg_bucket_empty) else playFromBucket(first)
    }

    /**
     * The bucket-list film being opened, until it really opens in SCARY Web (then it is stored as bucketPlaying). A PIN
     * left unanswered, a cancelled shiver or a missing SCARY Web leave nothing behind.
     */
    private var bucketLaunch: String? = null

    private fun playFromBucket(movie: Movie) {
        guard(movie, GatedAction.Watch(movie))
        bucketLaunch = movie.id
    }

    /**
     * Back from [current]: when it was watched to the end ([finished]) it leaves the list and the next one is offered;
     * back early, the viewer may return to it or go on. After the last film, a message says the list is done.
     */
    private suspend fun offerNextInBucket(current: Movie, finished: Boolean) {
        val list = if (finished) settings.updateBucket { BucketList.remove(it, current.id) } else settings.prefs.first().bucketIds
        val upcoming = if (finished) list else list.dropWhile { it != current.id }.drop(1)
        val next = upcoming.firstNotNullOfOrNull(::movieById)
        if (finished && next == null) {
            show(R.string.msg_bucket_done)
            return
        }
        _bucketPrompt.value = BucketPrompt(current, next, finished)
    }

    /** "Play the next one": a film left early is taken off the list first. */
    fun playNextInBucket() {
        val prompt = _bucketPrompt.value ?: return
        _bucketPrompt.value = null
        viewModelScope.launch {
            if (!prompt.finished) settings.updateBucket { BucketList.remove(it, prompt.current.id) }
            prompt.next?.let(::playFromBucket)
        }
    }

    /** Back to the film left early. */
    fun backToBucketFilm() {
        val prompt = _bucketPrompt.value ?: return
        _bucketPrompt.value = null
        playFromBucket(prompt.current)
    }

    /** "Not now": the list stays as it is, and "Start" goes on from its first film. */
    fun dismissBucketPrompt() {
        _bucketPrompt.value = null
    }

    /** Debug builds only (screenshots): the question as it shows after a film watched to the end. */
    fun debugBucketPrompt() {
        val films = visibleCatalog()?.ofKind(MediaKind.MOVIE)?.movies ?: return
        _bucketPrompt.value = BucketPrompt(films[0], films.getOrNull(1), finished = true)
    }

    /** Debug builds only (screenshots): a bucket list of the first three classics. */
    fun debugFillBucket() {
        val ids = visibleCatalog()?.ofKind(MediaKind.MOVIE)?.movies?.take(3)?.map { it.id } ?: return
        viewModelScope.launch { settings.updateBucket { ids } }
    }

    /**
     * "Your year in fear": this calendar year (films marked as watched with a date) and all time. Watched films no
     * longer in the library are left out of the details but still counted.
     */
    suspend fun fearStats(): Pair<FearStats, FearStats> {
        val prefs = settings.prefs.first()
        val year = today().year
        val inYear = { id: String -> prefs.watchedDays[id]?.let { LocalDate.ofEpochDay(it).year == year } == true }
        val thisYearIds = prefs.watchedIds.filter(inYear)
        // The whole library, not only what family night shows; a film no longer at hand still counts, without details.
        val whole = (catalog.value as? CatalogState.Ready)?.catalog?.let { raw ->
            withContext(Dispatchers.Default) { shown(raw, extraPages.value, prefs.onlineEnabled, familyNight = false) }
        }
        val lookUp = { id: String -> whole?.movie(id) ?: webMovies[id] }
        // A locked film, or any film on family night, is not named.
        val hideScariest = { stats: FearStats ->
            val scariest = stats.scariest
            if (scariest != null && (prefs.familyNight || ParentalGate.isLocked(prefs.parentalEnabled, isSessionUnlocked(), prefs.lockFromFear, scariest))) {
                stats.copy(scariest = null)
            } else {
                stats
            }
        }
        val thisYear = FearStats.of(thisYearIds.mapNotNull(lookUp), prefs.lovedIds.count(inYear)).copy(watchedCount = thisYearIds.size)
        val allTime = FearStats.of(prefs.watchedIds.mapNotNull(lookUp), prefs.lovedIds.size).copy(watchedCount = prefs.watchedIds.size)
        return hideScariest(thisYear) to hideScariest(allTime)
    }

    /** Picks a mood, or clears it when the same mood is chosen again. */
    fun toggleMood(selected: Mood) {
        mood.update { if (it == selected) null else selected }
    }

    /** Picks a decade (1980 for the 1980s), or clears it when the same one is chosen again. */
    fun toggleDecade(selected: Int) {
        decade.update { if (it == selected) null else selected }
    }

    /**
     * After a crash loop: turns off the heavier parts (fog, grain, animations, sounds) for now and says so; the next
     * normal start turns them back on ([leaveSafeMode]).
     */
    fun enterSafeMode() {
        viewModelScope.launch {
            settings.enterSafeMode()
            show(R.string.msg_safe_mode)
        }
    }

    /** A normal start: what safe mode turned off comes back, and a message says so. */
    fun leaveSafeMode() {
        viewModelScope.launch {
            if (settings.leaveSafeMode()) show(R.string.msg_safe_mode_over)
        }
    }

    fun consumeMessage(id: Long) {
        _message.update { if (it?.id == id) null else it }
    }

    private fun report(result: LaunchResult) {
        when (result) {
            LaunchResult.Opened -> Unit
            is LaunchResult.OpenedAppOnly -> show(R.string.msg_app_only, result.appLabel, result.movieTitle)
            is LaunchResult.OpenedStoreInstead -> show(R.string.msg_not_installed_store, result.appLabel)
            is LaunchResult.OpenedPageInstead -> show(R.string.msg_not_installed_page, result.appLabel)
            is LaunchResult.PageElsewhere -> _message.value = UserMessage(++nextMessageId, R.string.msg_not_installed_elsewhere, listOf(result.appLabel, result.address), qr = "https://" + result.address)
            is LaunchResult.Failed -> show(R.string.msg_open_failed, result.targetLabel)
        }
    }

    private fun show(@StringRes text: Int, vararg args: String) {
        _message.value = UserMessage(++nextMessageId, text, args.toList())
    }

    // Last in the class: the work it starts runs at once on the main thread (Main.immediate) and can reach any field
    // before its first suspension, so every field must be initialized by then.
    init {
        loadCatalog()
        refreshApps()
        viewModelScope.launch { settings.prefs.collect { latestPrefs = it } }
        // "Continue watching" follows the viewer on screen.
        viewModelScope.launch {
            settings.prefs.map { it.activeProfileId }.distinctUntilChanged().collect { watchStore?.useProfile(Profiles.suffix(it)) }
        }
        // A TV with several viewers asks who is watching when SCARY starts; with one, nothing is asked.
        viewModelScope.launch { if (settings.prefs.first().profiles.size >= 2) push(Screen.Profiles) }
        backups?.let { repository -> viewModelScope.launch { repository.events.collect(::onBackupEvent) } }
    }

    companion object {
        private const val TAG = "HomeViewModel"

        /** The top bar's places that are screens of their own: see [pushPlace]. */
        private val BAR_PLACES: Set<Screen> = setOf(Screen.People, Screen.Browse, Screen.MyList, Screen.FilmSeriesList)
        /** Off unless "setprop log.tag.ScaryKeys DEBUG", as in FocusSurface: lets a failed UI test show what happened. */
        private const val KEY_LOG_TAG = "ScaryKeys"
        private const val STOP_TIMEOUT_MS = 5_000L

        /** How long a torrent Real-Debrid is fetching is waited for, to play it when it is ready, and how often it is asked. */
        private const val PULL_WATCH_MS = 30 * 60_000L
        private const val PULL_WATCH_POLL_MS = 5_000L
        /** How often to look whether online data is old while SCARY stays on screen; a look fetches only what is due. */
        private const val REFRESH_CHECK_MS = 30 * 60_000L
        private const val REFRESH_NOW_EVERY_MS = 2 * 60_000L

        /** A sync with the TMDB account when SCARY is back on screen, at most this often. */
        private const val ACCOUNT_SYNC_GAP_MS = 15 * 60_000L

        /** A change to My list or "Loved it" goes to the account this long after the last one (several in a row: once). */
        private const val ACCOUNT_SYNC_DEBOUNCE_MS = 5_000L
        private const val LAUNCH_SHIVER_MS = 1_600L
        private const val MAX_EMPTY_PAGES = 12

        /** A library category's pages in [extraPages], next to the online rows' ids. */
        private const val CATEGORY_PREFIX = "cat:"
        private const val TMDB_CATEGORY_PREFIX = "tcat:"
        private const val MAX_TASTE_CANDIDATES = 120

        /** A "Continue in Stremio" card's key: this, then the IMDb id. */
        private const val STREMIO_ENTRY_PREFIX = "s:"
        private const val CANDIDATES_SHOWN = 8

        /** How much the taste may move a film in "More like this": up to one shared genre's worth. */
        private const val TASTE_WEIGHT = 1.5
        private const val TASTE_CAP = 4.0
        private const val REMOTE_RESULTS = 15
        private const val REMOTE_WEB_WAIT_MS = 5_000L
        private const val GOOGLE_TV_LABEL = "Google TV"
        private const val LAUNCH_STILL_MS = 400L
        private const val LAUNCH_CLEAR_MS = 1_500L
        private const val MAX_QUERY_LENGTH = 80
        private const val MAX_PERSON_NAME = 80

        /** A name is looked up among the people once the typing pauses, not at each letter. */
        private const val SEARCH_PEOPLE_DEBOUNCE_MS = 250L

        /** The fewest people a row of the home screen is shown for, and where the two rows go among the rows of films. */
        private const val MIN_PEOPLE_ROW = 6
        private const val DIRECTORS_AFTER_ROW = 2
        private const val ACTORS_AFTER_ROW = 5

        /** A person's id in the people index: Wikidata's. */
        private val PERSON_ID = Regex("^Q[1-9][0-9]{0,11}$")
        private const val WEB_SEARCH_DELAY_MS = 700L
        /** Index films added to each library subgenre row. */
        private const val INDEX_PER_ROW = 40

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    container.catalogRepository,
                    container.appsRepository,
                    container.settingsRepository,
                    container.launcher,
                    container.tmdbRepository,
                    container.savedMoviesRepository,
                    container.cinemetaRepository,
                    container.regionDetector,
                    container.tvInputsRepository,
                    container.networkWatcher.online,
                    container.tmdbAccount,
                    container.aiRepository,
                    container.realDebrid,
                    container.watchStore,
                    container.stremio,
                    container.subtitleRepository,
                    container.backups,
                    sources = container.sources,
                    vpn = container.vpnWatcher,
                    tunnel = container.vpn,
                    torBox = container.torBox,
                    together = container.together,
                )
            }
        }
    }
}

/** What the home screen is built from besides the catalog and the viewer's choices. */
private data class HomeSources(
    val apps: List<InstalledApp>,
    val inputs: List<TvInput>,
    val history: List<WatchEntry>,
    val stremio: List<StremioItem>,
)
