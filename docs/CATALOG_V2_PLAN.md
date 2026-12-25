<!--
SPDX-License-Identifier: Apache-2.0
Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
-->
# The catalog's second generation, and people (19.12.2026)

**Status:** the builder's side is written and checked without a network (`tools/catalog/test_catalog.py`). It has
**not** been run against Wikidata yet: the first real run is the daily "Film feed" job after this is merged. The app
does not read the new files yet (the next step, below).

**The request:** "re develop ... auto movie catalog puller", then "תוסיף קטלוג לפי שחקנים ובמאים", and "מאשר כל
השלבים" for the plan that followed.

## 1. Why a second generation
`feed.json` (version 1) is read by every SCARY up to 0.6.x. Its reader (`core` `FilmFeed`) refuses the whole file over
40 rows, 12,000 films or 3,000,000 characters, drops a film dated after the current year, and knows nothing of people.
On 19 Dec 2026 the feed stands at **40 rows of 40** and 10,194 films of 12,000. One more row and every installed TV
keeps its old library for good. So version 1 cannot grow, and must not change.

## 2. What is published (release `film-feed`)
| File | For | What |
|---|---|---|
| `feed.json` | SCARY up to 0.6.x | As today, built and checked as today. Nothing here touches it. |
| `manifest.json` | newer versions | For each file below: SHA-256, size, unpacked size and counts; the day they were built. About 400 bytes. |
| `catalog-v2.json.gz` | newer versions | The films and rows. Today the same content as `feed.json`, marked version 2; only this file may grow past version 1's limits. |
| `people-v1.json.gz` | newer versions | Directors and actors of the catalog's films. |
| `series-v1.json.gz` | 0.8.6 and newer | The film series the catalog's films belong to (docs/FILM_SERIES_PLAN.md). Older versions ignore it. |

The `.gz` files carry no timestamp, so the same content gives the same bytes and the same hash.

## 3. The people index (`tools/catalog/build_people.py`)
- **Source:** Wikidata (CC0), by each film's IMDb id: directors (P57) and cast members (P161) that are people (P31 human).
- **Who is in:** at least 3 films directed, or 4 acted in, among the catalog's films. Fewer makes a page with nothing to browse.
- **What is kept about a person:** Wikidata's id (two people of one name stay two), the name in SCARY's five languages
  where Wikidata has one in that language's script, and the catalog's films they directed and acted in. Since 0.8.5
  (docs/PEOPLE_PHOTOS_PLAN.md) also, where Wikidata is sure of them: the year of birth, the year of death, and the
  person's number at TMDB. Years only, never a day or a month, and none for a person under 18. No photo and no address
  of one: with the viewer's own TMDB key the TV asks TMDB for the photo itself. Public facts about public work.
- **Limits read as untrusted:** ids by pattern, names cleaned and capped at 80 characters, at most 60 people a film
  and role, 250 films a person, 8,000 people; every film named must be in the catalog.
- **Not known:** Wikidata keeps no order of credits. The index says who was in a film, not who starred in it.
- **Load on Wikidata:** films are asked in batches of 120, a second apart. What it said is kept between runs and asked
  again after about 30 days, a part of the films each day.
- **A shrinking index is refused** (more than 10% fewer people than the one published before), as the feed is.

## 4. The daily job (`film-feed.yml`)
The new steps run **after** `feed.json` is published and are allowed to fail: a fault in them leaves the TVs' feed as
it was published a minute before. The manifest is uploaded last, so it never names a file that is not there.

## 5. Security and privacy
| Threat | Control |
|---|---|
| A forged or broken file reaches the TV | Fixed address on GitHub, redirects to GitHub's own hosts only, the manifest's SHA-256 and size checked before use, a strict reader, the last good copy kept |
| A huge file, or a small file that unpacks to a huge one | A limit on the packed bytes while downloading and on the unpacked bytes while unpacking |
| A malicious Wikidata edit (an offensive "name", a person who was not in the film) | Names cleaned and checked by script, a minimum of films, the "shrank" check, and `excludePeople` in `overrides.json` to take a person out |
| The job gets more rights than it needs | No secret; it writes to the release only |

Nothing about the viewer is sent anywhere new: the TV makes plain GETs of fixed files, as for `feed.json`.
Signing the manifest (so a taken-over release could not serve a library of its own) is left for a later step.

## 6. Next: the app's side (not built yet)
1. `core`: `CatalogFiles` (the manifest's reader), `CatalogV2` (the catalog's reader, with its own higher limits) and
   `People` (the index's reader), each with tests on untrusted input.
2. `FeedRepository`: the manifest first, a file only when its hash changed, checked against the hash, unpacked under a
   limit; the packed `feed.json` stays as the first-start copy.
3. Settings: the catalog's day, how many films, "Update now".
4. The people screens, after their design is approved in Figma: a People screen (directors, actors), a person's page,
   people rows on the home screen, and names that open a person from a film's page and from search.

## App side, as built (not yet run on a TV)

- `data/FeedRepository.kt` asks for `manifest.json` first. With one: the people index is downloaded when its hash
  differs from the one kept, and the catalog only when the manifest's day is newer than the feed in use. Each file is
  read up to the size the manifest names, checked against its SHA-256 and unpacked up to its named size
  (`core/catalog/CatalogFiles.kt`). Without a manifest, or when a file does not match it, the first generation's
  `feed.json` is used as before, so a release that has no second generation yet changes nothing.
- The files kept on the TV: `catalog-v2.json` and `people-v1.json` in the app's private files, each written whole or
  not at all. At start the newest of the three feeds (second generation, first generation, packed) is used.
- `data/CatalogRepository.people()` gives the people index for the library in use; nothing on screen reads it yet.
  The screens for people wait for their designs.
- The requests are plain GETs of fixed addresses on GitHub, with no query, cookie or identifier: at most the
  manifest and two files a day, in place of one file.
- Taking a person out: add their Wikidata id to `excludePeople` in `tools/catalog/overrides.json`. The next daily
  build leaves them out, and every TV drops them with its next download. This is also the way to honour a person's
  request not to be listed.
- Not done yet: the catalog status and "update now" in settings (needs a design).

