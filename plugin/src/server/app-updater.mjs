import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

const ALLOWED_PLATFORMS = new Set(['android', 'ohos']);
const ALLOWED_ABIS = new Set(['arm64-v8a', 'armeabi-v7a', 'x86_64', 'universal']);
const ALLOWED_EXTS = new Set(['.apk', '.hap']);
const MAX_PACKAGE_BYTES = 700 * 1024 * 1024; // 700 MiB safety ceiling

function normalizeAbi(raw) {
  const s = String(raw || '').trim().toLowerCase();
  if (!s || s === 'all' || s === 'fat' || s === 'universal') return 'universal';
  if (s === 'arm64' || s === 'android-arm64' || s === 'arm64-v8a') return 'arm64-v8a';
  if (s === 'arm' || s === 'armeabi' || s === 'android-arm' || s === 'armeabi-v7a') return 'armeabi-v7a';
  if (s === 'x64' || s === 'x86_64' || s === 'android-x64') return 'x86_64';
  return ALLOWED_ABIS.has(s) ? s : 'universal';
}

function parseSupportedAbis(abiParam, supportedParam) {
  const list = [];
  const pushUnique = (val) => {
    const norm = normalizeAbi(val);
    if (norm && norm !== 'universal' && !list.includes(norm)) {
      list.push(norm);
    }
  };
  if (abiParam) pushUnique(abiParam);
  if (supportedParam) {
    for (const part of String(supportedParam).split(',')) {
      if (part.trim()) pushUnique(part);
    }
  }
  return list;
}

function sha256FileStream(filePath) {
  return new Promise((resolve, reject) => {
    const hash = crypto.createHash('sha256');
    const rs = fs.createReadStream(filePath);
    rs.on('data', (chunk) => hash.update(chunk));
    rs.on('error', reject);
    rs.on('end', () => resolve(hash.digest('hex')));
  });
}

function sanitizeFilename(name, fallback) {
  const base = path.basename(String(name || '')).replace(/[^\w.\-()]/g, '_');
  if (base && ALLOWED_EXTS.has(path.extname(base).toLowerCase())) {
    return base.slice(0, 120);
  }
  return fallback;
}

/**
 * Secure LAN App Update Manager (OTA staging, ABI matching, SHA-256 verification).
 *
 * Security model:
 * - Mobile clients NEVER supply file paths; downloads strictly resolve registered opaque `releaseId`s.
 * - Publishing is restricted to authenticated loopback (`127.0.0.1` + hook secret) or desktop panel.
 */
export class AppUpdaterManager {
  /**
   * @param {string} dataDir Persistent plugin data directory
   */
  constructor(dataDir) {
    this.dataDir = dataDir;
    this.stageDir = path.join(dataDir, 'app-updates');
    this.manifestFile = path.join(dataDir, 'app-releases.json');
    /** @type {Map<string, object>} key = `${platform}:${appId}:${abi}` -> release record */
    this.byKey = new Map();
    /** @type {Map<string, object>} releaseId -> release record */
    this.byId = new Map();
    this._load();
  }

  _load() {
    try {
      if (!fs.existsSync(this.manifestFile)) return;
      const parsed = JSON.parse(fs.readFileSync(this.manifestFile, 'utf8'));
      const list = Array.isArray(parsed?.releases) ? parsed.releases : [];
      for (const rec of list) {
        if (!rec?.releaseId || !rec?.filePath || !rec?.appId) continue;
        if (!fs.existsSync(rec.filePath)) continue;
        const key = `${rec.platform}:${rec.appId}:${rec.abi}`;
        this.byKey.set(key, rec);
        this.byId.set(rec.releaseId, rec);
      }
    } catch {
      // ignore corrupted manifest
    }
  }

  _save() {
    try {
      fs.mkdirSync(this.dataDir, { recursive: true });
      const releases = [...this.byKey.values()];
      const tmp = `${this.manifestFile}.tmp`;
      fs.writeFileSync(tmp, JSON.stringify({ updatedAt: new Date().toISOString(), releases }, null, 2), 'utf8');
      fs.renameSync(tmp, this.manifestFile);
    } catch {
      // non-fatal
    }
  }

  /**
   * Register a locally built APK/HAP for LAN OTA distribution.
   *
   * @param {{
   *   filePath: string,
   *   appId: string,
   *   platform?: string,
   *   abi?: string,
   *   versionName?: string,
   *   versionCode?: number,
   *   buildId?: string,
   *   releaseNotes?: string,
   *   stageCopy?: boolean,
   * }} opts
   */
  async publishRelease(opts = {}) {
    const rawPath = String(opts.filePath || '').trim();
    if (!rawPath) return { ok: false, error: 'Missing filePath' };
    const absSrc = path.resolve(rawPath);
    const ext = path.extname(absSrc).toLowerCase();
    if (!ALLOWED_EXTS.has(ext)) {
      return { ok: false, error: `Unsupported package extension: ${ext || 'none'}` };
    }
    if (!fs.existsSync(absSrc)) {
      return { ok: false, error: `Package file not found: ${absSrc}` };
    }

    const st = fs.statSync(absSrc);
    if (!st.isFile() || st.size <= 0) {
      return { ok: false, error: 'Package file is empty or invalid' };
    }
    if (st.size > MAX_PACKAGE_BYTES) {
      return { ok: false, error: 'Package exceeds maximum allowed size' };
    }

    const platform = ALLOWED_PLATFORMS.has(String(opts.platform || 'android').toLowerCase())
      ? String(opts.platform || 'android').toLowerCase()
      : 'android';
    const appId = String(opts.appId || '').trim();
    if (!appId || !/^[a-zA-Z0-9._-]+$/.test(appId)) {
      return { ok: false, error: 'Invalid or missing appId' };
    }

    const abi = normalizeAbi(opts.abi);
    const versionName = String(opts.versionName || '0.0.0').trim().slice(0, 48);
    const versionCode = Math.max(0, Number.parseInt(String(opts.versionCode ?? '0'), 10) || 0);
    const sha256 = await sha256FileStream(absSrc);
    const buildId = String(opts.buildId || `${Date.now()}_${sha256.slice(0, 8)}`).trim().slice(0, 64);
    const releaseNotes = String(opts.releaseNotes || '').trim().slice(0, 1200);
    const releaseId = `rel_${Date.now().toString(36)}_${sha256.slice(0, 8)}`;

    let finalPath = absSrc;
    const safeFilename = sanitizeFilename(
      opts.filename || `AgyPocket-${versionName}-${abi}${ext}`,
      `AgyPocket-${abi}${ext}`,
    );

    if (opts.stageCopy) {
      fs.mkdirSync(this.stageDir, { recursive: true });
      const stagedPath = path.join(this.stageDir, `${appId}-${abi}-${sha256.slice(0, 10)}${ext}`);
      fs.copyFileSync(absSrc, stagedPath);
      finalPath = stagedPath;
    }

    const key = `${platform}:${appId}:${abi}`;
    const prev = this.byKey.get(key);
    if (prev) {
      this.byId.delete(prev.releaseId);
      // Clean up old staged copy when replaced by a newer staged file
      if (
        opts.stageCopy &&
        prev.filePath &&
        prev.filePath !== finalPath &&
        prev.filePath.startsWith(this.stageDir) &&
        fs.existsSync(prev.filePath)
      ) {
        try {
          fs.unlinkSync(prev.filePath);
        } catch {
          // ignore
        }
      }
    }

    const record = {
      releaseId,
      platform,
      appId,
      abi,
      versionName,
      versionCode,
      buildId,
      sha256,
      sizeBytes: st.size,
      filename: safeFilename,
      mimeType: ext === '.apk' ? 'application/vnd.android.package-archive' : 'application/octet-stream',
      releaseNotes,
      filePath: finalPath,
      publishedAt: new Date().toISOString(),
    };

    this.byKey.set(key, record);
    this.byId.set(releaseId, record);
    this._save();

    return {
      ok: true,
      release: this.toPublicRelease(record),
    };
  }

  /**
   * Check whether a newer/different LAN package exists for the requesting mobile app.
   */
  checkForUpdate({
    platform = 'android',
    appId = '',
    abi = '',
    supportedAbis = '',
    versionCode = 0,
    versionName = '',
    buildId = '',
  } = {}) {
    const normPlat = String(platform || 'android').toLowerCase();
    const normAppId = String(appId || '').trim();
    if (!normAppId) {
      return { ok: true, hasUpdate: false, channel: 'lan', reason: 'missing_app_id', release: null };
    }

    const requestedAbis = parseSupportedAbis(abi, supportedAbis);
    const candidateAbis = [...requestedAbis, 'universal'];

    let chosen = null;
    for (const candAbi of candidateAbis) {
      const rec = this.byKey.get(`${normPlat}:${normAppId}:${candAbi}`);
      if (rec && fs.existsSync(rec.filePath)) {
        chosen = rec;
        break;
      }
    }

    if (!chosen) {
      return { ok: true, hasUpdate: false, channel: 'lan', reason: 'no_matching_package', release: null };
    }

    const localCode = Math.max(0, Number.parseInt(String(versionCode || '0'), 10) || 0);
    const localBuild = String(buildId || '').trim();
    const localVer = String(versionName || '').trim();

    let hasUpdate = false;
    let updateReason = 'up_to_date';
    if (chosen.versionCode > localCode) {
      hasUpdate = true;
      updateReason = 'newer_version_code';
    } else if (chosen.versionCode === localCode) {
      if (chosen.buildId && localBuild && chosen.buildId !== localBuild) {
        hasUpdate = true;
        updateReason = 'newer_build_id';
      } else if (chosen.buildId && !localBuild) {
        hasUpdate = true;
        updateReason = 'initial_lan_build';
      } else if (chosen.versionName && localVer && chosen.versionName !== localVer) {
        hasUpdate = true;
        updateReason = 'version_name_changed';
      }
    }

    return {
      ok: true,
      hasUpdate,
      channel: 'lan',
      reason: updateReason,
      release: this.toPublicRelease(chosen),
    };
  }

  /**
   * Look up a registered download record by opaque releaseId.
   */
  getDownloadRecord(releaseId) {
    const rec = this.byId.get(String(releaseId || '').trim());
    if (!rec) return null;
    if (!fs.existsSync(rec.filePath)) return null;
    try {
      const st = fs.statSync(rec.filePath);
      if (!st.isFile() || st.size <= 0) return null;
      return { ...rec, sizeBytes: st.size, mtimeMs: st.mtimeMs };
    } catch {
      return null;
    }
  }

  /**
   * List all currently valid staged LAN releases (newest first).
   */
  listReleases() {
    const out = [];
    for (const rec of this.byKey.values()) {
      if (rec?.filePath && fs.existsSync(rec.filePath)) {
        out.push(this.toPublicRelease(rec));
      }
    }
    return out.sort((a, b) => String(b.publishedAt || '').localeCompare(String(a.publishedAt || '')));
  }

  toPublicRelease(rec) {
    return {
      releaseId: rec.releaseId,
      channel: 'lan',
      platform: rec.platform,
      appId: rec.appId,
      abi: rec.abi,
      versionName: rec.versionName,
      versionCode: rec.versionCode,
      buildId: rec.buildId,
      sha256: rec.sha256,
      sizeBytes: rec.sizeBytes,
      filename: rec.filename,
      releaseNotes: rec.releaseNotes,
      publishedAt: rec.publishedAt,
      downloadUrl: `/api/app/update/download/${encodeURIComponent(rec.releaseId)}`,
    };
  }
}
