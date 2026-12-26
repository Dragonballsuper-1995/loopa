/**
 * Loopa Web — Backend Adapter
 * Bridges window.LoopaBackendAdapter with live Supabase Realtime + LWW sync,
 * user_metadata preferences & custom_collections, Cloudflare Worker AI search/recommendations,
 * and IndexedDB/localStorage offline persistence with a clean empty guest catalog start.
 */

import { DEFAULT_COLLECTION_ICON, normalizeCollectionIcon } from './collection-icons.js?v=30';

const root = typeof window !== 'undefined' ? window : (typeof globalThis !== 'undefined' ? globalThis : {});

const getStorage = () => {
  try {
    return root.localStorage || null;
  } catch {
    return null;
  }
};

const LOCAL_FALLBACK_POSTERS = new Set([
  './assets/fallback-odyssey.webp',
  './assets/fallback-thriller.webp',
  './assets/fallback-anime.webp',
  './assets/fallback-synthwave.webp',
]);

function cleanMediaUrl(url) {
  if (!url || typeof url !== 'string') return '';
  const trimmed = url.trim();
  if (!trimmed || trimmed.startsWith('data:image/svg+xml')) {
    return '';
  }
  if (trimmed.startsWith('./assets/')) {
    const pathOnly = trimmed.split('?')[0];
    return LOCAL_FALLBACK_POSTERS.has(pathOnly) ? trimmed : '';
  }
  return trimmed;
}

export const SEED_CATALOG = [];

export const DEFAULT_CUSTOM_COLLECTIONS = [
  {
    id: 'col_movies',
    name: 'Movies',
    emoji: 'clapper',
    accentIndex: 0,
    mediaIds: [],
    updatedAtMillis: Date.now(),
  },
  {
    id: 'col_series',
    name: 'Series',
    emoji: 'tv',
    accentIndex: 1,
    mediaIds: [],
    updatedAtMillis: Date.now(),
  },
  {
    id: 'col_animes',
    name: 'Anime',
    emoji: 'torii',
    accentIndex: 2,
    mediaIds: [],
    updatedAtMillis: Date.now(),
  },
];

function extractNumericId(item) {
  if (item.numericId && Number.isFinite(Number(item.numericId))) {
    return Number(item.numericId);
  }
  const tail = String(item.id || '').split('_').pop();
  const parsed = parseInt(tail, 10);
  if (Number.isFinite(parsed) && parsed > 0) return parsed;
  const digits = parseInt(String(item.id || '').replace(/\D/g, ''), 10);
  if (Number.isFinite(digits) && digits > 0) return digits;
  return Math.abs(String(item.id || item.title || '1').split('').reduce((a, b) => ((a << 5) - a + b.charCodeAt(0)) | 0, 0)) || 1;
}

function statusToListName(status) {
  switch (status) {
    case 'completed': return 'Completed';
    case 'plan_to_watch': return 'Plan to Watch';
    case 'on_hold': return 'On Hold';
    case 'dropped': return 'Dropped';
    case 'none': return 'None';
    default: return 'Watching';
  }
}

function listNameToStatus(listName) {
  const s = String(listName || 'Watching').toLowerCase();
  if (s.includes('complete') || s.includes('watched')) return 'completed';
  if (s.includes('plan')) return 'plan_to_watch';
  if (s.includes('hold')) return 'on_hold';
  if (s.includes('drop')) return 'dropped';
  if (s === 'none') return 'none';
  return 'watching';
}

/** Convert remote Supabase row + watched episodes into unified M3 MediaItem */
function remoteRowToM3Item(row, watchedEpisodes = [], localMeta = {}) {
  const mType = (row.media_type || 'movie').toLowerCase();
  const status = listNameToStatus(row.list_name);
  const genreArr = row.genres
    ? (Array.isArray(row.genres) ? row.genres : String(row.genres).split(',').map((g) => g.trim()).filter(Boolean))
    : [mType.toUpperCase()];

  const stableId = row.progress_backup && row.progress_backup.includes('_')
    ? row.progress_backup
    : `${mType}_${row.id}`;

  const mediaWatched = (watchedEpisodes || [])
    .filter((e) => Number(e.media_id) === Number(row.id) && e.media_type === mType);

  const watchedSet = new Set(
    mediaWatched.map((e) => `${e.season_number}:${e.episode_number}`)
  );

  let seasons = [];
  if (mType !== 'movie') {
    const maxWatchedSeason = mediaWatched.reduce(
      (maxS, e) => Math.max(maxS, Number(e.season_number) || 1),
      1
    );
    const sCount = Math.max(1, Number(row.total_seasons) || 1, maxWatchedSeason);
    const totalEps = Math.max(Number(row.total_episodes) || Number(row.current_episode) || 0, 1);
    const perSeason = Math.max(1, Math.ceil(totalEps / sCount));
    for (let sNum = 1; sNum <= sCount; sNum++) {
      const remaining = totalEps - (sNum - 1) * perSeason;
      const baseCount = sNum === sCount ? Math.max(1, remaining) : perSeason;
      const maxWatchedEpInSeason = mediaWatched
        .filter((e) => Number(e.season_number) === sNum)
        .reduce((maxE, e) => Math.max(maxE, Number(e.episode_number) || 0), 0);
      const count = Math.max(baseCount, maxWatchedEpInSeason);
      const eps = Array.from({ length: count }, (_, idx) => {
        const epNum = idx + 1;
        const isWatched = watchedSet.size > 0
          ? watchedSet.has(`${sNum}:${epNum}`)
          : (sNum === 1 && epNum <= (Number(row.current_episode) || 0));
        return {
          number: epNum,
          title: `Episode ${epNum}`,
          runtime: row.runtime || (mType === 'anime' ? 24 : 45),
          synopsis: `Season ${sNum} · Episode ${epNum}`,
          watched: isWatched,
        };
      });
      seasons.push({ seasonNumber: sNum, episodes: eps });
    }
  }

  const diaryDates = localMeta.diaryDates || {};
  const posterUrl = cleanMediaUrl(row.image_url);

  return {
    id: stableId,
    numericId: Number(row.id),
    provider: mType === 'anime' ? 'anilist' : 'tmdb',
    title: row.title || 'Untitled',
    mediaType: mType,
    releaseYear: parseInt(String(row.date || '').slice(0, 4), 10) || 2024,
    creator: row.director_studio || 'Creator',
    genres: genreArr,
    synopsis: row.personal_notes || 'Tracked in your Loopa library.',
    runtimeMinutes: row.runtime || (mType === 'movie' ? 120 : mType === 'anime' ? 24 : 45),
    communityScore: row.score ?? 8.0,
    userRating: row.user_rating ?? null,
    watchStatus: status,
    seasons,
    totalSeasons: Number(row.total_seasons) || seasons.length,
    totalEpisodes: Number(row.total_episodes) || seasons.reduce((a, s) => a + s.episodes.length, 0),
    personalNotes: row.personal_notes || '',
    diaryDate: diaryDates[stableId] || '',
    poster: posterUrl,
    backdrop: cleanMediaUrl(row.backdrop_url) || posterUrl,
    aiMatchPercent: 90,
    aiReasoning: `Tracked in your ${mType.toUpperCase()} library.`,
    vibeTags: genreArr,
    updatedAt: row.updated_at ? new Date(row.updated_at).getTime() : Date.now(),
  };
}

function getDiaryDatesMap() {
  const storage = getStorage();
  if (!storage) return {};
  try {
    return JSON.parse(storage.getItem('loopa_diary_dates_v1') || '{}');
  } catch {
    return {};
  }
}

function saveDiaryDatesMap(map) {
  const storage = getStorage();
  if (!storage) return;
  try {
    storage.setItem('loopa_diary_dates_v1', JSON.stringify(map));
  } catch {}
}

function normalizeStarterCollectionName(col) {
  if (!col || typeof col !== 'object') return col;
  if (col.id === 'col_animes' && col.name === 'Animes') {
    return { ...col, name: 'Anime' };
  }
  return col;
}

function remoteCollectionToM3(row) {
  if (!row) return null;
  const rawIds = row.media_ids ?? row.mediaIds;
  let mediaIds = [];
  if (Array.isArray(rawIds)) {
    mediaIds = rawIds.map(String);
  } else if (typeof rawIds === 'string') {
    try {
      const parsed = JSON.parse(rawIds);
      if (Array.isArray(parsed)) mediaIds = parsed.map(String);
    } catch {}
  }
  const updatedMs = row.updatedAtMillis != null
    ? Number(row.updatedAtMillis)
    : (row.updated_at ? new Date(row.updated_at).getTime() : Date.now());
  return normalizeStarterCollectionName({
    id: String(row.id),
    name: row.name || 'Untitled Collection',
    emoji: normalizeCollectionIcon(row.emoji),
    accentIndex: Number.isFinite(Number(row.accent_index ?? row.accentIndex))
      ? Number(row.accent_index ?? row.accentIndex)
      : 0,
    mediaIds,
    updatedAtMillis: Number.isFinite(updatedMs) ? updatedMs : Date.now(),
  });
}

function getCachedAuthUser() {
  const storage = getStorage();
  if (!storage) return null;
  try {
    for (let i = 0; i < storage.length; i++) {
      const k = storage.key(i);
      if (k && k.startsWith('sb-') && k.endsWith('-auth-token')) {
        const parsed = JSON.parse(storage.getItem(k) || 'null');
        if (parsed?.user?.id) return parsed.user;
      }
    }
  } catch {}
  return null;
}

function getActiveAuthUid() {
  return getCachedAuthUser()?.id || null;
}

export const DefaultLoopaBackendAdapter = {
  getCachedSessionUser() {
    return getCachedAuthUser();
  },
  getGuestCatalog() {
    return [];
  },

  getGuestCollections() {
    return structuredClone(DEFAULT_CUSTOM_COLLECTIONS);
  },

  loadCatalog() {
    const storage = getStorage();
    const diaryDates = getDiaryDatesMap();
    const uid = getActiveAuthUid();
    if (storage && uid) {
      // Signed-in Cloud-First: use cached user watchlist (never mix SEED_CATALOG)
      try {
        const remoteCache = storage.getItem(`loopa_wl_${uid}`);
        const epCache = JSON.parse(storage.getItem(`loopa_episodes_${uid}`) || '[]');
        if (remoteCache !== null) {
          const rows = JSON.parse(remoteCache);
          if (Array.isArray(rows)) {
            return rows.map((r) => remoteRowToM3Item(r, epCache, { diaryDates }));
          }
        }
      } catch {}
      return [];
    }

    if (storage) {
      // Guest / signed-out: read local M3 catalog cache (v2, or migrate v1)
      try {
        const raw = storage.getItem('loopa_m3e_catalog_v2') || storage.getItem('loopa_m3e_catalog_v1');
        if (raw) {
          const parsed = JSON.parse(raw);
          if (Array.isArray(parsed) && parsed.length > 0) {
            return parsed.map((item) => ({
              ...item,
              poster: cleanMediaUrl(item.poster),
              backdrop: cleanMediaUrl(item.backdrop),
              diaryDate: item.diaryDate || diaryDates[item.id] || '',
            }));
          }
        }
      } catch {}
    }

    return [];
  },

  loadCustomCollections() {
    const storage = getStorage();
    const uid = getActiveAuthUid();
    if (storage && uid) {
      // Signed-in Cloud-First: use cached user collections, or starter defaults before first sync
      try {
        const raw = storage.getItem(`loopa_collections_${uid}`);
        if (raw !== null) {
          const parsed = JSON.parse(raw);
          if (Array.isArray(parsed)) {
            return parsed.map(remoteCollectionToM3).filter(Boolean);
          }
        }
      } catch {}
      return structuredClone(DEFAULT_CUSTOM_COLLECTIONS);
    }

    if (storage) {
      try {
        const raw = storage.getItem('loopa_custom_collections_v1');
        if (raw !== null) {
          const parsed = JSON.parse(raw);
          if (Array.isArray(parsed)) return parsed.map(normalizeStarterCollectionName);
        }
      } catch {}
    }
    return structuredClone(DEFAULT_CUSTOM_COLLECTIONS);
  },

  saveCustomCollectionsLocalOnly(collections, userIdOverride = null) {
    const storage = getStorage();
    if (!storage || !Array.isArray(collections)) return;
    const uid = userIdOverride || getActiveAuthUid();
    try {
      if (uid) {
        const rows = root.SBCollections
          ? collections.map((c) => root.SBCollections.buildRow(uid, c))
          : collections;
        storage.setItem(`loopa_collections_${uid}`, JSON.stringify(rows));
      } else {
        storage.setItem('loopa_custom_collections_v1', JSON.stringify(collections));
      }
    } catch {}
  },

  saveCustomCollections(collections) {
    this.saveCustomCollectionsLocalOnly(collections);
    const storage = getStorage();
    this.syncUserPreferences(
      storage?.getItem('loopa_palette_v2') || 'electric_lavender',
      storage?.getItem('loopa_theme_v2') || 'light'
    );
  },

  async createCollection(colOrName, allCollectionsOrEmoji = null, accentIndex = 0) {
    const col = typeof colOrName === 'object' && colOrName !== null
      ? { ...colOrName, emoji: normalizeCollectionIcon(colOrName.emoji) }
      : {
          id: `col_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
          name: String(colOrName || '').trim() || 'Untitled Collection',
          emoji: typeof allCollectionsOrEmoji === 'string' ? normalizeCollectionIcon(allCollectionsOrEmoji) : DEFAULT_COLLECTION_ICON,
          accentIndex: Number(accentIndex) % 5,
          mediaIds: [],
          updatedAtMillis: Date.now(),
        };
    const allCollections = Array.isArray(allCollectionsOrEmoji) ? allCollectionsOrEmoji : null;
    if (allCollections) {
      this.saveCustomCollectionsLocalOnly(allCollections);
    }
    if (!root.SBAuth || !root.SBCollections) return col;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return col;
      await root.SBCollections.upsert(user.id, col);
    } catch (e) {
      console.warn('[BackendAdapter] createCollection sync deferred:', e?.message || e);
    }
    return col;
  },

  async toggleMediaInCollection(colOrId, itemIdOrList = null, allCollections = null) {
    let col = typeof colOrId === 'object' && colOrId !== null ? colOrId : null;
    const list = Array.isArray(allCollections)
      ? allCollections
      : (Array.isArray(itemIdOrList) ? itemIdOrList : null);
    if (!col && typeof colOrId === 'string' && list) {
      col = list.find((c) => c.id === colOrId) || null;
      if (col && typeof itemIdOrList === 'string') {
        if (!Array.isArray(col.mediaIds)) col.mediaIds = [];
        if (col.mediaIds.includes(itemIdOrList)) {
          col.mediaIds = col.mediaIds.filter((id) => id !== itemIdOrList);
        } else {
          col.mediaIds.unshift(itemIdOrList);
        }
        col.updatedAtMillis = Math.max(Date.now(), (col.updatedAtMillis || 0) + 1);
      }
    }
    if (list) {
      this.saveCustomCollectionsLocalOnly(list);
    }
    if (!col || !root.SBAuth || !root.SBCollections) return col;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return col;
      await root.SBCollections.upsert(user.id, col);
    } catch (e) {
      console.warn('[BackendAdapter] toggleMediaInCollection sync deferred:', e?.message || e);
    }
    return col;
  },

  async deleteCollection(colId, allCollections = null) {
    if (Array.isArray(allCollections)) {
      this.saveCustomCollectionsLocalOnly(allCollections);
    }
    if (!colId || !root.SBAuth || !root.SBCollections) return;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return;
      await root.SBCollections.remove(user.id, colId);
    } catch (e) {
      console.warn('[BackendAdapter] deleteCollection sync deferred:', e?.message || e);
    }
  },

  saveCatalogLocalOnly(items) {
    const storage = getStorage();
    if (!storage) return;
    try {
      storage.setItem('loopa_m3e_catalog_v2', JSON.stringify(items));
      const diaryMap = {};
      items.forEach((item) => {
        if (item.diaryDate) diaryMap[item.id] = item.diaryDate;
      });
      saveDiaryDatesMap({ ...getDiaryDatesMap(), ...diaryMap });
    } catch {}
  },

  saveCatalog(items, mutatedItem = null) {
    this.saveCatalogLocalOnly(items);
    if (mutatedItem) {
      this.upsertMediaItem(mutatedItem).catch(() => {});
    }
  },

  async upsertMediaItem(item) {
    if (!item) return;
    if (item.diaryDate) {
      const dMap = getDiaryDatesMap();
      dMap[item.id] = item.diaryDate;
      saveDiaryDatesMap(dMap);
    }

    if (!root.SBAuth || !root.SBList) return;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return;

      const numId = extractNumericId(item);
      item.numericId = numId;
      const listName = statusToListName(item.watchStatus);

      if (item.watchStatus === 'none') {
        await root.SBList.remove(user.id, numId, item.mediaType);
        return;
      }

      const existing = await root.SBList.find(user.id, numId, item.mediaType);
      const totalEps = (item.seasons || []).reduce((acc, s) => acc + s.episodes.length, 0) || item.totalEpisodes || 0;
      const watchedEps = (item.seasons || []).reduce((acc, s) => acc + s.episodes.filter((e) => e.watched).length, 0);
      const activeSeason = (item.seasons || []).find((s) => s.episodes.some((e) => !e.watched))?.seasonNumber
        || (item.seasons || []).slice(-1)[0]?.seasonNumber
        || 1;

      const payloadObj = {
        id: numId,
        stableId: item.id,
        title: item.title,
        posterUrl: item.poster,
        year: String(item.releaseYear || ''),
        score: item.communityScore,
        mediaType: item.mediaType,
        currentSeason: activeSeason,
        currentEpisode: watchedEps,
        totalEpisodes: totalEps,
        totalSeasons: Math.max((item.seasons || []).length, item.totalSeasons || 0),
        userRating: item.userRating ?? null,
        personalNotes: item.personalNotes || null,
        runtime: item.runtimeMinutes || null,
        genres: item.genres || [],
        directorStudio: item.creator || null,
      };

      if (existing) {
        await root.SBList.update(user.id, numId, item.mediaType, {
          title: item.title,
          image_url: item.poster,
          list_name: listName,
          user_rating: item.userRating ?? null,
          personal_notes: item.personalNotes || null,
          current_season: activeSeason,
          current_episode: watchedEps,
          total_episodes: totalEps,
          total_seasons: Math.max((item.seasons || []).length, item.totalSeasons || 0),
          progress_backup: item.id,
        }, payloadObj);
      } else {
        await root.SBList.add(user.id, payloadObj, listName);
      }

      // Sync episode rows if series/anime has watched episodes
      if (item.mediaType !== 'movie' && root.SBWatchedEpisodes && Array.isArray(item.seasons)) {
        const watchedRows = [];
        item.seasons.forEach((s) => {
          (s.episodes || []).forEach((ep) => {
            if (ep.watched) {
              watchedRows.push({
                mediaId: numId,
                mediaType: item.mediaType,
                seasonNumber: s.seasonNumber,
                episodeNumber: ep.number,
              });
            }
          });
        });
        if (watchedRows.length > 0) {
          await root.SBWatchedEpisodes.addBulk(user.id, watchedRows);
        }
      }
    } catch (e) {
      console.warn('[BackendAdapter] upsertMediaItem sync deferred:', e?.message || e);
    }
  },

  async removeMediaItem(item) {
    if (!item || !root.SBAuth || !root.SBList) return;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return;
      const numId = extractNumericId(item);
      await root.SBList.remove(user.id, numId, item.mediaType);
      if (root.SBWatchedEpisodes) {
        await root.SBWatchedEpisodes.removeAll(user.id, numId, item.mediaType);
      }
    } catch (e) {
      console.warn('[BackendAdapter] removeMediaItem deferred:', e?.message || e);
    }
  },

  async syncEpisodeToggle(item, seasonNumber, episodeNumber, watched) {
    if (!item || !root.SBAuth || !root.SBWatchedEpisodes) return;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return;
      const numId = extractNumericId(item);
      if (watched) {
        await root.SBWatchedEpisodes.add(user.id, numId, item.mediaType, seasonNumber, episodeNumber);
      } else {
        await root.SBWatchedEpisodes.remove(user.id, numId, item.mediaType, seasonNumber, episodeNumber);
      }
    } catch {}
  },

  /** Fetch fresh remote watchlist + watched episodes from Supabase */
  async fetchRemoteCatalog() {
    if (!root.SBAuth || !root.SBList || (typeof navigator !== 'undefined' && !navigator.onLine)) return null;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return null;
      if (root.OfflineSync) {
        await root.OfflineSync.attemptSync();
      }
      const [rows, eps] = await Promise.all([
        root.SBList.getAll(user.id, { throwOnError: true }),
        root.SBWatchedEpisodes ? root.SBWatchedEpisodes.getAllForUser(user.id, { throwOnError: true }) : Promise.resolve([]),
      ]);
      const diaryDates = getDiaryDatesMap();
      if (Array.isArray(rows)) {
        return rows.map((r) => remoteRowToM3Item(r, eps || [], { diaryDates }));
      }
    } catch (e) {
      console.warn('[BackendAdapter] Remote catalog fetch fallback:', e?.message || e);
    }
    return null;
  },

  /** Fetch fresh remote custom collections from public.collections */
  async fetchRemoteCollections() {
    if (!root.SBAuth || !root.SBCollections || (typeof navigator !== 'undefined' && !navigator.onLine)) return null;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return null;
      if (root.OfflineSync) {
        await root.OfflineSync.attemptSync();
      }
      const rows = await root.SBCollections.getAll(user.id, { throwOnError: true });
      if (Array.isArray(rows)) {
        return rows.map(remoteCollectionToM3).filter(Boolean);
      }
    } catch (e) {
      console.warn('[BackendAdapter] Remote collections fetch fallback:', e?.message || e);
    }
    return null;
  },

  /** Pull user_metadata (color_world, theme_mode, diary_dates) */
  async fetchUserMetadata() {
    if (!root.SBAuth) return null;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return null;
      return user.user_metadata || null;
    } catch {
      return null;
    }
  },

  /** Sync theme and color world with Supabase User Metadata */
  async syncUserPreferences(palette, themeMode, _customCollections = null) {
    if (!root.SBAuth || (typeof navigator !== 'undefined' && !navigator.onLine)) return;
    try {
      const user = await root.SBAuth.getUser();
      if (!user) return;
      const patch = {
        color_world: palette,
        theme_mode: themeMode,
        diary_dates: getDiaryDatesMap(),
      };
      await root.SBAuth.updateUserMetadata(patch);
    } catch (e) {
      console.warn('[BackendAdapter] syncUserPreferences warning:', e?.message || e);
    }
  },

  async signIn(email, password) {
    if (!root.SBAuth) throw new Error('Supabase SDK not ready');
    return await root.SBAuth.signIn(email, password);
  },

  async signUp(email, password) {
    if (!root.SBAuth) throw new Error('Supabase SDK not ready');
    return await root.SBAuth.signUp(email, password);
  },

  async signOut() {
    const storage = getStorage();
    if (storage) {
      try {
        storage.removeItem('loopa_m3e_catalog_v2');
        storage.removeItem('loopa_m3e_catalog_v1');
        storage.removeItem('loopa_custom_collections_v1');
      } catch {}
    }
    if (root.OfflineSync) {
      root.OfflineSync.saveQueue([]);
    }
    if (root.SBAuth) {
      await root.SBAuth.signOut();
    }
  },

  async getCurrentUser() {
    if (!root.SBAuth) return null;
    return await root.SBAuth.getUser();
  },

  getSyncStatus() {
    if (root.OfflineSync) return root.OfflineSync.getStatus();
    return { isSyncing: false, pendingCount: 0, lastSyncTime: 0, lastError: null, online: true };
  },

  async syncNow(catalog, palette, themeMode, customCollections) {
    const storage = getStorage();
    const user = await this.getCurrentUser();
    if (!user) return { ok: false, error: 'Sign in required to sync with Supabase.' };

    // Push any local tracked items not yet queued
    const localData = storage ? JSON.parse(storage.getItem(`loopa_wl_${user.id}`) || '[]') : [];
    const tracked = (catalog || []).filter((i) => i.watchStatus !== 'none');
    for (const item of tracked) {
      const numId = extractNumericId(item);
      const exists = localData.some((r) => Number(r.id) === numId && r.media_type === item.mediaType);
      if (!exists) {
        await this.upsertMediaItem(item);
      }
    }

    const syncRes = root.OfflineSync ? await root.OfflineSync.attemptSync() : { pendingCount: 0 };
    await this.syncUserPreferences(palette, themeMode, customCollections);
    const [remoteItems, remoteCollections] = await Promise.all([
      this.fetchRemoteCatalog(),
      this.fetchRemoteCollections(),
    ]);
    return {
      ok: !syncRes.lastError,
      error: syncRes.lastError || null,
      pendingCount: syncRes.pendingCount || 0,
      remoteItems,
      remoteCollections,
    };
  },

  /** Subscribe to live Supabase Realtime LWW mutations for media_items, watched_episodes, and collections */
  initRealtime(callbacksOrOnInsertOrUpdate, onDelete = null) {
    const callbacks = typeof callbacksOrOnInsertOrUpdate === 'function'
      ? { onMediaUpsert: callbacksOrOnInsertOrUpdate, onMediaDelete: onDelete }
      : (callbacksOrOnInsertOrUpdate || {});

    if (!root.SBAuth || !root.SBList || (typeof navigator !== 'undefined' && !navigator.onLine)) return Promise.resolve();
    return root.SBAuth.getUser().then((user) => {
      if (!user) return;
      const getCachedEpisodes = () => {
        try {
          return JSON.parse(getStorage()?.getItem(`loopa_episodes_${user.id}`) || '[]');
        } catch {
          return [];
        }
      };

      root.SBList.subscribeToChanges(
        user.id,
        (row) => {
          callbacks.onMediaUpsert?.(remoteRowToM3Item(row, getCachedEpisodes(), { diaryDates: getDiaryDatesMap() }));
        },
        (row) => {
          callbacks.onMediaUpsert?.(remoteRowToM3Item(row, getCachedEpisodes(), { diaryDates: getDiaryDatesMap() }));
        },
        (oldRow) => {
          if (oldRow) {
            callbacks.onMediaDelete?.(oldRow.id, oldRow.media_type);
          }
        }
      );

      if (root.SBWatchedEpisodes?.subscribeToEpisodeChanges) {
        root.SBWatchedEpisodes.subscribeToEpisodeChanges(
          user.id,
          (epRow) => callbacks.onEpisodeChange?.('INSERT', epRow),
          (epRow) => callbacks.onEpisodeChange?.('UPDATE', epRow),
          (oldEpRow) => callbacks.onEpisodeChange?.('DELETE', oldEpRow)
        );
      }

      if (root.SBCollections?.subscribeToChanges) {
        root.SBCollections.subscribeToChanges(
          user.id,
          (colRow) => {
            const col = remoteCollectionToM3(colRow);
            if (col) callbacks.onCollectionUpsert?.(col);
          },
          (colRow) => {
            const col = remoteCollectionToM3(colRow);
            if (col) callbacks.onCollectionUpsert?.(col);
          },
          (oldColRow) => {
            if (oldColRow?.id != null) {
              callbacks.onCollectionDelete?.(String(oldColRow.id));
            }
          }
        );
      }
    }).catch(() => {});
  },

  /** Live AI Semantic Vibe Search via /api/search/semantic */
  async semanticVibeSearch(catalog, prompt, typeFilter = null, signal = null) {
    const cleanPrompt = (prompt || '').trim();
    if (!cleanPrompt) return [];

    let remoteError = null;
    if (root.API && typeof root.API.searchSemantic === 'function') {
      try {
        const edgeResults = await root.API.searchSemantic(cleanPrompt, signal);
        if (Array.isArray(edgeResults) && edgeResults.length > 0) {
          const seenKeys = new Set();
          const deduped = [];
          for (const r of edgeResults) {
            if (typeFilter && (!r.mediaType || r.mediaType.toLowerCase() !== typeFilter.toLowerCase())) {
              continue;
            }
            const mType = (r.mediaType || 'movie').toLowerCase();
            const dedupeKey = `${mType}_${(r.title || '').trim().toLowerCase()}`;
            if (seenKeys.has(dedupeKey)) continue;
            seenKeys.add(dedupeKey);
            deduped.push(r);
          }
          return deduped.map((r) => {
              const mType = (r.mediaType || 'movie').toLowerCase();
              const matchId = `${mType}_${r.id}`;
              const existing = (catalog || []).find((c) => c.id === matchId || c.numericId === Number(r.id));
              const item = existing ? { ...existing, aiReason: r.aiReason || existing.aiReasoning } : {
                id: matchId,
                numericId: Number(r.id),
                provider: r.provider || (mType === 'anime' ? 'anilist' : 'tmdb'),
                title: r.title || 'Untitled',
                mediaType: mType,
                releaseYear: parseInt(r.year, 10) || 2024,
                creator: (r.provider || 'TMDB').toUpperCase(),
                genres: [mType.toUpperCase()],
                synopsis: r.aiReason || 'Discovered via Gemini AI Vibe Search.',
                runtimeMinutes: mType === 'movie' ? 120 : mType === 'anime' ? 24 : 45,
                communityScore: r.score || 8.0,
                userRating: null,
                watchStatus: 'none',
                seasons: [],
                totalSeasons: mType === 'movie' ? 0 : 1,
                personalNotes: '',
                diaryDate: '',
                poster: cleanMediaUrl(r.posterUrl),
                backdrop: cleanMediaUrl(r.backdropUrl || r.posterUrl),
                aiMatchPercent: 96,
                aiReasoning: r.aiReason || `Matches "${cleanPrompt}"`,
                vibeTags: [mType],
              };
              return {
                item,
                matchPercent: r.isAiMatch ? 96 : 88,
                reasoning: r.aiReason || `Matches "${cleanPrompt}"`,
              };
            });
        }
      } catch (e) {
        if (e.name === 'AbortError') throw e;
        remoteError = e;
        console.warn('[BackendAdapter] Semantic search fallback:', e?.message || e);
      }
    }

    // Offline local semantic fallback
    const tokens = cleanPrompt.toLowerCase().split(/[^a-z0-9]+/).filter((t) => t.length >= 3);
    if (tokens.length === 0) {
      if (remoteError) throw remoteError;
      return [];
    }
    const pool = (catalog || []).filter((i) => !typeFilter || i.mediaType === typeFilter);
    const localMatches = pool
      .map((item) => {
        const corpus = `${item.title} ${item.synopsis} ${item.aiReasoning} ${(item.genres || []).join(' ')} ${(item.vibeTags || []).join(' ')}`.toLowerCase();
        const hits = tokens.filter((t) => corpus.includes(t)).length;
        const score = Math.min(99, 76 + hits * 10 + ((item.aiMatchPercent || 90) % 6));
        return {
          item,
          hits,
          matchPercent: score,
          reasoning: hits > 0 ? `Resonates with "${cleanPrompt}" — ${item.aiReasoning}` : item.aiReasoning,
        };
      })
      .filter((x) => x.hits > 0)
      .sort((a, b) => b.hits - a.hits || b.matchPercent - a.matchPercent);
    if (localMatches.length === 0 && remoteError) {
      throw remoteError;
    }
    return localMatches;
  },

  suggestedVibePrompts: [
    'Dystopian neon city with synthwave rain',
    'Cozy bittersweet fantasy journey',
    'Mind-bending sci-fi mystery thriller',
    'Grand desert sci-fi epic',
    '90s dark psychological anime thriller',
  ],
};

export const LoopaBackendAdapter = root.LoopaBackendAdapter || DefaultLoopaBackendAdapter;
root.LoopaBackendAdapter = LoopaBackendAdapter;
