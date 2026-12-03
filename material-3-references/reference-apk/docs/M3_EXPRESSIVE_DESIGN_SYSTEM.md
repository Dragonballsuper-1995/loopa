# Loopa v2 — Unified Material 3 Expressive Design System & Directive (Android + Web PWA)

This directive defines the complete **Material 3 Expressive v2** design architecture shared 1:1 between **Loopa Android (Jetpack Compose)** and **Loopa Companion Web PWA (`website/`)**, anchored on the Electric Lavender, Deep Royal Plum, Velvet Aubergine, Candy Coral, Acid-Lime, Periwinkle, and Royal Cobalt visual language.

---

## 1. Signature Expressive Color Worlds

All 5 worlds ship with full **Light + Dark** variants, plus **Android 12+ System Dynamic Color** harmonization in Settings:

| World | Editorial Stage | Active Pill | Pop Accents |
| :--- | :--- | :--- | :--- |
| **1. Electric Lavender *(Default)*** | `#CA94FF` (Light) / `#260738` (Dark) | `#3A006E` / `#CA94FF` | Acid-Lime `#EAFF96`, Candy Coral `#FF8C8C`, Periwinkle `#9FA8FF`, Ice Sky `#BDD2FF`, Cobalt `#0E42E0` |
| **2. Cobalt Coral** | `#0E42E0` / `#091C5E` | `#FF6B63` | Electric Cyan `#00B2FF`, Aubergine `#260738` |
| **3. Acid Cardfolio** | `#EAFF96` / `#141A07` | `#121700` / `#EAFF96` | Periwinkle `#9FA8FF`, Pitch Obsidian `#0B0A10` |
| **4. Solar Amber** | `#FFA970` / `#3B1304` | `#4D1700` / `#FFB580` | Terracotta `#E05224`, Espresso `#2B0E04` |
| **5. Cyan Surge** | `#33C4FF` / `#06253D` | `#032A42` / `#33C4FF` | Midnight Indigo `#0B1433`, Periwinkle `#989BFF` |

---

## 2. 5-Voice Material 3 Expressive Typography System

| Voice | Font Family | Role & Expressive Styling |
| :--- | :--- | :--- |
| **1. Editorial Italic Display** | `Playfair Display` (Black Italic, compressed) | Giant edge-to-edge hero wordmarks (`44sp–56sp`) on Discover & Detail stages |
| **2. Wide Geometric & Hollow Display** | `Syne` (Bold / ExtraBold) | Wide Cobalt card headers AND Canvas-stroked / `-webkit-text-stroke` **Hollow Outlined** Cardfolio deck titles |
| **3. Weight-Morphing Tall Numerals** | `Big Shoulders Display` (`200` Thin ↔ `900` Black) | Interactive 2×2 Watch Rhythm stat tiles — active tile pops into ultra-bold black, inactive tiles relax to hairline thin |
| **4. Technical Monospace** | `JetBrains Mono` (Medium / Bold) | 2-column metadata grids (`Creator ↗`, `Release`, `Format`, `Vibe Match`), episode codes (`S01 · E05 / 08`), and counts (`••• 03`) |
| **5. Clean UI & Body** | `DM Sans` (Regular / Bold) | Accessible navigation labels, inputs, buttons, and cards |

---

## 3. Custom M3 Expressive Geometry & Interactive Signature Primitives

1. **Full-Bleed Editorial Stage (`Discover` & `Media Detail`)**: Saturated `#CA94FF` (Light) / `#260738` (Dark) top stage with crisp pure-white vs deep royal plum filter pills, live **Duotone vs Vivid** artwork filter toggle, and 2-column monospace metadata grid.
2. **12-Wave Organic Scalloped Circular Breathing Ring (`WavyCircularBreathingRing`)**: Velvet Aubergine card with live animated scalloped ring around the active show's episode progress; tapping the center squircle logs `+1 Ep` with a spring bounce and slanted `EP LOGGED!` sticker.
3. **Stepped Pixel-Arch Cobalt Cards (`SteppedPixelArchShape`)**: Horizontal AI Vibe Picks rail cropping posters into a stair-stepped geometric polygon beside wide coral `Syne` titles and animated white wavy progress bars.
4. **Cardfolio Micro-Dotted Obsidian Stage + Stacked Wallet Deck (`StackedWalletDeck`)**: Overlapping Acid-Lime (`WATCHING`), Periwinkle (`UP NEXT`), and Ice-Sky (`COMPLETED`) cards with 14-point starburst, clover, and pentagon emblems; tapping any card spring-promotes it to the active hollow-outlined hero card.
5. **Weight-Morphing 2×2 Stat Tiles (`WeightMorphingStatTile`)**: Interactive `HOURS`, `ACTIVE`, `EPISODES`, and `SCORE` tiles switching between vivid cyan + heavy black tall numerals and dark tonal + hairline thin tall numerals.
6. **Music Night Out Orbiting Poster Bubble Cluster + Vivid Floating Search Capsule**: Varied-size circular/scalloped poster bubbles above a saturated floating pill search bar cradling a pure-white inner text capsule.
7. **Orchid Mist Media Scrubber & Floating Electric Lavender Toolbar**: Thick lilac scrubber with tall vertical plum thumb, circular `-1 Ep` rewind, `68dp` Royal Violet squircle `+1 Ep`, and a detached luminous lavender floating toolbar housing an **embedded Deep Royal Plum Split Button (`[✓ Status | ⌄]`)**.
8. **Expandable Candy-Coral Pill FAB Stack over Micro-Dotted Obsidian Scrim**: Full-screen dot-matrix scrim springing out 4 Candy-Coral pills (`Log Movie`, `Log Series`, `Log Anime`, `Ask AI Vibe`) above a circular Coral `×`.

---

## 4. Navigation, Accessibility & Localization Parity

- **Cross-Platform Navigation**: Compact Bottom Navigation Bar ↔ Medium Navigation Rail ↔ Expanded Split-Pane Detail View (`>= 840dp` Android / `>= 1120px` Web).
- **Accessibility**: `48dp` minimum touch targets, `Modifier.testTag(...)` on all interactive controls, semantic `contentDescription` / `aria-label`, and `Reduce Expressive Motion` toggle honoring `prefers-reduced-motion`.
- **Global Localization**: 100% externalized Android `strings.xml` + `<plurals>` and Web `i18n/en.json` with full RTL layout mirroring (`android:supportsRtl="true"` and CSS logical properties).
