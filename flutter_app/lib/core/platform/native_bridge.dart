import 'dart:async';
import 'dart:convert';

import 'package:flutter/services.dart';

import '../models/models.dart';

class NativeDeviceInfo {
  const NativeDeviceInfo({
    required this.platform,
    required this.deviceType,
    required this.clientName,
    required this.isTablet,
  });

  final String platform;
  final String deviceType;
  final String clientName;
  final bool isTablet;
}

class VoiceAudioStatus {
  const VoiceAudioStatus({
    required this.active,
    required this.aecEnabled,
    required this.muted,
    required this.speakerOn,
    required this.backgroundTaskActive,
    required this.sampleRate,
    required this.engineName,
  });

  final bool active;
  final bool aecEnabled;
  final bool muted;
  final bool speakerOn;
  final bool backgroundTaskActive;
  final int sampleRate;
  final String engineName;

  static VoiceAudioStatus fromMap(Map<dynamic, dynamic>? m) {
    if (m == null) {
      return const VoiceAudioStatus(
        active: false,
        aecEnabled: false,
        muted: false,
        speakerOn: true,
        backgroundTaskActive: false,
        sampleRate: 16000,
        engineName: 'uninitialized',
      );
    }
    return VoiceAudioStatus(
      active: m['active'] == true,
      aecEnabled: m['aecEnabled'] == true,
      muted: m['muted'] == true,
      speakerOn: m['speakerOn'] != false,
      backgroundTaskActive: m['backgroundTaskActive'] == true,
      sampleRate: (m['sampleRate'] is num) ? (m['sampleRate'] as num).toInt() : 16000,
      engineName: (m['engineName'] ?? 'native').toString(),
    );
  }
}

/// Unified native bridge shared by Android (Kotlin) and HarmonyOS NEXT (ArkTS).
/// Keeps pubspec free of fragile third-party native plugin overrides on OHOS API 26.
class NativeBridge {
  NativeBridge._();
  static final NativeBridge instance = NativeBridge._();

  static const MethodChannel _method = MethodChannel('com.example.agypocket/native');
  static const EventChannel _voiceAudioEvents = EventChannel('com.example.agypocket/voice_audio');

  Stream<Uint8List>? _pcmStream;

  // ==================== Device Info ====================

  Future<NativeDeviceInfo> getDeviceInfo() async {
    try {
      final res = await _method.invokeMapMethod<dynamic, dynamic>('getDeviceInfo');
      if (res != null) {
        return NativeDeviceInfo(
          platform: (res['platform'] ?? 'mobile').toString(),
          deviceType: (res['deviceType'] ?? 'mobile').toString(),
          clientName: (res['clientName'] ?? 'AgyPocket Mobile').toString(),
          isTablet: res['isTablet'] == true,
        );
      }
    } catch (_) {}
    return const NativeDeviceInfo(
      platform: 'flutter',
      deviceType: 'mobile',
      clientName: 'AgyPocket Mobile',
      isTablet: false,
    );
  }

  // ==================== Persistent Key-Value Storage ====================

  Future<String?> getString(String key) async {
    try {
      return await _method.invokeMethod<String>('storageGet', {'key': key});
    } catch (_) {
      return null;
    }
  }

  Future<void> setString(String key, String value) async {
    try {
      await _method.invokeMethod<void>('storageSet', {'key': key, 'value': value});
    } catch (_) {}
  }

  Future<void> removeKey(String key) async {
    try {
      await _method.invokeMethod<void>('storageRemove', {'key': key});
    } catch (_) {}
  }

  Future<SavedPairing?> loadPairing() async {
    final baseUrl = (await getString('base_url') ?? '').trim();
    final token = (await getString('access_token') ?? '').trim();
    if (baseUrl.isEmpty || token.isEmpty) return null;
    return SavedPairing(baseUrl: baseUrl, accessToken: token);
  }

  Future<void> savePairing(String baseUrl, String token) async {
    final cleanUrl = baseUrl.replaceAll(RegExp(r'/+$'), '');
    final host = cleanUrl.replaceFirst(RegExp(r'^https?://', caseSensitive: false), '');
    await setString('base_url', cleanUrl);
    await setString('access_token', token.trim());
    await setString('last_server', host);
  }

  Future<void> clearToken() => removeKey('access_token');

  Future<String> loadLastServerInput() async => (await getString('last_server') ?? '').trim();

  Future<void> saveLastServerInput(String server) => setString('last_server', server.trim());

  Future<AppPreferences> loadPreferences() async {
    final raw = await getString('app_preferences_json');
    if (raw == null || raw.trim().isEmpty) return const AppPreferences();
    try {
      final decoded = jsonDecode(raw);
      if (decoded is Map) {
        return AppPreferences.fromJson(Map<String, dynamic>.from(decoded));
      }
    } catch (_) {}
    return const AppPreferences();
  }

  Future<void> savePreferences(AppPreferences prefs) async {
    await setString('app_preferences_json', jsonEncode(prefs.toJson()));
  }

  // ==================== QR Scanner ====================

  /// Android: launches native CameraX+ZXing scanner activity.
  /// HarmonyOS NEXT: invokes official Scan Kit (`scanBarcode.startScanForResult`).
  Future<String?> scanQrCode() async {
    try {
      return await _method.invokeMethod<String>('scanQrCode');
    } on PlatformException {
      return null;
    } catch (_) {
      return null;
    }
  }

  // ==================== Images (Picker / Camera / EXIF Compress / Gallery Save) ====================

  Future<List<PickedLocalImage>> pickImages({int maxCount = 6}) async {
    try {
      final rawList = await _method.invokeMethod<List<dynamic>>('pickImages', {'maxCount': maxCount});
      return _parsePickedImages(rawList);
    } catch (_) {
      return const [];
    }
  }

  Future<PickedLocalImage?> takePhoto() async {
    try {
      final raw = await _method.invokeMapMethod<dynamic, dynamic>('takePhoto');
      if (raw == null) return null;
      final list = _parsePickedImages([raw]);
      return list.isEmpty ? null : list.first;
    } catch (_) {
      return null;
    }
  }

  List<PickedLocalImage> _parsePickedImages(List<dynamic>? rawList) {
    if (rawList == null) return const [];
    final out = <PickedLocalImage>[];
    for (var i = 0; i < rawList.length; i++) {
      final item = rawList[i];
      if (item is! Map) continue;
      final bytesRaw = item['bytes'];
      Uint8List? bytes;
      if (bytesRaw is Uint8List) {
        bytes = bytesRaw;
      } else if (bytesRaw is List) {
        bytes = Uint8List.fromList(bytesRaw.cast<int>());
      }
      if (bytes == null || bytes.isEmpty) continue;
      out.add(PickedLocalImage(
        id: '${DateTime.now().microsecondsSinceEpoch}_$i',
        bytes: bytes,
        mimeType: (item['mimeType'] ?? 'image/jpeg').toString(),
        filename: (item['filename'] ?? 'img_$i.jpg').toString(),
      ));
    }
    return out;
  }

  Future<String> saveImageToGallery({
    required Uint8List bytes,
    required String filename,
    required String mimeType,
  }) async {
    final res = await _method.invokeMethod<String>('saveImageToGallery', {
      'bytes': bytes,
      'filename': filename,
      'mimeType': mimeType,
    });
    return res ?? '已保存到系统相册';
  }

  // ==================== Notifications, Screen Awake, Cache ====================

  Future<void> showTaskCompletedNotification({
    required String conversationId,
    required String title,
    required String projectName,
    required String preview,
  }) async {
    try {
      await _method.invokeMethod<void>('showTaskNotification', {
        'conversationId': conversationId,
        'title': title,
        'projectName': projectName,
        'preview': preview,
      });
    } catch (_) {}
  }

  Future<void> requestNotificationPermission() async {
    try {
      await _method.invokeMethod<void>('requestNotificationPermission');
    } catch (_) {}
  }

  Future<void> setKeepScreenOn(bool enabled) async {
    try {
      await _method.invokeMethod<void>('setKeepScreenOn', {'enabled': enabled});
    } catch (_) {}
  }

  Future<int> getImageCacheSizeBytes() async {
    try {
      final v = await _method.invokeMethod<int>('getCacheSizeBytes');
      return v ?? 0;
    } catch (_) {
      return 0;
    }
  }

  Future<void> clearNativeImageCache() async {
    try {
      await _method.invokeMethod<void>('clearCache');
    } catch (_) {}
  }

  // ==================== Full-Duplex Phone-Call Voice Audio Engine ====================
  // Android: AudioRecord(VOICE_COMMUNICATION) + AcousticEchoCanceler + AudioTrack + ForegroundService
  // HarmonyOS NEXT: AudioCapturer(SOURCE_TYPE_VOICE_COMMUNICATION) + AudioRenderer(STREAM_USAGE_VOICE_COMMUNICATION) + BackgroundTask

  Future<VoiceAudioStatus> startVoiceCallEngine({
    int sampleRate = 16000,
    bool speakerOn = true,
  }) async {
    final map = await _method.invokeMapMethod<dynamic, dynamic>('voiceStartCall', {
      'sampleRate': sampleRate,
      'speakerOn': speakerOn,
    });
    return VoiceAudioStatus.fromMap(map);
  }

  Future<void> stopVoiceCallEngine() async {
    try {
      await _method.invokeMethod<void>('voiceStopCall');
    } catch (_) {}
  }

  Future<void> setVoiceMuted(bool muted) async {
    try {
      await _method.invokeMethod<void>('voiceSetMuted', {'muted': muted});
    } catch (_) {}
  }

  Future<void> setVoiceSpeaker(bool speakerOn) async {
    try {
      await _method.invokeMethod<void>('voiceSetSpeaker', {'speakerOn': speakerOn});
    } catch (_) {}
  }

  Future<void> playVoicePcmChunk(Uint8List pcmBytes) async {
    try {
      await _method.invokeMethod<void>('voicePlayPcm', {'bytes': pcmBytes});
    } catch (_) {}
  }

  /// Instant 20ms barge-in audio flush on native AudioTrack / AudioRenderer.
  Future<void> flushVoicePlayback() async {
    try {
      await _method.invokeMethod<void>('voiceFlushPlayback');
    } catch (_) {}
  }

  Stream<Uint8List> get voicePcmCaptureStream {
    _pcmStream ??= _voiceAudioEvents.receiveBroadcastStream().map((event) {
      if (event is Uint8List) return event;
      if (event is List) return Uint8List.fromList(event.cast<int>());
      return Uint8List(0);
    }).where((bytes) => bytes.isNotEmpty);
    return _pcmStream!;
  }
}
