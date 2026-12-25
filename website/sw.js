const CACHE_NAME = 'loopa-m3e-cache-v26';
const CORE_ASSETS = [
  './',
  './index.html',
  './manifest.json?v=26',
  './css/m3-expressive-tokens.css?v=26',
  './css/app.css?v=26',
  './i18n/en.json',
  './js/splash.js?v=26',
  './js/config.js?v=26',
  './js/storage.js?v=26',
  './js/api.js?v=26',
  './js/supabase.js?v=26',
  './js/search-engine.js?v=26',
  './js/i18n.js?v=26',
  './js/portability.js?v=26',
  './js/collection-icons.js?v=26',
  './js/backend-adapter.js?v=26',
  './js/app.js?v=26',
  './assets/favicon.svg?v=26',
  './assets/logo.svg?v=26',
  './assets/icon-192.png?v=26',
  './assets/icon-512.png?v=26',
  './assets/icon-maskable-512.png?v=26',
  './assets/fallback-odyssey.webp?v=26',
  './assets/fallback-thriller.webp?v=26',
  './assets/fallback-anime.webp?v=26',
  './assets/fallback-synthwave.webp?v=26',
];

self.addEventListener('install', (event) => {
  self.skipWaiting();
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(CORE_ASSETS))
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  const url = new URL(event.request.url);

  // Never intercept external API calls (TMDB, AniList, Jikan, Supabase, Cloudflare AI proxy)
  if (
    url.origin !== self.location.origin ||
    url.pathname.startsWith('/api/')
  ) {
    return;
  }

  event.respondWith(
    fetch(event.request)
      .then((response) => {
        if (response && response.status === 200) {
          const copy = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(event.request, copy));
        }
        return response;
      })
      .catch(() => caches.match(event.request, { ignoreSearch: true }))
  );
});
