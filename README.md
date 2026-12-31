<p align="center">
  <img src="docs/banner-crimson.png" alt="Listen Lab" width="100%">
</p>

<h3 align="center">All of your music, lyrics, podcasts & radio — free and ad-free.</h3>

<p align="center">
  Listen Lab is a free, open-source Android music player created by <b>Hrittik Ghosh</b>. Built natively with Kotlin and Jetpack Compose for pure listening — no ads, no forced account, no paywalls.
</p>

<p align="center">
  <a href="https://github.com/hrittikghosh304-crypto/Listen-Lab/releases"><img src="https://img.shields.io/github/v/release/hrittikghosh304-crypto/Listen-Lab?label=release&color=D9233C" alt="Release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue" alt="License: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin & Jetpack Compose">
</p>

<p align="center">
  <a href="#screenshots"><b>Screenshots</b></a>
  &nbsp;·&nbsp;
  <a href="#core-features">Core Features</a>
  &nbsp;·&nbsp;
  <a href="#why-listen-lab">Advantages</a>
  &nbsp;·&nbsp;
  <a href="#who-made-this">Developer</a>
  &nbsp;·&nbsp;
  <a href="#build-from-source">Build</a>
</p>

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/promo-03-home.png" alt="Built around your taste — Home" width="44%">
  &nbsp;&nbsp;
  <img src="docs/screenshots/promo-04-explore.png" alt="Explore every mood — Search & Discovery" width="44%">
  <br><br>
  <img src="docs/screenshots/promo-01-player.png" alt="Colour from every cover — Now Playing" width="44%">
  &nbsp;&nbsp;
  <img src="docs/screenshots/promo-02-lyrics.png" alt="Every word, in time — Synced Lyrics" width="44%">
</p>

---

## Core Features

| Category | What Listen Lab Gives You |
|---|---|
| **Ad-Free Streaming & Offline Cache** | Stream from YouTube Music with smart engine fallback, automatic quality upgrades, a 512 MB song cache, and background downloads for offline listening. |
| **Audio & Video Mode** | Switch seamlessly between album artwork and music video in the player, with Picture-in-Picture support. |
| **15-Band EQ & AutoEq** | Shape your sound from 25 Hz to 16 kHz, or choose from 8,000+ built-in AutoEq headphone measurements for balanced output. |
| **Studio DSP, Clarity & Remix** | Built-in Crossfade (1–12s), Automix, Clarity enhancer, 8D/3D spatial effects, and one-tap Remix presets (Slowed + Reverb, Nightcore, Vaporwave, speed & pitch). |
| **Dolby Atmos & Bit-Perfect USB DAC** | Opens system audio sessions for device effects like Dolby Atmos (with capability detection in Listening settings) and supports bit-perfect USB DAC output on Android 14+. |
| **Lossless Audio Add-ons** | Connect compatible HTTPS add-ons (see [docs/audio-addons.md](docs/audio-addons.md)) and inspect every stage in **Signal Path**. |
| **Word-by-Word Synced Lyrics** | Real-time synced lyrics from multiple sources, cached for offline use, plus floating lyrics overlay and home-screen widgets. |
| **Podcasts & Audiobooks** | Remembers exact playback positions across episodes, with **Silence Trimming & Voice Clarity** and **Spoken Moments** timestamped bookmarks & notes. |
| **50,000+ Live Radio Stations** | Browse stations worldwide or start with stations near your location, framed in smooth Liquid Glass UI. |
| **Listen Together** | Create or join a room with a shareable code so everyone hears the same track in sync, complete with live room chat. |
| **Song Recognition** | Tap the mic from Search or Home to identify music playing nearby using local audio fingerprinting. |
| **Imports, Scrobbling & Casting** | Import playlists from Spotify, YouTube Music, and Amazon Music, scrobble to Last.fm & ListenBrainz, connect Subsonic servers, cast via Chromecast/DLNA, and drive with Android Auto. |
| **Customizable Liquid Glass UI** | Seven player layouts, artwork-driven dynamic theming, 90/120 Hz display tuning, and 12 switchable launcher icons (with **Crimson** as the default). |

See [docs/features.md](docs/features.md) for the complete breakdown of audio engines, normalization, and settings.

---

## Why Listen Lab?

- **100% Free, Forever Ad-Free** — No audio interruptions, no banner clutter, and no locked core playback features.
- **No Forced Sign-In** — Search, stream, build queues, and customize sound immediately without an account (sign-in is strictly optional for syncing your library).
- **Privacy-Respecting by Design** — Listening history and cache stay on your device, song recognition fingerprints audio locally without uploading raw recordings, and anonymous usage counting can be turned off in **Settings › About**.
- **Built for Performance & Polish** — Written natively in Kotlin and Jetpack Compose for Android 8.0+ (`minSdk 26`), supporting 90/120 Hz refresh rates alongside Battery Saver and Lite Glass modes for older devices.
- **Everything in One App** — Combines music streaming, music videos, local audio files, lossless add-ons, synced lyrics, podcasts, audiobooks, live radio, widgets, and casting without installing five separate apps.

---

## Who Made This

<table>
  <tr>
    <td>
      <img src="https://github.com/hrittikghosh304-crypto.png" width="72" align="left" alt="Hrittik Ghosh" style="border-radius: 50%;" />
      <b>Hrittik Ghosh</b><br>
      Creator &amp; Lead Developer<br>
      <a href="https://github.com/hrittikghosh304-crypto">github.com/hrittikghosh304-crypto</a>
    </td>
  </tr>
</table>

- **Repository:** [hrittikghosh304-crypto/Listen-Lab](https://github.com/hrittikghosh304-crypto/Listen-Lab)
- **Bug Reports & Ideas:** [GitHub Issues](https://github.com/hrittikghosh304-crypto/Listen-Lab/issues)
- **Support Listen Lab:** Available in-app at **Settings › About › Support Listen Lab** (UPI: `hrittikghosh304-2@oksbi`, or star the repository on GitHub).

---

## Build from Source

Listen Lab targets Android SDK 36 (`compileSdk 37`, `minSdk 26`) and requires **JDK 17+**.

```bash
# Build debug APK (outputs to app/build/outputs/apk/debug/)
./gradlew assembleDebug

# Run unit tests
./gradlew testDebugUnitTest

# Run lint checks
./gradlew lintDebug
```

See [docs/building.md](docs/building.md) for signing, ABI splits (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `universal`), and project structure details.

---

## Contributing & Translations

- **Report a bug** — Open an [issue](https://github.com/hrittikghosh304-crypto/Listen-Lab/issues) with your device model, app version, and steps (or exported diagnostics from **Settings › About › Export diagnostics**).
- **Contribute code** — Fork the repository, run `./gradlew testDebugUnitTest`, and submit a pull request.
- **Translations** — Help add or refine translations via [docs/languages.md](docs/languages.md).

---

## Disclaimer & License

- Listen Lab is an independent open-source project and is not affiliated with or endorsed by Google LLC, YouTube, YouTube Music, or Spotify.
- Listen Lab hosts no music library of its own; streams play directly from their original sources or from your local files. Users are responsible for following third-party service terms and local copyright laws.
- Licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE).
