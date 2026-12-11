<div align="center">

<!-- Banner goes here (screenshots/banner.png) -->

# Flint

**A fast, modern, libVLC-powered video and music player for Android.**

*VLC-grade playback 🎬 · Material 3 looks 🎨 · Built for modern Android 🤖*

[![Android 7+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/nougat)
[![Material 3](https://img.shields.io/badge/UI-Material%203-6750A4?logo=materialdesign&logoColor=white)](https://m3.material.io)
[![libVLC](https://img.shields.io/badge/engine-libVLC%203.7-FF8800?logo=vlcmediaplayer&logoColor=white)](https://www.videolan.org/vlc/libvlc.html)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-1.12-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![License: GPL v3](https://img.shields.io/badge/License-GPL%20v3-blue.svg)](LICENSE)

[![Build](https://img.shields.io/github/actions/workflow/status/heyyntn47-jpg/Flint-player/android.yml?branch=main&label=build)](https://github.com/heyyntn47-jpg/Flint-player/actions)
[![Latest release](https://img.shields.io/github/v/release/heyyntn47-jpg/Flint-player?include_prereleases)](https://github.com/heyyntn47-jpg/Flint-player/releases)
[![Downloads](https://img.shields.io/github/downloads/heyyntn47-jpg/Flint-player/total)](https://github.com/heyyntn47-jpg/Flint-player/releases)
[![Stars](https://img.shields.io/github/stars/heyyntn47-jpg/Flint-player?style=flat)](https://github.com/heyyntn47-jpg/Flint-player/stargazers)

[📦 Download](#-download) · [✨ Features](#-features) · [🆕 What's new](#-whats-new-in-12) · [🛠️ Build](#%EF%B8%8F-build--install) · [🤝 Contribute](#-contributing) · [🙏 Credits](#-credits--acknowledgements)

</div>

---

## 💡 Why Flint?

VLC plays almost anything, but its interface shows its age. Flint keeps the part that matters, the **libVLC engine**, and wraps it in a clean **Jetpack Compose + Material 3** interface: gesture-first controls, a quick local library, a music player, and no ads or accounts.

- **Plays what other players can't**: libVLC handles nearly every container and codec.
- **Hardware first, software when needed**: if a hardware decoder fails on a file, Flint retries with software decoding from the same spot.
- **Videos and music in one app**: a video library, a music library, background play, and home screen widgets.
- **Feels native**: Material 3, dynamic color, smooth animations, picture-in-picture.
- **Open source**: GPL v3, no tracking, no ads.

## 📑 Table of contents

- [Why Flint?](#-why-flint)
- [What's new in 1.2](#-whats-new-in-12)
- [Screenshots](#-screenshots)
- [Features](#-features)
- [Settings at a glance](#%EF%B8%8F-settings-at-a-glance)
- [Performance](#-performance)
- [Architecture](#-architecture)
- [Build & install](#%EF%B8%8F-build--install)
- [Download](#-download)
- [Contributing](#-contributing)
- [Credits](#-credits--acknowledgements)
- [License](#-license)
- [Disclaimer](#%EF%B8%8F-disclaimer)

## 🆕 What's new in 1.2

The full list is in [`CHANGELOG.md`](CHANGELOG.md). The short version:

- 🎵 **A music player.** New Music tab (tracks, artists, albums, playlists, liked, history), a full now-playing screen with cover-art colors, background play with a notification, and three **home screen widgets**.
- ☁️ **WebDAV.** Save WebDAV and WebDAV (HTTPS) servers next to SMB, FTP, SFTP and NFS, browse them and play from them.
- 💬 **Online subtitles.** Search and download subtitles from inside the player (OpenSubtitles).
- 🖼️ **Seekbar previews**, a **Media info** sheet and **picture adjustments** (brightness, contrast, saturation, gamma, hue, warmth, tint).
- 👋 **First-run welcome flow** that explains the app and asks for permissions one by one.
- 🧭 **New home layout**: Videos, Music and Explore tabs. Playlists, Network and History now live inside Videos.
- 🎛️ **More touch and feel options**: haptics, stretchy scrolling, hide the bottom bar on scroll, app density, hide the status bar, hold to play at 2x.
- 📱 Targets **Android 17** (asks for the new local network permission) and compiles against API 37.
- ⚠️ The **Glass interface style** from 1.0 was removed. The **Glass player controls** are still there.

## 📱 Screenshots

<div align="center">

### Library and music

<img src="screenshots/01-home.jpg" width="23%" alt="Videos tab"> <img src="screenshots/02-music-library.jpg" width="23%" alt="Music library"> <img src="screenshots/03-playlist.jpg" width="23%" alt="Playlist"> <img src="screenshots/04-now-playing.jpg" width="23%" alt="Now playing">

### Explore and settings

<img src="screenshots/05-explore.jpg" width="23%" alt="Explore storage"> <img src="screenshots/08-settings.jpg" width="23%" alt="Settings"> <img src="screenshots/09-video-player-settings.jpg" width="23%" alt="Video player settings: controls and seekbar style"> <img src="screenshots/10-seekbar-and-sliders.jpg" width="23%" alt="Seekbar and gesture slider styles">

<img src="screenshots/11-music-player-settings.jpg" width="23%" alt="Music player settings"> <img src="screenshots/12-about.jpg" width="23%" alt="About">

### Video player: Classic and Glass controls

<img src="screenshots/06-classic-player.jpg" width="48%" alt="Classic player controls"> <img src="screenshots/07-glass-player.jpg" width="48%" alt="Glass player controls">

</div>

## ✨ Features

### 🎬 Playback engine (libVLC)

- **Hardware decoding first**, with automatic software fallback when a decoder fails
- **Decoder modes**: Auto, Software only, or Hardware+ (forced), switchable per session
- **Wide format support**: whatever libVLC can open (MP4, MKV, AVI, WebM, TS, and more)
- **Subtitles**: embedded tracks and external files. SRT, WebVTT, ASS/SSA, TTML/DFXP, SAMI, MicroDVD, SubViewer, SBV and LRC are converted to SRT on import
- **Online subtitle search** (OpenSubtitles), with the title cleaned up for you
- **Subtitle styling**: size, color, and outline, shadow or background style. Optional **native ASS/SSA** rendering keeps the original fonts, colors, positions and karaoke
- **Multiple audio tracks**, with live track switching
- **Playback speed**, **aspect ratio** (fit, stretch, crop) and orientation lock, or match the screen to the video
- **Queue** with shuffle and repeat (off, one, all)
- **Picture-in-picture** (Android 8+)
- **Background playback** with a media-session notification (play, pause, next, previous, seek)
- **Resume** where you left off
- **Open from other apps**: handles `video/*`, `audio/*`, `content://`, `file://`, `http(s)://`, HLS, `rtsp://`, `rtmp://`, `mms://`, `smb://`, `ftp://`, `sftp://`, `nfs://`, `udp://` and `rtp://` links

### 🎵 Music

- **Music library** from the audio on your phone: **Tracks, Artists, Albums, Playlists, Liked and History**
- **Search** across songs, albums and artists, plus sorting and a one-tap **Shuffle**
- **Playlists** and **Liked** songs, "recently played", and a long-press menu on every song
- **Now playing** screen with album-art colors, glow particles, and an experimental **beat shake** that pulses the cover to the music
- **Queue**, **equalizer**, **playback speed**, **sleep timer**, shuffle and repeat
- **Background play** with a notification, and music files open straight from other apps
- **Home screen widgets**: *Now playing*, *Music bar* and *Most played*. They follow your Material You colors on Android 12+

### 🎨 Material 3 UI

- **Dynamic color** from your wallpaper (Android 12+), or any **custom color** from the built-in picker (HCT palettes via Material Kolor)
- **Dark and light** themes, plus a **pure black** option for OLED screens
- **Two player control looks**: *Classic* and *Glass*, each button on its own glass pill
- **4 seekbar styles**: Default (bouncy), Wavy (Material 3 wave), Thin minimal, Chunky
- **4 gesture slider styles**: Pill, Lines, Waves, Circle
- **Expressive shapes, morphing controls and motion**, haptic feedback and stretchy list scrolling
- **Inter** typography
- **Adaptive layouts**: orientation, screen-size and density changes don't restart playback
- **First-run welcome flow** with permission prompts

### 📂 Media library

- **Videos, Music and Explore tabs**. Explore browses your storage folder by folder
- **Folder browsing** and an all-videos view from MediaStore, with folders you can include or exclude from scans
- **Thumbnails** with a memory and disk cache, generated off the main thread
- **Search**, **sorting** (name, date added, duration, size) and **list or grid** view
- **Playlists** (create, rename, reorder) and **history**
- **File actions**: rename, share, delete and more from the context menu

### 🌐 Network

- **SMB, FTP, SFTP, NFS and WebDAV**: save servers, browse their folders and play videos straight from your NAS, PC or router
- **Network discovery**: finds SMB, NFS, FTP and UPnP / DLNA servers on your Wi-Fi
- **Web playlists**: open an M3U, PLS or XSPF link as a playlist
- **Stream options**: per-link network cache, user agent, referrer, subtitle link, RTSP over TCP and auto-reconnect; recent and favorite streams
- **Network streams**: paste HTTP(S), HLS, DASH, RTSP, RTMP, MMS, UDP or RTP links
- Logins are saved on the phone only and added when a file is opened, never stored in history urls

### ⚙️ Advanced

- **10-band equalizer** with presets and a pre-amp
- **Volume boost** up to 200%
- **Picture adjustments**: brightness, contrast, saturation, gamma, hue, warmth and tint
- **Audio delay** and **subtitle delay** (±10 s and ±30 s)
- **Media info** sheet with codec, resolution, frame rate, channels and, where Android reports it, HDR and color details
- **Seekbar previews**: a small picture of the video above your finger while you drag
- **Gesture controls** for brightness, volume and seeking, double-tap zones, and **hold to play at 2x**
- **A-B repeat**: tap to set A, tap to set B (the loop starts), tap again to clear; loop points show on every seekbar style
- **Pinch to zoom** up to 5x, drag with two fingers to move (works with Fit, Stretch and Crop)
- **Screenshots**: clean video frame (no controls or subtitles) saved to `Pictures/Flint` as JPEG or PNG
- **Controls auto-hide** timing: 2 s, 3.5 s, 5 s, 8 s, 12 s or never
- **Sleep timer** with a gentle fade-out, or "after this video"
- **Casting** to TVs and speakers discovered on your network (libVLC renderers)
- **Screen lock** to prevent accidental touches
- **Pause when headphones unplug**

### Flint vs VLC for Android

| | Flint | VLC for Android |
|---|:---:|:---:|
| Decoding engine | libVLC | libVLC |
| Hardware decoding with software fallback | ✅ | ✅ |
| Material 3 + dynamic color | ✅ | Partial |
| Jetpack Compose UI | ✅ | ❌ (mostly Views) |
| Equalizer, audio and subtitle delay | ✅ | ✅ |
| Subtitle auto-conversion to SRT | ✅ | ❌ |
| Picture-in-picture, background play | ✅ | ✅ |
| Local video library, playlists, history | ✅ | ✅ |
| Music library, playlists, widgets | ✅ | ✅ |
| Network browsing: SMB, FTP, SFTP | ✅ | ✅ |
| Network browsing: UPnP/DLNA, NFS | ✅ | ✅ |
| Network browsing: WebDAV | ✅ | ❌ |
| Android TV | ❌ | ✅ |

Flint is not a VLC replacement. VLC has a much longer track record and wider platform support. If you need Android TV today, use VLC.

## ⚙️ Settings at a glance

| Category | What you can change |
|---|---|
| 🎨 **Appearance** | Theme, dynamic or custom color, pure black, app density, status bar, haptics, stretchy scrolling, hide bottom bar on scroll |
| ▶️ **Video player** | Resume, default speed, aspect and repeat, decoder mode, controls look, seekbar style, seekbar previews, controls auto-hide, screen and notch options, screenshot format |
| 🎵 **Music player** | Cover colors, glow particles, seekbar style, beat shake and its strength |
| 👆 **Gestures** | Swipe, double-tap seconds, hold to speed up, pinch zoom, slider style |
| 💬 **Subtitles** | Size, color, outline / shadow / box style, native ASS/SSA |
| 🔊 **Background** | Background play, picture-in-picture, pause when headphones unplug |
| 📚 **Library** | Default view, sort and order, folder scanning, thumbnail pre-warming |
| 🔒 **Storage & privacy** | Clear history and cache, history on or off |
| ℹ️ **About** | Version, libraries, reset all settings |

## 🚀 Performance

Flint is built to stay out of libVLC's way.

- **SurfaceView video path**: video renders on a `SurfaceView` through libVLC's `VLCVideoLayout`, not a `TextureView`. Frames go straight to the compositor.
- **Hardware acceleration by default**: MediaCodec decoding, with a one-shot software retry if it fails.
- **Warm start**: libVLC is created on a background thread at launch, and the first hardware decoders are pre-opened, so the first video starts faster.
- **Device-aware tuning**: low-RAM and weak devices get a larger buffer and cheaper software-decode settings.
- **Lean UI during playback**: the seek bar reads playback position from an isolated state holder, so a tick redraws the seek bar and time labels, not the whole screen.
- **Release off the main thread**: `stop()` and `release()` on the player run on a worker thread.
- **Beat map decoded ahead of the song**: the music beat effect reads numbers prepared in the background, so playback itself is never touched.
- **Baseline profile** for faster cold start (installed via ProfileInstaller).
- **Android 7.0 (API 24) and up.**

> Frame rate on a given phone depends on the file, the codec and the device. Measure on your own hardware.

## 🧱 Architecture

```mermaid
flowchart TD
    UI["Compose UI<br/>Home · Library · Music · Player · Settings"] --> Nav[FlintNavHost]
    Nav --> Player[FlintPlayerScreen]
    Player --> Engine[VlcEngine<br/>queue · repeat · shuffle · audio focus · cast]
    Engine --> Provider[LibVlcProvider<br/>shared libVLC instance]
    Provider --> VLC[(libVLC)]
    Player --> Bridge[PlaybackBridge] --> Service[PlaybackService<br/>media session + notification]
    UI --> Music[MusicPlayer · MusicLibrary]
    Music --> Provider
    Music --> MService[MusicService<br/>notification]
    Music --> Widgets[Home screen widgets]
    UI --> Data[Prefs · FlintData · MusicStore<br/>settings, history, playlists]
    UI --> Lib[VideoLibrary · ThumbnailLoader<br/>MediaStore + disk cache]
```

### Tech stack

| Area | Library |
|---|---|
| Language | Kotlin 2.4 |
| UI | Jetpack Compose 1.12, Material 3 1.5 |
| Playback and network access | libVLC 3.7 (`org.videolan.android:libvlc-all`) |
| WebDAV folder listing | OkHttp 4.12 |
| Navigation | Navigation Compose |
| Theming | Material Kolor (HCT color schemes) |
| Startup | AndroidX ProfileInstaller |
| Concurrency | Kotlin Coroutines |
| Build | Gradle (Kotlin DSL), AGP 9 |

### Project layout

```
app/src/main/java/com/flint/player/
├── FlintApp.kt        Application: init data, warm up libVLC
├── MainActivity.kt    Single activity, incoming video and audio intents
├── navigation/        NavHost and routes
├── onboarding/        First-run welcome flow
├── home/ browse/      Home screen (Videos, Music, Explore), folder browsing, sort menu
├── library/           MediaStore queries, thumbnails, file actions
├── history/ playlists/
├── music/             Music library, player, service, now playing, covers, beat map
├── widget/            Home screen widgets
├── stream/            Network stream dialog, playlist import (M3U / PLS / XSPF), recent + favorites
├── network/           SMB / FTP / SFTP / NFS / WebDAV servers, discovery, folder browser, logins
├── player/            VlcEngine, LibVlcProvider, service, controls, seek bar, subtitles, PiP
├── data/              Prefs, FlintData, UriAccess
├── settings/          Settings and About
├── ui/                Theme, typography, shared components
└── util/              Logger, local network permission
```

There is no dependency-injection framework: state lives in a few singletons (`Prefs`, `FlintData`, `LibVlcProvider`, `MusicPlayer`).

## 🛠️ Build & install

### Requirements

- Android Studio (current stable) or the command line
- **JDK 17**
- Android SDK with **`compileSdk 37`**
- Gradle **9.5.0** (the included wrapper downloads it for you)
- No NDK needed: libVLC ships prebuilt native libraries

### Clone and build

```bash
git clone https://github.com/heyyntn47-jpg/Flint-player.git
cd Flint-player

./gradlew :app:testDebugUnitTest     # unit tests
./gradlew :app:assembleDebug         # debug APK
./gradlew :app:assembleRelease       # release APK
```

Output: `app/build/outputs/apk/`

### ABIs

libVLC adds roughly 20 MB per architecture, so Flint builds **one APK per ABI** (`splits { abi { … } }` in `app/build.gradle.kts`). There are two, and no universal or x86 build:

`app-armeabi-v7a-release.apk` · `app-arm64-v8a-release.apk`

Each APK has its own version code (`versionCode * 10 + 1` for armeabi-v7a, `+ 2` for arm64-v8a, so 1.2 is 21 and 22), which is what F-Droid and IzzyOnDroid expect for split builds. GitHub Actions renames the files `Flint-<version>-<abi>.apk`. See [`docs/RELEASING.md`](docs/RELEASING.md).

### Release signing

Release builds read signing details from `keystore.properties` in the project root, or from environment variables in CI:

```properties
storeFile=flint-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

CI variables: `FLINT_KEYSTORE_FILE`, `FLINT_KEYSTORE_PASSWORD`, `FLINT_KEY_ALIAS`, `FLINT_KEY_PASSWORD` (fed from the repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).

Without a key, the release build falls back to the debug key. **Never distribute that APK, and never commit `*.jks` or `keystore.properties`.**

### F-Droid / Play Store notes

- **F-Droid / IzzyOnDroid:** the build is clean for both (fastlane metadata, no dependency block in the APK, per-ABI version codes, no tracking or ads). Online subtitle search uses OpenSubtitles, so F-Droid would list Flint with the *NonFreeNet* anti-feature. libVLC comes from Maven Central as a prebuilt binary, which F-Droid may ask you to build from source.
- **Play Store:** GPL v3 apps can be published, but you must still provide source and the license text. See [License](#-license).

## 📦 Download

| Source | Status |
|---|---|
| [GitHub Releases](https://github.com/heyyntn47-jpg/Flint-player/releases) | Available |
| IzzyOnDroid | Not yet available |
| F-Droid | Not yet available |
| Google Play | Not yet available |

**Which APK?**

| Your phone | Download |
|---|---|
| Almost any phone from 2017 on | `arm64-v8a` |
| Older 32-bit phone | `armeabi-v7a` |
| Not sure | Try `arm64-v8a` first. If Android says it can't install it, use `armeabi-v7a` (a 64-bit phone can run either, a 32-bit phone only the `armeabi-v7a` one). |

Flint has no x86 or universal build, so it won't run on x86 emulators or x86 Chromebooks. Use an ARM system image.

The `latest` release is rebuilt on every push to `main`; tagged releases (`v1.2`) are the versioned ones. Without signing secrets, only a `debug-latest` pre-release (zipped, debug-signed APKs, not for distribution) is made.

Requires **Android 7.0 (API 24)** or newer.

## 🤝 Contributing

Contributions are welcome.

1. **Open an issue first** for anything bigger than a small fix.
2. Fork the repo and create a branch: `git checkout -b feature/my-change`.
3. Follow the existing style (see `.editorconfig`): Kotlin official code style, 4-space indents.
4. Run `./gradlew :app:testDebugUnitTest` and make sure the app builds.
5. Open a pull request that says **what** changed and **why**. Add screenshots for UI changes.

**Please:**

- Keep playback code off the main thread where it can block.
- Don't log inside per-frame or per-tick paths.
- Don't add new dependencies without discussing them first.
- Every new source file should carry the SPDX header. See [`CONTRIBUTING.md`](CONTRIBUTING.md).

**Bug reports** should include your device, Android version, the file's codec and container, and the decoder mode in use. Logs from `adb logcat -s Flint` help a lot.

## 🙏 Credits & acknowledgements

Flint stands on the shoulders of great open-source work. Thank you to:

- 🎞️ **[VideoLAN](https://www.videolan.org/) and the VLC team**: libVLC, the engine that makes Flint possible
- 🤖 **Google and the Android team**: Jetpack Compose, Material 3, Material Icons, AndroidX
- 🎨 **[Jordon de Hoog](https://github.com/jordond) and the [Material Kolor](https://github.com/jordond/MaterialKolor) contributors**: HCT-based color schemes
- 🌐 **[Square](https://square.github.io/okhttp/)**: OkHttp and Okio, used for WebDAV folder listing
- 💬 **[OpenSubtitles](https://www.opensubtitles.com/)**: the subtitle search behind "Search online"
- 🔤 **[Rasmus Andersson](https://github.com/rsms) and the [Inter](https://github.com/rsms/inter) project**: UI typography
- 🔤 **[Indian Type Foundry](https://github.com/itfoundry/Poppins)**: Poppins, used for the Flint wordmark
- 🟣 **JetBrains**: Kotlin and Kotlin Coroutines
- 🛡️ **[Shields.io](https://shields.io)**: README badges
- 👨‍💻 **[heyyntn47-jpg](https://github.com/heyyntn47-jpg)**: creator and maintainer of Flint

| Library / service | Used for | License |
|---|---|---|
| libVLC | Playback engine, network access | LGPL 2.1 or later |
| Jetpack Compose, Material 3, Activity, Navigation, ProfileInstaller | UI and startup | Apache 2.0 |
| OkHttp, Okio | WebDAV listing | Apache 2.0 |
| Material Kolor | Color schemes | MIT |
| Inter, Poppins | Fonts | SIL OFL 1.1 |
| OpenSubtitles REST search | Online subtitles (web service, not bundled) | Their terms of service |

Full third-party details: [`NOTICE.md`](NOTICE.md) and [`licenses/FONTS.md`](licenses/FONTS.md).

**Contributors:** thanks to everyone who helps. See the [contributors graph](https://github.com/heyyntn47-jpg/Flint-player/graphs/contributors).

*Inspired by VLC. Flint is an independent project.*

## 🗂️ More docs

| File | What's inside |
|---|---|
| [`CHANGELOG.md`](CHANGELOG.md) | What changed in each release |
| [`docs/RELEASING.md`](docs/RELEASING.md) | Signing key and release steps |
| [`docs/APP_ICON.md`](docs/APP_ICON.md) | How to change the app icon |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | How to contribute |

## 📄 License

Flint is licensed under the **GNU General Public License v3.0**. See [`LICENSE`](LICENSE) for the full text and [`NOTICE.md`](NOTICE.md) for third-party notices.

In plain terms:

- You can use, study, modify and share Flint.
- If you distribute Flint or a modified version (including as an APK), you must make the **complete corresponding source** available under **GPL v3** and keep the copyright notices.
- Derivative works must stay GPL v3. You cannot close the source.
- Using it commercially is allowed, but those same obligations apply to you.

**About libVLC:** libVLC is licensed under **LGPL 2.1 or later**. LGPL 2.1+ code can be combined with GPL v3 code, and the combined work is distributed under GPL v3. Flint keeps libVLC's own license and credits intact.

## ⚠️ Disclaimer

Flint is **not affiliated with, endorsed by, or sponsored by VideoLAN**. "VLC" and the VLC cone are trademarks of VideoLAN. Flint uses the libVLC library under its open-source license.

Flint plays files you provide. You are responsible for having the right to play them.

Online subtitle search talks to OpenSubtitles. Flint is not affiliated with OpenSubtitles, and subtitles you download are subject to their terms.

Saved network logins are stored as plain text in the app's private storage, like most player apps. Use a read-only account for shares you care about.

## ⭐ Star history

[![Star History Chart](https://api.star-history.com/svg?repos=heyyntn47-jpg/Flint-player&type=Date)](https://star-history.com/#heyyntn47-jpg/Flint-player&Date)

<div align="center">

Made with ❤️ using libVLC + Jetpack Compose

</div>
