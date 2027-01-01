#!/usr/bin/env node
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const pluginRoot = path.resolve(__dirname, '..');
const targetDir = path.join(os.homedir(), '.gemini', 'config', 'plugins', 'agy-pocket');
const pluginDataDir = path.join(os.homedir(), '.gemini', 'antigravity', 'plugin_data', 'agy-pocket');

const MIN_NODE_MAJOR = 18;
const REQUIRED_SOURCE_FILES = [
  'package.json',
  'plugin.json',
  'mcp_config.json',
  'hooks.json',
  'scripts/build.mjs',
  'scripts/deploy.mjs',
];
const REQUIRED_DEPLOYED_FILES = [
  'plugin.json',
  'mcp_config.json',
  'hooks.json',
  'dist/mcp-server.cjs',
  'dist/panel.html',
];

function parseArgs(argv) {
  const flags = {
    check: false,
    dryRun: false,
    help: false,
    unknown: [],
  };
  for (const arg of argv) {
    if (arg === '--check') {
      flags.check = true;
    } else if (arg === '--dry-run') {
      flags.dryRun = true;
    } else if (arg === '--help' || arg === '-h') {
      flags.help = true;
    } else {
      flags.unknown.push(arg);
    }
  }
  return flags;
}

function printHelp() {
  console.log(`AgyPocket Antigravity Plugin Installer

Usage:
  node scripts/install.mjs              Install deps, build, deploy, and verify plugin
  node scripts/install.mjs --dry-run    Validate environment & print install plan without making changes
  node scripts/install.mjs --check      Verify environment and installed plugin files (read-only)
  node scripts/install.mjs --help       Show this help message

Target plugin directory:
  ${targetDir}

Preserved user data directory (never modified or cleared):
  ${pluginDataDir}
`);
}

function logInfo(msg) {
  console.log(`[agy-pocket:install] ${msg}`);
}

function logError(msg) {
  console.error(`[agy-pocket:install] ERROR: ${msg}`);
}

function checkNodeVersion() {
  const versionStr = process.versions.node || '0.0.0';
  const major = Number.parseInt(versionStr.split('.')[0], 10);
  if (!Number.isFinite(major) || major < MIN_NODE_MAJOR) {
    logError(
      `Node.js >= ${MIN_NODE_MAJOR} is required, but detected v${versionStr}. Please upgrade Node.js and retry.`,
    );
    return { ok: false, version: versionStr, major };
  }
  logInfo(`Node.js version check passed: v${versionStr} (>= ${MIN_NODE_MAJOR})`);
  return { ok: true, version: versionStr, major };
}

function runNpm(args, { capture = false } = {}) {
  const isWin = process.platform === 'win32';
  const result = spawnSync('npm', args, {
    cwd: pluginRoot,
    shell: isWin,
    stdio: capture ? ['ignore', 'pipe', 'pipe'] : 'inherit',
    encoding: capture ? 'utf8' : undefined,
  });
  return result;
}

function checkNpmAvailable() {
  const res = runNpm(['--version'], { capture: true });
  if (res.error || res.status !== 0) {
    const detail = res.error?.message || (res.stderr || '').trim() || `exit code ${res.status}`;
    logError(`npm is not available in PATH (${detail}).`);
    return { ok: false, version: '' };
  }
  const version = String(res.stdout || '').trim();
  logInfo(`npm version check passed: v${version}`);
  return { ok: true, version };
}

function verifyFilesExist(baseDir, relFiles) {
  const present = [];
  const missing = [];
  const empty = [];
  for (const rel of relFiles) {
    const abs = path.join(baseDir, ...rel.split('/'));
    if (!fs.existsSync(abs)) {
      missing.push(rel);
      continue;
    }
    const stat = fs.statSync(abs);
    if (!stat.isFile() || stat.size <= 0) {
      empty.push(rel);
      continue;
    }
    present.push({ rel, size: stat.size });
  }
  return { ok: missing.length === 0 && empty.length === 0, present, missing, empty };
}

function readPluginMeta(dir) {
  try {
    const raw = fs.readFileSync(path.join(dir, 'plugin.json'), 'utf8');
    const json = JSON.parse(raw);
    return {
      name: json.name || 'agy-pocket',
      displayName: json.displayName || 'AgyPocket',
      version: json.version || 'unknown',
    };
  } catch {
    return { name: 'agy-pocket', displayName: 'AgyPocket', version: 'unknown' };
  }
}

function printActivationGuide(meta) {
  const dataExists = fs.existsSync(pluginDataDir);
  console.log('');
  console.log('============================================================');
  console.log(`  ${meta.displayName} (${meta.name} v${meta.version}) deployed successfully!`);
  console.log('============================================================');
  console.log(`  Plugin path : ${targetDir}`);
  console.log(
    `  User data   : ${pluginDataDir} (${dataExists ? 'preserved untouched' : 'will be created on first launch'})`,
  );
  console.log('');
  console.log('Next steps:');
  console.log('  1. Open Antigravity Plugins Manager and enable `agy-pocket`.');
  console.log('     Direct link in Antigravity chat: [AgyPocket](customization://agy-pocket)');
  console.log('  2. Do NOT manually edit ~/.gemini/config/config.json.');
  console.log('  3. If the plugin does not appear immediately, reload/restart Antigravity,');
  console.log('     then ask: "打开 AgyPocket 手机连接面板" to show the pairing QR code.');
  console.log('============================================================');
}

function main() {
  const flags = parseArgs(process.argv.slice(2));
  if (flags.help) {
    printHelp();
    process.exit(0);
  }
  if (flags.unknown.length > 0) {
    logError(`Unknown argument(s): ${flags.unknown.join(', ')}`);
    printHelp();
    process.exit(1);
  }

  // 1. Validate Node >= 18
  const nodeCheck = checkNodeVersion();
  if (!nodeCheck.ok) {
    process.exit(1);
  }

  // 2. Validate source directory integrity
  const sourceCheck = verifyFilesExist(pluginRoot, REQUIRED_SOURCE_FILES);
  if (!sourceCheck.ok) {
    logError(
      `Plugin source directory (${pluginRoot}) is incomplete. Missing: [${sourceCheck.missing.join(', ')}], Empty: [${sourceCheck.empty.join(', ')}]`,
    );
    process.exit(1);
  }
  logInfo(`Plugin source directory verified: ${pluginRoot}`);

  // 3. Validate npm
  const npmCheck = checkNpmAvailable();
  if (!npmCheck.ok) {
    process.exit(1);
  }

  const hasLockFile = fs.existsSync(path.join(pluginRoot, 'package-lock.json'));
  const targetCheck = verifyFilesExist(targetDir, REQUIRED_DEPLOYED_FILES);

  // Mode: --check (read-only verification of environment + installed target)
  if (flags.check) {
    logInfo(`Checking deployed plugin directory: ${targetDir}`);
    if (!fs.existsSync(targetDir)) {
      logError(`Target plugin directory does not exist yet: ${targetDir}`);
      logInfo('Run `node scripts/install.mjs` to install and deploy the plugin.');
      process.exit(1);
    }
    if (!targetCheck.ok) {
      logError(
        `Deployed plugin verification failed. Missing: [${targetCheck.missing.join(', ')}], Empty: [${targetCheck.empty.join(', ')}]`,
      );
      process.exit(1);
    }
    const meta = readPluginMeta(targetDir);
    for (const item of targetCheck.present) {
      logInfo(`  [OK] ${item.rel} (${item.size} bytes)`);
    }
    logInfo(`User data directory untouched: ${pluginDataDir}`);
    logInfo(`Check passed: ${meta.displayName} (${meta.name} v${meta.version}) is ready.`);
    process.exit(0);
  }

  // Mode: --dry-run (print execution plan without mutating disk)
  if (flags.dryRun) {
    logInfo('Dry-run mode enabled. No dependencies will be installed and no files will be written.');
    logInfo(`Plan step 1: Install dependencies via ${hasLockFile ? '`npm ci` (fallback to `npm install` on failure)' : '`npm install`'}`);
    logInfo('Plan step 2: Run `npm run build` (bundles dist/mcp-server.cjs, dist/panel.html, dist/web/mobile-app.html)');
    logInfo(`Plan step 3: Run \`npm run deploy\` -> ${targetDir}`);
    logInfo(`Plan step 4: Verify required deployed files: ${REQUIRED_DEPLOYED_FILES.join(', ')}`);
    logInfo(`Safety guarantee: User pairing data in ${pluginDataDir} will NOT be modified or cleared.`);
    logInfo(
      `Current target status: ${targetCheck.ok ? 'already deployed & complete' : `not yet complete (missing: ${targetCheck.missing.join(', ') || 'none'})`}`,
    );
    logInfo('Dry-run check passed.');
    process.exit(0);
  }

  // Default mode: full install -> build -> deploy -> verify
  if (hasLockFile) {
    logInfo('Step 1/4: Installing dependencies with `npm ci`...');
    const ciRes = runNpm(['ci']);
    if (ciRes.error || ciRes.status !== 0) {
      logInfo('`npm ci` did not succeed; falling back to `npm install`...');
      const installRes = runNpm(['install']);
      if (installRes.error || installRes.status !== 0) {
        logError('Both `npm ci` and `npm install` failed.');
        process.exit(installRes.status || 1);
      }
    }
  } else {
    logInfo('Step 1/4: No package-lock.json found; installing dependencies with `npm install`...');
    const installRes = runNpm(['install']);
    if (installRes.error || installRes.status !== 0) {
      logError('`npm install` failed.');
      process.exit(installRes.status || 1);
    }
  }

  logInfo('Step 2/4: Building plugin bundles (`npm run build`)...');
  const buildRes = runNpm(['run', 'build']);
  if (buildRes.error || buildRes.status !== 0) {
    logError('`npm run build` failed.');
    process.exit(buildRes.status || 1);
  }

  logInfo(`Step 3/4: Deploying plugin to ${targetDir} (\`npm run deploy\`)...`);
  const deployRes = runNpm(['run', 'deploy']);
  if (deployRes.error || deployRes.status !== 0) {
    logError('`npm run deploy` failed.');
    process.exit(deployRes.status || 1);
  }

  logInfo('Step 4/4: Verifying deployed files...');
  const postCheck = verifyFilesExist(targetDir, REQUIRED_DEPLOYED_FILES);
  if (!postCheck.ok) {
    logError(
      `Post-deploy verification failed in ${targetDir}. Missing: [${postCheck.missing.join(', ')}], Empty: [${postCheck.empty.join(', ')}]`,
    );
    process.exit(1);
  }
  for (const item of postCheck.present) {
    logInfo(`  [OK] ${item.rel} (${item.size} bytes)`);
  }

  const meta = readPluginMeta(targetDir);
  printActivationGuide(meta);
}

main();
