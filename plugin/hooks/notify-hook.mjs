import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

/**
 * Antigravity Lifecycle Hook bridge for AgyPocket.
 *
 * Reads hook JSON from stdin, posts a fast fire-and-forget notification to the
 * running local AgyPocket bridge, and ALWAYS writes `{}` to stdout so Antigravity's
 * agent loop is never delayed or blocked.
 */
async function main() {
  let raw = '';
  try {
    raw = fs.readFileSync(0, 'utf8');
  } catch {
    process.stdout.write('{}');
    return;
  }

  let payload = null;
  try {
    payload = raw.trim() ? JSON.parse(raw) : null;
  } catch {
    process.stdout.write('{}');
    return;
  }

  if (!payload || !payload.conversationId) {
    process.stdout.write('{}');
    return;
  }

  const dataDir =
    process.env.PLUGIN_DATA ||
    process.env.AGY_POCKET_PLUGIN_DATA ||
    path.join(os.homedir(), '.gemini', 'antigravity', 'plugin_data', 'agy-pocket');

  const runtimeFile = path.join(dataDir, 'runtime.json');
  if (!fs.existsSync(runtimeFile)) {
    process.stdout.write('{}');
    return;
  }

  let runtime = null;
  try {
    runtime = JSON.parse(fs.readFileSync(runtimeFile, 'utf8'));
  } catch {
    process.stdout.write('{}');
    return;
  }

  const port = Number(runtime?.port);
  const hookSecret = String(runtime?.hookSecret || '');
  if (!Number.isInteger(port) || port <= 0 || !hookSecret) {
    process.stdout.write('{}');
    return;
  }

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 1400);
  let stdoutPayload = {};
  try {
    const resp = await fetch(`http://127.0.0.1:${port}/internal/hook`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-agypocket-hook-secret': hookSecret,
      },
      body: JSON.stringify({
        conversationId: payload.conversationId,
        workspacePaths: payload.workspacePaths || [],
        transcriptPath: payload.transcriptPath || '',
        modelName: payload.modelName || '',
        lastUserInput: payload.lastUserInput || '',
        hookEventName: payload.hookEventName || '',
        cwd: payload.cwd || '',
        fullyIdle: payload.fullyIdle,
        terminationReason: payload.terminationReason || '',
        continuationActive: Boolean(payload.continuationActive),
        projectId: process.env.ANTIGRAVITY_PROJECT_ID || '',
        lsAddress: process.env.ANTIGRAVITY_LS_ADDRESS || '',
        csrfToken: process.env.ANTIGRAVITY_CSRF_TOKEN || '',
      }),
      signal: controller.signal,
    });
    if (resp && resp.ok && payload.hookEventName === 'Stop') {
      const data = await resp.json().catch(() => null);
      if (
        data &&
        data.stopHookOutput &&
        data.stopHookOutput.decision === 'continue' &&
        typeof data.stopHookOutput.reason === 'string' &&
        data.stopHookOutput.reason.trim()
      ) {
        stdoutPayload = {
          decision: 'continue',
          reason: data.stopHookOutput.reason,
        };
      }
    }
  } catch {
    // Fail open silently
  } finally {
    clearTimeout(timer);
    process.stdout.write(JSON.stringify(stdoutPayload));
  }
}

main().catch(() => {
  process.stdout.write('{}');
});
