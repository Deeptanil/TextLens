# TextLens

A lightweight, minimal monochrome Android Digital Assistant app (Kotlin + Jetpack Compose) that brings back instant **"Select text"** / **"Search screen"** functionality—without using `AccessibilityService`, Root, Shizuku, or background polling.

## Why TextLens?
- **Zero `AccessibilityService`:** Banking, UPI, and payment apps will never detect or block it.
- **Three Ways to Trigger:**
  1. **Quick Settings Tile (Keep Gemini as Assistant):** Swipe down the status bar and tap **TextLens** to collapse the shade and capture the visible screen (or grab your latest screenshot).
  2. **Home Screen Widget (App Picker):** Tap the monochrome **TextLens** widget on your home screen to pick the exact app you want to capture text from.
  3. **Default Digital Assistant:** Set TextLens as your system Digital Assistant for instant 1-gesture capture.
- **~0% idle battery drain:** Only runs when triggered.
- **Dual Text Extraction & Line/Word Toggle:** Combines Android `AssistStructure` with fast, downscaled offline **Google ML Kit Text Recognition**, plus live `LINE` / `WORD` granularity switching.
- **Smart Entity Actions & Monochrome Overlay:** Tap or drag to select text, auto-detect URLs, emails, and phone numbers (`OPEN`, `MAIL`, `CALL`), `SHARE`, `COPY ALL`, `SEARCH`, or 1-tap `GEMINI`.
- **Guided Setup & Built-in Auto-Updater:** Clean onboarding checklist, monochrome permission dialogs, daily GitHub Releases check (with `-beta` opt-in), local APK caching, and automatic cleanup of obsolete APKs.

## Setup
1. Install the latest signed APK from [Releases](https://github.com/Deeptanil/TextLens/releases).
2. Complete the guided **Setup** screen (set **TextLens** as Default Digital Assistant, allow notifications/installs/unrestricted battery as desired).
3. **OEM Tips:**
   - **Samsung (One UI):** Settings → Apps → TextLens → Battery → **Unrestricted**.
   - **Xiaomi / HyperOS:** Enable **Autostart** and **Display pop-up windows while running in the background**.

## Versioning Policy
- `x.x.1` (Patch): Minor updates, small improvements, and bug fixes.
- `x.1.x` (Minor): Major feature updates, new UI, or new screens.
- `1.x.x` (Major): Breaking or milestone releases (explicitly requested).
- `-beta` / `-beta.N`: Published as GitHub **pre-releases** (opt-in inside app settings).
