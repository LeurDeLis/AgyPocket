import {
  Any,
  EventChannel,
  EventSink,
  FlutterEngine,
  MethodCall,
  MethodCallHandler,
  MethodChannel,
  MethodResult,
  StreamHandler,
} from '@ohos/flutter_ohos';
import { common } from '@kit.AbilityKit';
import { preferences } from '@kit.ArkData';
import { window } from '@kit.ArkUI';
import { BusinessError, deviceInfo } from '@kit.BasicServicesKit';
import { camera, cameraPicker } from '@kit.CameraKit';
import { fileIo, fileUri } from '@kit.CoreFileKit';
import { image } from '@kit.ImageKit';
import { photoAccessHelper } from '@kit.MediaLibraryKit';
import { notificationManager } from '@kit.NotificationKit';
import { scanBarcode, scanCore } from '@kit.ScanKit';
import { VoiceCallOhosEngine } from './VoiceCallOhosEngine';

const CHANNEL_NATIVE = 'com.example.agypocket/native';
const EVENT_VOICE_AUDIO = 'com.example.agypocket/voice_audio';
const PREFS_NAME = 'agypocket_ohos_prefs_v1';

class VoiceAudioStreamHandler implements StreamHandler {
  private onSinkChange: (sink: EventSink | null) => void;

  constructor(onSinkChange: (sink: EventSink | null) => void) {
    this.onSinkChange = onSinkChange;
  }

  onListen(_args: Any, events: EventSink): void {
    this.onSinkChange(events);
  }

  onCancel(_args: Any): void {
    this.onSinkChange(null);
  }
}

export class AgyPocketOhosPlugin implements MethodCallHandler {
  private context: common.UIAbilityContext;
  private methodChannel: MethodChannel | null = null;
  private eventChannel: EventChannel | null = null;
  private voiceSink: EventSink | null = null;
  private voiceEngine: VoiceCallOhosEngine;
  private prefStore: preferences.Preferences | null = null;

  constructor(context: common.UIAbilityContext) {
    this.context = context;
    this.voiceEngine = new VoiceCallOhosEngine(context, (pcm: Uint8Array) => {
      if (this.voiceSink !== null) {
        this.voiceSink.success(pcm);
      }
    });
  }

  attach(engine: FlutterEngine): void {
    this.methodChannel = new MethodChannel(engine.dartExecutor, CHANNEL_NATIVE);
    this.methodChannel.setMethodCallHandler(this);

    this.eventChannel = new EventChannel(engine.dartExecutor, EVENT_VOICE_AUDIO);
    this.eventChannel.setStreamHandler(new VoiceAudioStreamHandler((sink: EventSink | null) => {
      this.voiceSink = sink;
    }));
  }

  async dispose(): Promise<void> {
    await this.voiceEngine.stop();
    if (this.methodChannel !== null) {
      this.methodChannel.setMethodCallHandler(null);
      this.methodChannel = null;
    }
    this.voiceSink = null;
  }

  private async getPrefs(): Promise<preferences.Preferences> {
    if (this.prefStore === null) {
      this.prefStore = await preferences.getPreferences(this.context, PREFS_NAME);
    }
    return this.prefStore;
  }

  onMethodCall(call: MethodCall, result: MethodResult): void {
    this.handleCallAsync(call, result).catch((err: BusinessError) => {
      result.error('OHOS_ERR', err?.message ? String(err.message) : String(err), null);
    });
  }

  private async handleCallAsync(call: MethodCall, result: MethodResult): Promise<void> {
    switch (call.method) {
      case 'getDeviceInfo': {
        const market = deviceInfo.marketName || deviceInfo.productModel || 'HarmonyOS';
        const isTablet = deviceInfo.deviceType === 'tablet' || deviceInfo.deviceType === '2in1';
        const info = new Map<string, Object>();
        info.set('platform', 'ohos');
        info.set('deviceType', 'harmonyos');
        info.set('clientName', `HarmonyOS (${market})`.slice(0, 48));
        info.set('isTablet', isTablet);
        result.success(info);
        return;
      }

      case 'storageGet': {
        const key = String(call.argument('key') ?? '');
        const store = await this.getPrefs();
        const hasKey = await store.has(key);
        if (!hasKey) {
          result.success(null);
        } else {
          const val = await store.get(key, '');
          result.success(String(val));
        }
        return;
      }

      case 'storageSet': {
        const key = String(call.argument('key') ?? '');
        const value = String(call.argument('value') ?? '');
        const store = await this.getPrefs();
        await store.put(key, value);
        await store.flush();
        result.success(null);
        return;
      }

      case 'storageRemove': {
        const key = String(call.argument('key') ?? '');
        const store = await this.getPrefs();
        await store.delete(key);
        await store.flush();
        result.success(null);
        return;
      }

      case 'scanQrCode': {
        try {
          const options: scanBarcode.ScanOptions = {
            scanTypes: [scanCore.ScanType.QR_CODE],
            enableMultiMode: false,
            enableAlbum: true,
          };
          const scanResult = await scanBarcode.startScanForResult(this.context, options);
          result.success(scanResult?.originalValue ?? null);
        } catch (_err) {
          result.success(null);
        }
        return;
      }

      case 'pickImages': {
        const maxCountRaw: Any = call.argument('maxCount');
        const maxCount = typeof maxCountRaw === 'number' ? Math.max(1, Math.min(6, maxCountRaw)) : 6;
        try {
          const picker = new photoAccessHelper.PhotoViewPicker();
          const selectOpts = new photoAccessHelper.PhotoSelectOptions();
          selectOpts.MIMEType = photoAccessHelper.PhotoViewMIMETypes.IMAGE_TYPE;
          selectOpts.maxSelectNumber = maxCount;
          const selectRes = await picker.select(selectOpts);
          const uris = selectRes.photoUris ?? [];
          const out: Array<Map<string, Object>> = [];
          for (let i = 0; i < uris.length; i++) {
            const prepared = await this.prepareImageFromUri(uris[i], `photo_${i}`);
            if (prepared !== null) {
              out.push(prepared);
            }
          }
          result.success(out);
        } catch (_err) {
          result.success([]);
        }
        return;
      }

      case 'takePhoto': {
        try {
          const profile: cameraPicker.PickerProfile = {
            cameraPosition: camera.CameraPosition.CAMERA_POSITION_BACK,
          };
          const pickRes = await cameraPicker.pick(
            this.context,
            [cameraPicker.PickerMediaType.PHOTO],
            profile,
          );
          if (pickRes.resultCode === 0 && pickRes.resultUri && pickRes.resultUri.length > 0) {
            const prepared = await this.prepareImageFromUri(pickRes.resultUri, 'capture');
            result.success(prepared);
          } else {
            result.success(null);
          }
        } catch (_err) {
          result.success(null);
        }
        return;
      }

      case 'saveImageToGallery': {
        const bytesArg: Any = call.argument('bytes');
        const filename = String(call.argument('filename') ?? 'AgyPocket.jpg');
        const mimeType = String(call.argument('mimeType') ?? 'image/jpeg');
        if (!(bytesArg instanceof Uint8Array) || bytesArg.byteLength === 0) {
          result.error('EMPTY', '图片内容为空', null);
          return;
        }
        const msg = await this.saveToSystemGallery(bytesArg, filename, mimeType);
        result.success(msg);
        return;
      }

      case 'showTaskNotification': {
        const title = String(call.argument('title') ?? '');
        const projectName = String(call.argument('projectName') ?? '');
        const preview = String(call.argument('preview') ?? '');
        await this.publishTaskNotification(title, projectName, preview);
        result.success(null);
        return;
      }

      case 'requestNotificationPermission': {
        try {
          await notificationManager.requestEnableNotification(this.context);
        } catch (_err) {}
        result.success(null);
        return;
      }

      case 'setKeepScreenOn': {
        const enabled = call.argument('enabled') === true;
        try {
          const win = await window.getLastWindow(this.context);
          await win.setWindowKeepScreenOn(enabled);
        } catch (_err) {}
        result.success(null);
        return;
      }

      case 'getCacheSizeBytes': {
        result.success(this.computeTempCacheBytes());
        return;
      }

      case 'clearCache': {
        this.clearTempCache();
        result.success(null);
        return;
      }

      case 'voiceStartCall': {
        const srRaw: Any = call.argument('sampleRate');
        const sr = typeof srRaw === 'number' ? srRaw : 16000;
        const speakerOn = call.argument('speakerOn') !== false;
        const status = await this.voiceEngine.start(sr, speakerOn);
        result.success(status);
        return;
      }

      case 'voiceStopCall': {
        await this.voiceEngine.stop();
        result.success(null);
        return;
      }

      case 'voiceSetMuted': {
        this.voiceEngine.setMuted(call.argument('muted') === true);
        result.success(null);
        return;
      }

      case 'voiceSetSpeaker': {
        this.voiceEngine.setSpeaker(call.argument('speakerOn') !== false);
        result.success(null);
        return;
      }

      case 'voicePlayPcm': {
        const pcmArg: Any = call.argument('bytes');
        if (pcmArg instanceof Uint8Array) {
          this.voiceEngine.playPcmChunk(pcmArg);
        }
        result.success(null);
        return;
      }

      case 'voiceFlushPlayback': {
        this.voiceEngine.flushPlayback();
        result.success(null);
        return;
      }

      default:
        result.notImplemented();
        return;
    }
  }

  private async prepareImageFromUri(uri: string, fallbackPrefix: string): Promise<Map<string, Object> | null> {
    let fd: number = -1;
    let imgSource: image.ImageSource | null = null;
    let pixelMap: image.PixelMap | null = null;
    let packer: image.ImagePacker | null = null;
    try {
      const file = fileIo.openSync(uri, fileIo.OpenMode.READ_ONLY);
      fd = file.fd;
      imgSource = image.createImageSource(fd);
      const info = await imgSource.getImageInfo();
      const origW = info.size.width;
      const origH = info.size.height;
      const maxEdge = 1600;
      let targetW = origW;
      let targetH = origH;
      const maxSide = origW > origH ? origW : origH;
      if (maxSide > maxEdge && maxSide > 0) {
        const ratio = maxEdge / maxSide;
        targetW = Math.max(1, Math.round(origW * ratio));
        targetH = Math.max(1, Math.round(origH * ratio));
      }

      const decodeOpts: image.DecodingOptions = {
        desiredSize: { width: targetW, height: targetH },
      };
      pixelMap = await imgSource.createPixelMap(decodeOpts);
      packer = image.createImagePacker();
      const packOpts: image.PackingOption = { format: 'image/jpeg', quality: 88 };
      const packedBuf: ArrayBuffer = await packer.packToData(pixelMap, packOpts);
      const outBytes = new Uint8Array(packedBuf);

      const item = new Map<string, Object>();
      item.set('bytes', outBytes);
      item.set('mimeType', 'image/jpeg');
      item.set('filename', `${fallbackPrefix}_${Date.now()}.jpg`);
      return item;
    } catch (_err) {
      return null;
    } finally {
      try {
        await packer?.release();
      } catch (_e) {}
      try {
        await pixelMap?.release();
      } catch (_e) {}
      try {
        await imgSource?.release();
      } catch (_e) {}
      if (fd >= 0) {
        try {
          fileIo.closeSync(fd);
        } catch (_e) {}
      }
    }
  }

  private async saveToSystemGallery(bytes: Uint8Array, filename: string, mimeType: string): Promise<string> {
    const ext = mimeType === 'image/png' ? 'png' : 'jpg';
    const baseName = filename.replace(/\.[^.]+$/, '').replace(/[^a-zA-Z0-9_\-\u4e00-\u9fa5]/g, '_') || 'AgyPocket';
    const tempDir = `${this.context.cacheDir}/gallery_tmp`;
    if (!fileIo.accessSync(tempDir)) {
      fileIo.mkdirSync(tempDir);
    }
    const tempPath = `${tempDir}/${baseName}_${Date.now()}.${ext}`;
    const tmpFile = fileIo.openSync(tempPath, fileIo.OpenMode.CREATE | fileIo.OpenMode.READ_WRITE | fileIo.OpenMode.TRUNC);
    try {
      fileIo.writeSync(tmpFile.fd, bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength));
    } finally {
      fileIo.closeSync(tmpFile.fd);
    }

    const srcFileUri = fileUri.getUriFromPath(tempPath);
    const phAccessHelper = photoAccessHelper.getPhotoAccessHelper(this.context);
    const creationConfig: photoAccessHelper.PhotoCreationConfig = {
      title: `${baseName}_${Date.now() % 10000}`,
      fileNameExtension: ext,
      photoType: photoAccessHelper.PhotoType.IMAGE,
      subtype: photoAccessHelper.PhotoSubtype.DEFAULT,
    };
    const desUris = await phAccessHelper.showAssetsCreationDialog([srcFileUri], [creationConfig]);
    if (desUris.length === 0) {
      return '已取消保存到图库';
    }
    const dstFile = fileIo.openSync(desUris[0], fileIo.OpenMode.WRITE_ONLY);
    try {
      fileIo.writeSync(dstFile.fd, bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength));
    } finally {
      fileIo.closeSync(dstFile.fd);
    }
    try {
      fileIo.unlinkSync(tempPath);
    } catch (_e) {}
    return '已保存到鸿蒙系统图库';
  }

  private async publishTaskNotification(title: string, projectName: string, preview: string): Promise<void> {
    try {
      const enabled = await notificationManager.isNotificationEnabled();
      if (!enabled) return;
      const heading = projectName.length > 0 ? `任务已完成 · ${projectName}` : '任务已完成';
      const body = title.length > 0 ? `${title}：${preview || '点击查看最新回复'}` : (preview || '点击查看最新回复');
      const request: notificationManager.NotificationRequest = {
        id: Math.floor(Date.now() % 100000),
        content: {
          notificationContentType: notificationManager.ContentType.NOTIFICATION_CONTENT_BASIC_TEXT,
          normal: {
            title: heading,
            text: body,
          },
        },
      };
      await notificationManager.publish(request);
    } catch (_err) {}
  }

  private computeTempCacheBytes(): number {
    try {
      const dir = `${this.context.cacheDir}/gallery_tmp`;
      if (!fileIo.accessSync(dir)) return 0;
      const names = fileIo.listFileSync(dir);
      let total = 0;
      for (let i = 0; i < names.length; i++) {
        const st = fileIo.statSync(`${dir}/${names[i]}`);
        total += st.size;
      }
      return total;
    } catch (_err) {
      return 0;
    }
  }

  private clearTempCache(): void {
    try {
      const dir = `${this.context.cacheDir}/gallery_tmp`;
      if (fileIo.accessSync(dir)) {
        fileIo.rmdirSync(dir);
      }
    } catch (_err) {}
  }
}
