<div align="center">
  <br>
  <img src="website/assets/logo.svg" width="220" alt="Loopa Logo">

  <h3>Track every movie, TV series, and anime you watch across Android and Web — with AI vibe search and real-time cloud sync.</h3>

  [![Release V3.0](https://img.shields.io/badge/Release-V3.0-CA94FF?style=for-the-badge&logo=github&logoColor=150821&labelColor=260738)](https://github.com/Dragonballsuper-1995/loopa/releases/tag/V3.0)
  [![Android](https://img.shields.io/badge/Android-Kotlin_%C2%B7_Compose-CA94FF?style=for-the-badge&logo=android&logoColor=150821&labelColor=260738)](#android-app)
  [![Web PWA](https://img.shields.io/badge/Web-PWA_%C2%B7_Zero_Bundler-CA94FF?style=for-the-badge&logo=html5&logoColor=150821&labelColor=260738)](#web-app-pwa)
  [![Backend](https://img.shields.io/badge/Backend-Supabase_%C2%B7_Workers-CA94FF?style=for-the-badge&logo=supabase&logoColor=150821&labelColor=260738)](#architecture)

  <br>

  [**Open Web App (Vercel)**](https://loopa1.vercel.app/) &nbsp;•&nbsp;
  [**Netlify Mirror**](https://loopa1.netlify.app/) &nbsp;•&nbsp;
  [**Download Android APK (V3.0)**](https://github.com/Dragonballsuper-1995/loopa/releases/tag/V3.0) &nbsp;•&nbsp;
  [**Design System**](docs/DESIGN.md)

  <br>
  <img src="assets/demo.webp" alt="Loopa Preview" width="760">
  <br><br>
</div>

> [!NOTE]
> **Loopa V3.0** introduces the **Material 3 Expressive** redesign across both Native Android (`app/`) and Web PWA (`website/`): a unified 3-primary + 2-secondary screen architecture, 5 dual-mode Color Worlds synced in real time, hybrid Fast + Gemini AI Vibe search, and an offline-first Last-Write-Wins (LWW) sync engine backed by Supabase and Cloudflare Workers.

---

## Table of Contents

- [What is Loopa?](#what-is-loopa)
- [Core Features](#core-features)
- [Cross-Platform Parity](#cross-platform-parity)
- [Architecture](#architecture)
- [Offline-First Sync & Security](#offline-first-sync--security)
- [Material 3 Expressive Design System](#material-3-expressive-design-system)
- [Project Structure](#project-structure)
- [Quick Start](#quick-start)
- [Contributing](#contributing)

---

## <img src="assets/icons/film.svg" width="20" align="center" alt=""> What is Loopa?

**Loopa** is a dedicated watchlist, episode tracker, and media discovery app for **movies**, **TV series**, and **anime** — with zero streaming or playback clutter.

It unifies **TMDB**, **AniList**, **Kitsu**, and **Jikan** into a single library, pairs exact title lookup with natural-language **Gemini AI** recommendations, and keeps your progress, ratings, diary dates, custom collections, and theme preferences synchronized across Android and Web via **Supabase**.

---

## <img src="assets/icons/zap.svg" width="20" align="center" alt=""> Core Features

| Feature | Description |
| :--- | :--- |
| <img src="assets/icons/bot.svg" width="16" align="center" alt=""> &nbsp; **Hybrid Fast + AI Vibe Search** | Direct queries run against edge-cached TMDB, AniList, Kitsu, and Jikan endpoints. Toggle Vibe mode or tap a mood prompt chip (e.g., *"dystopian neon city with synthwave rain"*) for natural-language recommendations via Gemini 2.5 Flash Lite, Groq, and OpenRouter. |
| <img src="assets/icons/tv.svg" width="16" align="center" alt=""> &nbsp; **Unified Media & Episode Tracking** | Log movies, multi-season TV shows, and anime in one place. Track per-episode watch state, bulk-mark seasons, rate titles `1–10`, record personal notes, and log diary watch dates. |
| <img src="assets/icons/cloud-sync.svg" width="16" align="center" alt=""> &nbsp; **Real-Time Cross-Device Sync** | Supabase Realtime WebSocket subscriptions propagate `media_items`, `watched_episodes`, and `collections` mutations across Android and Web clients, with automatic seeding of starter collections (`Movies`, `Series`, `Animes`) on sign-in. |
| <img src="assets/icons/wifi-off.svg" width="16" align="center" alt=""> &nbsp; **Offline-First LWW Queue** | Writes commit locally first (`Room DB v9` on Android, `IndexedDB` + `localStorage` on Web). Offline mutations queue and flush in causal order on reconnection using Last-Write-Wins conflict resolution. |
| <img src="assets/icons/palette.svg" width="16" align="center" alt=""> &nbsp; **Material 3 Expressive UI** | 5 dual-mode Color Worlds (Light & Dark + System mode), Android 12+ Dynamic Color, 5-Voice typography, GPU-composited transitions, `Reduced Motion` support, RTL layout mirroring, and a Duotone Poster toggle. |
| <img src="assets/icons/git-merge.svg" width="16" align="center" alt=""> &nbsp; **Data Portability** | Export your catalog to JSON or RFC 4180 CSV, and import watchlists from **Letterboxd**, **IMDb**, **MyAnimeList XML**, and **Trakt.tv** with automatic metadata hydration. |
| <img src="assets/icons/lock.svg" width="16" align="center" alt=""> &nbsp; **Edge Proxy & Account Security** | API keys stay strictly server-side inside the `loopa-ai-proxy` Cloudflare Worker (`Vary: Origin` CORS + `X-Loopa-Client-Key`). Supabase tables enforce Row-Level Security (`auth.uid() = user_id`) and server-assigned `updated_at` triggers. |

---

## <img src="assets/icons/laptop.svg" width="20" align="center" alt=""> Cross-Platform Parity

Both clients share the same **3-Primary + 2-Secondary** navigation model (`Home`, `Search`, `Settings` + morph-emerging `My Lists` and `Media Detail`):

| Capability | Android (`app/`) | Web PWA (`website/`) |
| :--- | :---: | :---: |
| **3 Primary Tabs (`Home`, `Search`, `Settings`)** | Yes | Yes |
| **2 Morph-Emerging Views (`My Lists`, `Media Detail`)** | Yes | Yes |
| **Home Header Quick Sign-In / Username Pill** | Yes | Yes |
| **Password Visibility Toggle (`Show` / `Hide`)** | Yes | Yes |
| **3 Default Starter Collections on Sign-In** | Yes | Yes |
| **5 Color Worlds + Light / Dark / System + Duotone** | Yes | Yes |
| **Android 12+ Monet Dynamic Color & Monochrome Icon** | Yes | N/A |
| **Installable PWA (`manifest.json` + `sw.js`)** | N/A | Yes |
| **RTL Mirroring & Reduced Motion** | Yes | Yes |
| **JSON / CSV / Letterboxd / IMDb / MAL / Trakt Portability** | Yes | Yes |

---

## <img src="assets/icons/layers.svg" width="20" align="center" alt=""> Architecture

```mermaid
flowchart TB
    subgraph Clients
        AND["Android App<br/>Kotlin · Jetpack Compose · Room v9"]
        WEB["Web PWA<br/>Vanilla JS · M3E CSS · IndexedDB · sw.js"]
    end

    subgraph Cloud["Backend & Edge"]
        SB["Supabase<br/>PostgreSQL 17 · GoTrue Auth · Realtime · RLS"]
        CF["Cloudflare Worker (loopa-ai-proxy)<br/>/api/search/fast · /semantic · /media/details · /recommendations · /tmdb"]
    end

    subgraph Upstream["External Providers"]
        LLM["Gemini 2.5 Flash Lite → Groq → OpenRouter"]
        MEDIA["TMDB · AniList · Kitsu · Jikan"]
    end

    AND <-->|"PostgREST + Realtime WS"| SB
    WEB <-->|"supabase-js + Realtime WS"| SB
    AND -->|"X-Loopa-Client-Key"| CF
    WEB -->|"Vary: Origin + X-Loopa-Client-Key"| CF
    CF --> LLM
    CF --> MEDIA
```

### Client & Infrastructure Stack

| Component | Stack |
| :--- | :--- |
| **Android App** | Kotlin, Jetpack Compose, Material 3 Expressive, MVVM (`StateFlow`), Room DB v9, Retrofit/Moshi, Supabase Android SDK (`auth`, `postgrest`, `realtime`), Coil, Roborazzi |
| **Web App (PWA)** | Zero-bundler HTML5 + Vanilla ES Modules (`< 200 KB`), M3E CSS Custom Properties, `IndexedDB` (`IDBStore`), Service Worker (`loopa-m3e-cache-v17`), `supabase-js` v2 |
| **Database & Auth** | Supabase PostgreSQL 17 (`media_items`, `watched_episodes`, `collections`), GoTrue Email Auth, Row-Level Security, `ON DELETE CASCADE` FKs, server `BEFORE UPDATE` `set_updated_at()` triggers |
| **Edge AI & Media Proxy** | Cloudflare Worker (`ai-proxy-worker/`) caching normalized results in memory & `caches.default` with per-origin `Vary: Origin` CORS headers |

---

## <img src="assets/icons/cloud-sync.svg" width="20" align="center" alt=""> Offline-First Sync & Security

1. **Local-First Write**: Every watchlist, episode, rating, or collection change updates Room (`app/`) or `IndexedDB` / `localStorage` (`website/`) immediately so the UI responds without network latency.
2. **Queued Mutation & LWW**: If offline, operations persist in `PendingOpEntity` (Android) or `loopa_sync_queue` (Web) and flush in causal order on reconnection, deduplicating bulk episode writes before `upsert`.
3. **Server-Authoritative Timestamps**: Supabase `BEFORE UPDATE` triggers (`set_updated_at()`) stamp `updated_at` on the server, while Realtime channels broadcast `INSERT`, `UPDATE`, and `DELETE` events to all signed-in devices.
4. **Zero Client-Side Secret Exposure**: Gemini, Groq, OpenRouter, and TMDB keys live exclusively as Cloudflare Worker secrets (`wrangler secret`). Browser requests are scoped by `isAllowedOrigin` (`loopa.app`, `*.vercel.app`, `*.netlify.app`, `*.pages.dev`, `localhost`) and `Vary: Origin`.

---

## <img src="assets/icons/palette.svg" width="20" align="center" alt=""> Material 3 Expressive Design System

All color, typography, shape, and spring-motion tokens are documented in [`docs/DESIGN.md`](docs/DESIGN.md) and mirrored 1:1 between [`Color.kt`](app/src/main/java/com/loopa/ui/theme/Color.kt) / [`Type.kt`](app/src/main/java/com/loopa/ui/theme/Type.kt) and [`m3-expressive-tokens.css`](website/css/m3-expressive-tokens.css).

<details>
<summary><strong>5 Expressive Color Worlds & 5-Voice Typography Scale</strong></summary>

#### Color Worlds (Light & Dark Modes)

| Color World | Light / Dark Stage | Active Pill Accent | Signature Accents |
| :--- | :--- | :--- | :--- |
| **Electric Lavender** *(Flagship)* | `#CA94FF` / `#260738` | `#3A006E` / `#CA94FF` | Acid-Lime `#EAFF96`, Candy Coral `#FF7878`, Cyan `#00B2FF` |
| **Cobalt Coral** | `#0E42E0` / `#091C5E` | `#FF6B63` | Electric Cyan `#00B2FF`, Lavender `#CA94FF` |
| **Acid Studio** | `#EAFF96` / `#141A07` | `#121700` / `#EAFF96` | Periwinkle `#9FA8FF`, Ice Sky `#BDD2FF` |
| **Solar Cinema** | `#FFA970` / `#3B1304` | `#4D1700` / `#FFB580` | Terracotta `#E05224`, Acid-Lime `#EAFF96` |
| **Cyan Surge** | `#33C4FF` / `#06253D` | `#032A42` / `#33C4FF` | Midnight Indigo `#0B1433`, Periwinkle `#989BFF` |

#### 5-Voice Typography

| Voice | Typeface | Usage |
| :--- | :--- | :--- |
| **Editorial Display** | `Instrument Serif` | Spotlight and detail hero titles |
| **Wide Brand Display** | `Syne` | Brand wordmark and section headings |
| **Morphing Numerals** | `Big Shoulders Display` | 2×2 Format Breakdown counters (`tabular-nums`) |
| **Technical Monospace** | `JetBrains Mono` | Metadata labels, episode counts, sync status |
| **UI Body** | `Plus Jakarta Sans` | Synopses, cards, forms, navigation labels |

</details>

---

## <img src="assets/icons/folder.svg" width="20" align="center" alt=""> Project Structure

```text
loopa/
├── app/                          # Native Android app (Kotlin + Jetpack Compose)
│   ├── build.gradle.kts          # App build config (V3.0.0, Secrets plugin, Room, Supabase)
│   └── src/main/
│       ├── res/                  # Bundled TTF fonts, adaptive & monochrome vector icons
│       └── java/com/loopa/
│           ├── data/             # LoopaProductionRepository, LocalPreviewLoopaRepository, Portability, ThemeStore
│           ├── db/               # Room DB v9 (MediaItemEntity, WatchedEpisodeEntity, PendingOpEntity)
│           ├── model/            # Media, Search, Collection & Remote sync DTOs
│           ├── network/          # Supabase client + Retrofit services (TMDB, AniList, Kitsu, Jikan, Worker)
│           ├── ui/               # LoopaAppShell, DiscoverScreen, SearchScreen, MyListsScreen, MediaDetailScreen, SettingsScreen
│           └── viewmodel/        # LoopaViewModel (MVVM StateFlow + intent routing)
├── website/                      # Installable Web PWA (Static HTML5 + ES Modules)
│   ├── index.html                # App shell & cache-busted assets (?v=17)
│   ├── manifest.json             # PWA manifest (any + maskable icons)
│   ├── sw.js                     # Service Worker (loopa-m3e-cache-v17)
│   ├── assets/                   # Vector brand logo, SVG favicon, 192/512 PNG icons
│   ├── css/                      # m3-expressive-tokens.css + app.css
│   ├── i18n/                     # Localization bundles
│   └── js/                       # app.js, api.js, backend-adapter.js, supabase.js, search-engine.js, portability.js, storage.js
├── ai-proxy-worker/              # Cloudflare Worker (loopa-ai-proxy)
│   ├── wrangler.toml             # Worker config & secret bindings
│   └── src/                      # index.js router, /routes/*, /services/*, /utils/cors.js & cache.js
├── supabase/
│   └── migrations/               # PostgreSQL schema, triggers, FKs & RLS policies
├── docs/                         # DESIGN.md & architecture specs
├── legacy_app/                   # Archived pre-M3E Android source
└── legacy_website/               # Archived pre-M3E Web source
```

---

## <img src="assets/icons/rocket.svg" width="20" align="center" alt=""> Quick Start

### Prerequisites

| Service | Configuration |
| :--- | :--- |
| [Supabase](https://supabase.com/) | Project URL & publishable/anon key; run [`supabase/migrations/20261201000000_audit_fixes.sql`](supabase/migrations/20261201000000_audit_fixes.sql); enable Email Auth |
| [Cloudflare Workers](https://workers.cloudflare.com/) | Deploy `ai-proxy-worker/` with `GEMINI_API_KEY`, `TMDB_API_KEY`, and `LOOPA_CLIENT_KEY` as Wrangler secrets (optional `GROQ_API_KEY`, `OPENROUTER_API_KEY`) |

### Web App (PWA)

```bash
cd website
python -m http.server 8000
```

Open `http://localhost:8000` in your browser. Update `website/js/config.js` if pointing to your own Supabase project or Cloudflare Worker URL.

### Android App

1. Copy `.env.example` to `.env` in the repository root and set `SUPABASE_URL`, `SUPABASE_KEY`, `AI_PROXY_URL`, and `LOOPA_CLIENT_KEY` (leave `TMDB_API_KEY` as placeholder if routing through `loopa-ai-proxy`).
2. Build and install on a connected device or emulator:

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Pre-built APKs are available on the [GitHub Releases](https://github.com/Dragonballsuper-1995/loopa/releases) page.

### Cloudflare Worker

```bash
cd ai-proxy-worker
npm install -g wrangler
wrangler login
wrangler secret put GEMINI_API_KEY
wrangler secret put TMDB_API_KEY
wrangler secret put LOOPA_CLIENT_KEY
wrangler deploy
```

---

## <img src="assets/icons/git-pull-request.svg" width="20" align="center" alt=""> Contributing

1. Read [`docs/DESIGN.md`](docs/DESIGN.md) before modifying colors, typography, or motion curves.
2. Keep all API secrets inside Cloudflare Worker secrets (`wrangler secret`) or Supabase server configuration — never commit keys to `website/` or `app/`.
3. Route all user data mutations through the offline-first local store + sync queue.
4. Run verification before opening a pull request:

```bash
./gradlew testDebugUnitTest assembleDebug
node --check website/js/*.js
```

---

<div align="center">
  <img src="website/assets/logo.svg" width="136" alt="Loopa">
  <br>
  <sub>Maintained by <a href="https://github.com/Dragonballsuper-1995"><b>Dragonballsuper-1995</b></a></sub>
</div>
