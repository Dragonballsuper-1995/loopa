# Loopa V3.2: System Architecture Blueprint

## 1. Tech Stack Overview

| Layer | Technology |
| :--- | :--- |
| **Android Client (`app/`)** | Kotlin, Jetpack Compose, Material 3 Expressive, Haze 2.2.0, MVVM (`StateFlow`), Room DB v9, Retrofit/Moshi, Supabase Android SDK (`auth`, `postgrest`, `realtime`), Coil, Roborazzi |
| **Web PWA (`website/`)** | Zero-bundler HTML5 + Vanilla ES Modules (`< 200 KB`), M3E CSS Custom Properties (`m3-expressive-tokens.css` + `app.css`), `IndexedDB` (`IDBStore`), Service Worker (`sw.js` `loopa-m3e-cache-v20`), `supabase-js` v2. Hosted on Vercel, Netlify, and GitHub Pages |
| **Database & Auth (`supabase/`)** | Supabase PostgreSQL 17 (`media_items`, `watched_episodes`, `collections`), GoTrue Email Auth, Realtime WebSockets, Row-Level Security (`(select auth.uid()) = user_id`), `ON DELETE CASCADE` FKs, server `BEFORE UPDATE` `set_updated_at()` triggers |
| **Edge Proxy (`ai-proxy-worker/`)** | Cloudflare Worker (`loopa-ai-proxy`) with Wrangler secrets (`GEMINI_API_KEY`, `GROQ_API_KEY`, `OPENROUTER_API_KEY`, `TMDB_API_KEY`, `LOOPA_CLIENT_KEY`), `Vary: Origin` CORS, and in-memory + `caches.default` caching |

---

## 2. Project Structure

```text
loopa/
├── app/
│   ├── build.gradle.kts              # V3.2.0 (versionCode 8), Haze 2.2.0, Secrets Gradle Plugin
│   └── src/main/
│       ├── res/                      # Bundled TTF fonts, adaptive & monochrome vector icons
│       └── java/com/loopa/
│           ├── data/                 # LoopaProductionRepository, LocalPreviewLoopaRepository, Portability, ThemeStore
│           ├── db/                   # Room v9 (MediaItemEntity, WatchedEpisodeEntity, PendingOpEntity)
│           ├── model/                # MediaItem, CustomCollection, Remote DTOs
│           ├── network/              # NetworkModule, Supabase, TMDB, AniList, Kitsu, Jikan, LoopaApiService
│           ├── ui/                   # LoopaAppShell, DiscoverScreen, SearchScreen, MyListsScreen, MediaDetailScreen, SettingsScreen
│           └── viewmodel/            # LoopaViewModel (MVVM StateFlow + intent routing)
├── website/
│   ├── index.html                    # SPA shell & ?v=20 cache-busted assets
│   ├── manifest.json                 # PWA manifest (any + maskable icons)
│   ├── sw.js                         # Service Worker (loopa-m3e-cache-v20)
│   ├── assets/                       # logo.svg, favicon.svg, icon-192/512/maskable-512.png
│   ├── css/                          # m3-expressive-tokens.css, app.css
│   ├── i18n/                         # Locale bundles (LTR/RTL)
│   └── js/                           # app.js, api.js, backend-adapter.js, supabase.js, search-engine.js, portability.js, storage.js
├── ai-proxy-worker/
│   ├── wrangler.toml
│   └── src/                          # index.js, routes/{search,semantic,details,recommendations}, services/*, utils/{cors,cache,normalizer}
├── supabase/
│   └── migrations/                   # 20261201000000_audit_fixes.sql
└── docs/
    ├── ARCHITECTURE.md               # This file
    └── DESIGN.md                     # Material 3 Expressive design system spec
```

---

## 3. Navigation & Screen Model

Both Android and Web share a unified **3-Primary + 2-Secondary** architecture:
- **Primary Tabs**: `Home` (`DiscoverScreen`), `Search` (`SearchScreen`), `Settings` (`SettingsScreen`).
- **Secondary Morph-Emerging Views**: `My Lists` (`MyListsScreen` / collection grid & list) and `Media Detail` (`MediaDetailScreen` / detail sheet).
- **Split Floating Islands Navigation**: Persistent frosted top islands (`LOOPA` brand left, quick Theme toggle + `Sign In`/username pill right) paired with a concentric floating 3-tab pill (`Home`, `Search`, `Settings`) at the bottom on mobile/compact screens or centered at the top on expanded/desktop layouts, featuring a spring-gliding active pill indicator, staggered island bounce, and crossfading stage transitions on both Android and Web.

---

## 4. Data Flow & Offline-First LWW Synchronization

1. **Local-First Writes**: Every watchlist, episode, rating, or collection mutation writes immediately to Room DB (`app/`) or `IndexedDB` + `localStorage` (`website/`).
2. **Offline Queueing**: Failed or offline mutations enqueue into `PendingOpEntity` (Android) or `loopa_sync_queue` (Web).
3. **Reconnection Flush & Deduplication**: On network restoration (`ConnectivityManager` / `window.ononline`), queued operations flush in causal order. Bulk episode toggles deduplicate on `(user_id, media_id, media_type, season_number, episode_number)` before `upsert`.
4. **Server-Authoritative Timestamps**: `BEFORE UPDATE` triggers (`public.set_updated_at()`) stamp `updated_at` on `media_items`, `watched_episodes`, and `collections`, while Supabase Realtime broadcasts `INSERT`/`UPDATE`/`DELETE` events to all connected clients.
5. **Default Starter Collections**: On sign-in, if `public.collections` has `0` rows and `user_metadata.collections_user_cleared` is not `true`, both clients automatically seed `Movies` (`col_movies`), `Series` (`col_series`), and `Animes` (`col_animes`).

---

## 5. Hybrid Search & Edge AI Proxy

- **Fast Search (`/api/search/fast`)**: Parallel edge aggregation across TMDB, AniList, Kitsu, and Jikan with `_cv=2` cache-busting, returning normalized micro-payloads.
- **AI Vibe Search (`/api/search/semantic` & `/api/recommendations`)**: Routes natural-language prompts and mood chips through `Gemini 2.5 Flash Lite` → `Groq (GPT OSS 120B)` → `OpenRouter` fallback, enriching matches with TMDB/AniList posters.
- **CORS & Caching Hardening**: `loopa-ai-proxy` emits `Vary: Origin` and `Cache-Control: private, max-age=3600` on dynamic-CORS JSON responses (allowing `loopa.app`, `*.vercel.app`, `*.netlify.app`, `*.pages.dev`, and `localhost`), while storing immutable `bodyText` strings in `memoryCache` to prevent `ReadableStream` lock errors.
