import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { AuthManager } from './server/auth.mjs';
import { ConversationStore } from './server/conversations.mjs';
import { LanBridgeServer } from './server/lan-bridge.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const dataDir =
  process.env.AGY_POCKET_PLUGIN_DATA ||
  path.join(os.homedir(), '.gemini', 'antigravity', 'plugin_data', 'agy-pocket');
const webDir = path.join(__dirname, 'web');
const port = Number(process.env.AGY_POCKET_PORT || 18766) || 18766;

const auth = new AuthManager(dataDir);
const conversations = new ConversationStore({ dataDir, env: process.env });
const bridge = new LanBridgeServer({ dataDir, webDir, auth, conversations, preferredPort: port });

await bridge.start();
const snap = await bridge.getDesktopPanelSnapshot({ includeQr: false });

console.log('=== AgyPocket Standalone Bridge Started ===');
console.log(`Mobile Web URL : ${snap.baseUrl}`);
console.log(`Direct QR Link : ${snap.pairingUrl}`);
console.log(`Pairing PIN    : ${snap.pairingPin}`);
console.log(`LAN Interfaces : ${snap.interfaces.map((i) => `${i.name}=${i.address}`).join(', ')}`);
console.log('Press Ctrl+C to stop.');

process.on('SIGINT', async () => {
  await bridge.close();
  process.exit(0);
});
