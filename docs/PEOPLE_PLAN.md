<!--
SPDX-License-Identifier: Apache-2.0
Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
-->
# People: the catalog by its directors and actors (20.12.2026)

**The request:** "תוסיף קטלוג לפי שחקנים ובמאים", then "מאשר כל השלבים" for the plan, and "מאושר, להתחיל בקוד" for the
nine screens drawn in Figma ("SCARY TV - People and Catalog screens").

**Not verified:** nothing here was built or run where it was written (no Android SDK and no access to Maven there).
The build and the unit tests run in CI on the pull request; the screens were not seen on a TV or a phone, and the
people index itself is first built for real by the daily "Film feed" job after the catalog's second generation
(docs/CATALOG_V2_PLAN.md) is merged.

## 1. Where the people come from
The people index (`people-v1.json.gz`, read by `core` `People`) comes with the film catalog: names in the app's
languages and the ids of the catalog's films each person directed or acted in, from Wikidata. Since 1 Jan 2027 the directors and top-billed cast Cinemeta lists are added where Wikidata left them out (docs/PEOPLE_CREDITS_PLAN.md). No photos, no dates, no
biographies. Nothing is asked online to show any screen below; they work with online data off, from the index already
on the TV.

`core` `PeopleBrowse` turns the index into what a screen shows, always cut to the films this viewer may see: on family
night, and for films marked "Not for me", a film counts for nobody, and a person with no film left is not listed.

## 2. What was added
| Where | What |
|---|---|
| Top bar | The word "People", between the bucket list and Search. |
| `ui/people/PeopleScreen` | Two tabs (directors, actors), two orders (most films, A to Z), a search by name from the second letter, and a grid of cards. A TV with no index yet says so and offers "Update the catalog now". |
| `ui/people/PersonPageScreen` | A person's page: the films they directed and the ones they acted in, newest first or best rated first, how many the viewer has watched. With the viewer's TMDB key, "More from TMDB" opens the older by-name screen with their films beyond the catalog. |
| Home screen | Two rows, "Masters of horror" (directors) and "Familiar faces" (actors): the twenty with the most films, after the second and the fifth row of films. Each has a switch in Settings, Home screen rows. Films tab only. |
| A film's page | A name in the cast opens that person's page when the index knows them by that name; otherwise the by-name screen as before. Films whose own cast list names the person are on their page too, so the film the viewer came from is always there. |
| Search | People whose name holds the words typed, in a line above the films. |
| Settings, Films and accounts | "Film catalog": the day the catalog was built, how many titles and people it holds, and OK asks for the newest one now. |

## 3. Decisions
- **A card is a circle with initials.** The index holds no photos, and SCARY asks nobody for one. The focus is a ring
  around the circle, as drawn.
- **Words without a gender.** The index does not say who is a woman or a man, and a name does not either. Where a
  language would need one ("director", "actor" in Hebrew, Arabic, Portuguese or Russian), the screens say "directing"
  and "acting" instead.
- **A film is found by its IMDb number too.** The index names films by their catalog id; the hand-picked library holds
  some of the same films under ids of its own. `HomeViewModel.filmFinder` looks for both.
- **The person's screen keeps its test tag** (`PERSON_SCREEN_TAG`), whichever of the two screens opens: it is the
  person's screen to a viewer and to the tests.
- **A row needs six people.** A row of two or three names would say more about the index than about horror.

## 4. Not done here
- The director's name on a film's page is not a button yet; "More from this director" is still the way from there.
- The top bar on the people screens has no films and series tabs: Back returns to the home screen.
- Photos, and people from outside the catalog, stay with the viewer's own TMDB key (docs/TMDB_PEOPLE_STUDIOS_PLAN.md).

## 5. Tests
- `core` `PeopleBrowseTest`: lists by role, what a viewer may see, both orders, the search, a person's page, a name
  from a film's page, initials.
- `ScaryUiTest.peopleOpensFromTheTopBar`: the word opens the screen, and Back returns. It runs on the emulator after
  a merge, with the other UI tests.

## 6. To check on a real TV before a release
1. "People" on the top bar, the two tabs, both orders, a name typed with the remote.
2. A person's page: both rows, both orders, Back from a film lands on its card.
3. The two rows on the home screen, and their switches in Settings.
4. Hebrew and English, and one phone in portrait.
5. Settings, "Film catalog": the line under it, and "Update now" with the network on and off.
