<div align="center">
  <img src="assets/og-image.png" alt="KabirUI — Free Privacy-First Android Launcher" width="100%" />

  <h1>KabirUI</h1>
  <p>
    <strong>A free, privacy-first Android launcher built with Jetpack Compose.</strong><br />
    No ads. No trackers. Just your home screen.
  </p>

  <p>
    <a href="https://play.google.com/store/apps/details?id=com.kabirinvents.kabirlauncher"><strong>Get it on Google Play</strong></a> ·
    <a href="https://kabirui.kabirinvents.com"><strong>Website</strong></a> ·
    <a href="https://kabirinvents.com"><strong>KabirInvents</strong></a> ·
    <a href="https://ko-fi.com/Q6L6265ON7"><strong>Support on Ko-fi</strong></a>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-0A0F0D?style=flat-square&logo=android&logoColor=D5E8BE" alt="Android" />
    <img src="https://img.shields.io/badge/Built%20with-Jetpack%20Compose-0A0F0D?style=flat-square&logo=jetpackcompose&logoColor=BCDFF2" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/License-Apache%202.0-0A0F0D?style=flat-square" alt="Apache 2.0 License" />
    <img src="https://img.shields.io/badge/Ads%20%26%20Trackers-None-0A0F0D?style=flat-square" alt="No Ads or Trackers" />
  </p>

  <p>
    <a href="https://ko-fi.com/Q6L6265ON7"><img src="https://ko-fi.com/img/githubbutton_sm.svg" alt="ko-fi" /></a>
  </p>
</div>

---

**KabirUI** is an individual open-source project by **Kabir Gagneja** ([kabirinvents.com](https://kabirinvents.com)). This repository hosts both the **Android launcher** (`android/`, currently on `beta` for `6.0.0`) and the **landing page + wallpaper & update API** (`kabirui.kabirinvents.com`, deployed from `main`).

## Highlights

- **58 Clock Faces & 58 Battery Designs** — Mix and match minimal, expressive widgets across your home screen.
- **93 Curated Wallpapers** — *Dusk* is built in, with 92 additional scenes (plus 10 bundled AMOLED space scenes) available in 720p, 1080p, 2K, and 4K WebP.
- **Today Page** — A personal side page one swipe away for weather, calendar, headlines, tasks, photos, and quick info.
- **Home Modes** — Separate layouts, wallpapers, and styles for work, home, or focus—switched manually or on a schedule.
- **Universal Font & Adaptive Home** — Carry one typeface across KabirUI and surface useful apps based on on-device launches.
- **Privacy-First Search & 25+ Languages** — Search locally on your phone, use web search by default, or pick a contact with Android's system contact picker.

---

## Repository Structure

| Path / Branch | Purpose |
| --- | --- |
| `main` branch | Live website (`kabirui.kabirinvents.com`), API, wallpaper catalog, and `version.json` (`5.2.0` live). |
| `beta` branch | `6.0.0` Android app (`android/`) + website and API. |
| [`android/`](android/) | Full Android Studio / Gradle project (Jetpack Compose). |
| [`api/`](api/) & [`tests/`](tests/) | Vercel serverless feedback API ([`api/feedback.js`](api/feedback.js)) and Node.js test suite. |
| [`wallpapers/`](wallpapers/) & [`wallpapers.json`](wallpapers.json) | Wallpaper WebP assets and catalog metadata. |
| [`version.json`](version.json) | Live release metadata served at `/api/version`. |

---

## Building the Android App (`beta` branch)

Requires Android SDK 37 and JDK 21:

```bash
cd android
./gradlew :app:assembleDebug
```

Release builds read optional signing credentials (`KABIR_RELEASE_STORE`, `KABIR_RELEASE_STORE_PASSWORD`, `KABIR_RELEASE_ALIAS`, `KABIR_RELEASE_KEY_PASSWORD`) from environment variables or `~/.gradle/gradle.properties`.

Run the feedback API tests from the repo root:

```bash
node --test tests/feedback-api.test.js
```

---

## Website & API

Hosted on Vercel from `main` ([`vercel.json`](vercel.json)):

| Endpoint | Source | Description |
| --- | --- | --- |
| `GET /api/wallpapers` | [`wallpapers.json`](wallpapers.json) | Complete catalog, categories, resolutions (720p–4K), dimensions, byte sizes, and URLs. |
| `GET /api/categories` | [`categories.json`](categories.json) | Wallpaper categories. |
| `GET /api/features` | [`features.json`](features.json) | Featured launcher capabilities and previews. |
| `GET /api/version` | [`version.json`](version.json) | Current launcher release metadata (`versionCode`, notes, update policy). |
| `POST /api/feedback` | [`api/feedback.js`](api/feedback.js) | Anonymous ratings and bug reports (see [`FEEDBACK_SETUP.md`](FEEDBACK_SETUP.md)). |

---

## Brand & Release Notes (Maintainers)

<details>
<summary>Brand palette, asset guidelines, and release checklist</summary>

### Brand Palette & Assets
- **Colors:** Pine `#0A0F0D`, App Surface `#101614`, Cream `#F4F6F3`, Mint `#D5E8BE`, Blue `#BCDFF2` — keep site tokens aligned with `FocusedUi.kt` and `IconFeatures.kt`.
- **Icons:** Use `assets/kabirui-mark.png` for favicon, home-screen, and compact header-icon slots; retain `assets/kabirui-icon.png` as the original wordmark artwork.
- **Ko-fi:** Keep Ko-fi as a direct user-opened link rather than embedding its widget so visitors aren't tracked until they choose to open it.
- **Catalog Sync:** Keep the Android wallpaper test fixture synchronized with `wallpapers.json` when modifying the catalog.

### Release Checklist (`version.json`)
- The Android launcher compares numeric `versionCode` against the installed build, showing a dismissible banner (`importance: "normal"`) or delayed popup (`importance: "important"` after `popupAfterDays`, reminding after `popupReminderDays`).
- Update `versionName`, increment `versionCode`, and set `publishedAtMillis` and `releaseNotes` in [`version.json`](version.json).
- Set `updateUrl` to the official HTTPS download page (when blank, the notice appears without an Update button).
- Update `versionName` and `versionCode` in `android/app/build.gradle.kts` to match, and publish the signed build.

</details>

---

## Support & Links

[![ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/Q6L6265ON7)

- **Website:** [kabirui.kabirinvents.com](https://kabirui.kabirinvents.com)
- **More Projects:** [kabirinvents.com](https://kabirinvents.com)
- **Instagram:** [@kabir_invents](https://instagram.com/kabir_invents)
- **Email:** kabirinvents@kabirinvents.com
- **License:** [Apache License 2.0](LICENSE)
