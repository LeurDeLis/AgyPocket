class ParsedPairing {
  const ParsedPairing({required this.baseUrl, this.token});
  final String baseUrl;
  final String? token;
}

class PairingUrlParser {
  static const int _defaultPort = 18765;
  static final RegExp _tokenRegex = RegExp(r'(?:^|[&#?])token=([^&#\s]+)');

  static ParsedPairing? parsePairingPayload(String raw) {
    final trimmed = raw.trim();
    if (trimmed.isEmpty) return null;

    final lower = trimmed.toLowerCase();
    final withScheme = (lower.startsWith('http://') || lower.startsWith('https://'))
        ? trimmed
        : 'http://$trimmed';

    final uri = Uri.tryParse(withScheme);
    if (uri == null) return null;
    final scheme = uri.scheme.toLowerCase();
    if (scheme != 'http' && scheme != 'https') return null;

    final host = uri.host.trim();
    if (host.isEmpty) return null;

    int port;
    if (uri.hasPort && uri.port > 0) {
      port = uri.port;
    } else if (scheme == 'https') {
      port = 443;
    } else if (trimmed.contains(':$_defaultPort') || !lower.startsWith('http')) {
      port = _defaultPort;
    } else {
      port = 80;
    }

    final isDefaultPort = (scheme == 'http' && port == 80) || (scheme == 'https' && port == 443);
    final baseUrl = isDefaultPort ? '$scheme://$host' : '$scheme://$host:$port';

    final fragmentToken = uri.fragment.isNotEmpty ? _extractToken(uri.fragment) : null;
    final queryToken = uri.query.isNotEmpty ? _extractToken(uri.query) : null;
    final token = fragmentToken ?? queryToken;

    return ParsedPairing(baseUrl: baseUrl, token: token);
  }

  static String toWebSocketUrl(String baseUrl) {
    final clean = baseUrl.replaceAll(RegExp(r'/+$'), '');
    final lower = clean.toLowerCase();
    final wsBase = lower.startsWith('https://')
        ? 'wss://${clean.substring(8)}'
        : lower.startsWith('http://')
            ? 'ws://${clean.substring(7)}'
            : 'ws://$clean';
    return '$wsBase/ws';
  }

  static String displayHost(String baseUrl) {
    return baseUrl
        .replaceFirst(RegExp(r'^https?://', caseSensitive: false), '')
        .replaceAll(RegExp(r'/+$'), '');
  }

  static String? _extractToken(String segment) {
    final match = _tokenRegex.firstMatch(segment);
    if (match == null) return null;
    final encoded = match.group(1);
    if (encoded == null || encoded.isEmpty) return null;
    try {
      return Uri.decodeComponent(encoded);
    } catch (_) {
      return encoded;
    }
  }
}
