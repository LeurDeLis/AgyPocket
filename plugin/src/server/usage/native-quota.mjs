/**
 * @fileoverview Standalone native quota discovery & Language Server Connect RPC client.
 *
 * Discovers the local Antigravity Language Server / Hub strictly on loopback via:
 * 1. Runtime hook-supplied endpoint (or ANTIGRAVITY_LS_ADDRESS / ANTIGRAVITY_CSRF_TOKEN env);
 * 2. Local daemon discovery files `~/.gemini/<product>/daemon/hub_*.json` (zero external commands).
 *
 * Queries `RetrieveUserQuotaSummary` & `GetUserStatus` over strict loopback HTTP/HTTPS
 * and normalizes official 5h/weekly quota pools (Ultra shared Gemini, Pro split Argon/Carbon,
 * Claude & GPT, and Proto3 zero-value omission when remainingFraction === 0).
 *
 * Derived/adapted from antigravity-usage-monitor (GNU GPL v3):
 * https://github.com/yuhuan2498281558/antigravity-usage-monitor
 */

import fs from 'node:fs';
import https from 'node:https';
import os from 'node:os';
import path from 'node:path';
import {
  PLACEHOLDER_MAP,
  inferModelFamily,
  isArgonModelIdentifier,
  isCarbonModelIdentifier,
  resolveModelIdentity,
} from './pricing-data.mjs';

const QUOTA_CACHE_TTL_MS = 10_000;
const QUOTA_RETRY_COOLDOWN_MS = 5_000;
const MAX_RPC_RESPONSE_BYTES = 16 * 1024 * 1024;
const THIRD_PARTY_POOL_RE = /\b(?:claude|anthropic|sonnet|opus|haiku|fable|gpt|openai|chatgpt|third[-_\s]?party|3p)\b/i;

function parseIsoMs(value) {
  if (typeof value !== 'string' || !value) return 0;
  const ms = Date.parse(value);
  return Number.isFinite(ms) ? ms : 0;
}

function defaultIsPidAlive(pid) {
  if (!Number.isInteger(pid) || pid <= 0) return true;
  if (pid === process.pid) return true;
  try {
    process.kill(pid, 0);
    return true;
  } catch (err) {
    return err?.code === 'EPERM';
  }
}

export function isStrictLoopbackUrl(rawUrl) {
  try {
    const parsed = new URL(String(rawUrl || ''));
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') return false;
    const host = parsed.hostname.toLowerCase();
    return host === '127.0.0.1' || host === 'localhost' || host === '::1' || host === '[::1]';
  } catch {
    return false;
  }
}

function postLoopbackHttpsJson(urlStr, csrfToken, bodyText, timeoutMs) {
  const parsed = new URL(urlStr);
  if (!isStrictLoopbackUrl(urlStr) || parsed.protocol !== 'https:') {
    return Promise.reject(new Error('Refusing non-loopback HTTPS request'));
  }
  const bodyBuf = Buffer.from(bodyText, 'utf8');
  return new Promise((resolve, reject) => {
    let settled = false;
    const finish = (err, val) => {
      if (settled) return;
      settled = true;
      clearTimeout(wallTimer);
      if (err) reject(err);
      else resolve(val);
    };
    const req = https.request(
      {
        hostname: parsed.hostname.replace(/^\[|\]$/g, ''),
        port: Number(parsed.port || 443),
        path: `${parsed.pathname}${parsed.search}`,
        method: 'POST',
        rejectUnauthorized: false,
        headers: {
          'Content-Type': 'application/json',
          'Connect-Protocol-Version': '1',
          ...(csrfToken ? { 'x-codeium-csrf-token': csrfToken, 'x-antigravity-csrf-token': csrfToken } : {}),
          'Content-Length': bodyBuf.length,
        },
      },
      (res) => {
        const chunks = [];
        let totalBytes = 0;
        res.on('data', (chunk) => {
          totalBytes += chunk.length;
          if (totalBytes > MAX_RPC_RESPONSE_BYTES) {
            req.destroy();
            finish(new Error('Loopback RPC response exceeded size limit'));
            return;
          }
          chunks.push(chunk);
        });
        res.on('end', () => {
          const status = Number(res.statusCode || 0);
          const text = Buffer.concat(chunks).toString('utf8');
          finish(null, {
            ok: status >= 200 && status < 300,
            status,
            text: async () => text,
            json: async () => JSON.parse(text || '{}'),
          });
        });
        res.on('error', (err) => finish(err));
      },
    );
    const wallTimer = setTimeout(() => {
      req.destroy();
      finish(new Error(`Loopback HTTPS RPC timeout (${timeoutMs}ms)`));
    }, timeoutMs);
    wallTimer?.unref?.();
    req.on('error', (err) => finish(err));
    req.write(bodyBuf);
    req.end();
  });
}

async function postLoopbackJson(urlStr, csrfToken, bodyObj, timeoutMs = 4500) {
  if (!isStrictLoopbackUrl(urlStr)) {
    throw new Error('Refusing non-loopback Language Server RPC URL');
  }
  const bodyText = JSON.stringify(bodyObj || {});
  if (urlStr.startsWith('https://')) {
    return postLoopbackHttpsJson(urlStr, csrfToken, bodyText, timeoutMs);
  }
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  timer?.unref?.();
  try {
    return await fetch(urlStr, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Connect-Protocol-Version': '1',
        ...(csrfToken ? { 'x-codeium-csrf-token': csrfToken, 'x-antigravity-csrf-token': csrfToken } : {}),
      },
      body: bodyText,
      signal: controller.signal,
    });
  } finally {
    clearTimeout(timer);
  }
}

export function readHubDaemonCandidates(daemonDirs, { isPidAlive = defaultIsPidAlive } = {}) {
  const candidates = [];
  const seen = new Set();
  for (const dir of Array.isArray(daemonDirs) ? daemonDirs : []) {
    if (!dir || !fs.existsSync(dir)) continue;
    let entries = [];
    try {
      entries = fs.readdirSync(dir);
    } catch {
      continue;
    }
    for (const name of entries) {
      if (!/^hub_.*\.json$/i.test(name)) continue;
      const fullPath = path.join(dir, name);
      try {
        const st = fs.statSync(fullPath);
        const parsed = JSON.parse(fs.readFileSync(fullPath, 'utf8'));
        const csrfToken = String(parsed?.csrfToken || parsed?.csrf_token || '').trim();
        if (!csrfToken) continue;
        const pid = Number(parsed?.pid) || 0;
        if (pid > 0 && !isPidAlive(pid)) continue;
        const httpPort = Number(parsed?.httpPort || parsed?.port) || 0;
        const httpsPort = Number(parsed?.httpsPort) || 0;
        const targets = [];
        if (Number.isInteger(httpPort) && httpPort > 0 && httpPort <= 65535) {
          targets.push({ port: httpPort, protos: ['http', 'https'] });
        }
        if (Number.isInteger(httpsPort) && httpsPort > 0 && httpsPort <= 65535 && httpsPort !== httpPort) {
          targets.push({ port: httpsPort, protos: ['https', 'http'] });
        }
        if (targets.length === 0) continue;
        const key = `${pid}:${httpPort}:${httpsPort}:${csrfToken}`;
        if (seen.has(key)) continue;
        seen.add(key);
        candidates.push({
          pid,
          mtimeMs: Number(st.mtimeMs || 0),
          csrfToken,
          targets,
        });
      } catch {
        // ignore transient or malformed daemon json
      }
    }
  }
  candidates.sort((a, b) => b.mtimeMs - a.mtimeMs || b.pid - a.pid);
  return candidates;
}

function normalizeQuotaFraction(rawObj, nowMs = Date.now()) {
  if (!rawObj || typeof rawObj !== 'object') return null;
  let remFrac = null;
  if (rawObj.disabled === true) {
    remFrac = 0;
  } else if (
    rawObj.remainingFraction !== undefined &&
    rawObj.remainingFraction !== null &&
    Number.isFinite(Number(rawObj.remainingFraction))
  ) {
    remFrac = Math.max(0, Math.min(1, Number(rawObj.remainingFraction)));
  } else if (typeof rawObj.resetTime === 'string' && rawObj.resetTime.trim().length > 0) {
    // Proto3 omits default 0.0 float; treat valid future resetTime as 0% remaining
    const resetMs = parseIsoMs(rawObj.resetTime);
    if (resetMs > nowMs) remFrac = 0;
  }
  if (remFrac === null) return null;
  return {
    remainingFraction: remFrac,
    remainingPct: +(remFrac * 100).toFixed(1),
    resetTime: rawObj.resetTime || null,
  };
}

function classifyBucketWindow(bucket, nowMs = Date.now()) {
  const w = String(bucket?.window || '').trim().toLowerCase();
  const text = `${bucket?.bucketId || ''} ${bucket?.displayName || ''}`.toLowerCase();
  if (w === '5h' || /(?:^|[-_\s])5h(?:$|[-_\s])|five[-_\s]?hour/.test(`${w} ${text}`)) {
    return '5h';
  }
  if (w === 'weekly' || w === '7d' || /week/.test(`${w} ${text}`)) {
    return 'weekly';
  }
  const resetMs = parseIsoMs(bucket?.resetTime);
  if (resetMs > 0 && resetMs <= nowMs + 6 * 3600 * 1000) return '5h';
  return 'weekly';
}

function classifyPoolIdentity({ groupName = '', groupDesc = '', bucketId = '', bucketName = '' }) {
  const primary = `${bucketId} ${bucketName} ${groupName}`;
  const gDesc = String(groupDesc || '');
  const gName = String(groupName || '');
  if (/carbon/i.test(primary) || (/\bcarbon\b/i.test(gDesc) && !/\bflash\b/i.test(gDesc) && !/^gemini models$/i.test(gName.trim()))) {
    return { poolKey: 'Carbon', poolName: 'Gemini Carbon 模型池' };
  }
  if (/argon/i.test(primary) || (/\bargon\b/i.test(gDesc) && !/\bflash\b/i.test(gDesc) && !/^gemini models$/i.test(gName.trim()))) {
    return { poolKey: 'Argon', poolName: 'Gemini Argon 模型池' };
  }
  if (THIRD_PARTY_POOL_RE.test(primary) || (!/gemini/i.test(primary) && THIRD_PARTY_POOL_RE.test(gDesc))) {
    return { poolKey: 'Claude & GPT', poolName: 'Claude & GPT 模型池' };
  }
  if (/gemini/i.test(`${primary} ${gDesc}`)) {
    return { poolKey: 'Gemini', poolName: 'Gemini 模型池' };
  }
  const clean = (gName || bucketId || 'Other').trim();
  return { poolKey: clean, poolName: `${clean} 模型池` };
}

function quotaFractionsMatch(a, b) {
  if (!a || !b) return false;
  if (Math.abs(a.remainingFraction - b.remainingFraction) > 0.015) return false;
  if (a.resetTime && b.resetTime) {
    if (Math.abs(parseIsoMs(a.resetTime) - parseIsoMs(b.resetTime)) > 120_000) return false;
  }
  return true;
}

/**
 * Normalize official `RetrieveUserQuotaSummary` and `GetUserStatus.clientModelConfigs`
 * into AgyPocket quota pool entries + dynamic placeholder-to-model catalog.
 */
export function buildOfficialQuotaPools(officialQuota, clientConfigs = [], nowMs = Date.now()) {
  const dynamicModelMap = new Map();
  const poolBuilders = new Map();

  function ensurePool({ poolKey, poolName }) {
    if (!poolBuilders.has(poolKey)) {
      poolBuilders.set(poolKey, {
        poolKey,
        poolName,
        seenInOfficialSummary: false,
        bucket5h: null,
        bucketWeekly: null,
        fallback5h: null,
      });
    }
    return poolBuilders.get(poolKey);
  }

  const rawGroups = Array.isArray(officialQuota?.groups) ? [...officialQuota.groups] : [];
  if (Array.isArray(officialQuota?.buckets) && officialQuota.buckets.length > 0 && rawGroups.length === 0) {
    rawGroups.push({ displayName: '', description: '', buckets: officialQuota.buckets });
  }

  for (const grp of rawGroups) {
    const grpBuckets = Array.isArray(grp?.buckets) ? grp.buckets : [];
    for (const b of grpBuckets) {
      const ident = classifyPoolIdentity({
        groupName: grp?.displayName,
        groupDesc: grp?.description,
        bucketId: b?.bucketId,
        bucketName: b?.displayName,
      });
      const builder = ensurePool(ident);
      builder.seenInOfficialSummary = true;
      const norm = normalizeQuotaFraction(b, nowMs);
      if (!norm) continue;
      const win = classifyBucketWindow(b, nowMs);
      if (win === '5h') {
        if (!builder.bucket5h) {
          builder.bucket5h = norm;
        } else if (!builder.bucketWeekly) {
          const prevReset = parseIsoMs(builder.bucket5h.resetTime);
          const nextReset = parseIsoMs(norm.resetTime);
          if (prevReset > 0 && nextReset > 0 && nextReset < prevReset) {
            builder.bucketWeekly = builder.bucket5h;
            builder.bucket5h = norm;
          } else {
            builder.bucketWeekly = norm;
          }
        }
      } else if (!builder.bucketWeekly) {
        builder.bucketWeekly = norm;
      }
    }
  }

  let sampleCarbonCfgQuota = null;
  let sampleArgonCfgQuota = null;
  let sampleStdGeminiCfgQuota = null;

  for (const cfg of Array.isArray(clientConfigs) ? clientConfigs : []) {
    const rawKey = cfg?.modelOrAlias?.model || '';
    const isDisabled = cfg?.disabled === true || cfg?.isDisabled === true;
    const cfgQuota = isDisabled ? null : normalizeQuotaFraction(cfg?.quotaInfo, nowMs);
    const effectiveModelId = String(cfg?.modelId || '').trim();
    const effectiveLabel = String(cfg?.label || effectiveModelId || rawKey || '').trim();

    if (rawKey) {
      dynamicModelMap.set(rawKey, {
        modelId: effectiveModelId,
        label: effectiveLabel,
        hasOfficialQuota: Boolean(cfgQuota),
      });
    }

    // Ignore explicit BYOK/external models ("Model · Provider")
    if (effectiveLabel.includes(' · ') || /^(?:agy-ext-|custom-)/i.test(effectiveModelId)) continue;
    const info = resolveModelIdentity({
      rawModelKey: rawKey,
      responseModel: effectiveModelId,
      modelDisplayName: effectiveLabel,
      apiProvider: cfg?.apiProvider || '',
      dynamicModelMap,
    });
    if (!cfgQuota || info.family !== 'Gemini') continue;
    if (isCarbonModelIdentifier(rawKey, effectiveModelId, effectiveLabel, info.modelId)) {
      if (!sampleCarbonCfgQuota) sampleCarbonCfgQuota = cfgQuota;
    } else if (isArgonModelIdentifier(rawKey, effectiveModelId, effectiveLabel, info.modelId)) {
      if (!sampleArgonCfgQuota) sampleArgonCfgQuota = cfgQuota;
    } else if (!sampleStdGeminiCfgQuota) {
      sampleStdGeminiCfgQuota = cfgQuota;
    }
  }

  // Infer separate Pro Argon / Carbon weekly pools when GetUserStatus reports distinct fractions
  if (!poolBuilders.has('Argon') && sampleArgonCfgQuota) {
    const geminiBuilder = poolBuilders.get('Gemini');
    const hasBaseline = Boolean(sampleStdGeminiCfgQuota || geminiBuilder?.bucket5h || geminiBuilder?.bucketWeekly);
    const matchesGemini =
      quotaFractionsMatch(sampleArgonCfgQuota, sampleStdGeminiCfgQuota) ||
      quotaFractionsMatch(sampleArgonCfgQuota, geminiBuilder?.bucket5h) ||
      quotaFractionsMatch(sampleArgonCfgQuota, geminiBuilder?.bucketWeekly);
    if (hasBaseline && !matchesGemini) {
      ensurePool({ poolKey: 'Argon', poolName: 'Gemini Argon 模型池' }).bucketWeekly = sampleArgonCfgQuota;
    }
  }

  if (!poolBuilders.has('Carbon') && sampleCarbonCfgQuota) {
    const geminiBuilder = poolBuilders.get('Gemini');
    const argonBuilder = poolBuilders.get('Argon');
    const hasBaseline = Boolean(
      sampleStdGeminiCfgQuota || sampleArgonCfgQuota || geminiBuilder?.bucket5h || geminiBuilder?.bucketWeekly || argonBuilder?.bucketWeekly,
    );
    const matchesShared =
      quotaFractionsMatch(sampleCarbonCfgQuota, sampleStdGeminiCfgQuota) ||
      quotaFractionsMatch(sampleCarbonCfgQuota, sampleArgonCfgQuota) ||
      quotaFractionsMatch(sampleCarbonCfgQuota, geminiBuilder?.bucket5h) ||
      quotaFractionsMatch(sampleCarbonCfgQuota, geminiBuilder?.bucketWeekly) ||
      quotaFractionsMatch(sampleCarbonCfgQuota, argonBuilder?.bucketWeekly);
    if (hasBaseline && !matchesShared) {
      ensurePool({ poolKey: 'Carbon', poolName: 'Gemini Carbon 模型池' }).bucketWeekly = sampleCarbonCfgQuota;
    }
  }

  // Fallback fill from GetUserStatus.clientModelConfigs when RetrieveUserQuotaSummary returned partial/empty groups
  const hasDedicatedArgon = poolBuilders.has('Argon');
  const hasDedicatedCarbon = poolBuilders.has('Carbon');
  for (const cfg of Array.isArray(clientConfigs) ? clientConfigs : []) {
    const rawKey = cfg?.modelOrAlias?.model || '';
    const isDisabled = cfg?.disabled === true || cfg?.isDisabled === true;
    const cfgQuota = isDisabled ? null : normalizeQuotaFraction(cfg?.quotaInfo, nowMs);
    if (!cfgQuota) continue;
    const effectiveLabel = String(cfg?.label || '').trim();
    if (effectiveLabel.includes(' · ') || /^(?:agy-ext-|custom-)/i.test(String(cfg?.modelId || ''))) continue;

    const family = inferModelFamily(rawKey, cfg?.modelId || '', cfg?.apiProvider || '', effectiveLabel);
    const isCarbon = isCarbonModelIdentifier(rawKey, cfg?.modelId, effectiveLabel);
    const isArgon = isArgonModelIdentifier(rawKey, cfg?.modelId, effectiveLabel);
    const ident = isCarbon && hasDedicatedCarbon
      ? { poolKey: 'Carbon', poolName: 'Gemini Carbon 模型池' }
      : isArgon && hasDedicatedArgon
        ? { poolKey: 'Argon', poolName: 'Gemini Argon 模型池' }
        : family === 'Gemini'
          ? { poolKey: 'Gemini', poolName: 'Gemini 模型池' }
          : { poolKey: 'Claude & GPT', poolName: 'Claude & GPT 模型池' };

    const builder = ensurePool(ident);
    if (!builder.bucket5h && !builder.bucketWeekly && !builder.fallback5h) {
      const resetMs = parseIsoMs(cfgQuota.resetTime);
      const isWeekly = ident.poolKey === 'Argon' || ident.poolKey === 'Carbon' || resetMs > nowMs + 6 * 3600 * 1000;
      if (isWeekly) builder.bucketWeekly = cfgQuota;
      else builder.fallback5h = cfgQuota;
    }
  }

  const pools = [];
  for (const builder of poolBuilders.values()) {
    const b5h = builder.bucket5h || builder.fallback5h || null;
    const bWk = builder.bucketWeekly || null;
    if (!b5h && !bWk && !builder.seenInOfficialSummary) continue;
    pools.push({
      poolKey: builder.poolKey,
      poolName: builder.poolName,
      family: builder.poolKey,
      remaining5hPct: b5h ? Math.max(0, Math.min(100, Math.round(b5h.remainingPct))) : null,
      remainingWeeklyPct: bWk ? Math.max(0, Math.min(100, Math.round(bWk.remainingPct))) : null,
      reset5hMs: b5h?.resetTime ? parseIsoMs(b5h.resetTime) || null : null,
      resetWeeklyMs: bWk?.resetTime ? parseIsoMs(bWk.resetTime) || null : null,
      cycle5hTokens: 0,
      cycle5hCostUsd: 0,
      cycleWeeklyTokens: 0,
      cycleWeeklyCostUsd: 0,
    });
  }

  return {
    pools,
    dynamicModelMap,
  };
}

export function extractPlanTierInfo(userStatus) {
  const root = userStatus?.userStatus || userStatus || null;
  if (!root || typeof root !== 'object') return null;
  const tierObj = root.paidTier || root.currentTier || root.userTier || null;
  const planInfo = root.planStatus?.planInfo || null;
  const tierId = String(tierObj?.id || '').trim();
  const rawName = String(tierObj?.name || '').trim();
  const rawDesc = String(tierObj?.description || '').trim();
  const planName = String(planInfo?.planName || '').trim();
  const teamsTier = String(planInfo?.teamsTier || '').trim();
  const tierIdLower = tierId.toLowerCase();
  const combined = `${tierId} ${rawName} ${rawDesc}`.trim();

  const tierMultiplier = /(?:^|[-_\s])5x(?:$|[-_\s])|ultra[-_]?lite/i.test(combined)
    ? '5x'
    : /(?:^|[-_\s])20x(?:$|[-_\s])/i.test(combined) ||
        tierIdLower === 'g1-ultra-tier' ||
        (/^g1-ultra(?:-[a-z0-9]+)?-tier$/i.test(tierIdLower) && !/lite|5x/i.test(tierIdLower))
      ? '20x'
      : '';

  const tierName =
    rawName ||
    (/ultra/i.test(tierIdLower)
      ? 'Google AI Ultra'
      : /pro/i.test(tierIdLower)
        ? 'Google AI Pro'
        : /free|standard/i.test(tierIdLower)
          ? 'Google AI Free'
          : planName || '');

  if (!tierName && !tierId) return null;

  const nameLower = `${tierName} ${tierId} ${teamsTier}`.toLowerCase();
  const tierKey = /ultra/.test(nameLower)
    ? 'ultra'
    : /enterprise|team|business|workspace/.test(nameLower)
      ? 'team'
      : /\bpro\b/.test(nameLower)
        ? 'pro'
        : /free|standard/.test(nameLower)
          ? 'free'
          : 'standard';

  const finalName = tierName || 'Google AI';
  const displayLabel =
    tierMultiplier && !finalName.toLowerCase().includes(tierMultiplier.toLowerCase())
      ? `${finalName} · ${tierMultiplier}`
      : finalName;

  return {
    tierId,
    tierName: finalName,
    tierMultiplier,
    tierKey,
    displayLabel,
  };
}

export class NativeQuotaClient {
  /**
   * @param {{
   *   daemonDirs?: string[],
   *   env?: NodeJS.ProcessEnv,
   *   getRuntimeEndpoint?: () => ({ addr: string, csrfToken: string } | null),
   *   isPidAlive?: (pid: number) => boolean,
   * }} [opts]
   */
  constructor(opts = {}) {
    this.env = opts.env || process.env;
    this.getRuntimeEndpoint = typeof opts.getRuntimeEndpoint === 'function' ? opts.getRuntimeEndpoint : () => null;
    this.isPidAlive = typeof opts.isPidAlive === 'function' ? opts.isPidAlive : defaultIsPidAlive;
    this.explicitDaemonDirs = Array.isArray(opts.daemonDirs) ? opts.daemonDirs : null;

    /** @type {{ baseUrl: string, csrfToken: string, verifiedAtMs: number } | null} */
    this.discoveredEndpoint = null;
    this.lastAttemptMs = 0;
    /** @type {{ updatedAtMs: number, ageMs: number, isStale: boolean, pools: Array<object> } | null} */
    this.cachedQuotas = null;
    /** @type {{ tierId: string, tierName: string, tierMultiplier: string, tierKey: string, displayLabel: string } | null} */
    this.cachedPlanTier = null;
    this.planTierFetchedAtMs = 0;
    /** @type {Promise<object | null> | null} */
    this.planTierInflight = null;
    /** @type {Map<string, object>} */
    this.dynamicModelMap = new Map();
    /** @type {Promise<object | null> | null} */
    this.inflight = null;
  }

  resolveDaemonDirs() {
    if (this.explicitDaemonDirs) return this.explicitDaemonDirs;
    const home = os.homedir();
    return [
      path.join(home, '.gemini', 'antigravity', 'daemon'),
      path.join(home, '.gemini', 'antigravity-ide', 'daemon'),
      path.join(home, '.gemini', 'antigravity-cli', 'daemon'),
      path.join(home, '.gemini', 'antigravity-idea', 'daemon'),
    ];
  }

  _buildCandidateList() {
    const list = [];
    const seen = new Set();
    const pushTarget = (baseUrl, csrfToken) => {
      if (!baseUrl || !csrfToken || !isStrictLoopbackUrl(baseUrl)) return;
      const key = `${baseUrl}|${csrfToken}`;
      if (seen.has(key)) return;
      seen.add(key);
      list.push({ baseUrl, csrfToken });
    };

    if (this.discoveredEndpoint) {
      pushTarget(this.discoveredEndpoint.baseUrl, this.discoveredEndpoint.csrfToken);
    }

    const runtime = this.getRuntimeEndpoint();
    const envAddr = String(runtime?.addr || this.env.ANTIGRAVITY_LS_ADDRESS || '').trim();
    const envCsrf = String(runtime?.csrfToken || this.env.ANTIGRAVITY_CSRF_TOKEN || '').trim();
    if (envAddr && envCsrf) {
      const clean = envAddr.replace(/^https?:\/\//i, '').replace(/\/+$/, '');
      const hasHttps = /^https:\/\//i.test(envAddr);
      for (const proto of hasHttps ? ['https', 'http'] : ['http', 'https']) {
        pushTarget(`${proto}://${clean}`, envCsrf);
      }
    }

    const daemonCandidates = readHubDaemonCandidates(this.resolveDaemonDirs(), { isPidAlive: this.isPidAlive });
    for (const c of daemonCandidates) {
      for (const t of c.targets) {
        for (const proto of t.protos) {
          pushTarget(`${proto}://127.0.0.1:${t.port}`, c.csrfToken);
        }
      }
    }

    return list;
  }

  async _callLsRpc(endpoint, method, body = {}, timeoutMs = 4500) {
    const urlStr = `${endpoint.baseUrl}/exa.language_server_pb.LanguageServerService/${method}`;
    const resp = await postLoopbackJson(urlStr, endpoint.csrfToken, body, timeoutMs);
    if (!resp.ok) {
      const err = new Error(`LS RPC ${method} failed with HTTP ${resp.status}`);
      err.status = resp.status;
      throw err;
    }
    return resp.json();
  }

  async _discoverAndFetch(force = false) {
    const candidates = this._buildCandidateList();
    if (candidates.length === 0) return null;

    let lastErr = null;
    for (const ep of candidates) {
      try {
        const [quotaRes, statusRes] = await Promise.allSettled([
          this._callLsRpc(ep, 'RetrieveUserQuotaSummary', { forceRefresh: true }, 6000),
          this._callLsRpc(ep, 'GetUserStatus', {}, 3500),
        ]);
        const rawQuota = quotaRes.status === 'fulfilled' ? quotaRes.value : null;
        const officialQuota = rawQuota?.response !== undefined ? rawQuota.response : rawQuota;
        const userStatus = statusRes.status === 'fulfilled' ? statusRes.value : null;
        if (!officialQuota && !userStatus) {
          lastErr = quotaRes.reason || statusRes.reason;
          continue;
        }
        const extractedTier = extractPlanTierInfo(userStatus);
        if (extractedTier) {
          this.cachedPlanTier = extractedTier;
          this.planTierFetchedAtMs = Date.now();
        }
        this.discoveredEndpoint = {
          baseUrl: ep.baseUrl,
          csrfToken: ep.csrfToken,
          verifiedAtMs: Date.now(),
        };
        const clientConfigs =
          userStatus?.userStatus?.cascadeModelConfigData?.clientModelConfigs ||
          userStatus?.cascadeModelConfigData?.clientModelConfigs ||
          [];
        const nowMs = Date.now();
        const { pools, dynamicModelMap } = buildOfficialQuotaPools(officialQuota, clientConfigs, nowMs);
        if (dynamicModelMap.size > 0) {
          for (const [k, v] of dynamicModelMap.entries()) {
            this.dynamicModelMap.set(k, v);
          }
        }
        if (pools.length === 0) continue;
        const result = {
          updatedAtMs: nowMs,
          ageMs: 0,
          isStale: false,
          pools,
          planTier: this.cachedPlanTier,
        };
        this.cachedQuotas = result;
        return result;
      } catch (err) {
        lastErr = err;
        if (this.discoveredEndpoint && this.discoveredEndpoint.baseUrl === ep.baseUrl) {
          this.discoveredEndpoint = null;
        }
      }
    }

    if (lastErr && this.cachedQuotas) {
      const ageMs = Math.max(0, Date.now() - this.cachedQuotas.updatedAtMs);
      return {
        ...this.cachedQuotas,
        ageMs,
        isStale: ageMs > 6 * 3600 * 1000,
      };
    }
    return this.cachedQuotas;
  }

  getCachedPlanTier() {
    return this.cachedPlanTier;
  }

  async fetchPlanTier({ force = false } = {}) {
    const now = Date.now();
    const PLAN_TIER_TTL_MS = 5 * 60 * 1000;
    if (!force && this.cachedPlanTier && now - this.planTierFetchedAtMs < PLAN_TIER_TTL_MS) {
      return this.cachedPlanTier;
    }
    if (this.planTierInflight) return this.planTierInflight;
    const candidates = this._buildCandidateList();
    if (candidates.length === 0) return this.cachedPlanTier;

    this.planTierInflight = (async () => {
      for (const ep of candidates) {
        try {
          const userStatus = await this._callLsRpc(ep, 'GetUserStatus', {}, 3500);
          const tier = extractPlanTierInfo(userStatus);
          if (tier) {
            this.discoveredEndpoint = {
              baseUrl: ep.baseUrl,
              csrfToken: ep.csrfToken,
              verifiedAtMs: Date.now(),
            };
            this.cachedPlanTier = tier;
            this.planTierFetchedAtMs = Date.now();
            return tier;
          }
        } catch {
          // try next candidate
        }
      }
      return this.cachedPlanTier;
    })().finally(() => {
      this.planTierInflight = null;
    });
    return this.planTierInflight;
  }

  getCachedQuotas() {
    if (!this.cachedQuotas) return null;
    const ageMs = Math.max(0, Date.now() - this.cachedQuotas.updatedAtMs);
    return {
      ...this.cachedQuotas,
      ageMs,
      isStale: ageMs > 6 * 3600 * 1000,
    };
  }

  getDynamicModelMap() {
    return this.dynamicModelMap;
  }

  hasDiscoverableEndpoint() {
    return this._buildCandidateList().length > 0;
  }

  async fetchQuotas({ force = false } = {}) {
    const now = Date.now();
    if (!force && this.cachedQuotas && now - this.cachedQuotas.updatedAtMs < QUOTA_CACHE_TTL_MS) {
      return this.getCachedQuotas();
    }
    if (!force && !this.cachedQuotas && now - this.lastAttemptMs < QUOTA_RETRY_COOLDOWN_MS) {
      return null;
    }
    if (this.inflight) return this.inflight;

    this.lastAttemptMs = now;
    const task = this._discoverAndFetch(force).finally(() => {
      this.inflight = null;
    });
    this.inflight = task;
    return task;
  }
}

export { PLACEHOLDER_MAP };
