const memoryCache = new Map();
const MEMORY_TTL_MS = 10 * 60 * 1000; // 10 minutes in memory
export const MAX_MEMORY_ENTRIES = 500;

export function __clearMemoryCacheForTest() {
  memoryCache.clear();
}

export function __getMemoryCacheKeysForTest() {
  return Array.from(memoryCache.keys());
}

export async function getCachedResponse(request) {
  const cacheKey = request.url;

  // 1. Check in-memory LRU Map (stored as plain text to avoid ReadableStream lock errors across requests)
  const memEntry = memoryCache.get(cacheKey);
  if (memEntry) {
    if (Date.now() - memEntry.timestamp < MEMORY_TTL_MS) {
      // Promote to most-recently-used position
      memoryCache.delete(cacheKey);
      memoryCache.set(cacheKey, memEntry);
      return new Response(memEntry.bodyText, {
        status: memEntry.status,
        headers: { 'Content-Type': memEntry.contentType }
      });
    }
    memoryCache.delete(cacheKey);
  }

  // 2. Check Cloudflare Cache API (caches.default) if available
  try {
    if (typeof caches !== 'undefined' && caches.default) {
      const cache = caches.default;
      const cached = await cache.match(new Request(cacheKey, { method: 'GET' }));
      if (cached) {
        return cached;
      }
    }
  } catch (err) {
    console.warn('[Cache] Cloudflare Cache API read error:', err.message);
  }

  return null;
}

export async function setCachedResponse(request, response, ctx, ttlSeconds = 86400) {
  const cacheKey = request.url;
  const bodyText = await response.clone().text();
  const contentType = response.headers.get('Content-Type') || 'application/json';

  // 1. Save to in-memory LRU Map as immutable string (re-insert to mark MRU)
  if (memoryCache.has(cacheKey)) {
    memoryCache.delete(cacheKey);
  }
  memoryCache.set(cacheKey, {
    bodyText,
    status: response.status,
    contentType,
    timestamp: Date.now()
  });

  // Evict least-recently-used entries when over capacity
  while (memoryCache.size > MAX_MEMORY_ENTRIES) {
    const lruKey = memoryCache.keys().next().value;
    memoryCache.delete(lruKey);
  }

  // 2. Save to Cloudflare Cache API (caches.default)
  try {
    if (typeof caches !== 'undefined' && caches.default) {
      const cache = caches.default;
      const headers = new Headers(response.headers);
      headers.delete('Access-Control-Allow-Origin');
      headers.delete('Access-Control-Allow-Methods');
      headers.delete('Access-Control-Allow-Headers');
      headers.delete('Access-Control-Max-Age');
      headers.delete('Vary');
      headers.set('Cache-Control', `public, max-age=${ttlSeconds}, s-maxage=${ttlSeconds}`);

      const responseToCache = new Response(bodyText, {
        status: response.status,
        statusText: response.statusText,
        headers
      });

      const cacheReq = new Request(cacheKey, { method: 'GET' });
      const putPromise = cache.put(cacheReq, responseToCache).catch(err => {
        console.warn('[Cache] Background cache.put non-fatal error:', err.message);
      });

      if (ctx && typeof ctx.waitUntil === 'function') {
        ctx.waitUntil(putPromise);
      } else {
        await putPromise;
      }
    }
  } catch (err) {
    console.warn('[Cache] Cloudflare Cache API write error:', err.message);
  }
}
