import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import '../models/models.dart';

sealed class ApiResult<T> {
  const ApiResult();
}

class ApiSuccess<T> extends ApiResult<T> {
  const ApiSuccess(this.data);
  final T data;
}

class ApiUnauthorized<T> extends ApiResult<T> {
  const ApiUnauthorized(this.message);
  final String message;
}

class ApiError<T> extends ApiResult<T> {
  const ApiError(this.message, {this.httpCode = 0});
  final String message;
  final int httpCode;
}

class AgyPocketApiClient {
  AgyPocketApiClient() {
    _httpClient = HttpClient()
      ..connectionTimeout = const Duration(seconds: 5)
      ..idleTimeout = const Duration(seconds: 20);
  }

  late final HttpClient _httpClient;

  void dispose() {
    _httpClient.close(force: true);
  }

  Future<ApiResult<HealthInfo>> checkHealth(String baseUrl) {
    return _getJson('$baseUrl/api/health', token: null, parser: ProtocolParsers.parseHealth);
  }

  Future<ApiResult<String>> pairWithPin(String baseUrl, String pin) async {
    final res = await _postJson<String>(
      '$baseUrl/api/pair',
      token: null,
      payload: {'pin': pin.trim()},
      treat401AsAuthRevoked: false,
      parser: (json) => (json['token'] ?? '').toString(),
    );
    if (res is ApiSuccess<String> && res.data.trim().isEmpty) {
      return const ApiError('配对响应缺少访问凭证');
    }
    return res;
  }

  Future<ApiResult<BridgeStatus>> getStatus(String baseUrl, String token) {
    return _getJson('$baseUrl/api/status', token: token, parser: ProtocolParsers.parseBridgeStatus);
  }

  Future<ApiResult<DirectoryResponse>> listConversations(
    String baseUrl,
    String token, {
    String projectId = '',
    int limit = 80,
  }) {
    final buf = StringBuffer('?limit=$limit');
    if (projectId.trim().isNotEmpty) {
      buf.write('&projectId=${Uri.encodeQueryComponent(projectId)}');
    }
    return _getJson(
      '$baseUrl/api/conversations$buf',
      token: token,
      parser: ProtocolParsers.parseDirectory,
    );
  }

  Future<ApiResult<TranscriptResponse>> getMessages(
    String baseUrl,
    String token,
    String conversationId, {
    int limit = 80,
  }) {
    final encodedId = Uri.encodeComponent(conversationId);
    return _getJson(
      '$baseUrl/api/conversations/$encodedId/messages?limit=$limit',
      token: token,
      parser: ProtocolParsers.parseTranscriptResponse,
    );
  }

  Future<ApiResult<MediaAttachment>> uploadImage({
    required String baseUrl,
    required String token,
    required List<int> bytes,
    required String mimeType,
    required String filename,
  }) async {
    final safeMime = mimeType.trim().isEmpty ? 'image/jpeg' : mimeType.trim();
    final safeName = filename.trim().isEmpty ? 'photo.jpg' : filename.trim();
    final url = '${baseUrl.replaceAll(RegExp(r'/+$'), '')}/api/media/upload';
    try {
      final req = await _httpClient.postUrl(Uri.parse(url)).timeout(const Duration(seconds: 10));
      req.headers.set('Authorization', 'Bearer $token');
      req.headers.set('Accept', 'application/json');
      req.headers.set('Content-Type', safeMime);
      req.headers.set('X-File-Name', Uri.encodeComponent(safeName));
      req.add(bytes);
      final resp = await req.close().timeout(const Duration(seconds: 30));
      return await _handleJsonResponse(
        resp,
        treat401AsAuthRevoked: true,
        parser: (json) {
          final media = json['media'] is Map ? Map<String, dynamic>.from(json['media']) : null;
          final parsed = ProtocolParsers.parseMediaAttachment(media);
          if (parsed == null) throw StateError('服务器未返回有效的图片元数据');
          return parsed;
        },
      );
    } catch (e) {
      return _mapException(e);
    }
  }

  Future<ApiResult<(Uint8List, String)>> downloadImageBytes(String fullUrl, String token) async {
    try {
      final req = await _httpClient.getUrl(Uri.parse(fullUrl)).timeout(const Duration(seconds: 10));
      if (token.trim().isNotEmpty) {
        req.headers.set('Authorization', 'Bearer $token');
      }
      final resp = await req.close().timeout(const Duration(seconds: 25));
      if (resp.statusCode == 401) {
        await resp.drain<void>();
        return const ApiUnauthorized('配对凭证已失效，请重新连接');
      }
      if (resp.statusCode < 200 || resp.statusCode >= 300) {
        await resp.drain<void>();
        return ApiError('下载图片失败 (${resp.statusCode})', httpCode: resp.statusCode);
      }
      final builder = BytesBuilder(copy: false);
      await for (final chunk in resp) {
        builder.add(chunk);
      }
      final bytes = builder.takeBytes();
      if (bytes.isEmpty) return const ApiError('图片内容为空');
      final rawCt = resp.headers.value(HttpHeaders.contentTypeHeader) ?? '';
      final mime = rawCt.split(';').first.trim();
      return ApiSuccess((bytes, mime.isEmpty ? 'image/jpeg' : mime));
    } catch (e) {
      return _mapException(e);
    }
  }

  Future<ApiResult<DeliveryItem?>> sendMessage({
    required String baseUrl,
    required String token,
    required String text,
    required TargetMode target,
    required String conversationId,
    String projectId = '',
    List<String> mediaIds = const [],
    required String clientName,
    required String inputSource,
  }) {
    return _postJson(
      '$baseUrl/api/messages/send',
      token: token,
      payload: {
        'text': text,
        'target': target.wireValue,
        'conversationId': conversationId,
        'projectId': projectId,
        'mediaIds': mediaIds,
        'clientName': clientName,
        'inputSource': inputSource,
      },
      parser: (json) {
        final item = json['item'] is Map ? Map<String, dynamic>.from(json['item']) : null;
        return ProtocolParsers.parseDeliveryItem(item);
      },
    );
  }

  Future<ApiResult<UsageOverviewResponse>> getUsageOverview(
    String baseUrl,
    String token, {
    String range = '7d',
    String sessionId = '',
    bool force = false,
  }) {
    final buf = StringBuffer('?range=${Uri.encodeQueryComponent(range)}');
    if (sessionId.trim().isNotEmpty) {
      buf.write('&sessionId=${Uri.encodeQueryComponent(sessionId)}');
    }
    if (force) buf.write('&force=1');
    return _getJson(
      '$baseUrl/api/usage/overview$buf',
      token: token,
      parser: ProtocolParsers.parseUsageOverview,
    );
  }

  Future<ApiResult<UsageLiveSnapshot>> getUsageQuota(
    String baseUrl,
    String token, {
    bool force = false,
  }) {
    final q = force ? '?force=1' : '';
    return _getJson(
      '$baseUrl/api/usage/quota$q',
      token: token,
      parser: (json) => ProtocolParsers.parseUsageLiveSnapshot(json) ?? const UsageLiveSnapshot(),
    );
  }

  Future<ApiResult<VoiceConfig>> getVoiceConfig(String baseUrl, String token) {
    return _getJson(
      '$baseUrl/api/voice/config',
      token: token,
      parser: (json) {
        final cfg = json['config'] is Map ? Map<String, dynamic>.from(json['config']) : null;
        return ProtocolParsers.parseVoiceConfig(cfg) ?? const VoiceConfig();
      },
    );
  }

  Future<ApiResult<VoiceConfig>> updateVoiceConfig(
    String baseUrl,
    String token,
    Map<String, dynamic> payload,
  ) {
    return _putJson(
      '$baseUrl/api/voice/config',
      token: token,
      payload: payload,
      parser: (json) {
        final cfg = json['config'] is Map ? Map<String, dynamic>.from(json['config']) : null;
        return ProtocolParsers.parseVoiceConfig(cfg) ?? const VoiceConfig();
      },
    );
  }

  Future<ApiResult<T>> _getJson<T>(
    String url, {
    required String? token,
    required T Function(Map<String, dynamic>) parser,
  }) async {
    try {
      final req = await _httpClient.getUrl(Uri.parse(url)).timeout(const Duration(seconds: 8));
      req.headers.set('Accept', 'application/json');
      if (token != null && token.trim().isNotEmpty) {
        req.headers.set('Authorization', 'Bearer $token');
      }
      final resp = await req.close().timeout(const Duration(seconds: 20));
      return await _handleJsonResponse(
        resp,
        treat401AsAuthRevoked: token != null && token.trim().isNotEmpty,
        parser: parser,
      );
    } catch (e) {
      return _mapException(e);
    }
  }

  Future<ApiResult<T>> _postJson<T>(
    String url, {
    required String? token,
    required Map<String, dynamic> payload,
    bool? treat401AsAuthRevoked,
    required T Function(Map<String, dynamic>) parser,
  }) =>
      _sendBodyJson(
        'POST',
        url,
        token: token,
        payload: payload,
        treat401AsAuthRevoked: treat401AsAuthRevoked ?? (token != null && token.trim().isNotEmpty),
        parser: parser,
      );

  Future<ApiResult<T>> _putJson<T>(
    String url, {
    required String? token,
    required Map<String, dynamic> payload,
    required T Function(Map<String, dynamic>) parser,
  }) =>
      _sendBodyJson(
        'PUT',
        url,
        token: token,
        payload: payload,
        treat401AsAuthRevoked: token != null && token.trim().isNotEmpty,
        parser: parser,
      );

  Future<ApiResult<T>> _sendBodyJson<T>(
    String method,
    String url, {
    required String? token,
    required Map<String, dynamic> payload,
    required bool treat401AsAuthRevoked,
    required T Function(Map<String, dynamic>) parser,
  }) async {
    try {
      final req = await _httpClient.openUrl(method, Uri.parse(url)).timeout(const Duration(seconds: 8));
      req.headers.set('Accept', 'application/json');
      req.headers.set('Content-Type', 'application/json; charset=utf-8');
      if (token != null && token.trim().isNotEmpty) {
        req.headers.set('Authorization', 'Bearer $token');
      }
      final encoded = utf8.encode(jsonEncode(payload));
      req.add(encoded);
      final resp = await req.close().timeout(const Duration(seconds: 20));
      return await _handleJsonResponse(
        resp,
        treat401AsAuthRevoked: treat401AsAuthRevoked,
        parser: parser,
      );
    } catch (e) {
      return _mapException(e);
    }
  }

  Future<ApiResult<T>> _handleJsonResponse<T>(
    HttpClientResponse resp, {
    required bool treat401AsAuthRevoked,
    required T Function(Map<String, dynamic>) parser,
  }) async {
    try {
      final raw = await utf8.decoder.bind(resp).join();
      Map<String, dynamic> json = {};
      if (raw.trim().isNotEmpty) {
        final decoded = jsonDecode(raw);
        if (decoded is Map) {
          json = Map<String, dynamic>.from(decoded);
        }
      }

      if (resp.statusCode == 401) {
        final serverErr = (json['error'] ?? '配对凭证已失效，请重新扫码或输入配对码').toString();
        return treat401AsAuthRevoked
            ? ApiUnauthorized<T>(serverErr)
            : ApiError<T>(serverErr, httpCode: 401);
      }

      final okField = json.containsKey('ok') ? json['ok'] == true : true;
      if (resp.statusCode < 200 || resp.statusCode >= 300 || !okField) {
        final err = (json['error'] ?? '请求失败 (${resp.statusCode})').toString();
        return ApiError<T>(err, httpCode: resp.statusCode);
      }

      return ApiSuccess<T>(parser(json));
    } catch (e) {
      return ApiError<T>('解析响应失败：$e');
    }
  }

  ApiResult<T> _mapException<T>(Object e) {
    if (e is TimeoutException) {
      return const ApiError('连接超时，请确认设备与电脑在同一局域网');
    }
    if (e is SocketException) {
      final msg = e.message.toLowerCase();
      if (msg.contains('failed host lookup') || msg.contains('no address')) {
        return const ApiError('无法解析服务器地址，请检查局域网 IP');
      }
      return const ApiError('无法连接到电脑端服务，请确认地址正确且电脑端已启动 AgyPocket');
    }
    return ApiError('网络通信失败：$e');
  }
}
