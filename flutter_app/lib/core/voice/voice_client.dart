import 'dart:async';
import 'dart:convert';
import 'dart:math' as math;

import 'package:flutter/foundation.dart';

import '../models/models.dart';
import '../platform/native_bridge.dart';

class VoiceClientUiState {
  const VoiceClientUiState({
    this.capabilities,
    this.activeSessionId,
    this.activeAdapterId = 'ime-dictation',
    this.sessionState = 'idle',
    this.isInPhoneCall = false,
    this.isMuted = false,
    this.isSpeakerOn = true,
    this.aecEnabled = false,
    this.backgroundTaskActive = false,
    this.engineName = '未启动',
    this.micLevel = 0.0,
    this.framesSent = 0,
    this.callDurationSec = 0,
    this.logs = const ['[VoiceClient] 就绪（Android / HarmonyOS 原生通话通道）'],
  });

  final VoiceCapabilities? capabilities;
  final String? activeSessionId;
  final String activeAdapterId;
  final String sessionState;
  final bool isInPhoneCall;
  final bool isMuted;
  final bool isSpeakerOn;
  final bool aecEnabled;
  final bool backgroundTaskActive;
  final String engineName;
  final double micLevel;
  final int framesSent;
  final int callDurationSec;
  final List<String> logs;

  VoiceClientUiState copyWith({
    VoiceCapabilities? capabilities,
    String? activeSessionId,
    bool clearSessionId = false,
    String? activeAdapterId,
    String? sessionState,
    bool? isInPhoneCall,
    bool? isMuted,
    bool? isSpeakerOn,
    bool? aecEnabled,
    bool? backgroundTaskActive,
    String? engineName,
    double? micLevel,
    int? framesSent,
    int? callDurationSec,
    List<String>? logs,
  }) {
    return VoiceClientUiState(
      capabilities: capabilities ?? this.capabilities,
      activeSessionId: clearSessionId ? null : (activeSessionId ?? this.activeSessionId),
      activeAdapterId: activeAdapterId ?? this.activeAdapterId,
      sessionState: sessionState ?? this.sessionState,
      isInPhoneCall: isInPhoneCall ?? this.isInPhoneCall,
      isMuted: isMuted ?? this.isMuted,
      isSpeakerOn: isSpeakerOn ?? this.isSpeakerOn,
      aecEnabled: aecEnabled ?? this.aecEnabled,
      backgroundTaskActive: backgroundTaskActive ?? this.backgroundTaskActive,
      engineName: engineName ?? this.engineName,
      micLevel: micLevel ?? this.micLevel,
      framesSent: framesSent ?? this.framesSent,
      callDurationSec: callDurationSec ?? this.callDurationSec,
      logs: logs ?? this.logs,
    );
  }
}

/// Manages `agypocket.voice.v1` signaling + native full-duplex phone-call PCM16 audio engine.
class VoiceClientManager extends ChangeNotifier {
  VoiceClientManager({
    required this.sendWsFrame,
    required this.deviceTypeProvider,
  });

  final bool Function(Map<String, dynamic> frame) sendWsFrame;
  final String Function() deviceTypeProvider;

  VoiceClientUiState _state = const VoiceClientUiState();
  VoiceClientUiState get state => _state;

  StreamSubscription<Uint8List>? _audioSub;
  Timer? _callTimer;
  int _audioSeq = 0;

  void setServerCapabilities(VoiceCapabilities? caps) {
    _state = _state.copyWith(capabilities: caps);
    notifyListeners();
  }

  void appendLog(String line) {
    final now = DateTime.now();
    final ts = '${now.hour.toString().padLeft(2, '0')}:'
        '${now.minute.toString().padLeft(2, '0')}:'
        '${now.second.toString().padLeft(2, '0')}';
    final next = [..._state.logs, '[$ts] $line'];
    final trimmed = next.length > 80 ? next.sublist(next.length - 80) : next;
    _state = _state.copyWith(logs: trimmed);
    notifyListeners();
  }

  bool startSession({
    String adapterId = 'ime-dictation',
    String? mode,
    String conversationId = '',
  }) {
    final resolvedMode = mode ?? (adapterId == 'ime-dictation' ? 'ime_dictation' : 'duplex_realtime');
    final frame = <String, dynamic>{
      'type': 'voice.session.start',
      'adapterId': adapterId,
      'mode': resolvedMode,
      'conversationId': conversationId,
      'audioFormat': adapterId == 'ime-dictation'
          ? null
          : {'encoding': 'pcm16', 'sampleRate': 16000, 'channels': 1},
    };
    _state = _state.copyWith(activeAdapterId: adapterId, sessionState: 'listening');
    notifyListeners();
    return _dispatchFrame(frame);
  }

  /// Starts a full-duplex phone-style voice call using native AEC AudioRecord / AudioCapturer.
  Future<bool> startFullDuplexCall({
    required String conversationId,
    String adapterId = 'realtime-voice-control-stub',
    String mode = 'computer_control',
  }) async {
    if (_state.isInPhoneCall) return true;
    try {
      appendLog('启动原生通话音频引擎 (16kHz PCM16 + 硬件 AEC)…');
      final status = await NativeBridge.instance.startVoiceCallEngine(
        sampleRate: 16000,
        speakerOn: _state.isSpeakerOn,
      );
      if (!status.active) {
        appendLog('未能启动麦克风采集，请确认已授予麦克风权限');
        return false;
      }

      _audioSeq = 0;
      startSession(adapterId: adapterId, mode: mode, conversationId: conversationId);

      _state = _state.copyWith(
        isInPhoneCall: true,
        isMuted: status.muted,
        isSpeakerOn: status.speakerOn,
        aecEnabled: status.aecEnabled,
        backgroundTaskActive: status.backgroundTaskActive,
        engineName: status.engineName,
        framesSent: 0,
        callDurationSec: 0,
      );
      notifyListeners();

      appendLog(
        '通话引擎就绪 [${status.engineName}] AEC=${status.aecEnabled ? "ON" : "AUTO"} 后台保活=${status.backgroundTaskActive ? "ON" : "OFF"}',
      );

      _audioSub?.cancel();
      _audioSub = NativeBridge.instance.voicePcmCaptureStream.listen(_onPcmChunkCaptured);

      _callTimer?.cancel();
      _callTimer = Timer.periodic(const Duration(seconds: 1), (_) {
        if (!_state.isInPhoneCall) return;
        _state = _state.copyWith(callDurationSec: _state.callDurationSec + 1);
        notifyListeners();
      });
      return true;
    } catch (e) {
      appendLog('启动语音通话失败：$e');
      return false;
    }
  }

  Future<void> endFullDuplexCall() async {
    _callTimer?.cancel();
    _callTimer = null;
    await _audioSub?.cancel();
    _audioSub = null;
    await NativeBridge.instance.stopVoiceCallEngine();
    stopSession();
    _state = _state.copyWith(
      isInPhoneCall: false,
      micLevel: 0.0,
      sessionState: 'idle',
      backgroundTaskActive: false,
    );
    notifyListeners();
    appendLog('已挂断语音通话，释放音频硬件与后台任务');
  }

  Future<void> toggleMute() async {
    final next = !_state.isMuted;
    await NativeBridge.instance.setVoiceMuted(next);
    _state = _state.copyWith(isMuted: next, micLevel: next ? 0.0 : _state.micLevel);
    notifyListeners();
  }

  Future<void> toggleSpeaker() async {
    final next = !_state.isSpeakerOn;
    await NativeBridge.instance.setVoiceSpeaker(next);
    _state = _state.copyWith(isSpeakerOn: next);
    notifyListeners();
  }

  Future<void> triggerBargeIn() async {
    await NativeBridge.instance.flushVoicePlayback();
    sendBargeIn();
  }

  void _onPcmChunkCaptured(Uint8List pcmBytes) {
    if (!_state.isInPhoneCall || _state.isMuted) return;
    final level = _computeRmsLevel(pcmBytes);
    final sid = _state.activeSessionId;
    var sentCount = _state.framesSent;
    if (sid != null && sid.isNotEmpty) {
      _audioSeq += 1;
      final isSpeech = level > 0.06;
      final ok = sendWsFrame({
        'type': 'voice.audio.chunk',
        'sessionId': sid,
        'seq': _audioSeq,
        'encoding': 'pcm16',
        'sampleRate': 16000,
        'data': base64Encode(pcmBytes),
        'isSpeech': isSpeech,
      });
      if (ok) sentCount += 1;
    }
    _state = _state.copyWith(micLevel: level, framesSent: sentCount);
    notifyListeners();
  }

  double _computeRmsLevel(Uint8List pcm16Le) {
    if (pcm16Le.length < 2) return 0.0;
    final bd = ByteData.sublistView(pcm16Le);
    var sumSq = 0.0;
    final samples = pcm16Le.length ~/ 2;
    for (var i = 0; i < samples; i++) {
      final s = bd.getInt16(i * 2, Endian.little) / 32768.0;
      sumSq += s * s;
    }
    final rms = math.sqrt(sumSq / samples);
    return (rms * 4.2).clamp(0.0, 1.0);
  }

  bool sendVoiceTextUtterance({
    required String text,
    TargetMode target = TargetMode.current,
    String conversationId = '',
  }) {
    final dev = deviceTypeProvider();
    final frame = {
      'type': 'voice.transcript.final',
      'sessionId': _state.activeSessionId ?? '',
      'text': text,
      'target': target.wireValue,
      'conversationId': conversationId,
      'inputSource': '${dev}_ime_voice',
    };
    _state = _state.copyWith(sessionState: 'thinking');
    notifyListeners();
    final ok = _dispatchFrame(frame);
    if (ok) appendLog('-> voice.transcript.final: ${text.length > 80 ? text.substring(0, 80) : text}');
    return ok;
  }

  bool sendProbeAudioFrame({int seq = 1}) {
    final sid = _state.activeSessionId;
    if (sid == null || sid.isEmpty) return false;
    final silentBytes = Uint8List(320);
    final frame = {
      'type': 'voice.audio.chunk',
      'sessionId': sid,
      'seq': seq,
      'encoding': 'pcm16',
      'sampleRate': 16000,
      'data': base64Encode(silentBytes),
      'isSpeech': false,
    };
    final ok = _dispatchFrame(frame);
    if (ok) appendLog('-> voice.audio.chunk (320B PCM16)');
    return ok;
  }

  bool sendBargeIn() {
    final sid = _state.activeSessionId;
    if (sid == null || sid.isEmpty) return false;
    _state = _state.copyWith(sessionState: 'interrupted');
    notifyListeners();
    final ok = _dispatchFrame({'type': 'voice.barge_in', 'sessionId': sid});
    if (ok) appendLog('-> voice.barge_in');
    return ok;
  }

  bool stopSession() {
    final sid = _state.activeSessionId;
    if (sid == null || sid.isEmpty) {
      _state = _state.copyWith(sessionState: 'idle');
      notifyListeners();
      return false;
    }
    _state = _state.copyWith(clearSessionId: true, sessionState: 'idle');
    notifyListeners();
    final ok = _dispatchFrame({'type': 'voice.session.stop', 'sessionId': sid});
    if (ok) appendLog('-> voice.session.stop');
    return ok;
  }

  void handleServerEvent(String type, Map<String, dynamic> raw) {
    if (type == 'voice.tts.chunk') {
      final b64 = (raw['data'] ?? '').toString();
      if (b64.isNotEmpty) {
        try {
          NativeBridge.instance.playVoicePcmChunk(base64Decode(b64));
        } catch (_) {}
      }
      _state = _state.copyWith(sessionState: 'speaking');
      notifyListeners();
      return;
    }

    switch (type) {
      case 'voice.session.started':
        final sess = raw['session'];
        if (raw['ok'] == true && sess is Map) {
          final id = (sess['id'] ?? '').toString();
          _state = _state.copyWith(
            activeSessionId: id.isEmpty ? null : id,
            activeAdapterId: (sess['adapterId'] ?? _state.activeAdapterId).toString(),
            sessionState: (sess['state'] ?? 'listening').toString(),
          );
        }
        break;
      case 'voice.session.stopped':
        _state = _state.copyWith(clearSessionId: true, sessionState: 'idle');
        break;
      case 'voice.state':
        _state = _state.copyWith(sessionState: (raw['state'] ?? _state.sessionState).toString());
        break;
    }
    final summary = jsonEncode(raw);
    appendLog('<- $type ${summary.length > 220 ? summary.substring(0, 220) : summary}');
  }

  void handleBinaryDownlinkAudio(Uint8List pcmBytes) {
    if (_state.isInPhoneCall && pcmBytes.isNotEmpty) {
      NativeBridge.instance.playVoicePcmChunk(pcmBytes);
    }
  }

  bool _dispatchFrame(Map<String, dynamic> frame) {
    final sent = sendWsFrame(frame);
    if (!sent) {
      appendLog('WebSocket 未连接，无法发送 ${frame['type']}');
    }
    return sent;
  }

  @override
  void dispose() {
    _callTimer?.cancel();
    _audioSub?.cancel();
    super.dispose();
  }
}
