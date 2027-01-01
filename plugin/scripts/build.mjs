import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import esbuild from 'esbuild';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, '..');
const distDir = path.join(rootDir, 'dist');
const distWebDir = path.join(distDir, 'web');

fs.mkdirSync(distWebDir, { recursive: true });

// 1. Bundle the Antigravity MCP App side-pane UI into one self-contained HTML file
const panelJsResult = await esbuild.build({
  entryPoints: [path.join(rootDir, 'src', 'panel', 'panel-entry.js')],
  bundle: true,
  format: 'iife',
  minify: true,
  write: false,
  target: ['es2022'],
  platform: 'browser',
});

const panelJsCode = panelJsResult.outputFiles[0].text;
const templateHtml = fs.readFileSync(
  path.join(rootDir, 'src', 'panel', 'panel.template.html'),
  'utf8',
);
const bundledPanelHtml = templateHtml.replace('/*__PANEL_BUNDLE__*/', () => panelJsCode);
fs.writeFileSync(path.join(distDir, 'panel.html'), bundledPanelHtml, 'utf8');

// 2. Bundle the MCP + LAN HTTP/WS server into a single zero-dep CJS bundle for fast plugin startup
await esbuild.build({
  entryPoints: [path.join(rootDir, 'src', 'mcp-server.mjs')],
  bundle: true,
  platform: 'node',
  format: 'cjs',
  target: 'node22',
  outfile: path.join(distDir, 'mcp-server.cjs'),
  external: ['bufferutil', 'utf-8-validate', 'node:sqlite'],
});

// 3. Copy mobile web verification assets to dist/web
for (const file of ['mobile-app.html']) {
  fs.copyFileSync(
    path.join(rootDir, 'src', 'web', file),
    path.join(distWebDir, file),
  );
}

const serverKb = (fs.statSync(path.join(distDir, 'mcp-server.cjs')).size / 1024).toFixed(1);
const panelKb = (fs.statSync(path.join(distDir, 'panel.html')).size / 1024).toFixed(1);
console.log(`[agy-pocket] Build complete: dist/mcp-server.cjs (${serverKb} KB), dist/panel.html (${panelKb} KB)`);
