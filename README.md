# FinPulse — Smart Personal Finance & Savings Manager

[![Download Latest APK](https://img.shields.io/badge/Download-FinPulse%20APK-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/goinganish/finplus/releases/latest/download/FinPulse-debug.apk)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-064E3B?style=for-the-badge&logo=android&logoColor=white)](#installation)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](#tech-stack)

FinPulse is an Android personal finance companion built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Firebase Firestore**. It is designed to help you save more money and make intelligent spending decisions through percentage-based budgeting, pre-purchase affordability checks, automatic expense categorization, real-time alerts, and a synced home-screen widget.

> **Direct APK Download:** [Download FinPulse-debug.apk (Latest Release)](https://github.com/goinganish/finplus/releases/latest/download/FinPulse-debug.apk)  
> **All Releases & CI Builds:** [GitHub Releases](https://github.com/goinganish/finplus/releases) · [GitHub Actions](https://github.com/goinganish/finplus/actions)

---

## Table of Contents

- [Key Features](#key-features)
- [Privacy & Security Architecture](#privacy--security-architecture)
- [Installation](#installation)
- [In-App Updates](#in-app-updates)
- [Tech Stack & Project Structure](#tech-stack--project-structure)
- [Building from Source & CI/CD Setup](#building-from-source--cicd-setup)
- [Running Firestore Security Rule Tests](#running-firestore-security-rule-tests)

---

## Key Features

### Smart Savings & Spending Intelligence
- **Monthly Safe Balance & Safe Today Cap:** View your real-time remaining monthly balance alongside a dynamically calculated daily safe-to-spend target based on days left in the month.
- **"Can I Afford This?" Purchase Advisor:** Test an impulse purchase before buying to see its exact impact on your category budget and monthly savings.
- **Skip & Save Tracker:** Choose to skip an impulse purchase inside the advisor and track the total money you kept in savings each month.
- **Live Expense Impact Preview:** While logging or editing an expense, see immediately how it affects your category usage and remaining safe balance before tapping Save.

### Income & Percentage-Based Budgeting
- **Manual & Recurring Income:** Track one-time earnings and recurring income streams (`Weekly`, `Bi-weekly`, `Monthly`, `Yearly`) with active/paused switches that automatically calculate your monthly budget base.
- **Percentage Allocation Planner:** Allocate percentages of your monthly income across customizable spending categories using interactive sliders, custom icons/colors, and a one-tap **Auto-Balance to 100%** button.
- **Category Budget Pulse:** Live progress indicators highlight categories that are healthy, approaching your warning threshold, or over budget.

### Expense Tracking & Smart Rules
- **Automatic Merchant Learning:** FinPulse learns from your categorized expenses and automatically suggests matching categories as you type future descriptions.
- **Custom Keyword Rules:** Create, enable, disable, or delete custom keyword-to-category rules directly in the Budget tab.
- **Multi-Currency Support:** Switch effortlessly between `$`, `€`, `£`, `₹`, `रु` (Nepali Rupee), and `¥`.

### Reports, Alerts & Home Screen Widget
- **Interactive Spending Reports:** Inspect spending across **Weekly**, **Monthly**, and **Custom Date Range** filters with category breakdowns and daily trend visualizations.
- **Budget Limit Push Alerts:** Set a custom warning threshold (`50%`–`95%`) to receive Android notifications when any category nears or exceeds its monthly limit.
- **Nightly Daily Report (Default 9:00 PM):** Receive a customizable nightly digest notification and in-app summary of today's spending, top category, and budget health.
- **Synced Home Screen Quick-Add Widget:** Pin the FinPulse widget to your Android home screen to monitor your **Monthly Safe Balance**, **Spent This Month**, and **Safe Today** cap, with one-tap quick expense logging and category shortcuts (`Food`, `Transport`, `Shopping`).

---

## Privacy & Security Architecture

FinPulse is built with strict per-user isolation and on-device privacy safeguards:

- **Google Sign-In & Per-User Cloud Isolation:** Authentication uses Jetpack Credential Manager with Google Sign-In. Every user's profile, incomes, categories, expenses, and smart rules live under `/users/{userId}/...` and are protected by default-deny Cloud Firestore Security Rules (`request.auth != null && request.auth.uid == userId`), preventing any user from reading, listing, modifying, or deleting another user's data.
- **Screen Privacy (`FLAG_SECURE`):** Enabled by default to hide balances in the Android Recent Apps switcher and block unauthorized screenshots or screen recordings (can be toggled in **Settings → Privacy & Data Security**).
- **Optional Device Lock:** Require your phone's PIN, pattern, or biometrics whenever FinPulse is opened or resumed from the background.
- **Private Lock-Screen Notifications:** Budget alerts and nightly reports use `VISIBILITY_PRIVATE` with generic lock-screen previews so financial amounts are never exposed on a locked phone.
- **Complete Local Wipe on Sign-Out:** Signing out synchronously clears local snapshot caches, skipped-purchase summaries, encrypted tokens, active notifications, scheduled report alarms, home-screen widget values (switching to a locked state), and Firestore's offline disk cache.
- **Hardened Storage & Network Transport:** Android cloud/local backups and device transfers are disabled (`allowBackup="false"`), cleartext HTTP traffic is blocked via `network_security_config.xml`, optional local tokens are encrypted with hardware-backed **Android Keystore (AES-256-GCM)**, error logs mask personal details, and update links are strictly validated against official `https://github.com` hosts.

---

## Installation

1. Download the latest APK on your Android device (Android 7.0 / API 24 or higher):  
   👉 **[FinPulse-debug.apk](https://github.com/goinganish/finplus/releases/latest/download/FinPulse-debug.apk)**
2. Open the downloaded `.apk` file and allow installation from your browser or files app when prompted.
3. Launch **FinPulse** and sign in with your Google account to sync your private cloud ledger.
4. *(Optional)* Go to **Settings** to enable notifications, pin the Home Screen Quick-Add Widget, choose your currency symbol, or turn on **Require Device Lock**.

---

## In-App Updates

- FinPulse automatically checks GitHub Releases for newer builds when launched (can be toggled in **Settings → App Updates**).
- Tap **Check Update** at any time to manually verify whether a newer version is available, then tap **Download** to open the official GitHub Release APK in your browser.
- Every GitHub Actions build automatically increments the app's `versionCode` and `versionName` (`1.1.<run_number>`) and signs the APK with a consistent keystore so updates install seamlessly over your existing installation without losing data.

---

## Tech Stack & Project Structure

- **UI:** Jetpack Compose, Material Design 3, adaptive `NavigationBar` (phones) & `NavigationRail` (tablets/foldables), Edge-to-Edge insets
- **Architecture:** MVVM with `ViewModel`, Kotlin Coroutines, `StateFlow`, and immutable UI state models
- **Backend & Auth:** Firebase Authentication (Google Sign-In via Jetpack Credential Manager) & Cloud Firestore
- **System Integrations:** Android `AppWidgetProvider`, `AlarmManager`, `NotificationCompat`, `KeyguardManager`, and `AndroidKeyStore`

```text
.
├── .github/workflows/build-apk.yml   # Automated Gradle APK build & GitHub Release workflow
├── firestore.rules                   # Zero-trust per-user Firestore security rules
├── firestore.test.js                 # Local Firestore emulator security test suite
├── firebase-blueprint.json           # Firestore schema blueprint
└── app/src/main/
    ├── AndroidManifest.xml           # Hardened manifest (no backup, HTTPS-only, receivers)
    ├── res/xml/                      # Network security config, backup exclusion rules, widget info
    └── java/com/example/
        ├── MainActivity.kt           # Auth gating, FLAG_SECURE, device lock, adaptive scaffold
        ├── auth/                     # Google Credential Manager sign-in & full sign-out wipe
        ├── data/                     # Firestore repository, models, smart categorizer, stores
        ├── domain/                   # Budget analytics, savings intelligence, purchase advisor
        ├── notifications/            # Private push notifications, nightly scheduler, snapshot store
        ├── security/                 # Android Keystore AES-GCM storage & privacy preferences
        ├── ui/                       # Overview, Budget, Reports, Settings screens & bottom sheets
        ├── update/                   # GitHub Releases update checker with URL allowlisting
        └── widget/                   # Synced Home Screen Quick-Add Widget provider
```

---

## Building from Source & CI/CD Setup

If you fork this repository and want to build your own signed APK:

1. **Create a Firebase Project:**
   - Enable **Firebase Authentication** (Google Sign-In provider) and **Cloud Firestore**.
   - Register your Android app package name and SHA-1 / SHA-256 signing certificate fingerprints in Firebase Console.
   - Download `google-services.json` and place it at `app/google-services.json` (git-ignored).
   - Deploy `firestore.rules` to your Firestore database.
2. **Local Build:**
   ```bash
   ./gradlew :app:assembleDebug
   ```
3. **GitHub Actions Secrets (for automated releases):**
   Add the following repository secrets under **Settings → Secrets and variables → Actions**:
   - `GOOGLE_SERVICES_JSON`: Full contents (or base64) of your `app/google-services.json`.
   - `DEBUG_KEYSTORE_BASE64`: Base64-encoded contents of your `debug.keystore` so all CI builds share the same signing fingerprint registered in Firebase.

---

## Running Firestore Security Rule Tests

Verify all authentication, schema validation, and cross-user isolation checks locally against the Firebase Firestore Emulator:

```bash
# Start the Firestore emulator on port 8085
firebase emulators:start --only firestore --project demo-no-project

# In another terminal, run the security test suite
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
