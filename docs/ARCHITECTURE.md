# Loopa V3.5: System Architecture Blueprint

## 1. Tech Stack Overview

| Layer | Technology |
| :--- | :--- |
| **Android Client (`app/`)** | Kotlin, Jetpack Compose, Material 3 Expressive, Haze 2.2.0, `Theme.Loopa` day/night edge-to-edge launch theming, MVVM (`StateFlow`), Room DB v9 (`exportSchema = true`, `9.json`), Retrofit + Moshi codegen (R8/resource shrinking), Supabase Android SDK (`auth`, `postgrest`, `realtime`), Coil, Roborazzi |
| **Web PWA (`website/`)** | Zero-bundler HTML5 + Vanilla ES Modules (`router.js`, `modals.js`, `dom-utils.js`, `tracker-sync.js`, `views/*.js`), M3E CSS Custom Properties (`m3-expressive-tokens.css` + `app.css`), `IndexedDB` (`IDBStore`), Service Worker (`sw.js` `loopa-m3e-cache-v37`, unified `?v=37` ES module cache-busting), strict CSP (`netlify.toml`, incl. `api.myanimelist.net`, `api.simkl.com`, `api.themoviedb.org`), `supabase-js` v2. Hosted on Vercel, Netlify, and GitHub Pages |
| **Design Tokens (`design-tokens/`)** | Unified W3C token source (`loopa-tokens.json` + `build-tokens.mjs`) keeping all 5 Color Worlds, typography, shapes, and motion synchronized across Android and Web |
| **Database & Auth (`supabase/`)** | Supabase PostgreSQL 17 (`media_items`, `watched_episodes`, `collections`), GoTrue Email Auth, Realtime WebSockets, Row-Level Security (`(select auth.uid()) = user_id`), `ON DELETE CASCADE` FKs, server `BEFORE UPDATE` `set_updated_at()` triggers |
| **Edge Proxy (`ai-proxy-worker/`)** | Cloudflare Worker (`loopa-ai-proxy`) with Wrangler secrets (`GEMINI_API_KEY`, `GROQ_API_KEY`, `OPENROUTER_API_KEY`, `TMDB_API_KEY`, `LOOPA_CLIENT_KEY`), `X-Loopa-Client-Key` header auth, `Vary: Origin` CORS, and LRU in-memory (`MAX_MEMORY_ENTRIES = 500`) + `caches.default` caching |

---

## 2. Project Structure

```text
loopa/
├── app/
│   ├── build.gradle.kts              # V3.5.0 (versionCode 10), R8 shrinking, Moshi codegen, externalized signing
│   ├── schemas/com.loopa.db.AppDatabase/
│   │   └── 9.json                    # Exported Room DB v9 schema
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml   # Scoped <queries> (12 streaming apps + https), app://loopa.sync/callback intent filter
│       │   ├── res/                  # Bundled TTF fonts, adaptive & monochrome icons, Theme.Loopa (values + values-night)
│       │   └── java/com/loopa/
│       │       ├── data/             # LoopaProductionRepository, LocalPreviewLoopaRepository, Portability, ConnectedAccountsStore, TrackerSyncManager, ThemeStore
│       │       ├── db/               # Room v9 (MediaItemEntity, WatchedEpisodeEntity, PendingOpEntity)
│       │       ├── model/            # MediaItem, CustomCollection, MediaDetailsResponse (watchProviders), Remote DTOs
│       │       ├── network/          # NetworkModule (X-Loopa-Client-Key header), Supabase, TMDB, AniList, Kitsu, Jikan, LoopaApiService
│       │       ├── ui/               # LoopaAppShell (sharedBounds, predictive back, ON_RESUME check-in), DiscoverScreen, SearchScreen, MyListsScreen, MediaDetailScreen (Where to Watch FlowRow), SettingsScreen (Trackers & Data Portability)
│       │       ├── util/             # WatchProviderHelper (app detection, deep-link fallback, PendingWatchCheckIn)
│       │       └── viewmodel/        # LoopaViewModel (MVVM StateFlow + intent routing)
│       └── test/java/com/loopa/
│           └── PortabilityAndWatchProvidersUnitTest.kt  # Netflix/TV Time CSV, watch providers, tracker sync tests
├── design-tokens/
│   ├── loopa-tokens.json             # Unified W3C design token source of truth
│   └── build-tokens.mjs              # Cross-platform token generator (Android + Web)
├── website/
│   ├── index.html                    # SPA shell & cache-busted assets (?v=35/36/37; app.js?v=37)
│   ├── build.mjs                     # Lightweight Web build/verification script
│   ├── manifest.json                 # PWA manifest (any + maskable icons, ?v=35)
│   ├── sw.js                         # Service Worker (loopa-m3e-cache-v37)
│   ├── assets/                       # logo.svg, favicon.svg, WebP fallbacks, icon-192/512/maskable-512.png
│   ├── css/                          # m3-expressive-tokens.css, app.css (prefers-contrast: more crisp borders)
│   ├── i18n/                         # Locale bundles (LTR/RTL) + aligned DEFAULT_STRINGS fallbacks
│   └── js/
│       ├── app.js, router.js, modals.js, dom-utils.js, theme-init.js, config.js, api.js, i18n.js, backend-adapter.js, supabase.js, portability.js, tracker-sync.js, storage.js
│       └── views/                    # home.js, search.js, collection.js, detail.js, settings.js (?v=37)
├── ai-proxy-worker/
│   ├── wrangler.toml
│   ├── src/
│   │   ├── index.js                  # Router + Turnstile/JWT/client-key auth + rate limiting
│   │   ├── routes/                   # search.js, semantic.js, details.js, providers.js, sync.js, recommendations.js
│   │   ├── services/                 # tmdb.js (incl. watch providers), anilist.js, kitsu.js, jikan.js, ai providers
│   │   └── utils/                    # auth.js, cors.js, cache.js, normalizer.js
│   └── tests/
│       └── sync_and_providers.test.mjs  # Watch providers, OAuth exchange & webhook normalization tests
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
- **Split Floating Islands Navigation & Routing**: Persistent frosted top islands (`LOOPA` brand left, quick Theme toggle + `Sign In`/username pill right) paired with a concentric floating 3-tab pill (`Home`, `Search`, `Settings`) at the bottom on mobile/compact screens or centered at the top on expanded/desktop layouts, featuring a spring-gliding active pill indicator, staggered island bounce, always-on spring/wavy transitions, Android `sharedBounds` + predictive back, and Web `popstate` history routing (`router.js`) with spring enter/exit overlays (`modals.js`).

---

## 4. Data Flow & Offline-First LWW Synchronization

1. **Local-First Writes**: Every watchlist, episode, rating, or collection mutation writes immediately to Room DB (`app/`) or `IndexedDB` + `localStorage` (`website/`).
2. **Offline Queueing**: Failed or offline mutations enqueue into `PendingOpEntity` (Android) or `loopa_sync_queue` (Web).
3. **Reconnection Flush & Deduplication**: On network restoration (`ConnectivityManager` / `window.ononline`), queued operations flush in causal order. Bulk episode toggles deduplicate on `(user_id, media_id, media_type, season_number, episode_number)` before `upsert`.
4. **Server-Authoritative Timestamps**: `BEFORE UPDATE` triggers (`public.set_updated_at()`) stamp `updated_at` on `media_items`, `watched_episodes`, and `collections`, while Supabase Realtime broadcasts `INSERT`/`UPDATE`/`DELETE` events to all connected clients.
5. **Default Starter Collections**: On sign-in, if `public.collections` has `0` rows and `user_metadata.collections_user_cleared` is not `true`, both clients automatically seed `Movies` (`col_movies`), `Series` (`col_series`), and `Animes` (`col_animes`).

---

## 5. Hybrid Search & Edge AI Proxy

- **Fast Search (`/api/search/fast`)**: Parallel edge aggregation across TMDB, AniList, Kitsu, and Jikan with `_cv=2` cache-busting, hardened ranking, and normalized micro-payloads.
- **AI Vibe Search (`/api/search/semantic` & `/api/recommendations`)**: Routes natural-language prompts and mood chips through `Gemini 2.5 Flash Lite` → `Groq (GPT OSS 120B)` → `OpenRouter` fallback, enriching matches with TMDB/AniList posters.
- **Security, Auth & Caching Hardening**: `loopa-ai-proxy` validates `X-Loopa-Client-Key` via HTTP header auth (rejecting query-string keys), emits `Vary: Origin` and `Cache-Control: private, max-age=3600` on dynamic-CORS JSON responses (allowing `loopa.app`, `*.vercel.app`, `*.netlify.app`, `*.pages.dev`, and `localhost`), and stores immutable `bodyText` strings in an LRU `memoryCache` (`MAX_MEMORY_ENTRIES = 500`) that promotes hits and evicts least-recently-used entries cleanly.
- **Release Signing & Portability**: Android release signing reads `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD` strictly from `keystore.properties`, `local.properties`, Gradle properties, or environment variables (no hardcoded fallback secrets). Web (`website/js/portability.js`) and Android (`LoopaPortabilityCodecImpl.kt`) validate JSON strictly, parse CSV per RFC 4180 (including UTF-8 BOM & quoted commas), and support **Loopa JSON/CSV**, **Trakt.tv JSON**, **MyAnimeList XML**, **Letterboxd CSV**, **IMDb CSV**, **Netflix `ViewingActivity.csv`** (seasons, limited series, colons, dedup), and **TV Time GDPR CSV** (shows & movies, dedup).

---

## 6. Streaming Availability, Return-to-Track & Connected Trackers (V3.5)

- **Where to Watch (`ai-proxy-worker/src/routes/providers.js`)**: `GET /api/media/providers?type=&id=&region=&title=` proxies TMDB watch providers with a 6-hour cache TTL, `IN`/`US` region fallback, deduplication, merged `free`/`ads`, and ordered Hotstar/JioHotstar vs. Disney+ disambiguation. `GET /api/media/details` also hydrates `watchProviders` for numeric TMDB IDs.
- **Play Store-Safe Deep-Link → Return-to-Track**: Android declares a scoped `<queries>` block in `AndroidManifest.xml` (12 streaming packages + `ACTION_VIEW` `https`, with **no** `QUERY_ALL_PACKAGES`). `WatchProviderHelper.kt` detects installed apps via `getLaunchIntentForPackage` and falls back to safe `https://` search URLs. `MediaDetailScreen.kt` renders wrapping `FlowRow` chips; Web (`website/js/views/detail.js`) renders validated `target="_blank" rel="noopener noreferrer"` chips. Returning after **≥3s** triggers a Return-to-Track confirmation dialog via `ON_RESUME` (`LoopaAppShell.kt`, expiring pending check-ins after 24h) or `visibilitychange` / `focus` (`website/js/app.js`).
- **Connected Trackers & Media Server Webhooks (`ai-proxy-worker/src/routes/sync.js`)**:
  - Client modules (`ConnectedAccountsStore.kt`, `TrackerSyncManager.kt`, `website/js/tracker-sync.js`) manage local connection state, PKCE/OAuth URLs, and personal-token or OAuth sync for **AniList** (GraphQL), **MyAnimeList** (v2 OAuth2 PKCE), **Kitsu** (JSON:API), **SIMKL** (OAuth2), and **TMDB Account** (v4 Read/Session token). Android handles callbacks via the `app://loopa.sync/callback` intent filter in `AndroidManifest.xml` / `MainActivity.kt`.
  - `GET /api/sync/providers` reports server configuration status and redirect URIs; `POST /api/sync/oauth/exchange` exchanges auth codes (returning clean HTTP `501` when provider OAuth secrets are not configured on the Worker).
  - `POST /api/webhook/scrobble` normalizes **Jellyfin**, **Kodi**, **Plex** (JSON, `multipart/form-data`, and `application/x-www-form-urlencoded`), **Stremio**, and generic **Loopa** scrobble payloads.
  - **Trakt Note (2025–2026)**: Because Trakt enforces stricter API rate limits and free-tier constraints (higher limits moved to paid Developer/VIP tiers), Loopa keeps official Trakt JSON file import instead of live OAuth.
- **Web ES Module & i18n Hardening**: Unified `?v=37` ES module cache-busting across `app.js`, `i18n.js`, and `views/*.js` aligns with `sw.js` (`loopa-m3e-cache-v37`). `DEFAULT_STRINGS` in `website/js/i18n.js` aligns fallback keys (including `search_title`, `search_for_you`, and `search_trending`) so raw translation keys never flash offline or before locale load. `netlify.toml` CSP `connect-src` allows `https://api.myanimelist.net`, `https://api.simkl.com`, and `https://api.themoviedb.org`.
