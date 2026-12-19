# Gemini Fixer

A lightweight Chrome/Chromium extension for customizing **gemini.google.com** with separate **English** and **Bangla** local PC fonts, independent font sizes, line height, and custom themes (**Sepia** and **Midnight Dark**).

## Features

- **Separate English & Bangla Fonts**: Type any font name installed on your PC. The extension checks your installed system fonts (`chrome.fontSettings`) with autocomplete and a live **Installed / Not on PC** indicator, and only applies fonts that are actually available on your computer.
- **Independent Font Sizes**: Adjust English (`12px–28px`) and Bangla (`12px–32px`) sizes separately using CSS `@font-face` `unicode-range` + `size-adjust`, so mixed English and Bangla paragraphs scale cleanly without breaking headings, code blocks, or icons.
- **Themes**:
  - **Default** — Gemini's native theme
  - **Sepia** — Warm, paper-like theme for comfortable long reading
  - **Midnight Dark** — Deep OLED-friendly midnight navy dark theme
- **Live Preview & Instant Updates**: See changes in the popup preview and directly on open `gemini.google.com` tabs without reloading.

## Installation (Chrome / Brave / Edge / Arc)

1. Open `chrome://extensions/` in your browser.
2. Enable **Developer mode** (toggle in the top-right corner).
3. Click **Load unpacked**.
4. Select this folder (`Gemini Fixer`).
5. Open [gemini.google.com](https://gemini.google.com) and click the **Gemini Fixer** icon in your toolbar.

## Android App (`android-app/`)

A standalone Android WebView app modeled after `Mutual Fund Portal Fix/android-app` that loads `https://gemini.google.com/app` with full Google Sign-In support and all Gemini Fixer features built in:

- **Google Login Ready**: Uses a Chrome-compatible User-Agent (stripping `; wv`) with persistent cookies so you can sign in to your Google account directly inside the app.
- **Floating `Aa` Quick-Settings Button**: Draggable edge-snapping button that opens the native Gemini Fixer settings sheet over Gemini with instant live updates.
- **Themes & System Bars**: Switch between **Default**, **Sepia**, and **Midnight Dark** — Android's status bar and navigation bar automatically match the active theme.
- **Custom `.ttf` / `.otf` Font Import**: Import any English or Bangla font file (e.g., Kalpurush, SolaimanLipi, Hind Siliguri, Inter) from phone storage; served via a same-origin WebView interceptor so Gemini's CSP never blocks it.
- **Voice, Uploads & Downloads**: Supports microphone input, image/file attachments, and file downloads.

### Building the APK

- **GitHub Actions**: Push to a GitHub repo with `.github/workflows/build-apk.yml` to automatically build, sign, and publish `Gemini-Fixer.apk`.
- **Local Gradle**: Open `android-app/` in Android Studio or run `gradle assembleRelease` inside `android-app/` (requires JDK 17+ and Android SDK 35).
