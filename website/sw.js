const CACHE_NAME = 'loopa-m3e-cache-v18';
const CORE_ASSETS = [
  './',
  './index.html',
  './manifest.json?v=18',
  './css/m3-expressive-tokens.css?v=18',
  './css/app.css?v=18',
  './i18n/en.json',
  './js/splash.js?v=18',
  './js/config.js?v=18',
  './js/storage.js?v=18',
  './js/api.js?v=18',
  './js/supabase.js?v=18',
  './js/search-engine.js?v=18',
  './js/i18n.js?v=18',
  './js/portability.js?v=18',
  './js/backend-adapter.js?v=18',
  './js/app.js?v=18',
  './assets/favicon.svg?v=18',
  './assets/logo.svg?v=18',
  './assets/icon-192.png?v=18',
  './assets/icon-512.png?v=18',
  './assets/icon-maskable-512.png?v=18',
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
      .catch(() => caches.match(event.request))
  );
});
