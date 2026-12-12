import { ApiClient, NotePayload } from '../common/ApiClient';
import { DuckDB } from '../common/DuckDB';
import common from '@ohos.app.ability.common';
import Want from '@ohos.app.ability.Want';
import Bridge from '@arkui-x.bridge';
import webview from '@ohos.web.webview';
import {
  AdminOverview,
  AppVersionRow,
  AssetRow,
  ChangeRequest,
  CreateNotificationPayload,
  CreateTransferPayload,
  FeedbackRow,
  FriendUser,
  FundAssetRecord,
  FundAssetSnapshot,
  FundDetail,
  FundInvestor,
  FundInvestorRecord,
  FundProduct,
  FundSummary,
  FundTransfer,
  IndexRow,
  InvestManager,
  InvestRecord,
  InvestRequestPayload,
  InvestSummary,
  ManagerProduct,
  MMUser,
  MyStockRow,
  NetValueRow,
  NoteRow,
  NotificationRow,
  Overview,
  ProductRow,
  ReturnChart,
  Profile,
  StockRow,
  TransferRow,
  TTradingResult,
} from '../common/Models';

const BG: string = '#F5F5F5';
const CARD: string = '#FFFFFF';
const CARD_ALT: string = '#FAFAFA';
const TEXT: string = '#212121';
const MUTED: string = '#757575';
const ACCENT: string = '#2196F3';
const PRIMARY_DARK: string = '#1976D2';
const CYAN: string = '#1976D2';
const UP: string = '#F44336';
const DOWN: string = '#4CAF50';
const DANGER: string = '#F44336';
const DIVIDER: string = '#E0E0E0';
const APP_VERSION_CODE: number = 3000007;

interface TabItem {
  id: string;
  label: string;
}

interface LinkPart {
  key: string;
  text: string;
  url: string;
  isLink: boolean;
}

interface WebPageEndEvent {
  url: string;
}

interface WebTitleEvent {
  title: string;
}

interface ProfitCell {
  label: string;
  value: number;
  rate: number;
}

interface ProfitDayCell {
  day: number;
  cellKey: string;
  profit: number;
  hasData: boolean;
}

interface ProfitWeekRow {
  weekKey: string;
  days: ProfitDayCell[];
  weekProfit: number;
}

interface MonthProfitCell {
  month: number;
  profit: number;
}

interface YearProfitCell {
  year: string;
  profit: number;
}

const TABS: TabItem[] = [
  { id: 'dashboard', label: '总览' },
  { id: 'assets', label: '资产总额' },
  { id: 'net', label: '净值管理' },
  { id: 'notes', label: '炒股笔记' },
  { id: 'stocks', label: '交易持仓' },
  { id: 'ttrading', label: '做T记录' },
  { id: 'transfers', label: '基金管理' },
  { id: 'products', label: '对外投资' },
  { id: 'notifications', label: '通知中心' },
  { id: 'feedback', label: '帮助与反馈' },
  { id: 'settings', label: '个人设置' },
  { id: 'admin', label: '管理后台' }
];

const ADMIN_TABS: TabItem[] = [
  { id: 'overview', label: '总览' },
  { id: 'profiles', label: '会员' },
  { id: 'transfers', label: '转让' },
  { id: 'notifications', label: '通知' },
  { id: 'versions', label: '版本' },
  { id: 'feedback', label: '反馈' }
];

function todayStr(): string {
  return new Date().toISOString().slice(0, 10);
}

function monthsAgo(months: number): string {
  const date = new Date();
  date.setMonth(date.getMonth() - months);
  return date.toISOString().slice(0, 10);
}

function money(value: number): string {
  return Number(value).toFixed(2);
}

function signedMoney(value: number): string {
  const n = Number(value);
  return `${n >= 0 ? '+' : ''}${n.toFixed(2)}`;
}

function signedPct(value: number): string {
  const n = Number(value);
  return `${n >= 0 ? '+' : ''}${n.toFixed(2)}%`;
}

function toneColor(value: number): string {
  const n = Number(value);
  if (n > 0) return UP;
  if (n < 0) return DOWN;
  return MUTED;
}

function dateText(value: string): string {
  if (value.length === 0) return '—';
  return value.slice(0, 10);
}

function dateTime(value: string): string {
  if (value.length === 0) return '—';
  return value.replace('T', ' ').slice(0, 16);
}

@Entry
@Component
struct Index {
  @State booting: boolean = true;
  @State loggedIn: boolean = false;
  @State account: string = '';
  @State password: string = '';
  @State loginBusy: boolean = false;
  @State loginError: string = '';

  @State view: string = 'dashboard';
  @State loading: boolean = false;
  @State error: string = '';

  @State userUid: number = 0;
  @State username: string = '';
  @State nickname: string = '';
  @State role: string = '';
  @State userGroup: string = '';
  @State userCreated: string = '';
  @State realName: string = '';

  @State hasAsset: boolean = false;
  @State assetDate: string = '';
  @State totalAsset: number = 0;
  @State totalCash: number = 0;
  @State stockValue: number = 0;
  @State dailyProfit: number = 0;
  @State dailyRate: number = 0;
  @State weeklyProfit: number = 0;
  @State monthlyProfit: number = 0;
  @State assetNet: number = 0;

  @State hasIndices: boolean = false;
  @State shIndex: number = 0;
  @State shChange: number = 0;
  @State szIndex: number = 0;
  @State szChange: number = 0;
  @State cyIndex: number = 0;
  @State cyChange: number = 0;

  @State dashUnread: number = 0;
  @State dashNotices: NotificationRow[] = [];
  @State dashStocks: MyStockRow[] = [];

  @State netSeries: NetValueRow[] = [];
  @State assets: AssetRow[] = [];
  @State netValues: NetValueRow[] = [];
  @State stocks: StockRow[] = [];
  @State myStocks: MyStockRow[] = [];
  @State indexRows: IndexRow[] = [];
  @State products: ProductRow[] = [];
  @State notices: NotificationRow[] = [];
  @State unreadCount: number = 0;
  @State notes: NoteRow[] = [];
  @State tNotes: NoteRow[] = [];
  @State tTags: string[] = [];
  @State tTotal: number = 0;
  @State tKeyword: string = '';
  @State tTag: string = '';
  @State tStock: string = '';
  @State tDrafts: boolean = false;
  @State tBusy: boolean = false;
  @State tMsg: string = '';
  @State transfers: TransferRow[] = [];
  @State transferTotal: number = 0;

  @State toUid: string = '';
  @State amount: string = '';
  @State tradePwd: string = '';
  @State transferNotes: string = '';
  @State transferMsg: string = '';

  @State noteId: number = 0;
  @State noteCode: string = '';
  @State noteName: string = '';
  @State noteTitle: string = '';
  @State noteContent: string = '';
  @State noteTags: string = '';
  @State noteMsg: string = '';

  @State adminTab: string = 'overview';
  @State aProfiles: number = 0;
  @State aTransfers: number = 0;
  @State aUnconfirmed: number = 0;
  @State aNotifications: number = 0;
  @State aNetValues: number = 0;
  @State aDailyAssets: number = 0;
  @State aFeedback: number = 0;
  @State adminProfiles: Profile[] = [];
  @State adminTransfers: TransferRow[] = [];
  @State adminNotices: NotificationRow[] = [];
  @State adminVersions: AppVersionRow[] = [];
  @State adminFeedback: FeedbackRow[] = [];
  @State adminMsg: string = '';
  @State noticeUid: string = '0';
  @State noticeType: string = 'system';
  @State noticeTitle: string = '';
  @State noticeContent: string = '';
  @State noticeLink: string = '';

  @State fund: FundSummary | null = null;
  @State fundMsg: string = '';
  @State fundBusy: boolean = false;
  @State fundPage: number = 1;
  @State fundDate: string = '';
  @State fundProduct: string = '';
  @State fundInvestor: string = '';
  @State fundType: string = '';

  @State invest: InvestSummary | null = null;
  @State investMsg: string = '';
  @State investBusy: boolean = false;
  @State investPage: number = 1;
  @State investDateFilter: string = '';
  @State investProductFilter: string = '';
  @State investManagerFilter: string = '';
  @State investTypeFilter: string = '';

  @State invType: string = '';
  @State invManagerId: number = 0;
  @State invManagerName: string = '';
  @State invProductId: string = '';
  @State invProductName: string = '';
  @State invAmount: string = '';
  @State invDate: string = todayStr();
  @State invNotes: string = '';
  @State invPwd: string = '';
  @State investAsset: FundAssetSnapshot | null = null;
  @State investAssetBusy: boolean = false;

  @State friends: FriendUser[] = [];
  @State managerProductList: ManagerProduct[] = [];
  @State pickerOpen: string = '';
  @State pickerKeyword: string = '';
  @State pickerBusy: boolean = false;

  @State detail: FundDetail | null = null;
  @State detailTitle: string = '';
  @State detailKind: string = '';
  @State detailBusy: boolean = false;

  @State actionOpen: boolean = false;
  @State actionTitle: string = '';
  @State actionHint: string = '';
  @State actionKind: string = '';
  @State actionName: string = '';
  @State actionId: number = 0;
  @State actionPassword: string = '';
  @State actionMsg: string = '';

  @State editOpen: boolean = false;
  @State editId: number = 0;
  @State editStart: string = '';
  @State editNotes: string = '';
  @State editPwd: string = '';

  @State feedbackList: FeedbackRow[] = [];
  @State fbTitle: string = '';
  @State fbContent: string = '';
  @State fbType: string = '功能建议';
  @State fbMsg: string = '';
  @State fbBusy: boolean = false;

  @State statusMsg: string = '';
  @State updateOpen: boolean = false;
  @State updateInfo: AppVersionRow | null = null;
  @State updateBusy: boolean = false;
  @State updateError: string = '';
  @State browserUrl: string = 'https://mm.zmvip.cn/';
  @State browserInput: string = 'https://mm.zmvip.cn/';
  @State browserTitle: string = '';
  @State browserCanBack: boolean = false;

  @State tab: string = 'home';
  @State homeTab: string = 'mine';
  @State addTab: string = 'asset';
  @State moreTab: string = 'invest';
  @State assetFormDate: string = todayStr();
  @State assetFormTotal: string = '';
  @State assetMsg: string = '';
  @State assetBusy: boolean = false;
  @State profitTab: string = 'day';
  @State profitMonth: string = '';
  @State profitYear: number = 2026;
  @State returnPeriod: string = 'this_month';
  @State returnChart: ReturnChart | null = null;
  @State returnStart: string = monthsAgo(1);
  @State returnEnd: string = todayStr();
  @State netPeriod: string = '6m';
  @State cacheNote: string = '';
  @State aboutOpen: boolean = false;

  private api: ApiClient = new ApiClient();
  private db: DuckDB = new DuckDB();
  private returnCtx: CanvasRenderingContext2D = new CanvasRenderingContext2D(new RenderingContextSettings(true));
  private browserController: webview.WebviewController = new webview.WebviewController();

  aboutToAppear(): void {
    this.profitMonth = todayStr().slice(0, 7);
    this.profitYear = Number(todayStr().slice(0, 4));
    this.bootstrap();
  }

  private async bootstrap(): Promise<void> {
    try {
      await this.db.open(getContext(this) as common.UIAbilityContext);
      const token = await this.db.get('auth_token');
      const account = await this.db.get('auth_account');
      if (token.length > 0) {
        this.api.setToken(token);
        this.account = account;
        const rawUser = await this.db.get('auth_user');
        if (rawUser.length > 0) {
          try {
            this.applyUser(JSON.parse(rawUser) as MMUser);
          } catch (err) {
          }
        }
        try {
          const me = await this.api.me();
          this.applyUser(me.user);
          if (me.profile !== null) this.realName = me.profile.real_name;
          await this.db.put('auth_user', JSON.stringify(me.user), 0);
          this.loggedIn = true;
          this.view = 'main';
          this.tab = 'home';
          await this.loadMain();
          this.cacheNote = '已读取本地缓存';
        } catch (err) {
          const msg = (err as Error).message.toLowerCase();
          if (msg.indexOf('401') >= 0 || msg.indexOf('unauthorized') >= 0 || msg.indexOf('invalid token') >= 0) {
            this.api.setToken('');
            await this.db.remove('auth_token');
            this.loggedIn = false;
          } else {
            this.loggedIn = true;
            this.view = 'main';
            this.tab = 'home';
            await this.loadMain();
            this.cacheNote = '离线模式：显示本地缓存';
          }
        }
      }
    } catch (err) {
    } finally {
      this.booting = false;
    }
  }

  private async cachePut(key: string, value: Object, ttl: number = 86400): Promise<void> {
    try {
      await this.db.put(key, JSON.stringify(value), ttl);
    } catch (err) {
    }
  }

  private async cacheGet<T>(key: string): Promise<T | null> {
    try {
      const raw = await this.db.get(key);
      if (raw.length === 0) return null;
      return JSON.parse(raw) as T;
    } catch (err) {
      return null;
    }
  }

  private async loadMain(): Promise<void> {
    this.loading = true;
    this.error = '';
    try {
      await this.loadDashboard();
      this.fundPage = 1;
      this.investPage = 1;
      this.fund = await this.api.fundSummary(1, 20, '', '', '', '');
      await this.cachePut(`fund:${this.userUid}`, this.fund);
      this.invest = await this.api.investSummary(1, 20, '', '', '', '');
      await this.cachePut(`invest:${this.userUid}`, this.invest);
      this.notes = await this.api.notes();
      await this.cachePut(`notes:${this.userUid}`, this.notes);
      await this.loadTTrading();
      await this.loadReturnChart();
    } catch (err) {
      const ov = await this.cacheGet<Overview>(`dashboard:${this.userUid}`);
      if (ov !== null) {
        this.applyOverview(ov);
      }
      const fund = await this.cacheGet<FundSummary>(`fund:${this.userUid}`);
      if (fund !== null) this.fund = fund;
      const invest = await this.cacheGet<InvestSummary>(`invest:${this.userUid}`);
      if (invest !== null) this.invest = invest;
      const notes = await this.cacheGet<NoteRow[]>(`notes:${this.userUid}`);
      if (notes !== null) this.notes = notes;
      const tt = await this.cacheGet<TTradingResult>(`ttrading:${this.userUid}:0`);
      if (tt !== null) { this.tNotes = tt.notes; this.tTags = tt.my_tags; this.tTotal = tt.total; }
      const net = await this.cacheGet<NetValueRow[]>(`net:${this.userUid}`);
      if (net !== null) { this.netValues = net; this.netSeries = net; }
      const assets = await this.cacheGet<AssetRow[]>(`assets:${this.userUid}`);
      if (assets !== null) this.assets = assets;
      const rc = await this.cacheGet<ReturnChart>(`return:${this.userUid}:${this.returnPeriod}`);
      if (rc !== null) this.returnChart = rc;
      this.error = '网络不可用，当前显示本地缓存数据';
    } finally {
      this.loading = false;
    }
  }

  private applyOverview(ov: Overview): void {
    const asset = ov.latest_asset;
    if (asset !== null) {
      this.hasAsset = true;
      this.assetDate = asset.asset_date;
      this.totalAsset = asset.total_asset;
      this.totalCash = asset.cash;
      this.stockValue = asset.stock_value;
      this.dailyProfit = asset.daily_profit;
      this.dailyRate = asset.daily_rate;
      this.weeklyProfit = asset.weekly_profit;
      this.monthlyProfit = asset.monthly_profit;
      this.assetNet = asset.net_value;
    } else {
      this.hasAsset = false;
    }
    const idx = ov.indices;
    if (idx !== null) {
      this.hasIndices = true;
      this.shIndex = idx.shanghai_index;
      this.shChange = idx.shanghai_change;
      this.szIndex = idx.shenzhen_index;
      this.szChange = idx.shenzhen_change;
      this.cyIndex = idx.chinext_index;
      this.cyChange = idx.chinext_change;
    } else {
      this.hasIndices = false;
    }
    this.dashUnread = ov.unread;
    this.dashNotices = ov.notifications;
    this.dashStocks = ov.my_stocks;
  }

  private async loadTTrading(): Promise<void> {
    if (this.tBusy) return;
    this.tBusy = true;
    this.tMsg = '';
    try {
      const result = await this.api.tTradingNotes(this.tKeyword, this.tTag, this.tStock, this.tDrafts);
      this.tNotes = result.notes;
      this.tTags = result.my_tags;
      this.tTotal = result.total;
      await this.cachePut(`ttrading:${this.userUid}:${this.tDrafts ? 1 : 0}`, result);
    } catch (err) {
      this.tMsg = (err as Error).message;
    } finally {
      this.tBusy = false;
    }
  }

  private async loadReturnChart(): Promise<void> {
    try {
      this.returnChart = await this.api.assetReturnChart(this.returnPeriod,
        this.returnPeriod === 'custom' ? this.returnStart : '',
        this.returnPeriod === 'custom' ? this.returnEnd : '');
      await this.cachePut(`return:${this.userUid}:${this.returnPeriod}`, this.returnChart);
      setTimeout(() => { this.drawReturnLine(); }, 80);
    } catch (err) {
    }
  }

  private isAdmin(): boolean {
    return this.role === 'admin' || this.role === 'super_admin';
  }

  private userGroupLabel(): string {
    if (this.userGroup === 'formal') return '正式会员';
    if (this.userGroup === 'early') return '早鸟会员';
    return '测试会员';
  }

  private visibleTabs(): TabItem[] {
    if (this.isAdmin()) return TABS;
    return TABS.filter((item: TabItem) => item.id !== 'admin');
  }

  private applyUser(user: MMUser): void {
    this.userUid = user.uid;
    this.username = user.username;
    this.nickname = user.nickname;
    this.role = user.role;
    this.userGroup = user.user_group;
    this.userCreated = user.created_at;
    this.realName = user.real_name;
  }

  private async doLogin(): Promise<void> {
    if (this.loginBusy) return;
    this.loginError = '';
    this.loginBusy = true;
    try {
      const result = await this.api.login(this.account.trim(), this.password);
      this.applyUser(result.user);
      const me = await this.api.me();
      if (me.profile !== null) {
        this.realName = me.profile.real_name;
      }
      this.loggedIn = true;
      this.view = 'main';
      this.tab = 'home';
      this.homeTab = 'mine';
      await this.db.put('auth_token', result.token, 0);
      await this.db.put('auth_account', this.account.trim(), 0);
      await this.db.put('auth_user', JSON.stringify(result.user), 0);
      await this.loadMain();
    } catch (err) {
      this.loginError = (err as Error).message;
    } finally {
      this.loginBusy = false;
    }
  }

  private logout(): void {
    this.api.setToken('');
    this.db.remove('auth_token');
    this.db.remove('auth_account');
    this.loggedIn = false;
    this.view = 'main';
    this.tab = 'home';
    this.password = '';
    this.hasAsset = false;
    this.hasIndices = false;
    this.dashNotices = [];
    this.dashStocks = [];
    this.netSeries = [];
    this.assets = [];
    this.netValues = [];
    this.stocks = [];
    this.myStocks = [];
    this.indexRows = [];
    this.products = [];
    this.notices = [];
    this.notes = [];
    this.transfers = [];
    this.fund = null;
    this.invest = null;
    this.detail = null;
    this.feedbackList = [];
    this.statusMsg = '';
  }

  private async selectView(id: string): Promise<void> {
    this.clearTransient();
    this.view = id;
    this.transferMsg = '';
    this.noteMsg = '';
    if (id === 'main') {
      await this.loadMain();
      return;
    }
    await this.loadView(id);
  }

  private async loadView(id: string): Promise<void> {
    if (!this.loggedIn) return;
    this.loading = true;
    this.error = '';
    try {
      if (id === 'dashboard') {
        await this.loadDashboard();
      } else if (id === 'assets') {
        this.assets = await this.api.dailyAssets('2000-01-01', todayStr());
      } else if (id === 'net') {
        this.netValues = await this.api.netValues(monthsAgo(6), todayStr());
      } else if (id === 'stocks') {
        this.stocks = await this.api.stocks();
        this.myStocks = await this.api.myStocks();
        this.indexRows = await this.api.indices();
      } else if (id === 'transfers' || id === 'products' || id === 'investors') {
        this.detail = null;
        this.fund = await this.api.fundSummary(this.fundPage, 20, this.fundDate,
          this.fundProduct, this.fundInvestor, this.fundType);
        await this.cachePut(`fund:${this.userUid}`, this.fund);
      } else if (id === 'ttrading') {
        await this.loadTTrading();
      } else if (id === 'about') {
        this.statusMsg = '';
      } else if (id === 'notifications') {
        const page = await this.api.notifications();
        this.notices = page.list;
        this.unreadCount = page.unread;
      } else if (id === 'notes') {
        this.notes = await this.api.notes();
      } else if (id === 'feedback') {
        this.feedbackList = await this.api.feedback();
      } else if (id === 'admin') {
        await this.loadAdmin();
      }
    } catch (err) {
      this.error = (err as Error).message;
    } finally {
      this.loading = false;
    }
  }

  private async loadDashboard(): Promise<void> {
    const ov = await this.api.overview();
    this.applyOverview(ov);
    this.netSeries = await this.api.netValues(monthsAgo(6), todayStr());
    this.netValues = this.netSeries;
    this.assets = await this.api.dailyAssets('2000-01-01', todayStr());
    await this.cachePut(`net:${this.userUid}`, this.netValues);
    await this.cachePut(`assets:${this.userUid}`, this.assets);
    await this.cachePut(`dashboard:${this.userUid}`, ov);
  }

  private async reloadFund(page: number = 1): Promise<void> {
    this.fundPage = Math.max(1, page);
    this.fundBusy = true;
    this.fundMsg = '';
    try {
      this.fund = await this.api.fundSummary(this.fundPage, 20, this.fundDate,
        this.fundProduct, this.fundInvestor, this.fundType);
      if (this.fund.pending_transfers.length > 0) {
        this.fundMsg = `有 ${this.fund.pending_transfers.length} 条待处理记录`;
      }
    } catch (err) {
      this.fundMsg = (err as Error).message;
    } finally {
      this.fundBusy = false;
    }
  }

  private async reloadInvest(page: number = 1): Promise<void> {
    this.investPage = Math.max(1, page);
    this.investBusy = true;
    this.investMsg = '';
    try {
      this.invest = await this.api.investSummary(this.investPage, 20, this.investDateFilter,
        this.investProductFilter, this.investManagerFilter, this.investTypeFilter);
      if (this.invest.pending_transfers.length > 0) {
        this.investMsg = `有 ${this.invest.pending_transfers.length} 条待处理记录`;
      }
    } catch (err) {
      this.investMsg = (err as Error).message;
    } finally {
      this.investBusy = false;
    }
  }

  private openAction(kind: string, id: number, action: string, title: string, hint: string): void {
    this.actionKind = kind;
    this.actionId = id;
    this.actionName = action;
    this.actionTitle = title;
    this.actionHint = hint;
    this.actionPassword = '';
    this.actionMsg = '';
    this.actionOpen = true;
  }

  private async runAction(): Promise<void> {
    if (this.actionPassword.trim().length === 0) {
      this.actionMsg = '请输入交易密码';
      return;
    }
    this.actionMsg = '';
    try {
      if (this.actionKind === 'fund-transfer') {
        const res = await this.api.fundTransferAction(this.actionId, this.actionName, this.actionPassword);
        this.fundMsg = res.message;
      } else if (this.actionKind === 'fund-change') {
        const res = await this.api.fundChangeAction(this.actionId, this.actionName, this.actionPassword);
        this.fundMsg = res.message;
      } else if (this.actionKind === 'invest-transfer') {
        const res = await this.api.investTransferAction(this.actionId, this.actionName, this.actionPassword);
        this.investMsg = res.message;
      } else if (this.actionKind === 'invest-change') {
        const res = await this.api.investChangeAction(this.actionId, this.actionName, this.actionPassword);
        this.investMsg = res.message;
      } else if (this.actionKind === 'remove-investor') {
        const res = await this.api.removeInvestor(this.actionId, this.actionPassword);
        this.fundMsg = res.message;
      }
      this.actionOpen = false;
      if (this.actionKind === 'invest-transfer' || this.actionKind === 'invest-change') {
        await this.reloadInvest(this.investPage);
      } else {
        await this.reloadFund(this.fundPage);
      }
    } catch (err) {
      this.actionMsg = (err as Error).message;
    }
  }

  private openEditInvestor(row: FundInvestor): void {
    this.editId = row.id;
    this.editStart = row.start_date;
    this.editNotes = row.notes;
    this.editPwd = '';
    this.editOpen = true;
    this.fundMsg = '';
  }

  private async submitEditInvestor(): Promise<void> {
    if (this.editPwd.trim().length === 0) {
      this.fundMsg = '请输入交易密码';
      return;
    }
    try {
      const res = await this.api.editInvestor(this.editId, this.editStart, this.editNotes, this.editPwd);
      this.fundMsg = res.message;
      this.editOpen = false;
      await this.reloadFund(this.fundPage);
    } catch (err) {
      this.fundMsg = (err as Error).message;
    }
  }

  private async toggleFundProduct(row: FundProduct): Promise<void> {
    try {
      await this.api.toggleProduct(row.id);
      await this.reloadFund(this.fundPage);
    } catch (err) {
      this.fundMsg = (err as Error).message;
    }
  }

  private async openFundDetail(row: FundInvestorRecord): Promise<void> {
    this.view = 'detail';
    this.detailKind = 'fund';
    this.detailTitle = `${row.investor_name || row.investor_id} · ${row.product_id}`;
    this.detailBusy = true;
    this.detail = null;
    try {
      this.detail = await this.api.fundInvestorDetail(row.investor_id, row.product_id);
      this.detailTitle = `${row.investor_name || row.investor_id} · ${row.product_id}`;
      this.detailKind = 'fund';
    } catch (err) {
      this.fundMsg = (err as Error).message;
    } finally {
      this.detailBusy = false;
    }
  }

  private async openInvestDetail(row: InvestRecord): Promise<void> {
    this.view = 'detail';
    this.detailKind = 'invest';
    this.detailTitle = `${row.manager_name || row.manager_id} · ${row.product_id}`;
    this.detailBusy = true;
    this.detail = null;
    try {
      this.detail = await this.api.investDetail(row.manager_id, row.product_id);
      this.detailTitle = `${row.manager_name || row.manager_id} · ${row.product_id}`;
      this.detailKind = 'invest';
    } catch (err) {
      this.investMsg = (err as Error).message;
    } finally {
      this.detailBusy = false;
    }
  }

  private async changeInvestType(value: string): Promise<void> {
    this.invType = value;
    this.invProductId = '';
    this.invProductName = '';
    this.invAmount = '';
    this.investAsset = null;
    if (value === 'in' && this.invManagerId === this.userUid) {
      this.invProductId = `${this.invManagerId}A0`;
      this.invProductName = this.invProductId;
    }
    if (value === 'out' && this.invManagerId > 0) {
      await this.loadInvestAsset();
    }
  }

  private async openManagerPicker(): Promise<void> {
    if (this.invType.length === 0) {
      this.investMsg = '请先选择买入或赎回';
      return;
    }
    this.pickerOpen = 'manager';
    this.pickerKeyword = '';
    await this.searchManagers();
  }

  private async searchManagers(): Promise<void> {
    this.pickerBusy = true;
    try {
      this.friends = await this.api.friendList(this.pickerKeyword.trim(), true);
    } catch (err) {
      this.investMsg = (err as Error).message;
    } finally {
      this.pickerBusy = false;
    }
  }

  private async selectManager(row: FriendUser): Promise<void> {
    this.invManagerId = row.id;
    this.invManagerName = row.real_name.length > 0 ? row.real_name : `ID:${row.id}`;
    this.invProductId = '';
    this.invProductName = '';
    this.investAsset = null;
    this.pickerOpen = '';
    if (row.id === this.userUid && this.invType === 'in') {
      this.invProductId = `${row.id}A0`;
      this.invProductName = this.invProductId;
    }
    if (this.invType === 'out') {
      await this.loadInvestAsset();
    }
  }

  private async openProductPicker(): Promise<void> {
    if (this.invManagerId === 0) {
      this.investMsg = '请先选择基金经理';
      return;
    }
    this.pickerOpen = 'product';
    this.pickerBusy = true;
    try {
      this.managerProductList = await this.api.managerProducts(this.invManagerId, this.invType);
    } catch (err) {
      this.investMsg = (err as Error).message;
    } finally {
      this.pickerBusy = false;
    }
  }

  private async selectProduct(row: ManagerProduct): Promise<void> {
    this.invProductId = row.product_id;
    this.invProductName = row.product_id;
    this.pickerOpen = '';
    if (this.invType === 'out') {
      await this.loadInvestAsset();
    }
  }

  private async loadInvestAsset(): Promise<void> {
    if (this.invManagerId === 0) return;
    this.investAssetBusy = true;
    try {
      this.investAsset = await this.api.myFundAsset(this.invManagerId, this.invProductId,
        this.invDate.length > 0 ? this.invDate : todayStr());
    } catch (err) {
      this.investMsg = (err as Error).message;
    } finally {
      this.investAssetBusy = false;
    }
  }

  private redeemAll(): void {
    if (this.investAsset !== null) {
      this.invAmount = Number(this.investAsset.total_asset).toFixed(2);
    }
  }

  private async submitInvestRequest(): Promise<void> {
    this.investMsg = '';
    if (this.invType.length === 0) {
      this.investMsg = '请选择买入或赎回';
      return;
    }
    if (this.invManagerId === 0 || this.invProductId.length === 0) {
      this.investMsg = '请选择基金经理和产品';
      return;
    }
    if (Number(this.invAmount) <= 0) {
      this.investMsg = '金额必须大于 0';
      return;
    }
    if (this.invType === 'in' && Number(this.invAmount) > 100000) {
      this.investMsg = '单笔买入最高 10 万元';
      return;
    }
    if (this.invType === 'out' && this.investAsset !== null && Number(this.invAmount) > Number(this.investAsset.total_asset)) {
      this.investMsg = '赎回金额不能超过该基金总资产';
      return;
    }
    if (this.invPwd.trim().length === 0) {
      this.investMsg = '请输入交易密码';
      return;
    }
    this.investBusy = true;
    try {
      const payload: InvestRequestPayload = {
        manager_id: this.invManagerId,
        product_id: this.invProductId,
        transfer_type: this.invType,
        amount: Number(this.invAmount),
        transfer_date: this.invDate.length > 0 ? this.invDate : todayStr(),
        notes: this.invNotes,
        password: this.invPwd
      };
      const res = await this.api.fundAddRequest(payload);
      this.investMsg = res.message;
      this.invAmount = '';
      this.invNotes = '';
      this.invPwd = '';
      this.invType = '';
      this.invProductId = '';
      this.invProductName = '';
      this.investAsset = null;
      await this.reloadInvest(this.investPage);
    } catch (err) {
      this.investMsg = (err as Error).message;
    } finally {
      this.investBusy = false;
    }
  }

  private async submitFeedback(): Promise<void> {
    if (this.fbTitle.trim().length === 0) {
      this.fbMsg = '请填写反馈标题';
      return;
    }
    if (this.fbContent.trim().length === 0) {
      this.fbMsg = '请填写反馈内容';
      return;
    }
    this.fbBusy = true;
    this.fbMsg = '';
    try {
      await this.api.createFeedback(this.fbTitle.trim(), this.fbContent.trim(), this.fbType);
      this.fbTitle = '';
      this.fbContent = '';
      this.fbMsg = '反馈已提交，我们会尽快处理';
      this.feedbackList = await this.api.feedback();
    } catch (err) {
      this.fbMsg = (err as Error).message;
    } finally {
      this.fbBusy = false;
    }
  }

  private async submitTransfer(): Promise<void> {
    if (this.toUid.trim().length === 0 || this.amount.trim().length === 0 || this.tradePwd.trim().length === 0) {
      this.transferMsg = '请填写对方 UID、金额和交易密码';
      return;
    }
    this.transferMsg = '';
    try {
      const payload: CreateTransferPayload = {
        to_uid: Number(this.toUid),
        amount: Number(this.amount),
        password: this.tradePwd,
        notes: this.transferNotes
      };
      await this.api.createTransfer(payload);
      this.transferMsg = '转让记录已创建，等待双方确认';
      this.amount = '';
      this.tradePwd = '';
      this.transferNotes = '';
      await this.loadView('transfers');
    } catch (err) {
      this.transferMsg = (err as Error).message;
    }
  }

  private async confirmTransfer(row: TransferRow): Promise<void> {
    try {
      await this.api.confirmTransfer(row.id);
      await this.loadView('transfers');
    } catch (err) {
      this.transferMsg = (err as Error).message;
    }
  }

  private canConfirm(row: TransferRow): boolean {
    if (row.confirmed === 1) return false;
    if (row.from_uid === this.userUid && row.confirmed_by_from === 0) return true;
    if (row.to_uid === this.userUid && row.confirmed_by_to === 0) return true;
    return false;
  }

  private async markRead(row: NotificationRow): Promise<void> {
    if (row.is_read === 1) return;
    try {
      await this.api.readNotification(row.id);
      row.is_read = 1;
      this.unreadCount = Math.max(0, this.unreadCount - 1);
      this.notices = this.notices.slice();
    } catch (err) {
      // 忽略单条已读失败
    }
  }

  private editNote(row: NoteRow | null): void {
    if (row === null) {
      this.noteId = 0;
      this.noteCode = '';
      this.noteName = '';
      this.noteTitle = '';
      this.noteContent = '';
      this.noteTags = '';
      return;
    }
    this.noteId = row.id;
    this.noteCode = row.stock_code;
    this.noteName = row.stock_name;
    this.noteTitle = row.title;
    this.noteContent = row.content;
    this.noteTags = row.tags;
  }

  private async saveNote(): Promise<void> {
    if (this.noteTitle.trim().length === 0) {
      this.noteMsg = '请填写标题';
      return;
    }
    this.noteMsg = '';
    try {
      const payload: NotePayload = {
        stock_code: this.noteCode,
        stock_name: this.noteName,
        title: this.noteTitle,
        content: this.noteContent,
        tags: this.noteTags
      };
      if (this.noteId > 0) {
        await this.api.updateNote(this.noteId, payload);
        this.noteMsg = '笔记已更新';
      } else {
        await this.api.createNote(payload);
        this.noteMsg = '笔记已保存';
      }
      this.editNote(null);
      await this.loadView('notes');
    } catch (err) {
      this.noteMsg = (err as Error).message;
    }
  }

  private async removeNote(row: NoteRow): Promise<void> {
    try {
      await this.api.deleteNote(row.id);
      await this.loadView('notes');
    } catch (err) {
      this.noteMsg = (err as Error).message;
    }
  }

  private async loadAdmin(): Promise<void> {
    this.adminMsg = '';
    if (this.adminTab === 'overview') {
      const ov = await this.api.adminOverview();
      this.aProfiles = ov.profiles;
      this.aTransfers = ov.transfers;
      this.aUnconfirmed = ov.unconfirmed;
      this.aNotifications = ov.notifications;
      this.aNetValues = ov.net_values;
      this.aDailyAssets = ov.daily_assets;
      this.aFeedback = ov.feedback;
    } else if (this.adminTab === 'profiles') {
      this.adminProfiles = (await this.api.adminProfiles()).list;
    } else if (this.adminTab === 'transfers') {
      this.adminTransfers = (await this.api.adminTransfers()).list;
    } else if (this.adminTab === 'notifications') {
      this.adminNotices = (await this.api.adminNotifications()).list;
    } else if (this.adminTab === 'versions') {
      this.adminVersions = await this.api.adminAppVersions();
    } else if (this.adminTab === 'feedback') {
      this.adminFeedback = (await this.api.adminFeedback()).list;
    }
  }

  private async switchAdmin(tab: string): Promise<void> {
    this.adminTab = tab;
    this.loading = true;
    try {
      await this.loadAdmin();
    } catch (err) {
      this.adminMsg = (err as Error).message;
    } finally {
      this.loading = false;
    }
  }

  private async adminConfirm(row: TransferRow): Promise<void> {
    try {
      await this.api.adminConfirmTransfer(row.id);
      await this.loadAdmin();
      this.adminMsg = '已确认';
    } catch (err) {
      this.adminMsg = (err as Error).message;
    }
  }

  private async sendNotice(): Promise<void> {
    if (this.noticeTitle.trim().length === 0) {
      this.adminMsg = '请填写通知标题';
      return;
    }
    try {
      const payload: CreateNotificationPayload = {
        uid: Number(this.noticeUid.length > 0 ? this.noticeUid : '0'),
        type: this.noticeType,
        title: this.noticeTitle,
        content: this.noticeContent,
        link: this.noticeLink
      };
      await this.api.adminCreateNotification(payload);
      this.noticeTitle = '';
      this.noticeContent = '';
      this.noticeLink = '';
      await this.loadAdmin();
      this.adminMsg = '通知已发送';
    } catch (err) {
      this.adminMsg = (err as Error).message;
    }
  }

  private profitRows(): ProfitCell[] {
    const out: ProfitCell[] = [];
    if (this.profitTab === 'day') {
      const rows = this.assets.slice().reverse();
      for (let i = 0; i < rows.length && i < 16; i++) {
        out.push({ label: rows[i].asset_date.slice(5), value: rows[i].daily_profit, rate: rows[i].daily_rate });
      }
      return out;
    }
    const grouped: Map<string, ProfitCell> = new Map();
    for (let i = 0; i < this.assets.length; i++) {
      const row = this.assets[i];
      const key = this.profitTab === 'month' ? row.asset_date.slice(0, 7) : row.asset_date.slice(0, 4);
      const prev = grouped.get(key);
      if (prev === undefined) {
        grouped.set(key, { label: key, value: row.daily_profit, rate: row.daily_rate });
      } else {
        prev.value += row.daily_profit;
        prev.rate += row.daily_rate;
        grouped.set(key, prev);
      }
    }
    grouped.forEach((value: ProfitCell, key: string) => {
      out.push(value);
    });
    out.reverse();
    return out.slice(0, 18);
  }

  private shiftProfitMonth(delta: number): void {
    const parts = this.profitMonth.split('-');
    let year = Number(parts.length > 0 ? parts[0] : '2026');
    let month = Number(parts.length > 1 ? parts[1] : '1') + delta;
    while (month < 1) {
      month += 12;
      year -= 1;
    }
    while (month > 12) {
      month -= 12;
      year += 1;
    }
    this.profitMonth = `${year}-${month < 10 ? '0' : ''}${month}`;
  }

  private profitMonthLabel(): string {
    const parts = this.profitMonth.split('-');
    if (parts.length < 2) return this.profitMonth;
    return `${parts[0]}年${Number(parts[1])}月`;
  }

  private profitWeeks(): ProfitWeekRow[] {
    const parts = this.profitMonth.split('-');
    if (parts.length < 2) return [];
    const year = Number(parts[0]);
    const month = Number(parts[1]);
    if (year <= 0 || month <= 0 || month > 12) return [];
    const assetsByDate: Map<string, AssetRow> = new Map();
    for (let i = 0; i < this.assets.length; i++) {
      const row = this.assets[i];
      if (row.asset_date.slice(0, 7) === this.profitMonth) {
        assetsByDate.set(row.asset_date, row);
      }
    }
    const weeks: Map<number, ProfitWeekRow> = new Map();
    const firstWeekday = new Date(year, month - 1, 1).getDay();
    const offset = (firstWeekday + 6) % 7;
    const daysInMonth = new Date(year, month, 0).getDate();
    for (let day = 1; day <= daysInMonth; day++) {
      const weekday = new Date(year, month - 1, day).getDay();
      const column = (weekday + 6) % 7;
      if (column > 4) continue;
      const weekIndex = Math.floor((day - 1 + offset) / 7);
      let weekRow = weeks.get(weekIndex);
      if (weekRow === undefined) {
        const days: ProfitDayCell[] = [];
        for (let k = 0; k < 5; k++) {
          days.push({ day: 0, cellKey: `${weekIndex}-${k}`, profit: 0, hasData: false });
        }
        weekRow = { weekKey: `${weekIndex}`, days: days, weekProfit: 0 };
        weeks.set(weekIndex, weekRow);
      }
      const dateKey = `${year}-${month < 10 ? '0' : ''}${month}-${day < 10 ? '0' : ''}${day}`;
      const asset = assetsByDate.get(dateKey);
      const profit = asset !== undefined ? asset.daily_profit : 0;
      weekRow.days[column] = { day: day, cellKey: dateKey, profit: profit, hasData: asset !== undefined };
      weekRow.weekProfit += profit;
    }
    const keys: number[] = [];
    weeks.forEach((value: ProfitWeekRow, key: number) => { keys.push(key); });
    keys.sort((a: number, b: number) => a - b);
    const out: ProfitWeekRow[] = [];
    for (let i = 0; i < keys.length; i++) {
      const row = weeks.get(keys[i]);
      if (row !== undefined) out.push(row);
    }
    return out;
  }

  private shiftProfitYear(delta: number): void {
    this.profitYear += delta;
  }

  private monthlyProfitCells(): MonthProfitCell[] {
    const sums: number[] = [];
    for (let m = 0; m < 12; m++) sums.push(0);
    const prefix = `${this.profitYear}-`;
    for (let i = 0; i < this.assets.length; i++) {
      const row = this.assets[i];
      if (row.asset_date.slice(0, 5) !== prefix) continue;
      const month = Number(row.asset_date.slice(5, 7));
      if (month >= 1 && month <= 12) sums[month - 1] += row.daily_profit;
    }
    const out: MonthProfitCell[] = [];
    for (let m = 1; m <= 12; m++) out.push({ month: m, profit: sums[m - 1] });
    return out;
  }

  private yearlyProfitCells(): YearProfitCell[] {
    const sums: Map<string, number> = new Map();
    for (let i = 0; i < this.assets.length; i++) {
      const row = this.assets[i];
      const year = row.asset_date.slice(0, 4);
      const prev = sums.get(year);
      sums.set(year, prev === undefined ? row.daily_profit : prev + row.daily_profit);
    }
    const out: YearProfitCell[] = [];
    sums.forEach((value: number, key: string) => { out.push({ year: key, profit: value }); });
    out.sort((a: YearProfitCell, b: YearProfitCell) => Number(b.year) - Number(a.year));
    return out;
  }

  private shanghaiReturnValues(): number[] {
    if (this.returnChart === null) return [];
    return this.returnChart.shanghai_returns.slice(Math.max(0, this.returnChart.shanghai_returns.length - 30));
  }

  private drawReturnLine(): void {
    const ctx = this.returnCtx;
    const width = ctx.width;
    const height = ctx.height;
    if (width <= 0 || height <= 0) return;
    ctx.clearRect(0, 0, width, height);
    const myValues = this.returnValues();
    if (myValues.length === 0) return;
    const shValues = this.shanghaiReturnValues();
    const allValues: number[] = [];
    for (let i = 0; i < myValues.length; i++) allValues.push(myValues[i]);
    for (let i = 0; i < shValues.length; i++) allValues.push(shValues[i]);
    const min = this.chartMin(allValues);
    const max = this.chartMax(allValues);
    const span = max - min <= 0 ? 1 : max - min;
    const left = 10;
    const right = width - 10;
    const top = 12;
    const bottom = height - 16;
    ctx.strokeStyle = '#ECEFF1';
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(left, top);
    ctx.lineTo(left, bottom);
    ctx.lineTo(right, bottom);
    ctx.stroke();
    if (min < 0 && max > 0) {
      const zeroY = bottom - ((0 - min) / span) * (bottom - top);
      ctx.strokeStyle = '#CFD8DC';
      ctx.beginPath();
      ctx.moveTo(left, zeroY);
      ctx.lineTo(right, zeroY);
      ctx.stroke();
    }
    const drawSeries = (values: number[], color: string): void => {
      if (values.length === 0) return;
      ctx.strokeStyle = color;
      ctx.lineWidth = 2;
      ctx.beginPath();
      for (let i = 0; i < values.length; i++) {
        const x = values.length === 1 ? left : left + (right - left) * i / (values.length - 1);
        const y = bottom - ((values[i] - min) / span) * (bottom - top);
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.stroke();
    };
    drawSeries(shValues, '#FF9800');
    drawSeries(myValues, '#2196F3');
  }

  private netSlice(): NetValueRow[] {
    let size = this.netValues.length;
    if (this.netPeriod === '1m') size = 22;
    else if (this.netPeriod === '3m') size = 66;
    else if (this.netPeriod === '6m') size = 132;
    else if (this.netPeriod === '1y') size = 264;
    return this.netValues.slice(Math.max(0, this.netValues.length - size));
  }

  private returnValues(): number[] {
    if (this.returnChart === null) return [];
    return this.returnChart.my_returns.slice(Math.max(0, this.returnChart.my_returns.length - 30));
  }

  private chartMin(values: number[]): number {
    let min = 0;
    for (let i = 0; i < values.length; i++) {
      if (values[i] < min) min = values[i];
    }
    return min;
  }

  private chartMax(values: number[]): number {
    let max = 1;
    for (let i = 0; i < values.length; i++) {
      if (values[i] > max) max = values[i];
    }
    return max;
  }

  private barHeight(value: number, min: number, max: number): number {
    const span = max - min;
    if (span <= 0) return 6;
    const ratio = (value - min) / span;
    return 6 + ratio * 58;
  }

  private splitLinks(content: string): LinkPart[] {
    const out: LinkPart[] = [];
    if (content.length === 0) return out;
    const pattern = new RegExp('(https?:\\/\\/[^\\s<>"\']+|www\\.[^\\s<>"\']+)', 'g');
    let last = 0;
    let index = 0;
    let match: RegExpExecArray | null = pattern.exec(content);
    while (match !== null) {
      const start = match.index;
      const raw = match[0];
      const trimmed = raw.replace(/[),.;:!?，。；：！？）】》]+$/, '');
      if (start > last) {
        out.push({ key: `t${index}`, text: content.slice(last, start), url: '', isLink: false });
        index++;
      }
      const target = trimmed.startsWith('http') ? trimmed : `https://${trimmed}`;
      out.push({ key: `l${index}`, text: trimmed, url: target, isLink: true });
      index++;
      last = start + trimmed.length;
      pattern.lastIndex = last;
      match = pattern.exec(content);
    }
    if (last < content.length) {
      out.push({ key: `t${index}`, text: content.slice(last), url: '', isLink: false });
    }
    return out;
  }

  @Builder
  private linkText(content: string, fontSize: number, color: string, topMargin: number, maxLines: number) {
    Text() {
      ForEach(this.splitLinks(content), (part: LinkPart) => {
        Span(part.text)
          .fontColor(part.isLink ? ACCENT : color)
          .decoration({ type: part.isLink ? TextDecorationType.Underline : TextDecorationType.None })
          .onClick(() => {
            if (part.isLink) this.openBrowser(part.url);
          })
      }, (part: LinkPart) => part.key)
    }
    .fontSize(fontSize)
    .lineHeight(fontSize + 7)
    .width('100%')
    .margin({ top: topMargin })
    .maxLines(maxLines > 0 ? maxLines : 1000)
    .textOverflow({ overflow: TextOverflow.Ellipsis })
    .copyOption(CopyOptions.LocalDevice)
  }

  private openBrowser(raw: string): void {
    let url = raw.trim();
    if (url.length === 0) return;
    if (!/^https?:\/\//i.test(url)) {
      url = `https://${url}`;
    }
    this.browserUrl = url;
    this.browserInput = url;
    this.browserCanBack = false;
    if (this.view === 'browser') {
      try {
        this.browserController.loadUrl(url);
      } catch (err) {
        this.statusMsg = (err as Error).message;
      }
    } else {
      this.view = 'browser';
    }
  }

  private browserGo(): void {
    this.openBrowser(this.browserInput);
  }

  private browserBack(): void {
    try {
      if (this.browserController.accessBackward()) {
        this.browserController.backward();
      }
    } catch (err) {
      this.statusMsg = (err as Error).message;
    }
  }

  private browserForward(): void {
    try {
      if (this.browserController.accessForward()) {
        this.browserController.forward();
      }
    } catch (err) {
      this.statusMsg = (err as Error).message;
    }
  }

  private browserReload(): void {
    try {
      this.browserController.refresh();
    } catch (err) {
      this.statusMsg = (err as Error).message;
    }
  }

  private async pasteBrowser(): Promise<void> {
    try {
      const bridge = Bridge.createBridge('mmUpdateBridge');
      const result = await bridge.callMethod('readClipboard');
      const text = String(result);
      if (text.length > 0) {
        this.browserInput = text;
      } else {
        this.statusMsg = '剪贴板为空';
      }
    } catch (err) {
      this.statusMsg = '无法读取剪贴板';
    }
  }

  @Builder
  private browserView() {
    Column() {
      Row() {
        TextInput({ placeholder: '输入网址', text: this.browserInput })
          .onChange((value: string) => {
            this.browserInput = value;
          })
          .onSubmit(() => {
            this.browserGo();
          })
          .height(38).layoutWeight(1).fontSize(12)
          .backgroundColor(CARD).fontColor(TEXT)
          .borderRadius(8)
          .copyOption(CopyOptions.LocalDevice)
        Button('粘贴')
          .height(38).fontSize(12).fontColor(TEXT).backgroundColor(CARD)
          .borderRadius(8).margin({ left: 6 })
          .onClick(() => {
            this.pasteBrowser();
          })
        Button('打开')
          .height(38).fontSize(12).fontColor('#FFFFFF').backgroundColor(ACCENT)
          .borderRadius(8).margin({ left: 6 })
          .onClick(() => {
            this.browserGo();
          })
      }
      .width('100%').padding({ left: 10, right: 10, top: 8, bottom: 6 })

      Row() {
        Text('‹').fontSize(26).fontColor(ACCENT).width(38).textAlign(TextAlign.Center)
          .onClick(() => { this.browserBack(); })
        Text('›').fontSize(26).fontColor(ACCENT).width(38).textAlign(TextAlign.Center)
          .onClick(() => { this.browserForward(); })
        Text('⟳').fontSize(20).fontColor(ACCENT).width(38).textAlign(TextAlign.Center)
          .onClick(() => { this.browserReload(); })
        Text(this.browserTitle.length > 0 ? this.browserTitle : '内置浏览器')
          .fontSize(11).fontColor(MUTED).maxLines(1).layoutWeight(1)
        Text('关闭').fontSize(12).fontColor(MUTED).padding({ left: 8, right: 4 })
          .onClick(() => { this.view = 'main'; })
      }
      .width('100%').height(36).padding({ left: 4, right: 8 })
      .backgroundColor(CARD_ALT)

      Web({ src: this.browserUrl, controller: this.browserController })
        .width('100%')
        .layoutWeight(1)
        .javaScriptAccess(true)
        .domStorageAccess(true)
        .onPageEnd((event: WebPageEndEvent) => {
          if (event.url.length > 0) {
            this.browserInput = event.url;
            this.browserUrl = event.url;
          }
          try {
            this.browserCanBack = this.browserController.accessBackward();
          } catch (err) {
            this.browserCanBack = false;
          }
        })
        .onTitleReceive((event: WebTitleEvent) => {
          if (event.title.length > 0) {
            this.browserTitle = event.title;
          }
        })
    }
    .width('100%')
    .layoutWeight(1)
    .backgroundColor(BG)
  }

  private closeDetail(): void {
    this.detail = null;
    this.detailBusy = false;
    this.detailTitle = '';
    if (this.view === 'detail') this.view = 'main';
  }

  private clearTransient(): void {
    this.detail = null;
    this.detailBusy = false;
    this.detailTitle = '';
    this.actionOpen = false;
    this.editOpen = false;
  }

  private goBack(): void {
    if (this.view === 'browser') {
      try {
        if (this.browserController.accessBackward()) {
          this.browserController.backward();
          return;
        }
      } catch (err) {
      }
      this.view = 'main';
      return;
    }
    if (this.updateOpen) {
      this.updateOpen = false;
      return;
    }
    if (this.actionOpen) {
      this.actionOpen = false;
      return;
    }
    if (this.editOpen) {
      this.editOpen = false;
      return;
    }
    if (this.detail !== null || this.detailBusy) {
      this.closeDetail();
      return;
    }
    if (this.view !== 'main') {
      this.view = 'main';
      return;
    }
    if (this.tab !== 'home') {
      this.switchTab('home');
    }
  }

  onBackPress(): boolean {
    if (this.view === 'browser') {
      this.goBack();
      return true;
    }
    if (this.updateOpen || this.actionOpen || this.editOpen) {
      this.goBack();
      return true;
    }
    if (this.detail !== null || this.detailBusy || this.view !== 'main') {
      this.goBack();
      return true;
    }
    if (this.tab !== 'home') {
      this.goBack();
      return true;
    }
    if (this.homeTab !== 'mine') {
      this.closeDetail();
      this.homeTab = 'mine';
      return true;
    }
    return false;
  }

  private async switchTab(tab: string): Promise<void> {
    this.clearTransient();
    this.tab = tab;
    this.view = 'main';
    this.statusMsg = '';
    if (tab === 'home') {
      await this.loadView('dashboard');
      if (this.homeTab === 'fund') await this.reloadInvest(1);
    } else if (tab === 'more') {
      await this.loadView('notes');
      await this.reloadFund(1);
      await this.reloadInvest(1);
    } else if (tab === 'profile') {
      this.statusMsg = '';
    }
  }

  private async submitAsset(): Promise<void> {
    if (this.assetBusy) return;
    const total = Number(this.assetFormTotal);
    if (this.assetFormDate.length === 0 || total <= 0) {
      this.assetMsg = '请填写日期与总资产';
      return;
    }
    this.assetBusy = true;
    this.assetMsg = '';
    try {
      await this.api.addAsset({ asset_date: this.assetFormDate, total_asset: total });
      this.assetMsg = '资产记录已提交';
      this.assetFormTotal = '';
      await this.loadDashboard();
      this.assets = await this.api.dailyAssets('2000-01-01', todayStr());
    } catch (err) {
      this.assetMsg = (err as Error).message;
    } finally {
      this.assetBusy = false;
    }
  }

  private currentVersionCode(): number {
    return APP_VERSION_CODE;
  }

  private async checkUpdate(): Promise<void> {
    this.statusMsg = '正在检查更新…';
    try {
      const latest = await this.api.latestApp('android');
      if (latest.version_code <= this.currentVersionCode()) {
        this.statusMsg = `当前已是最新版本 v${latest.version}`;
        return;
      }
      this.updateInfo = latest;
      this.updateError = '';
      this.updateOpen = true;
      this.statusMsg = `发现新版本 v${latest.version}`;
    } catch (err) {
      this.statusMsg = (err as Error).message;
    }
  }

  private async startAppUpdate(): Promise<void> {
    if (this.updateInfo === null || this.updateBusy) return;
    const info = this.updateInfo;
    this.updateBusy = true;
    this.updateError = '';
    try {
      const bridge = Bridge.createBridge('mmUpdateBridge');
      const result = await bridge.callMethod('startUpdate', info.file_path, info.version,
        String(info.file_size), info.sha256 === undefined ? '' : info.sha256);
      if (String(result) !== 'ok') {
        throw new Error(String(result));
      }
      this.updateOpen = false;
      this.statusMsg = `开始下载 v${info.version}，支持断点续传`;
    } catch (bridgeErr) {
      try {
        const context = getContext(this) as common.UIAbilityContext;
        const want: Want = {
          bundleName: 'cn.zmvip.mm888',
          abilityName: 'cn.zmvip.mm888.UpdateActivity',
          parameters: {
            url: info.file_path,
            version: info.version,
            size: String(info.file_size),
            sha256: info.sha256 === undefined ? '' : info.sha256,
          },
        };
        await context.startAbility(want);
        this.updateOpen = false;
        this.statusMsg = `开始下载 v${info.version}，支持断点续传`;
      } catch (err) {
        this.updateError = `${(bridgeErr as Error).message}；${(err as Error).message}`;
        this.statusMsg = this.updateError;
      }
    } finally {
      this.updateBusy = false;
    }
  }

  private async clearCache(): Promise<void> {
    await this.db.clear();
    this.cacheNote = '缓存已清理';
    this.statusMsg = '本地缓存已清理';
  }

  private subTitle(): string {
    if (this.view === 'browser') return '内置浏览器';
    if (this.view === 'settings') return '个人设置';
    if (this.view === 'feedback') return '帮助与反馈';
    if (this.view === 'admin') return '管理后台';
    if (this.view === 'notifications') return '通知中心';
    if (this.view === 'notes') return '炒股笔记';
    if (this.view === 'investors') return '我的投资人';
    if (this.view === 'products') return '基金产品';
    if (this.view === 'assets') return '资产记录';
    if (this.view === 'net') return '净值明细';
    if (this.view === 'stocks') return '交易持仓';
    if (this.view === 'ttrading') return '做T记录';
    if (this.view === 'about') return '关于 888';
    if (this.view === 'detail') return this.detailTitle.length > 0 ? this.detailTitle : '投资详情';
    return '888';
  }

  @Builder
  private mark() {
    Text('888')
      .width(42)
      .height(42)
      .textAlign(TextAlign.Center)
      .fontSize(14)
      .fontWeight(FontWeight.Bold)
      .fontColor('#FFFFFF')
      .backgroundColor(ACCENT)
      .borderRadius(12)
  }

  @Builder
  private panelHead(eyebrow: string, title: string) {
    Column() {
      Text(title)
        .fontSize(16)
        .fontWeight(FontWeight.Bold)
        .fontColor(TEXT)
    }
    .alignItems(HorizontalAlign.Start)
    .width('100%')
    .margin({ bottom: 10 })
  }

  @Builder
  private stat(label: string, value: string, color: string, sub: string) {
    Column() {
      Text(label)
        .fontSize(11)
        .fontColor(MUTED)
      Text(value)
        .fontSize(20)
        .fontWeight(FontWeight.Bold)
        .fontColor(color)
        .margin({ top: 6 })
      Text(sub)
        .fontSize(10)
        .fontColor(MUTED)
        .margin({ top: 4 })
    }
    .alignItems(HorizontalAlign.Start)
    .layoutWeight(1)
    .padding(12)
    .backgroundColor(CARD)
    .borderRadius(10)
    .border({ width: 1, color: DIVIDER })
  }

  @Builder
  private kv(label: string, value: string, color: string) {
    Row() {
      Text(label)
        .fontSize(12)
        .fontColor(MUTED)
      Blank()
      Text(value)
        .fontSize(12)
        .fontColor(color)
        .copyOption(CopyOptions.LocalDevice)
    }
    .width('100%')
    .padding({ top: 5, bottom: 5 })
  }

  @Builder
  private loginView() {
    Column() {
      Blank()
      Row() {
        this.mark()
        Column() {
          Text('888.zmvip.cn')
            .fontSize(18)
            .fontWeight(FontWeight.Bold)
            .fontColor(TEXT)
          Text('investment ledger')
            .fontSize(10)
            .fontColor(MUTED)
            .margin({ top: 3 })
        }
        .alignItems(HorizontalAlign.Start)
        .margin({ left: 12 })
      }
      .width('100%')

      Text('资产、净值与交易记录，一处统一管理。')
        .fontSize(22)
        .fontWeight(FontWeight.Bold)
        .fontColor(TEXT)
        .margin({ top: 28 })
      Text('新站沿用 MM 账号体系，登录后自动读取你的会员档案与 888 业务数据。')
        .fontSize(12)
        .fontColor(MUTED)
        .lineHeight(20)
        .margin({ top: 10, bottom: 22 })

      Text('账号')
        .fontSize(11)
        .fontColor(MUTED)
        .width('100%')
      TextInput({ placeholder: '用户名或 UID', text: this.account })
        .onChange((value: string) => {
          this.account = value;
        })
        .height(46)
        .width('100%')
        .backgroundColor(CARD)
        .fontColor(TEXT)
        .placeholderColor('#9E9E9E')
        .borderRadius(12)
        .margin({ top: 6, bottom: 14 })

      Text('密码')
        .fontSize(11)
        .fontColor(MUTED)
        .width('100%')
      TextInput({ placeholder: 'MM 登录密码', text: this.password })
        .type(InputType.Password)
        .onChange((value: string) => {
          this.password = value;
        })
        .height(46)
        .width('100%')
        .backgroundColor(CARD)
        .fontColor(TEXT)
        .placeholderColor('#9E9E9E')
        .borderRadius(12)
        .margin({ top: 6, bottom: 14 })

      if (this.loginError.length > 0) {
        Text(this.loginError)
          .fontSize(12)
          .fontColor(DANGER)
          .width('100%')
          .margin({ bottom: 10 })
      }

      Button(this.loginBusy ? '登录中…' : '登录')
        .width('100%')
        .height(48)
        .fontSize(15)
        .fontColor('#FFFFFF')
        .backgroundColor(ACCENT)
        .borderRadius(12)
        .enabled(!this.loginBusy)
        .onClick(() => {
          this.doLogin();
        })

      Text('账号由 MM 统一创建与管理，888 不提供独立注册。')
        .fontSize(11)
        .fontColor(MUTED)
        .margin({ top: 16 })
      Blank()
    }
    .width('100%')
    .height('100%')
    .padding(24)
    .backgroundColor(BG)
  }

  @Builder
  private topTab(label: string, active: boolean, action: string) {
    Text(label)
      .fontSize(16)
      .fontWeight(active ? FontWeight.Bold : FontWeight.Normal)
      .fontColor('#FFFFFF')
      .opacity(active ? 1 : 0.62)
      .padding({ left: 16, right: 16, top: 8, bottom: 8 })
      .onClick(() => {
        this.onTopTab(action);
      })
  }

  private onTopTab(action: string): void {
    if (action === 'home-mine') {
      this.closeDetail();
      this.homeTab = 'mine';
    } else if (action === 'home-fund') {
      this.closeDetail();
      this.homeTab = 'fund';
      this.reloadInvest(1);
    } else if (action === 'add-asset') {
      this.addTab = 'asset';
    } else if (action === 'add-transfer') {
      this.addTab = 'transfer';
    }
  }

  @Builder
  private appBar() {
    Row() {
      if (this.view !== 'main') {
        Text('‹')
          .fontSize(34)
          .fontColor('#FFFFFF')
          .width(42)
          .textAlign(TextAlign.Center)
          .onClick(() => {
            this.goBack();
          })
        Text(this.subTitle())
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor('#FFFFFF')
        Blank()
      } else if (this.tab === 'home') {
        Row() {
          this.topTab('我的', this.homeTab === 'mine', 'home-mine')
          this.topTab('基金', this.homeTab === 'fund', 'home-fund')
        }
        Blank()
        Text('＋')
          .fontSize(28)
          .fontColor('#FFFFFF')
          .width(44)
          .textAlign(TextAlign.Center)
          .onClick(() => {
            this.clearTransient();
            this.tab = 'add';
            this.addTab = 'asset';
          })
      } else if (this.tab === 'add') {
        Row() {
          this.topTab('资产记录', this.addTab === 'asset', 'add-asset')
          this.topTab('投资记录', this.addTab === 'transfer', 'add-transfer')
        }
        Blank()
      } else {
        Text(this.tab === 'more' ? '更多' : '我')
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor('#FFFFFF')
        Blank()
        if (this.tab === 'more') {
          Text('⟳')
            .fontSize(20)
            .fontColor('#FFFFFF')
            .width(44)
            .textAlign(TextAlign.Center)
            .onClick(() => {
              this.reloadFund(1);
              this.reloadInvest(1);
              this.statusMsg = '已刷新';
            })
        }
      }
    }
    .width('100%')
    .height(56)
    .padding({ left: 6, right: 8 })
    .backgroundColor(ACCENT)
    .alignItems(VerticalAlign.Center)
  }

  @Builder
  private bottomItem(id: string, label: string) {
    Column() {
      Text(label === '添加' ? '＋' : label === '首页' ? '⌂' : label === '更多' ? '≡' : '○')
        .fontSize(label === '添加' ? 24 : 18)
        .fontColor(this.tab === id ? ACCENT : '#9E9E9E')
        .height(26)
        .textAlign(TextAlign.Center)
      Text(label)
        .fontSize(11)
        .fontColor(this.tab === id ? ACCENT : '#9E9E9E')
        .margin({ top: 1 })
    }
    .layoutWeight(1)
    .height(56)
    .justifyContent(FlexAlign.Center)
    .onClick(() => {
      this.switchTab(id);
    })
  }

  @Builder
  private bottomNav() {
    Row() {
      this.bottomItem('home', '首页')
      this.bottomItem('more', '更多')
      this.bottomItem('add', '添加')
      this.bottomItem('profile', '我')
    }
    .width('100%')
    .height(58)
    .backgroundColor('#FFFFFF')
    .border({ width: { top: 1 }, color: DIVIDER })
  }

  @Builder
  private mainView() {
    Column() {
      this.appBar()
      if (this.view === 'browser') {
        this.browserView()
      } else if (this.view !== 'main') {
        Scroll() {
          Column() {
            this.subPageView()
            if (this.actionOpen) { this.actionDialog() }
            if (this.editOpen) { this.editInvestorDialog() }
            if (this.detail !== null || this.detailBusy) { this.detailCard() }
          }
          .width('100%')
          .padding(12)
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)
      } else if (this.tab === 'home') {
        Scroll() {
          Column() {
            if (this.homeTab === 'mine') {
              this.homeMineView()
            } else {
              this.homeFundView()
            }
            if (this.actionOpen) { this.actionDialog() }
            if (this.editOpen) { this.editInvestorDialog() }
            if (this.detail !== null || this.detailBusy) { this.detailCard() }
          }
          .width('100%')
          .padding({ left: 10, right: 10, bottom: 16 })
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)
      } else if (this.tab === 'add') {
        Scroll() {
          Column() {
            this.addView()
          }
          .width('100%')
          .padding(12)
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)
      } else if (this.tab === 'more') {
        Scroll() {
          Column() {
            this.moreView()
            if (this.actionOpen) { this.actionDialog() }
            if (this.editOpen) { this.editInvestorDialog() }
            if (this.detail !== null || this.detailBusy) { this.detailCard() }
          }
          .width('100%')
          .padding({ left: 10, right: 10, bottom: 16 })
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)
      } else {
        Scroll() {
          Column() {
            this.profileView()
          }
          .width('100%')
          .padding({ left: 12, right: 12, top: 8, bottom: 12 })
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)
      }
      if (this.view === 'main') {
        this.bottomNav()
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(BG)
  }

  @Builder
  private subPageView() {
    if (this.view === 'settings') {
      this.settingsView()
    } else if (this.view === 'feedback') {
      this.feedbackView()
    } else if (this.view === 'admin') {
      this.adminView()
    } else if (this.view === 'notifications') {
      this.notificationsView()
    } else if (this.view === 'notes') {
      this.notesView()
    } else if (this.view === 'assets') {
      this.assetsView()
    } else if (this.view === 'net') {
      this.netView()
    } else if (this.view === 'stocks') {
      this.stocksView()
    } else if (this.view === 'ttrading') {
      this.ttradingView()
    } else if (this.view === 'investors') {
      this.investorsView()
    } else if (this.view === 'products') {
      this.fundProductsView()
    } else if (this.view === 'about') {
      this.aboutView()
    }
  }

  @Builder
  private cardTitle(title: string) {
    Text(title)
      .fontSize(16)
      .fontWeight(FontWeight.Bold)
      .fontColor(TEXT)
      .width('100%')
      .margin({ bottom: 12 })
  }

  @Builder
  private labeledValue(label: string, value: string, color: string) {
    Column() {
      Text(label).fontSize(12).fontColor(MUTED)
      Text(value).fontSize(18).fontWeight(FontWeight.Bold).fontColor(color).margin({ top: 4 })
    }
    .layoutWeight(1)
    .alignItems(HorizontalAlign.Start)
  }

  @Builder
  private profitDayCell(cell: ProfitDayCell) {
    Column() {
      Text(cell.hasData ? `${cell.day}日` : '').fontSize(10).fontColor(MUTED)
      Text(cell.hasData ? signedMoney(cell.profit) : '')
        .fontSize(10)
        .fontColor(cell.hasData ? toneColor(cell.profit) : MUTED)
        .margin({ top: 2 })
    }
    .layoutWeight(1)
    .padding({ top: 7, bottom: 7 })
    .alignItems(HorizontalAlign.Center)
  }

  @Builder
  private profitWeekRow(row: ProfitWeekRow) {
    Row() {
      ForEach(row.days, (cell: ProfitDayCell) => {
        this.profitDayCell(cell)
      }, (cell: ProfitDayCell) => cell.cellKey)
      Column() {
        Text('周').fontSize(9).fontColor('#8D6E63')
        Text(signedMoney(row.weekProfit)).fontSize(10).fontWeight(FontWeight.Bold)
          .fontColor(toneColor(row.weekProfit)).margin({ top: 2 })
      }
      .layoutWeight(1.2)
      .padding({ top: 7, bottom: 7 })
      .alignItems(HorizontalAlign.Center)
      .backgroundColor('#FFF8E1')
    }
    .width('100%')
    .border({ width: { bottom: 1 }, color: DIVIDER })
  }

  @Builder
  private returnLineChart() {
    Column() {
      Canvas(this.returnCtx)
        .width('100%')
        .height(150)
        .onReady(() => { this.drawReturnLine(); })
      Row() {
        Text('● 我的账户').fontSize(10).fontColor(ACCENT)
        Text('● 上证指数').fontSize(10).fontColor('#FF9800').margin({ left: 14 })
        Blank()
        Text('最近 30 个交易日').fontSize(10).fontColor(MUTED)
      }
      .width('100%').margin({ top: 4 })
    }
    .width('100%')
  }

  @Builder
  private barChart(values: number[], color: string, min: number, max: number) {
    Row() {
      ForEach(values, (value: number, index: number) => {
        Column()
          .width(7)
          .height(this.barHeight(value, min, max))
          .backgroundColor(color)
          .borderRadius(2)
          .margin({ right: 3 })
      }, (value: number, index: number) => `${index}-${value}`)
    }
    .width('100%')
    .height(72)
    .alignItems(VerticalAlign.Bottom)
  }

  @Builder
  private homeMineView() {
    if (this.cacheNote.length > 0) {
      Text(this.cacheNote).fontSize(10).fontColor(MUTED).width('100%').margin({ bottom: 6 })
    }
    Column() {
      Text('总资产').fontSize(14).fontColor(MUTED)
      Text(this.hasAsset ? `¥${money(this.totalAsset)}` : '¥0.00')
        .fontSize(32).fontWeight(FontWeight.Bold).fontColor(TEXT).margin({ top: 6 })
      Row() {
        this.labeledValue('日收益', this.hasAsset ? signedMoney(this.dailyProfit) : '¥0.00',
          this.hasAsset ? toneColor(this.dailyProfit) : MUTED)
        this.labeledValue('日收益率', this.hasAsset ? signedPct(this.dailyRate) : '0.00%',
          this.hasAsset ? toneColor(this.dailyRate) : MUTED)
      }
      .width('100%').margin({ top: 14 })
      Text(this.hasAsset ? `更新于 ${this.assetDate}` : '暂无资产记录').fontSize(10).fontColor(MUTED).margin({ top: 8 })
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
    .shadow({ radius: 2, color: '#14000000', offsetY: 1 }).margin({ top: 8 })

    Column() {
      this.cardTitle('大盘指数')
      Row() {
        this.indexCell('上证指数', this.shIndex, this.shChange)
        Column().width(1).height(52).backgroundColor(DIVIDER)
        this.indexCell('深证成指', this.szIndex, this.szChange)
        Column().width(1).height(52).backgroundColor(DIVIDER)
        this.indexCell('创业板指', this.cyIndex, this.cyChange)
      }
      .width('100%')
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
    .shadow({ radius: 2, color: '#14000000', offsetY: 1 }).margin({ top: 8 })

    Column() {
      this.cardTitle('收益明细')
      Row() {
        this.labeledValue('日收益', signedMoney(this.dailyProfit), toneColor(this.dailyProfit))
        this.labeledValue('近7日收益', signedMoney(this.weeklyProfit), toneColor(this.weeklyProfit))
        this.labeledValue('月收益', signedMoney(this.monthlyProfit), toneColor(this.monthlyProfit))
      }
      .width('100%')
      Row() {
        this.segment('日收益', this.profitTab === 'day', 'profit-day')
        this.segment('月收益', this.profitTab === 'month', 'profit-month')
        this.segment('年收益', this.profitTab === 'year', 'profit-year')
      }
      .width('100%').margin({ top: 12, bottom: 10 })

      if (this.profitTab === 'day') {
        Row() {
          Text('‹').fontSize(22).fontColor(ACCENT).width(32).textAlign(TextAlign.Center)
            .onClick(() => { this.shiftProfitMonth(-1); })
          Text(this.profitMonthLabel()).fontSize(14).fontWeight(FontWeight.Bold)
            .fontColor(TEXT).layoutWeight(1).textAlign(TextAlign.Center)
          Text('›').fontSize(22).fontColor(ACCENT).width(32).textAlign(TextAlign.Center)
            .onClick(() => { this.shiftProfitMonth(1); })
        }
        .width('100%').margin({ bottom: 6 })
        Row() {
          Text('一').fontSize(10).fontColor(MUTED).layoutWeight(1).textAlign(TextAlign.Center)
          Text('二').fontSize(10).fontColor(MUTED).layoutWeight(1).textAlign(TextAlign.Center)
          Text('三').fontSize(10).fontColor(MUTED).layoutWeight(1).textAlign(TextAlign.Center)
          Text('四').fontSize(10).fontColor(MUTED).layoutWeight(1).textAlign(TextAlign.Center)
          Text('五').fontSize(10).fontColor(MUTED).layoutWeight(1).textAlign(TextAlign.Center)
          Text('周').fontSize(10).fontColor('#8D6E63').layoutWeight(1.2).textAlign(TextAlign.Center)
        }
        .width('100%').padding({ top: 6, bottom: 6 }).backgroundColor(CARD_ALT)
        if (this.profitWeeks().length === 0) {
          Text('本月暂无收益记录').fontSize(12).fontColor(MUTED).padding(16)
        }
        ForEach(this.profitWeeks(), (row: ProfitWeekRow) => {
          this.profitWeekRow(row)
        }, (row: ProfitWeekRow) => row.weekKey)
      } else if (this.profitTab === 'month') {
        Row() {
          Text('‹').fontSize(22).fontColor(ACCENT).width(32).textAlign(TextAlign.Center)
            .onClick(() => { this.shiftProfitYear(-1); })
          Text(`${this.profitYear}年`).fontSize(14).fontWeight(FontWeight.Bold)
            .fontColor(TEXT).layoutWeight(1).textAlign(TextAlign.Center)
          Text('›').fontSize(22).fontColor(ACCENT).width(32).textAlign(TextAlign.Center)
            .onClick(() => { this.shiftProfitYear(1); })
        }
        .width('100%').margin({ bottom: 8 })
        Grid() {
          ForEach(this.monthlyProfitCells(), (cell: MonthProfitCell) => {
            GridItem() {
              Column() {
                Text(`${cell.month}月`).fontSize(10).fontColor(MUTED)
                Text(signedMoney(cell.profit)).fontSize(11).fontWeight(FontWeight.Bold)
                  .fontColor(toneColor(cell.profit)).margin({ top: 4 })
              }
              .width('100%').height(60).justifyContent(FlexAlign.Center)
              .backgroundColor(CARD_ALT).borderRadius(8)
            }
          }, (cell: MonthProfitCell) => `${cell.month}`)
        }
        .columnsTemplate('1fr 1fr 1fr 1fr')
        .columnsGap(6)
        .rowsGap(6)
        .height(204)
      } else {
        if (this.yearlyProfitCells().length === 0) {
          Text('暂无年度收益记录').fontSize(12).fontColor(MUTED).padding(16)
        }
        ForEach(this.yearlyProfitCells(), (cell: YearProfitCell) => {
          Row() {
            Text(`${cell.year}年`).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT)
            Blank()
            Text(signedMoney(cell.profit)).fontSize(14).fontWeight(FontWeight.Bold)
              .fontColor(toneColor(cell.profit))
          }
          .width('100%').padding(12)
          .backgroundColor(CARD_ALT).borderRadius(8).margin({ bottom: 6 })
        }, (cell: YearProfitCell) => cell.year)
      }
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
    .shadow({ radius: 2, color: '#14000000', offsetY: 1 }).margin({ top: 8 })

    Column() {
      this.cardTitle('收益率走势')
      Row() {
        this.segment('本月', this.returnPeriod === 'this_month', 'return-this_month')
        this.segment('上月', this.returnPeriod === 'last_month', 'return-last_month')
        this.segment('本年', this.returnPeriod === 'this_year', 'return-this_year')
        this.segment('全部', this.returnPeriod === 'all', 'return-all')
        this.segment('自定义', this.returnPeriod === 'custom', 'return-custom')
      }
      .width('100%')
      if (this.returnPeriod === 'custom') {
        Row() {
          TextInput({ placeholder: '开始', text: this.returnStart })
            .onChange((value: string) => { this.returnStart = value; })
            .height(32).layoutWeight(1).fontSize(11).backgroundColor(CARD_ALT).borderRadius(6)
          TextInput({ placeholder: '结束', text: this.returnEnd })
            .onChange((value: string) => { this.returnEnd = value; })
            .height(32).layoutWeight(1).fontSize(11).backgroundColor(CARD_ALT).borderRadius(6).margin({ left: 6 })
          Button('确定').height(32).fontSize(11).fontColor('#FFFFFF').backgroundColor(ACCENT)
            .borderRadius(6).margin({ left: 6 }).onClick(() => { this.loadReturnChart(); })
        }
        .width('100%').margin({ top: 8 })
      }
      if (this.returnChart !== null) {
        Text(`我的账户 ${signedPct(this.returnChart.my_cumulative_return)}  ·  上证 ${signedPct(this.returnChart.shanghai_cumulative_return)}`)
          .fontSize(11).fontColor(MUTED).margin({ top: 10 })
        this.returnLineChart()
        Row() {
          Text(`跑赢大盘  ${signedPct(this.returnChart.outperform)}`)
            .fontSize(16).fontWeight(FontWeight.Bold).fontColor(toneColor(this.returnChart.outperform))
          Blank()
          Text(`${this.returnChart.start_date} ~ ${this.returnChart.end_date}`).fontSize(10).fontColor(MUTED)
        }
        .width('100%').margin({ top: 8 })
        Row() {
          this.labeledValue('我的累计', signedPct(this.returnChart.my_cumulative_return), toneColor(this.returnChart.my_cumulative_return))
          this.labeledValue('我的当日', signedPct(this.returnChart.my_daily_return), toneColor(this.returnChart.my_daily_return))
          this.labeledValue('上证当日', signedPct(this.returnChart.shanghai_daily_return), toneColor(this.returnChart.shanghai_daily_return))
        }
        .width('100%').margin({ top: 10 })
      } else {
        Text('暂无收益率数据').fontSize(12).fontColor(MUTED).margin({ top: 10 })
      }
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
    .shadow({ radius: 2, color: '#14000000', offsetY: 1 }).margin({ top: 8 })

    Column() {
      this.cardTitle('资产记录')
      if (this.assets.length === 0) {
        Text('暂无资产记录').fontSize(12).fontColor(MUTED)
      }
      ForEach(this.assets.slice().reverse().slice(0, 20), (row: AssetRow) => {
        Row() {
          Column() {
            Text(row.asset_date).fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT)
            Row() {
              Text(`净值 ${Number(row.net_value).toFixed(4)}`).fontSize(11).fontColor(MUTED).margin({ right: 10 })
              Text(`日盈亏 ${signedMoney(row.daily_profit)}`).fontSize(11).fontColor(toneColor(row.daily_profit)).margin({ right: 10 })
              Text(`收益率 ${signedPct(row.daily_rate)}`).fontSize(11).fontColor(toneColor(row.daily_rate))
            }
            .margin({ top: 4 })
          }
          .alignItems(HorizontalAlign.Start)
          Blank()
          Text(`¥${money(row.total_asset)}`).fontSize(16).fontWeight(FontWeight.Bold).fontColor(ACCENT)
        }
        .width('100%').padding({ top: 10, bottom: 10 }).border({ width: { bottom: 1 }, color: DIVIDER })
      }, (row: AssetRow) => `${row.id}`)
      Row() {
        Text('查看全部').fontSize(12).fontColor(ACCENT).onClick(() => { this.selectView('assets'); })
        Blank()
        Text(`${this.assets.length} 条记录`).fontSize(11).fontColor(MUTED)
      }
      .width('100%').margin({ top: 10 })
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
    .shadow({ radius: 2, color: '#14000000', offsetY: 1 }).margin({ top: 8 })

    Column() {
      Row() {
        this.cardTitle('净值走势图')
        Blank()
      }
      Row() {
        this.segment('1月', this.netPeriod === '1m', 'net-1m')
        this.segment('3月', this.netPeriod === '3m', 'net-3m')
        this.segment('6月', this.netPeriod === '6m', 'net-6m')
        this.segment('1年', this.netPeriod === '1y', 'net-1y')
        this.segment('全部', this.netPeriod === 'all', 'net-all')
      }
      .width('100%').margin({ bottom: 10 })
      if (this.netSlice().length === 0) {
        Text('暂无净值记录').fontSize(12).fontColor(MUTED)
      } else {
        Row() {
          ForEach(this.netSlice(), (row: NetValueRow) => {
            Column().width(5).height(6 + Math.abs(row.net_value) * 22).backgroundColor(ACCENT)
              .borderRadius(2).margin({ right: 3 })
          }, (row: NetValueRow) => `${row.id}`)
        }
        .width('100%').height(72).alignItems(VerticalAlign.Bottom)
        Row() {
          Text('最新净值').fontSize(11).fontColor(MUTED)
          Blank()
          Text(Number(this.netSlice()[this.netSlice().length - 1].net_value).toFixed(4))
            .fontSize(14).fontWeight(FontWeight.Bold).fontColor(ACCENT)
        }
        .width('100%').margin({ top: 6 })
      }
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
    .shadow({ radius: 2, color: '#14000000', offsetY: 1 }).margin({ top: 8, bottom: 8 })
  }

  @Builder
  private indexCell(name: string, value: number, change: number) {
    Column() {
      Text(name).fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
      Text(money(value)).fontSize(16).fontWeight(FontWeight.Bold).fontColor(TEXT).margin({ top: 4 })
      Text(signedPct(change)).fontSize(12).fontColor(toneColor(change)).margin({ top: 2 })
    }
    .layoutWeight(1)
    .alignItems(HorizontalAlign.Center)
  }

  @Builder
  private segment(label: string, active: boolean, action: string) {
    Text(label)
      .fontSize(12)
      .fontColor(active ? '#FFFFFF' : MUTED)
      .backgroundColor(active ? ACCENT : CARD_ALT)
      .padding({ left: 8, right: 8, top: 5, bottom: 5 })
      .borderRadius(4)
      .margin({ right: 5 })
      .onClick(() => {
        this.onSegment(action);
      })
  }

  private onSegment(action: string): void {
    if (action === 'profit-day') {
      this.profitTab = 'day';
    } else if (action === 'profit-month') {
      this.profitTab = 'month';
    } else if (action === 'profit-year') {
      this.profitTab = 'year';
    } else if (action === 'return-this_month') {
      this.returnPeriod = 'this_month';
      this.loadReturnChart();
    } else if (action === 'return-last_month') {
      this.returnPeriod = 'last_month';
      this.loadReturnChart();
    } else if (action === 'return-this_year') {
      this.returnPeriod = 'this_year';
      this.loadReturnChart();
    } else if (action === 'return-all') {
      this.returnPeriod = 'all';
      this.loadReturnChart();
    } else if (action === 'return-custom') {
      this.returnPeriod = 'custom';
    } else if (action === 'net-1m') {
      this.netPeriod = '1m';
    } else if (action === 'net-3m') {
      this.netPeriod = '3m';
    } else if (action === 'net-6m') {
      this.netPeriod = '6m';
    } else if (action === 'net-1y') {
      this.netPeriod = '1y';
    } else if (action === 'net-all') {
      this.netPeriod = 'all';
    } else if (action === 'td-published') {
      this.tDrafts = false;
      this.loadTTrading();
    } else if (action === 'td-drafts') {
      this.tDrafts = true;
      this.loadTTrading();
    }
  }

  @Builder
  private homeFundView() {
    if (this.investMsg.length > 0) {
      Text(this.investMsg).fontSize(11).fontColor(ACCENT).width('100%')
        .padding(8).backgroundColor('#E3F2FD').borderRadius(6).margin({ bottom: 8 })
    }
    Column() {
      this.cardTitle('对外投资')
      Row() {
        this.labeledValue('总资产', this.invest !== null ? `¥${money(this.invest.totals.total_asset)}` : '¥0.00', TEXT)
        this.labeledValue('本金', this.invest !== null ? `¥${money(this.invest.totals.total_principal)}` : '¥0.00', TEXT)
      }
      .width('100%')
      Row() {
        this.labeledValue('总盈亏', this.invest !== null ? signedMoney(this.invest.totals.total_profit) : '¥0.00',
          this.invest !== null ? toneColor(this.invest.totals.total_profit) : MUTED)
        this.labeledValue('日盈亏', this.invest !== null ? signedMoney(this.invest.totals.daily_profit) : '¥0.00',
          this.invest !== null ? toneColor(this.invest.totals.daily_profit) : MUTED)
      }
      .width('100%').margin({ top: 12 })
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
    .shadow({ radius: 2, color: '#14000000', offsetY: 1 }).margin({ top: 8 })

    Column() {
      this.cardTitle('投资基金')
      if (this.invest === null || this.invest.invest_records.length === 0) {
        Text('暂无投资基金').fontSize(12).fontColor(MUTED).padding(8)
      }
      ForEach(this.invest !== null ? this.invest.invest_records : [], (row: InvestRecord) => {
        Column() {
          Row() {
            Text(row.manager_name.length > 0 ? row.manager_name : `ID:${row.manager_id}`)
              .fontSize(14).fontWeight(FontWeight.Bold).fontColor(ACCENT)
            Blank()
            Text(`¥${money(row.total_asset)}`).fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT)
          }
          .width('100%')
          Row() {
            Text(row.product_id).fontSize(12).fontColor(MUTED)
            Blank()
            Text(`本金 ¥${money(row.principal)}  ·  ${money(row.shares)} 份`)
              .fontSize(11).fontColor(MUTED)
          }
          .width('100%').margin({ top: 6 })
          Row() {
            Text(`盈亏 ${signedMoney(row.profit)}`).fontSize(13).fontColor(toneColor(row.profit))
            Blank()
            Text('查看详情 ›').fontSize(11).fontColor(ACCENT)
          }
          .width('100%').margin({ top: 6 })
        }
        .width('100%').padding({ top: 10, bottom: 10 }).border({ width: { bottom: 1 }, color: DIVIDER })
        .onClick(() => { this.openInvestDetail(row); })
      }, (row: InvestRecord) => `${row.manager_id}-${row.product_id}`)
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
    .shadow({ radius: 2, color: '#14000000', offsetY: 1 }).margin({ top: 8 })

    Column() {
      this.cardTitle('资金流水记录')
      Row() {
        TextInput({ placeholder: '日期', text: this.investDateFilter })
          .onChange((value: string) => { this.investDateFilter = value; })
          .height(34).layoutWeight(1).fontSize(11).backgroundColor(CARD_ALT).borderRadius(6)
        TextInput({ placeholder: '产品', text: this.investProductFilter })
          .onChange((value: string) => { this.investProductFilter = value; })
          .height(34).layoutWeight(1).fontSize(11).backgroundColor(CARD_ALT).borderRadius(6).margin({ left: 4 })
      }
      .width('100%')
      Row() {
        TextInput({ placeholder: '基金经理', text: this.investManagerFilter })
          .onChange((value: string) => { this.investManagerFilter = value; })
          .height(34).layoutWeight(1).fontSize(11).backgroundColor(CARD_ALT).borderRadius(6)
        TextInput({ placeholder: '类型 in/out', text: this.investTypeFilter })
          .onChange((value: string) => { this.investTypeFilter = value; })
          .height(34).layoutWeight(1).fontSize(11).backgroundColor(CARD_ALT).borderRadius(6).margin({ left: 4 })
      }
      .width('100%').margin({ top: 6 })
      Row() {
        Button('查询').height(30).fontSize(11).fontColor('#FFFFFF').backgroundColor(ACCENT).borderRadius(6)
          .onClick(() => { this.reloadInvest(1); })
        Button('重置').height(30).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT).borderRadius(6)
          .margin({ left: 8 }).onClick(() => {
            this.investDateFilter = '';
            this.investProductFilter = '';
            this.investManagerFilter = '';
            this.investTypeFilter = '';
            this.reloadInvest(1);
          })
        Blank()
        Text(`第 ${this.investPage} 页`).fontSize(11).fontColor(MUTED)
      }
      .width('100%').margin({ top: 8, bottom: 4 })
      if (this.invest === null || this.invest.transfers.length === 0) {
        Text('暂无资金流水').fontSize(12).fontColor(MUTED).padding(8)
      }
      ForEach(this.invest !== null ? this.invest.transfers : [], (row: FundTransfer) => {
        Column() {
          Row() {
            Text(row.transfer_date).fontSize(12).fontColor(MUTED).layoutWeight(1)
            Text(row.product_id.length > 0 ? row.product_id : '-').fontSize(13).fontColor(TEXT)
            Text(row.transfer_type === 'in' ? '买入' : '赎回').fontSize(11).fontColor('#FFFFFF')
              .backgroundColor(row.transfer_type === 'in' ? UP : DOWN)
              .padding({ left: 8, right: 8, top: 2, bottom: 2 }).borderRadius(10).margin({ left: 6 })
          }
          .width('100%')
          Row() {
            this.labeledValue('金额', `¥${money(row.amount)}`, TEXT)
            this.labeledValue('单价', Number(row.price_per_share).toFixed(4), TEXT)
            this.labeledValue('基金经理', row.manager_name.length > 0 ? row.manager_name : `ID:${row.from_uid}`, TEXT)
          }
          .width('100%').margin({ top: 6 })
          Row() {
            this.labeledValue('份额', money(row.shares), TEXT)
            this.labeledValue('剩余份额', money(row.remaining_shares), TEXT)
            this.labeledValue('状态', row.delete_requested === 1 ? '删除待确认' : row.confirmed === 1 ? '已确认' : '待确认',
              row.delete_requested === 1 ? '#FF9800' : row.confirmed === 1 ? DOWN : MUTED)
          }
          .width('100%').margin({ top: 4 })
        }
        .width('100%').padding({ top: 10, bottom: 10 }).border({ width: { bottom: 1 }, color: DIVIDER })
      }, (row: FundTransfer) => `${row.id}`)
      Row() {
        Button('上一页').height(28).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(6).enabled(this.investPage > 1).onClick(() => { this.reloadInvest(this.investPage - 1); })
        Blank()
        Button('下一页').height(28).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(6).onClick(() => { this.reloadInvest(this.investPage + 1); })
      }
      .width('100%').margin({ top: 8 })
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
    .shadow({ radius: 2, color: '#14000000', offsetY: 1 }).margin({ top: 8, bottom: 8 })
  }

  @Builder
  private addView() {
    if (this.addTab === 'asset') {
      Column() {
        this.cardTitle('资产记录')
        TextInput({ placeholder: '日期 YYYY-MM-DD', text: this.assetFormDate })
          .onChange((value: string) => { this.assetFormDate = value; })
          .height(46).width('100%').backgroundColor(CARD_ALT).borderRadius(6)
        TextInput({ placeholder: '总资产', text: this.assetFormTotal })
          .type(InputType.NUMBER_DECIMAL)
          .onChange((value: string) => { this.assetFormTotal = value; })
          .height(46).width('100%').backgroundColor(CARD_ALT).borderRadius(6).margin({ top: 12 })
        if (this.assetMsg.length > 0) {
          Text(this.assetMsg).fontSize(11).fontColor(ACCENT).margin({ top: 8 })
        }
        Button(this.assetBusy ? '提交中…' : '申请添加记录')
          .width('100%').height(46).fontSize(14).fontColor('#FFFFFF')
          .backgroundColor(ACCENT).borderRadius(23).margin({ top: 20 })
          .enabled(!this.assetBusy).onClick(() => { this.submitAsset(); })
      }
      .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
      .shadow({ radius: 2, color: '#14000000', offsetY: 1 })
    } else {
      Column() {
        this.cardTitle('投资记录')
        Row() {
          Button('买入').height(36).fontSize(13).layoutWeight(1)
            .fontColor(this.invType === 'in' ? '#FFFFFF' : MUTED)
            .backgroundColor(this.invType === 'in' ? ACCENT : CARD_ALT).borderRadius(6)
            .onClick(() => { this.changeInvestType('in'); })
          Button('赎回').height(36).fontSize(13).layoutWeight(1).margin({ left: 8 })
            .fontColor(this.invType === 'out' ? '#FFFFFF' : MUTED)
            .backgroundColor(this.invType === 'out' ? ACCENT : CARD_ALT).borderRadius(6)
            .onClick(() => { this.changeInvestType('out'); })
        }
        .width('100%').margin({ bottom: 12 })
        Button(this.invManagerName.length > 0 ? `基金经理：${this.invManagerName}` : '点击选择基金经理')
          .width('100%').height(44).fontSize(12).fontColor(TEXT).backgroundColor(CARD_ALT)
          .borderRadius(6).margin({ bottom: 12 }).onClick(() => { this.openManagerPicker(); })
        TextInput({ placeholder: '日期 YYYY-MM-DD', text: this.invDate })
          .onChange((value: string) => { this.invDate = value; })
          .height(44).width('100%').backgroundColor(CARD_ALT).borderRadius(6).margin({ bottom: 12 })
        TextInput({ placeholder: '备注', text: this.invNotes })
          .onChange((value: string) => { this.invNotes = value; })
          .height(44).width('100%').backgroundColor(CARD_ALT).borderRadius(6).margin({ bottom: 12 })
        Button(this.invProductName.length > 0 ? `产品：${this.invProductName}` : '点击选择产品')
          .width('100%').height(44).fontSize(12).fontColor(TEXT).backgroundColor(CARD_ALT)
          .borderRadius(6).margin({ bottom: 12 }).onClick(() => { this.openProductPicker(); })
        TextInput({ placeholder: '交易密码（6 位数字）', text: this.invPwd })
          .type(InputType.Password)
          .onChange((value: string) => { this.invPwd = value; })
          .height(44).width('100%').backgroundColor(CARD_ALT).borderRadius(6).margin({ bottom: 12 })
        Row() {
          TextInput({ placeholder: '金额', text: this.invAmount })
            .type(InputType.NUMBER_DECIMAL)
            .onChange((value: string) => { this.invAmount = value; })
            .height(44).layoutWeight(1).backgroundColor(CARD_ALT).borderRadius(6)
          if (this.invType === 'out') {
            Button('转出全部').height(44).fontSize(11).fontColor(ACCENT).backgroundColor(CARD_ALT)
              .borderRadius(6).margin({ left: 8 }).onClick(() => { this.redeemAll(); })
          }
        }
        .width('100%')
        Text(this.invType === 'out'
          ? (this.investAssetBusy ? '正在读取可赎回金额…' : `可赎回上限 ¥${money(this.investAsset !== null ? this.investAsset.total_asset : 0)}`)
          : '单笔买入最高 10 万元')
          .fontSize(11).fontColor(MUTED).margin({ top: 8 })
        if (this.investMsg.length > 0) {
          Text(this.investMsg).fontSize(11).fontColor(DANGER).margin({ top: 8 })
        }
        Button(this.investBusy ? '提交中…' : '申请添加记录')
          .width('100%').height(46).fontSize(14).fontColor('#FFFFFF')
          .backgroundColor(ACCENT).borderRadius(23).margin({ top: 20 })
          .enabled(!this.investBusy).onClick(() => { this.submitInvestRequest(); })

        if (this.pickerOpen === 'manager') {
          Text('选择基金经理').fontSize(13).fontWeight(FontWeight.Bold).fontColor(ACCENT).margin({ top: 14, bottom: 6 })
          Row() {
            TextInput({ placeholder: '搜索姓名或 UID', text: this.pickerKeyword })
              .onChange((value: string) => { this.pickerKeyword = value; })
              .height(36).layoutWeight(1).backgroundColor(CARD_ALT).borderRadius(6)
            Button('搜索').height(36).fontSize(11).fontColor('#FFFFFF').backgroundColor(ACCENT)
              .borderRadius(6).margin({ left: 6 }).onClick(() => { this.searchManagers(); })
          }
          ForEach(this.friends, (row: FriendUser) => {
            Button(`${row.real_name.length > 0 ? row.real_name : 'ID:' + row.uid} · ID:${row.id}${row.id === this.userUid ? '（本人）' : ''}`)
              .width('100%').height(38).fontSize(11).fontColor(TEXT).backgroundColor(CARD_ALT)
              .borderRadius(6).margin({ top: 5 }).onClick(() => { this.selectManager(row); })
          }, (row: FriendUser) => `${row.id}`)
        }
        if (this.pickerOpen === 'product') {
          Text('选择产品').fontSize(13).fontWeight(FontWeight.Bold).fontColor(ACCENT).margin({ top: 14, bottom: 6 })
          ForEach(this.managerProductList, (row: ManagerProduct) => {
            Button(`${row.product_id} · ${row.product_type}类 · ${row.dividend_method} ${Number(row.dividend_ratio).toFixed(2)}%`)
              .width('100%').height(40).fontSize(11).fontColor(TEXT).backgroundColor(CARD_ALT)
              .borderRadius(6).margin({ top: 5 }).onClick(() => { this.selectProduct(row); })
          }, (row: ManagerProduct) => `${row.id}`)
        }
      }
      .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
      .shadow({ radius: 2, color: '#14000000', offsetY: 1 })
    }
  }

  @Builder
  private moreView() {
    Column() {
      Row() {
        Column() {
          Text('我的分红').fontSize(16).fontWeight(FontWeight.Bold).fontColor('#FFFFFF')
          Row() {
            this.dividendCell('总资产', this.fund !== null ? `¥${money(this.fund.dividends.total_asset)}` : '¥0.00')
            this.dividendCell('盈亏', this.fund !== null ? signedMoney(this.fund.dividends.profit) : '¥0.00')
            Column() {
              Text('明细').fontSize(11).fontColor('#CCFFFFFF')
              Text(this.fund !== null ? `净值 ¥${money(this.fund.dividends.net_value_total)}` : '净值 ¥0.00')
                .fontSize(11).fontColor('#FFFFFF').margin({ top: 4 })
              Text(this.fund !== null ? `投资人 ¥${money(this.fund.dividends.investor_total)}` : '投资人 ¥0.00')
                .fontSize(11).fontColor('#FFFFFF').margin({ top: 2 })
            }
            .layoutWeight(1)
            .padding(8).backgroundColor('#26FFFFFF').borderRadius(4)
          }
          .width('100%').margin({ top: 10 })
        }
        .width('100%')
      }
      .width('100%').padding(12).backgroundColor('#2C3E50').borderRadius(10)
    }
    .width('100%').margin({ top: 8 })

    Row() {
      this.moreShortcut('基金产品', 'products')
      Column().width(1).height(48).backgroundColor(DIVIDER)
      this.moreShortcut('我的投资人', 'investors')
      Column().width(1).height(48).backgroundColor(DIVIDER)
      this.moreShortcut('浏览器', 'browser')
    }
    .width('100%').padding({ top: 10, bottom: 10 }).backgroundColor(CARD)
    .borderRadius(10).margin({ top: 8 })

    Row() {
      this.moreTabItem('投资记录', 'invest')
      this.moreTabItem('炒股笔记', 'notes')
      this.moreTabItem('做T记录', 'ttrading')
      this.moreTabItem('资金记录', 'transfers')
    }
    .width('100%').backgroundColor(CARD).border({ width: { bottom: 1 }, color: DIVIDER })

    Column() {
      if (this.moreTab === 'invest') {
        if (this.invest === null || this.invest.invest_records.length === 0) {
          Text('暂无投资记录').fontSize(12).fontColor(MUTED).padding(16)
        }
        ForEach(this.invest !== null ? this.invest.invest_records : [], (row: InvestRecord) => {
          Column() {
            Row() {
              Text(row.manager_name.length > 0 ? row.manager_name : `ID:${row.manager_id}`)
                .fontSize(14).fontWeight(FontWeight.Bold).fontColor(ACCENT)
              Blank()
              Text(`¥${money(row.total_asset)}`).fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT)
            }
            .width('100%')
            Row() {
              Text(`${row.product_id} · 本金 ¥${money(row.principal)}`).fontSize(11).fontColor(MUTED)
              Blank()
              Text(`${money(row.shares)} 份`).fontSize(11).fontColor(MUTED)
            }
            .width('100%').margin({ top: 5 })
            Row() {
              Text(`盈亏 ${signedMoney(row.profit)}`).fontSize(12).fontColor(toneColor(row.profit))
              Blank()
              Text('查看 ›').fontSize(11).fontColor(ACCENT)
            }
            .width('100%').margin({ top: 5 })
          }
          .width('100%').padding(12).border({ width: { bottom: 1 }, color: DIVIDER })
          .onClick(() => { this.openInvestDetail(row); })
        }, (row: InvestRecord) => `${row.manager_id}-${row.product_id}`)
      } else if (this.moreTab === 'notes') {
        Row() {
          Text('炒股笔记').fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT)
          Blank()
          Text('查看全部 ›').fontSize(11).fontColor(ACCENT).onClick(() => { this.selectView('notes'); })
        }
        .width('100%').padding(12)
        if (this.notes.length === 0) {
          Text('暂无笔记').fontSize(12).fontColor(MUTED).padding(16)
        }
        ForEach(this.notes.slice(0, 5), (row: NoteRow) => {
          Column() {
            Text(row.title.length > 0 ? row.title : row.stock_name).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT)
            this.linkText(row.content, 11, MUTED, 4, 2)
          }
          .alignItems(HorizontalAlign.Start).width('100%').padding(12)
          .border({ width: { bottom: 1 }, color: DIVIDER })
        }, (row: NoteRow) => `${row.id}`)
      } else if (this.moreTab === 'ttrading') {
        Row() {
          Text('做T记录').fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT)
          Blank()
          Text('查看全部 ›').fontSize(11).fontColor(ACCENT).onClick(() => { this.selectView('ttrading'); })
        }
        .width('100%').padding(12)
        if (this.tNotes.length === 0) {
          Text('暂无做T记录').fontSize(12).fontColor(MUTED).padding(16)
        }
        ForEach(this.tNotes.slice(0, 5), (row: NoteRow) => {
          Column() {
            Row() {
              Text(row.stock_code.length > 0 ? row.stock_code : '—').fontSize(10).fontColor(ACCENT)
              Text(row.stock_name.length > 0 ? row.stock_name : row.title).fontSize(13).fontWeight(FontWeight.Bold)
                .fontColor(TEXT).margin({ left: 6 }).maxLines(1)
              Blank()
              Text(row.created_at.length >= 10 ? row.created_at.slice(0, 10) : row.created_at)
                .fontSize(10).fontColor(MUTED)
            }
            .width('100%')
            Text(row.title.length > 0 ? row.title : '未命名记录').fontSize(12).fontColor(TEXT)
              .width('100%').margin({ top: 5 }).maxLines(1)
            if (row.content.length > 0) {
              this.linkText(row.content, 11, MUTED, 3, 2)
            }
          }
          .alignItems(HorizontalAlign.Start).width('100%').padding(12)
          .border({ width: { bottom: 1 }, color: DIVIDER })
        }, (row: NoteRow) => `${row.id}`)
      } else {
        if (this.fund === null || this.fund.transfers.length === 0) {
          Text('暂无资金记录').fontSize(12).fontColor(MUTED).padding(16)
        }
        ForEach(this.fund !== null ? this.fund.transfers : [], (row: FundTransfer) => {
          Column() {
            Row() {
              Text(row.transfer_date).fontSize(12).fontColor(MUTED)
              Text(row.transfer_type === 'in' ? '买入' : '赎回').fontSize(11)
                .fontColor(row.transfer_type === 'in' ? UP : DOWN).margin({ left: 6 })
              Blank()
              Text(`¥${money(row.amount)}`).fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT)
            }
            .width('100%')
            Row() {
              Text(`${row.product_id.length > 0 ? row.product_id : '-'} · 剩余 ${money(row.remaining_shares)} 份`)
                .fontSize(11).fontColor(MUTED)
              Blank()
              Text(row.delete_requested === 1 ? '删除待确认' : row.confirmed === 1 ? '已确认' : '待确认')
                .fontSize(11).fontColor(row.delete_requested === 1 ? '#FF9800' : row.confirmed === 1 ? DOWN : MUTED)
            }
            .width('100%').margin({ top: 5 })
          }
          .width('100%').padding(12).border({ width: { bottom: 1 }, color: DIVIDER })
        }, (row: FundTransfer) => `${row.id}`)
      }
    }
    .width('100%').backgroundColor(CARD).margin({ bottom: 8 })
  }

  @Builder
  private dividendCell(label: string, value: string) {
    Column() {
      Text(label).fontSize(11).fontColor('#CCFFFFFF')
      Text(value).fontSize(15).fontWeight(FontWeight.Bold).fontColor('#FFFFFF').margin({ top: 3 })
    }
    .layoutWeight(1).padding(8).backgroundColor('#26FFFFFF').borderRadius(4).margin({ right: 6 })
  }

  @Builder
  private moreShortcut(label: string, action: string) {
    Column() {
      Text('◆').fontSize(22).fontColor(ACCENT)
      Text(label).fontSize(12).fontColor(TEXT).margin({ top: 4 })
    }
    .layoutWeight(1).padding(10).alignItems(HorizontalAlign.Center)
    .onClick(() => {
      this.onShortcut(action);
    })
  }

  private onShortcut(action: string): void {
    if (action === 'products') {
      this.selectView('products');
    } else if (action === 'investors') {
      this.selectView('investors');
    } else if (action === 'about') {
      this.selectView('about');
    } else if (action === 'browser') {
      this.openBrowser('https://mm.zmvip.cn/');
    }
  }

  @Builder
  private moreTabItem(label: string, id: string) {
    Text(label)
      .fontSize(13)
      .fontColor(this.moreTab === id ? ACCENT : MUTED)
      .fontWeight(this.moreTab === id ? FontWeight.Bold : FontWeight.Normal)
      .layoutWeight(1)
      .textAlign(TextAlign.Center)
      .padding({ top: 12, bottom: 12 })
      .border({ width: { bottom: this.moreTab === id ? 2 : 0 }, color: ACCENT })
      .onClick(() => { this.moreTab = id; })
  }

  @Builder
  private profileView() {
    Column() {
      Row() {
        Text(this.username.length > 0 ? this.username.slice(0, 1).toUpperCase() : '8')
          .width(60).height(60).fontSize(26).fontWeight(FontWeight.Bold)
          .fontColor('#FFFFFF').textAlign(TextAlign.Center)
          .backgroundColor(ACCENT).borderRadius(30)
        Column() {
          Text(this.nickname.length > 0 ? this.nickname : this.username)
            .fontSize(18).fontWeight(FontWeight.Bold).fontColor(TEXT)
          Text(`ID: ${this.userUid}  ·  ${this.userGroupLabel()}`).fontSize(12).fontColor(MUTED).margin({ top: 5 })
          if (this.realName.length > 0) {
            Text(`真实姓名：${this.realName}`).fontSize(11).fontColor(MUTED).margin({ top: 3 })
          }
        }
        .alignItems(HorizontalAlign.Start).margin({ left: 14 })
        Blank()
        Text('›').fontSize(24).fontColor('#BDBDBD')
      }
      .width('100%').padding(16).backgroundColor(CARD).borderRadius(10)
      .shadow({ radius: 2, color: '#14000000', offsetY: 1 })
      .onClick(() => { this.selectView('settings'); })
    }
    .width('100%')

    Column() {
      this.profileRow('个人设置', 'settings')
      this.profileRow('帮助与反馈', 'feedback')
      this.profileRow('通知中心', 'notifications')
      this.profileRow('检查更新', 'check-update')
      this.profileRow('清理缓存', 'clear-cache')
      this.profileRow('内置浏览器', 'browser')
      if (this.isAdmin()) {
        this.profileRow('管理后台', 'admin')
      }
      this.profileRow('关于 888', 'about')
    }
    .width('100%').backgroundColor(CARD).borderRadius(10).margin({ top: 10 })

    if (this.statusMsg.length > 0) {
      Text(this.statusMsg).fontSize(11).fontColor(MUTED).width('100%').margin({ top: 10 })
    }
    if (this.cacheNote.length > 0) {
      Text(this.cacheNote).fontSize(11).fontColor(MUTED).width('100%').margin({ top: 6 })
    }

    Button('退出登录')
      .width('100%').height(46).fontSize(14).fontColor(DANGER).backgroundColor(CARD)
      .borderRadius(10).margin({ top: 16 })
      .onClick(() => { this.logout(); })
  }

  @Builder
  private profileRow(label: string, action: string) {
    Row() {
      Text(label).fontSize(15).fontColor(TEXT)
      Blank()
      Text('›').fontSize(20).fontColor('#BDBDBD')
    }
    .width('100%').height(52).padding({ left: 16, right: 16 })
    .border({ width: { bottom: 1 }, color: DIVIDER })
    .onClick(() => {
      this.onProfileRow(action);
    })
  }

  private onProfileRow(action: string): void {
    if (action === 'settings') {
      this.selectView('settings');
    } else if (action === 'feedback') {
      this.selectView('feedback');
    } else if (action === 'notifications') {
      this.selectView('notifications');
    } else if (action === 'check-update') {
      this.checkUpdate();
    } else if (action === 'clear-cache') {
      this.clearCache();
    } else if (action === 'admin') {
      this.selectView('admin');
    } else if (action === 'about') {
      this.selectView('about');
    } else if (action === 'browser') {
      this.openBrowser('https://mm.zmvip.cn/');
    }
  }

  @Builder
  private investorsView() {
    Column() {
      this.cardTitle('我的投资人')
      if (this.fund === null || this.fund.investors.length === 0) {
        Text('暂无投资人').fontSize(12).fontColor(MUTED).padding(12)
      }
      ForEach(this.fund !== null ? this.fund.investors : [], (row: FundInvestor) => {
        Column() {
          Row() {
            Text(row.real_name.length > 0 ? row.real_name : `ID:${row.investor_id}`)
              .fontSize(15).fontWeight(FontWeight.Bold).fontColor(TEXT)
            Text(`ID:${row.investor_id}`).fontSize(11).fontColor(MUTED).margin({ left: 6 })
            Blank()
            Text(row.status === 'active' ? '进行中' : '已停止').fontSize(11)
              .fontColor(row.status === 'active' ? DOWN : MUTED)
          }
          .width('100%')
          Row() {
            this.labeledValue('份额', money(row.total_shares), TEXT)
            this.labeledValue('状态', row.status === 'active' ? '进行中' : '已停止', TEXT)
            this.labeledValue('开始日期', row.start_date, TEXT)
          }
          .width('100%').margin({ top: 6 })
          Row() {
            Text(row.notes.length > 0 ? `备注：${row.notes}` : '').fontSize(11).fontColor(MUTED)
            Blank()
            if (row.status === 'active') {
              Text('修改').fontSize(12).fontColor(ACCENT).margin({ right: 12 }).onClick(() => { this.openEditInvestor(row); })
              Text('移除').fontSize(12).fontColor(DANGER).onClick(() => {
                this.openAction('remove-investor', row.id, 'remove', '移除投资人', '仅当份额低于 0.001 时允许移除。');
              })
            }
          }
          .width('100%').margin({ top: 8 })
        }
        .width('100%').padding(12).border({ width: { bottom: 1 }, color: DIVIDER })
      }, (row: FundInvestor) => `${row.id}`)
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10).margin({ top: 8 })
  }

  @Builder
  private fundProductsView() {
    Column() {
      this.cardTitle('基金产品')
      if (this.fund === null || this.fund.products.length === 0) {
        Text('暂无产品').fontSize(12).fontColor(MUTED).padding(12)
      }
      ForEach(this.fund !== null ? this.fund.products : [], (row: FundProduct) => {
        Column() {
          Row() {
            Text(row.display_name).fontSize(15).fontWeight(FontWeight.Bold).fontColor(TEXT)
            Blank()
            Text(row.user_status ? '已启用' : '已禁用').fontSize(11)
              .fontColor(row.user_status ? DOWN : MUTED)
          }
          .width('100%')
          Row() {
            Text(`${row.product_type}类 · ${row.dividend_method} ${Number(row.dividend_ratio).toFixed(2)}%`)
              .fontSize(12).fontColor(MUTED)
            Blank()
            if (row.can_disable === 1) {
              Text(row.user_status ? '禁用' : '启用').fontSize(12).fontColor(ACCENT)
                .onClick(() => { this.toggleFundProduct(row); })
            }
          }
          .width('100%').margin({ top: 6 })
          if (row.remark.length > 0) {
            Text(row.remark).fontSize(11).fontColor(MUTED).margin({ top: 4 })
          }
        }
        .width('100%').padding(12).border({ width: { bottom: 1 }, color: DIVIDER })
      }, (row: FundProduct) => `${row.id}`)
    }
    .width('100%').padding(16).backgroundColor(CARD).borderRadius(10).margin({ top: 8 })
  }

  @Builder
  private aboutView() {
    Column() {
      Text('888').fontSize(40).fontWeight(FontWeight.Bold).fontColor(ACCENT)
      Text('炒股记录').fontSize(20).fontWeight(FontWeight.Bold).fontColor(TEXT).margin({ top: 6 })
      Text('资产、净值、基金与投资记录').fontSize(13).fontColor(MUTED).margin({ top: 6 })
      Text('当前版本 3.0.7').fontSize(12).fontColor(MUTED).margin({ top: 20 })
      Text('本地数据由 DuckDB 缓存层保存，业务数据来自 888 Go API / PostgreSQL。')
        .fontSize(12).fontColor(MUTED).lineHeight(20).margin({ top: 20 })
      Button('检查更新').width('100%').height(44).fontSize(14).fontColor('#FFFFFF')
        .backgroundColor(ACCENT).borderRadius(22).margin({ top: 24 }).onClick(() => { this.checkUpdate(); })
      if (this.statusMsg.length > 0) {
        Text(this.statusMsg).fontSize(11).fontColor(MUTED).margin({ top: 10 })
      }
    }
    .width('100%').padding(24).backgroundColor(CARD).borderRadius(10)
    .alignItems(HorizontalAlign.Center).margin({ top: 8 })
  }

  @Builder
  private assetsView() {
    Column() {
      this.panelHead('ASSETS', '每日资产')
      Text(`全部记录（共 ${this.assets.length} 条）`).fontSize(10).fontColor(MUTED)
      if (this.assets.length === 0) {
        Text('暂无资产记录').fontSize(12).fontColor(MUTED).margin({ top: 12 })
      } else {
        ForEach(this.assets, (row: AssetRow) => {
          Column() {
            Row() {
              Text(row.asset_date).fontSize(12).fontColor(MUTED)
              Blank()
              Text(`¥${money(row.total_asset)}`).fontSize(15).fontWeight(FontWeight.Bold).fontColor(TEXT)
            }
            .width('100%')
            this.kv('现金 / 股票市值', `¥${money(row.cash)} / ¥${money(row.stock_value)}`, TEXT)
            this.kv('日盈亏', `${signedMoney(row.daily_profit)}（${signedPct(row.daily_rate)}）`, toneColor(row.daily_profit))
            this.kv('周 / 月盈亏', `${signedMoney(row.weekly_profit)} / ${signedMoney(row.monthly_profit)}`, toneColor(row.weekly_profit))
            this.kv('净值', Number(row.net_value).toFixed(6), CYAN)
          }
          .width('100%')
          .padding(12)
          .backgroundColor(CARD)
          .borderRadius(12)
          .margin({ bottom: 10 })
        }, (row: AssetRow) => `${row.id}`)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD_ALT)
    .borderRadius(14)
  }

  @Builder
  private netView() {
    Column() {
      this.panelHead('NET VALUE', '净值明细')
      Text(`近 6 个月（${monthsAgo(6)} 至 ${todayStr()}）`).fontSize(10).fontColor(MUTED)
      if (this.netValues.length === 0) {
        Text('暂无净值记录').fontSize(12).fontColor(MUTED).margin({ top: 12 })
      } else {
        ForEach(this.netValues.slice().reverse(), (row: NetValueRow) => {
          Column() {
            Row() {
              Text(row.value_date).fontSize(12).fontColor(MUTED)
              Blank()
              Text(Number(row.net_value).toFixed(6)).fontSize(15).fontWeight(FontWeight.Bold).fontColor(CYAN)
            }
            .width('100%')
            this.kv('总资产 / 总份额', `¥${money(row.total_asset)} / ${money(row.total_shares)}`, TEXT)
            this.kv('转入 / 转出', `¥${money(row.transfer_in)} / ¥${money(row.transfer_out)}`, TEXT)
            this.kv('日变化', signedPct(row.daily_change), toneColor(row.daily_change))
          }
          .width('100%')
          .padding(12)
          .backgroundColor(CARD)
          .borderRadius(12)
          .margin({ bottom: 10 })
        }, (row: NetValueRow) => `${row.id}`)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD_ALT)
    .borderRadius(14)
  }

  @Builder
  private stocksView() {
    Row() {
      this.stat('上证指数', this.indexRows.length > 0 ? money(this.indexRows[0].shanghai_index) : '—',
        TEXT, this.indexRows.length > 0 ? signedPct(this.indexRows[0].shanghai_change) : '—')
      Column() {}.width(10)
      this.stat('深证成指', this.indexRows.length > 0 ? money(this.indexRows[0].shenzhen_index) : '—',
        TEXT, this.indexRows.length > 0 ? signedPct(this.indexRows[0].shenzhen_change) : '—')
    }
    .width('100%')
    .margin({ bottom: 10 })

    Row() {
      this.stat('创业板指', this.indexRows.length > 0 ? money(this.indexRows[0].chinext_index) : '—',
        TEXT, this.indexRows.length > 0 ? signedPct(this.indexRows[0].chinext_change) : '—')
      Column() {}.width(10)
      this.stat('持仓数', `${this.myStocks.length}`, ACCENT, '我的持仓')
    }
    .width('100%')
    .margin({ bottom: 12 })

    Column() {
      this.panelHead('MY POSITIONS', '我的持仓')
      if (this.myStocks.length === 0) {
        Text('暂无持仓').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.myStocks, (row: MyStockRow) => {
          Column() {
            Row() {
              Text(row.stock_name.length > 0 ? row.stock_name : row.stock_code).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT)
              Text(row.stock_code).fontSize(10).fontColor(MUTED).margin({ left: 8 })
              Blank()
              Text(signedPct(row.change_percent)).fontSize(13).fontColor(toneColor(row.change_percent))
            }
            .width('100%')
            this.kv('持仓 / 成本', `${money(row.total_shares)} / ¥${money(row.avg_cost)}`, TEXT)
            this.kv('成本金额 / 现价', `¥${money(row.total_cost)} / ${money(row.current_price)}`, TEXT)
          }
          .width('100%')
          .padding(12)
          .backgroundColor(CARD_ALT)
          .borderRadius(10)
          .margin({ bottom: 8 })
        }, (row: MyStockRow) => `${row.id}`)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
    .margin({ bottom: 12 })

    Column() {
      this.panelHead('MARKET', '行情列表')
      if (this.stocks.length === 0) {
        Text('暂无行情').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.stocks, (row: StockRow) => {
          Column() {
            Row() {
              Text(row.stock_name).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT)
              Text(row.stock_code).fontSize(10).fontColor(MUTED).margin({ left: 8 })
              Blank()
              Text(money(row.current_price)).fontSize(13).fontColor(TEXT)
              Text(signedPct(row.change_percent)).fontSize(11).fontColor(toneColor(row.change_percent)).margin({ left: 8 })
            }
            .width('100%')
            this.kv('昨收 / 成交额', `${money(row.prev_close)} / ¥${money(row.amount)}`, MUTED)
            this.kv('更新时间', dateTime(row.last_update), MUTED)
          }
          .width('100%')
          .padding(12)
          .backgroundColor(CARD_ALT)
          .borderRadius(10)
          .margin({ bottom: 8 })
        }, (row: StockRow) => `${row.id}`)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
  }

  @Builder
  private legacyTransfersView() {
    Column() {
      this.panelHead('NEW TRANSFER', '发起转让')
      TextInput({ placeholder: '对方 UID，例如 1001', text: this.toUid })
        .type(InputType.Number)
        .onChange((value: string) => {
          this.toUid = value;
        })
        .height(42).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 10 })
      TextInput({ placeholder: '金额 0.00', text: this.amount })
        .type(InputType.NUMBER_DECIMAL)
        .onChange((value: string) => {
          this.amount = value;
        })
        .height(42).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 10 })
      TextInput({ placeholder: '交易密码（6 位数字）', text: this.tradePwd })
        .type(InputType.Password)
        .onChange((value: string) => {
          this.tradePwd = value;
        })
        .height(42).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 10 })
      TextInput({ placeholder: '备注（可选）', text: this.transferNotes })
        .onChange((value: string) => {
          this.transferNotes = value;
        })
        .height(42).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 12 })
      Button('提交转让')
        .width('100%').height(44).fontSize(14).fontColor('#FFFFFF')
        .backgroundColor(ACCENT).borderRadius(10)
        .onClick(() => {
          this.submitTransfer();
        })
      if (this.transferMsg.length > 0) {
        Text(this.transferMsg).fontSize(11).fontColor(CYAN).margin({ top: 10 })
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
    .margin({ bottom: 12 })

    Column() {
      this.panelHead('RECORDS', `转让记录（共 ${this.transferTotal} 条）`)
      if (this.transfers.length === 0) {
        Text('暂无转让记录').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.transfers, (row: TransferRow) => {
          Column() {
            Row() {
              Text(row.from_uid === this.userUid ? '转出' : '转入').fontSize(11).fontColor(CYAN)
              Text(`→ ${row.from_uid === this.userUid ? row.to_uid : row.from_uid}`).fontSize(12).fontColor(MUTED).margin({ left: 6 })
              Blank()
              Text(`¥${money(row.amount)}`).fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT)
            }
            .width('100%')
            this.kv('时间', dateTime(row.created_at), MUTED)
            this.kv('状态', row.confirmed === 1 ? '已确认' : '待确认', row.confirmed === 1 ? DOWN : '#EF6C00')
            if (row.notes.length > 0) {
              this.kv('备注', row.notes, MUTED)
            }
            if (this.canConfirm(row)) {
              Button('确认')
                .height(30).fontSize(11).fontColor('#FFFFFF').backgroundColor(ACCENT)
                .borderRadius(8).margin({ top: 8 })
                .onClick(() => {
                  this.confirmTransfer(row);
                })
            }
          }
          .width('100%')
          .padding(12)
          .backgroundColor(CARD_ALT)
          .borderRadius(10)
          .margin({ bottom: 8 })
        }, (row: TransferRow) => `${row.id}`)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
  }

  @Builder
  private legacyProductsView() {
    Column() {
      this.panelHead('PRODUCTS', '个人投资')
      if (this.products.length === 0) {
        Text('暂无产品').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.products, (row: ProductRow) => {
          Column() {
            Row() {
              Text(row.product_type.length > 0 ? row.product_type : '产品').fontSize(10).fontColor(CYAN)
              Blank()
              Text(row.owned === 1 ? '已持有' : '未持有').fontSize(10).fontColor(row.owned === 1 ? DOWN : MUTED)
            }
            .width('100%')
            Text(row.name).fontSize(16).fontWeight(FontWeight.Bold).fontColor(TEXT).margin({ top: 6 })
            Text(row.remark.length > 0 ? row.remark : '暂无说明').fontSize(11).fontColor(MUTED).margin({ top: 6 })
            this.kv('分红方式', row.dividend_method.length > 0 ? row.dividend_method : '—', TEXT)
            this.kv('分红比例', `${Number(row.dividend_ratio).toFixed(2)}%`, TEXT)
            this.kv('状态', row.status === 1 ? '启用' : '停用', row.status === 1 ? DOWN : MUTED)
          }
          .width('100%')
          .padding(14)
          .backgroundColor(CARD)
          .borderRadius(12)
          .margin({ bottom: 10 })
        }, (row: ProductRow) => `${row.id}`)
      }
    }
    .width('100%')
  }

  @Builder
  private actionDialog() {
    Column() {
      Row() {
        Text(this.actionTitle).fontSize(15).fontWeight(FontWeight.Bold).fontColor(TEXT)
        Blank()
        Button('关闭').height(28).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(8).onClick(() => {
            this.actionOpen = false;
          })
      }
      .width('100%')
      Text(this.actionHint).fontSize(11).fontColor(MUTED).lineHeight(18).margin({ top: 8 })
      TextInput({ placeholder: '交易密码（6 位数字）', text: this.actionPassword })
        .type(InputType.Password)
        .onChange((value: string) => {
          this.actionPassword = value;
        })
        .height(42).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ top: 10 })
      if (this.actionMsg.length > 0) {
        Text(this.actionMsg).fontSize(11).fontColor(DANGER).margin({ top: 8 })
      }
      Button('确认操作')
        .width('100%').height(42).fontSize(13).fontColor('#FFFFFF')
        .backgroundColor(ACCENT).borderRadius(10).margin({ top: 10 })
        .onClick(() => {
          this.runAction();
        })
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
    .border({ width: 1, color: ACCENT })
    .margin({ bottom: 12 })
  }

  @Builder
  private editInvestorDialog() {
    Column() {
      Row() {
        Text('修改投资人信息').fontSize(15).fontWeight(FontWeight.Bold).fontColor(TEXT)
        Blank()
        Button('关闭').height(28).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(8).onClick(() => {
            this.editOpen = false;
          })
      }
      .width('100%')
      Text('提交后需投资人确认，双方输入交易密码后生效。')
        .fontSize(11).fontColor(MUTED).margin({ top: 6, bottom: 10 })
      TextInput({ placeholder: '开始日期 YYYY-MM-DD', text: this.editStart })
        .onChange((value: string) => {
          this.editStart = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 8 })
      TextInput({ placeholder: '备注（可选）', text: this.editNotes })
        .onChange((value: string) => {
          this.editNotes = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 8 })
      TextInput({ placeholder: '交易密码', text: this.editPwd })
        .type(InputType.Password)
        .onChange((value: string) => {
          this.editPwd = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 10 })
      Button('提交修改请求')
        .width('100%').height(42).fontSize(13).fontColor('#FFFFFF')
        .backgroundColor(ACCENT).borderRadius(10)
        .onClick(() => {
          this.submitEditInvestor();
        })
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
    .border({ width: 1, color: ACCENT })
    .margin({ bottom: 12 })
  }

  @Builder
  private detailCard() {
    if (this.detailBusy) {
      Text('加载详情中…').fontSize(11).fontColor(MUTED).margin({ bottom: 8 })
    }
    if (this.detail !== null) {
      Column() {
        Row() {
          Text(this.detailTitle).fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT).layoutWeight(1)
          Button('关闭').height(28).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
            .borderRadius(8).onClick(() => {
              this.detail = null;
              if (this.view === 'detail') this.view = 'main';
            })
        }
        .width('100%')
        this.kv('开始日期 / 当前净值',
          `${this.detail.start_date} / ${Number(this.detail.net_value).toFixed(5)}`, CYAN)
        if (this.detail.assets.length > 0) {
          this.kv('总资产 / 本金',
            `¥${money(this.detail.assets[0].total_asset)} / ¥${money(this.detail.assets[0].principal)}`, TEXT)
          this.kv('份额 / 日收益',
            `${money(this.detail.assets[0].shares)} / ${signedPct(this.detail.assets[0].daily_rate)}`,
            toneColor(this.detail.assets[0].daily_rate))
        }
        Text('资产记录').fontSize(12).fontWeight(FontWeight.Bold).fontColor(CYAN).margin({ top: 10, bottom: 4 })
        ForEach(this.detail.assets.slice(0, 30), (row: FundAssetRecord) => {
          this.kv(`${row.date} · 净值 ${Number(row.net_value).toFixed(5)}`,
            `¥${money(row.total_asset)} · ${signedMoney(row.daily_profit)}`, toneColor(row.daily_profit))
        }, (row: FundAssetRecord) => row.date)
        Text('资金记录').fontSize(12).fontWeight(FontWeight.Bold).fontColor(CYAN).margin({ top: 10, bottom: 4 })
        ForEach(this.detail.transfers.slice(0, 30), (row: FundTransfer) => {
          this.kv(`${row.transfer_date} · ${row.transfer_type === 'in' ? '买入' : '赎回'}`,
            `¥${money(row.amount)} · ${money(row.shares)} 份`, row.transfer_type === 'in' ? UP : DOWN)
        }, (row: FundTransfer) => `${row.id}`)
      }
      .width('100%')
      .padding(14)
      .backgroundColor(CARD)
      .borderRadius(14)
      .border({ width: 1, color: ACCENT })
      .margin({ bottom: 12 })
    }
  }

  @Builder
  private ttradingView() {
    Column() {
      Row() {
        Column() {
          Text('做T记录').fontSize(18).fontWeight(FontWeight.Bold).fontColor(TEXT)
          Text('每日高抛低吸、复盘与标签').fontSize(11).fontColor(MUTED).margin({ top: 4 })
        }
        .alignItems(HorizontalAlign.Start)
        Blank()
        Text(this.tBusy ? '加载中…' : `${this.tTotal} 条`).fontSize(11).fontColor(MUTED)
      }
      .width('100%')

      Row() {
        TextInput({ placeholder: '搜索标题/内容/股票', text: this.tKeyword })
          .onChange((value: string) => { this.tKeyword = value; })
          .height(38).layoutWeight(1).fontSize(12).backgroundColor(CARD_ALT).borderRadius(8)
        Button('查询').height(38).fontSize(12).fontColor('#FFFFFF').backgroundColor(ACCENT)
          .borderRadius(8).margin({ left: 8 }).onClick(() => { this.loadTTrading(); })
      }
      .width('100%').margin({ top: 12 })

      Row() {
        TextInput({ placeholder: '标签', text: this.tTag })
          .onChange((value: string) => { this.tTag = value; })
          .height(34).layoutWeight(1).fontSize(11).backgroundColor(CARD_ALT).borderRadius(8)
        TextInput({ placeholder: '股票代码', text: this.tStock })
          .onChange((value: string) => { this.tStock = value; })
          .height(34).layoutWeight(1).fontSize(11).backgroundColor(CARD_ALT).borderRadius(8).margin({ left: 6 })
        Button('重置').height(34).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(8).margin({ left: 6 }).onClick(() => {
            this.tKeyword = '';
            this.tTag = '';
            this.tStock = '';
            this.tDrafts = false;
            this.loadTTrading();
          })
      }
      .width('100%').margin({ top: 8 })

      Row() {
        this.segment('已发布', !this.tDrafts, 'td-published')
        this.segment('草稿箱', this.tDrafts, 'td-drafts')
      }
      .width('100%').margin({ top: 10 })

      if (this.tMsg.length > 0) {
        Text(this.tMsg).fontSize(11).fontColor(DANGER).margin({ top: 10 })
      }

      if (this.tTags.length > 0) {
        Text(`常用标签：${this.tTags.join(' · ')}`).fontSize(10).fontColor(MUTED)
          .width('100%').margin({ top: 10 })
      }

      if (this.tNotes.length === 0) {
        Column() {
          Text('暂无做T记录').fontSize(13).fontColor(MUTED)
        }
        .width('100%').padding(36).alignItems(HorizontalAlign.Center)
      }
      ForEach(this.tNotes, (row: NoteRow) => {
        Column() {
          Row() {
            Text(row.stock_code.length > 0 ? row.stock_code : '—')
              .fontSize(11).fontColor(ACCENT).padding({ left: 8, right: 8, top: 3, bottom: 3 })
              .backgroundColor('#E3F2FD').borderRadius(6)
            Text(row.stock_name.length > 0 ? row.stock_name : '').fontSize(13).fontWeight(FontWeight.Bold)
              .fontColor(TEXT).margin({ left: 8 })
            Blank()
            Text(row.created_at.length >= 10 ? row.created_at.slice(0, 10) : row.created_at)
              .fontSize(11).fontColor(MUTED)
          }
          .width('100%')
          Text(row.title.length > 0 ? row.title : '未命名记录').fontSize(14).fontWeight(FontWeight.Bold)
            .fontColor(TEXT).width('100%').margin({ top: 8 })
          if (row.content.length > 0) {
            this.linkText(row.content, 12, MUTED, 0, 4)
          }
          if (row.tags.length > 0) {
            Text(row.tags.split(',').map((tag: string) => `#${tag.trim()}`).join(' '))
              .fontSize(11).fontColor(ACCENT).width('100%').margin({ top: 7 })
          }
          Text(row.status === 0 ? '草稿' : '已发布').fontSize(10)
            .fontColor(row.status === 0 ? '#EF6C00' : DOWN).margin({ top: 7 })
        }
        .alignItems(HorizontalAlign.Start).width('100%').padding(14)
        .backgroundColor(CARD).borderRadius(10).margin({ top: 10 })
        .border({ width: 1, color: DIVIDER })
      }, (row: NoteRow) => `${row.id}`)
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(10)
    .border({ width: 1, color: DIVIDER })
  }

  @Builder
  private fundView() {
    if (this.fundMsg.length > 0) {
      Text(this.fundMsg).width('100%').fontSize(11).fontColor(CYAN)
        .padding(10).backgroundColor(CARD).borderRadius(10).margin({ bottom: 10 })
    }
    if (this.actionOpen) {
      this.actionDialog()
    }
    if (this.editOpen) {
      this.editInvestorDialog()
    }
    Row() {
      this.stat('累计转入', this.fund !== null ? `¥${money(this.fund.stats.total_in)}` : '—', UP, '全部买入')
      Column() {}.width(8)
      this.stat('累计赎回', this.fund !== null ? `¥${money(this.fund.stats.total_out)}` : '—', DOWN, '全部赎回')
    }
    .width('100%').margin({ bottom: 8 })
    Row() {
      this.stat('当前份额', this.fund !== null ? money(this.fund.stats.total_shares) : '—', ACCENT, '份')
      Column() {}.width(8)
      this.stat('待处理', this.fund !== null ? `${this.fund.pending_transfers.length}` : '—', '#EF6C00', '条记录')
    }
    .width('100%').margin({ bottom: 12 })

    Column() {
      this.panelHead('MY DIVIDEND', '我的分红')
      Row() {
        this.stat('总资产', this.fund !== null ? `¥${money(this.fund.dividends.total_asset)}` : '—', ACCENT, '分红资产')
        Column() {}.width(8)
        this.stat('盈亏', this.fund !== null ? signedMoney(this.fund.dividends.profit) : '—',
          toneColor(this.fund !== null ? this.fund.dividends.profit : 0), '累计收益')
      }
      .width('100%')
      this.kv('净值总资产', this.fund !== null ? `¥${money(this.fund.dividends.net_value_total)}` : '—', TEXT)
      this.kv('投资人总资产', this.fund !== null ? `¥${money(this.fund.dividends.investor_total)}` : '—', TEXT)
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })

    if (this.fund !== null && this.fund.pending_transfers.length > 0) {
      Column() {
        this.panelHead('PENDING', `待处理记录（${this.fund.pending_transfers.length}）`)
        ForEach(this.fund.pending_transfers, (row: FundTransfer) => {
          Column() {
            Row() {
              Text(row.transfer_type === 'in' ? '买入' : '赎回')
                .fontSize(10).fontColor('#FFFFFF')
                .backgroundColor(row.transfer_type === 'in' ? UP : DOWN)
                .borderRadius(6).padding({ left: 6, right: 6, top: 2, bottom: 2 })
              Text(row.product_id.length > 0 ? row.product_id : '-').fontSize(11).fontColor(CYAN).margin({ left: 6 })
              Blank()
              Text(`¥${money(row.amount)}`).fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT)
            }
            .width('100%')
            this.kv('日期 / 对方', `${row.transfer_date} / ${row.from_uid === this.userUid ? (row.investor_name || row.to_uid.toString()) : (row.from_name || row.from_uid.toString())}`, MUTED)
            if (row.confirmed === 0) {
              if (row.to_uid === this.userUid && row.from_uid !== this.userUid) {
                Text('等待对方确认').fontSize(10).fontColor('#EF6C00')
                Button('撤销申请').height(30).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
                  .borderRadius(8).margin({ top: 6 })
                  .onClick(() => {
                    this.openAction('fund-transfer', row.id, 'cancel', '撤销申请', '确定撤销该笔资金申请吗？');
                  })
              } else {
                Text('对方申请与您交易，请确认').fontSize(10).fontColor('#EF6C00')
                Row() {
                  Button('确认').height(30).fontSize(11).fontColor('#FFFFFF').backgroundColor(ACCENT)
                    .borderRadius(8)
                    .onClick(() => {
                      this.openAction('fund-transfer', row.id, 'confirm', '确认记录', '确定确认该笔资金记录吗？');
                    })
                  Button('拒绝').height(30).fontSize(11).fontColor(DANGER).backgroundColor(CARD_ALT)
                    .borderRadius(8).margin({ left: 8 })
                    .onClick(() => {
                      this.openAction('fund-transfer', row.id, 'reject', '拒绝记录', '确定拒绝该笔资金记录吗？');
                    })
                }
                .margin({ top: 6 })
              }
            } else if (row.delete_requested === 1) {
              if (row.delete_requester_id === this.userUid) {
                Text('已申请删除，等待对方确认').fontSize(10).fontColor('#EF6C00')
                Button('撤销删除申请').height(30).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
                  .borderRadius(8).margin({ top: 6 })
                  .onClick(() => {
                    this.openAction('fund-transfer', row.id, 'delete-cancel', '撤销删除申请', '确定撤销删除申请吗？');
                  })
              } else {
                Text('对方申请删除此记录').fontSize(10).fontColor(DANGER)
                Button('确认删除').height(30).fontSize(11).fontColor(DANGER).backgroundColor(CARD_ALT)
                  .borderRadius(8).margin({ top: 6 })
                  .onClick(() => {
                    this.openAction('fund-transfer', row.id, 'delete-confirm', '确认删除', '删除后不可恢复，确定继续吗？');
                  })
              }
            }
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FundTransfer) => `${row.id}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })
    }

    if (this.fund !== null && this.fund.pending_change_requests.length > 0) {
      Column() {
        this.panelHead('CHANGE REQUESTS', `待确认修改（${this.fund.pending_change_requests.length}）`)
        ForEach(this.fund.pending_change_requests, (req: ChangeRequest) => {
          Column() {
            Text(req.investor_name.length > 0 ? req.investor_name : `ID:${req.investor_id}`)
              .fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
            if (req.old_start_date !== req.new_start_date) {
              this.kv('开始日期', `${req.old_start_date} → ${req.new_start_date}`, CYAN)
            }
            if (req.old_notes !== req.new_notes) {
              this.kv('备注', `${req.old_notes.length > 0 ? req.old_notes : '无'} → ${req.new_notes.length > 0 ? req.new_notes : '无'}`, CYAN)
            }
            Row() {
              Button('确认').height(30).fontSize(11).fontColor('#FFFFFF').backgroundColor(ACCENT)
                .borderRadius(8).onClick(() => {
                  this.openAction('fund-change', req.id, 'confirm', '确认修改', '确定确认该投资人修改请求吗？');
                })
              Button('拒绝').height(30).fontSize(11).fontColor(DANGER).backgroundColor(CARD_ALT)
                .borderRadius(8).margin({ left: 8 }).onClick(() => {
                  this.openAction('fund-change', req.id, 'reject', '拒绝修改', '确定拒绝该投资人修改请求吗？');
                })
              Button('撤销').height(30).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
                .borderRadius(8).margin({ left: 8 }).onClick(() => {
                  this.openAction('fund-change', req.id, 'cancel', '撤销请求', '确定撤销该修改请求吗？');
                })
            }
            .margin({ top: 8 })
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (req: ChangeRequest) => `${req.id}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })
    }

    Column() {
      this.panelHead('INVESTMENTS', '投资记录')
      if (this.fund === null || this.fund.investor_records.length === 0) {
        Text('暂无投资记录').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.fund.investor_records, (row: FundInvestorRecord) => {
          Column() {
            Row() {
              Text(row.investor_name.length > 0 ? row.investor_name : `ID:${row.investor_id}`)
                .fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
              Blank()
              Text(`¥${money(row.total_asset)}`).fontSize(13).fontColor(TEXT)
            }
            .width('100%')
            this.kv('产品 / 本金', `${row.product_id} / ¥${money(row.principal)}`, MUTED)
            this.kv('份额 / 盈亏', `${money(row.shares)} / ${signedMoney(row.profit)}`, toneColor(row.profit))
            Button('查看详情').height(28).fontSize(10).fontColor(CYAN).backgroundColor(CARD_ALT)
              .borderRadius(7).margin({ top: 6 }).onClick(() => {
                this.openFundDetail(row);
              })
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FundInvestorRecord) => `${row.investor_id}-${row.product_id}`)
      }
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })

    if (this.detailKind === 'fund') {
      this.detailCard()
    }

    Column() {
      this.panelHead('FUND RECORDS', `资金记录（共 ${this.fund !== null ? this.fund.total : 0} 条）`)
      Row() {
        TextInput({ placeholder: '日期 YYYY-MM-DD', text: this.fundDate })
          .onChange((value: string) => {
            this.fundDate = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(8)
        TextInput({ placeholder: '产品', text: this.fundProduct })
          .onChange((value: string) => {
            this.fundProduct = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(8).margin({ left: 6 })
      }
      .width('100%').margin({ top: 6 })
      Row() {
        TextInput({ placeholder: '投资人 ID', text: this.fundInvestor })
          .onChange((value: string) => {
            this.fundInvestor = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(8)
        TextInput({ placeholder: '类型 in/out', text: this.fundType })
          .onChange((value: string) => {
            this.fundType = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(8).margin({ left: 6 })
      }
      .width('100%').margin({ top: 6 })
      Row() {
        Button('查询').height(32).fontSize(11).fontColor('#FFFFFF').backgroundColor(ACCENT)
          .borderRadius(8).onClick(() => {
            this.reloadFund(1);
          })
        Button('重置').height(32).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(8).margin({ left: 8 }).onClick(() => {
            this.fundDate = '';
            this.fundProduct = '';
            this.fundInvestor = '';
            this.fundType = '';
            this.reloadFund(1);
          })
      }
      .width('100%').margin({ top: 8, bottom: 8 })
      if (this.fund === null || this.fund.transfers.length === 0) {
        Text('暂无资金记录').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.fund.transfers, (row: FundTransfer) => {
          Column() {
            Row() {
              Text(row.transfer_date).fontSize(10).fontColor(MUTED)
              Text(row.transfer_type === 'in' ? '买入' : '赎回').fontSize(10)
                .fontColor(row.transfer_type === 'in' ? UP : DOWN).margin({ left: 6 })
              Blank()
              Text(`¥${money(row.amount)}`).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT)
            }
            .width('100%')
            this.kv('产品 / 对方', `${row.product_id.length > 0 ? row.product_id : '-'} / ${row.investor_name.length > 0 ? row.investor_name : 'ID:' + row.to_uid}`, MUTED)
            this.kv('份额 / 剩余', `${money(row.shares)} / ${money(row.remaining_shares)}`, TEXT)
            this.kv('单价 / 状态', `${Number(row.price_per_share).toFixed(5)} / ${row.delete_requested === 1 ? '待确认删除' : '已确认'}`, CYAN)
            if (row.notes.length > 0 && row.notes !== '初始资金') {
              this.kv('备注', row.notes, MUTED)
            }
            if (row.notes !== '初始资金') {
              if (row.delete_requested === 1) {
                Text('删除申请处理中').fontSize(10).fontColor('#EF6C00').margin({ top: 4 })
                if (row.delete_requester_id === this.userUid) {
                  Button('撤销删除').height(28).fontSize(10).fontColor(MUTED).backgroundColor(CARD_ALT)
                    .borderRadius(7).margin({ top: 5 }).onClick(() => {
                      this.openAction('fund-transfer', row.id, 'delete-cancel', '撤销删除申请', '确定撤销删除申请吗？');
                    })
                } else {
                  Button('确认删除').height(28).fontSize(10).fontColor(DANGER).backgroundColor(CARD_ALT)
                    .borderRadius(7).margin({ top: 5 }).onClick(() => {
                      this.openAction('fund-transfer', row.id, 'delete-confirm', '确认删除', '删除后不可恢复，确定继续吗？');
                    })
                }
              } else {
                Button(row.to_uid === this.userUid ? '删除' : '申请删除').height(28).fontSize(10)
                  .fontColor(DANGER).backgroundColor(CARD_ALT).borderRadius(7).margin({ top: 5 })
                  .onClick(() => {
                    this.openAction('fund-transfer', row.id, 'delete-request', '申请删除', '删除资金记录需双方确认，确定发起吗？');
                  })
              }
            }
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FundTransfer) => `${row.id}`)
      }
      Row() {
        Button('上一页').height(30).fontSize(10).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(7).enabled(this.fundPage > 1).onClick(() => {
            this.reloadFund(this.fundPage - 1);
          })
        Blank()
        Text(`第 ${this.fundPage} 页`).fontSize(10).fontColor(MUTED)
        Blank()
        Button('下一页').height(30).fontSize(10).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(7).onClick(() => {
            this.reloadFund(this.fundPage + 1);
          })
      }
      .width('100%').margin({ top: 6 })
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })

    Column() {
      this.panelHead('INVESTORS', '我的投资人')
      if (this.fund === null || this.fund.investors.length === 0) {
        Text('暂无投资人').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.fund.investors, (row: FundInvestor) => {
          Column() {
            Row() {
              Text(row.real_name.length > 0 ? row.real_name : `ID:${row.investor_id}`)
                .fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
              Text(`ID:${row.investor_id}`).fontSize(10).fontColor(MUTED).margin({ left: 6 })
              Blank()
              Text(row.status === 'active' ? '活跃' : '已停止').fontSize(10)
                .fontColor(row.status === 'active' ? DOWN : MUTED)
            }
            .width('100%')
            this.kv('份额 / 开始', `${money(row.total_shares)} / ${row.start_date}`, TEXT)
            if (row.notes.length > 0) {
              this.kv('备注', row.notes, MUTED)
            }
            if (row.status === 'active') {
              Row() {
                Button('修改').height(28).fontSize(10).fontColor(CYAN).backgroundColor(CARD_ALT)
                  .borderRadius(7).onClick(() => {
                    this.openEditInvestor(row);
                  })
                Button('移除').height(28).fontSize(10).fontColor(DANGER).backgroundColor(CARD_ALT)
                  .borderRadius(7).margin({ left: 8 }).onClick(() => {
                    this.openAction('remove-investor', row.id, 'remove', '移除投资人',
                      '仅当份额低于 0.001 时允许移除，确定继续吗？');
                  })
              }
              .margin({ top: 6 })
            }
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FundInvestor) => `${row.id}`)
      }
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })

    Column() {
      this.panelHead('PRODUCTS', '基金产品管理')
      if (this.fund === null || this.fund.products.length === 0) {
        Text('暂无产品').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.fund.products, (row: FundProduct) => {
          Column() {
            Row() {
              Text(row.display_name).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT)
              Blank()
              Text(row.user_status ? '已启用' : '已禁用').fontSize(10)
                .fontColor(row.user_status ? DOWN : MUTED)
            }
            .width('100%')
            this.kv('类型 / 分红', `${row.product_type}类 / ${row.dividend_method} ${Number(row.dividend_ratio).toFixed(2)}%`, MUTED)
            if (row.remark.length > 0) {
              this.kv('备注', row.remark, MUTED)
            }
            if (row.can_disable === 1) {
              Button(row.user_status ? '禁用' : '启用').height(28).fontSize(10)
                .fontColor(CYAN).backgroundColor(CARD_ALT).borderRadius(7).margin({ top: 6 })
                .onClick(() => {
                  this.toggleFundProduct(row);
                })
            } else {
              Text('不可禁用').fontSize(10).fontColor(MUTED).margin({ top: 6 })
            }
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FundProduct) => `${row.id}`)
      }
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14)
  }

  @Builder
  private investView() {
    if (this.investMsg.length > 0) {
      Text(this.investMsg).width('100%').fontSize(11).fontColor(CYAN)
        .padding(10).backgroundColor(CARD).borderRadius(10).margin({ bottom: 10 })
    }
    if (this.actionOpen) {
      this.actionDialog()
    }
    Row() {
      this.stat('总资产', this.invest !== null ? `¥${money(this.invest.totals.total_asset)}` : '—', ACCENT, '对外投资')
      Column() {}.width(8)
      this.stat('本金', this.invest !== null ? `¥${money(this.invest.totals.total_principal)}` : '—', TEXT, '累计投入')
    }
    .width('100%').margin({ bottom: 8 })
    Row() {
      this.stat('日盈亏', this.invest !== null ? signedMoney(this.invest.totals.daily_profit) : '—',
        toneColor(this.invest !== null ? this.invest.totals.daily_profit : 0), '今日')
      Column() {}.width(8)
      this.stat('总盈亏', this.invest !== null ? signedMoney(this.invest.totals.total_profit) : '—',
        toneColor(this.invest !== null ? this.invest.totals.total_profit : 0), '累计')
    }
    .width('100%').margin({ bottom: 12 })

    if (this.invest !== null && this.invest.pending_transfers.length > 0) {
      Column() {
        this.panelHead('PENDING', `待处理记录（${this.invest.pending_transfers.length}）`)
        ForEach(this.invest.pending_transfers, (row: FundTransfer) => {
          Column() {
            Row() {
              Text(row.transfer_type === 'in' ? '买入' : '赎回').fontSize(10)
                .fontColor(row.transfer_type === 'in' ? UP : DOWN)
              Text(row.product_id.length > 0 ? row.product_id : '-').fontSize(11).fontColor(CYAN).margin({ left: 6 })
              Blank()
              Text(`¥${money(row.amount)}`).fontSize(14).fontWeight(FontWeight.Bold).fontColor(TEXT)
            }
            .width('100%')
            this.kv('经理 / 日期', `${row.manager_name.length > 0 ? row.manager_name : 'ID:' + row.from_uid} / ${row.transfer_date}`, MUTED)
            if (row.confirmed === 0) {
              Text('等待基金经理确认').fontSize(10).fontColor('#EF6C00')
              Button('撤销').height(30).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
                .borderRadius(8).margin({ top: 6 }).onClick(() => {
                  this.openAction('invest-transfer', row.id, 'cancel', '撤销申请', '确定撤销该笔对外投资申请吗？');
                })
            } else if (row.delete_requested === 1) {
              if (row.delete_requester_id === this.userUid) {
                Text('已申请删除，等待基金经理确认').fontSize(10).fontColor('#EF6C00')
                Button('撤销删除申请').height(30).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
                  .borderRadius(8).margin({ top: 6 }).onClick(() => {
                    this.openAction('invest-transfer', row.id, 'delete-cancel', '撤销删除申请', '确定撤销删除申请吗？');
                  })
              } else {
                Text('基金经理申请删除此记录').fontSize(10).fontColor(DANGER)
                Button('确认删除').height(30).fontSize(11).fontColor(DANGER).backgroundColor(CARD_ALT)
                  .borderRadius(8).margin({ top: 6 }).onClick(() => {
                    this.openAction('invest-transfer', row.id, 'delete-confirm', '确认删除', '删除后不可恢复，确定继续吗？');
                  })
              }
            }
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FundTransfer) => `${row.id}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })
    }

    if (this.invest !== null && this.invest.pending_change_requests.length > 0) {
      Column() {
        this.panelHead('CHANGE REQUESTS', `待确认修改（${this.invest.pending_change_requests.length}）`)
        ForEach(this.invest.pending_change_requests, (req: ChangeRequest) => {
          Column() {
            Text(req.manager_name.length > 0 ? req.manager_name : `ID:${req.investor_id}`)
              .fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
            if (req.old_start_date !== req.new_start_date) {
              this.kv('开始日期', `${req.old_start_date} → ${req.new_start_date}`, CYAN)
            }
            if (req.old_notes !== req.new_notes) {
              this.kv('备注', `${req.old_notes.length > 0 ? req.old_notes : '无'} → ${req.new_notes.length > 0 ? req.new_notes : '无'}`, CYAN)
            }
            Row() {
              Button('确认').height(30).fontSize(11).fontColor('#FFFFFF').backgroundColor(ACCENT)
                .borderRadius(8).onClick(() => {
                  this.openAction('invest-change', req.id, 'confirm', '确认修改', '确定确认该基金经理修改请求吗？');
                })
              Button('拒绝').height(30).fontSize(11).fontColor(DANGER).backgroundColor(CARD_ALT)
                .borderRadius(8).margin({ left: 8 }).onClick(() => {
                  this.openAction('invest-change', req.id, 'reject', '拒绝修改', '确定拒绝该基金经理修改请求吗？');
                })
            }
            .margin({ top: 8 })
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (req: ChangeRequest) => `${req.id}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })
    }

    Column() {
      this.panelHead('NEW INVESTMENT', '申请添加记录')
      Row() {
        Button('买入').height(34).fontSize(11)
          .fontColor(this.invType === 'in' ? '#FFFFFF' : MUTED)
          .backgroundColor(this.invType === 'in' ? ACCENT : CARD_ALT).borderRadius(8)
          .onClick(() => {
            this.changeInvestType('in');
          })
        Button('赎回').height(34).fontSize(11).margin({ left: 8 })
          .fontColor(this.invType === 'out' ? '#FFFFFF' : MUTED)
          .backgroundColor(this.invType === 'out' ? ACCENT : CARD_ALT).borderRadius(8)
          .onClick(() => {
            this.changeInvestType('out');
          })
      }
      .width('100%').margin({ bottom: 8 })
      Button(this.invManagerName.length > 0 ? `基金经理：${this.invManagerName}` : '选择基金经理')
        .width('100%').height(38).fontSize(11).fontColor(this.invManagerName.length > 0 ? TEXT : MUTED)
        .backgroundColor(CARD_ALT).borderRadius(8).margin({ bottom: 8 })
        .onClick(() => {
          this.openManagerPicker();
        })
      Button(this.invProductName.length > 0 ? `产品：${this.invProductName}` : '选择产品')
        .width('100%').height(38).fontSize(11).fontColor(this.invProductName.length > 0 ? TEXT : MUTED)
        .backgroundColor(CARD_ALT).borderRadius(8).margin({ bottom: 8 })
        .onClick(() => {
          this.openProductPicker();
        })
      TextInput({ placeholder: '交易日期 YYYY-MM-DD', text: this.invDate })
        .onChange((value: string) => {
          this.invDate = value;
        })
        .height(38).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(8).margin({ bottom: 8 })
      TextInput({ placeholder: '金额', text: this.invAmount })
        .type(InputType.NUMBER_DECIMAL)
        .onChange((value: string) => {
          this.invAmount = value;
        })
        .height(38).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(8).margin({ bottom: 8 })
      if (this.invType === 'in') {
        Text('单笔买入最高 10 万元').fontSize(10).fontColor(MUTED).margin({ bottom: 8 })
      } else if (this.invType === 'out') {
        Text(this.investAssetBusy ? '正在读取可赎回金额…' :
          `可赎回上限 ¥${money(this.investAsset !== null ? this.investAsset.total_asset : 0)}`)
          .fontSize(10).fontColor(MUTED).margin({ bottom: 5 })
        if (this.investAsset !== null) {
          Button('赎回全部').height(30).fontSize(10).fontColor('#EF6C00').backgroundColor(CARD_ALT)
            .borderRadius(7).margin({ bottom: 8 }).onClick(() => {
              this.redeemAll();
            })
        }
      }
      TextInput({ placeholder: '交易密码（6 位数字）', text: this.invPwd })
        .type(InputType.Password)
        .onChange((value: string) => {
          this.invPwd = value;
        })
        .height(38).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(8).margin({ bottom: 8 })
      TextInput({ placeholder: '备注（可选）', text: this.invNotes })
        .onChange((value: string) => {
          this.invNotes = value;
        })
        .height(38).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(8).margin({ bottom: 10 })
      Button(this.investBusy ? '提交中…' : '申请添加记录')
        .width('100%').height(44).fontSize(13).fontColor('#FFFFFF')
        .backgroundColor(ACCENT).borderRadius(10).enabled(!this.investBusy)
        .onClick(() => {
          this.submitInvestRequest();
        })

      if (this.pickerOpen === 'manager') {
        Text('选择基金经理').fontSize(12).fontWeight(FontWeight.Bold).fontColor(CYAN).margin({ top: 12, bottom: 6 })
        Row() {
          TextInput({ placeholder: '搜索姓名或 UID', text: this.pickerKeyword })
            .onChange((value: string) => {
              this.pickerKeyword = value;
            })
            .height(34).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
            .placeholderColor('#9E9E9E').borderRadius(7)
          Button('搜索').height(34).fontSize(10).fontColor('#FFFFFF').backgroundColor(ACCENT)
            .borderRadius(7).margin({ left: 6 }).onClick(() => {
              this.searchManagers();
            })
        }
        .width('100%')
        if (this.pickerBusy) {
          Text('加载中…').fontSize(11).fontColor(MUTED).margin({ top: 6 })
        }
        ForEach(this.friends, (row: FriendUser) => {
          Button(`${row.real_name.length > 0 ? row.real_name : 'ID:' + row.uid} · ID:${row.id}${row.id === this.userUid ? '（本人）' : ''}`)
            .width('100%').height(36).fontSize(11).fontColor(TEXT).backgroundColor(CARD_ALT)
            .borderRadius(7).margin({ top: 5 }).onClick(() => {
              this.selectManager(row);
            })
        }, (row: FriendUser) => `${row.id}`)
      }

      if (this.pickerOpen === 'product') {
        Text('选择产品').fontSize(12).fontWeight(FontWeight.Bold).fontColor(CYAN).margin({ top: 12, bottom: 6 })
        if (this.pickerBusy) {
          Text('加载中…').fontSize(11).fontColor(MUTED)
        }
        ForEach(this.managerProductList, (row: ManagerProduct) => {
          Button(`${row.product_id} · ${row.product_type}类 · ${row.dividend_method} ${Number(row.dividend_ratio).toFixed(2)}%`)
            .width('100%').height(38).fontSize(11).fontColor(TEXT).backgroundColor(CARD_ALT)
            .borderRadius(7).margin({ top: 5 }).onClick(() => {
              this.selectProduct(row);
            })
        }, (row: ManagerProduct) => `${row.id}`)
      }
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })

    Column() {
      this.panelHead('MY INVESTMENTS', '我的对外投资基金')
      if (this.invest === null || this.invest.invest_records.length === 0) {
        Text('暂无对外投资记录').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.invest.invest_records, (row: InvestRecord) => {
          Column() {
            Row() {
              Text(row.manager_name.length > 0 ? row.manager_name : `ID:${row.manager_id}`)
                .fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
              Blank()
              Text(`¥${money(row.total_asset)}`).fontSize(13).fontColor(TEXT)
            }
            .width('100%')
            this.kv('产品 / 本金', `${row.product_id} / ¥${money(row.principal)}`, MUTED)
            this.kv('份额 / 盈亏', `${money(row.shares)} / ${signedMoney(row.profit)}`, toneColor(row.profit))
            Button('查看详情').height(28).fontSize(10).fontColor(CYAN).backgroundColor(CARD_ALT)
              .borderRadius(7).margin({ top: 6 }).onClick(() => {
                this.openInvestDetail(row);
              })
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: InvestRecord) => `${row.manager_id}-${row.product_id}`)
      }
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })

    if (this.detailKind === 'invest') {
      this.detailCard()
    }

    Column() {
      this.panelHead('MANAGERS', '我的基金经理')
      if (this.invest === null || this.invest.managers.length === 0) {
        Text('暂无基金经理').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.invest.managers, (row: InvestManager) => {
          Column() {
            Row() {
              Text(row.real_name.length > 0 ? row.real_name : `ID:${row.manager_id}`)
                .fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
              Blank()
              Text(row.status === 'active' ? '活跃' : '已停止').fontSize(10)
                .fontColor(row.status === 'active' ? DOWN : MUTED)
            }
            .width('100%')
            this.kv('开始日期 / 份额', `${row.start_date} / ${money(row.shares)}`, TEXT)
            this.kv('本金 / 占比', `¥${money(row.principal)} / ${Number(row.share_ratio).toFixed(2)}%`, MUTED)
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: InvestManager) => `${row.manager_id}`)
      }
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })

    Column() {
      this.panelHead('FUND RECORDS', `资金流水（共 ${this.invest !== null ? this.invest.total : 0} 条）`)
      Row() {
        TextInput({ placeholder: '日期 YYYY-MM-DD', text: this.investDateFilter })
          .onChange((value: string) => {
            this.investDateFilter = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(8)
        TextInput({ placeholder: '产品', text: this.investProductFilter })
          .onChange((value: string) => {
            this.investProductFilter = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(8).margin({ left: 6 })
      }
      .width('100%').margin({ top: 6 })
      Row() {
        TextInput({ placeholder: '基金经理 ID', text: this.investManagerFilter })
          .onChange((value: string) => {
            this.investManagerFilter = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(8)
        TextInput({ placeholder: '类型 in/out', text: this.investTypeFilter })
          .onChange((value: string) => {
            this.investTypeFilter = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(8).margin({ left: 6 })
      }
      .width('100%').margin({ top: 6 })
      Row() {
        Button('查询').height(32).fontSize(11).fontColor('#FFFFFF').backgroundColor(ACCENT)
          .borderRadius(8).onClick(() => {
            this.reloadInvest(1);
          })
        Button('重置').height(32).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(8).margin({ left: 8 }).onClick(() => {
            this.investDateFilter = '';
            this.investProductFilter = '';
            this.investManagerFilter = '';
            this.investTypeFilter = '';
            this.reloadInvest(1);
          })
      }
      .width('100%').margin({ top: 8, bottom: 8 })
      if (this.invest === null || this.invest.transfers.length === 0) {
        Text('暂无基金记录').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.invest.transfers, (row: FundTransfer) => {
          Column() {
            Row() {
              Text(row.transfer_date).fontSize(10).fontColor(MUTED)
              Text(row.transfer_type === 'in' ? '买入' : '赎回').fontSize(10)
                .fontColor(row.transfer_type === 'in' ? UP : DOWN).margin({ left: 6 })
              Blank()
              Text(`¥${money(row.amount)}`).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT)
            }
            .width('100%')
            this.kv('产品 / 经理', `${row.product_id.length > 0 ? row.product_id : '-'} / ${row.manager_name.length > 0 ? row.manager_name : 'ID:' + row.from_uid}`, MUTED)
            this.kv('份额 / 剩余', `${money(row.shares)} / ${money(row.remaining_shares)}`, TEXT)
            this.kv('单价 / 状态', `${Number(row.price_per_share).toFixed(5)} / ${row.delete_requested === 1 ? '待确认删除' : '已确认'}`, CYAN)
            if (row.delete_requested === 1) {
              Text('删除申请处理中').fontSize(10).fontColor('#EF6C00').margin({ top: 4 })
            } else if (row.confirmed === 1) {
              Button('申请删除').height(28).fontSize(10).fontColor(DANGER).backgroundColor(CARD_ALT)
                .borderRadius(7).margin({ top: 5 }).onClick(() => {
                  this.openAction('invest-transfer', row.id, 'delete-request', '申请删除', '删除资金记录需基金经理确认，确定发起吗？');
                })
            }
          }
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FundTransfer) => `${row.id}`)
      }
      Row() {
        Button('上一页').height(30).fontSize(10).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(7).enabled(this.investPage > 1).onClick(() => {
            this.reloadInvest(this.investPage - 1);
          })
        Blank()
        Text(`第 ${this.investPage} 页`).fontSize(10).fontColor(MUTED)
        Blank()
        Button('下一页').height(30).fontSize(10).fontColor(MUTED).backgroundColor(CARD_ALT)
          .borderRadius(7).onClick(() => {
            this.reloadInvest(this.investPage + 1);
          })
      }
      .width('100%').margin({ top: 6 })
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14)
  }

  @Builder
  private feedbackView() {
    Column() {
      this.panelHead('FEEDBACK', '提交反馈')
      TextInput({ placeholder: '反馈标题', text: this.fbTitle })
        .onChange((value: string) => {
          this.fbTitle = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 8 })
      TextInput({ placeholder: '类型：功能建议 / 问题反馈 / 其他', text: this.fbType })
        .onChange((value: string) => {
          this.fbType = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 8 })
      TextArea({ placeholder: '请详细描述你的建议或问题', text: this.fbContent })
        .onChange((value: string) => {
          this.fbContent = value;
        })
        .height(110).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 10 })
      if (this.fbMsg.length > 0) {
        Text(this.fbMsg).fontSize(11).fontColor(CYAN).margin({ bottom: 8 })
      }
      Button(this.fbBusy ? '提交中…' : '提交反馈')
        .width('100%').height(44).fontSize(13).fontColor('#FFFFFF')
        .backgroundColor(ACCENT).borderRadius(10).enabled(!this.fbBusy)
        .onClick(() => {
          this.submitFeedback();
        })
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })

    Column() {
      this.panelHead('HISTORY', '我的反馈')
      if (this.feedbackList.length === 0) {
        Text('暂无反馈记录').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.feedbackList, (row: FeedbackRow) => {
          Column() {
            Row() {
              Text(row.title).fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT).copyOption(CopyOptions.LocalDevice)
              Blank()
              Text(row.status).fontSize(10).fontColor(CYAN)
            }
            .width('100%')
            this.linkText(row.content, 11, MUTED, 4, 0)
            Text(`${row.type} · ${dateTime(row.created_at)}`).fontSize(10).fontColor('#9E9E9E').margin({ top: 4 })
            if (row.admin_reply.length > 0) {
              this.linkText(`回复：${row.admin_reply}`, 11, ACCENT, 6, 0)
            }
          }
          .alignItems(HorizontalAlign.Start)
          .width('100%').padding(12).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FeedbackRow) => `${row.id}`)
      }
    }
    .width('100%').padding(14).backgroundColor(CARD).borderRadius(14)
  }

  @Builder
  private notificationsView() {
    Column() {
      Row() {
        this.panelHead('NOTIFICATIONS', '通知中心')
        Blank()
        Text(`${this.unreadCount} 未读`).fontSize(10).fontColor(CYAN)
      }
      .width('100%')
      if (this.notices.length === 0) {
        Text('暂无通知').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.notices, (row: NotificationRow) => {
          Column() {
            Row() {
              Text(row.title).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT).copyOption(CopyOptions.LocalDevice)
              Blank()
              if (row.is_read === 0) {
                Text('未读').fontSize(9).fontColor('#FFFFFF').backgroundColor(ACCENT)
                  .borderRadius(6).padding({ left: 6, right: 6, top: 2, bottom: 2 })
              }
            }
            .width('100%')
            this.linkText(row.content, 11, MUTED, 6, 0)
            Text(dateTime(row.created_at)).fontSize(10).fontColor('#9E9E9E').margin({ top: 6 })
          }
          .alignItems(HorizontalAlign.Start)
          .width('100%')
          .padding(12)
          .backgroundColor(row.is_read === 0 ? CARD : CARD_ALT)
          .borderRadius(10)
          .margin({ bottom: 8 })
          .onClick(() => {
            this.markRead(row);
            if (row.link.length > 0) this.openBrowser(row.link);
          })
        }, (row: NotificationRow) => `${row.id}`)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD_ALT)
    .borderRadius(14)
  }

  @Builder
  private notesView() {
    Column() {
      this.panelHead('NEW NOTE', this.noteId > 0 ? '编辑笔记' : '写笔记')
      Row() {
        TextInput({ placeholder: '股票代码', text: this.noteCode })
          .onChange((value: string) => {
            this.noteCode = value;
          })
          .height(40).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(10)
        Column() {}.width(8)
        TextInput({ placeholder: '股票名称', text: this.noteName })
          .onChange((value: string) => {
            this.noteName = value;
          })
          .height(40).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(10)
      }
      .width('100%')
      .margin({ bottom: 10 })
      TextInput({ placeholder: '标题', text: this.noteTitle })
        .onChange((value: string) => {
          this.noteTitle = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 10 })
      TextArea({ placeholder: '记录你的判断与复盘', text: this.noteContent })
        .onChange((value: string) => {
          this.noteContent = value;
        })
        .height(120).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 10 })
      TextInput({ placeholder: '标签，用逗号分隔', text: this.noteTags })
        .onChange((value: string) => {
          this.noteTags = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 12 })
      Row() {
        Button(this.noteId > 0 ? '保存修改' : '保存笔记')
          .layoutWeight(1).height(42).fontSize(13).fontColor('#FFFFFF')
          .backgroundColor(ACCENT).borderRadius(10)
          .onClick(() => {
            this.saveNote();
          })
        if (this.noteId > 0) {
          Button('取消编辑')
            .height(42).fontSize(13).fontColor(MUTED).backgroundColor(CARD_ALT)
            .borderRadius(10).margin({ left: 8 })
            .onClick(() => {
              this.editNote(null);
            })
        }
      }
      .width('100%')
      if (this.noteMsg.length > 0) {
        Text(this.noteMsg).fontSize(11).fontColor(CYAN).margin({ top: 10 })
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
    .margin({ bottom: 12 })

    Column() {
      this.panelHead('HISTORY', '历史笔记')
      if (this.notes.length === 0) {
        Text('暂无笔记').fontSize(12).fontColor(MUTED)
      } else {
        ForEach(this.notes, (row: NoteRow) => {
          Column() {
            Row() {
              Text(row.title).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT).copyOption(CopyOptions.LocalDevice).layoutWeight(1)
              Button('编辑').height(26).fontSize(10).fontColor(CYAN).backgroundColor(CARD_ALT)
                .borderRadius(6).onClick(() => {
                  this.editNote(row);
                })
              Button('删除').height(26).fontSize(10).fontColor(DANGER).backgroundColor(CARD_ALT)
                .borderRadius(6).margin({ left: 6 }).onClick(() => {
                  this.removeNote(row);
                })
            }
            .width('100%')
            Text(`${row.stock_name.length > 0 ? row.stock_name : (row.stock_code.length > 0 ? row.stock_code : '未关联股票')} · ${dateText(row.created_at)}`)
              .fontSize(10).fontColor(MUTED).margin({ top: 4 })
            this.linkText(row.content, 11, TEXT, 6, 0)
            if (row.tags.length > 0) {
              Text(row.tags).fontSize(10).fontColor(CYAN).margin({ top: 6 })
            }
          }
          .alignItems(HorizontalAlign.Start)
          .width('100%')
          .padding(12)
          .backgroundColor(CARD_ALT)
          .borderRadius(10)
          .margin({ bottom: 8 })
        }, (row: NoteRow) => `${row.id}`)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
  }

  @Builder
  private settingsView() {
    Column() {
      this.panelHead('MM ACCOUNT', '账号信息')
      this.kv('UID', `${this.userUid}`, TEXT)
      this.kv('用户名', this.username, TEXT)
      this.kv('昵称', this.nickname.length > 0 ? this.nickname : '—', TEXT)
      this.kv('真实姓名', this.realName.length > 0 ? this.realName : '—', TEXT)
      this.kv('会员分组', this.userGroup, TEXT)
      this.kv('角色', this.role, TEXT)
      this.kv('注册时间', dateTime(this.userCreated), TEXT)
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
    .margin({ bottom: 12 })

    Column() {
      this.panelHead('ACCOUNT RULES', '账号由 MM 管理')
      Text('888 新站不提供独立注册、手机号或邮箱修改。昵称、头像、密码请在 MM 客户端维护，888 登录时实时读取。')
        .fontSize(11)
        .fontColor(MUTED)
        .lineHeight(18)
      Button('退出当前账号')
        .width('100%').height(44).fontSize(14).fontColor('#FFFFFF')
        .backgroundColor(ACCENT).borderRadius(10).margin({ top: 14 })
        .onClick(() => {
          this.logout();
        })
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
  }

  @Builder
  private adminView() {
    Scroll() {
      Row() {
        ForEach(ADMIN_TABS, (tab: TabItem) => {
          Button(tab.label)
            .height(32).fontSize(11)
            .fontColor(this.adminTab === tab.id ? '#FFFFFF' : MUTED)
            .backgroundColor(this.adminTab === tab.id ? ACCENT : CARD)
            .borderRadius(8).margin({ right: 8 })
            .onClick(() => {
              this.switchAdmin(tab.id);
            })
        }, (tab: TabItem) => tab.id)
      }
    }
    .scrollable(ScrollDirection.Horizontal)
    .scrollBar(BarState.Off)
    .width('100%')
    .margin({ bottom: 12 })

    if (this.adminMsg.length > 0) {
      Text(this.adminMsg).fontSize(11).fontColor(CYAN).margin({ bottom: 10 })
    }

    if (this.adminTab === 'overview') {
      Row() {
        this.stat('会员', `${this.aProfiles}`, ACCENT, 'profiles')
        Column() {}.width(10)
        this.stat('转让', `${this.aTransfers}`, TEXT, `待确认 ${this.aUnconfirmed}`)
      }
      .width('100%').margin({ bottom: 10 })
      Row() {
        this.stat('通知', `${this.aNotifications}`, CYAN, 'notifications')
        Column() {}.width(10)
        this.stat('反馈', `${this.aFeedback}`, TEXT, 'feedback')
      }
      .width('100%').margin({ bottom: 10 })
      Row() {
        this.stat('净值记录', `${this.aNetValues}`, TEXT, 'net values')
        Column() {}.width(10)
        this.stat('资产记录', `${this.aDailyAssets}`, TEXT, 'daily assets')
      }
      .width('100%')
    } else if (this.adminTab === 'profiles') {
      Column() {
        this.panelHead('PROFILES', '会员列表')
        ForEach(this.adminProfiles, (row: Profile) => {
          Column() {
            Row() {
              Text(`UID ${row.uid}`).fontSize(12).fontColor(TEXT)
              Blank()
              Text(row.status === 1 ? '正常' : '停用').fontSize(10).fontColor(row.status === 1 ? DOWN : MUTED)
            }
            .width('100%')
            this.kv('真实姓名', row.real_name.length > 0 ? row.real_name : '—', TEXT)
            this.kv('推送分组', row.push_group, MUTED)
          }
          .width('100%').padding(10).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: Profile) => `${row.uid}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14)
    } else if (this.adminTab === 'transfers') {
      Column() {
        this.panelHead('TRANSFERS', '转让记录')
        ForEach(this.adminTransfers, (row: TransferRow) => {
          Column() {
            Row() {
              Text(`${row.from_uid} → ${row.to_uid}`).fontSize(12).fontColor(TEXT)
              Blank()
              Text(`¥${money(row.amount)}`).fontSize(12).fontColor(TEXT)
            }
            .width('100%')
            this.kv('时间', dateTime(row.created_at), MUTED)
            this.kv('状态', row.confirmed === 1 ? '已确认' : '待确认', row.confirmed === 1 ? DOWN : '#EF6C00')
            if (row.confirmed !== 1) {
              Button('确认')
                .height(28).fontSize(10).fontColor('#FFFFFF').backgroundColor(ACCENT)
                .borderRadius(6).margin({ top: 6 })
                .onClick(() => {
                  this.adminConfirm(row);
                })
            }
          }
          .width('100%').padding(10).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: TransferRow) => `${row.id}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14)
    } else if (this.adminTab === 'notifications') {
      Column() {
        this.panelHead('SEND', '发送通知')
        TextInput({ placeholder: 'UID（0 为全体）', text: this.noticeUid })
          .type(InputType.Number)
          .onChange((value: string) => {
            this.noticeUid = value;
          })
          .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 8 })
        TextInput({ placeholder: '类型，默认 system', text: this.noticeType })
          .onChange((value: string) => {
            this.noticeType = value;
          })
          .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 8 })
        TextInput({ placeholder: '标题', text: this.noticeTitle })
          .onChange((value: string) => {
            this.noticeTitle = value;
          })
          .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 8 })
        TextArea({ placeholder: '内容', text: this.noticeContent })
          .onChange((value: string) => {
            this.noticeContent = value;
          })
          .height(90).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 8 })
        TextInput({ placeholder: '链接（可选）', text: this.noticeLink })
          .onChange((value: string) => {
            this.noticeLink = value;
          })
          .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#9E9E9E').borderRadius(10).margin({ bottom: 10 })
        Button('发送')
          .width('100%').height(42).fontSize(13).fontColor('#FFFFFF')
          .backgroundColor(ACCENT).borderRadius(10)
          .onClick(() => {
            this.sendNotice();
          })
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14).margin({ bottom: 12 })

      Column() {
        this.panelHead('SENT', '已发通知')
        ForEach(this.adminNotices, (row: NotificationRow) => {
          Column() {
            Text(row.title).fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT).copyOption(CopyOptions.LocalDevice)
            this.linkText(row.content, 11, MUTED, 4, 0)
            Text(`UID ${row.uid} · ${dateTime(row.created_at)}`).fontSize(10).fontColor('#9E9E9E').margin({ top: 4 })
          }
          .alignItems(HorizontalAlign.Start).width('100%').padding(10)
          .backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: NotificationRow) => `${row.id}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14)
    } else if (this.adminTab === 'versions') {
      Column() {
        this.panelHead('VERSIONS', '版本记录')
        ForEach(this.adminVersions, (row: AppVersionRow) => {
          Column() {
            Row() {
              Text(`v${row.version}`).fontSize(12).fontColor(TEXT)
              Blank()
              Text(row.platform).fontSize(10).fontColor(CYAN)
            }
            .width('100%')
            this.kv('版本代码', `${row.version_code}`, MUTED)
            this.kv('状态', row.status === 1 ? '启用' : '停用', row.status === 1 ? DOWN : MUTED)
            this.kv('创建时间', dateTime(row.created_at), MUTED)
          }
          .width('100%').padding(10).backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: AppVersionRow) => `${row.id}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14)
    } else {
      Column() {
        this.panelHead('FEEDBACK', '用户反馈')
        ForEach(this.adminFeedback, (row: FeedbackRow) => {
          Column() {
            Text(row.title).fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT).copyOption(CopyOptions.LocalDevice)
            this.linkText(row.content, 11, MUTED, 4, 0)
            Text(`UID ${row.uid} · ${row.type} · ${row.status}`).fontSize(10).fontColor('#9E9E9E').margin({ top: 4 })
          }
          .alignItems(HorizontalAlign.Start).width('100%').padding(10)
          .backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FeedbackRow) => `${row.id}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14)
    }
  }


  @Builder
  private updateDialog() {
    Column() {
      Column() {
        Text('发现新版本').fontSize(18).fontWeight(FontWeight.Bold).fontColor(TEXT).width('100%')
        if (this.updateInfo !== null) {
          Text(`v${this.updateInfo.version} · ${(this.updateInfo.file_size / 1024 / 1024).toFixed(1)} MB`)
            .fontSize(12).fontColor(MUTED).width('100%').margin({ top: 6 })
          Text(this.updateInfo.update_log.length > 0 ? this.updateInfo.update_log : '优化体验并修复问题')
            .fontSize(13).fontColor(TEXT).lineHeight(20).width('100%').margin({ top: 12 })
        }
        if (this.updateError.length > 0) {
          Text(`更新失败：${this.updateError}`)
            .fontSize(11).fontColor(DANGER).lineHeight(17).width('100%').margin({ top: 10 })
        }
        Row() {
          Button('稍后').height(40).fontSize(14).fontColor(MUTED).backgroundColor(CARD_ALT)
            .borderRadius(10).layoutWeight(1).onClick(() => { this.updateOpen = false; })
          Button(this.updateBusy ? '打开中…' : '立即更新')
            .height(40).fontSize(14).fontColor('#FFFFFF').backgroundColor(ACCENT)
            .borderRadius(10).layoutWeight(1).margin({ left: 10 })
            .enabled(!this.updateBusy)
            .onClick(() => { this.startAppUpdate(); })
        }
        .width('100%').margin({ top: 20 })
        Text('下载支持断网续传，完成后自动打开安装程序').fontSize(10).fontColor(MUTED)
          .width('100%').textAlign(TextAlign.Center).margin({ top: 12 })
      }
      .width('88%').padding(20).backgroundColor(CARD).borderRadius(14)
    }
    .width('100%').height('100%').backgroundColor('#66000000')
    .justifyContent(FlexAlign.Center).alignItems(HorizontalAlign.Center)
  }

  build() {
    Stack() {
      if (!this.loggedIn) {
        this.loginView()
      } else {
        this.mainView()
      }
      if (this.loggedIn && this.updateOpen) {
        this.updateDialog()
      }
    }
    .width('100%')
    .height('100%')
  }
}