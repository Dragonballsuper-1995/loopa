import test from 'node:test';
import assert from 'node:assert/strict';
import {
  authorizeRequest,
  checkRateLimit,
  createRateLimitResponse,
  handleTurnstileExchange,
  signHs256Jwt,
} from '../src/utils/auth.js';

const JWT_SECRET = 'test-supabase-jwt-secret-value-123456';
const SESSION_SECRET = 'test-turnstile-session-secret-654321';
const LEGACY_KEY = 'loopa_test_legacy_key_2026';
const ISSUER = 'https://example.supabase.co/auth/v1';

function makeRequest(url, headers = {}) {
  return new Request(url, { headers });
}

test('valid HS256 Supabase JWT is accepted', async () => {
  const nowMs = 1_700_000_000_000;
  const nowSec = Math.floor(nowMs / 1000);
  const token = await signHs256Jwt(
    {
      sub: 'user-123',
      iss: ISSUER,
      iat: nowSec - 10,
      exp: nowSec + 300,
    },
    JWT_SECRET
  );

  const req = makeRequest('https://worker.example/api/search/fast?q=dune', {
    Authorization: `Bearer ${token}`,
  });
  const res = await authorizeRequest(
    req,
    {
      SUPABASE_JWT_SECRET: JWT_SECRET,
      SUPABASE_JWT_ISSUER: ISSUER,
      LOOPA_CLIENT_KEY: LEGACY_KEY,
    },
    { nowMs }
  );

  assert.equal(res.ok, true);
  assert.equal(res.mode, 'supabase_jwt');
  assert.equal(res.sub, 'user-123');
});

test('expired HS256 JWT is rejected with 401 (even if legacy key is also sent)', async () => {
  const nowMs = 1_700_000_000_000;
  const nowSec = Math.floor(nowMs / 1000);
  const token = await signHs256Jwt(
    {
      sub: 'user-123',
      iss: ISSUER,
      iat: nowSec - 600,
      exp: nowSec - 120,
    },
    JWT_SECRET
  );

  const req = makeRequest('https://worker.example/api/search/fast?q=dune', {
    Authorization: `Bearer ${token}`,
    'X-Loopa-Client-Key': LEGACY_KEY,
  });
  const res = await authorizeRequest(
    req,
    {
      SUPABASE_JWT_SECRET: JWT_SECRET,
      SUPABASE_JWT_ISSUER: ISSUER,
      LOOPA_CLIENT_KEY: LEGACY_KEY,
    },
    { nowMs }
  );

  assert.equal(res.ok, false);
  assert.equal(res.status, 401);
  assert.match(res.error, /expired/i);
});

test('bad-signature HS256 JWT is rejected with 401', async () => {
  const nowMs = 1_700_000_000_000;
  const nowSec = Math.floor(nowMs / 1000);
  const token = await signHs256Jwt(
    {
      sub: 'user-123',
      iss: ISSUER,
      exp: nowSec + 300,
    },
    'wrong-secret-key'
  );

  const req = makeRequest('https://worker.example/api/search/semantic?q=noir', {
    Authorization: `Bearer ${token}`,
  });
  const res = await authorizeRequest(
    req,
    {
      SUPABASE_JWT_SECRET: JWT_SECRET,
      LOOPA_CLIENT_KEY: LEGACY_KEY,
    },
    { nowMs }
  );

  assert.equal(res.ok, false);
  assert.equal(res.status, 401);
  assert.match(res.error, /signature/i);
});

test('wrong issuer or future nbf JWT is rejected with 401', async () => {
  const nowMs = 1_700_000_000_000;
  const nowSec = Math.floor(nowMs / 1000);

  const badIss = await signHs256Jwt(
    { sub: 'u1', iss: 'https://evil.example', exp: nowSec + 300 },
    JWT_SECRET
  );
  const resIss = await authorizeRequest(
    makeRequest('https://worker.example/api/search/fast?q=a', { Authorization: `Bearer ${badIss}` }),
    { SUPABASE_JWT_SECRET: JWT_SECRET, SUPABASE_JWT_ISSUER: ISSUER },
    { nowMs }
  );
  assert.equal(resIss.ok, false);
  assert.equal(resIss.status, 401);

  const futureNbf = await signHs256Jwt(
    { sub: 'u1', iss: ISSUER, nbf: nowSec + 120, exp: nowSec + 600 },
    JWT_SECRET
  );
  const resNbf = await authorizeRequest(
    makeRequest('https://worker.example/api/search/fast?q=a', { Authorization: `Bearer ${futureNbf}` }),
    { SUPABASE_JWT_SECRET: JWT_SECRET, SUPABASE_JWT_ISSUER: ISSUER },
    { nowMs }
  );
  assert.equal(resNbf.ok, false);
  assert.equal(resNbf.status, 401);
});

test('legacy X-Loopa-Client-Key is accepted when no JWT/Turnstile is sent', async () => {
  const req = makeRequest('https://worker.example/api/search/fast?q=dune', {
    'X-Loopa-Client-Key': LEGACY_KEY,
  });
  const res = await authorizeRequest(req, {
    SUPABASE_JWT_SECRET: JWT_SECRET,
    LOOPA_CLIENT_KEY: LEGACY_KEY,
  });

  assert.equal(res.ok, true);
  assert.equal(res.mode, 'legacy_client_key');
});

test('missing auth and ?k= query secret are rejected with 403', async () => {
  const env = {
    SUPABASE_JWT_SECRET: JWT_SECRET,
    LOOPA_CLIENT_KEY: LEGACY_KEY,
  };

  const missing = await authorizeRequest(
    makeRequest('https://worker.example/api/search/fast?q=dune'),
    env
  );
  assert.equal(missing.ok, false);
  assert.equal(missing.status, 403);

  const queryKey = await authorizeRequest(
    makeRequest(`https://worker.example/api/search/fast?q=dune&k=${LEGACY_KEY}`),
    env
  );
  assert.equal(queryKey.ok, false);
  assert.equal(queryKey.status, 403);
});

test('zero-downtime fallback accepts legacy key if Bearer sent before SUPABASE_JWT_SECRET is set', async () => {
  const req = makeRequest('https://worker.example/api/search/fast?q=dune', {
    Authorization: 'Bearer not-verified-yet',
    'X-Loopa-Client-Key': LEGACY_KEY,
  });
  const res = await authorizeRequest(req, { LOOPA_CLIENT_KEY: LEGACY_KEY });
  assert.equal(res.ok, true);
  assert.equal(res.mode, 'legacy_client_key');
});

test('Turnstile exchange mints short-lived session token accepted by authorizeRequest', async () => {
  const nowMs = 1_700_000_000_000;
  const mockFetch = async () => new Response(JSON.stringify({ success: true }), { status: 200 });
  const env = {
    TURNSTILE_SECRET_KEY: 'cf-turnstile-secret',
    SESSION_SECRET: SESSION_SECRET,
    ALLOW_LEGACY_CLIENT_KEY: 'false',
  };

  const exchangeReq = new Request('https://worker.example/api/auth/turnstile', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'CF-Connecting-IP': '203.0.113.9' },
    body: JSON.stringify({ token: 'good-turnstile-token' }),
  });
  const exchangeRes = await handleTurnstileExchange(exchangeReq, env, {}, { nowMs, fetchImpl: mockFetch });
  assert.equal(exchangeRes.status, 200);
  const body = await exchangeRes.json();
  assert.equal(body.ok, true);
  assert.ok(body.token);

  const apiReq = makeRequest('https://worker.example/api/search/fast?q=dune', {
    'X-Loopa-Session': body.token,
  });
  const authRes = await authorizeRequest(apiReq, env, { nowMs });
  assert.equal(authRes.ok, true);
  assert.equal(authRes.mode, 'turnstile_session');
});

test('burst rate limiter allows up to limit and returns 429 with Retry-After', async () => {
  const store = new Map();
  const env = {
    RATE_LIMIT_SEMANTIC_MAX: '3',
    RATE_LIMIT_WINDOW_SEC: '60',
  };
  const nowMs = 1_700_000_000_000;
  const req = makeRequest('https://worker.example/api/search/semantic?q=sci-fi', {
    'CF-Connecting-IP': '198.51.100.7',
  });

  for (let i = 0; i < 3; i++) {
    const rl = checkRateLimit(req, env, 'semantic', { nowMs, store });
    assert.equal(rl.allowed, true);
  }

  const blocked = checkRateLimit(req, env, 'semantic', { nowMs: nowMs + 5000, store });
  assert.equal(blocked.allowed, false);
  assert.equal(blocked.remaining, 0);
  assert.equal(blocked.retryAfter, 55);

  const resp = createRateLimitResponse(blocked, { 'Access-Control-Allow-Origin': 'https://loopa.app' });
  assert.equal(resp.status, 429);
  assert.equal(resp.headers.get('Retry-After'), '55');
  assert.equal(resp.headers.get('X-RateLimit-Limit'), '3');

  // After window expires, requests are allowed again
  const reset = checkRateLimit(req, env, 'semantic', { nowMs: nowMs + 61_000, store });
  assert.equal(reset.allowed, true);
  assert.equal(reset.remaining, 2);
});
