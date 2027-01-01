import {
  App,
  applyDocumentTheme,
  applyHostStyleVariables,
} from '@modelcontextprotocol/ext-apps';

const panelId = `panel_${Math.random().toString(36).slice(2, 10)}`;
const app = new App({ name: 'AgyPocket', version: '1.2.0' }, {});

const THEME_STORAGE_KEY = 'agypocket.panel.theme';
let latestSnapshot = null;
let canSendMessage = false;
let hostTheme = 'dark';
let currentTheme = 'dark';
let lastHostTheme = '';
let activeTab = 'pair';
let pollRunning = false;
let destroyed = false;
let previewMode = false;
let activeDropdownSelectId = null;
let modalConfirmHandler = null;

const el = {
  brandDot: document.getElementById('brandDot'),
  versionTag: document.getElementById('versionTag'),
  bridgeBadge: document.getElementById('bridgeBadge'),
  clientsBadge: document.getElementById('clientsBadge'),
  clientsDot: document.getElementById('clientsDot'),
  clientsCount: document.getElementById('clientsCount'),
  refreshBtn: document.getElementById('refreshBtn'),
  themeToggleBtn: document.getElementById('themeToggleBtn'),
  themeIconSun: document.getElementById('themeIconSun'),
  themeIconMoon: document.getElementById('themeIconMoon'),

  tabBtnPair: document.getElementById('tabBtnPair'),
  tabBtnQueue: document.getElementById('tabBtnQueue'),
  tabBtnOta: document.getElementById('tabBtnOta'),
  queueTabBadge: document.getElementById('queueTabBadge'),
  otaTabBadge: document.getElementById('otaTabBadge'),
  tabPanePair: document.getElementById('tabPanePair'),
  tabPaneQueue: document.getElementById('tabPaneQueue'),
  tabPaneOta: document.getElementById('tabPaneOta'),
  paneScroll: document.getElementById('paneScroll'),

  kpiPort: document.getElementById('kpiPort'),
  kpiBridgeState: document.getElementById('kpiBridgeState'),
  kpiBridgeSub: document.getElementById('kpiBridgeSub'),
  kpiQueueCard: document.getElementById('kpiQueueCard'),
  kpiPendingCount: document.getElementById('kpiPendingCount'),
  kpiDesktopState: document.getElementById('kpiDesktopState'),
  kpiQueueSub: document.getElementById('kpiQueueSub'),
  kpiPolicyCard: document.getElementById('kpiPolicyCard'),
  kpiPolicyMode: document.getElementById('kpiPolicyMode'),
  kpiPolicyState: document.getElementById('kpiPolicyState'),
  kpiPolicySub: document.getElementById('kpiPolicySub'),

  lanChip: document.getElementById('lanChip'),
  qrWrap: document.getElementById('qrWrap'),
  copyPinBtn: document.getElementById('copyPinBtn'),
  pinDisplay: document.getElementById('pinDisplay'),
  pairHintText: document.getElementById('pairHintText'),
  urlText: document.getElementById('urlText'),
  quickCopyUrlBtn: document.getElementById('quickCopyUrlBtn'),
  ifaceCountHint: document.getElementById('ifaceCountHint'),
  ipSelect: document.getElementById('ipSelect'),
  ipSelectTrigger: document.getElementById('ipSelectTrigger'),
  ipTriggerIp: document.getElementById('ipTriggerIp'),
  ipTriggerName: document.getElementById('ipTriggerName'),
  ipTriggerTag: document.getElementById('ipTriggerTag'),
  copyUrlBtn: document.getElementById('copyUrlBtn'),
  openUrlBtn: document.getElementById('openUrlBtn'),
  rotateBtn: document.getElementById('rotateBtn'),
  devicesCountChip: document.getElementById('devicesCountChip'),
  connectedClientsList: document.getElementById('connectedClientsList'),

  allowSendToggle: document.getElementById('allowSendToggle'),
  autoInjectToggle: document.getElementById('autoInjectToggle'),
  waitIdleToggle: document.getElementById('waitIdleToggle'),
  desktopStateTag: document.getElementById('desktopStateTag'),
  testInjectBtn: document.getElementById('testInjectBtn'),
  queueList: document.getElementById('queueList'),

  otaCountChip: document.getElementById('otaCountChip'),
  appUpdatesList: document.getElementById('appUpdatesList'),

  dropdownMenu: document.getElementById('ceramicDropdownMenu'),
  toastHost: document.getElementById('toastHost'),
  toastDot: document.getElementById('toastDot'),
  toastText: document.getElementById('toastText'),

  confirmModalMask: document.getElementById('confirmModalMask'),
  confirmModalIcon: document.getElementById('confirmModalIcon'),
  confirmModalTitle: document.getElementById('confirmModalTitle'),
  confirmModalDesc: document.getElementById('confirmModalDesc'),
  confirmModalDetail: document.getElementById('confirmModalDetail'),
  confirmModalClose: document.getElementById('confirmModalClose'),
  confirmModalCancel: document.getElementById('confirmModalCancel'),
  confirmModalOk: document.getElementById('confirmModalOk'),
};

/* ============================================================================
   SVG Icon Helpers (Zero System Emojis · Minimal 1.9px Stroke Inline SVGs)
   ============================================================================ */
const SVG_CHECK =
  '<svg class="icon-svg item-check" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="20 6 9 17 4 12" /></svg>';
const SVG_PHONE =
  '<svg class="icon-svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.95" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="6" y="2" width="12" height="20" rx="2.5" /><path d="M11 18h2" /></svg>';
const SVG_GLOBE =
  '<svg class="icon-svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.95" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9" /><path d="M3 12h18" /><path d="M12 3a13.5 13.5 0 0 1 0 18 13.5 13.5 0 0 1 0-18Z" /></svg>';
const SVG_ALERT =
  '<svg class="icon-svg" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" /><line x1="12" y1="9" x2="12" y2="13" /><line x1="12" y1="17" x2="12.01" y2="17" /></svg>';
const SVG_SEND =
  '<svg class="icon-svg" width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><line x1="22" y1="2" x2="11" y2="13" /><polygon points="22 2 15 22 11 13 2 9 22 2" /></svg>';
const SVG_IMAGE =
  '<svg class="icon-svg" width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="4" width="18" height="16" rx="2" /><circle cx="8.5" cy="9.5" r="1.5" /><polyline points="21 15 16 10 5 20" /></svg>';
const SVG_INBOX =
  '<svg class="icon-svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="22 12 16 12 14 15 10 15 8 12 2 12" /><path d="M5.45 5.11L2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z" /></svg>';
const SVG_PACKAGE =
  '<svg class="icon-svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z" /><polyline points="3.27 6.96 12 12.01 20.73 6.96" /><line x1="12" y1="22.08" x2="12" y2="12" /></svg>';
const SVG_BROADCAST =
  '<svg class="icon-svg" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4.9 19.1C1 15.2 1 8.8 4.9 4.9" /><path d="M7.8 16.2c-2.3-2.3-2.3-6.1 0-8.5" /><circle cx="12" cy="12" r="2" /><path d="M16.2 7.8c2.3 2.3 2.3 6.1 0 8.5" /><path d="M19.1 4.9C23 8.8 23 15.2 19.1 19.1" /></svg>';
const SVG_RELAY =
  '<svg class="icon-svg" width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M7 17L17 7" /><polyline points="7 7 17 7 17 17" /></svg>';

/* ============================================================================
   Core Utilities
   ============================================================================ */
function escapeHtml(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function parseHashParams() {
  const raw = String(window.location.hash || '').replace(/^#/, '');
  const params = new URLSearchParams(raw);
  return params;
}

function formatTimeShort(iso) {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const hh = String(d.getHours()).padStart(2, '0');
  const mm = String(d.getMinutes()).padStart(2, '0');
  const ss = String(d.getSeconds()).padStart(2, '0');
  return `${hh}:${mm}:${ss}`;
}

function formatDateTimeCompact(iso) {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const mo = String(d.getMonth() + 1).padStart(2, '0');
  const da = String(d.getDate()).padStart(2, '0');
  const hh = String(d.getHours()).padStart(2, '0');
  const mm = String(d.getMinutes()).padStart(2, '0');
  return `${mo}-${da} ${hh}:${mm}`;
}

function formatShaShort(sha) {
  const s = String(sha || '').trim();
  if (!s) return '--';
  if (s.length <= 14) return s;
  return `${s.slice(0, 8)}…${s.slice(-4)}`;
}

async function copyTextWithFallback(text) {
  const val = String(text || '');
  if (!val) return false;
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(val);
      return true;
    }
  } catch {
    // Fallback below
  }
  try {
    const ta = document.createElement('textarea');
    ta.value = val;
    ta.style.position = 'fixed';
    ta.style.opacity = '0';
    ta.style.pointerEvents = 'none';
    document.body.appendChild(ta);
    ta.select();
    const ok = document.execCommand('copy');
    ta.remove();
    return Boolean(ok);
  } catch {
    return false;
  }
}

/* ============================================================================
   Zero-Flash Dual Theme Switching (Obsidian Dark Default <-> Light Ceramic)
   Priority: URL Hash theme=light|dark > localStorage user preference > 'dark'
   ============================================================================ */
function readStoredTheme() {
  try {
    const saved = window.localStorage?.getItem(THEME_STORAGE_KEY);
    return saved === 'light' || saved === 'dark' ? saved : '';
  } catch {
    return '';
  }
}

function writeStoredTheme(theme) {
  try {
    if (theme === 'light' || theme === 'dark') {
      window.localStorage?.setItem(THEME_STORAGE_KEY, theme);
    }
  } catch {
    // ignore storage restrictions in sandboxed webview
  }
}

function resolveInitialTheme(hashParams) {
  const hashTheme = hashParams?.get('theme');
  if (hashTheme === 'light' || hashTheme === 'dark') {
    return hashTheme;
  }
  const storedTheme = readStoredTheme();
  if (storedTheme === 'light' || storedTheme === 'dark') {
    return storedTheme;
  }
  return 'dark';
}

function applyTheme(nextTheme, { syncHostDoc = false } = {}) {
  const normalized = nextTheme === 'light' ? 'light' : 'dark';
  const html = document.documentElement;
  currentTheme = normalized;
  hostTheme = normalized;

  html.classList.add('theme-switching');
  html.setAttribute('data-theme', normalized);
  if (syncHostDoc) {
    try {
      applyDocumentTheme(normalized);
    } catch {
      // ignore outside MCP host
    }
  }

  const isDark = normalized === 'dark';
  el.themeIconSun.classList.toggle('hidden', !isDark);
  el.themeIconMoon.classList.toggle('hidden', isDark);
  el.themeToggleBtn.title = isDark ? '切换至浅色陶瓷主题' : '切换至深色黑曜主题';

  void html.offsetHeight;
  html.classList.remove('theme-switching');
}

function toggleTheme() {
  const next = currentTheme === 'dark' ? 'light' : 'dark';
  writeStoredTheme(next);
  applyTheme(next, { syncHostDoc: !previewMode });
  showToast(next === 'dark' ? '已切换至深色黑曜主题' : '已切换至浅色陶瓷主题', 'ok');
}

/* ============================================================================
   Top-Centered Ceramic Pill Toast
   ============================================================================ */
function showToast(msg, tone = 'ok') {
  el.toastText.textContent = String(msg || '');
  el.toastDot.className = `dot ${tone === 'err' ? 'err' : tone === 'warn' ? 'warn' : tone === 'link' ? 'link' : 'ok'}`;
  el.toastHost.classList.add('is-visible');
  clearTimeout(showToast._t);
  showToast._t = setTimeout(() => {
    el.toastHost.classList.remove('is-visible');
  }, 2600);
}

/* ============================================================================
   Ceramic Frosted Confirmation Modal (Zero alert/confirm)
   ============================================================================ */
function openConfirmModal({
  title,
  description,
  detail = '',
  confirmText = '确认',
  cancelText = '取消',
  tone = 'danger',
  onConfirm = null,
}) {
  closeCeramicDropdown();
  el.confirmModalTitle.textContent = title;
  el.confirmModalDesc.textContent = description;

  if (detail) {
    el.confirmModalDetail.innerHTML = detail;
    el.confirmModalDetail.classList.remove('hidden');
  } else {
    el.confirmModalDetail.innerHTML = '';
    el.confirmModalDetail.classList.add('hidden');
  }

  el.confirmModalIcon.className = tone === 'warn' ? 'modal-icon is-warn' : 'modal-icon';
  el.confirmModalCancel.textContent = cancelText;
  el.confirmModalOk.textContent = confirmText;
  el.confirmModalOk.className =
    tone === 'primary' ? 'wb-btn wb-btn-primary' : 'wb-btn wb-btn-danger';

  modalConfirmHandler = onConfirm;
  el.confirmModalMask.classList.remove('hidden');
}

function closeConfirmModal() {
  el.confirmModalMask.classList.add('hidden');
  modalConfirmHandler = null;
}

/* ============================================================================
   Segmented View Navigation
   ============================================================================ */
function setActiveTab(tab) {
  const valid = tab === 'queue' || tab === 'ota' ? tab : 'pair';
  activeTab = valid;
  closeCeramicDropdown();

  const tabs = [
    { key: 'pair', btn: el.tabBtnPair, pane: el.tabPanePair },
    { key: 'queue', btn: el.tabBtnQueue, pane: el.tabPaneQueue },
    { key: 'ota', btn: el.tabBtnOta, pane: el.tabPaneOta },
  ];
  for (const t of tabs) {
    const isAct = t.key === valid;
    t.btn.classList.toggle('is-active', isAct);
    t.btn.setAttribute('aria-selected', isAct ? 'true' : 'false');
    t.pane.classList.toggle('hidden', !isAct);
  }
  if (el.paneScroll) {
    el.paneScroll.scrollTop = 0;
  }
}

/* ============================================================================
   Custom Ceramic Rounded Portal Dropdown (Smart Up/Down + Resize Reposition)
   ============================================================================ */
function getInterfacesList() {
  return Array.isArray(latestSnapshot?.interfaces) ? latestSnapshot.interfaces : [];
}

function syncIpTriggerDisplay() {
  const ifaces = getInterfacesList();
  const currentVal = el.ipSelect.value || latestSnapshot?.preferredIp || ifaces[0]?.address || '';
  const selected = ifaces.find((i) => i.address === currentVal) || ifaces[0] || null;

  el.ifaceCountHint.textContent = `${ifaces.length} 张网卡`;

  if (!selected) {
    el.ipTriggerIp.textContent = latestSnapshot?.preferredIp || '127.0.0.1';
    el.ipTriggerName.textContent = '默认回环';
    el.ipTriggerTag.classList.add('hidden');
    return;
  }

  el.ipTriggerIp.textContent = selected.address;
  el.ipTriggerName.textContent = selected.name;
  if (selected.recommended) {
    el.ipTriggerTag.textContent = '推荐';
    el.ipTriggerTag.className = 'tag-mini is-rec';
  } else if (selected.isVirtual) {
    el.ipTriggerTag.textContent = '虚拟';
    el.ipTriggerTag.className = 'tag-mini is-virt';
  } else {
    el.ipTriggerTag.textContent = '局域网';
    el.ipTriggerTag.className = 'tag-mini';
  }
}

function positionCeramicDropdown(selectId, trigger, menu) {
  const sel = document.getElementById(selectId);
  if (!sel || !trigger || !menu) return;
  const rect = trigger.getBoundingClientRect();
  const menuW = Math.max(rect.width, 200);
  menu.style.width = `${Math.round(menuW)}px`;
  menu.classList.remove('is-up');

  const itemCount = Math.max(1, sel.options.length);
  const estH = Math.min(260, itemCount * 46 + 12);
  const spaceBelow = window.innerHeight - rect.bottom - 12;
  const openUp = spaceBelow < estH && rect.top > Math.min(estH, 160);

  const left = Math.min(rect.left, window.innerWidth - menuW - 10);
  menu.style.left = `${Math.round(Math.max(10, left))}px`;

  if (openUp) {
    menu.classList.add('is-up');
    menu.style.top = 'auto';
    menu.style.bottom = `${Math.round(window.innerHeight - rect.top + 6)}px`;
  } else {
    menu.style.bottom = 'auto';
    menu.style.top = `${Math.round(rect.bottom + 6)}px`;
  }
}

function openCeramicDropdown(selectId) {
  const trigger = document.getElementById(`${selectId}Trigger`);
  const menu = el.dropdownMenu;
  const ifaces = getInterfacesList();
  if (!trigger || !menu || ifaces.length === 0) return;

  if (activeDropdownSelectId === selectId && menu.classList.contains('is-visible')) {
    closeCeramicDropdown();
    return;
  }

  const currentVal = el.ipSelect.value || latestSnapshot?.preferredIp || ifaces[0].address;
  menu.innerHTML = ifaces
    .map((iface) => {
      const selected = iface.address === currentVal;
      const badgeHtml = iface.recommended
        ? '<span class="tag-mini is-rec">推荐</span>'
        : iface.isVirtual
          ? '<span class="tag-mini is-virt">虚拟网卡</span>'
          : '<span class="tag-mini">局域网</span>';
      return `
        <button class="wb-dropdown-item ${selected ? 'is-selected' : ''}" type="button" role="option" aria-selected="${selected ? 'true' : 'false'}" data-dd-value="${escapeHtml(iface.address)}">
          <span class="dd-item-main">
            <span class="dd-item-top">
              <span class="dd-item-name">${escapeHtml(iface.name)}</span>
              ${badgeHtml}
            </span>
            <span class="dd-item-ip tnum">${escapeHtml(iface.address)}</span>
          </span>
          ${SVG_CHECK}
        </button>
      `;
    })
    .join('');

  activeDropdownSelectId = selectId;
  trigger.classList.add('is-open');
  trigger.setAttribute('aria-expanded', 'true');
  menu.classList.add('is-visible');
  positionCeramicDropdown(selectId, trigger, menu);
}

function closeCeramicDropdown() {
  if (!activeDropdownSelectId) return;
  const trigger = document.getElementById(`${activeDropdownSelectId}Trigger`);
  if (trigger) {
    trigger.classList.remove('is-open');
    trigger.setAttribute('aria-expanded', 'false');
  }
  el.dropdownMenu.classList.remove('is-visible', 'is-up');
  activeDropdownSelectId = null;
}

/* ============================================================================
   Mock Preview Engine (Active ONLY in Standalone / #preview=mock Mode)
   ============================================================================ */
function buildDeterministicQrSvg(seedText) {
  const size = 25;
  let hash = 2166136261;
  const src = String(seedText || 'agypocket');
  for (let i = 0; i < src.length; i += 1) {
    hash ^= src.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  const nextBit = (r, c) => {
    let x = hash ^ Math.imul(r + 13, 374761393) ^ Math.imul(c + 29, 668265263);
    x = Math.imul(x ^ (x >>> 13), 1274126177);
    return ((x ^ (x >>> 16)) & 1) === 1;
  };
  const inFinder = (r, c, fr, fc) => {
    const dr = r - fr;
    const dc = c - fc;
    if (dr < -1 || dr > 7 || dc < -1 || dc > 7) return null;
    if (dr === -1 || dr === 7 || dc === -1 || dc === 7) return false;
    if (dr === 0 || dr === 6 || dc === 0 || dc === 6) return true;
    if (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4) return true;
    return false;
  };
  const inAlign = (r, c) => {
    const dr = r - 18;
    const dc = c - 18;
    if (Math.abs(dr) > 2 || Math.abs(dc) > 2) return null;
    if (Math.abs(dr) === 2 || Math.abs(dc) === 2 || (dr === 0 && dc === 0)) return true;
    return false;
  };

  const rects = [];
  for (let r = 0; r < size; r += 1) {
    for (let c = 0; c < size; c += 1) {
      let dark = inFinder(r, c, 0, 0);
      if (dark === null) dark = inFinder(r, c, 0, size - 7);
      if (dark === null) dark = inFinder(r, c, size - 7, 0);
      if (dark === null) dark = inAlign(r, c);
      if (dark === null && (r === 6 || c === 6)) dark = (r + c) % 2 === 0;
      if (dark === null) dark = nextBit(r, c);
      if (dark) {
        rects.push(`<rect x="${c + 1}" y="${r + 1}" width="1.02" height="1.02" rx="0.16" />`);
      }
    }
  }
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${size + 2} ${size + 2}" shape-rendering="crispEdges"><rect width="${size + 2}" height="${size + 2}" fill="#ffffff"/><g fill="#14161a">${rects.join('')}</g></svg>`;
}

function createMockSnapshot(hashParams) {
  const isEmpty = hashParams.get('state') === 'empty';
  const isBusy = hashParams.get('state') === 'busy';
  const now = Date.now();
  const baseUrl = 'http://10.87.157.130:18766';
  const pairingUrl = `${baseUrl}/#token=mock_token_9f4a21c8e30d5b71`;
  const owningConvId = 'conv-ceramic-ui-001';

  return {
    version: '1.2.0',
    port: 18766,
    preferredIp: '10.87.157.130',
    baseUrl,
    pairingUrl,
    pairingPin: '482917',
    qrSvg: buildDeterministicQrSvg(pairingUrl),
    interfaces: [
      { name: 'WLAN', address: '10.87.157.130', score: 80, isVirtual: false, recommended: true },
      { name: '以太网', address: '192.168.31.104', score: 80, isVirtual: false, recommended: false },
      { name: 'vEthernet (WSL)', address: '172.24.144.1', score: -65, isVirtual: true, recommended: false },
      { name: 'Tailscale', address: '100.98.42.17', score: -75, isVirtual: true, recommended: false },
    ],
    panelConnected: true,
    panelCanSendMessage: true,
    hasConversationService: true,
    allowMobileSend: true,
    autoInjectOnPanel: true,
    waitUntilDesktopIdle: true,
    desktopBusy: isBusy,
    panelOwningConvId: owningConvId,
    panelOwningConvTitle: '侧边栏陶瓷极简 UI 重构',
    connectedClients: isEmpty
      ? []
      : [
          {
            id: 'cli_01',
            clientName: 'Xiaomi 15 Pro',
            deviceType: 'Android App',
            connectedAt: new Date(now - 7 * 60 * 1000).toISOString(),
            subscribedConvId: owningConvId,
          },
          {
            id: 'cli_02',
            clientName: 'Safari · iPhone 16',
            deviceType: 'Mobile Web',
            connectedAt: new Date(now - 2 * 60 * 1000).toISOString(),
            subscribedConvId: owningConvId,
          },
        ],
    queue: isEmpty
      ? []
      : [
          {
            id: 'msg_demo_01',
            clientName: 'Xiaomi 15 Pro',
            requestedTarget: 'current',
            continuationMode: 'direct',
            conversationId: owningConvId,
            conversationTitle: '侧边栏陶瓷极简 UI 重构',
            displayText: '请检查深色黑曜主题下网卡下拉框的对比度，并附上截图验收报告。',
            attachments: [{ id: 'img1' }, { id: 'img2' }],
            status: 'queued',
            waitReason: isBusy ? 'desktop_busy' : 'manual_approval',
            queuePosition: 1,
            createdAt: new Date(now - 45 * 1000).toISOString(),
            error: '',
          },
          {
            id: 'msg_demo_02',
            clientName: 'Safari · iPhone 16',
            requestedTarget: 'continue',
            continuationMode: 'direct',
            conversationId: 'conv-other-ota-002',
            conversationTitle: 'Android 局域网 OTA 增量升级',
            displayText: '把 APK 校验逻辑里的 SHA-256 提示改成等宽字体。',
            attachments: [],
            status: 'queued',
            waitReason: 'target_panel_offline',
            queuePosition: 2,
            createdAt: new Date(now - 2 * 60 * 1000).toISOString(),
            error: '',
          },
          {
            id: 'msg_demo_03',
            clientName: 'Xiaomi 15 Pro',
            requestedTarget: 'current',
            continuationMode: 'direct',
            conversationId: owningConvId,
            conversationTitle: '侧边栏陶瓷极简 UI 重构',
            displayText: '同步一下插件构建产物体积和单测通过情况。',
            attachments: [],
            status: 'delivered',
            waitReason: '',
            queuePosition: 0,
            createdAt: new Date(now - 9 * 60 * 1000).toISOString(),
            error: '',
          },
        ],
    appUpdates: isEmpty
      ? []
      : [
          {
            releaseId: 'rel_android_120',
            platform: 'android',
            appId: 'com.agypocket.mobile',
            abi: 'arm64-v8a',
            versionName: '1.2.0',
            versionCode: 120,
            buildId: '20261228_9f4a21c',
            sha256: '9f4a21c8e30d5b71a42c0e8f19d74b32a6c5019e7b2d4f88c1a3e5b907d2f418',
            sizeBytes: Math.round(18.6 * 1024 * 1024),
            filename: 'AgyPocket-1.2.0-arm64-v8a.apk',
            releaseNotes: '新增陶瓷极简双主题适配、优化局域网重连速度与图片压缩质量。',
            publishedAt: new Date(now - 28 * 60 * 1000).toISOString(),
          },
          {
            releaseId: 'rel_flutter_108',
            platform: 'android',
            appId: 'com.example.agypocket_app',
            abi: 'universal',
            versionName: '1.0.8',
            versionCode: 108,
            buildId: '20261220_3c81e0b',
            sha256: '3c81e0b7f12a94d6e805c2b4a719f3d0e628b5a1c4f790d2e3a681b4c9f02d5a',
            sizeBytes: Math.round(24.2 * 1024 * 1024),
            filename: 'AgyPocket-1.0.8-universal.apk',
            releaseNotes: '修复扫码配对后切换网卡的令牌同步问题。',
            publishedAt: new Date(now - 24 * 3600 * 1000).toISOString(),
          },
        ],
  };
}

/* ============================================================================
   Rendering Functions
   ============================================================================ */
function renderCapabilitiesBadge() {
  const boundTitle = String(latestSnapshot?.panelOwningConvTitle || '').trim();
  const shortTitle = boundTitle
    ? `${boundTitle.slice(0, 14)}${boundTitle.length > 14 ? '…' : ''}`
    : '';

  if (canSendMessage) {
    el.brandDot.className = 'brand-dot is-ok';
    el.bridgeBadge.textContent = shortTitle ? `已绑定 · ${shortTitle}` : '已接入当前对话';
    el.bridgeBadge.title = boundTitle ? `已绑定当前对话：${boundTitle}` : '已接入当前对话';
    el.kpiBridgeState.textContent = '已接入';
    el.kpiBridgeState.className = 'kpi-val is-ok';
    el.kpiBridgeSub.textContent = shortTitle || '直达当前对话';
  } else if (latestSnapshot?.hasConversationService) {
    el.brandDot.className = 'brand-dot is-ok';
    el.bridgeBadge.textContent = '后台直连已就绪';
    el.bridgeBadge.title = '后台对话服务直连已就绪';
    el.kpiBridgeState.textContent = '后台直连';
    el.kpiBridgeState.className = 'kpi-val is-link';
    el.kpiBridgeSub.textContent = '可后台新建对话';
  } else {
    el.brandDot.className = 'brand-dot is-warn';
    el.bridgeBadge.textContent = '仅查看模式';
    el.bridgeBadge.title = '当前视图仅支持查看状态';
    el.kpiBridgeState.textContent = '仅查看';
    el.kpiBridgeState.className = 'kpi-val is-warn';
    el.kpiBridgeSub.textContent = '暂不可注入消息';
  }
}

function renderPolicyAndDesktopKpis(snap) {
  const queue = Array.isArray(snap.queue) ? snap.queue : [];
  const pendingCount = queue.filter(
    (m) => m.status === 'queued' || m.status === 'dispatching',
  ).length;

  el.kpiPort.textContent = snap.port ? `:${snap.port}` : ':----';
  el.kpiPendingCount.textContent = `${pendingCount} 待发`;

  if (snap.desktopBusy) {
    el.kpiDesktopState.textContent = '任务执行中';
    el.kpiDesktopState.className = 'kpi-val is-warn';
    el.kpiQueueSub.textContent = snap.waitUntilDesktopIdle ? '忙碌自动排队' : '立即注入模式';
    el.desktopStateTag.className = 'chip chip-warn';
    el.desktopStateTag.innerHTML = '<span class="dot warn"></span><span>电脑任务执行中</span>';
  } else {
    el.kpiDesktopState.textContent = '电脑空闲';
    el.kpiDesktopState.className = 'kpi-val is-ok';
    el.kpiQueueSub.textContent = pendingCount > 0 ? `${pendingCount} 条等待处理` : '空闲即直达';
    el.desktopStateTag.className = 'chip chip-ok';
    el.desktopStateTag.innerHTML = '<span class="dot ok"></span><span>电脑空闲</span>';
  }

  if (snap.allowMobileSend === false) {
    el.kpiPolicyMode.textContent = 'READ';
    el.kpiPolicyState.textContent = '只读模式';
    el.kpiPolicyState.className = 'kpi-val is-warn';
    el.kpiPolicySub.textContent = '已暂停手机发送';
  } else if (snap.autoInjectOnPanel === false) {
    el.kpiPolicyMode.textContent = 'MANUAL';
    el.kpiPolicyState.textContent = '手动审批';
    el.kpiPolicyState.className = 'kpi-val is-link';
    el.kpiPolicySub.textContent = '队列确认后发送';
  } else {
    el.kpiPolicyMode.textContent = 'AUTO';
    el.kpiPolicyState.textContent = '自动注入';
    el.kpiPolicyState.className = 'kpi-val is-ok';
    el.kpiPolicySub.textContent = snap.waitUntilDesktopIdle ? '忙碌排队保护' : '直达当前对话';
  }

  // Update tab badges
  if (pendingCount > 0) {
    el.queueTabBadge.textContent = String(pendingCount);
    el.queueTabBadge.className = 'seg-badge tnum is-alert';
  } else {
    el.queueTabBadge.classList.add('hidden');
  }

  const releasesCount = Array.isArray(snap.appUpdates) ? snap.appUpdates.length : 0;
  if (releasesCount > 0) {
    el.otaTabBadge.textContent = String(releasesCount);
    el.otaTabBadge.className = 'seg-badge tnum is-emerald';
  } else {
    el.otaTabBadge.classList.add('hidden');
  }
}

function renderConnectedClients(clients) {
  const list = Array.isArray(clients) ? clients : [];
  el.clientsCount.textContent = String(list.length);
  el.devicesCountChip.textContent = `${list.length} 台`;

  if (list.length > 0) {
    el.clientsBadge.classList.add('is-online');
    el.clientsDot.className = 'dot ok';
  } else {
    el.clientsBadge.classList.remove('is-online');
    el.clientsDot.className = 'dot';
  }

  if (list.length === 0) {
    el.connectedClientsList.innerHTML = `
      <div class="empty-state">
        <div class="empty-icon">${SVG_PHONE}</div>
        <div>暂无手机在线。使用手机浏览器或 AgyPocket App 扫描上方二维码即可即时配对连接。</div>
      </div>
    `;
    return;
  }

  el.connectedClientsList.innerHTML = list
    .map((cli) => {
      const isWeb = /web|browser|safari|chrome/i.test(String(cli.deviceType || cli.clientName || ''));
      const timeStr = formatTimeShort(cli.connectedAt);
      const dtype = cli.deviceType || (isWeb ? 'Mobile Web' : 'Mobile App');
      return `
        <div class="device-row">
          <div class="device-left">
            <div class="device-icon">${isWeb ? SVG_GLOBE : SVG_PHONE}</div>
            <div class="device-info">
              <div class="device-name">${escapeHtml(cli.clientName || 'Mobile Device')}</div>
              <div class="device-meta">${escapeHtml(dtype)}${timeStr ? ` · <span class="tnum">${escapeHtml(timeStr)}</span>` : ''}</div>
            </div>
          </div>
          <div class="device-right">
            <span class="chip chip-ok"><span class="dot ok"></span>在线</span>
          </div>
        </div>
      `;
    })
    .join('');
}

function renderSnapshot(snap) {
  if (!snap) return;
  latestSnapshot = snap;

  if (snap.version) {
    el.versionTag.textContent = `v${String(snap.version).replace(/^v/i, '')}`;
  }
  if (snap.port) {
    el.lanChip.textContent = `:${snap.port}`;
  }
  if (snap.qrSvg) {
    el.qrWrap.innerHTML = snap.qrSvg;
  }
  if (snap.pairingPin) {
    el.pinDisplay.textContent = snap.pairingPin;
  }
  if (snap.baseUrl) {
    el.urlText.textContent = snap.baseUrl;
    el.urlText.title = snap.baseUrl;
  }

  if (Array.isArray(snap.interfaces) && snap.interfaces.length > 0) {
    const currentVal = snap.preferredIp || snap.interfaces[0].address;
    el.ipSelect.innerHTML = snap.interfaces
      .map((iface) => {
        const tag = iface.recommended ? ' [推荐]' : iface.isVirtual ? ' [虚拟网卡]' : '';
        return `<option value="${escapeHtml(iface.address)}" ${iface.address === currentVal ? 'selected' : ''}>${escapeHtml(iface.name)} · ${escapeHtml(iface.address)}${tag}</option>`;
      })
      .join('');
    el.ipSelect.value = currentVal;
  }
  syncIpTriggerDisplay();

  if (typeof snap.allowMobileSend === 'boolean') {
    el.allowSendToggle.checked = snap.allowMobileSend;
  }
  if (typeof snap.autoInjectOnPanel === 'boolean') {
    el.autoInjectToggle.checked = snap.autoInjectOnPanel;
  }
  if (typeof snap.waitUntilDesktopIdle === 'boolean') {
    el.waitIdleToggle.checked = snap.waitUntilDesktopIdle;
  }

  const clients = Array.isArray(snap.connectedClients) ? snap.connectedClients : [];
  el.pairHintText.textContent =
    clients.length > 0 ? `已连接 ${clients.length} 台同网段设备` : '同局域网扫码即连';

  renderCapabilitiesBadge();
  renderPolicyAndDesktopKpis(snap);
  renderConnectedClients(clients);
  renderQueue(snap.queue || []);
  renderAppUpdates(snap.appUpdates || []);
}

function renderQueue(queue) {
  if (!Array.isArray(queue) || queue.length === 0) {
    el.queueList.innerHTML = `
      <div class="empty-state">
        <div class="empty-icon">${SVG_INBOX}</div>
        <div>暂无手机发送记录。用手机扫码或打开局域网地址后，发送的消息会实时出现在这里并按策略注入当前对话。</div>
      </div>
    `;
    return;
  }

  const statusLabels = {
    queued: '排队中',
    dispatching: '注入中',
    delivered: '已送达',
    failed: '失败',
    cancelled: '已取消',
  };

  const panelOwningConvId = String(latestSnapshot?.panelOwningConvId || '').trim();

  el.queueList.innerHTML = queue
    .slice(0, 12)
    .map((item) => {
      const st =
        item.status === 'queued' && item.waitReason === 'desktop_busy'
          ? `目标会话执行中${item.queuePosition ? ` (#${item.queuePosition})` : ''}`
          : item.status === 'queued' && item.waitReason === 'target_panel_offline'
            ? '待切至目标窗口'
            : item.status === 'queued' && item.waitReason === 'manual_approval'
              ? '待确认'
              : statusLabels[item.status] || item.status;

      const chipTone =
        item.status === 'delivered'
          ? 'chip-ok'
          : item.status === 'dispatching'
            ? 'chip-link'
            : item.status === 'queued'
              ? 'chip-warn'
              : 'chip-danger';

      const convHint = item.conversationTitle
        ? ` · ${item.conversationTitle.slice(0, 18)}${item.conversationTitle.length > 18 ? '…' : ''}`
        : '';
      const targetTag =
        item.requestedTarget === 'new'
          ? '新建对话'
          : item.continuationMode === 'relay'
            ? `新开续接${convHint}`
            : `目标会话${convHint || ' · 当前对话'}`;

      const isWindowMismatch =
        (item.status === 'queued' || item.status === 'failed') &&
        Boolean(item.conversationId) &&
        item.requestedTarget !== 'new' &&
        item.requestedTarget !== 'current' &&
        Boolean(panelOwningConvId) &&
        panelOwningConvId !== item.conversationId;

      const attCount = Array.isArray(item.attachments) ? item.attachments.length : 0;
      const attBadge =
        attCount > 0
          ? `<span class="chip tnum">${SVG_IMAGE}<span>${attCount} 张图片</span></span>`
          : '';
      const timeStr = formatTimeShort(item.createdAt);
      const previewText = item.displayText || item.text || '';
      const primaryLabel = item.requestedTarget === 'new' ? '立即新建' : '立即注入';

      const mismatchWarn = isWindowMismatch
        ? `<div class="q-callout is-warn">${SVG_ALERT}<span>当前窗口与目标会话不一致（严禁误注入）· 请切到目标会话打开 AgyPocket 面板即可秒发原会话</span></div>`
        : '';

      const errHtml = item.error
        ? `<div class="q-callout is-err">${SVG_ALERT}<span>${escapeHtml(item.error)}</span></div>`
        : '';

      const actions =
        item.status === 'queued' || item.status === 'failed'
          ? isWindowMismatch
            ? `<div class="q-actions">
                 <button class="wb-btn wb-btn-sm wb-btn-link-soft" type="button" data-qact="approve_relay" data-qid="${escapeHtml(item.id)}" title="不触碰当前窗口，另开新窗口并带入目标会话上下文">${SVG_RELAY}<span>新开续接</span></button>
                 <button class="wb-btn wb-btn-sm wb-btn-rect" type="button" data-qact="cancel" data-qid="${escapeHtml(item.id)}">取消</button>
               </div>`
            : `<div class="q-actions">
                 <button class="wb-btn wb-btn-sm wb-btn-primary" type="button" data-qact="approve" data-qid="${escapeHtml(item.id)}" title="${item.requestedTarget === 'new' ? '新建对话并发送' : '直接注入当前匹配的目标聊天窗口'}">${SVG_SEND}<span>${primaryLabel}</span></button>
                 <button class="wb-btn wb-btn-sm wb-btn-rect" type="button" data-qact="cancel" data-qid="${escapeHtml(item.id)}">取消</button>
               </div>`
          : '';

      return `
        <article class="q-item">
          <div class="q-head">
            <div class="q-meta"><strong>${escapeHtml(item.clientName || 'Mobile')}</strong> · ${escapeHtml(targetTag)}</div>
            <span class="chip ${chipTone} tnum">${escapeHtml(st)}</span>
          </div>
          <div class="q-text">${escapeHtml(previewText)}</div>
          ${mismatchWarn}
          ${errHtml}
          <div class="q-foot">
            <div class="q-time">
              ${timeStr ? `<span class="tnum">${escapeHtml(timeStr)}</span>` : ''}
              ${attBadge}
            </div>
            ${actions}
          </div>
        </article>
      `;
    })
    .join('');
}

function renderAppUpdates(releases) {
  const list = Array.isArray(releases) ? releases : [];
  el.otaCountChip.textContent = `${list.length} 个包`;

  if (list.length === 0) {
    el.appUpdatesList.innerHTML = `
      <div class="empty-state">
        <div class="empty-icon">${SVG_PACKAGE}</div>
        <div>暂无已登记的局域网本地安装包。完成本地构建登记后，可在此一键推送给在线手机覆盖安装。</div>
      </div>
    `;
    return;
  }

  const clientCount = Array.isArray(latestSnapshot?.connectedClients)
    ? latestSnapshot.connectedClients.length
    : 0;

  el.appUpdatesList.innerHTML = list
    .map((r) => {
      const mb = (Number(r.sizeBytes || 0) / (1024 * 1024)).toFixed(1);
      const appTag = r.appId === 'com.example.agypocket_app' ? 'Flutter 版' : '原生 Android 版';
      const pubTime = formatDateTimeCompact(r.publishedAt);
      const shaShort = formatShaShort(r.sha256);

      return `
        <article class="ota-card">
          <div class="ota-head">
            <div class="ota-title-group">
              <span class="ota-name">${escapeHtml(appTag)}</span>
              <span class="chip tnum">${escapeHtml(r.abi || 'universal')}</span>
            </div>
            <span class="chip chip-ok tnum">v${escapeHtml(r.versionName)} (#${escapeHtml(r.versionCode)})</span>
          </div>

          <div class="ota-meta-grid">
            <div class="ota-kv">
              <span class="ota-kv-label">安装包体积</span>
              <span class="ota-kv-val tnum">${escapeHtml(mb)} MB</span>
            </div>
            <div class="ota-kv">
              <span class="ota-kv-label">构建标识 Build</span>
              <span class="ota-kv-val tnum" title="${escapeHtml(r.buildId || '')}">${escapeHtml(r.buildId || '--')}</span>
            </div>
            <button class="ota-kv ota-kv-btn" type="button" data-copy-sha="${escapeHtml(r.sha256 || '')}" title="${r.sha256 ? `点击复制完整 SHA-256：${escapeHtml(r.sha256)}` : '无校验和'}">
              <span class="ota-kv-label">SHA-256 校验</span>
              <span class="ota-kv-val tnum">${escapeHtml(shaShort)}</span>
            </button>
            <div class="ota-kv">
              <span class="ota-kv-label">登记时间</span>
              <span class="ota-kv-val tnum">${escapeHtml(pubTime || '--')}</span>
            </div>
          </div>

          ${r.releaseNotes ? `<div class="ota-notes">${escapeHtml(r.releaseNotes)}</div>` : ''}

          <div class="ota-foot">
            <span class="q-time tnum">在线接收端：${clientCount} 台</span>
            <button class="wb-btn wb-btn-sm wb-btn-primary" type="button" data-push-rel="${escapeHtml(r.releaseId)}">
              ${SVG_BROADCAST}
              <span>推送给在线手机</span>
            </button>
          </div>
        </article>
      `;
    })
    .join('');
}

/* ============================================================================
   MCP Tool Calls & Real-Time Polling Loop (100% Preserved Protocol)
   ============================================================================ */
async function deliverPendingMessages(toDeliver) {
  if (!Array.isArray(toDeliver) || toDeliver.length === 0) return;

  for (const msg of toDeliver) {
    try {
      const params = {
        role: 'user',
        content: [{ type: 'text', text: msg.text }],
      };
      if (msg.target === 'new') {
        params._meta = {
          'com.google.antigravity/message': { target: 'new' },
        };
      }
      const res = await app.sendMessage(params);
      const isErr = Boolean(res?.isError);
      const createdConversationId =
        res?._meta?.['com.google.antigravity/message']?.conversationId || '';
      await app.callServerTool({
        name: 'pocket_ack_message',
        arguments: {
          id: msg.id,
          ok: !isErr,
          error: isErr ? 'Host rejected ui/message' : '',
          createdConversationId,
        },
      });
      showToast(
        isErr
          ? '宿主拒绝了该消息'
          : msg.target === 'new'
            ? '已新建对话并送入手机消息'
            : '已直接注入当前聊天窗口',
        isErr ? 'err' : 'ok',
      );
    } catch (err) {
      await app
        .callServerTool({
          name: 'pocket_ack_message',
          arguments: {
            id: msg.id,
            ok: false,
            error: err?.message || 'sendMessage exception',
          },
        })
        .catch(() => {});
    }
  }
}

async function startPollLoop() {
  if (pollRunning || previewMode) return;
  pollRunning = true;

  while (!destroyed && !previewMode) {
    try {
      const res = await app.callServerTool({
        name: 'pocket_poll_queue',
        arguments: {
          panelId,
          waitMs: 12000,
          canSendMessage,
          hostTheme,
        },
      });
      const data = res?.structuredContent;
      if (data) {
        const panelPatch = {
          ...(data.panelOwningConvId !== undefined
            ? { panelOwningConvId: data.panelOwningConvId }
            : {}),
          ...(data.panelOwningConvTitle !== undefined
            ? { panelOwningConvTitle: data.panelOwningConvTitle }
            : {}),
        };
        if (data.status && latestSnapshot) {
          renderSnapshot({
            ...latestSnapshot,
            ...data.status,
            ...panelPatch,
            queue: data.queue || latestSnapshot.queue,
          });
        } else if (data.queue && latestSnapshot) {
          latestSnapshot = { ...latestSnapshot, ...panelPatch };
          renderCapabilitiesBadge();
          renderPolicyAndDesktopKpis(latestSnapshot);
          renderQueue(data.queue);
        }
        if (Array.isArray(data.toDeliver) && data.toDeliver.length > 0) {
          await deliverPendingMessages(data.toDeliver);
          await refreshSnapshot(false);
        }
      }
    } catch {
      if (destroyed) break;
      await new Promise((r) => setTimeout(r, 2000));
    }
  }
  pollRunning = false;
}

async function refreshSnapshot(includeQr = true, notify = false) {
  if (previewMode) {
    renderSnapshot(latestSnapshot);
    if (notify) showToast('已刷新本地演示状态', 'ok');
    return;
  }
  try {
    const res = await app.callServerTool({
      name: 'pocket_panel_snapshot',
      arguments: { includeQr, panelId },
    });
    if (res?.structuredContent) {
      renderSnapshot({ ...(latestSnapshot || {}), ...res.structuredContent });
      if (notify) showToast('已刷新局域网状态', 'ok');
    }
  } catch (err) {
    showToast(`刷新状态失败: ${err?.message || ''}`, 'err');
  }
}

async function updateSettings(patch, toastOkMsg) {
  if (previewMode) {
    const next = { ...latestSnapshot, ...patch };
    if (patch.preferredIp) {
      const port = next.port || 18766;
      next.baseUrl = `http://${patch.preferredIp}:${port}`;
      next.pairingUrl = `${next.baseUrl}/#token=mock_token_${next.pairingPin}`;
      next.qrSvg = buildDeterministicQrSvg(next.pairingUrl);
    }
    renderSnapshot(next);
    showToast(toastOkMsg, 'ok');
    return;
  }
  try {
    const res = await app.callServerTool({
      name: 'pocket_update_settings',
      arguments: patch,
    });
    if (res?.structuredContent) {
      renderSnapshot(res.structuredContent);
      showToast(toastOkMsg, 'ok');
    }
  } catch (err) {
    showToast(`更新设置失败: ${err?.message || ''}`, 'err');
  }
}

async function executeRotateCredentials() {
  if (previewMode) {
    const newPin = String(Math.floor(100000 + Math.random() * 900000));
    const baseUrl = latestSnapshot?.baseUrl || 'http://10.87.157.130:18766';
    const pairingUrl = `${baseUrl}/#token=mock_token_${newPin}`;
    renderSnapshot({
      ...latestSnapshot,
      pairingPin: newPin,
      pairingUrl,
      qrSvg: buildDeterministicQrSvg(pairingUrl),
      connectedClients: [],
    });
    showToast('已重置配对码并断开旧连接', 'ok');
    return;
  }
  try {
    const res = await app.callServerTool({
      name: 'pocket_rotate_credentials',
      arguments: {},
    });
    if (res?.structuredContent) {
      renderSnapshot(res.structuredContent);
      showToast('已重置配对码并断开旧连接', 'ok');
    }
  } catch (err) {
    showToast(`重置密钥失败: ${err?.message || ''}`, 'err');
  }
}

async function executeQueueAction(qid, action) {
  if (previewMode) {
    const nextQueue = (latestSnapshot?.queue || []).map((item) => {
      if (item.id !== qid) return item;
      if (action === 'cancel') {
        return { ...item, status: 'cancelled', waitReason: '' };
      }
      return {
        ...item,
        status: 'delivered',
        waitReason: '',
        continuationMode: action === 'approve_relay' ? 'relay' : item.continuationMode,
      };
    });
    renderSnapshot({ ...latestSnapshot, queue: nextQueue });
    showToast(
      action === 'cancel'
        ? '已取消该条队列消息'
        : action === 'approve_relay'
          ? '已新开窗口续接该会话消息'
          : '已触发立即注入当前对话',
      'ok',
    );
    return;
  }

  try {
    const res = await app.callServerTool({
      name: 'pocket_queue_action',
      arguments: {
        id: qid,
        action,
        panelId,
        canSendMessage,
      },
    });
    if (res?.structuredContent?.snapshot) {
      renderSnapshot({ ...(latestSnapshot || {}), ...res.structuredContent.snapshot });
    }
    const actRes = res?.structuredContent?.actionResult;
    if (actRes && !actRes.ok && actRes.error) {
      showToast(actRes.error, 'err');
    } else if (action === 'cancel') {
      showToast('已取消该条队列消息', 'ok');
    } else if (action === 'approve_relay') {
      showToast('已触发新开续接', 'ok');
    } else {
      showToast('已提交注入指令', 'ok');
    }
  } catch (err) {
    showToast(`操作失败: ${err?.message || ''}`, 'err');
  }
}

/* ============================================================================
   Confirmation Modals for Cautious / Destructive Actions
   ============================================================================ */
function openResetCredentialsModal() {
  const count = Array.isArray(latestSnapshot?.connectedClients)
    ? latestSnapshot.connectedClients.length
    : 0;
  const currentPin = latestSnapshot?.pairingPin || '------';
  openConfirmModal({
    title: '重置配对密钥与 PIN',
    description:
      '将立即生成新的 6 位配对码与访问令牌，并强制断开全部已连接的手机会话。旧二维码将随之失效，需要重新扫码配对。',
    detail: `当前配对码：<span class="tnum">${escapeHtml(currentPin)}</span> · 当前在线设备：<span class="tnum">${count}</span> 台`,
    confirmText: '确认重置',
    cancelText: '取消',
    tone: 'danger',
    onConfirm: async () => {
      closeConfirmModal();
      await executeRotateCredentials();
    },
  });
}

function openCancelQueueModal(qid) {
  const target = (latestSnapshot?.queue || []).find((m) => m.id === qid);
  const preview = String(target?.displayText || target?.text || '').trim();
  const shortPreview = preview.length > 90 ? `${preview.slice(0, 90)}…` : preview;
  openConfirmModal({
    title: '取消待送达消息',
    description: '确认取消这条尚未注入的手机消息？取消后不会再自动发送至桌面对话窗口。',
    detail: shortPreview
      ? `<strong>${escapeHtml(target?.clientName || 'Mobile')}</strong>：${escapeHtml(shortPreview)}`
      : `消息 ID：<span class="tnum">${escapeHtml(qid)}</span>`,
    confirmText: '确认取消',
    cancelText: '保留消息',
    tone: 'danger',
    onConfirm: async () => {
      closeConfirmModal();
      await executeQueueAction(qid, 'cancel');
    },
  });
}

/* ============================================================================
   Register MCP App Handlers BEFORE app.connect()
   ============================================================================ */
app.ontoolresult = (result) => {
  if (result?.structuredContent) {
    renderSnapshot(result.structuredContent);
  }
};

app.onhostcontextchanged = (ctx) => {
  if (ctx?.theme && ctx.theme !== lastHostTheme) {
    lastHostTheme = ctx.theme;
  }
  if (ctx?.styles?.variables) {
    applyHostStyleVariables(ctx.styles.variables);
  }
};

/* ============================================================================
   DOM Event Bindings
   ============================================================================ */
el.themeToggleBtn.addEventListener('click', toggleTheme);
el.refreshBtn.addEventListener('click', () => refreshSnapshot(true, true));

[el.tabBtnPair, el.tabBtnQueue, el.tabBtnOta].forEach((btn) => {
  btn.addEventListener('click', () => setActiveTab(btn.dataset.tab));
});

el.kpiQueueCard.addEventListener('click', () => setActiveTab('queue'));
el.kpiPolicyCard.addEventListener('click', () => setActiveTab('queue'));

el.ipSelectTrigger.addEventListener('click', (e) => {
  e.stopPropagation();
  openCeramicDropdown('ipSelect');
});

el.dropdownMenu.addEventListener('click', (e) => {
  const item = e.target.closest('[data-dd-value]');
  if (!item) return;
  const val = item.dataset.ddValue;
  closeCeramicDropdown();
  if (el.ipSelect.value !== val) {
    el.ipSelect.value = val;
    syncIpTriggerDisplay();
    el.ipSelect.dispatchEvent(new Event('change', { bubbles: true }));
  }
});

document.addEventListener('click', (e) => {
  if (
    activeDropdownSelectId &&
    !el.dropdownMenu.contains(e.target) &&
    !el.ipSelectTrigger.contains(e.target)
  ) {
    closeCeramicDropdown();
  }
});

window.addEventListener('resize', () => {
  if (activeDropdownSelectId) {
    positionCeramicDropdown(
      activeDropdownSelectId,
      document.getElementById(`${activeDropdownSelectId}Trigger`),
      el.dropdownMenu,
    );
  }
});

el.paneScroll.addEventListener(
  'scroll',
  () => {
    if (activeDropdownSelectId) {
      positionCeramicDropdown(
        activeDropdownSelectId,
        document.getElementById(`${activeDropdownSelectId}Trigger`),
        el.dropdownMenu,
      );
    }
  },
  { passive: true },
);

document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape') {
    if (!el.confirmModalMask.classList.contains('hidden')) {
      closeConfirmModal();
      return;
    }
    if (activeDropdownSelectId) {
      closeCeramicDropdown();
    }
  }
});

el.ipSelect.addEventListener('change', async () => {
  await updateSettings(
    { preferredIp: el.ipSelect.value },
    '已切换局域网网卡并更新二维码',
  );
});

el.allowSendToggle.addEventListener('change', async () => {
  await updateSettings(
    { allowMobileSend: el.allowSendToggle.checked },
    el.allowSendToggle.checked ? '已允许手机发送消息' : '已暂停接收手机消息',
  );
});

el.autoInjectToggle.addEventListener('change', async () => {
  await updateSettings(
    { autoInjectOnPanel: el.autoInjectToggle.checked },
    el.autoInjectToggle.checked ? '已开启自动注入当前对话' : '已切为手动审批注入',
  );
});

el.waitIdleToggle.addEventListener('change', async () => {
  await updateSettings(
    { waitUntilDesktopIdle: el.waitIdleToggle.checked },
    el.waitIdleToggle.checked
      ? '已开启：电脑忙碌时自动排队等待空闲'
      : '已关闭忙碌排队（立即注入）',
  );
});

async function handleCopyUrl() {
  const url = latestSnapshot?.baseUrl;
  if (!url) return;
  const ok = await copyTextWithFallback(url);
  showToast(ok ? '已复制局域网地址' : `请手动复制地址: ${url}`, ok ? 'ok' : 'warn');
}

el.copyUrlBtn.addEventListener('click', handleCopyUrl);
el.quickCopyUrlBtn.addEventListener('click', handleCopyUrl);

el.copyPinBtn.addEventListener('click', async () => {
  const pin = latestSnapshot?.pairingPin;
  if (!pin) return;
  const ok = await copyTextWithFallback(pin);
  showToast(ok ? `已复制 6 位配对码 ${pin}` : `配对码：${pin}`, ok ? 'ok' : 'warn');
});

el.openUrlBtn.addEventListener('click', async () => {
  const url = latestSnapshot?.pairingUrl || latestSnapshot?.baseUrl;
  if (!url) return;
  if (previewMode) {
    showToast(`预览模式目标地址：${latestSnapshot?.baseUrl || url}`, 'link');
    return;
  }
  try {
    await app.openLink({ url });
  } catch {
    showToast(`请在浏览器打开: ${url}`, 'warn');
  }
});

el.rotateBtn.addEventListener('click', openResetCredentialsModal);

el.testInjectBtn.addEventListener('click', async () => {
  if (previewMode) {
    const newItem = {
      id: `msg_test_${Date.now().toString(36)}`,
      clientName: 'Desktop Self-Test',
      requestedTarget: 'current',
      continuationMode: 'direct',
      conversationId: latestSnapshot?.panelOwningConvId || '',
      conversationTitle: latestSnapshot?.panelOwningConvTitle || '当前对话',
      displayText: '【AgyPocket 通路测试】请用一句话回复：已收到来自 AgyPocket 桥接的测试消息。',
      attachments: [],
      status: 'delivered',
      waitReason: '',
      queuePosition: 0,
      createdAt: new Date().toISOString(),
      error: '',
    };
    renderSnapshot({
      ...latestSnapshot,
      queue: [newItem, ...(latestSnapshot?.queue || [])],
    });
    showToast('已触发自检注入测试', 'ok');
    return;
  }
  if (!canSendMessage) {
    showToast('当前视图不支持 sendMessage', 'warn');
    return;
  }
  try {
    await app.callServerTool({
      name: 'pocket_test_enqueue',
      arguments: {},
    });
    showToast('已触发自检注入', 'ok');
  } catch (err) {
    showToast(`自检失败: ${err?.message || ''}`, 'err');
  }
});

el.queueList.addEventListener('click', async (e) => {
  const btn = e.target.closest('[data-qact]');
  if (!btn) return;
  const action = btn.dataset.qact;
  const qid = btn.dataset.qid;
  if (!qid) return;
  if (action === 'cancel') {
    openCancelQueueModal(qid);
    return;
  }
  await executeQueueAction(qid, action);
});

el.appUpdatesList.addEventListener('click', async (e) => {
  const copyBtn = e.target.closest('[data-copy-sha]');
  if (copyBtn) {
    const sha = copyBtn.dataset.copySha;
    if (sha) {
      const ok = await copyTextWithFallback(sha);
      showToast(ok ? '已复制完整 SHA-256 校验码' : sha, ok ? 'ok' : 'warn');
    }
    return;
  }
  const btn = e.target.closest('[data-push-rel]');
  if (!btn) return;
  if (previewMode) {
    const count = Array.isArray(latestSnapshot?.connectedClients)
      ? latestSnapshot.connectedClients.length
      : 0;
    showToast(`已向 ${count} 台在线手机推送局域网更新提醒`, 'ok');
    return;
  }
  try {
    const res = await app.callServerTool({
      name: 'pocket_notify_app_update',
      arguments: { releaseId: btn.dataset.pushRel },
    });
    const data = res?.structuredContent;
    showToast(
      data?.ok
        ? `已向 ${data.clients || 0} 台在线手机推送更新提醒`
        : data?.error || '推送失败',
      data?.ok ? 'ok' : 'err',
    );
  } catch (err) {
    showToast(`推送失败: ${err?.message || ''}`, 'err');
  }
});

el.confirmModalClose.addEventListener('click', closeConfirmModal);
el.confirmModalCancel.addEventListener('click', closeConfirmModal);
el.confirmModalMask.addEventListener('click', (e) => {
  if (e.target === el.confirmModalMask) closeConfirmModal();
});
el.confirmModalOk.addEventListener('click', async () => {
  const fn = modalConfirmHandler;
  if (typeof fn === 'function') {
    await fn();
  } else {
    closeConfirmModal();
  }
});

window.addEventListener('beforeunload', () => {
  destroyed = true;
});

/* ============================================================================
   Hash State Application (for Preview / Visual QA Verification)
   ============================================================================ */
function applyPreviewHashState(hashParams) {
  applyTheme(resolveInitialTheme(hashParams), { syncHostDoc: false });

  const tabParam = hashParams.get('tab');
  if (tabParam === 'pair' || tabParam === 'queue' || tabParam === 'ota') {
    setActiveTab(tabParam);
  } else {
    setActiveTab('pair');
  }

  closeConfirmModal();
  closeCeramicDropdown();

  const openParam = hashParams.get('open');
  if (openParam === 'iface' || openParam === 'ipSelect') {
    setActiveTab('pair');
    requestAnimationFrame(() => openCeramicDropdown('ipSelect'));
  }

  const modalParam = hashParams.get('modal');
  if (modalParam === 'reset') {
    openResetCredentialsModal();
  } else if (modalParam === 'cancel') {
    setActiveTab('queue');
    const firstQueued = (latestSnapshot?.queue || []).find((m) => m.status === 'queued');
    openCancelQueueModal(firstQueued?.id || 'msg_demo_01');
  }

  if (hashParams.get('toast') === '1') {
    showToast('已切换局域网网卡并更新二维码', 'ok');
  } else {
    clearTimeout(showToast._t);
    el.toastHost.classList.remove('is-visible');
  }
}

/* ============================================================================
   Bootstrap
   ============================================================================ */
async function init() {
  const hashParams = parseHashParams();
  applyTheme(resolveInitialTheme(hashParams), { syncHostDoc: false });
  const isMockHash = hashParams.get('preview') === 'mock' || hashParams.get('preview') === '1';
  const isStandaloneFile =
    window.location.protocol === 'file:' && window.parent === window;

  if (isMockHash || isStandaloneFile) {
    previewMode = true;
    canSendMessage = true;
    const snap = createMockSnapshot(hashParams);
    renderSnapshot(snap);
    applyPreviewHashState(hashParams);

    window.addEventListener('hashchange', () => {
      const nextParams = parseHashParams();
      renderSnapshot(createMockSnapshot(nextParams));
      applyPreviewHashState(nextParams);
    });
    return;
  }

  // Real Antigravity MCP Host lifecycle (zero mock side effects)
  await app.connect();
  const ctx = app.getHostContext();
  if (ctx?.theme) {
    lastHostTheme = ctx.theme;
  }
  applyTheme(resolveInitialTheme(hashParams), { syncHostDoc: true });
  if (ctx?.styles?.variables) {
    applyHostStyleVariables(ctx.styles.variables);
  }

  const caps = app.getHostCapabilities();
  canSendMessage = Boolean(caps?.message);
  renderCapabilitiesBadge();

  await refreshSnapshot(true);
  startPollLoop();
}

init().catch((err) => {
  el.brandDot.className = 'brand-dot is-err';
  el.bridgeBadge.textContent = '初始化失败';
  el.kpiBridgeState.textContent = '连接异常';
  el.kpiBridgeState.className = 'kpi-val is-warn';
  showToast(err?.message || 'MCP App connect failed', 'err');
});
