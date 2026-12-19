import http from './http'
import type {
  AdminPermissionsResult,
  Notice,
  SiteAuth,
  ApiKeyInfo,
  AppRelease,
  AuthResult,
  ContactUser,
  Conversation,
  Feedback,
  FileEntry,
  FriendRequest,
  Message,
  MiniApp,
  MiniSignupEvent,
  MiniSignupRegistration,
  SiteConfig,
  SubscriptionAccount,
  SubscriptionModule,
  SystemMessageConfig,
  SystemPushEndpoint,
  SystemPushRule,
  SystemPushTask,
  SystemWebhookTarget,
  User,
  Wallet,
  WalletTransaction
} from './types'

export const authApi = {
  login: (account: string, password: string) =>
    http.post<any, AuthResult>('/auth/login', { account, password }),
  register: (username: string, password: string, nickname: string) =>
    http.post<any, AuthResult>('/auth/register', { username, password, nickname }),
  me: () => http.get<any, { user: User; online: boolean }>('/auth/me'),
  logout: () => http.post('/auth/logout'),
  changePassword: (old_password: string, new_password: string) =>
    http.put('/auth/password', { old_password, new_password }),
  updateProfile: (payload: { nickname: string; avatar: string; bio: string }) =>
    http.put<any, { user: User }>('/users/me', payload)
}

export const userApi = {
  search: (q: string) => http.get<any, ContactUser[]>('/users/search', { params: { q } }),
  get: (uid: number) =>
    http.get<any, { user: User; online: boolean; is_friend: boolean }>(`/users/${uid}`),
  presence: (uids: number[]) =>
    http.get<any, Record<string, boolean>>('/presence', { params: { uids: uids.join(',') } })
}

export const friendApi = {
  list: () => http.get<any, ContactUser[]>('/friends'),
  requests: () =>
    http.get<any, { incoming: FriendRequest[]; outgoing: FriendRequest[] }>('/friends/requests'),
  send: (to_uid: number, message: string) =>
    http.post<any, { status: string }>('/friends/requests', { to_uid, message }),
  accept: (id: number) => http.post(`/friends/requests/${id}/accept`),
  reject: (id: number) => http.post(`/friends/requests/${id}/reject`),
  remove: (uid: number) => http.delete(`/friends/${uid}`)
}

export const conversationApi = {
  list: () => http.get<any, Conversation[]>('/conversations'),
  direct: (peer_uid: number) =>
    http.post<any, Conversation>('/conversations/direct', { peer_uid }),
  group: (name: string, member_uids: number[]) =>
    http.post<any, Conversation>('/conversations/group', { name, member_uids }),
  get: (id: number) => http.get<any, Conversation>(`/conversations/${id}`),
  messages: (id: number, before_id = 0, limit = 30) =>
    http.get<any, Message[]>(`/conversations/${id}/messages`, {
      params: { before_id, limit }
    }),
  send: (id: number, type: string, content: string, extra?: Record<string, any>) =>
    http.post<any, Message>(`/conversations/${id}/messages`, { type, content, extra }),
  read: (id: number, message_id: number) =>
    http.post(`/conversations/${id}/read`, { message_id }),
  addMembers: (id: number, member_uids: number[]) =>
    http.post<any, { added: number[] }>(`/conversations/${id}/members`, { member_uids }),
  removeMember: (id: number, uid: number) =>
    http.delete(`/conversations/${id}/members/${uid}`),
  leave: (id: number) => http.post(`/conversations/${id}/leave`)
}

export const uploadApi = {
  upload: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return http.post<any, { url: string; full_url: string; name: string; size: number }>(
      '/upload',
      form,
      { headers: { 'Content-Type': 'multipart/form-data' } }
    )
  }
}

export const deviceApi = {
  register: (platform: string, token: string) =>
    http.post('/devices', { platform, token })
}

export const siteApi = {
  config: () => http.get<any, SiteConfig>('/site/config'),
  latestApp: (params: { platform: string; group?: string; version?: string; build?: number }) =>
    http.get<any, { release: AppRelease | null; update_available: boolean }>('/app/latest', {
      params
    })
}

export const feedbackApi = {
  submit: (payload: { type: string; content: string; contact: string }) =>
    http.post('/feedback', payload)
}

export const walletApi = {
  info: () => http.get<any, Wallet>('/wallet'),
  transactions: (page = 1, size = 20) =>
    http.get<any, { list: WalletTransaction[]; total: number; page: number; size: number }>(
      '/wallet/transactions',
      { params: { page, size } }
    ),
  setTradePassword: (new_password: string, old_password?: string) =>
    http.put('/wallet/trade-password', { new_password, old_password }),
  verifyTradePassword: (password: string) =>
    http.post<any, { valid: boolean }>('/wallet/trade-password/verify', { password }),
  transfer: (payload: { to_uid: number; amount: number; password: string; remark: string }) =>
    http.post<any, { trade_no: string; balance: number; to_nickname: string; amount: number }>(
      '/wallet/transfer',
      payload
    )
}

export const adminApi = {
  users: (params: Record<string, any>) =>
    http.get<any, { list: User[]; total: number; page: number; size: number }>(
      '/admin/users',
      { params }
    ),
  create: (payload: Record<string, any>) => http.post<any, User>('/admin/users', payload),
  update: (uid: number, payload: Record<string, any>) =>
    http.put<any, User>(`/admin/users/${uid}`, payload),
  remove: (uid: number, tradePassword: string) =>
    http.delete(`/admin/users/${uid}`, {
      headers: { 'X-Trade-Password': tradePassword }
    }),
  resetPassword: (uid: number, password: string, tradePassword: string) =>
    http.post(
      `/admin/users/${uid}/reset-password`,
      { password },
      { headers: { 'X-Trade-Password': tradePassword } }
    ),
  permissions: () => http.get<any, AdminPermissionsResult>('/admin/permissions'),
  savePermissions: (uid: number, permissions: string[]) =>
    http.put<any, { uid: number; permissions: string[] }>(
      `/admin/permissions/${uid}`,
      { permissions }
    ),
  stats: () =>
    http.get<any, {
      users: number
      disabled: number
      admins: number
      messages: number
      conversations: number
      online: number
      groups: Record<string, number>
      apps: number
      feedback_pending: number
    }>('/admin/stats'),
  files: (params: Record<string, any>) =>
    http.get<any, { list: FileEntry[]; total: number; page: number; size: number; total_size: number }>(
      '/admin/files',
      { params }
    ),
  uploadFile: (scope: string, file: File) => {
    const form = new FormData()
    form.append('file', file)
    return http.post<any, FileEntry>('/admin/files', form, {
      params: { scope },
      timeout: 300000,
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },
  deleteFile: (scope: string, path: string) =>
    http.delete('/admin/files', { params: { scope, path } }),
  apps: (params: Record<string, any>) =>
    http.get<any, { list: AppRelease[]; total: number; page: number; size: number }>('/admin/apps', {
      params
    }),
  uploadApp: (form: FormData, onProgress?: (percent: number) => void) =>
    http.post<any, AppRelease>('/admin/apps', form, {
      timeout: 300000,
      onUploadProgress: (e) => {
        if (onProgress && e.total) onProgress(Math.round((e.loaded / e.total) * 100))
      }
    }),
  updateApp: (id: number, payload: Record<string, any>) =>
    http.put<any, AppRelease>(`/admin/apps/${id}`, payload),
  pushApp: (id: number, target_group: string, target_site = 0) =>
    http.post<any, AppRelease>(`/admin/apps/${id}/push`, { target_group, target_site }),
  offlineApp: (id: number) => http.post<any, AppRelease>(`/admin/apps/${id}/offline`),
  deleteApp: (id: number) => http.delete(`/admin/apps/${id}`),
  miniApps: (params: Record<string, any> = {}) =>
    http.get<any, { list: MiniApp[]; total: number }>('/admin/miniapps', { params }),
  createMiniApp: (payload: Record<string, any>) =>
    http.post<any, MiniApp>('/admin/miniapps', payload),
  updateMiniApp: (id: number, payload: Record<string, any>) =>
    http.put<any, MiniApp>(`/admin/miniapps/${id}`, payload),
  deleteMiniApp: (id: number) => http.delete(`/admin/miniapps/${id}`),
  myMiniApps: () => http.get<any, { list: MiniApp[] }>('/miniapps'),
  signupEvents: (params: Record<string, any> = {}) =>
    http.get<any, { list: MiniSignupEvent[]; total: number }>('/admin/mini/signup/events', { params }),
  createSignupEvent: (payload: Record<string, any>) =>
    http.post<any, MiniSignupEvent>('/admin/mini/signup/events', payload),
  updateSignupEvent: (id: number, payload: Record<string, any>) =>
    http.put<any, MiniSignupEvent>(`/admin/mini/signup/events/${id}`, payload),
  deleteSignupEvent: (id: number) => http.delete(`/admin/mini/signup/events/${id}`),
  signupRegistrations: (id: number) =>
    http.get<any, { list: MiniSignupRegistration[]; total: number }>(
      `/admin/mini/signup/events/${id}/registrations`
    ),
  deleteSignupRegistration: (id: number) => http.delete(`/admin/mini/signup/registrations/${id}`),
  pushSettings: () => http.get<any, Record<string, string>>('/admin/push/settings'),
  savePushSettings: (payload: Record<string, string>) =>
    http.put<any, Record<string, string>>('/admin/push/settings', payload),
  settings: () => http.get<any, Record<string, string>>('/admin/settings'),
  saveSettings: (payload: Record<string, string>) =>
    http.put<any, Record<string, string>>('/admin/settings', payload),
  testEmail: (to: string) => http.post<any, any>('/admin/settings/test-email', { to }),
  testSms: (phone: string) => http.post<any, any>('/admin/settings/test-sms', { phone }),
  feedback: (params: Record<string, any>) =>
    http.get<any, { list: Feedback[]; total: number; page: number; size: number }>(
      '/admin/feedback',
      { params }
    ),
  updateFeedback: (id: number, payload: Record<string, any>) =>
    http.put(`/admin/feedback/${id}`, payload),
  deleteFeedback: (id: number) => http.delete(`/admin/feedback/${id}`),
  notices: (params: Record<string, any>) =>
    http.get<any, { list: Notice[]; total: number; page: number; size: number }>(
      '/admin/notices',
      { params }
    ),
  createNotice: (payload: Record<string, any>) => http.post<any, any>('/admin/notices', payload),
  deleteNotice: (id: number) => http.delete(`/admin/notices/${id}`),
  subscriptions: () =>
    http.get<any, { list: SubscriptionAccount[]; total: number }>('/admin/subscriptions'),
  subscription: (id: number) =>
    http.get<any, SubscriptionAccount>(`/admin/subscriptions/${id}`),
  createSubscription: (payload: Record<string, any>) =>
    http.post<any, SubscriptionAccount>('/admin/subscriptions', payload),
  updateSubscription: (id: number, payload: Record<string, any>) =>
    http.put<any, SubscriptionAccount>(`/admin/subscriptions/${id}`, payload),
  deleteSubscription: (id: number) => http.delete(`/admin/subscriptions/${id}`),
  saveSubscriptionModules: (id: number, modules: Partial<SubscriptionModule>[]) =>
    http.put<any, SubscriptionAccount>(`/admin/subscriptions/${id}/modules`, { modules }),
  pushSubscription: (id: number, payload: { title: string; content: string }) =>
    http.post<any, { sent: number }>(`/admin/subscriptions/${id}/push`, payload),
  systemMessages: (accountId?: number) =>
    http.get<any, SystemMessageConfig>(
      '/admin/system-messages',
      accountId ? { params: { account_id: accountId } } : undefined
    ),
  saveSystemEndpoint: (id: number, payload: Record<string, any>, accountId?: number) => {
    const config = accountId ? { params: { account_id: accountId } } : undefined
    return id
      ? http.put<any, { id: number }>(`/admin/system-messages/endpoints/${id}`, payload, config)
      : http.post<any, { id: number }>('/admin/system-messages/endpoints', payload, config)
  },
  deleteSystemEndpoint: (id: number, accountId?: number) =>
    http.delete(`/admin/system-messages/endpoints/${id}`, accountId ? { params: { account_id: accountId } } : undefined),
  saveSystemRule: (id: number, payload: Record<string, any>, accountId?: number) => {
    const config = accountId ? { params: { account_id: accountId } } : undefined
    return id
      ? http.put<any, { id: number }>(`/admin/system-messages/rules/${id}`, payload, config)
      : http.post<any, { id: number }>('/admin/system-messages/rules', payload, config)
  },
  deleteSystemRule: (id: number, accountId?: number) =>
    http.delete(`/admin/system-messages/rules/${id}`, accountId ? { params: { account_id: accountId } } : undefined),
  saveSystemWebhook: (id: number, payload: Record<string, any>, accountId?: number) => {
    const config = accountId ? { params: { account_id: accountId } } : undefined
    return id
      ? http.put<any, { id: number }>(`/admin/system-messages/webhooks/${id}`, payload, config)
      : http.post<any, { id: number }>('/admin/system-messages/webhooks', payload, config)
  },
  deleteSystemWebhook: (id: number, accountId?: number) =>
    http.delete(`/admin/system-messages/webhooks/${id}`, accountId ? { params: { account_id: accountId } } : undefined),
  systemTasks: (params: Record<string, any>) =>
    http.get<any, { list: SystemPushTask[]; total: number; page: number; size: number }>(
      '/admin/system-messages/tasks',
      { params }
    ),
  retrySystemTask: (id: number, accountId?: number) =>
    http.post<any, { id: number }>(
      `/admin/system-messages/tasks/${id}/retry`,
      {},
      accountId ? { params: { account_id: accountId } } : undefined
    ),
  testSystemPush: (payload: Record<string, any>, accountId?: number) =>
    http.post<any, { task_id: number; sent: number }>(
      '/admin/system-messages/test',
      payload,
      accountId ? { params: { account_id: accountId } } : undefined
    ),
  sites: () => http.get<any, { list: SiteAuth[]; total: number }>('/admin/sites'),
  updateSite: (id: number, payload: Record<string, any>) =>
    http.put<any, SiteAuth>(`/admin/sites/${id}`, payload),
  wallet: (uid: number) =>
    http.get<any, { wallet: Wallet; user: User }>(`/admin/wallets/${uid}`),
  adjustWallet: (uid: number, amount: number, remark: string, tradePassword: string) =>
    http.post<any, Wallet>(
      `/admin/wallets/${uid}/adjust`,
      { amount, remark },
      { headers: { 'X-Trade-Password': tradePassword } }
    ),
  apiKeys: (params: Record<string, any>) =>
    http.get<any, { list: ApiKeyInfo[]; total: number; page: number; size: number }>(
      '/admin/api-keys',
      { params }
    ),
  createApiKey: (payload: Record<string, any>) =>
    http.post<any, { key: string; item: ApiKeyInfo }>('/admin/api-keys', payload),
  updateApiKey: (id: number, payload: Record<string, any>) =>
    http.put<any, ApiKeyInfo>(`/admin/api-keys/${id}`, payload),
  deleteApiKey: (id: number, tradePassword: string) =>
    http.delete(`/admin/api-keys/${id}`, {
      headers: { 'X-Trade-Password': tradePassword }
    }),
  rotateApiKey: (id: number, tradePassword: string) =>
    http.post<any, { key: string; item: ApiKeyInfo }>(
      `/admin/api-keys/${id}/rotate`,
      {},
      { headers: { 'X-Trade-Password': tradePassword } }
    )
}