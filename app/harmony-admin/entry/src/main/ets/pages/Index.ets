import promptAction from '@ohos.promptAction';
import {
  apps as apiApps,
  deleteFeedback as apiDeleteFeedback,
  feedback as apiFeedback,
  login as apiLogin,
  logout as apiLogout,
  me as apiMe,
  offlineApp as apiOfflineApp,
  pushApp as apiPushApp,
  setToken,
  stats as apiStats,
  updateFeedback as apiUpdateFeedback,
  updateUser as apiUpdateUser,
  users as apiUsers
} from '../common/ApiClient';
import {
  AdminStats,
  AppRelease,
  AuthResult,
  displayName,
  Feedback,
  formatTime,
  groupLabel,
  isAdminRole,
  MeResult,
  platformLabel,
  roleLabel,
  statusLabel,
  UpdateFeedbackBody,
  UpdateUserBody,
  User
} from '../common/Models';

@Entry
@Component
struct Index {
  @State token: string = '';
  @State me: User | null = null;
  @State tab: number = 0;
  @State stats: AdminStats | null = null;
  @State users: User[] = [];
  @State userTotal: number = 0;
  @State userPage: number = 1;
  @State userQuery: string = '';
  @State userStatus: string = '';
  @State feedback: Feedback[] = [];
  @State feedbackTotal: number = 0;
  @State feedbackPage: number = 1;
  @State feedbackStatus: string = 'pending';
  @State apps: AppRelease[] = [];
  @State appTotal: number = 0;
  @State account: string = '';
  @State password: string = '';
  @State busy: boolean = false;
  @State loading: boolean = false;
  @State actionUid: number = 0;
  @State actionFeedbackId: number = 0;
  @State actionAppId: number = 0;
  @State error: string = '';

  aboutToAppear(): void {
    PersistentStorage.persistProp('mm_admin_token', '');
    PersistentStorage.persistProp('mm_admin_user', '');
    const savedToken = AppStorage.get<string>('mm_admin_token');
    const savedUser = AppStorage.get<string>('mm_admin_user');
    if (savedToken !== undefined && savedToken.length > 0) {
      this.token = savedToken;
      setToken(savedToken);
      if (savedUser !== undefined && savedUser.length > 0) {
        try {
          this.me = JSON.parse(savedUser) as User;
        } catch (error) {
          this.me = null;
        }
      }
      this.verifySession();
    }
  }

  private async verifySession(): Promise<void> {
    try {
      const result: MeResult = await apiMe();
      if (!isAdminRole(result.user.role)) {
        this.clearSession('当前账号不是管理员，无法进入管理后台');
        return;
      }
      this.me = result.user;
      AppStorage.setOrCreate('mm_admin_user', JSON.stringify(result.user));
      await this.loadAll();
    } catch (e) {
      this.clearSession((e as Error).message);
    }
  }

  private clearSession(message: string): void {
    this.token = '';
    this.me = null;
    this.stats = null;
    this.users = [];
    this.feedback = [];
    this.apps = [];
    this.error = message;
    apiLogout();
    setToken('');
    AppStorage.setOrCreate('mm_admin_token', '');
    AppStorage.setOrCreate('mm_admin_user', '');
  }

  private saveSession(result: AuthResult): void {
    this.token = result.token;
    this.me = result.user;
    setToken(result.token);
    AppStorage.setOrCreate('mm_admin_token', result.token);
    AppStorage.setOrCreate('mm_admin_user', JSON.stringify(result.user));
  }

  private async doLogin(): Promise<void> {
    if (this.busy) {
      return;
    }
    this.error = '';
    if (this.account.trim().length === 0 || this.password.length === 0) {
      this.error = '请输入管理员账号和密码';
      return;
    }
    this.busy = true;
    try {
      const result = await apiLogin(this.account.trim(), this.password);
      setToken(result.token);
      const info: MeResult = await apiMe();
      if (!isAdminRole(info.user.role)) {
        await apiLogout();
        setToken('');
        this.error = '该账号没有管理权限，仅管理员可登录';
        return;
      }
      this.saveSession({ token: result.token, expires_at: result.expires_at, user: info.user });
      this.password = '';
      await this.loadAll();
    } catch (e) {
      await apiLogout();
      setToken('');
      this.error = (e as Error).message;
    } finally {
      this.busy = false;
    }
  }

  private doLogout(): void {
    this.clearSession('');
  }

  private async loadAll(): Promise<void> {
    this.error = '';
    await this.loadStats();
    await this.loadUsers(true);
    await this.loadFeedback(true);
    await this.loadApps();
  }

  private async loadStats(): Promise<void> {
    try {
      this.stats = await apiStats();
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async loadUsers(reset: boolean): Promise<void> {
    if (this.loading) {
      return;
    }
    this.loading = true;
    try {
      const target = reset ? 1 : this.userPage + 1;
      const result = await apiUsers(target, 30, this.userQuery.trim(), this.userStatus);
      if (reset) {
        this.users = result.list;
      } else {
        this.users = this.users.concat(result.list);
      }
      this.userTotal = result.total;
      this.userPage = result.page;
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.loading = false;
    }
  }

  private async loadFeedback(reset: boolean): Promise<void> {
    if (this.loading) {
      return;
    }
    this.loading = true;
    try {
      const target = reset ? 1 : this.feedbackPage + 1;
      const result = await apiFeedback(target, 30, this.feedbackStatus);
      if (reset) {
        this.feedback = result.list;
      } else {
        this.feedback = this.feedback.concat(result.list);
      }
      this.feedbackTotal = result.total;
      this.feedbackPage = result.page;
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.loading = false;
    }
  }

  private async loadApps(): Promise<void> {
    try {
      const result = await apiApps(1, 50);
      this.apps = result.list;
      this.appTotal = result.total;
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async toggleUser(user: User): Promise<void> {
    if (this.actionUid !== 0) {
      return;
    }
    this.actionUid = user.uid;
    try {
      const body: UpdateUserBody = { status: user.status === 1 ? 0 : 1 };
      await apiUpdateUser(user.uid, body);
      promptAction.showToast({ message: body.status === 0 ? '用户已禁用' : '用户已启用' });
      await this.loadUsers(true);
      await this.loadStats();
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.actionUid = 0;
    }
  }

  private async toggleRole(user: User): Promise<void> {
    if (this.actionUid !== 0 || this.me === null || this.me.role !== 'super_admin') {
      return;
    }
    this.actionUid = user.uid;
    try {
      const body: UpdateUserBody = { role: user.role === 'admin' ? 'user' : 'admin' };
      await apiUpdateUser(user.uid, body);
      promptAction.showToast({ message: body.role === 'admin' ? '已设为管理员' : '已取消管理员' });
      await this.loadUsers(true);
      await this.loadStats();
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.actionUid = 0;
    }
  }

  private async setFeedbackStatus(item: Feedback, status: string): Promise<void> {
    if (this.actionFeedbackId !== 0) {
      return;
    }
    this.actionFeedbackId = item.id;
    try {
      const body: UpdateFeedbackBody = { status: status };
      await apiUpdateFeedback(item.id, body);
      promptAction.showToast({ message: status === 'done' ? '反馈已标记完成' : '反馈已更新' });
      await this.loadFeedback(true);
      await this.loadStats();
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.actionFeedbackId = 0;
    }
  }

  private async removeFeedback(item: Feedback): Promise<void> {
    if (this.actionFeedbackId !== 0) {
      return;
    }
    this.actionFeedbackId = item.id;
    try {
      await apiDeleteFeedback(item.id);
      promptAction.showToast({ message: '反馈已删除' });
      await this.loadFeedback(true);
      await this.loadStats();
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.actionFeedbackId = 0;
    }
  }

  private async pushTest(item: AppRelease): Promise<void> {
    if (this.actionAppId !== 0) {
      return;
    }
    this.actionAppId = item.id;
    try {
      await apiPushApp(item.id, 'test');
      promptAction.showToast({ message: '已推送到 test 分组' });
      await this.loadApps();
      await this.loadStats();
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.actionAppId = 0;
    }
  }

  private async offlineRelease(item: AppRelease): Promise<void> {
    if (this.actionAppId !== 0) {
      return;
    }
    this.actionAppId = item.id;
    try {
      await apiOfflineApp(item.id);
      promptAction.showToast({ message: '版本已下线' });
      await this.loadApps();
      await this.loadStats();
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.actionAppId = 0;
    }
  }

  private avatarColor(uid: number): string {
    const palette: string[] = [
      '#6366F1', '#8B5CF6', '#0EA5E9', '#10B981', '#F59E0B', '#EC4899'
    ];
    return palette[Math.abs(uid) % palette.length];
  }

  private myName(): string {
    return this.me === null ? '管理员' : displayName(this.me);
  }

  private headerTitle(): string {
    if (this.tab === 0) {
      return '管理概览';
    }
    if (this.tab === 1) {
      return '用户管理';
    }
    if (this.tab === 2) {
      return '用户反馈';
    }
    if (this.tab === 3) {
      return '客户端版本';
    }
    return '我的账号';
  }

  private headerSubtitle(): string {
    if (this.stats === null) {
      return '仅限管理员访问';
    }
    if (this.tab === 0) {
      return `共 ${this.stats.users} 位用户 · ${this.stats.online} 人在线`;
    }
    if (this.tab === 1) {
      return `用户总数 ${this.userTotal}`;
    }
    if (this.tab === 2) {
      return `待处理 ${this.stats.feedback_pending} 条`;
    }
    if (this.tab === 3) {
      return `已登记 ${this.stats.apps} 个版本`;
    }
    return roleLabel(this.me === null ? 'admin' : this.me.role);
  }

  private groupCount(key: string): number {
    if (this.stats === null) {
      return 0;
    }
    const value = this.stats.groups[key];
    return value === undefined ? 0 : value;
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      if (this.token.length === 0) {
        this.LoginView()
      } else {
        this.MainView()
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#F6F6FB')
  }

  @Builder
  LoginView() {
    Column() {
      Scroll() {
        Column() {
          Text('MM')
            .fontSize(44)
            .fontWeight(FontWeight.Bold)
            .fontColor('#FFFFFF')
            .padding({ left: 28, right: 28, top: 10, bottom: 10 })
            .backgroundColor('#29FFFFFF')
            .borderRadius(24)
          Text('管理控制台')
            .fontSize(25)
            .fontWeight(FontWeight.Bold)
            .fontColor('#FFFFFF')
            .margin({ top: 20 })
          Text('仅限管理员账号登录管理')
            .fontSize(13)
            .fontColor('#D9FFFFFF')
            .margin({ top: 7 })
          Column() {
            Text('管理员登录')
              .width('100%')
              .fontSize(21)
              .fontWeight(FontWeight.Bold)
              .fontColor('#17171F')
            Text('用户、反馈与客户端版本统一管理')
              .width('100%')
              .fontSize(12)
              .fontColor('#6B7280')
              .margin({ top: 5 })
            TextInput({ placeholder: '管理员账号 / UID', text: this.account })
              .height(50)
              .fontSize(14)
              .backgroundColor('#F7F7FB')
              .borderRadius(14)
              .padding({ left: 14, right: 14 })
              .margin({ top: 22 })
              .onChange((value: string) => {
                this.account = value;
              })
            TextInput({ placeholder: '密码', text: this.password })
              .type(InputType.Password)
              .height(50)
              .fontSize(14)
              .backgroundColor('#F7F7FB')
              .borderRadius(14)
              .padding({ left: 14, right: 14 })
              .margin({ top: 12 })
              .onChange((value: string) => {
                this.password = value;
              })
            if (this.error.length > 0) {
              Text(this.error)
                .width('100%')
                .fontSize(12)
                .fontColor('#DC2626')
                .margin({ top: 12 })
            }
            Button(this.busy ? '正在验证…' : '进入管理后台')
              .width('100%')
              .height(50)
              .fontSize(15)
              .fontWeight(FontWeight.Medium)
              .fontColor('#FFFFFF')
              .backgroundColor('#4F46E5')
              .borderRadius(14)
              .margin({ top: 20 })
              .enabled(!this.busy)
              .opacity(this.busy ? 0.6 : 1)
              .onClick(() => {
                this.doLogin();
              })
            Text('普通用户账号无法登录，如无权限请联系超级管理员')
              .width('100%')
              .fontSize(10)
              .fontColor('#9CA3AF')
              .textAlign(TextAlign.Center)
              .margin({ top: 16 })
          }
          .width('100%')
          .padding(22)
          .backgroundColor('#FFFFFF')
          .borderRadius(28)
          .margin({ top: 30 })
          Text('MM 管理端 1.0.0')
            .fontSize(11)
            .fontColor('#B3FFFFFF')
            .margin({ top: 24, bottom: 20 })
        }
        .width('100%')
        .padding({ left: 24, right: 24, top: 60 })
        .alignItems(HorizontalAlign.Center)
      }
      .scrollBar(BarState.Off)
      .width('100%')
      .height('100%')
    }
    .width('100%')
    .height('100%')
    .linearGradient({
      angle: 135,
      colors: [['#4F46E5', 0.0], ['#9333EA', 1.0]]
    })
  }

  @Builder
  MainView() {
    Column() {
      Row() {
        Column() {
          Text(this.headerTitle())
            .fontSize(23)
            .fontWeight(FontWeight.Bold)
            .fontColor('#FFFFFF')
          Text(this.headerSubtitle())
            .fontSize(12)
            .fontColor('#C7FFFFFF')
            .margin({ top: 3 })
        }
        .alignItems(HorizontalAlign.Start)
        .layoutWeight(1)
        Text('刷新')
          .fontSize(12)
          .fontColor('#FFFFFF')
          .padding({ left: 12, right: 12, top: 8, bottom: 8 })
          .backgroundColor('#22FFFFFF')
          .borderRadius(10)
          .onClick(() => {
            this.loadAll();
          })
      }
      .width('100%')
      .padding({ left: 20, right: 16, top: 16, bottom: 18 })
      .linearGradient({
        angle: 135,
        colors: [['#4F46E5', 0.0], ['#9333EA', 1.0]]
      })

      if (this.error.length > 0) {
        Text(this.error)
          .width('100%')
          .fontSize(12)
          .fontColor('#B91C1C')
          .backgroundColor('#FEF2F2')
          .padding({ left: 16, right: 16, top: 9, bottom: 9 })
          .onClick(() => {
            this.error = '';
          })
      }

      if (this.tab === 0) {
        this.OverviewView()
      } else if (this.tab === 1) {
        this.UsersView()
      } else if (this.tab === 2) {
        this.FeedbackView()
      } else if (this.tab === 3) {
        this.AppsView()
      } else {
        this.ProfileView()
      }

      Row() {
        this.TabItem(0, '概览', '▦')
        this.TabItem(1, '用户', '◉')
        this.TabItem(2, '反馈', '✉')
        this.TabItem(3, '版本', '⬢')
        this.TabItem(4, '我的', '○')
      }
      .width('100%')
      .height(62)
      .backgroundColor('#FFFFFF')
      .border({ width: { top: 0.5 }, color: '#EDEDF4' })
    }
    .width('100%')
    .height('100%')
  }

  @Builder
  TabItem(index: number, label: string, icon: string) {
    Column() {
      Text(icon)
        .fontSize(18)
        .fontColor(this.tab === index ? '#4F46E5' : '#9CA3AF')
      Text(label)
        .fontSize(10)
        .fontColor(this.tab === index ? '#4F46E5' : '#6B7280')
        .margin({ top: 2 })
    }
    .layoutWeight(1)
    .height('100%')
    .justifyContent(FlexAlign.Center)
    .onClick(() => {
      this.tab = index;
    })
  }

  @Builder
  StatCard(label: string, value: string, tip: string, color: string) {
    Column() {
      Text(label)
        .fontSize(11)
        .fontColor('#6B7280')
      Text(value)
        .fontSize(25)
        .fontWeight(FontWeight.Bold)
        .fontColor(color)
        .margin({ top: 6 })
      Text(tip)
        .fontSize(10)
        .fontColor('#9CA3AF')
        .margin({ top: 4 })
    }
    .width('48%')
    .padding(16)
    .backgroundColor('#FFFFFF')
    .borderRadius(18)
    .alignItems(HorizontalAlign.Start)
    .margin({ bottom: 12 })
  }

  @Builder
  OverviewView() {
    Scroll() {
      Column() {
        Flex({ wrap: FlexWrap.Wrap, justifyContent: FlexAlign.SpaceBetween }) {
          this.StatCard('用户总数', this.stats === null ? '0' : `${this.stats.users}`, '全部注册用户', '#4F46E5')
          this.StatCard('当前在线', this.stats === null ? '0' : `${this.stats.online}`, '实时在线连接', '#10B981')
          this.StatCard('消息总数', this.stats === null ? '0' : `${this.stats.messages}`, '全部聊天消息', '#0EA5E9')
          this.StatCard('会话总数', this.stats === null ? '0' : `${this.stats.conversations}`, '单聊与群聊', '#8B5CF6')
          this.StatCard('管理员', this.stats === null ? '0' : `${this.stats.admins}`, '含超级管理员', '#F59E0B')
          this.StatCard('待处理反馈', this.stats === null ? '0' : `${this.stats.feedback_pending}`, '需要尽快处理', '#EF4444')
        }
        .width('100%')

        Column() {
          Text('用户分组')
            .width('100%')
            .fontSize(14)
            .fontWeight(FontWeight.Bold)
            .fontColor('#17171F')
          Row() {
            this.GroupPill('测试用户', this.groupCount('test'), '#EEF0FF', '#4F46E5')
            this.GroupPill('尝鲜用户', this.groupCount('trial'), '#F3E8FF', '#8B5CF6')
            this.GroupPill('正式用户', this.groupCount('formal'), '#ECFDF5', '#059669')
          }
          .width('100%')
          .margin({ top: 12 })
          Row() {
            Text('已禁用账号')
              .fontSize(12)
              .fontColor('#6B7280')
              .layoutWeight(1)
            Text(this.stats === null ? '0' : `${this.stats.disabled}`)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor('#EF4444')
          }
          .width('100%')
          .margin({ top: 14 })
          Row() {
            Text('客户端版本')
              .fontSize(12)
              .fontColor('#6B7280')
              .layoutWeight(1)
            Text(this.stats === null ? '0' : `${this.stats.apps}`)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor('#4F46E5')
          }
          .width('100%')
          .margin({ top: 10 })
        }
        .width('100%')
        .padding(18)
        .backgroundColor('#FFFFFF')
        .borderRadius(18)
        .alignItems(HorizontalAlign.Start)
        .margin({ bottom: 16 })

        Column() {
          Text('管理提示')
            .width('100%')
            .fontSize(14)
            .fontWeight(FontWeight.Bold)
            .fontColor('#17171F')
          Text('管理端安装包不对外公开，仅可在 Web 管理后台的「文件管理 → 管理端安装包」中上传与下载。')
            .width('100%')
            .fontSize(12)
            .fontColor('#6B7280')
            .margin({ top: 8 })
          Text('禁用用户后其登录会被拒绝；调整管理员角色仅超级管理员可操作。')
            .width('100%')
            .fontSize(12)
            .fontColor('#6B7280')
            .margin({ top: 6 })
        }
        .width('100%')
        .padding(18)
        .backgroundColor('#FFFFFF')
        .borderRadius(18)
        .alignItems(HorizontalAlign.Start)
        .margin({ bottom: 18 })
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 16 })
    }
    .layoutWeight(1)
    .width('100%')
    .scrollBar(BarState.Off)
  }

  @Builder
  GroupPill(name: string, count: number, background: string, color: string) {
    Column() {
      Text(`${count}`)
        .fontSize(18)
        .fontWeight(FontWeight.Bold)
        .fontColor(color)
      Text(name)
        .fontSize(10)
        .fontColor('#6B7280')
        .margin({ top: 2 })
    }
    .layoutWeight(1)
    .padding({ top: 10, bottom: 10 })
    .backgroundColor(background)
    .borderRadius(12)
    .margin({ right: 6 })
  }

  @Builder
  FilterChip(label: string, value: string, current: string, onPick: () => void) {
    Text(label)
      .fontSize(12)
      .fontColor(current === value ? '#FFFFFF' : '#6B7280')
      .backgroundColor(current === value ? '#4F46E5' : '#FFFFFF')
      .borderRadius(14)
      .padding({ left: 14, right: 14, top: 7, bottom: 7 })
      .margin({ right: 8 })
      .onClick(onPick)
  }

  @Builder
  UsersView() {
    Column() {
      Row() {
        TextInput({ placeholder: '搜索用户名 / 昵称 / UID', text: this.userQuery })
          .height(40)
          .fontSize(12)
          .backgroundColor('#FFFFFF')
          .borderRadius(12)
          .padding({ left: 12, right: 12 })
          .layoutWeight(1)
          .onChange((value: string) => {
            this.userQuery = value;
          })
        Button('搜索')
          .height(40)
          .fontSize(12)
          .fontColor('#FFFFFF')
          .backgroundColor('#4F46E5')
          .borderRadius(12)
          .margin({ left: 8 })
          .onClick(() => {
            this.loadUsers(true);
          })
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12 })

      Row() {
        this.FilterChip('全部', '', this.userStatus, () => {
          this.userStatus = '';
          this.loadUsers(true);
        })
        this.FilterChip('正常', '1', this.userStatus, () => {
          this.userStatus = '1';
          this.loadUsers(true);
        })
        this.FilterChip('已禁用', '0', this.userStatus, () => {
          this.userStatus = '0';
          this.loadUsers(true);
        })
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 10, bottom: 8 })

      List() {
        ForEach(this.users, (item: User) => {
          ListItem() {
            this.UserRow(item)
          }
        }, (item: User) => `user-${item.uid}`)
        if (this.users.length < this.userTotal) {
          ListItem() {
            Text('加载更多')
              .width('100%')
              .fontSize(12)
              .fontColor('#4F46E5')
              .textAlign(TextAlign.Center)
              .padding({ top: 14, bottom: 18 })
              .onClick(() => {
                this.loadUsers(false);
              })
          }
        }
      }
      .layoutWeight(1)
      .width('100%')
      .divider({ strokeWidth: 0.5, color: '#EDEDF4', startMargin: 74, endMargin: 16 })
    }
    .layoutWeight(1)
    .width('100%')
  }

  @Builder
  UserRow(user: User) {
    Row() {
      Text(displayName(user).slice(0, 1))
        .width(44)
        .height(44)
        .fontSize(18)
        .fontWeight(FontWeight.Bold)
        .fontColor('#FFFFFF')
        .textAlign(TextAlign.Center)
        .backgroundColor(this.avatarColor(user.uid))
        .borderRadius(22)
      Column() {
        Row() {
          Text(displayName(user))
            .fontSize(14)
            .fontWeight(FontWeight.Medium)
            .fontColor('#17171F')
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
          if (user.status === 0) {
            Text('已禁用')
              .fontSize(9)
              .fontColor('#B91C1C')
              .backgroundColor('#FEE2E2')
              .borderRadius(6)
              .padding({ left: 5, right: 5, top: 2, bottom: 2 })
              .margin({ left: 6 })
          }
        }
        .width('100%')
        Text(`UID ${user.uid} · @${user.username}`)
          .fontSize(11)
          .fontColor('#6B7280')
          .margin({ top: 2 })
        Row() {
          Text(roleLabel(user.role))
            .fontSize(9)
            .fontColor('#4F46E5')
            .backgroundColor('#EEF0FF')
            .borderRadius(6)
            .padding({ left: 6, right: 6, top: 2, bottom: 2 })
          Text(groupLabel(user.user_group))
            .fontSize(9)
            .fontColor('#8B5CF6')
            .backgroundColor('#F3E8FF')
            .borderRadius(6)
            .padding({ left: 6, right: 6, top: 2, bottom: 2 })
            .margin({ left: 5 })
        }
        .margin({ top: 6 })
      }
      .layoutWeight(1)
      .alignItems(HorizontalAlign.Start)
      .margin({ left: 12 })
      Column() {
        Button(user.status === 1 ? '禁用' : '启用')
          .height(28)
          .fontSize(10)
          .fontColor(user.status === 1 ? '#B91C1C' : '#047857')
          .backgroundColor(user.status === 1 ? '#FEE2E2' : '#ECFDF5')
          .borderRadius(8)
          .enabled(this.actionUid !== user.uid)
          .onClick(() => {
            this.toggleUser(user);
          })
        if (this.me !== null && this.me.role === 'super_admin' && user.uid !== 1000) {
          Button(user.role === 'admin' ? '取消管理' : '设为管理')
            .height(28)
            .fontSize(10)
            .fontColor('#4F46E5')
            .backgroundColor('#EEF0FF')
            .borderRadius(8)
            .margin({ top: 6 })
            .enabled(this.actionUid !== user.uid)
            .onClick(() => {
              this.toggleRole(user);
            })
        }
      }
      .alignItems(HorizontalAlign.End)
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 10, bottom: 10 })
    .opacity(user.status === 0 ? 0.62 : 1)
  }

  @Builder
  FeedbackView() {
    Column() {
      Row() {
        this.FilterChip('待处理', 'pending', this.feedbackStatus, () => {
          this.feedbackStatus = 'pending';
          this.loadFeedback(true);
        })
        this.FilterChip('处理中', 'processing', this.feedbackStatus, () => {
          this.feedbackStatus = 'processing';
          this.loadFeedback(true);
        })
        this.FilterChip('已完成', 'done', this.feedbackStatus, () => {
          this.feedbackStatus = 'done';
          this.loadFeedback(true);
        })
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 6 })

      List() {
        ForEach(this.feedback, (item: Feedback) => {
          ListItem() {
            this.FeedbackRow(item)
          }
        }, (item: Feedback) => `feedback-${item.id}`)
        if (this.feedback.length < this.feedbackTotal) {
          ListItem() {
            Text('加载更多')
              .width('100%')
              .fontSize(12)
              .fontColor('#4F46E5')
              .textAlign(TextAlign.Center)
              .padding({ top: 14, bottom: 18 })
              .onClick(() => {
                this.loadFeedback(false);
              })
          }
        }
      }
      .layoutWeight(1)
      .width('100%')
      .divider({ strokeWidth: 0.5, color: '#EDEDF4', startMargin: 16, endMargin: 16 })
    }
    .layoutWeight(1)
    .width('100%')
  }

  @Builder
  FeedbackRow(item: Feedback) {
    Column() {
      Row() {
        Text(item.type === 'bug' ? '问题反馈' : (item.type === 'feature' ? '功能建议' : '其他反馈'))
          .fontSize(10)
          .fontColor('#4F46E5')
          .backgroundColor('#EEF0FF')
          .borderRadius(6)
          .padding({ left: 7, right: 7, top: 2, bottom: 2 })
        Text(statusLabel(item.status))
          .fontSize(10)
          .fontColor(item.status === 'done' ? '#047857' : '#B45309')
          .backgroundColor(item.status === 'done' ? '#ECFDF5' : '#FEF3C7')
          .borderRadius(6)
          .padding({ left: 7, right: 7, top: 2, bottom: 2 })
          .margin({ left: 6 })
        Text(formatTime(item.created_at))
          .fontSize(10)
          .fontColor('#9CA3AF')
          .layoutWeight(1)
          .textAlign(TextAlign.End)
      }
      .width('100%')
      Text(item.content)
        .width('100%')
        .fontSize(13)
        .fontColor('#17171F')
        .maxLines(5)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .margin({ top: 8 })
      Row() {
        Text(`UID ${item.user_uid}${item.nickname !== undefined && item.nickname.length > 0 ? ` · ${item.nickname}` : ''}`)
          .fontSize(10)
          .fontColor('#6B7280')
          .layoutWeight(1)
        if (item.contact.length > 0) {
          Text(item.contact)
            .fontSize(10)
            .fontColor('#8B5CF6')
        }
      }
      .width('100%')
      .margin({ top: 6 })
      Row() {
        if (item.status !== 'processing' && item.status !== 'done') {
          Button('开始处理')
            .height(28)
            .fontSize(10)
            .fontColor('#B45309')
            .backgroundColor('#FEF3C7')
            .borderRadius(8)
            .enabled(this.actionFeedbackId !== item.id)
            .onClick(() => {
              this.setFeedbackStatus(item, 'processing');
            })
        }
        if (item.status !== 'done') {
          Button('标记完成')
            .height(28)
            .fontSize(10)
            .fontColor('#047857')
            .backgroundColor('#ECFDF5')
            .borderRadius(8)
            .margin({ left: 6 })
            .enabled(this.actionFeedbackId !== item.id)
            .onClick(() => {
              this.setFeedbackStatus(item, 'done');
            })
        }
        Blank()
        Button('删除')
          .height(28)
          .fontSize(10)
          .fontColor('#B91C1C')
          .backgroundColor('#FEE2E2')
          .borderRadius(8)
          .enabled(this.actionFeedbackId !== item.id)
          .onClick(() => {
            this.removeFeedback(item);
          })
      }
      .width('100%')
      .margin({ top: 10 })
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 12, bottom: 12 })
    .alignItems(HorizontalAlign.Start)
  }

  @Builder
  AppsView() {
    List() {
      ForEach(this.apps, (item: AppRelease) => {
        ListItem() {
          this.AppRow(item)
        }
      }, (item: AppRelease) => `app-${item.id}`)
    }
    .layoutWeight(1)
    .width('100%')
    .padding({ top: 12 })
    .divider({ strokeWidth: 0.5, color: '#EDEDF4', startMargin: 16, endMargin: 16 })
  }

  @Builder
  AppRow(item: AppRelease) {
    Column() {
      Row() {
        Text(platformLabel(item.platform))
          .fontSize(10)
          .fontColor('#4F46E5')
          .backgroundColor('#EEF0FF')
          .borderRadius(6)
          .padding({ left: 7, right: 7, top: 2, bottom: 2 })
        Text(`v${item.version} (${item.build})`)
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .fontColor('#17171F')
          .margin({ left: 8 })
          .layoutWeight(1)
        Text(item.status === 'published' ? '已发布' : (item.status === 'draft' ? '草稿' : '已下线'))
          .fontSize(10)
          .fontColor(item.status === 'published' ? '#047857' : '#6B7280')
          .backgroundColor(item.status === 'published' ? '#ECFDF5' : '#F0F0F7')
          .borderRadius(6)
          .padding({ left: 7, right: 7, top: 2, bottom: 2 })
      }
      .width('100%')
      Text(`推送分组 ${item.target_group} · 下载 ${item.downloads} 次 · ${formatTime(item.created_at)}`)
        .width('100%')
        .fontSize(10)
        .fontColor('#6B7280')
        .margin({ top: 6 })
      if (item.changelog.length > 0) {
        Text(item.changelog)
          .width('100%')
          .fontSize(11)
          .fontColor('#6B7280')
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .margin({ top: 5 })
      }
      Row() {
        if (item.status !== 'published' || item.target_group !== 'test') {
          Button('推送 test')
            .height(28)
            .fontSize(10)
            .fontColor('#4F46E5')
            .backgroundColor('#EEF0FF')
            .borderRadius(8)
            .enabled(this.actionAppId !== item.id)
            .onClick(() => {
              this.pushTest(item);
            })
        }
        if (item.status === 'published') {
          Button('下线')
            .height(28)
            .fontSize(10)
            .fontColor('#B91C1C')
            .backgroundColor('#FEE2E2')
            .borderRadius(8)
            .margin({ left: 6 })
            .enabled(this.actionAppId !== item.id)
            .onClick(() => {
              this.offlineRelease(item);
            })
        }
      }
      .width('100%')
      .margin({ top: 8 })
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 12, bottom: 12 })
    .alignItems(HorizontalAlign.Start)
  }

  @Builder
  ProfileView() {
    Scroll() {
      Column() {
        Column() {
          Row() {
            Text(this.myName().slice(0, 1))
              .width(64)
              .height(64)
              .fontSize(26)
              .fontWeight(FontWeight.Bold)
              .fontColor('#FFFFFF')
              .textAlign(TextAlign.Center)
              .backgroundColor('#4F46E5')
              .borderRadius(32)
            Column() {
              Text(this.myName())
                .fontSize(20)
                .fontWeight(FontWeight.Bold)
                .fontColor('#17171F')
              Text(this.me === null ? '' : `@${this.me.username} · UID ${this.me.uid}`)
                .fontSize(11)
                .fontColor('#6B7280')
                .margin({ top: 3 })
              Text(this.me === null ? '管理员' : roleLabel(this.me.role))
                .fontSize(10)
                .fontColor('#4F46E5')
                .backgroundColor('#EEF0FF')
                .borderRadius(9)
                .padding({ left: 8, right: 8, top: 3, bottom: 3 })
                .margin({ top: 8 })
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)
            .margin({ left: 16 })
          }
          .width('100%')
        }
        .width('100%')
        .padding(20)
        .backgroundColor('#FFFFFF')
        .borderRadius(20)
        .alignItems(HorizontalAlign.Start)

        Column() {
          this.ProfileLine('管理权限', this.me === null ? '' : roleLabel(this.me.role))
          this.ProfileLine('客户端版本', '管理端 1.0.0')
          this.ProfileLine('安装包下载', '仅 Web 管理后台文件管理')
          this.ProfileLine('登录限制', '仅管理员可登录')
        }
        .width('100%')
        .padding(18)
        .backgroundColor('#FFFFFF')
        .borderRadius(20)
        .margin({ top: 14 })

        Button('退出登录')
          .width('100%')
          .height(48)
          .fontSize(14)
          .fontWeight(FontWeight.Medium)
          .fontColor('#B91C1C')
          .backgroundColor('#FEE2E2')
          .borderRadius(14)
          .margin({ top: 18 })
          .onClick(() => {
            this.doLogout();
          })
        Text('MM 管理端 · 仅限授权管理员使用')
          .fontSize(10)
          .fontColor('#9CA3AF')
          .margin({ top: 16, bottom: 20 })
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 16 })
    }
    .layoutWeight(1)
    .width('100%')
    .scrollBar(BarState.Off)
  }

  @Builder
  ProfileLine(label: string, value: string) {
    Row() {
      Text(label)
        .fontSize(12)
        .fontColor('#6B7280')
        .layoutWeight(1)
      Text(value)
        .fontSize(12)
        .fontColor('#17171F')
    }
    .width('100%')
    .padding({ top: 9, bottom: 9 })
  }
}
