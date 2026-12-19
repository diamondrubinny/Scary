<!--
SPDX-License-Identifier: Apache-2.0
Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
-->
# Stability 0.6.3: the player after Home, a film that stops with the screen, and where builds are published (19.12.2026)

**The request:** a review of the whole repository and the released APK, then "מאשר כל השלבים" for the plan that came
out of it. This is its first stage: the faults that were confirmed by reading the code, each with a small fix. No
feature is added.

**Not verified:** nothing here was built or run where it was written (no Android SDK and no access to Maven there).
The build and the tests run in CI on the pull request; nothing was tried on a real TV.

## 1. No film opened after Home was pressed during a film
**Cause:** Home, a profile switch, the lock closing and a search from the phone replaced the screens but left the
player's session behind. `play()` put the player on screen only when there was no session, so every later film set a
session and showed nothing, until SCARY was started again. The ambient sound stayed off too.

**Fix:** one `resetStack()` for those places, which ends the session with its screen, and one `showPlayer()` that
always leaves the player's screen on top (`HomeViewModel`). Test: `PlayerTest.homeDuringAFilmEndsItAndTheNextFilmOpens`.

## 2. The film went on playing with nobody watching
**Cause:** the player was built without audio focus and nothing stopped it when the activity stopped (Home on a TV
whose home screen is another app, another input, standby).

**Fix:** the player asks for audio focus (Media3 handles it), and on `ON_STOP` the spot is saved and the film pauses
(`PlayerScreen`). It stays paused when the viewer comes back.

## 3. The spot was lost on closing, or written to the next episode
**Cause:** the save looked the file up in the session on screen. By the time a closing player reported, the session
was gone (Back) or was the next episode's.

**Fix:** each player reports with its own file's key (`ScaryRoot`, `HomeViewModel.onPlayerProgress`).

## 4. Search scanned the whole library on the main thread at every recomposition
**Cause:** the first value handed to `produceState` was computed as a plain argument: each letter and each move of the
focus searched 10,000 films again, beside the background search written for that.

**Fix:** the first answer is remembered (`SearchScreen`).

## 5. A library download that failed waited a day
**Cause:** the time of the try was saved before the download. A TV that starts before its Wi-Fi lost the day.

**Fix:** the day counts from a file that was served; a failed download is tried again after a minute, two, up to half
an hour, by the same `RefreshPolicy` as the other sources (`FeedRepository`).

## 6. Settings
- A settings file that cannot be read is replaced by an empty one, and a write that fails is logged instead of ending
  SCARY: every start writes, so a full disk meant a home screen that could not start (`SettingsRepository`).
- An action behind the parental lock that arrives before the settings are read now waits for them; it used to run as
  if there were no lock (`HomeViewModel.guard`).

## 7. The phone remote
The server listens on the home network's address alone, the one in the QR code, not on every address the TV has
(`PhoneRemoteServer`). The UI tests reach it there, and check that the loopback address is closed.

## 8. Where builds are published
- `publish` runs from `main` only. A push to a work branch (`claude/**`) used to replace the public download
  (`latest-build`, the `apk-builds` branch) with an unmerged build.
- `move-signing-key.yml` did its one job on 7 Nov 2026 and is removed.

## Left for the next rounds (found in the same review)
- The signing key: a copy may still be in the Actions cache, and CI restores it at every run. The step is kept until
  the owner has an offline copy of the key; then the cache entries and the step go.
- The parental lock: the wait after wrong PINs follows the TV's clock; the system-settings tiles are not behind the PIN.
- The phone remote: its page is served over plain HTTP, sensitive commands need no confirmation on the TV, and a
  pairing has no time limit.
- The player: errors that pass (an HDMI change) end as "cannot play", two tracks that look the same share a key, the
  buffer's floor on small heaps, the PIN window that closes Settings under a film.
