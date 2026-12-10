import webSocket from '@ohos.net.webSocket';
import fs from '@ohos.file.fs';
import picker from '@ohos.file.picker';
import image from '@ohos.multimedia.image';
import promptAction from '@ohos.promptAction';
import { BusinessError } from '@ohos.base';
import { LocalCache } from '../common/LocalCache';
import {
  absoluteUrl,
  acceptFriendRequest,
  conversation as apiConversation,
  conversations as apiConversations,
  createDirect,
  friendRequests as apiFriendRequests,
  friends as apiFriends,
  login as apiLogin,
  logout as apiLogout,
  markRead,
  me as apiMe,
  messages as apiMessages,
  register as apiRegister,
  rejectFriendRequest,
  searchUsers,
  sendFriendRequest,
  sendMessage,
  setToken,
  setTradePassword as apiSetTradePassword,
  transfer as apiTransfer,
  updateProfile,
  upload,
  wallet as apiWallet,
  walletTransactions as apiWalletTransactions,
  WS_URL
} from '../common/ApiClient';
import {
  AuthResult,
  ContactUser,
  conversationAvatar,
  conversationOnline,
  conversationTitle,
  Conversation,
  displayName,
  formatListTime,
  formatMessageTime,
  FriendRequest,
  groupLabel,
  MeResult,
  Message,
  messagePreview,
  roleLabel,
  TypingData,
  TypingPayload,
  User,
  Wallet,
  WalletPage,
  WalletTransaction,
  WsEnvelope
} from '../common/Models';

interface ImageExtra {
  name: string;
  size: number;
}

@Entry
@Component
struct Index {
  @State token: string = '';
  @State me: User | null = null;
  @State conversations: Conversation[] = [];
  @State friends: ContactUser[] = [];
  @State requests: FriendRequest[] = [];
  @State active: Conversation | null = null;
  @State messages: Message[] = [];
  @State draft: string = '';
  @State busy: boolean = false;
  @State chatLoading: boolean = false;
  @State sending: boolean = false;
  @State error: string = '';
  @State tab: number = 0;
  @State registerMode: boolean = false;
  @State account: string = '';
  @State password: string = '';
  @State nickname: string = '';
  @State confirm: string = '';
  @State showSearch: boolean = false;
  @State searchMode: string = 'chat';
  @State searchQuery: string = '';
  @State searchResults: ContactUser[] = [];
  @State searchBusy: boolean = false;
  @State sentUids: number[] = [];
  @State showEdit: boolean = false;
  @State editNickname: string = '';
  @State editBio: string = '';
  @State editAvatar: string = '';
  @State typing: boolean = false;
  @State wsConnected: boolean = false;
  @State avatarBusy: boolean = false;
  @State showWallet: boolean = false;
  @State wallet: Wallet | null = null;
  @State walletTx: WalletTransaction[] = [];
  @State walletTotal: number = 0;
  @State walletPage: number = 1;
  @State walletLoading: boolean = false;
  @State walletBusy: boolean = false;
  @State walletError: string = '';
  @State showTransfer: boolean = false;
  @State transferQuery: string = '';
  @State transferResults: ContactUser[] = [];
  @State transferUser: ContactUser | null = null;
  @State transferAmount: string = '100';
  @State transferRemark: string = '';
  @State transferPassword: string = '';
  @State showTradePassword: boolean = false;
  @State tradeOld: string = '';
  @State tradeNew: string = '';
  @State tradeConfirm: string = '';

  private socket: webSocket.WebSocket | null = null;
  private heartbeatId: number = -1;
  private reconnectId: number = -1;
  private typingTimer: number = -1;
  private lastTypingAt: number = 0;
  private msgScroller: Scroller = new Scroller();
  private cache: LocalCache | null = null;

  aboutToAppear(): void {
    this.cache = new LocalCache(getContext(this));
    PersistentStorage.persistProp('mm_token', '');
    PersistentStorage.persistProp('mm_user', '');
    const savedToken = AppStorage.get<string>('mm_token');
    const savedUser = AppStorage.get<string>('mm_user');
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
      this.loadInitial();
    }
  }

  aboutToDisappear(): void {
    this.disconnectWs();
  }

  private saveSession(result: AuthResult): void {
    this.token = result.token;
    this.me = result.user;
    setToken(result.token);
    AppStorage.setOrCreate('mm_token', result.token);
    AppStorage.setOrCreate('mm_user', JSON.stringify(result.user));
  }

  private async loadInitial(): Promise<void> {
    try {
      const result: MeResult = await apiMe();
      this.me = result.user;
      AppStorage.setOrCreate('mm_user', JSON.stringify(result.user));
      await this.loadCached();
      await this.reloadConversations();
      await this.reloadFriends();
      await this.reloadRequests();
      this.connectWs();
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async loadCached(): Promise<void> {
    const cache = this.cache;
    const me = this.me;
    if (cache === null || me === null) {
      return;
    }
    this.conversations = await cache.load<Conversation>(me.uid, 'conversations');
    this.friends = await cache.load<ContactUser>(me.uid, 'friends');
    this.requests = await cache.load<FriendRequest>(me.uid, 'requests');
  }

  private async reloadConversations(): Promise<void> {
    try {
      const list = await apiConversations();
      list.sort((a: Conversation, b: Conversation) => {
        return b.updated_at.localeCompare(a.updated_at);
      });
      this.conversations = list;
      if (this.cache !== null && this.me !== null) {
        await this.cache.save<Conversation>(this.me.uid, 'conversations', list);
      }
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async reloadFriends(): Promise<void> {
    try {
      this.friends = await apiFriends();
      if (this.cache !== null && this.me !== null) {
        await this.cache.save<ContactUser>(this.me.uid, 'friends', this.friends);
      }
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async reloadRequests(): Promise<void> {
    try {
      const result = await apiFriendRequests();
      this.requests = result.incoming;
      if (this.cache !== null && this.me !== null) {
        await this.cache.save<FriendRequest>(this.me.uid, 'requests', this.requests);
      }
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async doLogin(): Promise<void> {
    if (this.busy) {
      return;
    }
    this.error = '';
    if (this.account.trim().length === 0 || this.password.length === 0) {
      this.error = '请输入账号和密码';
      return;
    }
    this.busy = true;
    try {
      const result = await apiLogin(this.account.trim(), this.password);
      this.saveSession(result);
      await this.loadInitial();
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.busy = false;
    }
  }

  private async doRegister(): Promise<void> {
    if (this.busy) {
      return;
    }
    this.error = '';
    if (!new RegExp('^[a-zA-Z0-9_]{3,32}$').test(this.account.trim())) {
      this.error = '用户名需为 3-32 位字母、数字或下划线';
      return;
    }
    if (this.password.length < 6) {
      this.error = '密码至少 6 位';
      return;
    }
    if (this.password !== this.confirm) {
      this.error = '两次输入的密码不一致';
      return;
    }
    this.busy = true;
    try {
      const result = await apiRegister(
        this.account.trim(),
        this.password,
        this.nickname.trim().length > 0 ? this.nickname.trim() : this.account.trim()
      );
      this.saveSession(result);
      await this.loadInitial();
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.busy = false;
    }
  }

  private async doLogout(): Promise<void> {
    this.disconnectWs();
    await apiLogout();
    this.clearSession();
  }

  private clearSession(): void {
    const cache = this.cache;
    const uid = this.me === null ? 0 : this.me.uid;
    if (cache !== null && uid > 0) {
      cache.clear(uid);
    }
    this.disconnectWs();
    setToken('');
    this.token = '';
    this.me = null;
    this.conversations = [];
    this.friends = [];
    this.requests = [];
    this.messages = [];
    this.active = null;
    this.error = '';
    this.tab = 0;
    this.account = '';
    this.password = '';
    this.confirm = '';
    AppStorage.setOrCreate('mm_token', '');
    AppStorage.setOrCreate('mm_user', '');
  }

  private async openChat(conversation: Conversation): Promise<void> {
    this.active = conversation;
    this.messages = [];
    this.chatLoading = true;
    this.typing = false;
    try {
      if (this.cache !== null && this.me !== null) {
        this.messages = await this.cache.load<Message>(this.me.uid, 'messages', conversation.id);
      }
      const loaded = await apiMessages(conversation.id);
      this.messages = loaded;
      if (this.cache !== null && this.me !== null) {
        await this.cache.saveMessages<Message>(this.me.uid, conversation.id, loaded);
      }
      const detail = await apiConversation(conversation.id);
      this.active = detail;
      const next: Conversation[] = [];
      for (let i = 0; i < this.conversations.length; i++) {
        const item = this.conversations[i];
        if (item.id === conversation.id) {
          item.unread_count = 0;
        }
        next.push(item);
      }
      this.conversations = next;
      if (loaded.length > 0) {
        await markRead(conversation.id, loaded[loaded.length - 1].id);
      }
      this.scrollBottom();
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.chatLoading = false;
    }
  }

  private closeChat(): void {
    this.active = null;
    this.messages = [];
    this.typing = false;
  }

  private async sendText(): Promise<void> {
    const conversation = this.active;
    if (conversation === null) {
      return;
    }
    const content = this.draft.trim();
    if (content.length === 0 || this.sending) {
      return;
    }
    this.sending = true;
    try {
      const msg = await sendMessage(conversation.id, 'text', content);
      this.draft = '';
      this.upsertMessage(msg);
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.sending = false;
    }
  }

  private async pickImage(forAvatar: boolean): Promise<void> {
    try {
      const options = new picker.PhotoSelectOptions();
      options.MIMEType = picker.PhotoViewMIMETypes.IMAGE_TYPE;
      options.maxSelectNumber = 1;
      const photoPicker = new picker.PhotoViewPicker();
      const result = await photoPicker.select(options);
      if (result.photoUris.length === 0) {
        return;
      }
      const jpeg = await this.readJpeg(result.photoUris[0]);
      const fileName = `image_${Date.now()}.jpg`;
      if (forAvatar) {
        this.avatarBusy = true;
        try {
          const uploaded = await upload(jpeg, fileName, 'image/jpeg');
          this.editAvatar = uploaded.url;
          promptAction.showToast({ message: '头像已上传，点击保存生效' });
        } finally {
          this.avatarBusy = false;
        }
      } else {
        await this.sendImage(jpeg, fileName);
      }
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async sendImage(data: ArrayBuffer, fileName: string): Promise<void> {
    const conversation = this.active;
    if (conversation === null || this.sending) {
      return;
    }
    this.sending = true;
    try {
      const uploaded = await upload(data, fileName, 'image/jpeg');
      const extra: ImageExtra = { name: fileName, size: data.byteLength };
      const msg = await sendMessage(conversation.id, 'image', uploaded.url, extra);
      this.upsertMessage(msg);
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.sending = false;
    }
  }

  private async readJpeg(uri: string): Promise<ArrayBuffer> {
    const file = fs.openSync(uri, fs.OpenMode.READ_ONLY);
    try {
      const stat = fs.statSync(file.fd);
      const raw = new ArrayBuffer(stat.size);
      fs.readSync(file.fd, raw);
      const source = image.createImageSource(raw);
      const pixelMap = await source.createPixelMap();
      const packer = image.createImagePacker();
      const options: image.PackingOption = { format: 'image/jpeg', quality: 85 };
      const jpeg = await packer.packing(pixelMap, options);
      await source.release();
      await pixelMap.release();
      await packer.release();
      return jpeg;
    } finally {
      fs.closeSync(file);
    }
  }

  private sendTyping(): void {
    const conversation = this.active;
    if (this.socket === null || conversation === null) {
      return;
    }
    const now = Date.now();
    if (now - this.lastTypingAt < 2500) {
      return;
    }
    this.lastTypingAt = now;
    const payload: TypingPayload = {
      type: 'typing',
      conversation_id: conversation.id
    };
    this.socket.send(JSON.stringify(payload));
  }

  private upsertMessage(msg: Message): void {
    for (let i = 0; i < this.messages.length; i++) {
      if (this.messages[i].id === msg.id) {
        return;
      }
    }
    const next = this.messages.slice();
    next.push(msg);
    next.sort((a: Message, b: Message) => a.id - b.id);
    this.messages = next;
    if (this.cache !== null && this.me !== null && this.active !== null) {
      this.cache.saveMessages<Message>(this.me.uid, this.active.id, next);
    }
    this.scrollBottom();
  }

  private applyMessage(msg: Message): void {
    const myUid = this.me === null ? 0 : this.me.uid;
    if (this.active !== null && this.active.id === msg.conversation_id) {
      this.upsertMessage(msg);
      if (msg.sender_uid !== myUid) {
        markRead(msg.conversation_id, msg.id);
      }
    }
    let found = false;
    const next: Conversation[] = [];
    for (let i = 0; i < this.conversations.length; i++) {
      const item = this.conversations[i];
      if (item.id === msg.conversation_id) {
        item.last_message = msg;
        item.updated_at = msg.created_at;
        if ((this.active !== null && this.active.id === item.id) || msg.sender_uid === myUid) {
          item.unread_count = 0;
        } else {
          item.unread_count += 1;
        }
        found = true;
      }
      next.push(item);
    }
    next.sort((a: Conversation, b: Conversation) => b.updated_at.localeCompare(a.updated_at));
    this.conversations = next;
    if (this.cache !== null && this.me !== null) {
      this.cache.save<Conversation>(this.me.uid, 'conversations', next);
    }
    if (!found) {
      this.reloadConversations();
    }
  }

  private async startDirect(uid: number): Promise<void> {
    try {
      const conversation = await createDirect(uid);
      this.upsertConversation(conversation);
      await this.openChat(conversation);
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private upsertConversation(conversation: Conversation): void {
    let found = false;
    const next: Conversation[] = [];
    for (let i = 0; i < this.conversations.length; i++) {
      if (this.conversations[i].id === conversation.id) {
        next.push(conversation);
        found = true;
      } else {
        next.push(this.conversations[i]);
      }
    }
    if (!found) {
      next.push(conversation);
    }
    next.sort((a: Conversation, b: Conversation) => b.updated_at.localeCompare(a.updated_at));
    this.conversations = next;
    if (this.cache !== null && this.me !== null) {
      this.cache.save<Conversation>(this.me.uid, 'conversations', next);
    }
  }

  private async doSearch(): Promise<void> {
    const keyword = this.searchQuery.trim();
    if (keyword.length === 0) {
      this.searchResults = [];
      return;
    }
    this.searchBusy = true;
    try {
      const list = await searchUsers(keyword);
      const myUid = this.me === null ? 0 : this.me.uid;
      this.searchResults = list.filter((item: ContactUser) => item.uid !== myUid);
    } catch (e) {
      this.error = (e as Error).message;
    } finally {
      this.searchBusy = false;
    }
  }

  private openSearch(mode: string): void {
    this.searchMode = mode;
    this.searchQuery = '';
    this.searchResults = [];
    this.sentUids = [];
    this.showSearch = true;
  }

  private async handleSearchSelect(user: ContactUser): Promise<void> {
    if (this.searchMode === 'chat') {
      this.showSearch = false;
      await this.startDirect(user.uid);
      return;
    }
    if (this.sentUids.indexOf(user.uid) >= 0) {
      return;
    }
    try {
      await sendFriendRequest(user.uid, '你好，我想加你为好友');
      this.sentUids.push(user.uid);
      promptAction.showToast({ message: '好友申请已发送' });
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async acceptRequest(request: FriendRequest): Promise<void> {
    try {
      await acceptFriendRequest(request.id);
      await this.reloadRequests();
      await this.reloadFriends();
      await this.reloadConversations();
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async rejectRequest(request: FriendRequest): Promise<void> {
    try {
      await rejectFriendRequest(request.id);
      await this.reloadRequests();
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private openEdit(): void {
    if (this.me === null) {
      return;
    }
    this.editNickname = this.me.nickname;
    this.editBio = this.me.bio;
    this.editAvatar = this.me.avatar;
    this.showEdit = true;
  }

  private async saveProfile(): Promise<void> {
    if (this.editNickname.trim().length === 0) {
      this.error = '昵称不能为空';
      return;
    }
    try {
      const updated = await updateProfile(
        this.editNickname.trim(),
        this.editAvatar.trim(),
        this.editBio.trim()
      );
      this.me = updated;
      AppStorage.setOrCreate('mm_user', JSON.stringify(updated));
      this.showEdit = false;
      promptAction.showToast({ message: '资料已更新' });
    } catch (e) {
      this.error = (e as Error).message;
    }
  }

  private async openWallet(): Promise<void> {
    this.showWallet = true;
    this.walletError = '';
    await this.reloadWallet();
  }

  private async reloadWallet(): Promise<void> {
    this.walletLoading = true;
    this.walletError = '';
    try {
      this.wallet = await apiWallet();
      const page: WalletPage = await apiWalletTransactions(1, 20);
      this.walletTx = page.list;
      this.walletTotal = page.total;
      this.walletPage = page.page;
    } catch (e) {
      this.walletError = (e as Error).message;
    } finally {
      this.walletLoading = false;
    }
  }

  private async loadMoreWallet(): Promise<void> {
    if (this.walletTx.length >= this.walletTotal) {
      return;
    }
    this.walletLoading = true;
    try {
      const page: WalletPage = await apiWalletTransactions(this.walletPage + 1, 20);
      this.walletTx = this.walletTx.concat(page.list);
      this.walletTotal = page.total;
      this.walletPage = page.page;
    } catch (e) {
      this.walletError = (e as Error).message;
    } finally {
      this.walletLoading = false;
    }
  }

  private openTransfer(): void {
    this.transferQuery = '';
    this.transferResults = [];
    this.transferUser = null;
    this.transferAmount = '100';
    this.transferRemark = '';
    this.transferPassword = '';
    this.walletError = '';
    this.showTransfer = true;
  }

  private async searchTransferUsers(keyword: string): Promise<void> {
    this.transferQuery = keyword;
    if (keyword.trim().length === 0) {
      this.transferResults = [];
      return;
    }
    try {
      const list = await searchUsers(keyword.trim());
      this.transferResults = list.filter((user: ContactUser) => user.uid !== this.myUid());
    } catch (e) {
      this.walletError = (e as Error).message;
    }
  }

  private async submitTransfer(): Promise<void> {
    if (this.walletBusy) {
      return;
    }
    if (this.transferUser === null) {
      promptAction.showToast({ message: '请选择收款用户' });
      return;
    }
    const amount = Number(this.transferAmount);
    if (!(amount > 0)) {
      promptAction.showToast({ message: '请输入转账数量' });
      return;
    }
    if (!new RegExp('^[0-9]{6}$').test(this.transferPassword)) {
      promptAction.showToast({ message: '交易密码需为 6 位数字' });
      return;
    }
    if (this.wallet === null || !this.wallet.trade_password_set) {
      promptAction.showToast({ message: '请先设置交易密码' });
      return;
    }
    this.walletBusy = true;
    try {
      await apiTransfer(this.transferUser.uid, amount, this.transferPassword, this.transferRemark.trim());
      this.showTransfer = false;
      promptAction.showToast({ message: '转账成功' });
      await this.reloadWallet();
    } catch (e) {
      this.walletError = (e as Error).message;
      promptAction.showToast({ message: this.walletError });
    } finally {
      this.walletBusy = false;
    }
  }

  private openTradePassword(): void {
    this.tradeOld = '';
    this.tradeNew = '';
    this.tradeConfirm = '';
    this.walletError = '';
    this.showTradePassword = true;
  }

  private async submitTradePassword(): Promise<void> {
    if (this.walletBusy) {
      return;
    }
    if (!new RegExp('^[0-9]{6}$').test(this.tradeNew)) {
      promptAction.showToast({ message: '交易密码需为 6 位数字' });
      return;
    }
    if (this.tradeNew !== this.tradeConfirm) {
      promptAction.showToast({ message: '两次输入的交易密码不一致' });
      return;
    }
    const hasPassword = this.wallet !== null && this.wallet.trade_password_set;
    if (hasPassword && !new RegExp('^[0-9]{6}$').test(this.tradeOld)) {
      promptAction.showToast({ message: '请输入原交易密码' });
      return;
    }
    this.walletBusy = true;
    try {
      await apiSetTradePassword(this.tradeNew, hasPassword ? this.tradeOld : '');
      this.showTradePassword = false;
      promptAction.showToast({ message: hasPassword ? '交易密码已修改' : '交易密码已设置' });
      this.wallet = await apiWallet();
    } catch (e) {
      this.walletError = (e as Error).message;
      promptAction.showToast({ message: this.walletError });
    } finally {
      this.walletBusy = false;
    }
  }

  private walletTitle(item: WalletTransaction): string {
    if (item.type === 'welcome') {
      return '新用户赠送';
    }
    if (item.type === 'admin_adjust') {
      return '管理员调整';
    }
    const name = item.counterparty_name !== undefined && item.counterparty_name.length > 0 ?
      item.counterparty_name : '';
    if (item.amount >= 0) {
      return name.length > 0 ? `${name} 转入` : '转入';
    }
    return name.length > 0 ? `转给 ${name}` : '转出';
  }

  private connectWs(): void {
    if (this.token.length === 0 || this.socket !== null) {
      return;
    }
    const socket = webSocket.createWebSocket();
    this.socket = socket;
    socket.on('open', () => {
      this.wsConnected = true;
      this.startHeartbeat();
    });
    socket.on('message', (err: BusinessError, value: string | ArrayBuffer) => {
      if (err) {
        return;
      }
      if (typeof value === 'string') {
        this.handleWs(value);
      }
    });
    socket.on('close', () => {
      this.wsConnected = false;
      this.socket = null;
      this.stopHeartbeat();
      this.scheduleReconnect();
    });
    socket.on('error', () => {
      this.wsConnected = false;
      this.socket = null;
      this.stopHeartbeat();
      this.scheduleReconnect();
    });
    socket.connect(`${WS_URL}?token=${encodeURIComponent(this.token)}`, (err: BusinessError) => {
      if (err) {
        this.wsConnected = false;
        this.socket = null;
        this.scheduleReconnect();
      }
    });
  }

  private disconnectWs(): void {
    this.stopHeartbeat();
    if (this.reconnectId !== -1) {
      clearTimeout(this.reconnectId);
      this.reconnectId = -1;
    }
    if (this.typingTimer !== -1) {
      clearTimeout(this.typingTimer);
      this.typingTimer = -1;
    }
    if (this.socket !== null) {
      this.socket.close();
      this.socket = null;
    }
    this.wsConnected = false;
    this.typing = false;
  }

  private startHeartbeat(): void {
    this.stopHeartbeat();
    this.heartbeatId = setInterval(() => {
      if (this.socket !== null) {
        this.socket.send('{"type":"ping"}');
      }
    }, 30000);
  }

  private stopHeartbeat(): void {
    if (this.heartbeatId !== -1) {
      clearInterval(this.heartbeatId);
      this.heartbeatId = -1;
    }
  }

  private scheduleReconnect(): void {
    if (this.reconnectId !== -1) {
      return;
    }
    this.reconnectId = setTimeout(() => {
      this.reconnectId = -1;
      if (this.token.length > 0) {
        this.connectWs();
      }
    }, 3000);
  }

  private handleWs(text: string): void {
    let envelope: WsEnvelope;
    try {
      envelope = JSON.parse(text) as WsEnvelope;
    } catch (e) {
      return;
    }
    if (envelope.type === 'message' && envelope.data !== undefined) {
      this.applyMessage(envelope.data as Message);
      return;
    }
    if (envelope.type === 'typing' && envelope.data !== undefined) {
      const data = envelope.data as TypingData;
      const myUid = this.me === null ? 0 : this.me.uid;
      if (this.active !== null && data.conversation_id === this.active.id &&
        data.user_uid !== myUid) {
        this.typing = true;
        if (this.typingTimer !== -1) {
          clearTimeout(this.typingTimer);
        }
        this.typingTimer = setTimeout(() => {
          this.typing = false;
          this.typingTimer = -1;
        }, 3500);
      }
      return;
    }
    if (envelope.type === 'friend_request') {
      this.reloadRequests();
      return;
    }
    if (envelope.type === 'friend_accepted') {
      this.reloadFriends();
      this.reloadRequests();
      this.reloadConversations();
      return;
    }
    if (envelope.type === 'conversation' || envelope.type === 'conversation_updated') {
      this.reloadConversations();
    }
  }

  private conversationPreview(conversation: Conversation): string {
    const last = conversation.last_message;
    if (last === undefined) {
      return '还没有消息';
    }
    if (conversation.type === 'group' && last.sender_name !== undefined) {
      return `${last.sender_name}: ${messagePreview(last)}`;
    }
    return messagePreview(last);
  }

  private totalUnread(): number {
    let total = 0;
    for (let i = 0; i < this.conversations.length; i++) {
      total += this.conversations[i].unread_count;
    }
    return total;
  }

  private requestName(request: FriendRequest): string {
    if (request.from_user !== undefined) {
      return displayName(request.from_user);
    }
    return `用户${request.from_uid}`;
  }

  private requestAvatar(request: FriendRequest): string {
    return request.from_user !== undefined ? request.from_user.avatar : '';
  }

  private myName(): string {
    return this.me === null ? '' : displayName(this.me);
  }

  private myAvatar(): string {
    return this.me === null ? '' : this.me.avatar;
  }

  private myUid(): number {
    return this.me === null ? 0 : this.me.uid;
  }

  private myUsername(): string {
    return this.me === null ? '' : this.me.username;
  }

  private myBio(): string {
    if (this.me === null || this.me.bio.length === 0) {
      return '这个人很神秘，什么都没有写。';
    }
    return this.me.bio;
  }

  private myRole(): string {
    return this.me === null ? '' : roleLabel(this.me.role);
  }

  private myGroup(): string {
    return this.me === null ? '' : groupLabel(this.me.user_group);
  }

  private avatarColor(uid: number): string {
    const palette: string[] = [
      '#6366F1', '#8B5CF6', '#0EA5E9', '#10B981', '#F59E0B', '#EC4899', '#14B8A6'
    ];
    return palette[Math.abs(uid) % palette.length];
  }

  private scrollBottom(): void {
    setTimeout(() => {
      this.msgScroller.scrollEdge(Edge.Bottom);
    }, 60);
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      if (this.token.length === 0) {
        this.LoginView()
      } else if (this.active !== null) {
        this.ChatView()
      } else if (this.showWallet) {
        this.WalletView()
      } else {
        this.MainView()
      }
      if (this.showSearch) {
        this.SearchOverlay()
      }
      if (this.showEdit) {
        this.EditOverlay()
      }
      if (this.showTransfer) {
        this.TransferOverlay()
      }
      if (this.showTradePassword) {
        this.TradePasswordOverlay()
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
          Text('让沟通更简单')
            .fontSize(25)
            .fontWeight(FontWeight.Bold)
            .fontColor('#FFFFFF')
            .margin({ top: 20 })
          Text('安全、即时、跨平台的聊天体验')
            .fontSize(13)
            .fontColor('#D9FFFFFF')
            .margin({ top: 7 })
          Column() {
            Row() {
              Row() {
                Text('登录')
                  .fontSize(14)
                  .fontWeight(this.registerMode ? FontWeight.Normal : FontWeight.Medium)
                  .fontColor(this.registerMode ? '#6B7280' : '#4F46E5')
              }
              .layoutWeight(1)
              .height(38)
              .justifyContent(FlexAlign.Center)
              .backgroundColor(this.registerMode ? '#00FFFFFF' : '#FFFFFF')
              .borderRadius(9)
              .onClick(() => {
                this.registerMode = false;
                this.error = '';
              })
              Row() {
                Text('注册')
                  .fontSize(14)
                  .fontWeight(this.registerMode ? FontWeight.Medium : FontWeight.Normal)
                  .fontColor(this.registerMode ? '#4F46E5' : '#6B7280')
              }
              .layoutWeight(1)
              .height(38)
              .justifyContent(FlexAlign.Center)
              .backgroundColor(this.registerMode ? '#FFFFFF' : '#00FFFFFF')
              .borderRadius(9)
              .onClick(() => {
                this.registerMode = true;
                this.error = '';
              })
            }
            .width('100%')
            .padding(4)
            .backgroundColor('#F0F0F7')
            .borderRadius(12)

            Text(this.registerMode ? '创建新账号' : '欢迎回来')
              .width('100%')
              .fontSize(21)
              .fontWeight(FontWeight.Bold)
              .fontColor('#17171F')
              .margin({ top: 22 })
            Text(this.registerMode ? '注册后自动分配连续用户 ID' : '使用用户名或用户 ID 登录')
              .width('100%')
              .fontSize(12)
              .fontColor('#6B7280')
              .margin({ top: 5 })

            if (this.registerMode) {
              TextInput({ placeholder: '昵称', text: this.nickname })
                .height(50)
                .fontSize(14)
                .backgroundColor('#F7F7FB')
                .borderRadius(14)
                .padding({ left: 14, right: 14 })
                .margin({ top: 16 })
                .onChange((value: string) => {
                  this.nickname = value;
                })
            }

            TextInput({ placeholder: this.registerMode ? '用户名' : '账号 / UID', text: this.account })
              .height(50)
              .fontSize(14)
              .backgroundColor('#F7F7FB')
              .borderRadius(14)
              .padding({ left: 14, right: 14 })
              .margin({ top: 12 })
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
            if (this.registerMode) {
              TextInput({ placeholder: '确认密码', text: this.confirm })
                .type(InputType.Password)
                .height(50)
                .fontSize(14)
                .backgroundColor('#F7F7FB')
                .borderRadius(14)
                .padding({ left: 14, right: 14 })
                .margin({ top: 12 })
                .onChange((value: string) => {
                  this.confirm = value;
                })
            }

            if (this.error.length > 0) {
              Text(this.error)
                .width('100%')
                .fontSize(12)
                .fontColor('#DC2626')
                .margin({ top: 12 })
            }

            Button(this.busy ? '请稍候…' : (this.registerMode ? '立即注册' : '进入聊天'))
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
                if (this.registerMode) {
                  this.doRegister();
                } else {
                  this.doLogin();
                }
              })
          }
          .width('100%')
          .padding(22)
          .backgroundColor('#FFFFFF')
          .borderRadius(28)
          .margin({ top: 30 })

          Text('MM · 安全即时通讯')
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
      colors: [['#6366F1', 0.0], ['#A855F7', 1.0]]
    })
  }

  @Builder
  MainView() {
    Column() {
      Column() {
        Row() {
          Column() {
            Text(this.tab === 0 ? '消息' : (this.tab === 1 ? '通讯录' : '我的'))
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
          if (this.tab === 0) {
            Text('+')
              .fontSize(28)
              .fontColor('#FFFFFF')
              .width(42)
              .height(42)
              .textAlign(TextAlign.Center)
              .onClick(() => this.openSearch('chat'))
          } else if (this.tab === 1) {
            Text('+')
              .fontSize(28)
              .fontColor('#FFFFFF')
              .width(42)
              .height(42)
              .textAlign(TextAlign.Center)
              .onClick(() => this.openSearch('friend'))
          } else {
            Text('刷新')
              .fontSize(12)
              .fontColor('#FFFFFF')
              .padding({ left: 10, right: 10, top: 8, bottom: 8 })
              .onClick(() => {
                this.reloadConversations();
                this.reloadFriends();
                this.reloadRequests();
              })
          }
        }
        .width('100%')
        .padding({ left: 20, right: 8, top: 16, bottom: 18 })
      }
      .width('100%')
      .linearGradient({
        angle: 135,
        colors: [['#6366F1', 0.0], ['#A855F7', 1.0]]
      })

      if (this.error.length > 0) {
        this.ErrorBar()
      }

      if (this.tab === 0) {
        this.ConversationsView()
      } else if (this.tab === 1) {
        this.ContactsView()
      } else {
        this.ProfileView()
      }

      Row() {
        this.TabItem(0, '消息', this.totalUnread())
        this.TabItem(1, '通讯录', this.requests.length)
        this.TabItem(2, '我的', 0)
      }
      .width('100%')
      .height(62)
      .backgroundColor('#FFFFFF')
      .border({ width: { top: 0.5 }, color: '#EDEDF4' })
    }
    .width('100%')
    .height('100%')
  }

  private headerSubtitle(): string {
    if (this.tab === 0) {
      const unread = this.totalUnread();
      return unread > 0 ? `${unread} 条未读消息` : '保持联系，随时畅聊';
    }
    if (this.tab === 1) {
      return `${this.friends.length} 位好友 · ${this.requests.length} 条新申请`;
    }
    return '账号与个性资料';
  }

  @Builder
  TabItem(index: number, label: string, badge: number) {
    Column() {
      Stack({ alignContent: Alignment.TopEnd }) {
        Text(index === 0 ? '●' : (index === 1 ? '◉' : '○'))
          .fontSize(20)
          .fontColor(this.tab === index ? '#4F46E5' : '#9CA3AF')
        if (badge > 0) {
          Text(badge > 99 ? '99+' : `${badge}`)
            .fontSize(9)
            .fontColor('#FFFFFF')
            .backgroundColor('#EF4444')
            .borderRadius(8)
            .padding({ left: 5, right: 5, top: 1, bottom: 1 })
            .margin({ left: 14 })
        }
      }
      Text(label)
        .fontSize(11)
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
  ConversationsView() {
    if (this.conversations.length === 0) {
      this.EmptyView('还没有会话', '点击右上角 + 搜索用户开始聊天')
    } else {
      List() {
        ForEach(this.conversations, (item: Conversation) => {
          ListItem() {
            this.ConversationRow(item)
          }
        }, (item: Conversation) => item.id.toString())
      }
      .layoutWeight(1)
      .width('100%')
      .divider({ strokeWidth: 0.5, color: '#EDEDF4', startMargin: 78, endMargin: 16 })
    }
  }

  @Builder
  ConversationRow(conversation: Conversation) {
    Row() {
      this.Avatar(
        conversationTitle(conversation),
        conversationAvatar(conversation),
        conversation.peer !== undefined ? conversation.peer.uid : 0,
        52,
        conversationOnline(conversation)
      )
      Column() {
        Row() {
          Text(conversationTitle(conversation))
            .fontSize(15)
            .fontWeight(FontWeight.Medium)
            .fontColor('#17171F')
            .layoutWeight(1)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
          Text(formatListTime(conversation.last_message !== undefined ?
            conversation.last_message.created_at : conversation.updated_at))
            .fontSize(10)
            .fontColor('#8A8A99')
        }
        .width('100%')
        Row() {
          Text(this.conversationPreview(conversation))
            .fontSize(12)
            .fontColor('#6B7280')
            .layoutWeight(1)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
          if (conversation.unread_count > 0) {
            Text(conversation.unread_count > 99 ? '99+' : `${conversation.unread_count}`)
              .fontSize(9)
              .fontColor('#FFFFFF')
              .backgroundColor('#4F46E5')
              .borderRadius(9)
              .padding({ left: 6, right: 6, top: 2, bottom: 2 })
              .margin({ left: 6 })
          }
        }
        .width('100%')
        .margin({ top: 5 })
      }
      .layoutWeight(1)
      .alignItems(HorizontalAlign.Start)
      .margin({ left: 12 })
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 12, bottom: 12 })
    .onClick(() => {
      this.openChat(conversation);
    })
  }

  @Builder
  ContactsView() {
    List() {
      if (this.requests.length > 0) {
        ListItem() {
          Text(`新的朋友 · ${this.requests.length}`)
            .fontSize(13)
            .fontWeight(FontWeight.Medium)
            .fontColor('#17171F')
            .width('100%')
            .padding({ left: 18, right: 18, top: 12, bottom: 6 })
        }
        ForEach(this.requests, (request: FriendRequest) => {
          ListItem() {
            this.RequestRow(request)
          }
        }, (request: FriendRequest) => `req-${request.id}`)
      }
      ListItem() {
        Text(`好友 · ${this.friends.length}`)
          .fontSize(13)
          .fontWeight(FontWeight.Medium)
          .fontColor('#17171F')
          .width('100%')
          .padding({ left: 18, right: 18, top: 12, bottom: 6 })
      }
      if (this.friends.length === 0) {
        ListItem() {
          this.EmptyView('还没有好友', '点击右上角 + 搜索并添加好友')
        }
      } else {
        ForEach(this.friends, (friend: ContactUser) => {
          ListItem() {
            this.FriendRow(friend)
          }
        }, (friend: ContactUser) => `friend-${friend.uid}`)
      }
    }
    .layoutWeight(1)
    .width('100%')
    .divider({ strokeWidth: 0.5, color: '#EDEDF4', startMargin: 74, endMargin: 16 })
  }

  @Builder
  RequestRow(request: FriendRequest) {
    Row() {
      this.Avatar(
        this.requestName(request),
        this.requestAvatar(request),
        request.from_uid,
        44,
        false
      )
      Column() {
        Text(this.requestName(request))
          .fontSize(14)
          .fontWeight(FontWeight.Medium)
          .fontColor('#17171F')
        Text(request.message.length > 0 ? request.message : '请求添加你为好友')
          .fontSize(11)
          .fontColor('#6B7280')
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .margin({ top: 2 })
      }
      .layoutWeight(1)
      .alignItems(HorizontalAlign.Start)
      .margin({ left: 10 })
      Button('拒绝')
        .height(30)
        .fontSize(11)
        .fontColor('#6B7280')
        .backgroundColor('#F0F0F7')
        .borderRadius(8)
        .onClick(() => this.rejectRequest(request))
      Button('接受')
        .height(30)
        .fontSize(11)
        .fontColor('#FFFFFF')
        .backgroundColor('#4F46E5')
        .borderRadius(8)
        .margin({ left: 6 })
        .onClick(() => this.acceptRequest(request))
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 9, bottom: 9 })
  }

  @Builder
  FriendRow(friend: ContactUser) {
    Row() {
      this.Avatar(
        friend.nickname.length > 0 ? friend.nickname : friend.username,
        friend.avatar,
        friend.uid,
        46,
        friend.online
      )
      Column() {
        Text(friend.nickname.length > 0 ? friend.nickname : friend.username)
          .fontSize(14)
          .fontWeight(FontWeight.Medium)
          .fontColor('#17171F')
        Text(friend.bio.length > 0 ? friend.bio : `UID ${friend.uid}`)
          .fontSize(11)
          .fontColor('#6B7280')
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .margin({ top: 2 })
      }
      .layoutWeight(1)
      .alignItems(HorizontalAlign.Start)
      .margin({ left: 12 })
      Text('聊天')
        .fontSize(11)
        .fontColor('#4F46E5')
        .padding({ left: 12, right: 12, top: 6, bottom: 6 })
        .backgroundColor('#EEF0FF')
        .borderRadius(9)
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 10, bottom: 10 })
    .onClick(() => {
      this.startDirect(friend.uid);
    })
  }

  @Builder
  ProfileView() {
    Scroll() {
      Column() {
        Column() {
          Row() {
            this.Avatar(this.myName(), this.myAvatar(), this.myUid(), 74, false)
            Column() {
              Text(this.myName())
                .fontSize(20)
                .fontWeight(FontWeight.Bold)
                .fontColor('#17171F')
              Text(`@${this.myUsername()} · UID ${this.myUid()}`)
                .fontSize(11)
                .fontColor('#6B7280')
                .margin({ top: 3 })
              Row() {
                Text(this.myRole())
                  .fontSize(10)
                  .fontColor('#4F46E5')
                  .backgroundColor('#EEF0FF')
                  .borderRadius(9)
                  .padding({ left: 8, right: 8, top: 3, bottom: 3 })
                Text(this.myGroup())
                  .fontSize(10)
                  .fontColor('#8B5CF6')
                  .backgroundColor('#F3E8FF')
                  .borderRadius(9)
                  .padding({ left: 8, right: 8, top: 3, bottom: 3 })
                  .margin({ left: 6 })
              }
              .margin({ top: 8 })
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)
            .margin({ left: 16 })
          }
          .width('100%')
          Text(this.myBio())
            .width('100%')
            .fontSize(12)
            .fontColor('#6B7280')
            .margin({ top: 14 })
          Button('编辑资料')
            .width('100%')
            .height(42)
            .fontSize(13)
            .fontColor('#FFFFFF')
            .backgroundColor('#4F46E5')
            .borderRadius(12)
            .margin({ top: 16 })
            .onClick(() => this.openEdit())
        }
        .width('100%')
        .padding(20)
        .backgroundColor('#FFFFFF')
        .borderRadius(24)
        .margin({ left: 16, right: 16, top: 16 })

        Column() {
          Row() {
            Text('M豆钱包').fontSize(14).fontColor('#17171F').layoutWeight(1)
            Text(this.wallet !== null ? `${this.wallet.balance} M豆` : '余额与转账')
              .fontSize(11)
              .fontColor('#B45309')
          }
          .width('100%')
          .padding({ left: 16, right: 16, top: 16, bottom: 16 })
          .onClick(() => this.openWallet())
          Divider().color('#EDEDF4')
          Row() {
            Text('刷新数据').fontSize(14).fontColor('#17171F').layoutWeight(1)
            Text('重新加载会话与好友').fontSize(11).fontColor('#9CA3AF')
          }
          .width('100%')
          .padding({ left: 16, right: 16, top: 16, bottom: 16 })
          .onClick(() => {
            this.reloadConversations();
            this.reloadFriends();
            this.reloadRequests();
          })
          Divider().color('#EDEDF4')
          Row() {
            Text('退出登录').fontSize(14).fontColor('#DC2626').layoutWeight(1)
            Text('退出当前账号').fontSize(11).fontColor('#9CA3AF')
          }
          .width('100%')
          .padding({ left: 16, right: 16, top: 16, bottom: 16 })
          .onClick(() => this.doLogout())
        }
        .width('100%')
        .backgroundColor('#FFFFFF')
        .borderRadius(20)
        .margin({ left: 16, right: 16, top: 16 })

        Text('MM · 安全即时通讯')
          .width('100%')
          .textAlign(TextAlign.Center)
          .fontSize(11)
          .fontColor('#9CA3AF')
          .margin({ top: 24, bottom: 24 })
      }
      .width('100%')
    }
    .layoutWeight(1)
    .width('100%')
    .scrollBar(BarState.Off)
  }

  @Builder
  ChatView() {
    Column() {
      Row() {
        Text('‹')
          .fontSize(34)
          .fontColor('#FFFFFF')
          .width(38)
          .height(42)
          .textAlign(TextAlign.Center)
          .onClick(() => this.closeChat())
        if (this.active !== null) {
          this.Avatar(
            conversationTitle(this.active),
            conversationAvatar(this.active),
            this.active.peer !== undefined ? this.active.peer.uid : 0,
            36,
            conversationOnline(this.active)
          )
          Column() {
            Text(conversationTitle(this.active))
              .fontSize(16)
              .fontWeight(FontWeight.Medium)
              .fontColor('#FFFFFF')
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
            Text(this.typing ? '对方正在输入…' : (this.active.type === 'group' ?
              `${this.active.member_count} 位成员` : (conversationOnline(this.active) ? '在线' : '离线')))
              .fontSize(11)
              .fontColor('#C7FFFFFF')
              .margin({ top: 2 })
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Start)
          .margin({ left: 10 })
        }
      }
      .width('100%')
      .padding({ left: 4, right: 12, top: 10, bottom: 12 })
      .linearGradient({
        angle: 135,
        colors: [['#6366F1', 0.0], ['#A855F7', 1.0]]
      })

      if (this.error.length > 0) {
        this.ErrorBar()
      }

      Stack() {
        if (this.chatLoading) {
          LoadingProgress()
            .width(34)
            .height(34)
            .color('#4F46E5')
        } else if (this.messages.length === 0) {
          this.EmptyView('开始聊天吧', '发送第一条消息，打破沉默')
        } else {
          List({ scroller: this.msgScroller }) {
            ForEach(this.messages, (message: Message) => {
              ListItem() {
                this.MessageRow(message)
              }
            }, (message: Message) => message.id.toString())
          }
          .width('100%')
          .height('100%')
          .padding({ left: 12, right: 12, top: 10, bottom: 10 })
          .scrollBar(BarState.Off)
        }
      }
      .layoutWeight(1)
      .width('100%')

      Row() {
        Text('相册')
          .fontSize(12)
          .fontColor('#4F46E5')
          .padding({ left: 10, right: 10, top: 8, bottom: 8 })
          .backgroundColor('#EEF0FF')
          .borderRadius(10)
          .margin({ right: 8 })
          .opacity(this.sending ? 0.5 : 1)
          .onClick(() => {
            if (!this.sending) {
              this.pickImage(false);
            }
          })
        TextInput({ placeholder: '发消息…', text: this.draft })
          .layoutWeight(1)
          .height(44)
          .fontSize(14)
          .backgroundColor('#F0F0F7')
          .borderRadius(22)
          .padding({ left: 16, right: 16 })
          .onChange((value: string) => {
            this.draft = value;
            this.sendTyping();
          })
          .onSubmit(() => {
            this.sendText();
          })
        Button(this.sending ? '…' : '发送')
          .height(42)
          .fontSize(13)
          .fontColor('#FFFFFF')
          .backgroundColor(this.draft.trim().length > 0 ? '#4F46E5' : '#C7C7D1')
          .borderRadius(21)
          .margin({ left: 8 })
          .enabled(this.draft.trim().length > 0 && !this.sending)
          .onClick(() => this.sendText())
      }
      .width('100%')
      .padding({ left: 12, right: 12, top: 8, bottom: 10 })
      .backgroundColor('#FFFFFF')
    }
    .width('100%')
    .height('100%')
  }

  @Builder
  MessageRow(message: Message) {
    Row() {
      if (this.me === null || message.sender_uid !== this.me.uid) {
        this.Avatar(
          message.sender_name !== undefined ? message.sender_name : `用户${message.sender_uid}`,
          message.sender_avatar,
          message.sender_uid,
          34,
          false
        )
        Column() {
          if (this.active !== null && this.active.type === 'group' &&
            message.sender_name !== undefined) {
            Text(message.sender_name)
              .fontSize(10)
              .fontColor('#8A8A99')
              .margin({ left: 4, bottom: 3 })
          }
          if (message.type === 'image') {
            Image(absoluteUrl(message.content))
              .width(200)
              .height(150)
              .objectFit(ImageFit.Cover)
              .borderRadius(14)
          } else {
            Text(message.content)
              .fontSize(14)
              .fontColor('#17171F')
              .lineHeight(20)
              .padding({ left: 13, right: 13, top: 9, bottom: 9 })
              .backgroundColor('#FFFFFF')
              .borderRadius(16)
          }
          Text(formatMessageTime(message.created_at))
            .fontSize(9)
            .fontColor('#9CA3AF')
            .margin({ left: 4, top: 3 })
        }
        .alignItems(HorizontalAlign.Start)
        .margin({ left: 8 })
      } else {
        Column() {
          if (message.type === 'image') {
            Image(absoluteUrl(message.content))
              .width(200)
              .height(150)
              .objectFit(ImageFit.Cover)
              .borderRadius(14)
          } else {
            Text(message.content)
              .fontSize(14)
              .fontColor('#FFFFFF')
              .lineHeight(20)
              .padding({ left: 13, right: 13, top: 9, bottom: 9 })
              .backgroundColor('#4F46E5')
              .borderRadius(16)
          }
          Text(formatMessageTime(message.created_at))
            .fontSize(9)
            .fontColor('#9CA3AF')
            .margin({ right: 4, top: 3 })
        }
        .alignItems(HorizontalAlign.End)
        this.Avatar(
          message.sender_name !== undefined ? message.sender_name : this.myName(),
          message.sender_avatar !== undefined ? message.sender_avatar : this.myAvatar(),
          message.sender_uid,
          34,
          false
        )
        .margin({ left: 8 })
      }
    }
    .width('100%')
    .justifyContent(this.me !== null && message.sender_uid === this.me.uid ?
      FlexAlign.End : FlexAlign.Start)
    .margin({ bottom: 10 })
  }

  @Builder
  Avatar(name: string, avatar: string, uid: number, size: number, online: boolean) {
    Stack({ alignContent: Alignment.BottomEnd }) {
      if (avatar.length > 0) {
        Image(absoluteUrl(avatar))
          .width(size)
          .height(size)
          .borderRadius(size / 2)
          .objectFit(ImageFit.Cover)
      } else {
        Text(name.length > 0 ? name.substring(0, 1).toUpperCase() : '?')
          .width(size)
          .height(size)
          .borderRadius(size / 2)
          .backgroundColor(this.avatarColor(uid))
          .fontColor('#FFFFFF')
          .fontSize(size * 0.4)
          .fontWeight(FontWeight.Medium)
          .textAlign(TextAlign.Center)
      }
      if (online) {
        Text('')
          .width(size * 0.26)
          .height(size * 0.26)
          .borderRadius(size * 0.13)
          .backgroundColor('#22C55E')
          .border({ width: 2, color: '#FFFFFF' })
          .margin({ right: 1, bottom: 1 })
      }
    }
    .width(size)
    .height(size)
  }

  @Builder
  EmptyView(title: string, subtitle: string) {
    Column() {
      Text('MM')
        .fontSize(22)
        .fontWeight(FontWeight.Bold)
        .fontColor('#4F46E5')
        .width(76)
        .height(76)
        .borderRadius(38)
        .backgroundColor('#EEF0FF')
        .textAlign(TextAlign.Center)
      Text(title)
        .fontSize(16)
        .fontWeight(FontWeight.Medium)
        .fontColor('#17171F')
        .margin({ top: 16 })
      Text(subtitle)
        .fontSize(12)
        .fontColor('#6B7280')
        .textAlign(TextAlign.Center)
        .margin({ top: 6 })
    }
    .width('100%')
    .padding({ top: 60, bottom: 60, left: 32, right: 32 })
    .justifyContent(FlexAlign.Center)
  }

  @Builder
  ErrorBar() {
    Row() {
      Text(this.error)
        .fontSize(12)
        .fontColor('#B91C1C')
        .layoutWeight(1)
      Text('×')
        .fontSize(18)
        .fontColor('#B91C1C')
        .width(28)
        .textAlign(TextAlign.Center)
        .onClick(() => {
          this.error = '';
        })
    }
    .width('100%')
    .padding({ left: 14, right: 8, top: 8, bottom: 8 })
    .backgroundColor('#FEE2E2')
    .borderRadius(10)
    .margin({ left: 16, right: 16, top: 8 })
  }

  @Builder
  SearchOverlay() {
    Stack({ alignContent: Alignment.Center }) {
      Column() {
      }
      .width('100%')
      .height('100%')
      .backgroundColor('#66000000')
      .onClick(() => {
        this.showSearch = false;
      })
      Column() {
        Row() {
          Text(this.searchMode === 'chat' ? '发起聊天' : '添加好友')
            .fontSize(18)
            .fontWeight(FontWeight.Bold)
            .fontColor('#17171F')
            .layoutWeight(1)
          Text('关闭')
            .fontSize(12)
            .fontColor('#6B7280')
            .onClick(() => {
              this.showSearch = false;
            })
        }
        .width('100%')
        Row() {
          TextInput({ placeholder: '用户名 / 昵称 / UID', text: this.searchQuery })
            .layoutWeight(1)
            .height(44)
            .fontSize(13)
            .backgroundColor('#F7F7FB')
            .borderRadius(12)
            .padding({ left: 14, right: 14 })
            .onChange((value: string) => {
              this.searchQuery = value;
            })
            .onSubmit(() => {
              this.doSearch();
            })
          Button('搜索')
            .height(42)
            .fontSize(12)
            .fontColor('#FFFFFF')
            .backgroundColor('#4F46E5')
            .borderRadius(11)
            .margin({ left: 8 })
            .onClick(() => this.doSearch())
        }
        .width('100%')
        .margin({ top: 14 })
        if (this.searchBusy) {
          LoadingProgress()
            .width(24)
            .height(24)
            .color('#4F46E5')
            .margin({ top: 12 })
        }
        if (this.searchResults.length === 0 && this.searchQuery.trim().length > 0 && !this.searchBusy) {
          Text('未找到匹配的用户')
            .fontSize(12)
            .fontColor('#6B7280')
            .margin({ top: 20 })
        }
        List() {
          ForEach(this.searchResults, (user: ContactUser) => {
            ListItem() {
              Row() {
                this.Avatar(
                  user.nickname.length > 0 ? user.nickname : user.username,
                  user.avatar,
                  user.uid,
                  42,
                  user.online
                )
                Column() {
                  Text(user.nickname.length > 0 ? user.nickname : user.username)
                    .fontSize(14)
                    .fontWeight(FontWeight.Medium)
                    .fontColor('#17171F')
                  Text(`UID ${user.uid} · @${user.username}`)
                    .fontSize(10)
                    .fontColor('#6B7280')
                    .margin({ top: 2 })
                }
                .layoutWeight(1)
                .alignItems(HorizontalAlign.Start)
                .margin({ left: 10 })
                Button(this.searchMode === 'friend' && this.sentUids.indexOf(user.uid) >= 0 ?
                  '已发送' : (this.searchMode === 'chat' ? '发消息' : '添加'))
                  .height(32)
                  .fontSize(11)
                  .fontColor('#FFFFFF')
                  .backgroundColor(this.searchMode === 'friend' &&
                  this.sentUids.indexOf(user.uid) >= 0 ? '#C7C7D1' : '#4F46E5')
                  .borderRadius(9)
                  .enabled(!(this.searchMode === 'friend' && this.sentUids.indexOf(user.uid) >= 0))
                  .onClick(() => this.handleSearchSelect(user))
              }
              .width('100%')
              .padding({ top: 9, bottom: 9 })
            }
          }, (user: ContactUser) => `search-${user.uid}`)
        }
        .layoutWeight(1)
        .width('100%')
        .margin({ top: 8 })
      }
      .width('90%')
      .height('72%')
      .padding(20)
      .backgroundColor('#FFFFFF')
      .borderRadius(24)
    }
    .width('100%')
    .height('100%')
  }

  @Builder
  EditOverlay() {
    Stack({ alignContent: Alignment.Center }) {
      Column() {
      }
      .width('100%')
      .height('100%')
      .backgroundColor('#66000000')
      .onClick(() => {
        this.showEdit = false;
      })
      Column() {
        Text('编辑资料')
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor('#17171F')
          .width('100%')
        Row() {
          this.Avatar(this.editNickname.length > 0 ? this.editNickname : this.myName(),
            this.editAvatar, this.myUid(), 64, false)
          Text('头像地址')
            .fontSize(12)
            .fontColor('#6B7280')
            .margin({ left: 14 })
        }
        .width('100%')
        .margin({ top: 16 })
        Button(this.avatarBusy ? '上传中…' : '从相册选择头像')
          .width('100%')
          .height(40)
          .fontSize(12)
          .fontColor('#4F46E5')
          .backgroundColor('#EEF0FF')
          .borderRadius(10)
          .enabled(!this.avatarBusy)
          .margin({ top: 10 })
          .onClick(() => this.pickImage(true))
        TextInput({ placeholder: '头像 URL（可粘贴 /uploads/...）', text: this.editAvatar })
          .height(46)
          .fontSize(13)
          .backgroundColor('#F7F7FB')
          .borderRadius(12)
          .padding({ left: 14, right: 14 })
          .margin({ top: 10 })
          .onChange((value: string) => {
            this.editAvatar = value;
          })
        TextInput({ placeholder: '昵称', text: this.editNickname })
          .height(46)
          .fontSize(13)
          .backgroundColor('#F7F7FB')
          .borderRadius(12)
          .padding({ left: 14, right: 14 })
          .margin({ top: 10 })
          .onChange((value: string) => {
            this.editNickname = value;
          })
        TextInput({ placeholder: '个性签名', text: this.editBio })
          .height(72)
          .fontSize(13)
          .backgroundColor('#F7F7FB')
          .borderRadius(12)
          .padding({ left: 14, right: 14 })
          .margin({ top: 10 })
          .onChange((value: string) => {
            this.editBio = value;
          })
        Row() {
          Button('取消')
            .layoutWeight(1)
            .height(44)
            .fontSize(13)
            .fontColor('#6B7280')
            .backgroundColor('#F0F0F7')
            .borderRadius(12)
            .onClick(() => {
              this.showEdit = false;
            })
          Button('保存')
            .layoutWeight(1)
            .height(44)
            .fontSize(13)
            .fontColor('#FFFFFF')
            .backgroundColor('#4F46E5')
            .borderRadius(12)
            .margin({ left: 10 })
            .onClick(() => this.saveProfile())
        }
        .width('100%')
        .margin({ top: 18 })
      }
      .width('90%')
      .padding(22)
      .backgroundColor('#FFFFFF')
      .borderRadius(24)
    }
    .width('100%')
    .height('100%')
  }
  @Builder
  WalletView() {
    Column() {
      Row() {
        Text('‹')
          .fontSize(34)
          .fontColor('#FFFFFF')
          .width(38)
          .height(42)
          .textAlign(TextAlign.Center)
          .onClick(() => {
            this.showWallet = false;
          })
        Text('M豆钱包')
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor('#FFFFFF')
          .layoutWeight(1)
        Text(this.walletLoading ? '刷新中…' : '刷新')
          .fontSize(12)
          .fontColor('#FFFFFF')
          .padding({ left: 10, right: 10, top: 8, bottom: 8 })
          .onClick(() => this.reloadWallet())
      }
      .width('100%')
      .padding({ left: 4, right: 12, top: 10, bottom: 12 })
      .linearGradient({
        angle: 135,
        colors: [['#6366F1', 0.0], ['#A855F7', 1.0]]
      })

      if (this.walletError.length > 0) {
        Text(this.walletError)
          .fontSize(12)
          .fontColor('#B91C1C')
          .backgroundColor('#FEE2E2')
          .borderRadius(10)
          .padding(10)
          .margin({ left: 16, right: 16, top: 10 })
          .width('100%')
      }

      Scroll() {
        Column() {
          Column() {
            Row() {
              Text('我的 M豆')
                .fontSize(13)
                .fontColor('#D9FFFFFF')
                .layoutWeight(1)
              Text(this.wallet !== null && this.wallet.trade_password_set ? '交易密码已设置' : '未设置交易密码')
                .fontSize(10)
                .fontColor('#FFFFFF')
                .backgroundColor('#33FFFFFF')
                .borderRadius(9)
                .padding({ left: 9, right: 9, top: 3, bottom: 3 })
            }
            .width('100%')
            Text(`${this.wallet === null ? 0 : this.wallet.balance}`)
              .fontSize(42)
              .fontWeight(FontWeight.Bold)
              .fontColor('#FFFFFF')
              .margin({ top: 6 })
            Text('M豆')
              .fontSize(13)
              .fontColor('#D9FFFFFF')
            Row() {
              Button('转账')
                .height(36)
                .fontSize(12)
                .fontColor('#4F46E5')
                .backgroundColor('#FFFFFF')
                .borderRadius(11)
                .onClick(() => this.openTransfer())
              Button(this.wallet !== null && this.wallet.trade_password_set ? '修改交易密码' : '设置交易密码')
                .height(36)
                .fontSize(12)
                .fontColor('#FFFFFF')
                .backgroundColor('#33FFFFFF')
                .borderRadius(11)
                .margin({ left: 8 })
                .onClick(() => this.openTradePassword())
            }
            .margin({ top: 16 })
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)
          .padding(22)
          .borderRadius(24)
          .margin({ left: 16, right: 16, top: 16 })
          .linearGradient({
            angle: 135,
            colors: [['#4F46E5', 0.0], ['#7C3AED', 0.55], ['#C026D3', 1.0]]
          })

          Row() {
            Text('账单明细')
              .fontSize(15)
              .fontWeight(FontWeight.Bold)
              .fontColor('#17171F')
              .layoutWeight(1)
            Text(`${this.walletTotal} 条`)
              .fontSize(11)
              .fontColor('#9CA3AF')
          }
          .width('100%')
          .padding({ left: 20, right: 20, top: 18, bottom: 8 })

          if (this.walletTx.length === 0) {
            Text(this.walletLoading ? '正在加载账单…' : '暂无账单记录')
              .fontSize(12)
              .fontColor('#9CA3AF')
              .width('100%')
              .textAlign(TextAlign.Center)
              .padding({ top: 40, bottom: 40 })
          } else {
            ForEach(this.walletTx, (item: WalletTransaction) => {
              Row() {
                Text(item.amount >= 0 ? '↓' : '↑')
                  .fontSize(18)
                  .fontColor(item.amount >= 0 ? '#059669' : '#DC2626')
                  .width(42)
                  .height(42)
                  .textAlign(TextAlign.Center)
                  .backgroundColor(item.amount >= 0 ? '#ECFDF5' : '#FEF2F2')
                  .borderRadius(14)
                Column() {
                  Text(this.walletTitle(item))
                    .fontSize(13)
                    .fontWeight(FontWeight.Medium)
                    .fontColor('#17171F')
                  Text(item.remark.length > 0 ? item.remark : (item.type === 'welcome' ?
                    '新用户赠送' : (item.type === 'admin_adjust' ? '管理员调整' : 'M豆转账')))
                    .fontSize(11)
                    .fontColor('#6B7280')
                    .maxLines(1)
                    .textOverflow({ overflow: TextOverflow.Ellipsis })
                  Text(`${formatMessageTime(item.created_at)} · 余额 ${item.balance_after}`)
                    .fontSize(10)
                    .fontColor('#9CA3AF')
                }
                .layoutWeight(1)
                .alignItems(HorizontalAlign.Start)
                .margin({ left: 10 })
                Text(`${item.amount >= 0 ? '+' : '-'}${Math.abs(item.amount)}`)
                  .fontSize(15)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(item.amount >= 0 ? '#059669' : '#DC2626')
              }
              .width('100%')
              .padding({ left: 16, right: 16, top: 10, bottom: 10 })
              .backgroundColor('#FFFFFF')
              .borderRadius(14)
              .margin({ left: 16, right: 16, top: 6 })
            }, (item: WalletTransaction) => item.id.toString())
            if (this.walletTx.length < this.walletTotal) {
              Text(this.walletLoading ? '加载中…' : '加载更多')
                .fontSize(12)
                .fontColor('#4F46E5')
                .width('100%')
                .textAlign(TextAlign.Center)
                .padding({ top: 14, bottom: 14 })
                .onClick(() => this.loadMoreWallet())
            }
          }
          Text('MM · M豆为站内虚拟积分，不可兑换现金')
            .fontSize(10)
            .fontColor('#9CA3AF')
            .width('100%')
            .textAlign(TextAlign.Center)
            .margin({ top: 22, bottom: 26 })
        }
        .width('100%')
      }
      .layoutWeight(1)
      .width('100%')
      .scrollBar(BarState.Off)
    }
    .width('100%')
    .height('100%')
  }

  @Builder
  TransferOverlay() {
    Stack({ alignContent: Alignment.Center }) {
      Column() {
      }
      .width('100%')
      .height('100%')
      .backgroundColor('#66000000')
      .onClick(() => {
        if (!this.walletBusy) {
          this.showTransfer = false;
        }
      })
      Column() {
        Text('M豆转账')
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor('#17171F')
          .width('100%')
        if (this.transferUser === null) {
          TextInput({ placeholder: '搜索用户名 / 昵称 / UID', text: this.transferQuery })
            .height(46)
            .fontSize(13)
            .backgroundColor('#F7F7FB')
            .borderRadius(12)
            .padding({ left: 14, right: 14 })
            .margin({ top: 14 })
            .onChange((value: string) => this.searchTransferUsers(value))
          if (this.transferResults.length === 0 && this.transferQuery.trim().length > 0) {
            Text('未找到用户')
              .fontSize(11)
              .fontColor('#9CA3AF')
              .margin({ top: 8 })
          }
          Scroll() {
            Column() {
              ForEach(this.transferResults, (user: ContactUser) => {
                Row() {
                  this.Avatar(displayName(user), user.avatar, user.uid, 38, false)
                  Column() {
                    Text(displayName(user))
                      .fontSize(13)
                      .fontWeight(FontWeight.Medium)
                      .fontColor('#17171F')
                    Text(`UID ${user.uid} · @${user.username}`)
                      .fontSize(10)
                      .fontColor('#9CA3AF')
                  }
                  .layoutWeight(1)
                  .alignItems(HorizontalAlign.Start)
                  .margin({ left: 10 })
                  Text('选择')
                    .fontSize(11)
                    .fontColor('#4F46E5')
                }
                .width('100%')
                .padding({ top: 8, bottom: 8 })
                .onClick(() => {
                  this.transferUser = user;
                  this.transferResults = [];
                })
              }, (user: ContactUser) => `transfer-${user.uid}`)
            }
            .width('100%')
          }
          .height(220)
          .margin({ top: 6 })
          .scrollBar(BarState.Off)
        } else {
          Row() {
            this.Avatar(displayName(this.transferUser), this.transferUser.avatar,
              this.transferUser.uid, 42, false)
            Column() {
              Text(displayName(this.transferUser))
                .fontSize(14)
                .fontWeight(FontWeight.Medium)
                .fontColor('#17171F')
              Text(`UID ${this.transferUser.uid} · @${this.transferUser.username}`)
                .fontSize(10)
                .fontColor('#9CA3AF')
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)
            .margin({ left: 10 })
            Text('更换')
              .fontSize(11)
              .fontColor('#4F46E5')
              .onClick(() => {
                this.transferUser = null;
              })
          }
          .width('100%')
          .margin({ top: 14 })
          TextInput({ placeholder: '转账数量（M豆）', text: this.transferAmount })
            .height(46)
            .fontSize(13)
            .type(InputType.Number)
            .backgroundColor('#F7F7FB')
            .borderRadius(12)
            .padding({ left: 14, right: 14 })
            .margin({ top: 10 })
            .onChange((value: string) => {
              this.transferAmount = value;
            })
          TextInput({ placeholder: '备注（选填）', text: this.transferRemark })
            .height(46)
            .fontSize(13)
            .backgroundColor('#F7F7FB')
            .borderRadius(12)
            .padding({ left: 14, right: 14 })
            .margin({ top: 10 })
            .onChange((value: string) => {
              this.transferRemark = value;
            })
          TextInput({ placeholder: '交易密码（6 位数字）', text: this.transferPassword })
            .height(46)
            .fontSize(13)
            .type(InputType.Password)
            .maxLength(6)
            .backgroundColor('#F7F7FB')
            .borderRadius(12)
            .padding({ left: 14, right: 14 })
            .margin({ top: 10 })
            .onChange((value: string) => {
              this.transferPassword = value;
            })
          if (this.wallet !== null && !this.wallet.trade_password_set) {
            Text('还没有设置交易密码，请先设置。')
              .fontSize(11)
              .fontColor('#DC2626')
              .margin({ top: 6 })
          }
        }
        Row() {
          Button('取消')
            .layoutWeight(1)
            .height(44)
            .fontSize(13)
            .fontColor('#6B7280')
            .backgroundColor('#F0F0F7')
            .borderRadius(12)
            .onClick(() => {
              this.showTransfer = false;
            })
          Button(this.walletBusy ? '处理中…' : '确认转账')
            .layoutWeight(1)
            .height(44)
            .fontSize(13)
            .fontColor('#FFFFFF')
            .backgroundColor('#4F46E5')
            .borderRadius(12)
            .margin({ left: 10 })
            .enabled(!this.walletBusy)
            .onClick(() => this.submitTransfer())
        }
        .width('100%')
        .margin({ top: 18 })
      }
      .width('90%')
      .padding(22)
      .backgroundColor('#FFFFFF')
      .borderRadius(24)
    }
    .width('100%')
    .height('100%')
  }

  @Builder
  TradePasswordOverlay() {
    Stack({ alignContent: Alignment.Center }) {
      Column() {
      }
      .width('100%')
      .height('100%')
      .backgroundColor('#66000000')
      .onClick(() => {
        if (!this.walletBusy) {
          this.showTradePassword = false;
        }
      })
      Column() {
        Text(this.wallet !== null && this.wallet.trade_password_set ? '修改交易密码' : '设置交易密码')
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor('#17171F')
          .width('100%')
        Text('交易密码为 6 位数字，用于转账等资金操作。')
          .fontSize(11)
          .fontColor('#6B7280')
          .margin({ top: 8 })
        if (this.wallet !== null && this.wallet.trade_password_set) {
          TextInput({ placeholder: '原交易密码', text: this.tradeOld })
            .height(46)
            .fontSize(13)
            .type(InputType.Password)
            .maxLength(6)
            .backgroundColor('#F7F7FB')
            .borderRadius(12)
            .padding({ left: 14, right: 14 })
            .margin({ top: 12 })
            .onChange((value: string) => {
              this.tradeOld = value;
            })
        }
        TextInput({ placeholder: '新交易密码', text: this.tradeNew })
          .height(46)
          .fontSize(13)
          .type(InputType.Password)
          .maxLength(6)
          .backgroundColor('#F7F7FB')
          .borderRadius(12)
          .padding({ left: 14, right: 14 })
          .margin({ top: 10 })
          .onChange((value: string) => {
            this.tradeNew = value;
          })
        TextInput({ placeholder: '确认新交易密码', text: this.tradeConfirm })
          .height(46)
          .fontSize(13)
          .type(InputType.Password)
          .maxLength(6)
          .backgroundColor('#F7F7FB')
          .borderRadius(12)
          .padding({ left: 14, right: 14 })
          .margin({ top: 10 })
          .onChange((value: string) => {
            this.tradeConfirm = value;
          })
        Row() {
          Button('取消')
            .layoutWeight(1)
            .height(44)
            .fontSize(13)
            .fontColor('#6B7280')
            .backgroundColor('#F0F0F7')
            .borderRadius(12)
            .onClick(() => {
              this.showTradePassword = false;
            })
          Button(this.walletBusy ? '处理中…' : '确定')
            .layoutWeight(1)
            .height(44)
            .fontSize(13)
            .fontColor('#FFFFFF')
            .backgroundColor('#4F46E5')
            .borderRadius(12)
            .margin({ left: 10 })
            .enabled(!this.walletBusy)
            .onClick(() => this.submitTradePassword())
        }
        .width('100%')
        .margin({ top: 18 })
      }
      .width('90%')
      .padding(22)
      .backgroundColor('#FFFFFF')
      .borderRadius(24)
    }
    .width('100%')
    .height('100%')
  }

}