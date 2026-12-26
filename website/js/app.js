import { loadLocale, t, toggleDirection, setDirection, getDirection } from './i18n.js?v=31';
import { exportToJson, exportToCsv, parseImportPayload, downloadFile } from './portability.js?v=31';
import { LoopaBackendAdapter, DefaultLoopaBackendAdapter, DEFAULT_CUSTOM_COLLECTIONS } from './backend-adapter.js?v=31';
import {
  COLLECTION_ICON_IDS,
  DEFAULT_COLLECTION_ICON,
  normalizeCollectionIcon,
  getCollectionIconLabel,
  renderCollectionIconSvg,
} from './collection-icons.js?v=31';

const root = typeof window !== 'undefined' ? window : (typeof globalThis !== 'undefined' ? globalThis : {});
const storage = (() => {
  try { return root.localStorage || null; } catch { return null; }
})() || { getItem: () => null, setItem: () => {}, removeItem: () => {} };

const adapter = LoopaBackendAdapter || root.LoopaBackendAdapter || DefaultLoopaBackendAdapter;

const WORLDS = [
  { id: 'electric_lavender', name: 'Electric Lavender', stage: '#CA94FF', pill: '#3A006E', accent: '#EAFF96' },
  { id: 'cobalt_coral', name: 'Cobalt Coral', stage: '#0E42E0', pill: '#FF6B63', accent: '#00B2FF' },
  { id: 'acid_studio', name: 'Acid Studio', stage: '#EAFF96', pill: '#121700', accent: '#9FA8FF' },
  { id: 'solar_cinema', name: 'Solar Cinema', stage: '#FFA970', pill: '#4D1700', accent: '#BE4018' },
  { id: 'cyan_surge', name: 'Cyan Surge', stage: '#33C4FF', pill: '#032A42', accent: '#989BFF' },
];

const COLLECTION_ACCENTS = [
  { bg: 'var(--col-0-bg)', fg: 'var(--col-0-fg)' },
  { bg: 'var(--col-1-bg)', fg: 'var(--col-1-fg)' },
  { bg: 'var(--col-2-bg)', fg: 'var(--col-2-fg)' },
  { bg: 'var(--col-3-bg)', fg: 'var(--col-3-fg)' },
  { bg: 'var(--col-4-bg)', fg: 'var(--col-4-fg)' },
];

function esc(str) {
  if (str === null || str === undefined) return '';
  return String(str).replace(/[&<>"']/g, (m) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  }[m]));
}

function formatTitlesCount(count) {
  return `${count} ${count === 1 ? 'title' : 'titles'}`;
}

const LOCAL_FALLBACK_POSTERS = new Set([
  './assets/fallback-odyssey.webp',
  './assets/fallback-thriller.webp',
  './assets/fallback-anime.webp',
  './assets/fallback-synthwave.webp',
]);

function cleanImageUrl(url) {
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

function renderPosterMedia(url, title, { fallbackClass = '', loadingAttr = 'lazy', imgStyle = '' } = {}) {
  const cleanUrl = cleanImageUrl(url);
  const safeTitle = esc(title || 'Untitled');
  if (!cleanUrl) {
    return `<div class="poster-title-fallback ${fallbackClass}">${safeTitle}</div>`;
  }
  const loading = loadingAttr ? ` loading="${loadingAttr}" decoding="async"` : ' decoding="async"';
  const style = imgStyle ? ` style="${imgStyle}"` : '';
  return `
    <img class="loopa-poster-img" src="${esc(cleanUrl)}" alt="${safeTitle}"${loading}${style} />
    <div class="poster-title-fallback ${fallbackClass}" hidden>${safeTitle}</div>
  `;
}

if (typeof document !== 'undefined' && !window._loopaImgErrListenerBound) {
  window._loopaImgErrListenerBound = true;
  document.addEventListener('error', (ev) => {
    const target = ev.target;
    if (!(target instanceof HTMLImageElement)) return;
    if (!target.classList.contains('loopa-poster-img') && !target.classList.contains('detail-backdrop')) return;
    if (!target.dataset.proxyTried && root.API?.proxyPosterFallback) {
      const proxyUrl = root.API.proxyPosterFallback(target.src);
      if (proxyUrl) {
        target.dataset.proxyTried = '1';
        target.src = proxyUrl;
        return;
      }
    }
    target.style.display = 'none';
    const box = target.parentElement;
    if (box) {
      box.classList.add('poster-fallback-active');
      const fallback = box.querySelector('.poster-title-fallback');
      if (fallback) fallback.hidden = false;
    }
  }, true);
}

function readJsonList(key) {
  try {
    const val = JSON.parse(storage.getItem(key) || '[]');
    return Array.isArray(val) ? val : [];
  } catch {
    return [];
  }
}

export const state = {
  tab: 'home',
  catalog: adapter.loadCatalog(),
  customCollections: adapter.loadCustomCollections(),
  duotone: storage.getItem('loopa_duotone_v1') === 'true',
  activeCollectionId: null,
  collectionViewMode: 'grid', // 'grid' | 'list'
  collectionFormatFilter: 'all',
  collectionWatchedFilter: 'all', // 'all' | 'watched'
  collectionSort: 'recent',
  openDropdownId: null,
  newColOpen: false,
  newColName: '',
  newColEmoji: DEFAULT_COLLECTION_ICON,
  newColAccent: 0,
  newColError: '',
  activeStat: null,
  primaryAnimate: false,
  collectionAnimateOpen: false,
  morphOrigin: { x: '50%', y: '50%' },

  // Quick-Add FAB & Modal
  fabOpen: false,
  quickAddType: null, // null | 'movie' | 'tv' | 'anime'
  quickAddTitle: '',
  quickAddYear: String(new Date().getFullYear()),
  quickAddSeasons: '1',
  quickAddEpisodesPerSeason: '10',
  quickAddWatched: false,
  quickAddCollectionId: '',
  quickAddDbMatches: [],
  quickAddDbSelected: null,
  quickAddError: '',

  // Search & AI Discovery
  searchMode: 'fast', // 'fast' | 'ai'
  searchQuery: '',
  searchExecutedQuery: '',
  searchFilter: 'all', // 'all' | 'movie' | 'tv' | 'anime'
  searchResults: [],
  searchLoading: false,
  searchError: '',
  collectionPickerItem: null,
  collectionPickerMulti: false,
  pickerNewColOpen: false,
  pickerNewColName: '',
  confirmDeleteColId: null,
  personalizedRecs: [],
  personalizedLoading: false,
  personalizedError: '',
  personalizedLoaded: false,
  trendingFeed: [],
  trendingLoaded: false,
  likedTitles: readJsonList('oracle_liked_titles'),
  dislikedTitles: readJsonList('oracle_disliked_titles'),

  // Detail Sheet
  detailItem: null,
  detailAnimateOpen: false,
  detailHydrating: false,
  detailSeason: 1,
  detailSeasonLoading: false,
  detailEpisodesExpanded: false,
  detailCast: [],
  detailNewColName: '',
  detailPickerOpen: false,

  // Auth & Sync
  user: typeof adapter.getCachedSessionUser === 'function' ? adapter.getCachedSessionUser() : null,
  authLoading: false,
  authError: '',
  authMessage: '',
  authEmailInput: '',
  authPassInput: '',
  authPassVisible: false,
  collectionsUserCleared: false,
  syncStatus: adapter.getSyncStatus(),

  // Theme & Accessibility
  palette: storage.getItem('loopa_palette_v2') || 'electric_lavender',
  theme: storage.getItem('loopa_theme_v2') || 'light',
  toast: '',
};

let _toastTimer = null;
let _toastHideTimer = null;
let _searchDebounce = null;
let _searchAbort = null;
let _searchSeq = 0;
let _quickAddDebounce = null;
let _quickAddAbort = null;
let _quickAddSeq = 0;
let _isApplyingPopstate = false;
let _navToken = 0;
const _closeTimers = new Map();
let _lastEpAnim = null;
let _saveNoteMorphTimer = null;
let _saveNoteMorphedId = null;
let _lastRatingPop = null;

function cancelCloseTimer(key) {
  const timer = _closeTimers.get(key);
  if (timer) {
    clearTimeout(timer);
    _closeTimers.delete(key);
  }
}

function scheduleClose(key, ms, fn) {
  cancelCloseTimer(key);
  const token = _navToken;
  const timer = setTimeout(() => {
    _closeTimers.delete(key);
    if (token !== _navToken && key !== 'bento' && key !== 'dropdown') return;
    fn();
  }, ms);
  _closeTimers.set(key, timer);
}

function buildHistorySnapshot(overrides = null) {
  let overlay = null;
  if (state.confirmDeleteColId) overlay = 'confirmDeleteCol';
  else if (state.collectionPickerItem) overlay = 'collectionPicker';
  else if (state.quickAddType) overlay = 'quickAdd';
  else if (state.activeStat !== null) overlay = 'stat';
  else if (typeof document !== 'undefined' && document.getElementById('loopaBentoOverlay')?.dataset.closing !== '1' && document.getElementById('loopaBentoOverlay')) overlay = 'bento';
  const snap = {
    tab: state.tab || 'home',
    activeCollectionId: state.activeCollectionId || null,
    detailId: state.detailItem?.id || null,
    overlay,
  };
  return overrides ? { ...snap, ...overrides } : snap;
}

function buildHistoryHash(snap) {
  if (snap.detailId) return `#detail/${encodeURIComponent(snap.detailId)}`;
  if (snap.activeCollectionId) return `#collection/${encodeURIComponent(snap.activeCollectionId)}`;
  if (snap.tab === 'search') return '#search';
  if (snap.tab === 'settings') return '#settings';
  return '#home';
}

function syncHistoryState(mode = 'push', overrides = null) {
  if (_isApplyingPopstate || typeof window === 'undefined' || !window.history) return;
  const snap = buildHistorySnapshot(overrides);
  const hash = buildHistoryHash(snap);
  try {
    if (mode === 'replace') {
      window.history.replaceState(snap, '', hash);
    } else {
      window.history.pushState(snap, '', hash);
    }
  } catch {}
}

function runWithViewTransition(updateFn) {
  if (typeof document !== 'undefined' && typeof document.startViewTransition === 'function') {
    try {
      document.startViewTransition(() => {
        updateFn();
      });
      return;
    } catch {}
  }
  updateFn();
}

function releaseInertIfNoOpenModal() {
  if (typeof document === 'undefined') return;
  const stillOpen = document.querySelector(
    '.detail-drawer:not(.closing), .quick-add-scrim:not(.closing), #loopaBentoOverlay:not([data-closing="1"])'
  );
  if (!stillOpen) {
    setAppShellInert(false);
  }
}

function closeDetailAnimated({ updateHistory = true } = {}) {
  if (!state.detailItem) return;
  const scrim = document.querySelector('.detail-scrim');
  const drawer = document.querySelector('.detail-drawer');
  if (drawer) {
    drawer.classList.remove('animate-in');
    drawer.classList.add('closing');
    scrim?.classList.remove('animate-in');
    scrim?.classList.add('closing');
    releaseInertIfNoOpenModal();
    scheduleClose('detail', 165, () => {
      state.detailItem = null;
      if (updateHistory) syncHistoryState('replace');
      render();
    });
  } else {
    state.detailItem = null;
    if (updateHistory) syncHistoryState('replace');
    render();
  }
}

function closeCollectionAnimated({ updateHistory = true } = {}) {
  state.openDropdownId = null;
  if (!state.activeCollectionId) return;
  const stage = document.getElementById('collectionDetailStage');
  if (stage) {
    stage.style.setProperty('--morph-x', state.morphOrigin.x);
    stage.style.setProperty('--morph-y', state.morphOrigin.y);
    stage.classList.remove('morph-emerge');
    stage.classList.add('morph-collapse');
    scheduleClose('collection', 180, () => {
      state.activeCollectionId = null;
      if (updateHistory) syncHistoryState('replace');
      render();
    });
  } else {
    state.activeCollectionId = null;
    if (updateHistory) syncHistoryState('replace');
    render();
  }
}

function closeQuickAddAnimated({ updateHistory = true } = {}) {
  if (!state.quickAddType) return;
  const scrim = document.querySelector('[data-action="close-quick-add-scrim"]');
  const finalizeHistory = () => {
    if (!updateHistory || typeof window === 'undefined' || !window.history) return;
    if (window.history.state?.overlay === 'quickAdd') {
      try { window.history.back(); return; } catch {}
    }
    syncHistoryState('replace');
  };
  if (scrim) {
    scrim.classList.add('closing');
    releaseInertIfNoOpenModal();
    scheduleClose('quickAdd', 155, () => {
      state.quickAddType = null;
      state.quickAddError = '';
      render();
      finalizeHistory();
    });
  } else {
    state.quickAddType = null;
    state.quickAddError = '';
    render();
    finalizeHistory();
  }
}

function closeStatModalAnimated({ updateHistory = true } = {}) {
  if (state.activeStat === null) return;
  const scrim = document.querySelector('[data-action="close-stat-modal-scrim"]');
  if (scrim) {
    scrim.classList.add('closing');
    releaseInertIfNoOpenModal();
    scheduleClose('stat', 155, () => {
      state.activeStat = null;
      if (updateHistory) syncHistoryState('replace');
      render();
    });
  } else {
    state.activeStat = null;
    if (updateHistory) syncHistoryState('replace');
    render();
  }
}

function closeCollectionPickerAnimated({ updateHistory = true } = {}) {
  if (!state.collectionPickerItem) return;
  const scrim = document.querySelector('[data-action="close-collection-picker-scrim"]');
  if (scrim) {
    scrim.classList.add('closing');
    releaseInertIfNoOpenModal();
    scheduleClose('collectionPicker', 155, () => {
      state.collectionPickerItem = null;
      state.collectionPickerMulti = false;
      state.pickerNewColOpen = false;
      if (updateHistory) syncHistoryState('replace');
      render();
    });
  } else {
    state.collectionPickerItem = null;
    state.collectionPickerMulti = false;
    state.pickerNewColOpen = false;
    if (updateHistory) syncHistoryState('replace');
    render();
  }
}

function closeConfirmDeleteColAnimated({ updateHistory = true } = {}) {
  if (!state.confirmDeleteColId) return;
  const scrim = document.querySelector('[data-action="close-confirm-delete-col-scrim"]');
  if (scrim) {
    scrim.classList.add('closing');
    releaseInertIfNoOpenModal();
    scheduleClose('confirmDeleteCol', 155, () => {
      state.confirmDeleteColId = null;
      if (updateHistory) syncHistoryState('replace');
      render();
    });
  } else {
    state.confirmDeleteColId = null;
    if (updateHistory) syncHistoryState('replace');
    render();
  }
}

function closeDropdownAnimated() {
  if (!state.openDropdownId) return;
  const menu = document.querySelector('.m3-dropdown-menu');
  if (menu) {
    menu.classList.add('closing');
    scheduleClose('dropdown', 120, () => {
      state.openDropdownId = null;
      render();
    });
  } else {
    state.openDropdownId = null;
    render();
  }
}

function normalizePaletteId(id) {
  if (id === 'acid_cardfolio') return 'acid_studio';
  if (id === 'solar_amber') return 'solar_cinema';
  return id || 'electric_lavender';
}

function resolveEffectiveTheme(mode) {
  if (mode === 'system') {
    return (typeof window !== 'undefined' && window.matchMedia?.('(prefers-color-scheme: dark)').matches)
      ? 'dark'
      : 'light';
  }
  return mode === 'dark' ? 'dark' : 'light';
}

function captureMorphOrigin(el) {
  if (!el || typeof window === 'undefined' || !el.getBoundingClientRect) {
    state.morphOrigin = { x: '50%', y: '50%' };
    return;
  }
  const rect = el.getBoundingClientRect();
  const vw = Math.max(1, window.innerWidth || 1);
  const vh = Math.max(1, window.innerHeight || 1);
  const cx = Math.max(10, Math.min(90, ((rect.left + rect.width / 2) / vw) * 100));
  const cy = Math.max(10, Math.min(90, ((rect.top + rect.height / 2) / vh) * 100));
  state.morphOrigin = { x: `${cx.toFixed(1)}%`, y: `${cy.toFixed(1)}%` };
}

function applyTheme(syncRemote = false) {
  if (typeof document === 'undefined') return;
  const pal = normalizePaletteId(state.palette);
  state.palette = pal;
  const effectiveTheme = resolveEffectiveTheme(state.theme);
  document.documentElement.dataset.palette = pal;
  document.documentElement.dataset.theme = effectiveTheme;
  const csMeta = document.querySelector('meta[name="color-scheme"]');
  if (csMeta) csMeta.content = state.theme === 'system' ? 'light dark' : effectiveTheme;
  const tcMeta = document.querySelector('meta[name="theme-color"]');
  if (tcMeta) {
    const surfaceColor = getComputedStyle(document.documentElement).getPropertyValue('--surface').trim();
    if (surfaceColor) tcMeta.content = surfaceColor;
  }
  storage.setItem('loopa_palette_v2', pal);
  storage.setItem('loopa_theme_v2', state.theme);
  storage.setItem('loopa_duotone_v1', String(state.duotone));
  if (syncRemote) {
    adapter?.syncUserPreferences?.(pal, state.theme, state.customCollections);
  }
}

let _cascadeRunning = false;
let _cascadeTimers = [];
let _cascadeAnims = [];

function bounceFloatingIslands() {
  if (typeof document === 'undefined') return;
  let visibleIdx = 0;
  document.querySelectorAll('.island-group, .mobile-island').forEach((el) => {
    const r = el.getBoundingClientRect();
    if (r.width === 0 || r.height === 0) return;
    const delay = visibleIdx * 24;
    visibleIdx += 1;
    el._bounceAnim?.cancel?.();
    el._bounceAnim = el.animate(
      [
        { transform: 'scale(0.94) translateY(3px)' },
        { transform: 'scale(1.036) translateY(-2.5px)', offset: 0.45 },
        { transform: 'scale(1) translateY(0px)' }
      ],
      { duration: 420, delay, easing: 'cubic-bezier(0.34, 1.56, 0.64, 1)' }
    );
  });
  const bottomPill = document.querySelector('.mobile-bottom-pill');
  if (bottomPill) {
    const r = bottomPill.getBoundingClientRect();
    if (r.width > 0 && r.height > 0) {
      bottomPill._bounceAnim?.cancel?.();
      bottomPill._bounceAnim = bottomPill.animate(
        [
          { transform: 'translateX(-50%) scale(0.94) translateY(4px)' },
          { transform: 'translateX(-50%) scale(1.036) translateY(-2.5px)', offset: 0.45 },
          { transform: 'translateX(-50%) scale(1) translateY(0px)' }
        ],
        { duration: 420, delay: 32, easing: 'cubic-bezier(0.34, 1.56, 0.64, 1)' }
      );
    }
  }
}

function syncNavPillIndicators({ animate = false } = {}) {
  if (typeof document === 'undefined') return;
  const noAnim = !animate;
  const containers = Array.from(document.querySelectorAll('.nav-center-links, .mobile-bottom-pill'));

  // Batch Phase 1: Read all layout geometry upfront (prevents layout thrashing / forced reflow)
  const measurements = [];
  for (const container of containers) {
    const indicator = container.querySelector('.nav-pill-indicator');
    const activeBtn = container.querySelector('.nav-link-item.active');
    if (!indicator || !activeBtn) continue;
    const w = activeBtn.offsetWidth;
    const h = activeBtn.offsetHeight;
    if (w === 0 || h === 0) continue;
    measurements.push({
      container,
      indicator,
      x: activeBtn.offsetLeft,
      w,
      h,
      isInitialSnap: container.dataset.pillReady !== '1',
    });
  }

  // Batch Phase 2: Write geometry onto a single seamless capsule (zero DPR seams, zero cap gaps)
  for (const m of measurements) {
    if (m.indicator._pillSnapRaf) {
      cancelAnimationFrame(m.indicator._pillSnapRaf);
      m.indicator._pillSnapRaf = null;
    }
    const applyGeometry = () => {
      m.indicator.style.width = `${m.w}px`;
      m.indicator.style.height = `${m.h}px`;
      m.indicator.style.transform = `translate3d(${m.x}px, -50%, 0)`;
    };
    if (m.isInitialSnap || noAnim) {
      m.indicator.style.transition = 'none';
      applyGeometry();
      m.container.dataset.pillReady = '1';
      m.indicator._pillSnapRaf = requestAnimationFrame(() => {
        m.indicator._pillSnapRaf = null;
        m.indicator.style.transition = '';
      });
    } else {
      m.indicator.style.transition = '';
      applyGeometry();
    }
  }
}

function runCascadeThemeSwitch(triggerEl, updateFn) {
  if (typeof document === 'undefined' || !triggerEl) {
    updateFn();
    render();
    return;
  }
  // Cancel any in-flight cascade so rapid swatch/theme taps are cleanly interruptible
  _cascadeTimers.forEach((id) => clearTimeout(id));
  _cascadeTimers = [];
  _cascadeAnims.forEach((anim) => { try { anim?.cancel?.(); } catch {} });
  _cascadeAnims = [];
  _cascadeRunning = true;
  closeBentoContextMenu({ immediate: true });

  const bRect = triggerEl.getBoundingClientRect();
  const ox = bRect.left + bRect.width / 2;
  const oy = bRect.top + bRect.height / 2;

  const targets = document.querySelectorAll(
    '.island-group, .mobile-island, .stat-tile, .collection-card, .poster-grid-card, .seg-row, .settings-group, .vivid-search-capsule, .detail-drawer'
  );
  let maxDelay = 0;
  targets.forEach((el) => {
    const r = el.getBoundingClientRect();
    if (r.width === 0 || r.height === 0) return;
    const dist = Math.hypot((r.left + r.width / 2) - ox, (r.top + r.height / 2) - oy);
    const delay = Math.min(260, Math.round(dist * 0.28));
    if (delay > maxDelay) maxDelay = delay;
    const anim = el.animate(
      [
        { transform: 'scale(1) translateY(0px)', opacity: 1 },
        { transform: 'scale(0.93) translateY(6px)', opacity: 0.72, offset: 0.42 },
        { transform: 'scale(1.018) translateY(-2px)', opacity: 1, offset: 0.78 },
        { transform: 'scale(1) translateY(0px)', opacity: 1 }
      ],
      { duration: 420, delay, easing: 'cubic-bezier(0.34, 1.56, 0.64, 1)' }
    );
    _cascadeAnims.push(anim);
  });
  bounceFloatingIslands();

  _cascadeTimers.push(setTimeout(() => {
    updateFn();
    bounceFloatingIslands();
    document.querySelectorAll('.mini-phone-card[data-action="set-palette"]').forEach((card) => {
      const isActive = card.dataset.val === state.palette;
      card.classList.toggle('active', isActive);
      card.setAttribute('aria-pressed', isActive ? 'true' : 'false');
    });
    document.querySelectorAll('.filter-chip[data-action="set-theme"]').forEach((chip) => {
      const isActive = chip.dataset.val === state.theme;
      chip.classList.toggle('active', isActive);
      chip.setAttribute('aria-pressed', isActive ? 'true' : 'false');
    });
  }, 160));

  _cascadeTimers.push(setTimeout(() => {
    _cascadeRunning = false;
    _cascadeAnims = [];
    render();
  }, maxDelay + 430));
}

let _bentoReturnFocusEl = null;
let _modalFocusStack = [];
let _pendingModalReturn = null;

function cssEscapeVal(val) {
  if (typeof CSS !== 'undefined' && typeof CSS.escape === 'function') return CSS.escape(String(val));
  return String(val).replace(/["\\]/g, '\\$&');
}

function captureFocusDescriptor(el) {
  if (!el || typeof document === 'undefined' || el === document.body || el === document.documentElement) return null;
  const info = {
    id: el.id || null,
    selStart: null,
    selEnd: null,
    action: el.dataset?.action || null,
    val: el.dataset?.val ?? null,
    itemId: el.dataset?.id ?? el.dataset?.itemId ?? null,
    colId: el.dataset?.colId ?? null,
    idx: el.dataset?.idx ?? null,
    season: el.dataset?.season ?? null,
    ep: el.dataset?.ep ?? null,
    dropdown: el.dataset?.dropdown ?? null,
    nav: el.dataset?.nav || null,
    openItem: el.closest?.('[data-open-item]')?.dataset?.openItem || null,
    isCardOpen: el.classList?.contains('card-open-btn') || false,
    isRowOpen: el.classList?.contains('row-open-btn') || false,
    isCardMore: el.classList?.contains('card-more-btn') || false,
    selector: null,
  };
  try {
    if (typeof el.selectionStart === 'number') {
      info.selStart = el.selectionStart;
      info.selEnd = el.selectionEnd;
    }
  } catch {}
  if (info.id) {
    info.selector = `#${cssEscapeVal(info.id)}`;
  } else if (info.nav) {
    info.selector = `[data-nav="${cssEscapeVal(info.nav)}"]`;
  } else if (info.isCardMore && info.openItem) {
    info.selector = `[data-open-item="${cssEscapeVal(info.openItem)}"] .card-more-btn`;
  } else if ((info.isCardOpen || info.isRowOpen) && info.openItem) {
    info.selector = `[data-open-item="${cssEscapeVal(info.openItem)}"] ${info.isCardOpen ? '.card-open-btn' : '.row-open-btn'}`;
  } else if (info.action) {
    const tagPrefix = el.tagName ? el.tagName.toLowerCase() : '';
    let s = `${tagPrefix}[data-action="${cssEscapeVal(info.action)}"]`;
    if (info.val !== null) s += `[data-val="${cssEscapeVal(info.val)}"]`;
    if (info.itemId !== null && info.action !== 'quick-add-lib') s += `[data-id="${cssEscapeVal(info.itemId)}"]`;
    if (info.action === 'quick-add-lib' && info.itemId !== null) s += `[data-item-id="${cssEscapeVal(info.itemId)}"]`;
    if (info.colId !== null) s += `[data-col-id="${cssEscapeVal(info.colId)}"]`;
    if (info.idx !== null) s += `[data-idx="${cssEscapeVal(info.idx)}"]`;
    if (info.season !== null) s += `[data-season="${cssEscapeVal(info.season)}"]`;
    if (info.ep !== null) s += `[data-ep="${cssEscapeVal(info.ep)}"]`;
    if (info.dropdown !== null) s += `[data-dropdown="${cssEscapeVal(info.dropdown)}"]`;
    info.selector = s;
  }
  return info.selector ? info : null;
}

function restoreFocusDescriptor(desc) {
  if (!desc?.selector || typeof document === 'undefined') return false;
  const target = document.querySelector(desc.selector);
  if (!target || target.offsetParent === null && target.getClientRects?.().length === 0) return false;
  try {
    target.focus({ preventScroll: true });
    if (desc.selStart !== null && typeof target.setSelectionRange === 'function') {
      target.setSelectionRange(desc.selStart, desc.selEnd ?? desc.selStart);
    }
    return true;
  } catch {
    return false;
  }
}

function getFocusableElements(container) {
  if (!container) return [];
  return Array.from(
    container.querySelectorAll(
      'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'
    )
  ).filter((el) => {
    if (el.closest('[inert]') || el.closest('[aria-hidden="true"]')) return false;
    const style = typeof window !== 'undefined' ? window.getComputedStyle(el) : null;
    if (style && (style.display === 'none' || style.visibility === 'hidden')) return false;
    return el.getClientRects().length > 0;
  });
}

function getTopmostDialogInfo() {
  if (typeof document === 'undefined') return null;
  const bento = document.querySelector('#loopaBentoOverlay .loopa-bento-menu');
  if (bento) return { id: 'bento', el: bento };
  if (state.confirmDeleteColId) {
    const el = document.querySelector('[aria-labelledby="confirmDeleteColHeading"]');
    if (el) return { id: 'confirm-delete', el };
  }
  if (state.collectionPickerItem) {
    const el = document.querySelector('[aria-labelledby="colPickerHeading"]');
    if (el) return { id: 'col-picker', el };
  }
  if (state.detailItem) {
    const el = document.querySelector('.detail-drawer');
    if (el) return { id: 'detail', el };
  }
  if (state.quickAddType) {
    const el = document.querySelector('[aria-labelledby="quickAddHeading"]');
    if (el) return { id: 'quick-add', el };
  }
  if (state.tab === 'home' && state.activeStat !== null) {
    const el = document.querySelector('[aria-labelledby="statModalHeading"]');
    if (el) return { id: 'stat', el };
  }
  return null;
}

function setAppShellInert(inertVal) {
  if (typeof document === 'undefined') return;
  ['loopaHeader', 'loopaMainStage', 'loopaMobileBottomPill'].forEach((id) => {
    const el = document.getElementById(id);
    if (!el) return;
    if (inertVal) {
      el.setAttribute('inert', '');
      el.setAttribute('aria-hidden', 'true');
    } else {
      el.removeAttribute('inert');
      el.removeAttribute('aria-hidden');
    }
  });
}

function syncModalFocusAndInert(prevFocusDesc, prevActiveEl = null) {
  if (typeof document === 'undefined') return;
  const top = getTopmostDialogInfo();
  const prevTop = _modalFocusStack.length ? _modalFocusStack[_modalFocusStack.length - 1] : null;
  const prevId = prevTop ? prevTop.id : null;

  if (top) {
    setAppShellInert(true);
    if (top.id !== prevId) {
      const existingIdx = _modalFocusStack.findIndex((entry) => entry.id === top.id);
      if (existingIdx !== -1) {
        // Closing one or more stacked dialogs back to an already-open lower layer
        const popped = _modalFocusStack.splice(existingIdx + 1);
        const restoreEntry = popped[0];
        if (restoreEntry?.returnEl && restoreEntry.returnEl.isConnected && top.el.contains(restoreEntry.returnEl)) {
          try { restoreEntry.returnEl.focus({ preventScroll: true }); } catch {}
          if (document.activeElement === restoreEntry.returnEl) return true;
        }
        if (restoreEntry?.returnKey?.selector) {
          const target = top.el.querySelector(restoreEntry.returnKey.selector);
          if (target) {
            try { target.focus({ preventScroll: true }); } catch {}
            if (document.activeElement === target) return true;
          }
        }
      } else {
        // Opening a brand-new dialog layer (top-level or stacked)
        const seeded = _pendingModalReturn;
        _pendingModalReturn = null;
        const returnEl = seeded?.returnEl || (prevActiveEl && prevActiveEl !== document.body && prevActiveEl !== document.documentElement ? prevActiveEl : null);
        const returnKey = seeded?.returnKey || prevFocusDesc || null;
        _modalFocusStack.push({ id: top.id, returnEl, returnKey });
      }
      const preferred = top.id === 'quick-add'
        ? document.getElementById('quickAddTitleInput')
        : top.id === 'bento'
          ? top.el.querySelector('[role="menuitem"]')
          : null;
      const target = preferred || getFocusableElements(top.el)[0] || top.el.querySelector('h1, h2') || top.el;
      if (target) {
        if (!target.hasAttribute('tabindex') && /^H[1-6]|DIV|ASIDE$/.test(target.tagName)) {
          target.setAttribute('tabindex', '-1');
        }
        try { target.focus({ preventScroll: true }); } catch {}
      }
      return true;
    }
    // Same topmost dialog still open, but if focus fell out to <body> (e.g. a re-render
    // wiped an inner control), pull it safely back into the dialog after render() runs.
    return false;
  }

  // No active modal
  setAppShellInert(false);
  if (_modalFocusStack.length > 0) {
    const baseEntry = _modalFocusStack[0];
    _modalFocusStack = [];
    if (baseEntry?.returnEl && baseEntry.returnEl.isConnected) {
      try { baseEntry.returnEl.focus({ preventScroll: true }); return true; } catch {}
    }
    if (baseEntry?.returnKey && restoreFocusDescriptor(baseEntry.returnKey)) {
      return true;
    }
  }
  return false;
}

function closeBentoContextMenu({ restoreFocus = true, immediate = false, updateHistory = true } = {}) {
  const existing = document.getElementById('loopaBentoOverlay');
  if (!existing) return;
  cancelCloseTimer('bento');
  const finish = () => {
    if (existing.isConnected) existing.remove();
    if (updateHistory) syncHistoryState('replace');
    const ret = _bentoReturnFocusEl;
    _bentoReturnFocusEl = null;
    if (!restoreFocus) {
      const topIdx = _modalFocusStack.findIndex((e) => e.id === 'bento');
      if (topIdx !== -1) _modalFocusStack.splice(topIdx, 1);
      _pendingModalReturn = ret ? { returnEl: ret, returnKey: captureFocusDescriptor(ret) } : null;
      if (!getTopmostDialogInfo()) setAppShellInert(false);
      return;
    }
    syncModalFocusAndInert(null);
    if (ret && ret.isConnected) {
      try { ret.focus({ preventScroll: true }); } catch {}
    }
  };
  if (immediate || existing.dataset.closing === '1') {
    finish();
    return;
  }
  existing.dataset.closing = '1';
  existing.querySelector('.loopa-bento-backdrop')?.classList.add('closing');
  existing.querySelector('.loopa-bento-menu')?.classList.add('closing');
  scheduleClose('bento', 140, finish);
}

function openBentoContextMenu(cardEl, rawItem, triggerEl = null) {
  closeBentoContextMenu({ restoreFocus: false, immediate: true, updateHistory: false });
  if (!cardEl || !rawItem) return;
  _bentoReturnFocusEl = triggerEl || document.activeElement || cardEl.querySelector('.card-open-btn, .row-open-btn') || cardEl;

  const item = findCatalogMatch(rawItem) || rawItem;
  const inLib = Boolean(item.watchStatus && item.watchStatus !== 'none');
  const isWatched = item.watchStatus === 'completed';
  const total = totalEps(item);
  const watched = watchedEps(item);
  const rawScore = item.communityScore ?? item.score;
  const scoreBadge = item.userRating
    ? `★ ${item.userRating}/10`
    : (rawScore ? `★ ${Number(rawScore).toFixed(1)}` : '—');

  const overlay = document.createElement('div');
  overlay.id = 'loopaBentoOverlay';

  const backdrop = document.createElement('div');
  backdrop.className = 'loopa-bento-backdrop';
  backdrop.addEventListener('click', closeBentoContextMenu);
  backdrop.addEventListener('contextmenu', (ev) => {
    ev.preventDefault();
    closeBentoContextMenu();
  });

  const rect = cardEl.getBoundingClientRect();
  const menuWidth = Math.min(window.innerWidth * 0.88, 310);
  const gap = 14;
  const spaceRight = window.innerWidth - rect.right;
  const placeRight = spaceRight >= menuWidth + gap + 12;
  const left = placeRight
    ? rect.right + gap
    : Math.max(12, rect.left - menuWidth - gap);
  const top = Math.max(82, Math.min(window.innerHeight - 310, rect.top + 8));

  const menu = document.createElement('div');
  menu.className = 'loopa-bento-menu';
  menu.setAttribute('role', 'menu');
  menu.style.left = `${left}px`;
  menu.style.top = `${top}px`;
  menu.style.setProperty('--bento-dir', placeRight ? '-14px' : '14px');

  const header = document.createElement('div');
  header.className = 'loopa-bento-header';
  header.innerHTML = `
    <span class="loopa-bento-title">${esc(item.title || 'Untitled')}</span>
    <span class="loopa-bento-score">${esc(scoreBadge)}</span>
  `;
  menu.appendChild(header);

  const actions = [
    {
      icon: item.mediaType !== 'movie' && total > 0 && !isWatched ? 'add_circle' : 'task_alt',
      label: item.mediaType !== 'movie' && total > 0 && !isWatched
        ? `+1 Ep (${watched}/${total})`
        : (isWatched ? 'Mark Unwatched' : 'Mark Watched'),
      hero: true,
      run: () => {
        if (item.mediaType !== 'movie' && total > 0 && inLib && !isWatched) {
          incrementEp(item.id);
        } else {
          setItemWatched(rawItem, !isWatched);
          render();
        }
      },
    },
    {
      icon: 'star',
      label: item.userRating ? `Rate (★${item.userRating} → ${item.userRating >= 10 ? 5 : Math.min(10, item.userRating + 1)})` : 'Rate ★8',
      run: () => {
        const target = ensureInCatalog(rawItem, inLib ? item.watchStatus : 'plan_to_watch');
        const nextRating = target.userRating ? (target.userRating >= 10 ? 5 : target.userRating + 1) : 8;
        target.userRating = nextRating;
        target.updatedAt = Date.now();
        if (state.detailItem?.id === target.id) state.detailItem = target;
        adapter.saveCatalog(state.catalog, target);
        showToast(`Rated "${target.title}" ★ ${nextRating}/10`);
        render();
      },
    },
    {
      icon: 'folder_open',
      label: 'Collections',
      run: () => {
        state.collectionPickerItem = rawItem;
        state.collectionPickerMulti = true;
        state.pickerNewColOpen = false;
        state.pickerNewColName = '';
        render();
      },
    },
    {
      icon: 'info',
      label: 'View Details',
      run: () => {
        captureMorphOrigin(cardEl);
        openDetailSheet(rawItem);
      },
    },
    {
      icon: inLib ? 'delete' : 'add',
      label: inLib ? 'Remove' : 'Add to Library',
      danger: inLib,
      run: () => {
        if (inLib) {
          const existing = findCatalogMatch(item.id);
          if (existing) {
            existing.watchStatus = 'none';
            state.catalog = state.catalog.filter((m) => m.id !== existing.id);
            adapter.saveCatalogLocalOnly(state.catalog);
            adapter.removeMediaItem(existing);
            if (state.detailItem?.id === existing.id) state.detailItem.watchStatus = 'none';
            showToast(`Removed "${existing.title}"`);
            render();
          }
        } else {
          const added = ensureInCatalog(rawItem, 'plan_to_watch');
          adapter.saveCatalog(state.catalog, added);
          showToast(`Added "${added.title}" to Library`);
          render();
        }
      },
    },
  ];

  actions.forEach((act, idx) => {
    const tile = document.createElement('button');
    tile.type = 'button';
    tile.setAttribute('role', 'menuitem');
    tile.className = `loopa-bento-tile ${act.hero ? 'is-hero' : ''} ${act.danger ? 'is-danger' : ''}`;
    tile.dataset.bentoIdx = String(idx);
    tile.innerHTML = `<span class="material-symbols-rounded" aria-hidden="true" style="font-size:19px;">${act.icon}</span><span>${esc(act.label)}</span>`;
    tile.addEventListener('click', () => {
      closeBentoContextMenu({ restoreFocus: false });
      act.run();
      if (_pendingModalReturn && !getTopmostDialogInfo()) {
        const ret = _pendingModalReturn.returnEl;
        _pendingModalReturn = null;
        if (ret && ret.isConnected) {
          try { ret.focus({ preventScroll: true }); } catch {}
        }
      }
    });
    menu.appendChild(tile);
  });

  menu.addEventListener('keydown', (ev) => {
    const items = Array.from(menu.querySelectorAll('[role="menuitem"]'));
    if (!items.length) return;
    const cur = items.indexOf(document.activeElement);
    let next = -1;
    if (ev.key === 'ArrowDown') next = cur < 0 ? 0 : (cur + 2 < items.length ? cur + 2 : cur % 2);
    else if (ev.key === 'ArrowUp') next = cur < 0 ? 0 : (cur - 2 >= 0 ? cur - 2 : items.length - 1 - ((items.length - 1 - cur) % 2));
    else if (ev.key === 'ArrowRight') next = cur < 0 ? 0 : (cur + 1) % items.length;
    else if (ev.key === 'ArrowLeft') next = cur < 0 ? 0 : (cur - 1 + items.length) % items.length;
    else if (ev.key === 'Home') next = 0;
    else if (ev.key === 'End') next = items.length - 1;
    if (next >= 0) {
      ev.preventDefault();
      items[next]?.focus();
    }
  });

  overlay.appendChild(backdrop);
  overlay.appendChild(menu);
  document.body.appendChild(overlay);
  syncHistoryState('push', { overlay: 'bento' });
  syncModalFocusAndInert(null);
}

function showToast(msg) {
  state.toast = msg;
  clearTimeout(_toastTimer);
  clearTimeout(_toastHideTimer);
  let existing = document.getElementById('loopaToast');
  if (existing) {
    existing.textContent = msg;
    existing.classList.remove('hiding');
    if (msg) {
      // Ensure transition triggers cleanly
      void existing.offsetHeight;
      existing.classList.add('visible');
    } else {
      existing.classList.remove('visible');
    }
  } else {
    render();
    existing = document.getElementById('loopaToast');
    if (existing && msg) {
      requestAnimationFrame(() => existing.classList.add('visible'));
    }
  }
  if (msg) {
    _toastTimer = setTimeout(() => {
      state.toast = '';
      const el = document.getElementById('loopaToast');
      if (el) {
        el.classList.remove('visible');
        el.classList.add('hiding');
        _toastHideTimer = setTimeout(() => el.classList.remove('hiding'), 190);
      }
    }, 2400);
  }
}

function totalEps(item) {
  const fromSeasons = (item.seasons || []).reduce((acc, s) => acc + (s.episodes?.length || 0), 0);
  return Math.max(fromSeasons, Number(item.totalEpisodes) || 0);
}

function watchedEps(item) {
  return (item.seasons || []).reduce((acc, s) => acc + (s.episodes || []).filter((e) => e.watched).length, 0);
}

function currentSeasonProgress(item) {
  const seasons = item.seasons || [];
  if (seasons.length === 0) {
    return { seasonNumber: 1, watched: 0, total: Number(item.totalEpisodes) || 0 };
  }
  const active = seasons.find((s) => (s.episodes || []).some((e) => !e.watched)) || seasons[seasons.length - 1];
  const watched = (active.episodes || []).filter((e) => e.watched).length;
  return { seasonNumber: active.seasonNumber, watched, total: (active.episodes || []).length };
}

function progressFrac(item) {
  if (item.mediaType === 'movie') {
    return item.watchStatus === 'completed' ? 1 : item.watchStatus === 'watching' ? 0.35 : 0;
  }
  const total = totalEps(item);
  return total ? Math.min(1, watchedEps(item) / total) : 0;
}

function todayIsoDate() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function findCatalogMatch(itemOrId) {
  if (!itemOrId) return null;
  if (typeof itemOrId === 'string') {
    return state.catalog.find((m) => m.id === itemOrId) || null;
  }
  return state.catalog.find(
    (m) => m.id === itemOrId.id || (m.numericId && itemOrId.numericId && m.numericId === itemOrId.numericId && m.mediaType === itemOrId.mediaType)
  ) || null;
}

function normalizeToCatalogItem(raw, defaultStatus = 'none') {
  const mType = (raw.mediaType || raw.media_type || 'movie').toLowerCase();
  const numId = Number(raw.numericId || raw.id) || Math.abs(String(raw.id || raw.title).split('').reduce((a, b) => ((a << 5) - a + b.charCodeAt(0)) | 0, 0));
  const id = String(raw.id || '').includes('_') ? raw.id : `${mType}_${numId}`;
  const existing = findCatalogMatch({ id, numericId: numId, mediaType: mType });
  if (existing) {
    return {
      ...existing,
      poster: cleanImageUrl(raw.posterUrl || raw.poster) || cleanImageUrl(existing.poster),
      backdrop: cleanImageUrl(raw.backdropUrl || raw.backdrop) || cleanImageUrl(existing.backdrop),
      aiReason: raw.aiReason || raw.reasoning || existing.aiReason,
    };
  }

  const rawPoster = cleanImageUrl(raw.posterUrl || raw.poster);
  const poster = (rawPoster && root.API?.upgradePoster?.(rawPoster)) || rawPoster || '';

  return {
    id,
    numericId: numId,
    provider: raw.provider || (mType === 'anime' ? 'anilist' : 'tmdb'),
    title: raw.title || 'Untitled',
    mediaType: mType,
    releaseYear: parseInt(raw.releaseYear || raw.year || '2024', 10) || 2024,
    creator: (() => {
      const candidate = String(raw.creator || raw.directorStudio || '').trim();
      const lower = candidate.toLowerCase();
      if (!candidate || ['tmdb', 'anilist', 'jikan', 'kitsu', 'mal'].includes(lower)) return '';
      return candidate;
    })(),
    genres: Array.isArray(raw.genres) && raw.genres.length ? raw.genres : (raw.genre ? [raw.genre] : [mType.toUpperCase()]),
    synopsis: raw.synopsis || raw.aiReason || raw.reasoning || 'Tracked in your Loopa library.',
    runtimeMinutes: parseInt(String(raw.runtimeMinutes || raw.runtime || (mType === 'movie' ? 120 : mType === 'anime' ? 24 : 45)).replace(/\D/g, ''), 10) || 45,
    communityScore: Number(raw.communityScore ?? raw.score) || 8.0,
    userRating: raw.userRating ?? null,
    watchStatus: raw.watchStatus || defaultStatus,
    seasons: Array.isArray(raw.seasons) ? raw.seasons : [],
    totalSeasons: Number(raw.totalSeasons) || (mType === 'movie' ? 0 : 1),
    totalEpisodes: Number(raw.totalEpisodes) || 0,
    personalNotes: raw.personalNotes || '',
    diaryDate: raw.diaryDate || '',
    poster,
    backdrop: cleanImageUrl(raw.backdropUrl || raw.backdrop) || poster,
    aiMatchPercent: raw.aiMatchPercent || (raw.isAiMatch ? 96 : 90),
    aiReasoning: raw.aiReason || raw.reasoning || raw.aiReasoning || '',
    vibeTags: raw.vibeTags || [],
    updatedAt: Date.now(),
  };
}

function ensureInCatalog(rawItem, statusIfNew = 'plan_to_watch') {
  const existing = findCatalogMatch(rawItem);
  if (existing) {
    if (existing.watchStatus === 'none' && statusIfNew !== 'none') {
      existing.watchStatus = statusIfNew;
      existing.updatedAt = Date.now();
    }
    return existing;
  }
  const fresh = normalizeToCatalogItem(rawItem, statusIfNew);
  state.catalog.unshift(fresh);
  return fresh;
}

function setItemWatched(rawItem, isWatched) {
  if (!rawItem) return null;
  if (isWatched) {
    const item = ensureInCatalog(rawItem, 'completed');
    item.watchStatus = 'completed';
    if (!item.diaryDate) item.diaryDate = todayIsoDate();
    item.updatedAt = Date.now();
    if (state.detailItem?.id === item.id) state.detailItem = item;
    adapter.saveCatalog(state.catalog, item);
    showToast(`Marked "${item.title}" as Watched`);
    return item;
  }
  const existing = findCatalogMatch(rawItem);
  if (existing) {
    existing.watchStatus = watchedEps(existing) > 0 ? 'watching' : 'plan_to_watch';
    existing.updatedAt = Date.now();
    if (state.detailItem?.id === existing.id) state.detailItem = existing;
    adapter.saveCatalog(state.catalog, existing);
    showToast(`Marked "${existing.title}" as Not Watched`);
    return existing;
  }
  if (state.detailItem?.id === rawItem.id) {
    state.detailItem.watchStatus = 'none';
  }
  showToast(`Marked "${rawItem.title}" as Not Watched`);
  return rawItem;
}

function incrementEp(id) {
  const item = findCatalogMatch(id);
  if (!item) return;

  if (item.mediaType === 'movie') {
    setItemWatched(item, item.watchStatus !== 'completed');
    render();
    return;
  }

  if (!item.seasons || item.seasons.length === 0) {
    const count = Math.max(1, Number(item.totalEpisodes) || 6);
    item.seasons = [{
      seasonNumber: 1,
      episodes: Array.from({ length: count }, (_, idx) => ({
        number: idx + 1,
        title: `Episode ${idx + 1}`,
        runtime: item.runtimeMinutes || 24,
        synopsis: `Season 1 · Episode ${idx + 1}`,
        watched: false,
      })),
    }];
  }

  const prevWatchedCount = watchedEps(item);
  const totBefore = totalEps(item);
  const prevFrac = totBefore > 0 ? Math.min(1, prevWatchedCount / totBefore) : 0;

  let loggedSeason = 1;
  let loggedEp = null;
  for (const s of item.seasons) {
    const unwatched = (s.episodes || []).find((ep) => !ep.watched);
    if (unwatched) {
      unwatched.watched = true;
      loggedSeason = s.seasonNumber;
      loggedEp = unwatched.number;
      break;
    }
  }

  const nextWatchedCount = watchedEps(item);
  const totAfter = totalEps(item);
  const nextFrac = totAfter > 0 ? Math.min(1, nextWatchedCount / totAfter) : 0;
  _lastEpAnim = { id: item.id, prevFrac, nextFrac, ts: Date.now() };

  if (loggedEp !== null) {
    if (totAfter > 0 && nextWatchedCount >= totAfter) {
      item.watchStatus = 'completed';
      if (!item.diaryDate) item.diaryDate = todayIsoDate();
    } else if (item.watchStatus === 'plan_to_watch' || item.watchStatus === 'none') {
      item.watchStatus = 'watching';
    }
    item.updatedAt = Date.now();
    adapter.syncEpisodeToggle(item, loggedSeason, loggedEp, true);
    adapter.saveCatalog(state.catalog, item);
    showToast(`Logged S${String(loggedSeason).padStart(2, '0')} · E${String(loggedEp).padStart(2, '0')} of ${item.title}`);
  } else {
    item.watchStatus = 'completed';
    if (!item.diaryDate) item.diaryDate = todayIsoDate();
    item.updatedAt = Date.now();
    adapter.saveCatalog(state.catalog, item);
    showToast(`Completed ${item.title}!`);
  }

  if (state.detailItem?.id === item.id) {
    state.detailItem = item;
  }
  render();

  // Animate compositor scaleX progress fill + digit roll + button bump after DOM update
  if (typeof document !== 'undefined') {
    const animInfo = _lastEpAnim;
    if (animInfo && animInfo.id === item.id) {
      document.querySelectorAll(`.ep-progress-fill[data-progress-id="${cssEscapeVal(item.id)}"]`).forEach((bar) => {
        if (typeof bar.animate === 'function') {
          bar.animate(
            [
              { transform: `scaleX(${animInfo.prevFrac.toFixed(4)})` },
              { transform: `scaleX(${animInfo.nextFrac.toFixed(4)})` },
            ],
            { duration: 360, easing: 'cubic-bezier(0.22, 1.24, 0.36, 1)' }
          );
        }
      });
      document.querySelectorAll(`.tap-advance-btn[data-id="${cssEscapeVal(item.id)}"], .pill-toggle-btn[data-action="inc-ep"][data-id="${cssEscapeVal(item.id)}"]`).forEach((btn) => {
        btn.classList.remove('ep-bump');
        void btn.offsetWidth;
        btn.classList.add('ep-bump');
      });
    }
  }
}

function toggleEpisodeWatched(itemId, seasonNum, epNum) {
  const item = findCatalogMatch(itemId) || state.detailItem;
  if (!item) return;
  const season = (item.seasons || []).find((s) => s.seasonNumber === seasonNum);
  const ep = season?.episodes?.find((e) => e.number === epNum);
  if (!ep) return;

  ep.watched = !ep.watched;
  if (!findCatalogMatch(item)) {
    item.watchStatus = 'watching';
    state.catalog.unshift(item);
  } else if (item.watchStatus === 'none' || item.watchStatus === 'plan_to_watch') {
    item.watchStatus = 'watching';
  }
  if (totalEps(item) > 0 && watchedEps(item) >= totalEps(item)) {
    item.watchStatus = 'completed';
    if (!item.diaryDate) item.diaryDate = todayIsoDate();
  } else if (item.watchStatus === 'completed') {
    item.watchStatus = 'watching';
  }
  item.updatedAt = Date.now();
  adapter.syncEpisodeToggle(item, seasonNum, epNum, ep.watched);
  adapter.saveCatalog(state.catalog, item);
  if (state.detailItem?.id === item.id) state.detailItem = item;
  render();
}

function markSeasonWatched(itemId, seasonNum) {
  const item = findCatalogMatch(itemId) || state.detailItem;
  if (!item) return;
  const season = (item.seasons || []).find((s) => s.seasonNumber === seasonNum);
  if (!season) return;

  if (!findCatalogMatch(item)) {
    item.watchStatus = 'watching';
    state.catalog.unshift(item);
  }
  (season.episodes || []).forEach((ep) => { ep.watched = true; });
  if (totalEps(item) > 0 && watchedEps(item) >= totalEps(item)) {
    item.watchStatus = 'completed';
    if (!item.diaryDate) item.diaryDate = todayIsoDate();
  } else if (item.watchStatus === 'none' || item.watchStatus === 'plan_to_watch') {
    item.watchStatus = 'watching';
  }
  item.updatedAt = Date.now();
  adapter.saveCatalog(state.catalog, item);
  showToast(`Marked Season ${seasonNum} watched`);
  render();
}

// ============================================================================
// Visual Collections Resolution & Auto-Categorization
// ============================================================================

const DEFAULT_COLLECTION_IDS = new Set(['col_movies', 'col_series', 'col_animes']);

function hasUserCreatedCollections() {
  return (state.customCollections || []).some((c) => !DEFAULT_COLLECTION_IDS.has(c.id));
}

function defaultCollectionIdForMediaType(mediaType) {
  const mType = String(mediaType || 'movie').toLowerCase();
  if (mType === 'movie') return 'col_movies';
  if (mType === 'tv') return 'col_series';
  if (mType === 'anime') return 'col_animes';
  return null;
}

function getAllCollections() {
  return (state.customCollections || []).map((col, idx) => ({
    ...col,
    isCustom: true,
    accentIndex: Number.isFinite(Number(col.accentIndex)) ? Number(col.accentIndex) : (idx % 5),
    items: (col.mediaIds || []).map((mid) => findCatalogMatch(mid)).filter(Boolean),
  }));
}

function linkItemToCollection(collectionId, item) {
  if (!collectionId || !item) return { col: null, alreadyPresent: false };
  const col = state.customCollections.find((c) => c.id === collectionId) || null;
  if (!col) return { col: null, alreadyPresent: false };
  if (!Array.isArray(col.mediaIds)) col.mediaIds = [];
  const alreadyPresent = col.mediaIds.includes(item.id);
  if (!alreadyPresent) {
    col.mediaIds.unshift(item.id);
    col.updatedAtMillis = Math.max(Date.now(), (col.updatedAtMillis || 0) + 1);
    if (typeof adapter.toggleMediaInCollection === 'function') {
      adapter.toggleMediaInCollection(col, item.id, state.customCollections);
    } else {
      adapter.saveCustomCollections(state.customCollections);
    }
  }
  return { col, alreadyPresent };
}

function addItemToCollection(collectionId, rawItem, defaultStatus = 'plan_to_watch') {
  const item = ensureInCatalog(rawItem, defaultStatus);
  adapter.saveCatalog(state.catalog, item);
  const { col, alreadyPresent } = linkItemToCollection(collectionId, item);
  return { item, col, alreadyPresent };
}

function handleQuickAddFromSearch(rawItem) {
  if (!rawItem) return;
  if (hasUserCreatedCollections()) {
    state.collectionPickerItem = rawItem;
    state.collectionPickerMulti = false;
    state.pickerNewColOpen = false;
    state.pickerNewColName = '';
    render();
    return;
  }
  const autoColId = defaultCollectionIdForMediaType(rawItem.mediaType);
  const hasAutoCol = autoColId && state.customCollections.some((c) => c.id === autoColId);
  const { item, col, alreadyPresent } = addItemToCollection(hasAutoCol ? autoColId : null, rawItem, 'plan_to_watch');
  if (col) {
    showToast(alreadyPresent ? `"${item.title}" is already in ${col.name}` : `Added "${item.title}" to ${col.name}`);
  } else {
    showToast(`Added "${item.title}" to Library`);
  }
  updateSearchRegionIfActive();
}

function toggleMediaInCollection(collectionId, rawItem) {
  const col = state.customCollections.find((c) => c.id === collectionId);
  if (!col) return;
  const item = ensureInCatalog(rawItem, 'plan_to_watch');
  if (!Array.isArray(col.mediaIds)) col.mediaIds = [];
  const exists = col.mediaIds.includes(item.id);
  if (exists) {
    col.mediaIds = col.mediaIds.filter((id) => id !== item.id);
    showToast(`Removed from ${col.name}`);
  } else {
    col.mediaIds.unshift(item.id);
    showToast(`Added to ${col.name}`);
  }
  col.updatedAtMillis = Math.max(Date.now(), (col.updatedAtMillis || 0) + 1);
  adapter.saveCatalog(state.catalog, item);
  if (typeof adapter.toggleMediaInCollection === 'function') {
    adapter.toggleMediaInCollection(col, item.id, state.customCollections);
  } else {
    adapter.saveCustomCollections(state.customCollections);
  }
  render();
}

function createCustomCollection(name, emoji = DEFAULT_COLLECTION_ICON, accentIndex = 0) {
  const trimmed = String(name || '').trim();
  if (!trimmed) return null;
  const fresh = {
    id: `col_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
    name: trimmed,
    emoji: normalizeCollectionIcon(emoji),
    accentIndex: Number(accentIndex) % 5,
    mediaIds: [],
    updatedAtMillis: Date.now(),
  };
  state.customCollections.push(fresh);
  if (state.user && state.collectionsUserCleared) {
    state.collectionsUserCleared = false;
    root.SBAuth?.updateUserMetadata?.({ collections_user_cleared: false }).catch(() => {});
  }
  if (typeof adapter.createCollection === 'function') {
    adapter.createCollection(fresh, state.customCollections);
  } else {
    adapter.saveCustomCollections(state.customCollections);
  }
  return fresh;
}

// ============================================================================
// Async Data Loaders (Detail Sheet, Search, Personalized AI Recs, Trending)
// ============================================================================

async function openDetailSheet(rawItem) {
  const existing = findCatalogMatch(rawItem);
  const item = existing ? { ...existing, ...rawItem, id: existing.id, watchStatus: existing.watchStatus, userRating: existing.userRating, personalNotes: existing.personalNotes, diaryDate: existing.diaryDate, seasons: existing.seasons?.length ? existing.seasons : (rawItem.seasons || []) } : normalizeToCatalogItem(rawItem, 'none');

  state.detailItem = item;
  state.detailAnimateOpen = true;
  state.detailSeason = item.seasons?.[0]?.seasonNumber || 1;
  state.detailEpisodesExpanded = false;
  state.detailCast = [];
  state.detailHydrating = Boolean(item.numericId && item.provider !== 'ai' && item.provider !== 'custom');
  state.detailPickerOpen = false;
  cancelCloseTimer('detail');
  _navToken += 1;
  syncHistoryState('push');
  render();
  state.detailAnimateOpen = false;

  const numId = item.numericId;
  if (!numId || !root.API || item.provider === 'custom') return;

  try {
    const [fullRes, creditsRes] = await Promise.allSettled([
      root.API.fetchDetails(numId, item.mediaType, item.provider),
      item.provider === 'tmdb' || item.mediaType !== 'anime' ? root.API.fetchCredits(numId, item.mediaType) : Promise.resolve([]),
    ]);

    if (state.detailItem?.id !== item.id) return;

    if (fullRes.status === 'fulfilled' && fullRes.value) {
      const f = fullRes.value;
      if (f.title) item.title = f.title;
      if (f.creator) item.creator = f.creator;
      if (f.synopsis && f.synopsis !== 'No synopsis available.') item.synopsis = f.synopsis;
      if (Array.isArray(f.genres) && f.genres.length) item.genres = f.genres;
      if (f.posterUrl) item.poster = root.API.upgradePoster(f.posterUrl) || f.posterUrl;
      if (f.backdropUrl) item.backdrop = f.backdropUrl;
      if (f.score) item.communityScore = f.score;
      if (f.year) item.releaseYear = parseInt(f.year, 10) || item.releaseYear;
      if (f.runtime) item.runtimeMinutes = parseInt(String(f.runtime).replace(/\D/g, ''), 10) || item.runtimeMinutes;
      if (f.totalSeasons) item.totalSeasons = f.totalSeasons;
      if (f.totalEpisodes) item.totalEpisodes = f.totalEpisodes;
      if (f.provider) item.provider = f.provider;
    }

    if (creditsRes.status === 'fulfilled' && Array.isArray(creditsRes.value)) {
      state.detailCast = creditsRes.value;
    }

    state.detailHydrating = false;
    render();

    if (item.mediaType !== 'movie') {
      await loadSeasonForDetail(item, state.detailSeason);
    }
  } catch {
    state.detailHydrating = false;
    render();
  }
}

async function loadSeasonForDetail(item, seasonNumber) {
  state.detailSeason = seasonNumber;
  if (!item || item.mediaType === 'movie') return;

  const existingSeason = (item.seasons || []).find((s) => s.seasonNumber === seasonNumber);
  const alreadyFetched = existingSeason && (existingSeason._hydrated || item.provider === 'custom');
  if (alreadyFetched || item.provider === 'custom') {
    render();
    return;
  }

  state.detailSeasonLoading = true;
  render();

  try {
    const eps = await root.API.fetchSeasonEpisodes(
      item.numericId,
      item.mediaType,
      item.provider,
      seasonNumber,
      existingSeason?.episodes?.length || item.totalEpisodes || 12
    );
    if (state.detailItem?.id !== item.id) return;

    if (Array.isArray(eps) && eps.length > 0) {
      const prevWatched = new Set(
        (existingSeason?.episodes || []).filter((e) => e.watched).map((e) => e.number)
      );
      const mergedEps = eps.map((ep) => ({
        ...ep,
        watched: prevWatched.has(ep.number),
      }));
      if (!Array.isArray(item.seasons)) item.seasons = [];
      const sIdx = item.seasons.findIndex((s) => s.seasonNumber === seasonNumber);
      if (sIdx >= 0) {
        item.seasons[sIdx] = { seasonNumber, episodes: mergedEps, _hydrated: true };
      } else {
        item.seasons.push({ seasonNumber, episodes: mergedEps, _hydrated: true });
        item.seasons.sort((a, b) => a.seasonNumber - b.seasonNumber);
      }
      const catMatch = findCatalogMatch(item);
      if (catMatch) {
        catMatch.seasons = item.seasons;
        adapter.saveCatalogLocalOnly(state.catalog);
      }
    }
  } catch {}
  state.detailSeasonLoading = false;
  render();
}

const BUILTIN_CURATED_PICKS = [
  { id: 'curated_dune2', provider: 'tmdb', numericId: 693134, mediaType: 'movie', title: 'Dune: Part Two', releaseYear: 2024, communityScore: 8.3, poster: './assets/fallback-odyssey.webp?v=31', aiReasoning: 'Grand desert sci-fi epic with sweeping cinematography.' },
  { id: 'curated_severance', provider: 'tmdb', numericId: 95396, mediaType: 'tv', title: 'Severance', releaseYear: 2022, communityScore: 8.7, poster: './assets/fallback-thriller.webp?v=31', aiReasoning: 'Mind-bending workplace mystery thriller.' },
  { id: 'curated_frieren', provider: 'anilist', numericId: 154587, mediaType: 'anime', title: 'Frieren: Beyond Journey\'s End', releaseYear: 2023, communityScore: 9.1, poster: './assets/fallback-anime.webp?v=31', aiReasoning: 'Cozy bittersweet fantasy journey.' },
  { id: 'curated_bladerunner', provider: 'tmdb', numericId: 335984, mediaType: 'movie', title: 'Blade Runner 2049', releaseYear: 2017, communityScore: 8.0, poster: './assets/fallback-synthwave.webp?v=31', aiReasoning: 'Dystopian neon city with synthwave rain.' },
  { id: 'curated_aot', provider: 'anilist', numericId: 16498, mediaType: 'anime', title: 'Attack on Titan', releaseYear: 2013, communityScore: 8.9, poster: './assets/fallback-anime.webp?v=31', aiReasoning: 'High-stakes dark fantasy action epic.' },
  { id: 'curated_dark', provider: 'tmdb', numericId: 70523, mediaType: 'tv', title: 'Dark', releaseYear: 2017, communityScore: 8.7, poster: './assets/fallback-thriller.webp?v=31', aiReasoning: 'Atmospheric time-looping mystery series.' },
  { id: 'curated_spirited', provider: 'anilist', numericId: 199, mediaType: 'anime', title: 'Spirited Away', releaseYear: 2001, communityScore: 8.6, poster: './assets/fallback-anime.webp?v=31', aiReasoning: 'Dreamlike animated masterpiece.' },
  { id: 'curated_interstellar', provider: 'tmdb', numericId: 157336, mediaType: 'movie', title: 'Interstellar', releaseYear: 2014, communityScore: 8.4, poster: './assets/fallback-odyssey.webp?v=31', aiReasoning: 'Emotional deep-space odyssey.' },
];

function getLocalFallbackRecommendations() {
  const dislikedSet = new Set((state.dislikedTitles || []).map((t) => String(t).toLowerCase()));
  const guestPool = adapter.getGuestCatalog ? adapter.getGuestCatalog() : [];
  const combined = [...guestPool, ...(state.trendingFeed || []), ...BUILTIN_CURATED_PICKS];
  const seen = new Set();
  const picks = [];
  for (const raw of combined) {
    const item = normalizeToCatalogItem(raw, 'none');
    const key = String(item.title || '').toLowerCase();
    if (!key || seen.has(key) || dislikedSet.has(key)) continue;
    seen.add(key);
    if (!item.aiReasoning) {
      item.aiReasoning = 'Curated pick matching your visual collection tastes.';
    }
    picks.push(item);
    if (picks.length >= 8) break;
  }
  return picks;
}

async function fetchPersonalizedRecommendations(force = false) {
  if (state.personalizedLoading || (state.personalizedLoaded && !force)) return;

  if (!force && state.personalizedRecs.length === 0) {
    state.personalizedRecs = getLocalFallbackRecommendations();
  }

  state.personalizedLoading = state.personalizedRecs.length === 0;
  state.personalizedError = '';
  updateSearchRegionIfActive();

  try {
    if (!root.API?.getPersonalizedRecommendations) {
      state.personalizedRecs = getLocalFallbackRecommendations();
      state.personalizedLoaded = true;
      return;
    }
    const tracked = state.catalog.filter((i) => i.watchStatus !== 'none');
    const history = tracked.length > 0 ? tracked : state.catalog;
    const recs = await Promise.race([
      root.API.getPersonalizedRecommendations({
        history,
        likedTitles: state.likedTitles,
        dislikedTitles: state.dislikedTitles,
      }),
      new Promise((_, reject) => setTimeout(() => reject(new Error('Recommendation timeout')), 5000)),
    ]);
    const normalized = Array.isArray(recs) ? recs.map((r) => normalizeToCatalogItem(r, 'none')) : [];
    if (normalized.length > 0) {
      state.personalizedRecs = normalized.slice(0, 8);
    } else if (state.personalizedRecs.length === 0) {
      state.personalizedRecs = getLocalFallbackRecommendations();
    }
    state.personalizedLoaded = true;
  } catch {
    if (state.personalizedRecs.length === 0) {
      state.personalizedRecs = getLocalFallbackRecommendations();
    }
    state.personalizedError = state.personalizedRecs.length === 0 ? 'Unable to load AI recommendations right now.' : '';
    state.personalizedLoaded = state.personalizedRecs.length > 0;
  } finally {
    state.personalizedLoading = false;
    updateSearchRegionIfActive();
  }
}

async function fetchTrendingIfNeeded() {
  if (state.trendingLoaded || !root.API?.fetchTrending) return;
  state.trendingLoaded = true;
  try {
    const items = await root.API.fetchTrending();
    state.trendingFeed = (items || []).slice(0, 12).map((r) => normalizeToCatalogItem(r, 'none'));
    updateSearchRegionIfActive();
  } catch {}
}

async function executeLiveSearch(queryOverride = null) {
  const q = (queryOverride !== null ? queryOverride : state.searchQuery).trim();
  if (!q) {
    state.searchResults = [];
    state.searchExecutedQuery = '';
    state.searchLoading = false;
    state.searchError = '';
    updateSearchRegionIfActive();
    return;
  }

  if (_searchAbort) _searchAbort.abort();
  _searchAbort = new AbortController();
  const signal = _searchAbort.signal;
  const seq = ++_searchSeq;

  state.searchExecutedQuery = q;
  state.searchLoading = true;
  state.searchError = '';
  updateSearchRegionIfActive();

  try {
    if (state.searchMode === 'ai') {
      const matches = await adapter.semanticVibeSearch(
        state.catalog,
        q,
        state.searchFilter === 'all' ? null : state.searchFilter,
        signal
      );
      if (seq !== _searchSeq) return;
      state.searchResults = (matches || []).slice(0, 8).map((m) => ({
        ...normalizeToCatalogItem(m.item, 'none'),
        aiReason: m.reasoning || m.item.aiReason || m.item.aiReasoning,
        aiMatchPercent: m.matchPercent,
        isAiMatch: true,
      }));
    } else {
      const raw = await root.API.searchFast(q, signal);
      if (seq !== _searchSeq) return;
      state.searchResults = (raw || []).map((r) => normalizeToCatalogItem(r, 'none'));
    }
  } catch (e) {
    if (e?.name === 'AbortError') return;
    if (seq !== _searchSeq) return;
    state.searchError = e?.message || 'Search failed. Please check your connection.';
    state.searchResults = [];
  } finally {
    if (seq === _searchSeq) {
      state.searchLoading = false;
      updateSearchRegionIfActive();
    }
  }
}

function updateSearchRegionIfActive() {
  const region = document.getElementById('searchResultsRegion');
  const liveStatus = document.getElementById('searchLiveStatus');
  if (region && state.tab === 'search') {
    region.innerHTML = renderSearchResultsBody();
    bindActionEvents(region);
    if (liveStatus) {
      const q = state.searchQuery.trim();
      const filteredCount = state.searchFilter === 'all'
        ? state.searchResults.length
        : state.searchResults.filter((i) => i.mediaType === state.searchFilter).length;
      if (!q) liveStatus.textContent = '';
      else if (state.searchLoading) liveStatus.textContent = 'Searching…';
      else if (state.searchError) liveStatus.textContent = `Search error: ${state.searchError}`;
      else liveStatus.textContent = `${filteredCount} ${filteredCount === 1 ? 'match' : 'matches'} found for ${q}`;
    }
  } else {
    render();
  }
}

// ============================================================================
// Rendering: Reusable Card Builders
// ============================================================================

function renderMediaGridCard(rawItem, options = {}) {
  const item = findCatalogMatch(rawItem) || rawItem;
  const inLib = item.watchStatus && item.watchStatus !== 'none';
  const isWatched = item.watchStatus === 'completed';
  const showAiReason = Boolean(options.showAiReason);
  const showLikeDislike = options.showLikeDislike;
  const isLiked = showLikeDislike && state.likedTitles.includes(item.title);
  const showCollectionRemove = options.collectionId && options.isCustomCollection;
  const frac = progressFrac(item);
  const posterUrl = cleanImageUrl(item.poster);

  return `
    <article class="poster-grid-card" data-open-item="${esc(item.id)}" data-item-json="${esc(JSON.stringify({
      id: item.id,
      numericId: item.numericId,
      provider: item.provider,
      title: item.title,
      mediaType: item.mediaType,
      releaseYear: item.releaseYear,
      posterUrl,
      backdropUrl: cleanImageUrl(item.backdrop),
      score: item.communityScore,
      aiReason: item.aiReason || item.aiReasoning,
      genres: item.genres,
    }))}">
      <div class="card-poster-wrap">
        <button type="button" class="card-open-btn" data-open-trigger aria-label="Open details for ${esc(item.title)}">
          <div class="poster-2x3 ${state.duotone ? 'duotone' : ''} ${posterUrl ? '' : 'poster-fallback-active'}">
            ${renderPosterMedia(posterUrl, item.title)}
            <span class="poster-format-tag">${esc(item.mediaType === 'tv' ? 'SERIES' : item.mediaType)}</span>
            ${item.communityScore ? `<span class="poster-score-tag tabular">★ ${Number(item.communityScore).toFixed(1)}</span>` : ''}
          </div>
        </button>
        <button type="button" class="card-more-btn" data-action="open-bento-menu" aria-label="Quick actions for ${esc(item.title)}" title="Quick actions">
          <span class="card-more-chip" aria-hidden="true">
            <span class="material-symbols-rounded" style="font-size:18px;">more_horiz</span>
          </span>
        </button>
      </div>
      <div class="card-meta-title" data-open-title>${esc(item.title)}</div>
      <div class="card-meta-sub tabular">
        <span>${esc(item.releaseYear || '—')}</span>
        ${isWatched
          ? '<span class="watched-pill watched-pop">Watched</span>'
          : (item.userRating ? `<span>★ ${item.userRating}/10</span>` : (item.mediaType !== 'movie' && totalEps(item) > 0 && inLib ? `<span class="digit-roll ${(_lastEpAnim && _lastEpAnim.id === item.id && (Date.now() - _lastEpAnim.ts < 800)) ? 'rolling' : ''}">Ep ${watchedEps(item)}/${totalEps(item)}</span>` : ''))}
      </div>
      ${item.mediaType !== 'movie' && totalEps(item) > 0 && inLib ? `
        <div class="ep-progress-track" aria-hidden="true"><div class="ep-progress-fill" data-progress-id="${esc(item.id)}" style="--ep-progress:${Math.max(0, Math.min(1, frac)).toFixed(4)}"></div></div>
      ` : ''}
      ${showAiReason && (item.aiReason || item.aiReasoning) ? `
        <p class="ai-reason-blurb text-pretty">${esc(item.aiReason || item.aiReasoning)}</p>
      ` : ''}
      <div class="card-actions-row ${showLikeDislike ? 'compact' : ''}">
        ${showLikeDislike ? `
          <button type="button" class="rec-action-btn" data-action="like-rec" data-title="${esc(item.title)}" aria-label="Like recommendation" aria-pressed="${isLiked}">
            <span class="material-symbols-rounded" style="font-size:18px; color:${isLiked ? 'var(--accent-ink)' : 'inherit'};">thumb_up</span>
          </button>
          <button type="button" class="rec-action-btn" data-action="dislike-rec" data-title="${esc(item.title)}" aria-label="Not interested">
            <span class="material-symbols-rounded" style="font-size:18px;">thumb_down</span>
          </button>
          <button type="button" class="rec-add-pill ${inLib ? 'in-lib' : ''}" data-action="quick-add-lib" data-item-id="${esc(item.id)}" aria-label="${inLib ? 'In Library' : 'Add to Collection'}" title="${inLib ? 'In Library' : 'Add to Collection'}">
            <span class="material-symbols-rounded" style="font-size:18px;">${inLib ? 'check' : 'add'}</span>
          </button>
        ` : options.showQuickProgress && inLib ? (
          isWatched ? `
            <button type="button" class="tap-advance-btn" style="background:var(--surface-container-high); color:var(--on-surface);" data-action="toggle-watched" data-id="${esc(item.id)}">
              <span class="material-symbols-rounded" style="font-size:18px">check_circle</span>
              Watched
            </button>
          ` : item.mediaType === 'movie' ? `
            <button type="button" class="tap-advance-btn" data-action="toggle-watched" data-id="${esc(item.id)}">
              <span class="material-symbols-rounded" style="font-size:18px">task_alt</span>
              Mark Watched
            </button>
          ` : `
            <button type="button" class="tap-advance-btn" data-action="inc-ep" data-id="${esc(item.id)}">
              <span class="material-symbols-rounded" style="font-size:18px">add_circle</span>
              +1 Ep
            </button>
            <button type="button" class="icon-btn-48" style="background:var(--surface-container-high);" data-action="toggle-watched" data-id="${esc(item.id)}" aria-label="Mark watched" title="Mark Watched">
              <span class="material-symbols-rounded" style="font-size:18px">task_alt</span>
            </button>
          `
        ) : `
          <button type="button" class="tap-advance-btn" data-action="quick-add-lib" data-item-id="${esc(item.id)}" style="${inLib ? 'background:var(--surface-container-high); color:var(--on-surface);' : ''}">
            <span class="material-symbols-rounded" style="font-size:18px">${inLib ? 'check' : 'add'}</span>
            ${inLib ? 'In Library' : 'Add to Collection'}
          </button>
        `}
        ${showCollectionRemove ? `
          <button type="button" class="icon-btn-48" style="background:var(--surface-container-high);" data-action="toggle-col-item" data-col-id="${esc(options.collectionId)}" data-id="${esc(item.id)}" aria-label="Remove from collection" title="Remove from collection">
            <span class="material-symbols-rounded" style="font-size:18px">bookmark_remove</span>
          </button>
        ` : ''}
      </div>
    </article>
  `;
}

// ============================================================================
// View 1: Home = Format Breakdown Metrics + Listy Visual Collections Hub
// ============================================================================

function renderM3Dropdown({ id, value, options, ariaLabel, fullWidth = false }) {
  const isOpen = state.openDropdownId === id;
  const selectedOpt = options.find((o) => String(o.value) === String(value)) || options[0];
  return `
    <div class="m3-dropdown ${isOpen ? 'open' : ''} ${fullWidth ? 'full-width' : ''}" data-dropdown-id="${esc(id)}">
      <button
        type="button"
        class="m3-dropdown-trigger ${fullWidth ? 'field-style' : ''}"
        data-action="toggle-m3-dropdown"
        data-dropdown="${esc(id)}"
        aria-haspopup="listbox"
        aria-expanded="${isOpen ? 'true' : 'false'}"
        aria-label="${esc(ariaLabel)}"
      >
        <span class="m3-dropdown-label">${esc(selectedOpt?.label || '')}</span>
        <span class="material-symbols-rounded m3-dropdown-chevron" aria-hidden="true">expand_more</span>
      </button>
      ${isOpen ? `
        <div class="m3-dropdown-menu" role="listbox" aria-label="${esc(ariaLabel)}">
          ${options.map((opt) => {
            const active = String(opt.value) === String(value);
            return `
              <button
                type="button"
                role="option"
                aria-selected="${active ? 'true' : 'false'}"
                class="m3-dropdown-item ${active ? 'active' : ''}"
                data-action="pick-m3-dropdown"
                data-dropdown="${esc(id)}"
                data-val="${esc(opt.value)}"
              >
                <span>${esc(opt.label)}</span>
                ${active ? '<span class="material-symbols-rounded" style="font-size:18px;">check</span>' : ''}
              </button>
            `;
          }).join('')}
        </div>
      ` : ''}
    </div>
  `;
}

function renderCollectionDetail(collection) {
  const isDefaultCol = DEFAULT_COLLECTION_IDS.has(collection.id);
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
                    ${renderPosterMedia(item.poster, item.title, { fallbackClass: 'micro' })}
                  </div>
                  <div style="flex:1; min-width:0;">
                    <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                      <span style="font-weight:600; font-size:15px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${esc(item.title)}</span>
                      ${isWatched ? '<span class="watched-pill">Watched</span>' : ''}
                    </div>
                    <div class="tabular" style="font-family:var(--font-mono); font-size:11.5px; color:var(--on-surface-variant);">
                      ${esc(item.mediaType.toUpperCase())} · ${esc(item.releaseYear)}${item.communityScore ? ` · ★ ${Number(item.communityScore).toFixed(1)}` : ''}
                      ${item.mediaType !== 'movie' && prog.total > 0 ? ` · S${String(prog.seasonNumber).padStart(2, '0')} <span class="digit-roll ${(_lastEpAnim && _lastEpAnim.id === item.id && (Date.now() - _lastEpAnim.ts < 800)) ? 'rolling' : ''}">E${String(prog.watched).padStart(2, '0')}/${String(prog.total).padStart(2, '0')}</span>` : ''}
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

function renderLoopaBrandMark(size = 36, { stroke = 'var(--on-stage)', cutout = 'var(--stage-bg)' } = {}) {
  return `<svg width="${size}" height="${size}" viewBox="19 19 70 70" fill="none" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
    <path d="M36,41 C24,41 24,67 36,67 C45,67 51,58 54,54 C57,50 63,41 72,41 C84,41 84,67 72,67"
          fill="none" stroke="${stroke}" stroke-width="9.5" stroke-linecap="round"/>
    <path d="M36,41 C45,41 51,50 54,54 C57,58 63,67 72,67"
          fill="none" stroke="${stroke}" stroke-width="9.5" stroke-linecap="round"/>
    <path d="M51.07,50.55 L57.97,54 L51.07,57.45 Z"
          fill="${cutout}" stroke="${cutout}" stroke-width="7.54" stroke-linejoin="round"/>
    <path d="M51.07,50.55 L57.97,54 L51.07,57.45 Z"
          fill="var(--coral-fab)" stroke="var(--coral-fab)" stroke-width="2.6" stroke-linejoin="round"/>
  </svg>`;
}

function displayUsername(user) {
  if (!user) return '';
  const metaName = user.user_metadata?.username || user.user_metadata?.display_name || user.user_metadata?.full_name;
  if (metaName && String(metaName).trim()) return String(metaName).trim();
  const email = String(user.email || '').trim();
  return email.includes('@') ? email.split('@')[0] : email || 'Account';
}

function computeItemWatchMinutes(item) {
  if (item.mediaType === 'movie') {
    return item.watchStatus === 'completed' ? (item.runtimeMinutes || 120) : 0;
  }
  const epRuntime = item.runtimeMinutes || (item.mediaType === 'anime' ? 24 : 45);
  const checkedEps = watchedEps(item);
  const effectiveEps = item.watchStatus === 'completed'
    ? Math.max(checkedEps, totalEps(item))
    : checkedEps;
  return effectiveEps * epRuntime;
}

function computeFormatStats() {
  const watchedMovies = state.catalog.filter((i) => i.mediaType === 'movie' && i.watchStatus === 'completed');
  const watchedSeries = state.catalog.filter((i) => i.mediaType === 'tv' && i.watchStatus === 'completed');
  const watchedAnimes = state.catalog.filter((i) => i.mediaType === 'anime' && i.watchStatus === 'completed');
  const allWatched = state.catalog.filter((i) => i.watchStatus === 'completed');
  const totalMinutes = state.catalog.reduce((acc, item) => acc + computeItemWatchMinutes(item), 0);
  const sumHours = (list) => Math.round(list.reduce((acc, item) => acc + computeItemWatchMinutes(item), 0) / 60);
  return {
    watchedMovies,
    watchedSeries,
    watchedAnimes,
    allWatched,
    totalHours: Math.round(totalMinutes / 60),
    movieHours: sumHours(watchedMovies),
    seriesHours: sumHours(state.catalog.filter((i) => i.mediaType === 'tv')),
    animeHours: sumHours(state.catalog.filter((i) => i.mediaType === 'anime')),
  };
}

function renderStatModal() {
  const idx = state.activeStat;
  if (idx === null || idx === undefined || idx < 0 || idx > 3) return '';

  const {
    watchedMovies,
    watchedSeries,
    watchedAnimes,
    allWatched,
    totalHours,
    movieHours,
    seriesHours,
    animeHours,
  } = computeFormatStats();

  const configs = [
    {
      title: t('stat_movies_watched', 'Movies Watched'),
      subtitle: `${formatTitlesCount(watchedMovies.length)} · ${movieHours}H`,
      items: watchedMovies,
      emptyText: 'No watched movies yet.',
    },
    {
      title: t('stat_series_watched', 'Series Watched'),
      subtitle: `${formatTitlesCount(watchedSeries.length)} · ${seriesHours}H`,
      items: watchedSeries,
      emptyText: 'No watched series yet.',
    },
    {
      title: t('stat_anime_watched', 'Anime Watched'),
      subtitle: `${formatTitlesCount(watchedAnimes.length)} · ${animeHours}H`,
      items: watchedAnimes,
      emptyText: 'No watched anime yet.',
    },
    {
      title: t('stat_total_hours', 'Total Hours'),
      subtitle: `${totalHours}H total across ${formatTitlesCount(allWatched.length)}`,
      items: allWatched,
      emptyText: 'No watched titles yet.',
      isTotals: true,
    },
  ];

  const cfg = configs[idx];

  return `
    <div class="quick-add-scrim" data-action="close-stat-modal-scrim">
      <div class="quick-add-modal" role="dialog" aria-modal="true" aria-labelledby="statModalHeading">
        <div style="display:flex; justify-content:space-between; align-items:center; gap:10px;">
          <div style="min-width:0;">
            <h2 id="statModalHeading" style="margin:0; font-family:var(--font-wide); font-weight:700; font-size:20px;">${esc(cfg.title)}</h2>
            <div class="tabular" style="font-family:var(--font-mono); font-size:11.5px; color:var(--on-surface-variant); margin-top:4px;">
              ${esc(cfg.subtitle)}
            </div>
          </div>
          <button type="button" class="icon-btn-48" data-action="close-stat-modal" aria-label="Close">
            <span class="material-symbols-rounded">close</span>
          </button>
        </div>

        ${cfg.isTotals ? `
          <div style="display:grid; grid-template-columns:repeat(3, minmax(0, 1fr)); gap:8px;">
            <div style="padding:10px 12px; border-radius:14px; background:var(--surface-container-low); border:1px solid var(--outline-variant);">
              <div class="tabular" style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">MOVIES</div>
              <div class="tabular" style="font-weight:700; font-size:15px; margin-top:2px;">${watchedMovies.length} · ${movieHours}H</div>
            </div>
            <div style="padding:10px 12px; border-radius:14px; background:var(--surface-container-low); border:1px solid var(--outline-variant);">
              <div class="tabular" style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">SERIES</div>
              <div class="tabular" style="font-weight:700; font-size:15px; margin-top:2px;">${watchedSeries.length} · ${seriesHours}H</div>
            </div>
            <div style="padding:10px 12px; border-radius:14px; background:var(--surface-container-low); border:1px solid var(--outline-variant);">
              <div class="tabular" style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">ANIME</div>
              <div class="tabular" style="font-weight:700; font-size:15px; margin-top:2px;">${watchedAnimes.length} · ${animeHours}H</div>
            </div>
          </div>
        ` : ''}

        ${cfg.items.length === 0 ? `
          <div class="empty-state-box" style="padding:28px 16px;">
            <p style="margin:0; font-size:13.5px; color:var(--on-surface-variant);">${esc(cfg.emptyText)}</p>
          </div>
        ` : `
          <div class="collection-picker-list" role="list">
            ${cfg.items.map((item) => {
              const formatLabel = item.mediaType === 'tv' ? 'SERIES' : String(item.mediaType || 'movie').toUpperCase();
              const hrs = Math.round((computeItemWatchMinutes(item) / 60) * 10) / 10;
              return `
                <button type="button" class="collection-picker-row" data-action="open-stat-item" data-id="${esc(item.id)}">
                  <div class="list-poster-2x3 ${cleanImageUrl(item.poster) ? '' : 'poster-fallback-active'}" style="width:36px; height:54px;">
                    ${renderPosterMedia(item.poster, item.title, { fallbackClass: 'micro' })}
                  </div>
                  <div style="flex:1; min-width:0;">
                    <div style="font-weight:700; font-size:14px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${esc(item.title)}</div>
                    <div class="tabular" style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant); margin-top:2px;">
                      ${esc(formatLabel)}${item.releaseYear ? ` · ${esc(item.releaseYear)}` : ''}${hrs > 0 ? ` · ${hrs}H` : ''}${item.userRating ? ` · ★ ${item.userRating}/10` : ''}
                    </div>
                  </div>
                  <span class="material-symbols-rounded" style="font-size:20px; color:var(--on-surface-variant);">chevron_right</span>
                </button>
              `;
            }).join('')}
          </div>
        `}

        <div style="display:flex; justify-content:flex-end; gap:10px; margin-top:4px;">
          <button type="button" class="pill-toggle-btn primary" data-action="close-stat-modal">Close</button>
        </div>
      </div>
    </div>
  `;
}

function renderHome() {
  const allCollections = getAllCollections();
  if (state.activeCollectionId) {
    const activeCol = allCollections.find((c) => c.id === state.activeCollectionId);
    if (activeCol) return renderCollectionDetail(activeCol);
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
                              ${renderPosterMedia(it.poster, it.title, { fallbackClass: 'compact', loadingAttr: 'lazy' })}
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

// ============================================================================
// View 2: Search & AI Discovery Hub
// ============================================================================

function renderSearchResultsBody() {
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

function renderSearch() {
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
        ${renderSearchResultsBody()}
      </div>
    </div>
  `;
}

// ============================================================================
// View 3: Full-Fidelity Media Detail Sheet (Modal / Slide-over Drawer)
// ============================================================================

function formatDiaryDisplayDate(isoDate) {
  if (!isoDate) return '';
  try {
    const d = new Date(`${isoDate}T00:00:00`);
    if (Number.isNaN(d.getTime())) return isoDate;
    return d.toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
  } catch {
    return isoDate;
  }
}

function renderDetailSheet() {
  const item = state.detailItem;
  if (!item) return '';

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
  const tags = Array.from(new Set([...(Array.isArray(item.genres) ? item.genres : []), ...(Array.isArray(item.vibeTags) ? item.vibeTags : [])].filter((t) => {
    const clean = String(t || '').trim();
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
              <span id="detailRatingValueLabel" class="tabular ${(_lastRatingPop && _lastRatingPop.id === item.id && (Date.now() - _lastRatingPop.ts < 600)) ? 'rating-pop' : ''}" style="font-family:var(--font-mono); font-weight:700; font-size:13px; color:var(--accent-ink);">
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

        <!-- 3. SYNOPSIS Card (Instrument Serif) + Colorful Tonal Genre/Source Chips -->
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
              ${_saveNoteMorphedId === item.id ? '✓ Saved' : 'Save Note'}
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
            <div class="continue-rail no-scrollbar" style="padding-block:4px;">
              ${state.detailCast.map((c) => {
                const initials = String(c.name || '?').trim().split(/\s+/).slice(0, 2).map((p) => p[0] || '').join('').toUpperCase() || '?';
                return `
                <div style="flex:0 0 84px; text-align:center;">
                  <div class="cast-avatar-box">
                    <span class="cast-avatar-initial" aria-hidden="true">${esc(initials)}</span>
                    ${renderPosterMedia(c.profileUrl, c.name, { fallbackClass: 'micro', loadingAttr: 'lazy', imgStyle: 'width:100%; height:100%; object-fit:cover;' })}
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

// ============================================================================
// View 4: Settings — Studio, Auth, Live Sync, Color Worlds, RTL, Portability
// ============================================================================

function renderSettings() {
  const dir = getDirection();
  const syncSt = state.syncStatus || adapter.getSyncStatus();
  const lastSyncStr = syncSt.lastSyncTime
    ? new Date(syncSt.lastSyncTime).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
    : 'Not yet synced';

  return `
    <div class="stage-container">
      <section class="page-header-open">
        <div class="top-header-row">
          <div>
            <h1 class="brand-title">${t('settings_title', 'Settings')}</h1>
          </div>
        </div>
      </section>

      <!-- Live Supabase Auth & Sync -->
      <section class="settings-group" aria-labelledby="authHeading">
        <h2 class="detail-label" id="authHeading" style="margin:0;">Supabase Cloud Account &amp; LWW Sync</h2>
        ${state.user ? `
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px;">
            <div>
              <div style="font-weight:700; font-size:16px;">${esc(state.user.email)}</div>
              <div class="tabular" style="font-family:var(--font-mono); font-size:12px; color:var(--on-surface-variant); margin-top:3px;">
                ${syncSt.isSyncing ? 'Syncing…' : `${syncSt.pendingCount} pending ops`} · Last synced: ${esc(lastSyncStr)}
              </div>
              ${syncSt.lastError ? `<p class="inline-error" role="alert" style="margin-top:6px;">${esc(syncSt.lastError)}</p>` : ''}
            </div>
            <div style="display:flex; gap:10px; flex-wrap:wrap;">
              <button type="button" class="pill-toggle-btn primary" data-action="sync-now">
                <span class="material-symbols-rounded" style="font-size:18px;">sync</span>
                Sync Now
              </button>
              <button type="button" class="pill-toggle-btn" data-action="sign-out">
                <span class="material-symbols-rounded" style="font-size:18px;">logout</span>
                Sign Out
              </button>
            </div>
          </div>
        ` : `
          <p class="text-pretty" style="margin:0; font-size:13.5px; color:var(--on-surface-variant);">Sign in or create an account to sync your watchlist, episode checkmarks, custom collections, and Color World across Web &amp; Android.</p>
          <div class="auth-form-grid">
            <div>
              <label for="authEmailInput" class="sr-only">Email address</label>
              <input id="authEmailInput" class="m3-input" type="email" placeholder="you@example.com" autocomplete="email" value="${esc(state.authEmailInput)}" ${state.authError ? 'aria-invalid="true" aria-describedby="authErrorMsg"' : ''} />
            </div>
            <div class="password-input-wrap">
              <label for="authPassInput" class="sr-only">Password</label>
              <input id="authPassInput" class="m3-input password-input" type="${state.authPassVisible ? 'text' : 'password'}" placeholder="Password (6+ chars)" autocomplete="current-password" value="${esc(state.authPassInput)}" ${state.authError ? 'aria-invalid="true" aria-describedby="authErrorMsg"' : ''} />
              <button
                type="button"
                id="authPassToggleBtn"
                class="password-toggle-btn"
                data-action="toggle-auth-pass"
                aria-label="${state.authPassVisible ? 'Hide password' : 'Show password'}"
                aria-pressed="${state.authPassVisible ? 'true' : 'false'}"
              >
                <span class="material-symbols-rounded" style="font-size:20px;">${state.authPassVisible ? 'visibility_off' : 'visibility'}</span>
              </button>
            </div>
          </div>
          ${state.authError ? `<p id="authErrorMsg" class="inline-error" role="alert">${esc(state.authError)}</p>` : ''}
          ${state.authMessage ? `<p role="status" style="margin:0; font-size:13px; font-weight:700; color:var(--accent-ink);">${esc(state.authMessage)}</p>` : ''}
          <div class="auth-actions-row" style="display:flex; gap:10px; flex-wrap:wrap;">
            <button type="button" class="pill-toggle-btn primary" data-action="sign-in" ${state.authLoading ? 'disabled' : ''}>
              <span class="material-symbols-rounded" style="font-size:18px;">login</span>
              ${state.authLoading ? 'Signing in…' : 'Sign In'}
            </button>
            <button type="button" class="pill-toggle-btn outlined" data-action="sign-up" ${state.authLoading ? 'disabled' : ''}>
              <span class="material-symbols-rounded" style="font-size:18px;">person_add</span>
              Sign Up
            </button>
          </div>
        `}
      </section>

      <!-- 5 Expressive Color Worlds -->
      <section class="settings-group" aria-labelledby="worldsHeading">
        <h2 class="detail-label" id="worldsHeading" style="margin:0;">${t('settings_worlds')}</h2>
        <div class="world-studio-row">
          ${WORLDS.map((w) => `
            <button type="button" class="mini-phone-card ${state.palette === w.id ? 'active' : ''}" data-action="set-palette" data-val="${w.id}" aria-pressed="${state.palette === w.id ? 'true' : 'false'}">
              <div class="mini-phone-screen" style="background:${w.stage};">
                <div style="display:flex; gap:4px;">
                  <span style="width:32px; height:10px; border-radius:99px; background:${w.pill};"></span>
                  <span style="width:22px; height:10px; border-radius:99px; background:#fff;"></span>
                </div>
                <div style="height:40px; border-radius:10px; background:${w.accent};"></div>
                <div style="width:48px; height:12px; border-radius:99px; background:${w.pill};"></div>
                <span class="mini-phone-check" aria-hidden="true">
                  <span class="material-symbols-rounded">check</span>
                </span>
              </div>
              <div style="font-weight:700; font-size:12.5px; color:var(--on-surface);">${esc(w.name)}</div>
            </button>
          `).join('')}
        </div>

        <div class="pill-strip theme-pill-strip">
          <button type="button" class="filter-chip ${state.theme === 'system' ? 'active' : ''}" data-action="set-theme" data-val="system" aria-pressed="${state.theme === 'system' ? 'true' : 'false'}">
            <span class="material-symbols-rounded" style="font-size:18px;">brightness_auto</span>
            System
          </button>
          <button type="button" class="filter-chip ${state.theme === 'light' ? 'active' : ''}" data-action="set-theme" data-val="light" aria-pressed="${state.theme === 'light' ? 'true' : 'false'}">
            <span class="material-symbols-rounded" style="font-size:18px;">light_mode</span>
            Light
          </button>
          <button type="button" class="filter-chip ${state.theme === 'dark' ? 'active' : ''}" data-action="set-theme" data-val="dark" aria-pressed="${state.theme === 'dark' ? 'true' : 'false'}">
            <span class="material-symbols-rounded" style="font-size:18px;">dark_mode</span>
            Dark
          </button>
        </div>

        <div class="settings-switch-row">
          <div>
            <div style="font-weight:700; font-size:14.5px;">${t('settings_duotone_posters', 'Duotone Posters')}</div>
            <div style="font-size:12.5px; color:var(--on-surface-variant);">Apply your active Color World tint over posters (Off = Vivid full color)</div>
          </div>
          <button
            type="button"
            role="switch"
            id="duotonePostersSwitch"
            aria-checked="${state.duotone}"
            aria-label="Duotone Posters"
            class="m3-switch ${state.duotone ? 'on' : ''}"
            data-action="toggle-duotone"
          >
            <span class="m3-switch-thumb"></span>
          </button>
        </div>
      </section>

      <!-- Data Portability -->
      <section class="settings-group" aria-labelledby="portabilityHeading">
        <h2 class="detail-label" id="portabilityHeading" style="margin:0;">${t('settings_portability')}</h2>
        <div class="segmented-list">
          <button type="button" class="seg-row" style="text-align:start; font:inherit;" data-action="export-json">
            <span class="material-symbols-rounded">download</span>
            <strong>${t('settings_export_json')}</strong>
          </button>
          <button type="button" class="seg-row" style="text-align:start; font:inherit;" data-action="export-csv">
            <span class="material-symbols-rounded">download</span>
            <strong>${t('settings_export_csv')}</strong>
          </button>
          <button type="button" class="seg-row" style="text-align:start; font:inherit;" data-action="trigger-import">
            <span class="material-symbols-rounded">upload_file</span>
            <strong>${t('settings_import')}</strong>
          </button>
          <input type="file" id="importInput" hidden accept=".json,.csv,.xml,text/*" />
        </div>
      </section>
    </div>
  `;
}

// ============================================================================
// Floating + Quick-Add FAB & Custom Media Modal
// ============================================================================

function openQuickAddModal(mediaType) {
  cancelCloseTimer('quickAdd');
  state.fabOpen = false;
  state.quickAddType = mediaType;
  state.quickAddTitle = '';
  state.quickAddYear = String(new Date().getFullYear());
  state.quickAddSeasons = '1';
  state.quickAddEpisodesPerSeason = mediaType === 'anime' ? '12' : '8';
  state.quickAddWatched = false;
  state.quickAddCollectionId = state.activeCollectionId && state.activeCollectionId.startsWith('col_')
    ? state.activeCollectionId
    : '';
  state.quickAddDbMatches = [];
  state.quickAddDbSelected = null;
  state.quickAddError = '';
  syncHistoryState('push');
  render();
  setTimeout(() => document.getElementById('quickAddTitleInput')?.focus(), 20);
}

function renderQuickAddMatchesInner() {
  if (state.quickAddDbSelected) {
    const sel = state.quickAddDbSelected;
    return `
      <div class="quick-add-db-chip" style="border-color:var(--active-pill-bg); background:var(--surface-container-high);">
        <div>
          <div style="font-size:13px; font-weight:700;">Using database title: ${esc(sel.title)}</div>
          <div class="tabular" style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">${esc(sel.mediaType.toUpperCase())} · ${esc(sel.releaseYear || '—')}</div>
        </div>
        <button type="button" class="pill-toggle-btn" style="padding:0 12px; font-size:11px;" data-action="quick-add-clear-db">Use Custom</button>
      </div>
    `;
  }
  if (!state.quickAddTitle.trim() || state.quickAddDbMatches.length === 0) return '';
  return `
    <div style="display:flex; flex-direction:column; gap:6px;">
      <div class="detail-label">Found in database (tap to use instead of custom)</div>
      ${state.quickAddDbMatches.map((m, idx) => `
        <button type="button" class="quick-add-db-chip" data-action="quick-add-pick-db" data-idx="${idx}">
          <span>${esc(m.title)} (${esc(m.releaseYear || '—')})</span>
          <span class="watched-pill">${esc(m.mediaType)}</span>
        </button>
      `).join('')}
    </div>
  `;
}

function refreshQuickAddMatchRegion() {
  const region = document.getElementById('quickAddMatchRegion');
  if (!region) return;
  region.innerHTML = renderQuickAddMatchesInner();
  bindActionEvents(region);
}

function updateQuickAddEpPreview() {
  const preview = document.getElementById('quickAddEpTotalPreview');
  if (!preview) return;
  const s = Math.max(1, parseInt(state.quickAddSeasons, 10) || 1);
  const e = Math.max(1, parseInt(state.quickAddEpisodesPerSeason, 10) || 1);
  preview.textContent = `${s} ${s === 1 ? 'season' : 'seasons'} × ${e} ${e === 1 ? 'episode' : 'episodes'} = ${s * e} total episodes`;
}

async function lookupQuickAddDbMatches(query) {
  const q = query.trim();
  if (!q) {
    state.quickAddDbMatches = [];
    refreshQuickAddMatchRegion();
    return;
  }
  const lower = q.toLowerCase();
  const localHits = state.catalog
    .filter((i) => i.mediaType === state.quickAddType && i.title.toLowerCase().includes(lower))
    .slice(0, 3);
  state.quickAddDbMatches = localHits;
  refreshQuickAddMatchRegion();

  if (q.length < 2 || !root.API?.searchFast) return;
  if (_quickAddAbort) _quickAddAbort.abort();
  _quickAddAbort = new AbortController();
  const signal = _quickAddAbort.signal;
  const seq = ++_quickAddSeq;
  try {
    const raw = await root.API.searchFast(q, signal);
    if (seq !== _quickAddSeq || !state.quickAddType) return;
    const remoteHits = (raw || [])
      .map((r) => normalizeToCatalogItem(r, 'none'))
      .filter((r) => r.mediaType === state.quickAddType);
    const merged = [...localHits];
    remoteHits.forEach((rh) => {
      if (!merged.some((m) => m.id === rh.id)) merged.push(rh);
    });
    state.quickAddDbMatches = merged.slice(0, 3);
    refreshQuickAddMatchRegion();
  } catch {}
}

function submitQuickAdd() {
  const titleInput = document.getElementById('quickAddTitleInput');
  const yearInput = document.getElementById('quickAddYearInput');
  const seasonsInput = document.getElementById('quickAddSeasonsInput');
  const epsInput = document.getElementById('quickAddEpsPerSeasonInput');
  const colSelect = document.getElementById('quickAddCollectionSelect');

  const title = (titleInput ? titleInput.value : state.quickAddTitle).trim();
  if (!title && !state.quickAddDbSelected) {
    state.quickAddError = 'Please enter a title.';
    render();
    return;
  }

  const mType = state.quickAddType || 'movie';
  const isWatched = Boolean(state.quickAddWatched);
  const targetColId = colSelect ? colSelect.value : state.quickAddCollectionId;
  let savedItem;

  if (state.quickAddDbSelected) {
    savedItem = ensureInCatalog(state.quickAddDbSelected, isWatched ? 'completed' : 'plan_to_watch');
    if (isWatched) {
      savedItem.watchStatus = 'completed';
      if (!savedItem.diaryDate) savedItem.diaryDate = todayIsoDate();
    }
    savedItem.updatedAt = Date.now();
  } else {
    const parsedYear = parseInt(yearInput ? yearInput.value : state.quickAddYear, 10);
    const year = Number.isFinite(parsedYear) && parsedYear >= 1900 ? parsedYear : new Date().getFullYear();
    const isEpisodic = mType !== 'movie';
    const numSeasons = isEpisodic
      ? Math.max(1, Math.min(100, parseInt(seasonsInput ? seasonsInput.value : state.quickAddSeasons, 10) || 1))
      : 0;
    const epsPerSeason = isEpisodic
      ? Math.max(1, Math.min(500, parseInt(epsInput ? epsInput.value : state.quickAddEpisodesPerSeason, 10) || (mType === 'anime' ? 12 : 8)))
      : 0;
    const epRuntime = mType === 'anime' ? 24 : 45;
    const seasons = [];
    if (isEpisodic) {
      for (let s = 1; s <= numSeasons; s++) {
        const episodes = [];
        for (let ep = 1; ep <= epsPerSeason; ep++) {
          episodes.push({
            number: ep,
            title: `Episode ${ep}`,
            runtime: epRuntime,
            synopsis: `Season ${s} · Episode ${ep}`,
            watched: isWatched,
          });
        }
        seasons.push({ seasonNumber: s, episodes, _hydrated: true });
      }
    }

    const numericId = Math.floor(100000000 + Math.random() * 899999999);
    savedItem = {
      id: `${mType}_${numericId}`,
      numericId,
      provider: 'custom',
      title,
      mediaType: mType,
      releaseYear: year,
      creator: 'Custom Entry',
      genres: [],
      synopsis: 'Custom title added to your Loopa library.',
      runtimeMinutes: mType === 'movie' ? 120 : epRuntime,
      communityScore: null,
      userRating: null,
      watchStatus: isWatched ? 'completed' : 'plan_to_watch',
      seasons,
      totalSeasons: numSeasons,
      totalEpisodes: isEpisodic ? numSeasons * epsPerSeason : 0,
      personalNotes: '',
      diaryDate: isWatched ? todayIsoDate() : '',
      poster: '',
      backdrop: '',
      aiMatchPercent: null,
      aiReasoning: '',
      vibeTags: [],
      updatedAt: Date.now(),
    };
    state.catalog.unshift(savedItem);
  }

  adapter.saveCatalog(state.catalog, savedItem);
  if (targetColId) {
    linkItemToCollection(targetColId, savedItem);
  }

  state.quickAddType = null;
  state.quickAddTitle = '';
  state.quickAddDbMatches = [];
  state.quickAddDbSelected = null;
  state.quickAddError = '';
  showToast(`Added "${savedItem.title}"`);
  render();
  if (typeof window !== 'undefined' && window.history?.state?.overlay === 'quickAdd') {
    try { window.history.back(); } catch {}
  } else {
    syncHistoryState('replace');
  }
}

function renderQuickAddFab() {
  if (state.detailItem || state.quickAddType || state.collectionPickerItem || state.tab !== 'home') return '';
  return `
    ${state.fabOpen ? `<div class="fab-scrim" data-action="close-fab" aria-hidden="true"></div>` : ''}
    <div class="quick-fab-cluster" aria-label="Quick Add">
      ${state.fabOpen ? `
        <div class="quick-fab-menu" role="menu">
          <button type="button" role="menuitem" class="quick-fab-option" data-action="open-quick-add" data-type="movie">
            <span class="material-symbols-rounded" style="font-size:20px;">movie</span>
            <span>${t('quick_add_movie', 'Movie')}</span>
          </button>
          <button type="button" role="menuitem" class="quick-fab-option" data-action="open-quick-add" data-type="tv">
            <span class="material-symbols-rounded" style="font-size:20px;">live_tv</span>
            <span>${t('quick_add_series', 'Series')}</span>
          </button>
          <button type="button" role="menuitem" class="quick-fab-option" data-action="open-quick-add" data-type="anime">
            <span class="material-symbols-rounded" style="font-size:20px;">smart_display</span>
            <span>${t('quick_add_anime', 'Anime')}</span>
          </button>
        </div>
      ` : ''}
      <button
        type="button"
        id="quickAddFabBtn"
        class="quick-fab-btn ${state.fabOpen ? 'open' : ''}"
        data-action="toggle-fab"
        aria-label="${state.fabOpen ? 'Close Quick Add' : 'Quick Add'}"
        aria-expanded="${state.fabOpen}"
      >
        <span class="material-symbols-rounded" style="font-size:28px;">${state.fabOpen ? 'close' : 'add'}</span>
      </button>
    </div>
  `;
}

function renderQuickAddModal() {
  const mType = state.quickAddType;
  if (!mType) return '';
  const typeLabel = mType === 'movie' ? 'Movie' : mType === 'anime' ? 'Anime' : 'Series';
  const isCustomEpisodic = (mType === 'tv' || mType === 'anime') && !state.quickAddDbSelected;
  const sCount = Math.max(1, parseInt(state.quickAddSeasons, 10) || 1);
  const eCount = Math.max(1, parseInt(state.quickAddEpisodesPerSeason, 10) || 1);

  return `
    <div class="quick-add-scrim" data-action="close-quick-add-scrim">
      <div class="quick-add-modal" role="dialog" aria-modal="true" aria-labelledby="quickAddHeading">
        <div style="display:flex; justify-content:space-between; align-items:center; gap:10px;">
          <h2 id="quickAddHeading" style="margin:0; font-family:var(--font-wide); font-weight:700; font-size:20px;">Quick Add ${typeLabel}</h2>
          <button type="button" class="icon-btn-48" data-action="close-quick-add" aria-label="Close Quick Add">
            <span class="material-symbols-rounded">close</span>
          </button>
        </div>

        <div class="pill-strip" role="group" aria-label="Media format">
          ${[
            { id: 'movie', label: 'Movie' },
            { id: 'tv', label: 'Series' },
            { id: 'anime', label: 'Anime' },
          ].map((opt) => `
            <button type="button" class="filter-chip ${mType === opt.id ? 'active' : ''}" data-action="quick-add-type" data-val="${opt.id}">
              ${opt.label}
            </button>
          `).join('')}
        </div>

        <div class="quick-add-field quick-add-title-wrap">
          <label class="detail-label" for="quickAddTitleInput">Title</label>
          <input
            id="quickAddTitleInput"
            class="m3-input"
            type="text"
            placeholder="Enter title (e.g. Interstellar, Dark, Monster)"
            value="${esc(state.quickAddTitle)}"
            ${state.quickAddDbSelected ? 'readonly' : ''}
          />
          <div id="quickAddMatchRegion" class="${state.quickAddDbSelected ? 'is-selected' : ''}">${renderQuickAddMatchesInner()}</div>
        </div>

        ${!state.quickAddDbSelected ? `
          <div class="quick-add-field">
            <label class="detail-label" for="quickAddYearInput">Release Year</label>
            <input
              id="quickAddYearInput"
              class="m3-input"
              type="number"
              min="1900"
              max="2099"
              value="${esc(state.quickAddYear)}"
            />
          </div>
        ` : ''}

        ${isCustomEpisodic ? `
          <div class="quick-add-grid-2">
            <div class="quick-add-field">
              <label class="detail-label" for="quickAddSeasonsInput">Number of Seasons</label>
              <input
                id="quickAddSeasonsInput"
                class="m3-input tabular"
                type="number"
                min="1"
                max="100"
                value="${esc(state.quickAddSeasons)}"
              />
            </div>
            <div class="quick-add-field">
              <label class="detail-label" for="quickAddEpsPerSeasonInput">Episodes per Season</label>
              <input
                id="quickAddEpsPerSeasonInput"
                class="m3-input tabular"
                type="number"
                min="1"
                max="500"
                value="${esc(state.quickAddEpisodesPerSeason)}"
              />
            </div>
          </div>
          <div id="quickAddEpTotalPreview" class="tabular" style="font-family:var(--font-mono); font-size:11.5px; color:var(--on-surface-variant);">
            ${sCount} ${sCount === 1 ? 'season' : 'seasons'} × ${eCount} ${eCount === 1 ? 'episode' : 'episodes'} = ${sCount * eCount} total episodes
          </div>
        ` : ''}

        <div style="display:flex; justify-content:space-between; align-items:center; gap:10px; flex-wrap:wrap;">
          <span class="detail-label">Watched</span>
          <div class="pill-in-pill" role="group" aria-label="Watched">
            <button type="button" class="${state.quickAddWatched ? 'active' : ''}" data-action="quick-add-watched" data-val="yes">Yes</button>
            <button type="button" class="${!state.quickAddWatched ? 'active' : ''}" data-action="quick-add-watched" data-val="no">No</button>
          </div>
        </div>

        ${state.customCollections.length > 0 ? `
          <div class="quick-add-field">
            <label class="detail-label">Collection (Optional)</label>
            ${renderM3Dropdown({
              id: 'quickAddCol',
              value: state.quickAddCollectionId || '',
              fullWidth: true,
              ariaLabel: 'Select collection',
              options: [
                { value: '', label: 'None' },
                ...state.customCollections.map((col) => ({ value: col.id, label: col.name })),
              ],
            })}
          </div>
        ` : ''}

        ${state.quickAddError ? `<p id="quickAddErrorMsg" class="inline-error" role="alert">${esc(state.quickAddError)}</p>` : ''}

        <div style="display:flex; justify-content:flex-end; gap:10px; margin-top:4px;">
          <button type="button" class="pill-toggle-btn" data-action="close-quick-add">Cancel</button>
          <button type="button" class="pill-toggle-btn primary" data-action="quick-add-submit">
            <span class="material-symbols-rounded" style="font-size:18px;">add</span>
            Add ${typeLabel}
          </button>
        </div>
      </div>
    </div>
  `;
}

function renderCollectionPickerModal() {
  const raw = state.collectionPickerItem;
  if (!raw) return '';
  const existing = findCatalogMatch(raw);
  const title = existing?.title || raw.title || 'Untitled';
  const mType = String(existing?.mediaType || raw.mediaType || 'movie').toUpperCase();
  const year = existing?.releaseYear || raw.releaseYear || raw.year || '';
  const targetId = existing?.id || raw.id;
  const isMulti = Boolean(state.collectionPickerMulti);

  return `
    <div class="quick-add-scrim" data-action="close-collection-picker-scrim">
      <div class="quick-add-modal" role="dialog" aria-modal="true" aria-labelledby="colPickerHeading">
        <div style="display:flex; justify-content:space-between; align-items:center; gap:10px;">
          <div style="min-width:0;">
            <h2 id="colPickerHeading" style="margin:0; font-family:var(--font-wide); font-weight:700; font-size:20px;">Add to Collection</h2>
            <div class="tabular" style="font-family:var(--font-mono); font-size:11.5px; color:var(--on-surface-variant); margin-top:4px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">
              ${esc(title)} · ${esc(mType)}${year ? ` · ${esc(year)}` : ''}
            </div>
          </div>
          <button type="button" class="icon-btn-48" data-action="close-collection-picker" aria-label="Close Collection Picker">
            <span class="material-symbols-rounded">close</span>
          </button>
        </div>

        <div style="display:flex; justify-content:space-between; align-items:center; gap:8px;">
          <p class="text-pretty" style="margin:0; font-size:13px; color:var(--on-surface-variant);">
            ${isMulti ? 'Toggle collections for this title:' : 'Choose which collection to add this title to:'}
          </p>
          <button type="button" class="pill-toggle-btn" style="min-height:44px; padding:0 12px; font-size:12px; background:var(--surface-container-high); color:var(--on-surface);" data-action="toggle-picker-new-col">
            ${state.pickerNewColOpen ? 'Hide' : '+ New Collection'}
          </button>
        </div>

        ${state.pickerNewColOpen ? `
          <div style="display:flex; gap:8px;">
            <label for="pickerNewColInput" class="sr-only">New collection name</label>
            <input id="pickerNewColInput" class="m3-input" type="text" placeholder="New collection name…" value="${esc(state.pickerNewColName)}" />
            <button type="button" class="pill-toggle-btn primary" data-action="picker-create-col">Create &amp; Add</button>
          </div>
        ` : ''}

        <div class="collection-picker-list" role="list">
          ${(state.customCollections || []).map((col) => {
            const alreadyIn = Array.isArray(col.mediaIds) && col.mediaIds.includes(targetId);
            const count = (col.mediaIds || []).length;
            const acc = COLLECTION_ACCENTS[(Number(col.accentIndex) || 0) % COLLECTION_ACCENTS.length];
            const rowAction = isMulti ? 'toggle-col-item' : 'pick-search-collection';
            return `
              <button type="button" class="collection-picker-row ${alreadyIn ? 'active' : ''}" data-action="${rowAction}" data-col-id="${esc(col.id)}" data-id="${esc(targetId)}">
                <span class="collection-emoji" style="width:40px; height:40px; border-radius:12px; background:${acc.bg}; color:${acc.fg};">${renderCollectionIconSvg(col.emoji, { size: 20 })}</span>
                <div style="flex:1; min-width:0;">
                  <div style="font-weight:700; font-size:14.5px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${esc(col.name)}</div>
                  <div class="tabular" style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">${formatTitlesCount(count)}</div>
                </div>
                <span class="material-symbols-rounded" style="font-size:20px; color:${alreadyIn ? 'var(--accent-ink)' : 'var(--on-surface-variant)'};">
                  ${alreadyIn ? 'check_circle' : 'add_circle'}
                </span>
              </button>
            `;
          }).join('')}
        </div>

        <div style="display:flex; justify-content:flex-end; gap:10px; flex-wrap:wrap; margin-top:4px;">
          <button type="button" class="pill-toggle-btn ${isMulti ? 'primary' : ''}" data-action="close-collection-picker">${isMulti ? 'Done' : 'Cancel'}</button>
        </div>
      </div>
    </div>
  `;
}

function renderConfirmDeleteColModal() {
  const colId = state.confirmDeleteColId;
  if (!colId || DEFAULT_COLLECTION_IDS.has(colId)) return '';
  const col = (state.customCollections || []).find((c) => c.id === colId);
  if (!col) return '';
  const count = (col.mediaIds || []).length;
  return `
    <div class="quick-add-scrim" data-action="close-confirm-delete-col-scrim">
      <div class="quick-add-modal" role="dialog" aria-modal="true" aria-labelledby="confirmDeleteColHeading" style="max-width:420px;">
        <div style="display:flex; justify-content:space-between; align-items:center; gap:10px;">
          <h2 id="confirmDeleteColHeading" style="margin:0; font-family:var(--font-wide); font-weight:700; font-size:20px;">Delete Collection?</h2>
          <button type="button" class="icon-btn-48" data-action="close-confirm-delete-col" aria-label="Cancel">
            <span class="material-symbols-rounded">close</span>
          </button>
        </div>
        <p class="text-pretty" style="margin:0; font-size:14px; color:var(--on-surface-variant);">
          Remove <strong>${esc(col.name)}</strong>?${count > 0 ? ` Any of its ${formatTitlesCount(count)} not in another list will be moved to their built-in My Lists category.` : ''}
        </p>
        <div style="display:flex; justify-content:flex-end; gap:10px; margin-top:4px;">
          <button type="button" class="pill-toggle-btn" data-action="close-confirm-delete-col">Cancel</button>
          <button type="button" class="pill-toggle-btn primary" data-action="confirm-delete-col" data-col-id="${esc(col.id)}">
            <span class="material-symbols-rounded" style="font-size:18px;">delete</span>
            Delete Collection
          </button>
        </div>
      </div>
    </div>
  `;
}

// ============================================================================
// Root Render & Event Binding
// ============================================================================

let _lastRenderedDetailId = null;

function render() {
  if (typeof document === 'undefined') return;
  const prevActiveEl = document.activeElement;
  const prevFocusDesc = captureFocusDescriptor(prevActiveEl);
  const prevDetailEl = document.querySelector('.detail-drawer');
  const prevDetailScroll = prevDetailEl ? prevDetailEl.scrollTop : 0;
  const prevDetailId = _lastRenderedDetailId;

  applyTheme(false);
  const appRoot = document.getElementById('app');
  if (!appRoot) return;

  const navItems = [
    { id: 'home', icon: 'home', label: t('nav_home') },
    { id: 'search', icon: 'search', label: t('nav_search') },
    { id: 'settings', icon: 'settings', label: t('nav_settings') },
  ];

  const effectiveTheme = resolveEffectiveTheme(state.theme);
  const themeIcon = effectiveTheme === 'dark' ? 'light_mode' : 'dark_mode';
  const authLabel = state.user ? esc(displayUsername(state.user)) : 'Sign In';
  const authAria = state.user ? `Account: ${esc(displayUsername(state.user))}` : 'Sign In to Loopa';
  const authIcon = state.user ? 'account_circle' : 'login';

  const mainHtml = state.tab === 'search'
    ? renderSearch()
    : state.tab === 'settings'
      ? renderSettings()
      : renderHome();

  const shouldAnimatePrimary = Boolean(state.primaryAnimate);
  const overlaysHtml = `
    ${renderQuickAddFab()}
    ${state.tab === 'home' && state.activeStat !== null ? renderStatModal() : ''}
    ${state.quickAddType ? renderQuickAddModal() : ''}
    ${state.detailItem ? renderDetailSheet() : ''}
    ${state.collectionPickerItem ? renderCollectionPickerModal() : ''}
    ${state.confirmDeleteColId ? renderConfirmDeleteColModal() : ''}
    <div id="loopaToast" class="toast ${state.toast ? 'visible' : ''}" role="status" aria-live="polite">${esc(state.toast)}</div>
  `;

  const hasShell = Boolean(
    document.getElementById('loopaHeader') &&
    document.getElementById('loopaMainStage') &&
    document.getElementById('loopaStageActive') &&
    document.getElementById('loopaMobileBottomPill') &&
    document.getElementById('loopaOverlays')
  );

  if (!hasShell) {
    appRoot.innerHTML = `
      <header id="loopaHeader" class="loopa-header-outer" role="banner">
        <div class="loopa-header-wrap">
          <!-- Desktop Split Floating Islands (>= 1024px) -->
          <nav class="loopa-nav-desktop" aria-label="Primary navigation">
            <div class="island-group island-brand">
              <button type="button" class="nav-brand-group" data-nav="home" aria-label="Loopa Home">
                <span class="nav-brand-badge">
                  ${renderLoopaBrandMark(22, { stroke: 'var(--on-stage)', cutout: 'var(--stage-bg)' })}
                </span>
                <span>LOOPA</span>
              </button>
            </div>

            <div class="island-group island-links nav-center-links" aria-label="Views">
              <span class="nav-pill-indicator" aria-hidden="true"></span>
              ${navItems.map((n) => `
                <button type="button" class="nav-link-item ${state.tab === n.id ? 'active' : ''}" data-nav="${n.id}" aria-current="${state.tab === n.id ? 'page' : 'false'}">
                  <span class="material-symbols-rounded">${n.icon}</span>
                  <span class="nav-link-label">${esc(n.label)}</span>
                </button>
              `).join('')}
            </div>

            <div class="island-group island-actions nav-actions-right">
              <button type="button" class="nav-icon-btn" data-action="toggle-theme-quick" aria-label="Toggle light or dark theme" title="Toggle theme">
                <span class="material-symbols-rounded" style="font-size:18px;">${themeIcon}</span>
              </button>
              <button type="button" class="nav-account-pill ${state.user ? 'signed-in' : ''}" data-action="go-account" aria-label="${authAria}">
                <span class="material-symbols-rounded" style="font-size:18px;">${authIcon}</span>
                <span class="header-auth-name">${authLabel}</span>
              </button>
            </div>
          </nav>

          <!-- Mobile Split Floating Islands (< 1024px) -->
          <nav class="loopa-nav-mobile" aria-label="Mobile header">
            <div class="mobile-island mobile-island-brand">
              <button type="button" class="nav-brand-group" data-nav="home" aria-label="Loopa Home">
                <span class="nav-brand-badge" style="width:30px;height:30px;border-radius:9px;">
                  ${renderLoopaBrandMark(19, { stroke: 'var(--on-stage)', cutout: 'var(--stage-bg)' })}
                </span>
                <span style="font-size:16px;">LOOPA</span>
              </button>
            </div>

            <div class="mobile-island mobile-island-actions nav-actions-right">
              <button type="button" class="nav-icon-btn" data-action="toggle-theme-quick" aria-label="Toggle theme" style="width:44px;height:44px;min-width:44px;min-height:44px;">
                <span class="material-symbols-rounded" style="font-size:18px;">${themeIcon}</span>
              </button>
              <button type="button" class="nav-account-pill ${state.user ? 'signed-in' : ''}" data-action="go-account" aria-label="${authAria}" style="height:44px;min-height:44px;padding:0 12px 0 9px;font-size:12.5px;">
                <span class="material-symbols-rounded" style="font-size:17px;">${authIcon}</span>
                <span class="header-auth-name">${authLabel}</span>
              </button>
            </div>
          </nav>
        </div>
      </header>

      <div class="shell">
        <main id="loopaMainStage" class="main-stage">
          <div id="loopaStageActive" class="stage-incoming ${shouldAnimatePrimary ? 'anim-primary' : ''}">
            ${mainHtml}
          </div>
        </main>
      </div>

      <nav id="loopaMobileBottomPill" class="mobile-bottom-pill" aria-label="Bottom navigation">
        <span class="nav-pill-indicator" aria-hidden="true"></span>
        ${navItems.map((n) => `
          <button type="button" class="nav-link-item ${state.tab === n.id ? 'active' : ''}" data-nav="${n.id}" aria-current="${state.tab === n.id ? 'page' : 'false'}">
            <span class="material-symbols-rounded">${n.icon}</span>
            <span class="nav-link-label">${esc(n.label)}</span>
          </button>
        `).join('')}
      </nav>

      <div id="loopaOverlays">${overlaysHtml}</div>
    `;

    if (!window._loopaNavResizeBound) {
      window._loopaNavResizeBound = true;
      window.addEventListener('resize', () => syncNavPillIndicators({ animate: false }));
      document.fonts?.ready?.then(() => syncNavPillIndicators({ animate: false })).catch(() => {});
      if (typeof ResizeObserver !== 'undefined') {
        const ro = new ResizeObserver(() => syncNavPillIndicators({ animate: false }));
        document.querySelectorAll('.nav-center-links, .mobile-bottom-pill').forEach((el) => ro.observe(el));
      }
    }
  } else {
    // Update persistent chrome in-place so floating pills & sliding indicators never tear down
    const navLabelMap = Object.fromEntries(navItems.map((n) => [n.id, n.label]));
    document.querySelectorAll('.nav-center-links .nav-link-item, .mobile-bottom-pill .nav-link-item').forEach((btn) => {
      const id = btn.dataset.nav;
      const isActive = state.tab === id;
      btn.classList.toggle('active', isActive);
      btn.setAttribute('aria-current', isActive ? 'page' : 'false');
      const labelEl = btn.querySelector('.nav-link-label');
      if (labelEl && navLabelMap[id]) labelEl.textContent = navLabelMap[id];
    });
    document.querySelectorAll('#loopaHeader [data-action="toggle-theme-quick"] .material-symbols-rounded').forEach((ic) => {
      ic.textContent = themeIcon;
    });
    document.querySelectorAll('#loopaHeader [data-action="go-account"]').forEach((btn) => {
      btn.classList.toggle('signed-in', Boolean(state.user));
      btn.setAttribute('aria-label', authAria);
      const ic = btn.querySelector('.material-symbols-rounded');
      if (ic) ic.textContent = authIcon;
      const nameEl = btn.querySelector('.header-auth-name');
      if (nameEl) nameEl.innerHTML = authLabel;
    });

    const mainStage = document.getElementById('loopaMainStage');
    const stageActive = document.getElementById('loopaStageActive');
    mainStage.querySelectorAll('.stage-outgoing').forEach((oldEl) => oldEl.remove());

    stageActive.innerHTML = mainHtml;
    stageActive.classList.remove('anim-primary');
    if (stageActive._stageEnterAnim) {
      stageActive._stageEnterAnim.cancel();
      stageActive._stageEnterAnim = null;
    }
    if (shouldAnimatePrimary && typeof stageActive.animate === 'function') {
      const anim = stageActive.animate(
        [
          { opacity: 0, transform: 'translate3d(0, 10px, 0) scale(0.988)' },
          { opacity: 1, transform: 'translate3d(0, 0, 0) scale(1)' },
        ],
        { duration: 240, easing: 'cubic-bezier(0.22, 1.24, 0.36, 1)' }
      );
      stageActive._stageEnterAnim = anim;
      anim.onfinish = () => {
        if (stageActive._stageEnterAnim === anim) stageActive._stageEnterAnim = null;
      };
    }

    document.getElementById('loopaOverlays').innerHTML = overlaysHtml;
  }

  _lastRenderedDetailId = state.detailItem ? state.detailItem.id : null;
  if (state.detailItem && prevDetailId === state.detailItem.id && prevDetailScroll > 0) {
    const nextDetailEl = document.querySelector('.detail-drawer');
    if (nextDetailEl) nextDetailEl.scrollTop = prevDetailScroll;
  }

  state.primaryAnimate = false;
  state.collectionAnimateOpen = false;
  syncNavPillIndicators({ animate: shouldAnimatePrimary });
  bindAllEvents();

  const modalHandledFocus = syncModalFocusAndInert(prevFocusDesc, prevActiveEl);
  if (!modalHandledFocus && prevFocusDesc) {
    restoreFocusDescriptor(prevFocusDesc);
  }
}

function bindActionEvents(scope = document) {
  scope.querySelectorAll('[data-nav]').forEach((el) => {
    el.onclick = () => {
      const next = el.dataset.nav;
      const shouldBounce = state.tab !== next || Boolean(state.activeCollectionId);
      cancelCloseTimer('collection');
      cancelCloseTimer('detail');
      _navToken += 1;
      state.primaryAnimate = shouldBounce;
      state.tab = next;
      if (next === 'home') state.activeCollectionId = null;
      syncHistoryState('push');
      runWithViewTransition(() => {
        render();
      });
      if (shouldBounce) bounceFloatingIslands();
      if (next === 'search') {
        fetchPersonalizedRecommendations(false);
        fetchTrendingIfNeeded();
      }
    };
  });

  scope.querySelectorAll('[data-open-item]').forEach((el) => {
    const resolveRaw = () => {
      const itemId = el.dataset.openItem;
      const jsonStr = el.dataset.itemJson;
      let raw = findCatalogMatch(itemId);
      if (!raw && jsonStr) {
        try { raw = JSON.parse(jsonStr); } catch {}
      }
      if (!raw) {
        raw = state.searchResults.find((x) => x.id === itemId)
          || state.personalizedRecs.find((x) => x.id === itemId)
          || state.trendingFeed.find((x) => x.id === itemId);
      }
      return raw;
    };

    const triggerBtn = el.querySelector('[data-open-trigger]');
    const titleEl = el.querySelector('[data-open-title]');
    const openFromCard = (e) => {
      e.stopPropagation();
      const raw = resolveRaw();
      if (raw) {
        captureMorphOrigin(el);
        openDetailSheet(raw);
      }
    };
    if (triggerBtn) {
      triggerBtn.onclick = openFromCard;
      if (titleEl) titleEl.onclick = openFromCard;
    } else {
      el.onclick = (e) => {
        if (e.target.closest('button')) return;
        openFromCard(e);
      };
    }

    el.oncontextmenu = (e) => {
      e.preventDefault();
      e.stopPropagation();
      const raw = resolveRaw();
      if (raw) {
        openBentoContextMenu(el, raw, triggerBtn || el);
      }
    };
  });

  scope.querySelectorAll('[data-action]').forEach((el) => {
    el.onclick = async (e) => {
      e.stopPropagation();
      const act = el.dataset.action;

      if (act === 'toggle-duotone') {
        state.duotone = !state.duotone;
        applyTheme(false);
        el.classList.toggle('on', state.duotone);
        el.setAttribute('aria-checked', String(state.duotone));
        document.querySelectorAll('.poster-2x3, .detail-backdrop').forEach((node) => {
          node.classList.toggle('duotone', state.duotone);
        });
      } else if (act === 'open-bento-menu') {
        const card = el.closest('[data-open-item]');
        if (card) {
          const itemId = card.dataset.openItem;
          const jsonStr = card.dataset.itemJson;
          let raw = findCatalogMatch(itemId);
          if (!raw && jsonStr) {
            try { raw = JSON.parse(jsonStr); } catch {}
          }
          if (!raw) {
            raw = state.searchResults.find((x) => x.id === itemId)
              || state.personalizedRecs.find((x) => x.id === itemId)
              || state.trendingFeed.find((x) => x.id === itemId);
          }
          if (raw) {
            openBentoContextMenu(card, raw, el);
          }
        }
      } else if (act === 'toggle-theme-quick') {
        runCascadeThemeSwitch(el, () => {
          state.theme = resolveEffectiveTheme(state.theme) === 'dark' ? 'light' : 'dark';
          applyTheme(true);
        });
      } else if (act === 'inc-ep') {
        incrementEp(el.dataset.id);
      } else if (act === 'toggle-watched') {
        const target = findCatalogMatch(el.dataset.id) || state.detailItem;
        if (target) {
          setItemWatched(target, target.watchStatus !== 'completed');
          render();
        }
      } else if (act === 'toggle-fab') {
        state.fabOpen = !state.fabOpen;
        render();
      } else if (act === 'close-fab') {
        state.fabOpen = false;
        render();
      } else if (act === 'open-quick-add') {
        openQuickAddModal(el.dataset.type || 'movie');
      } else if (act === 'close-quick-add') {
        closeQuickAddAnimated();
      } else if (act === 'close-quick-add-scrim') {
        if (e.target === el) {
          closeQuickAddAnimated();
        }
      } else if (act === 'quick-add-type') {
        const nextType = el.dataset.val;
        state.quickAddType = nextType;
        state.quickAddDbSelected = null;
        state.quickAddDbMatches = [];
        if (nextType === 'anime' && state.quickAddEpisodesPerSeason === '8') {
          state.quickAddEpisodesPerSeason = '12';
        } else if (nextType === 'tv' && state.quickAddEpisodesPerSeason === '12') {
          state.quickAddEpisodesPerSeason = '8';
        }
        render();
        if (state.quickAddTitle.trim()) lookupQuickAddDbMatches(state.quickAddTitle);
      } else if (act === 'quick-add-watched') {
        state.quickAddWatched = el.dataset.val === 'yes';
        render();
      } else if (act === 'quick-add-pick-db') {
        const picked = state.quickAddDbMatches[Number(el.dataset.idx)];
        if (picked) {
          state.quickAddDbSelected = picked;
          state.quickAddTitle = picked.title;
          state.quickAddError = '';
          render();
        }
      } else if (act === 'quick-add-clear-db') {
        state.quickAddDbSelected = null;
        render();
      } else if (act === 'quick-add-submit') {
        submitQuickAdd();
      } else if (act === 'toggle-new-col') {
        state.newColOpen = !state.newColOpen;
        state.newColError = '';
        render();
        if (state.newColOpen) {
          setTimeout(() => document.getElementById('newColNameInput')?.focus(), 20);
        }
      } else if (act === 'pick-col-emoji') {
        state.newColEmoji = normalizeCollectionIcon(el.dataset.val);
        render();
      } else if (act === 'pick-col-accent') {
        state.newColAccent = Number(el.dataset.idx);
        render();
      } else if (act === 'create-col') {
        const nameInput = document.getElementById('newColNameInput');
        const val = (nameInput ? nameInput.value : state.newColName).trim();
        if (!val) {
          state.newColError = 'Please enter a collection name.';
          render();
          return;
        }
        const created = createCustomCollection(val, state.newColEmoji, state.newColAccent);
        state.newColOpen = false;
        state.newColName = '';
        state.newColError = '';
        if (created) showToast(`Created "${created.name}"`);
        render();
      } else if (act === 'toggle-m3-dropdown') {
        const ddId = el.dataset.dropdown;
        const opening = state.openDropdownId !== ddId;
        if (opening) {
          cancelCloseTimer('dropdown');
          state.openDropdownId = ddId;
          render();
          const menu = document.querySelector(`.m3-dropdown[data-dropdown-id="${cssEscapeVal(ddId)}"] .m3-dropdown-menu`);
          const targetOpt = menu?.querySelector('.m3-dropdown-item.active') || menu?.querySelector('.m3-dropdown-item');
          targetOpt?.focus();
        } else {
          closeDropdownAnimated();
        }
      } else if (act === 'pick-m3-dropdown') {
        const ddId = el.dataset.dropdown;
        const val = el.dataset.val ?? '';
        cancelCloseTimer('dropdown');
        state.openDropdownId = null;
        if (ddId === 'colSort') {
          state.collectionSort = val;
        } else if (ddId === 'quickAddCol') {
          state.quickAddCollectionId = val;
        }
        render();
        document.querySelector(`.m3-dropdown[data-dropdown-id="${cssEscapeVal(ddId)}"] .m3-dropdown-trigger`)?.focus();
      } else if (act === 'open-collection') {
        cancelCloseTimer('collection');
        _navToken += 1;
        captureMorphOrigin(el);
        state.collectionAnimateOpen = true;
        state.activeCollectionId = el.dataset.colId;
        state.collectionFormatFilter = 'all';
        state.collectionWatchedFilter = 'all';
        state.openDropdownId = null;
        syncHistoryState('push');
        render();
      } else if (act === 'close-collection') {
        closeCollectionAnimated();
      } else if (act === 'go-account') {
        const shouldBounce = state.tab !== 'settings' || Boolean(state.activeCollectionId);
        cancelCloseTimer('collection');
        _navToken += 1;
        state.primaryAnimate = shouldBounce;
        state.tab = 'settings';
        state.activeCollectionId = null;
        syncHistoryState('push');
        render();
        if (shouldBounce) bounceFloatingIslands();
        window.scrollTo?.({ top: 0, behavior: 'smooth' });
        if (!state.user) {
          setTimeout(() => document.getElementById('authEmailInput')?.focus(), 40);
        }
      } else if (act === 'toggle-auth-pass') {
        state.authPassVisible = !state.authPassVisible;
        const passInput = document.getElementById('authPassInput');
        if (passInput) {
          passInput.type = state.authPassVisible ? 'text' : 'password';
        }
        el.setAttribute('aria-label', state.authPassVisible ? 'Hide password' : 'Show password');
        el.setAttribute('aria-pressed', state.authPassVisible ? 'true' : 'false');
        const iconSpan = el.querySelector('.material-symbols-rounded');
        if (iconSpan) {
          iconSpan.textContent = state.authPassVisible ? 'visibility_off' : 'visibility';
        }
      } else if (act === 'request-delete-col') {
        const colId = el.dataset.colId;
        if (!colId || DEFAULT_COLLECTION_IDS.has(colId)) return;
        cancelCloseTimer('confirmDeleteCol');
        state.confirmDeleteColId = colId;
        syncHistoryState('push');
        render();
      } else if (act === 'close-confirm-delete-col') {
        closeConfirmDeleteColAnimated();
      } else if (act === 'close-confirm-delete-col-scrim') {
        if (e.target === el) {
          closeConfirmDeleteColAnimated();
        }
      } else if (act === 'confirm-delete-col' || act === 'delete-col') {
        const colId = el.dataset.colId || state.confirmDeleteColId;
        if (!colId || DEFAULT_COLLECTION_IDS.has(colId)) {
          state.confirmDeleteColId = null;
          render();
          return;
        }
        const targetCol = state.customCollections.find((c) => c.id === colId);
        const remainingCols = state.customCollections.filter((c) => c.id !== colId);
        const remainingMediaIds = new Set(remainingCols.flatMap((c) => c.mediaIds || []));
        state.customCollections = remainingCols;

        for (const mid of (targetCol?.mediaIds || [])) {
          if (remainingMediaIds.has(mid)) continue;
          const item = findCatalogMatch(mid);
          if (!item) continue;
          const defaultColId = defaultCollectionIdForMediaType(item.mediaType);
          const defaultCol = defaultColId ? state.customCollections.find((c) => c.id === defaultColId) : null;
          if (defaultCol) {
            linkItemToCollection(defaultCol.id, item);
          } else {
            state.catalog = state.catalog.filter((m) => m.id !== item.id);
            adapter.saveCatalogLocalOnly(state.catalog);
            adapter.removeMediaItem(item);
          }
        }

        if (state.user && state.customCollections.length === 0) {
          state.collectionsUserCleared = true;
          root.SBAuth?.updateUserMetadata?.({ collections_user_cleared: true }).catch(() => {});
        }
        if (typeof adapter.deleteCollection === 'function') {
          adapter.deleteCollection(colId, state.customCollections);
        } else {
          adapter.saveCustomCollections(state.customCollections);
        }
        state.confirmDeleteColId = null;
        if (state.activeCollectionId === colId) state.activeCollectionId = null;
        showToast('Collection removed');
        render();
      } else if (act === 'col-view-mode') {
        state.collectionViewMode = el.dataset.val;
        render();
      } else if (act === 'col-format') {
        state.collectionFormatFilter = el.dataset.val;
        render();
      } else if (act === 'col-watched-filter') {
        state.collectionWatchedFilter = el.dataset.val;
        render();
      } else if (act === 'stat-tile') {
        const idx = Number(el.dataset.idx);
        if (state.activeStat === idx) {
          closeStatModalAnimated();
        } else {
          cancelCloseTimer('stat');
          state.activeStat = idx;
          syncHistoryState('push');
          render();
        }
      } else if (act === 'close-stat-modal') {
        closeStatModalAnimated();
      } else if (act === 'close-stat-modal-scrim') {
        if (e.target === el) {
          closeStatModalAnimated();
        }
      } else if (act === 'open-stat-item') {
        const item = findCatalogMatch(el.dataset.id);
        if (item) {
          state.activeStat = null;
          captureMorphOrigin(el);
          openDetailSheet(item);
        }
      } else if (act === 'toggle-search-mode') {
        state.searchMode = state.searchMode === 'ai' ? 'fast' : 'ai';
        if (state.searchMode === 'fast' && state.searchQuery.trim()) {
          render();
          executeLiveSearch();
        } else {
          render();
        }
      } else if (act === 'search-mode') {
        state.searchMode = el.dataset.val;
        render();
        if (state.searchQuery.trim()) executeLiveSearch();
      } else if (act === 'search-filter') {
        state.searchFilter = el.dataset.val;
        document.querySelectorAll('.search-filter-strip [data-action="search-filter"]').forEach((chip) => {
          const isMatch = chip.dataset.val === state.searchFilter;
          chip.classList.toggle('active', isMatch);
          chip.setAttribute('aria-pressed', String(isMatch));
        });
        updateSearchRegionIfActive();
      } else if (act === 'run-search') {
        executeLiveSearch();
      } else if (act === 'clear-search') {
        clearTimeout(_searchDebounce);
        if (_searchAbort) {
          _searchAbort.abort();
          _searchAbort = null;
        }
        _searchSeq += 1;
        state.searchMode = 'fast';
        state.searchQuery = '';
        state.searchExecutedQuery = '';
        state.searchResults = [];
        state.searchLoading = false;
        state.searchError = '';
        render();
        fetchPersonalizedRecommendations(false);
      } else if (act === 'switch-to-ai-search') {
        state.searchMode = 'ai';
        render();
        executeLiveSearch();
      } else if (act === 'vibe-chip') {
        state.searchMode = 'ai';
        state.searchQuery = el.dataset.val;
        render();
        executeLiveSearch(el.dataset.val);
      } else if (act === 'refresh-recs') {
        fetchPersonalizedRecommendations(true);
      } else if (act === 'like-rec') {
        const title = el.dataset.title;
        if (title && !state.likedTitles.includes(title)) {
          state.likedTitles.push(title);
          storage.setItem('oracle_liked_titles', JSON.stringify(state.likedTitles));
        }
        showToast(`Liked "${title}"`);
      } else if (act === 'dislike-rec') {
        const title = el.dataset.title;
        if (title && !state.dislikedTitles.includes(title)) {
          state.dislikedTitles.push(title);
          storage.setItem('oracle_disliked_titles', JSON.stringify(state.dislikedTitles));
        }
        state.personalizedRecs = state.personalizedRecs.filter((r) => r.title !== title);
        updateSearchRegionIfActive();
        showToast(`Hidden "${title}"`);
      } else if (act === 'quick-add-lib') {
        const raw = state.searchResults.find((x) => x.id === el.dataset.itemId)
          || state.personalizedRecs.find((x) => x.id === el.dataset.itemId)
          || state.trendingFeed.find((x) => x.id === el.dataset.itemId)
          || findCatalogMatch(el.dataset.itemId);
        if (raw) {
          if (state.customCollections.length > 0) {
            state.collectionPickerItem = raw;
            state.collectionPickerMulti = true;
            state.pickerNewColOpen = false;
            state.pickerNewColName = '';
            render();
          } else {
            handleQuickAddFromSearch(raw);
          }
        }
      } else if (act === 'pick-search-collection') {
        const colId = el.dataset.colId;
        const raw = state.collectionPickerItem;
        if (raw && colId) {
          const { item, col, alreadyPresent } = addItemToCollection(colId, raw, 'plan_to_watch');
          state.collectionPickerItem = null;
          if (col) {
            showToast(alreadyPresent ? `"${item.title}" is already in ${col.name}` : `Added "${item.title}" to ${col.name}`);
          } else {
            showToast(`Added "${item.title}" to Library`);
          }
          render();
        }
      } else if (act === 'open-detail-collection-picker') {
        if (state.detailItem) {
          cancelCloseTimer('collectionPicker');
          state.collectionPickerItem = state.detailItem;
          state.collectionPickerMulti = true;
          state.pickerNewColOpen = false;
          state.pickerNewColName = '';
          syncHistoryState('push');
          render();
        }
      } else if (act === 'toggle-picker-new-col') {
        state.pickerNewColOpen = !state.pickerNewColOpen;
        render();
        if (state.pickerNewColOpen) {
          setTimeout(() => document.getElementById('pickerNewColInput')?.focus(), 20);
        }
      } else if (act === 'picker-create-col') {
        const inp = document.getElementById('pickerNewColInput');
        const name = (inp ? inp.value : state.pickerNewColName).trim();
        if (!name) return showToast('Enter a collection name');
        const created = createCustomCollection(name, '🎬', state.customCollections.length % 5);
        state.pickerNewColName = '';
        state.pickerNewColOpen = false;
        if (created && state.collectionPickerItem) {
          if (state.collectionPickerMulti) {
            toggleMediaInCollection(created.id, state.collectionPickerItem);
          } else {
            const { item, col } = addItemToCollection(created.id, state.collectionPickerItem, 'plan_to_watch');
            state.collectionPickerItem = null;
            showToast(col ? `Added "${item.title}" to ${col.name}` : `Created "${created.name}"`);
            render();
          }
        } else {
          render();
        }
      } else if (act === 'close-collection-picker') {
        closeCollectionPickerAnimated();
      } else if (act === 'close-collection-picker-scrim') {
        if (e.target === el) {
          closeCollectionPickerAnimated();
        }
      } else if (act === 'close-detail') {
        closeDetailAnimated();
      } else if (act === 'set-watched') {
        setItemWatched(state.detailItem, el.dataset.val === 'yes');
        render();
      } else if (act === 'remove-lib') {
        const item = findCatalogMatch(el.dataset.id);
        if (item) {
          item.watchStatus = 'none';
          state.catalog = state.catalog.filter((m) => m.id !== item.id);
          adapter.saveCatalogLocalOnly(state.catalog);
          adapter.removeMediaItem(item);
          if (state.detailItem?.id === item.id) state.detailItem.watchStatus = 'none';
          showToast(`Removed "${item.title}"`);
          render();
        }
      } else if (act === 'clear-rating') {
        const item = findCatalogMatch(el.dataset.id) || state.detailItem;
        if (item) {
          item.userRating = null;
          item.updatedAt = Date.now();
          if (state.detailItem?.id === item.id) state.detailItem = item;
          adapter.saveCatalog(state.catalog, item);
          showToast('Rating cleared');
          render();
        }
      } else if (act === 'clear-diary-date') {
        const item = findCatalogMatch(el.dataset.id) || state.detailItem;
        if (item) {
          item.diaryDate = '';
          item.updatedAt = Date.now();
          if (state.detailItem?.id === item.id) state.detailItem = item;
          adapter.saveCatalog(state.catalog, item);
          showToast('Watched date cleared');
          render();
        }
      } else if (act === 'set-rating') {
        const item = ensureInCatalog(state.detailItem, 'plan_to_watch');
        const nextVal = Number(el.dataset.val);
        item.userRating = item.userRating === nextVal ? null : nextVal;
        item.updatedAt = Date.now();
        state.detailItem = item;
        adapter.saveCatalog(state.catalog, item);
        showToast(item.userRating ? `Rated ${item.userRating}/10` : 'Rating cleared');
        render();
      } else if (act === 'toggle-col-item') {
        const raw = state.collectionPickerItem || state.detailItem || findCatalogMatch(el.dataset.id);
        if (raw) toggleMediaInCollection(el.dataset.colId, raw);
      } else if (act === 'toggle-detail-picker') {
        state.detailPickerOpen = !state.detailPickerOpen;
        render();
      } else if (act === 'detail-create-col') {
        const inp = document.getElementById('detailNewColInput');
        const name = (inp ? inp.value : state.detailNewColName).trim();
        if (!name) return showToast('Enter a collection name');
        const created = createCustomCollection(name, '🎬', state.customCollections.length % 5);
        state.detailNewColName = '';
        state.detailPickerOpen = false;
        if (created && state.detailItem) {
          toggleMediaInCollection(created.id, state.detailItem);
        } else {
          render();
        }
      } else if (act === 'save-notes-diary') {
        const item = ensureInCatalog(state.detailItem, 'plan_to_watch');
        const notesEl = document.getElementById('detailNotesInput');
        const dateEl = document.getElementById('detailDiaryDate');
        if (notesEl) item.personalNotes = notesEl.value;
        if (dateEl && dateEl.value) item.diaryDate = dateEl.value;
        item.updatedAt = Date.now();
        state.detailItem = item;
        adapter.saveCatalog(state.catalog, item);
        _saveNoteMorphedId = item.id;
        clearTimeout(_saveNoteMorphTimer);
        _saveNoteMorphTimer = setTimeout(() => {
          _saveNoteMorphedId = null;
          const btn = document.querySelector(`[data-action="save-notes-diary"][data-id="${cssEscapeVal(item.id)}"]`);
          if (btn) btn.textContent = 'Save Note';
        }, 1400);
        showToast('Saved personal note');
        render();
      } else if (act === 'select-season') {
        state.detailEpisodesExpanded = false;
        loadSeasonForDetail(state.detailItem, Number(el.dataset.season));
      } else if (act === 'toggle-episodes-expand') {
        state.detailEpisodesExpanded = !state.detailEpisodesExpanded;
        render();
      } else if (act === 'toggle-ep') {
        toggleEpisodeWatched(el.dataset.id, Number(el.dataset.season), Number(el.dataset.ep));
      } else if (act === 'mark-season-watched') {
        markSeasonWatched(el.dataset.id, Number(el.dataset.season));
      } else if (act === 'detail-sync') {
        if (state.user) {
          showToast('Syncing with Supabase…');
          const res = await adapter.syncNow(state.catalog, state.palette, state.theme, state.customCollections);
          if (Array.isArray(res?.remoteItems)) mergeRemoteCatalog(res.remoteItems);
          if (Array.isArray(res?.remoteCollections)) mergeRemoteCollections(res.remoteCollections);
          state.syncStatus = adapter.getSyncStatus();
          showToast(res.ok ? 'Cloud sync complete' : (res.error || 'Sync warning'));
          render();
        } else if (state.detailItem) {
          await openDetailSheet(state.detailItem);
          showToast('Metadata synced');
        }
      } else if (act === 'set-palette') {
        runCascadeThemeSwitch(el, () => {
          state.palette = el.dataset.val;
          applyTheme(true);
        });
      } else if (act === 'set-theme') {
        runCascadeThemeSwitch(el, () => {
          state.theme = el.dataset.val;
          applyTheme(true);
        });
      } else if (act === 'sign-in') {
        const email = document.getElementById('authEmailInput')?.value.trim();
        const pass = document.getElementById('authPassInput')?.value;
        if (!email || !pass) {
          state.authError = 'Enter both email and password.';
          render();
          return;
        }
        state.authLoading = true;
        state.authError = '';
        state.authMessage = '';
        render();
        try {
          const user = await adapter.signIn(email, pass);
          state.user = user;
          state.authPassInput = '';
          state.authPassVisible = false;
          await hydrateFromSupabase();
          showToast(`Signed in as ${user.email}`);
        } catch (err) {
          state.authError = err?.message || 'Sign in failed.';
        } finally {
          state.authLoading = false;
          render();
        }
      } else if (act === 'sign-up') {
        const email = document.getElementById('authEmailInput')?.value.trim();
        const pass = document.getElementById('authPassInput')?.value;
        if (!email || !pass || pass.length < 6) {
          state.authError = 'Enter a valid email and a password of at least 6 characters.';
          render();
          return;
        }
        state.authLoading = true;
        state.authError = '';
        state.authMessage = '';
        render();
        try {
          const res = await adapter.signUp(email, pass);
          if (res?.session?.user) {
            state.user = res.session.user;
            state.authPassInput = '';
            state.authPassVisible = false;
            await hydrateFromSupabase();
            showToast('Account created & signed in');
          } else {
            state.authMessage = 'Account created! Check your email inbox to verify before signing in.';
          }
        } catch (err) {
          state.authError = err?.message || 'Sign up failed.';
        } finally {
          state.authLoading = false;
          render();
        }
      } else if (act === 'sign-out') {
        try {
          await adapter.signOut();
          state.user = null;
          state.collectionsUserCleared = false;
          state.authEmailInput = '';
          state.authPassInput = '';
          state.authPassVisible = false;
          state.catalog = adapter.getGuestCatalog ? adapter.getGuestCatalog() : [];
          state.customCollections = adapter.getGuestCollections ? adapter.getGuestCollections() : structuredClone(DEFAULT_CUSTOM_COLLECTIONS);
          state.activeCollectionId = null;
          state.detailItem = null;
          state.collectionPickerItem = null;
          state.authMessage = '';
          state.authError = '';
          state.syncStatus = adapter.getSyncStatus();
          showToast('Signed out');
        } catch (err) {
          showToast(err?.message || 'Sign out error');
        }
        render();
      } else if (act === 'sync-now') {
        showToast('Syncing with Supabase…');
        const res = await adapter.syncNow(state.catalog, state.palette, state.theme, state.customCollections);
        if (Array.isArray(res?.remoteItems)) {
          mergeRemoteCatalog(res.remoteItems);
        }
        if (Array.isArray(res?.remoteCollections)) {
          mergeRemoteCollections(res.remoteCollections);
        }
        state.syncStatus = adapter.getSyncStatus();
        showToast(res.ok ? 'Cloud sync complete' : (res.error || 'Sync warning'));
        render();
      } else if (act === 'export-json') {
        downloadFile('loopa-watchlist.json', exportToJson(state.catalog), 'application/json');
        showToast('Exported Loopa JSON');
      } else if (act === 'export-csv') {
        downloadFile('loopa-watchlist.csv', exportToCsv(state.catalog), 'text/csv');
        showToast('Exported RFC 4180 CSV');
      } else if (act === 'trigger-import') {
        document.getElementById('importInput')?.click();
      }
    };
  });
}

function bindAllEvents() {
  bindActionEvents(document);

  if (!window._loopaDropdownClickBound) {
    window._loopaDropdownClickBound = true;
    document.addEventListener('click', (e) => {
      if (state.openDropdownId && !e.target.closest('.m3-dropdown')) {
        state.openDropdownId = null;
        render();
      }
    });
  }

  const newColNameInput = document.getElementById('newColNameInput');
  if (newColNameInput) {
    newColNameInput.oninput = (e) => { state.newColName = e.target.value; };
    newColNameInput.onkeydown = (e) => {
      if (e.key === 'Enter') {
        if (e.isComposing || e.keyCode === 229) return;
        e.preventDefault();
        document.querySelector('[data-action="create-col"]')?.click();
      }
    };
  }

  const detailNewColInput = document.getElementById('detailNewColInput');
  if (detailNewColInput) {
    detailNewColInput.oninput = (e) => { state.detailNewColName = e.target.value; };
  }

  const pickerNewColInput = document.getElementById('pickerNewColInput');
  if (pickerNewColInput) {
    pickerNewColInput.oninput = (e) => { state.pickerNewColName = e.target.value; };
    pickerNewColInput.onkeydown = (e) => {
      if (e.key === 'Enter') {
        if (e.isComposing || e.keyCode === 229) return;
        e.preventDefault();
        document.querySelector('[data-action="picker-create-col"]')?.click();
      }
    };
  }

  const detailRatingSlider = document.getElementById('detailRatingSlider');
  if (detailRatingSlider) {
    detailRatingSlider.oninput = (e) => {
      const val = Number(e.target.value);
      const pct = Math.round(((val - 1) / 9) * 100);
      e.target.style.setProperty('--slider-pct', `${pct}%`);
      const lbl = document.getElementById('detailRatingValueLabel');
      if (lbl) {
        const nextText = `★ ${val} / 10`;
        if (lbl.textContent !== nextText) {
          lbl.textContent = nextText;
          lbl.classList.remove('rating-pop');
          void lbl.offsetWidth;
          lbl.classList.add('rating-pop');
        }
      }
    };
    detailRatingSlider.onchange = (e) => {
      if (!state.detailItem) return;
      const val = Number(e.target.value);
      const item = ensureInCatalog(state.detailItem, 'plan_to_watch');
      item.userRating = val;
      item.updatedAt = Date.now();
      state.detailItem = item;
      _lastRatingPop = { id: item.id, ts: Date.now() };
      adapter.saveCatalog(state.catalog, item);
      showToast(`Rated ${val}/10`);
      render();
    };
  }

  const detailDiaryDate = document.getElementById('detailDiaryDate');
  if (detailDiaryDate) {
    detailDiaryDate.onchange = (e) => {
      if (!state.detailItem) return;
      const item = ensureInCatalog(state.detailItem, 'plan_to_watch');
      item.diaryDate = e.target.value || '';
      item.updatedAt = Date.now();
      state.detailItem = item;
      adapter.saveCatalog(state.catalog, item);
      showToast(item.diaryDate ? 'Watched date logged' : 'Watched date cleared');
      render();
    };
  }

  const quickAddTitleInput = document.getElementById('quickAddTitleInput');
  if (quickAddTitleInput) {
    quickAddTitleInput.oninput = (e) => {
      state.quickAddTitle = e.target.value;
      state.quickAddError = '';
      clearTimeout(_quickAddDebounce);
      _quickAddDebounce = setTimeout(() => {
        lookupQuickAddDbMatches(state.quickAddTitle);
      }, 240);
    };
    quickAddTitleInput.onkeydown = (e) => {
      if (e.key === 'Enter') {
        if (e.isComposing || e.keyCode === 229) return;
        e.preventDefault();
        submitQuickAdd();
      }
    };
  }

  const quickAddYearInput = document.getElementById('quickAddYearInput');
  if (quickAddYearInput) {
    quickAddYearInput.oninput = (e) => { state.quickAddYear = e.target.value; };
  }

  const quickAddSeasonsInput = document.getElementById('quickAddSeasonsInput');
  if (quickAddSeasonsInput) {
    quickAddSeasonsInput.oninput = (e) => {
      state.quickAddSeasons = e.target.value;
      updateQuickAddEpPreview();
    };
  }

  const quickAddEpsPerSeasonInput = document.getElementById('quickAddEpsPerSeasonInput');
  if (quickAddEpsPerSeasonInput) {
    quickAddEpsPerSeasonInput.oninput = (e) => {
      state.quickAddEpisodesPerSeason = e.target.value;
      updateQuickAddEpPreview();
    };
  }

  const searchInput = document.getElementById('searchInput');
  if (searchInput) {
    searchInput.oninput = (e) => {
      state.searchQuery = e.target.value;
      const trimmed = state.searchQuery.trim();
      const clr = document.getElementById('searchClearBtn');
      if (clr) clr.style.display = state.searchQuery ? 'inline-flex' : 'none';
      const promptsEl = document.getElementById('vibePromptsContainer') || document.getElementById('vibePromptsStrip');
      if (promptsEl) promptsEl.style.display = trimmed ? 'none' : 'flex';
      clearTimeout(_searchDebounce);
      if (!trimmed) {
        state.searchResults = [];
        state.searchExecutedQuery = '';
        state.searchLoading = false;
        updateSearchRegionIfActive();
        return;
      }
      if (state.searchMode === 'fast') {
        _searchDebounce = setTimeout(() => executeLiveSearch(), 280);
      }
    };
    searchInput.onkeydown = (e) => {
      if (e.key === 'Enter') {
        if (e.isComposing || e.keyCode === 229) return;
        e.preventDefault();
        clearTimeout(_searchDebounce);
        executeLiveSearch();
      }
    };
  }

  const authEmailInput = document.getElementById('authEmailInput');
  if (authEmailInput) {
    authEmailInput.oninput = (e) => { state.authEmailInput = e.target.value; };
  }

  const authPassInput = document.getElementById('authPassInput');
  if (authPassInput) {
    authPassInput.oninput = (e) => { state.authPassInput = e.target.value; };
    authPassInput.onkeydown = (e) => {
      if (e.key === 'Enter') {
        if (e.isComposing || e.keyCode === 229) return;
        e.preventDefault();
        document.querySelector('[data-action="sign-in"]')?.click();
      }
    };
  }

  const importInput = document.getElementById('importInput');
  if (importInput) {
    importInput.onchange = async (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      try {
        const text = await file.text();
        const { items, format } = parseImportPayload(text);
        const merged = [];
        items.forEach((imp) => {
          const item = ensureInCatalog(imp, imp.watchStatus || 'plan_to_watch');
          merged.push(item);
        });
        adapter.saveCatalogLocalOnly(state.catalog);
        merged.forEach((it) => adapter.upsertMediaItem(it));
        showToast(`Imported ${items.length} titles (${format})`);
        render();
      } catch (err) {
        showToast(`Import failed: ${err.message}`);
      }
    };
  }
}

function getPendingMutationSets() {
  const pendingQueue = root.OfflineSync?.getQueue ? root.OfflineSync.getQueue() : [];
  const pendingUpsertMediaKeys = new Set();
  const pendingRemoveMediaKeys = new Set();
  const pendingUpsertCollectionIds = new Set();
  const pendingDeleteCollectionIds = new Set();

  pendingQueue.forEach((op) => {
    if (op?.type === 'ADD' && op.data) {
      pendingUpsertMediaKeys.add(`${String(op.data.media_type || 'movie').toLowerCase()}_${Number(op.data.id)}`);
    } else if (op?.type === 'UPDATE' && op.keys) {
      pendingUpsertMediaKeys.add(`${String(op.keys.media_type || 'movie').toLowerCase()}_${Number(op.keys.id)}`);
    } else if (op?.type === 'REMOVE' && op.keys) {
      pendingRemoveMediaKeys.add(`${String(op.keys.media_type || 'movie').toLowerCase()}_${Number(op.keys.id)}`);
    } else if (op?.type === 'COLLECTION_UPSERT' && op.data?.id != null) {
      pendingUpsertCollectionIds.add(String(op.data.id));
    } else if (op?.type === 'COLLECTION_DELETE' && op.keys?.id != null) {
      pendingDeleteCollectionIds.add(String(op.keys.id));
    }
  });

  return {
    pendingUpsertMediaKeys,
    pendingRemoveMediaKeys,
    pendingUpsertCollectionIds,
    pendingDeleteCollectionIds,
  };
}

function mergeMediaItemPreservingHydration(existing, remoteItem, { preserveDiaryFromLocal = false } = {}) {
  if (!existing) return remoteItem;
  const existingSeasons = existing.seasons || [];
  const remoteSeasons = remoteItem.seasons || [];
  let mergedSeasons = remoteSeasons;

  if (existingSeasons.length > 0 && existingSeasons.some((s) => s._hydrated)) {
    const remoteWatchedMap = new Map();
    remoteSeasons.forEach((s) => {
      (s.episodes || []).forEach((ep) => {
        remoteWatchedMap.set(`${s.seasonNumber}:${ep.number}`, Boolean(ep.watched));
      });
    });
    mergedSeasons = existingSeasons.map((s) => ({
      ...s,
      episodes: (s.episodes || []).map((ep) => ({
        ...ep,
        watched: remoteWatchedMap.has(`${s.seasonNumber}:${ep.number}`)
          ? remoteWatchedMap.get(`${s.seasonNumber}:${ep.number}`)
          : Boolean(ep.watched),
      })),
    }));
  }

  return {
    ...existing,
    ...remoteItem,
    seasons: mergedSeasons,
    diaryDate: remoteItem.diaryDate || (preserveDiaryFromLocal ? existing.diaryDate : '') || '',
  };
}

function mergeRemoteCatalog(remoteItems) {
  if (!Array.isArray(remoteItems)) return;
  const { pendingUpsertMediaKeys, pendingRemoveMediaKeys } = getPendingMutationSets();
  const localById = new Map(state.catalog.map((i) => [i.id, i]));
  const localByKey = new Map(
    state.catalog.map((i) => [`${String(i.mediaType || 'movie').toLowerCase()}_${Number(i.numericId || 0)}`, i])
  );

  const next = [];
  const seenKeys = new Set();

  remoteItems.forEach((rem) => {
    const mediaKey = `${String(rem.mediaType || 'movie').toLowerCase()}_${Number(rem.numericId || 0)}`;
    if (pendingRemoveMediaKeys.has(mediaKey)) return;

    const loc = localById.get(rem.id) || localByKey.get(mediaKey);
    if (loc && pendingUpsertMediaKeys.has(mediaKey) && (loc.updatedAt || 0) > (rem.updatedAt || 0)) {
      next.push(loc);
    } else {
      next.push(mergeMediaItemPreservingHydration(loc, rem, { preserveDiaryFromLocal: pendingUpsertMediaKeys.has(mediaKey) }));
    }
    seenKeys.add(rem.id);
    seenKeys.add(mediaKey);
  });

  // Prune any local/SEED_CATALOG items not in Supabase unless queued as a pending local mutation
  state.catalog.forEach((loc) => {
    const mediaKey = `${String(loc.mediaType || 'movie').toLowerCase()}_${Number(loc.numericId || 0)}`;
    if (!seenKeys.has(loc.id) && !seenKeys.has(mediaKey) && pendingUpsertMediaKeys.has(mediaKey)) {
      next.push(loc);
    }
  });

  state.catalog = next;
  if (state.detailItem) {
    const updatedDetail = findCatalogMatch(state.detailItem);
    if (updatedDetail) {
      state.detailItem = updatedDetail;
    } else {
      state.detailItem.watchStatus = 'none';
    }
  }
  adapter.saveCatalogLocalOnly(state.catalog);
}

function mergeRemoteCollections(remoteCollections) {
  if (!Array.isArray(remoteCollections)) return;
  const { pendingUpsertCollectionIds, pendingDeleteCollectionIds } = getPendingMutationSets();
  const localById = new Map(state.customCollections.map((c) => [String(c.id), c]));

  const next = [];
  const seenIds = new Set();

  remoteCollections.forEach((rc) => {
    const colId = String(rc.id);
    if (pendingDeleteCollectionIds.has(colId)) return;
    const lc = localById.get(colId);
    if (lc && pendingUpsertCollectionIds.has(colId) && (lc.updatedAtMillis || 0) > (rc.updatedAtMillis || 0)) {
      next.push(lc);
    } else {
      next.push(rc);
    }
    seenIds.add(colId);
  });

  // Prune guest/deleted collections not in public.collections unless pending upload
  state.customCollections.forEach((lc) => {
    const colId = String(lc.id);
    if (!seenIds.has(colId) && pendingUpsertCollectionIds.has(colId)) {
      next.push(lc);
    }
  });

  state.customCollections = next;
  if (state.activeCollectionId && !String(state.activeCollectionId).startsWith('smart_')) {
    const stillExists = state.customCollections.some((c) => c.id === state.activeCollectionId);
    if (!stillExists) state.activeCollectionId = null;
  }
  if (typeof adapter.saveCustomCollectionsLocalOnly === 'function') {
    adapter.saveCustomCollectionsLocalOnly(state.customCollections, state.user?.id || null);
  }
}

function applyRealtimeEpisodeChange(eventType, epRow) {
  if (!epRow || epRow.media_id == null) return;
  const mType = String(epRow.media_type || 'tv').toLowerCase();
  const numId = Number(epRow.media_id);
  const sNum = Number(epRow.season_number) || 1;
  const epNum = Number(epRow.episode_number) || 1;
  const isWatched = eventType !== 'DELETE';
  const stableKey = `${mType}_${numId}`;

  const targets = [];
  const catItem = state.catalog.find(
    (m) => (Number(m.numericId) === numId && m.mediaType === mType) || m.id === stableKey
  );
  if (catItem) targets.push(catItem);
  if (
    state.detailItem &&
    state.detailItem !== catItem &&
    ((Number(state.detailItem.numericId) === numId && state.detailItem.mediaType === mType) || state.detailItem.id === stableKey)
  ) {
    targets.push(state.detailItem);
  }
  if (targets.length === 0) return;

  targets.forEach((item) => {
    if (!Array.isArray(item.seasons)) item.seasons = [];
    let season = item.seasons.find((s) => Number(s.seasonNumber) === sNum);
    if (!season) {
      season = { seasonNumber: sNum, episodes: [] };
      item.seasons.push(season);
      item.seasons.sort((a, b) => a.seasonNumber - b.seasonNumber);
    }
    if (!Array.isArray(season.episodes)) season.episodes = [];
    let ep = season.episodes.find((e) => Number(e.number) === epNum);
    if (!ep) {
      ep = {
        number: epNum,
        title: `Episode ${epNum}`,
        runtime: item.runtimeMinutes || (mType === 'anime' ? 24 : 45),
        synopsis: `Season ${sNum} · Episode ${epNum}`,
        watched: isWatched,
      };
      season.episodes.push(ep);
      season.episodes.sort((a, b) => a.number - b.number);
    } else {
      ep.watched = isWatched;
    }

    if (totalEps(item) > 0 && watchedEps(item) >= totalEps(item)) {
      item.watchStatus = 'completed';
      if (!item.diaryDate) item.diaryDate = todayIsoDate();
    } else if (!isWatched && item.watchStatus === 'completed') {
      item.watchStatus = watchedEps(item) > 0 ? 'watching' : 'plan_to_watch';
    } else if (isWatched && (item.watchStatus === 'none' || item.watchStatus === 'plan_to_watch')) {
      item.watchStatus = 'watching';
    }
    item.updatedAt = epRow.updated_at ? new Date(epRow.updated_at).getTime() : Date.now();
  });

  adapter.saveCatalogLocalOnly(state.catalog);
  render();
}

async function hydrateFromSupabase() {
  try {
    if (root.OfflineSync) {
      await root.OfflineSync.attemptSync();
    }
    const [remoteItems, remoteCollections, meta] = await Promise.all([
      adapter.fetchRemoteCatalog(),
      typeof adapter.fetchRemoteCollections === 'function' ? adapter.fetchRemoteCollections() : Promise.resolve(null),
      adapter.fetchUserMetadata(),
    ]);
    if (Array.isArray(remoteItems)) {
      mergeRemoteCatalog(remoteItems);
    }
    state.collectionsUserCleared = Boolean(meta?.collections_user_cleared);
    if (Array.isArray(remoteCollections)) {
      const { pendingDeleteCollectionIds } = getPendingMutationSets();
      if (
        remoteCollections.length === 0 &&
        !state.collectionsUserCleared &&
        pendingDeleteCollectionIds.size === 0
      ) {
        const now = Date.now();
        const starter = DEFAULT_CUSTOM_COLLECTIONS.map((c) => ({ ...c, mediaIds: [...c.mediaIds], updatedAtMillis: now }));
        state.customCollections = starter;
        if (typeof adapter.saveCustomCollectionsLocalOnly === 'function') {
          adapter.saveCustomCollectionsLocalOnly(starter, state.user?.id || null);
        }
        if (typeof adapter.createCollection === 'function') {
          await Promise.all(starter.map((col) => adapter.createCollection(col, starter)));
        }
      } else {
        mergeRemoteCollections(remoteCollections);
      }
    }
    if (meta) {
      if (meta.color_world) state.palette = normalizePaletteId(meta.color_world);
      if (meta.theme_mode === 'light' || meta.theme_mode === 'dark') state.theme = meta.theme_mode;
      applyTheme(false);
    }
    await adapter.initRealtime?.({
      onMediaUpsert: (remoteItem) => {
        if (!remoteItem) return;
        const idx = state.catalog.findIndex(
          (m) => m.id === remoteItem.id || (m.numericId === remoteItem.numericId && m.mediaType === remoteItem.mediaType)
        );
        if (idx >= 0) {
          if ((remoteItem.updatedAt || 0) >= (state.catalog[idx].updatedAt || 0)) {
            state.catalog[idx] = mergeMediaItemPreservingHydration(state.catalog[idx], remoteItem, { preserveDiaryFromLocal: true });
          }
        } else {
          state.catalog.unshift(remoteItem);
        }
        if (
          state.detailItem &&
          (state.detailItem.id === remoteItem.id ||
            (state.detailItem.numericId === remoteItem.numericId && state.detailItem.mediaType === remoteItem.mediaType))
        ) {
          state.detailItem = mergeMediaItemPreservingHydration(state.detailItem, remoteItem, { preserveDiaryFromLocal: true });
        }
        adapter.saveCatalogLocalOnly(state.catalog);
        render();
      },
      onMediaDelete: (oldId, mediaType) => {
        const numOldId = Number(oldId);
        const mType = mediaType ? String(mediaType).toLowerCase() : null;
        state.catalog = state.catalog.filter((m) => {
          if (mType) {
            return !(Number(m.numericId) === numOldId && m.mediaType === mType) && m.id !== `${mType}_${numOldId}`;
          }
          return Number(m.numericId) !== numOldId;
        });
        if (
          state.detailItem &&
          (mType
            ? ((Number(state.detailItem.numericId) === numOldId && state.detailItem.mediaType === mType) || state.detailItem.id === `${mType}_${numOldId}`)
            : Number(state.detailItem.numericId) === numOldId)
        ) {
          state.detailItem.watchStatus = 'none';
        }
        adapter.saveCatalogLocalOnly(state.catalog);
        render();
      },
      onEpisodeChange: (eventType, epRow) => {
        applyRealtimeEpisodeChange(eventType, epRow);
      },
      onCollectionUpsert: (remoteCol) => {
        if (!remoteCol) return;
        const idx = state.customCollections.findIndex((c) => String(c.id) === String(remoteCol.id));
        if (idx >= 0) {
          if ((remoteCol.updatedAtMillis || 0) >= (state.customCollections[idx].updatedAtMillis || 0)) {
            state.customCollections[idx] = remoteCol;
          }
        } else {
          state.customCollections.push(remoteCol);
        }
        if (typeof adapter.saveCustomCollectionsLocalOnly === 'function') {
          adapter.saveCustomCollectionsLocalOnly(state.customCollections, state.user?.id || null);
        }
        render();
      },
      onCollectionDelete: (colId) => {
        if (!colId) return;
        state.customCollections = state.customCollections.filter((c) => String(c.id) !== String(colId));
        if (state.activeCollectionId === String(colId)) {
          state.activeCollectionId = null;
        }
        if (typeof adapter.saveCustomCollectionsLocalOnly === 'function') {
          adapter.saveCustomCollectionsLocalOnly(state.customCollections, state.user?.id || null);
        }
        render();
      },
    });
  } catch {}
}

export async function boot() {
  await loadLocale('en');
  const explicitRtl = storage.getItem('loopa_rtl_explicit_v1') === 'true';
  const savedDir = storage.getItem('loopa_dir_v1');
  setDirection(explicitRtl && savedDir === 'rtl');

  if (typeof navigator !== 'undefined' && 'serviceWorker' in navigator) {
    const isLocalhost = typeof location !== 'undefined' &&
      (location.hostname === 'localhost' || location.hostname === '127.0.0.1');
    if (isLocalhost) {
      navigator.serviceWorker.getRegistrations()
        .then((regs) => regs.forEach((r) => r.unregister()))
        .catch(() => {});
      if (typeof caches !== 'undefined') {
        caches.keys()
          .then((keys) => keys.forEach((k) => caches.delete(k)))
          .catch(() => {});
      }
    } else {
      navigator.serviceWorker.register('./sw.js', { updateViaCache: 'none' }).catch(() => {});
    }
  }

  if (typeof document !== 'undefined') {
    document.addEventListener('keydown', (e) => {
      // 1. Dropdown keyboard navigation (ArrowDown/Up/Home/End/Escape-first)
      if (state.openDropdownId) {
        const ddWrap = document.querySelector(`.m3-dropdown[data-dropdown-id="${cssEscapeVal(state.openDropdownId)}"]`);
        if (ddWrap) {
          if (e.key === 'Escape') {
            e.preventDefault();
            e.stopPropagation();
            const ddId = state.openDropdownId;
            state.openDropdownId = null;
            render();
            document.querySelector(`.m3-dropdown[data-dropdown-id="${cssEscapeVal(ddId)}"] .m3-dropdown-trigger`)?.focus();
            return;
          }
          const opts = Array.from(ddWrap.querySelectorAll('.m3-dropdown-item'));
          if (opts.length && ['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(e.key)) {
            e.preventDefault();
            const cur = opts.indexOf(document.activeElement);
            let next = 0;
            if (e.key === 'ArrowDown') next = cur < 0 ? 0 : (cur + 1) % opts.length;
            else if (e.key === 'ArrowUp') next = cur < 0 ? opts.length - 1 : (cur - 1 + opts.length) % opts.length;
            else if (e.key === 'Home') next = 0;
            else if (e.key === 'End') next = opts.length - 1;
            opts[next]?.focus();
            return;
          }
        }
      }

      // 2. Focus trap inside topmost active modal / drawer / Bento menu
      if (e.key === 'Tab') {
        const top = getTopmostDialogInfo();
        if (top) {
          const focusables = getFocusableElements(top.el);
          if (focusables.length === 0) {
            e.preventDefault();
            top.el.focus?.();
            return;
          }
          const first = focusables[0];
          const last = focusables[focusables.length - 1];
          const active = document.activeElement;
          if (!top.el.contains(active)) {
            e.preventDefault();
            (e.shiftKey ? last : first).focus();
            return;
          }
          if (e.shiftKey && active === first) {
            e.preventDefault();
            last.focus();
            return;
          }
          if (!e.shiftKey && active === last) {
            e.preventDefault();
            first.focus();
            return;
          }
        }
      }

      // 3. Escape closes topmost overlay with clean exit animation and restores focus
      if (e.key === 'Escape') {
        if (document.getElementById('loopaBentoOverlay')) {
          closeBentoContextMenu();
        } else if (state.confirmDeleteColId) {
          closeConfirmDeleteColAnimated();
        } else if (state.collectionPickerItem) {
          closeCollectionPickerAnimated();
        } else if (state.detailItem) {
          closeDetailAnimated();
        } else if (state.quickAddType) {
          closeQuickAddAnimated();
        } else if (state.activeStat !== null) {
          closeStatModalAnimated();
        } else if (state.fabOpen) {
          state.fabOpen = false;
          render();
        }
      }
    });
  }

  if (typeof window !== 'undefined') {
    // Initialize history entry and listen for browser Back/Forward (LOOPA-023)
    const rawHash = (window.location.hash || '').replace(/^#/, '');
    if (rawHash === 'search') state.tab = 'search';
    else if (rawHash === 'settings') state.tab = 'settings';
    else if (rawHash.startsWith('collection/')) {
      state.tab = 'home';
      state.activeCollectionId = decodeURIComponent(rawHash.slice('collection/'.length)) || null;
    }
    syncHistoryState('replace');

    window.addEventListener('popstate', (ev) => {
      _isApplyingPopstate = true;
      try {
        const snap = ev.state && typeof ev.state === 'object' ? ev.state : null;
        const hash = (window.location.hash || '').replace(/^#/, '');
        const targetTab = snap?.tab || (hash === 'search' ? 'search' : hash === 'settings' ? 'settings' : 'home');
        const targetCol = snap?.activeCollectionId !== undefined
          ? snap.activeCollectionId
          : (hash.startsWith('collection/') ? decodeURIComponent(hash.slice('collection/'.length)) : null);
        const targetDetailId = snap?.detailId !== undefined
          ? snap.detailId
          : (hash.startsWith('detail/') ? decodeURIComponent(hash.slice('detail/'.length)) : null);
        const targetOverlay = snap?.overlay || null;

        // Close Bento menu with smooth exit animation without popping underlying route
        if (document.getElementById('loopaBentoOverlay') && targetOverlay !== 'bento') {
          closeBentoContextMenu({ updateHistory: false });
        }

        // Close stacked modals that are no longer active
        if (state.confirmDeleteColId && targetOverlay !== 'confirmDeleteCol') {
          closeConfirmDeleteColAnimated({ updateHistory: false });
        }
        if (state.collectionPickerItem && targetOverlay !== 'collectionPicker') {
          closeCollectionPickerAnimated({ updateHistory: false });
        }
        if (state.quickAddType && targetOverlay !== 'quickAdd') {
          closeQuickAddAnimated({ updateHistory: false });
        }
        if (state.activeStat !== null && targetOverlay !== 'stat') {
          closeStatModalAnimated({ updateHistory: false });
        }

        // Detail drawer back/forward
        if (state.detailItem && !targetDetailId) {
          closeDetailAnimated({ updateHistory: false });
        } else if (targetDetailId && state.detailItem?.id !== targetDetailId) {
          const match = findCatalogMatch(targetDetailId);
          if (match) {
            state.detailItem = match;
            state.detailAnimateOpen = true;
            render();
            state.detailAnimateOpen = false;
          }
        }

        // Collection detail back/forward
        if (state.activeCollectionId && !targetCol && !targetDetailId) {
          closeCollectionAnimated({ updateHistory: false });
        } else if (targetCol && state.activeCollectionId !== targetCol) {
          state.activeCollectionId = targetCol;
          state.collectionAnimateOpen = true;
        }

        // Primary tab back/forward
        if (state.tab !== targetTab) {
          state.tab = targetTab;
          state.primaryAnimate = true;
          render();
          bounceFloatingIslands();
          if (targetTab === 'search') {
            fetchPersonalizedRecommendations(false);
            fetchTrendingIfNeeded();
          }
        } else if (!state.detailItem && !state.activeCollectionId && !targetOverlay) {
          render();
        }
      } finally {
        _isApplyingPopstate = false;
      }
    });

    window.addEventListener('online', () => {
      if (state.user) {
        hydrateFromSupabase().then(() => render()).catch(() => {});
      }
    });
    const mq = window.matchMedia?.('(prefers-color-scheme: dark)');
    if (mq?.addEventListener) {
      mq.addEventListener('change', () => {
        if (state.theme === 'system') render();
      });
    }
  }

  if (root.OfflineSync?.onStatusChange) {
    root.OfflineSync.onStatusChange((st) => {
      state.syncStatus = st;
      if (state.tab === 'settings' || state.tab === 'home') render();
    });
  }

  if (typeof document !== 'undefined') {
    render();
  }

  try {
    const user = await adapter.getCurrentUser();
    if (user) {
      state.user = user;
      render();
      await hydrateFromSupabase();
      render();
    } else {
      state.user = null;
      if (state.catalog.length === 0) {
        state.catalog = adapter.getGuestCatalog ? adapter.getGuestCatalog() : [];
      }
      if (state.customCollections.length === 0 && storage.getItem('loopa_custom_collections_v1') === null) {
        state.customCollections = adapter.getGuestCollections ? adapter.getGuestCollections() : structuredClone(DEFAULT_CUSTOM_COLLECTIONS);
      }
      render();
    }
  } catch {}
}

if (typeof document !== 'undefined') {
  boot();
}
