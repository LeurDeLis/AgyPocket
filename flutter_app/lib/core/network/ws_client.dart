import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import '../models/models.dart';
import 'pairing_url_parser.dart';

sealed class WsEvent {
  const WsEvent();
}

class WsAuthOk extends WsEvent {
  const WsAuthOk({
    required this.clientId,
    required this.status,
    this.voiceCapabilities,
    this.voiceConfig,
    this.usageSnapshot,
  });

  final String clientId;
  final BridgeStatus status;
  final VoiceCapabilities? voiceCapabilities;
  final VoiceConfig? voiceConfig;
  final UsageLiveSnapshot? usageSnapshot;
}

class WsAuthRevoked extends WsEvent {
  const WsAuthRevoked(this.reason);
  final String reason;
}

class WsBridgeStatusUpdated extends WsEvent {
  const WsBridgeStatusUpdated(this.status);
  final BridgeStatus status;
}

class WsUsageSnapshotUpdated extends WsEvent {
  const WsUsageSnapshotUpdated(this.snapshot);
  final UsageLiveSnapshot snapshot;
}

class WsVoiceConfigUpdated extends WsEvent {
  const WsVoiceConfigUpdated(this.config);
  final VoiceConfig config;
}

class WsTranscriptAppended extends WsEvent {
  const WsTranscriptAppended(this.conversationId, this.items);
  final String conversationId;
  final List<TranscriptMessage> items;
}

class WsDeliveryUpdated extends WsEvent {
  const WsDeliveryUpdated(this.item);
  final DeliveryItem item;
}

class WsTaskCompleted extends WsEvent {
  const WsTaskCompleted({
    required this.conversationId,
    required this.title,
    required this.projectName,
    required this.preview,
    required this.terminationReason,
    required this.completedAt,
  });

  final String conversationId;
  final String title;
  final String projectName;
  final String preview;
  final String terminationReason;
  final String completedAt;
}

class WsConversationsUpdated extends WsEvent {
  const WsConversationsUpdated();
}

class WsVoiceFrame extends WsEvent {
  const WsVoiceFrame({
    required this.type,
    required this.raw,
    this.dispatchItem,
  });

  final String type;
  final Map<String, dynamic> raw;
  final DeliveryItem? dispatchItem;
}

class WsBinaryAudioFrame extends WsEvent {
  const WsBinaryAudioFrame(this.bytes);
  final Uint8List bytes;
}

class AgyPocketWsClient {
  AgyPocketWsClient({
    required this.clientName,
    required this.deviceType,
  });

  String clientName;
  String deviceType;

  final _connectedCtrl = StreamController<bool>.broadcast();
  final _eventsCtrl = StreamController<WsEvent>.broadcast();

  Stream<bool> get isConnectedStream => _connectedCtrl.stream;
  Stream<WsEvent> get events => _eventsCtrl.stream;

  bool _isConnected = false;
  bool get isConnected => _isConnected;

  WebSocket? _socket;
  StreamSubscription<dynamic>? _sub;
  Timer? _reconnectTimer;

  String _activeBaseUrl = '';
  String _activeToken = '';
  String _subscribedConvId = '';
  bool _shouldReconnect = false;
  bool _autoReconnectEnabled = true;
  int _generation = 0;

  void setAutoReconnectEnabled(bool enabled) {
    _autoReconnectEnabled = enabled;
    if (!enabled) {
      _reconnectTimer?.cancel();
      _reconnectTimer = null;
    }
  }

  bool requestUsageRefresh() {
    if (!_isConnected) return false;
    return sendFrame({'type': 'usage.refresh'});
  }

  void connect(String baseUrl, String token) {
    _activeBaseUrl = baseUrl;
    _activeToken = token;
    _shouldReconnect = true;
    _reconnectTimer?.cancel();
    _openSocket();
  }

  void disconnect() {
    _shouldReconnect = false;
    _reconnectTimer?.cancel();
    _reconnectTimer = null;
    _generation += 1;
    _closeCurrentSocket('Client disconnected');
    _setConnected(false);
  }

  void subscribe(String conversationId) {
    _subscribedConvId = conversationId;
    if (_isConnected && conversationId.trim().isNotEmpty) {
      sendFrame({'type': 'subscribe', 'conversationId': conversationId});
    }
  }

  void unsubscribe() {
    final prev = _subscribedConvId;
    _subscribedConvId = '';
    if (_isConnected && prev.trim().isNotEmpty) {
      sendFrame({'type': 'unsubscribe', 'conversationId': prev});
    }
  }

  bool sendFrame(Map<String, dynamic> frame) {
    final ws = _socket;
    if (ws == null || ws.readyState != WebSocket.open) return false;
    try {
      ws.add(jsonEncode(frame));
      return true;
    } catch (_) {
      return false;
    }
  }

  /// Sends raw binary PCM16 frames over WebSocket for low-latency full-duplex voice calls.
  bool sendBinary(Uint8List data) {
    final ws = _socket;
    if (ws == null || ws.readyState != WebSocket.open) return false;
    try {
      ws.add(data);
      return true;
    } catch (_) {
      return false;
    }
  }

  void dispose() {
    disconnect();
    _connectedCtrl.close();
    _eventsCtrl.close();
  }

  void _setConnected(bool val) {
    if (_isConnected != val) {
      _isConnected = val;
      if (!_connectedCtrl.isClosed) _connectedCtrl.add(val);
    }
  }

  void _closeCurrentSocket(String reason) {
    _sub?.cancel();
    _sub = null;
    final old = _socket;
    _socket = null;
    if (old != null) {
      try {
        old.close(1000, reason);
      } catch (_) {}
    }
  }

  Future<void> _openSocket() async {
    _generation += 1;
    final currentGen = _generation;
    _closeCurrentSocket('Reconnecting');

    final wsUrl = PairingUrlParser.toWebSocketUrl(_activeBaseUrl);
    try {
      final ws = await WebSocket.connect(wsUrl).timeout(const Duration(seconds: 6));
      if (currentGen != _generation) {
        await ws.close(1000, 'Stale socket');
        return;
      }
      ws.pingInterval = const Duration(seconds: 20);
      _socket = ws;

      // Send auth handshake frame
      ws.add(jsonEncode({
        'type': 'auth',
        'token': _activeToken,
        'clientName': clientName,
        'deviceType': deviceType,
      }));

      _sub = ws.listen(
        (dynamic data) {
          if (currentGen != _generation) return;
          if (data is Uint8List) {
            _eventsCtrl.add(WsBinaryAudioFrame(data));
            return;
          }
          if (data is List<int>) {
            _eventsCtrl.add(WsBinaryAudioFrame(Uint8List.fromList(data)));
            return;
          }
          if (data is String) {
            _handleTextMessage(ws, data);
          }
        },
        onError: (_) => _handleDisconnect(currentGen, 0),
        onDone: () => _handleDisconnect(currentGen, ws.closeCode ?? 0),
        cancelOnError: true,
      );
    } catch (_) {
      _handleDisconnect(currentGen, 0);
    }
  }

  void _handleTextMessage(WebSocket ws, String text) {
    Map<String, dynamic> msg;
    try {
      final decoded = jsonDecode(text);
      if (decoded is! Map) return;
      msg = Map<String, dynamic>.from(decoded);
    } catch (_) {
      return;
    }

    final type = (msg['type'] ?? '').toString();
    if (type.isEmpty) return;

    if (type == 'voice.config.updated') {
      final cfgMap = msg['config'] is Map ? Map<String, dynamic>.from(msg['config']) : null;
      final cfg = ProtocolParsers.parseVoiceConfig(cfgMap);
      if (cfg != null) _eventsCtrl.add(WsVoiceConfigUpdated(cfg));
      return;
    }

    if (type.startsWith('voice.')) {
      DeliveryItem? dispatchItem;
      if (msg['dispatch'] is Map && msg['dispatch']['item'] is Map) {
        dispatchItem = ProtocolParsers.parseDeliveryItem(
          Map<String, dynamic>.from(msg['dispatch']['item']),
        );
      }
      _eventsCtrl.add(WsVoiceFrame(type: type, raw: msg, dispatchItem: dispatchItem));
      return;
    }

    switch (type) {
      case 'auth.ok':
        _setConnected(true);
        final statusMap = msg['status'] is Map ? Map<String, dynamic>.from(msg['status']) : <String, dynamic>{};
        final voiceCapsMap = msg['voiceCapabilities'] is Map ? Map<String, dynamic>.from(msg['voiceCapabilities']) : null;
        final voiceCfgMap = msg['voiceConfig'] is Map ? Map<String, dynamic>.from(msg['voiceConfig']) : null;
        final usageSnapMap = msg['usageSnapshot'] is Map ? Map<String, dynamic>.from(msg['usageSnapshot']) : null;
        _eventsCtrl.add(WsAuthOk(
          clientId: (msg['clientId'] ?? '').toString(),
          status: ProtocolParsers.parseBridgeStatus(statusMap),
          voiceCapabilities: ProtocolParsers.parseVoiceCapabilities(voiceCapsMap),
          voiceConfig: ProtocolParsers.parseVoiceConfig(voiceCfgMap),
          usageSnapshot: ProtocolParsers.parseUsageLiveSnapshot(usageSnapMap),
        ));
        if (_subscribedConvId.trim().isNotEmpty) {
          ws.add(jsonEncode({'type': 'subscribe', 'conversationId': _subscribedConvId}));
        }
        break;

      case 'auth.error':
      case 'auth.revoked':
        _shouldReconnect = false;
        _setConnected(false);
        final reason = (msg['error'] ?? msg['reason'] ?? '电脑端已重置配对密钥，请重新连接').toString();
        _eventsCtrl.add(WsAuthRevoked(reason));
        break;

      case 'bridge.status':
        if (msg['status'] is Map) {
          _eventsCtrl.add(WsBridgeStatusUpdated(
            ProtocolParsers.parseBridgeStatus(Map<String, dynamic>.from(msg['status'])),
          ));
        }
        break;

      case 'transcript.append':
        final convId = (msg['conversationId'] ?? '').toString();
        final items = ProtocolParsers.parseTranscriptList(msg['items']);
        if (convId.isNotEmpty && items.isNotEmpty) {
          _eventsCtrl.add(WsTranscriptAppended(convId, items));
        }
        break;

      case 'message.queued':
      case 'message.delivery':
        if (msg['item'] is Map) {
          final item = ProtocolParsers.parseDeliveryItem(Map<String, dynamic>.from(msg['item']));
          if (item != null) _eventsCtrl.add(WsDeliveryUpdated(item));
        }
        break;

      case 'task.completed':
        _eventsCtrl.add(WsTaskCompleted(
          conversationId: (msg['conversationId'] ?? '').toString(),
          title: (msg['title'] ?? '电脑端任务').toString(),
          projectName: (msg['projectName'] ?? '').toString(),
          preview: (msg['preview'] ?? '任务已完成，点击查看最新回复').toString(),
          terminationReason: (msg['terminationReason'] ?? 'NO_TOOL_CALL').toString(),
          completedAt: (msg['completedAt'] ?? '').toString(),
        ));
        break;

      case 'conversations.updated':
      case 'conversation.status':
        _eventsCtrl.add(const WsConversationsUpdated());
        break;

      case 'usage.snapshot':
        if (msg['snapshot'] is Map) {
          final snap = ProtocolParsers.parseUsageLiveSnapshot(Map<String, dynamic>.from(msg['snapshot']));
          if (snap != null) _eventsCtrl.add(WsUsageSnapshotUpdated(snap));
        }
        break;
    }
  }

  void _handleDisconnect(int socketGen, int closeCode) {
    if (socketGen != _generation) return;
    _setConnected(false);
    _socket = null;
    if (closeCode == 4001 || closeCode == 4003) {
      _shouldReconnect = false;
      return;
    }
    if (_shouldReconnect && _autoReconnectEnabled && _activeBaseUrl.isNotEmpty && _activeToken.isNotEmpty) {
      _reconnectTimer?.cancel();
      _reconnectTimer = Timer(const Duration(milliseconds: 2500), () {
        if (_shouldReconnect && socketGen == _generation) {
          _openSocket();
        }
      });
    }
  }
}
