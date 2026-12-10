import http from '@ohos.net.http';
import { ApiEnvelope, HealthData, SiteConfig } from './Models';

// 生产环境走 Nginx 同源 /api；本地调试可改为 http://127.0.0.1:18081/api。
export const API_ORIGIN: string = 'https://888.zmvip.cn';
export const API_BASE: string = `${API_ORIGIN}/api`;

export class ApiClient {
  private baseUrl: string;

  constructor(baseUrl: string = API_BASE) {
    this.baseUrl = baseUrl;
  }

  private async get<T>(path: string): Promise<T> {
    const client = http.createHttp();
    try {
      const response = await client.request(`${this.baseUrl}${path}`, {
        method: http.RequestMethod.GET,
        header: {
          'Accept': 'application/json'
        },
        connectTimeout: 8000,
        readTimeout: 12000
      });
      const text = response.result as string;
      if (text.length === 0) {
        throw new Error(`网络请求失败 (${response.responseCode})`);
      }
      const envelope = JSON.parse(text) as ApiEnvelope<T>;
      if (envelope.code !== 0) {
        throw new Error(envelope.message);
      }
      return envelope.data;
    } finally {
      client.destroy();
    }
  }

  health(): Promise<HealthData> {
    return this.get<HealthData>('/healthz');
  }

  siteConfig(): Promise<SiteConfig> {
    return this.get<SiteConfig>('/site/config');
  }
}
