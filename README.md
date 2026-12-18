<div align="center">

<img src="assets/koe-logo.svg" width="84" alt="Koe icon" />

# Koe

Free, Groq-powered voice dictation and inline text rewriting for Android. Speak naturally in any app and insert clean text right at your cursor.

[![Download Android APK](https://img.shields.io/badge/Android-Download_APK-5E6AD2?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Praveensenpai/koe/releases/latest)
[![Releases](https://img.shields.io/badge/Release-v0.1.0-141516?style=for-the-badge&logo=github&logoColor=F7F8F8)](https://github.com/Praveensenpai/koe/releases)
[![Report Issue](https://img.shields.io/badge/Support-Report_Issue-141516?style=for-the-badge&logo=githubactions&logoColor=F7F8F8)](https://github.com/Praveensenpai/koe/issues)

</div>

---

## Features

| | Capability | What it does |
| :---: | :--- | :--- |
| <img src="https://api.iconify.design/lucide/mic.svg?color=%23828FFF" width="18" height="18" /> | **Floating Voice Bubble** | Tap for hands-free dictation or hold for push-to-talk over any app. |
| <img src="https://api.iconify.design/lucide/sparkles.svg?color=%23828FFF" width="18" height="18" /> | **Instant Cleanup & Styles** | Removes filler words, fixes self-corrections, and matches Clean, Casual, Email, or Code styles. |
| <img src="https://api.iconify.design/lucide/wand-2.svg?color=%23828FFF" width="18" height="18" /> | **Command Mode** | Highlight existing text before tapping the bubble to rewrite it in place by voice. |
| <img src="https://api.iconify.design/lucide/book-open.svg?color=%23828FFF" width="18" height="18" /> | **Personal Library** | Add custom spellings, voice snippets, and per-app style rules with JSON backup. |
| <img src="https://api.iconify.design/lucide/shield-check.svg?color=%2327A644" width="18" height="18" /> | **Bring Your Free Groq Key** | Uses your own Groq API key encrypted on device with zero subscription fees. |

---

## Showcase

| Onboarding | Home & Sandbox | Cross-App Bubble |
| :---: | :---: | :---: |
| <img src="assets/screenshots/onboarding.png" width="220" alt="Groq key onboarding screen" /> | <img src="assets/screenshots/home.png" width="220" alt="Home dashboard and dictation sandbox" /> | <img src="assets/screenshots/bubble.png" width="220" alt="Floating recording pill over messaging app" /> |

| Styles & Auto-Style | History & Re-Style |
| :---: | :---: |
| <img src="assets/screenshots/library.png" width="220" alt="Library styles and app-aware mapping" /> | <img src="assets/screenshots/history.png" width="220" alt="Dictation history and latency log" /> |

---

## Quick Start

1. **Install the APK**: Download the latest release from [GitHub Releases](https://github.com/Praveensenpai/koe/releases/latest) and open it on your Android phone (Android 8.0+).
2. **Connect Groq**: Paste a free key from [console.groq.com/keys](https://console.groq.com/keys) on the first screen.
3. **Allow 3 Permissions**: Grant Microphone, Floating Bubble overlay, and Auto Paste Accessibility (if sideloaded on Android 13+, open App Info and tap **Allow restricted settings** first).

<details>
<summary>Build from source (developers)</summary>

```bash
git clone https://github.com/Praveensenpai/koe.git
cd koe
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

</details>

---

## License

MIT — © Praveen Senpai ([@Praveensenpai](https://github.com/Praveensenpai))
