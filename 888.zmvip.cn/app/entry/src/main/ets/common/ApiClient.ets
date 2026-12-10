import http from '@ohos.net.http';
import {
  AdminOverview,
  ApiEnvelope,
  AppVersionRow,
  AssetRow,
  AuthResult,
  ConfirmedResult,
  CreateNotificationPayload,
  CreateTransferPayload,
  FeedbackRow,
  HealthData,
  IdResult,
  IndexRow,
  MeResult,
  MyStockRow,
  NetValueRow,
  NoteRow,
  NotificationPage,
  NotificationRow,
  OkResult,
  Overview,
  Paged,
  ProductRow,
  Profile,
  SiteConfig,
  StockRow,
  TransferRow,
} from './Models';

// 生产环境走 Nginx 同源 /api；本地调试可改为 http://127.0.0.1:18081/api。
export const API_ORIGIN: string = 'https://888.zmvip.cn';
export const API_BASE: string = `${API_ORIGIN}/api`;

export class ApiClient {
  private baseUrl: string;
  private token: string = '';

  constructor(baseUrl: string = API_BASE) {
    this.baseUrl = baseUrl;
  }

  setToken(value: string): void {
    this.token = value;
  }

  getToken(): string {
    return this.token;
  }

  hasToken(): boolean {
    return this.token.length > 0;
  }

  private async request<T>(path: string, method: http.RequestMethod, body: string): Promise<T> {
    const client = http.createHttp();
    try {
      const options: http.HttpRequestOptions = {
        method: method,
        header: {
          'Accept': 'application/json',
          'Content-Type': 'application/json',
          'Authorization': this.token.length > 0 ? `Bearer ${this.token}` : ''
        },
        connectTimeout: 8000,
        readTimeout: 15000
      };
      if (body.length > 0) {
        options.extraData = body;
      }
      const response = await client.request(`${this.baseUrl}${path}`, options);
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

  private get<T>(path: string): Promise<T> {
    return this.request<T>(path, http.RequestMethod.GET, '');
  }

  private post<T>(path: string, body: string): Promise<T> {
    return this.request<T>(path, http.RequestMethod.POST, body);
  }

  private put<T>(path: string, body: string): Promise<T> {
    return this.request<T>(path, http.RequestMethod.PUT, body);
  }

  private del<T>(path: string): Promise<T> {
    return this.request<T>(path, http.RequestMethod.DELETE, '');
  }

  health(): Promise<HealthData> {
    return this.get<HealthData>('/healthz');
  }

  siteConfig(): Promise<SiteConfig> {
    return this.get<SiteConfig>('/site/config');
  }

  async login(account: string, password: string): Promise<AuthResult> {
    const payload: LoginPayload = { account: account, password: password };
    const result = await this.post<AuthResult>('/auth/login', JSON.stringify(payload));
    this.token = result.token;
    return result;
  }

  me(): Promise<MeResult> {
    return this.get<MeResult>('/auth/me');
  }

  overview(): Promise<Overview> {
    return this.get<Overview>('/overview');
  }

  dailyAssets(from: string, to: string): Promise<AssetRow[]> {
    return this.get<AssetRow[]>(`/assets/daily${range(from, to)}`);
  }

  netValues(from: string, to: string): Promise<NetValueRow[]> {
    return this.get<NetValueRow[]>(`/net-values${range(from, to)}`);
  }

  transfers(page: number = 1, size: number = 20): Promise<Paged<TransferRow>> {
    return this.get<Paged<TransferRow>>(`/transfers?page=${page}&size=${size}`);
  }

  createTransfer(payload: CreateTransferPayload): Promise<IdResult> {
    return this.post<IdResult>('/transfers', JSON.stringify(payload));
  }

  confirmTransfer(id: number): Promise<ConfirmedResult> {
    return this.post<ConfirmedResult>(`/transfers/${id}/confirm`, '');
  }

  stocks(): Promise<StockRow[]> {
    return this.get<StockRow[]>('/stocks');
  }

  myStocks(): Promise<MyStockRow[]> {
    return this.get<MyStockRow[]>('/my/stocks');
  }

  indices(): Promise<IndexRow[]> {
    return this.get<IndexRow[]>('/stocks/indices');
  }

  products(): Promise<ProductRow[]> {
    return this.get<ProductRow[]>('/products');
  }

  notifications(page: number = 1, size: number = 30): Promise<NotificationPage> {
    return this.get<NotificationPage>(`/notifications?page=${page}&size=${size}`);
  }

  readNotification(id: number): Promise<OkResult> {
    return this.post<OkResult>(`/notifications/${id}/read`, '');
  }

  notes(): Promise<NoteRow[]> {
    return this.get<NoteRow[]>('/trading-notes');
  }

  createNote(payload: NotePayload): Promise<IdResult> {
    return this.post<IdResult>('/trading-notes', JSON.stringify(payload));
  }

  updateNote(id: number, payload: NotePayload): Promise<OkResult> {
    return this.put<OkResult>(`/trading-notes/${id}`, JSON.stringify(payload));
  }

  deleteNote(id: number): Promise<OkResult> {
    return this.del<OkResult>(`/trading-notes/${id}`);
  }

  latestApp(platform: string = 'android'): Promise<AppVersionRow> {
    return this.get<AppVersionRow>(`/app/latest?platform=${platform}`);
  }

  adminOverview(): Promise<AdminOverview> {
    return this.get<AdminOverview>('/admin/overview');
  }

  adminProfiles(page: number = 1, size: number = 50): Promise<Paged<Profile>> {
    return this.get<Paged<Profile>>(`/admin/profiles?page=${page}&size=${size}`);
  }

  adminTransfers(page: number = 1, size: number = 50): Promise<Paged<TransferRow>> {
    return this.get<Paged<TransferRow>>(`/admin/transfers?page=${page}&size=${size}`);
  }

  adminConfirmTransfer(id: number): Promise<OkResult> {
    return this.post<OkResult>(`/admin/transfers/${id}/confirm`, '');
  }

  adminNotifications(page: number = 1, size: number = 50): Promise<Paged<NotificationRow>> {
    return this.get<Paged<NotificationRow>>(`/admin/notifications?page=${page}&size=${size}`);
  }

  adminCreateNotification(payload: CreateNotificationPayload): Promise<OkResult> {
    return this.post<OkResult>('/admin/notifications', JSON.stringify(payload));
  }

  adminAppVersions(): Promise<AppVersionRow[]> {
    return this.get<AppVersionRow[]>('/admin/app-versions');
  }

  adminFeedback(page: number = 1, size: number = 50): Promise<Paged<FeedbackRow>> {
    return this.get<Paged<FeedbackRow>>(`/admin/feedback?page=${page}&size=${size}`);
  }
}

interface LoginPayload {
  account: string;
  password: string;
}

export interface NotePayload {
  stock_code: string;
  stock_name: string;
  title: string;
  content: string;
  tags: string;
}

function range(from: string, to: string): string {
  return `?from=${from}&to=${to}`;
}