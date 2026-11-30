// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary

import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.diamondrubinny.scary.core.model.Genre
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.model.Movie
import io.github.diamondrubinny.scary.ui.home.HERO_FIND_SOURCES_TAG
import io.github.diamondrubinny.scary.ui.home.HomeActions
import io.github.diamondrubinny.scary.ui.home.HomeScreen
import io.github.diamondrubinny.scary.ui.home.HomeUiState
import io.github.diamondrubinny.scary.ui.theme.ScaryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The hero's main button (the owner's choice, 30 Nov 2026): "Find sources" for its film when an account is signed in,
 * "Watch" otherwise. The home screen is drawn on its own, so no real account is needed.
 */
@RunWith(AndroidJUnit4::class)
class HeroFindSourcesTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int) = rule.activity.getString(id)

    @Test
    fun theHeroOffersFindSourcesInPlaceOfWatchWhenAnAccountIsSignedIn() {
        val film = Movie(id = "cm_tt1179904", imdbId = "tt1179904", title = "Paranormal Activity", year = 2007, genre = Genre.HORROR)
        val sources = mutableListOf<String>()
        val watched = mutableListOf<String>()
        val actions = HomeActions(
            onCardFocused = { _, _ -> },
            onOpenDetails = {},
            onWatch = { watched += it.id },
            onTrailer = {},
            onFindSources = { sources += it.id },
            onTile = {},
            onToggleEffects = {},
            onOpenSettings = {},
            onOpenSearch = {},
            onToggleMyList = {},
            onSurprise = {},
            onMood = {},
            onDecade = {},
        )
        val signedIn = mutableStateOf(true)
        rule.runOnUiThread { rule.activity.setContent {
            ScaryTheme {
                HomeScreen(
                    state = HomeUiState(loading = false, hero = film),
                    language = Language.EN,
                    listState = LazyListState(),
                    rowStates = { LazyListState() },
                    restoreKey = null,
                    resets = 0,
                    actions = actions,
                    findSources = signedIn.value,
                )
            }
        } }
        val find = hasTestTag(HERO_FIND_SOURCES_TAG) and hasText(text(R.string.rd_sources_find))
        rule.waitUntil(TIMEOUT_MS) { rule.onAllNodes(find).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("No watch button beside it", rule.onAllNodes(hasText(text(R.string.action_watch_app))).fetchSemanticsNodes().isEmpty())
        rule.onNode(find).performClick()
        assertEquals(listOf(film.id), sources)

        // Signed out: nothing to find sources for, and "Watch" is back.
        rule.runOnUiThread { signedIn.value = false }
        rule.waitUntil(TIMEOUT_MS) { rule.onAllNodes(hasText(text(R.string.action_watch_app))).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(rule.onAllNodes(hasTestTag(HERO_FIND_SOURCES_TAG)).fetchSemanticsNodes().isEmpty())
        rule.onNode(hasText(text(R.string.action_watch_app))).performClick()
        assertEquals(listOf(film.id), watched)
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
