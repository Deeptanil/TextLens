# TextGrabber

A lightweight, minimal monochrome Android Digital Assistant app (Kotlin + Jetpack Compose) that brings back instant **"Select text"** / **"Search screen"** functionality—without using `AccessibilityService`, Root, Shizuku, or background polling.

## Why TextGrabber?
- **Zero `AccessibilityService`:** Banking, UPI, and payment apps will never detect or block it.
- **~0% idle battery drain:** Only runs when invoked via your system Assistant gesture.
- **Dual Text Extraction & Line/Word Toggle:** Combines Android `AssistStructure` with fast, downscaled offline **Google ML Kit Text Recognition**, plus live `LINE` / `WORD` granularity switching.
- **Smart Entity Actions & Monochrome Overlay:** Tap or drag to select text, auto-detect URLs, emails, and phone numbers (`OPEN`, `MAIL`, `CALL`), `SHARE`, `COPY ALL`, `SEARCH`, or 1-tap `GEMINI`.
- **Guided Setup & Built-in Auto-Updater:** Clean onboarding checklist, monochrome permission dialogs, daily GitHub Releases check (with `-beta` opt-in), local APK caching, and automatic cleanup of obsolete APKs.

## Setup
1. Install the latest signed APK from [Releases](https://github.com/Deeptanil/TextGrabber/releases).
2. Complete the guided **Setup** screen (set **TextGrabber** as Default Digital Assistant, allow notifications/installs/unrestricted battery as desired).
3. **OEM Tips:**
   - **Samsung (One UI):** Settings → Apps → TextGrabber → Battery → **Unrestricted**.
   - **Xiaomi / HyperOS:** Enable **Autostart** and **Display pop-up windows while running in the background**.

## Versioning Policy
- `x.x.1` (Patch): Minor updates, small improvements, and bug fixes.
- `x.1.x` (Minor): Major feature updates, new UI, or new screens.
- `1.x.x` (Major): Breaking or milestone releases (explicitly requested).
- `-beta` / `-beta.N`: Published as GitHub **pre-releases** (opt-in inside app settings).
