import test from 'node:test';
import assert from 'node:assert/strict';
import {
  authorizeRequest,
  checkRateLimit,
  clearJwksCache,
  createRateLimitResponse,
  handleTurnstileExchange,
  signHs256Jwt,
  verifyEs256JwtWithJwks,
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

async function generateEs256Pair(kid) {
  const pair = await crypto.subtle.generateKey(
    { name: 'ECDSA', namedCurve: 'P-256' },
    true,
    ['sign', 'verify']
  );
  const pubJwk = await crypto.subtle.exportKey('jwk', pair.publicKey);
  return {
    privateKey: pair.privateKey,
    pubJwk: { ...pubJwk, kid, alg: 'ES256', use: 'sig' },
  };
}

function b64Url(input) {
  const bytes = input instanceof Uint8Array ? input : new TextEncoder().encode(input);
  let bin = '';
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
}

async function signEs256Jwt(payload, privateKey, kid) {
  const headerB64 = b64Url(JSON.stringify({ alg: 'ES256', typ: 'JWT', kid }));
  const payloadB64 = b64Url(JSON.stringify(payload));
  const input = `${headerB64}.${payloadB64}`;
  const sig = await crypto.subtle.sign(
    { name: 'ECDSA', hash: 'SHA-256' },
    privateKey,
    new TextEncoder().encode(input)
  );
  return `${input}.${b64Url(new Uint8Array(sig))}`;
}

test('ES256 JWKS verifies valid token, rejects expired/wrong-iss/bad-sig, and refreshes on kid rotation', async () => {
  clearJwksCache();
  const jwksUrl = 'https://jwks.example/auth/v1/.well-known/jwks.json';
  const issuer = 'https://jwks.example/auth/v1';
  const nowMs = 1_700_000_000_000;
  const nowSec = Math.floor(nowMs / 1000);

  const key1 = await generateEs256Pair('kid-1');
  const key2 = await generateEs256Pair('kid-2');
  let activeKeys = [key1.pubJwk];
  let fetchCount = 0;
  const mockFetch = async () => {
    fetchCount += 1;
    return new Response(JSON.stringify({ keys: activeKeys }), { status: 200 });
  };
  const env = {
    SUPABASE_JWKS_URL: jwksUrl,
    SUPABASE_JWT_ISSUER: issuer,
    ALLOW_LEGACY_CLIENT_KEY: 'false',
  };

  // Valid token
  const validJwt = await signEs256Jwt({ iss: issuer, sub: 'user-es256', exp: nowSec + 300 }, key1.privateKey, 'kid-1');
  const ok = await authorizeRequest(
    makeRequest('https://worker.example/api/search/fast?q=dune', { Authorization: `Bearer ${validJwt}` }),
    env,
    { nowMs, fetchImpl: mockFetch }
  );
  assert.equal(ok.ok, true);
  assert.equal(ok.mode, 'supabase_jwt_es256');
  assert.equal(ok.sub, 'user-es256');
  assert.equal(fetchCount, 1);

  // Cached hit does not refetch
  const okCached = await verifyEs256JwtWithJwks(validJwt, jwksUrl, { nowMs, issuer, fetchImpl: mockFetch });
  assert.equal(okCached.ok, true);
  assert.equal(fetchCount, 1);

  // Expired rejected 401
  const expiredJwt = await signEs256Jwt({ iss: issuer, sub: 'u', exp: nowSec - 120 }, key1.privateKey, 'kid-1');
  const expRes = await verifyEs256JwtWithJwks(expiredJwt, jwksUrl, { nowMs, issuer, fetchImpl: mockFetch });
  assert.equal(expRes.ok, false);
  assert.equal(expRes.status, 401);

  // Wrong issuer rejected 401
  const wrongIssJwt = await signEs256Jwt({ iss: 'https://evil.example', sub: 'u', exp: nowSec + 300 }, key1.privateKey, 'kid-1');
  const issRes = await verifyEs256JwtWithJwks(wrongIssJwt, jwksUrl, { nowMs, issuer, fetchImpl: mockFetch });
  assert.equal(issRes.ok, false);
  assert.equal(issRes.status, 401);

  // Bad signature (signed with key2 claiming kid-1) rejected 401
  const badSigJwt = await signEs256Jwt({ iss: issuer, sub: 'u', exp: nowSec + 300 }, key2.privateKey, 'kid-1');
  const badRes = await verifyEs256JwtWithJwks(badSigJwt, jwksUrl, { nowMs, issuer, fetchImpl: mockFetch });
  assert.equal(badRes.ok, false);
  assert.equal(badRes.status, 401);

  // Key rotation triggers forced JWKS refresh on unknown kid-2 and succeeds
  activeKeys = [key2.pubJwk];
  const rotatedJwt = await signEs256Jwt({ iss: issuer, sub: 'user-rotated', exp: nowSec + 300 }, key2.privateKey, 'kid-2');
  const rotRes = await verifyEs256JwtWithJwks(rotatedJwt, jwksUrl, { nowMs, issuer, fetchImpl: mockFetch });
  assert.equal(rotRes.ok, true);
  assert.equal(rotRes.payload.sub, 'user-rotated');
  assert.equal(fetchCount, 2);
});
