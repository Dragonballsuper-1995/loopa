<div align="center">
  <br>
  <img src="website/assets/logo.svg" width="210" alt="Loopa Logo">

  <h3>Track every movie, TV series, and anime you watch across Android and Web, with AI vibe search and real-time cloud sync.</h3>

  [![Release V3.4](https://img.shields.io/badge/Release-V3.4-CA94FF?style=for-the-badge&logo=github&logoColor=150821&labelColor=260738)](https://github.com/Dragonballsuper-1995/loopa/releases/tag/V3.4)
  [![Android](https://img.shields.io/badge/Android-Kotlin_%C2%B7_Compose-CA94FF?style=for-the-badge&logo=android&logoColor=150821&labelColor=260738)](#quick-start)
  [![Web PWA](https://img.shields.io/badge/Web-PWA_%C2%B7_Zero_Bundler-CA94FF?style=for-the-badge&logo=html5&logoColor=150821&labelColor=260738)](#quick-start)
  [![Backend](https://img.shields.io/badge/Backend-Supabase_%C2%B7_Workers-CA94FF?style=for-the-badge&logo=supabase&logoColor=150821&labelColor=260738)](#architecture)

  <br>

  [**Open Web App (Vercel)**](https://loopa1.vercel.app/) &nbsp;•&nbsp;
  [**Netlify Mirror**](https://loopa1.netlify.app/) &nbsp;•&nbsp;
  [**Download Android APK (V3.4)**](https://github.com/Dragonballsuper-1995/loopa/releases/tag/V3.4) &nbsp;•&nbsp;
  [**Gallery**](assets/GALLERY.md) &nbsp;•&nbsp;
  [**Design System**](docs/DESIGN.md)

  <br>
  <img src="assets/demo.webp" alt="Loopa Web and Android Preview" width="760">
  <br><br>
</div>

**Loopa** is a cross-platform watchlist, episode tracker, and discovery app for **movies**, **TV series**, and **anime**. It unifies **TMDB**, **AniList**, **Kitsu**, and **Jikan**, pairs exact search with **Gemini AI** vibe recommendations, and syncs across Android and Web in real time via **Supabase**.

> **Important — V3.3 → V3.4 Upgrade Notice (Signing Key Rotation):** Starting with **V3.4**, the Android APK uses a new release signing key. Because Android cannot update in place across different signing certificates, users upgrading from **V3.3** or earlier should **back up or sync their library first** (*Settings → Data Portability* export or *Sign In*), **uninstall V3.3**, and then **install V3.4**. Future releases (`V3.5+`) will share this key and update normally.

---

## Features

| Feature | Details |
| :--- | :--- |
| **Hybrid Fast + AI Vibe Search** | Exact search across TMDB, AniList, Kitsu, and Jikan, plus natural-language mood search and personalized picks via Gemini 2.5 Flash Lite, Groq, and OpenRouter. |
| **Unified Media & Episodes** | Log movies, multi-season TV series, and anime with per-episode checkmarks, `1–10` ratings, notes, diary dates, and starter collections (`Movies`, `Series`, `Animes`). |
| **Offline-First Realtime Sync** | Local-first writes (`Room DB v9` on Android, `IndexedDB` on Web) with queued Last-Write-Wins (LWW) sync and Supabase Realtime updates across devices. |
| **Material 3 Expressive UI** | Unified `Home`, `Search`, and `Settings` tabs with Split Floating Islands frosted navigation (Haze 2.2.0 on Android + glassmorphism on Web), Material Symbols Rounded icons, 12 unified duotone collection icons, W3C `design-tokens/` across 5 dual-mode Color Worlds (Light & Dark), **Staggered Card Cascade** theme transitions, always-on bouncy/spring/wavy motion (`sharedBounds`, digit roll, haptics, predictive back, and `popstate` routing), **Bento** long-press/right-click context menus, Android 12+ Dynamic Color, `Theme.Loopa` day/night launch theming, RTL support, and Duotone posters. |
| **Data Portability** | Export to JSON or RFC 4180 CSV, and import with RFC 4180 CSV parsing and strict JSON validation from **Letterboxd**, **IMDb**, **MyAnimeList XML**, and **Trakt.tv**. |
| **Security & Edge Hardening** | API keys stay inside the `loopa-ai-proxy` Cloudflare Worker (`X-Loopa-Client-Key` header auth, `Vary: Origin` CORS, LRU in-memory cache), Web enforces strict CSP (`netlify.toml`) + Service Worker `v33`, Android uses R8/Moshi codegen slimming + exported Room `9.json` schema + externalized release signing (`keystore.properties` / `RELEASE_*` env vars), and Supabase enforces Row-Level Security (`auth.uid() = user_id`). |

---

## Architecture

| Layer | Stack |
| :--- | :--- |
| **Android (`app/`)** | Kotlin, Jetpack Compose, Material 3 Expressive, MVVM (`StateFlow`), Room DB v9 (`exportSchema = true`, `9.json`), Retrofit + Moshi codegen, R8 shrinking, `Theme.Loopa`, Supabase Android SDK |
| **Web PWA (`website/`)** | Zero-bundler HTML5 + Vanilla ES Modules (`router.js`, `modals.js`, `dom-utils.js`), W3C M3E CSS tokens, `IndexedDB`, Service Worker (`sw.js` `v33`), strict CSP, `supabase-js` v2 |
| **Design Tokens (`design-tokens/`)** | Unified W3C token source (`loopa-tokens.json` + `build-tokens.mjs`) driving full M3 Expressive parity across Android and Web |
| **Backend (`supabase/`)** | PostgreSQL 17 (`media_items`, `watched_episodes`, `collections`), GoTrue Email Auth, Realtime, RLS, `set_updated_at()` triggers |
| **Edge Proxy (`ai-proxy-worker/`)** | Cloudflare Worker (`X-Loopa-Client-Key` header auth, LRU in-memory cache + `caches.default`) routing `/api/search/fast`, `/api/search/semantic`, `/api/media/details`, `/api/recommendations`, and `/tmdb/*` |

All color, typography, and motion tokens are defined in [`docs/DESIGN.md`](docs/DESIGN.md).

---

## Quick Start

### Web App (PWA)

```bash
cd website
python -m http.server 8000
```

### Android App

Copy `.env.example` to `.env`, set `SUPABASE_URL`, `SUPABASE_KEY`, `AI_PROXY_URL`, and `LOOPA_CLIENT_KEY`, then build:

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For signed release builds, supply `RELEASE_STORE_FILE` (defaults to `app/release.keystore`), `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD` via `keystore.properties`, `local.properties`, Gradle properties, or environment variables (never commit credentials):

```bash
./gradlew assembleRelease
```

### Cloudflare Worker

```bash
cd ai-proxy-worker
wrangler secret put GEMINI_API_KEY
wrangler secret put TMDB_API_KEY
wrangler secret put LOOPA_CLIENT_KEY
wrangler deploy
```

---

## Visual Gallery

Explore side-by-side Web & Android screenshots across **Home**, **Search (Fast & AI Vibe)**, **Media Detail**, **Collections**, and **Settings** in the [**Material 3 Visual Gallery →**](assets/GALLERY.md)

[![Loopa Material 3 Visual Gallery](assets/gallery/gallery_preview.webp)](assets/GALLERY.md)

---

<div align="center">
  <img src="website/assets/logo.svg" width="120" alt="Loopa">
  <br>
  <sub>Maintained by <a href="https://github.com/Dragonballsuper-1995"><b>Dragonballsuper-1995</b></a></sub>
</div>
