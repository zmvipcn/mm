import http from '@ohos.net.http';
import {
  AdminOverview,
  AddAssetPayload,
  ApiEnvelope,
  AppVersionRow,
  AssetRow,
  AuthResult,
  ConfirmedResult,
  CreateNotificationPayload,
  ActionMessage,
  ChangeRequest,
  CreateTransferPayload,
  FeedbackRow,
  FriendUser,
  FundAssetSnapshot,
  FundDetail,
  FundRequestResult,
  FundSummary,
  FundTransfer,
  HealthData,
  IdResult,
  IndexRow,
  InvestOptions,
  InvestRequestPayload,
  InvestSummary,
  IdMessage,
  ManagerProduct,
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
  ReturnChart,
  TTradingResult,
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

  addAsset(payload: AddAssetPayload): Promise<IdMessage> {
    return this.post<IdMessage>('/assets/daily', JSON.stringify(payload));
  }

  deleteAsset(id: number): Promise<ActionMessage> {
    return this.del<ActionMessage>(`/assets/daily/${id}`);
  }

  assetReturnChart(period: string, startDate: string = '', endDate: string = ''): Promise<ReturnChart> {
    let query = `?period=${encodeURIComponent(period)}`;
    if (startDate.length > 0) query += `&start_date=${encodeURIComponent(startDate)}`;
    if (endDate.length > 0) query += `&end_date=${encodeURIComponent(endDate)}`;
    return this.get<ReturnChart>(`/assets/return-chart${query}`);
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

  fundSummary(page: number = 1, size: number = 20, date: string = '', product: string = '',
    investor: string = '', type: string = ''): Promise<FundSummary> {
    let query = `?page=${page}&size=${size}`;
    if (date.length > 0) query += `&date=${encodeURIComponent(date)}`;
    if (product.length > 0) query += `&product=${encodeURIComponent(product)}`;
    if (investor.length > 0) query += `&investor=${encodeURIComponent(investor)}`;
    if (type.length > 0) query += `&type=${encodeURIComponent(type)}`;
    return this.get<FundSummary>(`/fund/summary${query}`);
  }

  fundInvestorDetail(investorId: number, productId: string): Promise<FundDetail> {
    return this.get<FundDetail>(`/fund/investor-detail?investor_id=${investorId}&product_id=${encodeURIComponent(productId)}`);
  }

  editInvestor(id: number, startDate: string, notes: string, password: string): Promise<ActionMessage> {
    const body: string = JSON.stringify({
      start_date: startDate,
      notes: notes,
      password: password
    });
    return this.post<ActionMessage>(`/fund/investors/${id}/edit`, body);
  }

  removeInvestor(id: number, password: string): Promise<ActionMessage> {
    return this.post<ActionMessage>(`/fund/investors/${id}/remove`, JSON.stringify({ password: password }));
  }

  toggleProduct(id: number): Promise<ActionMessage> {
    return this.post<ActionMessage>(`/fund/products/${id}/toggle`, '');
  }

  fundTransferAction(id: number, action: string, password: string): Promise<ActionMessage> {
    return this.post<ActionMessage>(`/fund/transfers/${id}/${action}`, JSON.stringify({ password: password }));
  }

  fundChangeAction(id: number, action: string, password: string): Promise<ActionMessage> {
    return this.post<ActionMessage>(`/fund/change-requests/${id}/${action}`, JSON.stringify({ password: password }));
  }

  investSummary(page: number = 1, size: number = 20, date: string = '', product: string = '',
    manager: string = '', type: string = ''): Promise<InvestSummary> {
    let query = `?page=${page}&size=${size}`;
    if (date.length > 0) query += `&date=${encodeURIComponent(date)}`;
    if (product.length > 0) query += `&product=${encodeURIComponent(product)}`;
    if (manager.length > 0) query += `&manager=${encodeURIComponent(manager)}`;
    if (type.length > 0) query += `&type=${encodeURIComponent(type)}`;
    return this.get<InvestSummary>(`/invest/summary${query}`);
  }

  investOptions(): Promise<InvestOptions> {
    return this.get<InvestOptions>('/invest/options');
  }

  investDetail(managerId: number, productId: string): Promise<FundDetail> {
    return this.get<FundDetail>(`/invest/detail?manager_id=${managerId}&product_id=${encodeURIComponent(productId)}`);
  }

  friendList(keyword: string = '', includeSelf: boolean = false): Promise<FriendUser[]> {
    let query = '';
    if (keyword.length > 0) query = `?keyword=${encodeURIComponent(keyword)}&include_self=${includeSelf ? 1 : 0}`;
    else if (includeSelf) query = '?include_self=1';
    return this.get<FriendUser[]>(`/friend-list${query}`);
  }

  managerProducts(managerId: number, transferType: string = ''): Promise<ManagerProduct[]> {
    let query = `?manager_id=${managerId}`;
    if (transferType.length > 0) query += `&transfer_type=${encodeURIComponent(transferType)}`;
    return this.get<ManagerProduct[]>(`/manager-products${query}`);
  }

  myFundAsset(id: number, productId: string = '', date: string = ''): Promise<FundAssetSnapshot> {
    let query = `?id=${id}`;
    if (productId.length > 0) query += `&product_id=${encodeURIComponent(productId)}`;
    if (date.length > 0) query += `&date=${encodeURIComponent(date)}`;
    return this.get<FundAssetSnapshot>(`/my-fund-asset${query}`);
  }

  fundAddRequest(payload: InvestRequestPayload): Promise<FundRequestResult> {
    return this.post<FundRequestResult>('/fund/requests', JSON.stringify(payload));
  }

  investTransferAction(id: number, action: string, password: string): Promise<ActionMessage> {
    if (action === 'cancel') {
      return this.post<ActionMessage>(`/invest/transfers/${id}/cancel`, JSON.stringify({ password: password }));
    }
    return this.fundTransferAction(id, action, password);
  }

  investChangeAction(id: number, action: string, password: string): Promise<ActionMessage> {
    return this.post<ActionMessage>(`/invest/change-requests/${id}/${action}`, JSON.stringify({ password: password }));
  }

  feedback(): Promise<FeedbackRow[]> {
    return this.get<FeedbackRow[]>('/feedback');
  }

  createFeedback(title: string, content: string, type: string): Promise<IdResult> {
    return this.post<IdResult>('/feedback', JSON.stringify({ title: title, content: content, type: type }));
  }

  readAllNotifications(): Promise<OkResult> {
    return this.post<OkResult>('/notifications/read-all', '');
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

  tTradingNotes(keyword: string = '', tag: string = '', stockCode: string = '', drafts: boolean = false): Promise<TTradingResult> {
    const query = `?keyword=${encodeURIComponent(keyword)}&tag=${encodeURIComponent(tag)}&stock_code=${encodeURIComponent(stockCode)}&drafts=${drafts ? 1 : 0}`;
    return this.get<TTradingResult>(`/t-trading-notes${query}`);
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