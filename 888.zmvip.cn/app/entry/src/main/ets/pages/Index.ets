import { ApiClient, NotePayload } from '../common/ApiClient';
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
  ProductRow,
  Profile,
  StockRow,
  TransferRow,
} from '../common/Models';

const BG: string = '#07111F';
const CARD: string = '#0D1A2B';
const CARD_ALT: string = '#081321';
const TEXT: string = '#EEF6FF';
const MUTED: string = '#8FA6BD';
const ACCENT: string = '#9DFF5A';
const CYAN: string = '#44D9FF';
const UP: string = '#FF6B6B';
const DOWN: string = '#3DDC97';
const DANGER: string = '#FF7B7B';

interface TabItem {
  id: string;
  label: string;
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

  private api: ApiClient = new ApiClient();

  aboutToAppear(): void {
    this.booting = false;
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
      this.view = 'dashboard';
      await this.loadView('dashboard');
    } catch (err) {
      this.loginError = (err as Error).message;
    } finally {
      this.loginBusy = false;
    }
  }

  private logout(): void {
    this.api.setToken('');
    this.loggedIn = false;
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
    this.view = id;
    this.transferMsg = '';
    this.noteMsg = '';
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
        this.assets = await this.api.dailyAssets(monthsAgo(6), todayStr());
      } else if (id === 'net') {
        this.netValues = await this.api.netValues(monthsAgo(6), todayStr());
      } else if (id === 'stocks') {
        this.stocks = await this.api.stocks();
        this.myStocks = await this.api.myStocks();
        this.indexRows = await this.api.indices();
      } else if (id === 'transfers') {
        this.detail = null;
        this.fund = await this.api.fundSummary(this.fundPage, 20, this.fundDate,
          this.fundProduct, this.fundInvestor, this.fundType);
      } else if (id === 'products') {
        this.detail = null;
        this.invest = await this.api.investSummary(this.investPage, 20, this.investDateFilter,
          this.investProductFilter, this.investManagerFilter, this.investTypeFilter);
      } else if (id === 'ttrading') {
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
    this.netSeries = await this.api.netValues(monthsAgo(6), todayStr());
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

  @Builder
  private mark() {
    Text('888')
      .width(42)
      .height(42)
      .textAlign(TextAlign.Center)
      .fontSize(14)
      .fontWeight(FontWeight.Bold)
      .fontColor('#071108')
      .backgroundColor(ACCENT)
      .borderRadius(12)
  }

  @Builder
  private panelHead(eyebrow: string, title: string) {
    Column() {
      Text(eyebrow)
        .fontSize(9)
        .letterSpacing(2)
        .fontColor(CYAN)
      Text(title)
        .fontSize(16)
        .fontWeight(FontWeight.Bold)
        .fontColor(TEXT)
        .margin({ top: 3 })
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
    .borderRadius(12)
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
        .placeholderColor('#5B7189')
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
        .placeholderColor('#5B7189')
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
        .fontColor('#071108')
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
  private mainView() {
    Column() {
      Row() {
        this.mark()
        Column() {
          Text('888.zmvip.cn')
            .fontSize(16)
            .fontWeight(FontWeight.Bold)
            .fontColor(TEXT)
          Text(this.userGroupLabel())
            .fontSize(10)
            .fontColor(CYAN)
            .margin({ top: 3 })
        }
        .alignItems(HorizontalAlign.Start)
        .margin({ left: 10 })
        Blank()
        Column() {
          Text(this.nickname.length > 0 ? this.nickname : this.username)
            .fontSize(12)
            .fontColor(TEXT)
          Text(`UID ${this.userUid}`)
            .fontSize(10)
            .fontColor(MUTED)
            .margin({ top: 2 })
        }
        .alignItems(HorizontalAlign.End)
        Button('退出')
          .height(30)
          .fontSize(11)
          .fontColor(MUTED)
          .backgroundColor(CARD)
          .borderRadius(8)
          .margin({ left: 10 })
          .onClick(() => {
            this.logout();
          })
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 14, bottom: 10 })

      Scroll() {
        Row() {
          ForEach(this.visibleTabs(), (tab: TabItem) => {
            Button(tab.label)
              .height(34)
              .fontSize(12)
              .fontColor(this.view === tab.id ? '#071108' : MUTED)
              .backgroundColor(this.view === tab.id ? ACCENT : CARD)
              .borderRadius(9)
              .margin({ right: 8 })
              .onClick(() => {
                this.selectView(tab.id);
              })
          }, (tab: TabItem) => tab.id)
        }
        .padding({ left: 16, right: 16 })
      }
      .scrollable(ScrollDirection.Horizontal)
      .scrollBar(BarState.Off)
      .width('100%')
      .margin({ bottom: 8 })

      Scroll() {
        Column() {
          if (this.error.length > 0) {
            Text(this.error)
              .width('100%')
              .fontSize(12)
              .fontColor('#FFB86B')
              .padding(10)
              .backgroundColor('#241A12')
              .borderRadius(10)
              .margin({ bottom: 10 })
          }
          if (this.loading) {
            Text('加载中…')
              .fontSize(12)
              .fontColor(MUTED)
              .margin({ bottom: 8 })
          }
          if (this.view === 'dashboard') {
            this.dashboardView()
          } else if (this.view === 'assets') {
            this.assetsView()
          } else if (this.view === 'net') {
            this.netView()
          } else if (this.view === 'stocks') {
            this.stocksView()
          } else if (this.view === 'ttrading') {
            this.ttradingView()
          } else if (this.view === 'transfers') {
            this.fundView()
          } else if (this.view === 'products') {
            this.investView()
          } else if (this.view === 'notifications') {
            this.notificationsView()
          } else if (this.view === 'notes') {
            this.notesView()
          } else if (this.view === 'feedback') {
            this.feedbackView()
          } else if (this.view === 'settings') {
            this.settingsView()
          } else if (this.view === 'admin') {
            this.adminView()
          }
        }
        .width('100%')
        .padding({ left: 16, right: 16, bottom: 24 })
      }
      .layoutWeight(1)
      .scrollBar(BarState.Off)
    }
    .width('100%')
    .height('100%')
    .backgroundColor(BG)
  }

  @Builder
  private dashboardView() {
    Row() {
      this.stat('总资产', this.hasAsset ? `¥${money(this.totalAsset)}` : '—', ACCENT,
        this.hasAsset ? this.assetDate : '暂无资产记录')
      Column() {}.width(10)
      this.stat('今日盈亏', this.hasAsset ? signedMoney(this.dailyProfit) : '—',
        toneColor(this.dailyProfit), this.hasAsset ? signedPct(this.dailyRate) : '—')
    }
    .width('100%')
    .margin({ bottom: 10 })

    Row() {
      this.stat('本周盈亏', this.hasAsset ? signedMoney(this.weeklyProfit) : '—',
        toneColor(this.weeklyProfit), '最近一次记录')
      Column() {}.width(10)
      this.stat('本月盈亏', this.hasAsset ? signedMoney(this.monthlyProfit) : '—',
        toneColor(this.monthlyProfit), '最近一次记录')
    }
    .width('100%')
    .margin({ bottom: 12 })

    Column() {
      this.panelHead('NET VALUE', '净值走势')
      if (this.netSeries.length > 0) {
        this.kv('最新净值', Number(this.netSeries[this.netSeries.length - 1].net_value).toFixed(6), CYAN)
        this.kv('记录数', `${this.netSeries.length} 条`, TEXT)
        ForEach(this.netSeries.slice(-5), (row: NetValueRow) => {
          this.kv(dateText(row.value_date), Number(row.net_value).toFixed(6), toneColor(row.daily_change))
        }, (row: NetValueRow) => `${row.id}`)
      } else {
        Text('暂无净值记录').fontSize(12).fontColor(MUTED)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
    .margin({ bottom: 12 })

    Column() {
      this.panelHead('MARKET', '指数行情')
      if (this.hasIndices) {
        this.kv('上证指数', money(this.shIndex), TEXT)
        this.kv('涨跌幅', signedPct(this.shChange), toneColor(this.shChange))
        this.kv('深证成指', money(this.szIndex), TEXT)
        this.kv('涨跌幅', signedPct(this.szChange), toneColor(this.szChange))
        this.kv('创业板指', money(this.cyIndex), TEXT)
        this.kv('涨跌幅', signedPct(this.cyChange), toneColor(this.cyChange))
      } else {
        Text('暂无指数数据').fontSize(12).fontColor(MUTED)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
    .margin({ bottom: 12 })

    Column() {
      Row() {
        this.panelHead('NOTICES', '最新通知')
        Blank()
        Text(`${this.dashUnread} 未读`).fontSize(10).fontColor(CYAN)
      }
      .width('100%')
      if (this.dashNotices.length > 0) {
        ForEach(this.dashNotices, (item: NotificationRow) => {
          Column() {
            Text(item.title)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(TEXT)
            Text(item.content)
              .fontSize(11)
              .fontColor(MUTED)
              .maxLines(2)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .margin({ top: 4 })
            Text(dateTime(item.created_at))
              .fontSize(10)
              .fontColor('#5B7189')
              .margin({ top: 4 })
          }
          .alignItems(HorizontalAlign.Start)
          .width('100%')
          .padding({ top: 8, bottom: 8 })
          .onClick(() => {
            this.selectView('notifications');
          })
        }, (item: NotificationRow) => `${item.id}`)
      } else {
        Text('暂无通知').fontSize(12).fontColor(MUTED)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
    .margin({ bottom: 12 })

    Column() {
      Row() {
        this.panelHead('HOLDINGS', '我的持仓')
        Blank()
        Button('查看全部')
          .height(28)
          .fontSize(11)
          .fontColor(MUTED)
          .backgroundColor(CARD_ALT)
          .borderRadius(8)
          .onClick(() => {
            this.selectView('stocks');
          })
      }
      .width('100%')
      if (this.dashStocks.length > 0) {
        ForEach(this.dashStocks, (row: MyStockRow) => {
          this.kv(`${row.stock_name.length > 0 ? row.stock_name : row.stock_code}`,
            `${signedPct(row.change_percent)}`, toneColor(row.change_percent))
        }, (row: MyStockRow) => `${row.id}`)
      } else {
        Text('暂无持仓').fontSize(12).fontColor(MUTED)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(CARD)
    .borderRadius(14)
  }

  @Builder
  private assetsView() {
    Column() {
      this.panelHead('ASSETS', '每日资产')
      Text(`近 6 个月（${monthsAgo(6)} 至 ${todayStr()}）`).fontSize(10).fontColor(MUTED)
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
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 10 })
      TextInput({ placeholder: '金额 0.00', text: this.amount })
        .type(InputType.NUMBER_DECIMAL)
        .onChange((value: string) => {
          this.amount = value;
        })
        .height(42).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 10 })
      TextInput({ placeholder: '交易密码（6 位数字）', text: this.tradePwd })
        .type(InputType.Password)
        .onChange((value: string) => {
          this.tradePwd = value;
        })
        .height(42).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 10 })
      TextInput({ placeholder: '备注（可选）', text: this.transferNotes })
        .onChange((value: string) => {
          this.transferNotes = value;
        })
        .height(42).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 12 })
      Button('提交转让')
        .width('100%').height(44).fontSize(14).fontColor('#071108')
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
            this.kv('状态', row.confirmed === 1 ? '已确认' : '待确认', row.confirmed === 1 ? DOWN : '#FFB86B')
            if (row.notes.length > 0) {
              this.kv('备注', row.notes, MUTED)
            }
            if (this.canConfirm(row)) {
              Button('确认')
                .height(30).fontSize(11).fontColor('#071108').backgroundColor(ACCENT)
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
        .placeholderColor('#5B7189').borderRadius(10).margin({ top: 10 })
      if (this.actionMsg.length > 0) {
        Text(this.actionMsg).fontSize(11).fontColor(DANGER).margin({ top: 8 })
      }
      Button('确认操作')
        .width('100%').height(42).fontSize(13).fontColor('#071108')
        .backgroundColor(ACCENT).borderRadius(10).margin({ top: 10 })
        .onClick(() => {
          this.runAction();
        })
    }
    .width('100%')
    .padding(14)
    .backgroundColor('#10263B')
    .borderRadius(14)
    .border({ width: 1, color: CYAN })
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
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 8 })
      TextInput({ placeholder: '备注（可选）', text: this.editNotes })
        .onChange((value: string) => {
          this.editNotes = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 8 })
      TextInput({ placeholder: '交易密码', text: this.editPwd })
        .type(InputType.Password)
        .onChange((value: string) => {
          this.editPwd = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 10 })
      Button('提交修改请求')
        .width('100%').height(42).fontSize(13).fontColor('#071108')
        .backgroundColor(ACCENT).borderRadius(10)
        .onClick(() => {
          this.submitEditInvestor();
        })
    }
    .width('100%')
    .padding(14)
    .backgroundColor('#10263B')
    .borderRadius(14)
    .border({ width: 1, color: CYAN })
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
      .backgroundColor('#0B2033')
      .borderRadius(14)
      .border({ width: 1, color: CYAN })
      .margin({ bottom: 12 })
    }
  }

  @Builder
  private ttradingView() {
    Column() {
      this.panelHead('T-TRADING', '做T记录')
      Text('做T记录功能正在开发中，后续将在这里展示每日高抛低吸与收益统计。')
        .fontSize(12).fontColor(MUTED).lineHeight(20)
    }
    .width('100%').padding(18).backgroundColor(CARD).borderRadius(14)
  }

  @Builder
  private fundView() {
    if (this.fundMsg.length > 0) {
      Text(this.fundMsg).width('100%').fontSize(11).fontColor(CYAN)
        .padding(10).backgroundColor('#0B2033').borderRadius(10).margin({ bottom: 10 })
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
      this.stat('待处理', this.fund !== null ? `${this.fund.pending_transfers.length}` : '—', '#FFB86B', '条记录')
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
                .fontSize(10).fontColor('#071108')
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
                Text('等待对方确认').fontSize(10).fontColor('#FFB86B')
                Button('撤销申请').height(30).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
                  .borderRadius(8).margin({ top: 6 })
                  .onClick(() => {
                    this.openAction('fund-transfer', row.id, 'cancel', '撤销申请', '确定撤销该笔资金申请吗？');
                  })
              } else {
                Text('对方申请与您交易，请确认').fontSize(10).fontColor('#FFB86B')
                Row() {
                  Button('确认').height(30).fontSize(11).fontColor('#071108').backgroundColor(ACCENT)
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
                Text('已申请删除，等待对方确认').fontSize(10).fontColor('#FFB86B')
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
              Button('确认').height(30).fontSize(11).fontColor('#071108').backgroundColor(ACCENT)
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
          .placeholderColor('#5B7189').borderRadius(8)
        TextInput({ placeholder: '产品', text: this.fundProduct })
          .onChange((value: string) => {
            this.fundProduct = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(8).margin({ left: 6 })
      }
      .width('100%').margin({ top: 6 })
      Row() {
        TextInput({ placeholder: '投资人 ID', text: this.fundInvestor })
          .onChange((value: string) => {
            this.fundInvestor = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(8)
        TextInput({ placeholder: '类型 in/out', text: this.fundType })
          .onChange((value: string) => {
            this.fundType = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(8).margin({ left: 6 })
      }
      .width('100%').margin({ top: 6 })
      Row() {
        Button('查询').height(32).fontSize(11).fontColor('#071108').backgroundColor(ACCENT)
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
                Text('删除申请处理中').fontSize(10).fontColor('#FFB86B').margin({ top: 4 })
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
        .padding(10).backgroundColor('#0B2033').borderRadius(10).margin({ bottom: 10 })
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
              Text('等待基金经理确认').fontSize(10).fontColor('#FFB86B')
              Button('撤销').height(30).fontSize(11).fontColor(MUTED).backgroundColor(CARD_ALT)
                .borderRadius(8).margin({ top: 6 }).onClick(() => {
                  this.openAction('invest-transfer', row.id, 'cancel', '撤销申请', '确定撤销该笔对外投资申请吗？');
                })
            } else if (row.delete_requested === 1) {
              if (row.delete_requester_id === this.userUid) {
                Text('已申请删除，等待基金经理确认').fontSize(10).fontColor('#FFB86B')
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
              Button('确认').height(30).fontSize(11).fontColor('#071108').backgroundColor(ACCENT)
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
          .fontColor(this.invType === 'in' ? '#071108' : MUTED)
          .backgroundColor(this.invType === 'in' ? ACCENT : CARD_ALT).borderRadius(8)
          .onClick(() => {
            this.changeInvestType('in');
          })
        Button('赎回').height(34).fontSize(11).margin({ left: 8 })
          .fontColor(this.invType === 'out' ? '#071108' : MUTED)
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
        .placeholderColor('#5B7189').borderRadius(8).margin({ bottom: 8 })
      TextInput({ placeholder: '金额', text: this.invAmount })
        .type(InputType.NUMBER_DECIMAL)
        .onChange((value: string) => {
          this.invAmount = value;
        })
        .height(38).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(8).margin({ bottom: 8 })
      if (this.invType === 'in') {
        Text('单笔买入最高 10 万元').fontSize(10).fontColor(MUTED).margin({ bottom: 8 })
      } else if (this.invType === 'out') {
        Text(this.investAssetBusy ? '正在读取可赎回金额…' :
          `可赎回上限 ¥${money(this.investAsset !== null ? this.investAsset.total_asset : 0)}`)
          .fontSize(10).fontColor(MUTED).margin({ bottom: 5 })
        if (this.investAsset !== null) {
          Button('赎回全部').height(30).fontSize(10).fontColor('#FFB86B').backgroundColor(CARD_ALT)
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
        .placeholderColor('#5B7189').borderRadius(8).margin({ bottom: 8 })
      TextInput({ placeholder: '备注（可选）', text: this.invNotes })
        .onChange((value: string) => {
          this.invNotes = value;
        })
        .height(38).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(8).margin({ bottom: 10 })
      Button(this.investBusy ? '提交中…' : '申请添加记录')
        .width('100%').height(44).fontSize(13).fontColor('#071108')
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
            .placeholderColor('#5B7189').borderRadius(7)
          Button('搜索').height(34).fontSize(10).fontColor('#071108').backgroundColor(ACCENT)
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
          .placeholderColor('#5B7189').borderRadius(8)
        TextInput({ placeholder: '产品', text: this.investProductFilter })
          .onChange((value: string) => {
            this.investProductFilter = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(8).margin({ left: 6 })
      }
      .width('100%').margin({ top: 6 })
      Row() {
        TextInput({ placeholder: '基金经理 ID', text: this.investManagerFilter })
          .onChange((value: string) => {
            this.investManagerFilter = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(8)
        TextInput({ placeholder: '类型 in/out', text: this.investTypeFilter })
          .onChange((value: string) => {
            this.investTypeFilter = value;
          })
          .height(36).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(8).margin({ left: 6 })
      }
      .width('100%').margin({ top: 6 })
      Row() {
        Button('查询').height(32).fontSize(11).fontColor('#071108').backgroundColor(ACCENT)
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
              Text('删除申请处理中').fontSize(10).fontColor('#FFB86B').margin({ top: 4 })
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
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 8 })
      TextInput({ placeholder: '类型：功能建议 / 问题反馈 / 其他', text: this.fbType })
        .onChange((value: string) => {
          this.fbType = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 8 })
      TextArea({ placeholder: '请详细描述你的建议或问题', text: this.fbContent })
        .onChange((value: string) => {
          this.fbContent = value;
        })
        .height(110).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 10 })
      if (this.fbMsg.length > 0) {
        Text(this.fbMsg).fontSize(11).fontColor(CYAN).margin({ bottom: 8 })
      }
      Button(this.fbBusy ? '提交中…' : '提交反馈')
        .width('100%').height(44).fontSize(13).fontColor('#071108')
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
              Text(row.title).fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
              Blank()
              Text(row.status).fontSize(10).fontColor(CYAN)
            }
            .width('100%')
            Text(row.content).fontSize(11).fontColor(MUTED).margin({ top: 4 }).lineHeight(18)
            Text(`${row.type} · ${dateTime(row.created_at)}`).fontSize(10).fontColor('#5B7189').margin({ top: 4 })
            if (row.admin_reply.length > 0) {
              Text(`回复：${row.admin_reply}`).fontSize(11).fontColor(ACCENT).margin({ top: 6 })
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
              Text(row.title).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT)
              Blank()
              if (row.is_read === 0) {
                Text('未读').fontSize(9).fontColor('#071108').backgroundColor(ACCENT)
                  .borderRadius(6).padding({ left: 6, right: 6, top: 2, bottom: 2 })
              }
            }
            .width('100%')
            Text(row.content).fontSize(11).fontColor(MUTED).margin({ top: 6 }).lineHeight(18)
            Text(dateTime(row.created_at)).fontSize(10).fontColor('#5B7189').margin({ top: 6 })
          }
          .alignItems(HorizontalAlign.Start)
          .width('100%')
          .padding(12)
          .backgroundColor(row.is_read === 0 ? CARD : CARD_ALT)
          .borderRadius(10)
          .margin({ bottom: 8 })
          .onClick(() => {
            this.markRead(row);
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
          .placeholderColor('#5B7189').borderRadius(10)
        Column() {}.width(8)
        TextInput({ placeholder: '股票名称', text: this.noteName })
          .onChange((value: string) => {
            this.noteName = value;
          })
          .height(40).layoutWeight(1).backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(10)
      }
      .width('100%')
      .margin({ bottom: 10 })
      TextInput({ placeholder: '标题', text: this.noteTitle })
        .onChange((value: string) => {
          this.noteTitle = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 10 })
      TextArea({ placeholder: '记录你的判断与复盘', text: this.noteContent })
        .onChange((value: string) => {
          this.noteContent = value;
        })
        .height(120).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 10 })
      TextInput({ placeholder: '标签，用逗号分隔', text: this.noteTags })
        .onChange((value: string) => {
          this.noteTags = value;
        })
        .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
        .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 12 })
      Row() {
        Button(this.noteId > 0 ? '保存修改' : '保存笔记')
          .layoutWeight(1).height(42).fontSize(13).fontColor('#071108')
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
              Text(row.title).fontSize(13).fontWeight(FontWeight.Bold).fontColor(TEXT).layoutWeight(1)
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
            Text(row.content).fontSize(11).fontColor('#C7D5E3').margin({ top: 6 }).lineHeight(18)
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
        .width('100%').height(44).fontSize(14).fontColor('#071108')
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
            .fontColor(this.adminTab === tab.id ? '#071108' : MUTED)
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
            this.kv('状态', row.confirmed === 1 ? '已确认' : '待确认', row.confirmed === 1 ? DOWN : '#FFB86B')
            if (row.confirmed !== 1) {
              Button('确认')
                .height(28).fontSize(10).fontColor('#071108').backgroundColor(ACCENT)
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
          .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 8 })
        TextInput({ placeholder: '类型，默认 system', text: this.noticeType })
          .onChange((value: string) => {
            this.noticeType = value;
          })
          .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 8 })
        TextInput({ placeholder: '标题', text: this.noticeTitle })
          .onChange((value: string) => {
            this.noticeTitle = value;
          })
          .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 8 })
        TextArea({ placeholder: '内容', text: this.noticeContent })
          .onChange((value: string) => {
            this.noticeContent = value;
          })
          .height(90).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 8 })
        TextInput({ placeholder: '链接（可选）', text: this.noticeLink })
          .onChange((value: string) => {
            this.noticeLink = value;
          })
          .height(40).width('100%').backgroundColor(CARD_ALT).fontColor(TEXT)
          .placeholderColor('#5B7189').borderRadius(10).margin({ bottom: 10 })
        Button('发送')
          .width('100%').height(42).fontSize(13).fontColor('#071108')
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
            Text(row.title).fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
            Text(row.content).fontSize(11).fontColor(MUTED).margin({ top: 4 })
            Text(`UID ${row.uid} · ${dateTime(row.created_at)}`).fontSize(10).fontColor('#5B7189').margin({ top: 4 })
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
            Text(row.title).fontSize(12).fontWeight(FontWeight.Bold).fontColor(TEXT)
            Text(row.content).fontSize(11).fontColor(MUTED).margin({ top: 4 })
            Text(`UID ${row.uid} · ${row.type} · ${row.status}`).fontSize(10).fontColor('#5B7189').margin({ top: 4 })
          }
          .alignItems(HorizontalAlign.Start).width('100%').padding(10)
          .backgroundColor(CARD_ALT).borderRadius(10).margin({ bottom: 8 })
        }, (row: FeedbackRow) => `${row.id}`)
      }
      .width('100%').padding(14).backgroundColor(CARD).borderRadius(14)
    }
  }

  build() {
    if (!this.loggedIn) {
      this.loginView()
    } else {
      this.mainView()
    }
  }
}