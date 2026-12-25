// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.people

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.catalog.PeopleBrowse
import io.github.diamondrubinny.scary.ui.components.CheckIcon
import io.github.diamondrubinny.scary.ui.components.FocusSurface
import io.github.diamondrubinny.scary.ui.components.TOUCH_TARGET
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import io.github.diamondrubinny.scary.ui.theme.scaryLayout

/** Test tags of the parts the people screens share. */
const val PERSON_CARD_TAG = "personCard"
const val PEOPLE_SORT_TAG = "peopleSort"
const val PERSON_CARD_PHOTO_TAG = "personCardPhoto"
const val PERSON_YEARS_TAG = "personYears"

/**
 * Where a person's photo comes from (docs/PEOPLE_PHOTOS_PLAN.md): asked by the number the people index has for them at
 * TMDB, answered with the photo's address or null (no TMDB key on this TV, no photo, no network). The cards ask only
 * for the people on screen.
 */
fun interface PersonPhotoSource {
    suspend fun photoOf(tmdbId: Long): String?

    /** The address when it is already known, without waiting: a card that comes back on screen is not bare for a moment. */
    fun known(tmdbId: Long): String? = null
}

/** Null where nobody can be asked (a preview, a test): every person keeps their initials. */
val LocalPersonPhotos = staticCompositionLocalOf<PersonPhotoSource?> { null }

/** The address of the photo of the person TMDB numbers [tmdbId], once it is known; null until then and when there is none. */
@Composable
fun rememberPersonPhoto(tmdbId: Long?): String? {
    val source = LocalPersonPhotos.current
    val known = remember(tmdbId, source) { if (tmdbId != null) source?.known(tmdbId) else null }
    val photo by produceState<String?>(known, tmdbId, source) {
        value = if (tmdbId != null && source != null) source.photoOf(tmdbId) else null
    }
    return photo
}

/**
 * A person's years as a card shows them: "1939–2015" for someone who died, the year of birth alone otherwise, null
 * when the index is sure of neither. No verb: the index does not know who is a he and who is a she, and nobody guesses.
 * In Hebrew and Arabic the line reads from the right, so the earlier year stands on the right.
 */
@Composable
fun personYears(born: Int?, died: Int?): String? = when {
    born == null -> null
    died != null -> stringResource(R.string.person_years, born.toString(), died.toString())
    else -> stringResource(R.string.person_born, born.toString())
}

/** The same for a screen reader, which would read a dash as nothing: "1939 to 2015". */
@Composable
fun personYearsSpoken(born: Int?, died: Int?): String? = when {
    born == null -> null
    died != null -> stringResource(R.string.person_years_spoken, born.toString(), died.toString())
    else -> stringResource(R.string.person_born, born.toString())
}

/** The room a person's card takes in a grid or a row. */
val PersonCardWidth: Dp = 132.dp

private val AvatarSize = 80.dp
private val RingGap = 4.dp

/**
 * A director or an actor: a circle with their photo, or with their initials when there is none to show (the index
 * holds no photos; one comes from TMDB with the viewer's own key), the name, their years, and how many of their
 * films would open. The focus is a bone ring around the circle, as the cards were drawn (docs/PEOPLE_PLAN.md); the
 * whole card is the button, so a finger can press the name too.
 */
@Composable
fun PersonCard(
    entry: PeopleBrowse.Entry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
) {
    val films = pluralStringResource(R.plurals.people_films, entry.films, entry.films)
    val years = personYears(entry.born, entry.died)
    val spoken = listOfNotNull(entry.name, personYearsSpoken(entry.born, entry.died), films).joinToString(", ")
    val photo = rememberPersonPhoto(entry.tmdbId)
    FocusSurface(
        onClick = onClick,
        modifier = (if (focusRequester != null) modifier.focusRequester(focusRequester) else modifier).testTag(PERSON_CARD_TAG),
        shape = RoundedCornerShape(6.dp),
        focusedScale = 1.04f,
        containerColor = Color.Transparent,
        // The ring around the circle is this card's focus mark: the outline around the whole card stays off.
        focusedBorderColor = Color.Transparent,
        contentDescription = spoken,
        onFocusChanged = { if (it) onFocused() },
    ) { focused ->
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Avatar(entry.initials, AvatarSize, focused, photoUrl = photo)
            BasicText(
                text = entry.name,
                // A name may be in the viewer's language or in English: its own letters decide its direction.
                style = ScaryType.CardTitle.copy(textAlign = TextAlign.Center, textDirection = TextDirection.Content),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { },
            )
            if (years != null) {
                BasicText(years, style = ScaryType.Caption, maxLines = 1, modifier = Modifier.clearAndSetSemantics { testTag = PERSON_YEARS_TAG })
            }
            BasicText(films, style = ScaryType.Caption, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

/**
 * A few people in a line, under the word "People": what Search shows above the films when a name was typed. OK on a
 * card opens that person's page.
 */
@Composable
fun PeopleStrip(people: List<PeopleBrowse.Entry>, onOpenPerson: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(stringResource(R.string.people_title), style = ScaryType.RowTitle, modifier = Modifier.semantics { heading() })
        LazyRow(
            // Room for the focused card to grow without being cut.
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(people, key = { it.id }) { person ->
                PersonCard(entry = person, onClick = { onOpenPerson(person.id) }, modifier = Modifier.width(PersonCardWidth))
            }
        }
    }
}

/**
 * The circle that stands for a person; [ringed] draws the bone ring around it, a gap away. With a [photoUrl] the photo
 * lies over the initials, which stay as they are until it has loaded and when it cannot be.
 */
@Composable
fun Avatar(initials: String, size: Dp, ringed: Boolean, modifier: Modifier = Modifier, photoUrl: String? = null) {
    Box(
        modifier = modifier
            .size(size + RingGap * 2)
            .border(2.dp, if (ringed) ScaryColors.Candle else Color.Transparent, CircleShape)
            .padding(RingGap)
            .clip(CircleShape)
            .background(ScaryColors.Crypt)
            .border(1.dp, ScaryColors.Line, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = initials,
            style = ScaryType.Title.copy(fontSize = (size.value * 0.34f).sp, lineHeight = (size.value * 0.4f).sp, color = ScaryColors.BoneDim),
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { },
        )
        if (photoUrl != null) {
            AsyncImage(
                model = photoUrl,
                // The name beside it says who this is.
                contentDescription = null,
                contentScale = ContentScale.Crop,
                // TMDB's portraits are taller than wide: the cut keeps the head, not the middle of the picture.
                alignment = PhotoAlignment,
                modifier = Modifier.matchParentSize().testTag(PERSON_CARD_PHOTO_TAG),
            )
        }
    }
}

private val PhotoAlignment = BiasAlignment(horizontalBias = 0f, verticalBias = -0.6f)

/**
 * One of a few ways to order a list: the chosen one is filled bone with a check mark, so the choice does not rest on
 * color alone, and says so to TalkBack.
 */
@Composable
fun SortChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = if (scaryLayout.tv) 0.dp else TOUCH_TARGET)
            .testTag(PEOPLE_SORT_TAG)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            },
        shape = RoundedCornerShape(4.dp),
        focusedScale = 1.04f,
        containerColor = if (selected) ScaryColors.Bone else Color.Transparent,
        borderColor = if (selected) Color.Transparent else ScaryColors.Line,
    ) { focused ->
        Row(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) CheckIcon(ScaryColors.Void)
            BasicText(
                text = label,
                style = ScaryType.Label.copy(
                    color = when {
                        selected -> ScaryColors.Void
                        focused -> ScaryColors.Bone
                        else -> ScaryColors.BoneDim
                    },
                ),
                maxLines = 1,
            )
        }
    }
}
