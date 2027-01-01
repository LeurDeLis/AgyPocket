import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

function randomToken(bytes = 24) {
  return crypto.randomBytes(bytes).toString('base64url');
}

function randomPin() {
  return String(crypto.randomInt(100000, 1000000));
}

function timingSafeEqualStr(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string') return false;
  const bufA = Buffer.from(a, 'utf8');
  const bufB = Buffer.from(b, 'utf8');
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

/**
 * Manages pairing token, short 6-digit PIN, and internal hook secret.
 */
export class AuthManager {
  /**
   * @param {string} dataDir Persistent plugin data directory
   */
  constructor(dataDir) {
    this.dataDir = dataDir;
    this.authFile = path.join(dataDir, 'auth.json');
    this.state = this._loadOrCreate();
  }

  _ensureDir() {
    fs.mkdirSync(this.dataDir, { recursive: true });
  }

  _loadOrCreate() {
    this._ensureDir();
    try {
      if (fs.existsSync(this.authFile)) {
        const parsed = JSON.parse(fs.readFileSync(this.authFile, 'utf8'));
        if (parsed && typeof parsed.accessToken === 'string' && parsed.accessToken.length >= 16) {
          return {
            accessToken: parsed.accessToken,
            pairingPin: typeof parsed.pairingPin === 'string' && /^\d{6}$/.test(parsed.pairingPin)
              ? parsed.pairingPin
              : randomPin(),
            hookSecret: typeof parsed.hookSecret === 'string' && parsed.hookSecret.length >= 16
              ? parsed.hookSecret
              : randomToken(24),
            rotatedAt: parsed.rotatedAt || new Date().toISOString(),
            allowMobileSend: parsed.allowMobileSend !== false,
            autoInjectOnPanel: parsed.autoInjectOnPanel !== false,
            waitUntilDesktopIdle: parsed.waitUntilDesktopIdle !== false,
            preferredIp: typeof parsed.preferredIp === 'string' ? parsed.preferredIp : '',
          };
        }
      }
    } catch {
      // Regenerate below if corrupted
    }
    const fresh = {
      accessToken: randomToken(24),
      pairingPin: randomPin(),
      hookSecret: randomToken(24),
      rotatedAt: new Date().toISOString(),
      allowMobileSend: true,
      autoInjectOnPanel: true,
      waitUntilDesktopIdle: true,
      preferredIp: '',
    };
    this._save(fresh);
    return fresh;
  }

  _save(next = this.state) {
    this._ensureDir();
    const tmp = `${this.authFile}.tmp`;
    fs.writeFileSync(tmp, JSON.stringify(next, null, 2), { encoding: 'utf8', mode: 0o600 });
    fs.renameSync(tmp, this.authFile);
  }

  getAccessToken() {
    return this.state.accessToken;
  }

  getPairingPin() {
    return this.state.pairingPin;
  }

  getHookSecret() {
    return this.state.hookSecret;
  }

  getSettings() {
    return {
      allowMobileSend: this.state.allowMobileSend,
      autoInjectOnPanel: this.state.autoInjectOnPanel,
      waitUntilDesktopIdle: this.state.waitUntilDesktopIdle !== false,
      preferredIp: this.state.preferredIp,
      rotatedAt: this.state.rotatedAt,
    };
  }

  updateSettings(patch = {}) {
    if (typeof patch.allowMobileSend === 'boolean') {
      this.state.allowMobileSend = patch.allowMobileSend;
    }
    if (typeof patch.autoInjectOnPanel === 'boolean') {
      this.state.autoInjectOnPanel = patch.autoInjectOnPanel;
    }
    if (typeof patch.waitUntilDesktopIdle === 'boolean') {
      this.state.waitUntilDesktopIdle = patch.waitUntilDesktopIdle;
    }
    if (typeof patch.preferredIp === 'string') {
      this.state.preferredIp = patch.preferredIp;
    }
    this._save();
    return this.getSettings();
  }

  verifyAccessToken(token) {
    return timingSafeEqualStr(token, this.state.accessToken);
  }

  verifyHookSecret(secret) {
    return timingSafeEqualStr(secret, this.state.hookSecret);
  }

  exchangePinForToken(pin) {
    const clean = String(pin || '').replace(/\s+/g, '');
    if (!timingSafeEqualStr(clean, this.state.pairingPin)) {
      return null;
    }
    return this.state.accessToken;
  }

  rotateCredentials() {
    this.state.accessToken = randomToken(24);
    this.state.pairingPin = randomPin();
    this.state.rotatedAt = new Date().toISOString();
    this._save();
    return {
      accessToken: this.state.accessToken,
      pairingPin: this.state.pairingPin,
      rotatedAt: this.state.rotatedAt,
    };
  }
}
