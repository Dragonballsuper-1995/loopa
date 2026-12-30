import { getCorsHeaders } from '../utils/cors.js';

const TRAKT_LIMITS_NOTE =
  'Trakt enforces stricter API rate limits and free-tier constraints in 2025–2026 (with higher limits requiring a paid Developer/VIP tier). Loopa keeps official Trakt JSON file import so you can import your history reliably without hitting API caps.';

const OAUTH_PROVIDERS = new Set(['anilist', 'mal', 'kitsu', 'simkl']);

function jsonResponse(body, status, corsHeaders, extraHeaders = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      'Content-Type': 'application/json',
      'Cache-Control': 'no-store',
      ...corsHeaders,
      ...extraHeaders,
    },
  });
}

function getOAuthCredentials(provider, env = {}) {
  switch (provider) {
    case 'anilist': {
      const clientId = String(env.ANILIST_CLIENT_ID || '').trim();
      const clientSecret = String(env.ANILIST_CLIENT_SECRET || '').trim();
      if (!clientId || !clientSecret) return null;
      return { clientId, clientSecret };
    }
    case 'mal': {
      const clientId = String(env.MAL_CLIENT_ID || '').trim();
      const clientSecret = String(env.MAL_CLIENT_SECRET || '').trim();
      if (!clientId) return null;
      return { clientId, clientSecret: clientSecret || null };
    }
    case 'kitsu': {
      const clientId = String(env.KITSU_CLIENT_ID || '').trim();
      const clientSecret = String(env.KITSU_CLIENT_SECRET || '').trim();
      if (!clientId || !clientSecret) return null;
      return { clientId, clientSecret };
    }
    case 'simkl': {
      const clientId = String(env.SIMKL_CLIENT_ID || '').trim();
      const clientSecret = String(env.SIMKL_CLIENT_SECRET || '').trim();
      if (!clientId || !clientSecret) return null;
      return { clientId, clientSecret };
    }
    default:
      return null;
  }
}

export function getSyncProvidersStatus(env = {}) {
  const anilistConfigured = Boolean(getOAuthCredentials('anilist', env));
  const malConfigured = Boolean(getOAuthCredentials('mal', env));
  const kitsuOAuthConfigured = Boolean(getOAuthCredentials('kitsu', env));
  const simklConfigured = Boolean(getOAuthCredentials('simkl', env));
  const tmdbConfigured = Boolean(String(env.TMDB_API_KEY || env.TMDB_KEY || '').trim());
  const webhookRequiresAuth = Boolean(
    env.LOOPA_CLIENT_KEY ||
      env.SUPABASE_JWT_SECRET ||
      env.SUPABASE_JWKS_URL ||
      env.TURNSTILE_SECRET_KEY
  );

  return {
    providers: {
      anilist: {
        id: 'anilist',
        name: 'AniList',
        authType: 'oauth2',
        oauthConfigured: anilistConfigured,
        supportsPersonalToken: true,
        supportsPkce: false,
        supportsTwoWaySync: true,
        redirectUri: 'app://loopa.sync/callback?provider=anilist',
      },
      mal: {
        id: 'mal',
        name: 'MyAnimeList',
        authType: 'oauth2_pkce',
        oauthConfigured: malConfigured,
        supportsPersonalToken: false,
        supportsPkce: true,
        supportsTwoWaySync: true,
        redirectUri: 'app://loopa.sync/callback?provider=mal',
      },
      kitsu: {
        id: 'kitsu',
        name: 'Kitsu',
        authType: 'oauth2_or_token',
        oauthConfigured: kitsuOAuthConfigured,
        supportsPersonalToken: true,
        supportsPkce: false,
        supportsTwoWaySync: true,
        redirectUri: kitsuOAuthConfigured ? 'app://loopa.sync/callback?provider=kitsu' : null,
      },
      simkl: {
        id: 'simkl',
        name: 'SIMKL',
        authType: 'oauth2',
        oauthConfigured: simklConfigured,
        supportsPersonalToken: false,
        supportsPkce: false,
        supportsTwoWaySync: true,
        redirectUri: 'app://loopa.sync/callback?provider=simkl',
      },
      tmdb: {
        id: 'tmdb',
        name: 'TMDB Account',
        authType: 'token_or_session',
        oauthConfigured: tmdbConfigured,
        supportsPersonalToken: true,
        supportsPkce: false,
        supportsTwoWaySync: true,
        redirectUri: null,
      },
      webhook: {
        id: 'webhook',
        name: 'Media Server Webhook',
        authType: 'client_key_or_bearer',
        oauthConfigured: true,
        requiresAuth: webhookRequiresAuth,
        supportsPersonalToken: false,
        supportsPkce: false,
        supportsTwoWaySync: false,
        supportedSources: ['jellyfin', 'kodi', 'plex', 'stremio', 'loopa'],
        endpoint: '/api/webhook/scrobble',
      },
    },
    trakt: {
      id: 'trakt',
      name: 'Trakt',
      liveOAuthEnabled: false,
      importSupported: true,
      note: TRAKT_LIMITS_NOTE,
    },
    note: TRAKT_LIMITS_NOTE,
  };
}

export async function handleSyncProviders(request, env = {}) {
  const corsHeaders = getCorsHeaders(request);
  if (request.method !== 'GET') {
    return jsonResponse({ error: 'Method Not Allowed' }, 405, corsHeaders);
  }
  return jsonResponse(getSyncProvidersStatus(env), 200, corsHeaders);
}

export async function handleOAuthExchange(request, env = {}, options = {}) {
  const { fetchImpl = fetch } = options;
  const corsHeaders = getCorsHeaders(request);

  if (request.method !== 'POST') {
    return jsonResponse({ error: 'Method Not Allowed' }, 405, corsHeaders);
  }

  let body;
  try {
    body = await request.json();
  } catch {
    return jsonResponse({ error: 'Invalid JSON request body' }, 400, corsHeaders);
  }

  const provider = String(body?.provider || '').trim().toLowerCase();
  const code = typeof body?.code === 'string' ? body.code.trim() : '';
  const codeVerifier = typeof body?.codeVerifier === 'string' ? body.codeVerifier.trim() : '';
  const redirectUri =
    typeof body?.redirectUri === 'string' && body.redirectUri.trim()
      ? body.redirectUri.trim()
      : `app://loopa.sync/callback?provider=${provider}`;

  if (!OAUTH_PROVIDERS.has(provider)) {
    return jsonResponse(
      { error: 'Unsupported OAuth provider. Expected anilist, mal, kitsu, or simkl.' },
      400,
      corsHeaders
    );
  }

  if (!code) {
    return jsonResponse({ error: 'Missing authorization code' }, 400, corsHeaders);
  }

  const creds = getOAuthCredentials(provider, env);
  if (!creds) {
    const labelMap = {
      anilist: 'AniList',
      mal: 'MyAnimeList',
      kitsu: 'Kitsu',
      simkl: 'SIMKL',
    };
    return jsonResponse(
      {
        configured: false,
        provider,
        message: `${labelMap[provider]} OAuth credentials are not configured on this server. Connect with a personal access token instead where supported.`,
      },
      501,
      corsHeaders
    );
  }

  if (provider === 'mal' && !codeVerifier) {
    return jsonResponse(
      { error: 'Missing codeVerifier required for MyAnimeList OAuth2 PKCE exchange' },
      400,
      corsHeaders
    );
  }

  let tokenUrl;
  let fetchOptions;

  if (provider === 'anilist') {
    tokenUrl = 'https://anilist.co/api/v2/oauth/token';
    fetchOptions = {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify({
        grant_type: 'authorization_code',
        client_id: creds.clientId,
        client_secret: creds.clientSecret,
        redirect_uri: redirectUri,
        code,
      }),
    };
  } else if (provider === 'mal') {
    tokenUrl = 'https://myanimelist.net/v1/oauth2/token';
    const form = new URLSearchParams();
    form.set('client_id', creds.clientId);
    if (creds.clientSecret) {
      form.set('client_secret', creds.clientSecret);
    }
    form.set('grant_type', 'authorization_code');
    form.set('code', code);
    form.set('redirect_uri', redirectUri);
    form.set('code_verifier', codeVerifier);
    fetchOptions = {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
        Accept: 'application/json',
      },
      body: form.toString(),
    };
  } else if (provider === 'simkl') {
    tokenUrl = 'https://api.simkl.com/oauth/token';
    fetchOptions = {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify({
        code,
        client_id: creds.clientId,
        client_secret: creds.clientSecret,
        redirect_uri: redirectUri,
        grant_type: 'authorization_code',
      }),
    };
  } else {
    tokenUrl = 'https://kitsu.io/api/oauth/token';
    fetchOptions = {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify({
        grant_type: 'authorization_code',
        client_id: creds.clientId,
        client_secret: creds.clientSecret,
        redirect_uri: redirectUri,
        code,
      }),
    };
  }

  let upstream;
  try {
    upstream = await fetchImpl(tokenUrl, fetchOptions);
  } catch {
    return jsonResponse(
      {
        configured: true,
        provider,
        error: 'OAuth provider token exchange request failed',
      },
      502,
      corsHeaders
    );
  }

  let tokenData = null;
  try {
    tokenData = await upstream.json();
  } catch {
    tokenData = null;
  }

  if (!upstream.ok || !tokenData?.access_token) {
    const safeError =
      typeof tokenData?.error_description === 'string'
        ? tokenData.error_description
        : typeof tokenData?.error === 'string'
          ? tokenData.error
          : `Token exchange failed (${upstream.status})`;
    const status = upstream.status === 400 || upstream.status === 401 ? 400 : 502;
    return jsonResponse(
      {
        configured: true,
        provider,
        error: safeError,
        upstreamStatus: upstream.status,
      },
      status,
      corsHeaders
    );
  }

  return jsonResponse(
    {
      configured: true,
      provider,
      accessToken: tokenData.access_token,
      refreshToken: tokenData.refresh_token || null,
      tokenType: tokenData.token_type || 'Bearer',
      expiresIn: Number.isFinite(Number(tokenData.expires_in)) ? Number(tokenData.expires_in) : null,
      scope: typeof tokenData.scope === 'string' ? tokenData.scope : null,
    },
    200,
    corsHeaders
  );
}

function toPositiveIntOrNull(value) {
  if (value === null || value === undefined || value === '') return null;
  const num = Number(value);
  if (!Number.isFinite(num) || num < 0) return null;
  return Math.trunc(num);
}

function toYearOrNull(value) {
  if (value === null || value === undefined || value === '') return null;
  const match = String(value).match(/\b(19\d{2}|20\d{2})\b/);
  return match ? Number(match[1]) : null;
}

function parseTmdbId(value) {
  if (value === null || value === undefined || value === '') return null;
  const str = String(value).trim();
  const match = str.match(/^(?:tmdb:\/\/)?(\d+)$/i);
  return match ? Number(match[1]) : null;
}

function parseImdbId(value) {
  if (value === null || value === undefined || value === '') return null;
  const str = String(value).trim();
  const match = str.match(/(?:imdb:\/\/)?(tt\d{5,12})/i);
  return match ? match[1].toLowerCase() : null;
}

function parsePlexGuids(guidList) {
  let tmdbId = null;
  let imdbId = null;
  if (!Array.isArray(guidList)) return { tmdbId, imdbId };
  for (const entry of guidList) {
    const idStr = typeof entry === 'string' ? entry : entry?.id;
    if (!idStr) continue;
    if (tmdbId === null && /tmdb:\/\//i.test(idStr)) {
      tmdbId = parseTmdbId(idStr);
    }
    if (imdbId === null && /imdb:\/\//i.test(idStr)) {
      imdbId = parseImdbId(idStr);
    }
  }
  return { tmdbId, imdbId };
}

function normalizeEventName(rawEvent, playedToCompletion = null) {
  const e = String(rawEvent || '').trim().toLowerCase();
  if (!e) return playedToCompletion === true ? 'scrobble' : 'scrobble';
  if (e === 'media.scrobble' || e === 'markplayed' || e === 'scrobble' || e === 'watched' || e === 'complete') {
    return 'scrobble';
  }
  if (e === 'playbackstop' || e === 'player.onstop' || e === 'stop') {
    return playedToCompletion === true ? 'scrobble' : 'stop';
  }
  if (e === 'media.play' || e === 'media.resume' || e === 'playbackstart' || e === 'player.onplay' || e === 'start' || e === 'play') {
    return 'start';
  }
  if (e === 'media.pause' || e === 'playbackpause' || e === 'player.onpause' || e === 'pause') {
    return 'pause';
  }
  if (e === 'playbackprogress' || e === 'progress') {
    return 'progress';
  }
  return e;
}

function normalizeMediaType(rawType, season, episode) {
  const t = String(rawType || '').trim().toLowerCase();
  if (t === 'anime') return 'anime';
  if (t === 'movie' || t === 'film') return 'movie';
  if (t === 'tv' || t === 'show' || t === 'series' || t === 'episode' || t === 'season') return 'tv';
  if (season !== null || episode !== null) return 'tv';
  return 'movie';
}

function normalizeIsoTimestamp(rawTimestamp, nowIso) {
  if (!rawTimestamp) return nowIso;
  const date = new Date(rawTimestamp);
  return Number.isNaN(date.getTime()) ? nowIso : date.toISOString();
}

export function normalizeScrobblePayload(payload, options = {}) {
  const nowIso = options.nowIso || new Date().toISOString();
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) {
    return null;
  }

  // 1. Plex webhook format ({ event: 'media.scrobble', Metadata: { ... } })
  if (payload.Metadata && typeof payload.Metadata === 'object') {
    const meta = payload.Metadata;
    const isEpisode = String(meta.type || '').toLowerCase() === 'episode';
    const season = isEpisode ? toPositiveIntOrNull(meta.parentIndex) : null;
    const episode = isEpisode ? toPositiveIntOrNull(meta.index) : null;
    const title = String((isEpisode ? meta.grandparentTitle || meta.title : meta.title) || '').trim() || null;
    const { tmdbId, imdbId } = parsePlexGuids(meta.Guid);
    const result = {
      source: 'plex',
      event: normalizeEventName(payload.event),
      title,
      mediaType: normalizeMediaType(meta.type, season, episode),
      season,
      episode,
      year: toYearOrNull(meta.year ?? meta.originallyAvailableAt),
      tmdbId: tmdbId ?? parseTmdbId(meta.tmdbId),
      imdbId: imdbId ?? parseImdbId(meta.imdbId),
      watchedAt: normalizeIsoTimestamp(
        meta.lastViewedAt ? Number(meta.lastViewedAt) * 1000 : payload.timestamp,
        nowIso
      ),
    };
    return result.title || result.tmdbId || result.imdbId ? result : null;
  }

  // 2. Jellyfin webhook format ({ NotificationType, ItemType, Name, SeriesName, ProviderIds / Provider_tmdb })
  if (
    payload.NotificationType !== undefined ||
    payload.ServerId !== undefined ||
    payload.Provider_tmdb !== undefined ||
    payload.Provider_imdb !== undefined ||
    String(payload.source || '').toLowerCase() === 'jellyfin'
  ) {
    const item = payload.Item && typeof payload.Item === 'object' ? payload.Item : payload;
    const rawType = item.ItemType || item.Type || payload.ItemType || payload.mediaType || '';
    const isEpisode = String(rawType).toLowerCase() === 'episode';
    const season = isEpisode
      ? toPositiveIntOrNull(item.SeasonNumber ?? item.ParentIndexNumber ?? payload.SeasonNumber)
      : toPositiveIntOrNull(payload.season);
    const episode = isEpisode
      ? toPositiveIntOrNull(item.EpisodeNumber ?? item.IndexNumber ?? payload.EpisodeNumber)
      : toPositiveIntOrNull(payload.episode);
    const title = String((isEpisode ? item.SeriesName || payload.SeriesName || item.Name : item.Name || item.title) || '').trim() || null;
    const providerIds = item.ProviderIds || payload.ProviderIds || {};
    const playedToCompletion =
      typeof payload.PlayedToCompletion === 'boolean' ? payload.PlayedToCompletion : null;
    const result = {
      source: 'jellyfin',
      event: normalizeEventName(payload.NotificationType || payload.event, playedToCompletion),
      title,
      mediaType: normalizeMediaType(rawType, season, episode),
      season,
      episode,
      year: toYearOrNull(item.Year ?? item.ProductionYear ?? payload.Year),
      tmdbId: parseTmdbId(providerIds.Tmdb ?? providerIds.tmdb ?? payload.Provider_tmdb ?? payload.tmdbId),
      imdbId: parseImdbId(providerIds.Imdb ?? providerIds.imdb ?? payload.Provider_imdb ?? payload.imdbId),
      watchedAt: normalizeIsoTimestamp(payload.UtcTimestamp || payload.timestamp || payload.watchedAt, nowIso),
    };
    return result.title || result.tmdbId || result.imdbId ? result : null;
  }

  // 3. Kodi format (JSON-RPC params.data.item or addon payload with showtitle / uniqueid)
  if (
    String(payload.method || '').startsWith('Player.') ||
    String(payload.method || '').startsWith('VideoLibrary.') ||
    payload.params?.data?.item ||
    payload.item?.showtitle !== undefined ||
    payload.item?.uniqueid !== undefined ||
    String(payload.source || '').toLowerCase() === 'kodi'
  ) {
    const item = payload.params?.data?.item || payload.item || payload;
    const ids = item.uniqueid || item.ids || payload.ids || {};
    const season = toPositiveIntOrNull(item.season ?? payload.season);
    const episode = toPositiveIntOrNull(item.episode ?? payload.episode);
    const rawType = item.type || payload.mediaType || '';
    const isEpisode = String(rawType).toLowerCase() === 'episode';
    const title = String((isEpisode ? item.showtitle || item.title : item.title || item.label || item.showtitle) || '').trim() || null;
    const result = {
      source: 'kodi',
      event: normalizeEventName(payload.method || payload.event),
      title,
      mediaType: normalizeMediaType(rawType, season, episode),
      season,
      episode,
      year: toYearOrNull(item.year ?? payload.year),
      tmdbId: parseTmdbId(ids.tmdb ?? payload.tmdbId),
      imdbId: parseImdbId(ids.imdb ?? payload.imdbId),
      watchedAt: normalizeIsoTimestamp(payload.watchedAt || payload.timestamp, nowIso),
    };
    return result.title || result.tmdbId || result.imdbId ? result : null;
  }

  // 4. Stremio format ({ source: 'stremio', videoId: 'tt0903747:1:1', meta: { ... } })
  if (
    String(payload.source || '').toLowerCase() === 'stremio' ||
    payload.stremioId !== undefined ||
    payload.videoId !== undefined ||
    payload.meta !== undefined
  ) {
    const meta = payload.meta && typeof payload.meta === 'object' ? payload.meta : {};
    const videoId = String(payload.videoId || payload.stremioId || '');
    const videoParts = videoId.split(':');
    const parsedImdbFromVideo = videoParts[0] ? parseImdbId(videoParts[0]) : null;
    const parsedSeasonFromVideo = videoParts.length >= 3 ? toPositiveIntOrNull(videoParts[1]) : null;
    const parsedEpisodeFromVideo = videoParts.length >= 3 ? toPositiveIntOrNull(videoParts[2]) : null;

    const season = toPositiveIntOrNull(payload.season ?? meta.season) ?? parsedSeasonFromVideo;
    const episode = toPositiveIntOrNull(payload.episode ?? meta.episode) ?? parsedEpisodeFromVideo;
    const title = String(payload.title || meta.name || meta.title || '').trim() || null;
    const result = {
      source: 'stremio',
      event: normalizeEventName(payload.event || payload.action),
      title,
      mediaType: normalizeMediaType(payload.mediaType || payload.type || meta.type, season, episode),
      season,
      episode,
      year: toYearOrNull(payload.year ?? meta.year ?? meta.releaseInfo),
      tmdbId: parseTmdbId(payload.tmdbId ?? meta.tmdbId),
      imdbId: parseImdbId(payload.imdbId ?? meta.imdb_id ?? meta.id) ?? parsedImdbFromVideo,
      watchedAt: normalizeIsoTimestamp(payload.watchedAt || payload.timestamp, nowIso),
    };
    return result.title || result.tmdbId || result.imdbId ? result : null;
  }

  // 5. Generic normalized Loopa scrobble payload
  const season = toPositiveIntOrNull(payload.season ?? payload.seasonNumber);
  const episode = toPositiveIntOrNull(payload.episode ?? payload.episodeNumber);
  const title = String(payload.title || payload.name || '').trim() || null;
  const result = {
    source: String(payload.source || 'loopa').trim().toLowerCase() || 'loopa',
    event: normalizeEventName(payload.event || payload.action),
    title,
    mediaType: normalizeMediaType(payload.mediaType || payload.type, season, episode),
    season,
    episode,
    year: toYearOrNull(payload.year),
    tmdbId: parseTmdbId(payload.tmdbId),
    imdbId: parseImdbId(payload.imdbId),
    watchedAt: normalizeIsoTimestamp(payload.watchedAt || payload.timestamp, nowIso),
  };

  return result.title || result.tmdbId || result.imdbId ? result : null;
}

async function parseWebhookBody(request) {
  const contentType = (request.headers.get('Content-Type') || '').toLowerCase();

  if (contentType.includes('multipart/form-data')) {
    const formData = await request.formData();
    const rawPayload = formData.get('payload');
    if (typeof rawPayload === 'string' && rawPayload.trim()) {
      return JSON.parse(rawPayload);
    }
    return null;
  }

  if (contentType.includes('application/x-www-form-urlencoded')) {
    const text = await request.text();
    const params = new URLSearchParams(text);
    const rawPayload = params.get('payload');
    if (rawPayload && rawPayload.trim()) {
      return JSON.parse(rawPayload);
    }
    return null;
  }

  const text = await request.text();
  if (!text.trim()) return null;
  return JSON.parse(text);
}

export async function handleWebhookScrobble(request, env = {}, options = {}) {
  const corsHeaders = getCorsHeaders(request);

  if (request.method !== 'POST') {
    return jsonResponse({ error: 'Method Not Allowed' }, 405, corsHeaders);
  }

  let rawPayload;
  try {
    rawPayload = await parseWebhookBody(request);
  } catch {
    return jsonResponse({ error: 'Invalid webhook payload encoding' }, 400, corsHeaders);
  }

  const normalized = normalizeScrobblePayload(rawPayload, options);
  if (!normalized) {
    return jsonResponse(
      { error: 'Invalid scrobble payload: missing title or media identifier' },
      400,
      corsHeaders
    );
  }

  return jsonResponse({ ok: true, ...normalized }, 200, corsHeaders);
}
