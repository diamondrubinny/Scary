# People: photos and years (0.8.5)

A technical plan, not legal advice. Asked for on 25 Dec 2026: the people screens showed a name and a number of films,
and nothing else about a person. This adds a photo, and the year of birth and of death.

## What a viewer sees

- **Person card:** the photo in the circle (the initials stay under it and show when there is none), the name, a years
  line, the number of films.
- **Person page:** the same photo, larger, and the years line under the name.
- **The years line:** `1939–2015` for someone who died, `Born 1948` (in the viewer's language, with no verb that would
  need the person's gender) for a year of birth alone. No line when the index is not sure. In Hebrew and Arabic the
  line reads from the right, so the earlier year stands on the right, as those languages write a range.
- **A screen reader** hears the name, the years ("1939 to 2015") and the number of films as one. The photo is
  decoration: the name says who it is.

## Where each thing comes from

| What | Source | Where it is kept | Needs |
|---|---|---|---|
| Year of birth, year of death | Wikidata (CC0): P569, P570, the best-ranked statement, only when exact to the year | In the public people index (`people-v1.json.gz`), keys `b` and `x` | Nothing |
| The person's number at TMDB | Wikidata (CC0): P4985 | In the people index, key `t` | Nothing |
| The photo | TMDB, `GET /3/person/{id}`, read for `profile_path` and `adult` only; the picture from `image.tmdb.org` | The path on the TV (`tmdb_person_photos.json`), the picture in the image loader's cache | The viewer's own TMDB key |

No photo and no address of one is in the public index: that would be TMDB's data handed on by SCARY. The TV asks TMDB
itself, as it already does for a film's cast (docs/TMDB_PEOPLE_STUDIOS_PLAN.md). Without a key nothing is asked and
every person keeps their initials. Wikimedia Commons (Wikidata's P18) was the alternative: it needs no key, but every
picture has its own licence and its own credit to show; it was not chosen.

## Rules for the years (`build_people.py`, and again in `core/catalog/People.kt`)

- A year, never a day or a month.
- A year of birth only when Wikidata has exactly one, from 1800 on.
- No year of birth for a person who may be under 18: a child actor's age is theirs. A year does not say whether this
  year's birthday has passed, so the year a person turns 18 is still too early.
- A year of death only beside a year of birth, when Wikidata has exactly one and the life is 0 to 125 years.
- A death that is recorded without one usable year takes the year of birth with it. A year of birth alone would list
  the dead among the living. For the same reason a year of birth more than 110 years back is not shown alone:
  Wikidata does not know of every death.
- The TMDB number only when Wikidata has exactly one.
- The app applies the same rules to the file it downloads, so a wrong year costs a person the line, never the person
  or the whole index. Apps before 0.8.5 ignore the three new keys.

## Load

- **Wikidata:** one more question for every 200 people kept (about 17 for 3,400 people), then about a fourteenth of
  them a day (`FACTS_REFRESH_DAYS`, a question or two), so a death Wikidata records reaches the index one to three
  weeks later; until then the card still shows the year of birth alone. A batch Wikidata does not answer for is
  passed over: the index goes out without those people's years and they are asked again by the next run. The years
  never stop the index.
- **TMDB:** one request for each person whose card comes on screen, four at a time. The answer (a path, or "no photo")
  is remembered for 30 days (7 days for "no photo"), 4,000 people at most. Removing the TMDB key removes the list.
  Like everything else from TMDB, photos are asked for and shown only with online data on, and never on family night.
- **Index size (estimated, not measured):** about a tenth larger.

## Security

- Every year and number is read as untrusted, twice (the builder and the app): whole numbers written as numbers, in
  range, or dropped.
- The photo's path is kept only in the shape TMDB's image host uses (`Tmdb.imageUrl`); no address from an answer is
  opened as it is. An answer about another person, or one that is not a person's details, is not used.
- Only the person's TMDB number and the viewer's key go to TMDB. Nothing about the viewer is in the request beyond
  what every request carries (the IP address).

## Privacy and licences: to be checked by a professional

- The public index now holds the year of birth and of death of named people, some of them living, from a public CC0
  source. **Needs legal review** (Israel's Privacy Protection Law and Amendment 13; GDPR where viewers are in the EU):
  the basis for it, the duty to inform, and requests to be removed (`excludePeople` in `tools/catalog/overrides.json`
  takes a person out by the next daily build).
- Photos of people shown from TMDB, and keeping TMDB's answers for 30 days: **to be checked against TMDB's official
  terms and API documentation**. The existing credit ("This product uses the TMDB API but is not endorsed or certified
  by TMDB.") is shown in Settings. No compliance is claimed.
- `GET /3/person/{person_id}` is the request TMDB's reference documents under "People, Details"
  (developer.themoviedb.org/reference/person-details, read 25 Dec 2026). That page does not list the answer's
  fields: `id`, `adult` and `profile_path` are read as a film's cast list gives them, and an answer without them
  simply shows no photo. The first real request is made on a TV. **The answer's fields are still to be checked.**

## Not checked here

- The Wikidata question has not been run: this workspace cannot reach Wikidata. Its first real run is the daily "Film
  feed" job after the merge. Until then no index has years or TMDB numbers, and the app shows what it showed before.
- How many of the people have a year and a TMDB number. The job's log says ("with a year of birth", "with a TMDB number").
- The screens on a real TV, in Hebrew, and with TalkBack.
