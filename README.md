# Recoup

**Recoup** is a cross-platform (**Android, iOS, and Web**) credit card benefits and annual fee recoupment tracker built with **Kotlin Multiplatform** and **Compose Multiplatform**. It helps cardholders stay on top of monthly, quarterly, semi-annual, annual, and multi-year statement credits — designed with a calm, modern paper-and-coupon-book aesthetic.

> **Live Web Demo:** [https://recoup-web-891094541287.us-west1.run.app](https://recoup-web-891094541287.us-west1.run.app)

---

## Screenshots

| Tracker (Paper Theme) | 1-Tap Coupon Stamp | Polaroid Card Stack | Card Detail Scorecard | Web Auth |
| :---: | :---: | :---: | :---: | :---: |
| <img src="qa_screenshots/paper_01_tracker.png" width="180" alt="Tracker screen" /> | <img src="qa_screenshots/paper_02_stamped.png" width="180" alt="Stamped coupon tracker" /> | <img src="qa_screenshots/paper_03_cards.png" width="180" alt="Polaroid cards stack" /> | <img src="qa_screenshots/paper_04_card_detail.png" width="180" alt="Card detail scorecard" /> | <img src="qa_screenshots/web_paper_01_auth.png" width="180" alt="Web sign-in screen" /> |

---

## Features

- **Modern Stationery / Coupon-Book UI:** Dot-grid notebook paper theme (**Paper** light default + **Night Desk** dark mode + **System**), polaroid-framed geometric look-alike cards with translucent washi tape (no trademarked bank logos), ticket-stub coupons with perforated dividers and animated `REDEEMED` stamps, and rounded index-tab navigation.
- **Verified Late-2026 Card Catalog:** 10 major US rewards cards (110 total credits & perks) including Chase Sapphire Reserve ($795), Amex Platinum Personal ($895), Amex Gold ($325), Capital One Venture X ($395), Amex Business Platinum ($895), Chase Sapphire Preferred ($95), Hilton Honors Aspire ($550), Marriott Bonvoy Brilliant ($650), Delta SkyMiles Reserve ($650), and Amex Blue Cash Preferred ($95) — plus full support for custom cards and custom benefits.
- **Accurate Recoupment Math:**
  - **Cardmember Anniversary Year** (default) with a 1-tap toggle to **Calendar Year**
  - **Dual Valuation:** Tracks **Face Value** by default with optional per-benefit **Personal Valuation** overrides scaled proportionally for partial redemptions
  - Effective annual fee adjustments for **Authorized User fees** and **retention offers**
  - **Multi-year credits** (e.g., Global Entry / TSA PreCheck) amortized across their cycle by default, with a full-year toggle
  - Irregular monthly rules (e.g., Amex Platinum's $15/mo + $35 Dec Uber Cash) and leap-year-safe anniversary windows
- **"Click to Learn More" Benefit Guides:** Every benefit includes numbered *How to Trigger It* steps, qualifying merchants, *Fine Print & Gotchas*, official issuer terms/enrollment links, live reset countdown, partial-amount logging, enrollment toggle, past redemption history, personal notes, and hide/restore controls.
- **Use It or Lose It Feed + `.ics` Export:** Urgency-sorted feed of expiring unused credits with 1-tap check-off and RFC 5545 `.ics` calendar reminder exports.
- **Household (Player 2) Support:** Multi-cardholder profile tags (`Me`, `Player 2`, custom) with portfolio-wide filtering and support for duplicate cards.
- **Auth & Offline-First Cloud Sync:** Email/Password sign-up/sign-in, Google Sign-In (Firebase Auth JS popup on Web), and **Guest / Demo Mode** with lossless guest-to-account migration backed by Cloud Firestore (`recoup-db`) and per-platform local persistence (`SharedPreferences` / `NSUserDefaults` / `localStorage`).

---

## Architecture & Tech Stack

```
recoup/
├── shared/
│   └── src/
│       ├── commonMain/kotlin/com/recoup/app/
│       │   ├── domain/model/        # Immutable @Serializable domain models
│       │   ├── domain/engine/       # ResetCycleEngine, RecoupmentCalculator, ExpiringSoonEngine, IcsCalendarExporter
│       │   ├── data/catalog/        # Curated2026Catalog (10 cards, 110 benefits & perks)
│       │   ├── data/firebase/       # Ktor REST clients for Firebase Auth & Cloud Firestore
│       │   ├── data/repository/     # Offline-first Auth, Portfolio, and Catalog repositories
│       │   ├── state/               # RecoupUiContract & RecoupViewModel (StateFlow)
│       │   ├── platform/            # expect declarations (storage, URLs, .ics export, Google Sign-In)
│       │   └── ui/                  # Compose Multiplatform theme, components, and all 8 screens
│       ├── androidMain/             # SharedPreferences, Intent URL opener, cacheDir .ics exporter
│       ├── iosMain/                 # MainViewController, NSUserDefaults, UIActivityViewController
│       ├── jsMain/                  # ComposeViewport, localStorage, Blob .ics download, Firebase JS popup
│       └── commonTest/              # Shared unit & Ktor MockEngine tests
├── androidApp/                      # Android launcher activity, R8 release config & ProGuard rules
├── iosApp/                          # Xcode project shell (SwiftUI host for Shared framework)
├── firebase/                        # Firestore security rules, indexes, and emulator config
├── web-deploy/                      # Zero-dependency Node.js static server for Cloud Run
└── docs/catalog_2026_spec.json      # Source specification for the verified late-2026 catalog
```

- **Shared UI & Logic:** Kotlin 2.1.0, Compose Multiplatform 1.7.3 (Material 3), `kotlinx-coroutines`, `kotlinx-serialization-json`, `kotlinx-datetime`
- **Networking & Backend:** Ktor Client 3.0.3 (REST), Firebase Authentication, Cloud Firestore Enterprise (`recoup-db`)
- **Hosting:** Google Cloud Run (serverless HTTPS container running `web-deploy/server.js`)
- **AI-Assisted Workflow:** Built and verified using multi-agent orchestration and autonomous build-test-fix loops in **Google Antigravity**, with UI concept iteration in **Google Stitch**.

---

## Testing & Verification

- **102 / 102 automated tests passing** across Android Debug (`34/34`), Android Release (`34/34`), and Headless Chrome JS (`34/34`) covering cadence math, leap-year boundaries, dual valuation, catalog integrity, Ktor REST mocks, guest-to-account migration, and ViewModel flows.
- **Verified on Android Emulator (API 35)** across 9 end-to-end user journeys with 0 fatal crashes.
- **Verified on Web (Playwright Chromium)** across desktop and mobile viewports with 0 console/page errors.
- **Hardening highlights caught during verification:**
  - Fixed a Firestore security rules path mismatch for `/users/{uid}/portfolio/{docId}`
  - Fixed multi-year credit partial-input double-amortization in `BenefitDetailSheet`
  - Resolved an emulator cold-start ANR by replacing per-frame dot-grid `drawCircle` loops with `drawWithCache` + a single batched `drawPoints` call
  - Enabled R8 minification and resource shrinking (with `kotlinx.serialization` keep rules), cutting the Android release APK from **18 MB → 1.6 MB**

---

## Build & Run

### Run All Shared Tests (Android JVM + Headless Chrome JS)
```bash
CHROME_BIN=/usr/bin/google-chrome ./gradlew :shared:allTests
```

### Android
```bash
./gradlew :androidApp:assembleDebug
# Compact R8-minified APK (signed with debug keystore for sideloading)
./gradlew :androidApp:assembleRelease
```

### Web (JS / Skiko)
```bash
./gradlew :shared:jsBrowserDevelopmentExecutableDistribution
# Output: shared/build/dist/js/developmentExecutable/
```

### iOS (macOS + Xcode required)
Open `iosApp/iosApp.xcodeproj` in Xcode (JDK 17/21 required for the `:shared:embedAndSignAppleFrameworkForXcode` Gradle build phase) and run on Simulator or device.

---

## Disclaimer

Recoup is an independent personal finance tracking tool and is not affiliated with, endorsed by, or sponsored by Chase, American Express, Capital One, Hilton, Marriott, Delta, or any card issuer. Card benefit terms are subject to change; always verify current terms with your issuer.
