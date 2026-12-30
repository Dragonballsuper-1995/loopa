import { getCorsHeaders, handleOptions } from './utils/cors.js';
import {
  authorizeRequest,
  checkRateLimit,
  createRateLimitResponse,
  handleTurnstileExchange,
} from './utils/auth.js';
import { handleFastSearch } from './routes/search.js';
import { handleSemanticSearch } from './routes/semantic.js';
import { handleMediaDetails } from './routes/details.js';
import { handleWatchProviders } from './routes/providers.js';
import {
  handleOAuthExchange,
  handleSyncProviders,
  handleWebhookScrobble,
} from './routes/sync.js';
import { handleAiRecommendations } from './routes/recommendations.js';

export default {
  async fetch(request, env, ctx) {
    try {
      const url = new URL(request.url);
      const isTmdbImage = url.pathname.startsWith('/tmdb/t/p/') || url.pathname.startsWith('/api/image');
      const isTurnstileExchange = url.pathname === '/api/auth/turnstile';

      // 1. Handle OPTIONS preflight requests for CORS
      if (request.method === 'OPTIONS') {
        return handleOptions(request);
      }

      // 1b. Public Cloudflare Turnstile → short-lived HMAC session token exchange
      if (isTurnstileExchange) {
        const corsHeaders = getCorsHeaders(request);
        const rl = checkRateLimit(request, env, 'turnstile');
        if (!rl.allowed) {
          return createRateLimitResponse(rl, corsHeaders);
        }
        return await handleTurnstileExchange(request, env, corsHeaders);
      }

      // 2. Dual-mode Authorization check (JWT / Turnstile session / legacy X-Loopa-Client-Key)
      //    Bypassed for public TMDB image endpoints.
      if (!isTmdbImage) {
        const auth = await authorizeRequest(request, env);
        if (!auth.ok) {
          return new Response(JSON.stringify({ error: auth.error || 'Unauthorized Client Request' }), {
            status: auth.status || 403,
            headers: { 'Content-Type': 'application/json', ...getCorsHeaders(request) },
          });
        }
      }

      // 3. API Router
      // ── AI Semantic Smart Search Endpoint ───────────────────────────────────
      if (url.pathname === '/api/search/semantic') {
        const rl = checkRateLimit(request, env, 'semantic');
        if (!rl.allowed) {
          return createRateLimitResponse(rl, getCorsHeaders(request));
        }
        return await handleSemanticSearch(request, env, ctx);
      }

      // ── Instant Fast Search Endpoint ──────────────────────────────────────────
      if (url.pathname === '/api/search/fast' || url.pathname === '/api/search') {
        if (request.method !== 'GET') {
          return new Response(JSON.stringify({ error: 'Method Not Allowed' }), {
            status: 405,
            headers: { 'Content-Type': 'application/json', ...getCorsHeaders(request) },
          });
        }
        const rl = checkRateLimit(request, env, 'fast');
        if (!rl.allowed) {
          return createRateLimitResponse(rl, getCorsHeaders(request));
        }
        return await handleFastSearch(request, env, ctx);
      }

      // ── Lazy Detail Hydration Endpoint ───────────────────────────────────────
      if (url.pathname === '/api/media/details' || url.pathname === '/api/details') {
        if (request.method !== 'GET') {
          return new Response(JSON.stringify({ error: 'Method Not Allowed' }), {
            status: 405,
            headers: { 'Content-Type': 'application/json', ...getCorsHeaders(request) },
          });
        }
        return await handleMediaDetails(request, env, ctx);
      }

      // ── Where to Watch (TMDB Watch Providers) Endpoint ──────────────────────
      if (url.pathname === '/api/media/providers') {
        if (request.method !== 'GET') {
          return new Response(JSON.stringify({ error: 'Method Not Allowed' }), {
            status: 405,
            headers: { 'Content-Type': 'application/json', ...getCorsHeaders(request) },
          });
        }
        const rl = checkRateLimit(request, env, 'fast');
        if (!rl.allowed) {
          return createRateLimitResponse(rl, getCorsHeaders(request));
        }
        return await handleWatchProviders(request, env, ctx);
      }

      // ── Connected Tracker Sync & Media-Server Webhook Endpoints ─────────────
      if (url.pathname === '/api/sync/providers') {
        return await handleSyncProviders(request, env);
      }

      if (url.pathname === '/api/sync/oauth/exchange') {
        const rl = checkRateLimit(request, env, 'fast');
        if (!rl.allowed) {
          return createRateLimitResponse(rl, getCorsHeaders(request));
        }
        return await handleOAuthExchange(request, env);
      }

      if (url.pathname === '/api/webhook/scrobble') {
        const rl = checkRateLimit(request, env, 'fast');
        if (!rl.allowed) {
          return createRateLimitResponse(rl, getCorsHeaders(request));
        }
        return await handleWebhookScrobble(request, env);
      }

      // ── Unified AI Recommendations Endpoint ─────────────────────────────────
      if (url.pathname === '/api/recommendations') {
        const rl = checkRateLimit(request, env, 'recommendations');
        if (!rl.allowed) {
          return createRateLimitResponse(rl, getCorsHeaders(request));
        }
        return await handleAiRecommendations(request, env);
      }

      // ── Secure Proxy TMDB Requests & Images ──────────────────────────────────
      if (url.pathname.startsWith('/tmdb/')) {
        if (request.method !== 'GET') {
          return new Response(JSON.stringify({ error: 'Method Not Allowed' }), {
            status: 405,
            headers: { 'Content-Type': 'application/json', ...getCorsHeaders(request) },
          });
        }

        const subpath = url.pathname.replace(/^\/tmdb\//, '');
        const isImage = subpath.startsWith('t/p/');
        const targetHost = isImage ? 'https://image.tmdb.org/' : 'https://api.themoviedb.org/';
        const targetUrl = new URL(targetHost + subpath);
        
        // Copy search parameters
        url.searchParams.forEach((value, key) => {
          targetUrl.searchParams.set(key, value);
        });
        
        // Inject TMDB API Key from environment secrets (images don't require an API key)
        if (!isImage) {
          targetUrl.searchParams.delete('_cv');
          targetUrl.searchParams.delete('k');
          targetUrl.searchParams.set('api_key', env.TMDB_API_KEY || env.TMDB_KEY);
        }

        try {
          const headers = {};
          if (!isImage) {
            headers['Accept'] = 'application/json';
          }
          const fetchOptions = {
            method: 'GET',
            headers: headers
          };
          if (isImage) {
            fetchOptions.cf = {
              cacheEverything: true,
              cacheTtl: 2592000 // 30 days edge cache
            };
          }
          const tmdbRes = await fetch(targetUrl.toString(), fetchOptions);
          const corsHeaders = getCorsHeaders(request, isImage);

          return new Response(tmdbRes.body, {
            status: tmdbRes.status,
            headers: {
              'Content-Type': tmdbRes.headers.get('Content-Type') || (isImage ? 'image/jpeg' : 'application/json'),
              'Cache-Control': isImage ? 'public, max-age=604800, s-maxage=2592000, immutable' : 'private, max-age=3600',
              ...corsHeaders
            }
          });
        } catch (err) {
          return new Response(JSON.stringify({ error: 'Failed to proxy TMDB request', details: err.message }), {
            status: 502,
            headers: { 'Content-Type': 'application/json', ...getCorsHeaders(request) }
          });
        }
      }

      // ── Root Endpoint (Legacy AI Recommendation Proxy for backward compatibility) ─
      if (url.pathname === '/' || url.pathname === '') {
        const rl = checkRateLimit(request, env, 'recommendations');
        if (!rl.allowed) {
          return createRateLimitResponse(rl, getCorsHeaders(request));
        }
        return await handleAiRecommendations(request, env);
      }

      // ── 404 Route Not Found ─────────────────────────────────────────────────
      return new Response(JSON.stringify({ error: 'Endpoint Not Found' }), {
        status: 404,
        headers: { 'Content-Type': 'application/json', ...getCorsHeaders(request) }
      });
    } catch (fatalErr) {
      console.error('[Fatal Worker Exception]', fatalErr);
      return new Response(JSON.stringify({ error: 'Internal Server Error', message: fatalErr.message }), {
        status: 500,
        headers: { 'Content-Type': 'application/json', ...getCorsHeaders(request) }
      });
    }
  },
};
