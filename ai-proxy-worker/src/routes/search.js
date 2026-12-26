import { getCorsHeaders } from '../utils/cors.js';
import { normalizeForSearch } from '../utils/normalizer.js';
import { getCachedResponse, setCachedResponse } from '../utils/cache.js';
import { searchTmdb } from '../services/tmdb.js';
import { searchAniList } from '../services/anilist.js';
import { searchKitsu } from '../services/kitsu.js';
import { searchJikan } from '../services/jikan.js';

function withTimeout(promise, ms, fallbackValue = []) {
  let timeoutId;
  const timeoutPromise = new Promise((resolve) => {
    timeoutId = setTimeout(() => resolve(fallbackValue), ms);
  });
  return Promise.race([
    promise.then(res => { clearTimeout(timeoutId); return res; }),
    timeoutPromise
  ]);
}

export async function handleFastSearch(request, env, ctx) {
  const corsHeaders = getCorsHeaders(request);
  const url = new URL(request.url);
  const query = url.searchParams.get('q') || url.searchParams.get('query') || '';

  if (!query.trim()) {
    return new Response(JSON.stringify([]), {
      status: 200,
      headers: { 'Content-Type': 'application/json', ...corsHeaders }
    });
  }

  // 1. Check Edge Cache
  const cached = await getCachedResponse(request);
  if (cached) {
    // Return cached response with updated CORS header for current origin
    const cachedData = await cached.text();
    return new Response(cachedData, {
      status: 200,
      headers: { 'Content-Type': 'application/json', 'Cache-Control': 'private, max-age=3600', ...corsHeaders, 'X-Cache': 'HIT' }
    });
  }

  // 2. Parallel multi-provider search at the Edge with 200ms timeout cap on secondary providers
  const [tmdbResults, aniListResults, kitsuResults, jikanResults] = await Promise.allSettled([
    searchTmdb(query, env),
    searchAniList(query),
    withTimeout(searchKitsu(query), 200, []),
    withTimeout(searchJikan(query), 200, [])
  ]);

  const tmdbList = tmdbResults.status === 'fulfilled' && Array.isArray(tmdbResults.value) ? tmdbResults.value : [];
  const aniList = aniListResults.status === 'fulfilled' && Array.isArray(aniListResults.value) ? aniListResults.value : [];
  const kitsuList = kitsuResults.status === 'fulfilled' && Array.isArray(kitsuResults.value) ? kitsuResults.value : [];
  const jikanList = jikanResults.status === 'fulfilled' && Array.isArray(jikanResults.value) ? jikanResults.value : [];

  const normQuery = query.trim().toLowerCase();
  const escapedQuery = normQuery.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const wordBoundaryRe = escapedQuery ? new RegExp(`(^|[\\s:(\\-\\[/])${escapedQuery}($|[\\s:)\\-\\]/])`) : null;
  const seen = new Set();
  const scoredResults = [];

  function computeRelevanceScore(norm, raw, provider) {
    const title = String(norm.title || '').trim().toLowerCase();
    let rank = 0;

    // 1. Exact / prefix / word-boundary title match
    if (title === normQuery) rank += 1000;
    else if (title.startsWith(normQuery)) rank += 450;
    else if (wordBoundaryRe && wordBoundaryRe.test(title)) rank += 220;
    else if (title.includes(normQuery)) rank += 100;

    // Penalize obvious parodies unless explicitly queried
    if (!normQuery.includes('parody') && title.includes('parody')) rank -= 350;

    // 2. Popularity & vote-count weighting (prevents 1-vote ★ 10.0 noise outranking classics — LOOPA-091)
    if (provider === 'tmdb') {
      const votesRaw = Number(raw?.vote_count);
      const popRaw = Number(raw?.popularity);
      const avgRaw = Number(raw?.vote_average);
      const votes = Number.isFinite(votesRaw) && votesRaw > 0 ? votesRaw : 0;
      const pop = Number.isFinite(popRaw) && popRaw > 0 ? popRaw : 0;
      const avg = Number.isFinite(avgRaw) && avgRaw > 0 ? avgRaw : 0;
      rank += Math.min(pop, 250) * 1.5;
      rank += Math.log10(votes + 1) * 90;
      if (votes < 20 && avg >= 9.0) rank -= 240;
      else if (votes < 5 && votes >= 0) rank -= 60;
      // Bayesian-smoothed rating (m = 100 votes, C = 6.5)
      const bayes = ((votes / (votes + 100)) * avg) + ((100 / (votes + 100)) * 6.5);
      rank += bayes * 12;
    } else if (provider === 'anilist') {
      const popRaw = Number(raw?.popularity);
      const avgRaw = Number(raw?.meanScore);
      const pop = Number.isFinite(popRaw) && popRaw > 0 ? popRaw : 0;
      const avg = Number.isFinite(avgRaw) && avgRaw > 0 ? avgRaw / 10 : 0;
      rank += Math.log10(pop + 1) * 65 + avg * 10;
    } else if (provider === 'kitsu') {
      const usersRaw = Number(raw?.attributes?.userCount);
      const avgRaw = Number(norm.score);
      const users = Number.isFinite(usersRaw) && usersRaw > 0 ? usersRaw : 0;
      const avg = Number.isFinite(avgRaw) && avgRaw > 0 ? avgRaw : 0;
      rank += Math.log10(users + 1) * 55 + avg * 8;
    } else {
      const membersRaw = Number(raw?.members ?? raw?.scored_by);
      const avgRaw = Number(norm.score);
      const members = Number.isFinite(membersRaw) && membersRaw > 0 ? membersRaw : 0;
      const avg = Number.isFinite(avgRaw) && avgRaw > 0 ? avgRaw : 0;
      rank += Math.log10(members + 1) * 50 + avg * 8;
    }

    return rank;
  }

  // Normalize TMDB
  for (const item of tmdbList) {
    const norm = normalizeForSearch(item, 'tmdb');
    if (norm && norm.posterUrl) {
      const key = `${norm.id}_${norm.mediaType}`;
      if (!seen.has(key)) {
        seen.add(key);
        scoredResults.push({ norm, rank: computeRelevanceScore(norm, item, 'tmdb') });
      }
    }
  }

  // Normalize AniList
  for (const item of aniList) {
    const norm = normalizeForSearch(item, 'anilist');
    if (norm && norm.posterUrl) {
      const key = `${norm.id}_${norm.mediaType}`;
      if (!seen.has(key)) {
        seen.add(key);
        scoredResults.push({ norm, rank: computeRelevanceScore(norm, item, 'anilist') });
      }
    }
  }

  // Normalize Kitsu
  for (const item of kitsuList) {
    const norm = normalizeForSearch(item, 'kitsu');
    if (norm && norm.posterUrl) {
      const key = `${norm.id}_${norm.mediaType}`;
      if (!seen.has(key)) {
        seen.add(key);
        scoredResults.push({ norm, rank: computeRelevanceScore(norm, item, 'kitsu') });
      }
    }
  }

  // Normalize Jikan fallback if few results
  if (scoredResults.length < 10) {
    for (const item of jikanList) {
      const norm = normalizeForSearch(item, 'jikan');
      if (norm && norm.posterUrl) {
        const key = `${norm.id}_${norm.mediaType}`;
        if (!seen.has(key)) {
          seen.add(key);
          scoredResults.push({ norm, rank: computeRelevanceScore(norm, item, 'jikan') });
        }
      }
    }
  }

  scoredResults.sort((a, b) => b.rank - a.rank);

  // Limit fast search output to top 15 results for ultra-lightweight micro-payload (< 2KB)
  const finalResults = scoredResults.slice(0, 15).map((entry) => entry.norm);
  const jsonString = JSON.stringify(finalResults);

  const response = new Response(jsonString, {
    status: 200,
    headers: {
      'Content-Type': 'application/json',
      'X-Cache': 'MISS',
      'Cache-Control': 'private, max-age=3600',
      ...corsHeaders
    }
  });

  // Save to Edge Cache
  await setCachedResponse(request, response, ctx, 86400);

  return response;
}
