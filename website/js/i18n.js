/**
 * Loopa Web Localization & Formatting Engine
 * Loads externalized JSON catalogs (starting with i18n/en.json) and supports live RTL mirroring.
 */
const DEFAULT_STRINGS = {
  app_name: 'Loopa',
  nav_home: 'Home',
  nav_search: 'Search',
  nav_settings: 'Settings',
  media_all: 'All',
  media_movie: 'Movies',
  media_tv: 'Series',
  media_anime: 'Anime',
  status_completed: 'Watched',
  status_watched: 'Watched',
  status_unwatched: 'Not Watched',
  status_none: 'Track Title',
  home_format_breakdown: 'Format Breakdown',
  stat_movies_watched: 'Movies Watched',
  stat_series_watched: 'Series Watched',
  stat_anime_watched: 'Anime Watched',
  stat_total_hours: 'Total Hours',
  home_collections: 'My Lists',
  home_new_collection: '+ New Collection',
  settings_duotone_posters: 'Duotone Posters',
  search_title: 'Search',
  search_for_you: 'Personalized For You',
  search_trending: 'Trending Now',
  detail_synopsis: 'Synopsis',
  detail_episodes: 'Seasons & Episodes',
  detail_mark_season: 'Mark Season Watched',
  settings_title: 'Settings',
  settings_worlds: 'Expressive Color Worlds',
  settings_portability: 'Data Portability (Import & Export)',
  settings_export_json: 'Export Loopa JSON',
  settings_export_csv: 'Export RFC 4180 CSV',
  settings_import: 'Import Watchlist File',
};

let dictionary = { ...DEFAULT_STRINGS };

export async function initI18n(locale = 'en') {
  try {
    const res = await fetch(`./i18n/${locale}.json`);
    if (res.ok) {
      dictionary = { ...DEFAULT_STRINGS, ...(await res.json()) };
    }
  } catch {
    // Offline fallback stays resilient
  }
}

export function t(key, fallback = key) {
  return dictionary[key] ?? fallback;
}

export function formatScore(value) {
  return new Intl.NumberFormat(undefined, { minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(value);
}

export function setDirection(rtl) {
  if (typeof document !== 'undefined') {
    document.documentElement.dir = rtl ? 'rtl' : 'ltr';
  }
  try {
    localStorage.setItem('loopa_dir_v1', rtl ? 'rtl' : 'ltr');
  } catch {}
}

export function getDirection() {
  if (typeof document !== 'undefined' && document.documentElement.dir) {
    return document.documentElement.dir;
  }
  try {
    return localStorage.getItem('loopa_dir_v1') || 'ltr';
  } catch {
    return 'ltr';
  }
}

export const loadLocale = initI18n;

export function toggleDirection() {
  const isRtl = getDirection() === 'rtl';
  setDirection(!isRtl);
  return !isRtl;
}
