import assert from 'node:assert/strict';
import fs from 'node:fs';
import http from 'node:http';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { UsageBridgeService } from '../src/server/usage-bridge.mjs';
import { NativeUsageEngine } from '../src/server/usage/native-engine.mjs';
import { NativeQuotaClient, buildOfficialQuotaPools, extractPlanTierInfo } from '../src/server/usage/native-quota.mjs';
import { computeStepCost, resolveModelIdentity } from '../src/server/usage/pricing-data.mjs';
import { decodeLocalConversationDb, getNodeSqliteDatabaseSync } from '../src/server/usage/proto-sqlite.mjs';

// Minimal protobuf wire encoders strictly for crafting synthetic SQLite test fixtures
function encVarint(val) {
  let n = typeof val === 'bigint' ? val : BigInt(Math.trunc(Number(val) || 0));
  if (n < 0n) n = BigInt.asUintN(64, n);
  const bytes = [];
  do {
    let b = Number(n & 0x7fn);
    n >>= 7n;
    if (n > 0n) b |= 0x80;
    bytes.push(b);
  } while (n > 0n);
  return Buffer.from(bytes);
}
const encTag = (fn, wt) => encVarint((BigInt(fn) << 3n) | BigInt(wt & 7));
const encVarField = (fn, v) => Buffer.concat([encTag(fn, 0), encVarint(v)]);
const encBytesField = (fn, buf) => Buffer.concat([encTag(fn, 2), encVarint(buf.length), buf]);
const encStrField = (fn, s) => encBytesField(fn, Buffer.from(String(s), 'utf8'));
const encTimestamp = (ms) => {
  const sec = Math.floor(ms / 1000);
  const nanos = Math.floor((ms - sec * 1000) * 1_000_000);
  return Buffer.concat([encVarField(1, sec), ...(nanos > 0 ? [encVarField(2, nanos)] : [])]);
};
const encDuration = (secFloat) => {
  const sec = Math.floor(secFloat);
  const nanos = Math.round((secFloat - sec) * 1e9);
  return Buffer.concat([encVarField(1, sec), ...(nanos > 0 ? [encVarField(2, nanos)] : [])]);
};
const encMapEntry = (k, v) => Buffer.concat([encStrField(1, k), encStrField(2, v)]);

function buildModelUsageBlob({ modelEnumInt = 1535, input = 0, output = 0, cache = 0, think = 0, resp = 0, apiProvider = 24 }) {
  const parts = [encVarField(1, modelEnumInt)];
  if (input > 0) parts.push(encVarField(2, input));
  if (output > 0) parts.push(encVarField(3, output));
  if (cache > 0) parts.push(encVarField(5, cache));
  if (apiProvider > 0) parts.push(encVarField(6, apiProvider));
  if (think > 0) parts.push(encVarField(9, think));
  if (resp > 0) parts.push(encVarField(10, resp));
  return Buffer.concat(parts);
}

function buildStepMetaBlob({ createdAtMs, finishedAtMs, usageBlob, stepIndex, originCascadeId = '' }) {
  const parts = [
    encBytesField(1, encTimestamp(createdAtMs)),
    encBytesField(7, encTimestamp(finishedAtMs)),
    encBytesField(9, usageBlob),
    encBytesField(
      20,
      Buffer.concat([
        encVarField(2, stepIndex),
        ...(originCascadeId ? [encStrField(4, originCascadeId)] : []),
      ]),
    ),
  ];
  return Buffer.concat(parts);
}

function buildGenMetaBlob({ stepIndex, extraStepIndices = [], cascadeId, responseModel = 'gemini-4-neon-xhigh', displayName = 'Gemini Neon (XHigh)', ttftSec = 1.25, estCtx = 65000, maxCtx = 200000, usageBlob = null }) {
  const cwMeta = Buffer.concat([encVarField(1, estCtx), encVarField(4, maxCtx)]);
  const chatStart = encBytesField(10, cwMeta);
  const chatModel = Buffer.concat([
    ...(usageBlob ? [encBytesField(4, usageBlob)] : []),
    encBytesField(9, chatStart),
    encBytesField(11, encDuration(ttftSec)),
    encStrField(19, responseModel),
    encBytesField(20, encMapEntry('cascade_id', cascadeId)),
    encStrField(21, displayName),
  ]);
  return Buffer.concat([
    encBytesField(1, chatModel),
    encVarField(2, stepIndex),
    ...extraStepIndices.map((idx) => encVarField(2, idx)),
  ]);
}

function createSyntheticConversationDb(dbPath, { cascadeId, parentConversationId = '', steps = [], gens = [] }) {
  const DatabaseSync = getNodeSqliteDatabaseSync();
  assert.ok(DatabaseSync, 'Node built-in node:sqlite must be available');
  fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  const db = new DatabaseSync(dbPath);
  try {
    db.exec(`
      CREATE TABLE trajectory_meta (trajectory_id TEXT, cascade_id TEXT, trajectory_type INTEGER, source INTEGER);
      CREATE TABLE trajectory_metadata_blob (id TEXT PRIMARY KEY, data BLOB);
      CREATE TABLE gen_metadata (idx INTEGER PRIMARY KEY, data BLOB);
      CREATE TABLE steps (idx INTEGER PRIMARY KEY, step_type INTEGER, status INTEGER, metadata BLOB);
    `);
    db.prepare('INSERT INTO trajectory_meta VALUES (?, ?, 0, 1)').run(cascadeId, cascadeId);
    if (parentConversationId) {
      const metaBlob = Buffer.concat([encStrField(5, parentConversationId), encStrField(6, parentConversationId)]);
      db.prepare("INSERT INTO trajectory_metadata_blob VALUES ('main', ?)").run(metaBlob);
    }
    const insGen = db.prepare('INSERT INTO gen_metadata VALUES (?, ?)');
    for (let i = 0; i < gens.length; i += 1) {
      insGen.run(i, gens[i]);
    }
    const insStep = db.prepare('INSERT INTO steps VALUES (?, ?, ?, ?)');
    for (const s of steps) {
      insStep.run(s.idx, s.stepType ?? 15, s.status ?? 3, s.metaBlob);
    }
  } finally {
    db.close();
  }
}

test('pricing-data resolves placeholders, phased pricing boundaries, and unknown models safely', () => {
  const neon = resolveModelIdentity({ rawModelKey: 'MODEL_PLACEHOLDER_M535' });
  assert.equal(neon.shortName, 'neon-4-xhigh');
  assert.equal(neon.family, 'Gemini');
  const neonCost = computeStepCost({ inputTokens: 100_000, cacheReadTokens: 1_000_000, outputTokens: 10_000 }, neon);
  assert.equal(neonCost.unpriced, false);
  assert.ok(Math.abs(neonCost.costUsd - (0.3 + 0.15 + 0.15)) < 1e-6);
  assert.ok(Math.abs(neonCost.savedCostUsd - 2.85) < 1e-6);

  // Phased pricing check for Gemini Carbon before & after 2026-12-01T00:00:00Z
  const carbon = resolveModelIdentity({ rawModelKey: 'MODEL_PLACEHOLDER_M429' });
  const before = computeStepCost(
    { inputTokens: 1_000_000, cacheReadTokens: 0, outputTokens: 0 },
    carbon,
    Date.parse('2026-11-15T00:00:00Z'),
  );
  const after = computeStepCost(
    { inputTokens: 1_000_000, cacheReadTokens: 0, outputTokens: 0 },
    carbon,
    Date.parse('2026-12-15T00:00:00Z'),
  );
  assert.equal(before.costUsd, 2.0);
  assert.equal(after.costUsd, 4.0);

  // Unpriced model never fabricates costs
  const unknown = resolveModelIdentity({ rawModelKey: 'totally-unlisted-custom-model-v9' });
  const unkCost = computeStepCost({ inputTokens: 50_000, cacheReadTokens: 0, outputTokens: 5_000 }, unknown);
  assert.equal(unkCost.costUsd, null);
  assert.equal(unkCost.unpriced, true);
});

test('buildOfficialQuotaPools handles Ultra, Pro split Argon/Carbon, and Proto3 zero-value omission', () => {
  const nowMs = Date.parse('2026-12-27T12:00:00Z');
  const future5h = '2026-12-27T15:30:00Z';
  const futureWeekly = '2027-01-02T00:00:00Z';

  const officialQuota = {
    groups: [
      {
        displayName: 'Gemini Models',
        buckets: [
          { bucketId: 'gemini-5h', window: '5h', remainingFraction: 0.92, resetTime: future5h },
          { bucketId: 'gemini-weekly', window: 'weekly', remainingFraction: 0.73, resetTime: futureWeekly },
        ],
      },
      {
        displayName: 'Claude & GPT',
        buckets: [
          // Proto3 omits remainingFraction when exhausted (0.0) while keeping future resetTime
          { bucketId: '3p-5h', window: '5h', resetTime: future5h },
          { bucketId: '3p-weekly', window: 'weekly', remainingFraction: 0.5, resetTime: futureWeekly },
        ],
      },
    ],
  };

  const clientConfigs = [
    {
      modelOrAlias: { model: 'MODEL_PLACEHOLDER_M535' },
      modelId: 'gemini-4-neon-xhigh',
      label: 'Gemini 4 Neon (XHigh)',
      quotaInfo: { remainingFraction: 0.92, resetTime: future5h },
    },
    {
      modelOrAlias: { model: 'MODEL_PLACEHOLDER_M417' },
      modelId: 'gemini-4-argon-high',
      label: 'Gemini 4 Argon (High)',
      // Distinct fraction from standard Gemini -> inferred Pro Argon weekly pool
      quotaInfo: { remainingFraction: 0.45, resetTime: futureWeekly },
    },
  ];

  const { pools, dynamicModelMap } = buildOfficialQuotaPools(officialQuota, clientConfigs, nowMs);
  assert.equal(dynamicModelMap.get('MODEL_PLACEHOLDER_M535')?.modelId, 'gemini-4-neon-xhigh');

  const geminiPool = pools.find((p) => p.poolKey === 'Gemini');
  assert.equal(geminiPool?.remaining5hPct, 92);
  assert.equal(geminiPool?.remainingWeeklyPct, 73);

  const thirdPartyPool = pools.find((p) => p.poolKey === 'Claude & GPT');
  assert.equal(thirdPartyPool?.remaining5hPct, 0);
  assert.equal(thirdPartyPool?.remainingWeeklyPct, 50);

  const argonPool = pools.find((p) => p.poolKey === 'Argon');
  assert.equal(argonPool?.remainingWeeklyPct, 45);

  const ultra20x = extractPlanTierInfo({
    userStatus: { userTier: { id: 'g1-ultra-tier', name: 'Google AI Ultra', description: 'Google AI Ultra' } },
  });
  assert.equal(ultra20x?.tierKey, 'ultra');
  assert.equal(ultra20x?.tierMultiplier, '20x');
  assert.equal(ultra20x?.displayLabel, 'Google AI Ultra · 20x');

  const ultra5x = extractPlanTierInfo({
    userStatus: { userTier: { id: 'g1-ultra-lite-tier', name: 'Google AI Ultra', description: '5x' } },
  });
  assert.equal(ultra5x?.tierMultiplier, '5x');
  assert.equal(ultra5x?.displayLabel, 'Google AI Ultra · 5x');

  const proTier = extractPlanTierInfo({
    userStatus: { userTier: { id: 'g1-pro-tier', name: 'Google AI Pro' } },
  });
  assert.equal(proTier?.tierKey, 'pro');
  assert.equal(proTier?.displayLabel, 'Google AI Pro');
});

test('standalone native engine decodes local SQLite/Protobuf, calls loopback LS RPC, and persists archive cache', async () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'agypocket-native-usage-'));
  const dataDir = path.join(root, 'plugin_data');
  const productDir = path.join(root, 'antigravity');
  const convDir = path.join(productDir, 'conversations');
  const daemonDir = path.join(productDir, 'daemon');
  fs.mkdirSync(convDir, { recursive: true });
  fs.mkdirSync(daemonDir, { recursive: true });

  const mainCid = 'aaaaaaaa-1111-2222-3333-444444444444';
  const subCid = 'bbbbbbbb-1111-2222-3333-444444444444';
  const foreignCid = 'cccccccc-1111-2222-3333-444444444444';
  const nowMs = Date.now();
  const t1 = nowMs - 120_000;
  const t2 = nowMs - 60_000;

  // Create main conversation DB with 2 own steps + 1 cloned foreign step + 1 tool step sharing gen_metadata (must NOT be double-counted)
  createSyntheticConversationDb(path.join(convDir, `${mainCid}.db`), {
    cascadeId: mainCid,
    gens: [
      buildGenMetaBlob({
        stepIndex: 1,
        extraStepIndices: [3],
        cascadeId: mainCid,
        ttftSec: 1.2,
        estCtx: 50000,
        maxCtx: 200000,
        usageBlob: buildModelUsageBlob({ input: 10000, cache: 40000, output: 400 }),
      }),
      buildGenMetaBlob({ stepIndex: 2, cascadeId: mainCid, ttftSec: 1.8, estCtx: 80000, maxCtx: 200000 }),
    ],
    steps: [
      {
        idx: 0,
        metaBlob: buildStepMetaBlob({
          createdAtMs: t1 - 5000,
          finishedAtMs: t1 - 3000,
          usageBlob: buildModelUsageBlob({ input: 99999, output: 9999, cache: 0 }),
          stepIndex: 0,
          originCascadeId: foreignCid,
        }),
      },
      {
        idx: 1,
        metaBlob: buildStepMetaBlob({
          createdAtMs: t1,
          finishedAtMs: t1 + 4000,
          usageBlob: buildModelUsageBlob({ input: 10000, cache: 40000, output: 400, think: 150, resp: 250 }),
          stepIndex: 1,
        }),
      },
      {
        idx: 2,
        metaBlob: buildStepMetaBlob({
          createdAtMs: t2,
          finishedAtMs: t2 + 5000,
          usageBlob: buildModelUsageBlob({ input: 15000, cache: 65000, output: 500, think: 200, resp: 300 }),
          stepIndex: 2,
        }),
      },
      {
        idx: 3,
        stepType: 21, // RUN_COMMAND tool step without its own modelUsage
        metaBlob: Buffer.concat([
          encBytesField(1, encTimestamp(t1 + 4100)),
          encBytesField(20, encVarField(2, 3)),
        ]),
      },
    ],
  });

  // Create child subagent DB linked to mainCid
  createSyntheticConversationDb(path.join(convDir, `${subCid}.db`), {
    cascadeId: subCid,
    parentConversationId: mainCid,
    gens: [
      buildGenMetaBlob({
        stepIndex: 1,
        cascadeId: subCid,
        responseModel: 'claude-opus-5-5',
        displayName: 'Claude Opus 5.5',
        ttftSec: 0.9,
        estCtx: 12000,
        maxCtx: 200000,
      }),
    ],
    steps: [
      {
        idx: 1,
        metaBlob: buildStepMetaBlob({
          createdAtMs: t2 + 1000,
          finishedAtMs: t2 + 3000,
          usageBlob: buildModelUsageBlob({
            modelEnumInt: 1368,
            input: 5000,
            cache: 15000,
            output: 200,
            think: 50,
            resp: 150,
            apiProvider: 26,
          }),
          stepIndex: 1,
        }),
      },
    ],
  });

  // Create conversation_summaries.db with title & workspace URI
  const DatabaseSync = getNodeSqliteDatabaseSync();
  const sumDb = new DatabaseSync(path.join(productDir, 'conversation_summaries.db'));
  sumDb.exec(`
    CREATE TABLE conversation_summaries (
      conversation_id TEXT PRIMARY KEY,
      title TEXT,
      workspace_uris TEXT,
      parent_conversation_id TEXT,
      nesting_depth INTEGER,
      not_fully_idle INTEGER,
      archived INTEGER,
      status TEXT,
      last_modified_time TEXT
    );
  `);
  sumDb
    .prepare('INSERT INTO conversation_summaries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)')
    .run(
      mainCid,
      'Native Standalone Test Chat',
      JSON.stringify(['file:///F:/10_AI_App/agy-pocket-plugin']),
      '',
      0,
      1,
      0,
      'CASCADE_RUN_STATUS_RUNNING',
      new Date(nowMs).toISOString(),
    );
  sumDb.close();

  // Verify direct decoder excludes cloned foreign step
  const decodedMain = decodeLocalConversationDb(path.join(convDir, `${mainCid}.db`));
  assert.equal(decodedMain.steps.length, 2);
  assert.equal(decodedMain.steps[0].inputTokens, 10000);
  assert.equal(decodedMain.steps[1].totalTokPerSec, 100); // 500 tokens / 5.0s

  // Start mock loopback Language Server RPC server
  const csrfToken = 'test-csrf-native-token-9988';
  const server = http.createServer((req, res) => {
    if (req.headers['x-codeium-csrf-token'] !== csrfToken) {
      res.writeHead(401);
      res.end('{}');
      return;
    }
    if (req.url?.endsWith('/RetrieveUserQuotaSummary')) {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(
        JSON.stringify({
          response: {
            groups: [
              {
                displayName: 'Gemini Models',
                buckets: [
                  { bucketId: 'g-5h', window: '5h', remainingFraction: 0.96, resetTime: new Date(nowMs + 3 * 3600_000).toISOString() },
                  { bucketId: 'g-wk', window: 'weekly', remainingFraction: 0.82, resetTime: new Date(nowMs + 5 * 86400_000).toISOString() },
                ],
              },
              {
                displayName: 'Claude & GPT',
                buckets: [
                  { bucketId: 'c-5h', window: '5h', remainingFraction: 0.85, resetTime: new Date(nowMs + 4 * 3600_000).toISOString() },
                ],
              },
            ],
          },
        }),
      );
      return;
    }
    if (req.url?.endsWith('/GetUserStatus')) {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(
        JSON.stringify({
          userStatus: {
            cascadeModelConfigData: {
              clientModelConfigs: [
                { modelOrAlias: { model: 'MODEL_PLACEHOLDER_M535' }, modelId: 'gemini-4-neon-xhigh', label: 'Gemini Neon (XHigh)' },
              ],
            },
          },
        }),
      );
      return;
    }
    res.writeHead(404);
    res.end('{}');
  });

  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();

  try {
    fs.writeFileSync(
      path.join(daemonDir, 'hub_native_test.json'),
      JSON.stringify({ pid: process.pid, httpPort: port, csrfToken }),
      'utf8',
    );

    // Run UsageBridgeService in standalone native mode (NO external usage-monitor at all)
    const bridge = new UsageBridgeService({
      dataDir,
      env: {},
      usageMode: 'native',
      productDirs: [{ dir: productDir, appSource: 'standalone' }],
      daemonDirs: [daemonDir],
      getRunningConversations: () => [
        { id: mainCid, title: 'Native Standalone Test Chat', projectId: 'p1', projectName: 'agy-pocket-plugin' },
      ],
    });

    assert.equal(bridge.isInstalled(), true);

    const overview = await bridge.getOverview({ range: '7d', force: true });
    assert.equal(overview.ok, true);
    assert.equal(overview.installed, true);
    assert.equal(overview.source, 'native');
    assert.equal(overview.hasData, true);

    // Quotas from loopback LS RPC + computed cycle usage
    assert.equal(overview.quotas.pools.length, 2);
    const gPool = overview.quotas.pools.find((p) => p.poolKey === 'Gemini');
    assert.equal(gPool.remaining5hPct, 96);
    assert.equal(gPool.remainingWeeklyPct, 82);
    assert.equal(gPool.cycle5hTokens, 130900); // main 2 steps: (10k+40k+400)+(15k+65k+500)

    const cPool = overview.quotas.pools.find((p) => p.poolKey === 'Claude & GPT');
    assert.equal(cPool.remaining5hPct, 85);
    assert.equal(cPool.cycle5hTokens, 20200); // subagent step: 5k+15k+200

    // Main session aggregates subagent tokens/calls while computing context window from main steps only
    assert.equal(overview.session.cascadeId, mainCid);
    assert.equal(overview.session.title, 'Native Standalone Test Chat');
    assert.equal(overview.session.stepCount, 3);
    assert.equal(overview.session.subagentCount, 1);
    assert.equal(overview.session.totalTokens, 151100);
    // Main step 2 context = 15000 + 65000 + 500 = 80500 / 200000 = 40.3%
    assert.equal(overview.session.contextTokens, 80500);
    assert.equal(overview.session.limitTokens, 200000);
    assert.equal(overview.session.usedPct, 40.3);
    assert.equal(overview.session.latestTps, 100);
    assert.equal(overview.session.latestTtftSec, 0.9);
    assert.equal(overview.session.recentSteps.length, 3);
    assert.ok(overview.contextComposition.length >= 4);

    // Windows, trend, heatmap, rankings
    assert.equal(overview.windows.today.calls, 3);
    assert.equal(overview.windows['7d'].totalTokens, 151100);
    assert.equal(overview.daily14.length, 14);
    assert.equal(overview.heatmapDays.length, 42);
    assert.equal(overview.models.length, 2);
    assert.equal(overview.workspaces[0].workspaceName, 'agy-pocket-plugin');

    // Quota endpoint works standalone too
    const quotaSnap = await bridge.getQuotaSnapshot({ force: true });
    assert.equal(quotaSnap.ok, true);
    assert.equal(quotaSnap.installed, true);
    assert.equal(quotaSnap.quotas.pools.length, 2);
    assert.equal(quotaSnap.activeSessions[0].usedPct, 40.3);

    // Flush disk archive, remove original .db files, verify historical data survives reload
    bridge.flush();
    assert.ok(fs.existsSync(path.join(dataDir, 'native-usage-cache.json')));
    fs.unlinkSync(path.join(convDir, `${mainCid}.db`));
    fs.unlinkSync(path.join(convDir, `${subCid}.db`));

    const reloadedEngine = new NativeUsageEngine({
      dataDir,
      env: {},
      productDirs: [{ dir: productDir, appSource: 'standalone' }],
      quotaClient: new NativeQuotaClient({ daemonDirs: [daemonDir], env: {} }),
    });
    const reloadedOverview = await reloadedEngine.getOverview({ range: '7d', force: false });
    assert.equal(reloadedOverview.windows['7d'].totalTokens, 151100);
    assert.equal(reloadedOverview.windows['7d'].calls, 3);

    // Hybrid failover: when external usage-monitor script fails, bridge seamlessly falls back to native engine
    const brokenMonitorDir = path.join(root, 'broken-monitor');
    fs.mkdirSync(brokenMonitorDir, { recursive: true });
    fs.writeFileSync(path.join(brokenMonitorDir, 'cli-usage.mjs'), 'process.exit(1);', 'utf8');
    const hybridBridge = new UsageBridgeService({
      dataDir,
      env: {},
      usageMonitorDir: brokenMonitorDir,
      snapshotDirs: [],
      productDirs: [{ dir: productDir, appSource: 'standalone' }],
      daemonDirs: [daemonDir],
    });
    const failoverRes = await hybridBridge.getOverview({ range: '7d', force: true });
    assert.equal(failoverRes.ok, true);
    assert.equal(failoverRes.installed, true);
    assert.equal(failoverRes.source, 'native');
    assert.equal(failoverRes.windows['7d'].totalTokens, 151100);
    assert.equal(failoverRes.quotas.pools.length, 2);
  } finally {
    await new Promise((resolve) => server.close(resolve));
    fs.rmSync(root, { recursive: true, force: true });
  }
});
