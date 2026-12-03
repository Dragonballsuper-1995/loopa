import { loadLocale, t, toggleDirection } from './i18n.js';
import { exportToJson, exportToCsv, parseImportPayload, downloadFile } from './portability.js';
import './backend-adapter.js';

const adapter = window.LoopaBackendAdapter;

const WORLDS = [
  { id: 'electric_lavender', name: 'Electric Lavender', stage: '#CA94FF', pill: '#3A006E', accent: '#EAFF96' },
  { id: 'cobalt_coral', name: 'Cobalt Coral', stage: '#0E42E0', pill: '#FF6B63', accent: '#00B2FF' },
  { id: 'acid_cardfolio', name: 'Acid Cardfolio', stage: '#EAFF96', pill: '#121700', accent: '#9FA8FF' },
  { id: 'solar_amber', name: 'Solar Amber', stage: '#FFA970', pill: '#4D1700', accent: '#E05224' },
  { id: 'cyan_surge', name: 'Cyan Surge', stage: '#33C4FF', pill: '#032A42', accent: '#989BFF' },
];

const state = {
  tab: 'discover',
  catalog: adapter.loadCatalog(),
  discoverFilter: null,
  duotone: true,
  ringIdx: 0,
  showLoggedSticker: false,
  listStatus: 'watching',
  listGrid: false,
  activeStat: 0,
  searchMode: 'fast',
  searchQuery: '',
  searchFilter: null,
  aiMatches: [],
  selectedId: null,
  fabOpen: false,
  splitMenuOpen: false,
  palette: localStorage.getItem('loopa_palette_v2') || 'electric_lavender',
  theme: localStorage.getItem('loopa_theme_v2') || 'light',
  reducedMotion: localStorage.getItem('loopa_reduced_motion') === 'true',
  toast: '',
};

state.selectedId = state.catalog[0]?.id || null;

function applyTheme() {
  document.documentElement.dataset.palette = state.palette;
  document.documentElement.dataset.theme = state.theme;
  document.documentElement.dataset.reducedMotion = String(state.reducedMotion);
  localStorage.setItem('loopa_palette_v2', state.palette);
  localStorage.setItem('loopa_theme_v2', state.theme);
  localStorage.setItem('loopa_reduced_motion', String(state.reducedMotion));
}

function showToast(msg) {
  state.toast = msg;
  render();
  setTimeout(() => { state.toast = ''; render(); }, 2200);
}

function totalEps(item) {
  return (item.seasons || []).reduce((acc, s) => acc + s.episodes.length, 0);
}
function watchedEps(item) {
  return (item.seasons || []).reduce((acc, s) => acc + s.episodes.filter((e) => e.watched).length, 0);
}
function progressFrac(item) {
  if (item.mediaType === 'movie') return item.watchStatus === 'completed' ? 1 : item.watchStatus === 'watching' ? 0.45 : 0;
  const total = totalEps(item);
  return total ? watchedEps(item) / total : 0;
}

function incrementEp(id) {
  const item = state.catalog.find((m) => m.id === id);
  if (!item) return;
  if (item.mediaType === 'movie') {
    item.watchStatus = 'completed';
    showToast(`Marked ${item.title} watched!`);
  } else {
    let done = false;
    for (const s of item.seasons || []) {
      for (const ep of s.episodes) {
        if (!done && !ep.watched) {
          ep.watched = true; done = true;
          showToast(`Logged E${ep.number} of ${item.title}`);
        }
      }
    }
    if (watchedEps(item) === totalEps(item) && totalEps(item) > 0) item.watchStatus = 'completed';
  }
  state.showLoggedSticker = true;
  setTimeout(() => { state.showLoggedSticker = false; render(); }, 1400);
  adapter.saveCatalog(state.catalog);
  render();
}

function decrementEp(id) {
  const item = state.catalog.find((m) => m.id === id);
  if (!item) return;
  if (item.mediaType === 'movie') {
    item.watchStatus = 'watching';
  } else {
    const seasons = [...(item.seasons || [])].reverse();
    for (const s of seasons) {
      const eps = [...s.episodes].reverse();
      const last = eps.find((e) => e.watched);
      if (last) { last.watched = false; item.watchStatus = 'watching'; showToast(`Rewound E${last.number}`); break; }
    }
  }
  adapter.saveCatalog(state.catalog);
  render();
}

function wavyRingSvg(progress) {
  const waves = 12, samples = 200, cx = 66, cy = 66, baseR = 50, amp = 4.6;
  const buildPath = (frac) => {
    const count = Math.max(8, Math.floor(samples * Math.max(0.06, Math.min(1, frac))));
    let d = '';
    for (let i = 0; i <= count; i++) {
      const t = (i / samples) * Math.PI * 2 - Math.PI / 2;
      const r = baseR + amp * Math.sin(waves * t);
      const x = cx + r * Math.cos(t);
      const y = cy + r * Math.sin(t);
      d += `${i === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(1)} `;
    }
    return d;
  };
  return `<svg class="breathing-svg" viewBox="0 0 132 132" aria-hidden="true">
    <path d="${buildPath(1)}" fill="none" stroke="var(--breathing-track)" stroke-width="9" stroke-linecap="round"/>
    <path d="${buildPath(progress)}" fill="none" stroke="var(--breathing-wave)" stroke-width="9" stroke-linecap="round"/>
  </svg>`;
}

function renderDiscover() {
  const filtered = state.catalog.filter((i) => !state.discoverFilter || i.mediaType === state.discoverFilter);
  const spot = filtered[0] || state.catalog[0];
  const watching = state.catalog.filter((i) => i.watchStatus === 'watching');
  const ringShow = watching.length ? watching[state.ringIdx % watching.length] : null;
  const aiPicks = [...filtered].sort((a, b) => b.aiMatchPercent - a.aiMatchPercent).slice(0, 5);

  return `
    <section class="elena-stage">
      <div class="stage-top-row">
        <div class="brand-cluster">
          <span class="brand-title">${t('app_name')}</span>
          <span class="stage-chip"><span class="material-symbols-rounded" style="font-size:14px">auto_awesome</span>${t('discover_featured')}</span>
        </div>
        <button class="pill-toggle-btn" data-action="toggle-duotone">
          <span class="material-symbols-rounded" style="font-size:16px">palette</span>
          ${state.duotone ? t('discover_duotone_on') : t('discover_duotone_off')}
        </button>
      </div>

      <div class="pill-strip">
        ${[null, 'movie', 'tv', 'anime'].map((f) => `
          <button class="high-contrast-pill ${state.discoverFilter === f ? 'active' : ''}" data-action="discover-filter" data-val="${f || ''}">
            ${f ? t('media_' + f) : t('media_all')}
          </button>
        `).join('')}
      </div>

      ${spot ? `
        <h1 class="elena-wordmark" data-open="${spot.id}">${spot.title}</h1>
        <div class="duotone-frame ${state.duotone ? 'duotone' : ''}" data-open="${spot.id}">
          <img src="${spot.poster}" alt="${spot.title}" />
          <button class="hero-status-float" data-action="quick-status" data-id="${spot.id}">
            <span class="material-symbols-rounded" style="font-size:16px">${spot.watchStatus !== 'none' ? 'check' : 'play_arrow'}</span>
            ${t('status_' + spot.watchStatus)}
          </button>
        </div>
        <div class="mono-meta-grid">
          <div class="mono-cell"><div class="k">Creator</div><div class="v">${spot.creator} ↗</div></div>
          <div class="mono-cell"><div class="k">Format</div><div class="v">${spot.mediaType.toUpperCase()} · ★ ${spot.communityScore}</div></div>
          <div class="mono-cell"><div class="k">Release</div><div class="v">${spot.releaseYear} · ${spot.runtimeMinutes} min</div></div>
          <div class="mono-cell"><div class="k">Vibe Match</div><div class="v">${spot.aiMatchPercent}% AI Fit</div></div>
        </div>
      ` : ''}
    </section>

    ${ringShow ? `
      <div class="section-pad">
        <div class="breathing-card">
          <div class="breathing-ring-wrap">
            ${wavyRingSvg(progressFrac(ringShow))}
            <button class="ring-center-btn" data-action="inc-ep" data-id="${ringShow.id}" aria-label="Log next episode">
              <span class="material-symbols-rounded" style="font-size:30px">play_arrow</span>
            </button>
          </div>
          <div style="flex:1; min-width:190px; display:flex; flex-direction:column; gap:6px;">
            <div style="font-family:var(--font-mono); font-size:11px; color:var(--breathing-wave); text-transform:uppercase;">${t('discover_now_watching')}</div>
            <div style="font-size:21px; font-weight:800; cursor:pointer;" data-open="${ringShow.id}">${ringShow.title}</div>
            <div style="font-family:var(--font-mono); font-size:13px; font-weight:700; color:var(--breathing-wave);">
              ${totalEps(ringShow) ? `S01 · E${String(watchedEps(ringShow)).padStart(2,'0')} / ${totalEps(ringShow)}` : `${ringShow.runtimeMinutes} MIN`}
            </div>
            <div style="font-family:var(--font-mono); font-size:11.5px; opacity:0.72;">${t('discover_ring_hint')}</div>
            ${watching.length > 1 ? `<button class="pill-toggle-btn" style="align-self:flex-start; margin-top:4px; background:var(--breathing-track); color:var(--on-breathing);" data-action="next-ring">Next Show (${(state.ringIdx % watching.length) + 1}/${watching.length})</button>` : ''}
          </div>
          ${state.showLoggedSticker ? `<span class="sticker-badge" style="position:absolute; top:14px; inset-inline-end:14px;">EP LOGGED!</span>` : ''}
        </div>
      </div>
    ` : ''}

    <div class="section-pad">
      <div class="section-heading">
        <h2>${t('discover_ai_picks')}</h2>
        <button class="high-contrast-pill active" style="min-height:40px; padding:8px 14px;" data-action="go-ai">✨ AI Vibe</button>
      </div>
      <div class="odette-rail">
        ${aiPicks.map((item) => `
          <article class="odette-card" data-open="${item.id}">
            <div class="odette-title">${item.title}</div>
            <div class="odette-body">
              <img class="stepped-arch" src="${item.poster}" alt="${item.title}" />
              <div style="flex:1; display:flex; flex-direction:column; gap:10px;">
                <span class="coral-pill">${item.aiMatchPercent}% VIBE →</span>
                <svg viewBox="0 0 120 18" height="18" aria-hidden="true">
                  <path d="M2 9 Q10 2 18 9 T34 9 T50 9 T66 9 T82 9" fill="none" stroke="#FFFFFF" stroke-width="3" stroke-linecap="round"/>
                  <line x1="84" y1="2" x2="84" y2="16" stroke="#FFFFFF" stroke-width="3.4" stroke-linecap="round"/>
                  <line x1="90" y1="9" x2="118" y2="9" stroke="rgba(255,255,255,0.3)" stroke-width="3" stroke-linecap="round"/>
                </svg>
                <div style="font-family:var(--font-mono); font-size:11px; opacity:0.85;">${item.releaseYear} | ${item.mediaType.toUpperCase()}</div>
              </div>
            </div>
          </article>
        `).join('')}
      </div>
    </div>

    <div class="section-pad">
      <div class="section-heading"><h2>${t('discover_trending')}</h2></div>
      <div class="mosaic-grid">
        ${filtered.map((item) => `
          <article class="mosaic-card" data-open="${item.id}">
            <div class="mosaic-poster">
              <img src="${item.poster}" alt="${item.title}" />
              <span class="mosaic-tag">${item.mediaType}</span>
            </div>
            <div style="font-weight:800; font-size:15px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${item.title}</div>
            <div style="display:flex; justify-content:space-between; font-family:var(--font-mono); font-size:11.5px; opacity:0.75; margin-top:4px;">
              <span>${item.releaseYear}</span><span>★ ${item.communityScore}</span>
            </div>
          </article>
        `).join('')}
      </div>
    </div>
  `;
}

function renderMyLists() {
  const counts = {
    watching: state.catalog.filter((i) => i.watchStatus === 'watching').length,
    plan_to_watch: state.catalog.filter((i) => i.watchStatus === 'plan_to_watch').length,
    completed: state.catalog.filter((i) => i.watchStatus === 'completed').length,
  };
  const decks = [
    { status: 'watching', title: t('status_watching'), count: counts.watching, bg: 'var(--deck-hero-bg)', fg: 'var(--on-deck-hero)' },
    { status: 'plan_to_watch', title: t('status_plan_to_watch'), count: counts.plan_to_watch, bg: 'var(--deck-mid-bg)', fg: 'var(--on-deck-mid)' },
    { status: 'completed', title: t('status_completed'), count: counts.completed, bg: 'var(--deck-low-bg)', fg: 'var(--on-deck-low)' },
  ];
  const activeDeck = decks.find((d) => d.status === state.listStatus) || decks[0];
  const otherDecks = decks.filter((d) => d.status !== activeDeck.status);

  const tracked = state.catalog.filter((i) => i.watchStatus !== 'none');
  const totalEpCount = tracked.reduce((a, b) => a + watchedEps(b), 0);
  const hours = Math.round(tracked.reduce((a, b) => a + (b.mediaType === 'movie' && b.watchStatus === 'completed' ? b.runtimeMinutes : watchedEps(b) * b.runtimeMinutes), 0) / 60);
  const rated = tracked.filter((i) => i.userRating);
  const avg = rated.length ? (rated.reduce((a, b) => a + b.userRating, 0) / rated.length).toFixed(1) : '—';
  const listItems = state.catalog.filter((i) => i.watchStatus === state.listStatus);

  const stats = [
    { val: `${hours}H`, lbl: t('lists_stat_hours') },
    { val: String(counts.watching).padStart(2, '0'), lbl: t('lists_stat_active') },
    { val: String(totalEpCount).padStart(2, '0'), lbl: t('lists_stat_episodes') },
    { val: avg, lbl: t('lists_stat_score') },
  ];

  return `
    <section class="cardfolio-stage">
      <div class="stage-top-row">
        <div>
          <div style="font-family:var(--font-wide); font-weight:800; font-size:32px;">${t('lists_title')}</div>
          <div style="font-family:var(--font-mono); font-size:11.5px; opacity:0.68;">${listItems.length} titles · ${t('status_' + state.listStatus)}</div>
        </div>
        <div class="pill-in-pill">
          <button class="${!state.listGrid ? 'active' : ''}" data-action="list-view" data-val="deck">Deck</button>
          <button class="${state.listGrid ? 'active' : ''}" data-action="list-view" data-val="grid">Grid</button>
        </div>
      </div>

      <div class="wallet-deck">
        <button class="deck-hero" style="background:${activeDeck.bg}; color:${activeDeck.fg};" data-action="deck-select" data-val="${activeDeck.status}">
          <div style="display:flex; justify-content:space-between; align-items:center; width:100%;">
            <span style="width:42px; height:42px; border-radius:999px; background:${activeDeck.fg}; color:${activeDeck.bg}; display:grid; place-items:center; font-size:22px;">✺</span>
            <span style="font-family:var(--font-mono); font-weight:700;">••• ${String(activeDeck.count).padStart(2,'0')}</span>
          </div>
          <div class="hollow-wordmark" style="color:transparent; -webkit-text-stroke-color:${activeDeck.fg};">${activeDeck.title}</div>
        </button>

        ${otherDecks.map((d, idx) => `
          <button class="deck-pill" style="background:${d.bg}; color:${d.fg};" data-action="deck-select" data-val="${d.status}">
            <span style="display:flex; align-items:center; gap:10px; font-family:${idx === 0 ? 'var(--font-wide)' : 'var(--font-editorial)'}; font-style:${idx === 1 ? 'italic' : 'normal'}; font-weight:800; font-size:19px;">
              <span>${idx === 0 ? '❖' : '⬟'}</span> ${d.title}
            </span>
            <span style="font-family:var(--font-mono); font-weight:700;">••• ${String(d.count).padStart(2,'0')}</span>
          </button>
        `).join('')}
      </div>

      <div>
        <div style="font-weight:700; margin-bottom:10px; opacity:0.85;">${t('lists_stats_heading')}</div>
        <div class="stats-2x2">
          ${stats.map((st, idx) => `
            <button class="morph-stat-tile ${state.activeStat === idx ? 'active' : ''}" data-action="stat-tile" data-idx="${idx}">
              <div class="num">${st.val}</div>
              <div class="lbl">${st.lbl}</div>
            </button>
          `).join('')}
        </div>
      </div>

      <div class="${state.listGrid ? 'mosaic-grid' : 'segmented-list'}">
        ${listItems.map((item) => state.listGrid ? `
          <article class="mosaic-card" style="background:#1A1624; color:var(--on-dotted);" data-open="${item.id}">
            <div class="mosaic-poster"><img src="${item.poster}" alt="${item.title}"/></div>
            <div style="font-weight:800;">${item.title}</div>
            <div style="font-family:var(--font-mono); font-size:11px; color:var(--deck-hero-bg); margin-top:4px;">${totalEps(item) ? `E${watchedEps(item)}/${totalEps(item)}` : item.releaseYear}</div>
          </article>
        ` : `
          <article class="seg-row" data-open="${item.id}">
            <img src="${item.poster}" alt="${item.title}" style="width:56px; height:56px; border-radius:14px; object-fit:cover;"/>
            <div style="flex:1; min-width:0;">
              <div style="font-weight:800; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${item.title}</div>
              <div style="font-family:var(--font-mono); font-size:11px; opacity:0.65;">${item.mediaType.toUpperCase()} · ${totalEps(item) ? `E${watchedEps(item)}/${totalEps(item)}` : item.releaseYear}</div>
            </div>
            ${item.watchStatus === 'watching' && item.mediaType !== 'movie' ? `
              <button class="high-contrast-pill" style="background:var(--deck-hero-bg); color:var(--on-deck-hero); min-height:40px; padding:8px 14px;" data-action="inc-ep" data-id="${item.id}">+1 Ep</button>
            ` : `<span style="font-family:var(--font-mono); font-weight:700; color:var(--deck-mid-bg);">★ ${item.communityScore}</span>`}
          </article>
        `).join('')}
      </div>
    </section>
  `;
}

function renderSearch() {
  const isAi = state.searchMode === 'ai';
  const q = state.searchQuery.trim().toLowerCase();
  const fast = state.catalog.filter((i) => (!state.searchFilter || i.mediaType === state.searchFilter) && (!q || `${i.title} ${i.creator} ${i.genres.join(' ')}`.toLowerCase().includes(q)));
  const bubbles = state.catalog.slice(0, 6);
  const sizes = [56, 46, 72, 50, 62, 44];

  return `
    <section class="section-pad" style="display:flex; flex-direction:column; gap:18px;">
      <div class="stage-top-row">
        <div style="display:flex; align-items:center; gap:10px;">
          <h1 style="margin:0; font-family:var(--font-wide); font-weight:800; font-size:26px;">${t('search_title')}</h1>
          ${isAi ? `<span class="sticker-badge" style="background:var(--sticker-bg); color:var(--on-sticker);">VIBE!</span>` : ''}
        </div>
        <div class="pill-in-pill" style="background:var(--surface-container-highest);">
          <button class="${!isAi ? 'active' : ''}" data-action="search-mode" data-val="fast">Fast</button>
          <button class="${isAi ? 'active' : ''}" data-action="search-mode" data-val="ai">AI Vibe</button>
        </div>
      </div>

      <div class="bubble-cluster-card">
        <div class="bubble-row">
          ${bubbles.map((b, i) => `
            <div class="poster-bubble" style="width:${sizes[i]}px; height:${sizes[i]}px; border-color:${i % 2 === 0 ? 'var(--deck-hero-bg)' : 'var(--coral-fab)'};" data-open="${b.id}">
              <img src="${b.poster}" alt="${b.title}" />
            </div>
          `).join('')}
        </div>
        <div style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">${t('search_bubble_hint')}</div>
      </div>

      <div class="vivid-search-capsule">
        <span class="material-symbols-rounded" style="padding:0 6px;">${isAi ? 'auto_awesome' : 'search'}</span>
        <div class="white-inner-input">
          <input id="searchInput" value="${state.searchQuery}" placeholder="${isAi ? t('search_placeholder_ai') : t('search_placeholder_fast')}" />
        </div>
        ${isAi ? `<button class="tb-icon-btn" style="color:var(--on-vivid-input);" data-action="run-ai"><span class="material-symbols-rounded">send</span></button>` : ''}
      </div>

      ${isAi ? `
        <div class="pill-strip">
          ${adapter.suggestedVibePrompts.map((p, idx) => `
            <button class="high-contrast-pill" style="background:${idx % 2 === 0 ? 'var(--deck-hero-bg)' : 'var(--deck-mid-bg)'}; color:${idx % 2 === 0 ? 'var(--on-deck-hero)' : 'var(--on-deck-mid)'}; text-transform:none;" data-action="vibe-chip" data-val="${p}">✨ ${p}</button>
          `).join('')}
        </div>
      ` : ''}

      <div class="segmented-list">
        ${(isAi && state.aiMatches.length ? state.aiMatches.map((m) => ({ ...m.item, _match: m.matchPercent, _reason: m.reasoning })) : fast).map((item) => `
          <article class="seg-row light-row" data-open="${item.id}">
            <img src="${item.poster}" alt="${item.title}" style="width:62px; height:62px; border-radius:16px; object-fit:cover;"/>
            <div style="flex:1; min-width:0;">
              <div style="font-weight:800;">${item.title}</div>
              <div style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">${item._reason || `${item.mediaType.toUpperCase()} · ${item.releaseYear} · ${item.creator}`}</div>
            </div>
            <span class="coral-pill" style="background:var(--deck-hero-bg); color:var(--on-deck-hero);">${item._match ? `${item._match}%` : `★ ${item.communityScore}`}</span>
          </article>
        `).join('')}
      </div>
    </section>
  `;
}

function renderDetail(item) {
  if (!item) return '';
  const pct = Math.round(progressFrac(item) * 100);
  const season = item.seasons?.[0];

  return `
    <div style="padding-bottom:40px;">
      <section class="elena-stage">
        <div class="stage-top-row">
          <button class="pill-toggle-btn" data-action="close-detail">← Back</button>
          <button class="pill-toggle-btn" data-action="toggle-duotone">${state.duotone ? t('discover_duotone_on') : t('discover_duotone_off')}</button>
        </div>
        <h1 class="elena-wordmark">${item.title}</h1>
        <div class="duotone-frame ${state.duotone ? 'duotone' : ''}" style="height:220px;">
          <img src="${item.poster}" alt="${item.title}" />
        </div>
        <div class="mono-meta-grid">
          <div class="mono-cell"><div class="k">Creator</div><div class="v">${item.creator} ↗</div></div>
          <div class="mono-cell"><div class="k">Rating</div><div class="v">★ ${item.communityScore} · ${item.mediaType.toUpperCase()}</div></div>
        </div>
      </section>

      <div class="section-pad">
        <div class="orchid-sheet">
          <div style="font-family:var(--font-mono); font-size:11px; opacity:0.65; text-transform:uppercase;">${t('detail_synopsis')}</div>
          <p class="orchid-synopsis">${item.synopsis}</p>
          <div class="scrubber-bar">
            <div class="scrubber-fill" style="width:${Math.max(6, pct)}%;"></div>
            <div class="scrubber-thumb" style="left:${Math.max(4, Math.min(96, pct))}%;"></div>
          </div>
          <div class="transport-row">
            <div style="font-family:var(--font-mono); font-weight:700; font-size:13px;">
              ${totalEps(item) ? `S01 · E${String(watchedEps(item)).padStart(2,'0')} | ${String(totalEps(item)).padStart(2,'0')}` : `${item.runtimeMinutes} MIN`}
            </div>
            <div style="display:flex; align-items:center; gap:12px;">
              <button class="circle-rewind" data-action="dec-ep" data-id="${item.id}" aria-label="Rewind episode">
                <span class="material-symbols-rounded">replay</span>
              </button>
              <button class="royal-squircle-btn" data-action="inc-ep" data-id="${item.id}" aria-label="Log next episode">
                <span class="material-symbols-rounded" style="font-size:32px">play_arrow</span>
              </button>
            </div>
          </div>
        </div>
      </div>

      ${season ? `
        <div class="section-pad">
          <div class="section-heading"><h2>${t('detail_episodes')}</h2></div>
          <div class="segmented-list">
            ${season.episodes.map((ep) => `
              <div class="seg-row light-row" data-action="toggle-ep" data-id="${item.id}" data-ep="${ep.number}">
                <span style="width:38px; height:38px; border-radius:${ep.watched ? '12px' : '999px'}; background:${ep.watched ? 'var(--royal-squircle)' : 'var(--surface)'}; color:${ep.watched ? 'var(--on-royal-squircle)' : 'var(--on-surface)'}; display:grid; place-items:center; font-family:var(--font-mono); font-size:11px; font-weight:700;">
                  ${ep.watched ? '✓' : `E${String(ep.number).padStart(2,'0')}`}
                </span>
                <div style="flex:1;">
                  <div style="font-weight:700;">${ep.title}</div>
                  <div style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">${ep.synopsis}</div>
                </div>
                <span style="font-family:var(--font-mono); font-size:11px;">${ep.runtime}m</span>
              </div>
            `).join('')}
          </div>
        </div>
      ` : ''}

      <div class="floating-lavender-toolbar">
        <button class="tb-icon-btn" data-action="sync-ping" aria-label="Sync"><span class="material-symbols-rounded">notifications</span></button>
        <button class="tb-icon-btn" data-action="share-item" data-id="${item.id}" aria-label="Share"><span class="material-symbols-rounded">share</span></button>
        <div class="split-wrap">
          <button class="split-main" data-action="quick-status" data-id="${item.id}">
            <span class="material-symbols-rounded" style="font-size:18px">check</span>
            ${t('status_' + item.watchStatus)}
          </button>
          <button class="split-drop" data-action="cycle-status" data-id="${item.id}" aria-label="Cycle status">
            <span class="material-symbols-rounded">keyboard_arrow_down</span>
          </button>
        </div>
      </div>
    </div>
  `;
}

function renderSettings() {
  return `
    <section class="section-pad" style="display:flex; flex-direction:column; gap:20px;">
      <div>
        <h1 style="margin:0; font-family:var(--font-wide); font-weight:800; font-size:32px;">${t('settings_title')}</h1>
        <div style="font-family:var(--font-mono); font-size:11.5px; color:var(--on-surface-variant);">${t('settings_worlds')}</div>
      </div>

      <div class="world-studio-row">
        ${WORLDS.map((w) => `
          <button class="mini-phone-card ${state.palette === w.id ? 'active' : ''}" data-action="set-palette" data-val="${w.id}">
            <div class="mini-phone-screen" style="background:${w.stage};">
              <div style="display:flex; gap:4px;">
                <span style="width:32px; height:10px; border-radius:99px; background:${w.pill};"></span>
                <span style="width:22px; height:10px; border-radius:99px; background:#fff;"></span>
              </div>
              <div style="height:40px; border-radius:10px; background:${w.accent};"></div>
              <div style="width:48px; height:12px; border-radius:99px; background:${w.pill};"></div>
            </div>
            <div style="font-weight:700; font-size:12px; color:var(--on-surface);">${w.name}</div>
          </button>
        `).join('')}
      </div>

      <div class="pill-strip">
        <button class="high-contrast-pill ${state.theme === 'light' ? 'active' : ''}" data-action="set-theme" data-val="light">Light</button>
        <button class="high-contrast-pill ${state.theme === 'dark' ? 'active' : ''}" data-action="set-theme" data-val="dark">Dark</button>
        <button class="high-contrast-pill ${state.reducedMotion ? 'active' : ''}" data-action="toggle-motion">Reduced Motion: ${state.reducedMotion ? 'ON' : 'OFF'}</button>
        <button class="high-contrast-pill" data-action="toggle-rtl">Toggle RTL / LTR</button>
      </div>

      <div class="segmented-list">
        <div class="seg-row light-row" data-action="export-json"><span class="material-symbols-rounded">download</span><strong>${t('settings_export_json')}</strong></div>
        <div class="seg-row light-row" data-action="export-csv"><span class="material-symbols-rounded">download</span><strong>${t('settings_export_csv')}</strong></div>
        <label class="seg-row light-row" style="cursor:pointer;">
          <span class="material-symbols-rounded">upload_file</span><strong>${t('settings_import')}</strong>
          <input type="file" id="importInput" style="display:none;" accept=".json,.csv,.xml,text/*" />
        </label>
      </div>
    </section>
  `;
}

function render() {
  applyTheme();
  const root = document.getElementById('app');
  const selectedItem = state.catalog.find((i) => i.id === state.selectedId);
  const mobileDetail = state.tab === 'detail' && selectedItem;

  const navItems = [
    { id: 'discover', icon: 'explore', label: t('nav_discover') },
    { id: 'search', icon: 'search', label: t('nav_search') },
    { id: 'my_lists', icon: 'bookmarks', label: t('nav_my_lists') },
    { id: 'settings', icon: 'settings', label: t('nav_settings') },
  ];

  const primaryHtml = mobileDetail
    ? renderDetail(selectedItem)
    : state.tab === 'discover' ? renderDiscover()
    : state.tab === 'search' ? renderSearch()
    : state.tab === 'my_lists' ? renderMyLists()
    : renderSettings();

  root.innerHTML = `
    <div class="shell">
      <aside class="nav-rail" aria-label="Primary navigation">
        <div class="brand-dot">L</div>
        ${navItems.map((n) => `
          <button class="nav-btn ${state.tab === n.id ? 'active' : ''}" data-nav="${n.id}">
            <span class="material-symbols-rounded">${n.icon}</span>
            <span class="label">${n.label}</span>
          </button>
        `).join('')}
      </aside>

      <main class="main-stage">
        <div class="primary-pane">${primaryHtml}</div>
        <aside class="detail-pane">${renderDetail(selectedItem)}</aside>
      </main>
    </div>

    ${!mobileDetail ? `
      <nav class="bottom-nav ${state.tab === 'my_lists' ? 'dark-deck' : ''}" aria-label="Bottom navigation">
        ${navItems.map((n) => `
          <button class="nav-btn ${state.tab === n.id ? 'active' : ''}" data-nav="${n.id}">
            <span class="material-symbols-rounded">${n.icon}</span>
            <span class="label">${n.label}</span>
          </button>
        `).join('')}
      </nav>
    ` : ''}

    ${state.fabOpen ? `<div class="fab-scrim" data-action="close-fab"></div>` : ''}
    ${!mobileDetail && state.tab !== 'settings' ? `
      <div class="fab-stack">
        ${state.fabOpen ? `
          <button class="coral-pill-action" data-action="quick-add" data-type="movie"><span class="material-symbols-rounded">movie</span>Log Movie</button>
          <button class="coral-pill-action" data-action="quick-add" data-type="tv"><span class="material-symbols-rounded">live_tv</span>Log Series</button>
          <button class="coral-pill-action" data-action="quick-add" data-type="anime"><span class="material-symbols-rounded">smart_display</span>Log Anime</button>
          <button class="coral-pill-action" data-action="go-ai"><span class="material-symbols-rounded">auto_awesome</span>Ask AI Vibe</button>
        ` : ''}
        <button class="coral-fab-main ${state.fabOpen ? 'open' : ''}" data-action="toggle-fab" aria-label="Quick actions">
          <span class="material-symbols-rounded" style="font-size:28px">${state.fabOpen ? 'close' : 'add'}</span>
        </button>
      </div>
    ` : ''}

    ${state.toast ? `<div class="toast">${state.toast}</div>` : ''}
  `;

  bindEvents();
}

function bindEvents() {
  document.querySelectorAll('[data-nav]').forEach((el) => {
    el.onclick = () => { state.tab = el.dataset.nav; state.fabOpen = false; render(); };
  });
  document.querySelectorAll('[data-open]').forEach((el) => {
    el.onclick = (e) => {
      if (e.target.closest('button')) return;
      state.selectedId = el.dataset.open;
      if (window.innerWidth < 1120) state.tab = 'detail';
      render();
    };
  });
  document.querySelectorAll('[data-action]').forEach((el) => {
    el.onclick = async (e) => {
      e.stopPropagation();
      const act = el.dataset.action;
      if (act === 'toggle-duotone') { state.duotone = !state.duotone; render(); }
      else if (act === 'discover-filter') { state.discoverFilter = el.dataset.val || null; render(); }
      else if (act === 'inc-ep') incrementEp(el.dataset.id);
      else if (act === 'dec-ep') decrementEp(el.dataset.id);
      else if (act === 'next-ring') { state.ringIdx++; render(); }
      else if (act === 'go-ai') { state.tab = 'search'; state.searchMode = 'ai'; state.fabOpen = false; render(); }
      else if (act === 'deck-select') { state.listStatus = el.dataset.val; render(); }
      else if (act === 'list-view') { state.listGrid = el.dataset.val === 'grid'; render(); }
      else if (act === 'stat-tile') { state.activeStat = Number(el.dataset.idx); render(); }
      else if (act === 'search-mode') { state.searchMode = el.dataset.val; render(); }
      else if (act === 'vibe-chip') {
        state.searchQuery = el.dataset.val; state.searchMode = 'ai';
        state.aiMatches = await adapter.semanticVibeSearch(state.catalog, state.searchQuery, state.searchFilter);
        render();
      } else if (act === 'run-ai') {
        state.aiMatches = await adapter.semanticVibeSearch(state.catalog, state.searchQuery, state.searchFilter);
        render();
      } else if (act === 'close-detail') { state.tab = 'discover'; render(); }
      else if (act === 'toggle-ep') {
        const item = state.catalog.find((m) => m.id === el.dataset.id);
        const ep = item?.seasons?.[0]?.episodes.find((x) => x.number === Number(el.dataset.ep));
        if (ep) { ep.watched = !ep.watched; adapter.saveCatalog(state.catalog); render(); }
      } else if (act === 'quick-status' || act === 'cycle-status') {
        const order = ['watching', 'plan_to_watch', 'completed', 'on_hold', 'dropped', 'none'];
        const item = state.catalog.find((m) => m.id === el.dataset.id);
        if (item) {
          const next = order[(order.indexOf(item.watchStatus) + 1) % order.length];
          item.watchStatus = next; adapter.saveCatalog(state.catalog);
          showToast(`Moved ${item.title} to ${t('status_' + next)}`);
        }
      } else if (act === 'sync-ping') showToast('Synced cleanly via LWW reconciliation');
      else if (act === 'share-item') showToast('Editorial share card copied!');
      else if (act === 'toggle-fab') { state.fabOpen = !state.fabOpen; render(); }
      else if (act === 'close-fab') { state.fabOpen = false; render(); }
      else if (act === 'quick-add') {
        const title = prompt(`Quick Log ${el.dataset.type.toUpperCase()} title:`);
        if (title && title.trim()) {
          const fresh = {
            id: 'custom_' + Date.now(), title: title.trim(), mediaType: el.dataset.type,
            releaseYear: 2025, creator: 'Custom Entry', genres: ['Personal'],
            synopsis: 'Logged via Loopa Coral Quick Action.', runtimeMinutes: 48,
            communityScore: 8.6, userRating: null, watchStatus: 'watching',
            seasons: el.dataset.type === 'movie' ? [] : [{ seasonNumber: 1, episodes: Array.from({ length: 8 }, (_, k) => ({ number: k + 1, title: `Episode ${k + 1}`, runtime: 45, synopsis: 'Tracked episode.', watched: false })) }],
            poster: './assets/poster-odyssey.jpg', aiMatchPercent: 92, aiReasoning: 'Personal pick.',
          };
          state.catalog.unshift(fresh);
          adapter.saveCatalog(state.catalog);
          state.fabOpen = false; state.selectedId = fresh.id;
          showToast(`Added ${fresh.title} to Watching`);
        }
      } else if (act === 'set-palette') { state.palette = el.dataset.val; render(); }
      else if (act === 'set-theme') { state.theme = el.dataset.val; render(); }
      else if (act === 'toggle-motion') { state.reducedMotion = !state.reducedMotion; render(); }
      else if (act === 'toggle-rtl') { toggleDirection(); render(); }
      else if (act === 'export-json') { downloadFile('loopa-watchlist.json', exportToJson(state.catalog), 'application/json'); showToast('Exported JSON!'); }
      else if (act === 'export-csv') { downloadFile('loopa-watchlist.csv', exportToCsv(state.catalog), 'text/csv'); showToast('Exported RFC 4180 CSV!'); }
    };
  });

  const searchInput = document.getElementById('searchInput');
  if (searchInput) {
    searchInput.oninput = (e) => {
      state.searchQuery = e.target.value;
      if (state.searchMode === 'fast') render();
    };
  }
  const importInput = document.getElementById('importInput');
  if (importInput) {
    importInput.onchange = async (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const text = await file.text();
      const { items, format } = parseImportPayload(text);
      state.catalog = [...items, ...state.catalog];
      adapter.saveCatalog(state.catalog);
      showToast(`Imported ${items.length} titles (${format})`);
    };
  }
}

(async function boot() {
  await loadLocale('en');
  if ('serviceWorker' in navigator) navigator.serviceWorker.register('./sw.js').catch(() => {});
  render();
})();
