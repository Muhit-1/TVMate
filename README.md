# TVMate

TVMate is a pair of Android apps that turn a phone into a Wi-Fi remote for an Android TV or Google TV, and let you browse free, publicly listed live TV channels and internet radio stations on the phone and play them on the TV.

- **Phone app** (`com.tvmate.app`): remote control, channel and station browser, favorites, playback control.
- **TV app** (`com.tvmate.tv`): receives commands from the phone, plays streams, and can also be browsed with the TV's own remote.
- **No backend, no accounts, no ads, no analytics.** The two apps talk to each other directly over your home network.
- **No bundled playlists.** Channel data comes from [iptv-org](https://github.com/iptv-org/iptv) and station data from [Radio Browser](https://www.radio-browser.info/), fetched at run time.

Current version: **0.1.0** (in development, not released).

---

## Table of contents

1. [Project status](#project-status)
2. [Features](#features)
3. [How it works](#how-it-works)
4. [Requirements](#requirements)
5. [Build and install](#build-and-install)
6. [First-run setup](#first-run-setup)
7. [User guide](#user-guide)
8. [Project structure](#project-structure)
9. [Technical reference](#technical-reference)
10. [Permissions](#permissions)
11. [Security and privacy](#security-and-privacy)
12. [Design system](#design-system)
13. [Technology stack](#technology-stack)
14. [Development notes](#development-notes)
15. [Troubleshooting](#troubleshooting)
16. [Known limitations](#known-limitations)
17. [Roadmap](#roadmap)
18. [Content disclaimer](#content-disclaimer)
19. [Credits and licensing](#credits-and-licensing)

---

## Project status

The first set of planned phases is written in code. Testing on real hardware is only partly done, so treat the app as a development build.

| Area | State | Verified on devices |
|---|---|---|
| Data layer: iptv-org and Radio Browser clients, local cache, filters | Implemented | Tested on a phone |
| Phone to TV discovery, pairing, send to TV, playback control | Implemented | Not fully verified |
| Phone and TV user interfaces | Implemented | Not fully verified |
| Full system remote (Android TV Remote v2) | Implemented | Not verified |
| Notification and lock-screen controls | Implemented | Not verified |
| Typing on the TV, launching TV apps, voice search | Not built. Buttons are shown and marked "SOON" | Not applicable |
| Samsung, LG and Roku remotes | Not built | Not applicable |

There are no automated tests in the repository yet. See [Known limitations](#known-limitations) for specific gaps.

---

## Features

### Phone app

The phone app has five tabs, a mini player, and a full "Now playing" screen.

**Remote**

- Always shows the complete remote layout, whether or not a TV is connected. A button that cannot work yet explains why when tapped.
- D-pad, OK, Back, Home, Menu.
- Power, Input (source), Mute.
- Volume and channel steppers.
- Previous, Play/Pause, Next media keys.
- Type, Apps and Voice buttons, marked as coming soon.
- A status indicator (Connected, Connecting, Offline, No TV) and a card that offers the next setup step.

**Live TV**

- **Folders:** ready-made groups with channel counts (see [Channel folders](#channel-folders)).
- **All channels:** the full list, with search and filters.
- Filter by language, country and category, with any number of choices in each. The choices are remembered.
- Search by channel name, in the full list or inside a folder.
- Channel logos, and labels for geo-blocked and not 24/7 channels.
- Per-channel options (long press or the options button): add or remove favorite, pick a specific stream, hide the channel.
- Manual refresh of the channel list.
- Shows up to 500 results at a time; use search or filters to narrow the list.

**Radio**

- Search stations by name.
- Filter by country and by popular tags.
- Bitrate and codec labels.
- Favorite a station from the list.
- Results are ordered by popularity, up to 60 at a time.

**Saved**

- Favorites (channels and stations).
- Recently played, last 30 items.

**Settings**

- Pair, change or forget the TV.
- Show or hide geo-blocked, not 24/7 and adult channels.
- Restore channels you have hidden.
- Refresh the channel list.

**Now playing and mini player**

- Title, logo, status (buffering, live, paused, retrying, stopped).
- Play/Pause, Previous and Next within the list you started from, Stop on TV.
- TV volume slider and mute.
- Switch between a channel's streams.
- "Hide this channel" when a channel fails.

### TV app

- **Pairing screen** with a large 6-character code, shown while no phone is paired. It can be skipped to browse on the TV directly.
- **Home screen** with a side rail: Live TV, Radio, Saved, Settings, and a shortcut back to what is playing.
- **Live TV** has the same channel folders and the same multiple-choice filters as the phone, usable with the TV remote. Leaving the player returns to the folder you were in.
- **Full-screen player** with an information bar that hides after 5 seconds, and a banner when a stream fails.
- **Radio "now playing" screen** with logo, station name and an animated equalizer.
- **Settings**: current pairing code, number of paired phones, "Forget all phones", and channel filters.
- Screen stays on while the app is open.

TV controls while the player is open:

| Key | Action |
|---|---|
| OK, Enter, or Play/Pause | Pause or resume |
| Back (watching TV) | Stop playback and return to Home |
| Back (listening to radio) | Return to Home; the radio keeps playing |

### Playback

- Media3 / ExoPlayer with HLS, DASH and progressive streams.
- Sends the `Referer` and `User-Agent` headers that some streams require.
- If a stream reports an error, the next stream of the same channel is tried automatically. Playback is reported as failed only after all of them fail.
- Smaller buffers than the ExoPlayer defaults and a capped image cache, for TVs with about 2 GB of RAM.

### Background and lock-screen controls

- A foreground service on each device shows a media notification with Play/Pause and Stop, and registers a media session so hardware media keys work.
- On the phone, the notification mirrors what the TV is playing. The phone itself plays no audio.
- On the TV, the service helps keep the app alive while something is playing.
- Android only allows the service to start while the app is visible, so the notification appears when playback is started from within the app.

---

## How it works

```
   Phone (com.tvmate.app)                        Android TV / Google TV
  +-----------------------+                     +--------------------------------+
  |                       |  1. NSD discovery   |  TVMate TV app (com.tvmate.tv) |
  |  Browse channels      | <-----------------> |  - HTTP + WebSocket server     |
  |  and radio            |  2. POST /pair      |    on port 8765 (or next free) |
  |                       |  3. WebSocket /ws   |  - ExoPlayer                   |
  |                       |                     +--------------------------------+
  |  System remote        |  TLS, port 6467     |  Google remote service         |
  |  (Remote v2 client)   |  pairing            |  (built into the TV system)    |
  |                       |  port 6466 keys     |                                |
  +-----------------------+ <-----------------> +--------------------------------+
        |
        |  HTTPS
        v
   iptv-org API and Radio Browser
```

The phone uses two independent connections to the TV, each paired separately:

| | TVMate link | Full system remote |
|---|---|---|
| Talks to | The TVMate TV app | The TV's own Android TV remote service |
| Used for | Playing channels and stations, playback control, volume, in-app navigation | Power, Home, Menu, Input, channel and media keys, controlling any app |
| Pairing | Code shown in the TVMate TV app | Code shown by the TV system |
| Required | Yes | Optional |

When the full remote is connected, D-pad, OK, Back, volume and mute are sent through it. Otherwise they fall back to the TVMate link, where D-pad, OK and Back only affect the TVMate TV app. Power, Home, Menu, Input, channel and media keys require the full remote.

---

## Requirements

### To run

| Device | Requirement |
|---|---|
| Phone | Android 8.0 (API 26) or later |
| TV | Android TV or Google TV, Android 8.0 (API 26) or later |
| Network | Both devices on the same Wi-Fi network, with device-to-device traffic allowed (no guest network or client isolation) |
| Internet | Needed for channel data, station search and streaming |

### To build

| Tool | Version |
|---|---|
| JDK | 17 to run the Gradle wrapper. `gradle/gradle-daemon-jvm.properties` asks for a Java 25 daemon, which Gradle downloads automatically if none is installed |
| Android SDK | Platform 37 (`compileSdk`), plus platform-tools for `adb` |
| Gradle | 9.8.2, provided by the wrapper |
| Android Gradle Plugin | 9.5.1 |
| Kotlin | 2.4.21 |
| IDE (optional) | An Android Studio release that supports the plugin version above |

---

## Build and install

### 1. Clone

```powershell
git clone https://github.com/Muhit-1/TVMate.git
```

### 2. Point Gradle at the Android SDK

Create `local.properties` in the project root (it is not committed), using your own SDK path:

```properties
sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk
```

Setting the `ANDROID_HOME` environment variable works as well. Make sure `JAVA_HOME` points at JDK 17.

### 3. Build

On Windows (PowerShell):

```powershell
.\gradlew.bat :phone:assembleDebug :tv:assembleDebug
```

On macOS or Linux:

```bash
./gradlew :phone:assembleDebug :tv:assembleDebug
```

The APKs are written to:

- `phone/build/outputs/apk/debug/phone-debug.apk`
- `tv/build/outputs/apk/debug/tv-debug.apk`

**Faster build for daily use.** Debug builds of Compose apps are noticeably slow. The release build type is not debuggable and runs much more smoothly:

```powershell
.\gradlew.bat :phone:assembleRelease :tv:assembleRelease
```

It writes `phone/build/outputs/apk/release/phone-release.apk` and `tv/build/outputs/apk/release/tv-release.apk`. These are signed with the debug key, so they install over a debug build without losing data. That is for personal use only; configure a real signing key before distributing them.

### 4. Install the phone app

Enable Developer options and USB debugging on the phone, connect it, then run:

```powershell
adb install -r phone/build/outputs/apk/debug/phone-debug.apk
```

### 5. Install the TV app

On the TV, enable Developer options (usually by pressing OK repeatedly on "Build" under Settings, About), then enable USB or network debugging. Find the TV's IP address in its network settings.

Connect to the TV:

```powershell
adb connect <tv-ip>:5555
```

Accept the debugging prompt on the TV, then install:

```powershell
adb -s <tv-ip>:5555 install -r tv/build/outputs/apk/debug/tv-debug.apk
```

Some TVs use a different debugging port or require wireless-debugging pairing first. Follow what the TV's developer menu shows.

---

## First-run setup

### Pair the phone with TVMate on the TV

1. Open TVMate on the TV. It shows a 6-character code and starts listening.
2. Open TVMate on the phone. With no paired TV it opens the "Find your TV" screen.
3. Allow the Nearby devices permission if Android asks.
4. Choose your TV from the list. If it does not appear, type the TV's IP address in the field at the bottom.
5. Enter the code from the TV.

You do this once. The phone stores a token and reconnects by itself. If the TV's IP address changes and discovery sees the TV again under the same name, the phone follows it.

Adding a TV by IP address assumes the default port, 8765.

### Pair the full remote (optional)

1. On the phone, open the Remote tab while connected.
2. Tap "Pair the full remote".
3. The TV shows a 6-character code made of digits 0 to 9 and letters A to F.
4. Enter it on the phone.

### Pair another phone

Open Settings in the TV app. The current code is shown under "Pair a phone". Each code works once; a new one is generated after a successful pairing, and also after 5 wrong attempts.

### First channel download

The channel list is downloaded the first time the app runs and can take about a minute. The phone and the TV each download and cache their own copy, and refresh it when the app starts if it is more than 24 hours old.

---

## User guide

### Play a live TV channel

1. Open the TV tab on the phone.
2. Search or filter.
3. Tap a channel. It starts on the TV.

To pick a particular stream (quality or source), long press the channel and choose one under "Stream".

### Channel folders

Both apps offer these folders. Each one is a filter over the downloaded channel list, so its contents follow what iptv-org publishes.

| Folder | Contents |
|---|---|
| Sports | Sports channels in English, Hindi or Bangla, or from Bangladesh |
| Bangla | Channels in Bangla, or from Bangladesh |
| English Movies | Movie channels in English |
| Hindi Movies | Movie channels in Hindi |
| English Series | Series channels in English |
| English Entertainment | Entertainment and comedy channels in English |
| Kids & Cartoons | Kids and animation channels in English, Hindi or Bangla |
| Hindi | All Hindi channels |
| All English | All English channels |
| All Sports | Sports channels in any language |

The geo-blocked, not 24/7 and adult switches apply to folders too. The filter chips apply to "All channels" only. Folders are defined in [Folders.kt](shared/src/main/kotlin/com/tvmate/shared/data/Folders.kt).

### Play a radio station

1. Open the Radio tab.
2. Search, or choose a country or tag.
3. Tap a station.

### Favorites and recents

Tap the star on a station, or long press a channel and choose "Add to favorites". Both lists are in the Saved tab and are stored on the phone.

### Hide a channel

Long press it and choose "Hide this channel". To restore hidden channels, use Settings, "Hidden channels", "Show all".

### Channel filters

| Filter | Default | Meaning |
|---|---|---|
| Show geo-blocked | Off | Channels whose every stream is labelled geo-blocked |
| Show not 24/7 | On | Channels whose every stream is labelled as not broadcasting all day |
| Show adult channels | Off | Channels marked NSFW or in the adult category |

Phone and TV keep their own switches and filter choices.

---

## Project structure

```
TVMate/
|-- phone/                      Phone application
|   `-- src/main/kotlin/com/tvmate/app/
|       |-- MainActivity.kt         Entry point, notification permission
|       |-- PhoneHost.kt            App-level connections that outlive screens
|       |-- PhoneViewModel.kt       UI state and actions
|       |-- PhoneApp.kt             Navigation, find TV, pairing, bottom sheets
|       |-- PhoneScreens.kt         Remote, TV, Radio, Saved, Settings, Now playing
|       |-- TvLink.kt               Discovery, pairing, WebSocket client
|       |-- PhoneMediaService.kt    Notification mirroring TV playback
|       `-- atv/                    Android TV Remote v2 client
|           |-- AtvIdentity.kt          Keystore key, certificate, TLS socket
|           |-- AtvPairing.kt           Pairing handshake
|           |-- AtvRemote.kt            Key injection and connection upkeep
|           `-- Protobuf.kt             Minimal protobuf reader and writer
|
|-- tv/                         TV application
|   `-- src/main/kotlin/com/tvmate/tv/
|       |-- TvApp.kt                Application class
|       |-- MainActivity.kt         Activity, Back handling, phone key injection
|       |-- TvHost.kt               Player, state, pairing code, command handling
|       |-- LinkServer.kt           HTTP and WebSocket server, NSD advertising
|       |-- TvScreens.kt            Pairing, Home, Player screens
|       `-- TvMediaService.kt       Media session while playing
|
|-- shared/                     Library used by both apps
|   |-- schemas/                    Exported Room database schema
|   `-- src/main/
|       |-- kotlin/com/tvmate/shared/
|       |   |-- TvMateGraph.kt          Hand-wired singletons
|       |   |-- link/Protocol.kt        Phone to TV message types
|       |   |-- data/                   Catalog and user repositories, folders, settings
|       |   |   |-- db/                     Room entities and DAOs
|       |   |   `-- net/                    iptv-org and Radio Browser clients
|       |   |-- player/StreamPlayer.kt  ExoPlayer wrapper with stream fallback
|       |   |-- media/                  Base media notification service
|       |   `-- ui/                     Theme, components, tuner dial
|       `-- res/                    Fonts and notification icon
|
|-- design/                     HTML design mockups
|-- docs/PROJECT-PLAN.md        Scope, phases and checklist
|-- gradle/libs.versions.toml   Version catalog
|-- build.gradle.kts            Root build script
`-- settings.gradle.kts         Module list and repositories
```

---

## Technical reference

### TVMate link protocol

Defined in [Protocol.kt](shared/src/main/kotlin/com/tvmate/shared/link/Protocol.kt).

**Discovery**

| Item | Value |
|---|---|
| Mechanism | Android Network Service Discovery (mDNS / DNS-SD) |
| Service type | `_tvmate._tcp` |
| Service name | `TVMate <TV name>` |
| TXT attributes | `name` (TV name), `v` (protocol version, `1`) |
| Port | 8765, or the first free port up to 8774 |

**Pairing**

```
POST /pair
{"code": "ABC234", "deviceName": "Pixel 8"}

200 OK
{"token": "<random token>", "tvName": "Living Room TV"}

403 Forbidden
wrong code
```

The code is 6 characters from `23456789ABCDEFGHJKMNPQRSTUVWXYZ` (characters that are easy to confuse are left out) and is not case sensitive.

**Session**

```
WS /ws?token=<token>
```

The phone sends commands and the TV sends state, both as JSON text frames. An unknown token is closed with code 1008, and the phone then forgets the pairing. WebSocket pings are sent every 15 seconds. The phone retries 5 seconds after a dropped connection.

**Commands (phone to TV)**

Each message carries a `type` field.

| `type` | Fields | Effect |
|---|---|---|
| `play_tv` | `channelId`, `name`, `meta`, `logoUrl`, `streams[]` | Play a channel, with fallback streams in order |
| `play_radio` | `stationId`, `name`, `meta`, `logoUrl`, `stream` | Play a station |
| `play_pause` | `play` (boolean) | Resume or pause |
| `stop` | none | Stop and return to Home |
| `select_stream` | `index` | Switch to another stream of the current item |
| `volume_step` | `delta` | One step up (positive) or down |
| `volume_set` | `percent` | Set media volume, 0 to 100 |
| `mute_toggle` | none | Toggle mute |
| `key` | `code` (Android key code) | Deliver a key press to the TVMate TV app |

A stream object has `url` and optionally `referrer`, `userAgent` and `label`.

Example:

```json
{
  "type": "play_tv",
  "channelId": "ExampleChannel.us",
  "name": "Example Channel",
  "meta": "US",
  "logoUrl": null,
  "streams": [
    {"url": "https://example.com/live.m3u8", "referrer": null, "userAgent": null, "label": "720p"}
  ]
}
```

**State (TV to phone)**

| Field | Meaning |
|---|---|
| `tvName` | Name of the TV |
| `status` | `IDLE`, `BUFFERING`, `PLAYING`, `PAUSED`, `RETRYING` or `FAILED` |
| `kind` | `tv`, `radio` or null |
| `itemId`, `title`, `meta`, `logoUrl` | What is loaded |
| `streamIndex`, `streamCount` | Position in the stream list |
| `volumePercent`, `muted` | TV media volume |
| `message` | Human-readable detail for retries and failures |

### Android TV Remote v2

The client in `phone/.../atv/` is written by hand, without a protobuf library or code generation. It follows the message definitions published by the [androidtvremote2](https://github.com/tronikos/androidtvremote2) project.

| Item | Detail |
|---|---|
| Identity | 2048-bit RSA key and self-signed certificate generated in the Android Keystore |
| Pairing port | 6467 (TLS) |
| Pairing secret | SHA-256 over the client modulus and exponent, the server modulus and exponent, and the last 4 characters of the code. The first byte of the hash must match the first 2 characters |
| Control port | 6466 (TLS) |
| Session | Configure, set active, answer pings, inject keys; reconnects after 5 seconds |
| Liveness | The connection is considered dead after 16 seconds without data |

### Channel data (iptv-org)

Source: `https://iptv-org.github.io/api/`

Files used: `channels.json`, `feeds.json`, `streams.json`, `logos.json`, `blocklist.json`, `countries.json`, `categories.json`, `languages.json`. The first three are required for a refresh to succeed; the rest are skipped if they fail to load.

Processing during a refresh:

1. Large files are decoded from the response stream, not read into one string first.
2. Closed and blocklisted channels are removed.
3. Channels with no stream are removed.
4. Duplicate stream URLs per channel are removed.
5. Streams are ordered: not geo-blocked first, then round-the-clock first, then higher resolution first.
6. Languages come from the channel's main feed. The smallest logo at least 160 px wide is chosen, avoiding SVG.
7. The cache is replaced in a single database transaction.

Favorites, recents and hidden channels are kept across refreshes.

### Radio data (Radio Browser)

Radio Browser is served by several mirrors. The client requests the mirror list from `all.api.radio-browser.info`, shuffles it, adds known fallback hosts, and uses the first one that answers. On a network error it picks a mirror again and retries once. Broken stations are excluded (`hidebroken=true`). Station results are not cached.

Requests to both services identify themselves as `TVMate/0.1 (Android)`.

### Local storage

**Room database** `tvmate.db`, schema version 1:

| Table | Content |
|---|---|
| `channels` | Cached channel list |
| `streams` | Streams per channel |
| `countries`, `categories`, `languages` | Filter lookups |
| `favorites` | Saved channels and stations |
| `recents` | Last 30 played items |
| `hidden_channels` | Channels hidden by the user |

**DataStore** `tvmate_settings`:

- Channel filter switches, chosen languages, countries and categories, and the time of the last refresh.
- Phone: paired TV name, address, port, token, and whether the full remote is paired.
- TV: tokens of paired phones.

### Player configuration

| Setting | Value |
|---|---|
| Minimum buffer | 15 s |
| Maximum buffer | 30 s |
| Buffer before start | 1.5 s |
| Buffer after a rebuffer | 3 s |
| Target buffer size | 12 MB |
| Image memory cache | 8 percent of app memory on phone, 6 percent on TV |

---

## Permissions

| Permission | Phone | TV | Purpose |
|---|:---:|:---:|---|
| `INTERNET` | Yes | Yes | Data, streaming, local network connection |
| `ACCESS_NETWORK_STATE` | Yes | Yes | Network status |
| `ACCESS_WIFI_STATE` | Yes | Yes | Wi-Fi status |
| `CHANGE_WIFI_MULTICAST_STATE` | Yes | Yes | Local network discovery |
| `NEARBY_WIFI_DEVICES` (Android 13+, marked never for location) | Yes | No | Finding the TV |
| `POST_NOTIFICATIONS` | Yes | Yes | Media notification. Requested at run time by the phone app only |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Yes | Yes | Media notification service |

Both apps allow cleartext HTTP, because many public streams and the local TV link do not use TLS. Both disable Android backup.

---

## Security and privacy

**Privacy**

- No accounts, analytics, advertising or project-run server.
- The apps contact iptv-org, Radio Browser, and the hosts serving the streams and logos you view. Those services see your IP address, as with any web request.

**Security model**

The TVMate link is designed for a trusted home network. Be aware of the following:

- Pairing and control use unencrypted HTTP and WebSocket. Someone able to observe traffic on your network could read the pairing code and token.
- The token is sent as a query parameter when the WebSocket connects.
- Tokens are stored in the app's private storage without additional encryption.
- Wrong pairing codes change the code after 5 attempts, but there is no delay or lockout beyond that.
- "Forget all phones" removes the tokens. A phone that is already connected is only rejected the next time it connects.
- Tokens do not expire.

Do not expose the TV app's port to the internet, and do not use the apps on untrusted networks.

For the full remote, the connection uses TLS. The TV's certificate is self-signed and is not checked against a certificate authority; the pairing code binds both certificates together at pairing time, and the certificate is not re-checked on later connections. The phone's private key stays in the Android Keystore.

---

## Design system

The interface follows a design named "Tuner Dial", modelled on a radio tuner. The reference mockup is [design/b-tuner-dial-v2.html](design/b-tuner-dial-v2.html). Edit `design/b-tuner-dial-v2.src.html`, where icons are written as placeholders that are inlined into the built file. The other files in `design/` are earlier explorations that were not chosen.

**Colors** (see [Theme.kt](shared/src/main/kotlin/com/tvmate/shared/ui/Theme.kt))

| Token | Value | Use |
|---|---|---|
| Chassis | `#D8D5CE` | Background |
| Panel | `#E8E5DF` | Raised surfaces |
| Face | `#F4F2EE` | Keys and inputs |
| Ink | `#1C1B19` | Primary text, dark panels |
| Ink2 | `#46433D` | Secondary text |
| Mute | `#6F6B63` | Captions |
| Line | `#C6C2B9` | Outlines |
| Orange | `#D9500A` | Accent, dial needle |
| OrangeDark | `#A83C04` | Darker accent |
| Locked | `#2F7D4B` | Connected, success |
| Amber | `#B7791F` | Warnings |
| Fault | `#B3321F` | Errors |

**Typography**

| Font | Use |
|---|---|
| Barlow Condensed | Headings and large numbers |
| Inter | Interface text |
| IBM Plex Mono | Data such as addresses and bitrates |

**Icons:** [Lucide](https://lucide.dev/), through `com.composables:icons-lucide-android`. Use `painterResource(com.composables.icons.lucide.R.drawable.lucide_ic_<name>)`, or the shortcuts in the `Ic` object in `Components.kt`.

**Motifs:** frequency dial scale, orange needle, raised and pressed "plastic" controls, and a visible orange focus ring for D-pad navigation.

---

## Technology stack

| Concern | Library | Version |
|---|---|---|
| Language | Kotlin | 2.4.21 |
| Build | Android Gradle Plugin / Gradle | 9.5.1 / 9.8.2 |
| UI | Jetpack Compose (BOM), Material 3 | 2026.09.00 |
| Playback | Media3 ExoPlayer (HLS, DASH, OkHttp data source, UI) | 1.11.1 |
| HTTP | OkHttp / Retrofit | 5.5.1 / 3.0.0 |
| Serialization | kotlinx.serialization | 1.12.0 |
| Concurrency | kotlinx.coroutines | 1.11.0 |
| Database | Room (with KSP 2.3.13) | 2.8.5 |
| Preferences | DataStore | 1.3.0 |
| TV server | Ktor (CIO engine, WebSockets) | 3.6.1 |
| Images | Coil | 3.6.3 |
| Lifecycle | AndroidX Lifecycle | 2.11.0 |
| Icons | Lucide for Android | 2.2.1 |

SDK levels: `minSdk` 26, `targetSdk` 36, `compileSdk` 37. Java source and target compatibility: 17.

The TV module also declares Compose for TV (`androidx.tv:tv-material` 1.1.0), but the current screens are built with Material 3. The version catalog lists WorkManager and Media3 Session, which are not used yet.

---

## Development notes

**Check that the code compiles** without packaging APKs:

```powershell
.\gradlew.bat :phone:compileDebugKotlin :tv:compileDebugKotlin
```

**Conventions**

- The Android Gradle Plugin 9 has built-in Kotlin support. Do not add the `kotlin-android` plugin.
- Dependencies are declared in `gradle/libs.versions.toml`. Libraries needed by both apps are exposed with `api` from `shared`.
- There is no dependency injection framework. Shared singletons are wired in `TvMateGraph`.
- Long-lived connections belong to `PhoneHost` and `TvHost`, not to activities or view models.
- Existing features are not removed to add new ones. Unfinished features stay visible and say "coming soon".
- No playlists or stream lists are committed to the repository.

**Adding a phone to TV command**

1. Add a `Command` subclass with a `@SerialName` in `Protocol.kt`.
2. Handle it in `TvHost.handle`.
3. Send it from the phone with `TvLink.send`.
4. Update both apps together; the TV ignores messages it cannot decode.

**Changing the database**

The database is at version 1 and has no migrations. Any schema change needs a version bump and a migration, otherwise existing installs fail to open the database. The exported schema is written to `shared/schemas/`.

**Logs**

```powershell
adb logcat -s TvMateLink TvMateAtv TvMateMedia TvMateHost TvMatePhone
```

---

## Troubleshooting

| Problem | What to check |
|---|---|
| The TV does not appear on "Find your TV" | TVMate is open on the TV; both devices are on the same Wi-Fi; Nearby devices permission is allowed; try adding the TV by IP address |
| "That code isn't right" | Use the code currently on screen. It changes after a successful pairing and after 5 wrong attempts |
| "Couldn't reach the TV" while pairing | The TV is on and running TVMate; the router does not isolate Wi-Fi clients; a VPN on the phone is off |
| Phone shows Offline | The TV may be asleep or the TV app may have been closed by the system. Open it again; the phone retries every 5 seconds |
| Power or Home does nothing | These need the full remote. Pair it from the card at the top of the Remote tab |
| "Couldn't reach the TV's remote service" | The TV must be Android TV or Google TV with its remote service enabled, on the same network |
| D-pad only works inside TVMate | The full remote is not paired or is reconnecting |
| No notification on the phone | Allow notifications for TVMate, and start playback while the app is open |
| A channel will not play | Public streams often go offline or are restricted by region. Try another stream, or hide the channel |
| Channel list stays empty | Check the internet connection and use Refresh. The first download takes about a minute |
| "Radio Browser isn't answering" | Tap "Try again". A different mirror is chosen |
| Build fails to find the SDK | Check `local.properties` or `ANDROID_HOME`, and that SDK platform 37 is installed |

---

## Known limitations

- Much of the app is not yet verified on physical devices, including the full remote and the notifications.
- **Favorites are not synced to the TV.** The TV's Saved screen reads the TV's own database, which nothing writes to yet, so it stays empty even though its message says phone favorites appear there.
- Hidden channels and filter settings are not synced between phone and TV.
- The phone cannot play streams itself; a paired TV is required to play anything, and first run opens the pairing screen.
- The TVMate TV app must be running for the phone to connect to it.
- Only a stream that reports an error triggers the fallback. A stream that stalls without an error does not.
- If you start a channel on a stream other than the first, the stream numbering on the TV and in "Now playing" is counted from the chosen stream.
- If the blocklist cannot be downloaded during a refresh, the refresh continues without it.
- TV volume shown on the phone updates after commands and playback changes, not when changed with the TV's own remote (unless the full remote is connected, which reports volume to the Remote tab).
- The TV browse screens have no text search.
- Channel numbers shown in the design mockup are not implemented, as there is no reliable source for them.
- The takedown contact shown in both apps is a placeholder (`takedown@example.com`) and must be replaced before any release.
- No automated tests, distribution signing key or code shrinking.

---

## Roadmap

Planned or under consideration. See [docs/PROJECT-PLAN.md](docs/PROJECT-PLAN.md) for the original plan.

**Next**

- Verify the existing features on phones and TVs.
- Sync favorites from phone to TV.
- Typing on the TV, launching TV apps, voice search.

**Later**

- Samsung, LG and Roku remote-only support.
- Play on the phone.
- Cast and DLNA.
- Programme guide (XMLTV).
- Report a broken stream.
- Multiple TVs, sleep timer, picture-in-picture, widget, themes, M3U import.

iOS, infrared and Apple TV are out of scope for the first version.

---

## Content disclaimer

TVMate carries no channels or stations of its own. It does not host, store, restream or modify any media. It displays publicly available listings from the iptv-org and Radio Browser community projects, and plays the addresses they contain directly from their original sources.

Availability, quality, legality and regional restrictions of any stream are the responsibility of whoever publishes it. You are responsible for complying with the laws that apply where you are. If you own the rights to listed content and want it removed, contact the listing source; a takedown contact for this app will be published before release.

TVMate is not affiliated with or endorsed by Google, Android TV, iptv-org, Radio Browser, or any broadcaster. Product names belong to their respective owners.

---

## Credits and licensing

- [iptv-org](https://github.com/iptv-org/iptv) for channel and stream data.
- [Radio Browser](https://www.radio-browser.info/) for the community radio station directory.
- [androidtvremote2](https://github.com/tronikos/androidtvremote2) for documenting the Android TV Remote v2 protocol.
- [Lucide](https://lucide.dev/) icons (ISC License).
- Barlow Condensed, Inter and IBM Plex Mono fonts (SIL Open Font License 1.1).
- AndroidX, Jetpack Compose, Media3, Ktor, OkHttp, Retrofit, Coil and the Kotlin libraries, under their respective licenses.

No license file has been added to this repository yet. Until one is added, no permission to use, copy or distribute the code is granted beyond what applicable law and the hosting platform's terms allow.
