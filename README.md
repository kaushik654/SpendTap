<div align="center">

# SpendTap

**Offline-first Android receipt tracker & bill splitter for Rapido, Uber, Zomato, and Swiggy.**

No cloud. No ads. No `INTERNET` permission. Hardware-backed encryption.

![Version](https://img.shields.io/badge/version-2.0-5545d7?style=flat-square)
![Android](https://img.shields.io/badge/Android-12%2B%20(API%2031--36)-3ddc84?style=flat-square&logo=android&logoColor=white)
![Offline](https://img.shields.io/badge/INTERNET%20permission-none-207253?style=flat-square)
![Encryption](https://img.shields.io/badge/encryption-AES--256--GCM-202448?style=flat-square)

</div>

---

## App Preview

> Rendered directly from SpendTap's actual UI stylesheet and scripts using sample demo data (no real financial data is stored in this repository).

| Overview (Dark) | Receipts (Dark) | Offline Splits (Dark) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/overview-dark.png" width="240" alt="Spending overview dark mode" /> | <img src="docs/screenshots/receipts-dark.png" width="240" alt="Receipts grouped by month dark mode" /> | <img src="docs/screenshots/splits-dark.png" width="240" alt="Offline bill splits and WhatsApp share" /> |

| Overview (Light) | Scan History (Light) |
| :---: | :---: |
| <img src="docs/screenshots/overview-light.png" width="240" alt="Spending overview light mode" /> | <img src="docs/screenshots/scan-light.png" width="240" alt="Scan history app picker light mode" /> |

---

## Key Features

- **Offline Receipt Scanning** (Android Accessibility + on-device ML Kit OCR fallback)
  - **Rapido** — Structured ride-card parsing (`Receipt.Orders`); cancelled rides never drop neighboring completed rides.
  - **Uber** — Pairs stacked `Month` + `Day` (+ optional `Year`) badges from the Activity tree (`Receipt.Trips`), with on-device OCR fallback if text nodes are hidden.
  - **Zomato** — Structural order-card scoping (`Receipt.Orders`); excludes `Item total` / `Sub total` from colliding with `Grand total` and ignores possessive dates like `"Today's Special"`.
  - **Swiggy** — Automatically falls back to on-device ML Kit OCR (`Receipt.VisualOrders`) when Android `accessibilityDataSensitive` hides the view tree, with a pixel-level `₹` glyph classifier (`isRupeeGlyph`) that fixes `₹ → 7` / `₹ → R` misreads in both light and dark mode.
- **Review Before Saving** — Check every scanned entry before committing, with **Select all / Clear selection**, duplicate detection, and **Skip duplicates**.
- **Built-in Offline Bill Splitter (`Splits`)** — Add friends, split any completed receipt or standalone bill **equally** (exact integer-paisa math; payer absorbs remainder paise) or with **custom amounts**, track net running balances, **Settle up** in one tap, optionally update your SpendTap receipt to your share, and share clean summaries directly to **WhatsApp** via Android `ACTION_SEND`.
- **Smart Summary** — Instant, deterministic on-device insights: top app & percentage share, average purchase, largest expense, weekend vs weekday share, month-over-month delta, pending split balances, and one-tap **Share**.
- **Theme Support** — Crisp **Light**, **Dark**, and **System** modes synced between the native unlock screen and the WebView.

---

## Security & Privacy Architecture

| Layer | Protection |
| --- | --- |
| **Network isolation** | `android.permission.INTERNET` is explicitly stripped via `tools:node="remove"`. (ML Kit transitively declares `ACCESS_NETWORK_STATE`, which cannot open network connections without `INTERNET`.) |
| **Encryption at rest** | Receipts (`ledger`) and splits (`splits`) are encrypted separately in `getNoBackupFilesDir()` using **Android Keystore AES-256-GCM** (`setUnlockedDeviceRequired(true)`). |
| **Authentication** | `BiometricPrompt` (biometrics or device credential) required on every launch and resume; WebView is destroyed and key nulled on `onStop()`. |
| **Screen & tap protection** | `FLAG_SECURE`, `HIDE_OVERLAY_WINDOWS`, `filterTouchesWhenObscured(true)`, `allowBackup="false"`, and autofill disabled on the host frame. |
| **Hardened WebView** | `setBlockNetworkLoads(true)`, `setDomStorageEnabled(false)`, file/content access disabled, strict `default-src 'none'` CSP, and local asset allowlist (`https://spendtap.invalid/`). |
| **Minimal scanning** | History reader is scoped strictly to Rapido, Uber, Zomato, and Swiggy, runs only while actively scanning, stops on lock/timeout, and can be disabled any time. |

---

## Project Structure

```text
SpendTap/
├── AndroidManifest.xml          # Permissions, queries, Activity & AccessibilityService
├── src/
│   ├── SpendTapActivity.java    # Keystore AES-GCM storage, BiometricPrompt, WebView bridge
│   ├── UnlockScreen.java        # Native lock screen with vector sun/moon switcher
│   ├── HistoryReader.java       # AccessibilityService + floating pill overlay
│   ├── Receipt.java             # Parsers (Orders, Trips, VisualOrders) + ₹ glyph check
│   └── UberOcr.java             # On-device ML Kit OCR fallback (API 34+)
├── assets/
│   ├── index.html               # Strict-CSP WebView shell
│   ├── spendtap.css             # Responsive light/dark styling
│   └── spendtap.js              # SPA (Overview, Receipts, Splits, Scan, Review)
├── res/                         # Icon, strings, accessibility service config
├── ocr-dependencies/            # Gradle 8.14.5 release build config (ML Kit OCR)
├── build.ps1                    # Runs tests, builds signed APK, verifies signature
├── fetch-ocr.ps1                # Gradle wrapper/SDK helper & keystore bootstrap
├── ReceiptTest.java             # Java parser & glyph unit tests
├── spendtap.test.js             # Node.js UI, math, archive & split tests
└── docs/screenshots/            # Demo-data UI previews
```

---

## Build & Test

Requires **Windows PowerShell**, **JDK 22**, **Android SDK Platform 36.1**, **Build Tools 36.1.0**, **Gradle 8.14.5**, and **Node.js**.

```powershell
# Run JS + Java tests, build the OCR-enabled release APK, and verify signature
.\build.ps1 -Test

# Or build only the APK
.\fetch-ocr.ps1 -Build
```

Set `ANDROID_HOME` and `JAVA_HOME`, or pass `-AndroidSdk` and `-Jdk`. On first build, a local RSA-3072 signing key (`spendtap.jks` + `spendtap.pass`) is generated automatically. **Keep your signing key and password private** — both are excluded by `.gitignore`, and the same key is required to update an existing install without wiping encrypted data.

## Installing Releases

Download `SpendTap.apk` from the **Releases** tab on GitHub (APKs are kept out of git history and attached as release assets).

1. Install `SpendTap.apk` and unlock with fingerprint or screen lock.
2. Open **Scan → Open Accessibility settings** and enable **SpendTap history reader** under Installed apps.
3. Pick an app, open its history screen (`My Rides`, `Activity`, `Your Orders`, or `Orders`), tap **Start here**, scroll, and tap **Review**.

## Contributing

SpendTap is open for any contributions! Whether it's bug fixes, support for more apps, parser improvements, UI tweaks, documentation updates, or new ideas, feel free to open an issue or submit a pull request.

## Special Thanks

Special thanks to **Udit**, **Harsh**, **Bipin**, and **Virendra**.

## Author

Built by [@kaushik654](https://github.com/kaushik654).
