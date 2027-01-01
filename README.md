# Sema

Native Android app that reads incoming Ethiopian bank transaction SMS messages out loud in **Amharic** or **English**.

Built for elderly users and shopkeepers who want to hear incoming deposits immediately without opening the SMS app.

## What it does

- Listens for incoming SMS from configured bank sender IDs (pre-filtered before starting the foreground service).
- Parses transaction type, amount, payer/recipient, balance, and reference using deterministic regex rules (no LLM, no cloud APIs).
- Ignores OTPs, login alerts, promos, airtime top-ups, and cashback bonuses.
- Speaks announcements locally:
  - **Amharic:** concatenates pre-recorded WAV phrase/number clips (`assets/audio/am/`) and 1,949 pre-recorded Opus name clips (`assets/audio/am_names/`) directly into an `AudioTrack`.
  - **English:** uses Android's offline `TextToSpeech` engine.
- Stores recognized transactions locally in Room with SHA-256 deduplication.
- Optional silent inbox import (`Import Recent Bank SMS`) to load past transactions into History without announcing them aloud.
- Temporarily boosts `STREAM_ALARM` / `STREAM_MUSIC` volume to 85% during alerts and restores the previous level afterward (configurable in Settings).
- Includes a short vibration pulse before announcements and a low-volume Dashboard warning when auto-boost is off.
- Optional user-initiated GitHub release update checker with in-app APK download/install (and browser fallback if download or install fails).

## Privacy & offline behavior

SMS parsing, announcement generation, speech synthesis, and transaction history run **100% locally on the device**. No SMS content or transaction data is ever sent to any server.

The `INTERNET` and `REQUEST_INSTALL_PACKAGES` permissions are used only when the user taps **Check for Updates** in Settings to fetch releases from GitHub.

## Supported banks

**Verified against real SMS samples:**
- Commercial Bank of Ethiopia (`CBE`) — enabled by default
- Bank of Abyssinia (`BOA`)
- telebirr (`127`)
- CBE Birr (`CBEBirr`)
- Dashen Bank (`DashenBank`, `Dashen Bank`, `DB SuperApp`)
- Wegagen Bank (`WegagenBank`)
- M-PESA Ethiopia (`MPESA`)
- Anbesa Bank (`AnbesaBank`)
- DECSI / Dedebit Microfinance (`DECSI`)

**Experimental (assumed formats, unverified):**
- Awash Bank, Nib International Bank, Cooperative Bank of Oromia, Zemen Bank, Hibret Bank

Custom sender IDs can also be added in Settings.

## Requirements

- Android 7.0+ (`minSdk = 24`, `targetSdk = 35`, `compileSdk = 36`)
- JDK 17 to build

## Build & test

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

For a signed R8-shrunk release build, set:
- `SEMA_KEYSTORE_PATH`
- `SEMA_KEYSTORE_PASSWORD`
- `SEMA_KEY_ALIAS`
- `SEMA_KEY_PASSWORD`

and run:

```powershell
.\gradlew.bat assembleRelease
```

## Automated releases

Pushing a tag matching `v*` triggers `.github/workflows/release.yml`, which runs unit tests, builds the signed release APK (using GitHub Actions secrets `SEMA_KEYSTORE_BASE64`, `SEMA_KEYSTORE_PASSWORD`, `SEMA_KEY_ALIAS`, `SEMA_KEY_PASSWORD`), and publishes the APK and R8 mapping file as a GitHub Release.
