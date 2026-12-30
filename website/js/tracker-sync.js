/**
 * Loopa PWA — Connected Trackers & Media Server Webhooks
 * Local connection state, OAuth2 / PKCE authorize builders, safe callback detection,
 * live fetch sync helpers (AniList, MAL, Kitsu, SIMKL, TMDB), and webhook URL builder.
 *
 * Security notes:
 * - Never logs access tokens or client secrets.
 * - Strictly guards OAuth callback detection so Supabase Auth & hash router remain untouched.
 * - Gracefully handles unconfigured server routes (HTTP 501), CORS/CSP restrictions, and offline states.
 */

const STORAGE_KEY = 'loopa_connected_trackers_v1';
const OAUTH_PENDING_KEY = 'loopa_oauth_pending_v1';
const WEBHOOK_SECRET_KEY = 'loopa_webhook_secret_v1';
const OAUTH_PENDING_TTL_MS = 15 * 60 * 1000;

export const TRAKT_LIMITS_NOTE =
  'Trakt now restricts free API apps with lower rate/list limits and moved higher tiers to paid Developer Premium plans (2025–2026). Use Trakt JSON file import in Data Portability for reliable, zero-cost library imports.';

export const TRACKER_PROVIDERS = [
  {
    id: 'anilist',
    name: 'AniList',
    category: 'anime',
    icon: 'smart_display',
    authMode: 'oauth_or_token',
    description: 'GraphQL OAuth2 or personal access token for instant anime list sync.',
    tokenHelpUrl: 'https://anilist.co/settings/developer',
    tokenPlaceholder: 'Paste AniList Bearer token',
    supportsDirectBrowserSync: true,
  },
  {
    id: 'mal',
    name: 'MyAnimeList',
    category: 'anime',
    icon: 'movie_filter',
    authMode: 'oauth_pkce_or_token',
    description: 'OAuth2 PKCE anime tracking sync (or import MAL XML export anytime).',
    tokenHelpUrl: 'https://myanimelist.net/apiconfig',
    tokenPlaceholder: 'Paste MAL v2 Bearer token',
    supportsDirectBrowserSync: false,
  },
  {
    id: 'kitsu',
    name: 'Kitsu',
    category: 'anime',
    icon: 'live_tv',
    authMode: 'oauth_or_token',
    description: 'Open JSON:API anime library sync using OAuth or personal token.',
    tokenHelpUrl: 'https://kitsu.io/settings/developer',
    tokenPlaceholder: 'Paste Kitsu Bearer token',
    supportsDirectBrowserSync: true,
  },
  {
    id: 'simkl',
    name: 'SIMKL',
    category: 'all',
    icon: 'sync',
    authMode: 'oauth_or_token',
    description: 'Automatic OAuth2 watch history sync for movies, TV, and anime.',
    tokenHelpUrl: 'https://simkl.com/settings/developer/',
    tokenPlaceholder: 'Paste SIMKL Bearer token',
    supportsDirectBrowserSync: false,
  },
  {
    id: 'tmdb',
    name: 'TMDB Account',
    category: 'all',
    icon: 'movie',
    authMode: 'token',
    description: 'Sync your TMDB account watchlist and ratings with a v4 Read/Session token.',
    tokenHelpUrl: 'https://www.themoviedb.org/settings/api',
    tokenPlaceholder: 'Paste TMDB v4 Bearer token or session ID',
    supportsDirectBrowserSync: true,
  },
  {
    id: 'webhook',
    name: 'Media Server Webhook',
    category: 'webhook',
    icon: 'hub',
    authMode: 'webhook',
    description: 'Receive real-time scrobbles from Jellyfin, Kodi, Plex, or Stremio.',
    tokenHelpUrl: '',
    tokenPlaceholder: '',
    supportsDirectBrowserSync: true,
  },
];

function getLocalStorage() {
  try {
    return typeof window !== 'undefined' && window.localStorage ? window.localStorage : null;
  } catch {
    return null;
  }
}

function getSessionStorage() {
  try {
    return typeof window !== 'undefined' && window.sessionStorage ? window.sessionStorage : null;
  } catch {
    return null;
  }
}

function getWorkerBaseUrl() {
  const cfg = typeof globalThis !== 'undefined' ? globalThis.CONFIG : null;
  return String(cfg?.AI_PROXY_URL || 'https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev').replace(/\/+$/, '');
}

function getEndpointUrl(configKey, path) {
  const cfg = typeof globalThis !== 'undefined' ? globalThis.CONFIG : null;
  if (cfg && cfg[configKey]) return String(cfg[configKey]);
  return `${getWorkerBaseUrl()}${path}`;
}

async function getProxyHeaders(extra = {}) {
  const headers = { ...extra };
  const cfg = typeof globalThis !== 'undefined' ? globalThis.CONFIG : null;
  if (typeof window !== 'undefined' && window.SBAuth?.getAccessToken) {
    try {
      const jwt = await window.SBAuth.getAccessToken();
      if (jwt) headers.Authorization = `Bearer ${jwt}`;
    } catch {}
  }
  if (cfg?.CLIENT_KEY) {
    headers['X-Loopa-Client-Key'] = cfg.CLIENT_KEY;
  }
  return headers;
}

export function getProviderMeta(providerId) {
  return TRACKER_PROVIDERS.find((p) => p.id === providerId) || null;
}

export function maskToken(token) {
  const str = String(token || '').trim();
  if (!str) return '';
  if (str.length <= 10) return '••••••••';
  return `${str.slice(0, 4)}••••${str.slice(-4)}`;
}

export function loadTrackerConnections() {
  const ls = getLocalStorage();
  if (!ls) return {};
  try {
    const parsed = JSON.parse(ls.getItem(STORAGE_KEY) || '{}');
    return parsed && typeof parsed === 'object' ? parsed : {};
  } catch {
    return {};
  }
}

export function saveTrackerConnections(map) {
  const ls = getLocalStorage();
  if (!ls) return;
  try {
    ls.setItem(STORAGE_KEY, JSON.stringify(map || {}));
  } catch {}
}

export function getTrackerConnection(providerId) {
  const all = loadTrackerConnections();
  return all[providerId] || null;
}

export function isTrackerConnected(providerId) {
  const conn = getTrackerConnection(providerId);
  if (!conn) return false;
  if (providerId === 'webhook') return Boolean(conn.connected);
  return Boolean(conn.connected && (conn.accessToken || conn.sessionId));
}

export function setTrackerConnection(providerId, patch) {
  const all = loadTrackerConnections();
  const prev = all[providerId] || {};
  all[providerId] = {
    ...prev,
    ...patch,
    providerId,
    updatedAt: Date.now(),
  };
  saveTrackerConnections(all);
  return all[providerId];
}

export function disconnectTracker(providerId) {
  const all = loadTrackerConnections();
  delete all[providerId];
  saveTrackerConnections(all);
  return all;
}

export function getOrCreateWebhookSecret() {
  const ls = getLocalStorage();
  if (ls) {
    const existing = ls.getItem(WEBHOOK_SECRET_KEY);
    if (existing && existing.length >= 16) return existing;
  }
  const token = generateRandomToken(24);
  if (ls) {
    try { ls.setItem(WEBHOOK_SECRET_KEY, token); } catch {}
  }
  return token;
}

export function buildWebhookUrls({ userId = null, source = null } = {}) {
  const base = getEndpointUrl('WEBHOOK_SCROBBLE_URL', '/api/webhook/scrobble');
  const secret = getOrCreateWebhookSecret();
  const makeUrl = (src) => {
    const u = new URL(base);
    if (src) u.searchParams.set('source', src);
    u.searchParams.set('token', secret);
    if (userId) u.searchParams.set('uid', String(userId));
    return u.toString();
  };
  const urls = {
    generic: makeUrl(source || ''),
    jellyfin: makeUrl('jellyfin'),
    kodi: makeUrl('kodi'),
    plex: makeUrl('plex'),
    stremio: makeUrl('stremio'),
    token: secret,
  };
  return urls;
}

function base64UrlEncode(bytes) {
  let binary = '';
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export function generateRandomToken(byteLength = 32) {
  const arr = new Uint8Array(byteLength);
  if (typeof crypto !== 'undefined' && crypto.getRandomValues) {
    crypto.getRandomValues(arr);
  } else {
    for (let i = 0; i < arr.length; i++) arr[i] = Math.floor(Math.random() * 256);
  }
  return base64UrlEncode(arr);
}

export async function generatePkcePair() {
  const codeVerifier = generateRandomToken(48);
  let codeChallenge = codeVerifier;
  let method = 'plain';
  if (typeof crypto !== 'undefined' && crypto.subtle && typeof TextEncoder !== 'undefined') {
    const encoded = new TextEncoder().encode(codeVerifier);
    const digest = await crypto.subtle.digest('SHA-256', encoded);
    codeChallenge = base64UrlEncode(new Uint8Array(digest));
    method = 'S256';
  }
  return { codeVerifier, codeChallenge, method };
}

function getDefaultRedirectUri(providerId) {
  if (typeof window === 'undefined' || !window.location) return '';
  const url = new URL(window.location.href);
  url.hash = '';
  url.search = '';
  url.searchParams.set('loopa_sync', '1');
  url.searchParams.set('provider', providerId);
  return url.toString();
}

function savePendingOAuth(record) {
  const json = JSON.stringify(record);
  const ss = getSessionStorage();
  const ls = getLocalStorage();
  try { ss?.setItem(OAUTH_PENDING_KEY, json); } catch {}
  try { ls?.setItem(OAUTH_PENDING_KEY, json); } catch {}
}

function readPendingOAuth() {
  const ss = getSessionStorage();
  const ls = getLocalStorage();
  const raw = ss?.getItem(OAUTH_PENDING_KEY) || ls?.getItem(OAUTH_PENDING_KEY) || '';
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw);
    if (!parsed || !parsed.provider || !parsed.createdAt) return null;
    if (Date.now() - Number(parsed.createdAt) > OAUTH_PENDING_TTL_MS) {
      clearPendingOAuth();
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

function clearPendingOAuth() {
  const ss = getSessionStorage();
  const ls = getLocalStorage();
  try { ss?.removeItem(OAUTH_PENDING_KEY); } catch {}
  try { ls?.removeItem(OAUTH_PENDING_KEY); } catch {}
}

export async function buildOAuthAuthorizeUrl(providerId, { clientId = '', redirectUri = '' } = {}) {
  const cleanClientId = String(clientId || '').trim();
  if (!cleanClientId) {
    return {
      url: '',
      error: `Enter a ${getProviderMeta(providerId)?.name || providerId} Client ID to start OAuth, or paste a personal access token directly.`,
    };
  }
  const state = generateRandomToken(20);
  const callback = redirectUri || getDefaultRedirectUri(providerId);
  let codeVerifier = '';
  let url = '';

  if (providerId === 'anilist') {
    const u = new URL('https://anilist.co/api/v2/oauth/authorize');
    u.searchParams.set('client_id', cleanClientId);
    u.searchParams.set('response_type', 'token');
    u.searchParams.set('redirect_uri', callback);
    u.searchParams.set('state', state);
    url = u.toString();
  } else if (providerId === 'mal') {
    const pkce = await generatePkcePair();
    codeVerifier = pkce.codeVerifier;
    const u = new URL('https://myanimelist.net/v1/oauth2/authorize');
    u.searchParams.set('response_type', 'code');
    u.searchParams.set('client_id', cleanClientId);
    u.searchParams.set('code_challenge', pkce.codeChallenge);
    u.searchParams.set('code_challenge_method', pkce.method);
    u.searchParams.set('redirect_uri', callback);
    u.searchParams.set('state', state);
    url = u.toString();
  } else if (providerId === 'simkl') {
    const u = new URL('https://simkl.com/oauth/authorize');
    u.searchParams.set('response_type', 'code');
    u.searchParams.set('client_id', cleanClientId);
    u.searchParams.set('redirect_uri', callback);
    u.searchParams.set('state', state);
    url = u.toString();
  } else if (providerId === 'kitsu') {
    return {
      url: '',
      error: 'Kitsu uses direct personal Bearer tokens in the browser. Paste your Kitsu token below.',
    };
  } else {
    return {
      url: '',
      error: 'Use a personal access token or session token for this provider.',
    };
  }

  savePendingOAuth({
    provider: providerId,
    state,
    codeVerifier,
    redirectUri: callback,
    clientId: cleanClientId,
    createdAt: Date.now(),
  });

  return { url, state, codeVerifier, redirectUri: callback, error: '' };
}

export async function fetchServerSyncProviders() {
  try {
    const url = getEndpointUrl('SYNC_PROVIDERS_URL', '/api/sync/providers');
    const res = await fetch(url, {
      headers: await getProxyHeaders(),
      signal: typeof AbortSignal !== 'undefined' && AbortSignal.timeout ? AbortSignal.timeout(4000) : undefined,
    });
    if (!res.ok) return null;
    const data = await res.json();
    return data && typeof data === 'object' ? data : null;
  } catch {
    return null;
  }
}

export async function exchangeOAuthCode({ provider, code, codeVerifier = '', redirectUri = '' }) {
  try {
    const url = getEndpointUrl('SYNC_OAUTH_EXCHANGE_URL', '/api/sync/oauth/exchange');
    const res = await fetch(url, {
      method: 'POST',
      headers: await getProxyHeaders({ 'Content-Type': 'application/json' }),
      body: JSON.stringify({
        provider,
        code,
        codeVerifier: codeVerifier || undefined,
        redirectUri: redirectUri || undefined,
      }),
    });
    const data = await res.json().catch(() => ({}));
    if (res.status === 501 || data?.configured === false) {
      return {
        ok: false,
        configured: false,
        message: data?.message || `Server OAuth credentials for ${provider} aren't configured yet. Paste a personal access token instead.`,
      };
    }
    if (!res.ok) {
      return {
        ok: false,
        configured: true,
        message: data?.error || data?.message || `OAuth token exchange failed (HTTP ${res.status}).`,
      };
    }
    return {
      ok: true,
      configured: true,
      accessToken: data.accessToken || data.access_token || '',
      refreshToken: data.refreshToken || data.refresh_token || '',
      expiresIn: data.expiresIn || data.expires_in || null,
      username: data.username || '',
      message: data.message || `Connected ${provider}.`,
    };
  } catch {
    return {
      ok: false,
      configured: false,
      message: 'Could not reach the Loopa OAuth exchange worker. You can paste a personal access token directly instead.',
    };
  }
}

function stripOAuthParamsFromUrl() {
  if (typeof window === 'undefined' || !window.history || !window.location) return;
  try {
    const url = new URL(window.location.href);
    url.searchParams.delete('loopa_sync');
    url.searchParams.delete('provider');
    url.searchParams.delete('code');
    url.searchParams.delete('state');
    url.searchParams.delete('error');
    url.searchParams.delete('error_description');
    if (url.hash && url.hash.includes('access_token=')) {
      url.hash = '#settings';
    } else if (!url.hash) {
      url.hash = '#settings';
    }
    window.history.replaceState(window.history.state, '', url.toString());
  } catch {}
}

/**
 * Detect & process OAuth callbacks for Loopa tracker sync ONLY.
 * Leaves Supabase Auth callbacks and Loopa hash routes (#home, #search, #settings, #detail/...) untouched.
 */
export async function detectAndHandleOAuthCallback() {
  if (typeof window === 'undefined' || !window.location) return null;

  const pending = readPendingOAuth();
  const url = new URL(window.location.href);
  const search = url.searchParams;
  const rawHash = url.hash ? url.hash.replace(/^#/, '') : '';

  const isExplicitSyncQuery = search.get('loopa_sync') === '1';
  const queryProvider = (search.get('provider') || '').toLowerCase();
  const queryCode = search.get('code') || '';
  const queryState = search.get('state') || '';
  const queryError = search.get('error') || '';

  // 1. Implicit hash callback (AniList returns #access_token=...&token_type=Bearer&expires_in=...)
  // ONLY claim it when we have an active pending AniList OAuth session so Supabase auth hash is never hijacked.
  if (pending && pending.provider === 'anilist' && rawHash.includes('access_token=')) {
    const hashParams = new URLSearchParams(rawHash);
    const accessToken = hashParams.get('access_token') || '';
    const hashState = hashParams.get('state') || '';
    if (hashState && pending.state && hashState !== pending.state) {
      clearPendingOAuth();
      stripOAuthParamsFromUrl();
      return { ok: false, provider: 'anilist', message: 'AniList OAuth state mismatch. Please try connecting again.' };
    }
    if (accessToken) {
      const expiresIn = parseInt(hashParams.get('expires_in') || '', 10) || null;
      setTrackerConnection('anilist', {
        connected: true,
        accessToken,
        clientId: pending.clientId || '',
        expiresAt: expiresIn ? Date.now() + expiresIn * 1000 : null,
        lastStatus: 'Connected via OAuth',
      });
      clearPendingOAuth();
      stripOAuthParamsFromUrl();
      return { ok: true, provider: 'anilist', message: 'Connected AniList via OAuth!' };
    }
  }

  // 2. Query code callback (?loopa_sync=1&provider=mal&code=...&state=...)
  if (!isExplicitSyncQuery && !(pending && queryCode && queryState && queryState === pending.state)) {
    return null;
  }

  const providerId = getProviderMeta(queryProvider)?.id || pending?.provider || '';
  if (!providerId) return null;

  if (queryError) {
    clearPendingOAuth();
    stripOAuthParamsFromUrl();
    return {
      ok: false,
      provider: providerId,
      message: `${getProviderMeta(providerId)?.name || providerId} OAuth cancelled: ${search.get('error_description') || queryError}`,
    };
  }

  if (pending?.state && queryState && queryState !== pending.state) {
    clearPendingOAuth();
    stripOAuthParamsFromUrl();
    return { ok: false, provider: providerId, message: 'OAuth state mismatch. Please try connecting again.' };
  }

  if (!queryCode) return null;

  const exchanged = await exchangeOAuthCode({
    provider: providerId,
    code: queryCode,
    codeVerifier: pending?.codeVerifier || '',
    redirectUri: pending?.redirectUri || getDefaultRedirectUri(providerId),
  });

  clearPendingOAuth();
  stripOAuthParamsFromUrl();

  if (exchanged.ok && exchanged.accessToken) {
    setTrackerConnection(providerId, {
      connected: true,
      accessToken: exchanged.accessToken,
      refreshToken: exchanged.refreshToken || '',
      username: exchanged.username || '',
      clientId: pending?.clientId || '',
      expiresAt: exchanged.expiresIn ? Date.now() + Number(exchanged.expiresIn) * 1000 : null,
      lastStatus: 'Connected via OAuth',
    });
    return { ok: true, provider: providerId, message: `Connected ${getProviderMeta(providerId)?.name || providerId}!` };
  }

  return { ok: false, provider: providerId, message: exchanged.message };
}

function mapAniListStatus(status) {
  switch (String(status || '').toUpperCase()) {
    case 'COMPLETED': return 'completed';
    case 'CURRENT':
    case 'REPEATING': return 'watching';
    case 'PAUSED': return 'on_hold';
    case 'DROPPED': return 'dropped';
    default: return 'plan_to_watch';
  }
}

function mapKitsuStatus(status) {
  switch (String(status || '').toLowerCase()) {
    case 'completed': return 'completed';
    case 'current': return 'watching';
    case 'on_hold': return 'on_hold';
    case 'dropped': return 'dropped';
    default: return 'plan_to_watch';
  }
}

function buildSyncedAnimeItem(provider, rawId, title, status, progress, totalEps, score, posterUrl, year) {
  const count = Math.max(progress || 0, totalEps || 0, status === 'completed' ? 1 : 12);
  const done = status === 'completed' ? count : Math.min(progress || 0, count);
  return {
    id: `anime_${rawId}`,
    numericId: Number(rawId) || undefined,
    provider,
    title: String(title || 'Untitled').trim(),
    mediaType: 'anime',
    releaseYear: parseInt(year, 10) || 2024,
    creator: 'Synced Library',
    genres: ['Anime'],
    synopsis: `Synced from ${provider.toUpperCase()}.`,
    runtimeMinutes: 24,
    communityScore: score ? Number(score) : 8.0,
    userRating: score && score >= 1 && score <= 10 ? Math.round(score) : null,
    watchStatus: status,
    seasons: [{
      seasonNumber: 1,
      episodes: Array.from({ length: Math.min(count, 500) }, (_, i) => ({
        number: i + 1,
        title: `Episode ${i + 1}`,
        runtime: 24,
        synopsis: `Synced from ${provider.toUpperCase()}.`,
        watched: i < done,
      })),
    }],
    totalSeasons: 1,
    totalEpisodes: Math.min(count, 500),
    personalNotes: `Synced from ${provider.toUpperCase()}.`,
    poster: posterUrl || '',
    backdrop: posterUrl || '',
    vibeTags: ['Synced', provider.toUpperCase()],
    updatedAt: Date.now(),
  };
}

async function syncAniList(conn) {
  const token = conn.accessToken;
  if (!token) return { ok: false, message: 'Add an AniList Bearer token first.' };

  const viewerQuery = `query { Viewer { id name } }`;
  const viewerRes = await fetch('https://graphql.anilist.co', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify({ query: viewerQuery }),
  });

  if (!viewerRes.ok) {
    return {
      ok: false,
      message: viewerRes.status === 401
        ? 'AniList token expired or invalid. Reconnect with a fresh token.'
        : `AniList returned HTTP ${viewerRes.status}.`,
    };
  }
  const viewerJson = await viewerRes.json();
  const viewer = viewerJson?.data?.Viewer;
  if (!viewer?.id) {
    return { ok: false, message: 'Could not read AniList Viewer profile. Verify your token scope.' };
  }

  const listQuery = `
    query ($userId: Int) {
      MediaListCollection(userId: $userId, type: ANIME) {
        lists {
          name
          entries {
            status
            progress
            score(format: POINT_10)
            media {
              id
              episodes
              startDate { year }
              title { english romaji userPreferred }
              coverImage { large }
            }
          }
        }
      }
    }
  `;

  const listRes = await fetch('https://graphql.anilist.co', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify({ query: listQuery, variables: { userId: viewer.id } }),
  });
  if (!listRes.ok) {
    return { ok: false, message: `AniList list fetch failed (HTTP ${listRes.status}).` };
  }

  const listJson = await listRes.json();
  const lists = listJson?.data?.MediaListCollection?.lists || [];
  const seen = new Set();
  const importedItems = [];

  for (const list of lists) {
    for (const entry of (list?.entries || [])) {
      const m = entry?.media;
      if (!m?.id || seen.has(m.id)) continue;
      seen.add(m.id);
      const title = m.title?.english || m.title?.romaji || m.title?.userPreferred;
      if (!title) continue;
      importedItems.push(
        buildSyncedAnimeItem(
          'anilist',
          m.id,
          title,
          mapAniListStatus(entry.status),
          Number(entry.progress) || 0,
          Number(m.episodes) || 0,
          Number(entry.score) || null,
          m.coverImage?.large || '',
          m.startDate?.year || 2024
        )
      );
    }
  }

  return {
    ok: true,
    username: viewer.name,
    userId: String(viewer.id),
    importedItems,
    pulledCount: importedItems.length,
    message: `Synced ${importedItems.length} anime from AniList (@${viewer.name}).`,
  };
}

async function syncKitsu(conn) {
  const token = conn.accessToken;
  if (!token) return { ok: false, message: 'Add a Kitsu Bearer token first.' };

  const headers = {
    Accept: 'application/vnd.api+json',
    Authorization: `Bearer ${token}`,
  };
  const userRes = await fetch('https://kitsu.io/api/edge/users?filter[self]=true', { headers });
  if (!userRes.ok) {
    return {
      ok: false,
      message: userRes.status === 401
        ? 'Kitsu token expired or invalid. Reconnect with a fresh token.'
        : `Kitsu returned HTTP ${userRes.status}.`,
    };
  }
  const userJson = await userRes.json();
  const user = userJson?.data?.[0];
  if (!user?.id) {
    return { ok: false, message: 'Could not read Kitsu account. Check your Bearer token.' };
  }

  const libRes = await fetch(
    `https://kitsu.io/api/edge/users/${encodeURIComponent(user.id)}/library-entries?filter[kind]=anime&include=anime&page[limit]=50`,
    { headers }
  );
  if (!libRes.ok) {
    return { ok: false, message: `Kitsu library fetch failed (HTTP ${libRes.status}).` };
  }
  const libJson = await libRes.json();
  const animeById = new Map();
  for (const inc of (libJson?.included || [])) {
    if (inc?.type === 'anime') animeById.set(inc.id, inc.attributes || {});
  }

  const importedItems = [];
  for (const entry of (libJson?.data || [])) {
    const relId = entry?.relationships?.anime?.data?.id;
    const animeAttr = relId ? animeById.get(relId) : null;
    if (!animeAttr) continue;
    const attr = entry.attributes || {};
    const title = animeAttr.canonicalTitle || animeAttr.titles?.en || animeAttr.titles?.en_jp;
    if (!title) continue;
    const score = attr.ratingTwenty ? Math.round((Number(attr.ratingTwenty) / 2) * 10) / 10 : null;
    importedItems.push(
      buildSyncedAnimeItem(
        'kitsu',
        relId,
        title,
        mapKitsuStatus(attr.status),
        Number(attr.progress) || 0,
        Number(animeAttr.episodeCount) || 0,
        score,
        animeAttr.posterImage?.large || animeAttr.posterImage?.small || '',
        (animeAttr.startDate || '').slice(0, 4) || 2024
      )
    );
  }

  const username = user.attributes?.name || user.attributes?.slug || 'Kitsu User';
  return {
    ok: true,
    username,
    userId: String(user.id),
    importedItems,
    pulledCount: importedItems.length,
    message: `Synced ${importedItems.length} anime from Kitsu (@${username}).`,
  };
}

async function syncMal(conn) {
  const token = conn.accessToken;
  if (!token) return { ok: false, message: 'Connect MyAnimeList via OAuth or paste a v2 token first.' };
  try {
    const res = await fetch('https://api.myanimelist.net/v2/users/@me/animelist?fields=list_status&limit=100', {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (!res.ok) {
      return { ok: false, message: `MyAnimeList returned HTTP ${res.status}.` };
    }
    const json = await res.json();
    const list = Array.isArray(json?.data) ? json.data : [];
    const importedItems = list.map((row) => {
      const node = row?.node || {};
      const st = row?.list_status || {};
      const rawStatus = String(st.status || '').toLowerCase();
      const status = rawStatus === 'completed' ? 'completed'
        : rawStatus === 'watching' ? 'watching'
          : rawStatus === 'on_hold' ? 'on_hold'
            : rawStatus === 'dropped' ? 'dropped' : 'plan_to_watch';
      return buildSyncedAnimeItem(
        'jikan',
        node.id,
        node.title,
        status,
        Number(st.num_episodes_watched) || 0,
        Number(node.num_episodes) || 0,
        Number(st.score) || null,
        node.main_picture?.large || node.main_picture?.medium || '',
        2024
      );
    }).filter((i) => i.title);
    return {
      ok: true,
      importedItems,
      pulledCount: importedItems.length,
      message: `Synced ${importedItems.length} anime from MyAnimeList.`,
    };
  } catch {
    return {
      ok: false,
      message: 'MyAnimeList blocks direct browser CORS/CSP requests. Use MAL XML import in Data Portability or configure the Worker OAuth proxy.',
    };
  }
}

async function syncSimkl(conn) {
  const token = conn.accessToken;
  if (!token) return { ok: false, message: 'Connect SIMKL via OAuth or paste a Bearer token first.' };
  try {
    const res = await fetch('https://api.simkl.com/sync/all-items', {
      headers: {
        Authorization: `Bearer ${token}`,
        ...(conn.clientId ? { 'simkl-api-key': conn.clientId } : {}),
      },
    });
    if (!res.ok) {
      return { ok: false, message: `SIMKL returned HTTP ${res.status}.` };
    }
    const json = await res.json();
    const total = (json?.movies?.length || 0) + (json?.shows?.length || 0) + (json?.anime?.length || 0);
    return {
      ok: true,
      importedItems: [],
      pulledCount: total,
      message: `Connected to SIMKL (${total} library entries detected).`,
    };
  } catch {
    return {
      ok: false,
      message: 'SIMKL blocks direct browser CORS/CSP requests. Configure the Worker OAuth proxy to enable automated two-way sync.',
    };
  }
}

async function syncTmdb(conn) {
  const token = conn.accessToken;
  if (!token) return { ok: false, message: 'Paste a TMDB v4 Bearer token first.' };
  const cfg = typeof globalThis !== 'undefined' ? globalThis.CONFIG : null;
  const baseUrl = cfg?.TMDB_BASE || 'https://api.themoviedb.org/3';
  try {
    const res = await fetch(`${baseUrl}/account`, {
      headers: await getProxyHeaders({
        Authorization: `Bearer ${token}`,
        Accept: 'application/json',
      }),
    });
    if (!res.ok) {
      return {
        ok: false,
        message: res.status === 401
          ? 'TMDB token rejected (HTTP 401). Check your v4 Read/Session token.'
          : `TMDB returned HTTP ${res.status}.`,
      };
    }
    const account = await res.json();
    const username = account?.username || account?.name || 'TMDB User';
    return {
      ok: true,
      username,
      userId: account?.id ? String(account.id) : '',
      importedItems: [],
      pulledCount: 0,
      message: `Verified TMDB account @${username}.`,
    };
  } catch {
    return {
      ok: false,
      message: 'Could not reach TMDB account endpoint right now. Check your connection or token.',
    };
  }
}

export async function syncTrackerProvider(providerId) {
  if (typeof navigator !== 'undefined' && navigator.onLine === false) {
    return { ok: false, providerId, message: 'You appear to be offline. Reconnect and try syncing again.' };
  }

  if (providerId === 'webhook') {
    const urls = buildWebhookUrls();
    setTrackerConnection('webhook', {
      connected: true,
      lastSyncedAt: Date.now(),
      lastStatus: 'Webhook ready',
    });
    return {
      ok: true,
      providerId,
      webhookUrl: urls.generic,
      message: 'Media Server Webhook URL is ready to copy into Jellyfin, Kodi, Plex, or Stremio.',
    };
  }

  const conn = getTrackerConnection(providerId);
  if (!conn || !conn.connected) {
    return { ok: false, providerId, message: `Connect ${getProviderMeta(providerId)?.name || providerId} first.` };
  }

  let result;
  try {
    if (providerId === 'anilist') result = await syncAniList(conn);
    else if (providerId === 'kitsu') result = await syncKitsu(conn);
    else if (providerId === 'mal') result = await syncMal(conn);
    else if (providerId === 'simkl') result = await syncSimkl(conn);
    else if (providerId === 'tmdb') result = await syncTmdb(conn);
    else result = { ok: false, message: 'Unknown sync provider.' };
  } catch (err) {
    result = { ok: false, message: err?.message || 'Sync request failed.' };
  }

  setTrackerConnection(providerId, {
    ...(result.username ? { username: result.username } : {}),
    ...(result.userId ? { userId: result.userId } : {}),
    lastSyncedAt: result.ok ? Date.now() : (conn.lastSyncedAt || null),
    lastStatus: result.ok ? (result.message || 'Synced') : (result.message || 'Sync failed'),
  });

  return { ...result, providerId };
}
