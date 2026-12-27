import { t } from '../i18n.js?v=34';
import { esc } from '../dom-utils.js?v=34';

export function renderSettings(ctx) {
  const { state, adapter, WORLDS } = ctx;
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
        ${state.importError ? `<div class="inline-error" role="alert" id="importErrorBox">${esc(state.importError)}</div>` : ''}
      </section>
    </div>
  `;
}
