const CACHE_NAME = 'loopa-m3e-cache-v37';
const CORE_ASSETS = [
  './',
  './index.html',
  './manifest.json?v=35',
  './css/m3-expressive-tokens.css?v=35',
  './css/app.css?v=36',
  './i18n/en.json',
  './js/theme-init.js?v=35',
  './js/splash.js?v=35',
  './js/config.js?v=36',
  './js/storage.js?v=35',
  './js/api.js?v=36',
  './js/supabase.js?v=35',
  './js/i18n.js?v=37',
  './js/portability.js?v=36',
  './js/tracker-sync.js?v=36',
  './js/collection-icons.js?v=35',
  './js/backend-adapter.js?v=35',
  './js/dom-utils.js?v=36',
  './js/router.js?v=35',
  './js/modals.js?v=35',
  './js/views/home.js?v=37',
  './js/views/search.js?v=37',
  './js/views/collection.js?v=37',
  './js/views/detail.js?v=37',
  './js/views/settings.js?v=37',
  './js/app.js?v=37',
  './assets/favicon.svg?v=35',
  './assets/icon-192.png?v=35',
  './assets/icon-512.png?v=35',
  './assets/icon-maskable-512.png?v=35',
  './assets/fallback-odyssey.webp?v=35',
  './assets/fallback-thriller.webp?v=35',
  './assets/fallback-anime.webp?v=35',
  './assets/fallback-synthwave.webp?v=35',
];

const IMMUTABLE_EXT_RE = /\.(css|js|mjs|svg|png|webp|jpg|jpeg|woff2)$/i;

const OFFLINE_FALLBACK_HTML = `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Loopa — Offline</title>
  <style>
    body { margin: 0; min-height: 100vh; display: grid; place-items: center; background: #120B1A; color: #F5E9FF; font-family: system-ui, sans-serif; padding: 24px; text-align: center; }
    .card { max-width: 360px; background: #231333; border: 1px solid #4E3269; border-radius: 24px; padding: 28px; }
    h1 { margin: 0 0 8px; font-size: 22px; }
    p { margin: 0 0 18px; color: #D3BBE8; font-size: 14px; line-height: 1.5; }
    .btn { display: inline-block; background: #CA94FF; color: #1D003B; border: 0; border-radius: 999px; padding: 12px 22px; font-weight: 700; text-decoration: none; cursor: pointer; }
  </style>
</head>
<body>
  <div class="card">
    <h1>You're offline</h1>
    <p>Loopa couldn't load this view right now. Reconnect and try again.</p>
    <a class="btn" href="./">Retry</a>
  </div>
</body>
</html>`;

self.addEventListener('install', (event) => {
  self.skipWaiting();
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) =>
      Promise.allSettled(
        CORE_ASSETS.map((asset) =>
          fetch(asset, { cache: 'reload' }).then((res) => {
            if (res && res.ok) return cache.put(asset, res);
            return null;
          }).catch(() => null)
        )
      )
    )
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

function isNavigationRequest(request, url) {
  return (
    request.mode === 'navigate' ||
    url.pathname === '/' ||
    url.pathname.endsWith('/index.html')
  );
}

function isImmutableVersionedAsset(url) {
  return url.searchParams.has('v') && IMMUTABLE_EXT_RE.test(url.pathname);
}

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

  // Immutable versioned static assets: cache-first for instant repeat visits
  if (isImmutableVersionedAsset(url)) {
    event.respondWith(
      caches.match(event.request).then((cached) => {
        if (cached) return cached;
        return fetch(event.request).then((response) => {
          if (response && response.status === 200) {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(event.request, copy));
          }
          return response;
        }).catch(async () => (await caches.match(event.request, { ignoreSearch: true })) || Response.error());
      })
    );
    return;
  }

  // Navigations & unversioned local resources (HTML, i18n, manifest): network-first with offline fallback
  event.respondWith(
    fetch(event.request)
      .then((response) => {
        if (response && response.status === 200) {
          const copy = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(event.request, copy));
        }
        return response;
      })
      .catch(async () => {
        const cached =
          (await caches.match(event.request)) ||
          (await caches.match(event.request, { ignoreSearch: true }));
        if (cached) return cached;
        if (isNavigationRequest(event.request, url)) {
          return (
            (await caches.match('./index.html')) ||
            new Response(OFFLINE_FALLBACK_HTML, {
              status: 503,
              headers: { 'Content-Type': 'text/html; charset=utf-8' },
            })
          );
        }
        return Response.error();
      })
  );
});
