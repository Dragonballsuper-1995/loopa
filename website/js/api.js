/**
 * Fetches from TMDB (Movies & TV) and Jikan (Anime).
 * All public functions return normalised MediaItem objects.
 *
 * @typedef {Object} MediaItem
 * @property {number}   id
 * @property {string}   mediaType   'movie' | 'tv' | 'anime'
 * @property {string}   title
 * @property {string|null} posterUrl
 * @property {string|null} backdropUrl
 * @property {string}   year
 * @property {number|null} score     out of 10
 * @property {string}   synopsis
 * @property {string[]} genres
 * @property {number}   totalEpisodes
 * @property {number}   totalSeasons
 * @property {string}   status
 */

const API = {

    // ── Response Cache (30-minute TTL, bounded LRU) ──────────────────────────
    _cache: new Map(),
    _CACHE_TTL_MS: 30 * 60 * 1000, // 30 minutes
    _CACHE_MAX_ENTRIES: 150,

    _hashKey(str) {
        let h1 = 0x811c9dc5;
        let h2 = 0x01000193;
        for (let i = 0; i < str.length; i++) {
            const c = str.charCodeAt(i);
            h1 = Math.imul(h1 ^ c, 0x01000193) >>> 0;
            h2 = Math.imul(h2 ^ c, 0x85ebca6b) >>> 0;
        }
        return `${h1.toString(16).padStart(8, '0')}${h2.toString(16).padStart(8, '0')}_${str.length}`;
    },

    _cacheGet(key) {
        const entry = this._cache.get(key);
        if (!entry) return null;
        if (Date.now() - entry.ts > this._CACHE_TTL_MS) {
            this._cache.delete(key);
            return null;
        }
        // Refresh recency for true LRU eviction
        this._cache.delete(key);
        this._cache.set(key, entry);
        return entry.data;
    },

    _cacheSet(key, data) {
        if (this._cache.has(key)) {
            this._cache.delete(key);
        } else if (this._cache.size >= this._CACHE_MAX_ENTRIES) {
            const now = Date.now();
            for (const [k, v] of this._cache) {
                if (now - v.ts > this._CACHE_TTL_MS) this._cache.delete(k);
            }
            while (this._cache.size >= this._CACHE_MAX_ENTRIES) {
                const oldestKey = this._cache.keys().next().value;
                if (oldestKey === undefined) break;
                this._cache.delete(oldestKey);
            }
        }
        this._cache.set(key, { data, ts: Date.now() });
    },

    clearCache() {
        this._cache.clear();
    },

    // ── Private fetch helpers ────────────────────────────────────────────────

    // ── Turnstile guest session helper (lazy, non-blocking fallback) ────────
    _turnstileSessionToken: null,
    _turnstileSessionExpMs: 0,
    _turnstilePromise: null,
    _turnstileScriptPromise: null,

    _loadTurnstileScript() {
        if (typeof window === 'undefined' || typeof document === 'undefined') {
            return Promise.resolve(null);
        }
        if (window.turnstile) return Promise.resolve(window.turnstile);
        if (this._turnstileScriptPromise) return this._turnstileScriptPromise;
        this._turnstileScriptPromise = new Promise((resolve) => {
            const script = document.createElement('script');
            script.src = 'https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit';
            script.async = true;
            script.defer = true;
            const timer = setTimeout(() => resolve(null), 5000);
            script.onload = () => {
                clearTimeout(timer);
                resolve(window.turnstile || null);
            };
            script.onerror = () => {
                clearTimeout(timer);
                resolve(null);
            };
            document.head.appendChild(script);
        });
        return this._turnstileScriptPromise;
    },

    async _getGuestTurnstileSession() {
        if (!CONFIG.TURNSTILE_SITE_KEY || typeof window === 'undefined' || typeof document === 'undefined') {
            return null;
        }
        if (this._turnstileSessionToken && Date.now() < this._turnstileSessionExpMs - 60_000) {
            return this._turnstileSessionToken;
        }
        if (this._turnstilePromise) return this._turnstilePromise;

        this._turnstilePromise = (async () => {
            try {
                const ts = await this._loadTurnstileScript();
                if (!ts) return null;

                let container = document.getElementById('loopaTurnstileHost');
                if (!container) {
                    container = document.createElement('div');
                    container.id = 'loopaTurnstileHost';
                    container.setAttribute('aria-hidden', 'true');
                    container.style.cssText = 'position:fixed;bottom:16px;right:16px;z-index:500;';
                    document.body.appendChild(container);
                }

                const challengeToken = await new Promise((resolve) => {
                    let settled = false;
                    const finish = (val) => {
                        if (settled) return;
                        settled = true;
                        clearTimeout(timeout);
                        resolve(val);
                    };
                    const timeout = setTimeout(() => finish(null), 8000);
                    try {
                        ts.render(container, {
                            sitekey: CONFIG.TURNSTILE_SITE_KEY,
                            appearance: 'interaction-only',
                            callback: (t) => finish(t),
                            'error-callback': () => finish(null),
                            'timeout-callback': () => finish(null),
                        });
                    } catch {
                        finish(null);
                    }
                });

                if (!challengeToken) return null;
                const res = await fetch(`${CONFIG.AI_PROXY_URL}/api/auth/turnstile`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ token: challengeToken }),
                });
                if (!res.ok) return null;
                const data = await res.json();
                if (data?.token) {
                    this._turnstileSessionToken = data.token;
                    this._turnstileSessionExpMs = Date.now() + (Number(data.expiresIn) || 3600) * 1000;
                    return this._turnstileSessionToken;
                }
                return null;
            } catch {
                return null;
            } finally {
                this._turnstilePromise = null;
            }
        })();

        return this._turnstilePromise;
    },

    async _proxyHeaders(extra = {}) {
        const headers = { ...extra };
        let hasUserJwt = false;
        if (typeof window !== 'undefined' && window.SBAuth?.getAccessToken) {
            try {
                const token = await window.SBAuth.getAccessToken();
                if (token) {
                    headers['Authorization'] = `Bearer ${token}`;
                    hasUserJwt = true;
                }
            } catch {}
        }
        if (!hasUserJwt && this._turnstileSessionToken && Date.now() < this._turnstileSessionExpMs - 60_000) {
            headers['X-Loopa-Session'] = this._turnstileSessionToken;
        } else if (!hasUserJwt && CONFIG.TURNSTILE_SITE_KEY && !this._turnstilePromise && typeof window !== 'undefined') {
            // Warm up guest Turnstile session in background without blocking first search
            this._getGuestTurnstileSession().catch(() => {});
        }
        // Keep legacy X-Loopa-Client-Key for guest fallback & zero-downtime JWT/Turnstile rollout
        if (CONFIG.CLIENT_KEY) {
            headers['X-Loopa-Client-Key'] = CONFIG.CLIENT_KEY;
        }
        return headers;
    },

    async _tmdb(endpoint, params = {}) {
        const cacheKey = `tmdb:${endpoint}:${JSON.stringify(params)}`;
        const cached = this._cacheGet(cacheKey);
        if (cached) return cached;

        const url = new URL(`${CONFIG.TMDB_BASE}${endpoint}`);
        url.searchParams.set('language', 'en-US');
        url.searchParams.set('_cv', '2');
        Object.entries(params).forEach(([k, v]) => url.searchParams.set(k, v));
        const res = await fetch(url.toString(), {
            headers: await this._proxyHeaders()
        });
        if (!res.ok) throw new Error(`TMDB ${res.status} on ${endpoint}`);
        const data = await res.json();
        this._cacheSet(cacheKey, data);
        return data;
    },

    async _jikan(endpoint, params = {}) {
        const cacheKey = `jikan:${endpoint}:${JSON.stringify(params)}`;
        const cached = this._cacheGet(cacheKey);
        if (cached) return cached;

        const url = new URL(`${CONFIG.JIKAN_BASE}${endpoint}`);
        Object.entries(params).forEach(([k, v]) => url.searchParams.set(k, v));
        const res = await fetch(url.toString(), { signal: AbortSignal.timeout(2000) }); // Strict 2s timeout
        if (!res.ok) throw new Error(`Jikan ${res.status} on ${endpoint}`);
        const data = await res.json();
        this._cacheSet(cacheKey, data);
        return data;
    },

    async _kitsu(endpoint, params = {}) {
        const cacheKey = `kitsu:${endpoint}:${JSON.stringify(params)}`;
        const cached = this._cacheGet(cacheKey);
        if (cached) return cached;

        const controller = new AbortController();
        const timeoutId = setTimeout(() => controller.abort(), 4500);

        try {
            const url = new URL(`https://kitsu.io/api/edge${endpoint}`);
            Object.entries(params).forEach(([k, v]) => url.searchParams.set(k, v));
            const res = await fetch(url.toString(), {
                signal: controller.signal,
                headers: {
                    'Accept': 'application/vnd.api+json'
                }
            });
            clearTimeout(timeoutId);
            if (!res.ok) throw new Error(`Kitsu ${res.status}`);
            const data = await res.json();
            this._cacheSet(cacheKey, data);
            return data;
        } catch (e) {
            clearTimeout(timeoutId);
            throw e;
        }
    },

    async _anilist(query, variables = {}) {
        const cacheKey = `anilist:${this._hashKey(query.trim())}:${JSON.stringify(variables)}`;
        const cached = this._cacheGet(cacheKey);
        if (cached) return cached;

        const res = await fetch('https://graphql.anilist.co', {
            method: 'POST',
            signal: AbortSignal.timeout(3000),
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
            },
            body: JSON.stringify({ query, variables })
        });
        if (!res.ok) throw new Error(`AniList ${res.status}`);
        const json = await res.json();
        this._cacheSet(cacheKey, json.data);
        return json.data;
    },

    // ── Normalise ─────────────────────────────────────────────────────────────

    _normTMDB(item, forceType = null) {
        // Detect anime: TMDB genre_ids/genres include Animation (16) + Japanese origin/language
        const genreIds = item.genre_ids || (item.genres || []).map(g => g.id);
        const isAnimation = genreIds.includes(16);
        const isJapanese = (item.origin_country && item.origin_country.includes('JP')) || item.original_language === 'ja';
        const isTV = item.media_type === 'tv' || item.first_air_date || item.name;
        const isAnime = isAnimation && (isJapanese || forceType === 'anime') && isTV;

        const mediaType = forceType === 'movie' ? 'movie'
            : forceType === 'anime' ? 'anime'
                : isAnime ? 'anime'
                    : forceType === 'tv' ? 'tv'
                        : (item.media_type === 'movie' ? 'movie'
                            : item.media_type === 'tv' ? 'tv'
                                : item.first_air_date ? 'tv'
                                    : item.release_date ? 'movie'
                                        : item.name ? 'tv' : 'movie');

        return {
            id: item.id,
            provider: 'tmdb',
            mediaType,
            title: item.title || item.name || 'Unknown',
            posterUrl: item.poster_path ? `${CONFIG.TMDB_IMG_500}${item.poster_path}` : null,
            backdropUrl: item.backdrop_path ? `${CONFIG.TMDB_IMG_ORIG}${item.backdrop_path}` : null,
            year: (item.release_date || item.first_air_date || '').substring(0, 4),
            score: item.vote_average ? +item.vote_average.toFixed(1) : null,
            synopsis: item.overview || 'No synopsis available.',
            genres: (item.genres || []).map(g => g.name),
            totalEpisodes: item.number_of_episodes || 0,
            totalSeasons: item.number_of_seasons || 0,
            status: item.status || (mediaType === 'movie' ? 'Released' : 'Airing'),
            tagline: item.tagline || null,
            runtime: item.runtime ? `${item.runtime} min` : null,
        };
    },

    _normKitsu(item) {
        const attr = item.attributes || {};
        return {
            id: item.id,
            provider: 'kitsu',
            mediaType: 'anime',
            title: attr.canonicalTitle || attr.titles?.en || attr.titles?.en_jp || 'Unknown',
            posterUrl: attr.posterImage?.large || attr.posterImage?.original || attr.posterImage?.small || null,
            backdropUrl: attr.coverImage?.large || attr.coverImage?.original || null,
            year: attr.startDate ? attr.startDate.substring(0, 4) : '',
            score: attr.averageRating ? +(parseFloat(attr.averageRating) / 10).toFixed(1) : null,
            synopsis: attr.synopsis || 'No synopsis available.',
            genres: ['Anime'],
            totalEpisodes: attr.episodeCount || 0,
            totalSeasons: 1,
            status: attr.status === 'current' ? 'Airing' : attr.status === 'finished' ? 'Finished' : 'Unknown',
        };
    },

    _normJikan(anime) {
        return {
            id: anime.mal_id,
            provider: 'jikan',
            mediaType: 'anime',
            title: anime.title_english || anime.title || 'Unknown',
            posterUrl: anime.images?.jpg?.large_image_url || anime.images?.jpg?.image_url || null,
            backdropUrl: null,
            year: anime.year ? String(anime.year) : (anime.aired?.from || '').substring(0, 4),
            score: anime.score ? +anime.score.toFixed(1) : null,
            synopsis: anime.synopsis || 'No synopsis available.',
            genres: (anime.genres || []).map(g => g.name),
            totalEpisodes: anime.episodes || 0,
            totalSeasons: 1,
            status: anime.status || 'Unknown',
        };
    },

    _normAniList(anime) {
        const currentEps = anime.episodes || (anime.nextAiringEpisode ? anime.nextAiringEpisode.episode - 1 : 0);
        return {
            id: anime.id,
            provider: 'anilist',
            mediaType: 'anime',
            title: anime.title?.english || anime.title?.romaji || anime.title?.userPreferred || 'Unknown',
            posterUrl: anime.coverImage?.extraLarge || anime.coverImage?.large || null,
            backdropUrl: anime.bannerImage || null,
            year: anime.startDate?.year ? String(anime.startDate.year) : '',
            score: anime.meanScore ? +(anime.meanScore / 10).toFixed(1) : null,
            synopsis: (anime.description || 'No synopsis available.').replace(/<[^>]*>?/gm, ''),
            genres: anime.genres || [],
            totalEpisodes: currentEps,
            totalSeasons: 1,
            status: anime.status === 'RELEASING' ? 'Airing' : (anime.status || 'Finished'),
        };
    },

    // ── Dashboard / Discovery rows ────────────────────────────────────────────

    async fetchTrending() {
        const d = await this._tmdb('/trending/all/week');
        return (d.results || []).filter(i => i.poster_path || i.backdrop_path).slice(0, 20).map(i => this._normTMDB(i));
    },

    async fetchTop10Today() {
        const d = await this._tmdb('/trending/all/day');
        return (d.results || []).filter(i => i.poster_path || i.backdrop_path).slice(0, 10).map(i => this._normTMDB(i));
    },

    async fetchTrendingByRegion(region = 'IN') {
        const d = await this._tmdb('/movie/popular', { region });
        return (d.results || []).filter(i => i.poster_path).slice(0, 20).map(i => this._normTMDB(i, 'movie'));
    },

    async fetchPopularMovies() {
        const d = await this._tmdb('/movie/popular');
        return (d.results || []).filter(i => i.poster_path).slice(0, 20)
            .map(i => this._normTMDB(i, 'movie'));
    },

    async fetchTopRatedMovies() {
        const d = await this._tmdb('/movie/top_rated');
        return (d.results || []).filter(i => i.poster_path).slice(0, 20)
            .map(i => this._normTMDB(i, 'movie'));
    },

    async fetchUpcomingMovies() {
        const d = await this._tmdb('/movie/upcoming');
        return (d.results || []).filter(i => i.poster_path).slice(0, 20)
            .map(i => this._normTMDB(i, 'movie'));
    },

    async fetchPopularTV() {
        const d = await this._tmdb('/tv/popular');
        return (d.results || []).filter(i => i.poster_path).slice(0, 20)
            .map(i => this._normTMDB(i, 'tv'));
    },

    async fetchTopRatedTV() {
        const d = await this._tmdb('/tv/top_rated');
        return (d.results || []).filter(i => i.poster_path).slice(0, 20)
            .map(i => this._normTMDB(i, 'tv'));
    },

    async fetchAiringTodayTV() {
        const d = await this._tmdb('/tv/airing_today');
        return (d.results || []).filter(i => i.poster_path).slice(0, 20)
            .map(i => this._normTMDB(i, 'tv'));
    },

    async fetchTopAnime() {
        try {
            const gql = `
            query {
              Page(page: 1, perPage: 20) {
                media(type: ANIME, sort: SCORE_DESC, isAdult: false) {
                  id title { english romaji userPreferred } coverImage { extraLarge large } bannerImage startDate { year } meanScore description genres episodes status
                }
              }
            }
            `;
            const data = await this._anilist(gql);
            const list = data?.Page?.media || [];
            if (list.length > 0) return list.map(a => this._normAniList(a));
        } catch (e) {
            console.warn('[Top Anime] AniList failed:', e.message);
        }

        try {
            const d = await this._jikan('/top/anime', { limit: 20 });
            return (d.data || []).filter(a => a.images?.jpg?.large_image_url).slice(0, 20)
                .map(a => this._normJikan(a));
        } catch { return []; }
    },

    async fetchTrendingAnime() {
        try {
            const gql = `
            query {
              Page(page: 1, perPage: 20) {
                media(type: ANIME, sort: TRENDING_DESC, isAdult: false) {
                  id title { english romaji userPreferred } coverImage { extraLarge large } bannerImage startDate { year } meanScore description genres episodes status
                }
              }
            }
            `;
            const data = await this._anilist(gql);
            const list = data?.Page?.media || [];
            if (list.length > 0) return list.map(a => this._normAniList(a));
        } catch (e) {
            console.warn('[Trending Anime] AniList failed:', e.message);
        }

        try {
            const d = await this._jikan('/seasons/now', { limit: 20 });
            return (d.data || []).filter(a => a.images?.jpg?.large_image_url).slice(0, 20)
                .map(a => this._normJikan(a));
        } catch { return []; }
    },

    async fetchPopularAnime() {
        try {
            const gql = `
            query {
              Page(page: 1, perPage: 20) {
                media(type: ANIME, sort: POPULARITY_DESC, isAdult: false) {
                  id title { english romaji userPreferred } coverImage { extraLarge large } bannerImage startDate { year } meanScore description genres episodes status
                }
              }
            }
            `;
            const data = await this._anilist(gql);
            const list = data?.Page?.media || [];
            if (list.length > 0) return list.map(a => this._normAniList(a));
        } catch (e) {
            console.warn('[Popular Anime] AniList failed:', e.message);
        }

        try {
            const d = await this._jikan('/top/anime', { filter: 'bypopularity', limit: 20 });
            return (d.data || []).filter(a => a.images?.jpg?.large_image_url).slice(0, 20)
                .map(a => this._normJikan(a));
        } catch { return []; }
    },

    async fetchUpcomingAnime() {
        try {
            const gql = `
            query {
              Page(page: 1, perPage: 20) {
                media(type: ANIME, status: NOT_YET_RELEASED, sort: POPULARITY_DESC, isAdult: false) {
                  id title { english romaji userPreferred } coverImage { extraLarge large } bannerImage startDate { year } meanScore description genres episodes status
                }
              }
            }
            `;
            const data = await this._anilist(gql);
            const list = data?.Page?.media || [];
            if (list.length > 0) return list.map(a => this._normAniList(a));
        } catch (e) {
            console.warn('[Upcoming Anime] AniList failed:', e.message);
        }

        try {
            const d = await this._jikan('/seasons/upcoming', { limit: 20 });
            return (d.data || []).filter(a => a.images?.jpg?.large_image_url).slice(0, 20)
                .map(a => this._normJikan(a));
        } catch { return []; }
    },

    // ── Search ────────────────────────────────────────────────────────────────

    async searchMovies(query) {
        const d = await this._tmdb('/search/movie', { query });
        return (d.results || []).filter(i => i.poster_path).slice(0, 12)
            .map(i => this._normTMDB(i, 'movie'));
    },

    async searchTV(query) {
        const d = await this._tmdb('/search/tv', { query });
        return (d.results || []).filter(i => i.poster_path).slice(0, 12)
            .map(i => this._normTMDB(i, 'tv'));
    },

    async searchAnime(query) {
        let anySucceeded = false;

        // 1. Kitsu API (Fastest, rate-limit free, exact episode counts)
        try {
            const d = await this._kitsu('/anime', { 'filter[text]': query, 'page[limit]': 12 });
            anySucceeded = true;
            const list = (d.data || []).map(a => this._normKitsu(a));
            if (list.length > 0) return list;
        } catch (e) {
            console.warn('[Anime Search] Kitsu failed:', e.message);
        }

        // 2. AniList GraphQL
        try {
            const gql = `
            query ($search: String) {
              Page(page: 1, perPage: 12) {
                media(search: $search, type: ANIME, isAdult: false) {
                  id
                  title { english romaji userPreferred }
                  coverImage { extraLarge large }
                  bannerImage
                  startDate { year }
                  meanScore
                  description
                  genres
                  episodes
                  status
                }
              }
            }
            `;
            const data = await this._anilist(gql, { search: query });
            anySucceeded = true;
            const list = data?.Page?.media || [];
            if (list.length > 0) {
                return list.map(a => this._normAniList(a));
            }
        } catch (e) {
            console.warn('[Anime Search] AniList failed:', e.message);
        }

        // 3. Jikan fallback (with 2s timeout)
        try {
            const d = await this._jikan('/anime', { q: query, limit: 12, sfw: true });
            anySucceeded = true;
            const results = (d.data || []).filter(a => a.images?.jpg?.large_image_url).slice(0, 12)
                .map(a => this._normJikan(a));
            if (results.length > 0) return results;
        } catch (e) {
            console.warn('[Anime Search] Jikan failed:', e.message);
        }

        // 4. TMDB fallback (Japanese Animation only)
        try {
            const d = await this._tmdb('/search/tv', { query });
            anySucceeded = true;
            return (d.results || [])
                .filter(i => i.poster_path && (
                    (i.genre_ids && i.genre_ids.includes(16)) ||
                    (i.origin_country && i.origin_country.includes('JP')) ||
                    i.original_language === 'ja'
                ))
                .slice(0, 12)
                .map(i => this._normTMDB(i, 'anime'));
        } catch (e) {
            console.warn('[Anime Search] TMDB fallback failed:', e.message);
            if (!anySucceeded) {
                throw e;
            }
            return [];
        }
    },

    upgradePoster(url) {
        if (!url || typeof url !== 'string') return null;
        return url.replace('/t/p/w154/', '/t/p/w342/').replace('/t/p/w92/', '/t/p/w342/');
    },

    proxyPosterFallback(url) {
        if (!url || typeof url !== 'string') return null;
        if (url.includes('image.tmdb.org/t/p/') && CONFIG.TMDB_IMG_PROXY_BASE) {
            const path = url.substring(url.indexOf('/t/p/') + 5);
            return `${CONFIG.TMDB_IMG_PROXY_BASE}${path}`;
        }
        return null;
    },

    async searchFast(query, signal = null) {
        if (!query || !query.trim()) return [];
        try {
            const url = new URL(CONFIG.SEARCH_FAST_URL || `${CONFIG.AI_PROXY_URL}/api/search/fast`);
            url.searchParams.set('q', query.trim());
            url.searchParams.set('_cv', '2');
            const res = await fetch(url.toString(), {
                signal,
                headers: await this._proxyHeaders(),
            });
            if (res.ok) {
                const data = await res.json();
                if (Array.isArray(data)) {
                    return data.map((item) => ({
                        ...item,
                        posterUrl: this.upgradePoster(item.posterUrl),
                    }));
                }
            }
        } catch (e) {
            if (e.name === 'AbortError') throw e;
            console.warn('[searchFast] Edge search failed, falling back to searchAll:', e.message);
        }
        return this.searchAll(query);
    },

    async searchSemantic(query, signal = null) {
        if (!query || !query.trim()) return [];
        const cleanQ = query.trim();

        // Reject obvious gibberish / random keysmash queries so UI shows empty state
        const tokens = cleanQ.toLowerCase().split(/\s+/).filter(Boolean);
        const looksGibberish = tokens.length > 0 && tokens.every((tok) => {
            const alpha = tok.replace(/[^a-z]/g, '');
            if (!alpha) return tok.length >= 4;
            const hasRepeated = /(.)\1{3,}/.test(alpha);
            const noVowels = alpha.length >= 5 && !/[aeiouy]/.test(alpha);
            return hasRepeated || noVowels;
        });
        if (looksGibberish) return [];

        let anySucceeded = false;
        let lastError = null;

        // 1. Dedicated /api/search/semantic endpoint
        try {
            const url = new URL(`${CONFIG.AI_PROXY_URL || 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev'}/api/search/semantic`);
            url.searchParams.set('q', cleanQ);
            url.searchParams.set('_cv', '2');
            const res = await fetch(url.toString(), {
                signal,
                headers: await this._proxyHeaders(),
            });
            if (res.ok) {
                anySucceeded = true;
                const data = await res.json();
                if (Array.isArray(data) && data.length > 0) {
                    return data.map((item) => ({
                        ...item,
                        posterUrl: this.upgradePoster(item.posterUrl),
                        isAiMatch: true,
                    }));
                }
            } else {
                lastError = new Error(`Semantic search returned HTTP ${res.status}`);
            }
        } catch (e) {
            if (e.name === 'AbortError') throw e;
            lastError = e;
            console.warn('[searchSemantic] Direct semantic endpoint failed:', e.message);
        }

        // 2. Fallback to /api/recommendations proxy prompt
        try {
            const prompt = `You are Loopa's AI Semantic Search Engine — an expert film, television, and anime curator. The user is searching with query: "${cleanQ}". CRITICAL GUIDELINES: (1) If query specifies multiple concepts (e.g. "robots and cars", "space western"), prioritize acclaimed titles embodying BOTH/ALL concepts. (2) Prioritize acclaimed, famous, highly rated works. (3) Media type alignment (movies/tv/anime). (4) Canonical English release titles. Return 6 specific recommendations. Respond STRICTLY with JSON array: [{"title": "Exact Title", "mediaType": "movie/tv/anime", "genre": "Genre", "releaseYear": "YYYY", "imageUrl": "", "reason": "1 concise sentence explaining match"}]`;
            const recUrl = CONFIG.RECOMMENDATIONS_URL || `${CONFIG.AI_PROXY_URL}/api/recommendations`;
            const res = await fetch(recUrl, {
                method: 'POST',
                signal,
                headers: await this._proxyHeaders({ 'Content-Type': 'application/json' }),
                body: JSON.stringify({ prompt })
            });
            if (res.ok) {
                anySucceeded = true;
                let text = await res.text();
                text = text.replace(/```json?/g, '').replace(/```/g, '').trim();
                let parsed = [];
                try {
                    const obj = JSON.parse(text);
                    parsed = Array.isArray(obj) ? obj : (obj.recommendations || []);
                } catch { }

                if (parsed.length > 0) {
                    const enriched = await Promise.all(
                        parsed.map(async (item) => {
                            try {
                                const title = item.title;
                                const isAnime = (item.mediaType || '').toLowerCase().includes('anime') || cleanQ.toLowerCase().includes('anime');
                                if (isAnime) {
                                    const aniRes = await this.searchAnime(title).catch(() => []);
                                    if (aniRes[0]) {
                                        return { ...aniRes[0], isAiMatch: true, aiReason: item.reason || item.reasoning || `Matches "${cleanQ}"` };
                                    }
                                }
                                const fast = await this.searchFast(title, signal).catch(() => []);
                                if (fast[0]) {
                                    return { ...fast[0], isAiMatch: true, aiReason: item.reason || item.reasoning || `Matches "${cleanQ}"` };
                                }
                            } catch { }
                            return null;
                        })
                    );
                    const valid = enriched.filter(Boolean);
                    if (valid.length > 0) return valid;
                }
            } else {
                lastError = new Error(`AI recommendation fallback returned HTTP ${res.status}`);
            }
        } catch (err) {
            if (err.name === 'AbortError') throw err;
            lastError = err;
            console.warn('[searchSemantic] AI fallback failed:', err.message);
        }

        if (!anySucceeded && lastError) {
            throw new Error('Unable to reach AI Vibe search services. Check your connection.');
        }

        return [];
    },

    async searchAll(query) {
        const results = await Promise.allSettled([
            this.searchMovies(query),
            this.searchTV(query),
            this.searchAnime(query),
        ]);
        const rejectedCount = results.filter((r) => r.status === 'rejected').length;
        if (rejectedCount === results.length) {
            throw new Error('Unable to reach search services. Check your connection.');
        }
        return [
            ...(results[0].status === 'fulfilled' ? results[0].value : []),
            ...(results[1].status === 'fulfilled' ? results[1].value : []),
            ...(results[2].status === 'fulfilled' ? results[2].value : []),
        ];
    },

    // ── Where to Watch (TMDB Watch Providers + Safe Fallback) ─────────────────

    detectWatchRegion() {
        try {
            const lang = (typeof navigator !== 'undefined' && (navigator.languages?.[0] || navigator.language)) || '';
            if (lang && typeof Intl !== 'undefined' && typeof Intl.Locale === 'function') {
                const region = new Intl.Locale(lang).region;
                if (region && /^[A-Z]{2}$/i.test(region)) return region.toUpperCase();
            }
            const m = String(lang).match(/[-_]([A-Z]{2})\b/i);
            if (m) return m[1].toUpperCase();
        } catch {}
        return 'US';
    },

    buildFallbackWatchProviders(title, mediaType = 'movie', region = null) {
        const reg = (region || this.detectWatchRegion() || 'US').toUpperCase();
        const q = encodeURIComponent(String(title || '').trim() || 'watch');
        const isAnime = String(mediaType || '').toLowerCase() === 'anime';

        const netflix = {
            providerId: 8,
            name: 'Netflix',
            logoUrl: null,
            webUrl: `https://www.netflix.com/search?q=${q}`,
            androidPackage: 'com.netflix.mediaclient',
            isFallback: true,
        };
        const prime = {
            providerId: 119,
            name: 'Prime Video',
            logoUrl: null,
            webUrl: reg === 'IN'
                ? `https://www.primevideo.com/search/ref=atv_nb_sr?phrase=${q}`
                : `https://www.amazon.com/s?k=${q}&i=instant-video`,
            androidPackage: 'com.amazon.avod.thirdpartyclient',
            isFallback: true,
        };
        const jioHotstar = {
            providerId: 2336,
            name: 'JioHotstar',
            logoUrl: null,
            webUrl: `https://www.hotstar.com/in/explore?search_query=${q}`,
            androidPackage: 'in.startv.hotstar',
            isFallback: true,
        };
        const disneyPlus = {
            providerId: 337,
            name: 'Disney+',
            logoUrl: null,
            webUrl: `https://www.disneyplus.com/search?q=${q}`,
            androidPackage: 'com.disney.disneyplus',
            isFallback: true,
        };
        const crunchyroll = {
            providerId: 283,
            name: 'Crunchyroll',
            logoUrl: null,
            webUrl: `https://www.crunchyroll.com/search?q=${q}`,
            androidPackage: 'com.crunchyroll.crunchyroid',
            isFallback: true,
        };

        const regionalList = reg === 'IN'
            ? (isAnime ? [crunchyroll, netflix, prime, jioHotstar] : [netflix, prime, jioHotstar, crunchyroll])
            : (isAnime ? [crunchyroll, netflix, prime, disneyPlus] : [netflix, prime, disneyPlus, crunchyroll]);

        return {
            provider: 'fallback',
            region: reg,
            link: '',
            flatrate: regionalList,
            rent: [],
            buy: [],
            free: [],
            isFallback: true,
        };
    },

    async fetchWatchProviders(mediaType, tmdbId, region = null, title = '', provider = null) {
        const reg = (region || this.detectWatchRegion() || 'US').toUpperCase();
        const rawType = String(mediaType || 'movie').toLowerCase();
        const tmdbType = rawType === 'movie' ? 'movie' : 'tv';
        const numId = Number(tmdbId);

        // If item comes strictly from AniList/Jikan/Kitsu without a TMDB ID, provide safe regional search links
        if (!numId || !Number.isFinite(numId) || (provider && provider !== 'tmdb' && rawType === 'anime')) {
            return this.buildFallbackWatchProviders(title, rawType, reg);
        }

        const cacheKey = `providers:${tmdbType}:${numId}:${reg}`;
        const cached = this._cacheGet(cacheKey);
        if (cached) return cached;

        try {
            const base = CONFIG.MEDIA_PROVIDERS_URL || `${CONFIG.AI_PROXY_URL}/api/media/providers`;
            const url = new URL(base);
            url.searchParams.set('type', tmdbType);
            url.searchParams.set('id', String(numId));
            url.searchParams.set('region', reg);
            if (title) url.searchParams.set('title', String(title).trim());
            const res = await fetch(url.toString(), {
                headers: await this._proxyHeaders(),
                signal: typeof AbortSignal !== 'undefined' && AbortSignal.timeout ? AbortSignal.timeout(4000) : undefined,
            });
            if (res.ok) {
                const data = await res.json();
                const normalizeList = (arr) => (Array.isArray(arr) ? arr : [])
                    .filter((p) => p && p.name && (p.webUrl || p.url || data.link))
                    .map((p) => ({
                        providerId: p.providerId ?? p.provider_id ?? null,
                        name: String(p.name),
                        logoUrl: p.logoUrl || p.logo_url || null,
                        webUrl: String(p.webUrl || p.url || data.link || ''),
                        androidPackage: p.androidPackage || p.android_package || null,
                        isFallback: false,
                    }));
                const normalized = {
                    provider: data.provider || 'tmdb',
                    mediaType: data.mediaType || tmdbType,
                    tmdbId: data.tmdbId ?? numId,
                    region: String(data.region || reg).toUpperCase(),
                    requestedRegion: String(data.requestedRegion || reg).toUpperCase(),
                    fallbackUsed: Boolean(data.fallbackUsed),
                    link: String(data.link || ''),
                    flatrate: normalizeList(data.flatrate),
                    free: normalizeList(data.free),
                    rent: normalizeList(data.rent),
                    buy: normalizeList(data.buy),
                    isFallback: false,
                };
                const totalCount = normalized.flatrate.length + normalized.free.length + normalized.rent.length + normalized.buy.length;
                if (totalCount > 0) {
                    this._cacheSet(cacheKey, normalized);
                    return normalized;
                }
            }
        } catch (e) {
            console.warn('[fetchWatchProviders] Worker unavailable, using regional fallback links:', e?.message || e);
        }

        const fallback = this.buildFallbackWatchProviders(title, rawType, reg);
        this._cacheSet(cacheKey, fallback);
        return fallback;
    },

    // ── Details ───────────────────────────────────────────────────────────────

    async fetchMovieDetails(id) {
        const d = await this._tmdb(`/movie/${id}`);
        return this._normTMDB(d, 'movie');
    },

    async fetchTVDetails(id) {
        const d = await this._tmdb(`/tv/${id}`);
        return this._normTMDB(d, 'tv');
    },

    async fetchTVSeasonDetails(id, seasonNumber) {
        return await this._tmdb(`/tv/${id}/season/${seasonNumber}`);
    },

    async fetchAnimeDetails(id) {
        try {
            const gql = `
            query ($id: Int) {
              Media(id: $id, type: ANIME) {
                id title { english romaji userPreferred } coverImage { extraLarge large } bannerImage startDate { year } meanScore description genres episodes nextAiringEpisode { episode } status
              }
            }
            `;
            const data = await this._anilist(gql, { id: parseInt(id) });
            if (data?.Media) {
                const norm = this._normAniList(data.Media);
                if (norm.totalEpisodes > 0) return norm;
                // If episodes is still 0 (e.g., One Piece ongoing), search TMDB TV details for exact episode count
                try {
                    const tmdbSearch = await this._tmdb('/search/tv', { query: norm.title });
                    if (tmdbSearch.results && tmdbSearch.results[0]) {
                        const tvDetails = await this.fetchTVDetails(tmdbSearch.results[0].id);
                        if (tvDetails && tvDetails.totalEpisodes > 0) {
                            norm.totalEpisodes = tvDetails.totalEpisodes;
                            norm.totalSeasons = tvDetails.totalSeasons || 1;
                        }
                    }
                } catch { }
                return norm;
            }
        } catch { }

        try {
            const d = await this._jikan(`/anime/${id}/full`);
            return this._normJikan(d.data || {});
        } catch { }

        return null;
    },

    async fetchDetails(id, mediaType, provider = null) {
        // 1. Try unified Edge API lazy detail hydration endpoint
        try {
            const url = new URL(CONFIG.MEDIA_DETAILS_URL || `${CONFIG.AI_PROXY_URL}/api/media/details`);
            url.searchParams.set('id', id);
            url.searchParams.set('_cv', '2');
            if (mediaType) url.searchParams.set('type', mediaType);
            if (provider) url.searchParams.set('provider', provider);

            const res = await fetch(url.toString(), {
                headers: await this._proxyHeaders(),
            });
            if (res.ok) {
                const data = await res.json();
                if (data && data.id) return data;
            }
        } catch (e) {
            console.warn('[fetchDetails] Edge details failed, falling back:', e.message);
        }

        // 2. Direct provider fallback
        try {
            if (provider === 'tmdb') {
                if (mediaType === 'movie') return await this.fetchMovieDetails(id);
                return await this.fetchTVDetails(id);
            }
            if (provider === 'anilist' || provider === 'jikan') {
                return await this.fetchAnimeDetails(id);
            }
            if (mediaType === 'movie') return await this.fetchMovieDetails(id);
            if (mediaType === 'anime') {
                const ani = await this.fetchAnimeDetails(id);
                if (ani) return ani;
                return await this.fetchTVDetails(id);
            }
            if (mediaType === 'tv') return await this.fetchTVDetails(id);
        } catch (e) {
            console.warn('fetchDetails fallback failed:', e.message);
        }
        return null;
    },

    async fetchCredits(id, mediaType) {
        try {
            const isTv = mediaType === 'tv' || mediaType === 'anime';
            const endpoint = isTv ? `/tv/${id}/credits` : `/movie/${id}/credits`;
            const data = await this._tmdb(endpoint);
            if (data && Array.isArray(data.cast)) {
                return data.cast.slice(0, 10).map(c => ({
                    id: c.id,
                    name: c.name,
                    character: c.character,
                    profileUrl: c.profile_path ? `https://image.tmdb.org/t/p/w185${c.profile_path}` : null
                }));
            }
        } catch (e) {
            console.warn('[fetchCredits] failed:', e.message);
        }
        return [];
    },

    async fetchSeasonEpisodes(id, mediaType, provider = null, seasonNumber = 1, fallbackEpisodeCount = 0) {
        const numId = Number(id);
        if (!numId || mediaType === 'movie') return [];

        const cacheKey = `season:${provider || mediaType}:${numId}:s${seasonNumber}`;
        const cached = this._cacheGet(cacheKey);
        if (cached) return cached;

        // 1. TMDB TV / Anime season details
        if (provider === 'tmdb' || (mediaType === 'tv' && !provider)) {
            try {
                const data = await this.fetchTVSeasonDetails(numId, seasonNumber);
                if (data && Array.isArray(data.episodes) && data.episodes.length > 0) {
                    const eps = data.episodes.map((ep) => ({
                        number: ep.episode_number,
                        title: ep.name || `Episode ${ep.episode_number}`,
                        runtime: ep.runtime || 42,
                        synopsis: ep.overview || `Season ${seasonNumber}, Episode ${ep.episode_number}.`,
                        airDate: ep.air_date || null,
                    }));
                    this._cacheSet(cacheKey, eps);
                    return eps;
                }
            } catch (e) {
                console.warn('[fetchSeasonEpisodes] TMDB season fetch failed:', e.message);
            }
        }

        // 2. Jikan Anime episode titles
        if (provider === 'jikan' && seasonNumber === 1) {
            try {
                const data = await this._jikan(`/anime/${numId}/episodes`, { page: 1 });
                if (Array.isArray(data?.data) && data.data.length > 0) {
                    const eps = data.data.slice(0, 50).map((ep) => ({
                        number: ep.mal_id,
                        title: ep.title || ep.title_romanji || `Episode ${ep.mal_id}`,
                        runtime: 24,
                        synopsis: ep.aired ? `Aired ${String(ep.aired).slice(0, 10)}` : `Episode ${ep.mal_id}`,
                    }));
                    this._cacheSet(cacheKey, eps);
                    return eps;
                }
            } catch {}
        }

        // 3. AniList fallback: try matching Jikan by title? No, return clean numbered episodes if count known
        const count = Math.max(0, Math.min(Number(fallbackEpisodeCount) || 0, 50));
        if (count > 0) {
            return Array.from({ length: count }, (_, idx) => ({
                number: idx + 1,
                title: `Episode ${idx + 1}`,
                runtime: mediaType === 'anime' ? 24 : 45,
                synopsis: `Season ${seasonNumber} · Episode ${idx + 1}`,
            }));
        }
        return [];
    },

    // ── Gemini AI Recommendations ─────────────────────────────────────────────

    async getPersonalizedRecommendations({ history = [], likedTitles = [], dislikedTitles = [] } = {}) {
        const targetUrl = CONFIG.RECOMMENDATIONS_URL || `${CONFIG.AI_PROXY_URL}/api/recommendations`;
        const payload = {
            history: history.slice(0, 40).map((i) => ({
                title: i.title,
                mediaType: i.mediaType || i.media_type || 'movie',
                score: i.userRating || i.communityScore || i.score || null,
            })),
            likedTitles: Array.isArray(likedTitles) ? likedTitles.slice(0, 25) : [],
            dislikedTitles: Array.isArray(dislikedTitles) ? dislikedTitles.slice(0, 25) : [],
        };

        const res = await fetch(targetUrl, {
            method: 'POST',
            headers: await this._proxyHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload),
        });
        if (!res.ok) throw new Error(`Recommendations Proxy Error: ${res.status}`);

        let text = await res.text();
        text = text.replace(/```json?/g, '').replace(/```/g, '').trim();
        const parsed = JSON.parse(text);
        const rawRecs = Array.isArray(parsed)
            ? parsed
            : (parsed.recommendations || parsed.titles || Object.values(parsed)[0] || []);

        const dislikedSet = new Set((dislikedTitles || []).map((t) => String(t).toLowerCase()));
        const filtered = rawRecs.filter((r) => r && r.title && !dislikedSet.has(String(r.title).toLowerCase()));

        // Enrich each AI recommendation with live TMDB/AniList poster, id, score, and metadata
        const enriched = await Promise.all(
            filtered.slice(0, 6).map(async (rec) => {
                const desiredType = (rec.mediaType || 'movie').toLowerCase();
                let match = null;
                try {
                    const fastHits = await this.searchFast(rec.title);
                    if (Array.isArray(fastHits) && fastHits.length > 0) {
                        match = fastHits.find((h) => h.mediaType === desiredType) || fastHits[0];
                    }
                } catch {}

                if (match) {
                    return {
                        ...match,
                        posterUrl: this.upgradePoster(match.posterUrl),
                        year: match.year || String(rec.releaseYear || ''),
                        aiReason: rec.reasoning || rec.reason || '',
                        genre: rec.genre || '',
                        isAiMatch: true,
                    };
                }

                return {
                    id: Math.abs(String(rec.title).split('').reduce((a, b) => ((a << 5) - a + b.charCodeAt(0)) | 0, 0)),
                    provider: 'ai',
                    mediaType: desiredType.includes('anime') ? 'anime' : desiredType.includes('tv') ? 'tv' : 'movie',
                    title: rec.title,
                    posterUrl: null,
                    year: String(rec.releaseYear || ''),
                    score: null,
                    aiReason: rec.reasoning || rec.reason || '',
                    genre: rec.genre || '',
                    isAiMatch: true,
                };
            })
        );

        return enriched.filter(Boolean);
    },

    async getAIRecommendations(watchedItems, likedItems = [], dislikedItems = [], chatHistory = []) {
        const context = watchedItems
            .slice(0, 50)
            .map(i => `${i.title} (${i.media_type}, score: ${i.user_rating || i.score || '?'}/10)`)
            .join(', ');

        let prompt = `You are a conversational media recommendation engine. The user has watched: ${context}.\n`;
        if (likedItems.length > 0) {
            prompt += `The user specifically LIKED these recommended targets:\n${likedItems.map(t => `- ${t}`).join('\n')}\n`;
        }
        if (dislikedItems.length > 0) {
            prompt += `The user DISLIKED or was NOT interested in these targets (DO NOT recommend them):\n${dislikedItems.map(t => `- ${t}`).join('\n')}\n`;
        }

        prompt += `\nHere is the recent conversation history between you and the user:\n`;
        chatHistory.forEach(msg => {
            prompt += `${msg.role === 'user' ? 'User' : 'Assistant'}: ${msg.content}\n`;
        });

        // Step 3.3 — Unified schema matching Android AiRecommendationResult.kt
        prompt += `\nBased on the conversation above (especially the User's last message), provide exactly 4 recommendations they have NOT watched yet. Return ONLY a raw JSON array (no markdown, no code blocks). Each element:
{"title":"<title>","mediaType":"movie"|"tv"|"anime","genre":"<primary genre>","releaseYear":"<YYYY>","reasoning":"<max 15 words>"}`;

        try {
            console.log('Attempting AI recommendation via Cloudflare Proxy...');
            const targetUrl = CONFIG.RECOMMENDATIONS_URL || CONFIG.AI_PROXY_URL;
            const res = await fetch(targetUrl, {
                method: 'POST',
                headers: await this._proxyHeaders({ 'Content-Type': 'application/json' }),
                body: JSON.stringify({ prompt }),
            });

            if (!res.ok) throw new Error(`Proxy Error: ${res.status}`);

            let text = await res.text();
            text = text.replace(/```json?/g, '').replace(/```/g, '').trim();

            try {
                const parsed = JSON.parse(text);
                return Array.isArray(parsed) ? parsed : (parsed.recommendations || parsed.titles || Object.values(parsed)[0] || []);
            } catch (e) {
                console.error('Failed to parse proxy response:', text);
                throw e;
            }
        } catch (error) {
            console.error('AI Proxy failed:', error.message);
            throw new Error('AI Recommendations are currently unavailable. Please try again later.');
        }
    },

    // ── Phase 3C & W4: Similar Content (Movies, TV & Anime) ───────────────────
    async fetchSimilar(id, mediaType) {
        if (!id) return [];

        if (mediaType === 'anime') {
            // 1. Try AniList GraphQL recommendations using AniList ID
            try {
                const gql = `
                query ($id: Int) {
                  Media (id: $id, type: ANIME) {
                    recommendations (perPage: 8) {
                      nodes {
                        mediaRecommendation {
                          id
                          title { english romaji userPreferred }
                          coverImage { extraLarge large }
                          bannerImage
                          startDate { year }
                          meanScore
                          description
                          genres
                          episodes
                          status
                        }
                      }
                    }
                  }
                }
                `;
                const data = await this._anilist(gql, { id: parseInt(id) });
                const recs = data?.Media?.recommendations?.nodes || [];
                const list = recs.map(n => n.mediaRecommendation).filter(Boolean);
                if (list.length > 0) return list.map(a => this._normAniList(a));
            } catch (e) {
                console.warn('[Anime Recommendations] AniList failed:', e.message);
            }

            // 2. Kitsu / TMDB fallback
            try {
                const d = await this._kitsu('/trending/anime', { 'page[limit]': 8 });
                return (d.data || []).map(a => this._normKitsu(a));
            } catch {
                return [];
            }
        }

        const tmdbType = mediaType === 'tv' ? 'tv' : 'movie';
        try {
            const data = await this._tmdb(`/${tmdbType}/${id}/similar`);
            return (data.results || []).slice(0, 8).map(r => this._normTMDB(r, tmdbType));
        } catch {
            return [];
        }
    },
};

if (typeof window !== 'undefined') {
    window.API = API;
}
