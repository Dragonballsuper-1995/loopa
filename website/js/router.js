/**
 * Loopa PWA — History hash routing & View Transition helpers (LOOPA-023, LOOPA-079).
 */

export function buildHistoryHash(snap) {
  if (snap?.detailId) return `#detail/${encodeURIComponent(snap.detailId)}`;
  if (snap?.activeCollectionId) return `#collection/${encodeURIComponent(snap.activeCollectionId)}`;
  if (snap?.tab === 'search') return '#search';
  if (snap?.tab === 'settings') return '#settings';
  return '#home';
}

export function parseLocationHash(rawHash = '') {
  const clean = String(rawHash || '').replace(/^#/, '');
  if (clean === 'search') return { tab: 'search', activeCollectionId: null, detailId: null };
  if (clean === 'settings') return { tab: 'settings', activeCollectionId: null, detailId: null };
  if (clean.startsWith('collection/')) {
    return {
      tab: 'home',
      activeCollectionId: decodeURIComponent(clean.slice('collection/'.length)) || null,
      detailId: null,
    };
  }
  if (clean.startsWith('detail/')) {
    return {
      tab: 'home',
      activeCollectionId: null,
      detailId: decodeURIComponent(clean.slice('detail/'.length)) || null,
    };
  }
  return { tab: 'home', activeCollectionId: null, detailId: null };
}

export function pushOrReplaceHistory(snap, mode = 'push') {
  if (typeof window === 'undefined' || !window.history) return;
  const hash = buildHistoryHash(snap);
  try {
    if (mode === 'replace') {
      window.history.replaceState(snap, '', hash);
    } else {
      window.history.pushState(snap, '', hash);
    }
  } catch (err) {
    console.warn('[loopa] History API update failed:', err);
  }
}

export function popHistoryIfMatching(predicate, fallbackReplace) {
  if (typeof window === 'undefined' || !window.history) return;
  if (predicate(window.history.state)) {
    try {
      window.history.back();
      return;
    } catch (err) {
      console.warn('[loopa] History back failed, falling back to replaceState:', err);
    }
  }
  if (typeof fallbackReplace === 'function') fallbackReplace();
}

export function runWithViewTransition(updateFn) {
  if (typeof document !== 'undefined' && typeof document.startViewTransition === 'function') {
    try {
      document.startViewTransition(() => {
        updateFn();
      });
      return;
    } catch (err) {
      console.warn('[loopa] View transition fallback triggered:', err);
    }
  }
  updateFn();
}
