# Notices

## Flint

Copyright (C) 2026 heyyntn47

Flint is free software: you can redistribute it and/or modify it under the terms of the
GNU General Public License as published by the Free Software Foundation, either version 3 of
the License, or (at your option) any later version. See [LICENSE](LICENSE).

Source code: https://github.com/heyyntn47-jpg/Flint-player

## Third-party components

| Component | Version | License | Source |
|---|---|---|---|
| libVLC (`org.videolan.android:libvlc-all`) | 3.7.6 | LGPL 2.1 or later | https://www.videolan.org/vlc/libvlc.html |
| Jetpack Compose UI / Foundation | 1.12.1 | Apache 2.0 | https://developer.android.com/jetpack/compose |
| Material 3 for Compose | 1.5.0-rc01 | Apache 2.0 | https://developer.android.com/jetpack/androidx/releases/compose-material3 |
| Material Icons Extended | 1.7.8 | Apache 2.0 | https://developer.android.com/jetpack/androidx/releases/compose-material |
| Activity Compose | 1.13.0 | Apache 2.0 | https://developer.android.com/jetpack/androidx/releases/activity |
| Navigation Compose | 2.10.2 | Apache 2.0 | https://developer.android.com/jetpack/androidx/releases/navigation |
| ProfileInstaller | 1.4.1 | Apache 2.0 | https://developer.android.com/jetpack/androidx/releases/profileinstaller |
| OkHttp | 4.12.0 | Apache 2.0 | https://square.github.io/okhttp/ |
| Okio (comes with OkHttp) | bundled | Apache 2.0 | https://square.github.io/okio/ |
| Material Kolor | 5.0.0 | MIT | https://github.com/jordond/MaterialKolor |
| Kotlin Coroutines | bundled | Apache 2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| Inter (font) | bundled | SIL OFL 1.1 | https://github.com/rsms/inter |
| Poppins (font) | bundled | SIL OFL 1.1 | https://github.com/itfoundry/Poppins |

Font license text: [licenses/FONTS.md](licenses/FONTS.md).

## Web services

| Service | Used for | Notes |
|---|---|---|
| OpenSubtitles REST search (`rest.opensubtitles.org`) | "Search online" in the subtitle sheet | Not bundled and not affiliated with Flint. Subtitles you download are subject to OpenSubtitles' terms. |

## libVLC and the GPL

libVLC is licensed under the LGPL version 2.1 or later. Flint combines libVLC with GPL v3 code
and is distributed as a whole under GPL v3. libVLC itself remains under its own license, and
its notices are kept. You can replace the libVLC build used by Flint by rebuilding Flint from
source with a different `libvlc-all` version.

## Trademarks

Flint is not affiliated with, endorsed by, or sponsored by VideoLAN. "VLC" and the VLC cone are
trademarks of VideoLAN.
