# Film series without a key (0.8.6)

A technical plan, not legal advice. Item N1 of the feature list: the series a film belongs to (Halloween, Saw,
Friday the 13th), with a page for each series and the order to watch it in. Until 0.8.5 a film's page showed "The whole
series" only with the viewer's own TMDB key, with online data on, and never on family night.

## What a viewer sees

- **"Film series"**, on the line "More" opens in the top bar: every series with at least two films this viewer may
  see, as cards (the first film's poster under a veil, the name, how many films, the years). Three orders: most films,
  newest, A to Z.
- **A series' page:** the name, how many films and their years, how many the viewer has watched, the films numbered in
  the order they came out, and one button that puts them all on the bucket list (the films behind the parental lock are
  left out, as on a film's page).
- **A film's page:** "The whole series" as before. With a key TMDB is asked first and its answer is shown as before.
  Where TMDB is not asked (no key, online data off, family night) or knows no series, the catalog's own index answers,
  and a button leads to the series' page.
- **A TV with no index yet** says so and offers to update the catalog now.

Not in this round: a row of series on the home screen, an order other than the order of release, television series,
and finding a series by name in Search.

## Where the data comes from

`tools/catalog/build_series.py`, in the daily catalog job, after the people index:

- **Source:** Wikidata (CC0), "part of the series" (P179) of each film of the catalog, asked by IMDb id in batches of
  120. What it said is kept between runs and asked again after about 30 days, a part of the films each day.
- **What is a series here:** 2 to 60 of the catalog's films. Of two series with exactly the same films the older
  Wikidata entry is kept. A series needs an English name; names in the other four languages are kept where Wikidata has
  one in that language's script.
- **Order:** the year, then the day of release where the catalog has one, then the catalog's own order.
- **A person can take a series out:** `excludeSeries` in `tools/catalog/overrides.json`, by Wikidata id. The run prints
  the thirty largest series so a wrong one is seen.
- **A shrinking index is refused** (a quarter fewer series than the one published before), and so is one with fewer
  than 20 series. The step is allowed to fail: the catalog and the people index are then published without it.

Published as `series-v1.json.gz`, named in `manifest.json` with its SHA-256 and sizes:

```json
{"version":1,"source":"Wikidata (CC0 1.0), https://www.wikidata.org","generated":"2026-12-26",
 "series":[{"id":"Q…","n":{"en":"Halloween","he":"ליל המסכות"},"f":["tt0077651","tt0082495"]}]}
```

## The app's side

- `FeedRepository` downloads the file only when the manifest names another hash than the TV has, and keeps it only
  when its bytes are the ones the manifest names. SCARY up to 0.8.5 ignores a file it does not know.
- core `FilmSeries` reads it as untrusted: a size limit, the version, ids and film numbers by pattern, names as one
  line of plain text, 2 to 60 films. A series that breaks a rule is dropped; a file that is off as a whole is refused.
- core `FilmSeriesBrowse` cuts every series to the films this viewer may see (family night, films marked "Not for me"):
  a series left with one film is not listed.
- Nothing is asked online to show these screens, and nothing about the viewer is sent anywhere.

## Privacy, security, accessibility

- No personal data: a series is a set of works, not a person. No new provider, no cookie, no key.
- The file is read only when its hash and size match the manifest; names are shown as text only.
- A card says its name, the number of films and the years to a screen reader; a film's card on a series' page says its
  number in the series before its name. The remote reaches everything; the focus returns to the card the viewer left.
- No claim of conformance with WCAG or IS 5568 is made, and Wikidata's licence is to be checked against its own
  documentation before relying on it.

## Checked, and not

- Checked here: the builder's rules and the publisher (offline tests in `tools/catalog/test_catalog.py`), and by
  reading: the reader's and the list's rules (`core` `FilmSeriesTest`), three screen tests and one test from the top bar.
- The first run (2026-12-26) found 120 series holding 522 films, 21 series with a Hebrew name.
- Not checked: nothing was seen on a real TV or in Hebrew on the emulator.

## After the first run (0.8.7)

- Three entries that are no series of films are in `excludeSeries`: a BBC list of films, an article about Batman films,
  and the films from Edgar Wallace's books.
- A name loses the brackets that only say what kind of entry it is ("(film series)", "(זיכיון)"), in every language;
  other brackets stay, since they may tell two series apart. The name of a list is no name. Both are applied when the
  file is written, so the names an earlier run kept are cleaned too.
- Films that a person would look for in a series are missing from it (the first Psycho, The Conjuring and its sequel),
  and some series are missing whole (Jaws, Hellraiser). No batch of films was lost in that run, so the reason lies in
  what Wikidata says about those films; every run prints it for the best known of them. Nothing is added to a series
  by guess.

## After the second run (0.8.8)

- The run of 2026-12-27 listed 118 series with 510 films, and told why films are missing: Wikidata names no series for
  502 look-alikes (Psycho, The Conjuring, Hellraiser), and for 8 one that was not listed. Jaws is one of those; by the
  builder's rules it has no English name, which is inferred and not seen.
- **A name for all languages** (`mul`) stands in for a missing English name, when it is written in Latin letters. A
  series with no English name is asked about again by every run.
- **The franchise of a film** (P8345) is asked for in a question of its own. A franchise is not a series: its films are
  taken only when it is a series the list has already (the same entry, or more than half of the films of each are the
  same, or it holds all the films of the only series of its name; and then only films that carry that name), or when
  half its films are in no series and a third of them, two at least, carry its name, which no series has. `excludeSeries` and the rule against lists hold for franchises too. A run prints what
  joined, what was listed and what was left out.
- Franchises that do not come cost nothing else: the series go out as before.
- **Not checked:** no run has asked Wikidata this yet, so what P8345 answers, how many films it completes and how clean
  that is are not known. The property's meaning is to be checked against Wikidata's own documentation.
