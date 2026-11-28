# Pika — modern gallery for Android

Native Kotlin + Jetpack Compose (Material 3) gallery for photos and videos.

## Features
- **Timeline**: grouped by day/month, pinch to change grid size (2–7 columns), fast scroller with date bubble, multi-select (long-press, select a whole day).
- **On this day** memories from previous years.
- **Viewer**: swipe pager, pinch/double-tap zoom (subsampled for huge photos), built-in video player with seek bar, slideshow, share, edit, favorite, set as wallpaper, open with, trash/delete.
- **Info sheet**: date/time + timezone, file path/size/resolution/MP, camera, lens, aperture, shutter, ISO, focal length, flash, white balance, video bitrate/fps, GPS coordinates, altitude, street address and a mini map.
- **Photo map**: every geotagged photo/video on an interactive map, with thumbnail clusters. Tap a cluster to zoom in, see a strip of what's in view, and switch between Map, Satellite and Dark layers (OpenStreetMap / Esri tiles, no API key).
- **Library**: albums (folders), Favorites, Videos, Places (auto-grouped by city), Recently added, Trash (restore / delete forever).
- **Search** by place, camera model, month, year, album, filename, with Photos/Videos/Favorites/Location filters.
- **Google Drive backup**: choose folders, auto-upload new items (Wi-Fi only, charging only, every 1/6/12/24 h), per-folder progress, "Sync now". Files go to `My Drive / Pika Backup / <album>`. One-way backup: deleting on the phone never deletes from Drive.
- Material You dynamic color, light/dark/AMOLED themes, opens images/videos from other apps.

## Build & install (phone connected with USB debugging)
```powershell
$env:JAVA_HOME = "D:\DevTools\jdk\jdk-17.0.21.1+2"
.\gradlew.bat installDebug
```
Toolchain (portable, no system install): JDK 17, Android SDK and Gradle are in `D:\DevTools`.

## Google Drive one-time setup
Google requires an OAuth client before any app can use Drive:
1. Go to https://console.cloud.google.com, create a project, and enable the **Google Drive API**.
2. Open **OAuth consent screen**, choose External, and add your Gmail as a **Test user**.
3. Open **Credentials**, then Create credentials, then **OAuth client ID**, then **Android**:
   - Package name: `com.pika.gallery`
   - SHA-1: `07:B3:BB:E5:FE:E0:9A:2C:59:A5:37:E6:A5:22:97:92:94:02:C8:40` (from `keystore/pika.jks`; also shown in the app under Cloud backup → Setup)
4. In the app: Cloud backup → **Connect Google account**, then switch on the folders to back up.

The app only asks for the `drive.file` scope, so it can see just the files it creates, not the rest of your Drive.
