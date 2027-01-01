/**
 * LAN Private-Network Validation, URL Normalization & QR Pairing Payload Parser
 * Default AgyPocket bridge port: 18766 (supports any valid LAN port 1..65535).
 */

export const DEFAULT_LAN_PORT: number = 18766;

export class ParsedPairing {
  baseUrl: string = '';
  token: string = '';
  host: string = '';
  port: number = DEFAULT_LAN_PORT;
  isPrivateLan: boolean = false;

  constructor(
    baseUrl: string,
    token: string,
    host: string,
    port: number,
    isPrivateLan: boolean,
  ) {
    this.baseUrl = baseUrl;
    this.token = token;
    this.host = host;
    this.port = port;
    this.isPrivateLan = isPrivateLan;
  }
}

export class PairingUrlParser {
  /**
   * Validates private LAN / loopback / Tailscale CGNAT / local mDNS hostnames:
   * - localhost, ::1
   * - 127.0.0.0/8
   * - 10.0.0.0/8
   * - 172.16.0.0/12
   * - 192.168.0.0/16
   * - 100.64.0.0/10 (Tailscale / CGNAT)
   * - IPv6 link-local / ULA (fe80:, fc.., fd..)
   * - *.local mDNS LAN hostnames
   */
  static isPrivateLanHost(rawHost: string): boolean {
    let host = rawHost.trim().toLowerCase();
    if (host.length === 0) {
      return false;
    }
    if (host.startsWith('[') && host.endsWith(']')) {
      host = host.slice(1, host.length - 1);
    }
    if (host === 'localhost' || host === '::1') {
      return true;
    }
    if (host.endsWith('.local') && host.length > 6) {
      return true;
    }
    if (host.startsWith('::ffff:')) {
      host = host.slice(7);
    }
    if (host.startsWith('fe80:') || host.startsWith('fc') || host.startsWith('fd')) {
      return host.indexOf(':') >= 0;
    }

    const parts = host.split('.');
    if (parts.length !== 4) {
      return false;
    }
    const nums: number[] = [];
    for (let i = 0; i < 4; i++) {
      const seg = parts[i];
      if (!/^\d{1,3}$/.test(seg)) {
        return false;
      }
      const n = Number(seg);
      if (isNaN(n) || n < 0 || n > 255) {
        return false;
      }
      nums.push(n);
    }
    const a = nums[0];
    const b = nums[1];
    if (a === 127) {
      return true;
    }
    if (a === 10) {
      return true;
    }
    if (a === 172 && b >= 16 && b <= 31) {
      return true;
    }
    if (a === 192 && b === 168) {
      return true;
    }
    if (a === 100 && b >= 64 && b <= 127) {
      return true;
    }
    return false;
  }

  /**
   * Parses QR payloads or manually entered LAN URLs such as:
   * - `http://192.168.1.5:18766/#token=abc123`
   * - `http://192.168.1.5:18765/?token=abc123`
   * - `192.168.1.5:18766`
   * - `192.168.1.5` (defaults to port 18766)
   */
  static parsePairingPayload(raw: string): ParsedPairing | null {
    const trimmed = raw.trim();
    if (trimmed.length === 0) {
      return null;
    }

    const hasExplicitScheme =
      trimmed.toLowerCase().startsWith('http://') || trimmed.toLowerCase().startsWith('https://');
    const normalizedInput = hasExplicitScheme ? trimmed : `http://${trimmed}`;

    const schemeIdx = normalizedInput.indexOf('://');
    if (schemeIdx <= 0) {
      return null;
    }
    const scheme = normalizedInput.slice(0, schemeIdx).toLowerCase();
    if (scheme !== 'http' && scheme !== 'https') {
      return null;
    }

    const rest = normalizedInput.slice(schemeIdx + 3);
    let hashPart = '';
    let beforeHash = rest;
    const hashIdx = rest.indexOf('#');
    if (hashIdx >= 0) {
      hashPart = rest.slice(hashIdx + 1);
      beforeHash = rest.slice(0, hashIdx);
    }

    let queryPart = '';
    let beforeQuery = beforeHash;
    const queryIdx = beforeHash.indexOf('?');
    if (queryIdx >= 0) {
      queryPart = beforeHash.slice(queryIdx + 1);
      beforeQuery = beforeHash.slice(0, queryIdx);
    }

    const slashIdx = beforeQuery.indexOf('/');
    const authority = slashIdx >= 0 ? beforeQuery.slice(0, slashIdx) : beforeQuery;
    if (authority.length === 0) {
      return null;
    }

    let host = '';
    let portStr = '';
    if (authority.startsWith('[')) {
      const closeBracket = authority.indexOf(']');
      if (closeBracket <= 1) {
        return null;
      }
      host = authority.slice(0, closeBracket + 1);
      const afterBracket = authority.slice(closeBracket + 1);
      if (afterBracket.startsWith(':')) {
        portStr = afterBracket.slice(1);
      } else if (afterBracket.length > 0) {
        return null;
      }
    } else {
      const colonIdx = authority.lastIndexOf(':');
      if (colonIdx > 0) {
        host = authority.slice(0, colonIdx);
        portStr = authority.slice(colonIdx + 1);
      } else {
        host = authority;
      }
    }

    host = host.trim();
    if (host.length === 0 || /\s/.test(host)) {
      return null;
    }

    let port = DEFAULT_LAN_PORT;
    if (portStr.length > 0) {
      if (!/^\d{1,5}$/.test(portStr)) {
        return null;
      }
      const parsedPort = Number(portStr);
      if (isNaN(parsedPort) || parsedPort < 1 || parsedPort > 65535) {
        return null;
      }
      port = parsedPort;
    } else if (scheme === 'https') {
      port = 443;
    } else if (hasExplicitScheme) {
      // Explicit http://192.168.1.5 without port: default to bridge port 18766
      port = DEFAULT_LAN_PORT;
    }

    const isDefaultHttpPort = (scheme === 'http' && port === 80) || (scheme === 'https' && port === 443);
    const baseUrl = isDefaultHttpPort ? `${scheme}://${host}` : `${scheme}://${host}:${port}`;

    const fragmentToken = PairingUrlParser.extractToken(hashPart);
    const queryToken = PairingUrlParser.extractToken(queryPart);
    const token = fragmentToken.length > 0 ? fragmentToken : queryToken;
    const isPrivate = PairingUrlParser.isPrivateLanHost(host);

    return new ParsedPairing(baseUrl, token, host, port, isPrivate);
  }

  static normalizeServerUrl(raw: string): string | null {
    const parsed = PairingUrlParser.parsePairingPayload(raw);
    if (parsed === null || !parsed.isPrivateLan) {
      return null;
    }
    return parsed.baseUrl;
  }

  static toWebSocketUrl(baseUrl: string): string {
    const clean = baseUrl.endsWith('/') ? baseUrl.slice(0, baseUrl.length - 1) : baseUrl;
    const low = clean.toLowerCase();
    let wsBase = `ws://${clean}`;
    if (low.startsWith('https://')) {
      wsBase = `wss://${clean.slice(8)}`;
    } else if (low.startsWith('http://')) {
      wsBase = `ws://${clean.slice(7)}`;
    }
    return `${wsBase}/ws`;
  }

  static displayHost(baseUrl: string): string {
    let out = baseUrl.trim();
    const low = out.toLowerCase();
    if (low.startsWith('http://')) {
      out = out.slice(7);
    } else if (low.startsWith('https://')) {
      out = out.slice(8);
    }
    while (out.endsWith('/')) {
      out = out.slice(0, out.length - 1);
    }
    return out;
  }

  private static extractToken(segment: string): string {
    if (segment.length === 0) {
      return '';
    }
    const clean = segment.startsWith('?') || segment.startsWith('#') ? segment.slice(1) : segment;
    const pairs = clean.split('&');
    for (let i = 0; i < pairs.length; i++) {
      const pair = pairs[i];
      const eqIdx = pair.indexOf('=');
      if (eqIdx <= 0) {
        continue;
      }
      const key = pair.slice(0, eqIdx).trim().toLowerCase();
      if (key === 'token') {
        const val = pair.slice(eqIdx + 1).trim();
        if (val.length === 0) {
          return '';
        }
        try {
          return decodeURIComponent(val);
        } catch (_err) {
          return val;
        }
      }
    }
    return '';
  }
}
