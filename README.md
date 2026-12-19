<div align="center">

<img src="assets/koe-logo.svg" width="80" alt="Koe" />

# Koe

Speak naturally in any Android app. Koe turns your voice into clean, ready-to-send text right at your cursor.

<br />

<a href="https://github.com/Praveensenpai/koe/releases">
  <img src="assets/download.svg" alt="Download" />
</a>

<br /><br />

[![Latest Release](https://img.shields.io/github/v/release/Praveensenpai/koe?include_prereleases&style=for-the-badge&label=Version&color=141516&labelColor=0F1011&logo=github&logoColor=F7F8F8)](https://github.com/Praveensenpai/koe/releases)
[![Android](https://img.shields.io/badge/Android-8.0+-141516?style=for-the-badge&logo=android&logoColor=27A644)](https://github.com/Praveensenpai/koe/releases)
[![Issues](https://img.shields.io/badge/Support-Report_Issue-141516?style=for-the-badge&logo=githubactions&logoColor=828FFF)](https://github.com/Praveensenpai/koe/issues)

</div>

---

## <img src="https://api.iconify.design/lucide/sparkles.svg?color=%23828FFF" width="18" height="18" align="absmiddle" /> Why Koe

| | Feature | What it does |
| :---: | :--- | :--- |
| <img src="https://api.iconify.design/lucide/mic.svg?color=%23828FFF" width="17" height="17" /> | **Floating Voice Bubble** | Tap once for hands-free dictation or hold to speak anywhere; gently shrinks when idle. |
| <img src="https://api.iconify.design/lucide/wand-2.svg?color=%23828FFF" width="17" height="17" /> | **Clean Text Automatically** | Removes filler words, resolves mid-sentence changes, and formats spoken lists. |
| <img src="https://api.iconify.design/lucide/languages.svg?color=%23828FFF" width="17" height="17" /> | **Multi-Language & Scripts** | Mix languages freely, including Romanized Hinglish and Kanglish alongside Auto detection. |
| <img src="https://api.iconify.design/lucide/pen-line.svg?color=%23828FFF" width="17" height="17" /> | **Rewrite in Place** | Select existing text and speak an instruction to edit it directly. |
| <img src="https://api.iconify.design/lucide/book-open.svg?color=%23828FFF" width="17" height="17" /> | **Personal Shortcuts** | Save custom spellings, voice snippets, and per-app writing styles. |

---

## <img src="https://api.iconify.design/lucide/smartphone.svg?color=%23828FFF" width="18" height="18" align="absmiddle" /> Showcase

| Home & Sandbox | Floating Bubble | Styles & Apps | History |
| :---: | :---: | :---: | :---: |
| <img src="assets/screenshots/home.png" width="185" alt="Home screen" /> | <img src="assets/screenshots/bubble.png" width="185" alt="Floating bubble over app" /> | <img src="assets/screenshots/library.png" width="185" alt="Styles and app mapping" /> | <img src="assets/screenshots/history.png" width="185" alt="History screen" /> |

---

## <img src="https://api.iconify.design/lucide/download.svg?color=%23828FFF" width="18" height="18" align="absmiddle" /> Install

1. **Download & Open**: Tap **Download** above (or visit [Releases](https://github.com/Praveensenpai/koe/releases)) and install it on Android 8.0+.
2. **Finish Quick Setup**: Paste a free Groq API key during first launch so speech recognition stays 100% free with zero subscriptions.
3. **Allow 3 Permissions**: Enable Microphone, Floating Bubble, and Auto Paste (on Android 13+, open App Info -> **Allow restricted settings** if prompted).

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
