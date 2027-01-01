import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import WebSocket from 'ws';
import { AppUpdaterManager } from '../src/server/app-updater.mjs';
import { AuthManager } from '../src/server/auth.mjs';
import { ConversationStore } from '../src/server/conversations.mjs';
import { LanBridgeServer } from '../src/server/lan-bridge.mjs';

test('AppUpdaterManager matches ABI, detects same-version buildId updates, and verifies SHA-256', async () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'agypocket-ota-unit-'));
  const dataDir = path.join(root, 'data');
  const armApk = path.join(root, 'app-arm64.apk');
  const x64Apk = path.join(root, 'app-x64.apk');
  const armBytes = Buffer.from('PK\x03\x04dummy-arm64-apk-payload-v1');
  const x64Bytes = Buffer.from('PK\x03\x04dummy-x64-apk-payload-v1');
  fs.writeFileSync(armApk, armBytes);
  fs.writeFileSync(x64Apk, x64Bytes);

  try {
    const updater = new AppUpdaterManager(dataDir);
    const pubArm = await updater.publishRelease({
      filePath: armApk,
      appId: 'com.example.agypocket_app',
      platform: 'android',
      abi: 'arm64',
      versionName: '1.2.0',
      versionCode: 120,
      buildId: '20261227_build_1',
      releaseNotes: '新增局域网秒速更新',
      stageCopy: true,
    });
    assert.equal(pubArm.ok, true);
    assert.equal(pubArm.release.abi, 'arm64-v8a');
    assert.equal(pubArm.release.sha256, crypto.createHash('sha256').update(armBytes).digest('hex'));

    const pubX64 = await updater.publishRelease({
      filePath: x64Apk,
      appId: 'com.example.agypocket_app',
      platform: 'android',
      abi: 'x86_64',
      versionName: '1.2.0',
      versionCode: 120,
      buildId: '20261227_x64_1',
      stageCopy: true,
    });
    assert.equal(pubX64.ok, true);

    // Same versionCode, different buildId -> hasUpdate true and picks arm64 (never x86_64)
    const armCheck = updater.checkForUpdate({
      platform: 'android',
      appId: 'com.example.agypocket_app',
      abi: 'arm64-v8a',
      versionCode: 120,
      buildId: '20261227_old',
    });
    assert.equal(armCheck.hasUpdate, true);
    assert.equal(armCheck.reason, 'newer_build_id');
    assert.equal(armCheck.release.abi, 'arm64-v8a');

    // Exact same versionCode & buildId -> up_to_date
    const sameCheck = updater.checkForUpdate({
      platform: 'android',
      appId: 'com.example.agypocket_app',
      abi: 'arm64-v8a',
      versionCode: 120,
      buildId: '20261227_build_1',
    });
    assert.equal(sameCheck.hasUpdate, false);

    // Different appId does not collide
    const otherApp = updater.checkForUpdate({
      platform: 'android',
      appId: 'com.example.agypocket',
      abi: 'arm64-v8a',
      versionCode: 120,
    });
    assert.equal(otherApp.hasUpdate, false);
  } finally {
    fs.rmSync(root, { recursive: true, force: true });
  }
});

test('LanBridgeServer publishes LAN APK over loopback, broadcasts WS event, and serves Range downloads', async () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'agypocket-ota-e2e-'));
  const dataDir = path.join(root, 'data');
  const appDataDir = path.join(root, 'appdata');
  fs.mkdirSync(appDataDir, { recursive: true });
  const apkPath = path.join(root, 'sample-release.apk');
  const apkBytes = Buffer.alloc(64 * 1024, 0x5a);
  apkBytes.write('PK\x03\x04AGYPOCKET', 0, 'latin1');
  fs.writeFileSync(apkPath, apkBytes);
  const expectedSha = crypto.createHash('sha256').update(apkBytes).digest('hex');

  const auth = new AuthManager(dataDir);
  const conversations = new ConversationStore({ dataDir, appDataDir, env: {} });
  const bridge = new LanBridgeServer({
    dataDir,
    webDir: path.resolve('src/web'),
    auth,
    conversations,
    preferredPort: 28910,
  });

  await bridge.start();
  const baseUrl = `http://127.0.0.1:${bridge.port}`;
  const token = auth.getAccessToken();

  try {
    // Connect authenticated WS client to observe broadcast
    const ws = new WebSocket(`ws://127.0.0.1:${bridge.port}/ws`);
    const wsEvents = [];
    const waitEvent = (pred, timeoutMs = 4000) =>
      new Promise((resolve, reject) => {
        const hit = wsEvents.find(pred);
        if (hit) return resolve(hit);
        const timer = setTimeout(() => reject(new Error('WS timeout')), timeoutMs);
        const onMsg = (raw) => {
          const parsed = JSON.parse(raw.toString('utf8'));
          if (pred(parsed)) {
            clearTimeout(timer);
            ws.off('message', onMsg);
            resolve(parsed);
          }
        };
        ws.on('message', onMsg);
      });
    ws.on('message', (raw) => {
      try {
        wsEvents.push(JSON.parse(raw.toString('utf8')));
      } catch {
        // ignore
      }
    });
    await new Promise((r) => ws.once('open', r));
    ws.send(JSON.stringify({ type: 'auth', token, clientName: 'Test Phone' }));
    await waitEvent((e) => e.type === 'auth.ok');

    // Unauthorized publish rejected
    const badPub = await fetch(`${baseUrl}/internal/app-update/publish`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'x-agypocket-hook-secret': 'wrong' },
      body: JSON.stringify({ filePath: apkPath, appId: 'com.example.agypocket_app' }),
    });
    assert.equal(badPub.status, 401);

    // Authorized loopback publish succeeds and broadcasts `app.update.available`
    const wsUpdatePromise = waitEvent((e) => e.type === 'app.update.available');
    const pubRes = await (
      await fetch(`${baseUrl}/internal/app-update/publish`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-agypocket-hook-secret': auth.getHookSecret(),
        },
        body: JSON.stringify({
          filePath: apkPath,
          appId: 'com.example.agypocket_app',
          platform: 'android',
          abi: 'arm64-v8a',
          versionName: '1.2.1',
          versionCode: 121,
          buildId: 'b_20261227_test',
          releaseNotes: '局域网直连测试包',
          stageCopy: true,
        }),
      })
    ).json();
    assert.equal(pubRes.ok, true);
    assert.equal(pubRes.release.sha256, expectedSha);

    const wsUpdate = await wsUpdatePromise;
    assert.equal(wsUpdate.release.releaseId, pubRes.release.releaseId);

    // Mobile check endpoint detects update
    const checkRes = await (
      await fetch(
        `${baseUrl}/api/app/update/check?platform=android&appId=com.example.agypocket_app&abi=arm64-v8a&versionCode=120&buildId=old`,
        { headers: { Authorization: `Bearer ${token}` } },
      )
    ).json();
    assert.equal(checkRes.ok, true);
    assert.equal(checkRes.hasUpdate, true);
    assert.equal(checkRes.release.sha256, expectedSha);

    // Full download + SHA-256 verification
    const dlResp = await fetch(`${baseUrl}${checkRes.release.downloadUrl}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(dlResp.status, 200);
    assert.equal(dlResp.headers.get('x-content-sha256'), expectedSha);
    const dlBuf = Buffer.from(await dlResp.arrayBuffer());
    assert.equal(crypto.createHash('sha256').update(dlBuf).digest('hex'), expectedSha);

    // Partial Range download works cleanly
    const rangeResp = await fetch(`${baseUrl}${checkRes.release.downloadUrl}`, {
      headers: { Authorization: `Bearer ${token}`, Range: 'bytes=0-1023' },
    });
    assert.equal(rangeResp.status, 206);
    assert.equal((await rangeResp.arrayBuffer()).byteLength, 1024);

    // Path traversal / unknown ID rejected
    const badDl = await fetch(`${baseUrl}/api/app/update/download/..%2Fsecret.apk`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(badDl.status, 404);

    ws.close();
  } finally {
    await bridge.close();
    fs.rmSync(root, { recursive: true, force: true });
  }
});
