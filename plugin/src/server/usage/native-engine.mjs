/**
 * @fileoverview Standalone native usage monitoring & historical aggregation engine for AgyPocket.
 *
 * Reads Antigravity's native local conversation databases (`conversations/<uuid>.db`),
 * summary metadata (`conversation_summaries.db` + `annotations/*.pbtxt`), and live
 * Language Server RPC quota pools (`NativeQuotaClient`) with mtime-based incremental
 * caching and compact on-disk archival — zero dependency on external `usage-monitor`.
 *
 * Derived/adapted from antigravity-usage-monitor (GNU GPL v3):
 * https://github.com/yuhuan2498281558/antigravity-usage-monitor
 */

import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { NativeQuotaClient } from './native-quota.mjs';
import { computeStepCost, resolveModelIdentity } from './pricing-data.mjs';
import {
  UUID_RE,
  decodeLocalConversationDb,
  getNodeSqliteDatabaseSync,
  readProductSummaryIndex,
} from './proto-sqlite.mjs';

const CACHE_SCHEMA_VERSION = 2;
const MAX_DB_FILES_PER_SCAN = 240;
const SUMMARY_TTL_MS = 8_000;

const DEFAULT_PRODUCT_SPECS = Object.freeze([
  { dirName: 'antigravity', appSource: 'standalone' },
  { dirName: 'antigravity-ide', appSource: 'ide' },
  { dirName: 'antigravity-idea', appSource: 'ide' },
  { dirName: 'antigravity-cli', appSource: 'cli' },
]);

function safeNonNegInt(v) {
  const n = Number(v);
  return Number.isFinite(n) && n > 0 ? Math.floor(n) : 0;
}

function getStartOfLocalDayMs(nowMs = Date.now()) {
  const d = new Date(nowMs);
  d.setHours(0, 0, 0, 0);
  return d.getTime();
}

function getStartOfLocalOffsetDaysMs(nowMs, offsetDays) {
  const d = new Date(nowMs);
  d.setHours(0, 0, 0, 0);
  d.setDate(d.getDate() - offsetDays);
  return d.getTime();
}

function toLocalDayKey(tsMs) {
  const d = new Date(tsMs);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function computeFileSignature(dbPath) {
  try {
    const st = fs.statSync(dbPath);
    let walSig = '0:0';
    try {
      const walSt = fs.statSync(`${dbPath}-wal`);
      walSig = `${walSt.size}:${Math.floor(walSt.mtimeMs)}`;
    } catch {
      // no wal file
    }
    return `${st.size}:${Math.floor(st.mtimeMs)}|${walSig}`;
  } catch {
    return '';
  }
}

function createWindowBucket() {
  return {
    calls: 0,
    sessionsSet: new Set(),
    inputTokens: 0,
    cacheReadTokens: 0,
    outputTokens: 0,
    thinkingTokens: 0,
    responseTokens: 0,
    totalTokens: 0,
    costUsd: 0,
    savedCostUsd: 0,
    unpricedCalls: 0,
  };
}

function addStepToBucket(bucket, step, costUsd, savedCostUsd, groupCid) {
  bucket.calls += 1;
  if (groupCid) bucket.sessionsSet.add(groupCid);
  bucket.inputTokens += step.inputTokens;
  bucket.cacheReadTokens += step.cacheReadTokens;
  bucket.outputTokens += step.outputTokens;
  bucket.thinkingTokens += step.thinkingTokens;
  bucket.responseTokens += step.responseTokens;
  bucket.totalTokens += step.inputTokens + step.cacheReadTokens + step.outputTokens;
  if (costUsd !== null) {
    bucket.costUsd += costUsd;
    bucket.savedCostUsd += savedCostUsd;
  } else {
    bucket.unpricedCalls += 1;
  }
}

function finalizeBucket(bucket) {
  const promptTok = bucket.inputTokens + bucket.cacheReadTokens;
  return {
    calls: bucket.calls,
    sessions: bucket.sessionsSet.size,
    inputTokens: bucket.inputTokens,
    cacheReadTokens: bucket.cacheReadTokens,
    outputTokens: bucket.outputTokens,
    thinkingTokens: bucket.thinkingTokens,
    responseTokens: bucket.responseTokens,
    totalTokens: bucket.totalTokens,
    cacheHitPct: promptTok > 0 ? +((bucket.cacheReadTokens / promptTok) * 100).toFixed(1) : null,
    costUsd: +bucket.costUsd.toFixed(4),
    savedCostUsd: +bucket.savedCostUsd.toFixed(4),
    unpricedCalls: bucket.unpricedCalls,
  };
}

export function computeSessionContextMetrics(steps = []) {
  let contextTokens = 0;
  let limitTokens = 0;
  let hasReportedLimit = false;
  for (const step of Array.isArray(steps) ? steps : []) {
    if (!step) continue;
    const promptTok = safeNonNegInt(step.inputTokens) + safeNonNegInt(step.cacheReadTokens);
    const outTok = safeNonNegInt(step.outputTokens);
    if (step.isCompactionStep) {
      if (Number(step.estimatedContextTokens || 0) > 0) {
        contextTokens = Number(step.estimatedContextTokens);
      }
    } else if (promptTok > 0) {
      contextTokens = promptTok + outTok;
    } else if (Number(step.estimatedContextTokens || 0) > 0) {
      contextTokens = Number(step.estimatedContextTokens);
    }
    if (Number(step.reportedContextLimitTokens || 0) > 0) {
      limitTokens = Number(step.reportedContextLimitTokens);
      hasReportedLimit = true;
    } else if (!step.isCompactionStep && !hasReportedLimit && Number(step.maxContextBudgetTokens || 0) > 0) {
      limitTokens = Number(step.maxContextBudgetTokens);
    }
  }
  const usedPct =
    limitTokens > 0 && contextTokens > 0
      ? Math.min(100, +((contextTokens / limitTokens) * 100).toFixed(1))
      : null;
  return { contextTokens, limitTokens, usedPct };
}

function summarizeSpeedAndTtft(steps = []) {
  let tpsSum = 0;
  let tpsCount = 0;
  let latestTps = null;
  let ttftSum = 0;
  let ttftCount = 0;
  let latestTtftSec = null;

  for (const st of steps) {
    if (!st || st.isCompactionStep) continue;
    if (typeof st.totalTokPerSec === 'number' && Number.isFinite(st.totalTokPerSec) && st.totalTokPerSec > 0) {
      latestTps = +st.totalTokPerSec.toFixed(1);
      if (st.speedSampleEligible) {
        tpsSum += st.totalTokPerSec;
        tpsCount += 1;
      }
    }
    if (typeof st.ttftSec === 'number' && Number.isFinite(st.ttftSec) && st.ttftSec >= 0) {
      latestTtftSec = +st.ttftSec.toFixed(2);
      ttftSum += st.ttftSec;
      ttftCount += 1;
    }
  }

  return {
    latestTps,
    avgTps: tpsCount > 0 ? +(tpsSum / tpsCount).toFixed(1) : latestTps,
    latestTtftSec,
    avgTtftSec: ttftCount > 0 ? +(ttftSum / ttftCount).toFixed(2) : latestTtftSec,
  };
}

function resolveRangeStartMs(range, nowMs) {
  const key = String(range || '7d').trim().toLowerCase();
  if (key === 'today') return { key: 'today', startMs: getStartOfLocalDayMs(nowMs) };
  if (key === '7d') return { key: '7d', startMs: getStartOfLocalOffsetDaysMs(nowMs, 6) };
  if (key === '30d') return { key: '30d', startMs: getStartOfLocalOffsetDaysMs(nowMs, 29) };
  return { key: 'all', startMs: 0 };
}

function classifyStepPoolKey(modelInfo) {
  const fam = modelInfo?.family || 'Other';
  if (fam === 'Claude' || fam === 'GPT') return 'Claude & GPT';
  if (fam === 'Gemini') {
    const id = `${modelInfo?.modelId || ''} ${modelInfo?.label || ''}`.toLowerCase();
    if (id.includes('carbon')) return 'Carbon';
    if (id.includes('argon')) return 'Argon';
    return 'Gemini';
  }
  return 'Other';
}

export class NativeUsageEngine {
  /**
   * @param {{
   *   dataDir?: string,
   *   productDirs?: Array<{ dir: string, appSource: string }>,
   *   daemonDirs?: string[],
   *   env?: NodeJS.ProcessEnv,
   *   getRuntimeEndpoint?: () => ({ addr: string, csrfToken: string } | null),
   *   quotaClient?: NativeQuotaClient,
   * }} [opts]
   */
  constructor(opts = {}) {
    this.env = opts.env || process.env;
    this.dataDir = opts.dataDir || '';
    this.cacheFile = this.dataDir ? path.join(this.dataDir, 'native-usage-cache.json') : '';
    this.explicitProductDirs = Array.isArray(opts.productDirs) ? opts.productDirs : null;
    this.quotaClient =
      opts.quotaClient ||
      new NativeQuotaClient({
        daemonDirs: opts.daemonDirs,
        env: this.env,
        getRuntimeEndpoint: opts.getRuntimeEndpoint,
      });

    /** @type {Map<string, object>} */
    this.entries = new Map();
    /** @type {Map<string, { ts: number, index: Map<string, object> }>} */
    this.summaryMemo = new Map();
    this.cacheLoaded = false;
    this.cacheDirty = false;
    this.saveTimer = null;
  }

  resolveProductDirs() {
    if (this.explicitProductDirs) {
      return this.explicitProductDirs.filter((p) => p?.dir && fs.existsSync(p.dir));
    }
    const home = os.homedir();
    const dirs = [];
    for (const spec of DEFAULT_PRODUCT_SPECS) {
      const full = path.join(home, '.gemini', spec.dirName);
      if (fs.existsSync(full)) {
        dirs.push({ dir: full, appSource: spec.appSource });
      }
    }
    return dirs;
  }

  isAvailable() {
    const hasSqlite = Boolean(getNodeSqliteDatabaseSync());
    const hasProductData = this.resolveProductDirs().some((p) =>
      fs.existsSync(path.join(p.dir, 'conversations')),
    );
    return (hasSqlite && hasProductData) || this.quotaClient.hasDiscoverableEndpoint() || Boolean(this.quotaClient.getCachedQuotas());
  }

  _loadDiskCacheIfNeeded() {
    if (this.cacheLoaded) return;
    this.cacheLoaded = true;
    if (!this.cacheFile || !fs.existsSync(this.cacheFile)) return;
    try {
      const parsed = JSON.parse(fs.readFileSync(this.cacheFile, 'utf8'));
      if (parsed?.version !== CACHE_SCHEMA_VERSION || !parsed.entries || typeof parsed.entries !== 'object') {
        return;
      }
      for (const [cid, entry] of Object.entries(parsed.entries)) {
        if (!entry || typeof entry !== 'object' || !Array.isArray(entry.steps)) continue;
        this.entries.set(cid.toLowerCase(), entry);
      }
    } catch {
      // ignore corrupted cache
    }
  }

  _scheduleCacheSave() {
    if (!this.cacheFile || !this.cacheDirty) return;
    if (this.saveTimer) return;
    this.saveTimer = setTimeout(() => {
      this.saveTimer = null;
      this.flushCache();
    }, 1500);
    this.saveTimer?.unref?.();
  }

  flushCache() {
    if (!this.cacheFile || !this.cacheDirty) return;
    this.cacheDirty = false;
    try {
      fs.mkdirSync(path.dirname(this.cacheFile), { recursive: true });
      const payload = {
        version: CACHE_SCHEMA_VERSION,
        updatedAtMs: Date.now(),
        entries: Object.fromEntries(this.entries.entries()),
      };
      const tmp = `${this.cacheFile}.tmp.${process.pid}`;
      fs.writeFileSync(tmp, JSON.stringify(payload), 'utf8');
      fs.renameSync(tmp, this.cacheFile);
    } catch {
      // non-fatal cache save failure
    }
  }

  _getSummaryIndex(productDir) {
    const now = Date.now();
    const hit = this.summaryMemo.get(productDir);
    if (hit && now - hit.ts < SUMMARY_TTL_MS) return hit.index;
    const index = readProductSummaryIndex(productDir);
    this.summaryMemo.set(productDir, { ts: now, index });
    return index;
  }

  /**
   * Incrementally scan all local Antigravity `conversations/<uuid>.db` files and update cache.
   */
  scanLocalConversations({ targetSessionId = '' } = {}) {
    this._loadDiskCacheIfNeeded();
    const productDirs = this.resolveProductDirs();
    const seenLiveIds = new Set();
    const candidates = [];

    for (const { dir, appSource } of productDirs) {
      const convDir = path.join(dir, 'conversations');
      if (!fs.existsSync(convDir)) continue;
      const summaryIndex = this._getSummaryIndex(dir);
      let files = [];
      try {
        files = fs.readdirSync(convDir);
      } catch {
        continue;
      }
      for (const name of files) {
        if (!name.endsWith('.db')) continue;
        const cid = name.slice(0, -3).toLowerCase();
        if (!UUID_RE.test(cid)) continue;
        const fullPath = path.join(convDir, name);
        let mtimeMs = 0;
        try {
          mtimeMs = fs.statSync(fullPath).mtimeMs;
        } catch {
          continue;
        }
        seenLiveIds.add(cid);
        candidates.push({
          cid,
          fullPath,
          appSource,
          mtimeMs,
          summary: summaryIndex.get(cid) || null,
        });
      }
    }

    candidates.sort((a, b) => b.mtimeMs - a.mtimeMs);
    const cleanTarget = String(targetSessionId || '').trim().toLowerCase();
    const toScan = candidates.slice(0, MAX_DB_FILES_PER_SCAN);
    if (cleanTarget && !toScan.some((c) => c.cid === cleanTarget)) {
      const targetCand = candidates.find((c) => c.cid === cleanTarget);
      if (targetCand) toScan.unshift(targetCand);
    }

    for (const item of toScan) {
      const sig = computeFileSignature(item.fullPath);
      const prev = this.entries.get(item.cid);
      const sum = item.summary;

      if (prev && prev.sig === sig) {
        // Refresh mutable metadata (title/workspace/running) without re-decoding SQLite
        if (sum) {
          if (sum.title && sum.title !== prev.title) {
            prev.title = sum.title;
            this.cacheDirty = true;
          }
          if (sum.workspacePath && sum.workspacePath !== prev.workspacePath) {
            prev.workspacePath = sum.workspacePath;
            prev.workspaceName = sum.workspaceName || path.basename(sum.workspacePath);
            this.cacheDirty = true;
          }
          if (sum.parentConversationId && !prev.parentConversationId) {
            prev.parentConversationId = sum.parentConversationId;
            this.cacheDirty = true;
          }
          prev.isRunning = Boolean(sum.isRunning);
        }
        prev.archived = Boolean(sum?.archived);
        continue;
      }

      const decoded = decodeLocalConversationDb(item.fullPath, { cascadeId: item.cid });
      if (!decoded) continue;

      const entry = {
        cascadeId: item.cid,
        sig,
        appSource: item.appSource,
        title: sum?.title || prev?.title || '',
        workspacePath: sum?.workspacePath || prev?.workspacePath || '',
        workspaceName: sum?.workspaceName || prev?.workspaceName || '',
        parentConversationId: decoded.parentConversationId || sum?.parentConversationId || '',
        rootConversationId: decoded.rootConversationId || '',
        hasSubagentSpec: Boolean(decoded.hasSubagentSpec || (sum?.nestingDepth || 0) > 0),
        archived: Boolean(sum?.archived),
        isRunning: Boolean(sum?.isRunning),
        lastModifiedMs: Math.max(decoded.latestStepMs || 0, sum?.lastModifiedMs || 0, Math.floor(item.mtimeMs)),
        steps: decoded.steps,
      };
      this.entries.set(item.cid, entry);
      this.cacheDirty = true;
    }

    // Mark previously cached entries whose .db was deleted as archived (retained for historical accounting)
    for (const [cid, entry] of this.entries.entries()) {
      if (!seenLiveIds.has(cid)) {
        entry.archived = true;
        entry.isRunning = false;
      }
    }

    this._scheduleCacheSave();
  }

  _resolveRootId(cid) {
    let cur = cid;
    const visited = new Set([cur]);
    for (let depth = 0; depth < 8; depth += 1) {
      const entry = this.entries.get(cur);
      if (!entry) break;
      const candidate = entry.rootConversationId || entry.parentConversationId || '';
      if (!candidate || candidate === cur || visited.has(candidate)) break;
      if (!this.entries.has(candidate)) break;
      visited.add(candidate);
      cur = candidate;
    }
    return cur;
  }

  _buildSessionReport(group, limit = 16) {
    if (!group) return null;
    const orderedSteps = [...group.allSteps].sort(
      (a, b) => Number(a.createdAtMs || 0) - Number(b.createdAtMs || 0) || Number(a.stepIndex || 0) - Number(b.stepIndex || 0),
    );
    const contextSource = group.mainSteps.length > 0
      ? [...group.mainSteps].sort(
          (a, b) => Number(a.createdAtMs || 0) - Number(b.createdAtMs || 0) || Number(a.stepIndex || 0) - Number(b.stepIndex || 0),
        )
      : orderedSteps;

    let primaryModel = '--';
    let topCount = -1;
    for (const [mLabel, cnt] of group.modelCounts.entries()) {
      if (cnt > topCount) {
        topCount = cnt;
        primaryModel = mLabel;
      }
    }

    const ctx = computeSessionContextMetrics(contextSource);
    const spd = summarizeSpeedAndTtft(orderedSteps);
    const promptAll = group.inputTokens + group.cacheReadTokens;
    const stepLimit = Math.max(1, Math.min(100, Number(limit) || 16));
    const recentSteps = orderedSteps.slice(-stepLimit).map((st, idx) => {
      const pTok = st.inputTokens + st.cacheReadTokens;
      return {
        index: st.stepIndex != null ? Number(st.stepIndex) : orderedSteps.length - Math.min(stepLimit, orderedSteps.length) + idx + 1,
        createdAtMs: Number(st.createdAtMs || 0),
        model: st._resolvedShortName || st._resolvedLabel || 'Unknown',
        isSubagent: Boolean(st._isSubagentStep),
        isCompaction: Boolean(st.isCompactionStep),
        isReverted: false,
        inputTokens: st.inputTokens,
        cacheReadTokens: st.cacheReadTokens,
        outputTokens: st.outputTokens,
        thinkingTokens: st.thinkingTokens,
        cacheHitPct: pTok > 0 ? +((st.cacheReadTokens / pTok) * 100).toFixed(1) : null,
        tps: st.totalTokPerSec !== null && Number.isFinite(st.totalTokPerSec) ? +st.totalTokPerSec.toFixed(1) : null,
        ttftSec: st.ttftSec !== null && Number.isFinite(st.ttftSec) ? +st.ttftSec.toFixed(2) : null,
        costUsd: st._resolvedCostUsd !== null && Number.isFinite(st._resolvedCostUsd) ? +st._resolvedCostUsd.toFixed(4) : null,
        anomalyKind: null,
      };
    });

    return {
      cascadeId: group.cascadeId,
      title: group.title || `会话 ${group.cascadeId.slice(0, 8)}`,
      appSource: group.appSource || 'standalone',
      workspaceName: group.workspaceName || '',
      model: primaryModel,
      stepCount: group.calls,
      subagentCount: group.subagentIds.size,
      lastModifiedMs: group.lastModifiedMs,
      inputTokens: group.inputTokens,
      cacheReadTokens: group.cacheReadTokens,
      outputTokens: group.outputTokens,
      thinkingTokens: group.thinkingTokens,
      responseTokens: group.responseTokens,
      totalTokens: group.totalTokens,
      cacheHitPct: promptAll > 0 ? +((group.cacheReadTokens / promptAll) * 100).toFixed(1) : null,
      latestTps: spd.latestTps,
      avgTps: spd.avgTps,
      latestTtftSec: spd.latestTtftSec,
      avgTtftSec: spd.avgTtftSec,
      costUsd: +group.costUsd.toFixed(4),
      savedCostUsd: +group.savedCostUsd.toFixed(4),
      unpricedCalls: group.unpricedCalls,
      usedPct: ctx.usedPct,
      contextTokens: ctx.contextTokens || null,
      limitTokens: ctx.limitTokens || null,
      recentSteps,
    };
  }

  _buildGroups(dynamicModelMap) {
    const groups = new Map();
    const ensureGroup = (rootId, entry) => {
      let g = groups.get(rootId);
      if (!g) {
        const rootEntry = this.entries.get(rootId) || entry;
        g = {
          cascadeId: rootId,
          title: rootEntry?.title || '',
          appSource: rootEntry?.appSource || 'standalone',
          workspacePath: rootEntry?.workspacePath || '',
          workspaceName: rootEntry?.workspaceName || '',
          archived: Boolean(rootEntry?.archived),
          isRunning: Boolean(rootEntry?.isRunning),
          lastModifiedMs: Number(rootEntry?.lastModifiedMs || 0),
          calls: 0,
          subagentIds: new Set(),
          inputTokens: 0,
          cacheReadTokens: 0,
          outputTokens: 0,
          thinkingTokens: 0,
          responseTokens: 0,
          totalTokens: 0,
          costUsd: 0,
          savedCostUsd: 0,
          unpricedCalls: 0,
          modelCounts: new Map(),
          mainSteps: [],
          allSteps: [],
        };
        groups.set(rootId, g);
      }
      return g;
    };

    for (const [cid, entry] of this.entries.entries()) {
      const rootId = this._resolveRootId(cid);
      const isSub = rootId !== cid;
      const g = ensureGroup(rootId, entry);
      if (isSub) g.subagentIds.add(cid);
      if (!isSub && entry.title) g.title = entry.title;
      if (!g.workspacePath && entry.workspacePath) {
        g.workspacePath = entry.workspacePath;
        g.workspaceName = entry.workspaceName || path.basename(entry.workspacePath);
      }
      if (entry.lastModifiedMs > g.lastModifiedMs) g.lastModifiedMs = entry.lastModifiedMs;
      if (entry.isRunning) g.isRunning = true;
      if (!entry.archived) g.archived = false;

      for (const st of entry.steps || []) {
        const modelInfo = resolveModelIdentity({
          rawModelKey: st.modelKey,
          responseModel: st.responseModel,
          modelDisplayName: st.modelDisplayName,
          apiProvider: st.apiProvider,
          dynamicModelMap,
        });
        const costRes = computeStepCost(st, modelInfo, st.createdAtMs);
        const enriched = {
          ...st,
          _isSubagentStep: isSub,
          _resolvedLabel: modelInfo.label,
          _resolvedShortName: modelInfo.shortName,
          _resolvedFamily: modelInfo.family,
          _resolvedGroupKey: modelInfo.groupKey,
          _resolvedPoolKey: classifyStepPoolKey(modelInfo),
          _resolvedCostUsd: costRes.costUsd,
          _resolvedSavedUsd: costRes.savedCostUsd,
        };
        g.allSteps.push(enriched);
        if (!isSub) g.mainSteps.push(enriched);
        g.calls += 1;
        g.inputTokens += st.inputTokens;
        g.cacheReadTokens += st.cacheReadTokens;
        g.outputTokens += st.outputTokens;
        g.thinkingTokens += st.thinkingTokens;
        g.responseTokens += st.responseTokens;
        g.totalTokens += st.inputTokens + st.cacheReadTokens + st.outputTokens;
        if (costRes.costUsd !== null) {
          g.costUsd += costRes.costUsd;
          g.savedCostUsd += costRes.savedCostUsd;
        } else {
          g.unpricedCalls += 1;
        }
        g.modelCounts.set(modelInfo.shortName, (g.modelCounts.get(modelInfo.shortName) || 0) + 1);
      }
    }

    return groups;
  }

  getCachedQuotas() {
    return this.quotaClient.getCachedQuotas();
  }

  getCachedPlanTier() {
    return this.quotaClient.getCachedPlanTier();
  }

  async getPlanTier({ force = false } = {}) {
    return this.quotaClient.fetchPlanTier({ force });
  }

  async getQuotaSnapshot({ force = false } = {}) {
    return this.quotaClient.fetchQuotas({ force });
  }

  getSessionStats(cascadeId, { force = false } = {}) {
    const cleanId = String(cascadeId || '').trim().toLowerCase();
    if (!cleanId) return null;
    if (force || !this.entries.has(cleanId)) {
      this.scanLocalConversations({ targetSessionId: cleanId });
    }
    const groups = this._buildGroups(this.quotaClient.getDynamicModelMap());
    const rootId = this._resolveRootId(cleanId);
    const group = groups.get(cleanId) || groups.get(rootId) || null;
    return this._buildSessionReport(group, 20);
  }

  async getOverview({ range = '7d', sessionId = '', force = false, runningConvs = [] } = {}) {
    const nowMs = Date.now();
    // Refresh quotas first (or in parallel) so dynamicModelMap enriches placeholder names
    const quotasRaw = await this.quotaClient.fetchQuotas({ force }).catch(() => this.quotaClient.getCachedQuotas());
    const dynamicModelMap = this.quotaClient.getDynamicModelMap();

    this.scanLocalConversations({ targetSessionId: sessionId });
    const groupsMap = this._buildGroups(dynamicModelMap);
    const allGroups = [...groupsMap.values()].sort((a, b) => b.lastModifiedMs - a.lastModifiedMs);

    const todayStart = getStartOfLocalDayMs(nowMs);
    const d7Start = getStartOfLocalOffsetDaysMs(nowMs, 6);
    const d14Start = getStartOfLocalOffsetDaysMs(nowMs, 13);
    const d30Start = getStartOfLocalOffsetDaysMs(nowMs, 29);
    const selectedWin = resolveRangeStartMs(range, nowMs);

    const windowBuckets = {
      today: createWindowBucket(),
      '7d': createWindowBucket(),
      '30d': createWindowBucket(),
      all: createWindowBucket(),
      selected: createWindowBucket(),
    };

    const daily14Map = new Map();
    for (let off = 13; off >= 0; off -= 1) {
      const key = toLocalDayKey(getStartOfLocalOffsetDaysMs(nowMs, off));
      daily14Map.set(key, { date: key, calls: 0, totalTokens: 0, costUsd: 0 });
    }

    const modelAgg = new Map();
    const wsAgg = new Map();
    const sourceAgg = new Map();

    // Optional quota cycle usage counters per pool
    const poolCycles = new Map();
    if (quotasRaw?.pools?.length) {
      for (const p of quotasRaw.pools) {
        const start5h = p.reset5hMs ? p.reset5hMs - 5 * 3600 * 1000 : nowMs - 5 * 3600 * 1000;
        const startWk = p.resetWeeklyMs ? p.resetWeeklyMs - 7 * 86_400_000 : nowMs - 7 * 86_400_000;
        poolCycles.set(p.poolKey, {
          start5h,
          startWk,
          cycle5hTokens: 0,
          cycle5hCostUsd: 0,
          cycleWeeklyTokens: 0,
          cycleWeeklyCostUsd: 0,
        });
      }
    }

    for (const g of allGroups) {
      for (const st of g.allSteps) {
        const ts = Number(st.createdAtMs || g.lastModifiedMs || 0);
        const stepTokens = st.inputTokens + st.cacheReadTokens + st.outputTokens;
        const cost = st._resolvedCostUsd;
        const saved = st._resolvedSavedUsd || 0;

        addStepToBucket(windowBuckets.all, st, cost, saved, g.cascadeId);
        if (ts >= todayStart) addStepToBucket(windowBuckets.today, st, cost, saved, g.cascadeId);
        if (ts >= d7Start) addStepToBucket(windowBuckets['7d'], st, cost, saved, g.cascadeId);
        if (ts >= d30Start) addStepToBucket(windowBuckets['30d'], st, cost, saved, g.cascadeId);

        if (ts >= d14Start) {
          const dayKey = toLocalDayKey(ts);
          const rec = daily14Map.get(dayKey);
          if (rec) {
            rec.calls += 1;
            rec.totalTokens += stepTokens;
            if (cost !== null) rec.costUsd += cost;
          }
        }

        // Accumulate pool 5h / weekly cycle consumption
        const pCycle = poolCycles.get(st._resolvedPoolKey) || (st._resolvedFamily === 'Gemini' ? poolCycles.get('Gemini') : null);
        if (pCycle && ts > 0) {
          if (ts >= pCycle.start5h) {
            pCycle.cycle5hTokens += stepTokens;
            if (cost !== null) pCycle.cycle5hCostUsd += cost;
          }
          if (ts >= pCycle.startWk) {
            pCycle.cycleWeeklyTokens += stepTokens;
            if (cost !== null) pCycle.cycleWeeklyCostUsd += cost;
          }
        }

        if (selectedWin.startMs === 0 || ts >= selectedWin.startMs) {
          addStepToBucket(windowBuckets.selected, st, cost, saved, g.cascadeId);

          const mKey = st._resolvedGroupKey || st._resolvedShortName;
          let mRec = modelAgg.get(mKey);
          if (!mRec) {
            mRec = {
              label: st._resolvedLabel,
              shortName: st._resolvedShortName,
              family: st._resolvedFamily,
              calls: 0,
              totalTokens: 0,
              costUsd: 0,
            };
            modelAgg.set(mKey, mRec);
          }
          mRec.calls += 1;
          mRec.totalTokens += stepTokens;
          if (cost !== null) mRec.costUsd += cost;

          if (g.workspaceName || g.workspacePath) {
            const wsKey = (g.workspacePath || g.workspaceName).toLowerCase();
            let wRec = wsAgg.get(wsKey);
            if (!wRec) {
              wRec = {
                workspaceName: g.workspaceName || path.basename(g.workspacePath),
                workspacePath: g.workspacePath || '',
                calls: 0,
                totalTokens: 0,
                costUsd: 0,
              };
              wsAgg.set(wsKey, wRec);
            }
            wRec.calls += 1;
            wRec.totalTokens += stepTokens;
            if (cost !== null) wRec.costUsd += cost;
          }

          const srcKey = g.appSource || 'standalone';
          let sRec = sourceAgg.get(srcKey);
          if (!sRec) {
            sRec = { source: srcKey, calls: 0, totalTokens: 0, costUsd: 0 };
            sourceAgg.set(srcKey, sRec);
          }
          sRec.calls += 1;
          sRec.totalTokens += stepTokens;
          if (cost !== null) sRec.costUsd += cost;
        }
      }
    }

    const selectedTotalTokens = windowBuckets.selected.totalTokens;
    const models = [...modelAgg.values()]
      .sort((a, b) => b.totalTokens - a.totalTokens || b.calls - a.calls)
      .slice(0, 12)
      .map((m) => ({
        label: m.label,
        shortName: m.shortName,
        family: m.family,
        calls: m.calls,
        totalTokens: m.totalTokens,
        costUsd: +m.costUsd.toFixed(4),
        tokenSharePct: selectedTotalTokens > 0 ? +((m.totalTokens / selectedTotalTokens) * 100).toFixed(1) : 0,
      }));

    const workspaces = [...wsAgg.values()]
      .sort((a, b) => b.totalTokens - a.totalTokens || b.calls - a.calls)
      .slice(0, 12)
      .map((w) => ({
        workspaceName: w.workspaceName,
        workspacePath: w.workspacePath,
        calls: w.calls,
        totalTokens: w.totalTokens,
        costUsd: +w.costUsd.toFixed(4),
      }));

    const sources = [...sourceAgg.values()].map((s) => ({
      source: s.source,
      calls: s.calls,
      totalTokens: s.totalTokens,
      costUsd: +s.costUsd.toFixed(4),
    }));

    const daily14 = [...daily14Map.values()].map((d) => ({
      date: d.date,
      calls: d.calls,
      totalTokens: d.totalTokens,
      costUsd: +d.costUsd.toFixed(4),
    }));

    const history = allGroups
      .filter((g) => g.calls > 0)
      .slice(0, 80)
      .map((g) => ({
        cascadeId: g.cascadeId,
        stepCount: g.calls,
        totalTokens: g.totalTokens,
        costUsd: +g.costUsd.toFixed(4),
        lastModifiedMs: g.lastModifiedMs,
      }));

    // Choose target session: explicit sessionId -> first running conv -> most recent active group
    const cleanTarget = String(sessionId || '').trim().toLowerCase();
    let selectedGroup = null;
    if (cleanTarget) {
      selectedGroup = groupsMap.get(cleanTarget) || groupsMap.get(this._resolveRootId(cleanTarget)) || null;
    } else {
      for (const rc of Array.isArray(runningConvs) ? runningConvs : []) {
        const rid = String(rc?.id || '').trim().toLowerCase();
        const hit = groupsMap.get(rid) || groupsMap.get(this._resolveRootId(rid));
        if (hit && hit.calls > 0) {
          selectedGroup = hit;
          break;
        }
      }
      if (!selectedGroup) {
        selectedGroup = allGroups.find((g) => !g.archived && g.calls > 0) || allGroups.find((g) => g.calls > 0) || null;
      }
    }

    const session = this._buildSessionReport(selectedGroup, 20);
    const quotas = quotasRaw
      ? {
          ...quotasRaw,
          pools: quotasRaw.pools.map((p) => {
            const cyc = poolCycles.get(p.poolKey);
            return cyc
              ? {
                  ...p,
                  cycle5hTokens: cyc.cycle5hTokens,
                  cycle5hCostUsd: +cyc.cycle5hCostUsd.toFixed(4),
                  cycleWeeklyTokens: cyc.cycleWeeklyTokens,
                  cycleWeeklyCostUsd: +cyc.cycleWeeklyCostUsd.toFixed(4),
                }
              : p;
          }),
        }
      : null;

    const windows = {
      today: finalizeBucket(windowBuckets.today),
      '7d': finalizeBucket(windowBuckets['7d']),
      '30d': finalizeBucket(windowBuckets['30d']),
      all: finalizeBucket(windowBuckets.all),
      selected: finalizeBucket(windowBuckets.selected),
    };

    return {
      range: selectedWin.key,
      hasData: windows.all.calls > 0 || Boolean(session) || Boolean(quotas?.pools?.length),
      quotas,
      session,
      windows,
      daily14,
      history,
      models,
      workspaces,
      sources,
    };
  }
}
