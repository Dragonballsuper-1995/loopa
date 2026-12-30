import { t } from '../i18n.js?v=37';
import {
  esc,
  cleanImageUrl,
  renderPosterMedia,
  formatDiaryDisplayDate,
} from '../dom-utils.js?v=36';

function safeExternalUrl(raw) {
  const s = String(raw || '').trim();
  if (!s) return '';
  try {
    const u = new URL(s);
    if (u.protocol === 'https:' || u.protocol === 'http:') return u.toString();
  } catch {}
  return '';
}

function renderWhereToWatchSection(item, providersData, loading) {
  if (loading && !providersData) {
    return `
      <div class="detail-section-card watch-providers-card">
        <div class="detail-label">Where to Watch</div>
        <div style="font-size:12.5px; color:var(--on-surface-variant);">Checking streaming availability…</div>
      </div>
    `;
  }

  const data = providersData || null;
  if (!data) return '';

  const isFallback = Boolean(data.isFallback);
  const buckets = [
    { key: 'flatrate', label: 'Stream', items: Array.isArray(data.flatrate) ? data.flatrate : [] },
    { key: 'free', label: 'Free', items: Array.isArray(data.free) ? data.free : [] },
    { key: 'rent', label: 'Rent', items: Array.isArray(data.rent) ? data.rent : [] },
    { key: 'buy', label: 'Buy', items: Array.isArray(data.buy) ? data.buy : [] },
  ];

  const flatrate = buckets[0].items;
  const free = buckets[1].items;
  const rent = buckets[2].items;
  const buy = buckets[3].items;

  // Show flatrate first; fall back gracefully to free/rent/buy so the row stays compact
  const chosen = flatrate.length > 0
    ? [...flatrate.slice(0, 6), ...free.slice(0, 2)]
    : (free.length > 0 ? [...free.slice(0, 4), ...rent.slice(0, 2)] : [...rent.slice(0, 3), ...buy.slice(0, 3)]);

  const validChips = chosen
    .map((p) => ({ ...p, safeUrl: safeExternalUrl(p.webUrl) }))
    .filter((p) => Boolean(p.safeUrl));

  if (!validChips.length) return '';

  const regionLabel = data.region ? String(data.region).toUpperCase() : '';
  const tmdbLink = safeExternalUrl(data.link);

  return `
    <div class="detail-section-card watch-providers-card">
      <div style="display:flex; justify-content:space-between; align-items:center; gap:10px; flex-wrap:wrap;">
        <div style="display:flex; align-items:center; gap:8px;">
          <span class="detail-label">Where to Watch</span>
          ${regionLabel ? `<span class="watch-region-pill tabular">${esc(regionLabel)}</span>` : ''}
        </div>
        ${tmdbLink && !isFallback ? `
          <a class="watch-tmdb-link" href="${esc(tmdbLink)}" target="_blank" rel="noopener noreferrer">
            JustWatch / TMDB
            <span class="material-symbols-rounded" style="font-size:14px;" aria-hidden="true">open_in_new</span>
          </a>
        ` : ''}
      </div>
      <div class="watch-providers-row">
        ${validChips.map((p) => {
          const logoUrl = safeExternalUrl(p.logoUrl);
          const chipLabel = isFallback ? `Search on ${p.name}` : p.name;
          return `
            <a
              class="watch-provider-chip ${isFallback ? 'is-fallback' : ''}"
              href="${esc(p.safeUrl)}"
              target="_blank"
              rel="noopener noreferrer"
              data-action="open-watch-provider"
              data-provider-name="${esc(p.name)}"
              data-id="${esc(item.id)}"
            >
              ${logoUrl ? `<img class="watch-provider-logo" src="${esc(logoUrl)}" alt="" loading="lazy" decoding="async" />` : `<span class="material-symbols-rounded" style="font-size:16px;" aria-hidden="true">play_arrow</span>`}
              <span>${esc(chipLabel)}</span>
              <span class="material-symbols-rounded" style="font-size:14px; opacity:0.7;" aria-hidden="true">open_in_new</span>
            </a>
          `;
        }).join('')}
      </div>
      ${isFallback ? `<div style="font-size:11.5px; color:var(--on-surface-variant);">Quick regional search links — live availability updates when the provider route is reachable.</div>` : ''}
    </div>
  `;
}

export function renderDetailSheet(ctx) {
  const {
    state,
    getLastRatingPop,
    getSaveNoteMorphedId,
  } = ctx;

  const item = state.detailItem;
  if (!item) return '';

  const lastRatingPop = getLastRatingPop();
  const saveNoteMorphedId = getSaveNoteMorphedId();

  const inLib = item.watchStatus && item.watchStatus !== 'none';
  const isWatched = item.watchStatus === 'completed';
  const isEpisodic = item.mediaType !== 'movie';
  const seasonCount = isEpisodic ? Math.max(1, Number(item.totalSeasons) || item.seasons?.length || 1) : 0;
  const activeSeasonObj = (item.seasons || []).find((s) => s.seasonNumber === state.detailSeason);
  const seasonEps = activeSeasonObj?.episodes || [];
  const seasonWatchedCount = seasonEps.filter((e) => e.watched).length;
  const visibleEps = state.detailEpisodesExpanded ? seasonEps : seasonEps.slice(0, 5);
  const includedCollectionsCount = (state.customCollections || []).filter(
    (c) => Array.isArray(c.mediaIds) && c.mediaIds.includes(item.id)
  ).length;
  const sliderVal = Number(item.userRating || 5);
  const sliderPct = Math.round(((sliderVal - 1) / 9) * 100);

  const animClass = state.detailAnimateOpen ? 'animate-in' : '';
  const backdropUrl = cleanImageUrl(item.backdrop || item.poster);
  const typeLabel = item.mediaType === 'tv' ? 'SERIES' : String(item.mediaType || 'movie').toUpperCase();
  const genreChipColors = [
    { bg: 'var(--col-0-bg)', fg: 'var(--col-0-fg)' },
    { bg: 'var(--col-1-bg)', fg: 'var(--col-1-fg)' },
    { bg: 'var(--col-2-bg)', fg: 'var(--col-2-fg)' },
  ];
  const rawProviders = new Set(['tmdb', 'anilist', 'jikan', 'kitsu', 'mal']);
  const tags = Array.from(new Set([...(Array.isArray(item.genres) ? item.genres : []), ...(Array.isArray(item.vibeTags) ? item.vibeTags : [])].filter((tag) => {
    const clean = String(tag || '').trim();
    return clean && !rawProviders.has(clean.toLowerCase());
  }))).slice(0, 6);

  return `
    <div class="detail-scrim ${animClass}" data-action="close-detail" aria-hidden="true"></div>
    <aside class="detail-drawer ${animClass}" role="dialog" aria-modal="true" aria-labelledby="detailTitleHeading">
      <div class="detail-hero">
        ${backdropUrl ? `<img class="detail-backdrop ${state.duotone ? 'duotone' : ''}" src="${esc(backdropUrl)}" alt="" decoding="async" />` : ''}
        <div class="detail-hero-scrim" aria-hidden="true"></div>

        <div class="detail-hero-top">
          <div class="detail-hero-top-left">
            <button type="button" class="pill-toggle-btn" style="background:var(--inactive-pill-bg); color:var(--on-inactive-pill);" data-action="close-detail">
              <span class="material-symbols-rounded rtl-flip" style="font-size:18px">arrow_back</span>
              Close
            </button>
            <span class="detail-type-pill desktop-only-pill">${esc(typeLabel)} · ${esc(item.releaseYear || '—')}</span>
          </div>
          <div class="detail-hero-top-right">
            <button type="button" class="pill-toggle-btn" style="background:var(--surface-container-high); color:var(--on-surface);" data-action="detail-sync" aria-label="Sync metadata">
              <span class="material-symbols-rounded" style="font-size:18px;">sync</span>
              Sync
            </button>
            ${inLib ? `
              <button type="button" class="icon-btn-48" style="background:var(--error-container); color:var(--on-error-container);" data-action="remove-lib" data-id="${esc(item.id)}" aria-label="Remove from Library" title="Remove from Library">
                <span class="material-symbols-rounded" style="font-size:20px;">delete_outline</span>
              </button>
            ` : ''}
          </div>
        </div>

        <div class="detail-hero-main">
          <div class="detail-title-block">
            <span class="detail-type-pill mobile-only-pill">${esc(typeLabel)} · ${esc(item.releaseYear || '—')}</span>
            <h2 id="detailTitleHeading">${esc(item.title)}</h2>
            <div class="detail-meta-row">
              <div class="detail-mono-grid">
                ${(() => {
                  const cleanCreator = String(item.creator || '').trim();
                  const isRawProvider = ['tmdb', 'anilist', 'jikan', 'kitsu', 'mal'].includes(cleanCreator.toLowerCase());
                  const displayCreator = (!cleanCreator || isRawProvider) ? 'Unknown' : cleanCreator;
                  return `<div class="detail-mono-cell">
                    <span class="detail-mono-label">${item.mediaType === 'anime' ? 'Studio' : 'Creator'}</span>
                    <span class="detail-mono-value">${esc(displayCreator)}</span>
                  </div>`;
                })()}
                <div class="detail-mono-cell">
                  <span class="detail-mono-label">Release</span>
                  <span class="detail-mono-value">${esc(item.releaseYear || '—')}${item.mediaType === 'movie' && item.runtimeMinutes ? ` · ${item.runtimeMinutes}m` : (isEpisodic && seasonCount ? ` · ${seasonCount}S` : '')}</span>
                </div>
                <div class="detail-mono-cell">
                  <span class="detail-mono-label">Format</span>
                  <span class="detail-mono-value">${esc(typeLabel)}${item.communityScore ? ` · ★ ${Number(item.communityScore).toFixed(1)}` : ''}</span>
                </div>
              </div>
              <button type="button" class="pill-toggle-btn primary" style="min-height:44px; padding:0 14px; font-size:var(--type-body-small);" data-action="open-detail-collection-picker" data-id="${esc(item.id)}">
                <span class="material-symbols-rounded" style="font-size:18px;">${includedCollectionsCount > 0 ? 'bookmark_added' : 'playlist_add'}</span>
                ${includedCollectionsCount > 0 ? `In ${includedCollectionsCount} ${includedCollectionsCount === 1 ? 'List' : 'Lists'}` : 'Add to Collection'}
              </button>
            </div>
          </div>
        </div>
      </div>

      <div class="detail-body">
        ${state.detailHydrating ? `<div class="detail-label">Hydrating live metadata via TMDB / AniList…</div>` : ''}

        <!-- 1. Watched (Yes / No) Card -->
        <div class="detail-section-card">
          <div style="display:flex; justify-content:space-between; align-items:center; gap:12px; flex-wrap:wrap;">
            <div>
              <span class="detail-label">Watched</span>
              <div style="font-size:13px; color:var(--on-surface-variant); margin-top:2px;">
                ${isWatched ? 'Marked as Watched' : 'Not marked as watched'}
              </div>
            </div>
            <div class="pill-in-pill" role="group" aria-label="Watched">
              <button type="button" class="${isWatched ? 'active' : ''}" data-action="set-watched" data-id="${esc(item.id)}" data-val="yes" aria-pressed="${isWatched}">Yes</button>
              <button type="button" class="${!isWatched ? 'active' : ''}" data-action="set-watched" data-id="${esc(item.id)}" data-val="no" aria-pressed="${!isWatched}">No</button>
            </div>
          </div>
        </div>

        <!-- 2. Your Rating (1–10) Slider -->
        <div class="detail-section-card">
          <div style="display:flex; justify-content:space-between; align-items:center; gap:10px;">
            <span class="detail-label">Your Rating (1–10)</span>
            <div style="display:flex; align-items:center; gap:8px;">
              <span id="detailRatingValueLabel" class="tabular ${(lastRatingPop && lastRatingPop.id === item.id && (Date.now() - lastRatingPop.ts < 600)) ? 'rating-pop' : ''}" style="font-family:var(--font-mono); font-weight:700; font-size:13px; color:var(--accent-ink);">
                ${item.userRating ? `★ ${item.userRating} / 10` : 'Unrated'}
              </span>
              ${item.userRating ? `
                <button type="button" class="pill-toggle-btn" style="min-height:44px; padding:0 14px; font-size:12px; background:var(--surface-container-high); color:var(--on-surface);" data-action="clear-rating" data-id="${esc(item.id)}">Clear</button>
              ` : ''}
            </div>
          </div>
          <div class="rating-slider-wrap">
            <input
              id="detailRatingSlider"
              class="m3-rating-slider"
              type="range"
              min="1"
              max="10"
              step="1"
              value="${sliderVal}"
              style="--slider-pct:${item.userRating ? sliderPct : 0}%;"
              aria-label="Rate 1 to 10"
            />
            <div class="rating-slider-ticks tabular" aria-hidden="true">
              ${Array.from({ length: 10 }, (_, idx) => `<span>${idx + 1}</span>`).join('')}
            </div>
          </div>
        </div>

        <!-- 3. Where to Watch (TMDB Providers + Return-to-Track) -->
        ${renderWhereToWatchSection(item, state.detailProviders, state.detailProvidersLoading)}

        <!-- 4. SYNOPSIS Card (Instrument Serif) + Colorful Tonal Genre/Source Chips -->
        <div class="detail-synopsis-card">
          <div class="detail-label">${t('detail_synopsis').toUpperCase()}</div>
          <p class="detail-synopsis-text text-pretty">${esc(item.synopsis || 'No synopsis available.')}</p>
          ${tags.length ? `
            <div class="pill-strip">
              ${tags.map((g, idx) => {
                const c = genreChipColors[idx % genreChipColors.length];
                return `<span class="detail-genre-chip" style="background:${c.bg}; color:${c.fg};">${esc(g)}</span>`;
              }).join('')}
            </div>
          ` : ''}
        </div>

        <!-- 4. Watch Diary & Personal Notes (Matching Android) -->
        <div class="detail-section-card">
          <div style="font-weight:600; font-size:16px;">Watch Diary</div>
          <div style="display:flex; justify-content:space-between; align-items:center; gap:10px; flex-wrap:wrap;">
            <div style="display:flex; align-items:center; gap:8px; min-width:0;">
              <span class="material-symbols-rounded" style="font-size:20px; color:var(--accent-ink);">calendar_month</span>
              <span style="font-size:13.5px; color:var(--on-surface-variant);">${item.diaryDate ? esc(formatDiaryDisplayDate(item.diaryDate)) : 'No watched date logged'}</span>
            </div>
            <div style="display:flex; align-items:center; gap:8px;">
              ${item.diaryDate ? `
                <button type="button" class="pill-toggle-btn" style="min-height:44px; padding:0 12px; font-size:12px; background:transparent; color:var(--on-surface-variant);" data-action="clear-diary-date" data-id="${esc(item.id)}">Clear</button>
              ` : ''}
              <label class="diary-date-pill">
                <span>Set Date</span>
                <input id="detailDiaryDate" type="date" value="${esc(item.diaryDate || '')}" aria-label="Set watched date" />
              </label>
            </div>
          </div>

          <label for="detailNotesInput" style="font-weight:600; font-size:16px; margin-top:4px;">Personal Notes</label>
          <textarea id="detailNotesInput" class="m3-input" rows="3" style="min-height:86px; resize:vertical;" placeholder="Jot down favorite scenes, timestamps, or thoughts...">${esc(item.personalNotes || '')}</textarea>
          <div style="display:flex; justify-content:flex-end; align-items:center; gap:10px;">
            <button type="button" class="pill-toggle-btn primary" data-action="save-notes-diary" data-id="${esc(item.id)}">
              ${saveNoteMorphedId === item.id ? '✓ Saved' : 'Save Note'}
            </button>
          </div>
        </div>

        <!-- 5. Episodes (if episodic, initially 5 with expandable Show all) -->
        ${isEpisodic ? `
          <div class="detail-section-card">
            <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px;">
              <div>
                <div class="detail-label">${t('detail_episodes')}</div>
                ${state.detailSeasonLoading ? '' : `
                  <div class="tabular" style="font-family:var(--font-mono); font-size:12px; font-weight:700; margin-top:2px;">
                    Season ${state.detailSeason}: ${seasonWatchedCount} / ${seasonEps.length} watched
                  </div>
                `}
              </div>
              <button type="button" class="pill-toggle-btn primary" data-action="mark-season-watched" data-id="${esc(item.id)}" data-season="${state.detailSeason}" ${seasonEps.length === 0 ? 'disabled' : ''}>
                <span class="material-symbols-rounded" style="font-size:18px;">done_all</span>
                ${t('detail_mark_season')}
              </button>
            </div>

            <div class="pill-strip" role="tablist" aria-label="Seasons">
              ${Array.from({ length: seasonCount }, (_, i) => i + 1).map((sNum) => `
                <button type="button" role="tab" aria-selected="${state.detailSeason === sNum}" class="filter-chip ${state.detailSeason === sNum ? 'active' : ''}" data-action="select-season" data-season="${sNum}">
                  Season ${sNum}
                </button>
              `).join('')}
            </div>

            ${state.detailSeasonLoading ? `
              <div style="padding:16px 0; font-family:var(--font-mono); font-size:12px; color:var(--on-surface-variant);">Loading Season ${state.detailSeason} episodes…</div>
            ` : seasonEps.length === 0 ? `
              <div style="padding:12px 0; font-size:13px; color:var(--on-surface-variant);">No episode data available for this season yet.</div>
            ` : `
              <div class="segmented-list">
                ${visibleEps.map((ep) => `
                  <button type="button" class="seg-row ep-row-btn" data-action="toggle-ep" data-id="${esc(item.id)}" data-season="${state.detailSeason}" data-ep="${ep.number}" aria-pressed="${Boolean(ep.watched)}" aria-label="Episode ${ep.number}: ${esc(ep.title)}${ep.watched ? ', watched' : ', not watched'}">
                    <span class="ep-check-btn ${ep.watched ? 'watched' : ''}" aria-hidden="true">
                      ${ep.watched ? '✓' : `E${String(ep.number).padStart(2, '0')}`}
                    </span>
                    <div style="flex:1; min-width:0;">
                      <div style="font-weight:700; font-size:14px;">${esc(ep.title)}</div>
                      <div class="text-pretty" style="font-size:12px; color:var(--on-surface-variant); display:-webkit-box; -webkit-line-clamp:2; -webkit-box-orient:vertical; overflow:hidden;">${esc(ep.synopsis || '')}</div>
                    </div>
                    <span class="tabular" style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">${ep.runtime || 24}m</span>
                  </button>
                `).join('')}
              </div>
              ${seasonEps.length > 5 ? `
                <button type="button" class="pill-toggle-btn" style="align-self:center; margin-top:4px; background:var(--surface-container-high); color:var(--on-surface);" data-action="toggle-episodes-expand">
                  <span class="material-symbols-rounded" style="font-size:18px;">${state.detailEpisodesExpanded ? 'expand_less' : 'expand_more'}</span>
                  ${state.detailEpisodesExpanded ? 'Show less' : `Show all ${seasonEps.length} episodes`}
                </button>
              ` : ''}
            `}
          </div>
        ` : ''}

        <!-- 6. Cast Strip (at the bottom) -->
        ${state.detailCast.length > 0 ? `
          <div class="detail-section-card">
            <div class="detail-label">Cast</div>
            <div class="cast-rail no-scrollbar" style="padding-block:4px;">
              ${state.detailCast.map((c) => {
                const initials = String(c.name || '?').trim().split(/\s+/).slice(0, 2).map((p) => p[0] || '').join('').toUpperCase() || '?';
                return `
                <div style="flex:0 0 84px; text-align:center;">
                  <div class="cast-avatar-box">
                    <span class="cast-avatar-initial" aria-hidden="true">${esc(initials)}</span>
                    ${renderPosterMedia(c.profileUrl, c.name, { fallbackClass: 'micro', loadingAttr: 'lazy', imgStyle: 'width:100%; height:100%; object-fit:cover;', alt: '' })}
                  </div>
                  <div style="font-size:11.5px; font-weight:700; margin-top:6px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${esc(c.name)}</div>
                  <div style="font-size:10px; color:var(--on-surface-variant); white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${esc(c.character || '')}</div>
                </div>
              `;
              }).join('')}
            </div>
          </div>
        ` : ''}
      </div>
    </aside>
  `;
}
