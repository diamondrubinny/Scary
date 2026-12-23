<!--
SPDX-License-Identifier: Apache-2.0
Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
-->
# Noir 2: the upgrade round of 0.8.0 (23.12.2026)

**The request:** "תבצע שדרוג ושכלול. כולל עיצוב מחדש בפיג׳מה", then "מאושר, להתחיל בקוד" for the screens drawn in
Figma (the page "Noir 2 - Redesign" of "SCARY TV - People and Catalog screens").

**Not verified:** nothing here was built or run where it was written (no Android SDK and no access to Maven there).
The build, the unit tests, lint and the emulator tests run in CI. Nothing was seen on a real TV or a phone.

Noir 2 keeps Noir (docs/QUALITY_AND_DESIGN_PLAN.md): black, bone, one red, the focus as an outline. It adds one thing,
a panel one step off the black, and uses it to group what belongs together.

## 1. What changed
| Where | What |
|---|---|
| Colours (`ui/theme/Theme.kt`) | `Surface` (#161616), `SurfaceHigh` (#222222) and `Scrim` (black at 72%). Bone on `Surface` is 14.4:1 and ash is 6.9:1; on `SurfaceHigh` 12.6:1 and 6:1. |
| Top bar (`ui/components/Chrome.kt`) | One line. Beside the logo, the places as words: Films, Series, People, Browse, My list, the viewer's own files, and "More". At the far end, the tools as round buttons that show their name under them while the remote is on them, and say it to a screen reader: Search, Ask SCARY, who is watching (the viewer's first letter), Settings. Then the sleep timer and the clock. |
| "More" | OK on it opens a second line with Surprise, the Bucket list and Brother night, and the focus goes to the first of them. The line closes when the remote leaves the bar, or on a second press. |
| The donation code | No longer on the bar. It is where it already was in full: Settings, About. |
| Browse (`ui/browse/BrowseScreen.kt`, `core` `CatalogBrowse`) | A new screen: every title SCARY holds, as a grid. Filters in a column beside it (films or series, years, least IMDb rating, longest length, fear, not watched yet), each a label with its value at the far end; the kinds of horror as a line of chips, three orders (best rated, newest, A to Z), how many titles fit, and a line that names the film under the remote. On a phone the filters are a line that scrolls sideways. At most 300 cards are laid out; the count says so when more fit. |
| My list | A place of its own on the bar: the films the viewer kept, on the Browse grid with the same filters and orders. An empty list says how a film gets into it. The home screen's "My list" row is unchanged. |
| Moving between places | People, Browse and My list replace one another: Back from any of them is the screen the viewer was on before, not a walk through each. |
| Home screen | The hero shows a synopsis only when there is one in the viewer's language. A film's short facts (years, director, length, rating) stand on small panels, here and on the film's page. |
| Settings (`ui/settings/SettingsScreen.kt`) | On a TV the sections are a pane beside the list, always in sight; the section the remote is in carries a red mark and is "selected" for a screen reader. A phone keeps the line of jump buttons. |
| Search | The text field stands on the new panel colour. |

## 2. Decisions
- **Inside the structure that was there.** The redesign was drawn from screenshots. Reading the code afterwards showed
  that several things in the drawings already existed: the hero already shows the film under the remote, Search
  already narrows by kind, years, fear and "not watched yet", the film's page already has three weights of button and
  cast cards, and Settings already had jump buttons. Those were kept, not rebuilt.
- **Browse filters by OK, as Search does.** Each filter moves to its next value and back to "any". No dialogs and no
  typing: a remote has four arrows and one button.
- **Nothing is asked online to browse.** Browse works from the films already on the TV, off the main thread. What the
  viewer picks goes nowhere and is not stored: it is kept only while SCARY runs.
- **Family night and "Not for me" hold.** Browse gets the list the home screen shows (family night's own films) without
  the films the viewer turned away, and a locked film is drawn locked.
- **The synopsis rule is the hero's only.** The film's page still shows whatever text there is, in any language: a
  page with no words about the film would be worse than English words in a Hebrew page.
- **The donation code leaves the bar.** It hid whenever the rows had the focus, and it is why the bar was two lines
  tall. It is one press deeper now. This is the owner's to reverse: `DonateMini` is still in `ui/components/Support.kt`.
- **The "My files" word stays a word**, one press from home, as asked for in 0.6.2. Its screens were not touched.
- **The order of the home rows was left alone**, and so was the width of a poster: both change how much of a row fits
  under the hero, which only a real TV can show.

## 3. Where the code differs from the drawings
| Drawing | Code | Why |
|---|---|---|
| R1: no "My files" word on the bar | The word stays | The owner asked for it one press from home (0.6.2). |
| R1: the apps as a strip of name tiles under the hero, the films as wide cards | The apps row and the poster cards are as they were | Both change how much of a row fits under the hero, which only a real TV can show. |
| R1: Settings as a "sliders" picture | The gear, as before | It is the picture the viewers know. |
| R3: the film's page | Only the facts line changed | Its buttons and cast were already as drawn. |
| R4: the kind of horror, the country and the film's language as filters in the column | The kind of horror is a line of chips above the films; no country and no language filter | Twenty kinds are too many to step through with OK. Country and language need the catalog to say them for every title, which it does not yet. |
| R4: "the filter is kept on this TV" | Kept while SCARY runs, not after | Storing it is a new stored value; it was left for a later step, and the screen does not claim it. |
| R4: a line that lists the filters that are set | The filters that are set are lit in their column | One place says it. |
| R5: Search with recent searches | Not built | SCARY stores no search history, and starting to store one is a privacy decision of its own. |
| R6: Settings as two panes where the second shows one section | The list is still one list; the pane beside it jumps and marks | Every row stays reachable by going down, as before, and the tests of the rows hold. |
| R7: the phone's home | The bar's new form only | The phone's rows and hero were not redrawn in code. |

## 4. Privacy, security, accessibility
- No new permission, no new network call, no new library, nothing new stored.
- Every new control has a name for a screen reader; the chosen order and kind of horror are radio buttons that say
  "selected"; the count of titles is announced when it changes; nothing is said by colour alone (the chosen chip has a
  check mark, the current section a bar).
- On a phone every new control is at least 48dp tall.
- New words are in the five languages. Arabic and Russian plural forms were written by rule, not checked by a speaker.

## 5. Read before the first build
A second reader went over the whole change before CI saw it and found one line that would not compile (a leftover in
an emulator test), an order line that did not fit beside the title outside Hebrew, a grid that would lose its place on
the way back from a film, and places that could be pushed off the bar at a large text size. All were fixed. Known and
left: on People, Browse and My list, "More" holds Surprise only; "More" does not say "open" or "closed" to a screen
reader.

## 6. Tests
- `core`: `CatalogBrowseTest` (eight cases: each filter, the three orders, the limit, stepping through values).
- Emulator: `browseNarrowsTheCatalogAndClearsAgain` and `myListIsAPlaceOnTheTopBar` (TV), `browseFitsWithItsFiltersInALine` (phone); the home test
  opens "More" to find Surprise; the bucket list test opens "More" first; the rows test now says the donation code is
  not on the home screen.

## 7. To look at on a real TV
1. The bar in Hebrew, Russian and Portuguese at 130% text: the places and the tools must wrap to a second line, never
   off the screen. In Russian the tools are expected on a second line even at 100%.
2. "More": OK opens the line and the focus lands on Surprise; Down from it reaches the hero.
3. Browse with the full catalog (about 10,000 titles): a filter answers within a moment, and Back from a film returns
   to its card.
4. Settings: Left (Right in Hebrew) reaches the sections pane from any row, and the mark follows the remote.
5. The hero for a film with no Hebrew synopsis: its facts line sits right above the buttons.
