# Building, signing and publishing

## 1. Requirements

| Tool | Version |
|---|---|
| JDK | 17 or newer (Android Studio's bundled JBR works) |
| Android SDK Platform | **37** (compile SDK) |
| Android SDK Build‑Tools | 36 or newer |
| Gradle | Provided by the wrapper (`gradlew`), no install needed |

The app targets Android 16 (`targetSdk 36`) and runs on Android 8.0+ (`minSdk 26`).
Compile SDK 37 is required by Material 3 Expressive (Material3 1.5).

**Easiest:** open the project folder in Android Studio and let it install missing SDK parts
(*Settings → Languages & Frameworks → Android SDK → SDK Platforms → Android 17 / API 37*).

From the command line, point Gradle at your SDK with a `local.properties` file (git‑ignored):

```properties
sdk.dir=C\:/Users/<you>/AppData/Local/Android/Sdk
```

## 2. Editions and build variants

The app has one flavour dimension, `edition`:

| Variant | App ID | Ads | Output |
|---|---|---|---|
| `freeDebug` / `freeRelease` | `com.minimal.tvremote` | AdMob test/real banner | `app/build/outputs/apk/free/...` |
| `proDebug` / `proRelease` | `com.minimal.tvremote.pro` | none | `app/build/outputs/apk/pro/...` |

```bash
./gradlew assembleProDebug        # quick test build
./gradlew assembleProRelease      # minified, signed release APK
./gradlew assembleFreeRelease
./gradlew bundleProRelease        # .aab for the Play Store
```

Install on a connected phone with USB debugging:

```bash
./gradlew installProDebug
```

Debug builds also save the last voice clip to the app's cache (`last_voice.wav`) for
troubleshooting. Release builds don't.

## 3. Signing release builds

Release builds are signed with:

1. **Your key**, if `keystore.properties` exists in the project root, otherwise
2. the **local debug key**, so the APK still installs for testing.

Debug‑key builds are fine for sideloading but **cannot be uploaded to the Play Store**, and
users can't update between builds signed with different keys.

To use your own key:

```bash
keytool -genkeypair -v -keystore release.jks -alias tvremote -keyalg RSA -keysize 2048 -validity 10000
cp keystore.properties.example keystore.properties   # then fill in the passwords
```

`keystore.properties`, `*.jks` and `*.keystore` are git‑ignored. **Back up your key**: losing
it means you can never update the app on the Play Store again (unless you use Play App Signing).

## 4. AdMob (free edition)

Debug builds always use Google's public **test** ad IDs. For release, set your real IDs in
`~/.gradle/gradle.properties` (outside the repo):

```properties
ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
ADMOB_BANNER_ID=ca-app-pub-XXXXXXXXXXXXXXXX/ZZZZZZZZZZ
```

Then in the AdMob console:

- **Privacy & messaging**: create a GDPR message (and a US state regulations message). The app
  shows it with Google's UMP SDK and only requests ads when consent allows.
- Publish an **app-ads.txt** file on your developer website.
- Never tap your own live ads; use test devices.

The banner sits in its own reserved strip below all controls, so buttons never overlap the ad.

## 5. Play Store checklist

- [ ] Choose the final **application IDs** before the first upload; they can never change.
- [ ] Sign with your own key (ideally enrol in **Play App Signing**).
- [ ] Upload an **.aab** (`bundleFreeRelease` / `bundleProRelease`).
- [ ] Privacy policy URL (the app uses the microphone and, in the free edition, ads).
- [ ] Data safety form: microphone audio is sent only to the user's TV on the local network;
      the free edition includes the Google Mobile Ads SDK.
- [ ] Store listing: describe the platform as "for Google TV / Android TV", not as the brand,
      and don't use Google's logos.
- [ ] Bump `versionCode` and `versionName` in `app/build.gradle.kts` for every release.

## 6. Publishing a GitHub release

```bash
./gradlew clean assembleFreeRelease assembleProRelease
cp app/build/outputs/apk/pro/release/app-pro-release.apk   tv-remote-pro-1.0.0.apk
cp app/build/outputs/apk/free/release/app-free-release.apk tv-remote-free-1.0.0.apk
git tag -a v1.0.0 -m "v1.0.0" && git push origin v1.0.0
gh release create v1.0.0 tv-remote-pro-1.0.0.apk tv-remote-free-1.0.0.apk --title "v1.0.0" --notes-file CHANGELOG.md
```

APKs are git‑ignored on purpose: ship them as release assets, not in the code history.
