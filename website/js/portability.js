/**
 * Loopa 1-Click Data Portability Engine (Web PWA)
 * Export: Loopa JSON & RFC 4180 CSV
 * Import: Loopa JSON, Trakt JSON, MyAnimeList XML, Letterboxd CSV, IMDb CSV
 */

function escapeCsv(value) {
  const str = String(value ?? '');
  return /[",\n\r]/.test(str) ? `"${str.replace(/"/g, '""')}"` : str;
}

/**
 * Parse RFC 4180 CSV text into an array of row string arrays.
 * Supports commas, escaped quotes (""), embedded LF/CRLF newlines inside quoted fields,
 * and leading UTF-8 BOM stripping.
 */
export function parseCsvRfc4180(rawText) {
  const text = String(rawText ?? '').replace(/^\uFEFF/, '');
  const rows = [];
  let row = [];
  let field = '';
  let inQuotes = false;
  let i = 0;

  while (i < text.length) {
    const ch = text[i];

    if (inQuotes) {
      if (ch === '"') {
        if (text[i + 1] === '"') {
          field += '"';
          i += 2;
        } else {
          inQuotes = false;
          i += 1;
        }
      } else {
        field += ch;
        i += 1;
      }
      continue;
    }

    if (ch === '"' && field.length === 0) {
      inQuotes = true;
      i += 1;
      continue;
    }

    if (ch === ',') {
      row.push(field);
      field = '';
      i += 1;
      continue;
    }

    if (ch === '\r') {
      row.push(field);
      rows.push(row);
      row = [];
      field = '';
      i += text[i + 1] === '\n' ? 2 : 1;
      continue;
    }

    if (ch === '\n') {
      row.push(field);
      rows.push(row);
      row = [];
      field = '';
      i += 1;
      continue;
    }

    field += ch;
    i += 1;
  }

  if (inQuotes) {
    return { rows: [], error: 'Malformed CSV: unclosed quoted field.' };
  }

  if (field.length > 0 || row.length > 0) {
    row.push(field);
    rows.push(row);
  }

  // Drop completely empty trailing/blank lines
  const nonEmptyRows = rows.filter((cols) => cols.some((c) => c.trim().length > 0));
  return { rows: nonEmptyRows, error: '' };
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
  const trimmed = String(rawText ?? '').replace(/^\uFEFF/, '').trim();
  if (!trimmed) {
    return { items: [], format: 'Empty File', error: 'The selected file is empty.' };
  }

  if (trimmed.startsWith('<')) {
    if (!/<myanimelist/i.test(trimmed)) {
      return { items: [], format: 'XML', error: 'Unsupported XML format. Expected a MyAnimeList export.' };
    }
    const matches = [...trimmed.matchAll(/<anime>([\s\S]*?)<\/anime>/gi)];
    const items = matches.map((m, idx) => {
      const block = m[1];
      const title = readXml(block, 'series_title');
      if (!title) return null;
      return makeImportedItem(`mal_${Date.now()}_${idx}`, title, 'anime', 2024, normalizeStatus(readXml(block, 'my_status')));
    }).filter(Boolean);
    return { items, format: 'MyAnimeList XML', error: '' };
  }

  if (trimmed.startsWith('{') || trimmed.startsWith('[')) {
    let parsed;
    try {
      parsed = JSON.parse(trimmed);
    } catch {
      return {
        items: [],
        format: 'JSON',
        error: 'Invalid JSON file: could not parse JSON syntax.',
      };
    }

    const isArray = Array.isArray(parsed);
    const hasValidObjectItems = Boolean(parsed && typeof parsed === 'object' && Array.isArray(parsed.items));
    if (!isArray && !hasValidObjectItems) {
      return {
        items: [],
        format: 'JSON',
        error: 'Invalid JSON schema: expected a Loopa export object with an "items" array or a Trakt array.',
      };
    }

    const list = isArray ? parsed : parsed.items;
    const format = isArray ? 'Trakt.tv JSON' : 'Loopa JSON';
    const items = list.map((row, idx) => {
      if (!row || typeof row !== 'object') return null;
      const obj = row.movie || row.show || row;
      if (!obj || typeof obj !== 'object' || !String(obj.title || '').trim()) return null;
      const type = row.show ? 'tv' : normalizeType(obj.mediaType || obj.media_type || row.type || 'movie');
      const year = parseInt(obj.releaseYear || obj.year, 10) || 2024;
      const status = normalizeStatus(obj.watchStatus || obj.status || 'completed');
      const item = makeImportedItem(`json_${Date.now()}_${idx}`, String(obj.title).trim(), type, year, status);
      if (obj.personalNotes) item.personalNotes = String(obj.personalNotes);
      const parsedRating = Number(obj.userRating);
      if (obj.userRating !== null && obj.userRating !== undefined && obj.userRating !== '' && Number.isFinite(parsedRating) && parsedRating >= 1 && parsedRating <= 10) {
        item.userRating = Math.round(parsedRating * 10) / 10;
      }
      return item;
    }).filter(Boolean);
    return { items, format, error: '' };
  }

  // RFC 4180 CSV (Letterboxd / IMDb / Loopa)
  const { rows, error } = parseCsvRfc4180(trimmed);
  if (error) {
    return { items: [], format: 'CSV', error };
  }
  if (rows.length < 2) {
    return { items: [], format: 'CSV', error: 'CSV file must contain a header row and at least one entry.' };
  }

  const headers = rows[0].map((h) => h.trim().toLowerCase());
  const titleIdx = Math.max(0, headers.findIndex((h) => h === 'title' || h === 'name'));
  const yearIdx = headers.findIndex((h) => h === 'release_year' || h === 'year');
  const typeIdx = headers.findIndex((h) => h === 'media_type' || h === 'type' || h === 'title type');
  const statusIdx = headers.findIndex((h) => h === 'status' || h === 'watch_status');
  const ratingIdx = headers.findIndex((h) => h === 'user_rating' || h === 'rating' || h === 'your rating');
  const notesIdx = headers.findIndex((h) => h === 'notes' || h === 'personal_notes');
  const totalEpsIdx = headers.findIndex((h) => h === 'total_episodes');
  const watchedEpsIdx = headers.findIndex((h) => h === 'watched_episodes');

  const format = headers.includes('letterboxd uri') ? 'Letterboxd CSV' : headers.includes('const') ? 'IMDb CSV' : 'Loopa CSV';

  const items = rows.slice(1).map((cols, idx) => {
    const title = (cols[titleIdx] ?? '').trim();
    if (!title) return null;
    const year = yearIdx >= 0 ? (parseInt(cols[yearIdx], 10) || 2024) : 2024;
    const mediaType = typeIdx >= 0 ? normalizeType(cols[typeIdx]) : 'movie';
    const watchStatus = statusIdx >= 0 && cols[statusIdx]?.trim() ? normalizeStatus(cols[statusIdx]) : 'completed';
    const totalEps = totalEpsIdx >= 0 ? (parseInt(cols[totalEpsIdx], 10) || 0) : 0;
    const watchedEps = watchedEpsIdx >= 0 ? (parseInt(cols[watchedEpsIdx], 10) || 0) : 0;
    const item = makeImportedItem(`csv_${Date.now()}_${idx}`, title, mediaType, year, watchStatus, totalEps, watchedEps);
    if (notesIdx >= 0 && cols[notesIdx]) {
      item.personalNotes = cols[notesIdx];
    }
    if (ratingIdx >= 0 && cols[ratingIdx]?.trim()) {
      const r = Number(cols[ratingIdx]);
      if (Number.isFinite(r) && r >= 1 && r <= 10) {
        item.userRating = Math.round(r * 10) / 10;
      }
    }
    return item;
  }).filter(Boolean);

  return { items, format, error: '' };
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

function makeImportedItem(id, title, mediaType, year, watchStatus, totalEps = 0, watchedEps = 0) {
  const epCount = mediaType === 'movie' ? 0 : (totalEps > 0 ? Math.min(totalEps, 200) : 6);
  const doneCount = watchStatus === 'completed' ? epCount : Math.max(0, Math.min(watchedEps, epCount));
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
    seasons: mediaType === 'movie' ? [] : [{
      seasonNumber: 1,
      episodes: Array.from({ length: epCount }, (_, i) => ({
        number: i + 1,
        title: `Episode ${i + 1}`,
        runtime: 24,
        synopsis: 'Imported episode.',
        watched: i < doneCount,
      })),
    }],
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
