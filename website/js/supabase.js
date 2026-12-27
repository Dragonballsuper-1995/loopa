/**
 * Loopa Web — Supabase Layer
 * Wraps auth, user_metadata sync, real-time channels, offline LWW sync,
 * and the shared `media_items`, `watched_episodes` & `collections` tables.
 *
 * Table schema (media_items):
 *   id INTEGER, user_id UUID, title TEXT, image_url TEXT, date TEXT,
 *   score DOUBLE, list_name TEXT, media_type TEXT,
 *   current_season INT, current_episode INT,
 *   total_episodes INT, total_seasons INT,
 *   progress_string TEXT, user_rating INT, personal_notes TEXT,
 *   runtime INT, genres TEXT, director_studio TEXT, progress_backup TEXT,
 *   updated_at TIMESTAMPTZ DEFAULT now()
 *   PRIMARY KEY (id, user_id, media_type)
 *
 * watched_episodes table schema:
 *   id BIGSERIAL, media_id INTEGER, user_id UUID, media_type TEXT,
 *   season_number INT, episode_number INT,
 *   watched_at TIMESTAMPTZ DEFAULT now(),
 *   updated_at TIMESTAMPTZ DEFAULT now()
 *   UNIQUE (user_id, media_id, media_type, season_number, episode_number)
 *
 * collections table schema:
 *   id TEXT, user_id UUID, name TEXT, emoji TEXT,
 *   accent_index INT, media_ids TEXT[] / JSONB,
 *   updated_at TIMESTAMPTZ DEFAULT now()
 */

let _db = null;

function getDB() {
    if (!_db) {
        if (!window.supabase || typeof window.supabase.createClient !== 'function') {
            throw new Error('Supabase SDK failed to load');
        }
        const { createClient } = window.supabase;
        _db = createClient(CONFIG.SUPABASE_URL, CONFIG.SUPABASE_KEY);
    }
    return _db;
}

const ALLOWED_MEDIA_COLUMNS = new Set([
    'id', 'user_id', 'title', 'image_url', 'date', 'score', 'list_name',
    'media_type', 'current_season', 'current_episode', 'total_episodes',
    'total_seasons', 'progress_string', 'user_rating', 'personal_notes',
    'runtime', 'genres', 'director_studio', 'progress_backup', 'updated_at',
]);

function pickMediaColumns(obj) {
    const clean = {};
    for (const key of ALLOWED_MEDIA_COLUMNS) {
        if (obj[key] !== undefined) clean[key] = obj[key];
    }
    return clean;
}

const ALLOWED_COLLECTION_COLUMNS = new Set([
    'id', 'user_id', 'name', 'emoji', 'accent_index', 'media_ids', 'updated_at',
]);

function pickCollectionColumns(obj) {
    const clean = {};
    for (const key of ALLOWED_COLLECTION_COLUMNS) {
        if (obj[key] !== undefined) clean[key] = obj[key];
    }
    return clean;
}

// ── Auth ──────────────────────────────────────────────────────────────────────

const SBAuth = {
    async signIn(email, password) {
        const { data, error } = await getDB().auth.signInWithPassword({ email, password });
        if (error) throw error;
        return data.user;
    },

    async signUp(email, password) {
        const { data, error } = await getDB().auth.signUp({ email, password });
        if (error) throw error;
        return { user: data.user, session: data.session };
    },

    async signOut() {
        if (SBList._subscription) {
            try { await getDB().removeChannel(SBList._subscription); } catch {}
            SBList._subscription = null;
        }
        if (SBWatchedEpisodes._subscription) {
            try { await getDB().removeChannel(SBWatchedEpisodes._subscription); } catch {}
            SBWatchedEpisodes._subscription = null;
        }
        if (SBCollections._subscription) {
            try { await getDB().removeChannel(SBCollections._subscription); } catch {}
            SBCollections._subscription = null;
        }
        const { error } = await getDB().auth.signOut();
        if (error) throw error;
    },

    async getUser() {
        try {
            const { data: { session }, error: sessErr } = await getDB().auth.getSession();
            if (sessErr || !session) return null;
            const { data: { user }, error } = await getDB().auth.getUser();
            if (error) return session.user || null;
            return user || session.user || null;
        } catch {
            return null;
        }
    },

    async getSession() {
        try {
            const { data: { session }, error } = await getDB().auth.getSession();
            if (error) return null;
            return session;
        } catch {
            return null;
        }
    },

    async getAccessToken() {
        try {
            const session = await this.getSession();
            return session?.access_token || null;
        } catch {
            return null;
        }
    },

    async updateUserMetadata(patch) {
        const user = await this.getUser();
        if (!user) return null;
        const merged = { ...(user.user_metadata || {}), ...patch };
        const { data, error } = await getDB().auth.updateUser({ data: merged });
        if (error) throw error;
        return data.user;
    },

    onAuthStateChange(callback) {
        return getDB().auth.onAuthStateChange(callback);
    },
};

// ── Offline LWW Sync Manager ──────────────────────────────────────────────────

const OfflineSync = {
    _isSyncing: false,
    _lastError: null,
    _listeners: new Set(),

    onStatusChange(fn) {
        this._listeners.add(fn);
        return () => this._listeners.delete(fn);
    },

    _notify() {
        const status = this.getStatus();
        this._listeners.forEach((fn) => {
            try { fn(status); } catch {}
        });
    },

    getStatus() {
        return {
            isSyncing: this._isSyncing,
            pendingCount: this.getQueue().length,
            lastSyncTime: parseInt(localStorage.getItem('lastSyncTime') || '0', 10) || 0,
            lastError: this._lastError,
            online: typeof navigator !== 'undefined' ? navigator.onLine : true,
        };
    },

    getQueue() {
        try {
            return JSON.parse(localStorage.getItem('loopa_sync_queue') || '[]');
        } catch {
            return [];
        }
    },

    saveQueue(q) {
        localStorage.setItem('loopa_sync_queue', JSON.stringify(q));
        if (window.IDBStore) {
            window.IDBStore.clear('sync_queue')
                .then(() => window.IDBStore.putBulk('sync_queue', q))
                .catch(() => {});
        }
        this._notify();
    },

    enqueue(operation) {
        const q = this.getQueue();
        const opId = `${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
        const opWithTs = { ...operation, timestamp: Date.now(), opId };
        q.push(opWithTs);
        this.saveQueue(q);
        if (typeof navigator === 'undefined' || navigator.onLine) {
            this.attemptSync();
        }
    },

    async attemptSync() {
        if ((typeof navigator !== 'undefined' && !navigator.onLine) || this._isSyncing) {
            return this.getStatus();
        }

        const rawQ = this.getQueue();
        if (rawQ.length === 0) return this.getStatus();

        // Ensure authenticated Supabase session before hitting remote tables
        const user = await SBAuth.getUser();
        if (!user) return this.getStatus();

        this._isSyncing = true;
        this._lastError = null;
        this._notify();

        try {
            let q = this.getQueue();
            const optimizedQ = [];
            let epRun = [];
            const flushEpRun = () => {
                if (epRun.length === 1) {
                    optimizedQ.push(epRun[0]);
                } else if (epRun.length > 1) {
                    // Deduplicate by unique conflict key (preserving last write in causal order)
                    // so Postgres ON CONFLICT DO UPDATE never sees duplicate keys in one batch.
                    const dedupedByKey = new Map();
                    for (const o of epRun) {
                        const d = o.data || {};
                        const k = `${d.user_id}|${d.media_id}|${d.media_type}|${d.season_number}|${d.episode_number}`;
                        dedupedByKey.set(k, d);
                    }
                    optimizedQ.push({
                        type: 'EPISODE_ADD_BULK',
                        data: Array.from(dedupedByKey.values()),
                        collapsedOpIds: epRun.map((o) => o.opId || o.timestamp),
                        timestamp: epRun[epRun.length - 1].timestamp || Date.now(),
                        opId: `bulk_${epRun[0].opId || Date.now()}`,
                    });
                }
                epRun = [];
            };
            for (const op of q) {
                if (op.type === 'EPISODE_ADD') {
                    epRun.push(op);
                } else {
                    flushEpRun();
                    optimizedQ.push(op);
                }
            }
            flushEpRun();
            q = optimizedQ;

            const processedIds = new Set();
            const attemptedIds = new Set();
            let hasNewPendingDuringRun = false;

            for (const op of q) {
                const keyToken = op.opId || op.timestamp;
                attemptedIds.add(keyToken);
                if (Array.isArray(op.collapsedOpIds)) {
                    op.collapsedOpIds.forEach((cid) => attemptedIds.add(cid));
                }
                try {
                    const db = getDB();

                    if (op.type === 'ADD') {
                        const rowData = pickMediaColumns(op.data);
                        delete rowData.updated_at;
                        const { error: addErr } = await db
                            .from(CONFIG.DB_TABLE)
                            .upsert(rowData, { onConflict: 'id,user_id,media_type' });
                        if (addErr) throw addErr;
                    } else if (op.type === 'UPDATE') {
                        const updateData = pickMediaColumns(op.data);
                        delete updateData.updated_at;
                        if (op.fullRow) {
                            // Single conditional upsert (resolution=merge-duplicates) — server BEFORE UPDATE trigger sets updated_at
                            const upsertRow = pickMediaColumns({
                                ...op.fullRow,
                                ...updateData,
                                id: op.keys.id,
                                user_id: op.keys.user_id,
                                media_type: op.keys.media_type,
                                title: op.fullRow.title || updateData.title || 'Untitled',
                                list_name: updateData.list_name || op.fullRow.list_name || 'Watching',
                            });
                            delete upsertRow.updated_at;
                            const { error: upErr } = await db
                                .from(CONFIG.DB_TABLE)
                                .upsert(upsertRow, { onConflict: 'id,user_id,media_type' });
                            if (upErr) throw upErr;
                        } else {
                            const { error: updErr } = await db
                                .from(CONFIG.DB_TABLE)
                                .update(updateData)
                                .eq('id', op.keys.id)
                                .eq('user_id', op.keys.user_id)
                                .eq('media_type', op.keys.media_type);
                            if (updErr) throw updErr;
                        }
                    } else if (op.type === 'REMOVE') {
                        const { error: delErr } = await db
                            .from(CONFIG.DB_TABLE)
                            .delete()
                            .eq('id', op.keys.id)
                            .eq('user_id', op.keys.user_id)
                            .eq('media_type', op.keys.media_type);
                        if (delErr) throw delErr;
                    } else if (op.type === 'EPISODE_ADD') {
                        const { error: epErr } = await db
                            .from('watched_episodes')
                            .upsert(op.data, {
                                onConflict: 'user_id,media_id,media_type,season_number,episode_number',
                            });
                        if (epErr) throw epErr;
                    } else if (op.type === 'EPISODE_ADD_BULK') {
                        const { error: epBulkErr } = await db
                            .from('watched_episodes')
                            .upsert(op.data, {
                                onConflict: 'user_id,media_id,media_type,season_number,episode_number',
                            });
                        if (epBulkErr) throw epBulkErr;
                    } else if (op.type === 'EPISODE_REMOVE') {
                        const { error: epDelErr } = await db
                            .from('watched_episodes')
                            .delete()
                            .match(op.keys);
                        if (epDelErr) throw epDelErr;
                    } else if (op.type === 'EPISODE_REMOVE_ALL') {
                        const { error: epAllErr } = await db
                            .from('watched_episodes')
                            .delete()
                            .eq('user_id', op.keys.user_id)
                            .eq('media_id', op.keys.media_id)
                            .eq('media_type', op.keys.media_type);
                        if (epAllErr) throw epAllErr;
                    } else if (op.type === 'COLLECTION_UPSERT') {
                        const rowData = pickCollectionColumns(op.data);
                        delete rowData.updated_at;
                        const { error: upErr } = await db
                            .from('collections')
                            .upsert(rowData, { onConflict: 'id,user_id' });
                        if (upErr) throw upErr;
                    } else if (op.type === 'COLLECTION_DELETE') {
                        const { error: delErr } = await db
                            .from('collections')
                            .delete()
                            .eq('id', op.keys.id)
                            .eq('user_id', op.keys.user_id);
                        if (delErr) throw delErr;
                    }

                    processedIds.add(keyToken);
                    if (Array.isArray(op.collapsedOpIds)) {
                        op.collapsedOpIds.forEach((cid) => processedIds.add(cid));
                    }
                } catch (e) {
                    this._lastError = e?.message || 'Sync error';
                    console.error('[OfflineSync] Failed for operation', op.type, e);
                }
            }

            const currentQ = this.getQueue();
            const remaining = currentQ.filter((item) => !processedIds.has(item.opId || item.timestamp));
            this.saveQueue(remaining);
            hasNewPendingDuringRun = remaining.some((item) => !attemptedIds.has(item.opId || item.timestamp));

            if (remaining.length === 0) {
                localStorage.setItem('lastSyncTime', String(Date.now()));
                this._lastError = null;
            }
            if (hasNewPendingDuringRun && (typeof navigator === 'undefined' || navigator.onLine)) {
                setTimeout(() => { this.attemptSync(); }, 50);
            }
        } finally {
            this._isSyncing = false;
            this._notify();
        }
        return this.getStatus();
    },
};

if (typeof window !== 'undefined') {
    window.addEventListener('online', () => OfflineSync.attemptSync());
}

// ── Watchlist CRUD ────────────────────────────────────────────────────────────

const SBList = {
    _subscription: null,

    async getAll(userId, options = {}) {
        const { throwOnError = false } = options;
        if (typeof navigator === 'undefined' || navigator.onLine) {
            try {
                await OfflineSync.attemptSync();
                const { data, error } = await getDB()
                    .from(CONFIG.DB_TABLE)
                    .select('*')
                    .eq('user_id', userId)
                    .order('updated_at', { ascending: false });
                if (error) throw error;
                if (data) {
                    localStorage.setItem(`loopa_wl_${userId}`, JSON.stringify(data));
                    if (window.IDBStore) {
                        await window.IDBStore.clear('watchlist').catch(() => {});
                        await window.IDBStore.saveWatchlistForUser(userId, data);
                    }
                    return data;
                }
            } catch (e) {
                if (throwOnError) throw e;
                console.warn('[SBList] Network fetch failed, falling back to local storage:', e?.message || e);
            }
        } else if (throwOnError) {
            throw new Error('Offline');
        }

        if (window.IDBStore) {
            try {
                const idbData = await window.IDBStore.getWatchlistForUser(userId);
                if (idbData && idbData.length > 0) return idbData;
            } catch {}
        }

        try {
            return JSON.parse(localStorage.getItem(`loopa_wl_${userId}`) || '[]');
        } catch {
            return [];
        }
    },

    buildRow(userId, mediaItem, listName = 'Watching') {
        return pickMediaColumns({
            id:               Number(mediaItem.id),
            user_id:          userId,
            title:            mediaItem.title || 'Untitled',
            image_url:        mediaItem.posterUrl || mediaItem.poster || null,
            date:             mediaItem.year ? String(mediaItem.year) : (mediaItem.releaseYear ? String(mediaItem.releaseYear) : null),
            score:            mediaItem.score ?? mediaItem.communityScore ?? null,
            list_name:        listName,
            media_type:       mediaItem.mediaType || 'movie',
            current_season:   mediaItem.currentSeason || 1,
            current_episode:  mediaItem.currentEpisode || 0,
            total_episodes:   mediaItem.totalEpisodes || 0,
            total_seasons:    mediaItem.totalSeasons || 0,
            progress_string:  mediaItem.progressString || null,
            user_rating:      mediaItem.userRating ?? null,
            personal_notes:   mediaItem.personalNotes || null,
            runtime:          mediaItem.runtime ? parseInt(String(mediaItem.runtime).replace(/\D/g, ''), 10) || null : (mediaItem.runtimeMinutes || null),
            genres:           Array.isArray(mediaItem.genres) ? mediaItem.genres.join(',') : (mediaItem.genre || null),
            director_studio:  mediaItem.directorStudio || mediaItem.creator || mediaItem.studio || mediaItem.director || null,
            progress_backup:  mediaItem.stableId || `${mediaItem.mediaType || 'movie'}_${mediaItem.id}`,
            updated_at:       new Date().toISOString(),
        });
    },

    async add(userId, mediaItem, listName = 'Watching') {
        const row = this.buildRow(userId, mediaItem, listName);
        const localData = JSON.parse(localStorage.getItem(`loopa_wl_${userId}`) || '[]');
        const idx = localData.findIndex((i) => i.id === row.id && i.media_type === row.media_type);
        if (idx >= 0) localData[idx] = row;
        else localData.unshift(row);
        localStorage.setItem(`loopa_wl_${userId}`, JSON.stringify(localData));

        if (window.IDBStore) {
            const key = `${userId}_${row.id}_${row.media_type}`;
            window.IDBStore.put('watchlist', { ...row, _key: key }).catch(() => {});
        }

        OfflineSync.enqueue({ type: 'ADD', data: row });
        return [row];
    },

    async update(userId, id, mediaType, updates, fullFallbackItem = null) {
        const numId = Number(id);
        const localData = JSON.parse(localStorage.getItem(`loopa_wl_${userId}`) || '[]');
        const idx = localData.findIndex((i) => Number(i.id) === numId && i.media_type === mediaType);
        const cleanUpdates = pickMediaColumns({ ...updates, updated_at: new Date().toISOString() });
        const baseRow = idx >= 0
            ? localData[idx]
            : (fullFallbackItem ? this.buildRow(userId, fullFallbackItem, cleanUpdates.list_name || 'Watching') : null);
        const updatedRow = baseRow ? { ...baseRow, ...cleanUpdates } : null;

        if (updatedRow) {
            if (idx >= 0) localData[idx] = updatedRow;
            else localData.unshift(updatedRow);
            localStorage.setItem(`loopa_wl_${userId}`, JSON.stringify(localData));
            if (window.IDBStore) {
                const key = `${userId}_${numId}_${mediaType}`;
                window.IDBStore.put('watchlist', { ...updatedRow, _key: key }).catch(() => {});
            }
        }

        OfflineSync.enqueue({
            type: 'UPDATE',
            data: cleanUpdates,
            fullRow: updatedRow,
            keys: { id: numId, user_id: userId, media_type: mediaType },
        });
        return updatedRow;
    },

    async remove(userId, id, mediaType) {
        const numId = Number(id);
        const localData = JSON.parse(localStorage.getItem(`loopa_wl_${userId}`) || '[]');
        const filtered = localData.filter((i) => !(Number(i.id) === numId && i.media_type === mediaType));
        localStorage.setItem(`loopa_wl_${userId}`, JSON.stringify(filtered));

        if (window.IDBStore) {
            const key = `${userId}_${numId}_${mediaType}`;
            window.IDBStore.delete('watchlist', key).catch(() => {});
        }

        OfflineSync.enqueue({ type: 'REMOVE', keys: { id: numId, user_id: userId, media_type: mediaType } });
    },

    async find(userId, id, mediaType) {
        const numId = Number(id);
        if (window.IDBStore) {
            try {
                const key = `${userId}_${numId}_${mediaType}`;
                const row = await window.IDBStore.get('watchlist', key);
                if (row) return row;
            } catch {}
        }
        const localData = JSON.parse(localStorage.getItem(`loopa_wl_${userId}`) || '[]');
        return localData.find((i) => Number(i.id) === numId && i.media_type === mediaType) || null;
    },

    subscribeToChanges(userId, onInsert, onUpdate, onDelete) {
        if (this._subscription) {
            try { getDB().removeChannel(this._subscription); } catch {}
        }

        this._subscription = getDB()
            .channel('watchlist_changes')
            .on(
                'postgres_changes',
                { event: 'INSERT', schema: 'public', table: CONFIG.DB_TABLE, filter: `user_id=eq.${userId}` },
                (payload) => {
                    const row = payload.new;
                    if (row) {
                        const key = `${userId}_${row.id}_${row.media_type}`;
                        if (window.IDBStore) window.IDBStore.put('watchlist', { ...row, _key: key }).catch(() => {});
                        const localData = JSON.parse(localStorage.getItem(`loopa_wl_${userId}`) || '[]');
                        const idx = localData.findIndex((i) => i.id === row.id && i.media_type === row.media_type);
                        if (idx >= 0) localData[idx] = row;
                        else localData.unshift(row);
                        localStorage.setItem(`loopa_wl_${userId}`, JSON.stringify(localData));
                        if (onInsert) onInsert(row);
                    }
                }
            )
            .on(
                'postgres_changes',
                { event: 'UPDATE', schema: 'public', table: CONFIG.DB_TABLE, filter: `user_id=eq.${userId}` },
                (payload) => {
                    const row = payload.new;
                    if (row) {
                        const key = `${userId}_${row.id}_${row.media_type}`;
                        if (window.IDBStore) window.IDBStore.put('watchlist', { ...row, _key: key }).catch(() => {});
                        const localData = JSON.parse(localStorage.getItem(`loopa_wl_${userId}`) || '[]');
                        const idx = localData.findIndex((i) => i.id === row.id && i.media_type === row.media_type);
                        if (idx >= 0) localData[idx] = row;
                        else localData.unshift(row);
                        localStorage.setItem(`loopa_wl_${userId}`, JSON.stringify(localData));
                        if (onUpdate) onUpdate(row);
                    }
                }
            )
            .on(
                'postgres_changes',
                { event: 'DELETE', schema: 'public', table: CONFIG.DB_TABLE, filter: `user_id=eq.${userId}` },
                (payload) => {
                    const old = payload.old;
                    if (old) {
                        const key = `${userId}_${old.id}_${old.media_type}`;
                        if (window.IDBStore) window.IDBStore.delete('watchlist', key).catch(() => {});
                        const localData = JSON.parse(localStorage.getItem(`loopa_wl_${userId}`) || '[]');
                        const filtered = localData.filter((i) => !(i.id === old.id && i.media_type === old.media_type));
                        localStorage.setItem(`loopa_wl_${userId}`, JSON.stringify(filtered));
                        if (onDelete) onDelete(old);
                    }
                }
            )
            .subscribe();

        return this._subscription;
    },
};

// ── Watched Episodes ──────────────────────────────────────────────────────────

const SBWatchedEpisodes = {
    _subscription: null,

    async getAllForUser(userId, options = {}) {
        const { throwOnError = false } = options;
        if (typeof navigator === 'undefined' || navigator.onLine) {
            try {
                const { data, error } = await getDB()
                    .from('watched_episodes')
                    .select('*')
                    .eq('user_id', userId);
                if (error) throw error;
                if (Array.isArray(data)) {
                    localStorage.setItem(`loopa_episodes_${userId}`, JSON.stringify(data));
                    if (window.IDBStore) {
                        await window.IDBStore.clear('watched_episodes').catch(() => {});
                        const prepared = data.map((e) => ({
                            ...e,
                            _key: `${userId}_${e.media_id}_${e.media_type}_${e.season_number}_${e.episode_number}`,
                        }));
                        if (prepared.length > 0) {
                            window.IDBStore.putBulk('watched_episodes', prepared).catch(() => {});
                        }
                    }
                    return data;
                }
            } catch (e) {
                if (throwOnError) throw e;
                console.warn('[SBWatchedEpisodes] Remote fetch fallback:', e?.message || e);
            }
        } else if (throwOnError) {
            throw new Error('Offline');
        }
        try {
            return JSON.parse(localStorage.getItem(`loopa_episodes_${userId}`) || '[]');
        } catch {
            return [];
        }
    },

    async getForMedia(userId, mediaId, mediaType) {
        if (window.IDBStore) {
            try {
                const local = await window.IDBStore.getEpisodesForMedia(userId, mediaId, mediaType);
                if (local && local.length > 0) return local;
            } catch {}
        }
        const all = JSON.parse(localStorage.getItem(`loopa_episodes_${userId}`) || '[]');
        return all.filter((e) => Number(e.media_id) === Number(mediaId) && e.media_type === mediaType);
    },

    async add(userId, mediaId, mediaType, seasonNumber, episodeNumber) {
        const now = new Date().toISOString();
        const row = {
            user_id: userId,
            media_id: Number(mediaId),
            media_type: mediaType,
            season_number: Number(seasonNumber),
            episode_number: Number(episodeNumber),
            watched_at: now,
            updated_at: now,
        };
        const all = JSON.parse(localStorage.getItem(`loopa_episodes_${userId}`) || '[]');
        const exists = all.some((e) =>
            Number(e.media_id) === row.media_id &&
            e.media_type === row.media_type &&
            Number(e.season_number) === row.season_number &&
            Number(e.episode_number) === row.episode_number
        );
        if (!exists) {
            all.push(row);
            localStorage.setItem(`loopa_episodes_${userId}`, JSON.stringify(all));
        }
        if (window.IDBStore) {
            const key = `${userId}_${row.media_id}_${row.media_type}_${row.season_number}_${row.episode_number}`;
            window.IDBStore.put('watched_episodes', { ...row, _key: key }).catch(() => {});
        }
        OfflineSync.enqueue({ type: 'EPISODE_ADD', data: row });
        return row;
    },

    async addBulk(userId, rows) {
        if (!Array.isArray(rows) || rows.length === 0) return;
        const now = new Date().toISOString();
        const prepared = rows.map((r) => ({
            user_id: userId,
            media_id: Number(r.mediaId),
            media_type: r.mediaType,
            season_number: Number(r.seasonNumber),
            episode_number: Number(r.episodeNumber),
            watched_at: now,
            updated_at: now,
        }));
        const all = JSON.parse(localStorage.getItem(`loopa_episodes_${userId}`) || '[]');
        prepared.forEach((row) => {
            const exists = all.some((e) =>
                Number(e.media_id) === row.media_id &&
                e.media_type === row.media_type &&
                Number(e.season_number) === row.season_number &&
                Number(e.episode_number) === row.episode_number
            );
            if (!exists) all.push(row);
        });
        localStorage.setItem(`loopa_episodes_${userId}`, JSON.stringify(all));
        if (window.IDBStore) {
            window.IDBStore.putBulk(
                'watched_episodes',
                prepared.map((r) => ({
                    ...r,
                    _key: `${userId}_${r.media_id}_${r.media_type}_${r.season_number}_${r.episode_number}`,
                }))
            ).catch(() => {});
        }
        OfflineSync.enqueue({ type: 'EPISODE_ADD_BULK', data: prepared });
    },

    async remove(userId, mediaId, mediaType, seasonNumber, episodeNumber) {
        const keys = {
            user_id: userId,
            media_id: Number(mediaId),
            media_type: mediaType,
            season_number: Number(seasonNumber),
            episode_number: Number(episodeNumber),
        };
        const all = JSON.parse(localStorage.getItem(`loopa_episodes_${userId}`) || '[]');
        const filtered = all.filter((e) => !(
            Number(e.media_id) === keys.media_id &&
            e.media_type === keys.media_type &&
            Number(e.season_number) === keys.season_number &&
            Number(e.episode_number) === keys.episode_number
        ));
        localStorage.setItem(`loopa_episodes_${userId}`, JSON.stringify(filtered));
        if (window.IDBStore) {
            const key = `${userId}_${keys.media_id}_${keys.media_type}_${keys.season_number}_${keys.episode_number}`;
            window.IDBStore.delete('watched_episodes', key).catch(() => {});
        }
        OfflineSync.enqueue({ type: 'EPISODE_REMOVE', keys });
    },

    async removeAll(userId, mediaId, mediaType) {
        const all = JSON.parse(localStorage.getItem(`loopa_episodes_${userId}`) || '[]');
        const removed = all.filter((e) => Number(e.media_id) === Number(mediaId) && e.media_type === mediaType);
        const filtered = all.filter((e) => !(Number(e.media_id) === Number(mediaId) && e.media_type === mediaType));
        localStorage.setItem(`loopa_episodes_${userId}`, JSON.stringify(filtered));
        if (window.IDBStore) {
            removed.forEach((e) => {
                const key = `${userId}_${e.media_id}_${e.media_type}_${e.season_number}_${e.episode_number}`;
                window.IDBStore.delete('watched_episodes', key).catch(() => {});
            });
        }
        OfflineSync.enqueue({
            type: 'EPISODE_REMOVE_ALL',
            keys: { user_id: userId, media_id: Number(mediaId), media_type: mediaType },
        });
    },

    subscribeToEpisodeChanges(userId, onInsert, onUpdate, onDelete) {
        if (this._subscription) {
            try { getDB().removeChannel(this._subscription); } catch {}
        }

        const upsertLocal = (row) => {
            if (!row) return;
            const key = `${userId}_${row.media_id}_${row.media_type}_${row.season_number}_${row.episode_number}`;
            if (window.IDBStore) window.IDBStore.put('watched_episodes', { ...row, _key: key }).catch(() => {});
            const all = JSON.parse(localStorage.getItem(`loopa_episodes_${userId}`) || '[]');
            const idx = all.findIndex((e) =>
                Number(e.media_id) === Number(row.media_id) &&
                e.media_type === row.media_type &&
                Number(e.season_number) === Number(row.season_number) &&
                Number(e.episode_number) === Number(row.episode_number)
            );
            if (idx >= 0) all[idx] = row;
            else all.push(row);
            localStorage.setItem(`loopa_episodes_${userId}`, JSON.stringify(all));
        };

        this._subscription = getDB()
            .channel('watched_episodes_changes')
            .on(
                'postgres_changes',
                { event: 'INSERT', schema: 'public', table: 'watched_episodes', filter: `user_id=eq.${userId}` },
                (payload) => {
                    const row = payload.new;
                    if (row) {
                        upsertLocal(row);
                        if (onInsert) onInsert(row);
                    }
                }
            )
            .on(
                'postgres_changes',
                { event: 'UPDATE', schema: 'public', table: 'watched_episodes', filter: `user_id=eq.${userId}` },
                (payload) => {
                    const row = payload.new;
                    if (row) {
                        upsertLocal(row);
                        if (onUpdate) onUpdate(row);
                    }
                }
            )
            .on(
                'postgres_changes',
                { event: 'DELETE', schema: 'public', table: 'watched_episodes', filter: `user_id=eq.${userId}` },
                (payload) => {
                    const old = payload.old;
                    if (!old) return;
                    const all = JSON.parse(localStorage.getItem(`loopa_episodes_${userId}`) || '[]');
                    let resolvedOld = old;
                    if (old.media_id == null && old.id != null) {
                        const matched = all.find((e) => e.id != null && Number(e.id) === Number(old.id));
                        if (matched) resolvedOld = { ...matched, ...old };
                    }
                    const filtered = all.filter((e) => {
                        if (old.id != null && e.id != null && Number(e.id) === Number(old.id)) return false;
                        if (resolvedOld.media_id != null) {
                            return !(
                                Number(e.media_id) === Number(resolvedOld.media_id) &&
                                e.media_type === resolvedOld.media_type &&
                                Number(e.season_number) === Number(resolvedOld.season_number) &&
                                Number(e.episode_number) === Number(resolvedOld.episode_number)
                            );
                        }
                        return true;
                    });
                    localStorage.setItem(`loopa_episodes_${userId}`, JSON.stringify(filtered));
                    if (window.IDBStore && resolvedOld.media_id != null) {
                        const key = `${userId}_${resolvedOld.media_id}_${resolvedOld.media_type}_${resolvedOld.season_number}_${resolvedOld.episode_number}`;
                        window.IDBStore.delete('watched_episodes', key).catch(() => {});
                    }
                    if (onDelete) onDelete(resolvedOld);
                }
            )
            .subscribe();

        return this._subscription;
    },
};

// ── Custom Collections (public.collections) ───────────────────────────────────

const LEGACY_COLLECTION_EMOJI_MAP = {
    '🎬': 'clapper',
    '📺': 'tv',
    '⛩️': 'torii',
    '⛩': 'torii',
    '🚀': 'rocket',
    '🌙': 'moon',
    '🪐': 'planet',
    '🧠': 'brain',
    '🔥': 'flame',
    '💎': 'gem',
    '🎭': 'masks',
    '🏆': 'trophy',
    '👻': 'ghost',
};

const VALID_COLLECTION_ICONS = new Set([
    'clapper', 'tv', 'torii', 'rocket', 'moon', 'planet',
    'brain', 'flame', 'gem', 'masks', 'trophy', 'ghost',
]);

function normalizeCollectionIcon(raw) {
    if (typeof window !== 'undefined' && window.LoopaCollectionIcons?.normalizeCollectionIcon) {
        return window.LoopaCollectionIcons.normalizeCollectionIcon(raw);
    }
    const val = String(raw || '').trim();
    if (!val) return 'clapper';
    if (LEGACY_COLLECTION_EMOJI_MAP[val]) return LEGACY_COLLECTION_EMOJI_MAP[val];
    const lower = val.toLowerCase();
    return VALID_COLLECTION_ICONS.has(lower) ? lower : 'clapper';
}

const SBCollections = {
    _subscription: null,

    buildRow(userId, col) {
        const rawIds = Array.isArray(col.mediaIds)
            ? col.mediaIds
            : (Array.isArray(col.media_ids) ? col.media_ids : []);
        return pickCollectionColumns({
            id:           String(col.id),
            user_id:      userId,
            name:         String(col.name || 'Untitled Collection'),
            emoji:        normalizeCollectionIcon(col.emoji),
            accent_index: Number.isFinite(Number(col.accentIndex ?? col.accent_index))
                ? Number(col.accentIndex ?? col.accent_index)
                : 0,
            media_ids:    rawIds.map(String),
            updated_at:   col.updatedAtMillis
                ? new Date(col.updatedAtMillis).toISOString()
                : (col.updated_at || new Date().toISOString()),
        });
    },

    async getAll(userId, options = {}) {
        const { throwOnError = false } = options;
        if (typeof navigator === 'undefined' || navigator.onLine) {
            try {
                await OfflineSync.attemptSync();
                const { data, error } = await getDB()
                    .from('collections')
                    .select('*')
                    .eq('user_id', userId)
                    .order('updated_at', { ascending: false });
                if (error) throw error;
                if (Array.isArray(data)) {
                    localStorage.setItem(`loopa_collections_${userId}`, JSON.stringify(data));
                    return data;
                }
            } catch (e) {
                if (throwOnError) throw e;
                console.warn('[SBCollections] Network fetch failed, falling back to local storage:', e?.message || e);
            }
        } else if (throwOnError) {
            throw new Error('Offline');
        }
        try {
            return JSON.parse(localStorage.getItem(`loopa_collections_${userId}`) || '[]');
        } catch {
            return [];
        }
    },

    async upsert(userId, col) {
        const row = this.buildRow(userId, col);
        const localData = JSON.parse(localStorage.getItem(`loopa_collections_${userId}`) || '[]');
        const idx = localData.findIndex((c) => String(c.id) === row.id);
        if (idx >= 0) localData[idx] = row;
        else localData.unshift(row);
        localStorage.setItem(`loopa_collections_${userId}`, JSON.stringify(localData));

        OfflineSync.enqueue({ type: 'COLLECTION_UPSERT', data: row });
        return [row];
    },

    async remove(userId, colId) {
        const idStr = String(colId);
        const localData = JSON.parse(localStorage.getItem(`loopa_collections_${userId}`) || '[]');
        const filtered = localData.filter((c) => String(c.id) !== idStr);
        localStorage.setItem(`loopa_collections_${userId}`, JSON.stringify(filtered));

        OfflineSync.enqueue({ type: 'COLLECTION_DELETE', keys: { id: idStr, user_id: userId } });
    },

    subscribeToChanges(userId, onInsert, onUpdate, onDelete) {
        if (this._subscription) {
            try { getDB().removeChannel(this._subscription); } catch {}
        }

        const upsertLocal = (row) => {
            if (!row) return;
            const localData = JSON.parse(localStorage.getItem(`loopa_collections_${userId}`) || '[]');
            const idx = localData.findIndex((c) => String(c.id) === String(row.id));
            if (idx >= 0) localData[idx] = row;
            else localData.unshift(row);
            localStorage.setItem(`loopa_collections_${userId}`, JSON.stringify(localData));
        };

        this._subscription = getDB()
            .channel('collections_changes')
            .on(
                'postgres_changes',
                { event: 'INSERT', schema: 'public', table: 'collections', filter: `user_id=eq.${userId}` },
                (payload) => {
                    const row = payload.new;
                    if (row) {
                        upsertLocal(row);
                        if (onInsert) onInsert(row);
                    }
                }
            )
            .on(
                'postgres_changes',
                { event: 'UPDATE', schema: 'public', table: 'collections', filter: `user_id=eq.${userId}` },
                (payload) => {
                    const row = payload.new;
                    if (row) {
                        upsertLocal(row);
                        if (onUpdate) onUpdate(row);
                    }
                }
            )
            .on(
                'postgres_changes',
                { event: 'DELETE', schema: 'public', table: 'collections', filter: `user_id=eq.${userId}` },
                (payload) => {
                    const old = payload.old;
                    if (old && old.id != null) {
                        const localData = JSON.parse(localStorage.getItem(`loopa_collections_${userId}`) || '[]');
                        const filtered = localData.filter((c) => String(c.id) !== String(old.id));
                        localStorage.setItem(`loopa_collections_${userId}`, JSON.stringify(filtered));
                        if (onDelete) onDelete(old);
                    }
                }
            )
            .subscribe();

        return this._subscription;
    },
};

// Expose cleanly to window so ES modules (`backend-adapter.js`, `app.js`) access them reliably
if (typeof window !== 'undefined') {
    window.getDB = getDB;
    window.SBAuth = SBAuth;
    window.SBList = SBList;
    window.SBWatchedEpisodes = SBWatchedEpisodes;
    window.SBCollections = SBCollections;
    window.OfflineSync = OfflineSync;
}
