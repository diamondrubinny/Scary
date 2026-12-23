# SCARY 0.8.2: small fixes that need no TV in hand

What was still open in the first plan's review (sections 4.2 to 4.5) and could be done by reading the code. Nothing
here was built or run where it was written; the pull request's run is its first build.

| What | Where | Why |
|---|---|---|
| A stored secret is removed only when it can never be read again | `data/SecretStore.kt` | Any Keystore error, a passing one too, deleted the saved TMDB key, AI key or account token. Now only an invalidated key, or a ciphertext that is not this key's, removes it; a Keystore that does not answer, or finds no key just now, leaves it for the next read (for most of them that is the next time the app starts), and no longer throws out of `read` or `write`. Making the key is one at a time. The encryption is unchanged (AES-256-GCM, the key in the Android Keystore); nothing is logged but the kind of failure. |
| Two tracks the file describes alike have keys of their own | `core/player/TrackInfo.kt` (`twin`, `numbered`), `ui/player/PlayerScreen.kt`, `PlayerTracksTest` | Two English 5.1 tracks had one key, so choosing the second chose the first. The first keeps the key it had, so remembered choices still fit. |
| Ask SCARY: the turn in focus is outlined, and who spoke is said in words | `ui/ai/AskScreen.kt` | A focused bubble had no mark, and the speaker was told by side and colour alone. |
| Phones and tablets on Android 15 and up stay clear of the cutout and the navigation bar | `ui/ScaryRoot.kt` | The app targets a version that draws edge to edge, and nothing handled the insets. A TV is left as it was. **Not seen on a device:** CI's phone emulator runs Android 11, where this changes nothing. |
| The in-app accessibility statement says what 0.8.1 added, with this month's date | `accessibility_paragraphs` in five languages, `docs/ACCESSIBILITY.md` | It still described October's state. |
| The documents of stage E | `docs/ACCESSIBILITY.md`, `docs/RELEASE_CHECKLIST.md` | Brought in line with 0.8.1 and 0.8.2. |

## Not in this round
- Contrast over bright art, the backdrop's decode size and the root's redraws: they need measuring on a real TV.
- Breaking up `HomeViewModel.kt` and `ScaryRoot.kt`.
- The player's other findings (decoder errors that pass, the buffer floor, seeking while a key is held, subtitles in
  the system's style): changes of behaviour that have to be seen on a device.
- CI hardening and the website.
- The sources and Real-Debrid parts: not touched.

## What to look at on a device
- A phone with Android 15 or newer: nothing under the camera cutout or the navigation bar, upright and on its side.
- A film with two audio tracks of the same language and format: each can be chosen, and the choice is remembered.
- Ask SCARY with the remote: the outline follows the focus up the conversation; with TalkBack, each turn starts
  with who said it.
