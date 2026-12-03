# Loopa — Material 3 Expressive Design System & Cross-Platform Directive (v3.0)

> **Single Source of Truth (`docs/DESIGN.md`)** for the **Loopa** Native Android App (Kotlin + Jetpack Compose) and Progressive Web App (HTML5 + Tailwind CSS + Vanilla JS).  
> Grounded in Google's [Material 3 Expressive](https://m3.material.io/blog/building-with-m3-expressive) evolution, [M3 Expressive Motion Theming](https://m3.material.io/blog/m3-expressive-motion-theming), and [Material Design 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3).

---

## 1. Strategic Creative Directive

### Evolution from Loopa v2.3 to Loopa v3.0 (M3 Expressive)

Loopa v2.3 established a bold identity—warm amber (`#E8A87C`) on deep charcoal (`#0F0E0C`)—but relied on dark-mode-only hard shadows, static corners, and rigid grid geometry. Material 3 Expressive—validated across 46 studies with more than 18,000 participants and shown to help users spot key UI elements up to 4x faster ([Material Design Blog](https://m3.material.io/blog/building-with-m3-expressive))—preserves Loopa's cinematic soul while unlocking emotional warmth, tactile spring physics, adaptive Light/Dark/Dynamic themes, and global accessibility.

### The 7 Expressive Tactics Applied to Loopa

| M3 Expressive Tactic | Loopa Application Across Android & Web |
| :--- | :--- |
| **1. Variety of Shapes** | Pair crisp `20dp` poster cards with expressive 35-shape decorative badges (Scalloped Cookie for AI Match %, Soft Burst for "New Episode", Arch/Pill for status chips) and shape-morphing press states (pill ↔ rounded square). |
| **2. Rich, Nuanced Color** | Evolve Loopa Amber (`#E8A87C`) into a full HCT tonal system with **Primary (Cinema Amber)**, **Secondary (Twilight Indigo)**, and **Tertiary (Anime Coral-Violet)** roles across 5 surface container elevation tiers—supporting Dark, Light, High-Contrast, and Poster-Extracted Dynamic Color. |
| **3. Guide Attention with Typography** | Introduce M3 Expressive **Emphasized Type Roles** using variable fonts (`Roboto Flex` / `DM Sans`) with optical size and weight axes: oversized display numerals for ratings/episode counters and bold editorial titles for hero spotlights. |
| **4. Contain Content for Emphasis** | Group media controls into distinct surface-tinted containers (`surfaceContainerLow` → `surfaceContainerHigh`), separating poster discovery from episode tracking and AI semantic prompts. |
| **5. Fluid, Natural Motion** | Replace linear/cubic duration curves with physics-based **Spatial Springs** (lively overshoot for shape morphs, sheets, and episode check-offs) and **Effects Springs** (high-damping, zero-overshoot for color/opacity). |
| **6. Component Flexibility** | Deploy M3 Expressive's new **Floating Toolbar**, **Split Button**, **Connected Button Group**, **FAB Menu**, **Morphing Loading Indicator**, and **Wavy Progress Bar**—adapting seamlessly from compact phones to desktop monitors. |
| **7. Intentional Hero Moments** | Concentrate maximum expressiveness on two signature moments: (1) **AI Semantic Discovery** (morphing shape loader + glowing amber-indigo hero card) and (2) **Episode / Movie Completion** (spring-driven shape morph + wavy progress surge). |

---

## 2. Three-Layer Design Token Architecture

Following systematic token architecture (`Primitive → Semantic → Component`), zero raw hex values or hardcoded durations are permitted in Compose screens or web stylesheets.

### Layer 1 & 2: Color System (Seed: `#E8A87C` Loopa Cinema Amber)

Loopa v3.0 expands beyond dark-only to support **Dark Cinematic (Default)**, **Light Editorial**, **High-Contrast (WCAG AAA ≥ 7:1)**, and **Dynamic Poster/Wallpaper HCT Color** (via Android `dynamicDarkColorScheme` / `dynamicLightColorScheme` and Web CSS Custom Properties).

| Semantic Token (Compose / CSS Variable) | Dark Cinematic (Default) | Light Editorial | WCAG Contrast Pairing & Role |
| :--- | :--- | :--- | :--- |
| `primary` (`--md-sys-color-primary`) | `#FFB68E` | `#8F4A20` | Primary CTAs, active indicators, AI sparkle accent (≥ 4.5:1 on `onPrimary`) |
| `onPrimary` (`--md-sys-color-on-primary`) | `#522306` | `#FFFFFF` | Text/icons on primary fills |
| `primaryContainer` (`--md-sys-color-primary-container`) | `#713610` | `#FFDBCA` | FABs, active nav pills, hero action containers |
| `onPrimaryContainer` (`--md-sys-color-on-primary-container`) | `#FFDBCA` | `#331200` | Text/icons on primary containers |
| `secondary` (`--md-sys-color-secondary`) | `#B9C3FF` | `#44559E` | TV Series accent, filter badges, secondary toggles |
| `secondaryContainer` (`--md-sys-color-secondary-container`) | `#2B3B7F` | `#DDE1FF` | Connected button group active fills, episode pills |
| `tertiary` (`--md-sys-color-tertiary`) | `#F3B3D7` | `#834469` | Anime universe accent, AI semantic reasoning chips |
| `tertiaryContainer` (`--md-sys-color-tertiary-container`) | `#672E51` | `#FFD8EC` | Anime category highlights, AI match badges |
| `surface` (`--md-sys-color-surface`) | `#141210` | `#FFF8F5` | Primary warm charcoal / warm ivory canvas |
| `surfaceContainerLowest` (`--md-sys-color-surface-container-lowest`) | `#0F0D0B` | `#FFFFFF` | Recessed media wells, input backdrops |
| `surfaceContainerLow` (`--md-sys-color-surface-container-low`) | `#1D1B18` | `#FCF1EC` | Navigation rail, list groups |
| `surfaceContainer` (`--md-sys-color-surface-container`) | `#221F1C` | `#F6EBE6` | Default media cards, bottom sheets |
| `surfaceContainerHigh` (`--md-sys-color-surface-container-high`) | `#2C2925` | `#F0E5E0` | Floating toolbars, dialogs, elevated menus |
| `surfaceContainerHighest` (`--md-sys-color-surface-container-highest`) | `#383430` | `#EAE0DA` | Search bar containers, hover states |
| `onSurface` (`--md-sys-color-on-surface`) | `#EFEAE4` | `#211A16` | Headlines, primary body copy (≥ 11:1 contrast) |
| `onSurfaceVariant` (`--md-sys-color-on-surface-variant`) | `#D3C3B9` | `#52443C` | Metadata, years, episode counts (≥ 6.5:1 contrast) |
| `outlineVariant` (`--md-sys-color-outline-variant`) | `#52443C` | `#D7C2B8` | Subtle hairline dividers, card borders |
| `error` (`--md-sys-color-error`) | `#FFB4AB` | `#BA1A1A` | Offline conflict warnings, destructive delete |

### Layer 2: Expressive Typography Scale (Variable Fonts & Emphasized Roles)

Loopa adopts **Roboto Flex** (or **Google Sans Flex** / **DM Sans** fallback) for Latin scripts with optical size (`opsz`), weight (`wght`), and width (`wdth`) variable axes, paired with script-native global fallbacks: `Noto Sans JP` (Japanese), `Noto Sans Arabic` (Arabic), `Noto Sans Devanagari` (Hindi), and `Noto Sans` (extended Latin/Cyrillic).

| Type Role | Standard Spec | M3 Expressive Emphasized Spec | Usage in Loopa |
| :--- | :--- | :--- | :--- |
| **Display Large** | `57sp` / `64sp` / `400` | `57sp` / `64sp` / `700` (`wdth: 92`) | Hero spotlight title, Year-in-Review stats |
| **Headline Large** | `32sp` / `40sp` / `400` | `32sp` / `38sp` / `650` | Screen headers ("Discover", "My Lists") |
| **Title Large** | `22sp` / `28sp` / `400` | `22sp` / `28sp` / `600` | Section headers, media detail titles |
| **Title Medium** | `16sp` / `24sp` / `500` | `16sp` / `22sp` / `700` | Poster card titles, episode row titles |
| **Body Large** | `16sp` / `24sp` / `400` | `16sp` / `24sp` / `500` | Synopses, AI semantic reasoning text |
| **Label Large** | `14sp` / `20sp` / `500` | `14sp` / `20sp` / `700` | Split buttons, FAB labels, active nav pills |
| **Expressive Numerals** | `40sp` tabular-nums | `48sp` condensed `wdth: 75`, `wght: 750` | Rating scores (`9.4`), episode counts (`12/24`), streaks |

### Layer 2: Shape Library & Interactive Shape Morphing

Material 3 Expressive introduces **35 expressive shapes** and built-in **shape morphing** ([Material Design Blog](https://m3.material.io/blog/building-with-m3-expressive)). Loopa assigns semantic shape tokens:

| Shape Token | Resting Geometry | Active / Pressed Morph | Usage in Loopa |
| :--- | :--- | :--- | :--- |
| `shape.posterCard` | `20dp` rounded rectangle | `28dp` on hover/focus | Movie, Series, and Anime poster cards |
| `shape.buttonPill` | `999dp` (Full Pill) | `12dp` (Squircle) on press | Primary CTAs, Watchlist toggles, Split Buttons |
| `shape.buttonGroup` | Outer `999dp`, inner `8dp` | Selected item morphs to `16dp` | Media filter switcher (`All` / `Movies` / `Series` / `Anime`) |
| `shape.floatingToolbar` | `999dp` capsule | Expands horizontally with spring | Contextual episode actions & list filters |
| `shape.badgeBurst` | 12-point Soft Burst / Scalloped Cookie | Rotates smoothly + scales `1.08x` | AI Match Score (`98%`), "Airing Today" badge |
| `shape.loaderMorph` | Continuous 4-shape morph (Clover → Cookie → Pill → Burst) | Spring-driven rotation | AI Semantic Search & TMDB/Jikan hydration |

### Layer 2: Physics-Based Motion Tokens

In alignment with [M3 Expressive Motion Theming](https://m3.material.io/blog/m3-expressive-motion-theming) and [Compose Material 3 Expressive](https://zoewave.medium.com/compose-material-3-expressive-89f4147df5b8), Loopa uses the **Expressive Motion Scheme** by default, split into **Spatial** (allows overshoot) and **Effects** (critically damped, zero overshoot):

| Motion Token | Category | Jetpack Compose `SpringSpec` | Web CSS Approximation | Loopa Interaction |
| :--- | :--- | :--- | :--- | :--- |
| `fastSpatial` | Spatial | `dampingRatio = 0.6f, stiffness = 800f` | `cubic-bezier(0.34, 1.56, 0.64, 1)` `220ms` | Button shape morph, episode checkbox bounce |
| `defaultSpatial` | Spatial | `dampingRatio = 0.65f, stiffness = 380f` | `cubic-bezier(0.22, 1.32, 0.36, 1)` `380ms` | Navigation rail expand/collapse, FAB menu fan-out |
| `slowSpatial` | Spatial | `dampingRatio = 0.72f, stiffness = 200f` | `cubic-bezier(0.2, 1.15, 0.3, 1)` `520ms` | Poster shared-element modal, hero card transitions |
| `fastEffects` | Effects | `dampingRatio = 1.0f, stiffness = 3800f` | `cubic-bezier(0.2, 0, 0, 1)` `120ms` | Hover tint, focus ring opacity, text color shift |
| `defaultEffects` | Effects | `dampingRatio = 1.0f, stiffness = 1600f` | `cubic-bezier(0.2, 0, 0, 1)` `240ms` | Theme switch crossfade, scrim fade |
| `reducedMotion` | Accessibility | Instant / `0.01f` fade | `prefers-reduced-motion: reduce` | Disables all spring bounce, morphing, and parallax |

---

## 3. Consistent Cross-Platform Navigation Architecture

Per M3 Expressive navigation guidelines, the legacy Navigation Drawer is **deprecated** in favor of an **Expandable Navigation Rail** on medium/expanded screens and a **Shorter Navigation Bar** on compact mobile screens ([Navigation Drawer Guidelines](https://m3.material.io/components/navigation-drawer/guidelines), [9to5Google](https://9to5google.com/2025/05/14/material-3-expressive-navigation/)).

### Unified Destination Map (Identical Order, Labels & Icons Across Android & Web)

| Order | Destination | Material Symbol | Primary Responsibility |
| :---: | :--- | :--- | :--- |
| **1** | **Discover** | `explore` / `movie` | Hero spotlight, AI picks, trending Movies, Series, and Anime carousels |
| **2** | **AI Search** | `auto_awesome` / `search` | Natural-language Gemini semantic search + fast local Trie/TMDB/Jikan search |
| **3** | **My Lists** | `bookmarks` / `checklist` | Watching, Plan to Watch, Completed, Dropped + per-episode progress logging |
| **4** | **Profile & Sync** | `tune` / `cloud_sync` | Realtime Supabase sync status, Offline LWW queue, 1-Click Data Portability, Theme & Locale |

### Adaptive Breakpoint Parity Matrix

| Window Size Class | Android (`NavigationSuiteScaffold`) | Web PWA (CSS Grid Shell) | Contextual Actions |
| :--- | :--- | :--- | :--- |
| **Compact** (`< 600dp/px`) | **Short Navigation Bar** (`64dp` height, active pill) | Fixed bottom **Short Navigation Bar** (`64px`) | **FAB Menu** (bottom-end) + **Floating Toolbar** on detail/list views |
| **Medium** (`600–839dp/px`) | **Collapsed Wide Navigation Rail** (`80dp`) with expand toggle | **Collapsed Navigation Rail** (`80px`) with spring expand toggle | **FAB** anchored at top of rail + **Floating Toolbar** |
| **Expanded / Large** (`≥ 840dp/px`) | **Expanded Navigation Rail** (`220dp`–`248dp`, horizontal icon + label pills) | **Expanded Navigation Rail** (`240px`, collapsible to `80px`) | **Extended FAB** at rail header + inline **Split Buttons** & **Connected Button Groups** |

---

## 4. Component Mapping: Android (Jetpack Compose) ↔ Web (PWA)

| M3 Expressive Component | Android Compose API (`material3` Expressive) | Web PWA Implementation | Loopa Feature |
| :--- | :--- | :--- | :--- |
| **Theme Wrapper** | `MaterialExpressiveTheme(colorScheme, motionScheme = MotionScheme.expressive(), typography, shapes)` | `<html data-theme="..." data-contrast="..." dir="...">` + CSS custom properties | Global theme, dynamic color, motion scheme |
| **Split Button** | `SplitButtonLayout` (leading action + morphing chevron menu) | Connected flex container with independent ARIA buttons (`aria-haspopup="menu"`) | "Add to Watching" + dropdown for `Plan to Watch` / `Completed` / `Dropped` |
| **Connected Button Group** | `ButtonGroup` / `ToggleButton` with corner morphing | `role="group"` pill container; selected segment morphs inner corners via `fastSpatial` | Universe Filter (`All` · `Movies` · `Series` · `Anime`) |
| **Floating Toolbar** | `HorizontalFloatingToolbar` (vibrant tonal container) | Floating pill dock (`surfaceContainerHigh` + elevation shadow) | Quick-log `+1 Ep`, Rate, Share, Filter without leaving scroll position |
| **FAB Menu** | `FloatingActionButtonMenu` replacing speed-dial | Expandable spring-staggered pill stack with backdrop scrim & `Esc` dismiss | Quick actions: AI Vibe Search, Log Media, Import (Letterboxd/IMDb/MAL/Trakt) |
| **Loading Indicator** | `LoadingIndicator` (morphing polygon shapes) | SVG/CSS morphing path animating across 4 M3 shapes | AI Semantic Search & parallel TMDB/Jikan poster hydration |
| **Wavy Progress Indicator** | `LinearWavyProgressIndicator` | Animated SVG sine-wave progress bar (flattens under `prefers-reduced-motion`) | Season/Anime episode progress (e.g., `Ep 18 / 24`) & offline sync flush |

---

## 5. Accessibility (WCAG 2.2 AA/AAA) & Global Localization / RTL

### Accessibility Mandate
- **Contrast Modes**: Ship three user-selectable contrast tiers matching Android 15+/M3 specifications: **Standard (≥ 4.5:1)**, **Medium (≥ 5.5:1)**, and **High Contrast (≥ 7:1 AAA)** with crisp outline borders on every container.
- **Touch & Pointer Targets**: Minimum `48dp × 48dp` (`48px × 48px`) interactive hit targets on all buttons, nav items, episode checkboxes, and split-button chevrons with ≥ `8dp` separation.
- **Focus & Keyboard Navigation**: Visible `3px` high-contrast focus ring (`outline-offset: 2px`), full `Tab` / `Arrow` / `Enter` / `Escape` keyboard support on Web, and `semantics { contentDescription; stateDescription; role }` in Jetpack Compose for TalkBack.
- **Reduced Motion**: Respect Android `ANIMATOR_DURATION_SCALE == 0` and Web `@media (prefers-reduced-motion: reduce)` plus an in-app **Calm Motion** toggle that switches `MotionScheme.expressive()` → static/minimal opacity transitions and flattens wavy progress bars.
- **Dynamic Type Scaling**: Support up to **200% font scaling** without clipping or horizontal overflow; nav labels wrap cleanly and cards reflow vertically.

### Global Localization & Bidirectional (RTL) Architecture
- **100% Logical Layout Properties**: Replace all physical directional CSS (`margin-left`, `padding-right`, `left`, `border-top-left-radius`) with CSS Logical Properties (`margin-inline-start`, `padding-inline-end`, `inset-inline-start`, `border-start-start-radius`), and in Jetpack Compose use `Alignment.Start/End`, `PaddingValues(start, end)`, and `LayoutDirection.Rtl`.
- **Automatic RTL Mirroring**: Navigation rails dock to the right edge, chevrons/back arrows mirror (`scaleX(-1)`), and progress bars fill right-to-left for Arabic (`ar`), Hebrew (`he`), Persian (`fa`), and Urdu (`ur`). Media poster art and ratings remain unmirrored.
- **Locale-Aware Formatting**: Use `Intl.NumberFormat`, `Intl.DateTimeFormat`, and `Intl.RelativeTimeFormat` (Web) and `java.time` / ICU4J `NumberFormatter` (Android) for ratings, release dates, episode counts, and relative sync timestamps.
- **Script-Aware Typography & Expansion Budget**: Reserve **+35% horizontal text expansion** in pills, tabs, and split buttons for verbose locales (German, Spanish, Russian) and increase line-height by `+0.15` for Arabic and Devanagari diacritics.
- **Zero Hardcoded Strings**: All UI labels externalized into Android `res/values-<locale>/strings.xml` (with `<plurals>` for episode counts) and Web JSON locale bundles (`i18n/en.json`, `es.json`, `ja.json`, `ar.json`, `hi.json`).

---

## 6. Implementation Roadmap for Loopa

1. **Phase 1 — Token Foundation**: Replace legacy `loopBase`/`loopAmber` hardcoded tokens in `website/output.css` and `app/ui/theme/` with the M3 Expressive 3-layer token schema (Dark, Light, High Contrast, Dynamic HCT).
2. **Phase 2 — Unified Navigation Shell**: Migrate Android to `NavigationSuiteScaffold` (`ShortNavigationBar` + `WideNavigationRail`) and Web to the matching responsive rail/bar shell with identical 4 destinations and RTL mirroring.
3. **Phase 3 — Expressive Core Components**: Upgrade `PosterCards`, `SearchScreen`, `MyListsScreen`, and `SettingsScreen` with Split Buttons, Connected Button Groups, Floating Toolbars, FAB Menu, Morphing Loader, and Wavy Episode Progress.
4. **Phase 4 — Motion & Global QA**: Wire `MotionScheme.expressive()` springs + `prefers-reduced-motion` fallbacks, audit 200% font scaling and TalkBack/ARIA semantics, and validate Arabic RTL, Japanese CJK, Devanagari, and Spanish layouts across Android and Web.
