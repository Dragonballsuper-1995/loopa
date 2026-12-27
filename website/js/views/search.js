import { t } from '../i18n.js?v=34';
import { esc } from '../dom-utils.js?v=34';

export function renderSearchResultsBody(ctx) {
  const { state, renderMediaGridCard } = ctx;
  const q = state.searchQuery.trim();
  const isAi = state.searchMode === 'ai';
  const hasExecutedCurrentQuery = q && (
    state.searchLoading ||
    Boolean(state.searchError) ||
    state.searchExecutedQuery === q ||
    state.searchResults.length > 0
  );

  if (q && hasExecutedCurrentQuery) {
    if (state.searchLoading) {
      return `
        <div class="poster-grid" aria-busy="true" aria-label="Loading search results">
          ${Array.from({ length: 8 }, () => '<div class="skeleton-poster"></div>').join('')}
        </div>
      `;
    }

    if (state.searchError) {
      return `
        <div class="empty-state-box">
          <span class="material-symbols-rounded" style="font-size:34px;">wifi_off</span>
          <h2 style="margin:0; font-family:var(--font-wide);">Search Error</h2>
          <p class="inline-error" role="alert">${esc(state.searchError)}</p>
          <button type="button" class="pill-toggle-btn primary" data-action="run-search">Retry Search</button>
        </div>
      `;
    }

    const filtered = state.searchFilter === 'all'
      ? state.searchResults
      : state.searchResults.filter((i) => i.mediaType === state.searchFilter);

    if (filtered.length === 0) {
      const displayQuery = q.length > 60 ? `${q.slice(0, 60)}…` : q;
      return `
        <div class="empty-state-box">
          <span class="material-symbols-rounded" style="font-size:36px;">search_off</span>
          <h2 style="margin:0; font-family:var(--font-wide);">No matches for "${esc(displayQuery)}"</h2>
          <p class="text-pretty" style="margin:0; color:var(--on-surface-variant); max-width:46ch;">
            ${isAi
              ? 'Try broader vibe keywords or switch the format filter to All.'
              : 'Try another title or switch to Gemini AI Vibe search for natural-language discovery.'}
          </p>
          <div style="display:flex; gap:10px; flex-wrap:wrap; justify-content:center; margin-top:6px;">
            ${!isAi ? `<button type="button" class="pill-toggle-btn primary" data-action="switch-to-ai-search">Try Gemini AI Vibe</button>` : ''}
            <button type="button" class="pill-toggle-btn" data-action="clear-search">Clear Search</button>
          </div>
        </div>
      `;
    }

    const matchWord = filtered.length === 1 ? 'match' : 'matches';
    return `
      <div>
        <div class="section-heading">
          <h2>${isAi ? 'Gemini AI Vibe Matches' : 'Live Search Results'}</h2>
          <span class="tabular" style="font-family:var(--font-mono); font-size:12px; font-weight:700; color:var(--on-surface-variant);">${filtered.length} ${matchWord} · ${isAi ? 'Vibe' : 'Exact'}</span>
        </div>
        <div class="poster-grid">
          ${filtered.map((item) => renderMediaGridCard(item, { showAiReason: false })).join('')}
        </div>
      </div>
    `;
  }

  // Empty Query (or pending Vibe prompt draft): Personalized For You + Trending
  const filteredRecs = state.searchFilter === 'all'
    ? state.personalizedRecs
    : state.personalizedRecs.filter((i) => i.mediaType === state.searchFilter);

  const filteredTrending = state.searchFilter === 'all'
    ? state.trendingFeed
    : state.trendingFeed.filter((i) => i.mediaType === state.searchFilter);

  return `
    <div style="display:flex; flex-direction:column; gap:26px;">
      <!-- Personalized For You (Live POST CONFIG.RECOMMENDATIONS_URL) -->
      <section aria-labelledby="personalizedHeading">
        <div class="section-heading">
          <div>
            <h2 id="personalizedHeading">${t('search_for_you')}</h2>
            <p style="margin:3px 0 0; font-family:var(--font-mono); font-size:12px; color:var(--on-surface-variant);">Tailored to your watch history and ratings</p>
          </div>
          <button type="button" class="pill-toggle-btn" data-action="refresh-recs">
            <span class="material-symbols-rounded" style="font-size:18px;">refresh</span>
            Refresh Picks
          </button>
        </div>

        ${state.personalizedLoading ? `
          <div class="poster-grid" aria-busy="true">
            ${Array.from({ length: 4 }, () => '<div class="skeleton-poster"></div>').join('')}
          </div>
        ` : state.personalizedError ? `
          <div class="empty-state-box">
            <p class="inline-error" role="alert">${esc(state.personalizedError)}</p>
            <button type="button" class="pill-toggle-btn primary" data-action="refresh-recs">Retry AI Recommendations</button>
          </div>
        ` : filteredRecs.length === 0 ? `
          <div class="empty-state-box">
            <p style="margin:0; color:var(--on-surface-variant);">No personalized picks match the current format filter.</p>
            <button type="button" class="pill-toggle-btn primary" data-action="refresh-recs">Generate Picks</button>
          </div>
        ` : `
          <div class="poster-grid">
            ${filteredRecs.map((item) => renderMediaGridCard(item, { showAiReason: false, showLikeDislike: true })).join('')}
          </div>
        `}
      </section>

      <!-- Trending Now -->
      ${filteredTrending.length > 0 ? `
        <section aria-labelledby="trendingHeading">
          <div class="section-heading">
            <h2 id="trendingHeading">${t('search_trending')}</h2>
          </div>
          <div class="poster-grid">
            ${filteredTrending.map((item) => renderMediaGridCard(item, { showAiReason: false })).join('')}
          </div>
        </section>
      ` : ''}
    </div>
  `;
}

export function renderSearch(ctx) {
  const { state, adapter } = ctx;
  const isAi = state.searchMode === 'ai';
  const hasQuery = Boolean(state.searchQuery.trim());

  return `
    <div class="stage-container">
      <section class="page-header-open">
        <div class="top-header-row">
          <div>
            <h1 class="brand-title">${t('search_title')}</h1>
          </div>
        </div>

        <!-- Android-Matching M3 Tonal Search Capsule -->
        <div class="vivid-search-capsule ${isAi ? 'vibe-active' : ''}">
          <button
            type="button"
            class="icon-btn-48"
            data-action="toggle-search-mode"
            aria-pressed="${isAi}"
            aria-label="${isAi ? 'Vibe AI search mode (click for Fast search)' : 'Fast search mode (click for Vibe AI search)'}"
            title="${isAi ? 'Vibe AI Mode — click to switch to Fast' : 'Fast Mode — click to switch to Gemini AI Vibe'}"
          >
            <span class="material-symbols-rounded" style="font-size:22px;">${isAi ? 'auto_awesome' : 'search'}</span>
          </button>
          <div class="white-inner-input">
            <input id="searchInput" type="text" value="${esc(state.searchQuery)}" placeholder="${isAi ? 'Describe a mood, vibe, or era...' : 'Search title, genre, or vibe...'}" aria-label="Search movies, series, and anime" />
            <button id="searchClearBtn" type="button" class="icon-btn-48" style="color:var(--on-surface); display:${state.searchQuery ? 'inline-flex' : 'none'};" data-action="clear-search" aria-label="Clear search">
              <span class="material-symbols-rounded" style="font-size:20px">close</span>
            </button>
          </div>
          ${isAi ? `
            <button type="button" class="icon-btn-48" data-action="run-search" aria-label="Submit AI vibe search">
              <span class="material-symbols-rounded rtl-flip" style="font-size:22px;">send</span>
            </button>
          ` : ''}
        </div>
      </section>

      <div class="pill-strip search-filter-strip">
        ${['all', 'movie', 'tv', 'anime'].map((fmt) => `
          <button type="button" class="filter-chip ${state.searchFilter === fmt ? 'active' : ''}" data-action="search-filter" data-val="${fmt}" aria-pressed="${state.searchFilter === fmt}">
            ${esc(t('media_' + fmt).toUpperCase())}
          </button>
        `).join('')}
      </div>

      <!-- Clickable Vibe Prompt Chips (Hidden whenever searchQuery is non-empty) -->
      <div id="vibePromptsContainer" style="display:${hasQuery ? 'none' : 'flex'}; flex-direction:column; gap:10px;">
        <div style="font-family:var(--font-body); font-size:15.5px; font-weight:600; color:var(--on-surface);">Try a Mood Prompt</div>
        <div id="vibePromptsStrip" class="pill-strip" aria-label="Suggested Gemini vibe prompts">
          ${adapter.suggestedVibePrompts.map((p) => `
            <button type="button" class="vibe-chip" data-action="vibe-chip" data-val="${esc(p)}">
              <span class="material-symbols-rounded" style="font-size:18px;">auto_awesome</span>
              <span>${esc(p)}</span>
            </button>
          `).join('')}
        </div>
      </div>

      <div id="searchLiveStatus" class="sr-only" aria-live="polite" aria-atomic="true"></div>
      <div id="searchResultsRegion" aria-live="polite">
        ${renderSearchResultsBody(ctx)}
      </div>
    </div>
  `;
}
