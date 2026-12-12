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

export interface TTradingResult {
  notes: NoteRow[];
  my_tags: string[];
  total: number;
}

export interface AppVersionRow {
  id: number;
  version: string;
  version_code: number;
  platform: string;
  file_path: string;
  file_size: number;
  sha256?: string;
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

export interface FundInvestorRecord {
  investor_id: number;
  product_id: string;
  investor_name: string;
  start_date: string;
  shares: number;
  principal: number;
  total_asset: number;
  profit: number;
}

export interface FundInvestor {
  id: number;
  investor_id: number;
  start_date: string;
  end_date: string;
  status: string;
  notes: string;
  real_name: string;
  total_shares: number;
  earliest_transfer_date: string;
}

export interface FundProduct {
  id: number;
  product_type: string;
  name: string;
  display_name: string;
  dividend_method: string;
  dividend_ratio: number;
  status: number;
  remark: string;
  user_status: boolean;
  can_disable: number;
}

export interface ChangeRequest {
  id: number;
  investor_rel_id: number;
  investor_id: number;
  old_start_date: string;
  new_start_date: string;
  old_notes: string;
  new_notes: string;
  status: string;
  created_at: string;
  investor_name: string;
  manager_name: string;
}

export interface FundTransfer {
  id: number;
  from_uid: number;
  to_uid: number;
  amount: number;
  transfer_type: string;
  transfer_date: string;
  price_per_share: number;
  shares: number;
  remaining_shares: number;
  notes: string;
  product_id: string;
  product_name: string;
  product_type: string;
  confirmed: number;
  delete_requested: number;
  delete_requester_id: number;
  investor_name: string;
  manager_name: string;
  from_name: string;
  confirmed_at: string;
}

export interface FundSummary {
  investor_records: FundInvestorRecord[];
  investors: FundInvestor[];
  products: FundProduct[];
  transfers: FundTransfer[];
  total: number;
  page: number;
  size: number;
  all_products: ProductIdRow[];
  all_investors: InvestorIdRow[];
  pending_transfers: FundTransfer[];
  pending_change_requests: ChangeRequest[];
  stats: FundStats;
  dividends: FundDividends;
}

export interface ProductIdRow {
  product_id: string;
}

export interface InvestorIdRow {
  id: number;
  real_name: string;
}

export interface FundStats {
  total_in: number;
  total_out: number;
  total_shares: number;
}

export interface FundDividends {
  total_asset: number;
  profit: number;
  net_value_total: number;
  investor_total: number;
}

export interface InvestRecord {
  manager_id: number;
  product_id: string;
  manager_name: string;
  start_date: string;
  shares: number;
  principal: number;
  total_asset: number;
  profit: number;
  daily_profit: number;
}

export interface InvestManager {
  manager_id: number;
  real_name: string;
  start_date: string;
  principal: number;
  shares: number;
  share_ratio: number;
  status: string;
}

export interface InvestSummary {
  invest_records: InvestRecord[];
  managers: InvestManager[];
  transfers: FundTransfer[];
  total: number;
  page: number;
  size: number;
  all_products: ProductIdRow[];
  all_managers: InvestorIdRow[];
  pending_transfers: FundTransfer[];
  pending_change_requests: ChangeRequest[];
  products: FundProduct[];
  totals: InvestTotals;
}

export interface InvestTotals {
  total_asset: number;
  total_principal: number;
  total_profit: number;
  daily_profit: number;
}

export interface FriendUser {
  id: number;
  uid: number;
  real_name: string;
}

export interface ManagerProduct {
  id: number;
  product_id: string;
  product_name: string;
  display_name: string;
  product_type: string;
  name: string;
  dividend_method: string;
  dividend_ratio: number;
  user_status: number;
  remark: string;
}

export interface FundAssetSnapshot {
  total_asset: number;
  principal: number;
  shares: number;
  previous_date: string;
}

export interface InvestChartPoint {
  date: string;
  value: number;
}

export interface FundAssetRecord {
  date: string;
  net_value: number;
  shares: number;
  principal: number;
  total_asset: number;
  daily_profit: number;
  daily_rate: number;
}

export interface FundDetail {
  investor_id: number;
  investor_name: string;
  manager_id: number;
  manager_name: string;
  start_date: string;
  product: FundDetailProduct;
  net_value: number;
  assets: FundAssetRecord[];
  transfers: FundTransfer[];
  net_series: InvestChartPoint[];
  return_series: InvestChartPoint[];
}

export interface FundDetailProduct {
  product_id: string;
  product_name: string;
  product_type: string;
  dividend_ratio: number;
  dividend_method: string;
  remark: string;
}

export interface InvestOptions {
  managers: ManagerOption[];
  products: FundProduct[];
}

export interface ManagerOption {
  id: number;
  real_name: string;
  start_date: string;
}

export interface InvestRequestPayload {
  manager_id: number;
  product_id: string;
  transfer_type: string;
  amount: number;
  transfer_date: string;
  notes: string;
  password: string;
}

export interface ActionMessage {
  success: boolean;
  message: string;
}

export interface FundRequestResult {
  id: number;
  success: boolean;
  message: string;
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
export interface ReturnChart {
  dates: string[];
  my_returns: number[];
  shanghai_returns: number[];
  my_daily_returns: number[];
  shanghai_daily_returns: number[];
  my_cumulative_return: number;
  shanghai_cumulative_return: number;
  my_daily_return: number;
  shanghai_daily_return: number;
  outperform: number;
  start_date: string;
  end_date: string;
}

export interface AddAssetPayload {
  asset_date: string;
  total_asset: number;
}

export interface IdMessage {
  id: number;
  message: string;
}
