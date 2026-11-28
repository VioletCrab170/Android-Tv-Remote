# Android TV Remote

A minimal, modern remote for **Google TV** and **Android TV**, built with Jetpack Compose and
**Material 3 Expressive**. It talks to your TV over **Wi‑Fi** using the same protocol as
Google's own TV remote, so there is nothing to install on the TV.

> Not affiliated with or endorsed by Google. "Google TV" and "Android TV" are trademarks of Google LLC.

---

## Download

Get the latest APKs from the **[Releases page](../../releases/latest)**:

| File | Edition | Ads | Size |
|---|---|---|---|
| `tv-remote-pro-<version>.apk` | **Pro** | None | ~1.6 MB |
| `tv-remote-free-<version>.apk` | **Free** | Banner at the bottom | ~3.7 MB |

Both editions can be installed side by side; they are separate apps
(`com.minimal.tvremote` and `com.minimal.tvremote.pro`).

### Install on your phone

1. Download the APK on your Android phone (Android 8.0 or newer).
2. Open it. If Android asks, allow **Install unknown apps** for your browser or file manager.
3. Tap **Install**, then **Open**.

> The release APKs are signed with a development key. If you later install a build signed with a
> different key (for example from the Play Store), uninstall this one first.

---

## Features

- **Wi‑Fi control** of Google TV / Android TV: no Bluetooth pairing, no app on the TV.
- **Automatic TV discovery** on your network, or add a TV by IP address.
- **One‑time pairing** with the 6‑character code the TV shows; reconnects automatically afterwards.
- **D‑pad or touchpad** (swipe to move, tap to select), with long‑press repeat.
- Back, Home, power, mute, a **live volume bar** that shows the TV's real level, and media keys.
- **Keyboard**: type into the TV's search box from your phone. Opens by itself when the TV asks for text.
- **App shortcuts** (YouTube, Netflix, Prime Video, Disney+, YouTube Music, Spotify) and a
  **number pad** with channel, guide, input, info and captions keys.
- **Phone volume buttons** control the TV.
- Shows **which app is open** on the TV.
- **Material 3 Expressive design**: shape‑morphing buttons, expressive spring motion, wavy
  progress, morphing loading indicators, haptics.
- **Personalize**: Auto / Light / Dark, pure black, wallpaper colours (Android 12+), 10 colour
  presets or any custom hue, Tonal / Vibrant / Muted styles, and 8 shapes for the OK button.
- Multiple TVs, landscape layout, keep‑screen‑on and haptics settings.

---

## Using the app

### First connection

1. Make sure your phone and TV are on the **same Wi‑Fi network** and the TV is on.
2. Open the app. Your TV appears under **Nearby** within a few seconds.
   If it doesn't, tap **Enter IP address** (on the TV: *Settings → Network & Internet → your Wi‑Fi*
   shows the IP).
3. Tap the TV. A **6‑character code** appears on the TV screen.
4. Type the code in the app. It pairs as soon as the sixth character is entered.

After that the app reconnects by itself every time you open it.

### Controls

| Control | What it does |
|---|---|
| D‑pad / OK | Move focus and select. Hold an arrow to repeat. |
| Touchpad | Swipe to move one step per swipe distance, tap to select. |
| Back · Home | TV Back and Home. |
| Hold to talk | Voice search (see [Known issues](#known-issues)). |
| Mute · − Vol + | Mute and volume; the bar shows the TV's actual level. Hold to repeat. |
| Number pad button | Digits, channel up/down, guide, input, info, captions, search, settings. |
| Media bar | Previous, rewind, play/pause, fast‑forward, next. |
| Header | Tap the TV name to switch TVs. Keyboard, power and the ⋮ menu are on the right. |

### Menu (⋮)

*All apps*, *Number pad & TV keys*, *Switch TV*, *Pair again*, **Personalize**, *Settings*
and, where required by law (free edition), *Privacy options* for ad consent.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| TV isn't found | Same Wi‑Fi for both? Some routers block device discovery (AP/client isolation, guest networks). Use **Enter IP address**. |
| "Can't reach the TV" | Turn the TV on, or enable *Settings → System → Power → Network standby* on the TV so it stays reachable. |
| "This TV needs to be paired again" | The TV forgot this phone (factory reset, cleared data, or a new app install). Tap **Pair** and enter the new code. |
| Code is rejected | Type exactly what the TV shows (0–9 and A–F). The app asks again without restarting pairing. |
| Volume keys don't control the TV | Check *Settings → Phone volume buttons* and that the remote shows **Connected**. |

---

## Known issues

- **Voice search does not return results yet.** The TV accepts the voice session and receives
  audio, but doesn't act on it. Use the keyboard to search instead.
- Release APKs on the Releases page are signed with a development key (see above).

---

## Building from source

See **[docs/BUILDING.md](docs/BUILDING.md)** for full instructions. Quick version:

```bash
git clone https://github.com/VioletCrab170/Android-Tv-Remote.git
cd Android-Tv-Remote
./gradlew assembleProRelease     # or assembleFreeRelease / assembleProDebug
```

Requirements: **JDK 17+**, **Android SDK Platform 37** (compile SDK) and build tools.
Android Studio installs both.

## Project structure

```
app/src/
├── main/                     shared code for both editions
│   └── java/com/minimal/tvremote/
│       ├── net/              Wi‑Fi protocol: pairing, control channel, discovery, certificates
│       ├── voice/            microphone capture and voice streaming
│       ├── data/             saved TVs and settings (DataStore)
│       ├── ui/               Compose screens, components and theme
│       ├── RemoteViewModel.kt
│       └── MainActivity.kt
├── free/                     AdMob banner + consent (free edition only)
└── pro/                      ad‑free stand‑ins with the same API
docs/
├── BUILDING.md               build, sign and publish
└── ARCHITECTURE.md           how the app and the TV protocol work
```

More detail in **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**.

## Privacy

- The app talks only to TVs on your local network. Nothing is sent to any server by the remote itself.
- Voice audio goes only to your paired TV.
- The **free** edition shows Google AdMob ads and asks for consent where the law requires it.
  The **Pro** edition contains no ad or analytics SDKs.

## Credits

The TV protocol is undocumented. This app was written with the help of the community's
reverse‑engineering work, especially
[tronikos/androidtvremote2](https://github.com/tronikos/androidtvremote2).

## License

No license has been chosen yet, so all rights are reserved by the author. Add a `LICENSE` file
to allow reuse.
