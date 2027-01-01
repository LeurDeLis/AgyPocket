import { Want, common } from '@kit.AbilityKit';
import { updateManager } from '@kit.AppGalleryKit';
import { window } from '@kit.ArkUI';
import { BusinessError, deviceInfo, pasteboard } from '@kit.BasicServicesKit';
import { camera, cameraPicker } from '@kit.CameraKit';
import { fileIo, fileUri } from '@kit.CoreFileKit';
import { image } from '@kit.ImageKit';
import { photoAccessHelper } from '@kit.MediaLibraryKit';
import { notificationManager } from '@kit.NotificationKit';
import { scanBarcode, scanCore } from '@kit.ScanKit';
import { AppBuildMeta, PendingImageItem } from '../model/Models';

const MAX_UPLOAD_EDGE: number = 1600;
const JPEG_QUALITY: number = 88;

export class HarmonyNativeService {
  private context: common.UIAbilityContext | null = null;

  init(context: common.UIAbilityContext): void {
    this.context = context;
  }

  getContext(): common.UIAbilityContext | null {
    return this.context;
  }

  getDeviceModel(): string {
    const market = deviceInfo.marketName;
    if (market && market.trim().length > 0) {
      return market.trim();
    }
    const model = deviceInfo.productModel;
    if (model && model.trim().length > 0) {
      return model.trim();
    }
    return 'HarmonyOS';
  }

  getClientName(): string {
    const label = `HarmonyOS (${this.getDeviceModel()})`;
    return label.length > 48 ? label.slice(0, 48) : label;
  }

  isTabletDevice(): boolean {
    const dt = deviceInfo.deviceType;
    return dt === 'tablet' || dt === '2in1';
  }

  getImageCacheDir(): string {
    if (this.context === null) {
      return '';
    }
    return `${this.context.cacheDir}/agy_images`;
  }

  private getPendingTempDir(): string {
    if (this.context === null) {
      return '';
    }
    return `${this.context.cacheDir}/pending_tmp`;
  }

  private getGalleryTempDir(): string {
    if (this.context === null) {
      return '';
    }
    return `${this.context.cacheDir}/gallery_tmp`;
  }

  /**
   * Launches system Huawei ScanKit QR code scanner (`@kit.ScanKit`).
   */
  async scanQrCode(): Promise<string | null> {
    if (this.context === null) {
      return null;
    }
    try {
      const options: scanBarcode.ScanOptions = {
        scanTypes: [scanCore.ScanType.QR_CODE],
        enableMultiMode: false,
        enableAlbum: true,
      };
      const result = await scanBarcode.startScanForResult(this.context, options);
      if (result !== undefined && result !== null && result.originalValue && result.originalValue.length > 0) {
        return result.originalValue;
      }
      return null;
    } catch (_err) {
      return null;
    }
  }

  /**
   * Picks up to `maxCount` (capped at 6) images from system gallery (`@kit.MediaLibraryKit`),
   * decodes & compresses via `@kit.ImageKit` + `@kit.CoreFileKit`.
   */
  async pickImages(maxCount: number): Promise<PendingImageItem[]> {
    if (this.context === null) {
      return [];
    }
    const safeMax = Math.max(1, Math.min(6, maxCount));
    try {
      const picker = new photoAccessHelper.PhotoViewPicker();
      const selectOpts = new photoAccessHelper.PhotoSelectOptions();
      selectOpts.MIMEType = photoAccessHelper.PhotoViewMIMETypes.IMAGE_TYPE;
      selectOpts.maxSelectNumber = safeMax;
      const selectRes = await picker.select(selectOpts);
      const uris: string[] = selectRes.photoUris ? selectRes.photoUris : [];
      const out: PendingImageItem[] = [];
      for (let i = 0; i < uris.length; i++) {
        const prepared = await this.prepareImageFromUri(uris[i], `photo_${i}`);
        if (prepared !== null) {
          out.push(prepared);
        }
      }
      return out;
    } catch (_err) {
      return [];
    }
  }

  /**
   * Captures a single photo using HarmonyOS system CameraPicker (no microphone / runtime camera perm required).
   */
  async takePhoto(): Promise<PendingImageItem | null> {
    if (this.context === null) {
      return null;
    }
    try {
      const profile: cameraPicker.PickerProfile = {
        cameraPosition: camera.CameraPosition.CAMERA_POSITION_BACK,
      };
      const res = await cameraPicker.pick(
        this.context,
        [cameraPicker.PickerMediaType.PHOTO],
        profile,
      );
      if (res.resultCode === 0 && res.resultUri && res.resultUri.length > 0) {
        return await this.prepareImageFromUri(res.resultUri, 'capture');
      }
      return null;
    } catch (_err) {
      return null;
    }
  }

  /**
   * Saves downloaded image bytes into the HarmonyOS system gallery via PhotoAccessHelper creation dialog.
   */
  async saveImageToGallery(bytes: Uint8Array, filename: string, mimeType: string): Promise<string> {
    if (this.context === null || bytes.byteLength === 0) {
      return '图片内容为空，无法保存';
    }
    const ext = mimeType === 'image/png' ? 'png' : 'jpg';
    const rawBase = filename.replace(/\.[^.]+$/, '').replace(/[^a-zA-Z0-9_\-\u4e00-\u9fa5]/g, '_');
    const baseName = rawBase.length > 0 ? rawBase : 'AgyPocket';
    const tempDir = this.getGalleryTempDir();
    const tempPath = `${tempDir}/${baseName}_${Date.now()}.${ext}`;
    try {
      if (!fileIo.accessSync(tempDir)) {
        fileIo.mkdirSync(tempDir);
      }
      const tmpFile = fileIo.openSync(
        tempPath,
        fileIo.OpenMode.CREATE | fileIo.OpenMode.READ_WRITE | fileIo.OpenMode.TRUNC,
      );
      try {
        fileIo.writeSync(tmpFile.fd, bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength));
      } finally {
        fileIo.closeSync(tmpFile.fd);
      }
    } catch (_writeErr) {
      return '写入临时文件失败，无法保存到图库';
    }

    try {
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
      return '已保存到鸿蒙系统图库';
    } catch (_err) {
      return '保存到图库失败，请稍后重试';
    } finally {
      try {
        if (fileIo.accessSync(tempPath)) {
          fileIo.unlinkSync(tempPath);
        }
      } catch (_e) {
        // ignore
      }
    }
  }

  /**
   * Computes total local image cache bytes across cached media and temporary preview folders.
   */
  computeImageCacheBytes(): number {
    if (this.context === null) {
      return 0;
    }
    const dirs: string[] = [
      this.getImageCacheDir(),
      this.getGalleryTempDir(),
      this.getPendingTempDir(),
    ];
    let total = 0;
    for (let i = 0; i < dirs.length; i++) {
      total += this.dirBytes(dirs[i]);
    }
    return total;
  }

  clearImageCache(): void {
    if (this.context === null) {
      return;
    }
    const dirs: string[] = [
      this.getImageCacheDir(),
      this.getGalleryTempDir(),
      this.getPendingTempDir(),
    ];
    for (let i = 0; i < dirs.length; i++) {
      const dir = dirs[i];
      try {
        if (fileIo.accessSync(dir)) {
          fileIo.rmdirSync(dir);
        }
      } catch (_err) {
        // ignore
      }
    }
  }

  async setKeepScreenOn(enabled: boolean): Promise<void> {
    if (this.context === null) {
      return;
    }
    try {
      const win = await window.getLastWindow(this.context);
      await win.setWindowKeepScreenOn(enabled);
    } catch (_err) {
      // ignore
    }
  }

  async syncSystemBars(isDark: boolean): Promise<void> {
    if (this.context === null) {
      return;
    }
    try {
      const win = await window.getLastWindow(this.context);
      const props: window.SystemBarProperties = {
        statusBarColor: '#00000000',
        navigationBarColor: '#00000000',
        statusBarContentColor: isDark ? '#F2F3F5' : '#1E1E1E',
        navigationBarContentColor: isDark ? '#F2F3F5' : '#1E1E1E',
      };
      await win.setWindowSystemBarProperties(props);
    } catch (_err) {
      // ignore
    }
  }

  async requestNotificationPermission(): Promise<void> {
    if (this.context === null) {
      return;
    }
    try {
      await notificationManager.requestEnableNotification(this.context);
    } catch (_err) {
      // user declined or already granted
    }
  }

  async publishTaskNotification(title: string, projectName: string, preview: string): Promise<void> {
    try {
      const enabled = await notificationManager.isNotificationEnabled();
      if (!enabled) {
        return;
      }
      const heading = projectName.trim().length > 0 ? `任务已完成 · ${projectName.trim()}` : '任务已完成';
      const bodyPreview = preview.trim().length > 0 ? preview.trim() : '点击查看最新回复';
      const body = title.trim().length > 0 ? `${title.trim()}：${bodyPreview}` : bodyPreview;
      const req: notificationManager.NotificationRequest = {
        id: Math.floor(Date.now() % 100000),
        content: {
          notificationContentType: notificationManager.ContentType.NOTIFICATION_CONTENT_BASIC_TEXT,
          normal: {
            title: heading,
            text: body,
          },
        },
      };
      await notificationManager.publish(req);
    } catch (_err) {
      // ignore notification failure
    }
  }

  /**
   * HarmonyOS NEXT compliant update check & AppGallery guidance (zero HAP sideloading).
   */
  async openAppGalleryUpdate(): Promise<string> {
    if (this.context === null) {
      return '请前往华为应用市场检查更新';
    }
    try {
      const res = await updateManager.checkAppUpdate(this.context);
      if (res.updateAvailable === updateManager.UpdateAvailableCode.LATER_VERSION_EXIST) {
        await updateManager.showUpdateDialog(this.context);
        return '已拉起华为应用市场更新弹窗';
      }
      return '当前已是华为应用市场最新版本';
    } catch (_err) {
      // Fallback: open AppGallery detail page via Want (strictly store-compliant)
      try {
        const want: Want = {
          action: 'ohos.want.action.appdetail',
          uri: `store://appgallery.huawei.com/app/detail?id=${AppBuildMeta.BUNDLE_NAME}`,
        };
        await this.context.startAbility(want);
        return '已前往华为应用市场查看版本更新';
      } catch (_wantErr) {
        return '请打开华为应用市场搜索 AgyPocket 检查更新（鸿蒙 NEXT 不支持应用内侧载安装）';
      }
    }
  }

  async copyToClipboard(text: string): Promise<boolean> {
    try {
      const data = pasteboard.createData(pasteboard.MIMETYPE_TEXT_PLAIN, text);
      const sysBoard = pasteboard.getSystemPasteboard();
      await sysBoard.setData(data);
      return true;
    } catch (_err) {
      return false;
    }
  }

  private async prepareImageFromUri(uri: string, prefix: string): Promise<PendingImageItem | null> {
    let fd = -1;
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
      let targetW = origW;
      let targetH = origH;
      const maxSide = origW > origH ? origW : origH;
      if (maxSide > MAX_UPLOAD_EDGE && maxSide > 0) {
        const ratio = MAX_UPLOAD_EDGE / maxSide;
        targetW = Math.max(1, Math.round(origW * ratio));
        targetH = Math.max(1, Math.round(origH * ratio));
      }

      const decodeOpts: image.DecodingOptions = {
        desiredSize: { width: targetW, height: targetH },
      };
      pixelMap = await imgSource.createPixelMap(decodeOpts);
      packer = image.createImagePacker();
      const packOpts: image.PackingOption = {
        format: 'image/jpeg',
        quality: JPEG_QUALITY,
      };
      const packedBuf: ArrayBuffer = await packer.packToData(pixelMap, packOpts);
      const outBytes = new Uint8Array(packedBuf);

      const stamp = Date.now();
      const filename = `${prefix}_${stamp}.jpg`;
      let previewUri = uri;

      const tmpDir = this.getPendingTempDir();
      if (tmpDir.length > 0) {
        try {
          if (!fileIo.accessSync(tmpDir)) {
            fileIo.mkdirSync(tmpDir);
          }
          const previewPath = `${tmpDir}/${filename}`;
          const pf = fileIo.openSync(
            previewPath,
            fileIo.OpenMode.CREATE | fileIo.OpenMode.READ_WRITE | fileIo.OpenMode.TRUNC,
          );
          try {
            fileIo.writeSync(pf.fd, packedBuf);
          } finally {
            fileIo.closeSync(pf.fd);
          }
          previewUri = fileUri.getUriFromPath(previewPath);
        } catch (_e) {
          previewUri = uri;
        }
      }

      const item = new PendingImageItem();
      item.id = `${prefix}_${stamp}_${Math.floor(Math.random() * 10000)}`;
      item.uri = uri;
      item.previewUri = previewUri;
      item.filename = filename;
      item.mimeType = 'image/jpeg';
      item.bytes = outBytes;
      item.sizeBytes = outBytes.byteLength;
      return item;
    } catch (_err) {
      return null;
    } finally {
      if (packer !== null) {
        try {
          await packer.release();
        } catch (_e) {
          // ignore
        }
      }
      if (pixelMap !== null) {
        try {
          await pixelMap.release();
        } catch (_e) {
          // ignore
        }
      }
      if (imgSource !== null) {
        try {
          await imgSource.release();
        } catch (_e) {
          // ignore
        }
      }
      if (fd >= 0) {
        try {
          fileIo.closeSync(fd);
        } catch (_e) {
          // ignore
        }
      }
    }
  }

  private dirBytes(dirPath: string): number {
    if (dirPath.length === 0) {
      return 0;
    }
    try {
      if (!fileIo.accessSync(dirPath)) {
        return 0;
      }
      const names = fileIo.listFileSync(dirPath);
      let total = 0;
      for (let i = 0; i < names.length; i++) {
        try {
          const st = fileIo.statSync(`${dirPath}/${names[i]}`);
          total += st.size;
        } catch (_e) {
          // skip
        }
      }
      return total;
    } catch (_err) {
      return 0;
    }
  }
}
