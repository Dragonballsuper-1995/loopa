/**
 * Loopa 1-Click Data Portability Engine (Web PWA)
 * Export: Loopa JSON & RFC 4180 CSV
 * Import: Loopa JSON, Trakt JSON, MyAnimeList XML, Letterboxd CSV, IMDb CSV,
 *         Netflix ViewingActivity.csv, TV Time GDPR CSV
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

  // RFC 4180 CSV (Netflix ViewingActivity / TV Time GDPR / Letterboxd / IMDb / Loopa)
  const { rows, error } = parseCsvRfc4180(trimmed);
  if (error) {
    return { items: [], format: 'CSV', error };
  }
  if (rows.length < 2) {
    return { items: [], format: 'CSV', error: 'CSV file must contain a header row and at least one entry.' };
  }

  const headers = rows[0].map((h) => h.trim().toLowerCase());

  if (isTvTimeCsvHeaders(headers)) {
    return parseTvTimeCsvRows(rows, headers);
  }

  if (isNetflixViewingActivityHeaders(headers)) {
    return parseNetflixViewingActivityRows(rows, headers);
  }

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

const SEASON_MARKER_RE = /^(?:season\s*(\d+)|series\s*(\d+)|part\s*(\d+)|book\s*(\d+)|volume\s*(\d+)|vol\.?\s*(\d+)|chapter\s*(\d+)|limited\s+series|miniseries|mini-series|specials?|collection\s*(\d*)|s(\d{1,2}))$/i;

function isNetflixViewingActivityHeaders(headers) {
  if (headers.length < 2) return false;
  const hasTitle = headers.includes('title');
  const hasDate = headers.includes('date');
  if (!hasTitle || !hasDate) return false;
  const otherKnown = ['letterboxd uri', 'const', 'media_type', 'type', 'title type', 'status', 'watch_status', 'release_year', 'watched_episodes', 'total_episodes'];
  return headers.length <= 3 && !otherKnown.some((k) => headers.includes(k));
}

function isTvTimeCsvHeaders(headers) {
  const hasShowCol = headers.some((h) => h === 'show_name' || h === 'series_name' || h === 'tv_show_name' || h === 'series_title' || h === 'show_title');
  const hasEpCol = headers.some((h) => h === 'episode_number' || h === 'episode_num' || h === 'episode' || h === 'season_number' || h === 'season_num');
  const hasMovieCol = headers.some((h) => h === 'movie_name' || h === 'film_name');
  const hasWatchedAt = headers.some((h) => h === 'watched_at' || h === 'watched_date' || h === 'last_watched_at' || h === 'updated_at' || h === 'created_at');
  const hasTvTimeType = headers.includes('type') || headers.includes('entity_type') || headers.includes('content_type');
  return (hasShowCol && (hasEpCol || hasWatchedAt)) || (hasMovieCol && (hasWatchedAt || hasTvTimeType));
}

function parseFlexibleDateToIso(raw) {
  const str = String(raw ?? '').trim();
  if (!str) return '';

  // ISO-like YYYY-MM-DD or YYYY-MM-DDTHH:mm:ssZ
  let m = str.match(/^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})/);
  if (m) {
    const y = Number(m[1]);
    const mo = Number(m[2]);
    const d = Number(m[3]);
    if (y >= 1900 && y <= 2100 && mo >= 1 && mo <= 12 && d >= 1 && d <= 31) {
      return `${y}-${String(mo).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
    }
  }

  // Slash/dash numeric dates like M/D/YY, M/D/YYYY, D/M/YY, D/M/YYYY
  m = str.match(/^(\d{1,2})[-/.](\d{1,2})[-/.](\d{2,4})/);
  if (m) {
    let a = Number(m[1]);
    let b = Number(m[2]);
    let y = Number(m[3]);
    if (y < 100) y += y >= 70 ? 1900 : 2000;
    // Netflix defaults to M/D/YY, flip when first segment > 12 and second <= 12
    let mo = a;
    let d = b;
    if (a > 12 && b <= 12) {
      d = a;
      mo = b;
    }
    if (y >= 1900 && y <= 2100 && mo >= 1 && mo <= 12 && d >= 1 && d <= 31) {
      return `${y}-${String(mo).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
    }
  }

  const parsed = Date.parse(str);
  if (!Number.isNaN(parsed)) {
    const dt = new Date(parsed);
    return `${dt.getUTCFullYear()}-${String(dt.getUTCMonth() + 1).padStart(2, '0')}-${String(dt.getUTCDate()).padStart(2, '0')}`;
  }
  return '';
}

function parseNetflixTitle(rawTitle) {
  const clean = String(rawTitle ?? '').trim();
  if (!clean) return null;

  const parts = clean.split(/:\s+/).map((p) => p.trim()).filter(Boolean);
  if (parts.length >= 3) {
    // Search from index 1 to length-2 so shows containing colons ("Star Trek: Discovery: Season 1: Ep") match accurately
    let markerIdx = -1;
    let seasonMatch = null;
    for (let i = 1; i < parts.length - 1; i++) {
      const m = parts[i].match(SEASON_MARKER_RE);
      if (m) {
        markerIdx = i;
        seasonMatch = m;
        break;
      }
    }
    if (markerIdx >= 1 && seasonMatch) {
      const showTitle = parts.slice(0, markerIdx).join(': ').trim();
      const seasonNumRaw = seasonMatch.slice(1).find((v) => v !== undefined && v !== '');
      const seasonNumber = seasonNumRaw ? Math.max(1, parseInt(seasonNumRaw, 10) || 1) : 1;
      const episodeTitle = parts.slice(markerIdx + 1).join(': ').trim();
      if (showTitle && episodeTitle) {
        return {
          mediaType: 'tv',
          title: showTitle,
          seasonNumber,
          seasonLabel: parts[markerIdx],
          episodeTitle,
          dedupeKey: `${seasonNumber}:${episodeTitle.toLowerCase()}`,
        };
      }
    }
  }

  return {
    mediaType: 'movie',
    title: clean,
    seasonNumber: 0,
    seasonLabel: '',
    episodeTitle: '',
    dedupeKey: '',
  };
}

function extractTrailingYear(rawTitle) {
  const clean = String(rawTitle ?? '').trim();
  const m = clean.match(/\s*\(((?:19|20)\d{2})\)\s*$/);
  if (m) {
    return { title: clean.slice(0, m.index).trim(), year: parseInt(m[1], 10) };
  }
  return { title: clean, year: null };
}

function parseNetflixViewingActivityRows(rows, headers) {
  const titleIdx = headers.indexOf('title');
  const dateIdx = headers.indexOf('date');
  const showMap = new Map();
  const movieMap = new Map();
  const nowTs = Date.now();

  for (const cols of rows.slice(1)) {
    const rawTitle = (cols[titleIdx] ?? '').trim();
    if (!rawTitle) continue;
    const rawDate = dateIdx >= 0 ? (cols[dateIdx] ?? '').trim() : '';
    const isoDate = parseFlexibleDateToIso(rawDate);
    const parsed = parseNetflixTitle(rawTitle);
    if (!parsed) continue;

    if (parsed.mediaType === 'tv') {
      const showKey = parsed.title.toLowerCase();
      let entry = showMap.get(showKey);
      if (!entry) {
        entry = {
          title: parsed.title,
          mediaType: 'tv',
          latestDate: isoDate || '',
          seasons: new Map(), // seasonNumber -> Map(epKey -> episodeTitle)
        };
        showMap.set(showKey, entry);
      }
      if (isoDate && (!entry.latestDate || isoDate > entry.latestDate)) {
        entry.latestDate = isoDate;
      }
      let epMap = entry.seasons.get(parsed.seasonNumber);
      if (!epMap) {
        epMap = new Map();
        entry.seasons.set(parsed.seasonNumber, epMap);
      }
      if (!epMap.has(parsed.dedupeKey)) {
        epMap.set(parsed.dedupeKey, parsed.episodeTitle);
      }
    } else {
      const movieKey = parsed.title.toLowerCase();
      const existing = movieMap.get(movieKey);
      if (!existing) {
        movieMap.set(movieKey, { title: parsed.title, latestDate: isoDate || '' });
      } else if (isoDate && (!existing.latestDate || isoDate > existing.latestDate)) {
        existing.latestDate = isoDate;
      }
    }
  }

  const items = [];
  let idx = 0;

  for (const show of showMap.values()) {
    const sortedSeasonNums = [...show.seasons.keys()].sort((a, b) => a - b);
    let totalWatched = 0;
    const seasons = sortedSeasonNums.map((sNum) => {
      const epTitles = [...show.seasons.get(sNum).values()].reverse();
      totalWatched += epTitles.length;
      return {
        seasonNumber: sNum,
        episodes: epTitles.map((epTitle, epIdx) => ({
          number: epIdx + 1,
          title: epTitle || `Episode ${epIdx + 1}`,
          runtime: 45,
          synopsis: 'Imported from Netflix ViewingActivity.csv.',
          watched: true,
        })),
      };
    });
    const year = show.latestDate ? parseInt(show.latestDate.slice(0, 4), 10) || 2024 : 2024;
    const item = makeImportedItem(`netflix_${nowTs}_${idx++}`, show.title, 'tv', year, 'watching', totalWatched, totalWatched);
    item.seasons = seasons;
    item.totalSeasons = seasons.length;
    item.totalEpisodes = totalWatched;
    item.diaryDate = show.latestDate || '';
    item.personalNotes = `Imported from Netflix (${totalWatched} watched ${totalWatched === 1 ? 'episode' : 'episodes'}).`;
    item.vibeTags = ['Imported', 'Netflix'];
    items.push(item);
  }

  for (const movie of movieMap.values()) {
    const year = movie.latestDate ? parseInt(movie.latestDate.slice(0, 4), 10) || 2024 : 2024;
    const item = makeImportedItem(`netflix_${nowTs}_${idx++}`, movie.title, 'movie', year, 'completed');
    item.diaryDate = movie.latestDate || '';
    item.personalNotes = 'Imported from Netflix ViewingActivity.csv.';
    item.vibeTags = ['Imported', 'Netflix'];
    items.push(item);
  }

  return { items, format: 'Netflix ViewingActivity CSV', error: '' };
}

function parseTvTimeCsvRows(rows, headers) {
  const findCol = (...names) => headers.findIndex((h) => names.includes(h));
  const showIdx = findCol('show_name', 'series_name', 'tv_show_name', 'series_title', 'show_title');
  const movieIdx = findCol('movie_name', 'film_name');
  const titleIdx = findCol('title', 'name');
  const seasonIdx = findCol('season_number', 'season_num', 'season');
  const epIdx = findCol('episode_number', 'episode_num', 'episode');
  const epTitleIdx = findCol('episode_name', 'episode_title');
  const typeIdx = findCol('type', 'entity_type', 'content_type', 'media_type');
  const statusIdx = findCol('status', 'watch_status', 'watched', 'is_watched');
  const dateIdx = findCol('watched_at', 'watched_date', 'last_watched_at', 'updated_at', 'created_at', 'date');
  const yearIdx = findCol('release_year', 'year');

  const showMap = new Map();
  const movieMap = new Map();
  const nowTs = Date.now();

  for (const cols of rows.slice(1)) {
    const rawType = typeIdx >= 0 ? String(cols[typeIdx] ?? '').trim().toLowerCase() : '';
    const rawShow = showIdx >= 0 ? String(cols[showIdx] ?? '').trim() : '';
    const rawMovie = movieIdx >= 0 ? String(cols[movieIdx] ?? '').trim() : '';
    const rawFallbackTitle = titleIdx >= 0 ? String(cols[titleIdx] ?? '').trim() : '';
    const rawSeason = seasonIdx >= 0 ? String(cols[seasonIdx] ?? '').trim() : '';
    const rawEp = epIdx >= 0 ? String(cols[epIdx] ?? '').trim() : '';
    const rawEpTitle = epTitleIdx >= 0 ? String(cols[epTitleIdx] ?? '').trim() : '';
    const rawDate = dateIdx >= 0 ? String(cols[dateIdx] ?? '').trim() : '';
    const isoDate = parseFlexibleDateToIso(rawDate);
    const rawYear = yearIdx >= 0 ? parseInt(cols[yearIdx], 10) : NaN;
    const rawStatus = statusIdx >= 0 ? String(cols[statusIdx] ?? '').trim().toLowerCase() : '';

    // Skip explicitly unwatched rows if column uses boolean/0/false
    if (rawStatus === 'false' || rawStatus === '0' || rawStatus === 'unwatched' || rawStatus === 'not_watched') {
      continue;
    }

    const isExplicitMovie = rawType.includes('movie') || rawType.includes('film') || (Boolean(rawMovie) && !rawShow && !rawEp);
    const isShowRow = !isExplicitMovie && (
      Boolean(rawShow) ||
      rawType.includes('tv') ||
      rawType.includes('series') ||
      rawType.includes('show') ||
      rawType.includes('episode') ||
      Boolean(rawEp) ||
      Boolean(rawSeason)
    );

    if (isShowRow) {
      const candidateTitle = rawShow || rawFallbackTitle;
      if (!candidateTitle) continue;
      const { title: showTitle, year: parsedTitleYear } = extractTrailingYear(candidateTitle);
      const key = showTitle.toLowerCase();
      let entry = showMap.get(key);
      if (!entry) {
        entry = {
          title: showTitle,
          mediaType: rawType.includes('anime') ? 'anime' : 'tv',
          year: Number.isFinite(rawYear) && rawYear >= 1900 ? rawYear : (parsedTitleYear || (isoDate ? parseInt(isoDate.slice(0, 4), 10) : 2024)),
          latestDate: isoDate || '',
          seasons: new Map(), // seasonNumber -> Map(epNumber -> epTitle)
        };
        showMap.set(key, entry);
      }
      if (isoDate && (!entry.latestDate || isoDate > entry.latestDate)) {
        entry.latestDate = isoDate;
      }
      if (Number.isFinite(rawYear) && rawYear >= 1900) {
        entry.year = rawYear;
      }
      const sNum = Math.max(1, parseInt(rawSeason, 10) || 1);
      const eNum = parseInt(rawEp, 10);
      if (Number.isFinite(eNum) && eNum > 0) {
        let epMap = entry.seasons.get(sNum);
        if (!epMap) {
          epMap = new Map();
          entry.seasons.set(sNum, epMap);
        }
        if (!epMap.has(eNum)) {
          epMap.set(eNum, rawEpTitle || `Episode ${eNum}`);
        }
      }
    } else {
      const candidateMovie = rawMovie || rawFallbackTitle || rawShow;
      if (!candidateMovie) continue;
      const { title: movieTitle, year: parsedTitleYear } = extractTrailingYear(candidateMovie);
      const key = movieTitle.toLowerCase();
      const year = Number.isFinite(rawYear) && rawYear >= 1900 ? rawYear : (parsedTitleYear || (isoDate ? parseInt(isoDate.slice(0, 4), 10) : 2024));
      const existing = movieMap.get(key);
      if (!existing) {
        movieMap.set(key, { title: movieTitle, year, latestDate: isoDate || '' });
      } else if (isoDate && (!existing.latestDate || isoDate > existing.latestDate)) {
        existing.latestDate = isoDate;
      }
    }
  }

  const items = [];
  let idx = 0;

  for (const show of showMap.values()) {
    const sortedSeasonNums = [...show.seasons.keys()].sort((a, b) => a - b);
    let totalWatched = 0;
    const seasons = sortedSeasonNums.map((sNum) => {
      const epMap = show.seasons.get(sNum);
      const maxEp = Math.max(...epMap.keys());
      const epCount = Math.min(maxEp, 500);
      const episodes = Array.from({ length: epCount }, (_, i) => {
        const epNum = i + 1;
        const watched = epMap.has(epNum);
        if (watched) totalWatched += 1;
        return {
          number: epNum,
          title: epMap.get(epNum) || `Episode ${epNum}`,
          runtime: show.mediaType === 'anime' ? 24 : 45,
          synopsis: 'Imported from TV Time GDPR CSV.',
          watched,
        };
      });
      return { seasonNumber: sNum, episodes };
    });

    const item = makeImportedItem(`tvtime_${nowTs}_${idx++}`, show.title, show.mediaType, show.year || 2024, 'watching', totalWatched, totalWatched);
    if (seasons.length > 0) {
      item.seasons = seasons;
      item.totalSeasons = seasons.length;
      item.totalEpisodes = seasons.reduce((acc, s) => acc + s.episodes.length, 0);
    }
    item.diaryDate = show.latestDate || '';
    item.personalNotes = totalWatched > 0
      ? `Imported from TV Time (${totalWatched} watched ${totalWatched === 1 ? 'episode' : 'episodes'}).`
      : 'Imported from TV Time GDPR export.';
    item.vibeTags = ['Imported', 'TV Time'];
    items.push(item);
  }

  for (const movie of movieMap.values()) {
    const item = makeImportedItem(`tvtime_${nowTs}_${idx++}`, movie.title, 'movie', movie.year || 2024, 'completed');
    item.diaryDate = movie.latestDate || '';
    item.personalNotes = 'Imported from TV Time GDPR CSV.';
    item.vibeTags = ['Imported', 'TV Time'];
    items.push(item);
  }

  return { items, format: 'TV Time GDPR CSV', error: '' };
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
