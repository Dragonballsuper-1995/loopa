import { t } from '../i18n.js?v=34';
import {
  COLLECTION_ICON_IDS,
  DEFAULT_COLLECTION_ICON,
  normalizeCollectionIcon,
  getCollectionIconLabel,
  renderCollectionIconSvg,
} from '../collection-icons.js?v=34';
import { esc, formatTitlesCount, cleanImageUrl, renderPosterMedia } from '../dom-utils.js?v=34';
import { renderCollectionDetail } from './collection.js?v=34';

export function renderHome(ctx) {
  const {
    state,
    COLLECTION_ACCENTS,
    getAllCollections,
    computeFormatStats,
  } = ctx;

  const allCollections = getAllCollections();
  if (state.activeCollectionId) {
    const activeCol = allCollections.find((c) => c.id === state.activeCollectionId);
    if (activeCol) return renderCollectionDetail(activeCol, ctx);
    state.activeCollectionId = null;
  }

  const { watchedMovies, watchedSeries, watchedAnimes, totalHours } = computeFormatStats();
  const moviesWatched = watchedMovies.length;
  const seriesWatched = watchedSeries.length;
  const animeWatched = watchedAnimes.length;

  const stats = [
    { val: String(moviesWatched).padStart(2, '0'), lbl: t('stat_movies_watched', 'Movies Watched') },
    { val: String(seriesWatched).padStart(2, '0'), lbl: t('stat_series_watched', 'Series Watched') },
    { val: String(animeWatched).padStart(2, '0'), lbl: t('stat_anime_watched', 'Anime Watched') },
    { val: `${totalHours}H`, lbl: t('stat_total_hours', 'Total Hours') },
  ];

  return `
    <div class="stage-container">
      <h1 class="sr-only">Loopa — Format Breakdown &amp; My Lists</h1>
      <!-- 1. Format Breakdown Metrics (Top of Home) -->
      <section aria-labelledby="formatBreakdownHeading">
        <div class="section-heading">
          <h2 id="formatBreakdownHeading">${t('home_format_breakdown', 'Format Breakdown')}</h2>
        </div>
        <div class="stats-2x2">
          ${stats.map((st, idx) => `
            <button type="button" class="morph-stat-tile ${state.activeStat === idx ? 'active' : ''}" data-action="stat-tile" data-idx="${idx}" aria-pressed="${state.activeStat === idx}">
              <div class="num tabular">${esc(st.val)}</div>
              <div class="lbl">${esc(st.lbl)}</div>
            </button>
          `).join('')}
        </div>
      </section>

      <!-- 2. Visual Collections + New Collection -->
      <section aria-labelledby="collectionsHeading">
        <div class="section-heading">
          <h2 id="collectionsHeading">${t('home_collections')}</h2>
          <button type="button" class="pill-toggle-btn primary" data-action="toggle-new-col">
            ${state.newColOpen ? '<span class="material-symbols-rounded" style="font-size:18px">close</span> Cancel' : esc(t('home_new_collection'))}
          </button>
        </div>

        ${state.newColOpen ? `
          <div class="new-collection-creator" id="newColCreator">
            <div class="detail-label">Create Custom Visual Collection</div>
            <div class="emoji-picker-row">
              ${COLLECTION_ICON_IDS.map((iconId) => `
                <button type="button" class="emoji-opt ${normalizeCollectionIcon(state.newColEmoji) === iconId ? 'active' : ''}" data-action="pick-col-emoji" data-val="${iconId}" aria-label="Select ${esc(getCollectionIconLabel(iconId))} icon" aria-pressed="${normalizeCollectionIcon(state.newColEmoji) === iconId}" title="${esc(getCollectionIconLabel(iconId))}">${renderCollectionIconSvg(iconId, { size: 22 })}</button>
              `).join('')}
            </div>
            <div style="display:flex; gap:10px; flex-wrap:wrap; align-items:center;">
              <label for="newColNameInput" class="sr-only">Collection name</label>
              <input id="newColNameInput" class="m3-input" style="flex:1; min-width:220px;" type="text" placeholder="Collection name (e.g. Cyberpunk Weekend, Studio Ghibli)" value="${esc(state.newColName)}" ${state.newColError ? 'aria-invalid="true" aria-describedby="newColErrorMsg"' : ''} />
              <div class="pill-strip">
                ${COLLECTION_ACCENTS.map((acc, idx) => `
                  <button type="button" class="icon-btn-48" style="background:${acc.bg}; border:${state.newColAccent === idx ? '3px solid var(--focus-ring)' : '1px solid var(--outline)'};" data-action="pick-col-accent" data-idx="${idx}" aria-label="Accent ${idx + 1}" aria-pressed="${state.newColAccent === idx}"></button>
                `).join('')}
              </div>
              <button type="button" class="pill-toggle-btn primary" data-action="create-col">Create Collection</button>
            </div>
            ${state.newColError ? `<p id="newColErrorMsg" class="inline-error" role="alert">${esc(state.newColError)}</p>` : ''}
          </div>
        ` : ''}

        ${allCollections.length === 0 ? `
          <div class="empty-state-box">
            <div style="display:grid; place-items:center; color:var(--on-surface-variant);">${renderCollectionIconSvg(DEFAULT_COLLECTION_ICON, { size: 34 })}</div>
            <h2 style="margin:0; font-family:var(--font-wide); font-size:18px;">No collections yet</h2>
            <p class="text-pretty" style="margin:0; color:var(--on-surface-variant); max-width:42ch;">Create a visual collection to organize your movies, series, and anime.</p>
            <button type="button" class="pill-toggle-btn primary" data-action="toggle-new-col" style="margin-top:6px;">
              ${esc(t('home_new_collection'))}
            </button>
          </div>
        ` : `
          <div class="collections-grid ${state.primaryAnimate ? 'stagger-in' : ''}">
            ${allCollections.map((col) => {
              const acc = COLLECTION_ACCENTS[col.accentIndex % COLLECTION_ACCENTS.length];
              const deckLayers = [2, 1, 0];
              return `
                <button type="button" class="collection-card" style="--col-accent:${acc.bg}; --col-on-accent:${acc.fg};" data-action="open-collection" data-col-id="${esc(col.id)}">
                  ${col.items.length === 0 ? `
                    <div class="collection-empty-collage">
                      <span class="material-symbols-rounded collection-empty-icon" aria-hidden="true">movie_filter</span>
                      <span class="collection-empty-cta">Add your first title</span>
                    </div>
                  ` : `
                    <div class="collection-stack" aria-hidden="true">
                      ${deckLayers.map((layerIdx) => {
                        const it = col.items[layerIdx] || null;
                        if (it) {
                          const hasPoster = Boolean(cleanImageUrl(it.poster));
                          return `
                            <div class="stack-card layer-${layerIdx} ${hasPoster ? 'has-poster' : 'poster-fallback-active'}">
                              ${renderPosterMedia(it.poster, it.title, { fallbackClass: 'compact', loadingAttr: 'lazy', alt: '' })}
                            </div>
                          `;
                        }
                        return `<div class="stack-card layer-${layerIdx} stack-empty-slot"></div>`;
                      }).join('')}
                    </div>
                  `}
                  <div class="collection-footer">
                    <div class="collection-title-row">
                      <span class="collection-emoji">${renderCollectionIconSvg(col.emoji, { size: 22 })}</span>
                      <div style="min-width:0;">
                        <div class="collection-name">${esc(col.name)}</div>
                        <div class="collection-count tabular">${formatTitlesCount(col.items.length)}</div>
                      </div>
                    </div>
                    <span class="material-symbols-rounded rtl-flip" style="color:var(--on-surface-variant);">chevron_right</span>
                  </div>
                </button>
              `;
            }).join('')}
          </div>
        `}
      </section>
    </div>
  `;
}
