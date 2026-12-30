<div align="center">
  <br>
  <img src="assets/logo.svg" width="210" alt="Loopa Logo">

  <h3>Track every movie, TV series, and anime you watch across Android and Web, with AI vibe search and real-time cloud sync.</h3>

  [![Release V3.5](https://img.shields.io/badge/Release-V3.5-CA94FF?style=for-the-badge&logo=github&logoColor=150821&labelColor=260738)](https://github.com/Dragonballsuper-1995/loopa/releases/tag/V3.5)
  [![Android](https://img.shields.io/badge/Android-Kotlin_%C2%B7_Compose-CA94FF?style=for-the-badge&logo=android&logoColor=150821&labelColor=260738)](#quick-start)
  [![Web PWA](https://img.shields.io/badge/Web-PWA_%C2%B7_Zero_Bundler-CA94FF?style=for-the-badge&logo=html5&logoColor=150821&labelColor=260738)](#quick-start)
  [![Backend](https://img.shields.io/badge/Backend-Supabase_%C2%B7_Workers-CA94FF?style=for-the-badge&logo=supabase&logoColor=150821&labelColor=260738)](#architecture)

  <br>

  [**Open Web App (Vercel)**](https://loopa1.vercel.app/) &nbsp;•&nbsp;
  [**Netlify Mirror**](https://loopa1.netlify.app/) &nbsp;•&nbsp;
  [**Download Android APK (V3.5)**](https://github.com/Dragonballsuper-1995/loopa/releases/tag/V3.5) &nbsp;•&nbsp;
  [**Gallery**](assets/GALLERY.md) &nbsp;•&nbsp;
  [**Design System**](docs/DESIGN.md)

  <br>
  <img src="assets/demo.webp" alt="Loopa Web and Android Preview" width="760">
  <br><br>
</div>

**Loopa** is a cross-platform watchlist, episode tracker, and discovery app for **movies**, **TV series**, and **anime**. It unifies **TMDB**, **AniList**, **Kitsu**, and **Jikan**, pairs exact search with **Gemini AI** vibe recommendations, and syncs across Android and Web in real time via **Supabase**.

> **Upgrade Notice (V3.4 → V3.5 updates in place · Historical V3.3 → V3.4 signing-key rotation):** **V3.5** uses the same release signing key as **V3.4**, so V3.4 users can install V3.5 directly as an in-place update. *(Historical note for users upgrading from **V3.3 or earlier**: V3.4 rotated the Android release signing key, so back up or sync your library first via Settings → Data Portability or Sign In, uninstall V3.3, then install V3.5.)*

---

## Features

| Feature | Details |
| :--- | :--- |
| **Hybrid Fast + AI Vibe Search** | Exact search across TMDB, AniList, Kitsu, and Jikan, plus natural-language mood search and personalized picks via Gemini 2.5 Flash Lite, Groq, and OpenRouter. |
| **Unified Media & Episodes** | Log movies, multi-season TV series, and anime with per-episode checkmarks, `1–10` ratings, notes, diary dates, and starter collections (`Movies`, `Series`, `Animes`). |
| **Offline-First Realtime Sync** | Local-first writes (`Room DB v9` on Android, `IndexedDB` on Web) with queued Last-Write-Wins (LWW) sync and Supabase Realtime updates across devices. |
| **Material 3 Expressive UI** | Unified `Home`, `Search`, and `Settings` tabs with Split Floating Islands frosted navigation (Haze 2.2.0 on Android + glassmorphism on Web), Material Symbols Rounded icons, 12 unified duotone collection icons, W3C `design-tokens/` across 5 dual-mode Color Worlds (Light & Dark), **Staggered Card Cascade** theme transitions, always-on bouncy/spring/wavy motion (`sharedBounds`, digit roll, haptics, predictive back, and `popstate` routing), **Bento** long-press/right-click context menus, Android 12+ Dynamic Color, `Theme.Loopa` day/night launch theming, RTL support, and Duotone posters. |
| **Where to Watch & Return-to-Track** | Live TMDB Watch Providers (`GET /api/media/providers` + `watchProviders` on `/api/media/details`, `IN`/`US` region fallback, Hotstar/Disney+ disambiguation), Play Store-safe Android `<queries>` (12 streaming apps + `ACTION_VIEW` `https`, no `QUERY_ALL_PACKAGES`), wrapping `FlowRow` chips on Android & safe `noopener noreferrer` chips on Web, and `ON_RESUME` / `visibilitychange` Return-to-Track check-in prompts (≥3s threshold). |
| **Connected Trackers & Webhooks** | Local connection state + OAuth/personal-token sync for **AniList** (GraphQL), **MyAnimeList** (v2 OAuth2 PKCE), **Kitsu**, **SIMKL**, and **TMDB Account**, plus **Media Server Webhooks** (`POST /api/webhook/scrobble` for Jellyfin, Kodi, Plex JSON/multipart, Stremio, and Loopa), `GET /api/sync/providers`, `POST /api/sync/oauth/exchange` (returns `501` when server OAuth secrets are unset), and Android `app://loopa.sync/callback` deep-link handling. |
| **Data Portability** | Export to JSON or RFC 4180 CSV, and import with RFC 4180 CSV parsing and strict JSON validation from **Netflix `ViewingActivity.csv`** (seasons, limited series, colons, dedup, BOM/quoted commas), **TV Time GDPR CSV** (shows & movies, dedup), **Letterboxd**, **IMDb**, **MyAnimeList XML**, and **Trakt.tv JSON** *(kept as file import given Trakt's 2025–2026 free-tier API limits)*. |
| **Security & Edge Hardening** | API keys stay inside the `loopa-ai-proxy` Cloudflare Worker (`X-Loopa-Client-Key` header auth, `Vary: Origin` CORS, LRU in-memory cache), Web enforces strict CSP (`netlify.toml`, incl. `api.myanimelist.net`, `api.simkl.com`, `api.themoviedb.org`) + Service Worker `v37` (`?v=37` ES module cache-busting & aligned `DEFAULT_STRINGS` i18n fallbacks), Android uses R8/Moshi codegen slimming + exported Room `9.json` schema + externalized release signing (`keystore.properties` / `RELEASE_*` env vars), and Supabase enforces Row-Level Security (`auth.uid() = user_id`). |

---

## Architecture

| Layer | Stack |
| :--- | :--- |
| **Android (`app/`)** | Kotlin, Jetpack Compose, Material 3 Expressive, MVVM (`StateFlow`), Room DB v9 (`exportSchema = true`, `9.json`), Retrofit + Moshi codegen, R8 shrinking, `Theme.Loopa`, Supabase Android SDK |
| **Web PWA (`website/`)** | Zero-bundler HTML5 + Vanilla ES Modules (`router.js`, `modals.js`, `dom-utils.js`, `tracker-sync.js`, `views/*.js`), W3C M3E CSS tokens, `IndexedDB`, Service Worker (`sw.js` `v37`, unified `?v=37` module cache-busting), strict CSP (`netlify.toml`), `supabase-js` v2 |
| **Design Tokens (`design-tokens/`)** | Unified W3C token source (`loopa-tokens.json` + `build-tokens.mjs`) driving full M3 Expressive parity across Android and Web |
| **Backend (`supabase/`)** | PostgreSQL 17 (`media_items`, `watched_episodes`, `collections`), GoTrue Email Auth, Realtime, RLS, `set_updated_at()` triggers |
| **Edge Proxy (`ai-proxy-worker/`)** | Cloudflare Worker (`X-Loopa-Client-Key` header auth, LRU in-memory cache + `caches.default`) routing `/api/search/fast`, `/api/search/semantic`, `/api/media/details`, `/api/media/providers`, `/api/recommendations`, `/api/sync/providers`, `/api/sync/oauth/exchange`, `/api/webhook/scrobble`, and `/tmdb/*` |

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
  <img src="assets/logo.svg" width="120" alt="Loopa">
  <br>
  <sub>Maintained by <a href="https://github.com/Dragonballsuper-1995"><b>Dragonballsuper-1995</b></a></sub>
</div>
