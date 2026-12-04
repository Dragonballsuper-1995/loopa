/**
 * Loopa Web — Unified 12-Icon Duotone SVG Set for Collections
 * Material 3 Expressive duotone icons (viewBox="0 0 24 24", currentColor,
 * base layer fill-opacity="0.28" + foreground layer fill-opacity="1.0")
 * with 100% backward compatibility for legacy emoji strings.
 */

export const DEFAULT_COLLECTION_ICON = 'clapper';

export const COLLECTION_ICON_IDS = [
  'clapper',
  'tv',
  'torii',
  'rocket',
  'moon',
  'planet',
  'brain',
  'flame',
  'gem',
  'masks',
  'trophy',
  'ghost',
];

const LEGACY_EMOJI_TO_ICON = {
  '🎬': 'clapper',
  '📺': 'tv',
  '⛩️': 'torii',
  '⛩': 'torii',
  '🚀': 'rocket',
  '🌙': 'moon',
  '🪐': 'planet',
  '🧠': 'brain',
  '🔥': 'flame',
  '💎': 'gem',
  '🎭': 'masks',
  '🏆': 'trophy',
  '👻': 'ghost',
};

const COLLECTION_ICON_LABELS = {
  clapper: 'Movies',
  tv: 'Series',
  torii: 'Anime',
  rocket: 'Sci-Fi',
  moon: 'Late Night',
  planet: 'Space',
  brain: 'Mind-Bending',
  flame: 'Trending',
  gem: 'Hidden Gems',
  masks: 'Drama',
  trophy: 'Classics',
  ghost: 'Horror',
};

const COLLECTION_ICON_PATHS = {
  clapper: `
    <rect x="3" y="9" width="18" height="12" rx="3" fill-opacity="0.28"/>
    <path d="M4.2 5.2L19.6 2.5a1.5 1.5 0 0 1 1.7 1.2l.4 2.3-18.3 3.2-.4-2.3a1.5 1.5 0 0 1 1.2-1.7z" fill-opacity="1"/>
    <path d="M6.8 4.7l2.1 3.5M11.6 3.9l2.1 3.5M16.4 3.1l2.1 3.5" stroke="var(--surface, #fff)" stroke-width="1.3" stroke-linecap="round" opacity="0.55"/>
    <path d="M10.2 12.6a.8.8 0 0 1 1.2-.7l3.7 2.2a.8.8 0 0 1 0 1.4l-3.7 2.2a.8.8 0 0 1-1.2-.7v-4.4z" fill-opacity="1"/>
  `,
  tv: `
    <rect x="3" y="7" width="18" height="13" rx="3.5" fill-opacity="0.28"/>
    <path d="M8.5 3.2l3.5 3.6 3.5-3.6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
    <rect x="6" y="10" width="9" height="7" rx="1.6" fill-opacity="1"/>
    <circle cx="17.7" cy="11.8" r="1.2" fill-opacity="1"/>
    <circle cx="17.7" cy="15.2" r="1.2" fill-opacity="1"/>
  `,
  torii: `
    <path d="M6.5 9.5h2.4V21H6.5zM15.1 9.5h2.4V21h-2.4zM10.8 6.5h2.4V11h-2.4z" fill-opacity="0.28"/>
    <path d="M2.5 5.2c5.2 1.1 13.8 1.1 19 0a1.2 1.2 0 0 1 .5 2.3c-5.6 1.2-14.4 1.2-20 0a1.2 1.2 0 0 1 .5-2.3z" fill-opacity="1"/>
    <rect x="4" y="10.2" width="16" height="2.4" rx="1.2" fill-opacity="1"/>
    <rect x="5.8" y="20" width="3.8" height="1.8" rx=".9" fill-opacity="1"/>
    <rect x="14.4" y="20" width="3.8" height="1.8" rx=".9" fill-opacity="1"/>
  `,
  rocket: `
    <path d="M12 2.5c3.6 2.8 5.2 6.8 5.2 10.6 0 1.8-.5 3.5-1.4 4.9H8.2c-.9-1.4-1.4-3.1-1.4-4.9C6.8 9.3 8.4 5.3 12 2.5z" fill-opacity="0.28"/>
    <path d="M12 2.5c1.7 1.3 2.9 2.9 3.8 4.6H8.2c.9-1.7 2.1-3.3 3.8-4.6z" fill-opacity="1"/>
    <path d="M6.8 13.3l-3.1 2.4a1 1 0 0 0-.3 1.1l1 2.4a.8.8 0 0 0 1.2.4l2.6-1.6M17.2 13.3l3.1 2.4a1 1 0 0 1 .3 1.1l-1 2.4a.8.8 0 0 1-1.2.4l-2.6-1.6" fill-opacity="1"/>
    <circle cx="12" cy="11.2" r="2.1" fill-opacity="1"/>
    <path d="M10.2 19.2h3.6l-1.8 3-1.8-3z" fill-opacity="1"/>
  `,
  moon: `
    <circle cx="12.5" cy="12" r="8.2" fill-opacity="0.28"/>
    <path d="M15.4 4.2a7.8 7.8 0 1 0 4.4 13.6 6.6 6.6 0 0 1-4.4-13.6z" fill-opacity="1"/>
    <path d="M18.2 4.5l.6 1.5 1.5.6-1.5.6-.6 1.5-.6-1.5-1.5-.6 1.5-.6.6-1.5z" fill-opacity="1"/>
  `,
  planet: `
    <circle cx="12" cy="12" r="6.2" fill-opacity="0.28"/>
    <path d="M3.2 15.8c-1.1-1.4 1.9-4.5 6.8-6.9 4.9-2.4 9.7-3.1 10.8-1.7 1.1 1.4-1.9 4.5-6.8 6.9-4.9 2.4-9.7 3.1-10.8 1.7z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
    <circle cx="17.8" cy="5.5" r="1.4" fill-opacity="1"/>
  `,
  brain: `
    <path d="M11.4 4.5A4.2 4.2 0 0 0 4.8 8a3.8 3.8 0 0 0-.6 6.6A3.7 3.7 0 0 0 7.6 19.5c1.5 0 2.9-.8 3.8-2V4.5zM12.6 4.5A4.2 4.2 0 0 1 19.2 8a3.8 3.8 0 0 1 .6 6.6 3.7 3.7 0 0 1-3.4 4.9c-1.5 0-2.9-.8-3.8-2V4.5z" fill-opacity="0.28"/>
    <path d="M12 4.2v15.6M8.5 7.6c-1.1.3-1.8 1.2-1.8 2.3M15.5 7.6c1.1.3 1.8 1.2 1.8 2.3M7.2 13.4c.8 1.1 2 1.6 3.2 1.4M16.8 13.4c-.8 1.1-2 1.6-3.2 1.4" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"/>
  `,
  flame: `
    <path d="M12.6 2.6c.4 3.1-1.2 5-2.8 6.6-1.6 1.6-3.3 3.4-3.3 6.3A5.5 5.5 0 0 0 12 21a5.5 5.5 0 0 0 5.5-5.5c0-4.4-2.5-8.4-4.9-12.9z" fill-opacity="0.28"/>
    <path d="M12.2 11.2c.2 1.6-.7 2.6-1.5 3.4-.8.8-1.5 1.7-1.5 3a2.8 2.8 0 0 0 5.6 0c0-2.3-1.3-4.3-2.6-6.4z" fill-opacity="1"/>
  `,
  gem: `
    <path d="M6.4 4h11.2l3.8 5.2L12 20.5 2.6 9.2 6.4 4z" fill-opacity="0.28"/>
    <path d="M6.4 4h11.2l1.6 5.2H4.8L6.4 4z" fill-opacity="1"/>
    <path d="M9.4 9.2h5.2L12 20.5 9.4 9.2z" fill-opacity="1"/>
  `,
  masks: `
    <path d="M10.5 4.2c2.8 0 5.4.8 6.8 1.8v5.8c0 3.7-2.9 6.6-6.8 6.6s-6.8-2.9-6.8-6.6V6c1.4-1 4-1.8 6.8-1.8z" fill-opacity="0.28"/>
    <path d="M14.5 7.5c2.6 0 5 .7 6.3 1.6v5.3c0 3.4-2.7 6.1-6.3 6.1s-6.3-2.7-6.3-6.1V9.1c1.3-.9 3.7-1.6 6.3-1.6z" fill-opacity="1"/>
    <circle cx="12.2" cy="12.6" r="1" fill="var(--surface, #fff)"/>
    <circle cx="16.8" cy="12.6" r="1" fill="var(--surface, #fff)"/>
    <path d="M12.1 15.6a2.8 2.8 0 0 0 4.8 0" fill="none" stroke="var(--surface, #fff)" stroke-width="1.5" stroke-linecap="round"/>
  `,
  trophy: `
    <path d="M7 4h10v6.2a5 5 0 0 1-10 0V4z" fill-opacity="0.28"/>
    <path d="M7 5.5H4.2a1.5 1.5 0 0 0-1.5 1.5v1.6a3.4 3.4 0 0 0 3.4 3.4H7M17 5.5h2.8a1.5 1.5 0 0 1 1.5 1.5v1.6a3.4 3.4 0 0 1-3.4 3.4H17" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"/>
    <path d="M10.8 15h2.4v3.4h-2.4z" fill-opacity="1"/>
    <rect x="7.5" y="18.2" width="9" height="2.6" rx="1.3" fill-opacity="1"/>
    <path d="M12 6.8l.8 1.7 1.8.3-1.3 1.3.3 1.8-1.6-.9-1.6.9.3-1.8-1.3-1.3 1.8-.3.8-1.7z" fill-opacity="1"/>
  `,
  ghost: `
    <path d="M12 3a7.2 7.2 0 0 0-7.2 7.2v9.2a1 1 0 0 0 1.6.8l2-1.5a1 1 0 0 1 1.2 0l1.8 1.4a1 1 0 0 0 1.2 0l1.8-1.4a1 1 0 0 1 1.2 0l2 1.5a1 1 0 0 0 1.6-.8v-9.2A7.2 7.2 0 0 0 12 3z" fill-opacity="0.28"/>
    <circle cx="9.6" cy="10.8" r="1.4" fill-opacity="1"/>
    <circle cx="14.4" cy="10.8" r="1.4" fill-opacity="1"/>
    <ellipse cx="12" cy="14.2" rx="1.3" ry="1.6" fill-opacity="1"/>
  `,
};

export function normalizeCollectionIcon(raw) {
  const value = String(raw || '').trim();
  if (!value) return DEFAULT_COLLECTION_ICON;
  if (LEGACY_EMOJI_TO_ICON[value]) return LEGACY_EMOJI_TO_ICON[value];
  const lower = value.toLowerCase();
  if (COLLECTION_ICON_PATHS[lower]) return lower;
  return DEFAULT_COLLECTION_ICON;
}

export function getCollectionIconLabel(raw) {
  const id = normalizeCollectionIcon(raw);
  return COLLECTION_ICON_LABELS[id] || COLLECTION_ICON_LABELS[DEFAULT_COLLECTION_ICON];
}

export function renderCollectionIconSvg(raw, { size = 20, className = '' } = {}) {
  const id = normalizeCollectionIcon(raw);
  const px = Number.isFinite(Number(size)) && Number(size) > 0 ? Number(size) : 20;
  const safeClass = String(className || '').replace(/["<>]/g, '').trim();
  const classAttr = safeClass ? ` class="${safeClass}"` : '';
  const body = COLLECTION_ICON_PATHS[id] || COLLECTION_ICON_PATHS[DEFAULT_COLLECTION_ICON];
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="${px}" height="${px}" fill="currentColor" aria-hidden="true" focusable="false"${classAttr}>${body}</svg>`;
}

if (typeof window !== 'undefined') {
  window.LoopaCollectionIcons = {
    COLLECTION_ICON_IDS,
    DEFAULT_COLLECTION_ICON,
    normalizeCollectionIcon,
    getCollectionIconLabel,
    renderCollectionIconSvg,
  };
}
