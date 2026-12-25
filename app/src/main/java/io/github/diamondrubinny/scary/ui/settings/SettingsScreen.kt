// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.settings

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import io.github.diamondrubinny.scary.ui.components.ScaryButton
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.platform.LocalContext
import io.github.diamondrubinny.scary.stability.HealthLog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.data.SettingsRepository
import io.github.diamondrubinny.scary.ai.AiTask
import io.github.diamondrubinny.scary.core.ai.AiProvider
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.ui.components.CreditLine
import io.github.diamondrubinny.scary.ui.components.DataCredit
import io.github.diamondrubinny.scary.ui.components.FearMeter
import io.github.diamondrubinny.scary.ui.components.FocusSurface
import io.github.diamondrubinny.scary.ui.components.SupportScary
import io.github.diamondrubinny.scary.ui.components.TOUCH_TARGET
import io.github.diamondrubinny.scary.ui.components.minutesShown
import io.github.diamondrubinny.scary.ui.home.CatalogStatusUi
import io.github.diamondrubinny.scary.ui.home.DocumentKind
import io.github.diamondrubinny.scary.ui.home.SidePadding
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import io.github.diamondrubinny.scary.ui.theme.mixedLanguage
import io.github.diamondrubinny.scary.ui.theme.scaryLayout
import io.github.diamondrubinny.scary.ui.trailer.TrailerDiagnostics
import io.github.diamondrubinny.scary.update.UpdateState
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import kotlinx.coroutines.delay

class SettingsActions(
    val onToggleLanguage: () -> Unit,
    val onToggleEffects: () -> Unit,
    val onCycleNightFear: () -> Unit,
    val onToggleSeasonalRows: () -> Unit,
    val onToggleAutoWatched: () -> Unit,
    val onToggleHideWatched: () -> Unit = {},
    val onToggleHiddenOrigins: () -> Unit = {},
    val onSystemSettings: () -> Unit,
    val onToggleSounds: () -> Unit,
    val onToggleTrailerAutoplay: () -> Unit,
    val onToggleTrailerSound: () -> Unit,
    val onCycleSleepTimer: () -> Unit,
    val onOpenStats: () -> Unit,
    val onSetupPin: () -> Unit,
    val onCycleLockLevel: () -> Unit,
    val onTurnOffLock: () -> Unit,
    val onToggleFamilyNight: () -> Unit,
    val onToggleOnline: () -> Unit,
    /** Reads the online rows again now. */
    val onRefreshFilms: () -> Unit = {},
    /** "Film catalog": asks for the newest catalog now. */
    val onUpdateCatalog: () -> Unit = {},
    val onRequestDefaultHome: () -> Unit,
    val onOpenAccessibility: () -> Unit,
    val onOpenTmdb: () -> Unit,
    val onOpenPhoneRemote: () -> Unit = {},
    val onOpenTmdbAccount: () -> Unit = {},
    val onOpenRealDebrid: () -> Unit = {},
    val onOpenProfiles: () -> Unit = {},
    /** The TV's VPN apps, asked when the row is pressed. */
    val vpnApps: () -> List<io.github.diamondrubinny.scary.data.VpnWatcher.VpnApp> = { emptyList() },
    /** SCARY's own tunnel and the TV's VPN apps, for the VPN window. */
    val vpn: VpnActions = VpnActions(),
    val onOpenStremioAccount: () -> Unit = {},
    val onOpenHomeRows: () -> Unit = {},
    /** "Compact home screen": My list, Watched and the mood and time rows off or on together. */
    val onToggleCompactHome: () -> Unit = {},
    val onOpenTastePicker: () -> Unit = {},
    val onClearRecent: () -> Unit = {},
    val onCheckForUpdates: () -> Unit = {},
    val onToggleAi: () -> Unit = {},
    val onAiProvider: () -> Unit = {},
    val onAiKey: () -> Unit = {},
    val onAiModel: () -> Unit = {},
    val onAiUrl: () -> Unit = {},
    val onAiTest: () -> Unit = {},
    val onToggleAiTaste: () -> Unit = {},
    val onToggleAiHomeRow: () -> Unit = {},
    val onDeleteAiKeys: () -> Unit = {},
    val onToggleAutoUpdate: () -> Unit = {},
    val onOpenRentCountry: () -> Unit,
    val onOpenScreensaver: () -> Unit,
    val onOpenPrivacy: () -> Unit,
    val onOpenAccessibilityStatement: () -> Unit,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    language: Language,
    effectsEnabled: Boolean,
    nightMaxFear: Int,
    soundsEnabled: Boolean,
    trailerAutoplay: Boolean,
    trailerSound: Boolean,
    /** When the sleep timer ends (wall clock), or null when it is off. */
    sleepAtMillis: Long?,
    parentalEnabled: Boolean,
    lockFromFear: Int,
    familyNight: Boolean,
    seasonalRows: Boolean,
    autoWatched: Boolean,
    hideWatched: Boolean = false,
    /** Arab and Indian films stay off the shelves; false when the viewer chose to show them. */
    hideOrigins: Boolean = true,
    /** The TMDB account's name when signed in, null otherwise. */
    tmdbAccountName: String? = null,
    /** The connected Real-Debrid account's name; empty when connected without one; null when not connected. */
    realDebridName: String? = null,
    /** The viewer on screen, for the Profiles row. */
    profileName: String = "",
    /** Whether a VPN is on, for the VPN row. */
    vpnActive: Boolean = false,
    /** SCARY's own tunnel, and its kill switch, for the VPN window. */
    tunnelState: io.github.diamondrubinny.scary.data.VpnRepository.State = io.github.diamondrubinny.scary.data.VpnRepository.State.None,
    vpnKillSwitch: Boolean = false,
    stremioConnected: Boolean = false,
    onlineEnabled: Boolean,
    isDefaultHome: Boolean,
    homeButtonServiceOn: Boolean,
    tmdbKeyMask: String?,
    /** The country rent and buy offers are for; null when neither the settings nor the device name one. */
    rentCountryName: String?,
    rentCountryAutomatic: Boolean,
    versionName: String,
    actions: SettingsActions,
    returningFrom: DocumentKind? = null,
    returningFromStats: Boolean = false,
    returningFromRemote: Boolean = false,
    phoneRemoteOn: Boolean = false,
    lovedCount: Int = 0,
    recentCount: Int = 0,
    returningFromTaste: Boolean = false,
    returningFromRows: Boolean = false,
    /** How many home screen rows the viewer turned off. */
    hiddenRowCount: Int = 0,
    /** Whether My list, Watched and the mood and time rows are all off (Settings → Compact home screen). */
    compactHome: Boolean = false,
    updateState: UpdateState = UpdateState.Idle,
    autoUpdateCheck: Boolean = true,
    ai: AiSettingsState = AiSettingsState(),
    /** When the online rows were last read (wall clock); null when never. */
    filmsReadAt: Long? = null,
    /** The film catalog on this TV, and how asking for a newer one went. */
    catalogStatus: CatalogStatusUi = CatalogStatusUi(),
) {
    val firstFocus = remember { FocusRequester() }
    val privacyFocus = remember { FocusRequester() }
    val statementFocus = remember { FocusRequester() }
    val statsFocus = remember { FocusRequester() }
    val remoteFocus = remember { FocusRequester() }
    val tasteFocus = remember { FocusRequester() }
    val homeRowsFocus = remember { FocusRequester() }
    // The list is long: it is in sections, each with a heading and a button in the jump bar that goes to its first row.
    val filmsFocus = remember { FocusRequester() }
    val displayFocus = remember { FocusRequester() }
    val rowsFocus = remember { FocusRequester() }
    val soundFocus = remember { FocusRequester() }
    val parentsFocus = remember { FocusRequester() }
    val aiFocus = remember { FocusRequester() }
    val aboutFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        // Back from a document lands on the row that opened it, not at the top.
        val target = when {
            returningFromStats -> statsFocus
            returningFromRemote -> remoteFocus
            returningFromTaste -> tasteFocus
            returningFromRows -> homeRowsFocus
            returningFrom == DocumentKind.Privacy -> privacyFocus
            returningFrom == DocumentKind.Accessibility -> statementFocus
            else -> firstFocus
        }
        runCatching { target.requestFocus() }
    }

    // The TV's own rule puts every focused row at 30% of the screen, which pushed the title off as soon as the screen
    // opened: here a row scrolls only when it nears an edge (SettingsScroll).
    // The home screen and the remote's Home button are a TV's: on a phone or a tablet SCARY is an ordinary app.
    val tv = scaryLayout.tv
    val targets = listOfNotNull(
        JumpTarget("home", R.string.settings_home_section, firstFocus).takeIf { tv },
        JumpTarget("films", R.string.settings_section_films, filmsFocus),
        JumpTarget("display", R.string.settings_section_display, displayFocus),
        JumpTarget("rows", R.string.settings_section_rows, rowsFocus),
        JumpTarget("sound", R.string.settings_section_sound, soundFocus),
        JumpTarget("parents", R.string.settings_section_parents, parentsFocus),
        JumpTarget("ai", R.string.settings_ai_section, aiFocus),
        JumpTarget("about", R.string.settings_about, aboutFocus),
    )
    // Noir 2 (docs/NOIR2_PLAN.md): on a TV the sections stand in a pane of their own beside the list, always in
    // sight, and the one the remote is in is marked. A phone or a tablet keeps the line of jump buttons.
    val twoPanes = !scaryLayout.narrow
    val scroll = rememberScrollState()
    val tracker = remember(scroll) { SectionTracker(scroll) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides SettingsScroll, LocalSectionTracker provides tracker) {
    Row(Modifier.fillMaxSize()) {
    if (twoPanes) SettingsSidePane(targets, tracker)
    Column(
        modifier = Modifier
            .weight(1f)
            .verticalScroll(scroll)
            .padding(horizontal = SidePadding, vertical = 28.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BasicText(
            stringResource(R.string.settings_title),
            style = ScaryType.Display.copy(fontSize = ScaryType.Display.fontSize * 0.7f),
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
        )
        if (!twoPanes) SettingsJumpBar(targets)
        if (tv) {
            BasicText(
                stringResource(R.string.settings_home_section),
                style = ScaryType.RowTitle,
                modifier = Modifier.sectionStart(tracker, R.string.settings_home_section).semantics { heading() },
            )
            SettingRow(
                label = stringResource(R.string.settings_default_home),
                value = stringResource(if (isDefaultHome) R.string.value_home_yes else R.string.value_home_no),
                onClick = actions.onRequestDefaultHome,
                modifier = Modifier.focusRequester(firstFocus),
            )
            SettingRow(
                label = stringResource(R.string.settings_home_button),
                value = stringResource(if (homeButtonServiceOn) R.string.value_home_button_on else R.string.value_home_button_off),
                onClick = actions.onOpenAccessibility,
            )
            BasicText(stringResource(R.string.settings_home_note), style = ScaryType.Caption)
        }
        SectionHeading(R.string.settings_section_films)
        SettingRow(
            label = stringResource(R.string.settings_online),
            value = stringResource(if (onlineEnabled) R.string.value_on else R.string.value_off),
            checked = onlineEnabled,
            onClick = actions.onToggleOnline,
            modifier = (if (tv) Modifier else Modifier.focusRequester(firstFocus)).focusRequester(filmsFocus),
        )
        BasicText(stringResource(R.string.settings_online_note), style = ScaryType.Caption)
        SettingRow(
            label = stringResource(R.string.settings_tmdb),
            value = tmdbKeyMask ?: stringResource(R.string.value_tmdb_none),
            onClick = actions.onOpenTmdb,
        )
        SettingRow(
            label = stringResource(R.string.settings_tmdb_account),
            value = tmdbAccountName ?: stringResource(R.string.value_tmdb_account_none),
            onClick = actions.onOpenTmdbAccount,
            modifier = Modifier.testTag(TMDB_ACCOUNT_ROW_TAG),
        )
        // The credit is English only; keep its punctuation in place inside a right-to-left layout.
        BasicText(stringResource(R.string.tmdb_attribution), style = ScaryType.Caption.mixedLanguage())
        if (onlineEnabled) {
            // New films arrive by themselves a few times a day; this reads them now, and shows when they last were.
            val readAt = filmsReadAt?.let { at -> remember(at) { java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.ROOT).format(java.util.Date(at)) } }
            SettingRow(
                label = stringResource(R.string.settings_refresh_films),
                value = readAt?.let { stringResource(R.string.settings_refresh_films_last, it) } ?: stringResource(R.string.settings_refresh_films_never),
                onClick = actions.onRefreshFilms,
                modifier = Modifier.testTag(REFRESH_FILMS_ROW_TAG),
            )
            // The film catalog itself (docs/CATALOG_V2_PLAN.md): it comes by itself once a day; OK asks for it now. The
            // line under it says the day it was built and what it holds, so "is it up to date?" has an answer.
            SettingRow(
                label = stringResource(R.string.settings_catalog),
                value = stringResource(
                    when (catalogStatus.phase) {
                        CatalogStatusUi.Phase.IDLE -> R.string.catalog_update_now
                        CatalogStatusUi.Phase.UPDATING -> R.string.catalog_status_updating
                        CatalogStatusUi.Phase.UPDATED -> R.string.catalog_status_updated
                        CatalogStatusUi.Phase.UP_TO_DATE -> R.string.catalog_status_current
                        CatalogStatusUi.Phase.FAILED -> R.string.catalog_status_failed
                    },
                ),
                onClick = actions.onUpdateCatalog,
                modifier = Modifier.testTag(CATALOG_ROW_TAG),
            )
            val built = catalogStatus.generated
            BasicText(
                text = if (built == null) {
                    stringResource(R.string.catalog_note_none)
                } else {
                    // The feed's day is ISO (2026-12-20): shown day first, as the other dates of this screen are.
                    val day = built.split('-').asReversed().joinToString(".")
                    stringResource(R.string.catalog_note, day, catalogStatus.films.toString(), catalogStatus.people.toString())
                },
                style = ScaryType.Caption.mixedLanguage(),
                modifier = Modifier.padding(horizontal = 18.dp).testTag(CATALOG_NOTE_TAG).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        SettingRow(
            label = stringResource(R.string.settings_origins),
            value = stringResource(if (hideOrigins) R.string.value_origins_hidden else R.string.value_origins_shown),
            onClick = actions.onToggleHiddenOrigins,
            modifier = Modifier.testTag(ORIGINS_ROW_TAG),
        )
        BasicText(stringResource(R.string.settings_origins_note), style = ScaryType.Caption)
        // SCARY's own tunnel with the viewer's settings file, and the way to the TV's VPN apps (VpnDialog).
        var vpnOpen by remember { mutableStateOf<List<io.github.diamondrubinny.scary.data.VpnWatcher.VpnApp>?>(null) }
        vpnOpen?.let { apps ->
            // The dialog borrows SettingRow: its rows are not rows of this list, and must not move the pane's mark.
            CompositionLocalProvider(LocalSectionTracker provides null) {
                VpnDialog(state = tunnelState, killSwitch = vpnKillSwitch, apps = apps, actions = actions.vpn, onDismiss = { vpnOpen = null })
            }
        }
        SettingRow(
            label = stringResource(R.string.settings_vpn),
            value = vpnStateWords(tunnelState)?.takeIf { tunnelState is io.github.diamondrubinny.scary.data.VpnRepository.State.Up || !vpnActive }
                ?: stringResource(if (vpnActive) R.string.vpn_on else R.string.vpn_off),
            onClick = { vpnOpen = actions.vpnApps() },
            modifier = Modifier.testTag(VPN_ROW_TAG),
        )
        BasicText(stringResource(R.string.settings_vpn_note), style = ScaryType.Caption)
        SettingRow(
            label = stringResource(R.string.settings_profiles),
            value = profileName,
            onClick = actions.onOpenProfiles,
            modifier = Modifier.testTag(PROFILES_ROW_TAG),
        )
        SettingRow(
            label = stringResource(R.string.settings_realdebrid),
            value = realDebridName?.ifBlank { stringResource(R.string.rd_connected) } ?: stringResource(R.string.value_rd_none),
            onClick = actions.onOpenRealDebrid,
            modifier = Modifier.testTag(REAL_DEBRID_ROW_TAG),
        )
        SettingRow(
            label = stringResource(R.string.settings_stremio_account),
            value = stringResource(if (stremioConnected) R.string.stremio_connected else R.string.stremio_signed_out),
            onClick = actions.onOpenStremioAccount,
            modifier = Modifier.testTag(STREMIO_ROW_TAG),
        )
        // The phone remote lets a phone steer the TV.
        if (tv) {
            SettingRow(
                label = stringResource(R.string.settings_phone_remote),
                value = stringResource(if (phoneRemoteOn) R.string.value_on else R.string.value_off),
                // Not a switch: OK opens the remote's own screen, it does not turn it on or off.
                onClick = actions.onOpenPhoneRemote,
                modifier = Modifier.focusRequester(remoteFocus).testTag(PHONE_REMOTE_ROW_TAG),
            )
            BasicText(stringResource(R.string.settings_phone_remote_note), style = ScaryType.Caption)
        }
        SettingRow(
            label = stringResource(R.string.settings_rent_country),
            value = when {
                rentCountryName == null -> stringResource(R.string.value_country_unknown)
                rentCountryAutomatic -> stringResource(R.string.value_country_auto, rentCountryName)
                else -> rentCountryName
            },
            onClick = actions.onOpenRentCountry,
        )
        BasicText(stringResource(R.string.settings_rent_country_note), style = ScaryType.Caption)
        SectionHeading(R.string.settings_section_display)
        SettingRow(
            label = stringResource(R.string.settings_language),
            value = language.nativeName,
            onClick = actions.onToggleLanguage,
            modifier = Modifier.testTag(LANGUAGE_ROW_TAG).focusRequester(displayFocus),
        )
        // The TV's own "Remove animations" (an accessibility setting) always wins: said here, so a still screen has a reason.
        val tvAnimations = SettingsRepository.systemAnimationsEnabled(LocalContext.current)
        SettingRow(
            label = stringResource(R.string.settings_effects),
            value = stringResource(
                when {
                    effectsEnabled && !tvAnimations -> R.string.value_effects_tv_off
                    effectsEnabled -> R.string.value_on
                    else -> R.string.value_off
                },
            ),
            onClick = actions.onToggleEffects,
            modifier = Modifier.testTag(EFFECTS_ROW_TAG),
        )
        SectionHeading(R.string.settings_section_rows)
        SettingRow(
            label = stringResource(R.string.settings_night_fear),
            value = stringResource(R.string.settings_night_fear_value, nightMaxFear),
            onClick = actions.onCycleNightFear,
            modifier = Modifier.focusRequester(rowsFocus),
            trailing = { FearMeter(nightMaxFear) },
        )
        SettingRow(
            label = stringResource(R.string.settings_seasonal),
            value = stringResource(if (seasonalRows) R.string.value_on else R.string.value_off),
            checked = seasonalRows,
            onClick = actions.onToggleSeasonalRows,
        )
        SettingRow(
            label = stringResource(R.string.settings_auto_watched),
            value = stringResource(if (autoWatched) R.string.value_on else R.string.value_off),
            checked = autoWatched,
            onClick = actions.onToggleAutoWatched,
        )
        BasicText(stringResource(R.string.settings_auto_watched_note), style = ScaryType.Caption)
        SettingRow(
            label = stringResource(R.string.settings_hide_watched),
            value = stringResource(if (hideWatched) R.string.value_on else R.string.value_off),
            checked = hideWatched,
            onClick = actions.onToggleHideWatched,
            modifier = Modifier.testTag(HIDE_WATCHED_ROW_TAG),
        )
        BasicText(stringResource(R.string.settings_hide_watched_note), style = ScaryType.Caption)
        SettingRow(
            label = stringResource(R.string.settings_compact_home),
            value = stringResource(if (compactHome) R.string.value_on else R.string.value_off),
            checked = compactHome,
            onClick = actions.onToggleCompactHome,
            modifier = Modifier.testTag(COMPACT_HOME_ROW_TAG),
        )
        BasicText(stringResource(R.string.settings_compact_home_note), style = ScaryType.Caption)
        SettingRow(
            label = stringResource(R.string.settings_home_rows),
            value = if (hiddenRowCount > 0) stringResource(R.string.home_rows_hidden_count, hiddenRowCount) else stringResource(R.string.home_rows_all),
            onClick = actions.onOpenHomeRows,
            modifier = Modifier.focusRequester(homeRowsFocus).testTag(HOME_ROWS_ROW_TAG),
        )
        SettingRow(
            label = stringResource(R.string.taste_title),
            value = pluralStringResource(R.plurals.settings_taste_value, lovedCount, lovedCount),
            onClick = actions.onOpenTastePicker,
            modifier = Modifier.focusRequester(tasteFocus).testTag(TASTE_ROW_TAG),
        )
        // Clearing asks once more; moving away takes the question back.
        var confirmClearRecent by remember { mutableStateOf(false) }
        SettingRow(
            label = stringResource(if (confirmClearRecent) R.string.settings_clear_recent_confirm else R.string.settings_clear_recent),
            value = if (recentCount == 0) stringResource(R.string.settings_clear_recent_empty) else pluralStringResource(R.plurals.settings_clear_recent_value, recentCount, recentCount),
            onClick = {
                when {
                    recentCount == 0 -> Unit
                    confirmClearRecent -> {
                        confirmClearRecent = false
                        actions.onClearRecent()
                    }
                    else -> confirmClearRecent = true
                }
            },
            modifier = Modifier
                .onFocusChanged { if (!it.hasFocus) confirmClearRecent = false }
                .testTag(CLEAR_RECENT_ROW_TAG),
        )
        BasicText(stringResource(R.string.settings_clear_recent_note), style = ScaryType.Caption)
        SettingRow(
            label = stringResource(R.string.settings_stats),
            value = null,
            onClick = actions.onOpenStats,
            modifier = Modifier.focusRequester(statsFocus).testTag(STATS_ROW_TAG),
        )
        SectionHeading(R.string.settings_section_sound)
        SettingRow(
            label = stringResource(R.string.settings_sounds),
            value = stringResource(if (soundsEnabled) R.string.value_on else R.string.value_off),
            checked = soundsEnabled,
            onClick = actions.onToggleSounds,
            modifier = Modifier.focusRequester(soundFocus),
        )
        SettingRow(
            label = stringResource(R.string.settings_trailer_autoplay),
            value = stringResource(if (trailerAutoplay) R.string.value_on else R.string.value_off),
            checked = trailerAutoplay,
            onClick = actions.onToggleTrailerAutoplay,
            modifier = Modifier.testTag(TRAILER_AUTOPLAY_ROW_TAG),
        )
        if (trailerAutoplay) {
            SettingRow(
                label = stringResource(R.string.settings_trailer_sound),
                value = stringResource(if (trailerSound) R.string.value_on else R.string.value_off),
                checked = trailerSound,
                onClick = actions.onToggleTrailerSound,
            )
        }
        BasicText(stringResource(R.string.settings_trailer_note), style = ScaryType.Caption)
        // What happened to the last trailer, for when they don't play (the TV's WebView, or YouTube's answer).
        val lastTrailer by TrailerDiagnostics.last.collectAsState()
        lastTrailer?.let { status ->
            BasicText(stringResource(R.string.settings_trailer_last, status), style = ScaryType.Caption.mixedLanguage())
        }
        SettingRow(
            label = stringResource(R.string.settings_screensaver),
            value = stringResource(R.string.value_screensaver),
            onClick = actions.onOpenScreensaver,
        )
        BasicText(stringResource(R.string.settings_screensaver_note), style = ScaryType.Caption)
        // The countdown refreshes on its own while settings stay open.
        val sleepMinutes by produceState(sleepAtMillis?.let(::minutesShown) ?: 0, sleepAtMillis) {
            while (true) {
                value = sleepAtMillis?.let(::minutesShown) ?: 0
                delay(30_000)
            }
        }
        SettingRow(
            label = stringResource(R.string.settings_sleep_timer),
            value = if (sleepMinutes > 0) stringResource(R.string.sleep_left, sleepMinutes) else stringResource(R.string.sleep_off),
            onClick = actions.onCycleSleepTimer,
            modifier = Modifier.testTag(SLEEP_ROW_TAG),
        )
        BasicText(stringResource(R.string.settings_sleep_timer_note), style = ScaryType.Caption)
        SectionHeading(R.string.settings_section_parents)
        SettingRow(
            label = stringResource(R.string.settings_parental),
            value = stringResource(if (parentalEnabled) R.string.value_lock_on else R.string.value_lock_off),
            onClick = if (parentalEnabled) actions.onTurnOffLock else actions.onSetupPin,
            modifier = Modifier.focusRequester(parentsFocus),
        )
        if (parentalEnabled) {
            SettingRow(
                label = stringResource(R.string.settings_lock_level),
                value = stringResource(R.string.settings_lock_level_value, lockFromFear),
                onClick = actions.onCycleLockLevel,
                trailing = { FearMeter(lockFromFear) },
            )
            SettingRow(
                label = stringResource(R.string.settings_change_pin),
                value = null,
                onClick = actions.onSetupPin,
            )
        }
        BasicText(stringResource(R.string.settings_parental_note), style = ScaryType.Caption)
        SettingRow(
            label = stringResource(R.string.settings_family_night),
            value = stringResource(if (familyNight) R.string.value_on else R.string.value_off),
            checked = familyNight,
            onClick = actions.onToggleFamilyNight,
        )
        BasicText(
            stringResource(if (parentalEnabled) R.string.settings_family_night_note else R.string.settings_family_night_note_no_pin),
            style = ScaryType.Caption,
        )
        AiSection(ai, actions, aiFocus)
        BasicText(
            stringResource(R.string.settings_about),
            style = ScaryType.RowTitle,
            modifier = Modifier.padding(top = 14.dp).sectionStart(tracker, R.string.settings_about).semantics { heading() },
        )
        BasicText(stringResource(R.string.settings_about_text, versionName), style = ScaryType.Body)
        SettingRow(
            label = stringResource(R.string.settings_system),
            value = null,
            onClick = actions.onSystemSettings,
            modifier = Modifier.focusRequester(aboutFocus),
        )
        if (updateState != UpdateState.NotOfficial) {
            SettingRow(
                label = stringResource(R.string.settings_update_check),
                value = when (updateState) {
                    UpdateState.Checking -> stringResource(R.string.settings_update_checking)
                    is UpdateState.UpToDate -> stringResource(R.string.settings_update_up_to_date, updateState.versionCode, checkedAt(updateState.checkedAt))
                    is UpdateState.Available -> stringResource(R.string.settings_update_available, updateState.manifest.versionCode)
                    is UpdateState.Downloading -> stringResource(R.string.update_downloading, updateState.percent)
                    is UpdateState.Failed -> stringResource(R.string.settings_update_failed)
                    else -> null
                },
                onClick = actions.onCheckForUpdates,
                modifier = Modifier.testTag(UPDATE_CHECK_ROW_TAG),
            )
            SettingRow(
                label = stringResource(R.string.settings_update_auto),
                value = stringResource(if (autoUpdateCheck) R.string.value_on else R.string.value_off),
                checked = autoUpdateCheck,
                onClick = actions.onToggleAutoUpdate,
            )
            BasicText(stringResource(R.string.settings_update_note), style = ScaryType.Caption)
        } else {
            // A fork's or a developer's own build: the official repository's updates could not install over it.
            BasicText(stringResource(R.string.settings_update_not_official), style = ScaryType.Caption)
        }
        Diagnostics()
        // Where the movies come from, said plainly: SCARY holds no video and only hands movies to installed apps.
        // A build made with the sources feature says what that build does, not what the official one does.
        val sources = androidx.compose.ui.res.booleanResource(R.bool.rd_sources_enabled)
        BasicText(stringResource(if (sources) R.string.settings_content_notice_sources else R.string.settings_content_notice), style = ScaryType.Body)
        CreditLine()
        DataCredit()
        SupportScary(Modifier.padding(vertical = 8.dp))
        SettingRow(
            label = stringResource(R.string.settings_privacy),
            value = null,
            onClick = actions.onOpenPrivacy,
            modifier = Modifier.focusRequester(privacyFocus),
        )
        SettingRow(
            label = stringResource(R.string.settings_accessibility_statement),
            value = null,
            onClick = actions.onOpenAccessibilityStatement,
            modifier = Modifier.focusRequester(statementFocus),
        )
    }
    }
    }
}

/** Test tag of the phone remote's row. */
const val PHONE_REMOTE_ROW_TAG = "phoneRemoteRow"
const val HIDE_WATCHED_ROW_TAG = "hideWatchedRow"
const val COMPACT_HOME_ROW_TAG = "compactHomeRow"
const val ORIGINS_ROW_TAG = "originsRow"
const val HOME_ROWS_ROW_TAG = "homeRowsRow"
const val TMDB_ACCOUNT_ROW_TAG = "tmdbAccountRow"
const val REAL_DEBRID_ROW_TAG = "realDebridRow"
const val PROFILES_ROW_TAG = "profilesRow"
const val VPN_ROW_TAG = "vpnRow"
const val STREMIO_ROW_TAG = "stremioRow"
const val TASTE_ROW_TAG = "tasteRow"
const val CLEAR_RECENT_ROW_TAG = "clearRecentRow"
const val UPDATE_CHECK_ROW_TAG = "updateCheckRow"
const val AI_ENABLED_ROW_TAG = "aiEnabledRow"
const val LANGUAGE_ROW_TAG = "languageRow"
const val AI_PROVIDER_ROW_TAG = "aiProviderRow"

/** The AI section's values, as settings show them. */
data class AiSettingsState(
    val enabled: Boolean = true,
    val provider: AiProvider = AiProvider.DEFAULT,
    val keyMask: String? = null,
    val model: String? = null,
    val customUrl: String = "",
    val shareTaste: Boolean = false,
    val homeRow: Boolean = true,
    val test: AiTask<String> = AiTask.Idle,
)

/**
 * AI: on or off; the service (Pollinations' free one, or one with the viewer's key); its key, model, and for a custom
 * service its address; a connection test; whether a short taste summary may be sent; the home screen's chips; and
 * deleting every key (asked twice).
 */
@Composable
private fun AiSection(ai: AiSettingsState, actions: SettingsActions, firstRow: FocusRequester) {
    BasicText(
        stringResource(R.string.settings_ai_section),
        style = ScaryType.RowTitle,
        modifier = Modifier.padding(top = 14.dp).sectionStart(LocalSectionTracker.current, R.string.settings_ai_section).semantics { heading() },
    )
    SettingRow(
        label = stringResource(R.string.settings_ai_enabled),
        value = stringResource(if (ai.enabled) R.string.value_on else R.string.value_off),
        checked = ai.enabled,
        onClick = actions.onToggleAi,
        modifier = Modifier.testTag(AI_ENABLED_ROW_TAG).focusRequester(firstRow),
    )
    if (!ai.enabled) return
    SettingRow(
        label = stringResource(R.string.settings_ai_provider),
        value = ai.provider.displayName,
        onClick = actions.onAiProvider,
        modifier = Modifier.testTag(AI_PROVIDER_ROW_TAG),
    )
    if (ai.provider == AiProvider.CUSTOM) {
        SettingRow(
            label = stringResource(R.string.settings_ai_url),
            value = ai.customUrl.ifEmpty { stringResource(R.string.value_ai_none) },
            onClick = actions.onAiUrl,
        )
    }
    if (!ai.provider.free) {
        SettingRow(
            label = stringResource(R.string.settings_ai_key),
            value = ai.keyMask ?: stringResource(R.string.value_ai_none),
            onClick = actions.onAiKey,
        )
        SettingRow(
            label = stringResource(R.string.settings_ai_model),
            value = ai.model ?: stringResource(R.string.ai_model_auto),
            onClick = actions.onAiModel,
        )
    }
    SettingRow(
        label = stringResource(R.string.settings_ai_test),
        value = when (ai.test) {
            AiTask.Loading -> stringResource(R.string.ai_thinking)
            is AiTask.Done -> stringResource(R.string.value_ai_test_ok)
            is AiTask.Failed -> stringResource(R.string.value_ai_test_failed)
            else -> null
        },
        onClick = actions.onAiTest,
    )
    (ai.test as? AiTask.Done)?.let { BasicText(it.value, style = ScaryType.Caption.mixedLanguage()) }
    (ai.test as? AiTask.Failed)?.let { failed -> io.github.diamondrubinny.scary.ui.ai.AiStatus(failed, onRetry = null, onSettings = null) }
    SettingRow(
        label = stringResource(R.string.settings_ai_share_taste),
        value = stringResource(if (ai.shareTaste) R.string.value_on else R.string.value_off),
        checked = ai.shareTaste,
        onClick = actions.onToggleAiTaste,
    )
    BasicText(stringResource(R.string.settings_ai_share_taste_note), style = ScaryType.Caption)
    SettingRow(
        label = stringResource(R.string.settings_ai_home_row),
        value = stringResource(if (ai.homeRow) R.string.value_on else R.string.value_off),
        checked = ai.homeRow,
        onClick = actions.onToggleAiHomeRow,
    )
    var confirmDelete by remember { mutableStateOf(false) }
    SettingRow(
        label = stringResource(if (confirmDelete) R.string.settings_ai_delete_keys_confirm else R.string.settings_ai_delete_keys),
        value = null,
        onClick = {
            if (confirmDelete) {
                confirmDelete = false
                actions.onDeleteAiKeys()
            } else {
                confirmDelete = true
            }
        },
        modifier = Modifier.onFocusChanged { if (!it.hasFocus) confirmDelete = false },
    )
    BasicText(stringResource(R.string.settings_ai_note), style = ScaryType.Caption)
}

/** Test tags of the sleep timer and "Your year in fear" rows. */
const val SLEEP_ROW_TAG = "sleepTimerRow"
const val STATS_ROW_TAG = "statsRow"

/** Test tag of the "Play trailers by themselves" row. */
const val TRAILER_AUTOPLAY_ROW_TAG = "trailerAutoplayRow"

/**
 * How the settings scroll to the focused row: it is kept between a tenth and three quarters of the screen's height, so
 * the rows after it stay in sight while going down, and nothing moves while it is already there.
 */
@OptIn(ExperimentalFoundationApi::class)
private object SettingsScroll : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val top = containerSize * 0.1f
        val bottom = containerSize * 0.75f
        return when {
            offset < top -> offset - top
            // Never so far that the row's own top leaves the window (a row taller than it).
            offset + size > bottom -> minOf(offset + size - bottom, offset - top).coerceAtLeast(0f)
            else -> 0f
        }
    }
}

/** A section of the settings and the row its jump button goes to. */
private class JumpTarget(val key: String, @param:androidx.annotation.StringRes val title: Int, val firstRow: FocusRequester)

/** Test tags of the jump bar and its buttons ("settingsJump:films"). */
const val SETTINGS_JUMP_TAG = "settingsJump"
fun settingsJumpTag(key: String) = "settingsJump:$key"

/**
 * "Jump to": one button per section of the settings, in a line under the title. A press moves the focus to that
 * section's first row (the list scrolls with it), so the last setting is two presses away, not forty rows down.
 */
@Composable
private fun SettingsJumpBar(targets: List<JumpTarget>) {
    BasicText(stringResource(R.string.settings_jump), style = ScaryType.Caption.copy(color = ScaryColors.Ash))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).testTag(SETTINGS_JUMP_TAG),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        targets.forEach { target ->
            ScaryButton(
                text = stringResource(target.title),
                onClick = { runCatching { target.firstRow.requestFocus() } },
                modifier = Modifier.testTag(settingsJumpTag(target.key)),
            )
        }
    }
}

/** A section's title in the list: a heading for screen readers too. */
@Composable
private fun SectionHeading(@androidx.annotation.StringRes title: Int) {
    BasicText(
        stringResource(title),
        style = ScaryType.RowTitle,
        modifier = Modifier.padding(top = 14.dp).sectionStart(LocalSectionTracker.current, title).semantics { heading() },
    )
}

/**
 * Where each section of the settings starts in the list and where the row under the remote stands, both measured from
 * the top of the whole list (so scrolling changes neither): the side pane marks the section that row is in.
 */
private class SectionTracker(val scroll: ScrollState) {
    val starts = mutableStateMapOf<Int, Float>()
    var focusedAt by mutableStateOf<Float?>(null)

    /** The section the focused row is in: the last one that starts at or above it. None until a row took the focus. */
    fun current(targets: List<JumpTarget>): JumpTarget? {
        val at = focusedAt ?: return null
        return targets.lastOrNull { target -> starts[target.title]?.let { it <= at } == true }
    }
}

/** Null outside the settings' own list (another screen that borrows [SettingRow], or a dialog opened from the list): nothing is tracked there. */
private val LocalSectionTracker = compositionLocalOf<SectionTracker?> { null }

/** How far down the whole list this is, whatever the list is scrolled to. */
private fun LayoutCoordinates.inList(tracker: SectionTracker): Float = positionInRoot().y + tracker.scroll.value

/** Tells [tracker] where the section named [title] starts. */
private fun Modifier.sectionStart(tracker: SectionTracker?, @androidx.annotation.StringRes title: Int): Modifier =
    if (tracker == null) {
        this
    } else {
        onGloballyPositioned { coordinates ->
            val at = coordinates.inList(tracker)
            if (tracker.starts[title] != at) tracker.starts[title] = at
        }
    }

/** How wide the sections' pane is on a TV. */
private val SidePaneWidth = 232.dp

/**
 * The sections of the settings, in a pane beside the list (a TV). OK on one moves the focus to that section's first
 * row, as the jump buttons do on a phone; the section the remote is in carries the red mark and says "selected".
 */
@Composable
private fun SettingsSidePane(targets: List<JumpTarget>, tracker: SectionTracker) {
    // Read here, not in the list: a move of the remote then redraws this pane only.
    val current = tracker.current(targets)
    Column(
        modifier = Modifier
            .width(SidePaneWidth)
            .padding(start = SidePadding, top = 28.dp, bottom = 28.dp)
            .background(ScaryColors.Surface, RoundedCornerShape(8.dp))
            .verticalScroll(rememberScrollState())
            .padding(10.dp)
            .selectableGroup()
            .testTag(SETTINGS_JUMP_TAG),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BasicText(
            stringResource(R.string.settings_jump),
            style = ScaryType.Caption.copy(color = ScaryColors.Ash),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
        targets.forEach { target ->
            val here = target.key == current?.key
            FocusSurface(
                onClick = { runCatching { target.firstRow.requestFocus() } },
                modifier = Modifier
                    .fillMaxWidth()
                    // A tablet on its side has this pane too, and a finger needs the height.
                    .heightIn(min = if (scaryLayout.tv) 0.dp else TOUCH_TARGET)
                    .testTag(settingsJumpTag(target.key))
                    .semantics { selected = here },
                shape = RoundedCornerShape(4.dp),
                focusedScale = 1.02f,
                containerColor = if (here) ScaryColors.SurfaceHigh else Color.Transparent,
            ) { focused ->
                Row(
                    modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Not by colour alone: the mark is a shape, and the words are lit.
                    Box(Modifier.size(width = 3.dp, height = 16.dp).background(if (here) ScaryColors.Accent else Color.Transparent))
                    BasicText(
                        stringResource(target.title),
                        style = ScaryType.Label.copy(color = if (here || focused) ScaryColors.Bone else ScaryColors.Ash),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingRow(
    label: String,
    value: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * For a setting that is on or off: a screen reader then calls the row a switch and reads its state ("Sounds, On,
     * switch") in place of a button named "Sounds: On". Null for every other row.
     */
    checked: Boolean? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    // In the settings' own list, the side pane marks the section this row is in while it has the focus.
    val tracker = LocalSectionTracker.current
    val at = remember { FloatArray(1) }
    // Noir: a setting is a line of words, parted from the next by a hairline; no box. The focus is the outline.
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .then(if (tracker == null) Modifier else Modifier.onGloballyPositioned { at[0] = it.inList(tracker) })
            .then(
                if (checked == null) {
                    Modifier
                } else {
                    Modifier.semantics {
                        toggleableState = ToggleableState(checked)
                        // The app's own word for the state, in the app's language (the system's may be another).
                        if (value != null) stateDescription = value
                    }
                },
            )
            .drawBehind {
                drawLine(ScaryColors.Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            },
        shape = RoundedCornerShape(3.dp),
        focusedScale = 1.01f,
        containerColor = Color.Transparent,
        contentDescription = if (value != null && checked == null) "$label: $value" else label,
        onFocusChanged = { focused -> if (focused && tracker != null) tracker.focusedAt = at[0] },
        role = if (checked == null) Role.Button else Role.Switch,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BasicText(label, style = ScaryType.BodyStrong, modifier = Modifier.weight(1f))
            trailing?.invoke()
            if (value != null) BasicText(value, style = ScaryType.Label.copy(color = ScaryColors.Candle))
        }
    }
}

/** When the last check ran, in the viewer's language: the time today, the date and time before that. */
@Composable
private fun checkedAt(millis: Long): String {
    val locale = LocalLocale.current.platformLocale
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    val today = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val format = if (today) {
        DateFormat.getTimeInstance(DateFormat.SHORT, locale)
    } else {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale)
    }
    return format.format(Date(millis))
}

/**
 * Settings → About → Diagnostics: the last crash, freezes and the online catalog's last answer (HealthLog), so a viewer
 * can show what went wrong with a photo. Only where in SCARY's code and when; kept on this TV.
 */
@Composable
private fun Diagnostics() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(HealthLog.read(context)) }
    BasicText(stringResource(R.string.diag_title), style = ScaryType.RowTitle, modifier = Modifier.padding(top = 14.dp).semantics { heading() })
    val code = ScaryType.Caption.copy(textDirection = TextDirection.Ltr)
    if (report.crash == null && report.freeze == null) BasicText(stringResource(R.string.diag_none), style = ScaryType.Caption)
    report.crash?.let { BasicText(stringResource(R.string.diag_crash, it), style = code, modifier = Modifier.testTag(DIAG_CRASH_TAG)) }
    report.freeze?.let { BasicText(stringResource(R.string.diag_freeze, it, report.freezes), style = code, modifier = Modifier.testTag(DIAG_FREEZE_TAG)) }
    report.online?.let { BasicText(stringResource(R.string.diag_online, it), style = code) }
    report.refresh?.let { BasicText(stringResource(R.string.diag_refresh, it), style = code) }
    report.quality?.let { BasicText(stringResource(R.string.diag_quality, it), style = code) }
    report.filmQuality?.let { BasicText(stringResource(R.string.diag_film_quality, it), style = code) }
    report.startup?.let { BasicText(stringResource(R.string.diag_startup, it), style = code) }
    report.drawing?.let { BasicText(stringResource(R.string.diag_drawing, it), style = code) }
    report.focus?.let { BasicText(stringResource(R.string.diag_focus, it), style = code) }
    // Why titles do or do not move: SCARY's own switch, and the TV's animation scale (0 removes every animation).
    val scale = remember { android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    BasicText(stringResource(R.string.diag_motion, scale.toString()), style = code)
    BasicText(stringResource(R.string.diag_note), style = ScaryType.Caption)
    if (report.crash != null || report.freeze != null) {
        SettingRow(
            label = stringResource(R.string.diag_clear),
            value = null,
            onClick = {
                HealthLog.clear(context)
                report = HealthLog.read(context)
            },
        )
    }
}

const val DIAG_CRASH_TAG = "diagCrash"
const val REFRESH_FILMS_ROW_TAG = "refreshFilmsRow"

/** The "Film catalog" row and the line under it. */
const val CATALOG_ROW_TAG = "catalogRow"
const val CATALOG_NOTE_TAG = "catalogNote"
const val EFFECTS_ROW_TAG = "effectsRow"
const val DIAG_FREEZE_TAG = "diagFreeze"
