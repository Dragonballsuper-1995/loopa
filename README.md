<div align="center">
  <br>
  <img src="website/assets/logo.svg" width="220" alt="Loopa Logo">

  <blockquote>
    <p><b>Discover Your Next Obsession.</b></p>
    <p><i>The Material 3 Expressive, Cross-Platform Media Tracker — Powered by AI.</i></p>
  </blockquote>

  <img src="assets/demo.webp" alt="Loopa App Demo" width="760">
  <br><br>

  [![Android](https://img.shields.io/badge/Platform-Android-CA94FF?style=for-the-badge&logo=android&logoColor=150821&labelColor=260738)](#)
  [![Web](https://img.shields.io/badge/Platform-Web_PWA-CA94FF?style=for-the-badge&logo=html5&logoColor=150821&labelColor=260738)](#)
  [![Supabase](https://img.shields.io/badge/Backend-Supabase-CA94FF?style=for-the-badge&logo=supabase&logoColor=150821&labelColor=260738)](#)
  [![Gemini AI](https://img.shields.io/badge/AI-Gemini-CA94FF?style=for-the-badge&logo=google&logoColor=150821&labelColor=260738)](#)
  [![Kotlin](https://img.shields.io/badge/Android-Kotlin-CA94FF?style=for-the-badge&logo=kotlin&logoColor=150821&labelColor=260738)](#)
  [![Cloudflare](https://img.shields.io/badge/Edge-Cloudflare-CA94FF?style=for-the-badge&logo=cloudflare&logoColor=150821&labelColor=260738)](#)

  <br>

  [**Explore the Web App**](https://loopa1.netlify.app/) &nbsp;|&nbsp; [**Download Android APK**](https://github.com/Dragonballsuper-1995/loopa/releases)

  *Mirrors: [Vercel](https://loopa1.vercel.app/) | [GitHub Pages](https://dragonballsuper-1995.github.io/loopa/)*

  <br>

</div>

---

## Table of Contents

- [What is Loopa?](#what-is-loopa)
- [Key Features](#key-features)
- [Architecture & Tech Stack](#architecture--tech-stack)
- [Data Flow & Synchronization](#data-flow--synchronization)
- [AI Recommendation Engine](#ai-recommendation-engine)
- [Design System](#design-system)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Contributing](#contributing)

---

## <img src="assets/icons/film.svg" width="22" align="center" alt=""> What is Loopa?

**Loopa** is a pure, hyper-focused cross-platform media tracking application built for people who take their watchlists seriously (zero streaming or playback chrome). It gives you a unified command center to log **movies**, **TV series**, and **anime** — and harnesses **Google Gemini** to discover what to watch next.

With **v3.5**, Loopa has been completely redesigned in **Material 3 Expressive**: **5 curated Color Worlds** (Electric Lavender flagship, Cobalt Coral, Acid Studio, Solar Cinema, Cyan Surge) with both **Light Editorial** and **Dark Cinematic** modes, Android 12+ Monet Dynamic Color, a **5-Voice Expressive Typography Scale**, tactile spring-physics motion, **12-Wave Episode Pulse** widgets, **Stepped Pixel-Arch** AI Vibe Picks, and a **Stacked Cardfolio Collection Deck**.

Under the hood, Loopa is architected for resilience. A battle-tested **Offline-First, Last-Write-Wins (LWW) synchronization protocol** ensures your data is always captured locally first and reconciled with the cloud gracefully — whether you're on a subway, a plane, or a remote cabin.

> **Current Version: `v3.5`** — The Material 3 Expressive Redesign. Synchronized 1:1 token & pure-vector brand architecture across Native Android (`app/`) and Web PWA (`website/`), 5 dual-mode Color Worlds synced in real time via Supabase, and 1-click multi-format data portability.

---

## <img src="assets/icons/zap.svg" width="22" align="center" alt=""> Key Features

| Feature | Description |
| :--- | :--- |
| <img src="assets/icons/bot.svg" width="16" align="center" alt=""> &nbsp; **AI Semantic Smart Search** | Discover media using natural language, vibe, plot description, or aesthetic (e.g., *"dystopian movie with synthwave soundtrack"*). Powered by Gemini 2.5 Flash Lite + Groq edge reasoning. |
| <img src="assets/icons/git-merge.svg" width="16" align="center" alt=""> &nbsp; **1-Click Data Portability** | Universal JSON & RFC 4180 CSV export + full import support for **Letterboxd**, **IMDb**, **MyAnimeList XML**, and **Trakt.tv** with automatic TMDB/Jikan metadata enrichment. |
| <img src="assets/icons/cloud-sync.svg" width="16" align="center" alt=""> &nbsp; **Realtime Cross-Device Sync** | Instant bi-directional synchronization via Supabase Realtime subscriptions. Log something on the web and watch it appear on your Android device in real time. |
| <img src="assets/icons/wifi-off.svg" width="16" align="center" alt=""> &nbsp; **Offline-First Resilience** | A robust LWW conflict resolution engine. Data is persisted locally first (`Room DB v9` with indices / IndexedDB `IDBStore`), queued if offline, and flushed on reconnection. |
| <img src="assets/icons/tv.svg" width="16" align="center" alt=""> &nbsp; **Unified Media Universe** | Track movies, multi-season TV shows with per-episode logging, and anime — all from a single, unified interface powered by **TMDB**, **AniList**, **Kitsu**, and **Jikan**. |
| <img src="assets/icons/palette.svg" width="16" align="center" alt=""> &nbsp; **Material 3 Expressive UI** | 5 dual-mode Color Worlds (Light Editorial & Dark Cinematic), Android 12+ Monet Dynamic Color, 5-Voice typography, and spring-physics motion. |
| <img src="assets/icons/rocket.svg" width="16" align="center" alt=""> &nbsp; **Installable Web PWA** | Fully compliant Progressive Web App with SVG favicon, maskable/any PNG icons, Web App Manifest, and Service Worker (`sw.js` `loopa-m3e-cache-v11`). |
| <img src="assets/icons/smartphone.svg" width="16" align="center" alt=""> &nbsp; **Modular Jetpack Compose UI** | Native Android M3 Expressive architecture (`DiscoverScreen`, `SearchScreen`, `MyListsScreen`, `MediaDetailScreen`, `SettingsScreen`, `ExpressiveComponents`) + adaptive & monochrome launcher vectors. |
| <img src="assets/icons/lock.svg" width="16" align="center" alt=""> &nbsp; **Secure Multi-LLM Edge Proxy** | Hardened Cloudflare Worker routing requests to Gemini 2.5 Flash Lite, Groq (GPT OSS 120B), and OpenRouter with 24h edge caching. |

---

## <img src="assets/icons/layers.svg" width="22" align="center" alt=""> Architecture & Tech Stack

Loopa is a unified system bridging a Native Android application and a high-performance Progressive Web App, both backed by a real-time cloud database and a secure edge AI proxy.

```
┌─────────────────────────────────────────────────────────────────┐
│                         LOOPA ECOSYSTEM                         │
│                                                                 │
│   ┌──────────────────┐         ┌──────────────────────────┐     │
│   │  Android Client  │         │      Web Client (PWA)    │     │
│   │                  │         │                          │     │
│   │  Kotlin +        │         │  HTML5 + Vanilla JS +    │     │
│   │  Jetpack Compose │         │  Tailwind CSS (Static)   │     │
│   │  Room DB (v9)    │         │  IndexedDB (IDBStore)    │     │
│   │  DataPortability │         │  Portability Engine      │     │
│   │  PendingOpEntity │         │  Service Worker (sw.js)  │     │
│   └────────┬─────────┘         └───────────┬──────────────┘     │
│            │                               │                    │
│            └──────────────┬────────────────┘                    │
│                           │                                     │
│                ┌──────────▼──────────┐                          │
│                │      SUPABASE       │                          │
│                │  PostgreSQL 15+     │                          │
│                │  GoTrue Auth        │                          │
│                │  Realtime (WS)      │                          │
│                │  PostgREST REST API │                          │
│                └──────────┬──────────┘                          │
│                           │                                     │
│              ┌────────────▼──────────────┐                      │
│              │    Cloudflare Worker      │                      │
│              │    (loopa-ai-proxy)       │                      │
│              │    Fast & Semantic API    │                      │
│              └────────────┬──────────────┘                      │
│                           │                                     │
│                ┌──────────▼───────────┐                         │
│                │  Gemini 2.5 / Groq   │                         │
│                └──────────────────────┘                         │
└─────────────────────────────────────────────────────────────────┘
```

### <img src="assets/icons/smartphone.svg" width="18" align="center" alt=""> 1. Native Android Client

Built natively using Jetpack Compose and Material 3 Expressive design tokens — featuring custom geometry primitives, spring motion, and Android 13+ Material You monochrome icon support.

| Layer | Technology |
| :--- | :--- |
| **UI Framework** | Kotlin + Jetpack Compose (`DiscoverScreen`, `MyListsScreen`, `SearchScreen`, `MediaDetailScreen`, `SettingsScreen`) |
| **Architecture Pattern** | MVVM with `StateFlow` and Coroutines/Flow |
| **Local Persistence** | Room Database (v9) with indices (`listName`, `mediaType`, `updatedAt`) + `PendingOpEntity` |
| **Data Portability** | `DataPortabilityManager` (JSON, CSV, Letterboxd, IMDb, MAL XML, Trakt) |
| **Networking** | Supabase Android SDK (PostgREST, Auth, Realtime) + Retrofit/Moshi Edge API |
| **Media APIs** | TMDB, Jikan, AniList, Kitsu via parallel async hydration |

### <img src="assets/icons/globe.svg" width="18" align="center" alt=""> 2. High-Performance Web App (PWA)

A lightweight, zero-bundler web experience engineered for speed, offline resilience, and maximum fluidity.

| Layer | Technology |
| :--- | :--- |
| **Core** | HTML5 + Vanilla JavaScript (No bundler, no framework overhead, < 200 KB total footprint) |
| **Styling** | Material 3 Expressive CSS Custom Properties (`css/m3-expressive-tokens.css` + `css/app.css`) |
| **Storage Engine** | Asynchronous IndexedDB (`IDBStore` in `js/storage.js`) with auto-migration from legacy `localStorage` |
| **Data Portability** | `js/portability.js` client engine (JSON, CSV, Letterboxd, IMDb, MAL XML, Trakt) |
| **Offline Caching** | Service Worker (`sw.js` `loopa-m3e-cache-v11`) with offline fallback |
| **Virtual Rendering** | `IntersectionObserver` API for progressive Watchlist DOM rendering |
| **Sync Client** | Supabase JS SDK + Realtime single-row sync + Edge Fast/Semantic API |

### <img src="assets/icons/cloud.svg" width="18" align="center" alt=""> 3. Backend & Cloud Infrastructure

| Service | Role |
| :--- | :--- |
| **Supabase (PostgreSQL 15+)** | Primary database, user authentication (GoTrue), and Realtime WebSocket subscriptions |
| **Supabase Realtime** | Broadcasts `INSERT/UPDATE/DELETE` events to all connected clients for live cross-device sync |
| **Supabase Auth (GoTrue)** | Email-based authentication with Row-Level Security (RLS) policies |
| **Cloudflare Worker** (`loopa-ai-proxy`) | Edge proxy — `/api/search/fast`, `/api/search/semantic`, `/api/media/details`, `/api/recommendations` |
| **Multi-LLM Pipeline** | Gemini 2.5 Flash Lite + Groq (GPT OSS 120B) + OpenRouter fallback |
| **Media APIs** | TMDB, AniList, Kitsu, and Jikan |

---

## <img src="assets/icons/git-merge.svg" width="22" align="center" alt=""> Data Flow & Synchronization

Loopa's offline-first protocol is a core pillar of the architecture. The entire flow is designed around the guarantee that **a user action is never lost**, regardless of network state.

```
User Action
    │
    ▼
Local Write (Instant)
├── Android: Room DB (INSERT / UPDATE)
└── Web:     Memory State + drawerDBEntry
    │
    ▼
Network Mutation Attempt ───────────────────────────────────┐
    │                                                       │ FAIL
    │ SUCCESS                                               ▼
    ▼                                                Offline Queue
Supabase REST / PostgREST                 ├── Android: PendingOpEntity (Room)
    │                                     └── Web:     loopa_sync_queue (LocalStorage)
    ▼                                                       │
Realtime Broadcast ◄────────── Reconnection Flush (FIFO) ◄──┘
    │                                 (ConnectivityManager / window.ononline)
    ▼
All Connected Clients Updated
```

### Conflict Resolution: Last-Write-Wins (LWW)

When a queued operation is flushed to Supabase on reconnection, the system compares the operation's local `timestamp` against the server's `updated_at` column:

| Scenario | Outcome |
| :--- | :--- |
| Local timestamp is **newer** than server | Operation is applied to Supabase |
| Server timestamp is **newer** than local | Queued operation is discarded (server wins) |
| Timestamps are **equal** | No-op |

This symmetrical LWW strategy prevents data corruption when multiple devices write the same record concurrently while offline.

---

## <img src="assets/icons/bot.svg" width="22" align="center" alt=""> AI Recommendation Engine

The AI feature is a full pipeline — not just a simple chat prompt.

```
1. CONTEXT CONSTRUCTION
   Client assembles: watched list + genres + ratings + current interaction

       │
       ▼

2. EDGE PROXY DISPATCH
   Request sent to Cloudflare Worker (loopa-ai-proxy)
   API Key never touches the client browser or Android app

       │
       ▼

3. GEMINI API CALL
   Worker proxies request securely to Google Gemini

       │
       ▼

4. STRUCTURED RESPONSE
   Gemini returns strictly typed JSON:
   {
     "title":       "...",
     "mediaType":   "movie | tv | anime",
     "genre":       "...",
     "releaseYear": "...",
     "reasoning":   "..."
   }

       │
       ▼

5. PARALLEL POSTER HYDRATION
   Client fires concurrent async requests to TMDB + Jikan
   to fetch poster images and canonical IDs for all recommendations
```

Each recommendation is immediately actionable — pre-hydrated with real poster art and a direct path to add it to your watchlist.

---

## <img src="assets/icons/palette.svg" width="22" align="center" alt=""> Material 3 Expressive Design System

Loopa's visual identity is a **single source of truth** documented in [`docs/DESIGN.md`](docs/DESIGN.md) and shared 1:1 between Jetpack Compose (`app/src/main/java/com/loopa/ui/theme/`) and CSS Custom Properties (`website/css/m3-expressive-tokens.css`).

> Vibrant, tactile, editorial **Material 3 Expressive** — featuring pure-vector adaptive branding, 5 dual-mode Color Worlds, a 5-voice typographic hierarchy, and physics-based spring motion.

### 5 Expressive Color Worlds (Light & Dark)

| World | Editorial Stage (Light / Dark) | Active Pill Accent | Signature Pop Accents |
| :--- | :--- | :--- | :--- |
| **1. Electric Lavender *(Flagship)*** | `#CA94FF` / `#260738` | `#3A006E` / `#CA94FF` | Acid-Lime `#EAFF96`, Candy Coral `#FF7878`, Electric Cyan `#00B2FF` |
| **2. Cobalt Coral** | `#0E42E0` / `#091C5E` | `#FF6B63` | Electric Cyan `#00B2FF`, Lavender `#CA94FF` |
| **3. Acid Studio** | `#EAFF96` / `#141A07` | `#121700` / `#EAFF96` | Periwinkle `#9FA8FF`, Ice Sky `#BDD2FF` |
| **4. Solar Cinema** | `#FFA970` / `#3B1304` | `#4D1700` / `#FFB580` | Terracotta `#E05224`, Acid-Lime `#EAFF96` |
| **5. Cyan Surge** | `#33C4FF` / `#06253D` | `#032A42` / `#33C4FF` | Midnight Indigo `#0B1433`, Periwinkle `#989BFF` |

### 5-Voice Typography Scale

| Voice | Typeface | Role |
| :--- | :--- | :--- |
| **Voice 1 — Editorial Display** | `Instrument Serif` (Reg / Italic) | Spotlight & detail hero wordmarks |
| **Voice 2 — Wide Brand Display** | `Syne` (Bold `700` / ExtraBold `800`) | Finalized `Loopa` brand wordmark & section headers |
| **Voice 3 — Morphing Numerals** | `Big Shoulders Display` (`200 ↔ 900`) | 2×2 Watch Rhythm stat tiles & celebration stickers |
| **Voice 4 — Technical Monospace** | `JetBrains Mono` (`500` / `700`) | Metadata grids, episode codes, counts, sync chips |
| **Voice 5 — Readable UI Body** | `Plus Jakarta Sans` (`400–700`) | Synopses, list rows, dialogs, navigation labels |

### Brand & Iconography System
- **Logo Mark**: Tactile `9.5px` capsule infinity ribbon with a seamless `9.5px` Candy Coral play triangle nested at the crossover, paired with true-vector **Syne Bold** outlines in `website/assets/logo.svg`.
- **Android Adaptive & Monochrome**: Pure `<vector>` launcher drawables (`ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `ic_launcher_monochrome.xml`) for Android 13+ Material You themed icons.
- **PWA & Web**: `website/assets/favicon.svg`, `icon-192.png`, `icon-512.png`, and `icon-maskable-512.png`, plus live theme-adaptive SVG brand marks in both Android Compose (`LoopaBrandMark`) and Web (`renderLoopaBrandMark`).

---

## <img src="assets/icons/folder.svg" width="22" align="center" alt=""> Project Structure

```text
loopa/
├── app/                          # Android Native Project (Kotlin/Compose)
│   └── src/main/
│       ├── res/                  # M3 Expressive fonts, adaptive/monochrome vectors & mipmaps
│       └── java/com/loopa/
│           ├── data/             # Portability, local preview & theme preferences
│           ├── db/               # Room entities, DAOs, Migrations
│           ├── model/            # Media, search & remote sync DTOs
│           ├── network/          # TMDB, Jikan, AniList, Kitsu & AI proxy APIs
│           ├── ui/               # Jetpack Compose Screens, ExpressiveComponents & Theme
│           └── viewmodel/        # StateFlow management (MVVM)
│
├── website/                      # Web App (PWA: HTML5 / Vanilla JS / M3E CSS)
│   ├── index.html                # Main SPA entry + SVG favicon
│   ├── manifest.json             # PWA manifest (any + maskable icons)
│   ├── sw.js                     # Service Worker (loopa-m3e-cache-v11)
│   ├── assets/                   # logo.svg, favicon.svg, icon-192/512/maskable-512.png
│   ├── css/
│   │   ├── m3-expressive-tokens.css  # 5 Color Worlds (Light & Dark) & 5-Voice tokens
│   │   └── app.css               # Expressive layout, springs & component styles
│   └── js/
│       ├── api.js                # Edge Search & TMDB/AniList/Jikan API integrations
│       ├── app.js                # App state, UI rendering & adaptive brand mark
│       ├── backend-adapter.js    # Unified Supabase / Local vault adapter
│       ├── i18n.js               # Localization & RTL layout support
│       ├── portability.js        # JSON, CSV, Letterboxd, IMDb, MAL XML & Trakt engine
│       ├── search-engine.js      # Client-side fuzzy index & search engine
│       ├── storage.js            # IndexedDB / localStorage persistence
│       └── supabase.js           # Supabase DB operations & offline sync queue
│
├── ai-proxy-worker/              # Cloudflare Worker (loopa-ai-proxy)
│
└── docs/                         # Core Project Documentation
    ├── ARCHITECTURE.md           # System architecture blueprint
    ├── CONTEXT.md                # Executive summary & platform analysis
    ├── DESIGN.md                 # Visual identity & design tokens
    └── MEMORY.md                 # Session state & milestone tracker
```

---

## <img src="assets/icons/rocket.svg" width="22" align="center" alt=""> Getting Started

### Prerequisites

Before running Loopa locally, provision the following services:

| Service | What You Need |
| :--- | :--- |
| [Supabase](https://supabase.com) | Project `URL` and `ANON_KEY`. Enable Email Auth. |
| [TMDB](https://www.themoviedb.org/settings/api) | API Key (v3 auth) |
| [Cloudflare Workers](https://workers.cloudflare.com/) | Deploy `ai-proxy-worker/` with your Gemini API Key as a Worker Secret |
| [Google Gemini](https://ai.google.dev/) | API Key (stored as a Cloudflare Worker secret — **never** client-side) |

### <img src="assets/icons/globe.svg" width="16" align="center" alt=""> Running the Web App

```bash
# 1. Navigate to the website directory
cd website

# 2. Configure your API keys in js/config.js
#    (Supabase URL, Supabase Anon Key, TMDB Key, AI Proxy URL)

# 3. Serve locally — any static file server works
python -m http.server 8000
# OR
npx serve .
```

Open `http://localhost:8000` in your browser.

### <img src="assets/icons/smartphone.svg" width="16" align="center" alt=""> Running the Android App

```bash
# 1. Open the /app directory in Android Studio (Hedgehog or newer)

# 2. Create local.properties in the project root:
#    SUPABASE_URL=https://your-project-id.supabase.co
#    SUPABASE_ANON_KEY=your-anon-key
#    TMDB_API_KEY=your-tmdb-key
#    AI_PROXY_URL=https://loopa-ai-proxy.your-worker.workers.dev

# 3. Sync Gradle and build
./gradlew assembleDebug

# 4. Install on a connected device or emulator
adb install app/build/outputs/apk/debug/app-debug.apk
```

> For a pre-built APK, grab the latest release from the [GitHub Releases page](https://github.com/Dragonballsuper-1995/loopa/releases).

### <img src="assets/icons/cloud.svg" width="16" align="center" alt=""> Deploying the AI Proxy Worker

```bash
# 1. Navigate to the worker directory
cd ai-proxy-worker

# 2. Install Wrangler CLI
npm install -g wrangler

# 3. Authenticate with Cloudflare
wrangler login

# 4. Store your Gemini API key as a secret (never in plaintext)
wrangler secret put GEMINI_API_KEY

# 5. Deploy to the Cloudflare edge
wrangler deploy
```

---

## <img src="assets/icons/git-pull-request.svg" width="22" align="center" alt=""> Contributing

Contributions are welcome. Before opening a pull request, please read the documentation in the `/docs` directory to align with the established architecture and design system.

**Key rules:**
- The design system (`DESIGN.md`) is the **single source of truth** - do not introduce ad-hoc colors, fonts, or shadow styles.
- All data writes must go through the offline-first flow (local persistence first, then network).
- Android UI must use the defined Compose theme tokens, not raw hardcoded values.
- Open an issue first to discuss significant features or architectural changes.

---

<br>

<div align="center">
  <img src="website/assets/logo.svg" width="144" alt="Loopa Logo">
  <br>
  <sub>Built with obsession by <b>Dragonballsuper-1995</b>.</sub>
  <br><br>
  <sub>
    <a href="https://loopa1.netlify.app/">Web App</a> &nbsp;•&nbsp;
    <a href="https://github.com/Dragonballsuper-1995/loopa/releases">Android APK</a> &nbsp;•&nbsp;
    <a href="https://loopa-4e92d.web.app/">Firebase Mirror</a> &nbsp;•&nbsp;
    <a href="https://loopa1.vercel.app/">Vercel Mirror</a> &nbsp;•&nbsp;
    <a href="https://dragonballsuper-1995.github.io/loopa/">GitHub Pages Mirror</a>
  </sub>
</div>
