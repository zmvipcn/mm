import { ApiClient, NotePayload } from '../common/ApiClient';
import {
  AdminOverview,
  AppVersionRow,
  AssetRow,
  CreateNotificationPayload,
  CreateTransferPayload,
  FeedbackRow,
  IndexRow,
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
  { id: 'dashboard', label: '首页' },
  { id: 'assets', label: '资产' },
  { id: 'net', label: '净值' },
  { id: 'stocks', label: '行情' },
  { id: 'transfers', label: '转账' },
  { id: 'products', label: '投资' },
  { id: 'notifications', label: '通知' },
  { id: 'notes', label: '笔记' },
  { id: 'settings', label: '设置' },
  { id: 'admin', label: '管理' }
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
        const page = await this.api.transfers();
        this.transfers = page.list;
        this.transferTotal = page.total;
      } else if (id === 'products') {
        this.products = await this.api.products();
      } else if (id === 'notifications') {
        const page = await this.api.notifications();
        this.notices = page.list;
        this.unreadCount = page.unread;
      } else if (id === 'notes') {
        this.notes = await this.api.notes();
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
          } else if (this.view === 'transfers') {
            this.transfersView()
          } else if (this.view === 'products') {
            this.productsView()
          } else if (this.view === 'notifications') {
            this.notificationsView()
          } else if (this.view === 'notes') {
            this.notesView()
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
  private transfersView() {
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
  private productsView() {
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