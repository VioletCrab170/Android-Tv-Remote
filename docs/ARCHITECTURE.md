# Architecture

## Overview

```
 MainActivity ──► RemoteViewModel ──► RemoteClient   (port 6466, control)
      │                │         ├──► PairingClient  (port 6467, pairing)
      │                │         ├──► TvDiscovery    (mDNS)
      │                │         └──► DeviceStore    (DataStore: TVs, settings)
      ▼                ▼
 Compose UI  ◄── StateFlows (connection, volume, current app, voice, settings)
```

Everything is Kotlin with coroutines and Jetpack Compose. There is no protobuf code
generation: the few messages the TV uses are encoded by the tiny `net/Proto.kt`.

## The TV protocol

Google TV and Android TV run a "remote service" advertised over mDNS as
`_androidtvremote2._tcp`. It has two TLS ports:

### Pairing (port 6467)

1. The phone connects with its own self‑signed client certificate (created once by
   `CertManager`, stored in app‑private no‑backup storage).
2. It exchanges `PairingRequest → Options → Configuration` messages (hex encoding, 6 symbols).
3. The TV shows a 6‑character code. Its first byte is a checksum of
   `SHA‑256(client modulus, client exponent, server modulus, server exponent, code[2..])`,
   so a typo is caught on the phone before anything is sent.
4. The phone sends that hash as the secret. The TV now trusts the phone's certificate.

The TV's certificate fingerprint is saved and **pinned** for every later connection
(trust on first use), so a different device can't impersonate the TV.

### Control (port 6466)

After TLS, the TV sends `RemoteConfigure` with its feature bitmask. The app replies with the
features both sides support (ping, key, IME, voice, power, volume, app links), answers
`RemoteSetActive`, and replies to pings, which arrive every few seconds; 20 s of silence means
the link is dead and the app reconnects with back‑off.

| Message | Use |
|---|---|
| `RemoteKeyInject` | Android key codes (D‑pad, Home, media, digits...) with short or long press |
| `RemoteSetVolumeLevel` | TV → phone: volume level, max and mute, shown in the volume bar |
| `RemoteImeKeyInject` / `RemoteImeBatchEdit` | Current app on the TV; text typed from the phone |
| `RemoteAppLinkLaunchRequest` | Opens an app by deep link |
| `RemoteVoiceBegin / Payload / End` | Voice: 16‑bit mono 8 kHz PCM in 8–20 KB chunks |
| `RemoteStart` | Whether the TV is on |

All messages are length‑prefixed (varint) protobufs.

## Source layout

| Path | What's there |
|---|---|
| `net/Proto.kt` | Minimal protobuf writer/reader and message framing |
| `net/CertManager.kt` | Client certificate (hand‑built X.509), TLS socket factory, certificate pinning |
| `net/PairingClient.kt` | Pairing handshake and code check |
| `net/RemoteClient.kt` | Control connection, state flows, keys, text, apps, voice messages |
| `net/TvDiscovery.kt` | mDNS discovery with `NsdManager` |
| `voice/VoiceSession.kt` | Mic capture (8 kHz), noise suppression, auto gain, streaming |
| `data/DeviceStore.kt` | Saved TVs, input mode and `AppSettings` (DataStore) |
| `RemoteViewModel.kt` | Ties it together: connect, retry, pairing UI state, voice, settings |
| `ui/theme/` | Expressive theme, static blue palette, generated palettes (`Palette.kt`), animated colour changes |
| `ui/components/` | D‑pad, touchpad, shape‑morphing buttons, voice button, wavy volume bar |
| `ui/screens/` | Device list, pairing dialog, remote screen, sheets, Personalize |
| `src/free/.../ads/Ads.kt` | UMP consent + anchored adaptive AdMob banner |
| `src/pro/.../ads/Ads.kt` | No‑op versions with the same API |

## Design notes

- **Material 3 Expressive** (`MaterialExpressiveTheme`, `MotionScheme.expressive()`):
  hero keys morph between Material shapes (`Morph` from `graphics-shapes`), round keys squish
  into squircles on press, and the D‑pad/touchpad switch is a connected button group.
- **Palettes** are generated at runtime from a hue (`ui/theme/Palette.kt`): tone is CIELAB L*,
  as in Material's HCT, while hue and chroma use OKLab so blues stay blue. Light tones are
  tapered towards pastel. The default blue is a hand‑tuned Material palette.
- **Ads never overlap controls**: the root layout is a column where the remote takes the
  remaining height and the banner has its own reserved strip below it.
- Keys fire on touch‑down (not release) and repeat while held, which feels closer to a
  physical remote.
