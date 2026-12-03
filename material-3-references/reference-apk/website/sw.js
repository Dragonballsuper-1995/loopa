const CACHE_NAME = 'loopa-m3e-cache-v1';
const CORE_ASSETS = [
  './',
  './index.html',
  './manifest.json',
  './css/m3-expressive-tokens.css',
  './css/app.css',
  './i18n/en.json',
  './js/i18n.js',
  './js/portability.js',
  './js/backend-adapter.js',
  './js/app.js',
  './assets/icon-192.png',
  './assets/icon-512.png',
  './assets/hero-synthwave.jpg',
  './assets/poster-anime.jpg',
  './assets/poster-thriller.jpg',
  './assets/poster-odyssey.jpg'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(CORE_ASSETS))
  );
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    )
  );
  self.clients.claim();
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  event.respondWith(
    caches.match(event.request).then((cached) => {
      const networkFetch = fetch(event.request)
        .then((response) => {
          if (response && response.status === 200) {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(event.request, copy));
          }
          return response;
        })
        .catch(() => cached);
      return cached || networkFetch;
    })
  );
});
