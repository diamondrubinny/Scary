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

## Step D2 (written after step D1's build; not built or run yet)
| What | Where | Why |
|---|---|---|
| A setting that is on or off is a switch to a screen reader, with its state apart from its name ("Sounds, On, switch") | `ui/settings/SettingsScreen.kt`: `SettingRow(checked = …)` on 13 rows; the home rows (`HomeRowsScreen.kt`) and the VPN kill switch (`VpnDialog.kt`) | The row was a button named "Sounds: On", so the state was part of the name and nothing said it can be switched. Rows with more than two values (fog and grain, the parental lock) and the phone remote, which opens its own screen, stay buttons. |
| A screen reader can move along the film from the progress bar, about half a minute a step | `ui/player/PlayerScreen.kt`: `setProgress` and `seekSteps` on the seek bar | The bar was read out ("1:12:40 of 2:05:00") but could only be moved with the arrow keys, which a screen reader takes for itself. |
| The PIN pad, the profile dialog and an app's options scroll when they are taller than the screen | `ui/pin/PinDialog.kt`, `ui/profiles/ProfilesScreen.kt`, `ui/apps/AllAppsScreen.kt`: `verticalScroll` | On a phone on its side the lower keys were cut off with no way to reach them. The other dialogs already scrolled. |

Tests changed with it (`ScaryUiTest.kt`): three tests read a switch's state with `isOn()` / `isOff()` where they read
the words "On" / "Off" inside the row's name before.

Already in place, so not changed: the seek bar and its times are drawn left to right in every language.

## Step D3 (the owner's choice: the plural; not built or run yet)
The Hebrew texts speak to the viewers in the plural everywhere ("מה בא לכם הלילה?", "כי אהבתם את …", "צפיתם",
"השנה שלכם בפחד"). 23 texts in `values-iw/strings.xml` were still in the singular, some of them in the same
sentence as a plural verb; the same names are brought in line in `docs/PRIVACY.md`.

Left as they are: what the viewer says to SCARY ("הפתע אותי", "הדבר הכי מפחיד שיש לך"), and the Real-Debrid texts
(`rd_*`, `settings_realdebrid`, `player_fresh_link`, `player_error_link`), which are not touched in this stage.

## Still open in stage D
1. Contrast of words over bright art (the hero, the bar): measure on a TV, then a scrim where it falls under 4.5:1.
2. Window insets on Android 15 phones (edge to edge): needs a look on a phone.
3. Performance: the backdrop is decoded at full 1080p although it is dimmed; every move of the remote redraws the
   root. Both need measuring on a real TV before and after.
4. Breaking up `HomeViewModel.kt` and `ScaryRoot.kt`, one part at a time.
5. `docs/ACCESSIBILITY.md` brought in line with the code (stage E).
