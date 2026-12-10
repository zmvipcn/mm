export interface ApiEnvelope<T> {
  code: number;
  message: string;
  data: T;
}

export interface HealthData {
  status: string;
  service?: string;
  version?: string;
  time?: string;
}

export interface SiteConfig {
  name: string;
  domain: string;
  description: string;
  version: string;
  stack: string[];
}

export interface MMUser {
  uid: number;
  username: string;
  nickname: string;
  avatar: string;
  bio: string;
  real_name: string;
  phone: string;
  email: string;
  signature: string;
  role: string;
  user_group: string;
  status: number;
  created_at: string;
}

export interface Profile {
  uid: number;
  real_name: string;
  push_group: string;
  status: number;
}

export interface MeResult {
  user: MMUser;
  profile: Profile | null;
}

export interface AuthResult {
  token: string;
  user: MMUser;
}

export interface AssetRow {
  id: number;
  asset_date: string;
  total_asset: number;
  cash: number;
  stock_value: number;
  daily_profit: number;
  daily_rate: number;
  weekly_profit: number;
  monthly_profit: number;
  net_value: number;
}

export interface NetValueRow {
  id: number;
  value_date: string;
  net_value: number;
  total_asset: number;
  total_shares: number;
  transfer_in: number;
  transfer_out: number;
  daily_change: number;
}

export interface TransferRow {
  id: number;
  from_uid: number;
  to_uid: number;
  amount: number;
  transfer_type: string;
  transfer_date: string;
  notes: string;
  product_name: string;
  confirmed: number;
  confirmed_by_from: number;
  confirmed_by_to: number;
  created_at: string;
  confirmed_at: string;
}

export interface StockRow {
  id: number;
  stock_code: string;
  stock_name: string;
  current_price: number;
  prev_close: number;
  open_price: number;
  high_price: number;
  low_price: number;
  change_percent: number;
  change_amount: number;
  volume: number;
  amount: number;
  last_update: string;
}

export interface MyStockRow {
  id: number;
  stock_code: string;
  stock_name: string;
  total_shares: number;
  avg_cost: number;
  total_cost: number;
  is_watchlist: number;
  current_price: number;
  change_percent: number;
}

export interface IndexRow {
  id: number;
  index_date: string;
  shanghai_index: number;
  shanghai_change: number;
  shenzhen_index: number;
  shenzhen_change: number;
  chinext_index: number;
  chinext_change: number;
}

export interface NotificationRow {
  id: number;
  uid: number;
  type: string;
  title: string;
  content: string;
  link: string;
  product_name: string;
  is_read: number;
  created_at: string;
}

export interface ProductRow {
  id: number;
  product_type: string;
  name: string;
  dividend_method: string;
  dividend_ratio: number;
  status: number;
  can_disable: number;
  remark: string;
  sort_order: number;
  owned: number;
  user_product_id: number;
}

export interface NoteRow {
  id: number;
  stock_code: string;
  stock_name: string;
  title: string;
  content: string;
  tags: string;
  status: number;
  created_at: string;
  updated_at: string;
}

export interface AppVersionRow {
  id: number;
  version: string;
  version_code: number;
  platform: string;
  file_path: string;
  file_size: number;
  update_log: string;
  is_force: number;
  status: number;
  created_at: string;
}

export interface FeedbackRow {
  id: number;
  uid: number;
  title: string;
  content: string;
  type: string;
  status: string;
  admin_reply: string;
  replied_at: string;
  created_at: string;
}

export interface Overview {
  latest_asset: AssetRow | null;
  latest_net: NetValueRow | null;
  indices: IndexRow | null;
  unread: number;
  notifications: NotificationRow[];
  my_stocks: MyStockRow[];
}

export interface Paged<T> {
  list: T[];
  total: number;
  page: number;
  size: number;
}

export interface NotificationPage {
  list: NotificationRow[];
  total: number;
  page: number;
  size: number;
  unread: number;
}

export interface CreateTransferPayload {
  to_uid: number;
  amount: number;
  password: string;
  notes: string;
}

export interface CreateNotificationPayload {
  uid: number;
  type: string;
  title: string;
  content: string;
  link: string;
}

export interface IdResult {
  id: number;
}

export interface OkResult {
  ok: boolean;
}

export interface ConfirmedResult {
  confirmed: boolean;
}

export interface AdminOverview {
  profiles: number;
  transfers: number;
  unconfirmed: number;
  notifications: number;
  net_values: number;
  daily_assets: number;
  feedback: number;
}