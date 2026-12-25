// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.components

import io.github.diamondrubinny.scary.core.brand.Donation
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Color
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.brand.Credit
import io.github.diamondrubinny.scary.core.model.MediaKind
import io.github.diamondrubinny.scary.ui.home.UserMessage
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import io.github.diamondrubinny.scary.ui.theme.mixedLanguage
import io.github.diamondrubinny.scary.ui.theme.scaryLayout
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/** Test tag of the top bar's "Ask SCARY ✦" button. */
const val ASK_BUTTON_TAG = "askButton"

/** Test tag of the top bar's profile name. */
const val PROFILE_NAV_TAG = "profileNav"

/** Test tag of the top bar's "Real-Debrid" word. */
const val REAL_DEBRID_NAV_TAG = "realDebridNav"

/** Test tag of the top bar's "People" word. */
const val PEOPLE_NAV_TAG = "peopleNav"

/** Test tags of the top bar's "Browse", "My list" and "More" words, and of the line "More" opens. */
const val BROWSE_NAV_TAG = "browseNav"
const val MY_LIST_NAV_TAG = "myListNav"
const val MORE_NAV_TAG = "moreNav"
const val MORE_ROW_TAG = "moreRow"
const val FILM_SERIES_NAV_TAG = "filmSeriesNav"

/**
 * The top bar (Noir 2, docs/NOIR2_PLAN.md): one line. Beside the logo, the places as words (films, series, people,
 * browse, my list, the viewer's own files); at the far end, the tools as round buttons that say their name under them while
 * the remote is on them (search, Ask SCARY, who is watching, settings) and the clock. What is asked for less often
 * (surprise, the bucket list, brother night, film series) is one press away, on a line "More" opens under the places.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopBar(
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onSurprise: () -> Unit,
    modifier: Modifier = Modifier,
    familyNight: Boolean = false,
    sleepAtMillis: Long? = null,
    /** The home screen's tabs (films, series); none on other screens. */
    tab: MediaKind? = null,
    onSelectTab: (MediaKind) -> Unit = {},
    /** The bucket list's button, with how many films it holds; none when null. */
    onOpenBucket: (() -> Unit)? = null,
    bucketCount: Int = 0,
    /** "Ask SCARY ✦"; none when AI is off. */
    onAsk: (() -> Unit)? = null,
    /** The viewer's Real-Debrid account and its videos, one press from the home screen; none when null. */
    onOpenRealDebrid: (() -> Unit)? = null,
    /** "Who is watching?", shown as the first letter of the viewer on screen; none on a TV with one viewer. */
    profileName: String? = null,
    onOpenProfiles: () -> Unit = {},
    /** "Brother night": joining a friend's film by its code; none when null. */
    onTogether: (() -> Unit)? = null,
    /** "People": the catalog's directors and actors (docs/PEOPLE_PLAN.md); none when null. */
    onOpenPeople: (() -> Unit)? = null,
    /** The people screens are the place on screen: their word carries the red line. */
    peopleCurrent: Boolean = false,
    /** "Browse": the whole catalog, narrowed by what the viewer picks (docs/NOIR2_PLAN.md); none when null. */
    onOpenBrowse: (() -> Unit)? = null,
    browseCurrent: Boolean = false,
    /** "My list": the films the viewer kept, as a place of its own; none when null. */
    onOpenMyList: (() -> Unit)? = null,
    myListCurrent: Boolean = false,
    /** "Film series": the series the catalog's films belong to (docs/FILM_SERIES_PLAN.md); none when null. */
    onOpenFilmSeries: (() -> Unit)? = null,
) {
    // "More" is open: its line shows, and the remote goes to its first word.
    var more by remember { mutableStateOf(false) }
    val moreFocus = remember { FocusRequester() }
    LaunchedEffect(more) {
        if (!more) return@LaunchedEffect
        withFrameNanos { }
        moreFocus.tryRequestFocus()
    }
    // Once the remote has been on the bar with the line open and then leaves it (down to the films), the line closes:
    // it must not keep taking room from the rows. A finger never holds the focus, so its line stays until "More" is
    // tapped again.
    var barFocused by remember { mutableStateOf(false) }
    var seenFocused by remember { mutableStateOf(false) }
    LaunchedEffect(more, barFocused) {
        if (!more) {
            seenFocused = false
            return@LaunchedEffect
        }
        if (barFocused) {
            seenFocused = true
            return@LaunchedEffect
        }
        if (!seenFocused) return@LaunchedEffect
        delay(MORE_CLOSE_MS)
        more = false
    }
    val bar = modifier.onFocusChanged { barFocused = it.hasFocus }
    val places: @Composable () -> Unit = {
        if (tab != null) HomeTabs(tab, onSelectTab)
        // The catalog by its directors and actors, and all of it by what the viewer picks: beside the films and the series.
        if (onOpenPeople != null) {
            NavWord(stringResource(R.string.nav_people), stringResource(R.string.people_title), onOpenPeople, Modifier.testTag(PEOPLE_NAV_TAG), current = peopleCurrent)
        }
        if (onOpenBrowse != null) {
            NavWord(stringResource(R.string.nav_browse), stringResource(R.string.browse_title), onOpenBrowse, Modifier.testTag(BROWSE_NAV_TAG), current = browseCurrent)
        }
        if (onOpenMyList != null) {
            val myList = stringResource(R.string.row_my_list)
            NavWord(myList, myList, onOpenMyList, Modifier.testTag(MY_LIST_NAV_TAG), current = myListCurrent)
        }
        // The viewer's own files, one press away instead of a row far down Settings (asked for by the owner, 0.6.2).
        if (onOpenRealDebrid != null) {
            NavWord(stringResource(R.string.debrid_title), stringResource(R.string.debrid_title), onOpenRealDebrid, Modifier.testTag(REAL_DEBRID_NAV_TAG))
        }
        NavWord(
            text = stringResource(R.string.nav_more),
            description = stringResource(R.string.nav_more_description),
            onClick = { more = !more },
            modifier = Modifier.testTag(MORE_NAV_TAG),
            current = more,
        )
    }
    val tools: @Composable () -> Unit = {
        // Round buttons: a picture, and its name under it while the remote is on it. A screen reader hears the name.
        IconCircleButton(contentDescription = stringResource(R.string.search_title), onClick = onOpenSearch) { color -> SearchIcon(color) }
        if (onAsk != null) {
            IconCircleButton(contentDescription = stringResource(R.string.ai_title), onClick = onAsk, modifier = Modifier.testTag(ASK_BUTTON_TAG)) { color -> SparkIcon(color) }
        }
        // Whose lists these are, and the way to someone else's.
        if (profileName != null) {
            IconCircleButton(
                contentDescription = stringResource(R.string.profiles_switch, profileName),
                onClick = onOpenProfiles,
                modifier = Modifier.testTag(PROFILE_NAV_TAG),
            ) { color ->
                BasicText(profileInitial(profileName), style = ScaryType.Label.copy(color = color), maxLines = 1)
            }
        }
        IconCircleButton(contentDescription = stringResource(R.string.settings_title), onClick = onOpenSettings) { color -> GearIcon(color) }
    }
    val moreLine: @Composable () -> Unit = {
        FlowRow(
            modifier = Modifier.padding(top = 2.dp).testTag(MORE_ROW_TAG),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            NavWord(stringResource(R.string.nav_surprise), stringResource(R.string.surprise_me), onSurprise, Modifier.focusRequester(moreFocus))
            // The longer names stay as what a screen reader says (and what the tests look for).
            if (onOpenBucket != null) {
                NavWord(
                    text = if (bucketCount > 0) stringResource(R.string.nav_bucket_count, bucketCount) else stringResource(R.string.bucket_title),
                    description = if (bucketCount > 0) stringResource(R.string.bucket_button_count, bucketCount) else stringResource(R.string.bucket_title),
                    onClick = onOpenBucket,
                    modifier = Modifier.testTag(BUCKET_BUTTON_TAG),
                )
            }
            // Brother night: a friend's code, to watch their film together (docs/BROTHER_NIGHT_PLAN.md).
            if (onTogether != null) {
                NavWord(stringResource(R.string.together_button), stringResource(R.string.together_join_title), onTogether, Modifier.testTag(TOGETHER_NAV_TAG))
            }
            // The catalog by its film series. Last on the line: the words before it stay where a remote knows them.
            if (onOpenFilmSeries != null) {
                val filmSeries = stringResource(R.string.film_series_title)
                NavWord(filmSeries, filmSeries, onOpenFilmSeries, Modifier.testTag(FILM_SERIES_NAV_TAG))
            }
        }
    }
    val badge: @Composable (Modifier) -> Unit = { badgeModifier ->
        // Not just a color: the badge says it in words.
        BasicText(
            stringResource(R.string.family_night_badge),
            style = ScaryType.Label.copy(color = ScaryColors.Void),
            modifier = badgeModifier
                .background(ScaryColors.Candle, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 5.dp),
        )
    }
    if (scaryLayout.narrow) {
        // A tablet or a phone: the logo and the clock, then the places and the tools on lines of their own that wrap
        // rather than scroll sideways: a button past the edge would be one nobody finds.
        Column(bar, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText(stringResource(R.string.app_name), style = ScaryType.Logo)
                    CreditLine(short = true)
                }
                if (sleepAtMillis != null) SleepCountdown(sleepAtMillis, Modifier.padding(end = 12.dp))
                Clock()
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (familyNight) badge(Modifier)
                places()
                tools()
            }
            if (more) moreLine()
        }
        return
    }
    Row(bar, verticalAlignment = Alignment.CenterVertically) {
        Column {
            BasicText(stringResource(R.string.app_name), style = ScaryType.Logo)
            CreditLine(short = true)
        }
        if (familyNight) badge(Modifier.padding(start = 16.dp))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            // The places start beside the logo and the tools end at the far side. When a language's words are long
            // (Russian, Portuguese) or the text is enlarged, the tools go to a line of their own: nothing is ever
            // pushed off the bar, and the clock is never squeezed.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                // The places wrap too: with long words (Russian, Portuguese) at a large text size, "More" would
                // otherwise be the first word pushed off the bar, and what it opens with it.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) { places() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    tools()
                    if (sleepAtMillis != null) SleepCountdown(sleepAtMillis)
                    Clock(Modifier.padding(start = 4.dp))
                }
            }
            if (more) moreLine()
        }
    }
}

/** How long after the remote left the bar the "More" line closes: longer than the focus takes to move inside the bar. */
private const val MORE_CLOSE_MS = 400L

/** The letter in the "Who is watching?" button: the viewer's first, as they wrote their name. */
private fun profileInitial(name: String): String = name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"

/**
 * One word of the top bar: ash, bone when it is the current place or has the focus, with a short red line under the
 * current one. [description] is what a screen reader says (the full name).
 */
@Composable
internal fun NavWord(
    text: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    current: Boolean = false,
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.heightIn(min = if (scaryLayout.tv) 0.dp else TOUCH_TARGET),
        shape = RoundedCornerShape(3.dp),
        focusedScale = 1.04f,
        containerColor = Color.Transparent,
        contentDescription = description,
    ) { focused ->
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                text = text,
                style = ScaryType.Nav.copy(color = if (focused || current) ScaryColors.Bone else ScaryColors.Ash),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag(NAV_WORD_TAG).clearAndSetSemantics { },
            )
            Box(Modifier.padding(top = 3.dp).size(width = 16.dp, height = 2.dp).background(if (current) ScaryColors.Accent else Color.Transparent))
        }
    }
}

/** The visible word of a top bar item (its node says nothing to a screen reader: the item itself carries the name). */
const val NAV_WORD_TAG = "navWord"

@Composable
fun Clock(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) {
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", locale)
    }
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(MILLIS_PER_MINUTE - System.currentTimeMillis() % MILLIS_PER_MINUTE)
        }
    }
    // One line always: a clock squeezed for room must not fall apart into a column of digits.
    BasicText(now.format(formatter), style = ScaryType.Clock, modifier = modifier, maxLines = 1, softWrap = false)
}

/** The sleep timer at a glance: a moon and the minutes left. Not focusable; its words are read with the top bar. */
@Composable
fun SleepCountdown(endsAtMillis: Long, modifier: Modifier = Modifier) {
    val minutes by produceState(minutesShown(endsAtMillis), endsAtMillis) {
        while (true) {
            value = minutesShown(endsAtMillis)
            delay(MILLIS_PER_MINUTE / 2)
        }
    }
    val text = stringResource(R.string.sleep_left, minutes)
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MoonIcon(ScaryColors.Candle, Modifier.size(18.dp))
        BasicText(text, style = ScaryType.Label.copy(color = ScaryColors.Candle))
    }
}

/** Whole minutes until [endsAtMillis], rounded up, so "1 min" shows until the very end. */
fun minutesLeft(endsAtMillis: Long): Int = ((endsAtMillis - System.currentTimeMillis() + 59_999) / 60_000).toInt().coerceAtLeast(0)

/**
 * The minutes the countdown shows: never under 1 while the timer is on. The system may run the alarm a few minutes
 * late (an inexact alarm on Android 12+), and the timer stays on until it has paused playback.
 */
fun minutesShown(endsAtMillis: Long): Int = minutesLeft(endsAtMillis).coerceAtLeast(1)

/** Short status line at the bottom of the screen, announced politely by TalkBack. */
@Composable
fun MessageBanner(message: UserMessage?, onDismiss: (Long) -> Unit, modifier: Modifier = Modifier) {
    if (message == null) return
    val text = stringResource(message.text, *message.args.toTypedArray())
    LaunchedEffect(message.id) {
        // Longer messages stay longer, so there is time to read them (WCAG 2.2.1).
        // A code to scan stays long enough to fetch a phone and point it at the TV.
        delay(if (message.qr != null) MESSAGE_QR_MS else (MESSAGE_DURATION_MS + text.length * MESSAGE_MS_PER_CHAR).coerceAtMost(MESSAGE_MAX_MS))
        onDismiss(message.id)
    }
    Row(
        modifier
            .padding(bottom = 28.dp)
            .background(ScaryColors.Void.copy(alpha = 0.94f), RoundedCornerShape(4.dp))
            .border(1.dp, ScaryColors.Candle, RoundedCornerShape(4.dp))
            .padding(horizontal = 22.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        message.qr?.let { address ->
            // The words beside it give the same address, so nothing depends on the code alone.
            QrImage(
                code = remember(address) { Donation.qr(address) },
                size = 132.dp,
                description = stringResource(R.string.msg_qr_description),
                modifier = Modifier.testTag(MESSAGE_QR_TAG),
            )
        }
        BasicText(text, style = ScaryType.BodyStrong, modifier = Modifier.weight(1f, fill = false))
    }
}

const val MESSAGE_QR_TAG = "messageQr"
private const val MESSAGE_QR_MS = 45_000L

private const val MILLIS_PER_MINUTE = 60_000L
private const val MESSAGE_DURATION_MS = 4_000L
private const val MESSAGE_MS_PER_CHAR = 50L
private const val MESSAGE_MAX_MS = 12_000L

/**
 * "Powered by SCARY · Open source". Required by the NOTICE file (Apache License 2.0, section 4(d)); see core Credit.
 * Its own text direction, so the parts keep their order inside right-to-left screens.
 */
@Composable
fun CreditLine(modifier: Modifier = Modifier, short: Boolean = false) {
    BasicText(
        text = if (short) Credit.SHORT else Credit.LINE,
        style = ScaryType.Caption.mixedLanguage(),
        modifier = modifier,
    )
}

const val TOGETHER_NAV_TAG = "togetherNav"

/** Test tags of the bucket list's button and of the films and series tabs. */
const val BUCKET_BUTTON_TAG = "bucketButton"
fun tabTag(kind: MediaKind): String = "tab:${kind.name.lowercase()}"

/** Films or series: two words beside the logo. The chosen one is bone with a red line under it, and says so to TalkBack. */
@Composable
private fun HomeTabs(selected: MediaKind, onSelect: (MediaKind) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        for (kind in MediaKind.entries) {
            val chosen = kind == selected
            val name = stringResource(if (kind == MediaKind.SERIES) R.string.tab_series else R.string.tab_movies)
            NavWord(
                text = name,
                description = name,
                onClick = { onSelect(kind) },
                modifier = Modifier
                    .testTag(tabTag(kind))
                    .semantics {
                        role = Role.Tab
                        this.selected = chosen
                    },
                current = chosen,
            )
        }
    }
}
