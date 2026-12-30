/**
 * Miru Web — Global Configuration
 * API keys & base URLs from project .env
 */
const CONFIG = {
    // Client security key for proxy validation
    CLIENT_KEY:    'loopa_secure_client_auth_secret_2026_x',

    // TMDB (Proxied through Cloudflare Worker)
    TMDB_BASE:     'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev/tmdb/3',
    // TMDB direct global CDN (Fastest, zero-latency Cloudflare Edge CDN)
    TMDB_IMG_500:  'https://image.tmdb.org/t/p/w342',
    TMDB_IMG_780:  'https://image.tmdb.org/t/p/w780',
    TMDB_IMG_ORIG: 'https://image.tmdb.org/t/p/w1280',
    TMDB_IMG_PROXY_BASE: 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev/tmdb/t/p/',

    // Jikan (MyAnimeList) — no key required
    JIKAN_BASE: 'https://api.jikan.moe/v4',

    // Supabase (publishable key — legacy anon JWT already migrated)
    SUPABASE_URL: 'https://utkqrfdheofuepeuzutg.supabase.co',
    SUPABASE_KEY: 'sb_publishable_OFJE4wCeLAUAw3ufKHlA1Q_4oE4Ap5g',

    // Cloudflare Turnstile (public sitekey — secret lives in Worker TURNSTILE_SECRET_KEY)
    TURNSTILE_SITE_KEY: '0x4AAAAAAHD25LvLRVLWKLD9',

    // AI Proxy & Edge API (Cloudflare Worker)
    AI_PROXY_URL: 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev',
    SEARCH_FAST_URL: 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev/api/search/fast',
    MEDIA_DETAILS_URL: 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev/api/media/details',
    MEDIA_PROVIDERS_URL: 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev/api/media/providers',
    RECOMMENDATIONS_URL: 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev/api/recommendations',
    SYNC_PROVIDERS_URL: 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev/api/sync/providers',
    SYNC_OAUTH_EXCHANGE_URL: 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev/api/sync/oauth/exchange',
    WEBHOOK_SCROBBLE_URL: 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev/api/webhook/scrobble',

    // Database table — same table used by the Android app
    DB_TABLE: 'media_items',
};
