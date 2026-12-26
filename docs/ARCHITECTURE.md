# HollowTube Architecture

**English** · [Українська](ARCHITECTURE.uk.md)

Overview of the current Android application structure, navigation, data sources, and media playback.

## Project Structure

```text
app/src/main/java/com/nobrain/hollowtube/
├── MainActivity.kt                  # Edge-to-edge, theme, PiP, and root entry point
├── HollowTubeApp.kt                 # App state, data loading, lifecycle refresh, navigation, and player overlay
├── data/
│   ├── auth/
│   │   ├── AuthRepository.kt        # Session state and YouTube profiles
│   │   └── AuthUser.kt              # User and session models
│   ├── history/
│   │   └── WatchHistoryRepository.kt # Local watch history
│   ├── innertube/
│   │   ├── InnerTubeClient.kt       # HTTP requests, visitorData rotation, client fallback, and response parsing
│   │   └── InnerTubeModels.kt       # Models for feed, video, audio tracks, comments, library, and channels
│   └── settings/
│       ├── AppSettingsRepository.kt # Persistent settings storage
│       └── AppThemeMode.kt          # Theme mode enum
└── ui/
    ├── components/                  # Floating bars, YouTubeCommentsSheet, and shared components
    ├── navigation/                  # Routes and NavHost
    ├── screens/                     # Application screens
    └── theme/                       # Colors, shapes, typography, and theme
app/src/main/res/layout/
├── video_player_surface.xml         # PlayerView (TextureView) for SDR and ambient glow sampling
└── video_player_hdr_surface.xml     # PlayerView (SurfaceView) for 10-bit HDR rendering
```

## State & Data Loading

`MainActivity` reads user settings, enables edge-to-edge rendering, and passes theme and Picture-in-Picture state into `HollowTubeApp`. The root composable initializes repositories, holds feed/library/selected-video/active-`ExoPlayer` state, and supplies it to screens through `HollowTubeNavHost`.

The home feed loads on cold start (including a second page via `continuationToken`) and refreshes automatically when returning from the background (`ON_STOP` → `ON_START`). Recently shown recommendation IDs are stored in `SharedPreferences` (`hollowtube_feed`) so fresh videos are prioritized above previously seen ones.

Networking lives in `InnerTubeClient`, covering home feed pagination, Shorts, search (plus Google Suggest autocomplete), library and playlists, channel profiles, playback streams, SponsorBlock segments (`sponsor.ajay.app`), and paginated comments (`fetchVideoCommentsPage`). UI screens execute requests on `Dispatchers.IO`; loading, success, and error states are modeled in `InnerTubeModels.kt`. Because InnerTube is an undocumented internal API, its payloads and availability may change at any time.

For reliable playback, `InnerTubeClient` caches and rotates `visitorData` via `/youtubei/v1/visitor_id`, keeps mobile `/player` requests free of browser cookies, and follows the fallback chain: `ANDROID_VR` → `ANDROID_VR` (refreshed `visitorData`) → `IOS` (adaptive HD/4K/HDR) → `IOS_PRODUCER` → `ANDROID`.

Authentication and profile switching live in `AuthRepository` and `LoginScreen`; see [AUTH_METROLIST.md](AUTH_METROLIST.md) for details. Theme preferences, SponsorBlock auto-skip, and local watch history (up to 100 items) are persisted in `SharedPreferences`. For signed-in sessions, playback watch tracking can also be reported to YouTube.

## Screens & Navigation

`HollowTubeNavHost` defines routes for:

- **Home** — Recommendations feed with pagination and an embedded Shorts grid. Feed autoplay previews (`VideoFeedCard`) are disabled whenever a video is open or minimized (`isFeedPreviewEnabled = selectedVideo == null`).
- **Shorts** — Vertical short-video feed with reactions, progress scrubbing, and split-screen comments (the video smoothly shrinks into the top area over a blurred backdrop).
- **Library** — Watch history, playlists, and playlist detail view.
- **Search** — Queries with filters, suggestions, and local history.
- **Profile**, **Settings**, **Login**, and **Channel Profile** screens.
- **Notifications** and **Upload** — Currently placeholders.

The floating top bar provides access to notifications, search, and profile. The floating bottom bar switches between Home, Shorts, and Library, plus a separate circular Upload button aligned to the container height. Top-level tab navigation saves and restores state with `launchSingleTop`.

The video player is rendered as an overlay inside `HollowTubeApp` rather than a `NavHost` route so playback continues uninterrupted while navigating between sections.

## Video & Audio Playback

`VideoPlayerScreen` uses AndroidX Media3/ExoPlayer (`setEnableDecoderFallback(true)`), `MediaSession`, and `LoudnessEnhancer` (loudness normalization from `loudnessDb` with `AUDIO_CONTENT_TYPE_MUSIC`).

- **Audio:** Accepts both `audio/webm` (Opus) and `audio/mp4` (AAC). `selectBestAudioTracks` prefers stereo streams (`audioChannels <= 2`), non-DRC tracks, and the highest bitrate.
- **Video & Codecs:** Accepts `video/mp4` and `video/webm`, ranking codecs (`vp9`/`vp09`, `avc1`, `av01`, `vp8`). Default selection targets `1080p`.
- **HDR:** Detects `SMPTEST2084`, `ARIB_STD_B67`, `vp09.02`, and `vp09.03` streams as distinct `...p HDR` quality options. On HDR displays (`isDisplayHdrSupported`), HDR is chosen automatically and rendered using `video_player_hdr_surface.xml` (`SurfaceView`); on SDR displays, HDR entries are hidden.
- **Vertical Fullscreen:** Videos with `aspectRatio in 0.01f..0.95f` lock fullscreen orientation to `SCREEN_ORIENTATION_SENSOR_PORTRAIT`; the fullscreen side sections panel only appears in landscape.
- **Seek / HTTP 403 Refresh:** `refreshPlaybackStreamUrl` refreshes stream URLs via the primary `ANDROID_VR` chain, trying an adaptive `IOS` fallback before falling back to `IOS_PRODUCER`.
- **Comments:** Shared `YouTubeCommentsSheet` supports pinned badges, creator highlights, creator hearts, like counts, expandable reply threads, and infinite scroll pagination.

## Design System & Insets

- `HollowTubeTheme` uses `MaterialExpressiveTheme` and `MotionScheme.expressive()` with custom shapes and typography.
- Supports System, Light, and Dark themes, plus Android 12+ dynamic color.
- Floating bars apply `Haze` frosted-glass effects over scrolling content.
- System status bar and navigation bar insets are applied to content padding so scrollable content flows cleanly behind the floating chrome.
