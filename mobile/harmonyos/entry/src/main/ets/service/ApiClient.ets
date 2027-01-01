import { fileIo, fileUri } from '@kit.CoreFileKit';
import { http } from '@kit.NetworkKit';
import {
  BridgeStatus,
  DeliveryItem,
  DirectoryResponse,
  HealthInfo,
  JsonMap,
  MediaAttachment,
  ProtocolParsers,
  TargetMode,
  TranscriptResponse,
  UsageLiveSnapshot,
  UsageOverviewResponse,
  asJsonMap,
  jsonBool,
  jsonObj,
  jsonStr,
  parseJsonObject,
} from '../model/Models';

export class ApiResult<T> {
  ok: boolean = false;
  unauthorized: boolean = false;
  httpCode: number = 0;
  error: string = '';
  data: T | null = null;

  static success<T>(data: T, httpCode: number = 200): ApiResult<T> {
    const r = new ApiResult<T>();
    r.ok = true;
    r.httpCode = httpCode;
    r.data = data;
    return r;
  }

  static unauthorizedErr<T>(message: string): ApiResult<T> {
    const r = new ApiResult<T>();
    r.ok = false;
    r.unauthorized = true;
    r.httpCode = 401;
    r.error = message;
    return r;
  }

  static fail<T>(message: string, httpCode: number = 0): ApiResult<T> {
    const r = new ApiResult<T>();
    r.ok = false;
    r.httpCode = httpCode;
    r.error = message;
    return r;
  }
}

export class DownloadedImage {
  bytes: Uint8Array = new Uint8Array(0);
  mimeType: string = 'image/jpeg';

  constructor(bytes: Uint8Array, mimeType: string) {
    this.bytes = bytes;
    this.mimeType = mimeType;
  }
}

export class ApiClient {
  private readonly connectTimeoutMs: number = 5000;
  private readonly readTimeoutMs: number = 20000;

  private trimTrailingSlash(url: string): string {
    let out = url.trim();
    while (out.endsWith('/')) {
      out = out.slice(0, out.length - 1);
    }
    return out;
  }

  async checkHealth(baseUrl: string): Promise<ApiResult<HealthInfo>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    return this.getJson<HealthInfo>(
      `${cleanBase}/api/health`,
      '',
      false,
      (json: JsonMap): HealthInfo => ProtocolParsers.parseHealth(json),
    );
  }

  async pairWithPin(baseUrl: string, pin: string): Promise<ApiResult<string>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    const payload: Record<string, Object> = {};
    payload['pin'] = pin.trim();
    const res = await this.postJson<string>(
      `${cleanBase}/api/pair`,
      '',
      payload,
      false,
      (json: JsonMap): string => jsonStr(json, 'token', ''),
    );
    if (res.ok) {
      const token = res.data !== null ? res.data.trim() : '';
      if (token.length === 0) {
        return ApiResult.fail<string>('配对响应缺少访问凭证');
      }
      return ApiResult.success<string>(token, res.httpCode);
    }
    return res;
  }

  async getStatus(baseUrl: string, token: string): Promise<ApiResult<BridgeStatus>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    return this.getJson<BridgeStatus>(
      `${cleanBase}/api/status`,
      token,
      true,
      (json: JsonMap): BridgeStatus => ProtocolParsers.parseBridgeStatus(json),
    );
  }

  async listConversations(
    baseUrl: string,
    token: string,
    projectId: string = '',
    limit: number = 80,
  ): Promise<ApiResult<DirectoryResponse>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    let query = `?limit=${limit}`;
    if (projectId.trim().length > 0) {
      query = `${query}&projectId=${encodeURIComponent(projectId.trim())}`;
    }
    return this.getJson<DirectoryResponse>(
      `${cleanBase}/api/conversations${query}`,
      token,
      true,
      (json: JsonMap): DirectoryResponse => ProtocolParsers.parseDirectory(json),
    );
  }

  /**
   * Fetches cleaned transcript messages for a conversation.
   * Matches real server route: `GET /api/conversations/:id/messages?limit=80`.
   */
  async getTranscript(
    baseUrl: string,
    token: string,
    conversationId: string,
    limit: number = 80,
  ): Promise<ApiResult<TranscriptResponse>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    const encodedId = encodeURIComponent(conversationId);
    return this.getJson<TranscriptResponse>(
      `${cleanBase}/api/conversations/${encodedId}/messages?limit=${limit}`,
      token,
      true,
      (json: JsonMap): TranscriptResponse => ProtocolParsers.parseTranscriptResponse(json),
    );
  }

  async getMessages(
    baseUrl: string,
    token: string,
    conversationId: string,
    limit: number = 80,
  ): Promise<ApiResult<TranscriptResponse>> {
    return this.getTranscript(baseUrl, token, conversationId, limit);
  }

  async sendMessage(
    baseUrl: string,
    token: string,
    text: string,
    target: TargetMode,
    conversationId: string,
    projectId: string,
    mediaIds: string[],
    clientName: string,
    inputSource: string = 'harmonyos_app_ime',
  ): Promise<ApiResult<DeliveryItem | null>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    const payload: Record<string, Object> = {};
    payload['text'] = text;
    payload['target'] = String(target);
    payload['conversationId'] = conversationId;
    payload['projectId'] = projectId;
    payload['mediaIds'] = mediaIds;
    payload['clientName'] = clientName;
    payload['inputSource'] = inputSource;

    return this.postJson<DeliveryItem | null>(
      `${cleanBase}/api/messages/send`,
      token,
      payload,
      true,
      (json: JsonMap): DeliveryItem | null => ProtocolParsers.parseDeliveryItem(jsonObj(json, 'item')),
    );
  }

  /**
   * Read-only fetch of recent delivery queue records (`GET /api/queue`).
   * Silently returns an empty list on legacy servers returning 404.
   */
  async fetchQueue(baseUrl: string, token: string): Promise<ApiResult<DeliveryItem[]>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    const res = await this.getJson<DeliveryItem[]>(
      `${cleanBase}/api/queue`,
      token,
      true,
      (json: JsonMap): DeliveryItem[] => ProtocolParsers.parseDeliveryQueue(json),
    );
    if (!res.ok && !res.unauthorized) {
      if (res.httpCode === 404 || res.error.toLowerCase().indexOf('api route not found') >= 0) {
        return ApiResult.success<DeliveryItem[]>([], 200);
      }
    }
    return res;
  }

  async getUsageOverview(
    baseUrl: string,
    token: string,
    range: string = '7d',
    sessionId: string = '',
    force: boolean = false,
  ): Promise<ApiResult<UsageOverviewResponse>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    let query = `?range=${encodeURIComponent(range)}`;
    if (sessionId.trim().length > 0) {
      query = `${query}&sessionId=${encodeURIComponent(sessionId.trim())}`;
    }
    if (force) {
      query = `${query}&force=1`;
    }
    return this.getJson<UsageOverviewResponse>(
      `${cleanBase}/api/usage/overview${query}`,
      token,
      true,
      (json: JsonMap): UsageOverviewResponse => ProtocolParsers.parseUsageOverview(json),
    );
  }

  async getUsageQuota(
    baseUrl: string,
    token: string,
    force: boolean = false,
  ): Promise<ApiResult<UsageLiveSnapshot>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    const q = force ? '?force=1' : '';
    return this.getJson<UsageLiveSnapshot>(
      `${cleanBase}/api/usage/quota${q}`,
      token,
      true,
      (json: JsonMap): UsageLiveSnapshot => {
        const snap = ProtocolParsers.parseUsageLiveSnapshot(json);
        return snap !== null ? snap : new UsageLiveSnapshot();
      },
    );
  }

  async uploadImage(
    baseUrl: string,
    token: string,
    bytes: Uint8Array,
    mimeType: string,
    filename: string,
  ): Promise<ApiResult<MediaAttachment>> {
    const cleanBase = this.trimTrailingSlash(baseUrl);
    const safeMime = mimeType.trim().length > 0 ? mimeType.trim() : 'image/jpeg';
    const safeName = encodeURIComponent(filename.trim().length > 0 ? filename.trim() : 'photo.jpg');
    const req = http.createHttp();
    try {
      const headers: Record<string, string> = {};
      headers['Authorization'] = `Bearer ${token}`;
      headers['Accept'] = 'application/json';
      headers['Content-Type'] = safeMime;
      headers['X-File-Name'] = safeName;

      const bodyBuf: ArrayBuffer = bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength);
      const options: http.HttpRequestOptions = {
        method: http.RequestMethod.POST,
        header: headers,
        extraData: bodyBuf,
        expectDataType: http.HttpDataType.STRING,
        connectTimeout: this.connectTimeoutMs,
        readTimeout: 30000,
        usingCache: false,
      };
      const resp = await req.request(`${cleanBase}/api/media/upload`, options);
      return this.parseJsonHttpResponse<MediaAttachment>(
        resp,
        true,
        (json: JsonMap): MediaAttachment => {
          const media = ProtocolParsers.parseMediaAttachment(jsonObj(json, 'media'));
          if (media === null) {
            throw new Error('服务器未返回有效的图片元数据');
          }
          return media;
        },
      );
    } catch (err) {
      return ApiResult.fail<MediaAttachment>(this.formatNetworkError(err));
    } finally {
      req.destroy();
    }
  }

  async downloadImageBytes(fullUrl: string, token: string): Promise<ApiResult<DownloadedImage>> {
    const req = http.createHttp();
    try {
      const headers: Record<string, string> = {};
      if (token.trim().length > 0) {
        headers['Authorization'] = `Bearer ${token}`;
      }
      const options: http.HttpRequestOptions = {
        method: http.RequestMethod.GET,
        header: headers,
        expectDataType: http.HttpDataType.ARRAY_BUFFER,
        connectTimeout: this.connectTimeoutMs,
        readTimeout: 25000,
        usingCache: true,
      };
      const resp = await req.request(fullUrl, options);
      if (resp.responseCode === 401) {
        return ApiResult.unauthorizedErr<DownloadedImage>('配对凭证已失效，请重新连接');
      }
      if (resp.responseCode < 200 || resp.responseCode >= 300) {
        return ApiResult.fail<DownloadedImage>(`下载图片失败 (${resp.responseCode})`, resp.responseCode);
      }
      if (!(resp.result instanceof ArrayBuffer) || resp.result.byteLength === 0) {
        return ApiResult.fail<DownloadedImage>('图片内容为空', resp.responseCode);
      }
      const headerMap = asJsonMap(resp.header);
      let mime = jsonStr(headerMap, 'content-type', '');
      if (mime.length === 0) {
        mime = jsonStr(headerMap, 'Content-Type', 'image/jpeg');
      }
      const semiIdx = mime.indexOf(';');
      if (semiIdx >= 0) {
        mime = mime.slice(0, semiIdx).trim();
      }
      if (mime.length === 0) {
        mime = 'image/jpeg';
      }
      return ApiResult.success<DownloadedImage>(
        new DownloadedImage(new Uint8Array(resp.result), mime),
        resp.responseCode,
      );
    } catch (err) {
      return ApiResult.fail<DownloadedImage>(this.formatNetworkError(err));
    } finally {
      req.destroy();
    }
  }

  /**
   * Downloads an authenticated image with Bearer Token into local app cache directory
   * and returns a `file://` URI directly consumable by ArkUI `Image(uri)`.
   */
  async fetchImageToLocalCache(
    fullUrl: string,
    token: string,
    cacheDir: string,
    mediaId: string,
  ): Promise<ApiResult<string>> {
    const safeId = mediaId.replace(/[^a-zA-Z0-9_\-]/g, '_');
    const cachedPath = `${cacheDir}/img_${safeId}.img`;
    try {
      if (!fileIo.accessSync(cacheDir)) {
        fileIo.mkdirSync(cacheDir);
      }
      if (fileIo.accessSync(cachedPath)) {
        const st = fileIo.statSync(cachedPath);
        if (st.size > 0) {
          return ApiResult.success<string>(fileUri.getUriFromPath(cachedPath), 200);
        }
      }
    } catch (_err) {
      // proceed to download
    }

    const dl = await this.downloadImageBytes(fullUrl, token);
    if (!dl.ok || dl.data === null) {
      if (dl.unauthorized) {
        return ApiResult.unauthorizedErr<string>(dl.error);
      }
      return ApiResult.fail<string>(dl.error, dl.httpCode);
    }

    try {
      if (!fileIo.accessSync(cacheDir)) {
        fileIo.mkdirSync(cacheDir);
      }
      const file = fileIo.openSync(
        cachedPath,
        fileIo.OpenMode.CREATE | fileIo.OpenMode.READ_WRITE | fileIo.OpenMode.TRUNC,
      );
      try {
        const b = dl.data.bytes;
        fileIo.writeSync(file.fd, b.buffer.slice(b.byteOffset, b.byteOffset + b.byteLength));
      } finally {
        fileIo.closeSync(file.fd);
      }
      return ApiResult.success<string>(fileUri.getUriFromPath(cachedPath), 200);
    } catch (_err) {
      return ApiResult.fail<string>('写入图片缓存失败');
    }
  }

  private async getJson<T>(
    url: string,
    token: string,
    treat401AsAuthRevoked: boolean,
    parser: (json: JsonMap) => T,
  ): Promise<ApiResult<T>> {
    const req = http.createHttp();
    try {
      const headers: Record<string, string> = {};
      headers['Accept'] = 'application/json';
      if (token.trim().length > 0) {
        headers['Authorization'] = `Bearer ${token}`;
      }
      const options: http.HttpRequestOptions = {
        method: http.RequestMethod.GET,
        header: headers,
        expectDataType: http.HttpDataType.STRING,
        connectTimeout: this.connectTimeoutMs,
        readTimeout: this.readTimeoutMs,
        usingCache: false,
      };
      const resp = await req.request(url, options);
      return this.parseJsonHttpResponse<T>(resp, treat401AsAuthRevoked, parser);
    } catch (err) {
      return ApiResult.fail<T>(this.formatNetworkError(err));
    } finally {
      req.destroy();
    }
  }

  private async postJson<T>(
    url: string,
    token: string,
    payload: Record<string, Object>,
    treat401AsAuthRevoked: boolean,
    parser: (json: JsonMap) => T,
  ): Promise<ApiResult<T>> {
    const req = http.createHttp();
    try {
      const headers: Record<string, string> = {};
      headers['Accept'] = 'application/json';
      headers['Content-Type'] = 'application/json; charset=utf-8';
      if (token.trim().length > 0) {
        headers['Authorization'] = `Bearer ${token}`;
      }
      const options: http.HttpRequestOptions = {
        method: http.RequestMethod.POST,
        header: headers,
        extraData: JSON.stringify(payload),
        expectDataType: http.HttpDataType.STRING,
        connectTimeout: this.connectTimeoutMs,
        readTimeout: this.readTimeoutMs,
        usingCache: false,
      };
      const resp = await req.request(url, options);
      return this.parseJsonHttpResponse<T>(resp, treat401AsAuthRevoked, parser);
    } catch (err) {
      return ApiResult.fail<T>(this.formatNetworkError(err));
    } finally {
      req.destroy();
    }
  }

  private parseJsonHttpResponse<T>(
    resp: http.HttpResponse,
    treat401AsAuthRevoked: boolean,
    parser: (json: JsonMap) => T,
  ): ApiResult<T> {
    const code = resp.responseCode;
    const rawStr = typeof resp.result === 'string' ? resp.result : '';
    const json: JsonMap = parseJsonObject(rawStr) ?? ({} as JsonMap);

    if (code === 401) {
      const errMsg = jsonStr(json, 'error', '配对凭证已失效，请重新扫码或输入配对码');
      if (treat401AsAuthRevoked) {
        return ApiResult.unauthorizedErr<T>(errMsg);
      }
      return ApiResult.fail<T>(errMsg, 401);
    }

    const okFlag = jsonBool(json, 'ok', true);
    if (code < 200 || code >= 300 || !okFlag) {
      const errMsg = jsonStr(json, 'error', `请求失败 (${code})`);
      return ApiResult.fail<T>(errMsg, code);
    }

    try {
      return ApiResult.success<T>(parser(json), code);
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      return ApiResult.fail<T>(`解析响应失败：${msg}`, code);
    }
  }

  private formatNetworkError(err: Object): string {
    const msg = err instanceof Error ? err.message : String(err);
    const low = msg.toLowerCase();
    if (low.indexOf('timeout') >= 0 || low.indexOf('2300028') >= 0) {
      return '连接超时，请确认手机与电脑在同一局域网';
    }
    if (low.indexOf('refused') >= 0 || low.indexOf('2300007') >= 0) {
      return '无法连接到电脑端服务，请确认地址正确且电脑端已启动 AgyPocket';
    }
    if (low.indexOf('resolve') >= 0 || low.indexOf('2300006') >= 0) {
      return '无法解析服务器地址，请检查局域网 IP';
    }
    return msg.length > 0 ? `网络通信失败：${msg}` : '网络通信失败，请检查局域网连接';
  }
}
