// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import io.github.diamondrubinny.scary.stability.HealthLog

/**
 * Moves focus here and says whether it worked. `requestFocus()` no longer throws when its target is not on screen
 * (Compose UI 1.12): it logs and returns, so `runCatching { requestFocus() }.isSuccess` was always true and fallbacks
 * never ran. This asks the overload that reports the result.
 */
fun FocusRequester.tryRequestFocus(): Boolean = runCatching { requestFocus(FocusDirection.Enter) }.getOrDefault(false)

/**
 * Left and Right stay in this line of cards, chips or buttons; Up and Down leave it as before.
 *
 * A line has an end. With nothing left in the line on the side the remote asks for, the search for the next thing to
 * focus goes on over the whole screen and takes whatever lies further that way: a card of another row that reaches
 * further (after a short row such as My list or the apps, or beside a row scrolled along), or a button of the top bar.
 * To the viewer the focus jumped to another row while moving along one (seen on a TV, 25 Dec 2026). Here such a move
 * is called off, so a press at the end of a line does nothing, as rows do on a TV. Only the remote's own Left and
 * Right: a focus asked for by the screen itself (back from a film's page, after a refresh) arrives with another
 * direction and is let through. Each move called off is counted for Diagnostics: why the focus jumped was read from
 * the code, not seen happening, and the count on a TV says whether this was it.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.sidewaysFocusStaysInside(): Modifier = this
    .focusProperties {
        onExit = {
            if (requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right) {
                cancelFocusChange()
                HealthLog.countFocus(HealthLog.FOCUS_ROW_END)
            }
        }
    }
    .focusGroup()
