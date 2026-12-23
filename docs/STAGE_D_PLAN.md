<!--
SPDX-License-Identifier: Apache-2.0
Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
-->
# Stage D: accessibility, right-to-left, performance (from 23.12.2026)

**The request:** stage D of the plan approved on 19.12.2026 ("מאשר כל השלבים"): accessibility, RTL, performance and
breaking up the largest files. It is done in small steps, each one a change that the existing tests still cover.

**Not verified:** nothing here was built or run where it was written. The target is WCAG 2.1 AA and Israeli Standard
5568; this document does not claim that SCARY meets either. That takes a check by an accessibility consultant.

## Step D1 (this change)
| What | Where | Why |
|---|---|---|
| Every focusable control says "button" to a screen reader | `ui/components/FocusSurface.kt`: `role`, a button by default | No control announced a role: TalkBack read a name and nothing about what it is. Tabs and radio buttons keep their own role. |
| A film's or a person's name inside a Hebrew or Arabic sentence keeps its own direction | `values-iw/strings.xml`, `values-ar/strings.xml`: the name's place in 29 sentences is wrapped in Unicode isolates (U+2068, U+2069) | "28 Days Later" inside "כי אהבת את …" was drawn "Days Later 28", and "Scream!" as "!Scream". |
| The player's controls stay longer for a viewer who asked the system for more time | `ui/player/PlayerScreen.kt`: `controlsTimeoutMs` | The controls hid after a fixed five seconds whatever "Time to take action" was set to (Android 10 and up). Never shorter than five seconds. |

Not touched in this step: the Real-Debrid and sources strings and screens.

## Still open in stage D
1. Settings toggles as switches (role and state), not "label: value" text.
2. The seek bar: an adjust action for a screen reader; forced left-to-right for times and the skip mark.
3. Contrast of words over bright art (the hero, the bar): measure on a TV, then a scrim where it falls under 4.5:1.
4. Dialogs that do not scroll (the PIN pad on a phone on its side); window insets on Android 15 phones.
5. Hebrew wording: one form of address (plural or singular) for about 90 sentences. **The owner's choice.**
6. Performance: the backdrop is decoded at full 1080p although it is dimmed; every move of the remote redraws the
   root. Both need measuring on a real TV before and after.
7. Breaking up `HomeViewModel.kt` and `ScaryRoot.kt`, one part at a time.
8. `docs/ACCESSIBILITY.md` brought in line with the code (stage E).
