// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.people

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.diamondrubinny.scary.R
import io.github.diamondrubinny.scary.core.catalog.PeopleBrowse
import io.github.diamondrubinny.scary.ui.components.EmptyState
import io.github.diamondrubinny.scary.ui.components.NavWord
import io.github.diamondrubinny.scary.ui.components.ScaryButton
import io.github.diamondrubinny.scary.ui.components.ScaryTextField
import io.github.diamondrubinny.scary.ui.components.tryRequestFocus
import io.github.diamondrubinny.scary.ui.home.PeopleUi
import io.github.diamondrubinny.scary.ui.home.SidePadding
import io.github.diamondrubinny.scary.ui.theme.ScaryColors
import io.github.diamondrubinny.scary.ui.theme.ScaryType
import io.github.diamondrubinny.scary.ui.theme.mixedLanguage
import io.github.diamondrubinny.scary.ui.theme.scaryLayout

/** Test tags of the people screen. */
const val PEOPLE_SCREEN_TAG = "peopleScreen"
const val PEOPLE_STATUS_TAG = "peopleStatus"
const val PEOPLE_FIELD_TAG = "peopleField"
const val PEOPLE_UPDATE_TAG = "peopleUpdate"
fun peopleTabTag(role: PeopleBrowse.Role): String = "peopleTab:${role.name.lowercase()}"

/**
 * "People" (docs/PEOPLE_PLAN.md): the catalog's directors and actors, from the people index that comes with the film
 * catalog (names and film ids from Wikidata; nothing is asked online to show this screen). Two tabs, two orders, and a
 * search by name. OK on a card opens that person's page. [ui] is the view model's: this screen only says what it wants
 * through [onLoad], so the tab, the order and the words typed survive a visit to a person's page.
 */
@Composable
fun PeopleScreen(
    ui: PeopleUi,
    onLoad: (PeopleBrowse.Role, PeopleBrowse.Sort, String) -> Unit,
    onOpenPerson: (String) -> Unit,
    /** "Update the catalog now", offered when this TV has no people index yet. */
    onUpdateCatalog: () -> Unit,
    /** That update is under way. */
    updating: Boolean = false,
    gridState: LazyGridState = rememberLazyGridState(),
    /** The person opened from this screen, if any: coming back, the focus lands on their card. */
    returnTo: String? = null,
    /** The top bar, with "People" as the current place. */
    topBar: @Composable () -> Unit = {},
) {
    LaunchedEffect(Unit) { onLoad(ui.role, ui.sort, ui.query) }
    val firstFocus = remember { FocusRequester() }
    val returnFocus = remember { FocusRequester() }
    val tabFocus = remember { FocusRequester() }
    val updateFocus = remember { FocusRequester() }
    // Once there is something to stand on: the card the viewer came back from, else the first card, else the tab (or
    // the one button of a TV without a list). Only then: typing a name or changing the order moves no focus.
    LaunchedEffect(ui.loading, ui.missing) {
        if (ui.loading) return@LaunchedEffect
        withFrameNanos { }
        if (ui.missing) {
            updateFocus.tryRequestFocus()
        } else if (!(returnFocus.tryRequestFocus() || firstFocus.tryRequestFocus())) {
            tabFocus.tryRequestFocus()
        }
    }
    Column(Modifier.fillMaxSize().testTag(PEOPLE_SCREEN_TAG)) {
        topBar()
        Column(Modifier.padding(horizontal = SidePadding).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(stringResource(R.string.people_eyebrow), style = ScaryType.Eyebrow)
            BasicText(stringResource(R.string.people_title), style = ScaryType.Title, modifier = Modifier.semantics { heading() })
            BasicText(
                text = when {
                    ui.loading -> stringResource(R.string.people_loading)
                    ui.missing -> stringResource(R.string.people_source)
                    else -> pluralStringResource(R.plurals.people_note, ui.total, ui.total) + " " + stringResource(R.string.people_source)
                },
                style = ScaryType.Caption.mixedLanguage(),
                modifier = Modifier.testTag(PEOPLE_STATUS_TAG).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (ui.missing) {
            Missing(onUpdateCatalog, updating, updateFocus, Modifier.weight(1f))
        } else {
            Controls(ui, onLoad, tabFocus, onDone = { firstFocus.tryRequestFocus() })
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = PersonCardWidth),
                contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f),
                state = gridState,
            ) {
                if (!ui.loading && ui.entries.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                        EmptyState(
                            title = stringResource(R.string.people_empty_title),
                            body = stringResource(if (ui.query.isBlank()) R.string.people_empty_body else R.string.people_empty_query),
                        )
                    }
                }
                items(ui.entries, key = { it.id }) { entry ->
                    PersonCard(
                        entry = entry,
                        onClick = { onOpenPerson(entry.id) },
                        focusRequester = when {
                            entry.id == returnTo -> returnFocus
                            entry === ui.entries.first() -> firstFocus
                            else -> null
                        },
                    )
                }
            }
        }
    }
}

/** The tabs, the two orders and the search by name: in one line on a TV, in two on a phone. */
@Composable
private fun Controls(
    ui: PeopleUi,
    onLoad: (PeopleBrowse.Role, PeopleBrowse.Sort, String) -> Unit,
    tabFocus: FocusRequester,
    onDone: () -> Boolean,
) {
    val tabs: @Composable () -> Unit = {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            for (role in PeopleBrowse.Role.entries) {
                val chosen = role == ui.role
                val name = stringResource(if (role == PeopleBrowse.Role.DIRECTOR) R.string.people_tab_directors else R.string.people_tab_actors)
                NavWord(
                    text = name,
                    description = name,
                    onClick = { onLoad(role, ui.sort, ui.query) },
                    modifier = (if (chosen) Modifier.focusRequester(tabFocus) else Modifier)
                        .testTag(peopleTabTag(role))
                        .semantics {
                            this.role = Role.Tab
                            selected = chosen
                        },
                    current = chosen,
                )
            }
        }
    }
    val orders: @Composable () -> Unit = {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SortChip(stringResource(R.string.people_sort_films), ui.sort == PeopleBrowse.Sort.MOST_FILMS, { onLoad(ui.role, PeopleBrowse.Sort.MOST_FILMS, ui.query) })
            SortChip(stringResource(R.string.people_sort_name), ui.sort == PeopleBrowse.Sort.NAME, { onLoad(ui.role, PeopleBrowse.Sort.NAME, ui.query) })
        }
    }
    if (scaryLayout.narrow) {
        Column(Modifier.fillMaxWidth().padding(horizontal = SidePadding).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tabs()
            orders()
            NameField(ui, onLoad, onDone, Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SidePadding).padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            tabs()
            Spacer(Modifier.weight(1f))
            orders()
            NameField(ui, onLoad, onDone, Modifier.width(220.dp))
        }
    }
}

/** The search by name: what is typed narrows the tab on screen, from the second letter. */
@Composable
private fun NameField(
    ui: PeopleUi,
    onLoad: (PeopleBrowse.Role, PeopleBrowse.Sort, String) -> Unit,
    onDone: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val hint = stringResource(R.string.people_search_hint)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    Box(
        modifier = modifier
            .background(ScaryColors.Crypt, RoundedCornerShape(4.dp))
            .border(2.dp, if (focused) ScaryColors.Candle else ScaryColors.Line, RoundedCornerShape(4.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (ui.query.isEmpty()) BasicText(hint, style = ScaryType.Body.copy(color = ScaryColors.Ash), maxLines = 1)
        ScaryTextField(
            value = ui.query,
            onValueChange = { onLoad(ui.role, ui.sort, it) },
            textStyle = ScaryType.BodyStrong,
            cursorBrush = SolidColor(ScaryColors.Candle),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                // Straight to the people found; with nobody found, one step down.
                if (!onDone()) focusManager.moveFocus(FocusDirection.Down)
            }),
            interactionSource = interaction,
            modifier = Modifier.fillMaxWidth().testTag(PEOPLE_FIELD_TAG).semantics { contentDescription = hint },
        )
    }
}

/** A TV whose catalog came before the people index: says so, and offers to fetch the catalog now. */
@Composable
private fun Missing(onUpdateCatalog: () -> Unit, updating: Boolean, focus: FocusRequester, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = SidePadding),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(stringResource(R.string.people_missing_title), style = ScaryType.Title, modifier = Modifier.semantics { heading() })
        BasicText(
            stringResource(if (updating) R.string.catalog_status_updating else R.string.people_missing_body),
            style = ScaryType.Body.copy(color = ScaryColors.Ash),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        ScaryButton(
            text = stringResource(R.string.people_update_catalog),
            onClick = onUpdateCatalog,
            primary = true,
            focusRequester = focus,
            modifier = Modifier.testTag(PEOPLE_UPDATE_TAG),
        )
    }
}
