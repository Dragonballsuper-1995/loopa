/**
 * Loopa PWA — Shared DOM, escaping, poster & date helpers (LOOPA-079, LOOPA-097).
 */

export const LOCAL_FALLBACK_POSTERS = new Set([
  './assets/fallback-odyssey.webp',
  './assets/fallback-thriller.webp',
  './assets/fallback-anime.webp',
  './assets/fallback-synthwave.webp',
]);

export function esc(str) {
  if (str === null || str === undefined) return '';
  return String(str).replace(/[&<>"']/g, (m) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  }[m]));
}

export function formatTitlesCount(count) {
  return `${count} ${count === 1 ? 'title' : 'titles'}`;
}

export function cleanImageUrl(url) {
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

export function renderPosterMedia(url, title, { fallbackClass = '', loadingAttr = 'lazy', imgStyle = '', alt = null } = {}) {
  const cleanUrl = cleanImageUrl(url);
  const safeTitle = esc(title || 'Untitled');
  const altText = alt !== null ? esc(alt) : safeTitle;
  if (!cleanUrl) {
    return `<div class="poster-title-fallback ${fallbackClass}">${safeTitle}</div>`;
  }
  const loading = loadingAttr ? ` loading="${loadingAttr}" decoding="async"` : ' decoding="async"';
  const style = imgStyle ? ` style="${imgStyle}"` : '';
  return `
    <img class="loopa-poster-img" src="${esc(cleanUrl)}" alt="${altText}"${loading}${style} />
    <div class="poster-title-fallback ${fallbackClass}" hidden>${safeTitle}</div>
  `;
}

export function bindPosterErrorFallback(rootRef) {
  if (typeof document === 'undefined' || window._loopaImgErrListenerBound) return;
  window._loopaImgErrListenerBound = true;
  document.addEventListener('error', (ev) => {
    const target = ev.target;
    if (!(target instanceof HTMLImageElement)) return;
    if (target.classList.contains('watch-provider-logo')) {
      target.style.display = 'none';
      return;
    }
    if (!target.classList.contains('loopa-poster-img') && !target.classList.contains('detail-backdrop')) return;
    if (!target.dataset.proxyTried && rootRef.API?.proxyPosterFallback) {
      const proxyUrl = rootRef.API.proxyPosterFallback(target.src);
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

export function readJsonList(storage, key) {
  try {
    const val = JSON.parse(storage.getItem(key) || '[]');
    return Array.isArray(val) ? val : [];
  } catch (err) {
    console.warn(`[loopa] Failed to parse stored list "${key}":`, err);
    return [];
  }
}

export function todayIsoDate() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export function formatDiaryDisplayDate(isoDate) {
  if (!isoDate) return '';
  try {
    const d = new Date(`${isoDate}T00:00:00`);
    if (Number.isNaN(d.getTime())) return isoDate;
    return d.toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
  } catch (err) {
    console.warn('[loopa] Invalid diary date format:', isoDate, err);
    return isoDate;
  }
}

export function renderLoopaBrandMark(size = 36, { stroke = 'var(--on-stage)', cutout = 'var(--stage-bg)' } = {}) {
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
