import { execFile } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { promisify } from 'node:util';
import { NativeUsageEngine } from './usage/native-engine.mjs';

const execFileAsync = promisify(execFile);

const VALID_RANGES = new Set(['today', '7d', '30d', 'all']);
const OVERVIEW_CACHE_TTL_MS = 6_000;
const QUOTA_CACHE_TTL_MS = 4_000;

function safeNum(v, fallback = 0) {
  const n = Number(v);
  return Number.isFinite(n) ? n : fallback;
}

function safeNullableNum(v) {
  if (v === null || v === undefined || v === '') return null;
  const n = Number(v);
  return Number.isFinite(n) ? n : null;
}

function toLocalDateKey(tsMs) {
  const d = new Date(tsMs);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function parseIsoToMs(iso) {
  if (!iso) return null;
  const ms = Date.parse(String(iso));
  return Number.isFinite(ms) ? ms : null;
}

function normalizeQuotaPool(raw) {
  if (!raw || typeof raw !== 'object') return null;
  const poolKey = String(raw.poolKey || raw.family || raw.poolLabel || 'Pool').trim();
  const poolName = String(raw.poolName || raw.poolLabel || poolKey).trim();
  const rem5h = safeNullableNum(raw.remaining5hPct ?? raw.remainingPct);
  const remWeekly = safeNullableNum(raw.remainingWeeklyPct ?? raw.weeklyRemainingPct);
  const reset5hMs = safeNullableNum(raw.reset5hMs) ?? parseIsoToMs(raw.resetTime);
  const resetWeeklyMs = safeNullableNum(raw.resetWeeklyMs) ?? parseIsoToMs(raw.weeklyResetTime);

  return {
    poolKey,
    poolName,
    family: String(raw.family || poolKey).trim(),
    remaining5hPct: rem5h === null ? null : Math.max(0, Math.min(100, Math.round(rem5h))),
    remainingWeeklyPct: remWeekly === null ? null : Math.max(0, Math.min(100, Math.round(remWeekly))),
    reset5hMs,
    resetWeeklyMs,
    cycle5hTokens: safeNum(raw.cycle5hTokens ?? raw.cycle5h?.tokens, 0),
    cycle5hCostUsd: +safeNum(raw.cycle5hCostUsd ?? raw.cycle5h?.costUsd, 0).toFixed(4),
    cycleWeeklyTokens: safeNum(raw.cycleWeeklyTokens ?? raw.cycleWeekly?.tokens, 0),
    cycleWeeklyCostUsd: +safeNum(raw.cycleWeeklyCostUsd ?? raw.cycleWeekly?.costUsd, 0).toFixed(4),
  };
}

function mergeQuotas(cliQuotas, snapQuotas) {
  const snapPools = Array.isArray(snapQuotas?.pools)
    ? snapQuotas.pools.map(normalizeQuotaPool).filter(Boolean)
    : [];
  const cliPools = Array.isArray(cliQuotas?.pools)
    ? cliQuotas.pools.map(normalizeQuotaPool).filter(Boolean)
    : [];

  const byKey = new Map();
  for (const p of cliPools) byKey.set(p.poolKey, p);
  for (const p of snapPools) {
    const prev = byKey.get(p.poolKey);
    byKey.set(p.poolKey, prev ? { ...prev, ...p } : p);
  }

  const pools = [...byKey.values()];
  if (pools.length === 0 && !cliQuotas && !snapQuotas) return null;

  const updatedAtMs =
    safeNullableNum(snapQuotas?.meta?.fetchedAtMs) ??
    safeNullableNum(cliQuotas?.updatedAtMs) ??
    Date.now();
  const ageMs = Math.max(0, Date.now() - updatedAtMs);
  const isStale = Boolean(snapQuotas?.meta?.isStale ?? cliQuotas?.isStale ?? ageMs > 6 * 3600 * 1000);

  return {
    updatedAtMs,
    ageMs,
    isStale,
    pools,
  };
}

function buildHeatmapDays(daily14 = [], history = [], nowMs = Date.now(), totalDays = 42) {
  const map = new Map();
  for (const d of daily14) {
    if (!d?.date) continue;
    map.set(String(d.date), {
      date: String(d.date),
      calls: safeNum(d.calls, 0),
      totalTokens: safeNum(d.totalTokens, 0),
      costUsd: +safeNum(d.costUsd, 0).toFixed(4),
    });
  }

  // Enrich dates older than daily14 from history sessions (without double-counting daily14)
  const exactDates = new Set(map.keys());
  for (const h of history) {
    const ts = safeNum(h?.lastModifiedMs, 0);
    if (!ts) continue;
    const key = toLocalDateKey(ts);
    if (exactDates.has(key)) continue;
    const prev = map.get(key) || { date: key, calls: 0, totalTokens: 0, costUsd: 0 };
    prev.calls += safeNum(h.stepCount, 0);
    prev.totalTokens += safeNum(h.totalTokens, 0);
    prev.costUsd = +(prev.costUsd + safeNum(h.costUsd, 0)).toFixed(4);
    map.set(key, prev);
  }

  const days = [];
  const today = new Date(nowMs);
  today.setHours(0, 0, 0, 0);

  for (let offset = totalDays - 1; offset >= 0; offset -= 1) {
    const dt = new Date(today.getTime() - offset * 86_400_000);
    const key = toLocalDateKey(dt.getTime());
    const rec = map.get(key) || { date: key, calls: 0, totalTokens: 0, costUsd: 0 };
    days.push(rec);
  }

  const maxTokens = days.reduce((mx, d) => Math.max(mx, d.totalTokens), 0);
  return days.map((d) => {
    let level = 0;
    if (d.totalTokens > 0 && maxTokens > 0) {
      const ratio = d.totalTokens / maxTokens;
      if (ratio >= 0.75) level = 4;
      else if (ratio >= 0.45) level = 3;
      else if (ratio >= 0.18) level = 2;
      else level = 1;
    }
    return { ...d, level };
  });
}

function buildContextComposition(session) {
  if (!session) return [];
  const cacheTok = safeNum(session.cacheReadTokens, 0);
  const inputTok = safeNum(session.inputTokens, 0);
  const thinkingTok = safeNum(session.thinkingTokens, 0);
  const responseTok = safeNum(session.responseTokens, 0);
  const sum = cacheTok + inputTok + thinkingTok + responseTok;
  if (sum <= 0) return [];

  const items = [
    { key: 'cache_read', label: '缓存命中上下文', tokens: cacheTok },
    { key: 'input', label: '新增输入 Token', tokens: inputTok },
    { key: 'response', label: '模型可见回复', tokens: responseTok },
    { key: 'thinking', label: '推理思考过程', tokens: thinkingTok },
  ].filter((x) => x.tokens > 0);

  return items.map((x) => ({
    ...x,
    pct: +((x.tokens / sum) * 100).toFixed(1),
  }));
}

function mergeSessionTelemetry(fetched, snapAc, isSnapMatch) {
  const fUsedPct = safeNullableNum(fetched?.usedPct);
  const fCtx = safeNullableNum(fetched?.contextTokens);
  const fLim = safeNullableNum(fetched?.limitTokens);
  const fSteps = safeNum(fetched?.stepCount, 0);

  if (!isSnapMatch || !snapAc) {
    return {
      stepCount: fSteps,
      usedPct: fUsedPct,
      contextTokens: fCtx,
      limitTokens: fLim,
      latestTps: safeNullableNum(fetched?.latestTps),
      avgTps: safeNullableNum(fetched?.avgTps),
      latestTtftSec: safeNullableNum(fetched?.latestTtftSec),
    };
  }

  const sUsedPct = safeNullableNum(snapAc.usedPct);
  const sCtx = safeNullableNum(snapAc.latestPromptTokens);
  const sSteps = safeNum(snapAc.stepCount, 0);
  const snapIsStrictlyNewer = sSteps > fSteps || (fUsedPct === null && sUsedPct !== null);

  let usedPct = fUsedPct;
  let contextTokens = fCtx;
  let limitTokens = fLim;

  if (snapIsStrictlyNewer && sUsedPct !== null) {
    usedPct = sUsedPct;
    if (sCtx !== null && sCtx > 0) {
      contextTokens = sCtx;
      if (fLim !== null && fLim > 0) {
        const impliedPct = (sCtx / fLim) * 100;
        limitTokens = Math.abs(impliedPct - sUsedPct) <= 18 ? fLim : null;
      } else {
        limitTokens = null;
      }
    } else {
      contextTokens = null;
      limitTokens = null;
    }
  } else if (fUsedPct === null && sUsedPct !== null) {
    usedPct = sUsedPct;
    contextTokens = sCtx;
    limitTokens = null;
  }

  return {
    stepCount: Math.max(fSteps, sSteps),
    usedPct,
    contextTokens,
    limitTokens,
    latestTps:
      safeNullableNum(snapIsStrictlyNewer ? (snapAc.latestTokPerSec ?? snapAc.lastKnownTokPerSec) : null) ??
      safeNullableNum(fetched?.latestTps) ??
      safeNullableNum(snapAc.latestTokPerSec ?? snapAc.lastKnownTokPerSec),
    avgTps:
      safeNullableNum(snapIsStrictlyNewer ? snapAc.avgTokPerSec : null) ??
      safeNullableNum(fetched?.avgTps) ??
      safeNullableNum(snapAc.avgTokPerSec),
    latestTtftSec:
      safeNullableNum(snapIsStrictlyNewer ? (snapAc.latestTtftSec ?? snapAc.lastKnownTtftSec) : null) ??
      safeNullableNum(fetched?.latestTtftSec) ??
      safeNullableNum(snapAc.latestTtftSec ?? snapAc.lastKnownTtftSec),
  };
}

function computeHealthSummary({ quotas, session, liveActive, runningCount }) {
  let tightestPoolName = '';
  let tightestPoolPct = null;
  if (quotas?.pools?.length) {
    for (const p of quotas.pools) {
      const candidates = [p.remaining5hPct, p.remainingWeeklyPct].filter((v) => v !== null);
      if (candidates.length === 0) continue;
      const minPct = Math.min(...candidates);
      if (tightestPoolPct === null || minPct < tightestPoolPct) {
        tightestPoolPct = minPct;
        tightestPoolName = p.poolName || p.poolKey;
      }
    }
  }

  // Only overlay desktop-focused `liveActive` metrics when no specific session is anchored
  // or when `liveActive` belongs to the exact same conversation (never leak clicked-window metrics).
  const sessionCid = String(session?.cascadeId || '').trim().toLowerCase();
  const liveCid = String(liveActive?.cascadeId || '').trim().toLowerCase();
  const matchedLive =
    liveActive && (!sessionCid || (liveCid && liveCid === sessionCid)) ? liveActive : null;

  const contextUsedPct =
    safeNullableNum(session?.usedPct) ??
    safeNullableNum(matchedLive?.usedPct);

  const latestTps =
    safeNullableNum(matchedLive?.latestTokPerSec ?? matchedLive?.lastKnownTokPerSec ?? matchedLive?.latestTps) ??
    safeNullableNum(session?.latestTps) ??
    safeNullableNum(session?.avgTps);

  const latestTtftSec =
    safeNullableNum(matchedLive?.latestTtftSec ?? matchedLive?.lastKnownTtftSec) ??
    safeNullableNum(session?.latestTtftSec) ??
    safeNullableNum(session?.avgTtftSec);

  let tone = 'ok';
  const notes = [];
  if (tightestPoolPct !== null && tightestPoolPct <= 15) {
    tone = 'err';
    notes.push(`${tightestPoolName} 额度紧张（余 ${tightestPoolPct}%）`);
  } else if (tightestPoolPct !== null && tightestPoolPct <= 35) {
    tone = 'warn';
    notes.push(`${tightestPoolName} 额度偏低（余 ${tightestPoolPct}%）`);
  }

  if (contextUsedPct !== null && contextUsedPct >= 82) {
    tone = 'err';
    notes.push(`上下文已占 ${contextUsedPct.toFixed(0)}%，建议压缩或开新对话`);
  } else if (contextUsedPct !== null && contextUsedPct >= 65) {
    if (tone === 'ok') tone = 'warn';
    notes.push(`上下文已占 ${contextUsedPct.toFixed(0)}%，注意控制长度`);
  }

  if (notes.length === 0) {
    if (runningCount > 0) {
      notes.push(`电脑端有 ${runningCount} 个任务运行中 · 状态健康`);
    } else if (contextUsedPct !== null && session?.limitTokens && session?.contextTokens) {
      const remainK = Math.max(0, Math.round((session.limitTokens - session.contextTokens) / 1000));
      notes.push(`运行状态健康 · 当前会话上下文余约 ${remainK}k`);
    } else {
      notes.push('配额与上下文状态健康');
    }
  }

  return {
    tone,
    statusText: notes.join('；'),
    tightestPoolName: tightestPoolName || '配额池',
    tightestPoolPct,
    contextUsedPct: contextUsedPct === null ? null : +contextUsedPct.toFixed(1),
    latestTps: latestTps === null ? null : +latestTps.toFixed(1),
    latestTtftSec: latestTtftSec === null ? null : +latestTtftSec.toFixed(2),
    runningCount: safeNum(runningCount, 0),
  };
}

/**
 * Hybrid local usage monitoring bridge for AgyPocket.
 *
 * Dual-mode architecture:
 * 1. Coexistence mode: when external `usage-monitor` plugin is installed on desktop,
 *    reads its live `cli-status-snapshot.json` and `cli-usage.mjs` ledger (matching desktop HUD 1:1).
 * 2. Standalone native mode (default when `usage-monitor` is NOT installed, or when
 *    `AGY_POCKET_USAGE_MODE=native`): uses AgyPocket's built-in `NativeUsageEngine` to
 *    query local Language Server RPC quotas and decode local `conversations/*.db` directly —
 *    zero external plugin required!
 */
export class UsageBridgeService {
  /**
   * @param {{
   *   dataDir?: string,
   *   usageMonitorDir?: string,
   *   usageMode?: 'auto' | 'native' | 'external' | 'disabled',
   *   enableNative?: boolean,
   *   snapshotDirs?: string[],
   *   productDirs?: Array<{ dir: string, appSource: string }>,
   *   daemonDirs?: string[],
   *   nativeEngine?: NativeUsageEngine,
   *   env?: NodeJS.ProcessEnv,
   *   getRuntimeEndpoint?: () => ({ addr: string, csrfToken: string } | null),
   *   getFallbackStats?: () => object,
   *   getRunningConversations?: () => Array<object>,
   * }} [opts]
   */
  constructor(opts = {}) {
    this.env = opts.env || process.env;
    this.dataDir = opts.dataDir || '';
    this.getFallbackStats = typeof opts.getFallbackStats === 'function' ? opts.getFallbackStats : () => ({});
    this.getRunningConversations =
      typeof opts.getRunningConversations === 'function' ? opts.getRunningConversations : () => [];
    this.getActiveConversationId =
      typeof opts.getActiveConversationId === 'function' ? opts.getActiveConversationId : null;
    this.onSessionsEnriched =
      typeof opts.onSessionsEnriched === 'function' ? opts.onSessionsEnriched : null;
    this.explicitPluginDir = opts.usageMonitorDir ?? this.env.AGY_POCKET_USAGE_MONITOR_DIR ?? '';
    this.explicitSnapshotDirs = Array.isArray(opts.snapshotDirs) ? opts.snapshotDirs : null;
    this.usageMode = String(opts.usageMode || this.env.AGY_POCKET_USAGE_MODE || 'auto')
      .trim()
      .toLowerCase();

    // Backward-compat: explicit `usageMonitorDir: 'disabled'` without `enableNative: true`
    // disables both external and native engines so callers can exercise pure fallback UI.
    const explicitDisabled =
      this.usageMode === 'disabled' ||
      (this.explicitPluginDir === 'disabled' && this.usageMode !== 'native');
    this.nativeEnabled =
      opts.enableNative !== undefined ? Boolean(opts.enableNative) : !explicitDisabled && this.usageMode !== 'external';

    this.nativeEngine = this.nativeEnabled
      ? opts.nativeEngine ||
        new NativeUsageEngine({
          dataDir: this.dataDir,
          productDirs: opts.productDirs,
          daemonDirs: opts.daemonDirs,
          env: this.env,
          getRuntimeEndpoint: opts.getRuntimeEndpoint,
        })
      : null;
    this.nativeWarmupInflight = null;
    this.planTierWarmupInflight = null;
    this.planTierWarmupCooldownUntil = 0;

    /** @type {Map<string, { expiresAt: number, data: object }>} */
    this.overviewCache = new Map();
    /** @type {Map<string, Promise<object>>} */
    this.inflightOverview = new Map();
    /** @type {Map<string, { expiresAt: number, session: object | null }>} */
    this.sessionCache = new Map();
    /** @type {Map<string, Promise<object | null>>} */
    this.inflightSession = new Map();
    /** @type {Map<string, number>} */
    this.sessionWarmupCooldown = new Map();
    /** @type {{ expiresAt: number, data: object } | null} */
    this.quotaCache = null;
  }

  _resolveActiveConvId() {
    const direct = this.getActiveConversationId ? String(this.getActiveConversationId() || '').trim() : '';
    if (direct) return direct;
    try {
      const fb = this.getFallbackStats?.();
      return String(fb?.activeConversationId || '').trim();
    } catch {
      return '';
    }
  }

  flush() {
    this.nativeEngine?.flushCache?.();
  }

  _shouldSkipExternal() {
    return (
      this.usageMode === 'native' ||
      this.usageMode === 'disabled' ||
      this.explicitPluginDir === 'disabled' ||
      this.explicitPluginDir === 'none' ||
      this.explicitPluginDir === 'native'
    );
  }

  resolveCliUsageScript() {
    if (this._shouldSkipExternal()) {
      return '';
    }
    const home = os.homedir();
    const candidates = [];
    if (this.explicitPluginDir) {
      candidates.push(
        path.join(this.explicitPluginDir, 'sidecars', 'panel', 'cli-usage.mjs'),
        path.join(this.explicitPluginDir, 'cli-usage.mjs'),
      );
    } else {
      candidates.push(
        path.join(home, '.gemini', 'config', 'plugins', 'usage-monitor', 'sidecars', 'panel', 'cli-usage.mjs'),
        path.join(home, '.gemini', 'antigravity', 'plugins', 'usage-monitor', 'sidecars', 'panel', 'cli-usage.mjs'),
      );
    }
    for (const file of candidates) {
      if (file && fs.existsSync(file)) return file;
    }
    return '';
  }

  resolveSnapshotFile() {
    if (this._shouldSkipExternal()) {
      return '';
    }
    const home = os.homedir();
    const dirs = this.explicitSnapshotDirs || [
      this.env.USAGE_MONITOR_DATA_DIR || '',
      path.join(home, '.gemini', 'antigravity', 'sidecar_data', 'usage-monitor', 'panel', 'data'),
      path.join(home, '.gemini', 'antigravity', 'sidecar_data', 'usage-monitor', 'data'),
      path.join(home, '.gemini', 'antigravity-ide', 'sidecar_data', 'usage-monitor', 'panel', 'data'),
      path.join(home, '.gemini', 'antigravity-cli', 'sidecar_data', 'usage-monitor', 'panel', 'data'),
    ].filter(Boolean);

    let bestFile = '';
    let bestMtime = -1;
    for (const d of dirs) {
      const candidate = path.join(d, 'cli-status-snapshot.json');
      try {
        if (fs.existsSync(candidate)) {
          const st = fs.statSync(candidate);
          if (st.mtimeMs > bestMtime) {
            bestMtime = st.mtimeMs;
            bestFile = candidate;
          }
        }
      } catch {
        // ignore unreadable dir
      }
    }
    return bestFile;
  }

  isInstalled() {
    return Boolean(
      this.resolveCliUsageScript() ||
        this.resolveSnapshotFile() ||
        (this.nativeEngine && this.nativeEngine.isAvailable()),
    );
  }

  readLiveSnapshotRaw() {
    const file = this.resolveSnapshotFile();
    if (!file) return null;
    try {
      const parsed = JSON.parse(fs.readFileSync(file, 'utf8'));
      return parsed && typeof parsed === 'object' ? parsed : null;
    } catch {
      return null;
    }
  }

  _getCachedSession(cascadeId) {
    const key = String(cascadeId || '').trim().toLowerCase();
    if (!key) return null;
    const hit = this.sessionCache.get(key);
    if (!hit) return null;
    // Allow stale-while-revalidate up to 60s for zero-latency snapshot banner enrichment
    if (Date.now() - hit.expiresAt > 60_000) return null;
    return hit.session;
  }

  _putCachedSession(session) {
    const key = String(session?.cascadeId || '').trim().toLowerCase();
    if (!key) return;
    this.sessionCache.set(key, {
      expiresAt: Date.now() + OVERVIEW_CACHE_TTL_MS,
      session,
    });
  }

  async _fetchSessionStats(script, cascadeId, { force = false } = {}) {
    const cleanId = String(cascadeId || '').trim();
    const key = cleanId.toLowerCase();
    if (!script || !cleanId) return null;
    const now = Date.now();
    if (!force) {
      const cached = this.sessionCache.get(key);
      if (cached && cached.expiresAt > now) {
        return cached.session;
      }
      const pending = this.inflightSession.get(key);
      if (pending) return pending;
    }

    const task = execFileAsync(process.execPath, [script, 'steps', '--session', cleanId, '--json'], {
      timeout: 8_000,
      maxBuffer: 4 * 1024 * 1024,
      windowsHide: true,
    })
      .then(({ stdout }) => {
        const parsed = JSON.parse(String(stdout || '{}'));
        const sess = parsed?.session || null;
        if (sess && String(sess.cascadeId || '').toLowerCase() === key) {
          this._putCachedSession(sess);
          return sess;
        }
        return null;
      })
      .catch(() => null)
      .finally(() => {
        this.inflightSession.delete(key);
      });

    this.inflightSession.set(key, task);
    return task;
  }

  _buildRichActiveSessionEntry(sessionObj, meta = null, isRunning = false) {
    const cascadeId = String(sessionObj?.cascadeId || meta?.id || '').trim();
    if (!cascadeId) return null;
    const composition = sessionObj ? buildContextComposition(sessionObj) : [];
    return {
      cascadeId,
      title: String(meta?.title || sessionObj?.title || `会话 ${cascadeId.slice(0, 8)}`),
      projectId: String(meta?.projectId || ''),
      projectName: String(meta?.projectName || sessionObj?.workspaceName || ''),
      workspaceName: String(sessionObj?.workspaceName || meta?.projectName || ''),
      model: String(sessionObj?.model || '--'),
      isRunning: Boolean(isRunning),
      stepCount: safeNum(sessionObj?.stepCount, 0),
      subagentCount: safeNum(sessionObj?.subagentCount, 0),
      inputTokens: safeNum(sessionObj?.inputTokens, 0),
      cacheReadTokens: safeNum(sessionObj?.cacheReadTokens, 0),
      outputTokens: safeNum(sessionObj?.outputTokens, 0),
      thinkingTokens: safeNum(sessionObj?.thinkingTokens, 0),
      responseTokens: safeNum(sessionObj?.responseTokens, 0),
      totalTokens: safeNum(sessionObj?.totalTokens, 0),
      cacheHitPct: safeNullableNum(sessionObj?.cacheHitPct),
      latestTps: safeNullableNum(sessionObj?.latestTps),
      avgTps: safeNullableNum(sessionObj?.avgTps),
      latestTtftSec: safeNullableNum(sessionObj?.latestTtftSec),
      avgTtftSec: safeNullableNum(sessionObj?.avgTtftSec),
      costUsd: safeNum(sessionObj?.costUsd, 0),
      savedCostUsd: safeNum(sessionObj?.savedCostUsd, 0),
      usedPct: safeNullableNum(sessionObj?.usedPct),
      contextTokens: safeNullableNum(sessionObj?.contextTokens),
      limitTokens: safeNullableNum(sessionObj?.limitTokens),
      recentSteps: Array.isArray(sessionObj?.recentSteps) ? sessionObj.recentSteps : [],
      contextComposition: composition,
    };
  }

  _buildLightweightActiveSessions(liveSnap, runningConvs = [], fetchedById = null, activeConvId = '') {
    const byId = new Map();
    const snapAc = liveSnap?.activeConversation && typeof liveSnap.activeConversation === 'object'
      ? liveSnap.activeConversation
      : null;
    const snapAcId = String(snapAc?.cascadeId || '').trim().toLowerCase();

    const addEntry = (id, meta, isRunning) => {
      const cleanId = String(id || '').trim();
      const key = cleanId.toLowerCase();
      if (!cleanId || byId.has(key)) return;
      const fetched = fetchedById?.get(key) || this._getCachedSession(cleanId);
      const isSnapMatch = Boolean(snapAc && snapAcId === key);
      const merged = mergeSessionTelemetry(fetched, snapAc, isSnapMatch);
      byId.set(key, {
        cascadeId: cleanId,
        title: String(meta?.title || fetched?.title || ''),
        projectId: String(meta?.projectId || ''),
        projectName: String(meta?.projectName || fetched?.workspaceName || ''),
        model: String(fetched?.model || ''),
        isRunning: Boolean(isRunning || (isSnapMatch && snapAc?.isRunning)),
        stepCount: merged.stepCount,
        usedPct: merged.usedPct,
        contextTokens: merged.contextTokens,
        limitTokens: merged.limitTokens,
        latestTps: merged.latestTps,
        avgTps: merged.avgTps,
        latestTtftSec: merged.latestTtftSec,
      });
    };

    for (const rc of runningConvs) {
      addEntry(rc.id, rc, true);
    }
    const cleanActiveId = String(activeConvId || '').trim();
    if (cleanActiveId && !byId.has(cleanActiveId.toLowerCase())) {
      addEntry(cleanActiveId, null, false);
    }
    if (snapAc?.cascadeId && (snapAc.isRunning || byId.size === 0)) {
      addEntry(snapAc.cascadeId, null, Boolean(snapAc.isRunning));
    }
    return [...byId.values()].slice(0, 6);
  }

  _collectBannerTargetIds(runningConvs = [], activeConvId = '') {
    const ordered = [];
    const seen = new Set();
    const push = (id) => {
      const clean = String(id || '').trim();
      const low = clean.toLowerCase();
      if (!clean || seen.has(low)) return;
      seen.add(low);
      ordered.push(clean);
    };
    for (const rc of runningConvs) push(rc.id);
    push(activeConvId);
    return ordered.slice(0, 6);
  }

  _triggerSessionWarmup(targetIds = []) {
    if (!targetIds.length) return;
    const script = this.resolveCliUsageScript();
    if (!script && !this.nativeEngine) return;
    const now = Date.now();
    const missing = targetIds.filter((id) => {
      const key = id.toLowerCase();
      if (this._getCachedSession(id)) return false;
      const until = this.sessionWarmupCooldown.get(key) || 0;
      return now >= until;
    });
    if (missing.length === 0) return;

    for (const id of missing) {
      this.sessionWarmupCooldown.set(id.toLowerCase(), now + 4_000);
    }

    const work = script
      ? Promise.all(missing.map((id) => this._fetchSessionStats(script, id, { force: false })))
      : Promise.resolve(
          missing.map((id) => {
            const sess = this.nativeEngine.getSessionStats(id, { force: false });
            if (sess?.cascadeId) this._putCachedSession(sess);
            return sess;
          }),
        );

    work
      .then((results) => {
        if (results.some(Boolean)) {
          this.quotaCache = null;
          this.onSessionsEnriched?.();
        }
      })
      .catch(() => {});
  }

  _getCachedPlanTier() {
    return this.nativeEngine?.getCachedPlanTier?.() || null;
  }

  _triggerPlanTierWarmup() {
    if (!this.nativeEngine || this.planTierWarmupInflight) return;
    if (this._getCachedPlanTier()) return;
    const now = Date.now();
    if (now < this.planTierWarmupCooldownUntil) return;
    this.planTierWarmupCooldownUntil = now + 15_000;
    this.planTierWarmupInflight = this.nativeEngine
      .getPlanTier({ force: false })
      .then((tier) => {
        if (tier) {
          this.quotaCache = null;
          this.onSessionsEnriched?.();
        }
        return tier;
      })
      .catch(() => null)
      .finally(() => {
        this.planTierWarmupInflight = null;
      });
  }

  async _resolvePlanTier({ force = false } = {}) {
    if (!this.nativeEngine) return null;
    try {
      return await this.nativeEngine.getPlanTier({ force });
    } catch {
      return this._getCachedPlanTier();
    }
  }

  _triggerNativeWarmup() {
    if (!this.nativeEngine || this.nativeWarmupInflight) return;
    this.nativeWarmupInflight = this.nativeEngine
      .getQuotaSnapshot({ force: false })
      .catch(() => null)
      .finally(() => {
        this.nativeWarmupInflight = null;
    this.planTierWarmupInflight = null;
    this.planTierWarmupCooldownUntil = 0;
      });
  }

  /**
   * Fast, zero-subprocess snapshot for Tab 1 live banner & WS telemetry push.
   */
  getFastLiveSnapshot() {
    const snap = this.readLiveSnapshotRaw();
    const installed = this.isInstalled();
    const runningConvs = this.getRunningConversations();
    const activeConvId = this._resolveActiveConvId();
    const targetIds = this._collectBannerTargetIds(runningConvs, activeConvId);
    if (!snap) {
      const nativeQuotas = this.nativeEngine ? this.nativeEngine.getCachedQuotas() : null;
      if (this.nativeEngine && !nativeQuotas) {
        this._triggerNativeWarmup();
      }
      const fetchedById = new Map();
      if (this.nativeEngine && targetIds.length > 0) {
        for (const id of targetIds) {
          const hit = this._getCachedSession(id);
          if (hit) fetchedById.set(id.toLowerCase(), hit);
        }
        this._triggerSessionWarmup(targetIds);
      }
      const activeSessions = this._buildLightweightActiveSessions(null, runningConvs, fetchedById, activeConvId);
      const runningCount = runningConvs.length;
      const primaryActive = activeSessions[0] || null;
      const planTier = this._getCachedPlanTier();
      if (!planTier) this._triggerPlanTierWarmup();
      return {
        ok: true,
        installed,
        updatedAtMs: nativeQuotas?.updatedAtMs || Date.now(),
        runningCount,
        runningSubCount: 0,
        hasWaiting: false,
        planTier,
        quotas: nativeQuotas,
        activeConversation: primaryActive,
        activeSessions,
        health: computeHealthSummary({
          quotas: nativeQuotas,
          session: primaryActive,
          liveActive: null,
          runningCount,
        }),
      };
    }

    this._triggerSessionWarmup(targetIds);
    const quotas = mergeQuotas(null, snap.quotas);
    const snapAc = snap.activeConversation && typeof snap.activeConversation === 'object'
      ? snap.activeConversation
      : null;
    const ac = snapAc
      ? (() => {
          const cid = String(snapAc.cascadeId || '');
          const cached = this._getCachedSession(cid);
          const merged = mergeSessionTelemetry(cached, snapAc, true);
          return {
            cascadeId: cid,
            isRunning: Boolean(snapAc.isRunning),
            stepCount: merged.stepCount,
            usedPct: merged.usedPct,
            contextTokens: merged.contextTokens,
            limitTokens: merged.limitTokens,
            latestTps: merged.latestTps,
            avgTps: merged.avgTps,
            latestTtftSec: merged.latestTtftSec,
          };
        })()
      : null;

    const activeSessions = this._buildLightweightActiveSessions(snap, runningConvs, null, activeConvId);
    const runningCount = Math.max(safeNum(snap.runningCount, 0), runningConvs.length);
    const primarySession = activeSessions[0] || null;
    const planTier = this._getCachedPlanTier();
    if (!planTier) this._triggerPlanTierWarmup();
    return {
      ok: true,
      installed: true,
      updatedAtMs: safeNum(snap.updatedAtMs, Date.now()),
      runningCount,
      runningSubCount: safeNum(snap.runningSubCount, 0),
      hasWaiting: Boolean(snap.hasWaiting),
      planTier,
      quotas,
      activeConversation: ac,
      activeSessions,
      health: computeHealthSummary({
        quotas,
        session: primarySession,
        liveActive: snapAc,
        runningCount,
      }),
    };
  }

  async getQuotaSnapshot({ force = false } = {}) {
    const now = Date.now();
    if (!force && this.quotaCache && this.quotaCache.expiresAt > now) {
      return this.quotaCache.data;
    }

    const snapRaw = this.readLiveSnapshotRaw();
    const runningConvs = this.getRunningConversations();
    const activeConvId = this._resolveActiveConvId();
    const script = this.resolveCliUsageScript();
    const fetchedById = new Map();

    // Enrich each running conversation and the active desktop conversation with exact per-session stats
    const targetIds = this._collectBannerTargetIds(runningConvs, activeConvId);
    if (targetIds.length > 0) {
      const needIds = targetIds.filter((id) => force || !this._getCachedSession(id));
      if (needIds.length > 0) {
        if (script) {
          const fetchedList = await Promise.all(
            needIds.map((id) => this._fetchSessionStats(script, id, { force })),
          );
          for (const sess of fetchedList) {
            if (sess?.cascadeId) {
              fetchedById.set(String(sess.cascadeId).toLowerCase(), sess);
            }
          }
        } else if (this.nativeEngine) {
          for (const id of needIds) {
            const sess = this.nativeEngine.getSessionStats(id, { force });
            if (sess?.cascadeId) {
              this._putCachedSession(sess);
              fetchedById.set(String(sess.cascadeId).toLowerCase(), sess);
            }
          }
        }
      }
    }

    const planTier = await this._resolvePlanTier({ force: false });
    const fast = this.getFastLiveSnapshot();
    const activeSessions = this._buildLightweightActiveSessions(snapRaw, runningConvs, fetchedById, activeConvId);
    if (fast.quotas && (snapRaw || !force)) {
      const enriched = {
        ...fast,
        planTier: planTier || fast.planTier || null,
        activeConversation: fast.activeConversation || activeSessions[0] || null,
        activeSessions,
      };
      this.quotaCache = { expiresAt: now + QUOTA_CACHE_TTL_MS, data: enriched };
      return enriched;
    }

    if (script) {
      try {
        const { stdout } = await execFileAsync(process.execPath, [script, 'quota', '--json'], {
          timeout: 8_000,
          maxBuffer: 2 * 1024 * 1024,
          windowsHide: true,
        });
        const parsed = JSON.parse(String(stdout || '{}'));
        let quotas = mergeQuotas(parsed.quotas, null);
        if (!quotas && this.nativeEngine) {
          quotas = await this.nativeEngine.getQuotaSnapshot({ force }).catch(() => null);
        }
        const data = {
          ok: true,
          installed: true,
          updatedAtMs: Date.now(),
          runningCount: fast.runningCount,
          runningSubCount: fast.runningSubCount,
          hasWaiting: fast.hasWaiting,
          planTier: planTier || fast.planTier || null,
          quotas,
          activeConversation: fast.activeConversation || activeSessions[0] || null,
          activeSessions,
          health: computeHealthSummary({
            quotas,
            session: activeSessions[0] || null,
            liveActive: fast.activeConversation,
            runningCount: fast.runningCount,
          }),
        };
        this.quotaCache = { expiresAt: now + QUOTA_CACHE_TTL_MS, data };
        return data;
      } catch (err) {
        if (!this.nativeEngine) {
          return {
            ...fast,
            activeSessions,
            error: err?.message || 'Quota read failed',
          };
        }
      }
    }

    if (this.nativeEngine) {
      const quotas = await this.nativeEngine.getQuotaSnapshot({ force }).catch(() => null);
      const primaryActive = activeSessions[0] || fast.activeConversation || null;
      const installed = Boolean(quotas?.pools?.length || this.nativeEngine.isAvailable());
      const data = {
        ok: true,
        installed,
        updatedAtMs: quotas?.updatedAtMs || Date.now(),
        runningCount: fast.runningCount,
        runningSubCount: fast.runningSubCount,
        hasWaiting: fast.hasWaiting,
        planTier: quotas?.planTier || planTier || fast.planTier || null,
        quotas,
        activeConversation: primaryActive,
        activeSessions,
        health: computeHealthSummary({
          quotas,
          session: primaryActive,
          liveActive: null,
          runningCount: fast.runningCount,
        }),
      };
      this.quotaCache = { expiresAt: now + QUOTA_CACHE_TTL_MS, data };
      return data;
    }

    return {
      ...fast,
      activeSessions,
      installed: false,
      reason: '未检测到本地用量监控数据源',
    };
  }

  /**
   * Full overview for Tab 2 Monitor Dashboard.
   */
  async getOverview({ range = '7d', sessionId = '', force = false } = {}) {
    const normalizedRange = VALID_RANGES.has(String(range || '').toLowerCase())
      ? String(range).toLowerCase()
      : '7d';
    const cleanSession = String(sessionId || '').trim();
    const cacheKey = `${normalizedRange}|${cleanSession}`;
    const now = Date.now();

    if (!force) {
      const cached = this.overviewCache.get(cacheKey);
      if (cached && cached.expiresAt > now) {
        return cached.data;
      }
      const pending = this.inflightOverview.get(cacheKey);
      if (pending) return pending;
    }

    const task = this._computeOverview(normalizedRange, cleanSession, { force })
      .then((result) => {
        this.overviewCache.set(cacheKey, {
          expiresAt: Date.now() + OVERVIEW_CACHE_TTL_MS,
          data: result,
        });
        return result;
      })
      .finally(() => {
        this.inflightOverview.delete(cacheKey);
      });

    this.inflightOverview.set(cacheKey, task);
    return task;
  }

  async _assembleOverviewResponse({
    raw,
    source,
    range,
    sessionId,
    liveSnap,
    fallbackSummary,
    fetchExtraSession,
  }) {
    const quotas = mergeQuotas(raw.quotas, liveSnap?.quotas);
    const runningConvs = this.getRunningConversations();
    const runningCount = Math.max(safeNum(liveSnap?.runningCount, 0), runningConvs.length);
    const runningSubCount = safeNum(liveSnap?.runningSubCount, 0);
    const rawSession = raw.session || null;
    if (rawSession?.cascadeId) {
      this._putCachedSession(rawSession);
    }

    const activeSessions = [];
    if (!sessionId) {
      const runningById = new Map();
      for (const rc of runningConvs) {
        runningById.set(String(rc.id || '').toLowerCase(), rc);
      }

      const orderedIds = [];
      const seenIds = new Set();
      const pushId = (id) => {
        const clean = String(id || '').trim();
        const low = clean.toLowerCase();
        if (!clean || seenIds.has(low)) return;
        seenIds.add(low);
        orderedIds.push(clean);
      };

      for (const rc of runningConvs) pushId(rc.id);
      if (liveSnap?.activeConversation?.isRunning && liveSnap?.activeConversation?.cascadeId) {
        pushId(liveSnap.activeConversation.cascadeId);
      }
      const activeConvId = this._resolveActiveConvId();
      if (orderedIds.length === 0 && activeConvId) {
        pushId(activeConvId);
      }
      if (orderedIds.length === 0 && rawSession?.cascadeId) {
        pushId(rawSession.cascadeId);
      }

      const limitedIds = orderedIds.slice(0, 6);
      const rawSessLow = String(rawSession?.cascadeId || '').toLowerCase();
      const extraIds = limitedIds.filter((id) => id.toLowerCase() !== rawSessLow);
      const extraFetchedMap = new Map();
      if (extraIds.length > 0 && typeof fetchExtraSession === 'function') {
        const fetchedList = await Promise.all(extraIds.map((id) => fetchExtraSession(id)));
        for (const item of fetchedList) {
          if (item?.cascadeId) {
            this._putCachedSession(item);
            extraFetchedMap.set(String(item.cascadeId).toLowerCase(), item);
          }
        }
      }

      for (const id of limitedIds) {
        const low = id.toLowerCase();
        const meta = runningById.get(low) || null;
        const sessObj =
          low === rawSessLow
            ? rawSession
            : extraFetchedMap.get(low) || this._getCachedSession(id) || null;
        const isRunning = Boolean(
          meta ||
            (liveSnap?.activeConversation?.isRunning &&
              String(liveSnap.activeConversation.cascadeId || '').toLowerCase() === low),
        );
        const enriched = this._buildRichActiveSessionEntry(sessObj, meta, isRunning);
        if (enriched) activeSessions.push(enriched);
      }
    } else if (rawSession) {
      const enriched = this._buildRichActiveSessionEntry(rawSession, null, false);
      if (enriched) activeSessions.push(enriched);
    }

    const session = activeSessions[0] || rawSession;
    const contextComposition =
      Array.isArray(session?.contextComposition) && session.contextComposition.length > 0
        ? session.contextComposition
        : buildContextComposition(session);
    const daily14 = Array.isArray(raw.daily14) ? raw.daily14 : [];
    const history = Array.isArray(raw.history) ? raw.history : [];
    const heatmapDays = buildHeatmapDays(daily14, history, Date.now(), 42);
    const planTier = (await this._resolvePlanTier({ force: false })) || quotas?.planTier || null;
    const health = computeHealthSummary({
      quotas,
      session,
      liveActive: liveSnap?.activeConversation || null,
      runningCount,
    });

    return {
      ok: true,
      installed: true,
      source,
      range: raw.range || range,
      hasData: Boolean(raw.hasData || quotas?.pools?.length),
      updatedAtMs: Date.now(),
      runningCount,
      runningSubCount,
      planTier,
      health,
      quotas,
      session,
      activeSessions,
      contextComposition,
      windows: raw.windows || null,
      daily14,
      heatmapDays,
      models: Array.isArray(raw.models) ? raw.models.slice(0, 12) : [],
      workspaces: Array.isArray(raw.workspaces) ? raw.workspaces.slice(0, 12) : [],
      sources: Array.isArray(raw.sources) ? raw.sources : [],
      fallbackSummary,
    };
  }

  async _computeNativeOverview(range, sessionId, { force = false, liveSnap = null, fallbackSummary = {} } = {}) {
    if (!this.nativeEngine) return null;
    const runningConvs = this.getRunningConversations();
    const raw = await this.nativeEngine.getOverview({
      range,
      sessionId,
      force,
      runningConvs,
    });
    return this._assembleOverviewResponse({
      raw,
      source: 'native',
      range,
      sessionId,
      liveSnap,
      fallbackSummary,
      fetchExtraSession: async (id) => this.nativeEngine.getSessionStats(id, { force: false }),
    });
  }

  async _computeOverview(range, sessionId, { force = false } = {}) {
    const script = this.resolveCliUsageScript();
    const liveSnap = this.readLiveSnapshotRaw();
    const fallbackSummary = this.getFallbackStats();

    if (!script) {
      if (this.nativeEngine) {
        try {
          const nativeRes = await this._computeNativeOverview(range, sessionId, {
            force,
            liveSnap,
            fallbackSummary,
          });
          if (nativeRes) return nativeRes;
        } catch {
          // fall through to snapshot/fallback
        }
      }
      const fast = this.getFastLiveSnapshot();
      return {
        ok: true,
        installed: Boolean(liveSnap),
        source: liveSnap ? 'snapshot_only' : 'fallback',
        reason: liveSnap
          ? '仅读取到实时快照，未找到 usage-monitor CLI 统计脚本'
          : '电脑端未安装 usage-monitor 插件，当前展示基础桥接状态',
        range,
        hasData: Boolean(liveSnap),
        updatedAtMs: Date.now(),
        runningCount: fast.runningCount,
        runningSubCount: fast.runningSubCount,
        health: fast.health,
        quotas: fast.quotas,
        session: null,
        activeSessions: [],
        contextComposition: [],
        windows: null,
        daily14: [],
        heatmapDays: [],
        models: [],
        workspaces: [],
        sources: [],
        fallbackSummary,
      };
    }

    const args = [script, 'overview', '--range', range, '--limit', '40', '--json'];
    if (sessionId) {
      args.push('--session', sessionId);
    }

    try {
      const { stdout } = await execFileAsync(process.execPath, args, {
        timeout: 12_000,
        maxBuffer: 8 * 1024 * 1024,
        windowsHide: true,
      });
      const raw = JSON.parse(String(stdout || '{}'));
      // If external usage-monitor has no fresh quota snapshot (e.g. sidecar panel not running),
      // seamlessly enrich quotas via built-in NativeQuotaClient.
      if (!raw.quotas && !liveSnap?.quotas && this.nativeEngine) {
        const nativeQuotas = await this.nativeEngine.getQuotaSnapshot({ force }).catch(() => null);
        if (nativeQuotas?.pools?.length) {
          raw.quotas = nativeQuotas;
        }
      }
      return this._assembleOverviewResponse({
        raw,
        source: 'usage-monitor',
        range,
        sessionId,
        liveSnap,
        fallbackSummary,
        fetchExtraSession: (id) => this._fetchSessionStats(script, id),
      });
    } catch (err) {
      if (this.nativeEngine) {
        try {
          const nativeRes = await this._computeNativeOverview(range, sessionId, {
            force,
            liveSnap,
            fallbackSummary,
          });
          if (nativeRes) return nativeRes;
        } catch {
          // fall through to degraded fallback
        }
      }
      const fast = this.getFastLiveSnapshot();
      return {
        ok: true,
        installed: true,
        source: 'degraded',
        reason: `读取 usage-monitor 失败：${err?.message || 'unknown error'}`,
        range,
        hasData: Boolean(fast.quotas),
        updatedAtMs: Date.now(),
        runningCount: fast.runningCount,
        runningSubCount: fast.runningSubCount,
        health: fast.health,
        quotas: fast.quotas,
        session: null,
        activeSessions: [],
        contextComposition: [],
        windows: null,
        daily14: [],
        heatmapDays: [],
        models: [],
        workspaces: [],
        sources: [],
        fallbackSummary,
      };
    }
  }
}
