<div align="center">
   <img src="preview/readme_app_icon.svg" alt="Biblioteka icon" width="150px">
</div>

<h1 align="center">Biblioteka</h1>


<div align="center">
   <h3>Your private, offline-first reading tracker for Android and the web.</h3>
</div>

<div align="center">

[Features](#-android-20--a-native-app) • [Privacy](#-privacy) • [Tech Stack](#-tech-stack) • [Contact](#%EF%B8%8F-contact) • [License](#%EF%B8%8F-license)

</div>

<br>

![thumbnail](preview/thumbnail.png)

---

## 📱 Android 2.0 — a native app

Since version 2.0.0 the Android app in [`android/`](android) is written in **Kotlin + Jetpack Compose** (Material 3 Expressive, colours from the wallpaper or black and white). It no longer wraps the web app, and Capacitor is gone from it. The web app in the repository root (`src/`) stays as it was in 1.2.

- **Three views** — *Reading* (the current book, page, finish estimate, last 7 days), *Shelves* (drag books with your finger), *Year* (goal, months, totals)
- **Reading timer** that saves its time, a page ruler, drawn covers for books without a photo, undo everywhere, predictive back
- **Four home screen widgets** — reading now, yearly goal, read, last 7 days
- **2.2: grey top, black bottom** — on every tab the title and the main number lie on the wallpaper's soft colour, the cards on a nearly black part with rounded corners (light in the light theme)
- **2.1: works with the owner's day planner and habit app** — the current book with its page as a card, pages and reading minutes per day for goals (read-only, same signing key only)
- **Data from 1.x moves by itself** on the first start; the old storage is left untouched. JSON backups from 1.x can be restored
- **5 languages** — English, Polish, German, Spanish, French
- **No `INTERNET` permission** and no runtime permissions; minSdk 26 (Android 8.0), targetSdk 36

Dependencies (all from Google Maven / Maven Central, versions pinned in `android/gradle/libs.versions.toml`): Compose + Material 3, AndroidX activity / core / lifecycle / splashscreen, kotlinx coroutines and serialization. Tests only: JUnit, Robolectric, Roborazzi. The font is Google Sans Flex (SIL OFL 1.1), the icons are Material Symbols (Apache 2.0).

```bash
cd android
./gradlew assemblePhone            # APK
./gradlew testDebugUnitTest        # logic tests; add -PandroidAllDir=<dir with android-all> for screens, widgets and storage
```

---

## ✨ Features of the web app (1.x)

- **Three-shelf model** — *To Read*, *Reading*, *Read* — with drag-and-drop re-ordering
- **Reading session timer** — log how long you spent with a book and the page you reached
- **Statistics dashboard** — monthly progress charts, average rating and completion streaks powered by Recharts
- **Quick view & rich edit** — cover image, ISBN, rating (1–5 ★), private notes
- **Material You theming** — twelve seed colours with dynamic tonal palettes generated on-the-fly
- **Light, dark and system themes**, persisted per device
- **29 first-class languages** — English, Polish, French, German, Spanish, Italian, Portuguese, Dutch, Czech, Slovak, Slovenian, Croatian, Hungarian, Romanian, Bulgarian, Greek, Turkish, all Nordic, Baltic, Luxembourgish, Korean, Japanese and Greenlandic
- **JSON backup & restore** — one tap, using the Android share sheet or a browser file download
- **PWA-ready** — installable on any modern browser, fully offline via Workbox service worker
- **Animated, accessible UI** built with `motion/react` and `lucide-react`

---

## 🔒 Privacy

Biblioteka is built around one principle: **your data is yours alone.**

- Everything lives in `localStorage` (web) or in the app's private sandbox (Android)
- **No** account · **No** server · **No** analytics · **No** crash reporter · **No** ads
- The Android build requests **no runtime permissions**
- It can tell the owner's other apps — only those signed with the same key — which books are on the *Reading* shelf and how many pages and minutes were read on each day (read-only providers, checked by signature)
- The app makes **zero network requests** — no `INTERNET` permission declared

The full privacy policy is available in-app under *Settings → About*, translated into all 29 supported languages.

---

## 🛠 Tech Stack

| Layer | Technology |
|---|---|
| UI | React 19, TypeScript 5.8, Tailwind CSS v4 |
| Animation | Motion v12 (formerly Framer Motion) |
| Icons | lucide-react |
| Charts | Recharts 3 |
| Theming | @material/material-color-utilities |
| Drag & Drop | @hello-pangea/dnd |
| Build | Vite 6 + vite-plugin-pwa (Workbox) |
| Android | native, see above (until 1.2: Capacitor 8) |

---

## ✉️ Contact

For questions or feedback, open an issue on GitHub or reach out at
[biblioteka@damiankokot.eu](mailto:biblioteka@damiankokot.eu)

---

## ©️ License

This project is licensed under the **MIT License**. See the [`LICENSE`](LICENSE) file for details.

---

