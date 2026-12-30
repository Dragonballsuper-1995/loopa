import { getCorsHeaders } from '../utils/cors.js';
import { getCachedResponse, setCachedResponse } from '../utils/cache.js';
import { getTmdbWatchProviders } from '../services/tmdb.js';

const TMDB_LOGO_BASE = 'https://image.tmdb.org/t/p/w154';
const DEFAULT_REGION = 'IN';
const FALLBACK_REGION = 'US';
const PROVIDERS_CACHE_TTL_SEC = 21600; // 6 hours

// Ordered rules: check Hotstar/JioHotstar before Disney Plus so "Disney Plus Hotstar" maps to Hotstar.
const KNOWN_PROVIDER_RULES = [
  {
    key: 'netflix',
    ids: new Set([8, 1796]),
    match: (n) => n.includes('netflix'),
    androidPackage: 'com.netflix.mediaclient',
    homeUrl: 'https://www.netflix.com/',
    searchUrl: (q) => `https://www.netflix.com/search?q=${encodeURIComponent(q)}`,
  },
  {
    key: 'prime',
    ids: new Set([9, 10, 119]),
    match: (n) => n.includes('amazon prime') || n.includes('prime video') || n === 'amazon video',
    androidPackage: 'com.amazon.avod.thirdpartyclient',
    homeUrl: 'https://www.primevideo.com/',
    searchUrl: (q) => `https://www.primevideo.com/search/ref=atv_nb_sr?phrase=${encodeURIComponent(q)}`,
  },
  {
    key: 'hotstar',
    ids: new Set([122, 2336]),
    match: (n) => n.includes('hotstar') || n.includes('jiohotstar'),
    androidPackage: 'in.startv.hotstar',
    homeUrl: 'https://www.hotstar.com/',
    searchUrl: (q) => `https://www.hotstar.com/in/explore?search_query=${encodeURIComponent(q)}`,
  },
  {
    key: 'disney',
    ids: new Set([337]),
    match: (n) => n.includes('disney plus') || n.includes('disney+'),
    androidPackage: 'com.disney.disneyplus',
    homeUrl: 'https://www.disneyplus.com/',
    searchUrl: () => 'https://www.disneyplus.com/',
  },
  {
    key: 'crunchyroll',
    ids: new Set([283]),
    match: (n) => n.includes('crunchyroll'),
    androidPackage: 'com.crunchyroll.crunchyroid',
    homeUrl: 'https://www.crunchyroll.com/',
    searchUrl: (q) => `https://www.crunchyroll.com/search?q=${encodeURIComponent(q)}`,
  },
  {
    key: 'appletv',
    ids: new Set([2, 350]),
    match: (n) => n.includes('apple tv'),
    androidPackage: 'com.apple.atve.androidtv.appletv',
    homeUrl: 'https://tv.apple.com/',
    searchUrl: (q) => `https://tv.apple.com/search?term=${encodeURIComponent(q)}`,
  },
  {
    key: 'max',
    ids: new Set([384, 1899]),
    match: (n) => n === 'max' || n.includes('hbo max') || n.includes('max amazon'),
    androidPackage: 'com.wbd.stream',
    homeUrl: 'https://play.max.com/',
    searchUrl: () => 'https://play.max.com/',
  },
  {
    key: 'hulu',
    ids: new Set([15]),
    match: (n) => n.includes('hulu'),
    androidPackage: 'com.hulu.plus',
    homeUrl: 'https://www.hulu.com/',
    searchUrl: () => 'https://www.hulu.com/',
  },
  {
    key: 'youtube',
    ids: new Set([188, 192, 235]),
    match: (n) => n.includes('youtube'),
    androidPackage: 'com.google.android.youtube',
    homeUrl: 'https://www.youtube.com/',
    searchUrl: (q) => `https://www.youtube.com/results?search_query=${encodeURIComponent(q)}`,
  },
  {
    key: 'sonyliv',
    ids: new Set([237]),
    match: (n) => n.includes('sonyliv') || n.includes('sony liv'),
    androidPackage: 'com.sonyliv',
    homeUrl: 'https://www.sonyliv.com/',
    searchUrl: (q) => `https://www.sonyliv.com/search?query=${encodeURIComponent(q)}`,
  },
  {
    key: 'zee5',
    ids: new Set([232]),
    match: (n) => n.includes('zee5'),
    androidPackage: 'com.graymatrix.did',
    homeUrl: 'https://www.zee5.com/',
    searchUrl: (q) => `https://www.zee5.com/search?q=${encodeURIComponent(q)}`,
  },
];

export function parseRegions(rawRegion) {
  if (!rawRegion || typeof rawRegion !== 'string') {
    return [DEFAULT_REGION];
  }
  const parsed = rawRegion
    .split(',')
    .map((r) => r.trim().toUpperCase())
    .filter((r) => /^[A-Z]{2}$/.test(r));
  return parsed.length > 0 ? Array.from(new Set(parsed)) : [DEFAULT_REGION];
}

export function resolveProviderMetadata(rawProvider, title = '', fallbackLink = null) {
  const providerId = Number(rawProvider?.provider_id);
  const name = String(rawProvider?.provider_name || '').trim();
  const normalizedName = name.toLowerCase();
  const logoPath = rawProvider?.logo_path;
  const logoUrl = logoPath ? `${TMDB_LOGO_BASE}${logoPath}` : null;
  const cleanTitle = typeof title === 'string' ? title.trim() : '';

  const rule =
    KNOWN_PROVIDER_RULES.find((r) => r.match(normalizedName)) ||
    KNOWN_PROVIDER_RULES.find((r) => Number.isFinite(providerId) && r.ids.has(providerId)) ||
    null;

  const webUrl = rule
    ? cleanTitle
      ? rule.searchUrl(cleanTitle)
      : rule.homeUrl
    : fallbackLink || null;

  return {
    providerId: Number.isFinite(providerId) ? providerId : null,
    name,
    logoUrl,
    webUrl,
    androidPackage: rule ? rule.androidPackage : null,
  };
}

function hasAnyProviderEntries(entry) {
  if (!entry || typeof entry !== 'object') return false;
  return (
    (Array.isArray(entry.flatrate) && entry.flatrate.length > 0) ||
    (Array.isArray(entry.rent) && entry.rent.length > 0) ||
    (Array.isArray(entry.buy) && entry.buy.length > 0) ||
    (Array.isArray(entry.free) && entry.free.length > 0) ||
    (Array.isArray(entry.ads) && entry.ads.length > 0)
  );
}

function normalizeProviderList(list, title, fallbackLink) {
  if (!Array.isArray(list) || list.length === 0) return [];
  const seen = new Set();
  const sorted = [...list].sort((a, b) => {
    const pa = Number.isFinite(Number(a?.display_priority)) ? Number(a.display_priority) : 9999;
    const pb = Number.isFinite(Number(b?.display_priority)) ? Number(b.display_priority) : 9999;
    return pa - pb;
  });

  const out = [];
  for (const item of sorted) {
    const mapped = resolveProviderMetadata(item, title, fallbackLink);
    if (!mapped.name) continue;
    const dedupeKey = mapped.providerId !== null ? `id:${mapped.providerId}` : `name:${mapped.name.toLowerCase()}`;
    if (seen.has(dedupeKey)) continue;
    seen.add(dedupeKey);
    out.push(mapped);
  }
  return out;
}

export function normalizeWatchProviders(rawResults, options = {}) {
  const {
    mediaType = 'movie',
    tmdbId = null,
    region = DEFAULT_REGION,
    title = '',
  } = options;

  const requestedRegions = parseRegions(region);
  const requestedRegion = requestedRegions[0];
  const results = rawResults && typeof rawResults === 'object' ? rawResults : {};

  let selectedRegion = null;
  let fallbackUsed = false;

  for (const code of requestedRegions) {
    if (hasAnyProviderEntries(results[code])) {
      selectedRegion = code;
      fallbackUsed = code !== requestedRegion;
      break;
    }
  }

  if (!selectedRegion && !requestedRegions.includes(FALLBACK_REGION) && hasAnyProviderEntries(results[FALLBACK_REGION])) {
    selectedRegion = FALLBACK_REGION;
    fallbackUsed = true;
  }

  if (!selectedRegion) {
    const firstWithData = Object.keys(results).find((code) => hasAnyProviderEntries(results[code]));
    if (firstWithData) {
      selectedRegion = firstWithData;
      fallbackUsed = firstWithData !== requestedRegion;
    }
  }

  const chosenRegion = selectedRegion || requestedRegion;
  const entry = selectedRegion ? results[selectedRegion] : null;
  const link = typeof entry?.link === 'string' ? entry.link : null;
  const freeAndAds = [
    ...(Array.isArray(entry?.free) ? entry.free : []),
    ...(Array.isArray(entry?.ads) ? entry.ads : []),
  ];

  return {
    provider: 'tmdb',
    mediaType,
    tmdbId: tmdbId !== null && tmdbId !== undefined && Number.isFinite(Number(tmdbId)) ? Number(tmdbId) : null,
    region: chosenRegion,
    requestedRegion,
    fallbackUsed,
    link,
    flatrate: normalizeProviderList(entry?.flatrate, title, link),
    rent: normalizeProviderList(entry?.rent, title, link),
    buy: normalizeProviderList(entry?.buy, title, link),
    free: normalizeProviderList(freeAndAds, title, link),
  };
}

export async function handleWatchProviders(request, env, ctx, options = {}) {
  const { fetchImpl = fetch } = options;
  const corsHeaders = getCorsHeaders(request);
  const url = new URL(request.url);

  const id = url.searchParams.get('id')?.trim();
  const rawType = (url.searchParams.get('type') || url.searchParams.get('mediaType') || 'movie').trim().toLowerCase();
  const region = url.searchParams.get('region') || DEFAULT_REGION;
  const title = url.searchParams.get('title') || '';

  if (!id || !/^\d+$/.test(id)) {
    return new Response(JSON.stringify({ error: 'Missing or invalid numeric TMDB id parameter' }), {
      status: 400,
      headers: { 'Content-Type': 'application/json', ...corsHeaders },
    });
  }

  if (!['movie', 'tv', 'anime'].includes(rawType)) {
    return new Response(JSON.stringify({ error: 'Invalid type parameter; expected movie, tv, or anime' }), {
      status: 400,
      headers: { 'Content-Type': 'application/json', ...corsHeaders },
    });
  }

  // 1. Edge / memory cache lookup
  const cached = await getCachedResponse(request);
  if (cached) {
    const cachedData = await cached.text();
    return new Response(cachedData, {
      status: 200,
      headers: {
        'Content-Type': 'application/json',
        'Cache-Control': 'private, max-age=3600',
        'X-Cache': 'HIT',
        ...corsHeaders,
      },
    });
  }

  // 2. Fetch TMDB watch providers
  const rawResults = await getTmdbWatchProviders(id, rawType, env, fetchImpl);
  if (rawResults === null) {
    return new Response(JSON.stringify({ error: 'Watch providers unavailable' }), {
      status: 502,
      headers: { 'Content-Type': 'application/json', ...corsHeaders },
    });
  }

  const normalized = normalizeWatchProviders(rawResults, {
    mediaType: rawType,
    tmdbId: Number(id),
    region,
    title,
  });

  const response = new Response(JSON.stringify(normalized), {
    status: 200,
    headers: {
      'Content-Type': 'application/json',
      'Cache-Control': 'private, max-age=3600',
      'X-Cache': 'MISS',
      ...corsHeaders,
    },
  });

  await setCachedResponse(request, response, ctx, PROVIDERS_CACHE_TTL_SEC);
  return response;
}
