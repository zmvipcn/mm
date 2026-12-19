export interface User {
  id?: number
  uid: number
  username: string
  nickname: string
  avatar: string
  bio: string
  real_name: string
  phone: string
  email: string
  signature: string
  role: 'super_admin' | 'admin' | 'user'
  user_group: 'test' | 'trial' | 'formal'
  status: number
  created_at: string
  last_seen_at?: string
  permissions?: string[]
  is_super?: boolean
}


export interface PermissionDef {
  key: string
  label: string
  description: string
  super_only?: boolean
}

export interface PermissionGroup {
  key: string
  label: string
  permissions: PermissionDef[]
}

export interface AdminPermissionUser {
  uid: number
  username: string
  nickname: string
  avatar: string
  role: 'admin' | 'super_admin'
  status: number
  permissions: string[]
  is_super: boolean
}

export interface AdminPermissionsResult {
  groups: PermissionGroup[]
  admins: AdminPermissionUser[]
}

export interface ContactUser {
  uid: number
  username: string
  nickname: string
  avatar: string
  bio: string
  role: string
  user_group: string
  online: boolean
  remark?: string
}

export interface FriendRequest {
  id: number
  from_uid: number
  to_uid: number
  message: string
  status: string
  created_at: string
  from_user?: User
  to_user?: User
}

export interface Message {
  id: number
  conversation_id: number
  sender_uid: number
  sender_name?: string
  sender_avatar?: string
  type: 'text' | 'image' | 'video' | 'file' | 'sticker' | 'audio' | 'system'
  content: string
  extra?: Record<string, any>
  created_at: string
}

export interface Conversation {
  id: number
  type: 'direct' | 'group' | 'system' | 'subscription'
  name: string
  avatar: string
  owner_uid: number
  announcement: string
  subscription_id?: number
  subscription?: SubscriptionAccount
  created_at: string
  updated_at: string
  member_count: number
  unread_count: number
  last_message?: Message
  members?: ContactUser[]
  peer?: ContactUser
  my_role?: string
  last_read_message_id: number
}

export interface SubscriptionModule {
  id: number
  account_id: number
  type: 'banner' | 'notice' | 'rich_text' | 'links' | 'button'
  title: string
  content: string
  image: string
  link: string
  items?: any
  sort: number
  enabled: number
  created_at?: string
  updated_at?: string
}

export interface SubscriptionMenuItem {
  title: string
  type?: 'link' | 'text' | ''
  value?: string
  children?: SubscriptionMenuItem[]
}

export interface SubscriptionAccount {
  id: number
  name: string
  avatar: string
  avatar_text: string
  description: string
  type: 'system' | 'custom'
  status: number
  sort: number
  created_by: number
  created_at: string
  updated_at: string
  user_count: number
  module_count: number
  menus?: SubscriptionMenuItem[]
  modules?: SubscriptionModule[]
}

export interface AuthResult {
  token: string
  expires_at: string
  user: User
}

export interface MessageExtra {
  [key: string]: any
}
export interface AppRelease {
  id: number
  platform: 'android' | 'android-admin' | 'harmony' | 'harmony-admin' | 'ios'
  version: string
  build: number
  file_name: string
  file_url: string
  file_size: number
  changelog: string
  force_update: boolean
  target_group: 'test' | 'trial' | 'formal' | 'all'
  target_site: number
  status: 'draft' | 'published' | 'offline'
  downloads: number
  created_by: number
  created_at: string
  updated_at: string
  published_at?: string
}

export interface FileEntry {
  name: string
  path: string
  url: string
  ext: string
  size: number
  mod_time: string
  private?: boolean
  kind: string
}

export interface Feedback {
  id: number
  user_uid: number
  type: 'bug' | 'feature' | 'other'
  content: string
  contact: string
  source_type: 'app' | 'web' | 'api'
  source_name: string
  source_domain: string
  status: 'pending' | 'processing' | 'done'
  reply: string
  created_at: string
  updated_at: string
  nickname?: string
  username?: string
}

export interface Wallet {
  uid: number
  balance: number
  trade_password_set: boolean
  trade_password_set_at?: string
}

export interface WalletTransaction {
  id: number
  trade_no: string
  uid: number
  type: 'welcome' | 'transfer' | 'admin_adjust'
  amount: number
  balance_after: number
  counterparty_uid: number
  counterparty_name?: string
  remark: string
  created_at: string
}

export interface SiteConfig {
  site_name: string
  site_description: string
  announcement: string
  support_email: string
  register_enabled: boolean
  maintenance_mode: boolean
  feedback_enabled: boolean
  app_download_note: string
}

export interface ApiKeyInfo {
  id: number
  name: string
  key_prefix: string
  scopes: string
  domains: string
  status: number
  remark: string
  last_used_at?: string
  created_by: number
  created_at: string
  updated_at: string
}


export interface Notice {
  id: number
  title: string
  content: string
  target_group: string
  user_count: number
  created_by: number
  created_at: string
  sites: string
}

export interface SiteAuth {
  id: number
  name: string
  domains: string
  status: number
  allow_notice: boolean
  allow_app: boolean
  last_used_at?: string
}

export interface SystemPushEndpoint {
  id: number
  account_id: number
  name: string
  slug: string
  description: string
  events: string[]
  enabled: number
  created_at?: string
  updated_at?: string
}

export interface SystemPushRule {
  id: number
  account_id: number
  endpoint_id: number
  name: string
  event_key: string
  enabled: number
  mode: 'immediate' | 'delayed' | 'scheduled'
  delay_seconds: number
  schedule_cron: string
  title_template: string
  content_template: string
  link: string
  target_scope: 'all' | 'uids' | 'group' | 'request'
  target_uids: number[]
  target_group: string
  created_at?: string
  updated_at?: string
}

export interface SystemWebhookTarget {
  id: number
  account_id: number
  name: string
  url: string
  secret: string
  events: string[]
  enabled: number
  last_status: string
  last_error: string
  last_sent_at?: string
  created_at?: string
  updated_at?: string
}

export interface SystemPushTask {
  id: number
  account_id: number
  rule_id: number
  endpoint_id: number
  event_key: string
  title: string
  content: string
  link: string
  target_scope: string
  target_uids: number[]
  target_group: string
  extra?: any
  status: 'pending' | 'processing' | 'sent' | 'failed'
  scheduled_at: string
  executed_at?: string
  attempts: number
  sent_count: number
  last_error: string
  dedupe_key: string
  created_at: string
}

export interface SystemMessageConfig {
  account: SubscriptionAccount
  endpoints: SystemPushEndpoint[]
  rules: SystemPushRule[]
  webhooks: SystemWebhookTarget[]
  events: Array<{ key: string; label: string }>
  open_path: string
  open_scope: string
}

export interface MiniApp {
  id: number
  app_id: string
  name: string
  description: string
  icon: string
  entry_url: string
  version: string
  permissions: string[]
  target_group: 'all' | 'test' | 'formal'
  sort: number
  enabled: boolean
  created_at: string
  updated_at: string
}

export interface MiniSignupEvent {
  id: number
  title: string
  description: string
  location: string
  start_at: string | null
  end_at: string | null
  capacity: number
  status: 'published' | 'draft' | 'closed'
  registered: number
  mine: boolean
  created_at: string
  updated_at: string
}

export interface MiniSignupRegistration {
  id: number
  event_id: number
  uid: number
  name: string
  phone: string
  remark: string
  username: string
  nickname: string
  created_at: string
}
