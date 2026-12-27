const staticAllowedOrigins = [
  'https://loopa.app',
  'https://loopa1.netlify.app',
  'https://dragonballsuper-1995.github.io',
  'http://localhost:8899',
  'http://127.0.0.1:8899',
  'http://localhost:5500',
  'http://127.0.0.1:5500',
  'http://localhost:3000',
  'http://localhost:5173'
];

export function isAllowedOrigin(origin) {
  if (!origin) return false;
  if (staticAllowedOrigins.includes(origin)) return true;
  // Match any localhost or 127.0.0.1 on any port (for local dev servers)
  if (/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(origin)) return true;
  // Match Netlify, Vercel, or Cloudflare Pages preview domains
  if (/^https:\/\/[a-z0-9-]+\.netlify\.app$/.test(origin)) return true;
  if (/^https:\/\/[a-z0-9-]+\.vercel\.app$/.test(origin)) return true;
  if (/^https:\/\/[a-z0-9-]+\.pages\.dev$/.test(origin)) return true;
  return false;
}

export function getCorsHeaders(request, isPublic = false) {
  if (isPublic) {
    return {
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
      'Access-Control-Allow-Headers': 'Content-Type, Authorization, X-Loopa-Client-Key, X-Turnstile-Token, X-Loopa-Session',
      'Access-Control-Expose-Headers': 'Retry-After, X-RateLimit-Limit, X-RateLimit-Remaining',
      'Access-Control-Max-Age': '86400',
    };
  }

  let activeOrigin = 'https://loopa.app';
  if (request) {
    const origin = request.headers.get('Origin');
    if (origin && isAllowedOrigin(origin)) {
      activeOrigin = origin;
    }
  }

  return {
    'Access-Control-Allow-Origin': activeOrigin,
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type, Authorization, X-Loopa-Client-Key, X-Turnstile-Token, X-Loopa-Session',
    'Access-Control-Expose-Headers': 'Retry-After, X-RateLimit-Limit, X-RateLimit-Remaining',
    'Access-Control-Max-Age': '86400',
    'Vary': 'Origin',
  };
}

export function handleOptions(request) {
  return new Response(null, {
    status: 204,
    headers: getCorsHeaders(request, true)
  });
}

export function authorizeClient(request, env) {
  const expectedKey = env.LOOPA_CLIENT_KEY;
  if (!expectedKey) return true; // If key is not configured in env, pass through

  // Strictly read client key from header — never accept ?k= secrets in query URLs
  const headerKey = request.headers.get('X-Loopa-Client-Key');
  return headerKey === expectedKey;
}
