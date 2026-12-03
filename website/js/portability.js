/**
 * Loopa 1-Click Data Portability Engine (Web PWA)
 * Export: Loopa JSON & RFC 4180 CSV
 * Import: Loopa JSON, Trakt JSON, MyAnimeList XML, Letterboxd CSV, IMDb CSV
 */

function escapeCsv(value) {
  const str = String(value ?? '');
  return /[",\n\r]/.test(str) ? `"${str.replace(/"/g, '""')}"` : str;
}

export function exportLoopaJson(items) {
  const tracked = items.filter((i) => i.watchStatus !== 'none');
  const payload = {
    schema: 'loopa.export.v2.3',
    exportedAt: Date.now(),
    items: tracked.map((i) => ({
      id: i.id,
      title: i.title,
      mediaType: i.mediaType,
      releaseYear: i.releaseYear,
      watchStatus: i.watchStatus,
      userRating: i.userRating ?? null,
      watchedEpisodes: countWatched(i),
      totalEpisodes: countTotal(i),
      personalNotes: i.personalNotes || '',
      updatedAt: i.updatedAt,
    })),
  };
  return { text: JSON.stringify(payload, null, 2), count: tracked.length };
}

export function exportLoopaCsv(items) {
  const tracked = items.filter((i) => i.watchStatus !== 'none');
  const lines = ['id,title,media_type,release_year,status,user_rating,watched_episodes,total_episodes,notes,updated_at'];
  for (const i of tracked) {
    lines.push([
      escapeCsv(i.id),
      escapeCsv(i.title),
      escapeCsv(i.mediaType),
      i.releaseYear,
      escapeCsv(i.watchStatus),
      i.userRating ?? '',
      countWatched(i),
      countTotal(i),
      escapeCsv(i.personalNotes || ''),
      i.updatedAt,
    ].join(','));
  }
  return { text: lines.join('\n'), count: tracked.length };
}

export function parseImportText(rawText) {
  const trimmed = (rawText || '').trim();
  if (!trimmed) return { items: [], format: 'Empty File' };

  if (trimmed.startsWith('<') && /<myanimelist/i.test(trimmed)) {
    const matches = [...trimmed.matchAll(/<anime>([\s\S]*?)<\/anime>/gi)];
    const items = matches.map((m, idx) => {
      const block = m[1];
      const title = readXml(block, 'series_title');
      if (!title) return null;
      return makeImportedItem(`mal_${Date.now()}_${idx}`, title, 'anime', 2024, normalizeStatus(readXml(block, 'my_status')));
    }).filter(Boolean);
    return { items, format: 'MyAnimeList XML' };
  }

  if (trimmed.startsWith('{') || trimmed.startsWith('[')) {
    const parsed = JSON.parse(trimmed);
    const list = Array.isArray(parsed) ? parsed : (parsed.items || []);
    const format = Array.isArray(parsed) ? 'Trakt.tv JSON' : 'Loopa JSON';
    const items = list.map((row, idx) => {
      const obj = row.movie || row.show || row;
      if (!obj.title) return null;
      const type = row.show ? 'tv' : normalizeType(obj.mediaType || row.type || 'movie');
      return makeImportedItem(`json_${Date.now()}_${idx}`, obj.title, type, obj.releaseYear || obj.year || 2024, normalizeStatus(obj.watchStatus || 'completed'));
    }).filter(Boolean);
    return { items, format };
  }

  // CSV (Letterboxd / IMDb / Loopa)
  const lines = trimmed.split(/\r?\n/).filter((l) => l.trim().length > 0);
  if (lines.length < 2) return { items: [], format: 'CSV' };
  const headers = lines[0].split(',').map((h) => h.replace(/^"|"$/g, '').trim().toLowerCase());
  const titleIdx = Math.max(0, headers.findIndex((h) => h === 'title' || h === 'name'));
  const yearIdx = headers.findIndex((h) => h === 'release_year' || h === 'year');
  const format = headers.includes('letterboxd uri') ? 'Letterboxd CSV' : headers.includes('const') ? 'IMDb CSV' : 'Loopa CSV';
  const items = lines.slice(1).map((line, idx) => {
    const cols = line.split(',').map((c) => c.replace(/^"|"$/g, '').trim());
    const title = cols[titleIdx];
    if (!title) return null;
    const year = parseInt(cols[yearIdx], 10) || 2024;
    return makeImportedItem(`csv_${Date.now()}_${idx}`, title, 'movie', year, 'completed');
  }).filter(Boolean);
  return { items, format };
}

function readXml(block, tag) {
  const m = block.match(new RegExp(`<${tag}>(?:<!\\[CDATA\\[)?([\\s\\S]*?)(?:\\]\\]>)?<\\/${tag}>`, 'i'));
  return m ? m[1].trim() : '';
}

function normalizeType(raw) {
  const v = String(raw || '').toLowerCase();
  if (v.includes('anime')) return 'anime';
  if (v.includes('tv') || v.includes('series') || v.includes('show')) return 'tv';
  return 'movie';
}

function normalizeStatus(raw) {
  const v = String(raw || '').toLowerCase();
  if (v.includes('watch') && !v.includes('plan')) return 'watching';
  if (v.includes('plan')) return 'plan_to_watch';
  if (v.includes('complete')) return 'completed';
  if (v.includes('hold')) return 'on_hold';
  if (v.includes('drop')) return 'dropped';
  return 'plan_to_watch';
}

function makeImportedItem(id, title, mediaType, year, watchStatus) {
  return {
    id,
    title,
    mediaType,
    releaseYear: year,
    creator: 'Imported Library',
    genres: [mediaType.toUpperCase()],
    synopsis: 'Imported into Loopa. Ready for live TMDB / Jikan metadata enrichment.',
    runtimeMinutes: mediaType === 'movie' ? 120 : 24,
    communityScore: 8.5,
    userRating: null,
    watchStatus,
    seasons: mediaType === 'movie' ? [] : [{ seasonNumber: 1, episodes: Array.from({ length: 6 }, (_, i) => ({ number: i + 1, title: `Episode ${i + 1}`, runtime: 24, synopsis: 'Imported episode.', watched: watchStatus === 'completed' })) }],
    personalNotes: '',
    poster: '',
    backdrop: '',
    aiMatchPercent: 90,
    aiReasoning: 'Imported from your personal archive.',
    vibeTags: ['Imported'],
    updatedAt: Date.now(),
  };
}

export function countWatched(item) {
  return (item.seasons || []).reduce((acc, s) => acc + s.episodes.filter((e) => e.watched).length, 0);
}

export function countTotal(item) {
  return (item.seasons || []).reduce((acc, s) => acc + s.episodes.length, 0);
}

export function downloadTextFile(filename, text, mimeType) {
  const blob = new Blob([text], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

export function exportToJson(items) {
  return exportLoopaJson(items).text;
}

export function exportToCsv(items) {
  return exportLoopaCsv(items).text;
}

export const parseImportPayload = parseImportText;
export const downloadFile = downloadTextFile;
