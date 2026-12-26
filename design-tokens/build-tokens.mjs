/**
 * Loopa Design Tokens Generator (LOOPA-063 / LOOPA-020 / LOOPA-030)
 * Generates both:
 *   1. app/src/main/java/com/loopa/ui/theme/Color.kt
 *   2. website/css/m3-expressive-tokens.css
 * from design-tokens/loopa-tokens.json (single source of truth) and verifies
 * WCAG contrast ratios across all 10 Color World / mode variants.
 *
 * Usage: node design-tokens/build-tokens.mjs
 */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..');
const TOKENS_PATH = path.join(__dirname, 'loopa-tokens.json');
const KOTLIN_OUT = path.join(ROOT, 'app/src/main/java/com/loopa/ui/theme/Color.kt');
const CSS_OUT = path.join(ROOT, 'website/css/m3-expressive-tokens.css');

const tokens = JSON.parse(fs.readFileSync(TOKENS_PATH, 'utf8'));

function toKotlinColor(hex) {
  if (hex.startsWith('0x')) return `Color(${hex})`;
  const clean = hex.replace('#', '').toUpperCase();
  return `Color(0xFF${clean})`;
}

function hexToRgb(hex) {
  const clean = hex.replace('#', '');
  const n = parseInt(clean, 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

function hexToRgba(hex, alpha) {
  const [r, g, b] = hexToRgb(hex);
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

function relativeLuminance(hex) {
  const [r, g, b] = hexToRgb(hex).map((v) => {
    const s = v / 255;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrastRatio(fg, bg) {
  const l1 = relativeLuminance(fg);
  const l2 = relativeLuminance(bg);
  return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
}

function pxToRem(px) {
  const val = +(px / 16).toFixed(4);
  return `${val}rem`;
}

function camelToKebab(str) {
  return str.replace(/([a-z0-9])([A-Z])/g, '$1-$2').toLowerCase();
}

// ── 1. Contrast verification across all 10 variants ─────────────────────────
const failures = [];
function assertContrast(label, fg, bg, min) {
  const ratio = contrastRatio(fg, bg);
  if (ratio < min) {
    failures.push(`${label}: ${fg} on ${bg} = ${ratio.toFixed(2)}:1 (min ${min}:1)`);
  }
}

for (const [worldId, world] of Object.entries(tokens.colorWorlds)) {
  for (const mode of ['light', 'dark']) {
    const { scheme, expressive, css } = world[mode];
    const tag = `${worldId}/${mode}`;
    assertContrast(`${tag} primary/onPrimary`, scheme.onPrimary, scheme.primary, 4.5);
    assertContrast(`${tag} secondary/onSecondary`, scheme.onSecondary, scheme.secondary, 4.5);
    assertContrast(`${tag} error/onError`, scheme.onError, scheme.error, 4.5);
    assertContrast(`${tag} errorContainer/onErrorContainer`, scheme.onErrorContainer, scheme.errorContainer, 4.5);
    assertContrast(`${tag} error on surface`, scheme.error, scheme.surface, 4.5);
    assertContrast(`${tag} error on surfaceContainer`, scheme.error, scheme.surfaceContainer, 4.5);
    assertContrast(`${tag} outline vs surface`, scheme.outline, scheme.surface, 3.0);
    assertContrast(`${tag} outline vs surfaceContainerHighest`, scheme.outline, scheme.surfaceContainerHighest, 3.0);
    assertContrast(`${tag} primary vs surfaceContainerHigh`, scheme.primary, scheme.surfaceContainerHigh, 3.0);
    assertContrast(`${tag} stageBg/onStage`, expressive.onStage, expressive.stageBg, 4.5);
    assertContrast(`${tag} activePillBg/onActivePill`, expressive.onActivePill, expressive.activePillBg, 4.5);
    assertContrast(`${tag} coralFabBg/onCoralFab`, expressive.onCoralFab, expressive.coralFabBg, 4.5);
    assertContrast(`${tag} vividInputBarBg/onVividInputBar`, expressive.onVividInputBar, expressive.vividInputBarBg, 4.5);
    assertContrast(`${tag} royalSquircleBg/onRoyalSquircle`, expressive.onRoyalSquircle, expressive.royalSquircleBg, 4.5);
    assertContrast(`${tag} statActiveBg/onStatActive`, expressive.onStatActive, expressive.statActiveBg, 4.5);
    assertContrast(`${tag} scrubberThumb/scrubberTrack`, expressive.scrubberThumb, expressive.scrubberTrack, 3.0);
    assertContrast(`${tag} breathingBg/onBreathing`, expressive.onBreathing, expressive.breathingBg, 4.5);
    assertContrast(`${tag} breathingBg/breathingWave`, expressive.breathingWave, expressive.breathingBg, 4.5);
    assertContrast(`${tag} breathingBg/coralFabBg (splash play)`, expressive.coralFabBg, expressive.breathingBg, 3.0);
    assertContrast(`${tag} cobaltCardBg/onCobaltCard`, expressive.onCobaltCard, expressive.cobaltCardBg, 4.5);
    assertContrast(`${tag} cobaltCardBg/cobaltAccent`, expressive.cobaltAccent, expressive.cobaltCardBg, 3.0);
    const splashSpark = mode === 'dark' ? expressive.coralFabBg : scheme.primary;
    assertContrast(`${tag} splashSpark/surface`, splashSpark, scheme.surface, 3.0);
    assertContrast(`${tag} stickerBg/onSticker`, tokens.sharedExpressive.onSticker, tokens.sharedExpressive.stickerBg, 4.5);
    assertContrast(`${tag} focusRing vs surface`, css.focusRing, scheme.surface, 3.0);
    assertContrast(`${tag} accentInk vs surface`, css.accentInk, scheme.surface, 4.5);
  }
}

if (failures.length > 0) {
  console.error('[build-tokens] Contrast check FAILED:');
  for (const f of failures) console.error('  ✗', f);
  process.exit(1);
}

// ── 2. Generate Kotlin Color.kt ─────────────────────────────────────────────
const SCHEME_KEYS = [
  'primary', 'onPrimary', 'primaryContainer', 'onPrimaryContainer',
  'secondary', 'onSecondary', 'secondaryContainer', 'onSecondaryContainer',
  'tertiary', 'onTertiary', 'tertiaryContainer', 'onTertiaryContainer',
  'error', 'onError', 'errorContainer', 'onErrorContainer',
  'background', 'onBackground', 'surface', 'onSurface',
  'surfaceVariant', 'onSurfaceVariant', 'surfaceDim', 'surfaceBright',
  'surfaceContainerLowest', 'surfaceContainerLow', 'surfaceContainer',
  'surfaceContainerHigh', 'surfaceContainerHighest',
  'outline', 'outlineVariant',
  'inverseSurface', 'inverseOnSurface', 'inversePrimary', 'scrim',
];

function pascalWorld(id) {
  return id.split('_').map((p) => p[0].toUpperCase() + p.slice(1)).join('');
}

function renderKotlinScheme(name, fn, scheme) {
  const lines = SCHEME_KEYS.map((k) => `    ${k} = ${toKotlinColor(scheme[k])},`);
  return `private val ${name} = ${fn}(\n${lines.join('\n')}\n)`;
}

function renderKotlinExpressive(name, exp) {
  const shared = tokens.sharedExpressive;
  return `private val ${name} = LoopaExpressiveColors(
    stageBg = ${toKotlinColor(exp.stageBg)},
    onStage = ${toKotlinColor(exp.onStage)},
    stageSubtle = ${toKotlinColor(exp.stageSubtle)},
    activePillBg = ${toKotlinColor(exp.activePillBg)},
    onActivePill = ${toKotlinColor(exp.onActivePill)},
    inactivePillBg = ${toKotlinColor(exp.inactivePillBg)},
    onInactivePill = ${toKotlinColor(exp.onInactivePill)},
    breathingBg = ${toKotlinColor(exp.breathingBg)},
    onBreathing = ${toKotlinColor(exp.onBreathing)},
    breathingWave = ${toKotlinColor(exp.breathingWave)},
    breathingWaveTrack = ${toKotlinColor(exp.breathingWaveTrack)},
    orchidSheetBg = ${toKotlinColor(exp.orchidSheetBg)},
    onOrchidSheet = ${toKotlinColor(exp.onOrchidSheet)},
    royalSquircleBg = ${toKotlinColor(exp.royalSquircleBg)},
    onRoyalSquircle = ${toKotlinColor(exp.onRoyalSquircle)},
    scrubberTrack = ${toKotlinColor(exp.scrubberTrack)},
    scrubberThumb = ${toKotlinColor(exp.scrubberThumb)},
    toolbarBg = ${toKotlinColor(exp.toolbarBg)},
    onToolbar = ${toKotlinColor(exp.onToolbar)},
    splitButtonBg = ${toKotlinColor(exp.splitButtonBg)},
    onSplitButton = ${toKotlinColor(exp.onSplitButton)},
    coralFabBg = ${toKotlinColor(exp.coralFabBg)},
    onCoralFab = ${toKotlinColor(exp.onCoralFab)},
    deckHeroBg = ${toKotlinColor(shared.deckHeroBg)},
    onDeckHero = ${toKotlinColor(shared.onDeckHero)},
    deckMidBg = ${toKotlinColor(shared.deckMidBg)},
    onDeckMid = ${toKotlinColor(shared.onDeckMid)},
    deckLowBg = ${toKotlinColor(shared.deckLowBg)},
    onDeckLow = ${toKotlinColor(shared.onDeckLow)},
    cobaltCardBg = ${toKotlinColor(exp.cobaltCardBg)},
    cobaltAccent = ${toKotlinColor(exp.cobaltAccent)},
    onCobaltCard = ${toKotlinColor(exp.onCobaltCard)},
    dottedCanvasBg = ${toKotlinColor(shared.dottedCanvasBg)},
    onDottedCanvas = ${toKotlinColor(shared.onDottedCanvas)},
    dotMatrixColor = ${toKotlinColor(shared.dotMatrixColor)},
    statActiveBg = ${toKotlinColor(exp.statActiveBg)},
    onStatActive = ${toKotlinColor(exp.onStatActive)},
    statInactiveBg = ${toKotlinColor(exp.statInactiveBg)},
    onStatInactive = ${toKotlinColor(exp.onStatInactive)},
    stickerBg = ${toKotlinColor(shared.stickerBg)},
    onSticker = ${toKotlinColor(shared.onSticker)},
    duotoneTint = ${toKotlinColor(exp.duotoneTint)},
    vividInputBarBg = ${toKotlinColor(exp.vividInputBarBg)},
    onVividInputBar = ${toKotlinColor(exp.onVividInputBar)},
    frostedPillBg = ${toKotlinColor(shared.frostedPillBg)},
    onFrostedPill = ${toKotlinColor(shared.onFrostedPill)},
)`;
}

const kotlinBlocks = [];
const schemeWhen = [];
const expWhen = [];
const swatchWhen = [];

for (const [worldId, world] of Object.entries(tokens.colorWorlds)) {
  const pw = pascalWorld(worldId);
  kotlinBlocks.push(
    `// ═══════════════════════════════════════════════════════════════════════════\n// WORLD: ${world.label.toUpperCase()} (${worldId})\n// ═══════════════════════════════════════════════════════════════════════════`,
  );
  kotlinBlocks.push(renderKotlinScheme(`${pw}LightScheme`, 'lightColorScheme', world.light.scheme));
  kotlinBlocks.push(renderKotlinScheme(`${pw}DarkScheme`, 'darkColorScheme', world.dark.scheme));
  kotlinBlocks.push(renderKotlinExpressive(`${pw}ExpressiveLight`, world.light.expressive));
  kotlinBlocks.push(renderKotlinExpressive(`${pw}ExpressiveDark`, world.dark.expressive));

  schemeWhen.push(`    ExpressivePalette.${world.kotlinEnum} -> if (darkTheme) ${pw}DarkScheme else ${pw}LightScheme`);
  expWhen.push(`    ExpressivePalette.${world.kotlinEnum} -> if (darkTheme) ${pw}ExpressiveDark else ${pw}ExpressiveLight`);
  swatchWhen.push(`    ExpressivePalette.${world.kotlinEnum} -> Triple(${world.swatch.map(toKotlinColor).join(', ')})`);
}

const kotlinFile = `// GENERATED BY design-tokens/build-tokens.mjs — DO NOT EDIT DIRECTLY.
// Source of truth: design-tokens/loopa-tokens.json
package com.loopa.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.loopa.model.ExpressivePalette

/**
 * Extended Material 3 Expressive chromatic tokens generated from design-tokens/loopa-tokens.json.
 * Zero hardcoded hex values belong in composables — read everything from [LoopaThemeTokens.expressive]
 * or [androidx.compose.material3.MaterialTheme.colorScheme].
 */
@Immutable
data class LoopaExpressiveColors(
    val stageBg: Color,
    val onStage: Color,
    val stageSubtle: Color,
    val activePillBg: Color,
    val onActivePill: Color,
    val inactivePillBg: Color,
    val onInactivePill: Color,
    val breathingBg: Color,
    val onBreathing: Color,
    val breathingWave: Color,
    val breathingWaveTrack: Color,
    val orchidSheetBg: Color,
    val onOrchidSheet: Color,
    val royalSquircleBg: Color,
    val onRoyalSquircle: Color,
    val scrubberTrack: Color,
    val scrubberThumb: Color,
    val toolbarBg: Color,
    val onToolbar: Color,
    val splitButtonBg: Color,
    val onSplitButton: Color,
    val coralFabBg: Color,
    val onCoralFab: Color,
    val deckHeroBg: Color,
    val onDeckHero: Color,
    val deckMidBg: Color,
    val onDeckMid: Color,
    val deckLowBg: Color,
    val onDeckLow: Color,
    val cobaltCardBg: Color,
    val cobaltAccent: Color,
    val onCobaltCard: Color,
    val dottedCanvasBg: Color,
    val onDottedCanvas: Color,
    val dotMatrixColor: Color,
    val statActiveBg: Color,
    val onStatActive: Color,
    val statInactiveBg: Color,
    val onStatInactive: Color,
    val stickerBg: Color,
    val onSticker: Color,
    val duotoneTint: Color,
    val vividInputBarBg: Color,
    val onVividInputBar: Color,
    val frostedPillBg: Color,
    val onFrostedPill: Color,
)

${kotlinBlocks.join('\n\n')}

fun loopaColorScheme(palette: ExpressivePalette, darkTheme: Boolean): ColorScheme = when (palette) {
${schemeWhen.join('\n')}
}

fun loopaExpressiveColors(palette: ExpressivePalette, darkTheme: Boolean): LoopaExpressiveColors = when (palette) {
${expWhen.join('\n')}
}

fun paletteSwatchPreview(palette: ExpressivePalette): Triple<Color, Color, Color> = when (palette) {
${swatchWhen.join('\n')}
}
`;

fs.writeFileSync(KOTLIN_OUT, kotlinFile, 'utf8');

// ── 3. Generate CSS m3-expressive-tokens.css ────────────────────────────────
function renderCssPaletteVars(worldData, mode) {
  const { scheme, expressive, css } = worldData;
  const splashSpark = mode === 'dark' ? expressive.coralFabBg : scheme.primary;
  const lines = [];
  for (const k of SCHEME_KEYS) {
    lines.push(`  --${camelToKebab(k)}: ${scheme[k]};`);
  }
  lines.push(`  --focus-ring: ${css.focusRing};`);
  lines.push(`  --accent-ink: ${css.accentInk};`);
  lines.push('');
  lines.push(`  --stage-bg: ${expressive.stageBg};`);
  lines.push(`  --on-stage: ${expressive.onStage};`);
  lines.push(`  --stage-subtle: ${expressive.stageSubtle};`);
  lines.push(`  --active-pill-bg: ${expressive.activePillBg};`);
  lines.push(`  --on-active-pill: ${expressive.onActivePill};`);
  lines.push(`  --inactive-pill-bg: ${expressive.inactivePillBg};`);
  lines.push(`  --on-inactive-pill: ${expressive.onInactivePill};`);
  lines.push(`  --breathing-bg: ${expressive.breathingBg};`);
  lines.push(`  --on-breathing: ${expressive.onBreathing};`);
  lines.push(`  --breathing-wave: ${expressive.breathingWave};`);
  lines.push(`  --splash-spark: ${splashSpark};`);
  lines.push('');
  lines.push(`  --coral-fab: ${expressive.coralFabBg};`);
  lines.push(`  --on-coral-fab: ${expressive.onCoralFab};`);
  lines.push(`  --stat-active-bg: ${expressive.statActiveBg};`);
  lines.push(`  --on-stat-active: ${expressive.onStatActive};`);
  lines.push(`  --stat-inactive-bg: ${expressive.statInactiveBg};`);
  lines.push(`  --on-stat-inactive: ${expressive.onStatInactive};`);
  lines.push(`  --duotone-tint: ${hexToRgba(expressive.duotoneTint, expressive.duotoneAlpha)};`);
  lines.push(`  --vivid-input-bg: ${expressive.vividInputBarBg};`);
  lines.push(`  --on-vivid-input: ${expressive.onVividInputBar};`);
  lines.push(`  --orchid-sheet-bg: ${expressive.orchidSheetBg};`);
  lines.push(`  --on-orchid-sheet: ${expressive.onOrchidSheet};`);
  lines.push('');
  lines.push(`  --scrim: ${css.scrimRgba};`);
  lines.push(`  --shadow-elevated: ${css.shadowElevated};`);
  lines.push(`  --shadow-card: ${css.shadowCard};`);
  return lines.join('\n');
}

const radiusLines = Object.entries(tokens.radius)
  .map(([k, v]) => `  --radius-${k}: ${v}px;`)
  .join('\n');

const spaceLines = Object.entries(tokens.space)
  .map(([k, v]) => `  --space-${k}: ${v}px;`)
  .join('\n');

const typeLines = Object.entries(tokens.type)
  .map(([k, v]) => `  --type-${camelToKebab(k)}: ${pxToRem(v.size)};`)
  .join('\n');

const colAccentLines = tokens.sharedCollectionAccents
  .map((c, i) => `  --col-${i}-bg: ${c.bg};\n  --col-${i}-fg: ${c.fg};`)
  .join('\n');

const defaultWorld = tokens.colorWorlds[tokens.brand.defaultWorld];
const cssBlocks = [];

cssBlocks.push(`/* ==========================================================================
   Loopa v4 — Material 3 Expressive Unified Web Design Tokens
   GENERATED BY design-tokens/build-tokens.mjs — DO NOT EDIT DIRECTLY.
   Source of truth: design-tokens/loopa-tokens.json
   ========================================================================== */

:root {
  /* 5-Family M3 Expressive Typography (Matching Android Type.kt) */
  --font-editorial: 'Instrument Serif', Georgia, serif;
  --font-wide: 'Syne', 'Plus Jakarta Sans', system-ui, sans-serif;
  --font-tall: 'Big Shoulders Display', Impact, sans-serif;
  --font-mono: 'JetBrains Mono', ui-monospace, monospace;
  --font-body: 'Plus Jakarta Sans', system-ui, -apple-system, sans-serif;

  /* Expressive Motion */
  --spring-bouncy: cubic-bezier(0.34, 1.56, 0.64, 1);
  --spring-quick: cubic-bezier(0.22, 1.24, 0.36, 1);
  --ease-snappy: cubic-bezier(0.2, 0, 0, 1);

  /* Type Scale Tokens (rem-based, >= 11px floor) */
${typeLines}

  /* Shape Radius Tokens */
${radiusLines}

  /* Spacing Scale Tokens */
${spaceLines}

  /* Collection Accent Tokens */
${colAccentLines}

  /* Shared Expressive Helpers */
  --sticker-bg: ${tokens.sharedExpressive.stickerBg};
  --on-sticker: ${tokens.sharedExpressive.onSticker};

  /* World 1 Default: ${defaultWorld.label} Light */
${renderCssPaletteVars(defaultWorld.light, 'light')}
}`);

for (const [worldId, world] of Object.entries(tokens.colorWorlds)) {
  const lightSelectors = [worldId, ...world.aliases].map((id) => `[data-palette="${id}"]`).join(',\n');
  const darkSelectors = [worldId, ...world.aliases].map((id) => `[data-palette="${id}"][data-theme="dark"]`).join(',\n');

  if (worldId !== tokens.brand.defaultWorld) {
    cssBlocks.push(`/* World: ${world.label} (Light) */\n${lightSelectors} {\n${renderCssPaletteVars(world.light, 'light')}\n}`);
  }
  cssBlocks.push(`/* World: ${world.label} (Dark) */\n${darkSelectors} {\n${renderCssPaletteVars(world.dark, 'dark')}\n}`);
}

fs.writeFileSync(CSS_OUT, cssBlocks.join('\n\n') + '\n', 'utf8');

console.log(`[build-tokens] ✓ Verified contrast across 10 Color World variants (0 failures).`);
console.log(`[build-tokens] ✓ Generated ${path.relative(ROOT, KOTLIN_OUT)}`);
console.log(`[build-tokens] ✓ Generated ${path.relative(ROOT, CSS_OUT)}`);
