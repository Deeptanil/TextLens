# TextGrabber

A lightweight, standalone Android Digital Assistant app (Kotlin + Jetpack Compose) that brings back the classic Google Assistant **"Select text"** / **"Search screen"** experience—without using `AccessibilityService`, Root, Shizuku, or background polling.

## Why TextGrabber?
- **Zero `AccessibilityService`:** Banking, UPI, and payment apps will never detect or block it.
- **~0% idle battery drain:** Only runs when invoked via your system Assistant gesture.
- **Dual Text Extraction:** Combines Android `AssistStructure` (native view text) with offline **Google ML Kit Text Recognition** (text in images, WebViews, Flutter apps, and unselectable UI).
- **Classic Assistant UI:** Interactive tap/drag text selection, **Copy all**, **Search**, and a 1-tap **Ask Gemini** button.
- **Built-in Auto-Updater:** Checks GitHub Releases daily (or on app use), caches the latest signed APK locally, notifies you when ready to install, and cleans up obsolete cached APKs automatically.

## Setup
1. Install the latest signed APK from [Releases](https://github.com/Deeptanil/TextGrabber/releases).
2. Open **TextGrabber** and tap **Set as Default Assistant**.
3. **OEM Tips:**
   - **Samsung (One UI):** Settings → Apps → TextGrabber → Battery → **Unrestricted**.
   - **Xiaomi / HyperOS:** Enable **Autostart** and **Display pop-up windows while running in the background**.

## Versioning Policy
- `x.x.1` (Patch): Minor updates, small improvements, and bug fixes.
- `x.1.x` (Minor): Major feature updates, new UI, or new screens.
- `1.x.x` (Major): Breaking or milestone releases (explicitly requested).
- `-beta` / `-beta.N`: Published as GitHub **pre-releases** (opt-in inside app settings).
