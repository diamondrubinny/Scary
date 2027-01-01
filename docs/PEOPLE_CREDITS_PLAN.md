<!--
SPDX-License-Identifier: Apache-2.0
Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
-->
# People: every horror film of an actor or director (1 Jan 2027)

**The request:** "יש בעיה לא מציג את כל סרטי האימה ששחקן או במאי מעורב בו. צריך לסדר את המאגר".

## What was measured (published index of 1 Jan 2027, 10,226 titles, 3,398 people)
- Only Wikidata feeds the people index (P57 director, P161 cast member). Wikidata's cast lists are often partial or empty for horror films.
- 300 films picked at random, compared with Cinemeta's cast (IMDb's top-billed three):
  - of the top-billed actors the index knows, **14% were missing from that film** (Julian Sands in *The Piper*, Jeffrey Combs in *Brutal*, Brad Dourif in *Blood Shot*);
  - **716 of 902** top-billed names were not in the index at all.
- Only 3,646 titles have a director in the index, and 5,068 an actor.
- Directors were mostly right where known: 22 of 3,611 films missing from a known director.

## The fix
1. **`build_feed.py`** keeps each film's Cinemeta credits (all directors, the cast it lists) and, with `--credits FILE`, writes them beside the feed for the people builder. They are not in the feed or anything published.
2. **`build_people.py --credits FILE`**: each name is matched to its Wikidata person, and the film is added to that person's films when Wikidata left it out:
   - an exact English label of a human (P31 Q5) whose work (P106) fits the role: a name in a cast only someone who acts, a director's only someone who directs, writes or produces for the screen (in a trial a cast name matched a screenwriter of the same name; this rule leaves it out);
   - one such person only; a name two people share is matched only when one of them is already credited on another title of the catalog; otherwise it is left out;
   - what a name matched (or that it matched nobody) is kept in the people cache and asked again after 60 days.
3. Nothing changes for the app: the file keeps its format and its rules (Wikidata ids, the same limits), so TVs already out read it as before.

## Limits
- Cinemeta lists three actors a film, the top-billed. Further down the cast still comes from Wikidata alone.
- Series: Cinemeta gives no cast in the catalogs the feed reads for series, so series stay with Wikidata.
- A name matched to the wrong person of the same name is possible where Wikidata holds one such person and the real one is missing. The occupation rule makes it rare; `excludePeople` in `overrides.json` takes a person out.

## Privacy
Nothing new about a person: the same public facts (a name and the films). No new source: Cinemeta is already read by the feed, without a key.

## Tests
- `tools/catalog/test_catalog.py`: the matching (unique, shared names, a name with no person), the merge (no duplicates, the limits), the credits file.
- The people index's own `--check`, and the app's `PeopleTest` read it as before.

## Trial against live Wikidata (1 Jan 2027, the same 300 films)
- 1,198 names asked in 8 batches; 869 matched one person, 329 matched nobody (no Wikidata entry, or another spelling).
- 611 credits added that Wikidata's own lists did not have: about two a film.
- Checked by hand: Julian Sands, Jeffrey Combs, Brad Dourif, Jeff Fahey, Tiffany Shepis, Danny Trejo, Karen Black, Michael Biehn, Sean Young, Debbie Rochon, Lam Ching-ying, Wu Ma – all the right person; 30 random matches read by their Wikidata descriptions – actors and directors as expected.
