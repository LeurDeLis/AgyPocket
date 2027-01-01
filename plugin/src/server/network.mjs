import os from 'node:os';

const VIRTUAL_IFACE_RE =
  /(vmware|vmnet|virtualbox|vbox|hyper-v|vethernet|wsl|docker|mihomo|clash|sing-box|v2ray|tun|tap|utun|tailscale|zerotier|hamachi|loopback|npcap|bluetooth|isatap|teredo)/i;

const PREFERRED_WIFI_RE = /(wi-fi|wifi|wlan|wireless|无线|en0)/i;
const PREFERRED_ETH_RE = /(ethernet|以太网|eth0|enp)/i;

/**
 * Check if an IPv4 string is in private LAN / loopback / Tailscale CGNAT ranges.
 * @param {string} rawIp
 * @returns {boolean}
 */
export function isAllowedLanIp(rawIp) {
  if (!rawIp || typeof rawIp !== 'string') return false;
  let ip = rawIp.trim();
  if (ip === '::1' || ip === 'localhost') return true;
  if (ip.startsWith('::ffff:')) ip = ip.slice(7);
  if (ip.startsWith('fe80:') || ip.startsWith('fc') || ip.startsWith('fd')) return true;

  const parts = ip.split('.').map((p) => Number(p));
  if (parts.length !== 4 || parts.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) {
    return false;
  }
  const [a, b] = parts;
  if (a === 127) return true; // Loopback
  if (a === 10) return true; // 10.0.0.0/8
  if (a === 172 && b >= 16 && b <= 31) return true; // 172.16.0.0/12
  if (a === 192 && b === 168) return true; // 192.168.0.0/16
  if (a === 100 && b >= 64 && b <= 127) return true; // 100.64.0.0/10 (Tailscale/CGNAT)
  return false;
}

/**
 * Score a network interface for phone LAN reachability.
 * Higher score = more likely to be the user's real Wi-Fi / LAN interface.
 */
function scoreInterface(name, address) {
  let score = 0;
  const isVirtual = VIRTUAL_IFACE_RE.test(name);
  if (isVirtual) score -= 100;

  if (PREFERRED_WIFI_RE.test(name)) score += 60;
  else if (PREFERRED_ETH_RE.test(name)) score += 50;
  else score += 20;

  if (address.startsWith('192.168.')) score += 30;
  else if (address.startsWith('10.')) score += 20;
  else if (/^172\.(1[6-9]|2\d|3[0-1])\./.test(address)) score += 15;
  else if (address.startsWith('198.18.')) score -= 120; // Common proxy fake-IP range
  else if (address.startsWith('169.254.')) score -= 150; // APIPA link-local
  else if (address.startsWith('100.')) score += 5; // Tailscale

  return { score, isVirtual: isVirtual || address.startsWith('198.18.') };
}

/**
 * Enumerate ranked IPv4 LAN addresses available on this machine.
 * @returns {Array<{ name: string, address: string, score: number, isVirtual: boolean, recommended: boolean }>}
 */
export function listLanInterfaces() {
  const ifaces = os.networkInterfaces();
  const candidates = [];

  for (const [name, entries] of Object.entries(ifaces)) {
    if (!Array.isArray(entries)) continue;
    for (const info of entries) {
      if (!info || info.internal) continue;
      if (info.family !== 'IPv4' && info.family !== 4) continue;
      if (!info.address || info.address.startsWith('169.254.')) continue;
      const { score, isVirtual } = scoreInterface(name, info.address);
      candidates.push({
        name,
        address: info.address,
        score,
        isVirtual,
        recommended: false,
      });
    }
  }

  candidates.sort((a, b) => b.score - a.score || a.address.localeCompare(b.address));
  if (candidates.length > 0) {
    candidates[0].recommended = true;
  }
  return candidates;
}

/**
 * Return the best default IPv4 address for mobile devices on the same LAN.
 */
export function getPreferredLanIp(overrideIp = '') {
  const list = listLanInterfaces();
  if (overrideIp && list.some((i) => i.address === overrideIp)) {
    return overrideIp;
  }
  return list[0]?.address || '127.0.0.1';
}
