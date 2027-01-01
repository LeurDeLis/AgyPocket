import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

const MAX_UPLOAD_BYTES = 16 * 1024 * 1024; // 16 MiB
const MAX_LOCAL_IMAGE_BYTES = 25 * 1024 * 1024; // 25 MiB

const EXT_TO_MIME = {
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.webp': 'image/webp',
  '.gif': 'image/gif',
  '.bmp': 'image/bmp',
};

const MIME_TO_EXT = {
  'image/png': '.png',
  'image/jpeg': '.jpg',
  'image/jpg': '.jpg',
  'image/webp': '.webp',
  'image/gif': '.gif',
  'image/bmp': '.bmp',
};

export function isSupportedImagePath(filePath) {
  if (!filePath || typeof filePath !== 'string') return false;
  const ext = path.extname(filePath).toLowerCase();
  return Object.prototype.hasOwnProperty.call(EXT_TO_MIME, ext);
}

export function mimeFromPath(filePath) {
  const ext = path.extname(String(filePath || '')).toLowerCase();
  return EXT_TO_MIME[ext] || 'application/octet-stream';
}

function normalizeDiskPath(rawPath) {
  let cleaned = String(rawPath || '').trim();
  if (!cleaned) return '';
  if (cleaned.startsWith('file:///')) {
    cleaned = cleaned.slice('file:///'.length);
    try {
      cleaned = decodeURIComponent(cleaned);
    } catch {
      // keep raw
    }
    if (!/^[A-Za-z]:/.test(cleaned) && !cleaned.startsWith('/')) {
      cleaned = `/${cleaned}`;
    }
  }
  return path.resolve(cleaned);
}

function sanitizeFilename(name, fallbackExt = '.jpg') {
  const base = path.basename(String(name || '')).replace(/[^\w.\-()\u4e00-\u9fa5]/g, '_');
  if (base && isSupportedImagePath(base)) return base.slice(0, 96);
  return `img_${Date.now()}${fallbackExt}`;
}

/**
 * Secure LAN Media Registry & Upload Store.
 *
 * Security model:
 * - Clients NEVER request arbitrary file paths.
 * - Only images explicitly uploaded via `/api/media/upload` OR referenced inside
 *   Antigravity `transcript.jsonl` files are registered and assigned opaque `med_*` IDs.
 * - Serving `/api/media/:id` validates the ID exists in the registry and checks file stats.
 */
export class MediaManager {
  /**
   * @param {string} dataDir Persistent plugin data directory
   */
  constructor(dataDir) {
    this.dataDir = dataDir;
    this.uploadsDir = path.join(dataDir, 'uploads');
    this.indexFile = path.join(dataDir, 'media-index.json');
    /** @type {Map<string, { id: string, filePath: string, filename: string, mimeType: string, size: number, source: string, label: string, createdAt: string }>} */
    this.registry = new Map();
    /** @type {Map<string, string>} normalizedLowerPath -> id */
    this.pathToId = new Map();
    this._loadPersistedUploads();
  }

  _loadPersistedUploads() {
    try {
      if (!fs.existsSync(this.indexFile)) return;
      const parsed = JSON.parse(fs.readFileSync(this.indexFile, 'utf8'));
      const entries = Array.isArray(parsed?.uploads) ? parsed.uploads : [];
      for (const rec of entries) {
        if (!rec?.id || !rec?.filePath) continue;
        if (!fs.existsSync(rec.filePath)) continue;
        this.registry.set(rec.id, rec);
        this.pathToId.set(rec.filePath.toLowerCase(), rec.id);
      }
    } catch {
      // ignore corrupted index
    }
  }

  _savePersistedUploads() {
    try {
      fs.mkdirSync(this.dataDir, { recursive: true });
      const uploads = [...this.registry.values()]
        .filter((r) => r.source === 'mobile_upload')
        .slice(-300);
      const tmp = `${this.indexFile}.tmp`;
      fs.writeFileSync(tmp, JSON.stringify({ uploads }, null, 2), 'utf8');
      fs.renameSync(tmp, this.indexFile);
    } catch {
      // non-fatal
    }
  }

  /**
   * Save an uploaded image buffer from a mobile device into `<dataDir>/uploads/YYYY-MM-DD/`.
   * @param {{ buffer: Buffer, mimeType?: string, filename?: string }} opts
   */
  saveUpload({ buffer, mimeType = 'image/jpeg', filename = '' }) {
    if (!Buffer.isBuffer(buffer) || buffer.length === 0) {
      return { ok: false, error: '图片内容为空' };
    }
    if (buffer.length > MAX_UPLOAD_BYTES) {
      return { ok: false, error: '单张图片不能超过 16 MB' };
    }

    const normalizedMime = String(mimeType || '').split(';')[0].trim().toLowerCase();
    const ext = MIME_TO_EXT[normalizedMime] || path.extname(String(filename || '')).toLowerCase() || '.jpg';
    const finalMime = EXT_TO_MIME[ext] || 'image/jpeg';
    if (!Object.prototype.hasOwnProperty.call(EXT_TO_MIME, ext)) {
      return { ok: false, error: `不支持的图片格式: ${mimeType || ext}` };
    }

    const dayDir = new Date().toISOString().slice(0, 10);
    const targetDir = path.join(this.uploadsDir, dayDir);
    fs.mkdirSync(targetDir, { recursive: true });

    const id = `med_u_${crypto.randomBytes(8).toString('hex')}`;
    const safeName = sanitizeFilename(filename || `${id}${ext}`, ext);
    const filePath = path.resolve(targetDir, `${id}${ext}`);
    fs.writeFileSync(filePath, buffer);

    const record = {
      id,
      filePath,
      filename: safeName,
      mimeType: finalMime,
      size: buffer.length,
      source: 'mobile_upload',
      label: '手机上传图片',
      createdAt: new Date().toISOString(),
    };

    this.registry.set(id, record);
    this.pathToId.set(filePath.toLowerCase(), id);
    this._savePersistedUploads();

    return {
      ok: true,
      media: this.toPublicAttachment(record),
      filePath,
    };
  }

  /**
   * Register an existing local image discovered inside a conversation transcript.
   * Deterministic ID ensures client caching stays warm across refreshes.
   *
   * @param {string} rawPath
   * @param {{ source?: string, label?: string }} [meta]
   */
  registerLocalImage(rawPath, meta = {}) {
    const absPath = normalizeDiskPath(rawPath);
    if (!absPath || !isSupportedImagePath(absPath)) return null;

    const lower = absPath.toLowerCase();
    const existingId = this.pathToId.get(lower);
    if (existingId && this.registry.has(existingId)) {
      const existing = this.registry.get(existingId);
      if (fs.existsSync(existing.filePath)) {
        return this.toPublicAttachment({
          ...existing,
          source: meta.source || existing.source,
          label: meta.label || existing.label,
        });
      }
    }

    let st;
    try {
      if (!fs.existsSync(absPath)) return null;
      st = fs.statSync(absPath);
      if (!st.isFile() || st.size <= 0 || st.size > MAX_LOCAL_IMAGE_BYTES) return null;
    } catch {
      return null;
    }

    const hash = crypto.createHash('sha256').update(lower).digest('hex').slice(0, 16);
    const id = `med_${hash}`;
    const record = {
      id,
      filePath: absPath,
      filename: path.basename(absPath),
      mimeType: mimeFromPath(absPath),
      size: st.size,
      source: meta.source || 'local_image',
      label: meta.label || '图片附件',
      createdAt: st.mtime.toISOString(),
    };

    this.registry.set(id, record);
    this.pathToId.set(lower, id);
    if (this.registry.size > 2000) {
      // Evict oldest non-upload entries to keep memory bounded
      for (const [k, v] of this.registry.entries()) {
        if (v.source !== 'mobile_upload') {
          this.registry.delete(k);
          this.pathToId.delete(v.filePath.toLowerCase());
          if (this.registry.size <= 1600) break;
        }
      }
    }

    return this.toPublicAttachment(record);
  }

  /**
   * Look up a registered media record by ID.
   * @param {string} mediaId
   */
  getById(mediaId) {
    const rec = this.registry.get(String(mediaId || '').trim());
    if (!rec) return null;
    if (!fs.existsSync(rec.filePath)) return null;
    return rec;
  }

  /**
   * Convert an internal media record into a client-safe attachment DTO (no raw PC path leaked unless needed).
   */
  toPublicAttachment(rec) {
    return {
      id: rec.id,
      url: `/api/media/${encodeURIComponent(rec.id)}`,
      filename: rec.filename,
      mimeType: rec.mimeType,
      size: rec.size,
      source: rec.source,
      label: rec.label,
    };
  }
}
