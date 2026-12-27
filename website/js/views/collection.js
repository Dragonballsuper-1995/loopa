import { t } from '../i18n.js?v=34';
import { renderCollectionIconSvg } from '../collection-icons.js?v=34';
import { esc, formatTitlesCount, cleanImageUrl, renderPosterMedia } from '../dom-utils.js?v=34';

export function renderCollectionDetail(collection, ctx) {
  const {
    state,
    DEFAULT_COLLECTION_IDS,
    getLastEpAnim,
    currentSeasonProgress,
    renderMediaGridCard,
    renderM3Dropdown,
  } = ctx;

  const isDefaultCol = DEFAULT_COLLECTION_IDS.has(collection.id);
  const lastEpAnim = getLastEpAnim();
  let items = [...collection.items];

  if (!isDefaultCol && state.collectionFormatFilter !== 'all') {
    items = items.filter((i) => i.mediaType === state.collectionFormatFilter);
  }
  if (state.collectionWatchedFilter === 'watched') {
    items = items.filter((i) => i.watchStatus === 'completed');
  }

  items.sort((a, b) => {
    if (state.collectionSort === 'score') return (b.communityScore || 0) - (a.communityScore || 0);
    if (state.collectionSort === 'rating') return (b.userRating || 0) - (a.userRating || 0);
    if (state.collectionSort === 'year') return (b.releaseYear || 0) - (a.releaseYear || 0);
    if (state.collectionSort === 'title') return String(a.title).localeCompare(String(b.title));
    return (b.updatedAt || 0) - (a.updatedAt || 0);
  });

  const colMorphClass = state.collectionAnimateOpen ? 'morph-emerge' : '';
  const colMorphStyle = state.collectionAnimateOpen
    ? `style="--morph-x:${state.morphOrigin.x}; --morph-y:${state.morphOrigin.y};"`
    : '';

  const sortOptions = [
    { value: 'recent', label: 'Sort: Recently Updated' },
    { value: 'score', label: 'Sort: Highest Score' },
    { value: 'rating', label: 'Sort: My Rating' },
    { value: 'year', label: 'Sort: Release Year' },
    { value: 'title', label: 'Sort: Title A–Z' },
  ];

  return `
    <div id="collectionDetailStage" class="stage-container ${colMorphClass}" ${colMorphStyle}>
      <section class="top-header-band">
        <div class="top-header-row">
          <button type="button" class="pill-toggle-btn" data-action="close-collection">
            <span class="material-symbols-rounded rtl-flip" style="font-size:18px">arrow_back</span>
            Back
          </button>
          <div class="header-actions">
            <button type="button" class="pill-toggle-btn primary" data-action="open-quick-add">
              <span class="material-symbols-rounded" style="font-size:18px">add</span>
              Quick Log
            </button>
            <div class="pill-in-pill">
              <button type="button" class="${state.collectionViewMode === 'grid' ? 'active' : ''}" data-action="col-view-mode" data-val="grid">Grid</button>
              <button type="button" class="${state.collectionViewMode === 'list' ? 'active' : ''}" data-action="col-view-mode" data-val="list">List</button>
            </div>
            ${!isDefaultCol ? `
              <button type="button" class="pill-toggle-btn" data-action="request-delete-col" data-col-id="${esc(collection.id)}" aria-label="Delete collection">
                <span class="material-symbols-rounded" style="font-size:18px">delete</span>
                Delete
              </button>
            ` : ''}
          </div>
        </div>
        <div style="display:flex; align-items:center; gap:14px;">
          <span class="collection-emoji" style="width:54px; height:54px; background:var(--inactive-pill-bg);">${renderCollectionIconSvg(collection.emoji, { size: 28 })}</span>
          <div>
            <h1 style="margin:0; font-family:var(--font-wide); font-weight:700; font-size:clamp(1.5rem, 3.5vw, 2.2rem);">My Lists · ${esc(collection.name)}</h1>
            <div class="tabular" style="font-family:var(--font-mono); font-size:12px; font-weight:700; opacity:0.85;">${formatTitlesCount(items.length)}</div>
          </div>
        </div>
      </section>

      <section style="display:flex; flex-wrap:wrap; justify-content:space-between; gap:12px; align-items:center;">
        <div class="pill-strip">
          ${!isDefaultCol ? `
            ${['all', 'movie', 'tv', 'anime'].map((fmt) => `
              <button type="button" class="filter-chip ${state.collectionFormatFilter === fmt ? 'active' : ''}" data-action="col-format" data-val="${fmt}" aria-pressed="${state.collectionFormatFilter === fmt}">
                ${t('media_' + fmt)}
              </button>
            `).join('')}
            <span class="pill-divider" aria-hidden="true"></span>
          ` : ''}
          <button type="button" class="filter-chip ${state.collectionWatchedFilter === 'all' ? 'active' : ''}" data-action="col-watched-filter" data-val="all" aria-pressed="${state.collectionWatchedFilter === 'all'}">
            All Status
          </button>
          <button type="button" class="filter-chip ${state.collectionWatchedFilter === 'watched' ? 'active' : ''}" data-action="col-watched-filter" data-val="watched" aria-pressed="${state.collectionWatchedFilter === 'watched'}">
            Watched
          </button>
        </div>
        <div style="display:flex; gap:10px; flex-wrap:wrap;">
          ${renderM3Dropdown({ id: 'colSort', value: state.collectionSort, options: sortOptions, ariaLabel: 'Sort collection' })}
        </div>
      </section>

      ${items.length === 0 ? `
        <div class="empty-state-box">
          <div style="display:grid; place-items:center; color:var(--on-surface-variant);">${renderCollectionIconSvg(collection.emoji, { size: 36 })}</div>
          <h2 style="margin:0; font-family:var(--font-wide); font-size:18px;">No matching titles in ${esc(collection.name)}</h2>
          <p class="text-pretty" style="margin:0; color:var(--on-surface-variant); max-width:42ch;">Search TMDB, Jikan, or Gemini AI—or tap + to quick-add movies, series, and anime to this collection.</p>
          <div style="display:flex; gap:10px; flex-wrap:wrap; justify-content:center; margin-top:6px;">
            <button type="button" class="pill-toggle-btn primary" data-nav="search">
              <span class="material-symbols-rounded" style="font-size:18px">search</span>
              Browse Search &amp; AI
            </button>
            <button type="button" class="pill-toggle-btn" data-action="open-quick-add">
              <span class="material-symbols-rounded" style="font-size:18px">add_circle</span>
              Quick Log
            </button>
          </div>
        </div>
      ` : state.collectionViewMode === 'grid' ? `
        <div class="poster-grid">
          ${items.map((item) => renderMediaGridCard(item, {
            showQuickProgress: true,
            collectionId: collection.id,
            isCustomCollection: collection.isCustom,
          })).join('')}
        </div>
      ` : `
        <div class="segmented-list">
          ${items.map((item) => {
            const prog = currentSeasonProgress(item);
            const isWatched = item.watchStatus === 'completed';
            return `
              <article class="seg-row" data-open-item="${esc(item.id)}">
                <button type="button" class="row-open-btn" data-open-trigger aria-label="Open details for ${esc(item.title)}">
                  <div class="list-poster-2x3 ${cleanImageUrl(item.poster) ? '' : 'poster-fallback-active'}">
                    ${renderPosterMedia(item.poster, item.title, { fallbackClass: 'micro', alt: '' })}
                  </div>
                  <div style="flex:1; min-width:0;">
                    <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                      <span style="font-weight:600; font-size:15px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${esc(item.title)}</span>
                      ${isWatched ? '<span class="watched-pill">Watched</span>' : ''}
                    </div>
                    <div class="tabular" style="font-family:var(--font-mono); font-size:11.5px; color:var(--on-surface-variant);">
                      ${esc(item.mediaType.toUpperCase())} · ${esc(item.releaseYear)}${item.communityScore ? ` · ★ ${Number(item.communityScore).toFixed(1)}` : ''}
                      ${item.mediaType !== 'movie' && prog.total > 0 ? ` · S${String(prog.seasonNumber).padStart(2, '0')} <span class="digit-roll ${(lastEpAnim && lastEpAnim.id === item.id && (Date.now() - lastEpAnim.ts < 800)) ? 'rolling' : ''}">E${String(prog.watched).padStart(2, '0')}/${String(prog.total).padStart(2, '0')}</span>` : ''}
                    </div>
                  </div>
                </button>
                <div style="display:flex; gap:6px; align-items:center;">
                  <button type="button" class="icon-btn-48" style="background:var(--surface-container-high);" data-action="open-bento-menu" aria-label="Quick actions for ${esc(item.title)}" title="Quick actions">
                    <span class="material-symbols-rounded" style="font-size:18px">more_horiz</span>
                  </button>
                  ${item.mediaType !== 'movie' && !isWatched ? `
                    <button type="button" class="pill-toggle-btn primary" data-action="inc-ep" data-id="${esc(item.id)}">
                      +1 Ep
                    </button>
                  ` : ''}
                  <button type="button" class="pill-toggle-btn ${isWatched ? '' : 'primary'}" data-action="toggle-watched" data-id="${esc(item.id)}">
                    ${isWatched ? 'Watched' : 'Mark Watched'}
                  </button>
                  ${collection.isCustom ? `
                    <button type="button" class="icon-btn-48" style="background:var(--surface-container-high);" data-action="toggle-col-item" data-col-id="${esc(collection.id)}" data-id="${esc(item.id)}" aria-label="Remove from collection" title="Remove from collection">
                      <span class="material-symbols-rounded" style="font-size:18px">bookmark_remove</span>
                    </button>
                  ` : ''}
                </div>
              </article>
            `;
          }).join('')}
        </div>
      `}
    </div>
  `;
}
