import crypto from 'node:crypto';
import fs from 'node:fs';
import { isSupportedImagePath } from './media.mjs';

const MOBILE_UPLOAD_MARKER_RE = /\n*\[AgyPocket 手机上传图片[^\]]*\][\s\S]*$/i;
const CONTINUATION_HEADER_RE = /^\[AgyPocket 智能续接[^\]]*\][\s\S]*?\[用户本次续接消息\]\s*/i;

/**
 * Extract clean user prompt text from Antigravity's <USER_REQUEST> wrapper,
 * stripping internal AgyPocket attachment/continuation scaffolding for crisp display.
 * @param {string} raw
 * @returns {string}
 */
export function cleanUserContent(raw) {
  if (!raw || typeof raw !== 'string') return '';
  let text = '';
  const match = raw.match(/<USER_REQUEST>\s*([\s\S]*?)\s*<\/USER_REQUEST>/i);
  if (match && match[1] != null) {
    text = match[1].trim();
  } else {
    text = raw
      .replace(/<ADDITIONAL_METADATA>[\s\S]*?<\/ADDITIONAL_METADATA>/gi, '')
      .replace(/<USER_SETTINGS_CHANGE>[\s\S]*?<\/USER_SETTINGS_CHANGE>/gi, '')
      .trim();
  }

  // Strip our own mobile-upload instruction trailer so phone bubbles show clean text + image thumbnails
  text = text.replace(MOBILE_UPLOAD_MARKER_RE, '').trim();
  // Strip smart continuation context header so the bubble displays the user's actual message cleanly
  text = text.replace(CONTINUATION_HEADER_RE, '').trim();
  return text;
}

const IMAGE_PATH_EXT_RE = /\.(?:png|jpe?g|webp|gif|bmp)$/i;
const WIN_OR_FILE_IMG_RE = /(?:file:\/\/\/)?(?:[A-Za-z]:[\\/][^"'\n\r<>|*?`\])]+?\.(?:png|jpe?g|webp|gif|bmp))/gi;
const MD_IMG_RE = /!\[([^\]]*)\]\(([^)\n]+)\)/g;
const UPLOADED_BLOCK_RE = /The user has uploaded \d+ image\(s\):([\s\S]*?)(?:\n\n|<\/ADDITIONAL_METADATA>|$)/i;
const MOBILE_UPLOAD_BLOCK_RE = /\[AgyPocket 手机上传图片[^\]]*\]([\s\S]*?)(?:<\/USER_REQUEST>|$)/i;

function cleanCandidatePath(raw) {
  let s = String(raw || '').trim();
  s = s.replace(/^["'`(]+|["'`),.;:]+$/g, '');
  if (s.startsWith('file:///')) {
    s = s.slice('file:///'.length);
    try {
      s = decodeURIComponent(s);
    } catch {
      // ignore
    }
  }
  s = s.replace(/\\\\/g, '/').replace(/\\/g, '/');
  return s.trim();
}

/**
 * Extract local image paths referenced in a USER_INPUT record:
 * 1) Structured `rec.media` entries written by Antigravity Desktop (`[{ mime_type, uri }]`)
 * 2) PC Antigravity uploads in `<ADDITIONAL_METADATA>` (`The user has uploaded N image(s):`)
 * 3) Mobile uploads injected by AgyPocket (`[AgyPocket 手机上传图片...]`)
 */
export function extractUserImagePaths(rawContent, mediaList = []) {
  const results = [];
  const seen = new Set();

  const pushPath = (rawPath, source, label) => {
    const cleaned = cleanCandidatePath(rawPath);
    if (!cleaned || !IMAGE_PATH_EXT_RE.test(cleaned)) return;
    const key = cleaned.toLowerCase();
    if (seen.has(key)) return;
    seen.add(key);
    results.push({ path: cleaned, source, label });
  };

  if (Array.isArray(mediaList)) {
    for (const entry of mediaList) {
      if (!entry) continue;
      if (typeof entry === 'string') {
        pushPath(entry, 'user_upload', '电脑端上传图片');
        continue;
      }
      if (typeof entry === 'object') {
        const mime = String(entry.mime_type || entry.mimeType || '').toLowerCase();
        const rawUri = entry.uri || entry.path || entry.file_uri || entry.fileUri || entry.url || '';
        if (!rawUri) continue;
        if (mime && !mime.startsWith('image/')) continue;
        pushPath(rawUri, 'user_upload', '电脑端上传图片');
      }
    }
  }

  if (rawContent && typeof rawContent === 'string') {
    const pcMatch = rawContent.match(UPLOADED_BLOCK_RE);
    if (pcMatch && pcMatch[1]) {
      const lines = pcMatch[1].split(/\r?\n/);
      for (const line of lines) {
        const itemMatch = line.match(/^\s*-\s+(.+)$/);
        if (itemMatch && itemMatch[1]) {
          pushPath(itemMatch[1], 'user_upload', '电脑端上传图片');
        }
      }
    }

    const mobileMatch = rawContent.match(MOBILE_UPLOAD_BLOCK_RE);
    if (mobileMatch && mobileMatch[1]) {
      const lines = mobileMatch[1].split(/\r?\n/);
      for (const line of lines) {
        const itemMatch = line.match(/^\s*-\s+(.+)$/);
        if (itemMatch && itemMatch[1]) {
          pushPath(itemMatch[1], 'mobile_upload', '手机上传图片');
        }
      }
    }
  }

  return results;
}

/**
 * Extract local image paths referenced in an assistant PLANNER_RESPONSE:
 * 1) Markdown images `![caption](path)`
 * 2) Tool calls reading/viewing/writing images (`read_file`, `write_file`, etc.)
 * 3) Direct local image paths mentioned in assistant text (e.g. generated images in brain/workspace)
 */
export function extractAssistantImagePaths(content, toolCalls) {
  const results = [];
  const seen = new Set();

  const pushPath = (rawPath, source, label) => {
    const cleaned = cleanCandidatePath(rawPath);
    if (!cleaned || /^https?:\/\//i.test(cleaned)) return;
    if (!IMAGE_PATH_EXT_RE.test(cleaned)) return;
    const key = cleaned.toLowerCase();
    if (seen.has(key)) return;
    seen.add(key);
    results.push({ path: cleaned, source, label });
  };

  if (typeof content === 'string' && content) {
    let m;
    MD_IMG_RE.lastIndex = 0;
    while ((m = MD_IMG_RE.exec(content)) !== null) {
      const alt = (m[1] || '').trim();
      pushPath(m[2], 'assistant_markdown', alt || 'AI 回复图片');
    }

    const directMatches = content.match(WIN_OR_FILE_IMG_RE) || [];
    for (const hit of directMatches) {
      pushPath(hit, 'assistant_markdown', 'AI 引用图片');
    }
  }

  if (Array.isArray(toolCalls)) {
    for (const tc of toolCalls) {
      const args = tc?.args;
      if (!args || typeof args !== 'object') continue;
      for (const key of ['Path', 'path', 'OutputPath', 'outputPath', 'filePath']) {
        if (!args[key]) continue;
        const val = parseQuotedString(args[key]);
        if (val && isSupportedImagePath(val)) {
          const isRead = tc.name === 'read_file';
          const norm = cleanCandidatePath(val).toLowerCase();
          // Do not duplicate user-uploaded images (already shown in the user's own bubble) as "AI 查看"
          if (isRead && (norm.includes('/.user_uploaded/') || norm.includes('/agy-pocket/uploads/'))) {
            continue;
          }
          pushPath(val, isRead ? 'tool_read' : 'generated', isRead ? 'AI 查看的图片' : 'AI 生成图片');
        }
      }
    }
  }

  return results;
}

/**
 * Extract generated/screenshot image paths from MODEL GENERIC tool results
 * (e.g., image-generator subagent replies, browser screenshots, artifact images).
 */
export function extractGenericImagePaths(content) {
  if (!content || typeof content !== 'string') return [];
  // Skip massive file listings / source dumps to avoid false positives from code snippets
  if (content.length > 24_000) return [];
  const hits = content.match(WIN_OR_FILE_IMG_RE) || [];
  if (hits.length === 0 || hits.length > 8) return [];

  const results = [];
  const seen = new Set();
  for (const hit of hits) {
    const cleaned = cleanCandidatePath(hit);
    if (!cleaned) continue;
    // Prefer real artifact / brain / media paths or generated images that actually exist on disk.
    // Exclude `.user_uploaded/` and `.system_generated/` so tool logs echoing user uploads do not
    // appear as duplicate "AI generated" images.
    const key = cleaned.toLowerCase();
    if (key.includes('/.user_uploaded/') || key.includes('/.system_generated/') || key.includes('/agy-pocket/uploads/')) continue;
    if (seen.has(key)) continue;
    seen.add(key);
    const isBrainOrMedia =
      key.includes('/.gemini/antigravity/brain/') ||
      key.includes('/uploads/') ||
      key.includes('screenshot') ||
      key.includes('generated');
    if (isBrainOrMedia) {
      results.push({ path: cleaned, source: 'generated', label: 'AI 产出图片' });
    }
  }
  return results;
}

function parseQuotedString(raw) {
  let val = String(raw ?? '').trim();
  if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
    try {
      val = JSON.parse(val);
    } catch {
      val = val.slice(1, -1);
    }
  }
  return String(val || '').trim();
}

function summarizeToolArgs(name, args) {
  if (!args || typeof args !== 'object') return '';
  const tool = String(name || '');

  if (tool === 'update_focus' && args.focus) {
    return parseQuotedString(args.focus).slice(0, 64);
  }
  if (tool === 'update_steps') {
    return '更新任务进度';
  }
  if (tool === 'run_command') {
    if (args.toolSummary) return parseQuotedString(args.toolSummary).slice(0, 64);
    if (args.CommandLine) return parseQuotedString(args.CommandLine).slice(0, 56);
  }
  for (const pathKey of ['Path', 'path']) {
    if (args[pathKey]) {
      const full = parseQuotedString(args[pathKey]).replace(/\\/g, '/');
      const parts = full.split('/').filter(Boolean);
      const short = parts.length >= 2 ? parts.slice(-2).join('/') : full;
      return short.length > 56 ? `…/${parts[parts.length - 1]}` : short;
    }
  }
  for (const k of ['toolSummary', 'query', 'Role', 'focus', 'Recipient']) {
    if (args[k] !== undefined && args[k] !== null) {
      const val = parseQuotedString(args[k]);
      if (!val) continue;
      return val.length > 60 ? `${val.slice(0, 57)}…` : val;
    }
  }
  return '';
}

function formatFallbackTitle(cleanText) {
  const firstLine = String(cleanText || '').split(/\r?\n/)[0].trim();
  if (!firstLine) return '';
  const stripped = firstLine
    .replace(/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\s*/i, '')
    .trim();
  const display = stripped.length >= 6 ? stripped : firstLine;
  return display.length > 48 ? `${display.slice(0, 45)}…` : display;
}

function resolveAttachments(candidates, mediaManager) {
  if (!Array.isArray(candidates) || candidates.length === 0) return [];
  if (!mediaManager) return [];
  const out = [];
  const seenIds = new Set();
  for (const cand of candidates) {
    const att = mediaManager.registerLocalImage(cand.path, {
      source: cand.source,
      label: cand.label,
    });
    if (att && !seenIds.has(att.id)) {
      seenIds.add(att.id);
      out.push(att);
    }
  }
  return out;
}

/**
 * Normalize one raw JSONL line from transcript.jsonl into a compact UI event.
 * Returns null for noisy internal/empty steps that should be skipped.
 *
 * @param {object} rec
 * @param {{ includeToolResults?: boolean, mediaManager?: import('./media.mjs').MediaManager }} [opts]
 */
export function normalizeTranscriptRecord(rec, opts = {}) {
  if (!rec || typeof rec !== 'object') return null;
  const source = rec.source || '';
  const type = rec.type || '';
  const stepIndex = Number.isFinite(rec.step_index) ? rec.step_index : null;
  const createdAt = rec.created_at || '';
  const mediaManager = opts.mediaManager || null;

  if (source === 'USER_EXPLICIT' && type === 'USER_INPUT') {
    const rawContent = rec.content || '';
    const text = cleanUserContent(rawContent);
    const attachments = resolveAttachments(extractUserImagePaths(rawContent, rec.media), mediaManager);
    if (!text && attachments.length === 0) return null;
    return {
      id: `step-${stepIndex ?? Date.now()}`,
      stepIndex,
      role: 'user',
      kind: 'message',
      text,
      attachments,
      createdAt,
      status: rec.status || 'DONE',
    };
  }

  if (source === 'MODEL' && type === 'PLANNER_RESPONSE') {
    const text = typeof rec.content === 'string' ? rec.content.trim() : '';
    const thinking = typeof rec.thinking === 'string' ? rec.thinking.trim() : '';
    const toolCalls = Array.isArray(rec.tool_calls)
      ? rec.tool_calls
          .filter((tc) => tc && tc.name)
          .map((tc) => ({
            name: String(tc.name),
            summary: summarizeToolArgs(tc.name, tc.args),
          }))
      : [];
    const attachments = resolveAttachments(
      extractAssistantImagePaths(text, rec.tool_calls),
      mediaManager,
    );

    if (!text && !thinking && toolCalls.length === 0 && attachments.length === 0) return null;

    return {
      id: `step-${stepIndex ?? Date.now()}`,
      stepIndex,
      role: 'assistant',
      kind: text || attachments.length > 0 ? 'message' : 'activity',
      text,
      thinking: thinking.length > 1600 ? `${thinking.slice(0, 1600)}…` : thinking,
      toolCalls,
      attachments,
      model: rec.model || '',
      createdAt,
      status: rec.status || 'DONE',
    };
  }

  if (source === 'SYSTEM' && type === 'ERROR_MESSAGE') {
    const errText = rec.error || rec.content || 'System error';
    return {
      id: `step-${stepIndex ?? Date.now()}`,
      stepIndex,
      role: 'system',
      kind: 'error',
      text: String(errText).slice(0, 400),
      attachments: [],
      createdAt,
      status: rec.status || 'DONE',
    };
  }

  if (source === 'MODEL' && type === 'GENERIC') {
    const raw = typeof rec.content === 'string' ? rec.content.trim() : '';
    const genAttachments = resolveAttachments(extractGenericImagePaths(raw), mediaManager);
    if (genAttachments.length > 0 && !opts.includeToolResults) {
      return {
        id: `step-${stepIndex ?? Date.now()}`,
        stepIndex,
        role: 'assistant',
        kind: 'media',
        text: '',
        thinking: '',
        toolCalls: [],
        attachments: genAttachments,
        model: '',
        createdAt,
        status: rec.status || 'DONE',
      };
    }

    if (opts.includeToolResults && raw) {
      const preview = raw.length > 360 ? `${raw.slice(0, 360)}…` : raw;
      return {
        id: `step-${stepIndex ?? Date.now()}`,
        stepIndex,
        role: 'tool',
        kind: 'tool_result',
        text: preview,
        attachments: genAttachments,
        exitCode: rec.exit_code,
        createdAt,
        status: rec.status || 'DONE',
      };
    }
  }

  return null;
}

/**
 * Parse a transcript.jsonl file from disk with pagination / limit.
 * @param {string} filePath
 * @param {{ limit?: number, includeToolResults?: boolean, mediaManager?: import('./media.mjs').MediaManager }} [opts]
 */
export function readTranscriptMessages(filePath, opts = {}) {
  const limit = Math.min(Math.max(Number(opts.limit) || 80, 1), 400);
  const includeToolResults = Boolean(opts.includeToolResults);
  const mediaManager = opts.mediaManager || null;

  if (!filePath || !fs.existsSync(filePath)) {
    return { messages: [], totalParsed: 0, hasMore: false, byteOffset: 0 };
  }

  const stat = fs.statSync(filePath);
  const buf = fs.readFileSync(filePath);
  const raw = buf.toString('utf8');
  const lines = raw.split(/\r?\n/);

  const all = [];
  for (const line of lines) {
    if (!line.trim()) continue;
    try {
      const parsed = JSON.parse(line);
      const item = normalizeTranscriptRecord(parsed, { includeToolResults, mediaManager });
      if (item) all.push(item);
    } catch {
      // Skip partial trailing line while being written
    }
  }

  const hasMore = all.length > limit;
  const messages = hasMore ? all.slice(all.length - limit) : all;

  return {
    messages,
    totalParsed: all.length,
    hasMore,
    byteOffset: stat.size,
  };
}

/**
 * Build a concise recent-turn summary from a historical transcript for Smart Continuation Relay.
 * @param {string} filePath
 * @param {number} [maxTurns=6]
 */
export function buildContinuationContextSnippet(filePath, maxTurns = 6) {
  const parsed = readTranscriptMessages(filePath, { limit: 40 });
  const conversational = parsed.messages.filter(
    (m) => (m.role === 'user' || m.role === 'assistant') && m.text,
  );
  const recent = conversational.slice(-maxTurns);
  if (recent.length === 0) return '';
  return recent
    .map((m) => {
      const who = m.role === 'user' ? '用户' : '助手';
      const body = m.text.replace(/\s+/g, ' ').trim();
      const clipped = body.length > 260 ? `${body.slice(0, 257)}…` : body;
      return `- ${who}：${clipped}`;
    })
    .join('\n');
}

const IGNORE_WORKSPACE_RE =
  /(\.gemini|appdata|program files|windows|system32|anaconda|miniconda|node_modules|\/temp\/|\/tmp\/|programdata)/i;

const DRIVE_PATH_RE = /[A-Za-z]:(?:\\\\|\\|\/)[^"'\n\r<>|*?`]+/g;

function normalizeProjectRoot(rawPath) {
  let cleaned = String(rawPath || '')
    .trim()
    .replace(/\\\\/g, '/')
    .replace(/\\/g, '/')
    .replace(/[),.;:]+$/, '');
  if (!cleaned || IGNORE_WORKSPACE_RE.test(cleaned)) return null;

  const parts = cleaned.split('/').filter(Boolean);
  if (parts.length < 2) return null;
  if (!/^[A-Za-z]:$/.test(parts[0])) return null;

  let rootDepth = parts.length >= 3 ? 3 : 2;
  if (
    parts.length >= 4 &&
    parts[1].toLowerCase() === 'users' &&
    ['desktop', 'documents', 'projects', 'code', 'workspace', 'workspaces'].includes(
      parts[3].toLowerCase(),
    )
  ) {
    rootDepth = Math.min(parts.length, 5);
  }
  const rootParts = parts.slice(0, rootDepth);
  const lastSeg = rootParts[rootParts.length - 1];
  if (/\.[a-z0-9]{1,6}$/i.test(lastSeg) && rootParts.length > 2) {
    rootParts.pop();
  }
  if (rootParts.length < 2) return null;
  if (parts[1].toLowerCase() === 'users' && rootParts.length <= 3) return null;
  const rootPath = rootParts.join('/');
  const projectName = rootParts[rootParts.length - 1];
  if (!projectName || projectName.length < 2 || projectName.length > 64) return null;
  return { rootPath, projectName };
}

/** @type {Map<string, { mtimeMs: number, size: number, data: object }>} */
const peekCache = new Map();

/**
 * Extract a quick title/preview and conservative project workspace hint from a transcript file.
 * @param {string} filePath
 */
export function peekTranscriptSummary(filePath) {
  try {
    const st = fs.statSync(filePath);
    const cached = peekCache.get(filePath);
    if (cached && cached.mtimeMs === st.mtimeMs && cached.size === st.size) {
      return cached.data;
    }

    const fd = fs.openSync(filePath, 'r');
    let title = '';
    let summary = '';
    let createdAt = '';
    const workspaceCounts = new Map();

    try {
      const chunk = Buffer.alloc(131072);
      const bytesRead = fs.readSync(fd, chunk, 0, chunk.length, 0);
      const text = chunk.subarray(0, bytesRead).toString('utf8');
      const lines = text.split(/\r?\n/);

      for (const line of lines) {
        if (!line.trim()) continue;
        let rec = null;
        try {
          rec = JSON.parse(line);
        } catch {
          continue;
        }

        if (!title && rec.source === 'USER_EXPLICIT' && rec.type === 'USER_INPUT') {
          const clean = cleanUserContent(rec.content || '');
          const imgs = extractUserImagePaths(rec.content || '', rec.media);
          if (clean) {
            title = formatFallbackTitle(clean);
            summary = clean.length > 140 ? `${clean.slice(0, 137)}...` : clean;
            createdAt = rec.created_at || '';
          } else if (imgs.length > 0) {
            title = imgs.length > 1 ? `[图片 ×${imgs.length}]` : '[图片]';
            summary = title;
            createdAt = rec.created_at || '';
          }
        }

        if (Array.isArray(rec.tool_calls)) {
          for (const tc of rec.tool_calls) {
            const args = tc?.args;
            if (!args || typeof args !== 'object') continue;
            for (const key of ['Path', 'path', 'cwd', 'Cwd', 'paths']) {
              if (!args[key]) continue;
              const matches = String(args[key]).match(DRIVE_PATH_RE) || [];
              for (const m of matches) {
                const candidate = normalizeProjectRoot(m);
                if (!candidate) continue;
                const normKey = candidate.rootPath.toLowerCase();
                const prev = workspaceCounts.get(normKey) || { ...candidate, hits: 0 };
                prev.hits += 1;
                workspaceCounts.set(normKey, prev);
              }
            }
          }
        }
      }
    } finally {
      fs.closeSync(fd);
    }

    const topWs = [...workspaceCounts.values()].sort((a, b) => b.hits - a.hits)[0] || null;
    const data = {
      title,
      summary,
      createdAt,
      inferredProjectName: topWs?.projectName || '',
      inferredWorkspacePath: topWs?.rootPath || '',
    };

    peekCache.set(filePath, { mtimeMs: st.mtimeMs, size: st.size, data });
    if (peekCache.size > 200) {
      const oldestKey = peekCache.keys().next().value;
      if (oldestKey) peekCache.delete(oldestKey);
    }
    return data;
  } catch {
    return {
      title: '',
      summary: '',
      createdAt: '',
      inferredProjectName: '',
      inferredWorkspacePath: '',
    };
  }
}

/**
 * Incremental byte-offset tailer for active transcript.jsonl files.
 * Detects both incremental appends (`onAppend`) and truncation / in-place rewrite reverts (`onReplace`).
 */
export class TranscriptTailer {
  /**
   * @param {(conversationId: string, items: object[]) => void} onAppend
   * @param {{ mediaManager?: import('./media.mjs').MediaManager, onReplace?: (conversationId: string) => void }} [opts]
   */
  constructor(onAppend, opts = {}) {
    this.onAppend = onAppend;
    this.onReplace = typeof opts.onReplace === 'function' ? opts.onReplace : null;
    this.mediaManager = opts.mediaManager || null;
    /** @type {Map<string, { filePath: string, offset: number, tailHash: string, existed: boolean, remainder: string, watcher: fs.FSWatcher | null, refCount: number }>} */
    this.watched = new Map();
    this.pollTimer = setInterval(() => this._pollAll(), 700);
    this.pollTimer.unref?.();
  }

  _computeTailHash(filePath, endOffset) {
    if (!endOffset || endOffset <= 0) return '';
    try {
      const windowBytes = Math.min(512, endOffset);
      const startPos = endOffset - windowBytes;
      const buf = Buffer.alloc(windowBytes);
      const fd = fs.openSync(filePath, 'r');
      try {
        fs.readSync(fd, buf, 0, windowBytes, startPos);
      } finally {
        fs.closeSync(fd);
      }
      return crypto.createHash('sha1').update(buf).digest('hex');
    } catch {
      return '';
    }
  }

  subscribe(conversationId, filePath) {
    if (!conversationId || !filePath) return;
    const existing = this.watched.get(conversationId);
    if (existing) {
      existing.refCount += 1;
      existing.filePath = filePath;
      return;
    }

    let initialOffset = 0;
    let initialHash = '';
    let existed = false;
    try {
      if (fs.existsSync(filePath)) {
        existed = true;
        initialOffset = fs.statSync(filePath).size;
        initialHash = this._computeTailHash(filePath, initialOffset);
      }
    } catch {
      initialOffset = 0;
      initialHash = '';
      existed = false;
    }

    const entry = {
      filePath,
      offset: initialOffset,
      tailHash: initialHash,
      existed,
      remainder: '',
      watcher: null,
      refCount: 1,
    };

    this._attachWatcher(conversationId, entry);
    this.watched.set(conversationId, entry);
  }

  unsubscribe(conversationId) {
    const entry = this.watched.get(conversationId);
    if (!entry) return;
    entry.refCount -= 1;
    if (entry.refCount <= 0) {
      try {
        entry.watcher?.close();
      } catch {
        // ignore
      }
      this.watched.delete(conversationId);
    }
  }

  _attachWatcher(conversationId, entry) {
    try {
      if (fs.existsSync(entry.filePath)) {
        entry.watcher = fs.watch(entry.filePath, () => {
          this._readDelta(conversationId, entry);
        });
        entry.watcher.on('error', () => {
          try {
            entry.watcher?.close();
          } catch {
            // ignore
          }
          entry.watcher = null;
        });
      }
    } catch {
      entry.watcher = null;
    }
  }

  _pollAll() {
    for (const [conversationId, entry] of this.watched.entries()) {
      if (!entry.watcher && fs.existsSync(entry.filePath)) {
        this._attachWatcher(conversationId, entry);
      }
      this._readDelta(conversationId, entry);
    }
  }

  nudge(conversationId) {
    const entry = this.watched.get(conversationId);
    if (entry) this._readDelta(conversationId, entry);
  }

  _readDelta(conversationId, entry) {
    try {
      if (!fs.existsSync(entry.filePath)) {
        if (entry.existed) {
          entry.existed = false;
          entry.offset = 0;
          entry.tailHash = '';
          entry.remainder = '';
          if (this.onReplace) this.onReplace(conversationId);
        }
        return;
      }
      entry.existed = true;
      const stat = fs.statSync(entry.filePath);

      // Case 1: File shrank (conversation reverted/truncated on desktop)
      if (stat.size < entry.offset) {
        entry.offset = stat.size;
        entry.remainder = '';
        entry.tailHash = this._computeTailHash(entry.filePath, stat.size);
        if (this.onReplace) {
          this.onReplace(conversationId);
          return;
        }
        entry.offset = 0;
      }

      // Case 2: In-place rewrite/revert followed by same-size or longer write (previous tail bytes changed)
      if (entry.offset > 0 && entry.tailHash) {
        const currentPrefixHash = this._computeTailHash(entry.filePath, entry.offset);
        if (currentPrefixHash && currentPrefixHash !== entry.tailHash) {
          entry.offset = stat.size;
          entry.remainder = '';
          entry.tailHash = this._computeTailHash(entry.filePath, stat.size);
          if (this.onReplace) {
            this.onReplace(conversationId);
            return;
          }
          entry.offset = 0;
        }
      }

      if (stat.size === entry.offset) return;

      const deltaLen = stat.size - entry.offset;
      const buf = Buffer.alloc(deltaLen);
      const fd = fs.openSync(entry.filePath, 'r');
      try {
        fs.readSync(fd, buf, 0, deltaLen, entry.offset);
      } finally {
        fs.closeSync(fd);
      }
      entry.offset = stat.size;
      entry.tailHash = this._computeTailHash(entry.filePath, stat.size);

      const text = entry.remainder + buf.toString('utf8');
      const parts = text.split(/\r?\n/);
      entry.remainder = parts.pop() || '';

      const items = [];
      for (const line of parts) {
        if (!line.trim()) continue;
        try {
          const parsed = JSON.parse(line);
          const item = normalizeTranscriptRecord(parsed, {
            includeToolResults: false,
            mediaManager: this.mediaManager,
          });
          if (item) items.push(item);
        } catch {
          // ignore malformed line
        }
      }
      if (items.length > 0) {
        this.onAppend(conversationId, items);
      }
    } catch {
      // ignore transient read errors
    }
  }

  close() {
    clearInterval(this.pollTimer);
    for (const entry of this.watched.values()) {
      try {
        entry.watcher?.close();
      } catch {
        // ignore
      }
    }
    this.watched.clear();
  }
}
