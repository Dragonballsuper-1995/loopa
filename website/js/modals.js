/**
 * Loopa PWA — Modal focus descriptor, focusable query & shell inert helpers (LOOPA-006, LOOPA-079).
 */

export function cssEscapeVal(val) {
  if (typeof CSS !== 'undefined' && typeof CSS.escape === 'function') return CSS.escape(String(val));
  return String(val).replace(/["\\]/g, '\\$&');
}

export function captureFocusDescriptor(el) {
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
  const supportsSelection = el.tagName === 'TEXTAREA'
    || (el.tagName === 'INPUT' && /^(text|search|url|tel|password)$/i.test(el.type || 'text'));
  if (supportsSelection) {
    try {
      if (typeof el.selectionStart === 'number') {
        info.selStart = el.selectionStart;
        info.selEnd = el.selectionEnd;
      }
    } catch (err) {
      console.warn('[loopa] Could not read input selection range:', err);
    }
  }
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

export function restoreFocusDescriptor(desc) {
  if (!desc?.selector || typeof document === 'undefined') return false;
  const target = document.querySelector(desc.selector);
  if (!target || (target.offsetParent === null && target.getClientRects?.().length === 0)) return false;
  try {
    target.focus({ preventScroll: true });
    if (desc.selStart !== null && typeof target.setSelectionRange === 'function') {
      target.setSelectionRange(desc.selStart, desc.selEnd ?? desc.selStart);
    }
    return true;
  } catch (err) {
    console.warn('[loopa] Could not restore focus target:', desc.selector, err);
    return false;
  }
}

export function getFocusableElements(container) {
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

export function setAppShellInert(inertVal) {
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

export function releaseInertIfNoOpenModal() {
  if (typeof document === 'undefined') return;
  const stillOpen = document.querySelector(
    '.detail-drawer:not(.closing), .quick-add-scrim:not(.closing), #loopaBentoOverlay:not([data-closing="1"])'
  );
  if (!stillOpen) {
    setAppShellInert(false);
  }
}
