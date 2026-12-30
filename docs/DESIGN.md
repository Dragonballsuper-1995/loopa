# Loopa v3.5 Material 3 Expressive Design System
*Single Source of Truth across Native Android (`app/`) and Progressive Web App (`website/`)*

---

## 1. Executive Summary & Design Vision

Loopa is a pure, hyper-focused media tracker for Movies, TV Series, and Anime (zero embedded video playback chrome, with lightweight outbound **Where to Watch** deep-link handoffs and Return-to-Track prompts). The v3.5 design system elevates Loopa into a vibrant, tactile, editorial **Material 3 Expressive** experience specifically tailored for media tracking.

Taking inspiration from Material 3 Expressive's design foundation:
- **Cinematic Spotlight Marquee**: Full-bleed hero stage with dramatic editorial typography, duotone color glazing, and technical monospace metadata dossiers.
- **Episode Pulse & Active Tracking**: Purpose-built media tracking widget with an organic 12-wave progress ring, center `+1 Ep` tactile squircle action, and spring-animated celebratory feedback.
- **AI Semantic Vibe Showcase**: Curated media discovery powered by Gemini 2.5 Flash Lite with expressive stepped-arch silhouettes and animated wavy progress indicators.
- **Media Collection Deck & Watch Rhythm Dashboard**: High-impact status category deck (Watching, Plan to Watch, Completed, On Hold, Dropped) paired with interactive weight-morphing telemetry tiles (`HOURS`, `ACTIVE`, `EPISODES`, `SCORE`).
- **5 Curated Color Worlds**: High-saturation dual-mode palettes (Electric Lavender flagship, Cobalt Coral, Acid Studio, Solar Cinema, Cyan Surge) with Light Editorial and Dark Cinematic schemes, plus Android 12+ Monet Dynamic Color support.
- **5-Voice Editorial Typography Scale**: Theatrical typographic pairing combining editorial italic serifs, wide outlined grotesques, tall weight-morphing numerals, precision technical monospace, and clean UI sans.
- **Physics-Based Spring Motion**: Always-on natural physical momentum, lively overshoot bounce on shape morphs, digit rolls, `sharedBounds` transitions, haptics, predictive back, and wavy indicators as Loopa's signature feel.
- **Zero-Compromise Parity**: A unified W3C token pipeline (`design-tokens/loopa-tokens.json` + `design-tokens/build-tokens.mjs`) synchronizing Jetpack Compose (`app/`) and CSS Custom Properties (`website/`), including `Theme.Loopa` day/night edge-to-edge launch theming and crisp `prefers-contrast: more` borders.

---

## 2. Signature Color Architecture (5 Expressive Worlds)

Each Color World defines high-saturation signature hero stages, chromatic pop accents, and WCAG AA/AAA-compliant surface/content pairings. Theme preferences (active Color World + Light/Dark/System mode) synchronize across devices in real time via Supabase Auth user metadata (`raw_user_meta_data.color_world` and `raw_user_meta_data.theme_mode`).

### 2.1 The 5 Expressive Color Worlds Matrix

All 5 worlds ship with complete Material 3 Light and Dark schemes (`lightColorScheme` / `darkColorScheme`) alongside extended Expressive chromatic tokens (`LoopaExpressiveColors` / CSS custom properties):

| World | Editorial Stage Canvas | Active Pill Accent | Inactive Pill | Pop Accents & Indicators |
| :--- | :--- | :--- | :--- | :--- |
| **1. Electric Lavender *(Flagship Default)*** | `#CA94FF` (Light) / `#260738` (Dark) | `#3A006E` (Light) / `#CA94FF` (Dark) | `#FFFFFF` (Light) / `#3C1757` (Dark) | Acid-Lime `#EAFF96`, Candy Coral `#FF8C8C`, Periwinkle `#9FA8FF`, Ice Sky `#BDD2FF`, Royal Cobalt `#0E42E0`, Cyan `#00B2FF`, Royal Violet `#7C2AE8` |
| **2. Cobalt Coral** | `#0E42E0` (Light) / `#091C5E` (Dark) | `#FF6B63` (Vermilion Coral) | `#FFFFFF` (Light) / `#1A2D6E` (Dark) | Electric Cyan `#00B2FF`, Velvet Aubergine `#260738`, Royal Cobalt `#0E42E0`, Lavender `#CA94FF` |
| **3. Acid Studio** | `#EAFF96` (Light) / `#141A07` (Dark) | `#121700` (Light) / `#EAFF96` (Dark) | `#FFFFFF` (Light) / `#222B12` (Dark) | Periwinkle `#9FA8FF`, Pitch Obsidian `#0B0A10`, Ice Sky `#BDD2FF`, Royal Purple `#545CE8` |
| **4. Solar Cinema *(Heritage)*** | `#FFA970` (Light) / `#3B1304` (Dark) | `#4D1700` (Light) / `#FFB580` (Dark) | `#FFFFFF` (Light) / `#52200E` (Dark) | Terracotta `#E05224`, Espresso `#2B0E04`, Acid-Lime `#EAFF96`, Coral Vermilion `#FF7A59` |
| **5. Cyan Surge** | `#33C4FF` (Light) / `#06253D` (Dark) | `#032A42` (Light) / `#33C4FF` (Dark) | `#FFFFFF` (Light) / `#103757` (Dark) | Midnight Indigo `#0B1433`, Periwinkle `#989BFF`, Electric Cyan `#00B2FF`, Azure `#009CE0` |

### 2.2 Core Surface & Background Token Matrix

| Token Role | 1. Electric Lavender | 2. Cobalt Coral | 3. Acid Studio | 4. Solar Cinema | 5. Cyan Surge |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `surface (Light)` | `#F8EEFF` | `#F3F6FF` | `#F6FBE8` | `#FFF6F0` | `#F0FAFF` |
| `onSurface (Light)` | `#150821` | `#0A132C` | `#131808` | `#26140A` | `#041A26` |
| `surface (Dark)` | `#120B1A` | `#091026` | `#0D0F12` | `#1A0D08` | `#081321` |
| `onSurface (Dark)` | `#F5E9FF` | `#E9EFFF` | `#F2F6E6` | `#FFEDE2` | `#E4F6FF` |
| `surfaceVariant (Light)` | `#EAD7FA` | `#DDE5FA` | `#E3EDD0` | `#F6DFD2` | `#D4EEF9` |
| `surfaceVariant (Dark)` | `#2E1A42` | `#19264D` | `#23271D` | `#3B2116` | `#172B40` |
| `surfaceContainer (Light)` | `#EED9FF` | `#E2EAFF` | `#E7F0CE` | `#FDE4D6` | `#D8F1FF` |
| `surfaceContainer (Dark)` | `#231333` | `#162247` | `#1A1E21` | `#2E1910` | `#12243B` |
| `surfaceContainerLow (Light)` | `#F5E6FF` | `#ECF1FF` | `#EFF6DD` | `#FFEFE6` | `#E6F6FF` |
| `surfaceContainerLow (Dark)` | `#1A0F26` | `#0F1836` | `#131618` | `#24130C` | `#0D1B2E` |
| `surfaceContainerHigh (Light)` | `#E4C6FF` | `#D5E0FF` | `#DCE8BC` | `#F9D7C5` | `#C7E9FF` |
| `surfaceContainerHigh (Dark)` | `#2E1843` | `#1E2D5C` | `#23282B` | `#3A2116` | `#192F4D` |
| `outlineVariant (Light)` | `#D0B2EC` | `#BEC8E6` | `#C2CEAA` | `#E0C2B1` | `#B0D1E2` |
| `outlineVariant (Dark)` | `#492F63` | `#314275` | `#3B4230` | `#543628` | `#2A4359` |
| `dottedCanvasBg` | `#0B0A10` | `#0B0A10` | `#0B0A10` | `#0B0A10` | `#0B0A10` |
| `dotMatrixColor` | `#443B5C` | `#443B5C` | `#443B5C` | `#443B5C` | `#443B5C` |

---

## 3. Five-Voice Material 3 Expressive Typography Scale

```
┌────────────────────────────────────────────────────────────────────────┐
│ Voice 1: Editorial Italic Display  ─  Instrument Serif (Reg / Italic)  │
│ Giant 34sp–54sp, -1.4sp tracking, compressed editorial serif           │
│ Role: Discover & Detail Hero Stage Wordmarks                           │
│ (Kotlin compat alias: PlayfairDisplayFamily)                           │
├────────────────────────────────────────────────────────────────────────┤
│ Voice 2: Wide & Outlined Display   ─  Syne (Bold 700 / ExtraBold 800)  │
│ 24sp–36sp, wide uppercase/display, stroked hollow outline (2.2dp)      │
│ Role: Brand Header Titles, Collection Headers, AI Vibe Section Titles  │
├────────────────────────────────────────────────────────────────────────┤
│ Voice 3: Morphing Variable Numerals ─ Big Shoulders Display (200 ↔ 900)│
│ 44sp–56px tabular numerals morphing from Hairline to Heavy on tap      │
│ Role: 2x2 Watch Rhythm Tiles, Slanted Celebration Stickers (EP LOGGED!)│
├────────────────────────────────────────────────────────────────────────┤
│ Voice 4: Technical Monospace       ─  JetBrains Mono (500 / 700)       │
│ 10sp–16sp tabular monospace with compact line height                   │
│ Role: 2-Column Metadata Grids (Creator ↗, Runtime, S01·E05, Counts)    │
├────────────────────────────────────────────────────────────────────────┤
│ Voice 5: Readable UI Body          ─  Plus Jakarta Sans (400–700)      │
│ 11sp–15sp clean geometric sans-serif                                   │
│ Role: Synopses, List Row Metadata, Dialog Descriptions, Nav Labels     │
│ (Kotlin compat alias: DmSansFamily)                                    │
└────────────────────────────────────────────────────────────────────────┘
```

---

## 4. Custom Material 3 Expressive Geometry & Tactile Primitives

All geometry is implemented natively on Android via Compose `GenericShape` / vector paths / `Canvas`, and on Web via scalable SVG / CSS `clip-path` shapes.

1. **Duotone Editorial Poster Component (`LoopaPosterImage` / `.duotone-img`)**:
   - Renders media poster artwork through a dual-color matrix (`ColorMatrix` saturation attenuation + Violet glaze tint `rgba(156, 77, 255, 0.44)`).
   - Includes a floating 1-tap pill on the hero stage to instantly toggle between *Duotone* and *Full Natural RGB Color*.
2. **12-Wave Scalloped Circular Progress Ring (`WavyCircularBreathingRing` / `.wavy-ring`)**:
   - Organic sinusoidal 12-wave oscillating ring rotating around a centered squircle action button (`+1 Ep`).
   - Tapping triggers a tactile spring scale bounce (`0.88f -> 1.08f -> 1.0f`), advances progress by 1 episode, and surfaces a slanted `EP LOGGED!` sticker badge.
3. **Stepped Pixel-Arch Poster Crop (`SteppedPixelArchShape` / `.pixel-arch`)**:
   - Stair-stepped geometric polygon silhouette applied to poster artwork on the AI Vibe Picks carousel.
   - Paired with an animated white sinusoidal wavy linear progress bar and a vertical scrubber thumb.
4. **Interactive Stacked Media Collection Deck (`StackedWalletDeck` / `.wallet-deck`)**:
   - Overlapping deck of 3 tactile cards: Acid-Lime (`WATCHING` + 14-pt Starburst), Electric Periwinkle (`UP NEXT` + 4-lobe Clover), and Ice Sky (`COMPLETED` + 5-sided Pentagon).
   - Tapping any card springs it to the foreground with `LoopaMotion.spatialBouncy()` / `--spring-bouncy` and filters the watchlist.
5. **Weight-Morphing 2×2 Stat Tiles (`WeightMorphingStatTile` / `.stat-grid`)**:
   - Interactive Watch Rhythm dashboard tiles (`HOURS`, `ACTIVE`, `EPISODES`, `SCORE`).
   - Active tile expands with vivid Electric Cyan fill and Heavy Black (`wght: 900`) tall numerals; inactive tiles settle into tonal plum with Hairline Thin (`wght: 200`) numerals.
6. **Orbiting Poster Bubble Cluster (`PosterBubbleCluster` / `.bubble-cluster`)**:
   - Dynamic header on the Search tab showcasing varied-size circular and 8-lobe scalloped poster thumbnails orbiting together; tapping any bubble opens media details.
7. **Vivid Floating Pill Search Capsule**:
   - High-saturation outer pill container (`#00AEFF`) cradling a crisp pure-white inner input capsule with `[Fast | AI Vibe]` pill-in-pill toggle.
8. **Orchid Mist Media Scrubber Sheet**:
   - Full-bleed media sheet with editorial synopsis, 12dp thick lilac scrubber track with tall vertical plum thumb, circular `-1 Ep` rewind, and 68dp Royal Violet squircle `+1 Ep`.
9. **Detached Floating Lavender Toolbar with Embedded Royal Plum Split Button**:
   - Floating `#C38CFF` capsule hovering above the bottom insets with quick plum icons (`Sync`, `Notes`, `Share`) and an embedded `#3A006E` Split Button (`[✓ Status | ⌄]`).
10. **Expandable Candy-Coral Pill FAB Stack over Micro-Dotted Obsidian Scrim**:
    - Expanding the Coral FAB dims the viewport with a `#0B0A10` micro-dot matrix pattern (`#443B5C` dots at 18dp grid intervals) and springs out stacked Candy-Coral pills (`Log Movie`, `Log Series`, `Log Anime`, `Ask AI Vibe`) above a circular Coral `×`.
11. **Pill-in-Pill Segmented Toggles & Segmented Grouped Lists (`segmentedItemShape`)**:
    - Outer container with 24dp corner radii; inner adjacent items share tight 6dp inner corners with 2dp hair dividers.
12. **Expressive Morphing Polygon Loader**:
    - Continuous rotating and shape-morphing multi-lobe bloom ↔ starburst loader for AI Semantic Search and sync operations.
13. **Staggered Card Cascade Theme Transition (`themeCascadeWave` / `runCascadeThemeSwitch`)**:
    - Switching Light/Dark mode or any of the 5 Color Worlds triggers a radial spring-physics compression (`0.93` scale, `+6dp` vertical dip), overshoot (`1.018`–`1.022` scale, `-2dp` lift), and spring settle timed by Euclidean distance from the tapped control, swapping theme tokens at peak compression (`150ms`–`160ms`) without replaying on subsequent tab switches.
    - Switching primary tabs (`Home`, `Search`, `Settings`) triggers a staggered floating-island bounce (`0ms` / `24ms` / `32ms` / `48ms`, `0.94` → `1.035`–`1.036` → `1.0` scale), a spring-gliding active pill indicator across the navbar, and a crossfading stage entrance (`scale 0.955` → `1.0`) on both Android (`tabIslandBounce` + `SplitFloatingNavPill`) and Web (`bounceFloatingIslands` + `.nav-pill-indicator` + `.stage-outgoing`/`.anim-primary`).
14. **Bento Context Menu (`BentoMediaMenuOverlay` / `.loopa-bento-menu`)**:
    - Long-pressing media cards/rows on Android or right-clicking on Web opens a bordered `26dp` M3 Bento action container positioned to the right or left of the item with zero backdrop blur, exposing `+1 Ep` / `Mark Watched`, `Quick Rate`, `Collections`, `View Details`, and `Remove / Add to Library`.

---

## 5. Screen-by-Screen Architecture & Verification (V3.5 Unified Model)

Both Android (`app/`) and Web (`website/`) share an identical **3-Primary + 2-Secondary** layout:

1. **Home (`DiscoverScreen` / `renderHome`)**:
   - Open `LOOPA` header with theme-adaptive `LoopaBrandMark` and a quick `Sign in` / username pill.
   - `Format Breakdown` 2×2 tabular metric tiles (`Movies Watched`, `Series Watched`, `Anime Watched`, `Total Hours`).
   - `My Lists` visual collection cards (automatically seeded with `Movies`, `Series`, `Animes` on sign-in) + `+ New Collection`.
2. **Search (`SearchScreen` / `renderSearch`)**:
   - Single tonal search capsule (`Search title, genre, actor, or vibe...`) with Fast / AI Vibe mode toggle and `ALL` / `MOVIES` / `SERIES` / `ANIME` filter chips.
   - 2-row mood prompt chips (hidden while a query is active).
   - `Personalized For You` recommendation rail with `Like` / `Dislike` / `+ List` actions.
3. **Settings (`SettingsScreen` / `renderSettings`)**:
   - `Supabase Cloud Account & LWW Sync` card with email/password inputs, **Show/Hide Password** eye toggle, `Sign In` / `Sign Up`, `Sync Now`, and `Sign Out`.
   - `Connected Trackers & Media Servers` studio (AniList, MyAnimeList PKCE, Kitsu, SIMKL, TMDB Account, plus expandable Jellyfin/Kodi/Plex/Stremio `Media Server Webhook` URLs and Trakt 2025–2026 file-import note).
   - `Expressive Color Worlds` studio (5 palettes + `System` / `Light` / `Dark` + Android Dynamic Color + Duotone Posters).
   - Accessibility (`RTL Layout Direction`, keyboard focus traps, `prefers-contrast: more` borders) & `Data Portability` (JSON with strict validation, RFC 4180 CSV, **Netflix `ViewingActivity.csv`**, **TV Time GDPR CSV**, Letterboxd, IMDb, MAL XML, Trakt JSON).
4. **My Lists (Morph-Emerging Secondary)**:
   - Collection detail view with format/watch-status/genre filters, grid/list toggle, and inline `+1 Ep` steppers.
5. **Media Detail (Morph-Emerging Secondary)**:
   - Backdrop header, 2-column metadata dossier, **Where to Watch** section (wrapping `FlowRow` chips on Android; safe external chips + JustWatch/TMDB link on Web; `ON_RESUME` / `visibilitychange` Return-to-Track confirmation dialog after ≥3s), `Watched` Yes/No toggle, `1–10` rating slider, personal notes & diary date, collection membership picker, and season/episode checklist.

---

## 6. Brand Identity, SVG Logos & Multi-Platform Asset System

> [!NOTE]
> **Finalized Production Identity (v3.5)**: **Variant B: Tactile Loop + Seamless Intersection Play** (`9.5px` capsule infinity stroke paired with a `9.5px` rounded Play Triangle nested at the `(54, 54)` crossover) locked up with the **Syne ExtraBold (`800`)** `Loopa` wordmark.

### 6.1 Evolution from Legacy v2.3 Assets
Legacy archives (`legacy_app/` and `legacy_website/assets/`) used a dark-only `#060608` obsidian canvas, a thin white infinity loop with an `#FF5A36` play triangle on the right lobe, hardcoded `#FFFFFF` wordmark text (invisible on light backgrounds), and `#E8A87C` amber documentation icons. Interim `app/` launcher builds wrapped a raster JPG (`loopa_app_icon_1795425577407.jpg`), which could not scale crisply or tint for Android 13+ Material You Monochrome icons.

Material 3 Expressive v3.5 establishes a unified **pure-vector** brand asset pipeline:
- **Finalized Brand Mark Geometry (`108×108` Master ViewBox / `66dp` Safe Zone)**:
  - **Tactile Capsule Loop**: `9.5` stroke weight (`stroke-linecap="round"`) in Electric Lavender `#CA94FF` (back strand) and Lavender Mist `#F5E9FF` (front crossover strand).
  - **Seamless Intersection Play**: `9.5px`-tall rounded Play Triangle (`M51.07,50.55 L57.97,54 L51.07,57.45 Z`, `2.6` corner roundness) centered at the `(54, 54)` crossover with a `#260738` knockout halo (`7.54` stroke width) in Candy Coral `#FF7878`.
  - **Finalized Wordmark Typography**: **Syne Bold (`700`)** (`Loopa`, `-0.025em` tracking), exported as true vector glyph outlines from `syne_bold.ttf` inside standalone `website/assets/logo.svg` so it renders identically across GitHub, browsers, and offline environments.
- **Dual-Context Color Strategy**:
  - **Fixed Flagship Identity** (Android Launcher, PWA Icons, Favicon, `README.md`): Anchored in **World 1 Electric Lavender** (`#260738` Plum Stage, `#CA94FF` Electric Lavender, `#F5E9FF` Lavender Mist, `#FF7878` Candy Coral), with dual-theme `@media (prefers-color-scheme: dark)` wordmark adaptation in `logo.svg`.
  - **Theme-Adaptive UI Identity** (`LoopaBrandMark` in Android Compose `ExpressiveComponents.kt` / `DiscoverScreen.kt`, and `renderLoopaBrandMark()` in `website/js/app.js` for `.brand-dot` and `.brand-cluster`): Uses live Color World tokens (`stageBg` / `--stage-bg`, `onStage` / `--on-stage`, `coralFab` / `--coral-fab`) across all **5 Color Worlds** and **Light / Dark** modes.

### 6.2 Multi-Platform Asset Inventory & Specifications

| Surface / File | Format & Geometry | Dimensions / Safe Zone | Color & Theme Behavior |
| :--- | :--- | :--- | :--- |
| **Website Primary Logo**<br>`website/assets/logo.svg` | Scalable SVG horizontal lockup (Squircle badge + Variant B mark + true vector **Syne Bold** `Loopa` outlines) | `157×48` viewBox | Dual-contrast `#150821` (Light) / `#F5E9FF` (Dark) wordmark via `prefers-color-scheme` |
| **Website & App UI Brand Mark**<br>`website/js/app.js` (`renderLoopaBrandMark`)<br>`ExpressiveComponents.kt` (`LoopaBrandMark`) | Inline SVG / Compose `Canvas` (`viewBox="19 19 70 70"`) | `32px`–`36px` in Nav Rail `.brand-dot` & Hub Headers | Theme-adaptive across all 5 Color Worlds (`onStage`, `stageBg`, `coralFab`) |
| **Website Favicon**<br>`website/assets/favicon.svg` | Rounded-square `#260738` badge with cropped Variant B mark (`viewBox="0 0 70 70"`) | Legible down to `16×16` and `32×32` | Flagship `#260738` + `#CA94FF` / `#F5E9FF` + `#FF7878` |
| **PWA App & Maskable Icons**<br>`website/assets/icon-192.png`<br>`website/assets/icon-512.png`<br>`website/assets/icon-maskable-512.png` | Rasterized from Variant B master SVG (`website/manifest.json`) | `192×192`, `512×512` squircle (`any`); `512×512` full-bleed `#260738` (`maskable`, `66/108` safe zone) | Flagship Electric Lavender `#260738` + `#CA94FF` / `#F5E9FF` + `#FF7878` |
| **Android Adaptive Icon**<br>`app/src/main/res/drawable/ic_launcher_foreground.xml`<br>`app/src/main/res/drawable/ic_launcher_background.xml` | Pure Android `<vector>` drawables | `108dp × 108dp` viewport; foreground inside `66dp × 66dp` safe zone (`24..84` x, `41..67` y) | Background `#260738`; Foreground `#CA94FF` + `#F5E9FF` + `#FF7878` |
| **Android 13+ Monochrome Icon**<br>`app/src/main/res/drawable/ic_launcher_monochrome.xml` | Pure single-channel `<vector>` (`#FFFFFFFF` tintable paths, parted left/right lobes + play triangle) | `108dp × 108dp` viewport (`66dp` safe zone) | Referenced via `<monochrome>` in `mipmap-anydpi-v26/ic_launcher.xml` & `ic_launcher_round.xml` |
| **Android Mipmaps**<br>`app/src/main/res/mipmap-{mdpi..xxxhdpi}/ic_launcher*.png` | Exported from Variant B master SVG | `48px` (`mdpi`) to `192px` (`xxxhdpi`), squircle + round | Flagship Electric Lavender composite |
| **Docs & README Feature Icons**<br>`assets/icons/*.svg` (18 icons) | Lucide 24×24 stroke vectors (`stroke-width="2"`) | `24×24` viewBox | Recolored from legacy `#E8A87C` to M3 Electric Violet `#9C4DFF` |
