<p align="center">
  <img src="docs/images/logo.svg" alt="HollowTube Logo" width="128" />
</p>

<h1 align="center">HollowTube</h1>

<p align="center">
  An unofficial, experimental YouTube client for Android built with <strong>Jetpack Compose</strong> and <strong>Material 3 Expressive</strong>.
</p>

<p align="center">
  <strong>English</strong> · <a href="README.uk.md">Українська</a>
</p>

> **Important:** This project is intended strictly for personal, educational, and research purposes. Please read the [Legal Notice & Disclaimer](#legal-notice--disclaimer) before using or distributing it.

## Preview

<p align="center">
  <img src="docs/images/home-screen.jpg" alt="HollowTube Home Screen" width="240" />
  &nbsp;
  <img src="docs/images/player-screen.jpg" alt="HollowTube Video Player" width="240" />
  &nbsp;
  <img src="docs/images/channel-screen.jpg" alt="HollowTube Channel Profile" width="240" />
</p>

## Current Version

- Version: **1.2** (`versionCode = 3`)
- Edge-to-edge UI with floating frosted-glass navigation bars powered by `Haze` and Material 3 Expressive.

## Features

- **Home Feed:** Personalized or general recommendations with pagination, automatic refresh when returning from the background, rotation of previously seen videos, and an embedded Shorts shelf. Feed autoplay previews are automatically disabled while the video player is open or minimized.
- **Shorts:** Vertical short-video feed with reactions, scrubbing, and a split-screen comments sheet over a blurred ambient backdrop.
- **Search, Library & Channels:** Search filters and local query history, local watch history, playlists, and channel profile screens.
- **Authentication:** Google sign-in via embedded WebView with YouTube profile/Brand Account switching and personalized requests (the app never sees or stores your password).
- **Video Player (Media3 / ExoPlayer):**
  - `MP4` / `WebM` playback (`VP9`, `VP8`, `AV1`, `AVC1`) with decoder fallback and **HDR** support (`SurfaceView` on HDR-capable displays).
  - Enhanced audio: `audio/webm` (Opus) and `audio/mp4` (AAC), stereo non-DRC highest-bitrate selection, `AUDIO_CONTENT_TYPE_MUSIC`, and loudness normalization (`LoudnessEnhancer` using `loudnessDb`).
  - Quality (including HDR), audio track, and subtitle selection, chapters, reactions, channel subscriptions, Picture-in-Picture (PiP), portrait lock for vertical fullscreen videos, and optional automatic sponsor-segment skipping via SponsorBlock.
  - `visitorData` caching/rotation and multi-client InnerTube fallback (`ANDROID_VR` → `IOS` → `IOS_PRODUCER` → `ANDROID`) for more reliable playback.
- **Comments:** Shared YouTube-style dark comments sheet for both regular videos and Shorts featuring infinite scroll pagination, pinned badges, creator highlights, creator hearts, like counts, and expandable reply threads.
- **Theming:** System, Light, and Dark modes with Android 12+ dynamic color support.
- Notifications and Upload screens are currently placeholders.

## Requirements

- Android Studio with Android Gradle Plugin `9.5.3`
- JDK 17 or newer
- Android SDK 37 (`compileSdk` and `targetSdk`)
- Android 8.0 or newer (`minSdk` 26)

## Tech Stack

- Kotlin `2.2.10`, Gradle `9.6.0`
- Jetpack Compose (BOM `2026.02.01`) & Material 3 `1.5.0`
- Navigation Compose `2.10.2`
- AndroidX Media3 `1.6.1`, Coil `2.7.0`, Haze `1.7.1`

## Build & Tests

Open the project in Android Studio and wait for Gradle Sync, or run:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

To build a release APK:

```bash
./gradlew :app:assembleRelease
```

## Documentation

- [Architecture & Design System](docs/ARCHITECTURE.md) ([Українська](docs/ARCHITECTURE.uk.md))
- [YouTube Authentication (Metrolist-style)](docs/AUTH_METROLIST.md) ([Українська](docs/AUTH_METROLIST.uk.md))

## Credits & Acknowledgements

HollowTube is an independent project that builds upon open-source libraries and draws inspiration from the Android FOSS YouTube client community:

### APIs, Protocols & Inspirations
- **YouTube InnerTube API** — Undocumented internal API used for browsing feeds, video metadata, comments, and playback streams (unofficial; not affiliated with or endorsed by Google/YouTube).
- **[Metrolist](https://github.com/mostafaalagamy/Metrolist)** — Architectural inspiration for the WebView + cookie/`SAPISIDHASH` authentication flow and InnerTube client fallback / `visitorData` handling.
- **[SponsorBlock](https://github.com/ajayyy/SponsorBlock)** (`https://sponsor.ajay.app`) — Community-contributed sponsor segment data used when automatic skipping is enabled. SponsorBlock data is licensed under **[CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/)** (**Non-Commercial**, Attribution, ShareAlike). Attribution is also displayed in the app's Settings screen.
- **Google Suggest** (`suggestqueries.google.com`) — Used for search query autocomplete suggestions.

### Open-Source Libraries
- **[Jetpack Compose](https://developer.android.com/compose) & Material 3** (AndroidX) — Apache License 2.0
- **[Navigation Compose](https://developer.android.com/guide/navigation)** (AndroidX) — Apache License 2.0
- **[AndroidX Media3 / ExoPlayer](https://github.com/androidx/media)** — Apache License 2.0
- **[AndroidX Core, Lifecycle, Activity & SplashScreen](https://developer.android.com/jetpack/androidx)** — Apache License 2.0
- **[Coil](https://github.com/coil-kt/coil)** — Apache License 2.0
- **[Haze](https://github.com/chrisbanes/haze)** by Chris Banes — Apache License 2.0
- **[JUnit 4](https://github.com/junit-team/junit4)** (tests) — Eclipse Public License 1.0
- **[Espresso](https://developer.android.com/training/testing/espresso)** (tests) — Apache License 2.0

## License

The source code of HollowTube is licensed under the **MIT License** — see [LICENSE](LICENSE).

> **Note:** Third-party data and services retain their own licenses and terms. In particular, SponsorBlock data is licensed under **CC BY-NC-SA 4.0**, so this app must not be used commercially while SponsorBlock integration is enabled.

## Legal Notice & Disclaimer

- **No Affiliation:** HollowTube is an independent, unofficial project and is **not affiliated with, endorsed by, sponsored by, or certified by Google LLC or YouTube**. All trademarks, logos, and service names (including `YouTube` and `Google`) belong to their respective owners.
- **Educational & Personal Use Only:** This project is created solely for educational, research, and personal non-commercial use.
- **No Media Hosting or Redistribution:** HollowTube does not host, store, copy, or redistribute any audio or video content. All media streams and metadata are retrieved directly from their source servers on the user's device.
- **Screenshots & Third-Party Content:** Any video thumbnails, titles, or creator names shown in screenshots belong to their respective copyright holders and appear strictly to illustrate the application UI.
- **Terms of Service & User Responsibility:** Accessing undocumented internal APIs (InnerTube) or skipping segments may conflict with YouTube's Terms of Service. Users are solely responsible for complying with applicable laws, copyright regulations, and third-party Terms of Service in their jurisdiction.
- **No Warranty & Limitation of Liability ("AS IS"):** This software is provided **"AS IS"**, without warranty of any kind, express or implied. The author and contributors assume no liability for any damages, account restrictions/bans, service breakage, or legal consequences arising from the use of this software.
- **Contact / Takedown Requests:** If you are a rights holder and have concerns regarding any content or references in this repository, please open a GitHub Issue for prompt review and removal.
