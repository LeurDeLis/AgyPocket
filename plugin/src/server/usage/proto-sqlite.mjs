/**
 * @fileoverview Zero-dependency read-only Protobuf wire decoder and Antigravity native
 * SQLite (`conversations/<uuid>.db` + `conversation_summaries.db`) trajectory extractor.
 *
 * Uses Node.js built-in `node:sqlite` (DatabaseSync) in read-only mode, compatible with
 * both native ESM execution and esbuild CJS single-file bundling.
 *
 * Derived/adapted from antigravity-usage-monitor (GNU GPL v3):
 * https://github.com/yuhuan2498281558/antigravity-usage-monitor
 */

import fs from 'node:fs';
import { createRequire } from 'node:module';
import path from 'node:path';

export const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const MIN_SPEED_DURATION_SECONDS = 0.5;
const MIN_MEAN_OUTPUT_TOKENS = 50;

const protoUtf8Decoder = typeof TextDecoder === 'function' ? new TextDecoder('utf-8') : null;

const PROTO_STATIC_MODELS = Object.freeze({
  235: 'MODEL_CHAT_20706',
  246: 'MODEL_GOOGLE_GEMINI_2_5_PRO',
  269: 'MODEL_CHAT_23310',
  281: 'MODEL_CLAUDE_4_SONNET',
  282: 'MODEL_CLAUDE_4_SONNET_THINKING',
  290: 'MODEL_CLAUDE_4_OPUS',
  291: 'MODEL_CLAUDE_4_OPUS_THINKING',
  312: 'MODEL_GOOGLE_GEMINI_2_5_FLASH',
  313: 'MODEL_GOOGLE_GEMINI_2_5_FLASH_THINKING',
  327: 'MODEL_GOOGLE_GEMINI_FOR_GOOGLE_2_5_PRO',
  329: 'MODEL_GOOGLE_GEMINI_2_5_FLASH_THINKING_TOOLS',
  330: 'MODEL_GOOGLE_GEMINI_2_5_FLASH_LITE',
  332: 'MODEL_GOOGLE_GEMINI_2_5_FLASH_IMAGE_PREVIEW',
  333: 'MODEL_CLAUDE_4_5_SONNET',
  334: 'MODEL_CLAUDE_4_5_SONNET_THINKING',
  340: 'MODEL_CLAUDE_4_5_HAIKU',
  341: 'MODEL_CLAUDE_4_5_HAIKU_THINKING',
  342: 'MODEL_OPENAI_GPT_OSS_120B_MEDIUM',
});

const PROTO_API_PROVIDERS = Object.freeze({
  1: 'API_PROVIDER_INTERNAL',
  3: 'API_PROVIDER_GOOGLE_VERTEX',
  24: 'API_PROVIDER_GOOGLE_GEMINI',
  26: 'API_PROVIDER_ANTHROPIC_VERTEX',
  30: 'API_PROVIDER_GOOGLE_EVERGREEN',
  31: 'API_PROVIDER_OPENAI_VERTEX',
  32: 'API_PROVIDER_OPENAI_RESPONSES_VERTEX',
});

const PROTO_STEP_STATUSES = Object.freeze({
  1: 'CORTEX_STEP_STATUS_PENDING',
  2: 'CORTEX_STEP_STATUS_RUNNING',
  3: 'CORTEX_STEP_STATUS_DONE',
  4: 'CORTEX_STEP_STATUS_INVALID',
  5: 'CORTEX_STEP_STATUS_CLEARED',
  6: 'CORTEX_STEP_STATUS_CANCELED',
  7: 'CORTEX_STEP_STATUS_ERROR',
  8: 'CORTEX_STEP_STATUS_GENERATING',
  9: 'CORTEX_STEP_STATUS_WAITING',
  11: 'CORTEX_STEP_STATUS_QUEUED',
  12: 'CORTEX_STEP_STATUS_INTERRUPTED',
});

const EXTRA_META_KEYS = new Set([
  'cascade_id',
  'root_cascade_id',
  'parent_cascade_id',
  'last_step_index',
  'model_enum',
  'used_claude',
]);

let cachedDatabaseSync;

export function getNodeSqliteDatabaseSync() {
  if (cachedDatabaseSync !== undefined) return cachedDatabaseSync;
  try {
    // eslint-disable-next-line no-undef
    if (typeof require === 'function') {
      // eslint-disable-next-line no-undef
      const mod = require('node:sqlite');
      if (mod?.DatabaseSync) {
        cachedDatabaseSync = mod.DatabaseSync;
        return cachedDatabaseSync;
      }
    }
  } catch {
    // fall through to createRequire in ESM
  }
  try {
    const req = createRequire(import.meta.url);
    cachedDatabaseSync = req('node:sqlite')?.DatabaseSync || null;
  } catch {
    cachedDatabaseSync = null;
  }
  return cachedDatabaseSync;
}

export function withReadOnlySqliteDb(filePath, fn) {
  const DatabaseSync = getNodeSqliteDatabaseSync();
  if (!DatabaseSync || !filePath || !fs.existsSync(filePath)) return null;
  let db = null;
  try {
    db = new DatabaseSync(filePath, { readOnly: true });
    try {
      db.exec('PRAGMA query_only = ON; PRAGMA busy_timeout = 1200;');
    } catch {
      // ignore pragma failure on read-only handles
    }
    return fn(db);
  } catch {
    return null;
  } finally {
    try {
      db?.close();
    } catch {
      // ignore close error
    }
  }
}

// ---------------------------------------------------------------------------
// Minimal Zero-Dependency Protobuf Wire Primitives
// ---------------------------------------------------------------------------

export function toUint8Array(raw) {
  if (!raw) return null;
  if (raw instanceof Uint8Array) return raw;
  if (ArrayBuffer.isView(raw)) {
    return new Uint8Array(raw.buffer, raw.byteOffset, raw.byteLength);
  }
  if (raw instanceof ArrayBuffer) return new Uint8Array(raw);
  return null;
}

function decodeUtf8Slice(buf, start, end) {
  if (start >= end) return '';
  if (end === start + 1 && buf[start] < 128) return String.fromCharCode(buf[start]);
  if (Buffer.isBuffer(buf) && (!protoUtf8Decoder || buf[start] !== 0xef)) {
    return buf.toString('utf8', start, end);
  }
  if (protoUtf8Decoder) {
    return protoUtf8Decoder.decode(buf.subarray(start, end));
  }
  return Buffer.from(buf.buffer, buf.byteOffset + start, end - start).toString('utf8');
}

export function readProtoVarint(buf, state, limit = buf.length) {
  if (state.off >= limit) return 0n;
  const b0 = buf[state.off];
  if (b0 < 0x80) {
    state.off += 1;
    return BigInt(b0);
  }
  let low = 0;
  let factor = 1;
  for (let i = 0; i < 7 && state.off < limit; i += 1) {
    const byte = buf[state.off++];
    low += (byte & 0x7f) * factor;
    if ((byte & 0x80) === 0) return BigInt(low);
    factor *= 128;
  }
  let result = BigInt(low);
  let shift = 49n;
  for (let i = 7; i < 10 && state.off < limit; i += 1) {
    const byte = buf[state.off++];
    result |= BigInt(byte & 0x7f) << shift;
    if ((byte & 0x80) === 0) return BigInt.asUintN(64, result);
    shift += 7n;
  }
  while (state.off < limit && (buf[state.off++] & 0x80) !== 0) {
    // drain overlong varint
  }
  return BigInt.asUintN(64, result);
}

export function readProtoUint32(buf, state, limit = buf.length) {
  let result = 0;
  let shift = 0;
  while (state.off < limit) {
    const byte = buf[state.off++];
    result |= (byte & 0x7f) << shift;
    if ((byte & 0x80) === 0) return result >>> 0;
    shift += 7;
    if (shift >= 32) {
      while (state.off < limit && (buf[state.off++] & 0x80) !== 0) {
        // drain high continuation bytes
      }
      break;
    }
  }
  return result >>> 0;
}

export function readSubEnd(buf, state, limit = buf.length) {
  const len = readProtoUint32(buf, state, limit);
  return Math.min(limit, state.off + len);
}

export function readProtoString(buf, state, limit = buf.length) {
  const end = readSubEnd(buf, state, limit);
  const str = decodeUtf8Slice(buf, state.off, end);
  state.off = end;
  return str;
}

export function skipProtoField(buf, state, wireType, limit = buf.length) {
  if (wireType === 0) {
    while (state.off < limit && (buf[state.off++] & 0x80) !== 0) {
      // skip varint
    }
  } else if (wireType === 1) {
    state.off = Math.min(limit, state.off + 8);
  } else if (wireType === 2) {
    state.off = readSubEnd(buf, state, limit);
  } else if (wireType === 5) {
    state.off = Math.min(limit, state.off + 4);
  } else if (wireType === 3) {
    while (state.off < limit) {
      const innerTag = readProtoUint32(buf, state, limit);
      const innerWt = innerTag & 7;
      if (innerWt === 4) break;
      skipProtoField(buf, state, innerWt, limit);
    }
  } else if (wireType !== 4) {
    state.off = limit;
  }
}

export function decodeProtoTimestampSlice(buf, state, end) {
  let seconds = 0n;
  let nanos = 0;
  while (state.off < end) {
    const tag = readProtoUint32(buf, state, end);
    const fn = tag >>> 3;
    const wt = tag & 7;
    if (fn === 1 && wt === 0) {
      seconds = BigInt.asIntN(64, readProtoVarint(buf, state, end));
    } else if (fn === 2 && wt === 0) {
      nanos = readProtoUint32(buf, state, end) | 0;
    } else {
      skipProtoField(buf, state, wt, end);
    }
  }
  state.off = end;
  if (seconds <= 0n || seconds > 253402300799n) return '';
  const baseIso = new Date(Number(seconds) * 1000).toISOString().slice(0, 19);
  if (nanos > 0 && nanos < 1_000_000_000) {
    const frac = String(nanos).padStart(9, '0').replace(/0+$/, '');
    return frac ? `${baseIso}.${frac}Z` : `${baseIso}Z`;
  }
  return `${baseIso}Z`;
}

export function decodeProtoDurationSlice(buf, state, end) {
  let seconds = 0n;
  let nanos = 0n;
  while (state.off < end) {
    const tag = readProtoUint32(buf, state, end);
    const fn = tag >>> 3;
    const wt = tag & 7;
    if (fn === 1 && wt === 0) {
      seconds = BigInt.asIntN(64, readProtoVarint(buf, state, end));
    } else if (fn === 2 && wt === 0) {
      nanos = BigInt.asIntN(32, readProtoVarint(buf, state, end));
    } else {
      skipProtoField(buf, state, wt, end);
    }
  }
  state.off = end;
  const totalNs = seconds * 1_000_000_000n + nanos;
  if (totalNs < 0n) return null;
  return Number(totalNs) / 1e9;
}

function decodeProtoMapStringEntry(buf, state, end, keys = null) {
  let key = '';
  let start = 0;
  let stop = 0;
  while (state.off < end) {
    const tag = readProtoUint32(buf, state, end);
    const fn = tag >>> 3;
    const wt = tag & 7;
    if (fn === 1 && wt === 2) {
      key = readProtoString(buf, state, end);
    } else if (fn === 2 && wt === 2) {
      stop = readSubEnd(buf, state, end);
      start = state.off;
      state.off = stop;
    } else {
      skipProtoField(buf, state, wt, end);
    }
  }
  state.off = end;
  return [key, !keys || keys.has(key) ? decodeUtf8Slice(buf, start, stop) : ''];
}

export function unescapePbtxtString(raw) {
  if (typeof raw !== 'string' || !raw) return '';
  if (!raw.includes('\\')) return raw;
  const bytes = [];
  for (let i = 0; i < raw.length; i += 1) {
    const ch = raw[i];
    if (ch !== '\\' || i + 1 >= raw.length) {
      for (const b of Buffer.from(ch, 'utf8')) bytes.push(b);
      continue;
    }
    const next = raw[++i];
    if (next >= '0' && next <= '7') {
      let oct = next;
      if (i + 1 < raw.length && raw[i + 1] >= '0' && raw[i + 1] <= '7') oct += raw[++i];
      if (i + 1 < raw.length && raw[i + 1] >= '0' && raw[i + 1] <= '7') oct += raw[++i];
      bytes.push(parseInt(oct, 8) & 0xff);
    } else if ((next === 'x' || next === 'X') && i + 2 < raw.length) {
      const hex = raw.slice(i + 1, i + 3);
      if (/^[0-9a-fA-F]{2}$/.test(hex)) {
        bytes.push(parseInt(hex, 16));
        i += 2;
      } else {
        bytes.push(next.charCodeAt(0));
      }
    } else if (next === 'n') {
      bytes.push(0x0a);
    } else if (next === 'r') {
      bytes.push(0x0d);
    } else if (next === 't') {
      bytes.push(0x09);
    } else {
      for (const b of Buffer.from(next, 'utf8')) bytes.push(b);
    }
  }
  return Buffer.from(bytes).toString('utf8');
}

// ---------------------------------------------------------------------------
// Antigravity Protobuf Message Decoders
// ---------------------------------------------------------------------------

function decodeProtoModelEnumInt(val) {
  const n = Math.trunc(Number(val));
  if (!Number.isFinite(n) || n <= 0) return '';
  if (n >= 1000 && n < 100000) return `MODEL_PLACEHOLDER_M${n - 1000}`;
  return PROTO_STATIC_MODELS[n] || '';
}

function decodeProtoModelUsageSlice(buf, state, end) {
  const usage = {
    model: '',
    inputTokens: 0,
    outputTokens: 0,
    cacheReadTokens: 0,
    thinkingOutputTokens: null,
    responseOutputTokens: null,
    apiProvider: '',
  };
  while (state.off < end) {
    const tag = readProtoUint32(buf, state, end);
    const fn = tag >>> 3;
    const wt = tag & 7;
    if (fn === 1 && wt === 0) {
      const m = decodeProtoModelEnumInt(readProtoVarint(buf, state, end));
      if (m) usage.model = m;
    } else if (fn === 1 && wt === 2) {
      const m = readProtoString(buf, state, end).trim();
      if (m) usage.model = m;
    } else if (fn === 2 && wt === 0) {
      usage.inputTokens = Number(BigInt.asUintN(64, readProtoVarint(buf, state, end)));
    } else if (fn === 3 && wt === 0) {
      usage.outputTokens = Number(BigInt.asUintN(64, readProtoVarint(buf, state, end)));
    } else if (fn === 5 && wt === 0) {
      usage.cacheReadTokens = Number(BigInt.asUintN(64, readProtoVarint(buf, state, end)));
    } else if (fn === 6 && wt === 0) {
      usage.apiProvider = PROTO_API_PROVIDERS[readProtoUint32(buf, state, end)] || '';
    } else if (fn === 9 && wt === 0) {
      usage.thinkingOutputTokens = Number(BigInt.asUintN(64, readProtoVarint(buf, state, end)));
    } else if (fn === 10 && wt === 0) {
      usage.responseOutputTokens = Number(BigInt.asUintN(64, readProtoVarint(buf, state, end)));
    } else {
      skipProtoField(buf, state, wt, end);
    }
  }
  state.off = end;
  return usage;
}

function decodeProtoContextWindowMetaSlice(buf, state, end) {
  let estimatedTokensUsed = 0;
  let maxContextTokens = 0;
  let breakdownTotal = 0;
  while (state.off < end) {
    const tag = readProtoUint32(buf, state, end);
    const fn = tag >>> 3;
    const wt = tag & 7;
    if (fn === 1 && wt === 0) {
      estimatedTokensUsed = readProtoUint32(buf, state, end) | 0;
    } else if (fn === 4 && wt === 0) {
      maxContextTokens = readProtoUint32(buf, state, end) | 0;
    } else if (fn === 3 && wt === 2) {
      const tbEnd = readSubEnd(buf, state, end);
      while (state.off < tbEnd) {
        const tbTag = readProtoUint32(buf, state, tbEnd);
        if ((tbTag >>> 3) === 2 && (tbTag & 7) === 0) {
          breakdownTotal = readProtoUint32(buf, state, tbEnd) | 0;
        } else {
          skipProtoField(buf, state, tbTag & 7, tbEnd);
        }
      }
      state.off = tbEnd;
    } else {
      skipProtoField(buf, state, wt, end);
    }
  }
  state.off = end;
  return {
    estimatedTokensUsed: estimatedTokensUsed > 0 ? estimatedTokensUsed : breakdownTotal,
    maxContextTokens,
  };
}

function decodeProtoChatModelMetaSlice(buf, state, end) {
  let model = '';
  let usage = null;
  let contextWindow = null;
  let timeToFirstTokenSec = null;
  let streamingDurationSec = null;
  let responseModel = '';
  let modelDisplayName = '';
  const extraMeta = {};

  while (state.off < end) {
    const tag = readProtoUint32(buf, state, end);
    const fn = tag >>> 3;
    const wt = tag & 7;
    if (fn === 3 && wt === 0) {
      const m = decodeProtoModelEnumInt(readProtoVarint(buf, state, end));
      if (m && !model) model = m;
    } else if (fn === 4 && wt === 2) {
      usage = decodeProtoModelUsageSlice(buf, state, readSubEnd(buf, state, end));
    } else if (fn === 9 && wt === 2) {
      const csEnd = readSubEnd(buf, state, end);
      while (state.off < csEnd) {
        const csTag = readProtoUint32(buf, state, csEnd);
        if ((csTag >>> 3) === 10 && (csTag & 7) === 2) {
          contextWindow = decodeProtoContextWindowMetaSlice(buf, state, readSubEnd(buf, state, csEnd));
        } else {
          skipProtoField(buf, state, csTag & 7, csEnd);
        }
      }
      state.off = csEnd;
    } else if (fn === 11 && wt === 2) {
      timeToFirstTokenSec = decodeProtoDurationSlice(buf, state, readSubEnd(buf, state, end));
    } else if (fn === 12 && wt === 2) {
      streamingDurationSec = decodeProtoDurationSlice(buf, state, readSubEnd(buf, state, end));
    } else if (fn === 19 && wt === 2) {
      responseModel = readProtoString(buf, state, end).trim();
    } else if (fn === 20 && wt === 2) {
      const [k, v] = decodeProtoMapStringEntry(buf, state, readSubEnd(buf, state, end), EXTRA_META_KEYS);
      if (k && v) extraMeta[k] = v;
    } else if (fn === 21 && wt === 2) {
      modelDisplayName = readProtoString(buf, state, end).trim();
    } else {
      skipProtoField(buf, state, wt, end);
    }
  }
  state.off = end;

  if (extraMeta.model_enum) {
    const cleanEnum = extraMeta.model_enum.trim();
    if (cleanEnum && !/^MODEL_(?:UNSPECIFIED|UNKNOWN)$/i.test(cleanEnum) && cleanEnum !== '0') {
      model = cleanEnum;
      if (usage && !usage.model) usage.model = model;
    }
  }
  if (extraMeta.used_claude === 'true' && usage && !usage.apiProvider) {
    usage.apiProvider = 'API_PROVIDER_ANTHROPIC';
  }

  return {
    chatModel: {
      model,
      usage,
      contextWindow,
      timeToFirstTokenSec,
      streamingDurationSec,
      responseModel,
      modelDisplayName,
    },
    extraMeta,
  };
}

function decodeProtoGeneratorMeta(rawBlob) {
  const buf = toUint8Array(rawBlob);
  if (!buf || buf.length === 0) return null;
  const state = { off: 0 };
  const end = buf.length;
  const stepIndices = [];
  let chatDecoded = null;

  while (state.off < end) {
    const tag = readProtoUint32(buf, state, end);
    const fn = tag >>> 3;
    const wt = tag & 7;
    if (fn === 2 && wt === 0) {
      stepIndices.push(readProtoUint32(buf, state, end));
    } else if (fn === 2 && wt === 2) {
      const pEnd = readSubEnd(buf, state, end);
      while (state.off < pEnd) {
        stepIndices.push(readProtoUint32(buf, state, pEnd));
      }
      state.off = pEnd;
    } else if (fn === 1 && wt === 2) {
      chatDecoded = decodeProtoChatModelMetaSlice(buf, state, readSubEnd(buf, state, end));
    } else {
      skipProtoField(buf, state, wt, end);
    }
  }
  if (!chatDecoded) return null;
  return {
    stepIndices,
    chatModel: chatDecoded.chatModel,
    extraMeta: chatDecoded.extraMeta || {},
  };
}

function decodeProtoTrajectoryMetadata(rawBlob) {
  const buf = toUint8Array(rawBlob);
  const out = { parentConversationId: '', rootConversationId: '', hasSubagentSpec: false };
  if (!buf || buf.length === 0) return out;
  const state = { off: 0 };
  const end = buf.length;
  while (state.off < end) {
    const tag = readProtoUint32(buf, state, end);
    const fn = tag >>> 3;
    const wt = tag & 7;
    if (fn === 5 && wt === 2) {
      out.parentConversationId = readProtoString(buf, state, end).trim().toLowerCase();
    } else if (fn === 6 && wt === 2) {
      out.rootConversationId = readProtoString(buf, state, end).trim().toLowerCase();
    } else if (fn === 8 && wt === 2) {
      const sEnd = readSubEnd(buf, state, end);
      if (sEnd > state.off) out.hasSubagentSpec = true;
      state.off = sEnd;
    } else {
      skipProtoField(buf, state, wt, end);
    }
  }
  return out;
}

function decodeProtoStepMeta(rawBlob, fallbackIdx) {
  const buf = toUint8Array(rawBlob);
  if (!buf || buf.length === 0) {
    return { stepIndex: fallbackIdx, originCascadeId: '' };
  }
  const state = { off: 0 };
  const end = buf.length;
  let createdAt = '';
  let viewableAt = '';
  let finishedGeneratingAt = '';
  let completedAt = '';
  let startedAt = '';
  let modelUsage = null;
  let generatorModel = '';
  let stepIndex = fallbackIdx;
  let sawStepIndex = false;
  let originCascadeId = '';

  while (state.off < end) {
    const tag = readProtoUint32(buf, state, end);
    const fn = tag >>> 3;
    const wt = tag & 7;
    if (fn === 1 && wt === 2) {
      createdAt = decodeProtoTimestampSlice(buf, state, readSubEnd(buf, state, end));
    } else if (fn === 6 && wt === 2) {
      viewableAt = decodeProtoTimestampSlice(buf, state, readSubEnd(buf, state, end));
    } else if (fn === 7 && wt === 2) {
      finishedGeneratingAt = decodeProtoTimestampSlice(buf, state, readSubEnd(buf, state, end));
    } else if (fn === 8 && wt === 2) {
      completedAt = decodeProtoTimestampSlice(buf, state, readSubEnd(buf, state, end));
    } else if (fn === 9 && wt === 2) {
      modelUsage = decodeProtoModelUsageSlice(buf, state, readSubEnd(buf, state, end));
    } else if (fn === 11 && wt === 0) {
      generatorModel = decodeProtoModelEnumInt(readProtoVarint(buf, state, end));
    } else if (fn === 20 && wt === 2) {
      const siEnd = readSubEnd(buf, state, end);
      while (state.off < siEnd) {
        const siTag = readProtoUint32(buf, state, siEnd);
        const siFn = siTag >>> 3;
        const siWt = siTag & 7;
        if (siFn === 2 && siWt === 0) {
          stepIndex = readProtoUint32(buf, state, siEnd);
          sawStepIndex = true;
        } else if (siFn === 4 && siWt === 2) {
          originCascadeId = readProtoString(buf, state, siEnd).trim().toLowerCase();
        } else {
          skipProtoField(buf, state, siWt, siEnd);
        }
      }
      state.off = siEnd;
    } else if (fn === 32 && wt === 2) {
      startedAt = decodeProtoTimestampSlice(buf, state, readSubEnd(buf, state, end));
    } else {
      skipProtoField(buf, state, wt, end);
    }
  }

  return {
    createdAt,
    viewableAt,
    finishedGeneratingAt,
    completedAt: completedAt || (startedAt && !finishedGeneratingAt ? startedAt : ''),
    generatorModel,
    modelUsage,
    stepIndex: sawStepIndex ? stepIndex : fallbackIdx,
    originCascadeId,
  };
}

function timestampNs(value) {
  if (typeof value !== 'string' || !value) return null;
  const match = value.match(/^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.(\d{1,9}))?(Z|[+-]\d{2}:\d{2})$/);
  if (!match) return null;
  const ms = Date.parse(match[1] + match[3]);
  if (!Number.isFinite(ms)) return null;
  const nanosPart = BigInt((match[2] || '').padEnd(9, '0'));
  return BigInt(ms) * 1_000_000n + nanosPart;
}

function requestDurationSec(startIso, endIso) {
  const s = timestampNs(startIso);
  const e = timestampNs(endIso);
  if (s === null || e === null || s <= 0n || e < s) return null;
  return Number(e - s) / 1e9;
}

function parseIsoMs(value) {
  if (typeof value !== 'string' || !value) return 0;
  const ms = Date.parse(value);
  return Number.isFinite(ms) ? ms : 0;
}

function isValidModelValue(v) {
  if (typeof v !== 'string') return false;
  const s = v.trim();
  if (!s) return false;
  return !/^(?:MODEL_(?:UNSPECIFIED|UNKNOWN)|unknown|0)$/i.test(s);
}

/**
 * Decode a single Antigravity conversation SQLite file (`conversations/<uuid>.db`)
 * into compact model-usage step records, filtering foreign cloned fork steps.
 */
export function decodeLocalConversationDb(dbFilePath, { cascadeId = '' } = {}) {
  let normCid = String(cascadeId || '').trim().toLowerCase();
  if (!normCid) {
    const stem = path.basename(dbFilePath).replace(/\.db$/i, '').trim().toLowerCase();
    if (UUID_RE.test(stem)) normCid = stem;
  }

  return withReadOnlySqliteDb(dbFilePath, (db) => {
    let trajectoryType = 0;
    try {
      const metaRow = db.prepare('SELECT cascade_id, trajectory_type FROM trajectory_meta LIMIT 1').get();
      if (!normCid && metaRow?.cascade_id) normCid = String(metaRow.cascade_id).trim().toLowerCase();
      trajectoryType = Number(metaRow?.trajectory_type || 0);
    } catch {
      // ignore missing trajectory_meta table
    }
    const isSideQuestion = trajectoryType === 22;

    let trajMeta = { parentConversationId: '', rootConversationId: '', hasSubagentSpec: false };
    try {
      const blobRow = db.prepare("SELECT data FROM trajectory_metadata_blob WHERE id = 'main' LIMIT 1").get();
      if (blobRow?.data) trajMeta = decodeProtoTrajectoryMetadata(blobRow.data);
    } catch {
      // ignore missing trajectory_metadata_blob table
    }

    let rootConversationId = trajMeta.rootConversationId;
    let parentConversationId = trajMeta.parentConversationId;

    const genByStep = new Map();
    try {
      for (const row of db.prepare('SELECT idx, data FROM gen_metadata ORDER BY idx ASC').iterate()) {
        if (!row?.data) continue;
        let decoded = null;
        try {
          decoded = decodeProtoGeneratorMeta(row.data);
        } catch {
          continue;
        }
        if (!decoded) continue;
        const gmCid = String(decoded.extraMeta?.cascade_id || '').trim().toLowerCase();
        if (gmCid && normCid && gmCid !== normCid) continue;
        if (!rootConversationId && decoded.extraMeta?.root_cascade_id) {
          rootConversationId = String(decoded.extraMeta.root_cascade_id).trim().toLowerCase();
        }
        if (!parentConversationId && decoded.extraMeta?.parent_cascade_id) {
          parentConversationId = String(decoded.extraMeta.parent_cascade_id).trim().toLowerCase();
        }
        for (const sIdx of decoded.stepIndices) {
          genByStep.set(Number(sIdx), decoded.chatModel);
        }
      }
    } catch {
      // ignore missing gen_metadata table
    }

    const steps = [];
    let latestStepMs = 0;
    try {
      for (const row of db.prepare('SELECT idx, step_type, status, metadata FROM steps ORDER BY idx ASC').iterate()) {
        const idx = Number.isFinite(Number(row?.idx)) ? Number(row.idx) : steps.length;
        const stepTypeNum = Number(row?.step_type || 0);
        const statusStr = PROTO_STEP_STATUSES[Number(row?.status || 0)] || 'CORTEX_STEP_STATUS_DONE';
        const meta = row?.metadata && row.metadata.byteLength > 0
          ? decodeProtoStepMeta(row.metadata, idx)
          : { stepIndex: idx, originCascadeId: '' };

        if (meta.originCascadeId && normCid && meta.originCascadeId !== normCid) {
          continue;
        }
        const chat = genByStep.get(idx) || genByStep.get(meta.stepIndex) || null;
        // Only count steps carrying their own metadata.modelUsage; tool steps that merely
        // appear in a shared gen_metadata.stepIndices must NOT inherit chat.usage (prevents 3-4x overcounting).
        const usage = meta.modelUsage || null;
        if (!usage) continue;

        const inputTokens = Math.max(0, Math.floor(Number(usage.inputTokens || 0)));
        const cacheReadTokens = Math.max(0, Math.floor(Number(usage.cacheReadTokens || 0)));
        const outputTokens = Math.max(0, Math.floor(Number(usage.outputTokens || 0)));
        if (inputTokens + cacheReadTokens + outputTokens <= 0) continue;

        const rawThink = usage.thinkingOutputTokens ?? chat?.usage?.thinkingOutputTokens ?? null;
        const rawResp = usage.responseOutputTokens ?? chat?.usage?.responseOutputTokens ?? null;
        const thinkingTokens = rawThink !== null
          ? (rawResp !== null ? Math.max(0, Math.floor(rawThink)) : Math.min(outputTokens, Math.max(0, Math.floor(rawThink))))
          : 0;
        const responseTokens = rawResp !== null
          ? Math.max(0, Math.floor(rawResp))
          : Math.max(0, outputTokens - thinkingTokens);

        const isCompactionStep = stepTypeNum === 23; // CORTEX_STEP_TYPE_CHECKPOINT
        const isCleared = statusStr === 'CORTEX_STEP_STATUS_CLEARED';
        const measuredDur = requestDurationSec(
          meta.createdAt,
          meta.finishedGeneratingAt || (isCleared ? '' : meta.completedAt),
        );
        const explicitlyIncomplete = Boolean(
          statusStr && statusStr !== 'CORTEX_STEP_STATUS_DONE' && !isCleared,
        );
        const totalDurationSec = !explicitlyIncomplete && measuredDur !== null ? measuredDur : null;
        const ttftSec = typeof chat?.timeToFirstTokenSec === 'number' && Number.isFinite(chat.timeToFirstTokenSec)
          ? chat.timeToFirstTokenSec
          : null;

        let totalTokPerSec = null;
        const badStatus =
          statusStr === 'CORTEX_STEP_STATUS_CANCELED' ||
          statusStr === 'CORTEX_STEP_STATUS_ERROR' ||
          statusStr === 'CORTEX_STEP_STATUS_INTERRUPTED';
        if (
          !badStatus &&
          totalDurationSec !== null &&
          totalDurationSec >= MIN_SPEED_DURATION_SECONDS &&
          outputTokens > 0 &&
          (ttftSec === null || ttftSec <= totalDurationSec + 0.01)
        ) {
          totalTokPerSec = outputTokens / totalDurationSec;
        }
        const speedSampleEligible =
          totalTokPerSec !== null && outputTokens >= MIN_MEAN_OUTPUT_TOKENS && !isCompactionStep;

        const modelKey = [
          usage.model,
          chat?.usage?.model,
          chat?.model,
          meta.generatorModel,
          chat?.responseModel,
        ].find(isValidModelValue) || 'unknown';

        const createdAtMs = Math.floor(parseIsoMs(meta.createdAt || meta.completedAt || meta.finishedGeneratingAt));
        if (createdAtMs > latestStepMs) latestStepMs = createdAtMs;

        const cw = chat?.contextWindow || null;
        const estimatedContextTokens = Number(cw?.estimatedTokensUsed || 0);
        const reportedContextLimitTokens = Number(cw?.maxContextTokens || 0);

        steps.push({
          stepIndex: meta.stepIndex,
          isCompactionStep,
          isImageGenStep: stepTypeNum === 91,
          modelKey: String(modelKey).trim(),
          responseModel: String(chat?.responseModel || '').trim(),
          modelDisplayName: String(chat?.modelDisplayName || '').trim(),
          apiProvider: String(usage.apiProvider || chat?.usage?.apiProvider || '').trim(),
          createdAtMs,
          inputTokens,
          cacheReadTokens,
          outputTokens,
          thinkingTokens,
          responseTokens,
          estimatedContextTokens,
          reportedContextLimitTokens,
          maxContextBudgetTokens: reportedContextLimitTokens > 0 ? reportedContextLimitTokens : 256000,
          ttftSec,
          totalDurationSec,
          totalTokPerSec,
          speedSampleEligible,
        });
      }
    } catch {
      // ignore unreadable steps table
    }

    // Infer compaction step models from neighbor steps when omitted by host
    for (let i = 0; i < steps.length; i += 1) {
      if (!steps[i].isCompactionStep || steps[i].modelKey !== 'unknown') continue;
      for (let d = 1; d < steps.length; d += 1) {
        const prev = i - d >= 0 ? steps[i - d] : null;
        const next = i + d < steps.length ? steps[i + d] : null;
        const donor = (prev && prev.modelKey !== 'unknown' && prev) || (next && next.modelKey !== 'unknown' && next);
        if (donor) {
          steps[i].modelKey = donor.modelKey;
          steps[i].responseModel = donor.responseModel;
          steps[i].modelDisplayName = donor.modelDisplayName;
          steps[i].apiProvider = donor.apiProvider;
          break;
        }
      }
    }

    return {
      cascadeId: normCid,
      isSideQuestion,
      parentConversationId: isSideQuestion ? '' : parentConversationId,
      rootConversationId: isSideQuestion ? '' : rootConversationId,
      hasSubagentSpec: trajMeta.hasSubagentSpec,
      latestStepMs,
      steps,
    };
  });
}

function decodeFileUri(uri) {
  let s = String(uri || '').trim();
  if (!s) return '';
  if (s.startsWith('file:///')) {
    s = s.slice('file:///'.length);
    try {
      s = decodeURIComponent(s);
    } catch {
      // keep raw
    }
    if (/^\/[a-zA-Z]:/.test(s)) s = s.slice(1);
  }
  return s.replace(/\\/g, '/').replace(/\/+$/, '');
}

/**
 * Read lightweight summary metadata (title, workspacePath, parentConversationId, running flag)
 * from a product directory's `conversation_summaries.db` and `annotations/*.pbtxt`.
 */
export function readProductSummaryIndex(productDir) {
  const map = new Map();
  if (!productDir || !fs.existsSync(productDir)) return map;

  const dbPath = path.join(productDir, 'conversation_summaries.db');
  if (fs.existsSync(dbPath)) {
    withReadOnlySqliteDb(dbPath, (db) => {
      try {
        const colRows = db.prepare('PRAGMA table_info(conversation_summaries)').all();
        const cols = new Set(colRows.map((c) => String(c.name || '').toLowerCase()));
        const selWs = cols.has('workspace_uris') ? 'workspace_uris' : "'[]' AS workspace_uris";
        const selParent = cols.has('parent_conversation_id') ? 'parent_conversation_id' : "'' AS parent_conversation_id";
        const selNesting = cols.has('nesting_depth') ? 'nesting_depth' : '0 AS nesting_depth';
        const selNotIdle = cols.has('not_fully_idle') ? 'not_fully_idle' : '0 AS not_fully_idle';
        const selArchived = cols.has('archived') ? 'archived' : '0 AS archived';
        const selStatus = cols.has('status') ? 'status' : "'' AS status";
        const selLastMod = cols.has('last_modified_time') ? 'last_modified_time' : "'' AS last_modified_time";

        const rows = db
          .prepare(
            `SELECT conversation_id, title, ${selWs}, ${selParent}, ${selNesting}, ${selNotIdle}, ${selArchived}, ${selStatus}, ${selLastMod} FROM conversation_summaries`,
          )
          .all();

        for (const r of rows || []) {
          const cid = String(r.conversation_id || '').trim().toLowerCase();
          if (!UUID_RE.test(cid)) continue;
          let workspacePath = '';
          try {
            const arr = JSON.parse(String(r.workspace_uris || '[]'));
            if (Array.isArray(arr) && arr[0]) workspacePath = decodeFileUri(arr[0]);
          } catch {
            // ignore
          }
          const rawTs = String(r.last_modified_time || '').trim();
          const lastModifiedMs = rawTs ? Date.parse(rawTs.includes('T') ? rawTs : rawTs.replace(' ', 'T')) || 0 : 0;
          const statusUpper = String(r.status || '').toUpperCase();
          map.set(cid, {
            title: String(r.title || '').trim(),
            workspacePath,
            workspaceName: workspacePath ? path.basename(workspacePath) : '',
            parentConversationId: String(r.parent_conversation_id || '').trim().toLowerCase(),
            nestingDepth: Number(r.nesting_depth || 0),
            archived: Boolean(r.archived === 1 || r.archived === true),
            isRunning: statusUpper.includes('RUNNING') || r.not_fully_idle === 1,
            lastModifiedMs,
          });
        }
      } catch {
        // ignore schema differences
      }
    });
  }

  // Fill missing titles from annotations/*.pbtxt
  const annDir = path.join(productDir, 'annotations');
  if (fs.existsSync(annDir)) {
    try {
      for (const name of fs.readdirSync(annDir)) {
        if (!name.endsWith('.pbtxt')) continue;
        const cid = name.slice(0, -6).toLowerCase();
        if (!UUID_RE.test(cid)) continue;
        const existing = map.get(cid);
        if (existing?.title) continue;
        try {
          const txt = fs.readFileSync(path.join(annDir, name), 'utf8');
          const m = txt.match(/\btitle\s*:\s*"((?:[^"\\]|\\.)*)"/);
          if (m?.[1]) {
            const title = unescapePbtxtString(m[1]).trim();
            if (title) {
              map.set(cid, {
                ...(existing || {}),
                title,
              });
            }
          }
        } catch {
          // ignore
        }
      }
    } catch {
      // ignore
    }
  }

  return map;
}
