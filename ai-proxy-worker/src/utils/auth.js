const encoder = new TextEncoder();
const decoder = new TextDecoder();

const TURNSTILE_VERIFY_URL = 'https://challenges.cloudflare.com/turnstile/v0/siteverify';
const TURNSTILE_ISSUER = 'loopa-turnstile';
const DEFAULT_CLOCK_SKEW_SEC = 30;
const DEFAULT_SESSION_TTL_SEC = 3600;
const DEFAULT_WINDOW_SEC = 60;
const DEFAULT_JWKS_TTL_MS = 60 * 60 * 1000;
const MAX_RATE_LIMIT_KEYS = 2000;

const jwksCache = new Map();

function peekUnverifiedHeader(token) {
  try {
    const parts = String(token || '').split('.');
    if (parts.length !== 3) return null;
    return decodeJsonSegment(parts[0]);
  } catch {
    return null;
  }
}

async function fetchJwksKeys(jwksUrl, { forceRefresh = false, nowMs = Date.now(), fetchImpl = fetch } = {}) {
  const cached = jwksCache.get(jwksUrl);
  if (!forceRefresh && cached && nowMs - cached.fetchedAt < DEFAULT_JWKS_TTL_MS) {
    return cached.keys;
  }
  const res = await fetchImpl(jwksUrl, { headers: { Accept: 'application/json' } });
  if (!res.ok) {
    if (cached) return cached.keys;
    throw new Error(`JWKS fetch failed (${res.status})`);
  }
  const data = await res.json();
  const keys = Array.isArray(data?.keys) ? data.keys : [];
  jwksCache.set(jwksUrl, { keys, fetchedAt: nowMs });
  return keys;
}

export function clearJwksCache() {
  jwksCache.clear();
}

export async function verifyEs256JwtWithJwks(token, jwksUrl, options = {}) {
  const {
    nowMs = Date.now(),
    issuer = null,
    clockSkewSec = DEFAULT_CLOCK_SKEW_SEC,
    fetchImpl = fetch,
  } = options;

  if (!token || typeof token !== 'string') {
    return { ok: false, status: 401, error: 'Missing JWT token' };
  }
  if (!jwksUrl || typeof jwksUrl !== 'string') {
    return { ok: false, status: 401, error: 'JWKS URL not configured' };
  }

  const parts = token.trim().split('.');
  if (parts.length !== 3 || parts.some((p) => !p)) {
    return { ok: false, status: 401, error: 'Malformed JWT token' };
  }

  const [headerB64, payloadB64, sigB64] = parts;
  let header;
  let payload;
  let sigBytes;
  try {
    header = decodeJsonSegment(headerB64);
    payload = decodeJsonSegment(payloadB64);
    sigBytes = base64UrlDecodeToBytes(sigB64);
  } catch {
    return { ok: false, status: 401, error: 'Invalid JWT encoding' };
  }

  if (!header || header.alg !== 'ES256') {
    return { ok: false, status: 401, error: 'Unsupported JWT algorithm' };
  }
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) {
    return { ok: false, status: 401, error: 'Invalid JWT payload' };
  }

  let keys;
  try {
    keys = await fetchJwksKeys(jwksUrl, { nowMs, fetchImpl });
  } catch {
    return { ok: false, status: 401, error: 'Unable to load JWKS keys' };
  }

  const findMatchingJwk = (list) =>
    list.find(
      (k) =>
        k &&
        k.kty === 'EC' &&
        k.crv === 'P-256' &&
        (!header.kid || k.kid === header.kid)
    );

  let jwk = findMatchingJwk(keys);
  if (!jwk && header.kid) {
    try {
      keys = await fetchJwksKeys(jwksUrl, { forceRefresh: true, nowMs, fetchImpl });
      jwk = findMatchingJwk(keys);
    } catch {
      return { ok: false, status: 401, error: 'Unable to refresh JWKS keys' };
    }
  }
  if (!jwk) {
    return { ok: false, status: 401, error: 'Signing key not found in JWKS' };
  }

  try {
    const publicKey = await crypto.subtle.importKey(
      'jwk',
      jwk,
      { name: 'ECDSA', namedCurve: 'P-256' },
      false,
      ['verify']
    );
    const signingInput = encoder.encode(`${headerB64}.${payloadB64}`);
    const valid = await crypto.subtle.verify(
      { name: 'ECDSA', hash: 'SHA-256' },
      publicKey,
      sigBytes,
      signingInput
    );
    if (!valid) {
      return { ok: false, status: 401, error: 'Invalid JWT signature' };
    }
  } catch {
    return { ok: false, status: 401, error: 'JWT signature verification failed' };
  }

  const nowSec = Math.floor(nowMs / 1000);
  if (payload.exp !== undefined) {
    if (typeof payload.exp !== 'number' || !Number.isFinite(payload.exp)) {
      return { ok: false, status: 401, error: 'Invalid JWT exp claim' };
    }
    if (nowSec - clockSkewSec >= payload.exp) {
      return { ok: false, status: 401, error: 'JWT token expired' };
    }
  }
  if (payload.nbf !== undefined) {
    if (typeof payload.nbf !== 'number' || !Number.isFinite(payload.nbf)) {
      return { ok: false, status: 401, error: 'Invalid JWT nbf claim' };
    }
    if (nowSec + clockSkewSec < payload.nbf) {
      return { ok: false, status: 401, error: 'JWT token not yet valid' };
    }
  }
  if (issuer) {
    const expectedIss = String(issuer).replace(/\/+$/, '');
    const actualIss = typeof payload.iss === 'string' ? payload.iss.replace(/\/+$/, '') : '';
    if (actualIss !== expectedIss) {
      return { ok: false, status: 401, error: 'Invalid JWT issuer' };
    }
  }

  return { ok: true, payload };
}

const DEFAULT_BUCKET_LIMITS = {
  semantic: 12,
  recommendations: 12,
  fast: 60,
  turnstile: 10,
};

const defaultRateLimitStore = new Map();

function base64UrlEncodeBytes(bytes) {
  let binary = '';
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
}

function base64UrlDecodeToBytes(str) {
  if (typeof str !== 'string' || str.length === 0) {
    throw new Error('Invalid base64url input');
  }
  const normalized = str.replace(/-/g, '+').replace(/_/g, '/');
  const padLen = (4 - (normalized.length % 4)) % 4;
  const padded = normalized + '='.repeat(padLen);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function decodeJsonSegment(segment) {
  const bytes = base64UrlDecodeToBytes(segment);
  return JSON.parse(decoder.decode(bytes));
}

export function constantTimeEqual(a, b) {
  const aBytes = encoder.encode(String(a ?? ''));
  const bBytes = encoder.encode(String(b ?? ''));
  const maxLen = Math.max(aBytes.length, bBytes.length);
  let diff = aBytes.length ^ bBytes.length;
  for (let i = 0; i < maxLen; i++) {
    diff |= (aBytes[i] || 0) ^ (bBytes[i] || 0);
  }
  return diff === 0;
}

async function importHmacKey(secret, usages) {
  return crypto.subtle.importKey(
    'raw',
    encoder.encode(secret),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    usages
  );
}

export async function signHs256Jwt(payload, secret) {
  if (!secret || typeof secret !== 'string') {
    throw new Error('Missing HMAC secret for JWT signing');
  }
  const headerB64 = base64UrlEncodeBytes(encoder.encode(JSON.stringify({ alg: 'HS256', typ: 'JWT' })));
  const payloadB64 = base64UrlEncodeBytes(encoder.encode(JSON.stringify(payload)));
  const signingInput = `${headerB64}.${payloadB64}`;
  const key = await importHmacKey(secret, ['sign']);
  const signature = await crypto.subtle.sign('HMAC', key, encoder.encode(signingInput));
  return `${signingInput}.${base64UrlEncodeBytes(new Uint8Array(signature))}`;
}

export async function verifyHs256Jwt(token, secret, options = {}) {
  const {
    nowMs = Date.now(),
    issuer = null,
    clockSkewSec = DEFAULT_CLOCK_SKEW_SEC,
  } = options;

  if (!token || typeof token !== 'string') {
    return { ok: false, status: 401, error: 'Missing JWT token' };
  }
  if (!secret || typeof secret !== 'string') {
    return { ok: false, status: 401, error: 'JWT verification secret not configured' };
  }

  const parts = token.trim().split('.');
  if (parts.length !== 3 || parts.some((p) => !p)) {
    return { ok: false, status: 401, error: 'Malformed JWT token' };
  }

  const [headerB64, payloadB64, sigB64] = parts;

  let header;
  let payload;
  let sigBytes;
  try {
    header = decodeJsonSegment(headerB64);
    payload = decodeJsonSegment(payloadB64);
    sigBytes = base64UrlDecodeToBytes(sigB64);
  } catch {
    return { ok: false, status: 401, error: 'Invalid JWT encoding' };
  }

  if (!header || header.alg !== 'HS256') {
    return { ok: false, status: 401, error: 'Unsupported JWT algorithm' };
  }
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) {
    return { ok: false, status: 401, error: 'Invalid JWT payload' };
  }

  try {
    const key = await importHmacKey(secret, ['verify']);
    const signingInput = encoder.encode(`${headerB64}.${payloadB64}`);
    const valid = await crypto.subtle.verify('HMAC', key, sigBytes, signingInput);
    if (!valid) {
      return { ok: false, status: 401, error: 'Invalid JWT signature' };
    }
  } catch {
    return { ok: false, status: 401, error: 'JWT signature verification failed' };
  }

  const nowSec = Math.floor(nowMs / 1000);

  if (payload.exp !== undefined) {
    if (typeof payload.exp !== 'number' || !Number.isFinite(payload.exp)) {
      return { ok: false, status: 401, error: 'Invalid JWT exp claim' };
    }
    if (nowSec - clockSkewSec >= payload.exp) {
      return { ok: false, status: 401, error: 'JWT token expired' };
    }
  }

  if (payload.nbf !== undefined) {
    if (typeof payload.nbf !== 'number' || !Number.isFinite(payload.nbf)) {
      return { ok: false, status: 401, error: 'Invalid JWT nbf claim' };
    }
    if (nowSec + clockSkewSec < payload.nbf) {
      return { ok: false, status: 401, error: 'JWT token not yet valid' };
    }
  }

  if (issuer) {
    const expectedIss = String(issuer).replace(/\/+$/, '');
    const actualIss = typeof payload.iss === 'string' ? payload.iss.replace(/\/+$/, '') : '';
    if (actualIss !== expectedIss) {
      return { ok: false, status: 401, error: 'Invalid JWT issuer' };
    }
  }

  return { ok: true, payload };
}

function peekUnverifiedIssuer(token) {
  try {
    const parts = String(token || '').split('.');
    if (parts.length !== 3) return null;
    const payload = decodeJsonSegment(parts[1]);
    return typeof payload?.iss === 'string' ? payload.iss : null;
  } catch {
    return null;
  }
}

export async function verifyTurnstileToken(token, secret, remoteIp = null, fetchImpl = fetch) {
  if (!token || typeof token !== 'string' || !secret) {
    return { ok: false, errorCodes: ['missing-input-response'] };
  }

  const form = new URLSearchParams();
  form.set('secret', secret);
  form.set('response', token.trim());
  if (remoteIp && remoteIp !== 'unknown') {
    form.set('remoteip', remoteIp);
  }

  try {
    const res = await fetchImpl(TURNSTILE_VERIFY_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: form.toString(),
    });
    if (!res.ok) {
      return { ok: false, errorCodes: [`http-${res.status}`] };
    }
    const data = await res.json();
    return {
      ok: data?.success === true,
      errorCodes: Array.isArray(data?.['error-codes']) ? data['error-codes'] : [],
    };
  } catch {
    return { ok: false, errorCodes: ['siteverify-network-error'] };
  }
}

export function getClientIp(request) {
  if (!request?.headers) return 'unknown';
  const cfIp = request.headers.get('CF-Connecting-IP');
  if (cfIp && cfIp.trim()) return cfIp.trim();
  const forwarded = request.headers.get('X-Forwarded-For');
  if (forwarded && forwarded.trim()) {
    return forwarded.split(',')[0].trim() || 'unknown';
  }
  return 'unknown';
}

export async function handleTurnstileExchange(request, env, corsHeaders = {}, options = {}) {
  const { nowMs = Date.now(), fetchImpl = fetch } = options;

  if (request.method !== 'POST') {
    return new Response(JSON.stringify({ error: 'Method Not Allowed' }), {
      status: 405,
      headers: { 'Content-Type': 'application/json', ...corsHeaders },
    });
  }

  if (!env?.TURNSTILE_SECRET_KEY) {
    return new Response(JSON.stringify({ error: 'Turnstile is not configured' }), {
      status: 503,
      headers: { 'Content-Type': 'application/json', ...corsHeaders },
    });
  }

  let token = request.headers.get('X-Turnstile-Token') || '';
  if (!token) {
    try {
      const body = await request.json();
      token = typeof body?.token === 'string' ? body.token : '';
    } catch {
      token = '';
    }
  }

  if (!token.trim()) {
    return new Response(JSON.stringify({ error: 'Missing Turnstile token' }), {
      status: 400,
      headers: { 'Content-Type': 'application/json', ...corsHeaders },
    });
  }

  const verification = await verifyTurnstileToken(
    token,
    env.TURNSTILE_SECRET_KEY,
    getClientIp(request),
    fetchImpl
  );

  if (!verification.ok) {
    return new Response(JSON.stringify({ error: 'Turnstile verification failed', codes: verification.errorCodes }), {
      status: 403,
      headers: { 'Content-Type': 'application/json', ...corsHeaders },
    });
  }

  const sessionSecret = env.SESSION_SECRET || env.SUPABASE_JWT_SECRET;
  const ttlSec = Math.max(60, Number(env.SESSION_TTL_SEC) || DEFAULT_SESSION_TTL_SEC);
  let sessionToken = null;
  if (sessionSecret) {
    const nowSec = Math.floor(nowMs / 1000);
    sessionToken = await signHs256Jwt(
      {
        iss: TURNSTILE_ISSUER,
        sub: 'guest',
        iat: nowSec,
        exp: nowSec + ttlSec,
      },
      sessionSecret
    );
  }

  return new Response(
    JSON.stringify({
      ok: true,
      verified: true,
      token: sessionToken,
      expiresIn: sessionToken ? ttlSec : null,
    }),
    {
      status: 200,
      headers: {
        'Content-Type': 'application/json',
        'Cache-Control': 'no-store',
        ...corsHeaders,
      },
    }
  );
}

/**
 * Dual-mode request authorization:
 * 1. Verifies `Authorization: Bearer <supabase-jwt>` (HS256 via env.SUPABASE_JWT_SECRET)
 *    or Turnstile session token (env.SESSION_SECRET / env.SUPABASE_JWT_SECRET).
 * 2. Verifies `X-Loopa-Session` Turnstile session token when present.
 * 3. Verifies `X-Turnstile-Token` directly when env.TURNSTILE_SECRET_KEY is configured.
 * 4. Falls back cleanly to legacy `X-Loopa-Client-Key` (constant-time compare) for zero-downtime rollout.
 * Never accepts `?k=` query secrets.
 */
export async function authorizeRequest(request, env = {}, options = {}) {
  const { nowMs = Date.now(), fetchImpl = fetch } = options;

  // 1. Authorization: Bearer <jwt>
  const authHeader = request.headers.get('Authorization') || '';
  const bearerMatch = /^Bearer\s+(\S+)$/i.exec(authHeader.trim());
  if (bearerMatch) {
    const token = bearerMatch[1];
    const claimedIss = peekUnverifiedIssuer(token);
    const sessionSecret = env.SESSION_SECRET || env.SUPABASE_JWT_SECRET;

    // If token claims to be a Turnstile session token and we have a session secret, verify it strictly
    if (claimedIss === TURNSTILE_ISSUER && sessionSecret) {
      const res = await verifyHs256Jwt(token, sessionSecret, {
        nowMs,
        issuer: TURNSTILE_ISSUER,
      });
      if (res.ok) {
        return { ok: true, mode: 'turnstile_session', sub: res.payload.sub || 'guest', claims: res.payload };
      }
      return { ok: false, status: 401, error: res.error };
    }

    // If token uses ES256 and Supabase JWKS URL is configured, verify strictly via public JWKS
    const claimedHeader = peekUnverifiedHeader(token);
    if (claimedHeader?.alg === 'ES256' && env.SUPABASE_JWKS_URL) {
      const res = await verifyEs256JwtWithJwks(token, env.SUPABASE_JWKS_URL, {
        nowMs,
        issuer: env.SUPABASE_JWT_ISSUER || null,
        fetchImpl,
      });
      if (res.ok) {
        return { ok: true, mode: 'supabase_jwt_es256', sub: res.payload.sub || null, claims: res.payload };
      }
      return { ok: false, status: 401, error: res.error };
    }

    // If Supabase HS256 JWT verification secret is configured, enforce strict verification (no silent fallback)
    if (env.SUPABASE_JWT_SECRET) {
      const res = await verifyHs256Jwt(token, env.SUPABASE_JWT_SECRET, {
        nowMs,
        issuer: env.SUPABASE_JWT_ISSUER || null,
      });
      if (res.ok) {
        return { ok: true, mode: 'supabase_jwt', sub: res.payload.sub || null, claims: res.payload };
      }
      return { ok: false, status: 401, error: res.error };
    }

    // If JWKS URL is configured but token alg is neither ES256 nor HS256 (with secret), reject strictly
    if (env.SUPABASE_JWKS_URL) {
      return { ok: false, status: 401, error: 'Unsupported JWT algorithm' };
    }

    // Zero-downtime transition: SUPABASE_JWT_SECRET is not configured yet in Cloudflare secrets,
    // so fall through to legacy X-Loopa-Client-Key check rather than breaking signed-in web users.
  }

  // 2. X-Loopa-Session: <turnstile-session-jwt>
  const sessionHeader = request.headers.get('X-Loopa-Session');
  if (sessionHeader && sessionHeader.trim()) {
    const sessionSecret = env.SESSION_SECRET || env.SUPABASE_JWT_SECRET;
    if (sessionSecret) {
      const res = await verifyHs256Jwt(sessionHeader.trim(), sessionSecret, {
        nowMs,
        issuer: TURNSTILE_ISSUER,
      });
      if (res.ok) {
        return { ok: true, mode: 'turnstile_session', sub: res.payload.sub || 'guest', claims: res.payload };
      }
      return { ok: false, status: 401, error: res.error };
    }
  }

  // 3. X-Turnstile-Token: <turnstile-response>
  const turnstileHeader = request.headers.get('X-Turnstile-Token');
  if (turnstileHeader && turnstileHeader.trim() && env.TURNSTILE_SECRET_KEY) {
    const verification = await verifyTurnstileToken(
      turnstileHeader.trim(),
      env.TURNSTILE_SECRET_KEY,
      getClientIp(request),
      fetchImpl
    );
    if (verification.ok) {
      return { ok: true, mode: 'turnstile', sub: 'guest' };
    }
    return { ok: false, status: 401, error: 'Invalid Turnstile token' };
  }

  // 4. Legacy X-Loopa-Client-Key fallback (header only — never accept ?k= secrets in query URLs)
  const allowLegacy = String(env.ALLOW_LEGACY_CLIENT_KEY ?? 'true').toLowerCase() !== 'false';
  if (!allowLegacy) {
    return { ok: false, status: 403, error: 'Unauthorized Client Request' };
  }

  const expectedKey = env.LOOPA_CLIENT_KEY;
  if (!expectedKey) {
    if (env.SUPABASE_JWKS_URL || env.SUPABASE_JWT_SECRET || env.TURNSTILE_SECRET_KEY) {
      return { ok: false, status: 403, error: 'Unauthorized Client Request' };
    }
    return { ok: true, mode: 'open' };
  }

  const headerKey = request.headers.get('X-Loopa-Client-Key');
  if (headerKey && constantTimeEqual(headerKey, expectedKey)) {
    return { ok: true, mode: 'legacy_client_key' };
  }

  return { ok: false, status: 403, error: 'Unauthorized Client Request' };
}

function getBucketConfig(env, bucket) {
  const windowSec = Math.max(1, Number(env?.RATE_LIMIT_WINDOW_SEC) || DEFAULT_WINDOW_SEC);
  const envKeyMap = {
    semantic: env?.RATE_LIMIT_SEMANTIC_MAX,
    recommendations: env?.RATE_LIMIT_RECOMMENDATIONS_MAX,
    fast: env?.RATE_LIMIT_FAST_MAX,
    turnstile: env?.RATE_LIMIT_TURNSTILE_MAX,
  };
  const limit = Math.max(1, Number(envKeyMap[bucket]) || DEFAULT_BUCKET_LIMITS[bucket] || 30);
  return { limit, windowMs: windowSec * 1000 };
}

function pruneExpiredBuckets(store, nowMs) {
  for (const [k, entry] of store) {
    if (entry.resetAt <= nowMs) {
      store.delete(k);
    }
  }
  while (store.size >= MAX_RATE_LIMIT_KEYS) {
    const oldestKey = store.keys().next().value;
    if (oldestKey === undefined) break;
    store.delete(oldestKey);
  }
}

export function checkRateLimit(request, env = {}, bucket = 'fast', options = {}) {
  const { nowMs = Date.now(), store = defaultRateLimitStore } = options;
  const { limit, windowMs } = getBucketConfig(env, bucket);
  const ip = getClientIp(request);
  const key = `${bucket}:${ip}`;

  let entry = store.get(key);
  if (!entry || entry.resetAt <= nowMs) {
    if (!entry && store.size >= MAX_RATE_LIMIT_KEYS) {
      pruneExpiredBuckets(store, nowMs);
    }
    entry = { count: 0, resetAt: nowMs + windowMs };
    store.set(key, entry);
  }

  entry.count += 1;
  const retryAfter = Math.max(1, Math.ceil((entry.resetAt - nowMs) / 1000));
  const remaining = Math.max(0, limit - entry.count);

  if (entry.count > limit) {
    return { allowed: false, limit, remaining: 0, retryAfter };
  }

  return { allowed: true, limit, remaining, retryAfter };
}

export function createRateLimitResponse(rl, corsHeaders = {}) {
  return new Response(
    JSON.stringify({
      error: 'Too Many Requests',
      retryAfter: rl.retryAfter,
    }),
    {
      status: 429,
      headers: {
        'Content-Type': 'application/json',
        'Retry-After': String(rl.retryAfter),
        'X-RateLimit-Limit': String(rl.limit),
        'X-RateLimit-Remaining': String(rl.remaining),
        ...corsHeaders,
      },
    }
  );
}
