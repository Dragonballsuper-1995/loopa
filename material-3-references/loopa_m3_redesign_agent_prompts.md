# Loopa — AI Agent Prompts for Full Material 3 Expressive Redesign (Website + Android App)

Use these two prompts sequentially with your coding AI agent. Run **Prompt 1** first so the agent maps your exact codebase without touching backend logic, review its audit, and then run **Prompt 2** to execute the complete design system and ground-up UI transformation.

---

## Prompt 1 — Codebase Exploration & Pre-Flight Setup Prompt

Copy and paste everything below to your AI Agent first:

> You are about to lead a complete, ground-up **Material 3 Expressive** UI/UX redesign of **Loopa** across both the **Native Android App (`app/`)** and the **Progressive Web App (`website/`)**.
>
> **DO NOT edit any files yet.** First, perform a thorough codebase exploration and produce a structured pre-flight audit.
>
> ### 1. Folders & Files to Inspect
> - **`docs/`**: Read `DESIGN.md`, `ARCHITECTURE.md`, `CONTEXT.md`, and `MEMORY.md` to understand the current v2.3 visual tokens, navigation flows, and project constraints.
> - **`app/`**: Inspect `app/build.gradle` (or `.kts`), `gradle/libs.versions.toml` (check Compose BOM and Material 3 version), and all UI/theme/navigation files under `app/src/main/java/com/loopa/ui/` (including `PosterCards`, `SearchScreen`, `MyListsScreen`, `SettingsScreen`, Theme, Typography, Shapes, and navigation scaffold) plus `app/src/main/res/` (fonts, strings, icons).
> - **`website/`**: Inspect `index.html`, Tailwind config / CSS source files (`input.css`, `tailwind.config.*`, `package.json` build scripts for `output.css`), `js/ui.js`, `js/app.js`, and `manifest.json`.
> - **`platform_references/`**, **`references/`**, and **`screenshots/`**: Note any existing visual references or assets stored there.
>
> ### 2. Folders to Ignore Completely
> Do not scan or touch `.git/`, `.gradle/`, `.idea/`, `.kotlin/`, `build/`, `node_modules/`, or `lumen-os-2/`.
>
> ### 3. Strict Non-Regression Boundaries (Do Not Break)
> Map—but do **not** alter—business logic, offline-first persistence, or sync contracts:
> - **Android**: `db/` (`Room DB v9`, `MediaItemEntity`, `PendingOpEntity`, `WatchedEpisodeEntity`), `repository/`, `network/`, `viewmodel/` state contracts, and `DataPortabilityManager`.
> - **Web**: `js/supabase.js` (LWW sync queue), `js/api.js`, `js/search-engine.js`, `js/sw.js` (keep Service Worker cache version bump in mind), and `LoopaPortability`.
> - **Backend**: `ai-proxy-worker/` (leave untouched).
>
> ### 4. Required Output from This Step
> Reply with a concise, factual **Pre-Flight Audit** covering:
> 1. Exact file inventory of every UI screen, component, stylesheet, and theme file in `app/` and `website/`.
> 2. Current Jetpack Compose Material 3 library version and whether `androidx.compose.material3` needs upgrading to support `MaterialExpressiveTheme`, `MotionScheme.expressive()`, `ShortNavigationBar`, `WideNavigationRail`, `SplitButtonLayout`, `FloatingToolbar`, and `LoadingIndicator`.
> 3. Current Tailwind CSS build command for regenerating `website/output.css`.
> 4. Every hardcoded v2.3 dark-amber color (`#0F0E0C`, `#1A1915`, `#E8A87C`, etc.), legacy shadow, and DM-Sans-only typography declaration that must be ripped out.
> 5. Any coupling risks between `js/ui.js` DOM selectors and `js/app.js` event listeners.
>
> Wait for my confirmation before writing code.

---

## Prompt 2 — Full Material 3 Expressive Design System & Ground-Up Redesign Prompt

Once the agent finishes Prompt 1 and you confirm its audit, paste this prompt:

> Now execute the **complete Material 3 Expressive v3.5 redesign** of **Loopa** across **both `website/` and `app/`**, updating `docs/DESIGN.md` as the new single source of truth first.
>
> **CRITICAL DIRECTIVE:** This is a **total architectural and visual transformation**, NOT a color reskin. Rip out the legacy v2.3 dark-charcoal/hard-shadow layout entirely. Every single screen, navigation shell, header, card, button, list row, modal, progress indicator, and typographic hierarchy must be redesigned from the ground up into playful, tactile, editorial **Material 3 Expressive**—built specifically for a **pure media tracker** (Movies, Series, Anime—zero streaming/playback chrome).
>
> ---
>
> ### 1. Finalized Dual-Mode Color System (Single Dark/Light Toggle)
> Replace dark-only mode with a **single theme toggle button** switching between **Orchid Cinema (Dark, Default)** and **Editorial Lilac (Light)** using 3-layer tokens (Primitive → Semantic → Component, zero raw hex in screens):
>
> | Semantic Token | Orchid Cinema (Dark) | Editorial Lilac (Light) | Role |
> | :--- | :--- | :--- | :--- |
> | `bgCanvas` | `#150721` (with subtle dot-matrix pattern) | `#F6EFFC` (with subtle violet dot pattern) | Primary page canvas |
> | `surfaceRail` | `#1E0B2E` | `#EFE4FA` | Navigation rail / bottom bar |
> | `surfaceCard` | `#240E38` | `#FFFFFF` | Default cards, welded list rows |
> | `surfaceElevated` | `#2F1448` | `#E9D9FA` | Hover states, inputs, dialogs |
> | `surfaceObsidian` | `#0B0810` | `#160824` | Cardfolio deck container |
> | `primary` (Electric Orchid) | `#C98BFF` (`onPrimary: #0B0612`) | `#D5A3FF` (`onPrimary: #12061E`) | Hero spotlight blocks, active nav pills, floating toolbars |
> | `primaryDeep` (Plum) | `#3D0C6E` (`onPrimaryDeep: #FFFFFF`) | `#3D0C6E` (`onPrimaryDeep: #FFFFFF`) | Active filter pills inside Orchid blocks, Split Buttons |
> | `secondary` (Acid Lime) | `#E6FF80` (`onSecondary: #0B0B0B`) | `#E2FA7A` (`onSecondary: #0F1400`) | Movies Cardfolio, `+1 Ep` / `✓` check-off CTAs, streaks |
> | `tertiary` (Coral) | `#FF9B95` (`onTertiary: #2B0807`) | `#FFA49E` (`onTertiary: #2E0705`) | Extended FAB, Dot-Matrix FAB Menu, Anime badges |
> | `accentPeriwinkle` | `#96A8FF` (`on: #111638`) | `#A8B8FF` (`on: #0B1238`) | TV Series Cardfolio card |
> | `accentCyan` | `#00BDF7` (`on: #031926`) | `#00B8F5` (`on: #001B29`) | Active variable-numeral watch tiles |
> | `onSurface` / `onSurfaceVariant` | `#F7EEFF` / `#CDB8E2` | `#1A0B29` / `#56426B` | Primary & secondary text (WCAG AA/AAA) |
> | `outline` | `#523173` | `#CBB3E6` | Crisp container borders |
>
> ---
>
> ### 2. Four-Voice Expressive Typography (Zero Generic Sans-Serif)
> Load Google Fonts on Web and bundle/configure downloadable fonts in Android (`res/font/`):
> 1. **Editorial Hero Display**: `Instrument Serif` (Italic) / `Playfair Display` — oversized (`44px–86px`), tight `-0.04em` tracking, uppercase for Hero spotlight titles and media detail headers.
> 2. **Wide / Outlined Display**: `Syne` (ExtraBold `800`) — section headers, outlined `MOVIES` Cardfolio title, and milestone callouts.
> 3. **Morphing Variable Numerals**: `Roboto Flex` (`wdth: 56–65`, `wght: 230` inactive → `wght: 860` active on spring toggle) — episode counters (`18/24`), ratings (`9.4`), and streak cards.
> 4. **Technical Monospace + UI Body**: `JetBrains Mono` for 2-column metadata grids (`Where / TMDB ↗`, `Runtime`, `Progress`, `Sync`), paired with `DM Sans` + script fallbacks (`Noto Sans JP`, `Noto Sans Arabic`, `Noto Sans Devanagari`).
>
> ---
>
> ### 3. Physics-Based Spring Motion (Always ON)
> - **Android**: Wrap the app in `MaterialExpressiveTheme(motionScheme = MotionScheme.expressive())`. Use Spatial springs (overshoot/bounce) for shape morphing (`pill 999dp ↔ squircle 12dp` on press), Cardfolio fan-out, episode check-offs, and rail expansion; use Effects springs (zero overshoot) for color/opacity.
> - **Web**: Define `--spring-fast: cubic-bezier(0.34, 1.56, 0.64, 1)` and `--spring-med: cubic-bezier(0.22, 1.32, 0.36, 1)` across all interactive controls, shape morphs, and modals. Do **not** add a UI motion toggle; automatically respect OS `@media (prefers-reduced-motion: reduce)` and Android `ANIMATOR_DURATION_SCALE` for accessibility.
>
> ---
>
> ### 4. Complete Screen-by-Screen & Navigation Redesign (Web + Android Parity)
> Maintain identical 4 primary destinations (**Discover**, **AI Search**, **My Lists**, **Profile & Sync**) across both platforms:
> - **Navigation Shell**:
>   - *Website*: Expandable Navigation Rail (`240px ↔ 84px`, collapsible) with Coral `GEMINI VIBE` Extended FAB, Electric Orchid active pills, and bottom Supabase Realtime/LWW sync pill (collapses to a `64px` Short Bottom Navigation Bar on compact mobile screens).
>   - *Android*: `NavigationSuiteScaffold` using `ShortNavigationBar` (`64dp`) on phones and `WideNavigationRail` on tablets/foldables (no legacy Navigation Drawer).
> - **Discover Screen**:
>   - Full-bleed **Electric Orchid Editorial Hero Card** (`ALL / MOVIES / SERIES / ANIME` high-contrast plum/white pill tabs, giant italic serif title, duotone-harmonized poster art, and 2-column `JetBrains Mono` metadata grid).
>   - Interactive **Cardfolio Universe Deck** (Acid Lime starburst `MOVIES`, Periwinkle italic `Series`, Coral wide `ANIME` cards that filter & spring-expand).
>   - **Scalloped Wavy Progress Ring** ("Now Tracking") with vertical-bar-thumb episode scrubber and shape-contrasting **Circle (`-1`) + Squircle (`+1 EP`) + Circle (`★`)** controls.
>   - **2×2 Morphing Variable-Numeral Watch Tiles** whose stroke weight physically fattens (`230 → 860`) when toggled active.
> - **AI Search Screen (Gemini 2.5 Flash Lite)**:
>   - Electric Orchid semantic prompt hero with vibe chips, a **4-shape Morphing Loading Indicator** (Clover → Cookie → Squircle → Pill) during TMDB/Jikan hydration, and **Welded Result Rows** (`26px` outer radii / `4px` inner seam radii).
> - **My Lists & Episode Tracking Screen**:
>   - Pure tracker ergonomics: Up-Next 1-tap `✓` episode check-off cards, airing countdown badges, status-filtered welded list rows with inline `−/+` steppers, and a **Floating Orchid Toolbar with Split Button (`+1 Episode | ∨`)** + **Dot-Matrix Coral FAB Menu**.
> - **Media Detail Sheet & Profile / Sync Screen**:
>   - Editorial italic header, episode-by-episode checklist, rating picker, live **Offline-First LWW Queue** status & manual flush control, **1-Click Data Portability** (JSON, CSV, Letterboxd, IMDb, MAL XML, Trakt), and the single **Orchid Cinema ↔ Editorial Lilac** theme toggle.
>
> ---
>
> ### 5. Accessibility & Global Localization / RTL Mandate
> - Enforce `48dp`/`48px` minimum touch targets, visible focus rings, ARIA/TalkBack semantics, and WCAG ≥ 4.5:1 contrast in both Dark and Light modes.
> - Use **100% CSS Logical Properties** (`margin-inline`, `padding-inline`, `inset-inline`, `border-start-start-radius`) on Web and `Alignment.Start/End` / `LayoutDirection` in Compose so Arabic/RTL mirrors cleanly. Externalize strings cleanly for localization.
>
> ---
>
> ### 6. Phased Execution Plan & Verification
> Execute in 4 clean phases, verifying each before moving to the next:
> 1. **Phase 1 — Design System & Tokens**: Rewrite `docs/DESIGN.md`, create the new Web CSS/Tailwind token layer + recompile `website/output.css`, and build `LoopaExpressiveTheme` (`Color.kt`, `Type.kt`, `Shape.kt`, `Motion.kt`) in `app/src/main/java/com/loopa/ui/theme/`.
> 2. **Phase 2 — Unified Navigation & App Shell**: Rebuild `website/index.html` + `js/ui.js` shell and Android `NavigationSuiteScaffold` without breaking `js/app.js` or `ViewModel` bindings.
> 3. **Phase 3 — Screen-by-Screen Transformation**: Completely rebuild Discover, AI Search, My Lists, Media Detail, and Profile/Settings/Portability on both Web and Android with all expressive components.
> 4. **Phase 4 — Verification & Polish**: Run `./gradlew assembleDebug` (zero warnings/errors), rebuild `website/output.css` and bump `sw.js` cache version, verify Dark/Light toggle persistence, test offline LWW queue + Supabase sync + 1-click import/export, and validate mobile/desktop responsive & RTL layouts.
>
> Begin with **Phase 1** now and show me the exact file changes as you progress.
