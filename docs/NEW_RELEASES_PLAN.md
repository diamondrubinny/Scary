# New releases, in cinemas now, and CAM in search

Status: approved 5 Dec 2026 ("מאשר הכל"); built – see the last section.

## What was asked

1. Sync new films and series automatically, including what is in cinemas now.
2. Show CAM releases (cinema recordings) in source search.

## What exists today (checked in the code, 5 Dec 2026)

| Area | Today |
|---|---|
| Film feed | `film-feed.yml` rebuilds `feed.json` **once a week** (Thursday 02:41 UTC) from Wikidata and Cinemeta, without keys. |
| App | `FeedRepository` downloads the feed **at most once a day** and uses it at the next home refresh. |
| "New nightmares" row | Horror out in the last 12 months, newest first; Wikidata's release dates (cinemas after a festival count). |
| Series | Cinemeta's popular horror / dark series rows; a series still running is marked `on`. No "new series" row. |
| CAM | `Releases` recognises CAM/TS/TC/SCR. They **are listed**, but scored -400 (always at the bottom), and "Suggest the best" never picks one. There is no filter to show them alone. |

So the gap is: the feed changes once a week, there is no "in cinemas now" or "new series" row, and CAM releases are hard to find.

## Plan

### Stage 1: daily feed (sync)
- `film-feed.yml`: cron from weekly to **every day** (a jittered minute). The app already downloads once a day, so new films reach the TV within about a day without an update.
- The safety checks stay as they are: nothing is published unless the feed passes the rules and did not shrink. A failed day leaves the previous feed.
- Cost: about 20–40 minutes of a free GitHub runner a day; public sources only. Wikidata and Cinemeta load is light (one build a day).

### Stage 2: new rows in the feed
- **`in_cinemas` – "בקולנוע עכשיו"**: horror films and dark thrillers whose latest release date (Wikidata, day precision) is in the **last 60 days**, never a future date, newest first.
  - Limit: Wikidata does not say whether a film is still in cinemas or already streaming; 60 days is an approximation. Some films come late to Wikidata.
- **`coming_soon` – "בקרוב"**: release date in the next 45 days (the app already shows a film not out yet as "coming", with "Remind me").
- **`series_new` – "סדרות חדשות"**: series from the existing Cinemeta series catalogs whose first year is this year or last, or that are still running and had a season this year (when Cinemeta says).
- App: the row ids get names in 5 languages (he, en, ar, pt, ru), and the rows join the home-row choices like the others (on by default: in cinemas and new series).
- Tests: Python checks of the row rules (dates, no future in `in_cinemas`), the feed's `--check`, and a device test that the new rows show with their names.

### Stage 3: CAM in source search
- New filter chip **"CAM"** next to 4K/1080p/720p/SD: shows only cinema recordings.
- Each CAM release is labelled in words: **"הקלטה מהקולנוע · איכות נמוכה"** (also for screen readers), not only by colour.
- For a film in the `in_cinemas` row, when **nothing but CAM** was found, "Suggest the best" offers the best CAM release with that label, instead of saying nothing was found. When a better release exists, CAM is never chosen automatically (as today).
- No change in what is searched: SCARY does not filter CAM out of the viewer's indexer or add-on. If an add-on was set up to exclude CAM (for example a quality filter in its own settings), that is the add-on's setting, and the screen says so when no CAM came back.
- Tests: `Releases` unit tests (filter, best with CAM only, the label) and a device test of the chip.

## Security, privacy and accessibility
- No new key or secret: Wikidata and Cinemeta are public. Nothing about the viewer is sent anywhere new; the app still makes one plain GET of the feed a day.
- `docs/PRIVACY.md` does not change: the data flow stays the same.
- The new rows and chip are reachable by remote and phone touch, with names in words and focus shown, like the existing ones.

## Legal note
SCARY ships no content: releases come from the viewer's own indexer and add-ons. A CAM recording of a film still in cinemas is in most countries an unauthorised copy, and downloading it may be infringement. Making it easier to find is a product decision with legal risk – **דורש בדיקה משפטית**. The label says what it is; the choice is the viewer's.

## Order and publishing
Stage 1 → 2 → 3, each with local checks and green CI on the branch, then one PR, squash-merged to main when main is not building.

## What was built (5 Dec 2026)

- **Daily feed:** `film-feed.yml` runs every day at 02:41 UTC; texts that said "each week" now say "each day".
- **`in_cinemas` – "חדש בקולנוע" / "New in cinemas":** first row of the home screen; horror released in the last 60 days (29 films on 5 Dec 2026), newest first, never turned by the daily rotation.
- **New series:** the row already existed (`series_fresh`, "סדרות אימה חדשות": series of the last two years). It now opens the series tab instead of standing near its end.
- **`coming_soon` was not built:** Wikidata, the only keyless source with release days, lists 2 horror films for the next 90 days, below the 12 a row needs. A film not out yet still shows as "coming" with "Remind me", and "Now out" picks it up when its day comes.
- **CAM:** a "Cinema recordings (CAM)" filter; each recording says "Recorded in a cinema · low quality" in words; the confirmation explains it. "Suggest the best" offers a recording when recordings are **all** that was found, for any film (not only one in `in_cinemas`: when nothing else exists the film is in cinemas anyway); it is never chosen over anything else, and nothing is added before the viewer says yes. With the filter on and no recording found, the screen says the source may leave CAM out in its own settings.
- **Tests:** `TorznabTest` (filter, suggestion only when nothing else), `RdSourcesTest` (the chip, the words, the suggestion, the empty case), `FilmFeedTest` against the rebuilt bundled feed.

## Later (1 Jan 2027)
- "New in cinemas" held 11 films in 60 days over the new year, under the 12 a row needs, and was left out. In a quiet season its window now widens to 90 days (32 films that day) before the row is left out.
