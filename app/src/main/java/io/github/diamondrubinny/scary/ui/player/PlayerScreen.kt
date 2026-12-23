// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.player

import android.media.AudioManager
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import io.github.diamondrubinny.scary.core.player.PlaybackRecovery
import androidx.media3.ui.compose.PlayerSurface
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.common.Format
import androidx.media3.common.text.Cue
import io.github.diamondrubinny.scary.core.player.IntroSkip
import io.github.diamondrubinny.scary.core.player.Episodes
import io.github.diamondrubinny.scary.core.player.LanguagePrefs
import io.github.diamondrubinny.scary.core.player.Languages
import io.github.diamondrubinny.scary.core.player.OnlineSubtitles
import io.github.diamondrubinny.scary.core.player.SubtitleFiles
import io.github.diamondrubinny.scary.core.player.SubtitleTiming
import io.github.diamondrubinny.scary.core.player.FrameRateMatch
import io.github.diamondrubinny.scary.core.player.RemoteKeys
import io.github.diamondrubinny.scary.core.player.TrackChoice
import io.github.diamondrubinny.scary.core.player.TrackInfo
import io.github.diamondrubinny.scary.core.player.TrackKind
import io.github.diamondrubinny.scary.core.player.TrackMemory
import io.github.diamondrubinny.scary.core.player.TrackNames
import io.github.diamondrubinny.scary.core.realdebrid.RealDebrid
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.player.Bookmark
import io.github.diamondrubinny.scary.data.WatchStore
import io.github.diamondrubinny.scary.system.SleepTimer
import io.github.diamondrubinny.scary.ui.components.FocusSurface
import io.github.diamondrubinny.scary.ui.components.ScaryButton
import io.github.diamondrubinny.scary.ui.home.PlayerEpisode
import io.github.diamondrubinny.scary.ui.home.PlayerSession
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Test tags of the player. */
const val PLAYER_TAG = "player"
const val PLAYER_MARK_TAG = "playerMark"
const val PLAYER_BOOKMARKS_TAG = "playerBookmarks"
const val PLAYER_BOOKMARK_LIST_TAG = "playerBookmarkList"
const val PLAYER_SEEKBAR_TAG = "playerSeekBar"
const val PLAYER_SPEED_TAG = "playerSpeed"
const val PLAYER_TOAST_TAG = "playerToast"
const val PLAYER_NO_SOUND_TAG = "playerNoSound"
const val PLAYER_EPISODES_TAG = "playerEpisodes"
const val PLAYER_EPISODE_LIST_TAG = "playerEpisodeList"
const val PLAYER_FIND_EPISODES_TAG = "playerFindEpisodes"
const val PLAYER_MISSING_NEXT_TAG = "playerMissingNext"
const val PLAYER_SKIP_INTRO_TAG = "playerSkipIntro"
fun episodeTag(key: String) = "episode:$key"
const val PLAYER_RECOVERING_TAG = "playerRecovering"
const val PLAYER_FAILED_TAG = "playerFailed"
const val PLAYER_TRY_AGAIN_TAG = "playerTryAgain"
const val PLAYER_REPLAY_TAG = "playerWhatDidTheySay"
const val PLAYER_SUBTITLE_LATER_TAG = "playerSubtitleLater"
const val PLAYER_SUBTITLE_EARLIER_TAG = "playerSubtitleEarlier"
const val PLAYER_LOUDER_TAG = "playerLouder"
const val PLAYER_MATCH_RATE_TAG = "playerMatchRate"
const val PLAYER_INFO_TOGGLE_TAG = "playerInfoToggle"
const val PLAYER_INFO_TAG = "playerInfo"
const val PLAYER_SEEK_INDICATOR_TAG = "playerSeekIndicator"

class PlayerActions(
    /** Where the film is (and how long it is): saved now and then, and when the player closes. */
    val onProgress: (positionMs: Long, durationMs: Long) -> Unit,
    val onClose: () -> Unit,
    /** "Mark this spot"; false when it could not be kept. */
    val onBookmark: (positionMs: Long) -> Boolean,
    val onRemoveBookmark: (positionMs: Long) -> Unit,
    /** The next file in the same torrent. */
    val onPlayNext: () -> Unit,
    /** An episode chosen in the "Episodes" list, by its key. */
    val onPlayEpisode: (key: String) -> Unit = {},
    /** "Find more episodes": the viewer's sources, searched for the rest of the season. */
    val onFindEpisodes: () -> Unit = {},
    /** The next episode, asked for again with fresh lists when the player opened without one; null when none. */
    val findNext: suspend () -> io.github.diamondrubinny.scary.core.realdebrid.RealDebrid.RdFile? = { null },
)

/**
 * The internal player (Media3 ExoPlayer) for a file from the viewer's own Real-Debrid account.
 *
 * The remote, with the controls hidden: OK plays or pauses, holding OK marks the spot, left and right jump 10 seconds,
 * the media keys work, Back leaves. With the controls shown: a progress bar to move along (left and right, faster
 * while held; OK jumps there), jumps, play and pause, "Mark this spot" and the marked spots, audio and subtitle tracks,
 * subtitle size and delay, speed, picture, night sound, the next file of the torrent, and Close.
 *
 * It starts where it was asked to (a saved spot, a bookmark, or the start), keeps the screen on while playing, pauses
 * when the sleep timer ends, and when the TV cannot play the file as it is, tries Real-Debrid's converted (HLS) stream
 * once before saying so.
 */
@OptIn(UnstableApi::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    session: PlayerSession,
    bookmarks: List<Bookmark>,
    actions: PlayerActions,
    settings: WatchStore? = null,
    /** Brother night: watching this film with a friend on their TV; none when null. */
    together: io.github.diamondrubinny.scary.ui.together.TogetherLink? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // How long the controls stay with nothing pressed: five seconds, or longer where the viewer asked the TV for more
    // time to act (the system's accessibility setting "Time to take action").
    val hideAfterMs = remember(context) { controlsTimeoutMs(context) }
    val audioSession = remember(session) { context.getSystemService(AudioManager::class.java)?.generateAudioSessionId() ?: 0 }
    val player = remember(session) {
        // When the TV's own decoder fails to start, Media3 tries the next one able to play the format before giving up.
        val renderers = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderers)
            .setLoadControl(loadControl())
            // The film asks Android for the sound and gives it up when another app takes it (the Assistant, a call on a
            // phone): until 0.6.2 it asked for nothing, and played on top of whatever else was heard.
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                /* handleAudioFocus = */ true,
            )
            .setSeekBackIncrementMs(SEEK_MS)
            .setSeekForwardIncrementMs(SEEK_MS)
            .build()
            .also { exo -> if (audioSession > 0) exo.audioSessionId = audioSession }
    }
    val latestActions by rememberUpdatedState(actions)
    // What the viewer chose for this file, else in this series' last episode (docs/PLAYER_PRO_PLAN.md, item 18).
    val seriesKey = remember(session.key) { IntroSkip.seriesKey(session.playable.title) }
    fun memory(): TrackMemory? = settings?.trackMemory(session.key) ?: seriesKey?.let { settings?.seriesMemory(it) }
    fun rememberChoice(change: (TrackMemory) -> TrackMemory) {
        val store = settings ?: return
        val next = change(memory() ?: TrackMemory())
        store.rememberTracks(session.key, next)
        seriesKey?.let { store.rememberSeries(it, next) }
    }
    var videoAspect by remember { mutableFloatStateOf(16f / 9f) }
    var playing by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var ended by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var cues by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    // Why it stopped, for the message (core PlaybackRecovery): the file's format unless the player learned otherwise.
    var failReason by remember { mutableStateOf(PlaybackRecovery.Reason.FORMAT) }
    // Recovering by itself: how many tries in this run of trouble, what is being done now, and how long it has played well since.
    var recoveryAttempts by remember { mutableIntStateOf(0) }
    var recovering by remember { mutableStateOf<PlaybackRecovery.Action?>(null) }
    var playingWellMs by remember { mutableLongStateOf(0L) }
    var loadingPercent by remember { mutableIntStateOf(-1) }
    var triedConverted by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteraction by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    // The tracks to play, by TrackInfo.key: chosen by the viewer's languages at the start (core TrackChoice), then
    // in the track window; null subtitles are none. Kept across reloads (a subtitle file added, the converted stream).
    var wantedAudio by remember { mutableStateOf<String?>(null) }
    var wantedText by remember { mutableStateOf<String?>(null) }
    var tracksChosen by remember { mutableStateOf(false) }
    var showTracks by remember { mutableStateOf(false) }
    // Subtitle files of the torrent fetched so far ("x<index>" to the file on the TV), and the one being fetched.
    val loadedSubtitles = remember { mutableStateMapOf<String, File>() }
    var loadingSubtitle by remember { mutableStateOf<String?>(null) }
    // Subtitles found online (core OnlineSubtitles): what the service has for this film, the ones fetched and added to the
    // player so far (track id "o<index>"), and the language being fetched.
    val onlineSetting = remember(settings) { settings?.onlineSubtitles ?: MutableStateFlow(true) }
    val onlineAllowed by onlineSetting.collectAsState()
    val latestOnlineAllowed by rememberUpdatedState(onlineAllowed)
    var onlinePhase by remember { mutableStateOf(OnlinePhase.IDLE) }
    var onlineEntries by remember { mutableStateOf<List<OnlineSubtitles.Entry>>(emptyList()) }
    val onlineFetched = remember { mutableStateListOf<OnlineFetched>() }
    var loadingOnline by remember { mutableStateOf<String?>(null) }
    val viewerLocale = LocalLocale.current.platformLocale
    var bitmapCues by remember { mutableStateOf<List<Cue>>(emptyList()) }
    var noAudioDismissed by remember { mutableStateOf(false) }
    // What is playing: the file's own link, or Real-Debrid's converted (HLS) stream.
    var mediaUri by remember { mutableStateOf(session.playable.url) }
    var mediaIsHls by remember { mutableStateOf(false) }
    val languagesFlow = remember(settings) { settings?.languages ?: MutableStateFlow(LanguagePrefs()) }
    val languages by languagesFlow.collectAsState()
    val latestLanguages by rememberUpdatedState(languages)
    var speedIndex by remember { mutableIntStateOf(SPEEDS.indexOf(memory()?.speed ?: 1f).takeIf { it >= 0 } ?: SPEEDS.indexOf(1f)) }
    // A speed kept for this file or series plays from the start.
    LaunchedEffect(player) { if (SPEEDS[speedIndex] != 1f) player.setPlaybackSpeed(SPEEDS[speedIndex]) }
    var subtitleSize by remember { mutableIntStateOf(settings?.subtitleSize ?: 1) }
    // The delay the viewer set for this file comes back with it.
    // Later (positive) holds each line back; earlier (negative) moves the times in the subtitle files (core SubtitleTiming).
    var subtitleDelayMs by remember { mutableLongStateOf(SubtitleTiming.clamp(memory()?.subtitleDelayMs ?: 0L)) }
    // How much earlier the subtitle files playing now were loaded (0 or less): a reload follows when the viewer changes it.
    var filesShiftMs by remember { mutableLongStateOf(0L) }
    // "What did they say?": subtitles turned on for a moment, until the film is back where the viewer pressed (-1 when not).
    var replayUntilMs by remember { mutableLongStateOf(-1L) }
    var replayBefore by remember { mutableStateOf<String?>(null) }
    // How subtitles look, in every film (WatchStore): colour, a dark box behind them, how high they sit, outline and bold.
    var subtitleLook by remember {
        mutableStateOf(
            SubtitleLook(
                settings?.subtitleColor ?: 0,
                settings?.subtitleBackground ?: true,
                settings?.subtitlePosition ?: 0,
                outline = settings?.subtitleOutline ?: false,
                bold = settings?.subtitleBold ?: false,
            ),
        )
    }
    var picture by remember { mutableIntStateOf(settings?.pictureMode ?: PICTURE_FIT) }
    var nightOn by remember { mutableStateOf(settings?.nightSound == true && NightSound.supported) }
    var boostStep by remember { mutableIntStateOf(settings?.volumeBoost ?: 0) }
    var matchRate by remember { mutableStateOf(settings?.matchRefreshRate == true) }
    // The film's frame rate, once the video is known (0 until then).
    var videoFrameRate by remember { mutableStateOf(0f) }
    var showInfo by remember { mutableStateOf(false) }
    // Frames the TV could not show in time, from the video decoder's own count.
    var droppedFrames by remember { mutableIntStateOf(0) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showEpisodes by remember { mutableStateOf(false) }
    var showTogether by remember { mutableStateOf(false) }
    val togetherFocus = remember { FocusRequester() }
    val togetherState = together?.state?.collectAsState()?.value
    val episodeFocus = remember { FocusRequester() }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastId by remember { mutableIntStateOf(0) }
    // Delayed subtitles: each cue (text, or pictures) waits until the film reaches its time plus the delay.
    val pendingCues = remember { ArrayDeque<Triple<Long, String, List<Cue>>>() }
    var nextCountdown by remember { mutableIntStateOf(-1) }
    // The next episode is offered once, at the credits; "Cancel" means the viewer stays for the rest of this one.
    var nextOffered by remember { mutableStateOf(false) }
    // The next episode: the one known when the player opened, else one found later with fresh lists.
    var nextFile by remember { mutableStateOf(session.next) }
    var nextDeclined by remember { mutableStateOf(false) }
    // At the end of an episode whose next one is not in the account: "Find more episodes".
    var offerFind by remember { mutableStateOf(false) }
    // "Skip intro" (core IntroSkip): the intro this series' episodes have, learned from the viewer's own jumps.
    val introSeries = remember(session.key) { IntroSkip.seriesKey(session.playable.title) }
    var introRange by remember { mutableStateOf(introSeries?.let { settings?.intro(it) }) }
    val introTracker = remember { IntroSkip.Tracker() }
    // Jumps teach only once the episode plays on its own (not the jump to a saved spot), and never our own skip.
    var learnAfterMs by remember { mutableLongStateOf(Long.MAX_VALUE) }
    var skippingIntro by remember { mutableStateOf(false) }
    var introDismissed by remember { mutableStateOf(false) }

    val playPauseFocus = remember { FocusRequester() }
    // "Skip intro" takes the focus when it shows with the controls up: OK then skips, as the button says.
    val skipIntroFocus = remember { FocusRequester() }
    val bookmarkListFocus = remember { FocusRequester() }
    val tracksFocus = remember { FocusRequester() }
    val nextFocus = remember { FocusRequester() }
    // The player itself holds the focus while the controls are hidden, so the remote's keys always reach it.
    val rootFocus = remember { FocusRequester() }
    val markedText = stringResource(R.string.player_marked, "%s")
    val markFailedText = stringResource(R.string.player_mark_failed)
    val subtitleFailedText = stringResource(R.string.player_subtitle_failed)
    val onlineFoundText = stringResource(R.string.player_online_found, "%s")
    val onlineNoneText = stringResource(R.string.tracks_online_none)
    val convertFailedText = stringResource(R.string.player_convert_failed)
    val earlierFilesOnlyText = stringResource(R.string.player_subtitle_earlier_files_only)
    val noReplaySubtitlesText = stringResource(R.string.player_no_subtitles_to_replay)
    val matchRateOnText = stringResource(R.string.player_match_rate_on)
    val introHintText = stringResource(R.string.player_intro_hint)

    fun poke() {
        controlsVisible = true
        lastInteraction = System.currentTimeMillis()
    }

    // How long the message stays: a moment, or longer for a sentence to read.
    var toastLong by remember { mutableStateOf(false) }

    fun say(text: String, long: Boolean = false) {
        toast = text
        toastLong = long
        toastId++
    }

    // A jump with the controls hidden shows where the film is now, without opening the controls: the next press of
    // left or right jumps again (several presses in a row are how an intro is skipped, and learned).
    var seekShownUntil by remember { mutableLongStateOf(0L) }
    fun jump(forward: Boolean) {
        if (forward) player.seekForward() else player.seekBack()
        position = player.currentPosition
        seekShownUntil = System.currentTimeMillis() + SEEK_SHOWN_MS
    }

    fun mark() {
        val at = player.currentPosition
        if (latestActions.onBookmark(at)) say(markedText.replace("%s", clock(at))) else say(markFailedText)
    }

    /** The file (or converted stream) again, with every subtitle file fetched so far, from where it is now. */
    fun reloadMedia(at: Long = player.currentPosition) {
        val shift = subtitleDelayMs.coerceAtMost(0L)
        filesShiftMs = shift
        val subtitles = loadedSubtitles.entries.sortedBy { it.key }.mapNotNull { (id, file) ->
            val index = id.removePrefix("x").toIntOrNull() ?: return@mapNotNull null
            val subtitle = session.subtitles.getOrNull(index) ?: return@mapNotNull null
            MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(shiftedSubtitle(file, SubtitleFiles.mimeType(subtitle.name), shift)))
                .setMimeType(SubtitleFiles.mimeType(subtitle.name))
                .setLanguage(Languages.fromFileName(subtitle.name))
                .setLabel(subtitle.name)
                .setId(EXTERNAL_PREFIX + index)
                .setSelectionFlags(0)
                .build()
        }
        val online = onlineFetched.mapIndexed { index, fetched ->
            MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(shiftedSubtitle(fetched.file, OnlineSubtitles.mimeType(fetched.entry), shift)))
                .setMimeType(OnlineSubtitles.mimeType(fetched.entry))
                .setLanguage(fetched.entry.language)
                .setLabel(fetched.entry.label)
                .setId(ONLINE_PREFIX + index)
                .setSelectionFlags(0)
                .build()
        }
        val item = MediaItem.Builder().setUri(mediaUri).apply { if (mediaIsHls) setMimeType(MimeTypes.APPLICATION_M3U8) }.setSubtitleConfigurations(subtitles + online).build()
        val play = player.playWhenReady
        player.setMediaItem(item, at)
        player.prepare()
        player.playWhenReady = play
    }

    /** Fetches a subtitle file of the torrent, then plays on with it; says so when it cannot be read. */
    fun loadSubtitle(track: TrackInfo) {
        if (loadingSubtitle != null) return
        val subtitle = session.subtitles.getOrNull(track.id.removePrefix("x").toIntOrNull() ?: return) ?: return
        loadingSubtitle = track.id
        scope.launch {
            val file = session.fetchSubtitle(subtitle)
            loadingSubtitle = null
            if (file == null) {
                if (wantedText == track.key) wantedText = null
                say(subtitleFailedText)
            } else {
                loadedSubtitles[track.id] = file
                reloadMedia()
            }
        }
    }

    /** Makes the player play [wantedAudio] and [wantedText], when they are not already playing. */
    fun applyWanted(described: DescribedTracks) {
        // Right after a reload the player has no tracks yet: nothing to choose from, nothing to judge.
        if (described.handles.isEmpty()) return
        val params = player.trackSelectionParameters.buildUpon()
        var changed = false
        wantedAudio?.let { key -> described.infos.firstOrNull { it.kind == TrackKind.AUDIO && it.key == key && it.supported } }?.let { track ->
            val (group, index) = described.handles[track.id] ?: return@let
            if (described.selectedAudio != track.id) {
                params.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false).setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
                changed = true
            }
        }
        val text = wantedText?.let { key -> described.infos.firstOrNull { it.kind == TrackKind.TEXT && it.key == key } }
        when {
            wantedText == null -> if (C.TRACK_TYPE_TEXT !in player.trackSelectionParameters.disabledTrackTypes) {
                params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                changed = true
            }
            text == null || !text.supported -> Unit
            text.external && text.id !in described.handles -> if (text.id in loadedSubtitles) {
                // Fetched, but the player did not take it: said once, rather than fetching it again and again.
                wantedText = null
                say(subtitleFailedText)
            } else {
                loadSubtitle(text)
            }
            described.selectedText != text.id || C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes -> {
                described.handles[text.id]?.let { (group, index) ->
                    params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
                    changed = true
                }
            }
        }
        if (changed) player.trackSelectionParameters = params.build()
    }

    /** Asks the service what it has for this film (once the viewer allows it); [then] runs when there is something. */
    fun searchOnline(then: (List<OnlineSubtitles.Entry>) -> Unit = {}) {
        val source = session.online ?: return
        if (!latestOnlineAllowed || onlinePhase == OnlinePhase.SEARCHING) return
        onlinePhase = OnlinePhase.SEARCHING
        scope.launch {
            val found = source.search()
            onlineEntries = found.orEmpty()
            onlinePhase = when {
                found == null -> OnlinePhase.UNREACHABLE
                found.isEmpty() -> OnlinePhase.NONE
                else -> OnlinePhase.READY
            }
            if (!found.isNullOrEmpty()) then(found)
        }
    }

    /**
     * The best subtitle in [language] for this file, fetched and played. [auto]: chosen by the player itself (no
     * message when nothing is found, "Subtitles found" when it is) rather than by the viewer in the window.
     */
    fun fetchOnline(language: String, auto: Boolean, entries: List<OnlineSubtitles.Entry>) {
        val source = session.online ?: return
        if (loadingOnline != null || !latestOnlineAllowed) return
        val best = OnlineSubtitles.best(entries, language, session.playable.title, player.videoFormat?.frameRate?.takeIf { it > 0f }?.toDouble())
        if (best == null) {
            if (!auto) say(onlineNoneText)
            return
        }
        val key = TrackInfo.of(TrackKind.TEXT, "o", best.language, best.label, null, online = true).key
        fun remember() {
            if (auto) return
            rememberChoice { it.copy(subtitle = key, subtitlesOff = false) }
        }
        if (onlineFetched.any { it.entry.id == best.id }) {
            // Already added to the player: just play it.
            wantedText = key
            remember()
            applyWanted(describeTracks(tracks, session.subtitles))
            return
        }
        loadingOnline = language
        val chosenBefore = wantedText
        scope.launch {
            val file = source.fetch(best)
            loadingOnline = null
            if (file == null) {
                if (!auto) say(subtitleFailedText)
            } else {
                onlineFetched += OnlineFetched(best, file)
                // A subtitle found by itself never takes the place of one the viewer picked while it was being fetched.
                if (!auto || wantedText == chosenBefore) wantedText = key
                remember()
                reloadMedia()
                if (auto && wantedText == key) say(onlineFoundText.replace("%s", languageNameIn(language, viewerLocale)))
            }
        }
    }

    /** The TV cannot play this file (or its sound): Real-Debrid's converted (HLS) stream, once. */
    fun switchToConverted(onUnavailable: () -> Unit) {
        if (triedConverted) return onUnavailable()
        triedConverted = true
        val resumeAt = player.currentPosition
        scope.launch {
            val converted = session.playable.transcoded()
            if (converted == null) {
                onUnavailable()
            } else {
                mediaUri = converted
                mediaIsHls = true
                noAudioDismissed = false
                // The converted stream has tracks of its own: the viewer's languages choose among them again.
                tracksChosen = false
                reloadMedia(resumeAt)
                player.play()
            }
        }
    }

    /** Nothing more to try by itself: the reason, with "Try again" and "Close". */
    fun giveUp(reason: PlaybackRecovery.Reason) {
        recovering = null
        failReason = reason
        failed = true
    }

    /**
     * Playback failed: what core PlaybackRecovery says for this kind of failure. The network gets growing pauses and
     * the same second again; an expired link a fresh one from the account; a file the TV cannot decode the converted
     * stream once. Only the kind of failure is kept, never the address.
     */
    fun recover(error: PlaybackException) {
        val status = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
        val kind = PlaybackRecovery.kindOf(error.errorCode, status)
        val at = player.currentPosition.takeIf { it > 0 } ?: position
        val play = player.playWhenReady
        val action = PlaybackRecovery.next(kind, recoveryAttempts, canConvert = !triedConverted, canRefresh = session.playable.canRefresh && !mediaIsHls)
        Log.w(TAG, "Playback failed (${error.errorCode}${status?.let { ", HTTP $it" } ?: ""}): ${action.javaClass.simpleName}")
        when (action) {
            is PlaybackRecovery.Action.Retry -> {
                recoveryAttempts = action.attempt
                recovering = action
                scope.launch {
                    delay(action.delayMs)
                    reloadMedia(at)
                    player.playWhenReady = play
                }
            }
            is PlaybackRecovery.Action.FreshLink -> {
                recoveryAttempts = action.attempt
                recovering = action
                scope.launch {
                    // A failed request for a new link is the same as no new link: said, with "Try again".
                    val fresh = try {
                        session.playable.fresh()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Fresh link failed: ${e.javaClass.simpleName}")
                        null
                    }
                    if (fresh == null) {
                        giveUp(PlaybackRecovery.Reason.LINK)
                    } else {
                        mediaUri = fresh
                        reloadMedia(at)
                        player.playWhenReady = play
                    }
                }
            }
            PlaybackRecovery.Action.Converted -> {
                recovering = null
                switchToConverted { giveUp(if (kind == PlaybackRecovery.Kind.FORMAT) PlaybackRecovery.Reason.FORMAT else PlaybackRecovery.Reason.OTHER) }
            }
            is PlaybackRecovery.Action.GiveUp -> giveUp(action.reason)
        }
    }

    /**
     * "What did they say?": back [REPLAY_MS], and when subtitles are off, a full track in the viewer's language
     * (core TrackChoice.forReplay) until the film is back where the viewer pressed. Nothing is remembered for the file.
     */
    fun whatDidTheySay() {
        val now = player.currentPosition
        player.seekTo((now - REPLAY_MS).coerceAtLeast(0L))
        player.play()
        poke()
        if (replayUntilMs >= 0) {
            replayUntilMs = maxOf(replayUntilMs, now)
            return
        }
        val described = describeTracks(player.currentTracks, session.subtitles)
        val showing = described.infos.firstOrNull { it.id == described.selectedText && it.kind == TrackKind.TEXT }
        if (wantedText != null && showing != null && !showing.isForced) return
        val audioLanguage = described.infos.firstOrNull { it.id == described.selectedAudio }?.language
        val track = TrackChoice.forReplay(described.infos, latestLanguages, audioLanguage, Languages.normalize(Locale.getDefault().language))
        if (track == null) {
            say(noReplaySubtitlesText)
            return
        }
        replayUntilMs = now
        replayBefore = wantedText
        wantedText = track.key
        applyWanted(described)
    }

    /** The moment of subtitles is over: back to what the viewer had (off, or the forced lines). */
    fun endReplay() {
        replayUntilMs = -1L
        wantedText = replayBefore
        replayBefore = null
        applyWanted(describeTracks(player.currentTracks, session.subtitles))
    }

    /** "Try again" after the player gave up: the count starts afresh, from where the film was. */
    fun tryAgain() {
        failed = false
        recoveryAttempts = 0
        recovering = null
        reloadMedia(position)
        player.play()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                if (isPlaying && learnAfterMs == Long.MAX_VALUE) {
                    learnAfterMs = System.currentTimeMillis() + INTRO_LEARN_AFTER_MS
                    // An episode of a series whose intro SCARY does not know yet: how it learns it, the first few times.
                    val store = settings
                    if (introSeries != null && introRange == null && store != null && store.introHintCount < INTRO_HINT_TIMES) {
                        store.introHintCount = store.introHintCount + 1
                        say(introHintText, long = true)
                    }
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                ended = state == Player.STATE_ENDED
                if (state == Player.STATE_READY) recovering = null
                if (state == Player.STATE_READY) duration = player.duration.coerceAtLeast(0L)
                if (state == Player.STATE_ENDED) {
                    latestActions.onProgress(player.duration, player.duration)
                    poke()
                    // Next file of the torrent: in a few seconds, unless the viewer says no (here or at the credits).
                    if (nextFile != null) {
                        if (!nextDeclined && nextCountdown < 0) nextCountdown = NEXT_COUNTDOWN_S
                    } else if (session.moreEpisodesQuery != null) {
                        offerFind = true
                    }
                }
            }

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                // A jump: delayed subtitles waiting for the old place no longer belong.
                pendingCues.clear()
                if (subtitleDelayMs > 0) cues = ""
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    val now = System.currentTimeMillis()
                    if (skippingIntro) {
                        skippingIntro = false
                    } else if (introSeries != null && now >= learnAfterMs) {
                        introTracker.jump(oldPosition.positionMs, newPosition.positionMs, now)?.let { learned ->
                            introRange = learned
                            settings?.rememberIntro(introSeries, learned)
                        }
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoAspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
                player.videoFormat?.frameRate?.takeIf { it > 0 }?.let { videoFrameRate = it }
            }

            override fun onCues(cueGroup: CueGroup) {
                val text = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n")
                // Picture subtitles (Blu-ray PGS, DVD VobSub) come as bitmaps.
                val pictures = cueGroup.cues.filter { it.bitmap != null }
                if (subtitleDelayMs <= 0) {
                    cues = text
                    bitmapCues = pictures
                } else {
                    pendingCues.addLast(Triple(player.currentPosition + subtitleDelayMs, text, pictures))
                    while (pendingCues.size > MAX_PENDING_CUES) pendingCues.removeFirst()
                }
            }

            override fun onTracksChanged(newTracks: Tracks) {
                tracks = newTracks
                val described = describeTracks(newTracks, session.subtitles)
                // Once per film: the tracks chosen for this file before, else the viewer's languages.
                if (!tracksChosen && newTracks.groups.isNotEmpty()) {
                    val memory = memory()
                    val audio = TrackChoice.pickAudio(described.infos, latestLanguages, memory)
                    wantedAudio = audio?.key
                    wantedText = TrackChoice.pickSubtitle(described.infos, latestLanguages, audio?.language, memory)?.key
                    tracksChosen = true
                    // No subtitles in the viewer's language (none in the file, none in the torrent): look online by itself.
                    // A subtitle the viewer chose online for this file before comes back the same way.
                    val preferred = latestLanguages.subtitles
                    val language = TrackInfo.onlineLanguageOf(memory?.subtitle)
                        ?: preferred?.takeIf { l ->
                            memory?.subtitlesOff != true && described.infos.none { it.kind == TrackKind.TEXT && it.language == l && !it.isForced }
                        }
                    if (language != null && session.online != null && latestOnlineAllowed) {
                        searchOnline { found -> fetchOnline(language, auto = true, entries = found) }
                    }
                }
                applyWanted(described)
            }

            override fun onPlayerError(error: PlaybackException) = recover(error)
        }
        player.addListener(listener)
        player.setMediaItem(MediaItem.fromUri(mediaUri), session.startAtMs)
        player.prepare()
        player.playWhenReady = true
        onDispose {
            latestActions.onProgress(player.currentPosition, player.duration.coerceAtLeast(0L))
            player.removeListener(listener)
            player.release()
        }
    }

    // The film stops with the screen: Home when SCARY is not the home screen, another input, another app in front,
    // the TV going to sleep. Until 0.6.2 it went on streaming and sounding with nobody watching. The spot is saved at
    // once (the process may not live to the next save), and the film waits, paused, for the viewer to come back.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (player.duration > 0) latestActions.onProgress(player.currentPosition, player.duration)
        player.pause()
    }

    // Night sound: on the player's own audio session, while chosen.
    DisposableEffect(player, nightOn) {
        val effect = if (nightOn) NightSound.start(audioSession) else null
        onDispose { effect?.release() }
    }

    // "Louder": Android's loudness enhancer on the same audio session, at the chosen step.
    DisposableEffect(player, boostStep) {
        val effect = VolumeBoost.start(audioSession, VolumeBoost.STEPS_MB[boostStep.coerceIn(0, VolumeBoost.STEPS_MB.size - 1)])
        onDispose { effect?.release() }
    }

    // "Match refresh rate": the window asks the display for a mode at the film's rate (core FrameRateMatch), and gives
    // the choice back when the film closes or the viewer turns it off.
    val rateView = LocalView.current
    DisposableEffect(matchRate, videoFrameRate) {
        val window = rateView.context.findActivity()?.window
        val display = rateView.display
        val before = window?.attributes?.preferredDisplayModeId ?: 0
        if (matchRate && window != null && display != null && videoFrameRate > 0) {
            val current = display.mode.let { FrameRateMatch.Mode(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) }
            val modes = display.supportedModes.map { FrameRateMatch.Mode(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) }
            FrameRateMatch.pick(videoFrameRate, modes, current)?.let { id ->
                window.attributes = window.attributes.apply { preferredDisplayModeId = id }
            }
        }
        onDispose {
            if (window != null && window.attributes.preferredDisplayModeId != before) {
                window.attributes = window.attributes.apply { preferredDisplayModeId = before }
            }
        }
    }

    // The screen stays on while the film plays.
    val view = LocalView.current
    DisposableEffect(playing) {
        view.keepScreenOn = playing
        onDispose { view.keepScreenOn = false }
    }

    // Position: shown every half second, saved every 15 seconds; the controls hide after a few quiet seconds of play.
    LaunchedEffect(player) {
        var sinceSave = 0
        while (true) {
            delay(TICK_MS)
            position = player.currentPosition
            if (player.duration > 0) duration = player.duration
            if (replayUntilMs >= 0 && position >= replayUntilMs + REPLAY_GRACE_MS) endReplay()
            if (showInfo) droppedFrames = player.videoDecoderCounters?.droppedBufferCount ?: 0
            // A minute of playing well and a later failure counts as a new run of trouble (core PlaybackRecovery).
            if (playing) {
                playingWellMs += TICK_MS
                recoveryAttempts = PlaybackRecovery.attemptsAfterCalm(recoveryAttempts, playingWellMs)
            } else if (recovering != null) {
                playingWellMs = 0L
            }
            // How far the film is to playing again, while it loads: what is loaded ahead against what it waits for.
            loadingPercent = if (buffering) ((player.bufferedPosition - player.currentPosition).coerceAtLeast(0L) * 100 / START_BUFFER_MS).toInt().coerceIn(0, 99) else -1
            // The credits of an episode: the next one is counted down while they roll, as the end would.
            if (nextFile != null && !nextOffered && !nextDeclined && playing && duration >= CREDITS_MIN_LENGTH_MS &&
                position > 0 && duration - position <= CREDITS_MS
            ) {
                nextOffered = true
                if (nextCountdown < 0) nextCountdown = NEXT_COUNTDOWN_S
            }
            if (++sinceSave * TICK_MS >= SAVE_EVERY_MS) {
                sinceSave = 0
                latestActions.onProgress(position, duration)
            }
            if (playing && !showBookmarks && !showTracks && !showEpisodes && !showTogether && System.currentTimeMillis() - lastInteraction > hideAfterMs) controlsVisible = false
        }
    }
    // The window shows what the service has for this film as soon as it opens (when the viewer allows searching online).
    LaunchedEffect(showTracks, onlineAllowed) {
        if (showTracks && onlineAllowed && onlinePhase == OnlinePhase.IDLE) searchOnline()
    }
    // Earlier subtitles: the files are loaded again with their times moved, once the viewer stops pressing.
    LaunchedEffect(subtitleDelayMs) {
        val want = subtitleDelayMs.coerceAtMost(0L)
        if (want == filesShiftMs || (loadedSubtitles.isEmpty() && onlineFetched.isEmpty())) return@LaunchedEffect
        delay(SHIFT_SETTLE_MS)
        reloadMedia()
    }
    // Delayed subtitles come up when the film reaches their time.
    LaunchedEffect(player, subtitleDelayMs) {
        if (subtitleDelayMs <= 0) return@LaunchedEffect
        while (true) {
            delay(CUE_TICK_MS)
            val now = player.currentPosition
            var shown: Triple<Long, String, List<Cue>>? = null
            while (pendingCues.isNotEmpty() && pendingCues.first().first <= now) shown = pendingCues.removeFirst()
            shown?.let {
                cues = it.second
                bitmapCues = it.third
            }
        }
    }
    // No next episode when the player opened: the account's lists may predate it (core Episodes finds it once they
    // hold it). Asked again, fresh, a little after the start, and once more before the end.
    LaunchedEffect(session.key) {
        if (nextFile != null || Episodes.numberOf(session.playable.title) == null) return@LaunchedEffect
        suspend fun lookUp() = try {
            latestActions.findNext()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Next episode lookup failed: ${e.javaClass.simpleName}")
            null
        }
        delay(NEXT_LOOKUP_AFTER_MS)
        lookUp()?.let {
            nextFile = it
            return@LaunchedEffect
        }
        while (duration <= 0 || duration - position > NEXT_LOOKUP_BEFORE_END_MS) delay(TICK_MS * 10)
        lookUp()?.let { nextFile = it }
    }
    // The next file's countdown.
    LaunchedEffect(nextCountdown) {
        if (nextCountdown < 0) return@LaunchedEffect
        if (nextCountdown == 0) {
            nextCountdown = -1
            latestActions.onPlayNext()
            return@LaunchedEffect
        }
        delay(1_000)
        if (nextCountdown > 0) nextCountdown--
    }
    // A short message (a spot marked), gone after a moment.
    LaunchedEffect(toastId) {
        if (toast == null) return@LaunchedEffect
        delay(if (toastLong) TOAST_LONG_MS else TOAST_MS)
        toast = null
    }
    val showIntro = !introDismissed && !failed && IntroSkip.offers(introRange, position)

    fun skipIntro() {
        val end = introRange?.endMs ?: return
        skippingIntro = true
        player.seekTo(end)
        introDismissed = true
        poke()
    }
    LaunchedEffect(controlsVisible, failed, showBookmarks, showTracks, showEpisodes, showTogether, nextCountdown >= 0, offerFind, showIntro) {
        withFrameNanos { }
        runCatching {
            when {
                nextCountdown >= 0 || offerFind -> nextFocus.requestFocus()
                showTracks -> tracksFocus.requestFocus()
                showBookmarks -> bookmarkListFocus.requestFocus()
                showEpisodes -> episodeFocus.requestFocus()
                showTogether -> togetherFocus.requestFocus()
                showIntro && controlsVisible && !failed -> skipIntroFocus.requestFocus()
                controlsVisible || failed -> playPauseFocus.requestFocus()
                else -> rootFocus.requestFocus()
            }
        }
    }

    // Back closes what is open on top of the film first, then leaves the player.
    fun back() {
        when {
            nextCountdown >= 0 -> {
                nextCountdown = -1
                nextDeclined = true
            }
            showIntro && !controlsVisible -> introDismissed = true
            offerFind -> {
                offerFind = false
                poke()
            }
            showTracks -> {
                showTracks = false
                poke()
            }
            showBookmarks -> {
                showBookmarks = false
                poke()
            }
            showEpisodes -> {
                showEpisodes = false
                poke()
            }
            showTogether -> {
                showTogether = false
                poke()
            }
            else -> latestActions.onClose()
        }
    }
    BackHandler { back() }
    // The sleep timer pauses the film when it ends.
    LaunchedEffect(player) {
        SleepTimer.ended.collect {
            player.pause()
            controlsVisible = true
        }
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
        poke()
    }

    val described = remember(tracks, session) { describeTracks(tracks, session.subtitles) }
    val audioTracks = remember(described) { TrackChoice.ordered(described.infos, TrackKind.AUDIO) }
    val textTracks = remember(described) { TrackChoice.ordered(described.infos, TrackKind.TEXT) }
    val playingAudio = audioTracks.firstOrNull { it.id == described.selectedAudio }

    // OK held with the controls hidden marks the spot; a short press plays or pauses.
    var okDown by remember { mutableStateOf(false) }
    var okHeld by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag(PLAYER_TAG)
            .onPreviewKeyEvent { event ->
                val code = event.key.nativeKeyCode
                if (code == AndroidKeyEvent.KEYCODE_BACK) {
                    if (event.type == KeyEventType.KeyUp) back()
                    return@onPreviewKeyEvent true
                }
                val hidden = !controlsVisible && !showBookmarks && !showTracks && !showEpisodes && !showTogether && nextCountdown < 0 && !offerFind
                // "Skip intro" on the screen: OK skips it (Back hides it), as the button says.
                if (hidden && showIntro && (code == AndroidKeyEvent.KEYCODE_DPAD_CENTER || code == AndroidKeyEvent.KEYCODE_ENTER)) {
                    if (event.type == KeyEventType.KeyUp) skipIntro()
                    return@onPreviewKeyEvent true
                }
                if (hidden && (code == AndroidKeyEvent.KEYCODE_DPAD_CENTER || code == AndroidKeyEvent.KEYCODE_ENTER)) {
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            if (event.nativeKeyEvent.repeatCount == 0) {
                                okDown = true
                                okHeld = false
                            } else if (okDown && !okHeld && event.nativeKeyEvent.repeatCount >= HOLD_REPEATS) {
                                okHeld = true
                                mark()
                            }
                        }
                        KeyEventType.KeyUp -> {
                            if (okDown && !okHeld) togglePlay()
                            okDown = false
                            okHeld = false
                        }
                    }
                    return@onPreviewKeyEvent true
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (code) {
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, AndroidKeyEvent.KEYCODE_SPACE -> { togglePlay(); true }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> { player.play(); poke(); true }
                    AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> { player.pause(); poke(); true }
                    AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { if (hidden) jump(forward = true) else { player.seekForward(); poke() }; true }
                    AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> { if (hidden) jump(forward = false) else { player.seekBack(); poke() }; true }
                    AndroidKeyEvent.KEYCODE_MEDIA_NEXT -> if (nextFile != null) { latestActions.onPlayNext(); true } else false
                    // Number keys: 1 to 9 jump to 10% to 90% of the film, 0 to its start (core RemoteKeys).
                    in AndroidKeyEvent.KEYCODE_0..AndroidKeyEvent.KEYCODE_9 ->
                        RemoteKeys.jumpTarget(code - AndroidKeyEvent.KEYCODE_0, player.duration)?.let { target ->
                            player.seekTo(target)
                            poke()
                            true
                        } ?: false
                    // While the controls are hidden, left and right jump; with them shown, they move the focus.
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> if (hidden) { jump(forward = false); true } else { lastInteraction = System.currentTimeMillis(); false }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> if (hidden) { jump(forward = true); true } else { lastInteraction = System.currentTimeMillis(); false }
                    else -> { poke(); false }
                }
            }
            .focusRequester(rootFocus)
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Picture(player, videoAspect, picture)
        if (cues.isNotBlank()) {
            val subtitleStyle = ScaryType.Body.copy(
                color = if (subtitleLook.color == SubtitleLook.YELLOW) SubtitleYellow else Color.White,
                fontSize = SUBTITLE_SIZES_SP[subtitleSize].sp,
                lineHeight = (SUBTITLE_SIZES_SP[subtitleSize] * 1.25f).sp,
                fontWeight = if (subtitleLook.bold) FontWeight.Bold else ScaryType.Body.fontWeight,
                textAlign = TextAlign.Center,
                textDirection = TextDirection.Content,
                // Without the dark box or an outline, a black edge keeps the words readable over a bright picture.
                shadow = if (subtitleLook.background || subtitleLook.outline) null else Shadow(Color.Black, Offset(2f, 2f), blurRadius = 6f),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = (if (controlsVisible) 230.dp else 48.dp) + (if (subtitleLook.position == SubtitleLook.HIGHER && !controlsVisible) SUBTITLE_RAISE else 0.dp),
                        start = 48.dp,
                        end = 48.dp,
                    )
                    .then(if (subtitleLook.background) Modifier.background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp)) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                // The outline: the same words drawn as a black stroke under the letters (hidden from screen readers,
                // which read the words once, below).
                if (subtitleLook.outline) {
                    BasicText(
                        cues,
                        style = subtitleStyle.copy(color = Color.Black, drawStyle = Stroke(width = SUBTITLE_OUTLINE_PX, join = StrokeJoin.Round)),
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                BasicText(cues, style = subtitleStyle, modifier = Modifier.testTag(PLAYER_SUBTITLE_TAG))
            }
        }
        if (bitmapCues.isNotEmpty()) BitmapSubtitles(bitmapCues, videoAspect)
        if (showInfo) {
            PlaybackInfo(player, position, droppedFrames, rateView.display, Modifier.align(Alignment.TopStart).padding(32.dp))
        }
        val recoveringNow = recovering
        if (recoveringNow != null && !failed) {
            BasicText(
                when (recoveringNow) {
                    is PlaybackRecovery.Action.FreshLink -> stringResource(R.string.player_fresh_link)
                    is PlaybackRecovery.Action.Retry -> stringResource(R.string.player_reconnecting, recoveringNow.attempt, PlaybackRecovery.MAX_ATTEMPTS)
                    else -> stringResource(R.string.player_loading)
                },
                style = ScaryType.BodyStrong.copy(color = Color.White, textAlign = TextAlign.Center),
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag(PLAYER_RECOVERING_TAG)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        } else if (buffering && !failed) {
            BasicText(
                if (loadingPercent > 0) stringResource(R.string.player_loading_percent, loadingPercent) else stringResource(R.string.player_loading),
                style = ScaryType.BodyStrong.copy(color = Color.White),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (failed) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(48.dp).testTag(PLAYER_FAILED_TAG)) {
                BasicText(
                    stringResource(
                        when (failReason) {
                            PlaybackRecovery.Reason.NETWORK -> R.string.player_error_network
                            PlaybackRecovery.Reason.LINK -> R.string.player_error_link
                            PlaybackRecovery.Reason.FORMAT -> R.string.player_error
                            PlaybackRecovery.Reason.OTHER -> R.string.player_error_other
                        },
                    ),
                    style = ScaryType.Title.copy(color = Color.White, textAlign = TextAlign.Center),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    // A file the TV cannot decode will not play on a second try; anything else may.
                    if (failReason != PlaybackRecovery.Reason.FORMAT) {
                        ScaryButton(stringResource(R.string.player_try_again), onClick = ::tryAgain, primary = true, focusRequester = playPauseFocus, modifier = Modifier.testTag(PLAYER_TRY_AGAIN_TAG))
                        ScaryButton(stringResource(R.string.player_close), onClick = latestActions.onClose)
                    } else {
                        ScaryButton(stringResource(R.string.player_close), onClick = latestActions.onClose, primary = true, focusRequester = playPauseFocus)
                    }
                }
            }
        }
        if (!controlsVisible && System.currentTimeMillis() < seekShownUntil && duration > 0) {
            SeekIndicator(position, duration, Modifier.align(Alignment.BottomCenter).padding(horizontal = 48.dp, vertical = 40.dp))
        }
        toast?.let { message ->
            BasicText(
                message,
                style = ScaryType.BodyStrong.copy(color = ScaryColors.Void),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 32.dp)
                    .background(ScaryColors.Candle, RoundedCornerShape(4.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag(PLAYER_TOAST_TAG)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (nextCountdown >= 0) {
            nextFile?.let { next ->
                val number = io.github.diamondrubinny.scary.core.player.Episodes.numberOf(next.name)
                NextFileCard(
                    name = next.name,
                    // Before the end, the countdown runs over the credits: its button skips them.
                    playNowLabel = stringResource(if (!ended && number != null) R.string.player_skip_credits else R.string.player_next_now),
                    title = if (number != null) {
                        stringResource(R.string.player_next_episode_in, nextCountdown) + " · " +
                            stringResource(R.string.player_episode_number, number.season, number.episode)
                    } else {
                        stringResource(R.string.player_next_in, nextCountdown)
                    },
                    focusRequester = nextFocus,
                    onPlayNow = {
                        nextCountdown = -1
                        latestActions.onPlayNext()
                    },
                    onCancel = {
                        nextCountdown = -1
                        nextDeclined = true
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(32.dp),
                )
            }
        }
        if (showIntro && nextCountdown < 0 && !offerFind) {
            ScaryButton(
                stringResource(R.string.player_skip_intro),
                onClick = ::skipIntro,
                primary = true,
                focusRequester = skipIntroFocus,
                modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 48.dp, vertical = 140.dp).testTag(PLAYER_SKIP_INTRO_TAG),
            )
        }
        if (offerFind && nextCountdown < 0) {
            MissingNextCard(
                focusRequester = nextFocus,
                onFind = {
                    offerFind = false
                    latestActions.onFindEpisodes()
                },
                onClose = {
                    offerFind = false
                    poke()
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(32.dp),
            )
        }
        // The file has sound, but none this TV can play (DTS or TrueHD only): said, instead of a silent film.
        if (!noAudioDismissed && !failed && TrackChoice.noPlayableAudio(described.infos)) {
            NoSoundCard(
                format = described.infos.firstOrNull { it.kind == TrackKind.AUDIO }?.mimeType?.let(TrackNames::format),
                canConvert = !triedConverted,
                onConvert = { switchToConverted { say(convertFailedText) } },
                onDismiss = { noAudioDismissed = true },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 32.dp),
            )
        }
        if (showTracks) {
            TrackPicker(
                state = TrackPickerState(
                    audio = audioTracks,
                    text = textTracks,
                    selectedAudio = described.selectedAudio,
                    selectedText = described.selectedText,
                    loadingText = loadingSubtitle,
                    prefs = languages,
                    look = subtitleLook,
                    online = session.online?.let {
                        OnlinePickerState(
                            enabled = onlineAllowed,
                            phase = onlinePhase,
                            languages = OnlineSubtitles.languages(onlineEntries, listOf(languages.subtitles, playingAudio?.language)),
                            loading = loadingOnline,
                            playing = described.infos.firstOrNull { it.id == described.selectedText && it.online }?.language,
                        )
                    },
                ),
                actions = TrackPickerActions(
                    onAudio = { track ->
                        wantedAudio = track.key
                        applyWanted(described)
                        rememberChoice { it.copy(audio = track.key) }
                    },
                    onText = { track ->
                        replayUntilMs = -1L
                        replayBefore = null
                        // "Off" still shows the forced subtitles of the language heard (they translate foreign passages).
                        val chosen = track ?: TrackChoice.pickSubtitle(described.infos, languages, playingAudio?.language, TrackMemory(subtitlesOff = true))
                        wantedText = chosen?.key
                        applyWanted(described)
                        rememberChoice { it.copy(subtitle = track?.key, subtitlesOff = track == null) }
                    },
                    onPrefs = { prefs -> settings?.setLanguages(prefs) },
                    onClose = {
                        showTracks = false
                        poke()
                    },
                    onLook = { look ->
                        subtitleLook = look
                        settings?.subtitleColor = look.color
                        settings?.subtitleBackground = look.background
                        settings?.subtitlePosition = look.position
                        settings?.subtitleOutline = look.outline
                        settings?.subtitleBold = look.bold
                    },
                    onOnlineEnabled = { on -> settings?.setOnlineSubtitles(on) },
                    onOnlineSearch = {
                        onlinePhase = OnlinePhase.IDLE
                        searchOnline()
                    },
                    onOnlineLanguage = { language -> fetchOnline(language, auto = false, entries = onlineEntries) },
                ),
                focusRequester = tracksFocus,
                modifier = Modifier.align(Alignment.CenterEnd).padding(32.dp),
            )
        }
        if (showBookmarks) {
            BookmarkPanel(
                bookmarks = bookmarks,
                focusRequester = bookmarkListFocus,
                onJump = { at ->
                    player.seekTo(at)
                    showBookmarks = false
                    poke()
                },
                onRemove = latestActions.onRemoveBookmark,
                onClose = {
                    showBookmarks = false
                    poke()
                },
                modifier = Modifier.align(Alignment.CenterEnd).padding(32.dp),
            )
        }
        if (together != null && togetherState != null) {
            io.github.diamondrubinny.scary.ui.together.TogetherSync(player, together, togetherState, ::say)
        }
        if (showTogether && togetherState != null && together != null) {
            io.github.diamondrubinny.scary.ui.together.TogetherPanel(
                state = togetherState,
                onLeave = {
                    together.leave()
                    showTogether = false
                    poke()
                },
                onClose = {
                    showTogether = false
                    poke()
                },
                focusRequester = togetherFocus,
                modifier = Modifier.align(Alignment.CenterEnd).padding(32.dp),
                webLink = together.webLink(togetherState.code),
            )
        }
        if (showEpisodes) {
            EpisodePanel(
                episodes = session.episodes,
                playingKey = session.key,
                focusRequester = episodeFocus,
                onFindMore = session.moreEpisodesQuery?.let {
                    {
                        showEpisodes = false
                        latestActions.onFindEpisodes()
                    }
                },
                onPlay = { key ->
                    showEpisodes = false
                    if (key == session.key) poke() else latestActions.onPlayEpisode(key)
                },
                onClose = {
                    showEpisodes = false
                    poke()
                },
                modifier = Modifier.align(Alignment.CenterEnd).padding(32.dp),
            )
        }
        AnimatedVisibility(visible = controlsVisible && !failed && !showBookmarks && !showTracks && !showEpisodes && !showTogether, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 32.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    BasicText(
                        session.playable.title,
                        style = ScaryType.BodyStrong.copy(color = Color.White, textDirection = TextDirection.Content),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    audioSummary(playingAudio, audioTracks.indexOf(playingAudio))?.let {
                        BasicText(it, style = ScaryType.Caption.copy(color = ScaryColors.Ash, textDirection = TextDirection.Content), maxLines = 1)
                    }
                    InfoLine(position, duration, SPEEDS[speedIndex])
                }
                // Time runs left to right on the bar in every language, as left and right jump back and forward.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    SeekBar(
                        position = position,
                        duration = duration,
                        bookmarks = bookmarks,
                        onSeek = { at ->
                            player.seekTo(at)
                            poke()
                        },
                        onActivity = { lastInteraction = System.currentTimeMillis() },
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    ScaryButton(stringResource(R.string.player_back30), onClick = { player.seekTo((player.currentPosition - 3 * SEEK_MS).coerceAtLeast(0)); poke() })
                    ScaryButton(stringResource(R.string.player_back10), onClick = { player.seekBack(); poke() })
                    if (textTracks.isNotEmpty()) {
                        ScaryButton(stringResource(R.string.player_what_did_they_say), onClick = ::whatDidTheySay, modifier = Modifier.testTag(PLAYER_REPLAY_TAG))
                    }
                    ScaryButton(
                        stringResource(if (playing) R.string.player_pause else R.string.player_play),
                        onClick = ::togglePlay,
                        primary = true,
                        focusRequester = playPauseFocus,
                    )
                    ScaryButton(stringResource(R.string.player_fwd10), onClick = { player.seekForward(); poke() })
                    ScaryButton(stringResource(R.string.player_fwd30), onClick = { player.seekTo(player.currentPosition + 3 * SEEK_MS); poke() })
                    ScaryButton(stringResource(R.string.player_mark), onClick = { mark(); poke() }, modifier = Modifier.testTag(PLAYER_MARK_TAG))
                    if (bookmarks.isNotEmpty()) {
                        ScaryButton(
                            stringResource(R.string.player_bookmarks, bookmarks.size),
                            onClick = { showBookmarks = true },
                            modifier = Modifier.testTag(PLAYER_BOOKMARKS_TAG),
                        )
                    }
                    if (nextFile != null) {
                        ScaryButton(stringResource(R.string.player_next), onClick = latestActions.onPlayNext)
                    }
                    // Brother night: a code for a friend, or the room this film is already in.
                    if (together != null && (together.host != null || togetherState?.active == true)) {
                        ScaryButton(
                            stringResource(R.string.together_button),
                            onClick = {
                                if (togetherState?.active != true) {
                                    // The host waits for the friend, paused, and starts when they are ready.
                                    player.pause()
                                    together.host?.invoke()
                                }
                                showTogether = true
                            },
                            modifier = Modifier.testTag(io.github.diamondrubinny.scary.ui.together.TOGETHER_BUTTON_TAG),
                        )
                    }
                    if (session.episodes.size > 1 || session.moreEpisodesQuery != null) {
                        // "Episodes" for a series (even with one episode in the account, to find the rest);
                        // a film in parts has files, not episodes.
                        val series = session.moreEpisodesQuery != null || session.episodes.any { it.episode > 0 }
                        ScaryButton(
                            stringResource(if (series) R.string.player_episodes else R.string.player_parts),
                            onClick = { showEpisodes = true },
                            modifier = Modifier.testTag(PLAYER_EPISODES_TAG),
                        )
                    }
                    ScaryButton(stringResource(R.string.player_close), onClick = latestActions.onClose)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    // Audio and subtitles: every track, its language, format and channels, in one window.
                    if (audioTracks.size > 1 || textTracks.isNotEmpty()) {
                        ScaryButton(
                            stringResource(R.string.player_tracks),
                            onClick = { showTracks = true },
                            modifier = Modifier.testTag(PLAYER_TRACKS_BUTTON_TAG),
                        )
                    }
                    if (textTracks.isNotEmpty()) {
                        ScaryButton(
                            stringResource(R.string.player_subtitle_size, stringResource(SUBTITLE_SIZE_LABELS[subtitleSize])),
                            onClick = {
                                subtitleSize = (subtitleSize + 1) % SUBTITLE_SIZES_SP.size
                                settings?.subtitleSize = subtitleSize
                                poke()
                            },
                        )
                        fun setDelay(value: Long) {
                            subtitleDelayMs = value
                            // Kept for this file: a film whose subtitles run early or late still does next time.
                            rememberChoice { it.copy(subtitleDelayMs = subtitleDelayMs) }
                            pendingCues.clear()
                            poke()
                        }
                        ScaryButton(
                            stringResource(R.string.player_subtitle_delay, signedSeconds(subtitleDelayMs)),
                            onClick = { setDelay(SubtitleTiming.later(subtitleDelayMs)) },
                            modifier = Modifier.testTag(PLAYER_SUBTITLE_LATER_TAG),
                        )
                        ScaryButton(
                            stringResource(R.string.player_subtitle_earlier),
                            onClick = {
                                setDelay(SubtitleTiming.earlier(subtitleDelayMs))
                                // Subtitles inside the video cannot come before the film hands them over: said, not hidden.
                                val showing = textTracks.firstOrNull { it.id == described.selectedText }
                                if (subtitleDelayMs < 0 && showing != null && !showing.external && !showing.online) say(earlierFilesOnlyText)
                            },
                            modifier = Modifier.testTag(PLAYER_SUBTITLE_EARLIER_TAG),
                        )
                    }
                    ScaryButton(
                        stringResource(R.string.player_speed, SPEED_LABELS[speedIndex]),
                        onClick = {
                            speedIndex = (speedIndex + 1) % SPEEDS.size
                            player.setPlaybackSpeed(SPEEDS[speedIndex])
                            rememberChoice { it.copy(speed = SPEEDS[speedIndex]) }
                            poke()
                        },
                        modifier = Modifier.testTag(PLAYER_SPEED_TAG),
                    )
                    ScaryButton(
                        stringResource(R.string.player_picture, stringResource(PICTURE_LABELS[picture])),
                        onClick = {
                            picture = (picture + 1) % PICTURE_LABELS.size
                            settings?.pictureMode = picture
                            poke()
                        },
                    )
                    if (NightSound.supported) {
                        ScaryButton(
                            stringResource(R.string.player_night_sound, stringResource(if (nightOn) R.string.value_on else R.string.value_off)),
                            onClick = {
                                nightOn = !nightOn
                                settings?.nightSound = nightOn
                                poke()
                            },
                        )
                    }
                    ScaryButton(
                        stringResource(R.string.player_louder, if (boostStep == 0) stringResource(R.string.value_off) else "+${VolumeBoost.STEPS_MB[boostStep] / 100} dB"),
                        onClick = {
                            boostStep = (boostStep + 1) % VolumeBoost.STEPS_MB.size
                            settings?.volumeBoost = boostStep
                            poke()
                        },
                        modifier = Modifier.testTag(PLAYER_LOUDER_TAG),
                    )
                    ScaryButton(
                        stringResource(R.string.player_match_rate, stringResource(if (matchRate) R.string.value_on else R.string.value_off)),
                        onClick = {
                            matchRate = !matchRate
                            settings?.matchRefreshRate = matchRate
                            if (matchRate) say(matchRateOnText)
                            poke()
                        },
                        modifier = Modifier.testTag(PLAYER_MATCH_RATE_TAG),
                    )
                    ScaryButton(
                        stringResource(R.string.player_info_toggle),
                        onClick = {
                            showInfo = !showInfo
                            poke()
                        },
                        modifier = Modifier.testTag(PLAYER_INFO_TOGGLE_TAG),
                    )
                }
            }
        }
    }
}

/** The size of a picture of [aspect] fitted inside [width] × [height] (of [screenAspect]). */
private fun fit(aspect: Float, screenAspect: Float, width: Dp, height: Dp): Pair<Dp, Dp> =
    if (aspect > screenAspect) width to width / aspect else height * aspect to height

/**
 * The video: fit inside the screen, fill it (cropping the edges), stretch to it, zoom a wide film past its black bars,
 * or show it as 4:3.
 */
@OptIn(UnstableApi::class)
@Composable
private fun Picture(player: ExoPlayer, aspect: Float, mode: Int) {
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val screenAspect = if (maxHeight.value > 0) maxWidth.value / maxHeight.value else aspect
        // The video surface never takes the focus: keys sent into it would not reach the player's controls.
        val surface = Modifier.focusProperties { canFocus = false }
        val size = when (mode) {
            PICTURE_STRETCH -> Modifier.requiredSize(maxWidth, maxHeight)
            PICTURE_FILL -> if (aspect > screenAspect) Modifier.requiredSize(maxHeight * aspect, maxHeight) else Modifier.requiredSize(maxWidth, maxWidth / aspect)
            PICTURE_ZOOM -> fit(aspect, screenAspect, maxWidth, maxHeight).let { (w, h) -> Modifier.requiredSize(w * WIDE_FILM_ZOOM, h * WIDE_FILM_ZOOM) }
            PICTURE_4_3 -> fit(4f / 3f, screenAspect, maxWidth, maxHeight).let { (w, h) -> Modifier.requiredSize(w, h) }
            else -> fit(aspect, screenAspect, maxWidth, maxHeight).let { (w, h) -> Modifier.requiredSize(w, h) }
        }
        PlayerSurface(player = player, modifier = size.then(surface))
    }
}

/** Where the film is after a jump with the controls hidden: the time, and a thin bar of how far. */
@Composable
private fun SeekIndicator(position: Long, duration: Long, modifier: Modifier) {
    val fraction = (position.toFloat() / duration).coerceIn(0f, 1f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(PLAYER_SEEK_INDICATOR_TAG)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        BasicText("${clock(position)} / ${clock(duration)}", style = ScaryType.BodyStrong.copy(color = Color.White))
        Box(Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.3f), RoundedCornerShape(2.dp))) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(ScaryColors.Candle, RoundedCornerShape(2.dp)))
        }
    }
}

/** "42:10 left · ends at 23:40", by the TV's clock and the playback speed. */
@Composable
private fun InfoLine(position: Long, duration: Long, speed: Float) {
    if (duration <= 0) return
    val left = ((duration - position).coerceAtLeast(0) / speed).toLong()
    val locale = LocalLocale.current.platformLocale
    val endsAt = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(System.currentTimeMillis() + left))
    BasicText(
        stringResource(R.string.player_info, clock(left), endsAt),
        style = ScaryType.Caption.copy(color = Color.White),
    )
}

/**
 * The progress bar, with the spots marked on it. Focused: left and right move a target along it (10 seconds a press,
 * then 30 and a minute while held), OK jumps there, and moving away drops the target. Read out as "1:12:40 of 2:05:00".
 */
@Composable
private fun SeekBar(position: Long, duration: Long, bookmarks: List<Bookmark>, onSeek: (Long) -> Unit, onActivity: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    var target by remember { mutableStateOf<Long?>(null) }
    // Moving away from the bar drops the target.
    LaunchedEffect(focused) { if (!focused) target = null }
    val shown = target ?: position
    val fraction = if (duration > 0) (shown.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val of = stringResource(R.string.player_position, clock(shown), clock(duration))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BasicText(clock(shown), style = ScaryType.Caption.copy(color = if (target != null) ScaryColors.Candle else Color.White, textDirection = TextDirection.Ltr))
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 24.dp)
                .testTag(PLAYER_SEEKBAR_TAG)
                .semantics {
                    contentDescription = of
                    // Steps of about half a minute for a screen reader's own "more" and "less" (twentieths of the
                    // film otherwise, five minutes or more a step).
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f, steps = seekSteps(duration))
                    // A screen reader moves along the film by itself (TalkBack: the volume keys, or swipe up and
                    // down); without this the bar was read out but could not be moved with one on.
                    if (duration > 0) {
                        setProgress { share ->
                            onSeek((share.coerceIn(0f, 1f) * duration).toLong())
                            onActivity()
                            true
                        }
                    }
                }
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || duration <= 0) return@onKeyEvent false
                    val repeat = event.nativeKeyEvent.repeatCount
                    val step = when {
                        repeat < 5 -> 10_000L
                        repeat < 15 -> 30_000L
                        else -> 60_000L
                    }
                    when (event.key.nativeKeyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> { target = ((target ?: position) - step).coerceAtLeast(0); onActivity(); true }
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> { target = ((target ?: position) + step).coerceAtMost(duration); onActivity(); true }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER -> {
                            target?.let(onSeek)
                            target = null
                            true
                        }
                        else -> false
                    }
                }
                .focusable(interactionSource = interaction),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(if (focused) 10.dp else 6.dp)
                    .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                    .then(if (focused) Modifier.border(2.dp, ScaryColors.Candle, RoundedCornerShape(4.dp)) else Modifier),
            ) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(ScaryColors.Blood, RoundedCornerShape(4.dp)))
            }
            // The marked spots, as small ticks along the bar.
            if (duration > 0) {
                BoxWithConstraints(Modifier.fillMaxWidth().height(18.dp)) {
                    val width = maxWidth
                    bookmarks.forEach { mark ->
                        val x = width * (mark.positionMs.toFloat() / duration).coerceIn(0f, 1f)
                        Box(Modifier.padding(start = x).size(width = 3.dp, height = 18.dp).background(ScaryColors.Candle))
                    }
                }
            }
        }
        BasicText(clock(duration), style = ScaryType.Caption.copy(color = Color.White, textDirection = TextDirection.Ltr))
    }
}

/** How many stops a screen reader has along the film between its two ends: one about every thirty seconds. */
private fun seekSteps(duration: Long): Int = if (duration <= 0) 0 else (duration / SEEK_STEP_MS - 1).toInt().coerceIn(0, MAX_SEEK_STEPS)

private const val SEEK_STEP_MS = 30_000L
private const val MAX_SEEK_STEPS = 1_000

/** The marked spots: OK jumps to one, "Delete" next to it removes it. */
@Composable
private fun BookmarkPanel(
    bookmarks: List<Bookmark>,
    focusRequester: FocusRequester,
    onJump: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .widthIn(max = 460.dp)
            .background(ScaryColors.Crypt.copy(alpha = 0.95f), RoundedCornerShape(4.dp))
            .border(1.dp, ScaryColors.Candle.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
            .testTag(PLAYER_BOOKMARK_LIST_TAG),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BasicText(stringResource(R.string.player_bookmarks_title), style = ScaryType.Title, modifier = Modifier.semantics { heading() })
        if (bookmarks.isEmpty()) BasicText(stringResource(R.string.player_bookmarks_empty), style = ScaryType.Body)
        bookmarks.forEachIndexed { index, mark ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val label = stringResource(R.string.player_bookmark_at, clock(mark.positionMs))
                FocusSurface(
                    onClick = { onJump(mark.positionMs) },
                    modifier = (if (index == 0) Modifier.focusRequester(focusRequester) else Modifier).weight(1f),
                    shape = RoundedCornerShape(4.dp),
                    focusedScale = 1.03f,
                    containerColor = ScaryColors.Void,
                    focusedContainerColor = ScaryColors.Bone,
                    contentDescription = label,
                ) { focused ->
                    BasicText(
                        label,
                        style = ScaryType.BodyStrong.copy(color = if (focused) ScaryColors.Void else ScaryColors.Bone),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                ScaryButton(stringResource(R.string.player_bookmark_delete), onClick = { onRemove(mark.positionMs) })
            }
        }
        ScaryButton(
            stringResource(R.string.player_close),
            onClick = onClose,
            focusRequester = if (bookmarks.isEmpty()) focusRequester else null,
        )
    }
}

/**
 * The series' episodes while one plays, as on the streaming services: each with its season and episode, its name,
 * and how far it was watched; the one playing says so and holds the focus when the list opens. OK plays an episode.
 */
@Composable
private fun EpisodePanel(
    episodes: List<PlayerEpisode>,
    playingKey: String,
    focusRequester: FocusRequester,
    onPlay: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** "Find more episodes", for a series; null for a film in parts. */
    onFindMore: (() -> Unit)? = null,
) {
    val series = onFindMore != null || episodes.any { it.episode > 0 }
    Column(
        modifier
            .widthIn(max = 520.dp)
            .fillMaxHeight(0.86f)
            .background(ScaryColors.Crypt.copy(alpha = 0.95f), RoundedCornerShape(4.dp))
            .border(1.dp, ScaryColors.Candle.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(20.dp)
            .testTag(PLAYER_EPISODE_LIST_TAG),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BasicText(
            stringResource(if (series) R.string.player_episodes else R.string.player_parts),
            style = ScaryType.Title,
            modifier = Modifier.semantics { heading() },
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            episodes.forEach { item ->
                val playing = item.key == playingKey
                val number = if (item.episode > 0) stringResource(R.string.player_episode_number, item.season, item.episode) else null
                val percent = (item.watched * 100).toInt()
                // The state is in words too, never in color or in the bar alone.
                val state = when {
                    playing -> stringResource(R.string.player_episode_now)
                    percent >= 95 -> stringResource(R.string.player_episode_done)
                    percent > 0 -> stringResource(R.string.player_episode_watched, percent)
                    else -> null
                }
                val spoken = listOfNotNull(number, item.name, state).joinToString(", ")
                FocusSurface(
                    onClick = { onPlay(item.key) },
                    modifier = (if (playing) Modifier.focusRequester(focusRequester) else Modifier).fillMaxWidth().testTag(episodeTag(item.key)),
                    shape = RoundedCornerShape(4.dp),
                    focusedScale = 1.02f,
                    containerColor = ScaryColors.Void,
                    focusedContainerColor = ScaryColors.Bone,
                    contentDescription = spoken,
                ) { focused ->
                    val ink = if (focused) ScaryColors.Void else ScaryColors.Bone
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            BasicText(number ?: item.name, style = ScaryType.BodyStrong.copy(color = ink, textDirection = TextDirection.Content), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            state?.let { BasicText(it, style = ScaryType.Caption.copy(color = if (focused) ScaryColors.Void else ScaryColors.Candle), maxLines = 1) }
                        }
                        if (number != null) {
                            BasicText(item.name, style = ScaryType.Caption.copy(color = ink, textDirection = TextDirection.Content), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (item.watched > 0f) {
                            Box(Modifier.fillMaxWidth().height(3.dp).background(ink.copy(alpha = 0.25f))) {
                                Box(Modifier.fillMaxWidth(item.watched.coerceIn(0f, 1f)).fillMaxHeight().background(if (focused) ScaryColors.Void else ScaryColors.Candle))
                            }
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            onFindMore?.let { find ->
                // With no episode of the list playing (a lone episode), the focus starts here, so it always has a place.
                val first = episodes.none { it.key == playingKey }
                ScaryButton(
                    stringResource(R.string.player_find_episodes),
                    onClick = find,
                    modifier = (if (first) Modifier.focusRequester(focusRequester) else Modifier).testTag(PLAYER_FIND_EPISODES_TAG),
                )
            }
            ScaryButton(stringResource(R.string.player_close), onClick = onClose)
        }
    }
}

/** "Next: <file> in 7", with "Play now" and "Cancel". */
@Composable
private fun NextFileCard(
    name: String,
    title: String,
    playNowLabel: String,
    focusRequester: FocusRequester,
    onPlayNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .widthIn(max = 520.dp)
            .background(ScaryColors.Crypt.copy(alpha = 0.95f), RoundedCornerShape(4.dp))
            .border(1.dp, ScaryColors.Candle.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BasicText(
            title,
            style = ScaryType.BodyStrong,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        BasicText(name, style = ScaryType.Body.copy(textDirection = TextDirection.Content), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ScaryButton(playNowLabel, onClick = onPlayNow, primary = true, focusRequester = focusRequester)
            ScaryButton(stringResource(R.string.player_next_cancel), onClick = onCancel)
        }
    }
}

/** The end of an episode whose next one is not in the account yet: "Find more episodes" and "Close". */
@Composable
private fun MissingNextCard(focusRequester: FocusRequester, onFind: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(max = 520.dp)
            .background(ScaryColors.Crypt.copy(alpha = 0.95f), RoundedCornerShape(4.dp))
            .border(1.dp, ScaryColors.Candle.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(20.dp)
            .testTag(PLAYER_MISSING_NEXT_TAG),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BasicText(
            stringResource(R.string.player_next_missing),
            style = ScaryType.BodyStrong,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ScaryButton(stringResource(R.string.player_find_episodes), onClick = onFind, primary = true, focusRequester = focusRequester)
            ScaryButton(stringResource(R.string.player_close), onClick = onClose)
        }
    }
}

/** The id a subtitle file of the torrent gets in the player, so its track is known again ("…x2"). */
private const val EXTERNAL_PREFIX = "scary-sub-"

/** The id a subtitle found online gets in the player ("…o1"): its track is known by its place in the list fetched. */
private const val ONLINE_PREFIX = "scary-online-"

/** A subtitle found online and fetched: what the service said, and the UTF-8 file on the TV. */
private class OnlineFetched(val entry: OnlineSubtitles.Entry, val file: File)

/**
 * The player's tracks in plain values (core TrackInfo), each with the group and index to select it by, and which play
 * now. Subtitle files of the torrent are listed whether fetched yet or not ("x<index>").
 */
class DescribedTracks(
    val infos: List<TrackInfo>,
    val handles: Map<String, Pair<Tracks.Group, Int>>,
    val selectedAudio: String?,
    val selectedText: String?,
)

@OptIn(UnstableApi::class)
private fun describeTracks(tracks: Tracks, subtitles: List<RealDebrid.RdSubtitle>): DescribedTracks {
    val infos = mutableListOf<TrackInfo>()
    val handles = HashMap<String, Pair<Tracks.Group, Int>>()
    var selectedAudio: String? = null
    var selectedText: String? = null
    val loaded = HashSet<String>()
    tracks.groups.forEachIndexed { groupIndex, group ->
        val kind = when (group.type) {
            C.TRACK_TYPE_AUDIO -> TrackKind.AUDIO
            C.TRACK_TYPE_TEXT -> TrackKind.TEXT
            else -> return@forEachIndexed
        }
        for (index in 0 until group.length) {
            val format = group.getTrackFormat(index)
            // A subtitle file of the torrent, added by SCARY: known again by its place in the torrent.
            val externalIndex = format.id?.substringAfter(EXTERNAL_PREFIX, "")?.toIntOrNull()?.takeIf { kind == TrackKind.TEXT }
            val onlineIndex = format.id?.substringAfter(ONLINE_PREFIX, "")?.toIntOrNull()?.takeIf { kind == TrackKind.TEXT }
            val id = externalIndex?.let { "x$it" } ?: onlineIndex?.let { "o$it" } ?: "g$groupIndex:$index"
            // Subtitles parsed while the file is read keep their own format in "codecs".
            val mime = if (format.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) format.codecs else format.sampleMimeType
            val info = TrackInfo.of(
                kind = kind,
                id = id,
                language = format.language,
                label = format.label,
                mimeType = mime,
                channels = format.channelCount.takeIf { it != Format.NO_VALUE } ?: 0,
                isDefault = format.selectionFlags and C.SELECTION_FLAG_DEFAULT != 0,
                isForced = format.selectionFlags and C.SELECTION_FLAG_FORCED != 0,
                isCommentary = format.roleFlags and C.ROLE_FLAG_COMMENTARY != 0,
                isDescription = format.roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO != 0,
                isSdh = format.roleFlags and C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND != 0,
                supported = group.isTrackSupported(index),
                external = externalIndex != null,
                online = onlineIndex != null,
            )
            infos += info
            handles[id] = group to index
            if (externalIndex != null) loaded += id
            if (group.isTrackSelected(index)) {
                if (kind == TrackKind.AUDIO) selectedAudio = id else selectedText = id
            }
        }
    }
    subtitles.forEachIndexed { index, subtitle ->
        val id = "x$index"
        if (id in loaded) return@forEachIndexed
        infos += TrackInfo.of(
            kind = TrackKind.TEXT,
            id = id,
            language = Languages.fromFileName(subtitle.name),
            label = subtitle.name,
            mimeType = SubtitleFiles.mimeType(subtitle.name),
            external = true,
        )
    }
    return DescribedTracks(TrackInfo.numbered(infos), handles, selectedAudio, selectedText)
}

/**
 * Picture subtitles (Blu-ray PGS, DVD VobSub) where the film places them, over the picture as it is fitted to the
 * screen: each cue's position and size are fractions of the video frame.
 */
@Composable
private fun BitmapSubtitles(cues: List<Cue>, videoAspect: Float) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val screenAspect = if (maxHeight.value > 0) maxWidth.value / maxHeight.value else videoAspect
        val frameWidth = if (videoAspect > screenAspect) maxWidth else maxHeight * videoAspect
        val frameHeight = if (videoAspect > screenAspect) maxWidth / videoAspect else maxHeight
        Box(Modifier.size(frameWidth, frameHeight)) {
            cues.forEach { cue ->
                val bitmap = cue.bitmap ?: return@forEach
                val width = if (cue.size != Cue.DIMEN_UNSET) frameWidth * cue.size else frameWidth * 0.8f
                val height = if (cue.bitmapHeight != Cue.DIMEN_UNSET) frameHeight * cue.bitmapHeight else width * (bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1))
                val anchorX = when (cue.positionAnchor) {
                    Cue.ANCHOR_TYPE_MIDDLE -> width / 2
                    Cue.ANCHOR_TYPE_END -> width
                    else -> 0.dp
                }
                val anchorY = when (cue.lineAnchor) {
                    Cue.ANCHOR_TYPE_MIDDLE -> height / 2
                    Cue.ANCHOR_TYPE_END -> height
                    else -> 0.dp
                }
                val x = if (cue.position != Cue.DIMEN_UNSET) frameWidth * cue.position - anchorX else (frameWidth - width) / 2
                val y = if (cue.line != Cue.DIMEN_UNSET && cue.lineType == Cue.LINE_TYPE_FRACTION) frameHeight * cue.line - anchorY else frameHeight - height - frameHeight * 0.05f
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.offset(x, y).size(width, height),
                )
            }
        }
    }
}

/** "This TV can't play this film's sound (DTS)", with Real-Debrid's converted stream (it has sound) when not tried yet. */
@Composable
private fun NoSoundCard(format: String?, canConvert: Boolean, onConvert: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(max = 620.dp)
            .background(ScaryColors.Crypt.copy(alpha = 0.95f), RoundedCornerShape(4.dp))
            .border(1.dp, ScaryColors.Candle.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .padding(20.dp)
            .testTag(PLAYER_NO_SOUND_TAG),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BasicText(
            if (format != null) stringResource(R.string.player_no_sound_format, format) else stringResource(R.string.player_no_sound),
            style = ScaryType.BodyStrong,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (canConvert) ScaryButton(stringResource(R.string.player_play_converted), onClick = onConvert, primary = true)
            ScaryButton(stringResource(R.string.player_no_sound_dismiss), onClick = onDismiss)
        }
    }
}

private val SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f)
private val SPEED_LABELS = listOf("0.75×", "1×", "1.25×", "1.5×")
private val SUBTITLE_SIZES_SP = listOf(22f, 28f, 38f)
private val SUBTITLE_SIZE_LABELS = listOf(R.string.player_size_small, R.string.player_size_medium, R.string.player_size_large)
private const val PICTURE_FIT = 0
private const val PICTURE_FILL = 1
private const val PICTURE_STRETCH = 2
private const val PICTURE_ZOOM = 3
private const val PICTURE_4_3 = 4
// A 2.39:1 film inside a 16:9 frame (black bars at top and bottom, and often at the sides too): 2.39 / 1.78.
private const val WIDE_FILM_ZOOM = 1.34f
private val PICTURE_LABELS = listOf(
    R.string.player_picture_fit,
    R.string.player_picture_fill,
    R.string.player_picture_stretch,
    R.string.player_picture_zoom,
    R.string.player_picture_43,
)
private const val TAG = "ScaryPlayer"
private const val SEEK_MS = 10_000L

// How much the player keeps loaded ahead (docs/PLAYER_PRO_PLAN.md, A.5). Media3's defaults (50 s, and about 128 MB
// for video) hold only some 13 seconds of a 4K remux at 80 Mbit/s, so it stops to load on any slow patch. Here: up to
// two minutes ahead, in as much memory as this TV gives the app allows (two fifths of the app's heap, 64 to 256 MB, the
// buffer lives in that heap); after a stop to load, 4 seconds are gathered before playing on, so it does not stop again at once.
private const val START_BUFFER_MS = 2_000
private const val REBUFFER_MS = 4_000
private const val MIN_BUFFER_MS = 50_000
private const val MAX_BUFFER_MS = 120_000
private const val MIN_BUFFER_BYTES = 64L * 1024 * 1024
private const val MAX_BUFFER_BYTES = 256L * 1024 * 1024

@OptIn(UnstableApi::class)
private fun loadControl(): DefaultLoadControl {
    val bytes = (Runtime.getRuntime().maxMemory() * 2 / 5).coerceIn(MIN_BUFFER_BYTES, MAX_BUFFER_BYTES).toInt()
    return DefaultLoadControl.Builder()
        .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, START_BUFFER_MS, REBUFFER_MS)
        .setTargetBufferBytes(bytes)
        .build()
}
private const val TICK_MS = 500L
private const val CUE_TICK_MS = 100L
private const val SAVE_EVERY_MS = 15_000L
private const val HIDE_AFTER_MS = 5_000L

/**
 * [HIDE_AFTER_MS], or the longer time the system recommends for controls that go away by themselves when the viewer
 * set one (Android 10 and up). Never shorter than SCARY's own five seconds.
 */
private fun controlsTimeoutMs(context: android.content.Context): Long {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return HIDE_AFTER_MS
    val manager = context.getSystemService(android.view.accessibility.AccessibilityManager::class.java) ?: return HIDE_AFTER_MS
    val what = android.view.accessibility.AccessibilityManager.FLAG_CONTENT_CONTROLS or
        android.view.accessibility.AccessibilityManager.FLAG_CONTENT_ICONS or
        android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT
    return manager.getRecommendedTimeoutMillis(HIDE_AFTER_MS.toInt(), what).toLong().coerceAtLeast(HIDE_AFTER_MS)
}
private const val TOAST_MS = 2_500L
private const val TOAST_LONG_MS = 8_000L
private const val SEEK_SHOWN_MS = 2_500L
private const val INTRO_HINT_TIMES = 3
private const val NEXT_COUNTDOWN_S = 10

/** The countdown to the next episode starts this long before the end, while the credits roll. */
private const val CREDITS_MS = 40_000L

/** Jumps teach the intro only this long after the episode first plays (the jump to a saved spot comes before). */
private const val INTRO_LEARN_AFTER_MS = 1_500L

/** Only a file this long has credits worth skipping (an episode, not a clip). */
private const val CREDITS_MIN_LENGTH_MS = 10 * 60_000L

/** The subtitles' text on screen, for tests. */
const val PLAYER_SUBTITLE_TAG = "playerSubtitle"
private val SubtitleYellow = Color(0xFFFFE066)

/** How much higher "higher" subtitles sit. */
private val SUBTITLE_RAISE = 110.dp
private const val REPLAY_MS = 10_000L
private const val NEXT_LOOKUP_AFTER_MS = 15_000L
private const val NEXT_LOOKUP_BEFORE_END_MS = 5 * 60_000L
private const val SUBTITLE_OUTLINE_PX = 6f
private const val REPLAY_GRACE_MS = 1_000L
private const val SHIFT_SETTLE_MS = 1_200L
private const val MAX_PENDING_CUES = 200

/** Key repeats before holding OK counts as holding (about half a second on most remotes). */
private const val HOLD_REPEATS = 5

/** "+1.5", "−2.0" or "0.0": the subtitle delay as the button shows it. */
internal fun signedSeconds(ms: Long): String {
    val value = String.format(Locale.ROOT, "%.1f", kotlin.math.abs(ms) / 1000f)
    return when {
        ms > 0 -> "+$value"
        ms < 0 -> "\u2212$value"
        else -> value
    }
}

/**
 * [file] with its times [shiftMs] earlier (core SubtitleTiming), written once next to it; the file itself when there
 * is nothing to move or the copy cannot be written. Subtitle files are small (SubtitleFiles.MAX_BYTES).
 */
private fun shiftedSubtitle(file: File, mimeType: String?, shiftMs: Long): File {
    if (shiftMs == 0L) return file
    val out = File(file.parentFile, "${file.nameWithoutExtension}.early${-shiftMs}.${file.extension}")
    if (out.exists()) return out
    return runCatching {
        out.writeText(SubtitleTiming.shift(file.readText(Charsets.UTF_8), mimeType, shiftMs), Charsets.UTF_8)
        out
    }.getOrElse { file }
}

/** The activity behind a view's context, through any wrappers (for its window). */
private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * The info screen (docs/PLAYER_PRO_PLAN.md, item 9): what plays and how well, to understand why a film stalls. Only
 * technical facts of the video, never an address or a file name.
 */
@OptIn(UnstableApi::class)
@Composable
private fun PlaybackInfo(
    player: ExoPlayer,
    // The position, so the lines are read again with every tick of it.
    @Suppress("UNUSED_PARAMETER") position: Long,
    droppedFrames: Int,
    display: android.view.Display?,
    modifier: Modifier,
) {
    val video = player.videoFormat
    val audio = player.audioFormat
    val lines = buildList {
        video?.let {
            add(stringResource(R.string.player_stats_video, TrackNames.videoLine(it.width, it.height, it.sampleMimeType, it.colorInfo?.colorTransfer ?: -1, it.frameRate)))
        }
        audio?.let {
            val parts = listOfNotNull(TrackNames.format(it.sampleMimeType), TrackNames.surround(it.channelCount) ?: if (it.channelCount > 0) "${it.channelCount} ch" else null, it.language)
            if (parts.isNotEmpty()) add(stringResource(R.string.player_stats_audio, parts.joinToString(" · ")))
        }
        TrackNames.bitrate(video?.bitrate?.takeIf { it > 0 } ?: video?.peakBitrate ?: -1)?.let { add(stringResource(R.string.player_stats_bitrate, it)) }
        add(stringResource(R.string.player_stats_buffer, ((player.bufferedPosition - player.currentPosition).coerceAtLeast(0L) / 1000).toInt()))
        add(stringResource(R.string.player_stats_dropped, droppedFrames))
        display?.mode?.let { add(stringResource(R.string.player_stats_display, "${it.physicalWidth}\u00D7${it.physicalHeight} @ ${TrackNames.fps(it.refreshRate)} Hz")) }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(16.dp)
            .testTag(PLAYER_INFO_TAG),
    ) {
        lines.forEach { line -> BasicText(line, style = ScaryType.Caption.copy(color = Color.White, textDirection = TextDirection.Content)) }
    }
}
