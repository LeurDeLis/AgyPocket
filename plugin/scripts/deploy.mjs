import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, '..');
const targetDir = path.join(os.homedir(), '.gemini', 'config', 'plugins', 'agy-pocket');

function copyRecursive(src, dst) {
  const stat = fs.statSync(src);
  if (stat.isDirectory()) {
    fs.mkdirSync(dst, { recursive: true });
    for (const entry of fs.readdirSync(src)) {
      copyRecursive(path.join(src, entry), path.join(dst, entry));
    }
  } else {
    fs.mkdirSync(path.dirname(dst), { recursive: true });
    fs.copyFileSync(src, dst);
  }
}

if (!fs.existsSync(path.join(rootDir, 'dist', 'mcp-server.cjs'))) {
  console.error('[agy-pocket] dist/mcp-server.cjs missing. Run `npm run build` first.');
  process.exit(1);
}

fs.mkdirSync(targetDir, { recursive: true });

const items = [
  'plugin.json',
  'mcp_config.json',
  'hooks.json',
  'README.md',
  'PROTOCOL.md',
  'LICENSE',
  'assets',
  'hooks',
  'skills',
  'dist',
];

for (const rel of items) {
  const src = path.join(rootDir, rel);
  if (fs.existsSync(src)) {
    copyRecursive(src, path.join(targetDir, rel));
  }
}

console.log(`[agy-pocket] Deployed plugin to: ${targetDir}`);
