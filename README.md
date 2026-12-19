<p align="center">
  <img src="docs/assets/icon.png" width="112" alt="Valime app icon" />
</p>

<h1 align="center">Valime</h1>

<p align="center">
  <strong>Anime, beautifully native on Android — in your language.</strong><br />
  Multi-source and torrent playback, offline downloads, AniList / MAL / Simkl sync, localized
  titles and synopses, and a remote-first TV experience.
</p>

<p align="center">
  <a href="https://github.com/PTKDrake/Valime/releases/latest">
    <img src="https://img.shields.io/badge/Get_the_APK-24292F?style=for-the-badge&logo=github&logoColor=white" alt="Get the Valime APK from GitHub Releases" />
  </a>
</p>

<p align="center">
  <a href="https://github.com/PTKDrake/Valime/releases/latest"><img src="https://img.shields.io/github/v/release/PTKDrake/Valime?style=flat-square&label=release&color=E11D48" alt="Latest GitHub release" /></a>
  <img src="https://img.shields.io/badge/Android-9%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 9 and newer" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Built with Kotlin and Jetpack Compose" />
  <img src="https://img.shields.io/badge/Android_TV-Fire_TV-FF9900?style=flat-square&logo=amazonfiretv&logoColor=white" alt="Android TV and Fire TV" />
  <img src="https://img.shields.io/badge/License-MIT--0-FACC15?style=flat-square" alt="MIT No Attribution licence" />
</p>

<p align="center">
  <a href="https://ptkdrake.github.io/Valime/">Website</a> ·
  <a href="https://github.com/PTKDrake/Valime/releases">All releases</a> ·
  <a href="https://github.com/PTKDrake/Valime/issues">Report a problem</a>
</p>

---

## Made for every Android screen

Valime is a native Kotlin and Jetpack Compose anime client for phones, tablets, Android TV and
Fire TV. Discovery, streaming, downloads, list management and progress sync live in one adaptive
interface — not a website in a wrapper — and the whole app speaks your language, down to the
anime titles and synopses.

| Watch your way | Your anime, in your language | Built for the couch |
| --- | --- | --- |
| Native Media3 playback across many streaming servers and torrent releases, subtitles in 40 languages, skip intro/outro, quality selection, PiP, casting and offline episodes. | English, Español and Tiếng Việt interface; titles, synopses, genres and trailers shown in the app language, with optional extra title languages under each name. | Large-screen layouts, D-pad navigation, visible focus states, TV-safe spacing and player controls designed for a remote. |

## Screenshots

Shown with the Vietnamese interface.

<table>
  <tr>
    <th width="33%">Home &amp; continue watching</th>
    <th width="33%">Discover &amp; filter</th>
    <th width="33%">Details &amp; airing info</th>
  </tr>
  <tr>
    <td><a href="showcase/mobile/home.webp"><img src="showcase/mobile/home.webp" width="100%" alt="Valime mobile home with featured anime and continue watching" /></a></td>
    <td><a href="showcase/mobile/discover.webp"><img src="showcase/mobile/discover.webp" width="100%" alt="Valime mobile anime discovery and search screen" /></a></td>
    <td><a href="showcase/mobile/details.webp"><img src="showcase/mobile/details.webp" width="100%" alt="Valime mobile anime details screen" /></a></td>
  </tr>
  <tr>
    <th width="33%">Watch page &amp; player controls</th>
    <th width="33%">Streams &amp; torrents in one list</th>
    <th width="33%">Server &amp; torrent settings</th>
  </tr>
  <tr>
    <td><a href="showcase/mobile/watch.webp"><img src="showcase/mobile/watch.webp" width="100%" alt="Valime watch page with player controls and the episode list" /></a></td>
    <td><a href="showcase/mobile/sources.webp"><img src="showcase/mobile/sources.webp" width="100%" alt="Valime source picker listing streaming servers and torrent releases side by side" /></a></td>
    <td><a href="showcase/mobile/settings.webp"><img src="showcase/mobile/settings.webp" width="100%" alt="Valime server settings with default source type and torrent options" /></a></td>
  </tr>
</table>

<p align="center">
  <strong>Native player with episodes, captions, casting, fullscreen and list controls</strong><br /><br />
  <a href="showcase/mobile/player.webp"><img src="showcase/mobile/player.webp" width="92%" alt="Valime native mobile video player controls" /></a>
</p>

## Highlights

- **Your language, end to end:** the interface ships in English, Spanish and Vietnamese and follows
  the system language or a choice in Settings. Anime titles, synopses, genre tags and trailers come
  from TMDB in the app language — bundled for thousands of series so lists open already
  translated, and refreshed from TMDB whenever a detail page opens, new series included. Extra
  title languages (for example English and Japanese) can be shown under each name.
- **Multiple streaming sources:** automatic discovery and fallback across many providers, with
  server priority. One source picker, in portrait and fullscreen, lists every server and every
  torrent release as its own row, with Stream/Torrent, Sub/Dub and name filters.
- **Torrent streaming:** optional. Finds releases on AnimeTosho, SeaDex and Nyaa, ranks them by
  resolution, codec support and seeders, and starts playing while the episode downloads. Wi-Fi
  only by default, with an upload limit, preferred resolution and cache size in Settings. A default
  source type (Stream, Torrent or All) decides what an episode opens on.
- **Native video player:** Media3 playback with quality selection, audio tracks, provider captions,
  subtitle-file import, optional OpenSubtitles search with a 40-language picker, caption styling
  and timing, playback speed, content scaling, gestures, PiP and casting controls.
- **Offline viewing:** background episode downloads, external subtitles, progress notifications,
  offline playback, and optional MP4 export to `Downloads/Valime/`.
- **AniList, MyAnimeList and Simkl:** optional login, list views, Add to My List from the player,
  continue watching, resume positions and watched-episode progress sync.
- **Smart episode controls:** autoplay, skip intro/outro, episode drawer, next/previous navigation,
  and subtitle delay that can persist across a season.
- **Make it yours:** ten accent colours, each with a matching launcher icon, plus a themed
  (Material You) icon on Android 13+.
- **Phone and TV interfaces:** adaptive Compose layouts for touch, D-pad, Android TV, Fire TV,
  tablets, landscape playback and older low-memory devices.
- **Backup and restore:** every setting, your saved anime and Continue Watching in one JSON file,
  restorable on another device — a quick way to set a TV up from a phone. Logins can travel too,
  sealed under a passphrase you choose. Backups made with Anilili restore as well.
- **Discord Rich Presence:** optional and off until you connect an account — shows the title, the
  episode and how far in you are on your Discord profile. Valime only ever sets your activity; it
  has no code that reads your friends, invites or messages.
- **Private by default:** no account of its own, no adverts, no analytics. The usage ping and the
  in-app update check inherited from Anilili are switched off in this build.
- **Useful diagnostics:** shareable support reports with app, playback, device and network details
  for troubleshooting, created only when you ask for one.

<details>
  <summary><strong>Streaming providers</strong></summary>

Valime can resolve episodes from Miruro, Senshi, AniBD, AniKoto, KickAssAnime, AllAnime,
AnimeKai, ReAnime, AniZone, AnimeGG, AniNeko, 2DHive, RareAnimes and other compatible sources.
Availability varies by title, language, region and provider uptime.

</details>

## Install

1. Open the [latest release](https://github.com/PTKDrake/Valime/releases/latest) and download the
   APK that matches your device (table below).
2. Open the APK and allow installation from your browser or file manager if Android asks.
3. Launch Valime. Signing in to AniList, MyAnimeList or Simkl is optional.

Valime does not check for updates by itself: watch the releases page (GitHub → Watch → Custom →
Releases) to hear about new versions. A new APK installs over the old one and keeps your data.

### Phones and tablets

| APK | Best for |
| --- | --- |
| `Valime.apk` | **Recommended.** Universal build, runs on every phone and tablet. |
| `Valime_arm64-v8a.apk` | Smaller download for modern 64-bit devices. |
| `Valime_armeabi-v7a.apk` | Older 32-bit devices. |

### Android TV, Google TV and Fire TV

| APK | Best for |
| --- | --- |
| `Valime_tv.apk` | **Recommended.** Universal TV build. |
| `Valime_tv_arm64-v8a.apk` | 64-bit TV boxes and newer Fire TV sticks. |
| `Valime_tv_armeabi-v7a.apk` | 32-bit Fire OS sticks. |

The TV build is the same app tuned for the living room. It leaves out Google Cast (a TV is where a
cast *ends up*, and Fire TV cannot load the Cast module), which makes it smaller and removes a
class of start-up failure. Both builds share one application id, so either updates in place.

**Compatibility:** Android 9 / Fire OS 7 (API 28) or newer.

## Support

For help, feedback and reproducible bugs, [open a GitHub issue](https://github.com/PTKDrake/Valime/issues/new)
and attach the diagnostics ZIP from Settings when it helps.

## Build from source

<details>
  <summary>Developer setup</summary>

### Requirements

- JDK 17 or newer
- Android SDK with platform 37.2 (Compose 1.13 needs it; the app targets API 36)
- The included Gradle wrapper (Gradle 9.9)

### Optional keys

Keep keys out of the checkout, in `~/.gradle/gradle.properties`:

```properties
# TMDB API Read Access Token (v4): localized titles, synopses and trailers.
tmdbReadToken=...
# OpenSubtitles.com API consumer key: online subtitle search.
openSubtitlesApiKey=...
```

Both can also be entered by the viewer in Settings, so a build without them still works: titles
fall back to the bundled TMDB data and subtitles to manual import. Never commit either value.

The AniList, MyAnimeList, Simkl and Discord client IDs in the source belong to Valime's own
registrations. They are public identifiers, not secrets (every login uses a flow without a client
secret), but a fork should register its own and replace them.

### Build

```bash
./gradlew assembleMobileDebug          # phone/tablet debug build
./gradlew assembleMobileRelease assembleTvRelease
./gradlew testMobileDebugUnitTest
./gradlew lintMobileDebug lintTvDebug # CI runs these too
```

The app builds in two product flavors — `mobile` and `tv` — and each produces a universal APK plus
`arm64-v8a` and `armeabi-v7a` splits, named as in the tables above.

Release builds are signed with the key that `keystore.properties` points to (`storeFile`,
`storePassword`, `keyAlias`, `keyPassword`; gitignored). **Keep a backup of the key off this
machine:** Android refuses an update signed with a different key, so losing it strands
every existing install.

### Generated assets

| Command | What it regenerates |
| --- | --- |
| `python3 scripts/generate_brand_art.py` | Launcher icons for every accent, themed icon, header wordmark, TV banner, `valime-logo.png` |
| `python3 scripts/discord_presence_assets.py` | Discord Rich Presence art in `design/discord-presence/` |
| `python3 scripts/tmdb_titles_build.py` | Bundled TMDB titles and synopses (`app/src/main/assets/tmdb-*.json`) |

The wordmark uses [Nunito](https://github.com/googlefonts/nunito) (SIL Open Font License), kept in
`scripts/fonts/` with its licence.

### Project map

| Path | Purpose |
| --- | --- |
| `app/src/main/java/com/ptkdrake/valime/data` | Models, provider catalog, storage and sync |
| `app/src/main/java/com/ptkdrake/valime/data/remote` | AniList, MAL, TMDB and provider clients |
| `app/src/main/java/com/ptkdrake/valime/ui` | Compose screens and player UI |
| `app/src/main/res/values-*` | Translations (`values-es`, `values-vi`) |
| `scripts/` | Asset and data generators |
| `showcase/mobile` | Screenshots used in this README |
| `docs/` | GitHub Pages website and protocol notes |

</details>

## Credits

- Valime started as a fork of **Anilili** by sanilili, released under MIT No Attribution.
- Anime metadata comes from [AniList](https://anilist.co); season and episode mapping from
  [sanilili/media-index](https://github.com/sanilili/media-index).
- Localized titles, synopses and trailers come from [TMDB](https://www.themoviedb.org).
  *This product uses the TMDB API but is not endorsed or certified by TMDB.*

## Disclaimer

Valime is a personal and educational project. It is not affiliated with Anilili, AniList,
MyAnimeList, Simkl, TMDB, Discord or any streaming provider. The app hosts no video content;
streams are resolved from third-party providers at playback time. Availability and legality vary
by region, and users are responsible for following the laws and terms that apply to them.

## License

[MIT No Attribution](LICENSE).
