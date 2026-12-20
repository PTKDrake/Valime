# Valime

Android anime player in Kotlin and Jetpack Compose. Package `com.ptkdrake.valime` (debug builds add `.debug`). One module, `app`, with two flavors: `mobile` (phones and tablets) and `tv` (Android TV / Fire TV). minSdk 28: libtorrent4j's native library needs API 28.

Sources live in `app/src/main/java/com/ptkdrake/valime/`:
- `ui/watch/`: watch route (`WatchScreen.kt`, `WatchViewModel.kt`), native player (`PlayerSurface.kt`), player sheets, the source picker (`SourcePicker.kt`, `PlayerSourcesSheet.kt`), the phone's episode page (`EpisodePage.kt`) and OpenSubtitles.
- `playback/`: `PlaybackService` (Media3 session, shared by every player surface) and torrent streaming.
- `data/`: providers, AniList/MAL, `LibraryStore` (history, watchlist), `SettingsStore`.
- `ui/nav/ValimeLink.kt`: `valime://` deep links (`valime://watch/<anilistId>/<episode>`).
- `diagnostics/DiagnosticsLog`: event log, read on a debug build with `adb shell run-as com.ptkdrake.valime.debug tail files/diagnostics/events-main.jsonl`.

## Build and check

Run the same checks as CI (`.github/workflows/ci.yml`) before calling a change done:

```sh
./gradlew :app:compileMobileDebugKotlin :app:compileTvDebugKotlin
./gradlew :app:testMobileDebugUnitTest :app:testTvDebugUnitTest
./gradlew :app:lintMobileDebug :app:lintTvDebug
```

- Unit tests regenerate `docs/ERROR_CODES.md`. Restore it with `git checkout -- docs/ERROR_CODES.md` unless the error catalog changed on purpose.
- In WSL, if Gradle hangs on a stale Kotlin daemon, delete `/tmp/kotlin-*-is-running` and `/tmp/kotlin-compiler-in-*.alive`, then add `--max-workers=2 -Pkotlin.compiler.execution.strategy=in-process`.
- A local release build without the real keystore can be signed with the debug key through `-Pandroid.injected.signing.*` properties. The output is `app/build/outputs/apk/mobile/release/Valime_arm64-v8a.apk`.
- Releases are tag-driven (`release.yml`). The tag has to match `appVersionName`.

## Secrets

- The OpenSubtitles key (`openSubtitlesApiKey`) and the TMDB token (`tmdbReadToken`) come from `~/.gradle/gradle.properties` or the environment. Users can also enter them in the app.
- Never commit them, print them or put them in workflows.
- The same goes for `keystore.properties` and `*.jks`.

## Conventions

- Kotlin sources use CRLF; resources, Gradle files and Markdown use LF. Keep each file's existing endings when editing.
- Every user-facing string goes in `values/`, `values-vi/` and `values-es/`. Write UI text short and plain.
- Comments explain why, briefly. Avoid long explanatory prose in code, strings, commits and PR titles.
- Android's ICU regex rejects an unescaped `}` that JVM tests accept. Write `\}`.
- Phone and TV share `WatchScreen`:
  - On TV the route is the fullscreen player only.
  - On a phone the route opens on the episode page. Picking a source opens the player fullscreen, and leaving the player pauses and returns to the page.
  - Check both flavors after touching it.
- `PlaybackService.pauseActivePlayback()` keeps the item loaded. Re-entering the player re-attaches and resumes in place, so prefer pause over stop when leaving.

## Git

- Work on a branch off `main` and keep commits small, one change each.
- Commit subjects are short imperative sentences about the user-visible change, not branch-style names.
- Open PRs against `main` on `PTKDrake/Valime`.

## Testing on a device

- Use `adb` over wireless debugging. Check that Valime is the resumed activity before sending taps.
- Don't touch other apps, notifications, permissions or volume. Restore rotation afterwards.