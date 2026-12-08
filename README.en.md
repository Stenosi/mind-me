# Mind Me <img src="docs/icon.svg" width="34" alt="">

[![Italiano](https://img.shields.io/badge/lang-italiano-lightgrey)](README.md) [![English](https://img.shields.io/badge/lang-english-blue)](README.en.md)

[![Release](https://img.shields.io/github/v/release/Stenosi/mind-me)](https://github.com/Stenosi/mind-me/releases/latest)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84)](#installation)

**Mind Me** is an Android app to save links, photos, videos, documents and text "for later" from any app, and find them again when you need them. Neo-brutalist style, all free: no ads, no limits, no account required.

**→ [Download the latest version](https://github.com/Stenosi/mind-me/releases/latest)** · [Website](https://stenosi.github.io/mind-me-site/)

---

## Features

- 📥 **Save from any app** with the Android Share menu: links, several links at once, text, photos, videos and files
- 🗂️ **Collections** with 27 colours and many icons, sortable and pinnable to the top
- 👆 **Quick menu**: press and hold a save or a collection to open, move, pin, share or delete it
- 🏷️ **Tags and notes** to find things with your own words; tags can be given to several saves at once
- 📌 **Pins** and a **NEW** badge on saves you haven't opened yet
- 🔎 **Search** across titles, addresses, descriptions, notes, sites, authors and tags, with filters by type
- 🔒 **Private collections** and an app lock with fingerprint or screen lock
- 💾 **Backup and restore** in a single `.zip` file
- ⬇️ **Download** saved files to your phone, several at once too: photos and videos to the gallery (album “Mind Me”), the rest to `Download/Mind Me`
- ☁️ Optional **sync** with your own Google Drive, in a hidden folder only the app can open; you see how much Google storage is left, choose the largest file to upload (25, 50, 100 MB or no limit) and whether to be asked before using mobile data. You see each file's progress and when it is safe
- 🖼️ **Link previews** stored on the phone, so they stay available offline
- 🎧 **Audio and video player** in the app, WhatsApp voice messages included: waveform, draggable bar, 1× / 1.5× / 2× speed and a mute button on videos
- ⏱️ **Length** of videos and songs, for saved files and for YouTube, Vimeo, TikTok and Spotify links
- 🧊 **3D models** (GLB, GLTF, STL, OBJ, FBX, Blockbench BBMODEL): rotate and zoom them in the app, offline, and pick the view used as preview. Parts kept in separate files (textures, materials) and Draco/KTX2 compression are not supported yet
- 🧩 **Home screen widgets**: quick save, pinned collections, to review, rediscover
- 🔄 **In-app updates**: the app tells you when there is a new version; download and install it from there
- 🎬 **Animated guides** inside the app (How To)
- 🌍 English and Italian · 🌙 Light and dark themes

## Privacy

Your saves stay on your phone. If you turn sync on, they go to a hidden folder of **your** Google Drive: the app cannot see your other files. When you open it (at most once a day), pull down or ask from Settings, the app asks GitHub for the latest version, sending nothing about you or your saves. Previews use only the public data of pages, and the app always identifies itself as what it is. Policy: [privacy](https://stenosi.github.io/mind-me-site/privacy.html).

## Installation

1. From the [latest release](https://github.com/Stenosi/mind-me/releases/latest) download `MindMe-vX.Y.Z.apk` (the `-debug` file is only for tracking down problems).
2. Open it on your phone and, if asked, allow installing from that source.
3. From version 0.5.0, later ones come through the app: when it offers one (or you pull down, or tap **Check for updates** in Settings), tap **Update** and confirm. The first time, Android asks you to allow Mind Me to install apps. Your data stays.

Android 8.0 or newer is required.

## Tech stack

| Area | Technology |
| --- | --- |
| Language and UI | Kotlin, Jetpack Compose, Material 3 |
| Storage | Room |
| Images | Coil |
| 3D models | [three.js](licenses/three-MIT.txt) (MIT) in a WebView with no network access |
| Security | AndroidX Biometric |
| Sync | Google Drive API (`appDataFolder`) |
| Font | [Sora](licenses/Sora-OFL.txt) (SIL OFL) |

## Building from source

You need JDK 17 and the Android SDK.

```powershell
git clone https://github.com/Stenosi/mind-me
cd mind-me
.\gradlew.bat assembleRelease
```

Unit tests:

```powershell
.\gradlew.bat testDebugUnitTest
```

Drive sync only works in a build signed with a key registered in your own Google Cloud project.

## Inspiration

Mind Me is inspired in features and style by **[Tuckii](https://play.google.com/store/apps/details?id=com.myCku.tuckii)**. It is an independent project, not affiliated with Tuckii or its authors: code, artwork, texts and name are its own.

## Reporting a bug

Open an [issue](https://github.com/Stenosi/mind-me/issues/new) saying what you were doing, what you expected, what happened and your phone model.
