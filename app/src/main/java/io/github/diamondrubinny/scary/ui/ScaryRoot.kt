// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.diamondrubinny.scary.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.diamondrubinny.scary.ui.fx.rememberAmbientTime
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.ui.player.clock
import io.github.diamondrubinny.scary.ui.stremio.StremioActions
import io.github.diamondrubinny.scary.ui.stremio.StremioAccountScreen
import io.github.diamondrubinny.scary.data.StremioRepository
import io.github.diamondrubinny.scary.ui.player.PlayerActions
import io.github.diamondrubinny.scary.ui.player.ResumeDialog
import io.github.diamondrubinny.scary.core.catalog.CatalogBrowse
import io.github.diamondrubinny.scary.core.player.WatchHistory
import io.github.diamondrubinny.scary.ScaryApplication
import io.github.diamondrubinny.scary.ai.AiState
import io.github.diamondrubinny.scary.ai.AiTask
import io.github.diamondrubinny.scary.core.ai.AiProvider
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.data.LanguageStore
import io.github.diamondrubinny.scary.data.RealDebridRepository
import io.github.diamondrubinny.scary.data.SettingsRepository
import io.github.diamondrubinny.scary.data.TmdbAccountRepository
import io.github.diamondrubinny.scary.launch.HomeButtonService
import io.github.diamondrubinny.scary.launch.HomeRole
import io.github.diamondrubinny.scary.remote.PhoneRemoteServer
import io.github.diamondrubinny.scary.system.SleepTimer
import io.github.diamondrubinny.scary.ui.ai.AiConsentDialog
import io.github.diamondrubinny.scary.ui.ai.AiKeyDialog
import io.github.diamondrubinny.scary.ui.ai.AiModelDialog
import io.github.diamondrubinny.scary.ui.ai.AiProviderDialog
import io.github.diamondrubinny.scary.ui.ai.AiUrlDialog
import io.github.diamondrubinny.scary.ui.ai.AskActions
import io.github.diamondrubinny.scary.ui.ai.AskScreen
import io.github.diamondrubinny.scary.ui.apps.AllAppsActions
import io.github.diamondrubinny.scary.ui.apps.AllAppsScreen
import io.github.diamondrubinny.scary.ui.bucket.BucketActions
import io.github.diamondrubinny.scary.ui.bucket.BucketPromptDialog
import io.github.diamondrubinny.scary.ui.bucket.BucketScreen
import io.github.diamondrubinny.scary.ui.components.LocalShowSeriesTag
import io.github.diamondrubinny.scary.ui.components.MessageBanner
import io.github.diamondrubinny.scary.ui.components.TopBar
import io.github.diamondrubinny.scary.ui.components.minutesLeft
import io.github.diamondrubinny.scary.ui.details.DetailsScreen
import io.github.diamondrubinny.scary.ui.details.LaunchOverlay
import io.github.diamondrubinny.scary.ui.fx.Atmosphere
import io.github.diamondrubinny.scary.ui.fx.MovieBackdrop
import io.github.diamondrubinny.scary.ui.home.AppTile
import io.github.diamondrubinny.scary.ui.home.CatalogStatusUi
import io.github.diamondrubinny.scary.ui.home.DocumentKind
import io.github.diamondrubinny.scary.ui.home.HomeActions
import io.github.diamondrubinny.scary.ui.home.HomeScreen
import io.github.diamondrubinny.scary.ui.home.HomeViewModel
import io.github.diamondrubinny.scary.ui.home.LauncherStatus
import io.github.diamondrubinny.scary.ui.home.LoadingView
import io.github.diamondrubinny.scary.ui.home.Screen
import io.github.diamondrubinny.scary.ui.home.SidePadding
import io.github.diamondrubinny.scary.ui.pin.PinDialog
import io.github.diamondrubinny.scary.ui.player.PlayerScreen
import io.github.diamondrubinny.scary.ui.realdebrid.RealDebridActions
import io.github.diamondrubinny.scary.ui.profiles.ProfilesScreen
import io.github.diamondrubinny.scary.ui.realdebrid.RdSourcesActions
import io.github.diamondrubinny.scary.ui.realdebrid.RdSourcesScreen
import io.github.diamondrubinny.scary.ui.realdebrid.RdTorrentsActions
import io.github.diamondrubinny.scary.ui.realdebrid.RdTorrentsScreen
import io.github.diamondrubinny.scary.ui.realdebrid.RealDebridScreen
import androidx.compose.ui.res.booleanResource
import io.github.diamondrubinny.scary.ui.remote.OtherApps
import io.github.diamondrubinny.scary.ui.remote.PhoneRemoteScreen
import io.github.diamondrubinny.scary.ui.search.SearchScreen
import io.github.diamondrubinny.scary.ui.series.FilmSeriesPageScreen
import io.github.diamondrubinny.scary.ui.series.FilmSeriesScreen
import io.github.diamondrubinny.scary.ui.settings.AiSettingsState
import io.github.diamondrubinny.scary.ui.settings.CountryPicker
import io.github.diamondrubinny.scary.ui.settings.DocumentScreen
import io.github.diamondrubinny.scary.ui.settings.LanguageDialog
import io.github.diamondrubinny.scary.ui.settings.SettingsActions
import io.github.diamondrubinny.scary.ui.browse.BrowseScreen
import io.github.diamondrubinny.scary.ui.people.LocalPersonPhotos
import io.github.diamondrubinny.scary.ui.people.PeopleScreen
import io.github.diamondrubinny.scary.ui.people.PersonPageScreen
import io.github.diamondrubinny.scary.ui.people.PersonPageScroll
import io.github.diamondrubinny.scary.ui.people.PersonPhotoSource
import io.github.diamondrubinny.scary.ui.person.PersonScreen
import io.github.diamondrubinny.scary.ui.settings.HomeRowsScreen
import io.github.diamondrubinny.scary.ui.settings.SettingsScreen
import io.github.diamondrubinny.scary.ui.settings.TmdbAccountActions
import io.github.diamondrubinny.scary.ui.settings.TmdbAccountScreen
import io.github.diamondrubinny.scary.ui.settings.TmdbKeyDialog
import io.github.diamondrubinny.scary.ui.stats.StatsScreen
import io.github.diamondrubinny.scary.ui.taste.TastePickerScreen
import io.github.diamondrubinny.scary.ui.theme.LocalReduceMotion
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryTheme
import io.github.diamondrubinny.scary.ui.theme.scaryLayout
import io.github.diamondrubinny.scary.ui.trailer.LocalTrailerPool
import io.github.diamondrubinny.scary.ui.components.LocalVoiceRequest
import io.github.diamondrubinny.scary.ui.components.remoteKeysPastHiddenKeyboard
import io.github.diamondrubinny.scary.ui.components.VoiceRequest
import io.github.diamondrubinny.scary.ui.trailer.TrailerIntroDialog
import io.github.diamondrubinny.scary.ui.trailer.TrailerPool
import io.github.diamondrubinny.scary.ui.trailer.TrailerSettings
import io.github.diamondrubinny.scary.ui.update.UpdateActions
import io.github.diamondrubinny.scary.ui.update.UpdateDialog
import io.github.diamondrubinny.scary.update.UpdateState

@Composable
fun ScaryRoot(viewModel: HomeViewModel) {
    // One WebView goes from trailer to trailer instead of a new one for each movie, and never outlives this screen.
    val trailerPool = remember { TrailerPool() }
    DisposableEffect(trailerPool) {
        onDispose { trailerPool.clear() }
    }
    // The remote's search or microphone key: the text field on screen (Ask SCARY, search) starts dictation.
    val voiceRequested by viewModel.voiceRequested.collectAsStateWithLifecycle()
    val voiceRequest = remember(voiceRequested) { VoiceRequest(voiceRequested, viewModel::voiceHandled) }
    // People's photos, asked of TMDB with the viewer's own key for the cards on screen (docs/PEOPLE_PHOTOS_PLAN.md).
    // Through the view model, which knows whether online data is on and whether it is family night.
    val personPhotos = remember(viewModel) {
        object : PersonPhotoSource {
            override suspend fun photoOf(tmdbId: Long): String? = viewModel.personPhotoOf(tmdbId)

            override fun known(tmdbId: Long): String? = viewModel.knownPersonPhoto(tmdbId)
        }
    }
    CompositionLocalProvider(
        LocalTrailerPool provides trailerPool,
        LocalVoiceRequest provides voiceRequest,
        LocalPersonPhotos provides personPhotos,
    ) {
        ScaryScreens(viewModel)
    }
}

@Composable
private fun ScaryScreens(viewModel: HomeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val resets by viewModel.homeResets.collectAsStateWithLifecycle()
    val scrollToRow by viewModel.scrollToRow.collectAsStateWithLifecycle()
    val launching by viewModel.launching.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val pinDialog by viewModel.pinDialog.collectAsStateWithLifecycle()
    val launcherStatus by viewModel.launcherStatus.collectAsStateWithLifecycle()
    val tmdbKeyMask by viewModel.tmdbKeyMask.collectAsStateWithLifecycle()
    val tmdbDialog by viewModel.tmdbDialog.collectAsStateWithLifecycle()
    val webSearch by viewModel.webSearch.collectAsStateWithLifecycle()
    val similarFor by viewModel.similar.collectAsStateWithLifecycle()
    val rentOrBuy by viewModel.rentOrBuy.collectAsStateWithLifecycle()
    val franchise by viewModel.franchise.collectAsStateWithLifecycle()
    val rentCountry by viewModel.rentCountry.collectAsStateWithLifecycle()
    val trailerIntro by viewModel.trailerIntro.collectAsStateWithLifecycle()
    val bucketPrompt by viewModel.bucketPrompt.collectAsStateWithLifecycle()
    val tmdbAccount by viewModel.tmdbAccountState.collectAsStateWithLifecycle()
    val playerLanguages by viewModel.playerLanguages.collectAsStateWithLifecycle()
    val playerOnlineSubtitles by viewModel.playerOnlineSubtitles.collectAsStateWithLifecycle()
    val rdFileFilms by viewModel.rdFileFilms.collectAsStateWithLifecycle()
    val filmsReadAt by viewModel.filmsReadAt.collectAsStateWithLifecycle()
    var countryPicker by remember { mutableStateOf(false) }
    val language = Language.fromCode(LocalConfiguration.current.locales[0].language)
    val settingsLabel = stringResource(R.string.system_settings)

    // Scroll positions survive a trip to the details screen and back.
    val homeListState = rememberLazyListState(cacheWindow = RowsCacheWindow)
    // Search keeps its scroll position and the movie it opened, so Back from that movie lands on it again.
    val searchGrid = rememberLazyGridState()
    var searchOpenedId by remember { mutableStateOf<String?>(null) }
    // An actor's screen keeps its place across a visit to one of its films: a grid per actor, and the film opened.
    val personGrids = remember { HashMap<String, androidx.compose.foundation.lazy.grid.LazyGridState>() }
    var personOpenedId by remember { mutableStateOf<String?>(null) }
    val person by viewModel.person.collectAsStateWithLifecycle()
    // The people screens (docs/PEOPLE_PLAN.md): the grid keeps its place across a visit to a person's page, and each
    // person's page across a visit to one of its films.
    val people by viewModel.people.collectAsStateWithLifecycle()
    val personPage by viewModel.personPage.collectAsStateWithLifecycle()
    val catalogStatus by viewModel.catalogStatus.collectAsStateWithLifecycle()
    val searchPeople by viewModel.searchPeople.collectAsStateWithLifecycle()
    val peopleGrid = rememberLazyGridState()
    var peopleOpenedId by remember { mutableStateOf<String?>(null) }
    // Browse (docs/NOIR2_PLAN.md): what it is narrowed to, where its grid stands, and the film opened from it.
    val browseQuery by viewModel.browseQuery.collectAsStateWithLifecycle()
    val browseGrid = rememberLazyGridState()
    var browseOpenedId by remember { mutableStateOf<String?>(null) }
    // "My list" as a place: the same grid over the viewer's own films, with a pick, a place and a film of its own.
    var myListQuery by remember { mutableStateOf(CatalogBrowse.Query()) }
    val myListGrid = rememberLazyGridState()
    var myListOpenedId by remember { mutableStateOf<String?>(null) }
    val personPages = remember { HashMap<String, PersonPageScroll>() }
    // The film series screens (docs/FILM_SERIES_PLAN.md): the grid keeps its place across a visit to a series' page,
    // and each series' page across a visit to one of its films.
    val filmSeries by viewModel.filmSeries.collectAsStateWithLifecycle()
    val filmSeriesPage by viewModel.filmSeriesPage.collectAsStateWithLifecycle()
    val filmSeriesGrid = rememberLazyGridState()
    var filmSeriesOpenedId by remember { mutableStateOf<String?>(null) }
    var filmSeriesFilmId by remember { mutableStateOf<String?>(null) }
    val filmSeriesPages = remember { HashMap<String, LazyListState>() }
    val company by viewModel.company.collectAsStateWithLifecycle()
    val studios by viewModel.studios.collectAsStateWithLifecycle()
    val filmPeople by viewModel.filmPeople.collectAsStateWithLifecycle()
    val rowStates = remember { mutableMapOf<String, LazyListState>() }
    LaunchedEffect(resets) {
        if (resets == 0) return@LaunchedEffect
        homeListState.scrollToItem(0)
        scrollRowsToStart(rowStates)
    }

    // Back on the home screen is swallowed: a launcher has nowhere to go back to.
    BackHandler { viewModel.back() }

    val context = LocalContext.current
    val phoneRemote = remember(context) { (context.applicationContext as ScaryApplication).container.phoneRemote }
    val remoteState by phoneRemote.state.collectAsStateWithLifecycle()
    val updates = remember(context) { (context.applicationContext as ScaryApplication).container.updateManager }
    val updateState by updates.state.collectAsStateWithLifecycle()
    val updatePrompt by updates.prompt.collectAsStateWithLifecycle()
    // AI: its state, the dialog open in its settings, and a counter that re-reads the saved keys' masks.
    val aiAssistant = viewModel.ai
    val aiStateFlow = remember(aiAssistant) { aiAssistant?.state ?: kotlinx.coroutines.flow.MutableStateFlow(AiState()) }
    val aiState by aiStateFlow.collectAsStateWithLifecycle()
    val realDebridState by viewModel.realDebridState.collectAsStateWithLifecycle()
    val torBoxState by viewModel.torBoxState.collectAsStateWithLifecycle()
    // The connected accounts, Real-Debrid first: with both, the viewer chooses where each torrent goes.
    val debridServices = remember(realDebridState, torBoxState) {
        listOfNotNull(
            io.github.diamondrubinny.scary.data.DebridAccounts.Service.REAL_DEBRID.takeIf { realDebridState is RealDebridRepository.State.SignedIn },
            io.github.diamondrubinny.scary.data.DebridAccounts.Service.TORBOX.takeIf { torBoxState is RealDebridRepository.State.SignedIn },
        )
    }
    val rdFiles by viewModel.rdFiles.collectAsStateWithLifecycle()
    val rdTorrents by viewModel.rdTorrents.collectAsStateWithLifecycle()
    val vpnActive by viewModel.vpnActive.collectAsStateWithLifecycle()
    val tunnelState by viewModel.tunnelState.collectAsStateWithLifecycle()
    val vpnKillSwitch by viewModel.vpnKillSwitch.collectAsStateWithLifecycle()
    val rdSearch by viewModel.rdSearch.collectAsStateWithLifecycle()
    val indexerHost by viewModel.indexerHost.collectAsStateWithLifecycle()
    val sourceLabels by viewModel.sourceLabels.collectAsStateWithLifecycle()
    val sourcesThroughTor by viewModel.sourcesThroughTor.collectAsStateWithLifecycle()
    val sourcesEnabled = booleanResource(R.bool.rd_sources_enabled)
    val rdMatches by viewModel.rdMatches.collectAsStateWithLifecycle()
    val playerSession by viewModel.player.collectAsStateWithLifecycle()
    // Brother night (docs/BROTHER_NIGHT_PLAN.md): the room, the join dialog, and the name the friend sees.
    val togetherRepo = viewModel.together
    val togetherState by (togetherRepo?.state ?: remember { kotlinx.coroutines.flow.MutableStateFlow(io.github.diamondrubinny.scary.data.TogetherRepository.State()) }).collectAsStateWithLifecycle()
    var joiningTogether by remember { mutableStateOf(false) }
    // "Choose together": the screen is open, and the films offered so far this evening (each list differs).
    var pickingTogether by remember { mutableStateOf(false) }
    var offeredTogether by remember { mutableStateOf(emptySet<String>()) }
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val stremioState by viewModel.stremioState.collectAsStateWithLifecycle()
    val stremioLibrary by viewModel.stremioLibrary.collectAsStateWithLifecycle()
    val resumeChoice by viewModel.resumeChoice.collectAsStateWithLifecycle()
    var aiDialog by remember { mutableStateOf<AiDialogKind?>(null) }
    var aiKeyVersion by remember { mutableIntStateOf(0) }
    var aiKeyTarget by remember { mutableStateOf<AiProvider?>(null) }
    var languageDialog by remember { mutableStateOf(false) }
    val aiProvider = AiProvider.fromKey(state.aiProvider) ?: AiProvider.DEFAULT

    // A sleep timer saved before the TV restarted has lost its alarm: it shows as off.
    val sleepSaved = state.sleepAtMillis != null
    LaunchedEffect(sleepSaved) {
        if (sleepSaved && !SleepTimer.isSet(context)) viewModel.setSleepAt(null)
    }

    // Becoming the home screen: the system dialog where the TV offers it, otherwise the Home button service.
    fun refreshLauncherStatus() = viewModel.updateLauncherStatus(
        LauncherStatus(HomeRole.isDefaultHome(context), HomeRole.isHomeButtonServiceOn(context)),
    )
    fun openAccessibility() {
        try {
            context.startActivity(HomeRole.accessibilitySettingsIntent())
            viewModel.showMessage(R.string.msg_enable_service)
        } catch (e: ActivityNotFoundException) {
            viewModel.showMessage(R.string.settings_home_note)
        }
    }
    val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshLauncherStatus()
        if (!HomeRole.isDefaultHome(context) && !HomeRole.isHomeButtonServiceOn(context)) openAccessibility()
    }
    fun requestDefaultHome() {
        val intent = HomeRole.requestRoleIntent(context)
        if (intent == null) {
            openAccessibility()
        } else {
            try {
                roleRequest.launch(intent)
            } catch (e: ActivityNotFoundException) {
                openAccessibility()
            }
        }
    }
    val actions = remember(viewModel, settingsLabel, language) {
        HomeActions(
            onCardFocused = viewModel::onCardFocused,
            // While picking films for the bucket list, OK on a poster adds or removes it instead of opening it.
            onOpenDetails = { if (viewModel.uiState.value.picking) viewModel.toggleBucket(it, language) else viewModel.openDetails(it.id) },
            onWatch = viewModel::watch,
            onTrailer = viewModel::trailer,
            onFindSources = viewModel::openSourcesFor,
            onTile = { tile -> if (tile == AppTile.SetAsHome) requestDefaultHome() else viewModel.openTile(tile, settingsLabel) },
            onToggleEffects = viewModel::toggleEffects,
            onOpenSettings = viewModel::openSettings,
            onOpenSearch = viewModel::openSearch,
            onToggleMyList = { viewModel.toggleMyList(it, language) },
            onSurprise = viewModel::surprise,
            onMood = viewModel::toggleMood,
            onDecade = viewModel::toggleDecade,
            onStudio = viewModel::openCompany,
            onNearRowEnd = viewModel::onNearRowEnd,
            onTimeBudget = viewModel::toggleTimeBudget,
            onSelectTab = viewModel::selectTab,
            onOpenBucket = viewModel::openBucket,
            onFinishPicking = viewModel::finishPicking,
            onOpenTastePicker = viewModel::openTastePicker,
            onDismissTasteInvite = viewModel::dismissTasteInvite,
            onAsk = { chip, prompt -> viewModel.openAsk(chip, prompt) },
            onOpenRealDebrid = viewModel::openRealDebrid,
            onTogether = if (viewModel.together != null) ({ joiningTogether = true }) else null,
            onOpenProfiles = viewModel::openProfiles,
            onOpenPeople = viewModel::openPeople,
            onOpenBrowse = viewModel::openBrowse,
            onOpenMyList = viewModel::openMyList,
            onOpenFilmSeries = viewModel::openFilmSeries,
            onOpenPersonPage = {
                personOpenedId = null
                viewModel.openPersonPage(it)
            },
            onContinue = viewModel::continueWatching,
            onForgetContinue = viewModel::forgetWatching,
            onFinishContinue = viewModel::finishContinue,
            onNotForMeContinue = viewModel::notForMeContinue,
        )
    }
    val bucketActions = remember(viewModel) {
        BucketActions(
            onStart = viewModel::startBucket,
            onPickMore = viewModel::startPicking,
            onClear = viewModel::clearBucket,
            onMove = viewModel::moveInBucket,
            onRemove = viewModel::removeFromBucket,
        )
    }
    // Films or series: a new tab starts its rows from the top (coming back from a movie page keeps the place).
    var shownTab by remember { mutableStateOf(state.tab) }
    LaunchedEffect(state.tab) {
        if (state.tab == shownTab) return@LaunchedEffect
        shownTab = state.tab
        homeListState.scrollToItem(0)
        scrollRowsToStart(rowStates)
    }
    val allAppsActions = remember(viewModel) {
        AllAppsActions(
            onLaunch = viewModel::launchApp,
            onTogglePinned = viewModel::togglePinned,
            onMovePinned = viewModel::movePinned,
            onToggleHidden = viewModel::toggleHidden,
            onAppInfo = viewModel::openAppInfo,
        )
    }
    // Which document settings opened last, so focus can return to its row. Forgotten once settings close.
    var lastDocument by remember { mutableStateOf<DocumentKind?>(null) }
    // The same for "Your year in fear" and the phone remote.
    var fromStats by remember { mutableStateOf(false) }
    var fromRemote by remember { mutableStateOf(false) }
    var fromTaste by remember { mutableStateOf(false) }
    var fromRows by remember { mutableStateOf(false) }
    LaunchedEffect(screen) {
        if (screen != Screen.Settings && screen !is Screen.Document && screen != Screen.Stats && screen != Screen.PhoneRemote &&
            screen != Screen.TastePicker && screen != Screen.HomeRows
        ) {
            lastDocument = null
            fromStats = false
            fromRemote = false
            fromTaste = false
            fromRows = false
        }
    }
    val settingsActions = SettingsActions(
        onToggleLanguage = { languageDialog = true },
        onToggleEffects = viewModel::toggleEffects,
        onCycleNightFear = { viewModel.setNightMaxFear(state.nightMaxFear % SettingsRepository.MAX_FEAR + 1) },
        onSystemSettings = { viewModel.openTile(AppTile.SystemSettings, settingsLabel) },
        onToggleSounds = viewModel::toggleSounds,
        onToggleTrailerAutoplay = viewModel::toggleTrailerAutoplay,
        onToggleTrailerSound = viewModel::toggleTrailerSound,
        onCycleSleepTimer = {
            // Off, 30, 60, 90, 120 minutes, then off again: the next choice above the minutes left.
            val next = SleepTimer.next(state.sleepAtMillis?.let(::minutesLeft) ?: 0)
            if (next == 0) {
                SleepTimer.cancel(context)
                viewModel.setSleepAt(null)
            } else {
                viewModel.setSleepAt(SleepTimer.start(context, next))
            }
        },
        onOpenStats = {
            lastDocument = null
            fromStats = true
            fromRemote = false
            fromTaste = false
            fromRows = false
            viewModel.openStats()
        },
        onOpenPhoneRemote = {
            lastDocument = null
            fromStats = false
            fromRemote = true
            fromTaste = false
            fromRows = false
            viewModel.openPhoneRemote()
        },
        onOpenTastePicker = {
            lastDocument = null
            fromStats = false
            fromRemote = false
            fromTaste = true
            fromRows = false
            viewModel.openTastePicker()
        },
        onOpenHomeRows = {
            lastDocument = null
            fromStats = false
            fromRemote = false
            fromTaste = false
            fromRows = true
            viewModel.openHomeRows()
        },
        onClearRecent = viewModel::clearRecent,
        onToggleAi = { viewModel.setAiEnabled(!state.aiEnabled) },
        onAiProvider = { aiDialog = AiDialogKind.PROVIDER },
        onAiKey = { aiDialog = AiDialogKind.KEY },
        onAiModel = { aiDialog = AiDialogKind.MODEL },
        onAiUrl = { aiDialog = AiDialogKind.URL },
        onAiTest = { aiAssistant?.testConnection() },
        onToggleAiTaste = { viewModel.setAiShareTaste(!state.aiShareTaste) },
        onToggleAiHomeRow = { viewModel.setAiHomeRow(!state.aiHomeRow) },
        onDeleteAiKeys = {
            viewModel.deleteAllAiKeys()
            aiKeyVersion++
        },
        // With a version found, the row shows it again; otherwise it looks now.
        onCheckForUpdates = { if (updates.state.value is UpdateState.Available) updates.showPrompt() else updates.checkNow() },
        onToggleAutoUpdate = viewModel::toggleAutoUpdateCheck,
        onSetupPin = viewModel::startPinSetup,
        onCycleLockLevel = viewModel::cycleLockLevel,
        onTurnOffLock = viewModel::turnOffParental,
        onToggleFamilyNight = viewModel::toggleFamilyNight,
        onToggleSeasonalRows = viewModel::toggleSeasonalRows,
        onToggleAutoWatched = viewModel::toggleAutoWatched,
        onToggleHideWatched = viewModel::toggleHideWatched,
        onToggleCompactHome = viewModel::toggleCompactHome,
        onToggleHiddenOrigins = viewModel::toggleHiddenOrigins,
        onOpenTmdbAccount = viewModel::openTmdbAccount,
        onOpenStremioAccount = viewModel::openStremioAccount,
        onOpenRealDebrid = viewModel::openRealDebrid,
        onOpenProfiles = viewModel::openProfiles,
        vpnApps = viewModel::vpnApps,
        vpn = io.github.diamondrubinny.scary.ui.settings.VpnActions(
            consent = viewModel::vpnConsent,
            onConnect = viewModel::connectVpn,
            onDisconnect = viewModel::disconnectVpn,
            onRemove = viewModel::removeVpnSettings,
            onSetKillSwitch = viewModel::setVpnKillSwitch,
            onOpenApp = viewModel::openVpnApp,
        ),
        onToggleOnline = viewModel::toggleOnline,
        onRefreshFilms = viewModel::refreshFilmsNow,
        onUpdateCatalog = viewModel::updateCatalogNow,
        onRequestDefaultHome = ::requestDefaultHome,
        onOpenAccessibility = ::openAccessibility,
        onOpenTmdb = viewModel::openTmdbDialog,
        onOpenRentCountry = { countryPicker = true },
        onOpenScreensaver = {
            try {
                context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                viewModel.showMessage(R.string.msg_no_screensaver_settings)
            }
        },
        onOpenPrivacy = {
            lastDocument = DocumentKind.Privacy
            fromStats = false
            fromRemote = false
            fromTaste = false
            fromRows = false
            viewModel.openDocument(DocumentKind.Privacy)
        },
        onOpenAccessibilityStatement = {
            lastDocument = DocumentKind.Accessibility
            fromStats = false
            fromRemote = false
            fromTaste = false
            fromRows = false
            viewModel.openDocument(DocumentKind.Accessibility)
        },
    )
    val versionName = remember(context) { context.versionName() }

    // Re-read on every lifecycle change, so turning off animations in the TV settings applies on return.
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val systemAnimations = remember(lifecycleState) { SettingsRepository.systemAnimationsEnabled(context) }

    // Trailers play by themselves only while SCARY is in front and nothing is over the screen. Not offline, not in
    // family night (YouTube may show ads and suggestions), and not when the TV's "Remove animations" is on.
    val trailersEnabled = state.trailerAutoplay && state.onlineEnabled && !state.familyNight && systemAnimations &&
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
        launching == null && pinDialog == null && tmdbDialog == null && !countryPicker && !trailerIntro && bucketPrompt == null &&
        !state.picking && !updatePrompt
    val trailerSettings = remember(viewModel, trailersEnabled, state.trailerSound, state.trailerIntroSeen) {
        TrailerSettings(
            enabled = trailersEnabled,
            muted = !state.trailerSound,
            introSeen = state.trailerIntroSeen,
            onNeedIntro = viewModel::requestTrailerIntro,
            onAudible = viewModel::setTrailerAudible,
        )
    }

    ScaryTheme(reduceMotion = !state.effectsEnabled || !systemAnimations || io.github.diamondrubinny.scary.ui.fx.SlowDrawing.detected) {
        // A phone or a tablet draws edge to edge from Android 15: the screens stay clear of the camera cutout and of
        // the navigation bar, and the black behind them goes all the way. A TV has neither, and is left as it was.
        val clearOfBars = if (scaryLayout.tv) Modifier else Modifier.windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
        Box(Modifier.fillMaxSize().background(ScaryColors.Void).then(clearOfBars).remoteKeysPastHiddenKeyboard()) {
            val current = screen
            // Settings says what the film catalog on this TV holds: read when the screen opens.
            LaunchedEffect(current == Screen.Settings) {
                if (current == Screen.Settings) viewModel.loadCatalogStatus()
            }
            // The bar's places that are screens of their own (People, Browse, My list) keep the top bar, with their
            // own word as the place on screen.
            val placeTopBar: @Composable (Screen) -> Unit = { place ->
                TopBar(
                    onOpenSettings = viewModel::openSettings,
                    onOpenSearch = viewModel::openSearch,
                    onSurprise = viewModel::surprise,
                    modifier = Modifier.padding(horizontal = SidePadding, vertical = androidx.compose.ui.unit.Dp(12f)),
                    familyNight = state.familyNight,
                    sleepAtMillis = state.sleepAtMillis,
                    onOpenPeople = viewModel::openPeople,
                    peopleCurrent = place == Screen.People,
                    onOpenBrowse = viewModel::openBrowse,
                    browseCurrent = place == Screen.Browse,
                    onOpenMyList = viewModel::openMyList,
                    myListCurrent = place == Screen.MyList,
                    onOpenFilmSeries = viewModel::openFilmSeries,
                )
            }
            val peopleTopBar: @Composable () -> Unit = { placeTopBar(Screen.People) }
            val details = (current as? Screen.Details)?.let { viewModel.details(it.movieId, similarFor) }
            val backdropMovie = if (current == Screen.Home || details != null) details?.movie ?: state.hero else null
            // The background (art, tinted light, fog, grain): not under the player, which covers everything, so a film
            // plays with nothing else being drawn. Kept as one finished picture (an offscreen layer), so moving through
            // the rows above it costs the TV one picture per frame instead of every gradient again; the picture itself
            // is redrawn only when the slow ambient clock steps.
            if (current != Screen.Player) {
                val slowContext = LocalContext.current
                val ambient = rememberAmbientTime(running = !LocalReduceMotion.current) { medianMs ->
                    io.github.diamondrubinny.scary.stability.HealthLog.recordSlowDrawing(slowContext, medianMs)
                }
                Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                    // A locked movie's art stays off the screen, as on its card.
                    MovieBackdrop(backdropMovie?.let { if (state.isLocked(it)) it.copy(posterUrl = null, backgroundUrl = null, logoUrl = null) else it }, ambient)
                    Atmosphere(ambient)
                }
            }

            val playing = playerSession
            when {
                // The player covers everything; Back closes it (ScaryRoot's Back pops the screen).
                // A new file (the next one in a torrent) is a new player, with nothing carried over from the last one.
                current == Screen.Player && playing != null -> key(playing) {
                    PlayerScreen(
                        session = playing,
                        bookmarks = watchHistory.firstOrNull { it.key == playing.key }?.bookmarks.orEmpty(),
                        actions = remember(viewModel, playing) {
                            PlayerActions(
                                // Each player reports its own file: its last report comes as it closes, when the
                                // session on screen is gone or is already the next episode's.
                                onProgress = { positionMs, durationMs -> viewModel.onPlayerProgress(playing.key, playing.movieId, positionMs, durationMs) },
                                onClose = { viewModel.back() },
                                onBookmark = viewModel::addBookmark,
                                onRemoveBookmark = viewModel::removeBookmark,
                                onPlayNext = viewModel::playNext,
                                onPlayEpisode = viewModel::playEpisode,
                                onFindEpisodes = viewModel::findMoreEpisodes,
                                findNext = viewModel::findNext,
                            )
                        },
                        settings = viewModel.playerSettings,
                        together = togetherRepo?.let { repo ->
                            val myName = togetherName(state)
                            remember(repo, playing.movieId, myName) {
                                io.github.diamondrubinny.scary.ui.together.TogetherLink(
                                    state = repo.state,
                                    events = repo.events,
                                    send = repo::send,
                                    host = viewModel.togetherFilm(playing.movieId)?.let { film -> { repo.host(myName, film) } },
                                    leave = repo::leave,
                                    webLink = repo::webLink,
                                )
                            }
                        },
                    )
                }
                state.loading -> LoadingView()
                current == Screen.Search -> CompositionLocalProvider(LocalShowSeriesTag provides true) {
                    SearchScreen(
                        movies = state.movies,
                        query = searchQuery,
                        onQueryChange = viewModel::setSearchQuery,
                        filter = searchFilter,
                        onFilterChange = viewModel::setSearchFilter,
                        onOpenMovie = {
                            searchOpenedId = it.id
                            viewModel.openDetails(it.id)
                        },
                        language = language,
                        isLocked = state::isLocked,
                        isWatched = state::isWatched,
                        gridState = searchGrid,
                        returnTo = searchOpenedId,
                        webSearch = webSearch,
                        onSurprise = viewModel::surprise,
                        people = searchPeople,
                        onOpenPerson = {
                            personOpenedId = null
                            viewModel.openPersonPage(it)
                        },
                        smart = if (state.aiEnabled) aiState.search else null,
                        aiQuery = aiState.searchQuery,
                        onSmartSearch = { query, labels -> aiAssistant?.smartSearch(query, labels) },
                        onAiSettings = viewModel::openSettings,
                    )
                }
                current is Screen.Document -> DocumentScreen(current.kind)
                current == Screen.AllApps -> AllAppsScreen(apps = state.drawer, actions = allAppsActions)
                current == Screen.Settings -> SettingsScreen(
                    filmsReadAt = filmsReadAt,
                    catalogStatus = catalogStatus,
                    language = language,
                    effectsEnabled = state.effectsEnabled,
                    nightMaxFear = state.nightMaxFear,
                    soundsEnabled = state.soundsEnabled,
                    trailerAutoplay = state.trailerAutoplay,
                    trailerSound = state.trailerSound,
                    sleepAtMillis = state.sleepAtMillis,
                    parentalEnabled = state.parentalEnabled,
                    lockFromFear = state.lockFromFear,
                    familyNight = state.familyNight,
                    seasonalRows = state.seasonalRows,
                    autoWatched = state.autoWatched,
                    hideWatched = state.hideWatched,
                    hideOrigins = state.hideOrigins,
                    tmdbAccountName = (tmdbAccount as? TmdbAccountRepository.State.SignedIn)?.username,
                    realDebridName = (realDebridState as? RealDebridRepository.State.SignedIn)?.username,
                    profileName = io.github.diamondrubinny.scary.core.profiles.Profiles.active(state.profiles, state.activeProfileId).name
                        .ifEmpty { stringResource(R.string.profile_default_name) },
                    vpnActive = vpnActive,
                    tunnelState = tunnelState,
                    vpnKillSwitch = vpnKillSwitch,
                    stremioConnected = stremioState is StremioRepository.State.SignedIn,
                    onlineEnabled = state.onlineEnabled,
                    isDefaultHome = launcherStatus.isDefaultHome,
                    homeButtonServiceOn = launcherStatus.homeButtonServiceOn,
                    tmdbKeyMask = tmdbKeyMask,
                    rentCountryName = rentCountry?.let { viewModel.countryName(it.code, language) },
                    rentCountryAutomatic = rentCountry?.automatic ?: true,
                    versionName = versionName,
                    actions = settingsActions,
                    returningFrom = lastDocument,
                    returningFromStats = fromStats,
                    returningFromRemote = fromRemote,
                    phoneRemoteOn = remoteState is PhoneRemoteServer.State.On,
                    lovedCount = state.lovedIds.size,
                    recentCount = state.recentCount,
                    returningFromTaste = fromTaste,
                    returningFromRows = fromRows,
                    hiddenRowCount = state.hiddenRows.size,
                    compactHome = io.github.diamondrubinny.scary.core.catalog.HomeRowChoices.isCompact(state.hiddenRows),
                    updateState = updateState,
                    autoUpdateCheck = state.autoUpdateCheck,
                    ai = AiSettingsState(
                        enabled = state.aiEnabled,
                        provider = aiProvider,
                        keyMask = remember(aiProvider, aiKeyVersion) { viewModel.aiKeyMask(aiProvider) },
                        model = state.aiModels[aiProvider.key] ?: aiProvider.fixedModel,
                        customUrl = state.aiCustomUrl,
                        shareTaste = state.aiShareTaste,
                        homeRow = state.aiHomeRow,
                        test = aiState.test,
                    ),
                )
                details != null -> DetailsScreen(
                    details = details,
                    language = language,
                    onWatch = viewModel::watch,
                    onTrailer = viewModel::trailer,
                    onOpenSimilar = { viewModel.openDetails(it.id) },
                    isLocked = state::isLocked,
                    inMyList = details.movie.id in state.myListIds,
                    onToggleMyList = { viewModel.toggleMyList(it, language) },
                    watched = state.isWatched(details.movie),
                    isWatched = state::isWatched,
                    onToggleWatched = { viewModel.toggleWatched(it, language) },
                    rentOrBuy = rentOrBuy?.takeIf { it.movieId == details.movie.id }?.state,
                    countryName = { viewModel.countryName(it, language) },
                    onOffer = viewModel::openOffer,
                    onLoadOffers = viewModel::loadRentOrBuy,
                    offersKey = listOf(tmdbKeyMask, rentCountry, state.onlineEnabled),
                    trailer = trailerSettings,
                    loved = details.movie.id in state.lovedIds,
                    notForMe = details.movie.id in state.dislikedIds,
                    onToggleLoved = { viewModel.toggleLoved(it, language) },
                    onToggleNotForMe = { viewModel.toggleNotForMe(it, language) },
                    inBucket = details.movie.id in state.bucketIds,
                    onToggleBucket = { viewModel.toggleBucket(it, language) },
                    franchise = franchise?.takeIf { it.movieId == details.movie.id },
                    onLoadFranchise = { viewModel.loadFranchise(it, language) },
                    onFranchiseToBucket = { viewModel.addFranchiseToBucket(it, language) },
                    onOpenFilmSeries = {
                        // Opened afresh: from its first film, not from where an earlier visit left it.
                        filmSeriesFilmId = null
                        filmSeriesPages.remove(it)
                        viewModel.openFilmSeriesPage(it)
                    },
                    onOpenPerson = {
                        personOpenedId = null
                        viewModel.openPerson(it)
                    },
                    people = filmPeople?.takeIf { it.first == details.movie.id }?.second,
                    onOpenActor = {
                        personOpenedId = null
                        viewModel.openPerson(it)
                    },
                    onOpenCompany = {
                        personOpenedId = null
                        viewModel.openCompany(it.id, it.name)
                    },
                    reminded = details.movie.id in state.remindedIds,
                    onToggleReminder = { viewModel.toggleReminder(it, language) },
                    about = if (state.aiEnabled) (if (aiState.aboutId == details.movie.id) aiState.about else AiTask.Idle) else null,
                    aboutWeakLanguage = aiState.weakLanguage,
                    onAbout = { aiAssistant?.about(it) },
                    onAiSettings = viewModel::openSettings,
                    realDebridFiles = rdMatches?.takeIf { it.first == details.movie.id }?.second.orEmpty(),
                    onPlayRealDebrid = { file -> viewModel.playRealDebrid(file, details.movie.id) },
                    finishedKeys = remember(watchHistory) { watchHistory.filter { viewModel.finished(it.key) }.mapTo(HashSet()) { it.key } },
                    onFindSources = if (sourcesEnabled && (realDebridState is RealDebridRepository.State.SignedIn || torBoxState is RealDebridRepository.State.SignedIn) && !state.familyNight) {
                        { viewModel.openSourcesFor(details.movie) }
                    } else {
                        null
                    },
                    continueEntry = if (state.familyNight) null else WatchHistory.forMovie(watchHistory, details.movie.id),
                    stremioNote = stremioLibrary.firstOrNull { it.imdbId == details.movie.imdbId }?.let { item ->
                        when {
                            item.continuing -> stringResource(R.string.stremio_note_continue, clock(item.offsetMs))
                            item.watched -> stringResource(R.string.stremio_note_watched)
                            item.inLibrary -> stringResource(R.string.stremio_note_library)
                            else -> null
                        }
                    },
                    onContinue = viewModel::continueWatching,
                )
                current == Screen.Stats -> StatsScreen(language = language, load = viewModel::fearStats)
                current == Screen.RealDebrid -> RealDebridScreen(
                    state = realDebridState,
                    torBoxConnected = torBoxState is RealDebridRepository.State.SignedIn,
                    files = rdFiles,
                    history = WatchHistory.continueWatching(watchHistory),
                    languages = playerLanguages,
                    onlineSubtitles = playerOnlineSubtitles,
                    fileFilms = rdFileFilms,
                    vpnActive = vpnActive,
                    vpnBlocked = vpnKillSwitch && tunnelState !is io.github.diamondrubinny.scary.data.VpnRepository.State.None &&
                        tunnelState !is io.github.diamondrubinny.scary.data.VpnRepository.State.Up,
                    actions = remember(viewModel) {
                        RealDebridActions(
                            onSignIn = viewModel::realDebridSignIn,
                            onCancel = viewModel::realDebridCancelSignIn,
                            onSignOut = viewModel::realDebridSignOut,
                            onRefresh = { viewModel.loadRealDebridFiles(force = true) },
                            onPlay = { viewModel.playRealDebrid(it, movieId = null) },
                            onContinue = viewModel::continueWatching,
                            onClearHistory = viewModel::clearWatchHistory,
                            onLanguages = viewModel::setPlayerLanguages,
                            onOnlineSubtitles = viewModel::setPlayerOnlineSubtitles,
                            onCandidates = viewModel::rdFileCandidates,
                            onSetFilm = viewModel::setRdFileFilm,
                            onDeleteFile = if (sourcesEnabled) viewModel::deleteRdFile else null,
                            onDeleteAll = if (sourcesEnabled) viewModel::deleteAllRdFiles else null,
                            onTorrents = if (sourcesEnabled) viewModel::openRdTorrents else null,
                            onTorBox = if (sourcesEnabled) viewModel::openTorBox else null,
                        )
                    },
                )
                current == Screen.Profiles -> ProfilesScreen(
                    profiles = state.profiles,
                    activeId = state.activeProfileId,
                    pinSet = state.parentalEnabled,
                    onChoose = viewModel::chooseProfile,
                    onChange = viewModel::editProfiles,
                )
                current == Screen.TorBox -> io.github.diamondrubinny.scary.ui.realdebrid.TorBoxScreen(
                    state = torBoxState,
                    onSignIn = viewModel::torBoxSignIn,
                    onCancel = viewModel::torBoxCancelSignIn,
                    onSignOut = viewModel::torBoxSignOut,
                )
                current == Screen.RdTorrents -> RdTorrentsScreen(
                    state = rdTorrents,
                    services = debridServices,
                    preferred = state.lastDebrid,
                    actions = remember(viewModel) {
                        RdTorrentsActions(
                            onPull = { viewModel.pullMagnet(it) },
                            onPullTo = viewModel::pullMagnet,
                            onPullAgainTo = viewModel::pullAgainTo,
                            onRefresh = viewModel::refreshRdTorrents,
                            onPlay = viewModel::playRdTorrent,
                            onDelete = viewModel::deleteRdTorrent,
                            onSearch = viewModel::openRdSources,
                        )
                    },
                )
                current is Screen.RdSources -> RdSourcesScreen(
                    initialQuery = remember(current) { current.query ?: current.movieId?.let(viewModel::sourceQuery).orEmpty() },
                    search = rdSearch,
                    pull = rdTorrents.pull,
                    indexerHost = indexerHost,
                    sources = sourceLabels,
                    throughTor = sourcesThroughTor,
                    services = debridServices,
                    preferred = state.lastDebrid,
                    actions = remember(viewModel) {
                        RdSourcesActions(
                            onSearch = viewModel::searchSources,
                            onPull = { viewModel.pullRelease(it) },
                            onPullTo = { release, service -> viewModel.pullRelease(release, service) },
                            onPullAgainTo = viewModel::pullAgainTo,
                            onSaveIndexer = viewModel::saveIndexer,
                            onRemoveIndexer = viewModel::removeIndexer,
                            onCheckSource = viewModel::checkSource,
                            onRemoveSource = viewModel::removeSource,
                            onSetTor = viewModel::setSourcesThroughTor,
                        )
                    },
                )
                current == Screen.StremioAccount -> StremioAccountScreen(
                    state = stremioState,
                    actions = remember(viewModel) {
                        StremioActions(
                            onSignIn = viewModel::startStremioSignIn,
                            onCancel = viewModel::cancelStremioSignIn,
                            onSignOut = viewModel::stremioSignOut,
                            onSync = viewModel::stremioSyncNow,
                        )
                    },
                )
                current == Screen.TmdbAccount -> TmdbAccountScreen(
                    state = tmdbAccount,
                    actions = remember(viewModel) {
                        TmdbAccountActions(
                            onSignIn = viewModel::startTmdbSignIn,
                            onCancel = viewModel::cancelTmdbSignIn,
                            onSignOut = viewModel::signOutOfTmdb,
                            onSyncNow = viewModel::syncTmdbNow,
                            onAddKey = viewModel::openTmdbDialog,
                        )
                    },
                )
                current == Screen.PhoneRemote -> PhoneRemoteScreen(
                    state = remoteState,
                    onStart = { phoneRemote.start(language) },
                    onStop = phoneRemote::stop,
                    onNewCode = {
                        phoneRemote.stop()
                        phoneRemote.start(language)
                    },
                    otherApps = when {
                        !launcherStatus.homeButtonServiceOn -> OtherApps.OFF
                        HomeButtonService.arrowsEverywhere -> OtherApps.FULL
                        else -> OtherApps.BACK_AND_HOME
                    },
                    onEnableOtherApps = ::openAccessibility,
                )
                current is Screen.Ask -> AskScreen(
                    state = aiState,
                    chat = current.chat,
                    serviceLabel = aiProvider.displayName + (state.aiModels[aiProvider.key]?.let { " · $it" } ?: ""),
                    language = language,
                    isLocked = state::isLocked,
                    isWatched = state::isWatched,
                    actions = remember(viewModel, aiAssistant) {
                        AskActions(
                            onRecommend = { query, chip -> aiAssistant?.recommend(query, chip) },
                            onOpenMovie = { viewModel.openDetails(it.id) },
                            onSendChat = { aiAssistant?.sendChat(it) },
                            onRetryChat = { aiAssistant?.retryChat() },
                            onNewChat = { aiAssistant?.clearChat() },
                            onSelectTab = viewModel::setAskTab,
                            onOpenSettings = viewModel::openSettings,
                        )
                    },
                )
                current == Screen.Browse -> CompositionLocalProvider(LocalShowSeriesTag provides true) {
                    // Films the viewer turned away are not offered again; family night's limits are already in the list.
                    val browsable = remember(state.movies, state.dislikedIds) {
                        state.movies.filter { it.id !in state.dislikedIds }
                    }
                    BrowseScreen(
                        movies = browsable,
                        query = browseQuery,
                        onQueryChange = viewModel::setBrowseQuery,
                        onOpenMovie = {
                            browseOpenedId = it.id
                            viewModel.openDetails(it.id)
                        },
                        language = language,
                        isLocked = state::isLocked,
                        isWatched = state::isWatched,
                        gridState = browseGrid,
                        returnTo = browseOpenedId,
                        topBar = { placeTopBar(Screen.Browse) },
                    )
                }
                current == Screen.MyList -> CompositionLocalProvider(LocalShowSeriesTag provides true) {
                    // The films the viewer kept, among the ones this viewer may see tonight.
                    val mine = remember(state.movies, state.myListIds) {
                        state.movies.filter { it.id in state.myListIds }
                    }
                    BrowseScreen(
                        movies = mine,
                        query = myListQuery,
                        onQueryChange = { myListQuery = it },
                        onOpenMovie = {
                            myListOpenedId = it.id
                            viewModel.openDetails(it.id)
                        },
                        language = language,
                        isLocked = state::isLocked,
                        isWatched = state::isWatched,
                        gridState = myListGrid,
                        returnTo = myListOpenedId,
                        topBar = { placeTopBar(Screen.MyList) },
                        title = stringResource(R.string.row_my_list),
                        emptyTitle = stringResource(R.string.my_list_empty_title),
                        emptyBody = stringResource(R.string.my_list_empty_body),
                    )
                }
                current == Screen.People -> {
                    // A TV that had no list of people and was just given one shows it without being asked twice.
                    LaunchedEffect(catalogStatus.phase) {
                        val phase = catalogStatus.phase
                        if (phase == CatalogStatusUi.Phase.UPDATED || phase == CatalogStatusUi.Phase.UP_TO_DATE) viewModel.loadPeople()
                    }
                    PeopleScreen(
                        ui = people,
                        onLoad = { role, sort, query -> viewModel.loadPeople(role, sort, query) },
                        onOpenPerson = {
                            peopleOpenedId = it
                            personOpenedId = null
                            viewModel.openPersonPage(it)
                        },
                        onUpdateCatalog = viewModel::updateCatalogNow,
                        updating = catalogStatus.phase == CatalogStatusUi.Phase.UPDATING,
                        gridState = peopleGrid,
                        returnTo = peopleOpenedId,
                        topBar = peopleTopBar,
                    )
                }
                current is Screen.PersonPage -> PersonPageScreen(
                    id = current.id,
                    ui = personPage,
                    onLoad = { sort -> viewModel.loadPersonPage(current.id, sort, current.knownAs) },
                    onOpenMovie = {
                        personOpenedId = it.id
                        viewModel.openDetails(it.id)
                    },
                    language = language,
                    isLocked = state::isLocked,
                    isWatched = state::isWatched,
                    scroll = personPages.getOrPut(current.id) { PersonPageScroll() },
                    returnTo = personOpenedId,
                    // Beyond the catalog only where a film's page goes there too: with the viewer's key, online, not on family night.
                    onMoreFromTmdb = if (tmdbKeyMask != null && state.onlineEnabled && !state.familyNight) {
                        ({ name: String ->
                            personOpenedId = null
                            viewModel.openPersonByName(name)
                        })
                    } else {
                        null
                    },
                    topBar = peopleTopBar,
                )
                current == Screen.FilmSeriesList -> {
                    // A TV that had no list of film series and was just given one shows it without being asked twice.
                    LaunchedEffect(catalogStatus.phase) {
                        val phase = catalogStatus.phase
                        if (phase == CatalogStatusUi.Phase.UPDATED || phase == CatalogStatusUi.Phase.UP_TO_DATE) viewModel.loadFilmSeries()
                    }
                    FilmSeriesScreen(
                        ui = filmSeries,
                        onLoad = viewModel::loadFilmSeries,
                        onOpenSeries = {
                            filmSeriesOpenedId = it
                            filmSeriesFilmId = null
                            filmSeriesPages.remove(it)
                            viewModel.openFilmSeriesPage(it)
                        },
                        onUpdateCatalog = viewModel::updateCatalogNow,
                        updating = catalogStatus.phase == CatalogStatusUi.Phase.UPDATING,
                        isLocked = state::isLocked,
                        gridState = filmSeriesGrid,
                        returnTo = filmSeriesOpenedId,
                        topBar = { placeTopBar(Screen.FilmSeriesList) },
                    )
                }
                current is Screen.FilmSeriesPage -> FilmSeriesPageScreen(
                    id = current.id,
                    ui = filmSeriesPage,
                    onLoad = { viewModel.loadFilmSeriesPage(current.id) },
                    onOpenMovie = {
                        filmSeriesFilmId = it.id
                        viewModel.openDetails(it.id)
                    },
                    onAddAllToBucket = { viewModel.addFranchiseToBucket(it, language) },
                    language = language,
                    isLocked = state::isLocked,
                    isWatched = state::isWatched,
                    listState = filmSeriesPages.getOrPut(current.id) { LazyListState() },
                    returnTo = filmSeriesFilmId,
                    topBar = { placeTopBar(Screen.FilmSeriesList) },
                )
                current is Screen.Person -> PersonScreen(
                    name = current.name,
                    person = person,
                    onLoad = viewModel::loadPerson,
                    onOpenMovie = {
                        personOpenedId = it.id
                        viewModel.openDetails(it.id)
                    },
                    isLocked = state::isLocked,
                    isWatched = state::isWatched,
                    gridState = personGrids.getOrPut(current.name) { androidx.compose.foundation.lazy.grid.LazyGridState() },
                    returnTo = personOpenedId,
                    photoUrl = viewModel.personPhoto(current.name),
                )
                current is Screen.Company -> PersonScreen(
                    // The grid is keyed by the company's id; its words are the company's own.
                    name = current.id.toString(),
                    person = company,
                    onLoad = { viewModel.loadCompany(current.id) },
                    onOpenMovie = {
                        personOpenedId = it.id
                        viewModel.openDetails(it.id)
                    },
                    isLocked = state::isLocked,
                    isWatched = state::isWatched,
                    gridState = personGrids.getOrPut("company:${current.id}") { androidx.compose.foundation.lazy.grid.LazyGridState() },
                    returnTo = personOpenedId,
                    words = io.github.diamondrubinny.scary.ui.person.PersonWords(
                        title = stringResource(R.string.company_title, current.name),
                        loading = stringResource(R.string.company_loading),
                        note = { count -> stringResource(R.string.company_note, count.toString()) },
                        emptyTitle = stringResource(R.string.company_empty_title),
                        emptyBody = stringResource(R.string.company_empty_body),
                    ),
                )
                current == Screen.HomeRows -> HomeRowsScreen(
                    // Asked again whenever a row is turned, or the catalog's rows change.
                    choices = remember(state.hiddenRows, state.rows.size) { viewModel.rowChoices(state.hiddenRows) },
                    hiddenCount = state.hiddenRows.size,
                    language = language,
                    onToggle = viewModel::toggleHomeRow,
                    onShowAll = { viewModel.toggleHomeRow(null) },
                )
                current == Screen.TastePicker -> TastePickerScreen(
                    // A new function whenever what the posters come from changes, so the screen picks them again (not at each pick).
                    candidates = remember(state.movies, state.dislikedIds, state.familyNight, state.sessionUnlocked) {
                        { kind -> viewModel.tasteCandidates(kind) }
                    },
                    isLoved = { it.id in state.lovedIds },
                    lovedCount = state.lovedIds.size,
                    onToggle = viewModel::toggleLovedQuietly,
                    onDone = viewModel::finishTastePicker,
                )
                current == Screen.Bucket -> BucketScreen(
                    ids = state.bucketIds,
                    movieOf = viewModel::bucketMovie,
                    language = language,
                    isLocked = state::isLocked,
                    actions = bucketActions,
                )
                else -> CompositionLocalProvider(io.github.diamondrubinny.scary.ui.home.LocalStudios provides studios) {
                    HomeScreen(
                        state = state,
                        language = language,
                        listState = homeListState,
                        rowStates = { key -> rowStates.getOrPut(key) { LazyListState(cacheWindow = CardsCacheWindow) } },
                        restoreKey = viewModel.lastFocusedKey,
                        resets = resets,
                        actions = actions,
                        // A phone or a tablet keeps its own home screen: SCARY is an ordinary app there.
                        showSetHome = launcherStatus.needsSetup && scaryLayout.tv,
                        scrollToRow = scrollToRow,
                        onScrolledToRow = viewModel::onScrolledToRow,
                        trailer = trailerSettings,
                        findSources = sourcesEnabled && !state.familyNight &&
                            (realDebridState is RealDebridRepository.State.SignedIn || torBoxState is RealDebridRepository.State.SignedIn),
                    )
                }
            }

            if (countryPicker) {
                CountryPicker(
                    countries = remember(language) { viewModel.rentCountries(language) },
                    current = rentCountry?.takeUnless { it.automatic }?.code,
                    detected = remember(rentCountry) { viewModel.detectedCountry() }?.let { viewModel.countryName(it, language) },
                    countryName = { viewModel.countryName(it, language) },
                    onPick = { code ->
                        viewModel.setRentBuyCountry(code)
                        countryPicker = false
                    },
                    onDismiss = { countryPicker = false },
                )
            }

            tmdbDialog?.let { dialog ->
                TmdbKeyDialog(
                    state = dialog,
                    keyMask = tmdbKeyMask,
                    onSubmit = viewModel::submitTmdbKey,
                    onDelete = viewModel::clearTmdbKey,
                    onDismiss = viewModel::dismissTmdbDialog,
                    onUsePhone = {
                        viewModel.dismissTmdbDialog()
                        viewModel.openPhoneRemote()
                    },
                )
            }

            resumeChoice?.let { choice ->
                ResumeDialog(
                    choice = choice,
                    onContinue = { viewModel.answerResume(fromSpot = true) },
                    onFromStart = { viewModel.answerResume(fromSpot = false) },
                    onDismiss = viewModel::dismissResume,
                )
            }

            bucketPrompt?.let { prompt ->
                BucketPromptDialog(
                    prompt = prompt,
                    language = language,
                    onPlayNext = viewModel::playNextInBucket,
                    onBackToFilm = viewModel::backToBucketFilm,
                    onDismiss = viewModel::dismissBucketPrompt,
                )
            }

            if (languageDialog) {
                LanguageDialog(
                    current = language,
                    onPick = { picked ->
                        languageDialog = false
                        if (picked != language) {
                            LanguageStore.write(context, picked)
                            context.findActivity()?.recreate()
                        }
                    },
                    onDismiss = { languageDialog = false },
                )
            }

            // Asked once per AI service, before anything is sent to it.
            aiState.consent?.let { provider ->
                AiConsentDialog(
                    provider = provider,
                    onAgree = { aiAssistant?.agree() },
                    onLater = { aiAssistant?.decline() },
                    onOwnKey = {
                        aiAssistant?.decline()
                        viewModel.openSettings()
                        aiDialog = AiDialogKind.PROVIDER
                    },
                )
            }
            when (aiDialog) {
                AiDialogKind.PROVIDER -> AiProviderDialog(
                    current = aiProvider,
                    hasKey = { viewModel.aiKeyMask(it) != null },
                    onPick = { picked ->
                        viewModel.setAiProvider(picked)
                        aiDialog = when {
                            picked == AiProvider.CUSTOM && state.aiCustomUrl.isEmpty() -> AiDialogKind.URL
                            picked.needsKey && viewModel.aiKeyMask(picked) == null -> AiDialogKind.KEY_FOR.also { aiKeyTarget = picked }
                            else -> null
                        }
                    },
                    onDismiss = { aiDialog = null },
                )
                AiDialogKind.KEY, AiDialogKind.KEY_FOR -> {
                    val target = if (aiDialog == AiDialogKind.KEY_FOR) aiKeyTarget ?: aiProvider else aiProvider
                    AiKeyDialog(
                        provider = target,
                        keyMask = remember(target, aiKeyVersion) { viewModel.aiKeyMask(target) },
                        onSave = { key -> viewModel.saveAiKey(target, key).also { aiKeyVersion++ } },
                        onDelete = {
                            viewModel.deleteAiKey(target)
                            aiKeyVersion++
                            aiDialog = null
                        },
                        onUsePhone = {
                            aiDialog = null
                            viewModel.openPhoneRemote()
                        },
                        onDismiss = { aiDialog = null },
                    )
                }
                AiDialogKind.URL -> AiUrlDialog(
                    current = state.aiCustomUrl,
                    onSave = viewModel::setAiCustomUrl,
                    onDismiss = { aiDialog = null },
                )
                AiDialogKind.MODEL -> AiModelDialog(
                    provider = aiProvider,
                    current = state.aiModels[aiProvider.key],
                    load = { viewModel.aiModels(aiProvider) },
                    onPick = { model ->
                        viewModel.setAiModel(aiProvider, model)
                        aiDialog = null
                    },
                    onDismiss = { aiDialog = null },
                )
                null -> Unit
            }

            // A new version of SCARY: over whatever is on screen, but never on top of another question.
            if (updatePrompt && current != Screen.Player && launching == null && pinDialog == null && tmdbDialog == null && bucketPrompt == null && !trailerIntro) {
                UpdateDialog(
                    state = updateState,
                    language = language,
                    actions = remember(updates) {
                        UpdateActions(
                            onUpdate = updates::updateNow,
                            onNotNow = updates::notNow,
                            onOpenPermission = updates::openInstallPermission,
                            onDismiss = updates::dismiss,
                        )
                    },
                )
            }

            if (trailerIntro) {
                TrailerIntroDialog(
                    onPlay = { viewModel.answerTrailerIntro(true) },
                    onTurnOff = { viewModel.answerTrailerIntro(false) },
                    onDismiss = viewModel::dismissTrailerIntro,
                )
            }

            launching?.let { LaunchOverlay(it, language) }
            pinDialog?.let { dialog ->
                PinDialog(state = dialog, onSubmit = viewModel::submitPin, onDismiss = viewModel::dismissPin)
            }
            if (joiningTogether && togetherRepo != null) {
                val myName = togetherName(state)
                io.github.diamondrubinny.scary.ui.together.TogetherJoinDialog(
                    state = togetherState,
                    onJoin = { code -> togetherRepo.join(code, myName) },
                    onDismiss = {
                        joiningTogether = false
                        if (togetherState.phase != io.github.diamondrubinny.scary.data.TogetherRepository.Phase.TOGETHER) togetherRepo.leave()
                    },
                    onChooseTogether = {
                        joiningTogether = false
                        offeredTogether = emptySet()
                        pickingTogether = true
                        togetherRepo.host(myName, null)
                    },
                )
            }
            if (pickingTogether && togetherRepo != null) {
                val offer = {
                    val seed = (togetherState.code ?: "").hashCode().toLong() * 31 + offeredTogether.size
                    val list = viewModel.togetherCandidates(seed, offeredTogether)
                    offeredTogether = offeredTogether + list
                    togetherRepo.offer(list)
                }
                // The host's first list, as soon as the room is there (a friend who comes later gets it then).
                LaunchedEffect(togetherState.phase, togetherState.hosting, togetherState.candidates.isEmpty()) {
                    val open = togetherState.phase == io.github.diamondrubinny.scary.data.TogetherRepository.Phase.WAITING ||
                        togetherState.phase == io.github.diamondrubinny.scary.data.TogetherRepository.Phase.TOGETHER
                    if (open && togetherState.hosting && togetherState.choosing && togetherState.candidates.isEmpty()) offer()
                }
                io.github.diamondrubinny.scary.ui.together.TogetherPickScreen(
                    state = togetherState,
                    movieOf = viewModel::togetherMovie,
                    onToggle = togetherRepo::toggleLike,
                    onMore = if (togetherState.hosting) offer else null,
                    onChoose = { movie ->
                        togetherRepo.choose(viewModel.togetherFilm(movie.id) ?: io.github.diamondrubinny.scary.core.together.Together.Film(movie.imdbId))
                        pickingTogether = false
                        viewModel.openChosenFilm(movie)
                    },
                    onLeave = {
                        pickingTogether = false
                        togetherRepo.leave()
                    },
                    webLink = togetherRepo.webLink(togetherState.code),
                )
            }
            // The friend's TV: the room is one to choose in (its list comes from the host), or the host chose the film.
            LaunchedEffect(togetherState.phase, togetherState.choosing, togetherState.film) {
                val together = togetherState.phase == io.github.diamondrubinny.scary.data.TogetherRepository.Phase.TOGETHER
                if (joiningTogether && together && !togetherState.hosting && togetherState.choosing) {
                    joiningTogether = false
                    pickingTogether = true
                }
                val chosen = togetherState.film
                if (pickingTogether && together && !togetherState.hosting && !togetherState.choosing && chosen != null) {
                    pickingTogether = false
                    viewModel.openTogetherFilm(chosen, togetherState.peers.firstOrNull().orEmpty())
                }
            }
            // Joined a friend's room: their film's page opens, and the dialog closes.
            LaunchedEffect(togetherState.phase, togetherState.film) {
                val film = togetherState.film
                if (joiningTogether && film != null && !togetherState.hosting &&
                    togetherState.phase == io.github.diamondrubinny.scary.data.TogetherRepository.Phase.TOGETHER
                ) {
                    joiningTogether = false
                    viewModel.openTogetherFilm(film, togetherState.peers.firstOrNull().orEmpty())
                }
            }

            MessageBanner(
                message = message,
                onDismiss = viewModel::consumeMessage,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Every home row back to its first card. scrollToItem suspends, and while it waits the rows being composed add their
 * own states to [rowStates] (the screen asks for each row's state with getOrPut): walking the map itself then threw
 * ConcurrentModificationException and closed SCARY (seen on a TV on 21 Dec 2026, on changing tab). So the states
 * there are when the walk starts are walked; one added meanwhile is new, and starts at its first card anyway.
 */
private suspend fun scrollRowsToStart(rowStates: Map<String, LazyListState>) {
    rowStates.values.toList().forEach { it.scrollToItem(0) }
}

private fun Context.versionName(): String = try {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0)
    }
    info.versionName.orEmpty()
} catch (_: PackageManager.NameNotFoundException) {
    ""
}

/** Which AI settings dialog is open. */
private enum class AiDialogKind { PROVIDER, KEY, KEY_FOR, URL, MODEL }

/**
 * How far past the screen's edge the lists keep their items ready (Compose's cache window): the next row down, and the
 * next few posters along a row, are put together in the idle time between frames, so the frame in which they scroll
 * into view has nothing left to build. Behind, a little is kept so that turning back is as smooth.
 */
private val RowsCacheWindow = LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.25f)

private val CardsCacheWindow = LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.25f)

/** The name a friend sees in Brother night: the viewer's profile, else a plain word. */
@Composable
private fun togetherName(state: io.github.diamondrubinny.scary.ui.home.HomeUiState): String =
    io.github.diamondrubinny.scary.core.profiles.Profiles.active(state.profiles, state.activeProfileId).name
        .ifEmpty { stringResource(R.string.together_default_name) }
