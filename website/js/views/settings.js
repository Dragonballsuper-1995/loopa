import { t } from '../i18n.js?v=37';
import { esc } from '../dom-utils.js?v=36';
import {
  TRACKER_PROVIDERS,
  TRAKT_LIMITS_NOTE,
  getProviderMeta,
  maskToken,
  buildWebhookUrls,
} from '../tracker-sync.js?v=36';

function renderConnectedTrackersSection(ctx) {
  const { state } = ctx;
  const connections = state.trackerConnections || {};
  const webhookUrls = buildWebhookUrls({ userId: state.user?.id || null });
  const webhookExpanded = Boolean(state.webhookPanelOpen);
  const serverProviders = state.trackerServerStatus?.providers || null;

  return `
    <section class="settings-group" aria-labelledby="trackersHeading">
      <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:10px; flex-wrap:wrap;">
        <div>
          <h2 class="detail-label" id="trackersHeading" style="margin:0;">Connected Trackers &amp; Media Servers</h2>
          <p class="text-pretty" style="margin:6px 0 0; font-size:13px; color:var(--on-surface-variant);">
            Connect anime APIs, TMDB, or receive real-time scrobbles via webhook. Tokens stay local in your browser.
          </p>
        </div>
      </div>

      <div class="tracker-list">
        ${TRACKER_PROVIDERS.map((p) => {
          const conn = connections[p.id] || null;
          const isWebhook = p.id === 'webhook';
          const isConnected = isWebhook
            ? Boolean(conn?.connected)
            : Boolean(conn?.connected && (conn?.accessToken || conn?.sessionId));
          const isSyncing = state.trackerSyncingId === p.id;
          const serverCfg = serverProviders ? serverProviders[p.id] : null;
          const serverConfiguredLabel = serverCfg && serverCfg.oauthConfigured === true
            ? ' · OAuth ready'
            : '';

          let subtitle = p.description;
          if (isConnected && !isWebhook) {
            const parts = [];
            if (conn.username) parts.push(`@${conn.username}`);
            else if (conn.accessToken) parts.push(maskToken(conn.accessToken));
            if (conn.lastSyncedAt) {
              const dt = new Date(conn.lastSyncedAt);
              parts.push(`Synced ${dt.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`);
            }
            if (parts.length) subtitle = parts.join(' · ');
          }

          return `
            <div class="tracker-row">
              <div class="tracker-row-main">
                <span class="tracker-icon-box" aria-hidden="true">
                  <span class="material-symbols-rounded" style="font-size:20px;">${esc(p.icon)}</span>
                </span>
                <div style="flex:1; min-width:0;">
                  <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                    <strong style="font-size:14.5px;">${esc(p.name)}</strong>
                    <span class="tracker-status-chip ${isConnected ? 'connected' : ''}">
                      ${isWebhook ? (isConnected ? 'Ready' : 'Setup') : (isConnected ? 'Connected' : 'Not Connected')}
                    </span>
                  </div>
                  <div class="text-pretty" style="font-size:12.5px; color:var(--on-surface-variant); margin-top:3px;">
                    ${esc(subtitle)}${esc(serverConfiguredLabel)}
                  </div>
                  ${conn?.lastStatus && !isWebhook ? `
                    <div class="tabular" style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant); margin-top:3px;">
                      ${esc(conn.lastStatus)}
                    </div>
                  ` : ''}
                </div>
              </div>

              <div class="tracker-row-actions">
                ${isWebhook ? `
                  <button type="button" class="pill-toggle-btn primary" data-action="copy-webhook-url" data-webhook-key="generic">
                    <span class="material-symbols-rounded" style="font-size:18px;">content_copy</span>
                    ${state.webhookCopiedKey === 'generic' ? 'Copied' : 'Copy Webhook URL'}
                  </button>
                  <button type="button" class="pill-toggle-btn" data-action="toggle-webhook-panel" aria-expanded="${webhookExpanded ? 'true' : 'false'}">
                    <span class="material-symbols-rounded" style="font-size:18px;">${webhookExpanded ? 'expand_less' : 'expand_more'}</span>
                    ${webhookExpanded ? 'Hide URLs' : 'Client URLs'}
                  </button>
                ` : isConnected ? `
                  <button type="button" class="pill-toggle-btn primary" data-action="tracker-sync-now" data-provider="${esc(p.id)}" ${isSyncing ? 'disabled' : ''}>
                    <span class="material-symbols-rounded" style="font-size:18px;">sync</span>
                    ${isSyncing ? 'Syncing…' : 'Sync Now'}
                  </button>
                  <button type="button" class="pill-toggle-btn" data-action="open-tracker-modal" data-provider="${esc(p.id)}">
                    Manage
                  </button>
                  <button type="button" class="pill-toggle-btn outlined" data-action="tracker-disconnect" data-provider="${esc(p.id)}">
                    Disconnect
                  </button>
                ` : `
                  <button type="button" class="pill-toggle-btn primary" data-action="open-tracker-modal" data-provider="${esc(p.id)}">
                    <span class="material-symbols-rounded" style="font-size:18px;">add</span>
                    Connect
                  </button>
                `}
              </div>

              ${isWebhook && webhookExpanded ? `
                <div class="webhook-url-grid">
                  ${[
                    { key: 'jellyfin', label: 'Jellyfin Webhook', url: webhookUrls.jellyfin },
                    { key: 'kodi', label: 'Kodi Scrobbler', url: webhookUrls.kodi },
                    { key: 'plex', label: 'Plex Webhook', url: webhookUrls.plex },
                    { key: 'stremio', label: 'Stremio Companion', url: webhookUrls.stremio },
                  ].map((item) => `
                    <div class="webhook-url-row">
                      <div style="min-width:0; flex:1;">
                        <div class="detail-label" style="font-size:10.5px;">${esc(item.label)}</div>
                        <div class="webhook-url-text">${esc(item.url)}</div>
                      </div>
                      <button type="button" class="pill-toggle-btn" style="min-height:40px; padding:0 12px; font-size:12px;" data-action="copy-webhook-url" data-webhook-key="${esc(item.key)}">
                        <span class="material-symbols-rounded" style="font-size:16px;">content_copy</span>
                        ${state.webhookCopiedKey === item.key ? 'Copied' : 'Copy'}
                      </button>
                    </div>
                  `).join('')}
                  <div style="font-size:11px; color:var(--on-surface-variant); padding-top:2px;">
                    Protected webhook endpoint expects <code>X-Loopa-Client-Key</code> or <code>Authorization: Bearer &lt;token&gt;</code> header (accepts JSON or Plex multipart payload).
                  </div>
                </div>
              ` : ''}
            </div>
          `;
        }).join('')}
      </div>

      <div class="tracker-note-card" role="note">
        <span class="material-symbols-rounded" style="font-size:19px; color:var(--accent-ink); flex-shrink:0;" aria-hidden="true">info</span>
        <div class="text-pretty" style="font-size:12.5px; color:var(--on-surface-variant); line-height:1.45;">
          <strong style="color:var(--on-surface);">Why is Trakt file-import only?</strong>
          ${esc(TRAKT_LIMITS_NOTE)}
        </div>
      </div>
    </section>
  `;
}

export function renderTrackerModal(ctx) {
  const { state } = ctx;
  const providerId = state.trackerModalProvider;
  if (!providerId) return '';
  const meta = getProviderMeta(providerId);
  if (!meta) return '';
  const conn = (state.trackerConnections || {})[providerId] || {};
  const canOAuth = meta.authMode === 'oauth_or_token' || meta.authMode === 'oauth_pkce_or_token';
  const showClientId = canOAuth && meta.id !== 'kitsu';
  const helpUrl = meta.tokenHelpUrl && /^https:\/\//i.test(meta.tokenHelpUrl) ? meta.tokenHelpUrl : '';

  return `
    <div class="quick-add-scrim" data-action="close-tracker-modal-scrim">
      <div class="quick-add-modal" role="dialog" aria-modal="true" aria-labelledby="trackerModalHeading">
        <div style="display:flex; justify-content:space-between; align-items:center; gap:10px;">
          <div style="min-width:0;">
            <h2 id="trackerModalHeading" style="margin:0; font-family:var(--font-wide); font-weight:700; font-size:20px;">Connect ${esc(meta.name)}</h2>
            <div style="font-size:12.5px; color:var(--on-surface-variant); margin-top:4px;">
              ${esc(meta.description)}
            </div>
          </div>
          <button type="button" class="icon-btn-48" data-action="close-tracker-modal" aria-label="Close">
            <span class="material-symbols-rounded">close</span>
          </button>
        </div>

        <div class="quick-add-field">
          <label class="detail-label" for="trackerTokenInput">Personal Access Token (Instant)</label>
          <input
            id="trackerTokenInput"
            class="m3-input"
            type="password"
            autocomplete="off"
            placeholder="${esc(meta.tokenPlaceholder || 'Paste Bearer token')}"
            value="${esc(state.trackerModalToken || '')}"
          />
          ${conn.accessToken ? `
            <div class="tabular" style="font-family:var(--font-mono); font-size:11px; color:var(--on-surface-variant);">
              Current saved token: ${esc(maskToken(conn.accessToken))}
            </div>
          ` : ''}
          ${helpUrl ? `
            <a class="watch-tmdb-link" href="${esc(helpUrl)}" target="_blank" rel="noopener noreferrer" style="align-self:flex-start;">
              Open ${esc(meta.name)} Developer Settings
              <span class="material-symbols-rounded" style="font-size:14px;" aria-hidden="true">open_in_new</span>
            </a>
          ` : ''}
        </div>

        ${showClientId ? `
          <div class="quick-add-field" style="padding-top:6px; border-top:1px solid var(--outline-variant);">
            <label class="detail-label" for="trackerClientIdInput">OAuth Client ID (Optional${meta.authMode === 'oauth_pkce_or_token' ? ' · PKCE' : ''})</label>
            <input
              id="trackerClientIdInput"
              class="m3-input"
              type="text"
              autocomplete="off"
              placeholder="Client ID for browser OAuth flow"
              value="${esc(state.trackerModalClientId ?? conn.clientId ?? '')}"
            />
            <button type="button" class="pill-toggle-btn outlined" style="align-self:flex-start;" data-action="tracker-start-oauth" data-provider="${esc(meta.id)}">
              <span class="material-symbols-rounded" style="font-size:18px;">open_in_new</span>
              Continue with ${esc(meta.name)} OAuth
            </button>
          </div>
        ` : ''}

        ${!meta.supportsDirectBrowserSync ? `
          <div class="tracker-note-card" role="note">
            <span class="material-symbols-rounded" style="font-size:18px; color:var(--accent-ink); flex-shrink:0;" aria-hidden="true">info</span>
            <span style="font-size:12px; color:var(--on-surface-variant);">
              Direct browser sync may be restricted by ${esc(meta.name)} CORS/CSP headers unless proxied via the Loopa Worker. Token metadata is still saved locally.
            </span>
          </div>
        ` : ''}

        ${state.trackerModalError ? `<p class="inline-error" role="alert">${esc(state.trackerModalError)}</p>` : ''}

        <div style="display:flex; justify-content:flex-end; gap:10px; flex-wrap:wrap; margin-top:4px;">
          <button type="button" class="pill-toggle-btn" data-action="close-tracker-modal">Cancel</button>
          <button type="button" class="pill-toggle-btn primary" data-action="tracker-save-token" data-provider="${esc(meta.id)}">
            <span class="material-symbols-rounded" style="font-size:18px;">check</span>
            Save &amp; Connect
          </button>
        </div>
      </div>
    </div>
  `;
}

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

      <!-- Connected Trackers & Media Servers -->
      ${renderConnectedTrackersSection(ctx)}

      <!-- Data Portability -->
      <section class="settings-group" aria-labelledby="portabilityHeading">
        <div>
          <h2 class="detail-label" id="portabilityHeading" style="margin:0;">${t('settings_portability')}</h2>
          <p class="text-pretty" style="margin:6px 0 0; font-size:13px; color:var(--on-surface-variant);">
            Import <strong>Netflix <code>ViewingActivity.csv</code></strong>, <strong>TV Time GDPR CSV</strong>, <strong>Letterboxd CSV</strong>, <strong>IMDb CSV</strong>, <strong>MyAnimeList XML</strong>, <strong>Trakt JSON</strong>, or <strong>Loopa JSON</strong>.
          </p>
        </div>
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
        <div class="tracker-note-card" role="note">
          <span class="material-symbols-rounded" style="font-size:18px; color:var(--accent-ink); flex-shrink:0;" aria-hidden="true">info</span>
          <div class="text-pretty" style="font-size:12px; color:var(--on-surface-variant); line-height:1.45;">
            <strong style="color:var(--on-surface);">Netflix tip:</strong> Open Netflix on web → <em>Account → Profiles → Viewing activity → Download all</em> to save <code>ViewingActivity.csv</code>.
          </div>
        </div>
        ${state.importError ? `<div class="inline-error" role="alert" id="importErrorBox">${esc(state.importError)}</div>` : ''}
      </section>
    </div>
  `;
}
