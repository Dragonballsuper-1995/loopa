/**
 * Loopa Web Localization & Formatting Engine
 * Loads externalized JSON catalogs (starting with i18n/en.json) and supports live RTL mirroring.
 */
const DEFAULT_STRINGS = {
  app_name: 'Loopa',
  app_tagline: 'Discover your next obsession',
  nav_discover: 'Discover',
  nav_search: 'Search',
  nav_my_lists: 'My Lists',
  nav_settings: 'Settings',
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
  document.documentElement.dir = rtl ? 'rtl' : 'ltr';
}
