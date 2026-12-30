<div align="center">
  <img src="logo.svg" alt="Loopa Logo" width="56" />
  <h1>Loopa V3.5: Visual Gallery</h1>
  <p><strong>Material 3 Expressive · Web PWA &amp; Android Jetpack Compose</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Version-V3.5-D2B4FF?style=for-the-badge&labelColor=240046&color=D2B4FF" alt="Loopa V3.5" />
    <img src="https://img.shields.io/badge/Design-Material_3_Expressive-D2B4FF?style=for-the-badge&labelColor=240046&color=D2B4FF" alt="Material 3 Expressive" />
    <img src="https://img.shields.io/badge/Theme-Electric_Lavender-E2F87B?style=for-the-badge&labelColor=240046&color=E2F87B" alt="Electric Lavender" />
    <img src="https://img.shields.io/badge/Web-PWA-3B0070?style=for-the-badge&labelColor=1B0A2B&color=D2B4FF" alt="Web PWA" />
    <img src="https://img.shields.io/badge/Android-Jetpack_Compose-3B0070?style=for-the-badge&labelColor=1B0A2B&color=D2B4FF" alt="Android Jetpack Compose" />
  </p>

  <p>
    <a href="../README.md">← Back to README</a> &nbsp;•&nbsp;
    <a href="#1-home">Home</a> &nbsp;•&nbsp;
    <a href="#2-search-discovery">Search</a> &nbsp;•&nbsp;
    <a href="#3-fast-search-results">Fast Search</a> &nbsp;•&nbsp;
    <a href="#4-ai-vibe-search-results">AI Vibe Search</a> &nbsp;•&nbsp;
    <a href="#5-media-detail--where-to-watch">Media Detail</a> &nbsp;•&nbsp;
    <a href="#6-collections-my-lists">Collections</a> &nbsp;•&nbsp;
    <a href="#7-settings--connected-trackers">Settings</a> &nbsp;•&nbsp;
    <a href="#8-v35-webhooks-data-portability--return-to-track">V3.5 Sync &amp; Portability</a>
  </p>

  <img src="gallery/gallery_preview.webp" alt="Loopa V3.5 Material 3 Expressive Visual Gallery Banner" width="100%" />
</div>

---

## 1. Home

Format breakdown metrics (`Movies Watched`, `Series Watched`, `Anime Watched`, `Total Hours`) in tabular numerals, **My Lists** collections, theme toggle, and header sign-in pill.

| Web PWA (Desktop) | Android App (Pixel 9 Pro) |
| :---: | :---: |
| <img src="gallery/web_home.webp" alt="Loopa Web Home" width="540" /> | <img src="gallery/app_home.webp" alt="Loopa Android Home" width="240" /> |

---

## 2. Search (Discovery)

Unified search bar with Fast / AI Vibe toggle, media-type filter chips (`All`, `Movies`, `Series`, `Anime`), curated **Mood Prompts**, localized headings (**Search**, **Personalized For You**, **Trending Now**), and instant poster feeds.

| Web PWA (Desktop) | Android App (Pixel 9 Pro) |
| :---: | :---: |
| <img src="gallery/web_search.webp" alt="Loopa Web Search Discovery" width="540" /> | <img src="gallery/app_search.webp" alt="Loopa Android Search Discovery" width="240" /> |

---

## 3. Fast Search Results

Instant TMDB & Jikan keyword matching with exact match counts, format tags, community scores, and one-tap collection actions.

| Web PWA (Desktop) | Android App (Pixel 9 Pro) |
| :---: | :---: |
| <img src="gallery/web_search_fast.webp" alt="Loopa Web Fast Search Results" width="540" /> | <img src="gallery/app_search_fast.webp" alt="Loopa Android Fast Search Results" width="240" /> |

---

## 4. AI Vibe Search Results

Natural-language mood discovery powered by **Gemini 2.5 Flash** via the Cloudflare Worker proxy (`loopa-ai-proxy`).

| Web PWA (Desktop) | Android App (Pixel 9 Pro) |
| :---: | :---: |
| <img src="gallery/web_search_vibe.webp" alt="Loopa Web AI Vibe Search Results" width="540" /> | <img src="gallery/app_search_vibe.webp" alt="Loopa Android AI Vibe Search Results" width="240" /> |

---

## 5. Media Detail & Where to Watch

Full-bleed backdrop header, release runtime, watched toggle, 1–10 interactive rating slider, synopsis, and **live Where to Watch streaming/rent providers** (TMDB / JustWatch deep links, region badges, and provider logos in `FlowRow` chips).

| Web PWA (Desktop) | Android App (Pixel 9 Pro) |
| :---: | :---: |
| <img src="gallery/web_detail.webp" alt="Loopa Web Media Detail with Where to Watch" width="540" /> | <img src="gallery/app_detail.webp" alt="Loopa Android Media Detail with Where to Watch FlowRow chips" width="240" /> |

---

## 6. Collections (My Lists)

Dedicated collection browser with **Quick Log**, Grid/List toggle, status & format filters, and sort controls.

| Web PWA (Desktop) | Android App (Pixel 9 Pro) |
| :---: | :---: |
| <img src="gallery/web_collections.webp" alt="Loopa Web Collections" width="540" /> | <img src="gallery/app_collections.webp" alt="Loopa Android Collections" width="240" /> |

---

## 7. Settings & Connected Trackers

Supabase Cloud Account & LWW Sync, **5 Expressive Color Worlds**, theme mode & **Duotone Posters**, plus **Connected Trackers & Media Servers** (**AniList**, **MyAnimeList**, **Kitsu**, **SIMKL**, **TMDB Account**, and **Media Server Webhook** with clean subtitles and Trakt file-import explanation).

| Web PWA (Desktop) | Android App (Pixel 9 Pro) |
| :---: | :---: |
| <img src="gallery/web_settings.webp" alt="Loopa Web Connected Trackers and Media Servers" width="540" /> | <img src="gallery/app_settings.webp" alt="Loopa Android Connected Trackers and Media Server Webhook" width="240" /> |

---

## 8. V3.5 Webhooks, Data Portability & Return-to-Track

Expanded **Media Server Webhook** client URLs (**Jellyfin**, **Kodi**, **Plex**, **Stremio**) with the Trakt file-import note on Web, **Data Portability** with **Netflix `ViewingActivity.csv`** and **TV Time GDPR CSV** import guidance on Android, and the outbound **Return-to-Track** confirmation dialog after launching a streaming provider.

| Web Media Server Webhooks | Android Data Portability | Android Return-to-Track Prompt |
| :---: | :---: | :---: |
| <img src="gallery/web_trackers.webp" alt="Loopa Web Expanded Media Server Webhook Client URLs and Trakt Note" width="460" /> | <img src="gallery/app_portability.webp" alt="Loopa Android Data Portability with Netflix and TV Time CSV Import" width="220" /> | <img src="gallery/app_return_prompt.webp" alt="Loopa Android Return-to-Track Confirmation Dialog" width="220" /> |

---

<div align="center">
  <a href="../README.md">← Back to README</a>
</div>
