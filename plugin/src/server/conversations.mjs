import fs from 'node:fs';
import { createRequire } from 'node:module';
import os from 'node:os';
import path from 'node:path';
import {
  buildContinuationContextSnippet,
  peekTranscriptSummary,
  readTranscriptMessages,
} from './transcript.mjs';
import { readHubDaemonCandidates } from './usage/native-quota.mjs';

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

function getNodeSqliteDatabaseSync() {
  try {
    // eslint-disable-next-line no-undef
    if (typeof require === 'function') {
      // eslint-disable-next-line no-undef
      return require('node:sqlite')?.DatabaseSync || null;
    }
  } catch {
    // fall through to createRequire in ESM
  }
  try {
    const req = createRequire(import.meta.url);
    return req('node:sqlite')?.DatabaseSync || null;
  } catch {
    return null;
  }
}

function decodeFileUriToPath(uri) {
  let s = String(uri || '').trim();
  if (!s) return '';
  if (s.startsWith('file:///')) {
    s = s.slice('file:///'.length);
    try {
      s = decodeURIComponent(s);
    } catch {
      // keep raw
    }
    if (/^\/[a-zA-Z]:/.test(s)) s = s.slice(1);
  }
  return s.replace(/\\/g, '/').replace(/\/+$/, '');
}

function parseWorkspaceUrisJson(raw) {
  if (!raw || typeof raw !== 'string') return [];
  const trimmed = raw.trim();
  if (!trimmed) return [];
  try {
    const parsed = JSON.parse(trimmed);
    if (Array.isArray(parsed)) {
      return parsed.map(decodeFileUriToPath).filter(Boolean);
    }
  } catch {
    // ignore malformed json
  }
  return [];
}

function normalizeSqlTimestamp(raw) {
  if (!raw) return '';
  const s = String(raw).trim();
  if (!s) return '';
  const isoLike = s.includes('T') ? s : s.replace(' ', 'T');
  const d = new Date(isoLike);
  return Number.isNaN(d.getTime()) ? '' : d.toISOString();
}

function readAnnotationTitle(appDataDir, convId) {
  try {
    const annPath = path.join(appDataDir, 'annotations', `${convId}.pbtxt`);
    if (!fs.existsSync(annPath)) return '';
    const txt = fs.readFileSync(annPath, 'utf8');
    const m = txt.match(/\btitle\s*:\s*"((?:[^"\\]|\\.)*)"/);
    if (!m || !m[1]) return '';
    return m[1].replace(/\\"/g, '"').replace(/\\\\/g, '\\').trim();
  } catch {
    return '';
  }
}

function mapCascadeStatusToRunState(status, notFullyIdle) {
  const s = String(status || '').toUpperCase();
  if (s.includes('RUNNING') || notFullyIdle === 1 || notFullyIdle === true) {
    return 'RUN_STATE_RUNNING';
  }
  if (s.includes('CANCELLING')) return 'RUN_STATE_CANCELLING';
  return 'RUN_STATE_IDLE';
}

/**
 * Read-only loader for Antigravity Desktop's native `conversation_summaries.db`.
 * Aligns project grouping (`project_id`), custom project display names (e.g. "反重力伴侣"),
 * concise titles, archived flags, and subagent filtering 1:1 with the desktop sidebar.
 */
function loadLocalSummaryDbIndex(appDataDir) {
  const dbPath = path.join(appDataDir, 'conversation_summaries.db');
  if (!fs.existsSync(dbPath)) return null;
  const DatabaseSync = getNodeSqliteDatabaseSync();
  if (!DatabaseSync) return null;

  let db = null;
  try {
    db = new DatabaseSync(dbPath, { readOnly: true });
    const hasFts = Boolean(
      db.prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name='conversations_fts'").get(),
    );
    const colRows = db.prepare('PRAGMA table_info(conversation_summaries)').all();
    const cols = new Set(colRows.map((c) => String(c.name || '').toLowerCase()));
    const selPreview = cols.has('preview') ? 's.preview' : "'' AS preview";
    const selProjectId = cols.has('project_id') ? 's.project_id' : "'' AS project_id";
    const selWorkspaceUris = cols.has('workspace_uris') ? 's.workspace_uris' : "'[]' AS workspace_uris";
    const selParentId = cols.has('parent_conversation_id') ? 's.parent_conversation_id' : "'' AS parent_conversation_id";
    const selNesting = cols.has('nesting_depth') ? 's.nesting_depth' : '0 AS nesting_depth';
    const selNotFullyIdle = cols.has('not_fully_idle') ? 's.not_fully_idle' : '0 AS not_fully_idle';

    const sql = hasFts
      ? `
        SELECT s.conversation_id, s.title, ${selPreview}, ${selProjectId}, ${selWorkspaceUris},
               s.status, ${selParentId}, ${selNesting}, s.last_modified_time, ${selNotFullyIdle},
               (SELECT f.project FROM conversations_fts f WHERE f.conversation_id = s.conversation_id AND f.project != '' LIMIT 1) AS fts_project,
               (SELECT MAX(f.archived) FROM conversations_fts f WHERE f.conversation_id = s.conversation_id) AS fts_archived
        FROM conversation_summaries s
        ORDER BY s.last_modified_time DESC
        LIMIT 400
      `
      : `
        SELECT s.conversation_id, s.title, ${selPreview}, ${selProjectId}, ${selWorkspaceUris},
               s.status, ${selParentId}, ${selNesting}, s.last_modified_time, ${selNotFullyIdle},
               '' AS fts_project, 0 AS fts_archived
        FROM conversation_summaries s
        ORDER BY s.last_modified_time DESC
        LIMIT 400
      `;

    const rows = db.prepare(sql).all();
    const projectNameById = new Map();
    for (const r of rows) {
      const pid = String(r.project_id || '').trim();
      const pname = String(r.fts_project || '').trim();
      if (pid && pid !== 'outside-of-project' && pname && !projectNameById.has(pid)) {
        projectNameById.set(pid, pname);
      }
    }

    const entries = new Map();
    const excludedIds = new Set();
    const parentById = new Map();

    for (const r of rows) {
      const id = String(r.conversation_id || '').trim();
      if (!id) continue;
      const parentId = String(r.parent_conversation_id || '').trim();
      if (parentId) parentById.set(id, parentId);
      const isSubagent = Number(r.nesting_depth || 0) > 0 || Boolean(parentId);
      const isArchived = Number(r.fts_archived || 0) === 1;
      if (isSubagent || isArchived) {
        excludedIds.add(id);
        continue;
      }

      const rawPid = String(r.project_id || '').trim();
      const projectId = rawPid || 'outside-of-project';
      const workspacePaths = parseWorkspaceUrisJson(r.workspace_uris);
      const projectName =
        projectId === 'outside-of-project'
          ? '未归属项目'
          : projectNameById.get(projectId) ||
            String(r.fts_project || '').trim() ||
            projectNameFromWorkspaces(workspacePaths) ||
            `项目 ${projectId.slice(0, 8)}`;

      const rawTitle = String(r.title || '').trim() || readAnnotationTitle(appDataDir, id);
      entries.set(id, {
        id,
        title: rawTitle,
        summary: String(r.preview || '').trim(),
        projectId,
        projectName,
        workspacePaths,
        runState: mapCascadeStatusToRunState(r.status, r.not_fully_idle),
        updateTime: normalizeSqlTimestamp(r.last_modified_time),
      });
    }

    return { entries, excludedIds, parentById, projectNameById };
  } catch {
    return null;
  } finally {
    try {
      db?.close();
    } catch {
      // ignore
    }
  }
}

export function resolveAppDataDir(env = process.env) {
  const explicit = String(env.ANTIGRAVITY_APP_DATA_DIR || env.AGY_POCKET_APP_DATA_DIR || '').trim();
  if (explicit && fs.existsSync(explicit)) return explicit;
  const home = os.homedir();
  const candidates = [
    path.join(home, '.gemini', 'antigravity'),
    path.join(home, '.gemini', 'antigravity-ide'),
    path.join(home, '.gemini', 'antigravity-cli'),
  ];
  for (const dir of candidates) {
    if (fs.existsSync(dir)) return dir;
  }
  return candidates[0];
}

function projectNameFromWorkspaces(workspacePaths) {
  if (!Array.isArray(workspacePaths) || workspacePaths.length === 0) return '';
  const names = workspacePaths
    .map((p) => path.basename(String(p).replace(/[\\/]+$/, '')))
    .filter(Boolean);
  return names.join(' + ');
}

/**
 * Aggregates local Antigravity conversations from:
 * 1. Official ConversationService HTTP+JSON API (when LS env vars are available)
 * 2. Lifecycle Hook metadata cache (workspace paths, active run state, transcript paths)
 * 3. Documented `<appDataDir>/brain/<conversation-id>/.system_generated/logs/transcript.jsonl`
 */
export class ConversationStore {
  /**
   * @param {{ dataDir: string, appDataDir?: string, env?: NodeJS.ProcessEnv }} opts
   */
  constructor({ dataDir, appDataDir, env = process.env }) {
    this.dataDir = dataDir;
    this.env = env;
    this.appDataDir = appDataDir || resolveAppDataDir(env);
    this.metaFile = path.join(dataDir, 'sessions-meta.json');
    this.meta = this._loadMeta();
    this.activeConversationId = String(env.ANTIGRAVITY_CONVERSATION_ID || '').trim() || '';
    // In-memory runtime ConversationService endpoint supplied by Antigravity hooks (never persisted to disk)
    this.runtimeLsAddress = '';
    this.runtimeCsrfToken = '';
    // Short-TTL loopback discovery cache from `<appDataDir>/daemon/hub_*.json`
    this.hubDiscoveryCache = null;
    this.hubDiscoveryAtMs = 0;
  }

  _loadMeta() {
    try {
      if (fs.existsSync(this.metaFile)) {
        const parsed = JSON.parse(fs.readFileSync(this.metaFile, 'utf8'));
        if (parsed && typeof parsed === 'object') {
          return {
            conversations: parsed.conversations || {},
            projects: parsed.projects || {},
            lastActiveConversationId: parsed.lastActiveConversationId || '',
          };
        }
      }
    } catch {
      // ignore
    }
    return { conversations: {}, projects: {}, lastActiveConversationId: '' };
  }

  _saveMeta() {
    try {
      fs.mkdirSync(this.dataDir, { recursive: true });
      const tmp = `${this.metaFile}.tmp`;
      fs.writeFileSync(tmp, JSON.stringify(this.meta, null, 2), 'utf8');
      fs.renameSync(tmp, this.metaFile);
    } catch {
      // ignore non-fatal cache save failure
    }
  }

  /**
   * Record real-time metadata delivered by Antigravity hooks.json.
   */
  ingestHookEvent(payload) {
    if (!payload || typeof payload !== 'object') return null;
    const convId = String(payload.conversationId || '').trim();
    if (!convId) return null;

    const now = new Date().toISOString();
    const prev = this.meta.conversations[convId] || {};
    const workspacePaths = Array.isArray(payload.workspacePaths) && payload.workspacePaths.length > 0
      ? payload.workspacePaths
      : prev.workspacePaths || [];
    const projectName = projectNameFromWorkspaces(workspacePaths) || prev.projectName || '';
    const eventName = String(payload.hookEventName || '');

    const nowMs = Date.now();
    let runState = prev.runState || 'RUN_STATE_IDLE';
    let lastRunningAtMs = Number(prev.lastRunningAtMs || 0);
    let lastStopAtMs = Number(prev.lastStopAtMs || 0);
    if (eventName === 'PreInvocation' || eventName === 'PostToolUse') {
      runState = 'RUN_STATE_RUNNING';
      lastRunningAtMs = nowMs;
    } else if (eventName === 'Stop') {
      runState = 'RUN_STATE_IDLE';
      lastStopAtMs = nowMs;
    }

    const updated = {
      ...prev,
      conversationId: convId,
      workspacePaths,
      projectName,
      cwd: payload.cwd || prev.cwd || '',
      transcriptPath: payload.transcriptPath || prev.transcriptPath || this.resolveTranscriptPath(convId),
      modelName: payload.modelName || prev.modelName || '',
      lastUserInput: payload.lastUserInput || prev.lastUserInput || '',
      lastHookEvent: eventName || prev.lastHookEvent || '',
      runState,
      lastRunningAtMs,
      lastStopAtMs,
      updatedAt: now,
    };

    if (payload.projectId) {
      updated.projectId = payload.projectId;
      if (projectName) {
        this.meta.projects[payload.projectId] = {
          projectId: payload.projectId,
          name: projectName,
          workspacePaths,
          updatedAt: now,
        };
      }
    }

    this.meta.conversations[convId] = updated;
    const resolvedTopId = this._resolveTopLevelConversationId(convId);
    if (resolvedTopId) {
      this.meta.lastActiveConversationId = resolvedTopId;
      this.activeConversationId = resolvedTopId;
    }
    this._saveMeta();
    return updated;
  }

  _resolveTopLevelConversationId(convId, summaryIndex = null) {
    const startId = String(convId || '').trim();
    if (!startId) return '';
    if (summaryIndex) {
      let cur = startId;
      const visited = new Set([cur]);
      while (summaryIndex.excludedIds?.has(cur)) {
        const parent = summaryIndex.parentById?.get(cur) || '';
        if (!parent || visited.has(parent)) return '';
        visited.add(parent);
        cur = parent;
      }
      return cur;
    }
    const dbPath = path.join(this.appDataDir, 'conversation_summaries.db');
    if (!fs.existsSync(dbPath)) return startId;
    const DatabaseSync = getNodeSqliteDatabaseSync();
    if (!DatabaseSync) return startId;

    let db = null;
    try {
      db = new DatabaseSync(dbPath, { readOnly: true });
      const colRows = db.prepare('PRAGMA table_info(conversation_summaries)').all();
      const cols = new Set(colRows.map((c) => String(c.name || '').toLowerCase()));
      const hasParent = cols.has('parent_conversation_id');
      const hasNesting = cols.has('nesting_depth');
      if (!hasParent && !hasNesting) return startId;
      const selParent = hasParent ? 'parent_conversation_id' : "'' AS parent_conversation_id";
      const selNesting = hasNesting ? 'nesting_depth' : '0 AS nesting_depth';
      const stmt = db.prepare(`SELECT ${selParent}, ${selNesting} FROM conversation_summaries WHERE conversation_id = ?`);

      let cur = startId;
      const visited = new Set([cur]);
      for (let depth = 0; depth < 8; depth += 1) {
        const row = stmt.get(cur);
        if (!row) return cur;
        const parent = String(row.parent_conversation_id || '').trim();
        const isSub = Number(row.nesting_depth || 0) > 0 || Boolean(parent);
        if (!isSub) return cur;
        if (!parent || visited.has(parent)) return '';
        visited.add(parent);
        cur = parent;
      }
      return '';
    } catch {
      return startId;
    } finally {
      try {
        db?.close();
      } catch {
        // ignore
      }
    }
  }

  setActiveConversation(conversationId) {
    if (conversationId) {
      const topId = this._resolveTopLevelConversationId(conversationId) || conversationId;
      this.activeConversationId = topId;
      this.meta.lastActiveConversationId = topId;
      this._saveMeta();
    }
  }

  getActiveConversationId() {
    const raw = this.activeConversationId || this.meta.lastActiveConversationId || '';
    if (!raw) return '';
    const resolved = this._resolveTopLevelConversationId(raw);
    if (resolved && resolved !== raw) {
      this.activeConversationId = resolved;
      this.meta.lastActiveConversationId = resolved;
    }
    return resolved;
  }

  /**
   * Resolve authoritative runState for one conversation by reconciling:
   * - Authoritative `conversation_summaries.db` (`status`, `not_fully_idle`)
   * - Short-lived hook WAL-flush grace windows for instant Start (4.5s) / Stop (2.8s)
   *
   * When Antigravity cancels, stops, or reverts a conversation without emitting a `Stop` hook
   * (or rolls `last_modified_time` backward), SQLite flips to `CASCADE_RUN_STATUS_IDLE` immediately.
   * Once past the 4.5s startup grace window, SQLite wins and self-heals stale hook metadata.
   */
  _resolveConversationRunState(id, dbInfo, nowMs = Date.now(), stateRef = null) {
    const RECENT_STOP_OVERRIDE_MS = 2800;
    const HOOK_START_GRACE_MS = 4500;
    const STALE_HOOK_MS = 15 * 60 * 1000;

    const meta = this.meta.conversations[id];
    const runMs = Number(meta?.lastRunningAtMs || Date.parse(meta?.updatedAt || '') || 0);
    const stopMs = Number(meta?.lastStopAtMs || 0);
    const isFreshStop = Boolean(
      meta && meta.runState === 'RUN_STATE_IDLE' && stopMs > runMs && nowMs - stopMs < RECENT_STOP_OVERRIDE_MS,
    );

    if (dbInfo) {
      if (dbInfo.runState === 'RUN_STATE_RUNNING') {
        return isFreshStop ? 'RUN_STATE_IDLE' : 'RUN_STATE_RUNNING';
      }
      // Authoritative DB says IDLE: only trust hook RUNNING during the brief WAL-flush grace window
      const dbUpdatedMs = dbInfo.updatedMs ?? (dbInfo.updateTime ? Date.parse(dbInfo.updateTime) : 0);
      const validDbUpdatedMs = Number.isFinite(dbUpdatedMs) ? dbUpdatedMs : 0;
      if (meta && meta.runState === 'RUN_STATE_RUNNING') {
        const withinStartGrace = runMs > 0 && nowMs - runMs < HOOK_START_GRACE_MS && validDbUpdatedMs <= runMs + 1000;
        if (withinStartGrace) {
          return 'RUN_STATE_RUNNING';
        }
        // Self-heal stale hook RUNNING state (desktop cancelled, stopped, or reverted without Stop hook)
        meta.runState = 'RUN_STATE_IDLE';
        meta.lastStopAtMs = nowMs;
        if (stateRef) stateRef.metaDirty = true;
      }
      return 'RUN_STATE_IDLE';
    }

    // Fallback when SQLite DB is absent (e.g. brand-new unindexed session or isolated test env)
    if (meta && meta.runState === 'RUN_STATE_RUNNING') {
      if (runMs > 0 && nowMs - runMs > STALE_HOOK_MS) {
        meta.runState = 'RUN_STATE_IDLE';
        meta.lastStopAtMs = nowMs;
        if (stateRef) stateRef.metaDirty = true;
        return 'RUN_STATE_IDLE';
      }
      return 'RUN_STATE_RUNNING';
    }
    return 'RUN_STATE_IDLE';
  }

  /**
   * Return all currently running top-level desktop conversations (deduplicated, freshest first)
   * by combining instant lifecycle hooks and authoritative `conversation_summaries.db`.
   */
  getRunningConversations(limit = 6) {
    const nowMs = Date.now();
    const activeId = this.getActiveConversationId();
    const summaryIndex = loadLocalSummaryDbIndex(this.appDataDir);
    const stateRef = { metaDirty: false };

    /** @type {Map<string, object>} */
    const runningMap = new Map();

    // 1. Check live hook metadata reconciled against authoritative SQLite DB
    for (const [id, meta] of Object.entries(this.meta.conversations || {})) {
      if (!meta || meta.runState !== 'RUN_STATE_RUNNING') continue;
      if (summaryIndex?.excludedIds?.has(id)) {
        // Never allow subagent / archived conversations to crowd out top-level active conversations
        continue;
      }
      const dbInfo = summaryIndex?.entries?.get(id) || null;
      const resolved = this._resolveConversationRunState(id, dbInfo, nowMs, stateRef);
      if (resolved !== 'RUN_STATE_RUNNING') continue;
      const runMs = Number(meta.lastRunningAtMs || Date.parse(meta.updatedAt || '') || 0);
      const dbUpdatedMs = dbInfo?.updateTime ? Date.parse(dbInfo.updateTime) : 0;
      runningMap.set(id, {
        id,
        title: dbInfo?.title || meta.title || meta.lastUserInput?.slice(0, 48) || `会话 ${id.slice(0, 8)}`,
        projectId: dbInfo?.projectId || meta.projectId || '',
        projectName: dbInfo?.projectName || meta.projectName || '',
        runState: 'RUN_STATE_RUNNING',
        updatedMs: Math.max(runMs, Number.isFinite(dbUpdatedMs) ? dbUpdatedMs : 0),
        isActive: id === activeId,
      });
    }

    // 2. Authoritative SQLite running entries (captures multi-window / pre-existing running tasks)
    if (summaryIndex?.entries) {
      for (const [id, info] of summaryIndex.entries.entries()) {
        if (info.runState !== 'RUN_STATE_RUNNING') continue;
        if (runningMap.has(id)) continue;
        const resolved = this._resolveConversationRunState(id, info, nowMs, stateRef);
        if (resolved !== 'RUN_STATE_RUNNING') continue;
        const cached = this.meta.conversations[id] || {};
        const dbUpdatedMs = info.updateTime ? Date.parse(info.updateTime) : 0;
        runningMap.set(id, {
          id,
          title: info.title || cached.title || `会话 ${id.slice(0, 8)}`,
          projectId: info.projectId || cached.projectId || '',
          projectName: info.projectName || cached.projectName || '',
          runState: 'RUN_STATE_RUNNING',
          updatedMs: Number.isFinite(dbUpdatedMs) ? dbUpdatedMs : 0,
          isActive: id === activeId,
        });
      }
    }

    if (stateRef.metaDirty) {
      this._saveMeta();
    }

    return [...runningMap.values()]
      .sort((a, b) => {
        if (a.isActive !== b.isActive) return a.isActive ? -1 : 1;
        return (b.updatedMs || 0) - (a.updatedMs || 0);
      })
      .slice(0, Math.max(1, Number(limit) || 6));
  }

  /**
   * Strictly per-conversation busy probe: returns busy=true ONLY when `conversationId` itself
   * is currently executing a task. Other running conversations NEVER affect this conversation.
   */
  getConversationBusyState(conversationId = '') {
    const targetId = String(conversationId || '').trim();
    if (!targetId) {
      return {
        busy: false,
        runningConversationId: '',
        runningConversationTitle: '',
        source: 'idle',
      };
    }
    const running = this.getRunningConversations(16);
    const hit = running.find((r) => r.id === targetId);
    if (hit) {
      const meta = this.meta.conversations[hit.id];
      return {
        busy: true,
        runningConversationId: hit.id,
        runningConversationTitle: hit.title || '',
        source: meta?.runState === 'RUN_STATE_RUNNING' ? 'hook' : 'db',
      };
    }
    return {
      busy: false,
      runningConversationId: '',
      runningConversationTitle: '',
      source: 'idle',
    };
  }

  /**
   * Read-only fast probe of Antigravity desktop busy state combining:
   * 1. Instant lifecycle hooks (PreInvocation / PostToolUse vs Stop)
   * 2. Authoritative local `conversation_summaries.db` (`status`, `not_fully_idle`)
   *
   * When `targetConvId` is specified, checks ONLY that exact conversation (never cross-contaminates
   * with unrelated conversations running in parallel). When omitted, returns overall desktop summary.
   */
  getDesktopBusyState(targetConvId = '') {
    const explicitId = String(targetConvId || '').trim();
    if (explicitId) {
      return this.getConversationBusyState(explicitId);
    }
    const activeId = String(this.getActiveConversationId() || '').trim();
    const running = this.getRunningConversations(16);
    if (running.length > 0) {
      const hit = running.find((r) => r.id === activeId) || running[0];
      const meta = this.meta.conversations[hit.id];
      return {
        busy: true,
        runningConversationId: hit.id,
        runningConversationTitle: hit.title || '',
        runningCount: running.length,
        source: meta?.runState === 'RUN_STATE_RUNNING' ? 'hook' : 'db',
      };
    }

    return {
      busy: false,
      runningConversationId: '',
      runningConversationTitle: '',
      runningCount: 0,
      source: 'idle',
    };
  }

  resolveTranscriptPath(conversationId) {
    const cached = this.meta.conversations[conversationId]?.transcriptPath;
    if (cached && fs.existsSync(cached)) return cached;
    const candidate = path.join(
      this.appDataDir,
      'brain',
      conversationId,
      '.system_generated',
      'logs',
      'transcript.jsonl',
    );
    return candidate;
  }

  _discoverHubDaemonEndpoint({ force = false } = {}) {
    const now = Date.now();
    // Only cache positive hits for 15s; never negatively cache misses for long so newly written hub_*.json is picked up immediately
    if (!force && this.hubDiscoveryCache && this.hubDiscoveryAtMs > 0 && now - this.hubDiscoveryAtMs < 15_000) {
      return this.hubDiscoveryCache;
    }
    this.hubDiscoveryAtMs = now;
    this.hubDiscoveryCache = null;
    try {
      const daemonDir = path.join(this.appDataDir, 'daemon');
      const candidates = readHubDaemonCandidates([daemonDir]);
      for (const cand of candidates) {
        const httpTarget = (cand.targets || []).find((t) => t.protos?.includes('http')) || cand.targets?.[0];
        if (!httpTarget || !cand.csrfToken) continue;
        this.hubDiscoveryCache = {
          addr: `127.0.0.1:${httpTarget.port}`,
          csrfToken: cand.csrfToken,
        };
        return this.hubDiscoveryCache;
      }
    } catch {
      // ignore discovery errors
    }
    return null;
  }

  _getLsAddress() {
    const direct = String(this.runtimeLsAddress || this.env.ANTIGRAVITY_LS_ADDRESS || '').trim();
    if (direct) return direct;
    return this._discoverHubDaemonEndpoint()?.addr || '';
  }

  _getCsrfToken() {
    const direct = String(this.runtimeCsrfToken || this.env.ANTIGRAVITY_CSRF_TOKEN || '').trim();
    if (direct) return direct;
    return this._discoverHubDaemonEndpoint()?.csrfToken || '';
  }

  /**
   * Store the official Antigravity Language Server ConversationService endpoint
   * received from authenticated loopback lifecycle hooks strictly in memory.
   */
  updateRuntimeServiceEndpoint({ lsAddress = '', csrfToken = '' } = {}) {
    const addr = String(lsAddress || '').trim();
    const csrf = String(csrfToken || '').trim();
    if (!addr || !csrf) {
      return { changed: false, available: this.hasConversationService() };
    }
    const prevAvailable = this.hasConversationService();
    const changed = this.runtimeLsAddress !== addr || this.runtimeCsrfToken !== csrf;
    this.runtimeLsAddress = addr;
    this.runtimeCsrfToken = csrf;
    return {
      changed: changed || !prevAvailable,
      available: true,
    };
  }

  hasConversationService() {
    return Boolean(this._getLsAddress() && this._getCsrfToken());
  }

  getRuntimeServiceEndpoint() {
    const addr = this._getLsAddress();
    const csrfToken = this._getCsrfToken();
    return addr && csrfToken ? { addr, csrfToken } : null;
  }

  async _callConversationService(method, body) {
    const addr = this._getLsAddress();
    const csrf = this._getCsrfToken();
    if (!addr || !csrf) return null;

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 4500);
    try {
      const resp = await fetch(`http://${addr}/product.v1.ConversationService/${method}`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Connect-Protocol-Version': '1',
          'x-antigravity-csrf-token': csrf,
        },
        body: JSON.stringify(body || {}),
        signal: controller.signal,
      });
      if (!resp.ok) {
        if (resp.status === 401 || resp.status === 403) {
          if (this.runtimeLsAddress === addr) {
            this.runtimeLsAddress = '';
            this.runtimeCsrfToken = '';
          }
          if (this.hubDiscoveryCache?.addr === addr) {
            this.hubDiscoveryCache = null;
            this.hubDiscoveryAtMs = 0;
          }
        }
        return null;
      }
      return await resp.json();
    } catch {
      if (this.hubDiscoveryCache?.addr === addr) {
        this.hubDiscoveryCache = null;
        this.hubDiscoveryAtMs = 0;
      }
      return null;
    } finally {
      clearTimeout(timer);
    }
  }

  /**
   * Create a new Antigravity conversation via official ConversationService when reachable.
   */
  async createConversation({ prompt, title, projectId, model }) {
    if (!this.hasConversationService()) {
      return { ok: false, error: 'ConversationService unavailable in current process env' };
    }
    const payload = {};
    if (title) payload.title = title;
    const validProjectId =
      projectId && projectId !== 'outside-of-project' && !String(projectId).startsWith('ws:');
    if (validProjectId) payload.projectId = projectId;
    else if (this.env.ANTIGRAVITY_PROJECT_ID) payload.projectId = this.env.ANTIGRAVITY_PROJECT_ID;
    if (model) payload.model = model;
    if (prompt) payload.prompt = [{ text: prompt }];

    let res = await this._callConversationService('CreateConversation', payload);
    if ((!res || !res.conversation) && payload.model) {
      const fallbackPayload = { ...payload };
      delete fallbackPayload.model;
      res = await this._callConversationService('CreateConversation', fallbackPayload);
    }
    if (!res || !res.conversation) {
      return { ok: false, error: 'ConversationService CreateConversation failed' };
    }
    if (res.conversation?.id) {
      this.setActiveConversation(res.conversation.id);
    }
    return { ok: true, conversation: res.conversation };
  }

  /**
   * List conversations + grouped projects.
   */
  async listConversations({ projectId = '', limit = 50 } = {}) {
    /** @type {Map<string, object>} */
    const byId = new Map();

    // 1. Official ConversationService if reachable
    const rpcRes = await this._callConversationService('ListConversations', {
      pageSize: Math.min(Math.max(Number(limit) || 50, 1), 100),
      includeArchived: false,
      ...(projectId ? { projectId } : {}),
    });

    if (rpcRes && Array.isArray(rpcRes.conversations)) {
      for (const c of rpcRes.conversations) {
        if (!c?.id) continue;
        const cached = this.meta.conversations[c.id] || {};
        const pid = c.metadata?.projectId || cached.projectId || 'outside-of-project';
        if (cached.projectName && pid !== 'outside-of-project' && !this.meta.projects[pid]) {
          this.meta.projects[pid] = {
            projectId: pid,
            name: cached.projectName,
            workspacePaths: cached.workspacePaths || [],
          };
        }
        const projectInfo = this.meta.projects[pid];
        const transcriptPath = this.resolveTranscriptPath(c.id);
        byId.set(c.id, {
          id: c.id,
          title: c.annotations?.title || cached.title || '',
          summary: c.state?.summary || cached.lastUserInput || '',
          projectId: pid,
          projectName:
            pid === 'outside-of-project'
              ? '未归属项目'
              : projectInfo?.name || cached.projectName || `项目 ${pid.slice(0, 8)}`,
          workspacePaths: cached.workspacePaths || projectInfo?.workspacePaths || [],
          runState: c.state?.runState || cached.runState || 'RUN_STATE_IDLE',
          createTime: c.metadata?.createTime || '',
          updateTime: c.state?.updateTime || cached.updatedAt || '',
          pinned: Boolean(c.annotations?.pinned),
          starred: Boolean(c.annotations?.starred),
          hasTranscript: fs.existsSync(transcriptPath),
          source: 'conversation_service',
        });
      }
    }

    // 1.5 Local Antigravity native SQLite summary index (`conversation_summaries.db` + `annotations/*.pbtxt`)
    const summaryIndex = loadLocalSummaryDbIndex(this.appDataDir);
    const nowMs = Date.now();
    const stateRef = { metaDirty: false };
    if (summaryIndex) {
      for (const [id, info] of summaryIndex.entries.entries()) {
        if (projectId && info.projectId !== projectId) continue;
        const cached = this.meta.conversations[id] || {};
        const transcriptPath = this.resolveTranscriptPath(id);
        const runState = this._resolveConversationRunState(id, info, nowMs, stateRef);
        const existing = byId.get(id);
        if (existing) {
          if (info.projectId && info.projectId !== 'outside-of-project') {
            existing.projectId = info.projectId;
            existing.projectName = info.projectName;
          }
          if (!existing.title && info.title) existing.title = info.title;
          if (!existing.summary && info.summary) existing.summary = info.summary;
          if ((!existing.workspacePaths || existing.workspacePaths.length === 0) && info.workspacePaths.length > 0) {
            existing.workspacePaths = info.workspacePaths;
          }
          continue;
        }

        // When reconciled to IDLE after Cancel/Revert, trust authoritative DB timestamp rather than stale hook timestamp
        const updateTime =
          runState === 'RUN_STATE_RUNNING' && String(cached.updatedAt || '') > String(info.updateTime || '')
            ? cached.updatedAt
            : info.updateTime || cached.updatedAt || '';

        byId.set(id, {
          id,
          title: info.title,
          summary: info.summary || cached.lastUserInput || '',
          projectId: info.projectId,
          projectName: info.projectName,
          workspacePaths: info.workspacePaths.length > 0 ? info.workspacePaths : cached.workspacePaths || [],
          runState,
          createTime: '',
          updateTime,
          pinned: false,
          starred: false,
          hasTranscript: fs.existsSync(transcriptPath),
          source: 'local_summary_db',
        });
      }
    }
    if (stateRef.metaDirty) {
      this._saveMeta();
    }

    // 2. Supplement / fallback from `<appDataDir>/brain/<id>/.system_generated/logs/transcript.jsonl`
    const brainDir = path.join(this.appDataDir, 'brain');
    if (fs.existsSync(brainDir)) {
      let entries = [];
      try {
        entries = fs.readdirSync(brainDir, { withFileTypes: true });
      } catch {
        entries = [];
      }

      const diskCandidates = [];
      for (const ent of entries) {
        if (!ent.isDirectory()) continue;
        if (!UUID_RE.test(ent.name)) continue;
        if (summaryIndex?.excludedIds?.has(ent.name)) continue;
        const tPath = path.join(brainDir, ent.name, '.system_generated', 'logs', 'transcript.jsonl');
        if (!fs.existsSync(tPath)) continue;
        try {
          const st = fs.statSync(tPath);
          diskCandidates.push({ id: ent.name, tPath, mtimeMs: st.mtimeMs, size: st.size });
        } catch {
          // ignore
        }
      }

      diskCandidates.sort((a, b) => b.mtimeMs - a.mtimeMs);
      for (const cand of diskCandidates.slice(0, 60)) {
        const cached = this.meta.conversations[cand.id] || {};
        const existing = byId.get(cand.id);
        if (existing) {
          existing.hasTranscript = true;
          existing.transcriptBytes = cand.size;
          const diskIso = new Date(cand.mtimeMs).toISOString();
          if (diskIso > String(existing.updateTime || '')) {
            existing.updateTime = diskIso;
          }
          const needTitle = !existing.title;
          const needProject = !existing.projectName || existing.projectName.startsWith('项目 ');
          if (needTitle || needProject) {
            const peek = peekTranscriptSummary(cand.tPath);
            if (needTitle) {
              existing.title = peek.title || `会话 ${cand.id.slice(0, 8)}`;
              if (!existing.summary) existing.summary = peek.summary;
            }
            if (needProject && peek.inferredProjectName) {
              existing.projectName = peek.inferredProjectName;
              if ((!existing.workspacePaths || existing.workspacePaths.length === 0) && peek.inferredWorkspacePath) {
                existing.workspacePaths = [peek.inferredWorkspacePath];
              }
            }
          }
          continue;
        }

        const peek = peekTranscriptSummary(cand.tPath);
        const inferredName = peek.inferredProjectName || '';
        const inferredPath = peek.inferredWorkspacePath || '';
        const resolvedProjectName = cached.projectName || inferredName || '未归属项目';
        const resolvedWorkspaces =
          cached.workspacePaths?.length
            ? cached.workspacePaths
            : inferredPath
              ? [inferredPath]
              : [];
        const pid =
          cached.projectId ||
          (cached.projectName
            ? `ws:${cached.projectName.toLowerCase()}`
            : inferredPath
              ? `ws:${inferredPath.toLowerCase()}`
              : 'outside-of-project');
        if (projectId && pid !== projectId) continue;

        byId.set(cand.id, {
          id: cand.id,
          title: readAnnotationTitle(this.appDataDir, cand.id) || peek.title || cached.lastUserInput?.slice(0, 48) || `会话 ${cand.id.slice(0, 8)}`,
          summary: peek.summary || cached.lastUserInput || '',
          projectId: pid,
          projectName: resolvedProjectName,
          workspacePaths: resolvedWorkspaces,
          runState: cached.runState || 'RUN_STATE_IDLE',
          createTime: peek.createdAt || '',
          updateTime: new Date(cand.mtimeMs).toISOString(),
          pinned: false,
          starred: false,
          hasTranscript: true,
          transcriptBytes: cand.size,
          source: 'local_transcript',
        });
      }
    }

    const activeId = this.getActiveConversationId();
    const list = [...byId.values()]
      .map((item) => ({
        ...item,
        title: item.title || item.summary?.slice(0, 48) || `会话 ${item.id.slice(0, 8)}`,
        isActive: item.id === activeId,
      }))
      .sort((a, b) => {
        if (a.pinned !== b.pinned) return a.pinned ? -1 : 1;
        return String(b.updateTime || '').localeCompare(String(a.updateTime || ''));
      })
      .slice(0, limit);

    // Build project groups
    const projectMap = new Map();
    for (const c of list) {
      const key = c.projectId || 'local-brain';
      const cur = projectMap.get(key) || {
        id: key,
        name: c.projectName || '本地会话',
        workspacePaths: c.workspacePaths || [],
        count: 0,
        lastUpdateTime: c.updateTime || '',
      };
      cur.count += 1;
      if (String(c.updateTime || '') > String(cur.lastUpdateTime || '')) {
        cur.lastUpdateTime = c.updateTime || '';
      }
      if ((!cur.workspacePaths || cur.workspacePaths.length === 0) && c.workspacePaths?.length) {
        cur.workspacePaths = c.workspacePaths;
      }
      projectMap.set(key, cur);
    }

    const projects = [...projectMap.values()].sort((a, b) => {
      const aUnassigned = a.id === 'outside-of-project' || a.id === 'local-brain';
      const bUnassigned = b.id === 'outside-of-project' || b.id === 'local-brain';
      if (aUnassigned !== bUnassigned) return aUnassigned ? 1 : -1;
      return String(b.lastUpdateTime || '').localeCompare(String(a.lastUpdateTime || ''));
    });

    return {
      conversations: list,
      projects,
      activeConversationId: activeId || list[0]?.id || '',
      hasConversationService: this.hasConversationService(),
    };
  }

  /**
   * Build metadata + concise recent-turn summary for Smart Continuation Relay.
   */
  getContinuationBrief(conversationId) {
    if (!conversationId || !UUID_RE.test(conversationId)) return null;
    const tPath = this.resolveTranscriptPath(conversationId);
    const cached = this.meta.conversations[conversationId] || {};
    const peek = fs.existsSync(tPath) ? peekTranscriptSummary(tPath) : {};
    const snippet = fs.existsSync(tPath) ? buildContinuationContextSnippet(tPath, 6) : '';
    return {
      conversationId,
      title: cached.title || peek.title || `会话 ${conversationId.slice(0, 8)}`,
      projectId: cached.projectId || '',
      projectName: cached.projectName || peek.inferredProjectName || '',
      workspacePaths: cached.workspacePaths || (peek.inferredWorkspacePath ? [peek.inferredWorkspacePath] : []),
      transcriptPath: tPath,
      snippet,
    };
  }

  /**
   * Read normalized chat history for one conversation.
   */
  getConversationTranscript(conversationId, { limit = 80, includeToolResults = false, mediaManager = null } = {}) {
    if (!conversationId || !UUID_RE.test(conversationId)) {
      return { ok: false, error: 'Invalid conversation ID' };
    }
    const tPath = this.resolveTranscriptPath(conversationId);
    const parsed = readTranscriptMessages(tPath, { limit, includeToolResults, mediaManager });
    const cached = this.meta.conversations[conversationId] || {};
    const summaryIndex = loadLocalSummaryDbIndex(this.appDataDir);
    const dbInfo = summaryIndex?.entries?.get(conversationId) || null;
    const stateRef = { metaDirty: false };
    const runState = this._resolveConversationRunState(conversationId, dbInfo, Date.now(), stateRef);
    if (stateRef.metaDirty) this._saveMeta();
    return {
      ok: true,
      conversationId,
      transcriptPath: tPath,
      exists: fs.existsSync(tPath),
      runState,
      workspacePaths: dbInfo?.workspacePaths?.length ? dbInfo.workspacePaths : cached.workspacePaths || [],
      projectName: dbInfo?.projectName || cached.projectName || '',
      ...parsed,
    };
  }
}
