import test from 'node:test';
import assert from 'node:assert/strict';
import worker from '../src/index.js';
import { __clearMemoryCacheForTest } from '../src/utils/cache.js';
import {
  handleWatchProviders,
  normalizeWatchProviders,
  parseRegions,
  resolveProviderMetadata,
} from '../src/routes/providers.js';
import { handleMediaDetails } from '../src/routes/details.js';
import {
  getSyncProvidersStatus,
  handleOAuthExchange,
  handleSyncProviders,
  handleWebhookScrobble,
  normalizeScrobblePayload,
} from '../src/routes/sync.js';

const TEST_ENV = {
  TMDB_API_KEY: 'test-tmdb-key-secret-value',
  LOOPA_CLIENT_KEY: 'test-loopa-client-key',
};

test('parseRegions handles defaults, comma-separated lists, and filters invalid codes', () => {
  assert.deepEqual(parseRegions(null), ['IN']);
  assert.deepEqual(parseRegions(''), ['IN']);
  assert.deepEqual(parseRegions('in, gb ,us,INVALID,1'), ['IN', 'GB', 'US']);
  assert.deepEqual(parseRegions('IN,in,US'), ['IN', 'US']);
});

test('resolveProviderMetadata maps well-known streaming providers and Hotstar vs Disney+', () => {
  const netflix = resolveProviderMetadata(
    { provider_id: 8, provider_name: 'Netflix', logo_path: '/pbpMk2JmcoNnQwx5JGpXngfoWtp.jpg' },
    'Dune Part Two',
    'https://www.themoviedb.org/movie/693134/watch'
  );
  assert.equal(netflix.providerId, 8);
  assert.equal(netflix.androidPackage, 'com.netflix.mediaclient');
  assert.equal(netflix.webUrl, 'https://www.netflix.com/search?q=Dune%20Part%20Two');
  assert.equal(netflix.logoUrl, 'https://image.tmdb.org/t/p/w154/pbpMk2JmcoNnQwx5JGpXngfoWtp.jpg');

  const hotstar = resolveProviderMetadata(
    { provider_id: 122, provider_name: 'Disney Plus Hotstar', logo_path: '/hs.png' },
    'Shogun'
  );
  assert.equal(hotstar.androidPackage, 'in.startv.hotstar');
  assert.match(hotstar.webUrl, /hotstar\.com/);

  const unknown = resolveProviderMetadata(
    { provider_id: 99999, provider_name: 'Local Cinema App', logo_path: null },
    'Dune',
    'https://www.themoviedb.org/movie/693134/watch'
  );
  assert.equal(unknown.androidPackage, null);
  assert.equal(unknown.webUrl, 'https://www.themoviedb.org/movie/693134/watch');
  assert.equal(unknown.logoUrl, null);
});

test('normalizeWatchProviders supports region fallback to US, deduping, and merging ads into free', () => {
  const raw = {
    US: {
      link: 'https://www.themoviedb.org/movie/123/watch?locale=US',
      flatrate: [
        { provider_id: 283, provider_name: 'Crunchyroll', logo_path: '/cr.png', display_priority: 10 },
        { provider_id: 8, provider_name: 'Netflix', logo_path: '/nf.png', display_priority: 2 },
        { provider_id: 8, provider_name: 'Netflix', logo_path: '/nf.png', display_priority: 3 },
      ],
      rent: [{ provider_id: 2, provider_name: 'Apple TV', logo_path: '/atv.png', display_priority: 1 }],
      buy: [{ provider_id: 192, provider_name: 'YouTube', logo_path: '/yt.png', display_priority: 1 }],
      free: [{ provider_id: 237, provider_name: 'SonyLIV', logo_path: '/sl.png', display_priority: 5 }],
      ads: [
        { provider_id: 232, provider_name: 'ZEE5', logo_path: '/z5.png', display_priority: 2 },
        { provider_id: 237, provider_name: 'SonyLIV', logo_path: '/sl.png', display_priority: 5 },
      ],
    },
  };

  const normalized = normalizeWatchProviders(raw, {
    mediaType: 'movie',
    tmdbId: 123,
    region: 'IN',
    title: 'Inception',
  });

  assert.equal(normalized.provider, 'tmdb');
  assert.equal(normalized.tmdbId, 123);
  assert.equal(normalized.requestedRegion, 'IN');
  assert.equal(normalized.region, 'US');
  assert.equal(normalized.fallbackUsed, true);
  assert.equal(normalized.flatrate.length, 2);
  assert.equal(normalized.flatrate[0].name, 'Netflix');
  assert.equal(normalized.flatrate[1].name, 'Crunchyroll');
  assert.equal(normalized.rent[0].androidPackage, 'com.apple.atve.androidtv.appletv');
  assert.equal(normalized.buy[0].androidPackage, 'com.google.android.youtube');
  assert.equal(normalized.free.length, 2);
  assert.equal(normalized.free[0].name, 'ZEE5');
  assert.equal(normalized.free[1].name, 'SonyLIV');
});

test('handleWatchProviders validates input, fetches TMDB, and caches responses', async () => {
  __clearMemoryCacheForTest();
  let fetchCount = 0;
  const mockFetch = async () => {
    fetchCount += 1;
    return new Response(
      JSON.stringify({
        id: 693134,
        results: {
          IN: {
            link: 'https://www.themoviedb.org/movie/693134/watch?locale=IN',
            flatrate: [
              { provider_id: 119, provider_name: 'Amazon Prime Video', logo_path: '/pv.png', display_priority: 1 },
            ],
          },
        },
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  };

  const badIdRes = await handleWatchProviders(
    new Request('https://worker.example/api/media/providers?type=movie&id=abc'),
    TEST_ENV,
    null,
    { fetchImpl: mockFetch }
  );
  assert.equal(badIdRes.status, 400);

  const badTypeRes = await handleWatchProviders(
    new Request('https://worker.example/api/media/providers?type=podcast&id=693134'),
    TEST_ENV,
    null,
    { fetchImpl: mockFetch }
  );
  assert.equal(badTypeRes.status, 400);

  const reqUrl = 'https://worker.example/api/media/providers?type=movie&id=693134&region=IN&title=Dune';
  const res1 = await handleWatchProviders(new Request(reqUrl), TEST_ENV, null, { fetchImpl: mockFetch });
  assert.equal(res1.status, 200);
  assert.equal(res1.headers.get('X-Cache'), 'MISS');
  const body1 = await res1.json();
  assert.equal(body1.region, 'IN');
  assert.equal(body1.fallbackUsed, false);
  assert.equal(body1.flatrate[0].androidPackage, 'com.amazon.avod.thirdpartyclient');
  assert.equal(fetchCount, 1);

  const res2 = await handleWatchProviders(new Request(reqUrl), TEST_ENV, null, { fetchImpl: mockFetch });
  assert.equal(res2.status, 200);
  assert.equal(res2.headers.get('X-Cache'), 'HIT');
  assert.equal(fetchCount, 1);
});

test('handleMediaDetails attaches watchProviders summary for TMDB without breaking existing fields', async () => {
  __clearMemoryCacheForTest();
  const mockFetch = async (url) => {
    if (String(url).includes('/watch/providers')) {
      return new Response(
        JSON.stringify({
          results: {
            IN: {
              link: 'https://www.themoviedb.org/movie/101/watch?locale=IN',
              flatrate: [{ provider_id: 8, provider_name: 'Netflix', logo_path: '/nf.png' }],
            },
          },
        }),
        { status: 200 }
      );
    }
    return new Response(
      JSON.stringify({
        id: 101,
        title: 'Interstellar',
        release_date: '2014-11-05',
        vote_average: 8.6,
        overview: 'Space exploration.',
        genres: [{ id: 878, name: 'Science Fiction' }],
        runtime: 169,
        status: 'Released',
      }),
      { status: 200 }
    );
  };

  const res = await handleMediaDetails(
    new Request('https://worker.example/api/media/details?provider=tmdb&type=movie&id=101&region=IN'),
    TEST_ENV,
    null,
    { fetchImpl: mockFetch }
  );
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.id, 101);
  assert.equal(body.title, 'Interstellar');
  assert.equal(body.runtime, '169 min');
  assert.equal(body.watchProviders.provider, 'tmdb');
  assert.equal(body.watchProviders.region, 'IN');
  assert.equal(body.watchProviders.flatrate[0].name, 'Netflix');
});

test('GET /api/sync/providers returns booleans only, never leaks secrets, includes Trakt note', async () => {
  const env = {
    ANILIST_CLIENT_ID: 'super-secret-anilist-id',
    ANILIST_CLIENT_SECRET: 'super-secret-anilist-secret',
    MAL_CLIENT_ID: 'super-secret-mal-id',
    TMDB_API_KEY: 'super-secret-tmdb-key',
    LOOPA_CLIENT_KEY: 'super-secret-loopa-key',
  };

  const status = getSyncProvidersStatus(env);
  assert.equal(status.providers.anilist.oauthConfigured, true);
  assert.equal(status.providers.mal.oauthConfigured, true);
  assert.equal(status.providers.kitsu.oauthConfigured, false);
  assert.equal(status.providers.simkl.oauthConfigured, false);
  assert.equal(status.providers.tmdb.oauthConfigured, true);
  assert.equal(status.providers.webhook.oauthConfigured, true);
  assert.equal(status.providers.webhook.requiresAuth, true);
  assert.equal(status.trakt.liveOAuthEnabled, false);
  assert.equal(status.trakt.importSupported, true);
  assert.match(status.note, /Trakt/i);
  assert.match(status.note, /2025/);

  const res = await handleSyncProviders(new Request('https://worker.example/api/sync/providers'), env);
  assert.equal(res.status, 200);
  const rawText = await res.text();
  assert.equal(rawText.includes('super-secret'), false);
});

test('POST /api/sync/oauth/exchange returns 501 when unconfigured and exchanges tokens when configured', async () => {
  const unconfiguredRes = await handleOAuthExchange(
    new Request('https://worker.example/api/sync/oauth/exchange', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ provider: 'anilist', code: 'auth-code-123' }),
    }),
    {}
  );
  assert.equal(unconfiguredRes.status, 501);
  const unconfiguredBody = await unconfiguredRes.json();
  assert.equal(unconfiguredBody.configured, false);
  assert.equal(unconfiguredBody.provider, 'anilist');
  assert.ok(unconfiguredBody.message);

  // MAL missing PKCE codeVerifier -> 400
  const malNoPkceRes = await handleOAuthExchange(
    new Request('https://worker.example/api/sync/oauth/exchange', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ provider: 'mal', code: 'mal-code' }),
    }),
    { MAL_CLIENT_ID: 'mal-id' }
  );
  assert.equal(malNoPkceRes.status, 400);

  // MAL configured with PKCE succeeds using form-urlencoded body
  let capturedUrl = '';
  let capturedBody = '';
  let capturedContentType = '';
  const mockFetch = async (url, init) => {
    capturedUrl = String(url);
    capturedBody = String(init.body || '');
    capturedContentType = init.headers['Content-Type'];
    return new Response(
      JSON.stringify({
        access_token: 'mal-access-tok',
        refresh_token: 'mal-refresh-tok',
        token_type: 'Bearer',
        expires_in: 3600,
      }),
      { status: 200 }
    );
  };

  const malOkRes = await handleOAuthExchange(
    new Request('https://worker.example/api/sync/oauth/exchange', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        provider: 'mal',
        code: 'mal-code-999',
        codeVerifier: 'pkce-verifier-xyz',
        redirectUri: 'app://loopa.sync/callback?provider=mal',
      }),
    }),
    { MAL_CLIENT_ID: 'mal-client-1', MAL_CLIENT_SECRET: 'mal-secret-1' },
    { fetchImpl: mockFetch }
  );
  assert.equal(malOkRes.status, 200);
  assert.equal(capturedUrl, 'https://myanimelist.net/v1/oauth2/token');
  assert.equal(capturedContentType, 'application/x-www-form-urlencoded');
  assert.match(capturedBody, /code_verifier=pkce-verifier-xyz/);
  const malBody = await malOkRes.json();
  assert.equal(malBody.configured, true);
  assert.equal(malBody.accessToken, 'mal-access-tok');
  assert.equal(malBody.refreshToken, 'mal-refresh-tok');
  assert.equal(malBody.expiresIn, 3600);
});

test('POST /api/webhook/scrobble normalizes Jellyfin, Kodi, Plex (JSON & multipart), and Stremio payloads', async () => {
  const fixedNow = '2026-12-29T12:00:00.000Z';

  // Jellyfin PlaybackStop completed
  const jf = normalizeScrobblePayload(
    {
      NotificationType: 'PlaybackStop',
      PlayedToCompletion: true,
      ItemType: 'Episode',
      SeriesName: 'Severance',
      SeasonNumber: 2,
      EpisodeNumber: 3,
      Year: 2025,
      Provider_tmdb: '95396',
      Provider_imdb: 'tt11280740',
    },
    { nowIso: fixedNow }
  );
  assert.deepEqual(jf, {
    source: 'jellyfin',
    event: 'scrobble',
    title: 'Severance',
    mediaType: 'tv',
    season: 2,
    episode: 3,
    year: 2025,
    tmdbId: 95396,
    imdbId: 'tt11280740',
    watchedAt: fixedNow,
  });

  // Kodi JSON-RPC Player.OnPlay
  const kodi = normalizeScrobblePayload(
    {
      method: 'Player.OnPlay',
      params: {
        data: {
          item: {
            type: 'episode',
            showtitle: 'Dark',
            season: 1,
            episode: 4,
            year: 2017,
            uniqueid: { tmdb: '70523', imdb: 'tt5753856' },
          },
        },
      },
    },
    { nowIso: fixedNow }
  );
  assert.deepEqual(kodi, {
    source: 'kodi',
    event: 'start',
    title: 'Dark',
    mediaType: 'tv',
    season: 1,
    episode: 4,
    year: 2017,
    tmdbId: 70523,
    imdbId: 'tt5753856',
    watchedAt: fixedNow,
  });

  // Plex multipart/form-data webhook
  const form = new FormData();
  form.set(
    'payload',
    JSON.stringify({
      event: 'media.scrobble',
      Metadata: {
        type: 'movie',
        title: 'Oppenheimer',
        year: 2023,
        lastViewedAt: 1700000000,
        Guid: [{ id: 'imdb://tt15398776' }, { id: 'tmdb://872585' }],
      },
    })
  );
  const plexRes = await handleWebhookScrobble(
    new Request('https://worker.example/api/webhook/scrobble', {
      method: 'POST',
      body: form,
    }),
    TEST_ENV,
    { nowIso: fixedNow }
  );
  assert.equal(plexRes.status, 200);
  const plexBody = await plexRes.json();
  assert.equal(plexBody.ok, true);
  assert.equal(plexBody.source, 'plex');
  assert.equal(plexBody.event, 'scrobble');
  assert.equal(plexBody.title, 'Oppenheimer');
  assert.equal(plexBody.mediaType, 'movie');
  assert.equal(plexBody.year, 2023);
  assert.equal(plexBody.tmdbId, 872585);
  assert.equal(plexBody.imdbId, 'tt15398776');
  assert.equal(plexBody.watchedAt, new Date(1700000000 * 1000).toISOString());

  // Stremio videoId parsing
  const stremio = normalizeScrobblePayload(
    {
      source: 'stremio',
      event: 'watched',
      videoId: 'tt0903747:1:5',
      meta: { type: 'series', name: 'Breaking Bad', releaseInfo: '2008-2013' },
    },
    { nowIso: fixedNow }
  );
  assert.deepEqual(stremio, {
    source: 'stremio',
    event: 'scrobble',
    title: 'Breaking Bad',
    mediaType: 'tv',
    season: 1,
    episode: 5,
    year: 2008,
    tmdbId: null,
    imdbId: 'tt0903747',
    watchedAt: fixedNow,
  });

  // Invalid empty payload -> 400
  const invalidRes = await handleWebhookScrobble(
    new Request('https://worker.example/api/webhook/scrobble', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ event: 'media.scrobble' }),
    }),
    TEST_ENV
  );
  assert.equal(invalidRes.status, 400);
});

test('worker router enforces auth on new endpoints and serves authorized requests', async () => {
  const unauthProviders = await worker.fetch(
    new Request('https://worker.example/api/sync/providers'),
    TEST_ENV,
    null
  );
  assert.equal(unauthProviders.status, 403);

  const authProviders = await worker.fetch(
    new Request('https://worker.example/api/sync/providers', {
      headers: { 'X-Loopa-Client-Key': TEST_ENV.LOOPA_CLIENT_KEY },
    }),
    TEST_ENV,
    null
  );
  assert.equal(authProviders.status, 200);

  const wrongMethod = await worker.fetch(
    new Request('https://worker.example/api/webhook/scrobble', {
      method: 'GET',
      headers: { 'X-Loopa-Client-Key': TEST_ENV.LOOPA_CLIENT_KEY },
    }),
    TEST_ENV,
    null
  );
  assert.equal(wrongMethod.status, 405);
});
