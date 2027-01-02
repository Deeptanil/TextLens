# TextLens

**Select and copy any text on your Android screen without `AccessibilityService`, Root, or background battery drain.**

Website: **[textlens.deeptanil.in](https://textlens.deeptanil.in)** | Downloads: **[GitHub Releases](https://github.com/Deeptanil/TextLens/releases)**

---

## Why TextLens?

When Google replaced Google Assistant with Gemini, the instant **"Select text"** overlay disappeared. Most third-party text grabbers use `AccessibilityService`, which causes banking, UPI, and enterprise apps to lock you out until you disable it.

TextLens solves this cleanly:
- **Zero `AccessibilityService`:** Banking and payment apps never flag or block it.
- **~0% Idle Battery:** Runs only when you trigger it.
- **Works Offline:** Uses Android's `AssistStructure` + bundled Google ML Kit Latin OCR (~20 MB signed APK).
- **Paragraph, Line, or Word Selection:** Switch between `PARA`, `LINE`, and `WORD` modes on the fly (remembers your last choice).
- **Smart Actions + Gemini:** Auto-detects URLs (`OPEN`), emails (`MAIL`), and phone numbers (`CALL`), or sends the captured screen + selected text straight to Gemini.
- **Built-in Auto-Updater:** Checks GitHub Releases daily and on use, downloads signed APKs with live progress, and cleans up old cached APKs automatically.

---

## 3 Ways to Trigger TextLens

1. **Quick Settings Tile (Keep Gemini as Default Assistant):**
   - Swipe down your status bar and tap **TextLens**.
   - **Capture mode:** Takes a screenshot directly. *(Optional: run the one-time ADB command below to skip Android's capture dialog.)*
   - **Screenshot mode:** Reads a screenshot you just took (last 30s) or works with **Share -> TextLens** from any screenshot.
2. **Home Screen Widget (`TextLens` or `TextLens (1x1)`):**
   - Tap the monochrome widget on your home screen to pick the exact app you want to grab text from (Android 14+).
3. **Default Digital Assistant:**
   - Set TextLens as your system Digital Assistant for instant 1-gesture capture on any screen, with 1-tap **Ask Gemini** whenever you want Gemini.

---

## Quick Setup

1. Download the latest signed APK from **[Releases](https://github.com/Deeptanil/TextLens/releases)** (or **[textlens.deeptanil.in](https://textlens.deeptanil.in)**).
2. Open **TextLens** and follow the **Setup** checklist (`01` to `05`).
3. *(Optional)* **Skip the Android Screen Capture Dialog via ADB (No Root):**
   Run this once from your computer while your phone is connected via ADB:
   ```bash
   adb shell appops set com.deeptanil.textgrabber PROJECT_MEDIA allow
   ```
   TextLens automatically detects this in Settings and shows `Instant capture (ADB): Active`.

### OEM Reliability Tips
- **Samsung (One UI):** Settings -> Apps -> TextLens -> Battery -> **Unrestricted**.
- **Xiaomi / HyperOS:** Settings -> Apps -> TextLens -> enable **Autostart** and **Display pop-up windows while running in the background**.

---

## Versioning Policy

- `x.x.1` (Patch): Minor updates, small improvements, and bug fixes.
- `x.1.x` (Minor): Major feature updates, new UI, or new screens.
- `1.x.x` (Major): Milestone releases.
- `-beta` / `-beta.N`: Pre-release test builds (enable **Include pre-releases (-beta)** in app settings).
