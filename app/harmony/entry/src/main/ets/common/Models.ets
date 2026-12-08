export interface User {
  id: number;
  uid: number;
  username: string;
  nickname: string;
  avatar: string;
  bio: string;
  role: string;
  user_group: string;
  status: number;
  created_at: string;
  last_seen_at?: string;
}

export interface ContactUser {
  uid: number;
  username: string;
  nickname: string;
  avatar: string;
  bio: string;
  role: string;
  user_group: string;
  online: boolean;
  remark?: string;
}

export interface Message {
  id: number;
  conversation_id: number;
  sender_uid: number;
  sender_name?: string;
  sender_avatar?: string;
  type: string;
  content: string;
  extra?: Object;
  created_at: string;
}

export interface Conversation {
  id: number;
  type: string;
  name: string;
  avatar: string;
  owner_uid: number;
  announcement: string;
  created_at: string;
  updated_at: string;
  member_count: number;
  unread_count: number;
  last_message?: Message;
  members?: ContactUser[];
  peer?: ContactUser;
  my_role?: string;
  last_read_message_id: number;
}

export interface FriendRequest {
  id: number;
  from_uid: number;
  to_uid: number;
  message: string;
  status: string;
  created_at: string;
  from_user?: User;
  to_user?: User;
}

export interface FriendRequests {
  incoming: FriendRequest[];
  outgoing: FriendRequest[];
}

export interface AuthResult {
  token: string;
  expires_at: string;
  user: User;
}

export interface MeResult {
  user: User;
  online: boolean;
}

export interface UploadResult {
  url: string;
  full_url: string;
  name: string;
  size: number;
}

export interface Wallet {
  uid: number;
  balance: number;
  trade_password_set: boolean;
  trade_password_set_at?: string;
}

export interface WalletTransaction {
  id: number;
  trade_no: string;
  uid: number;
  type: string;
  amount: number;
  balance_after: number;
  counterparty_uid: number;
  counterparty_name?: string;
  remark: string;
  created_at: string;
}

export interface WalletPage {
  list: WalletTransaction[];
  total: number;
  page: number;
  size: number;
}

export interface TransferResult {
  trade_no: string;
  balance: number;
  to_uid: number;
  to_nickname?: string;
  amount: number;
  remark: string;
}

export interface ApiEnvelope<T> {
  code: number;
  message: string;
  data: T;
}

export interface LoginBody {
  account: string;
  password: string;
}

export interface RegisterBody {
  username: string;
  password: string;
  nickname: string;
}

export interface UpdateProfileBody {
  nickname: string;
  avatar: string;
  bio: string;
}

export interface SendMessageBody {
  type: string;
  content: string;
  extra?: Object;
}

export interface SendFriendRequestBody {
  to_uid: number;
  message: string;
}

export interface CreateDirectBody {
  peer_uid: number;
}

export interface TypingData {
  conversation_id: number;
  user_uid: number;
}

export interface WsEnvelope {
  type: string;
  data?: Object;
}

export interface TypingPayload {
  type: string;
  conversation_id: number;
}

export function displayName(user: User): string {
  return user.nickname.length > 0 ? user.nickname : user.username;
}

export function contactName(user: ContactUser): string {
  if (user.remark !== undefined && user.remark.length > 0) {
    return user.remark;
  }
  return user.nickname.length > 0 ? user.nickname : user.username;
}

export function conversationTitle(conversation: Conversation): string {
  if (conversation.type === 'group') {
    return conversation.name.length > 0 ? conversation.name : '群聊';
  }
  if (conversation.peer !== undefined) {
    return contactName(conversation.peer);
  }
  return conversation.name.length > 0 ? conversation.name : '聊天';
}

export function conversationAvatar(conversation: Conversation): string {
  if (conversation.avatar.length > 0) {
    return conversation.avatar;
  }
  return conversation.peer !== undefined ? conversation.peer.avatar : '';
}

export function conversationOnline(conversation: Conversation): boolean {
  return conversation.peer !== undefined && conversation.peer.online;
}

export function messagePreview(message?: Message): string {
  if (message === undefined) {
    return '还没有消息';
  }
  if (message.type === 'image') {
    return '[图片]';
  }
  if (message.type === 'file') {
    return '[文件]';
  }
  return message.content;
}

export function roleLabel(role: string): string {
  if (role === 'super_admin') {
    return '超级管理员';
  }
  if (role === 'admin') {
    return '管理员';
  }
  return '普通用户';
}

export function groupLabel(group: string): string {
  if (group === 'trial') {
    return '尝鲜用户';
  }
  if (group === 'formal') {
    return '正式用户';
  }
  return '测试用户';
}

function pad(value: number): string {
  return value < 10 ? `0${value}` : `${value}`;
}

export function formatListTime(iso?: string): string {
  if (iso === undefined || iso.length === 0) {
    return '';
  }
  const date = new Date(iso);
  if (isNaN(date.getTime())) {
    return '';
  }
  const now = new Date();
  if (date.toDateString() === now.toDateString()) {
    return `${pad(date.getHours())}:${pad(date.getMinutes())}`;
  }
  const yesterday = new Date(now.getTime() - 86400000);
  if (date.toDateString() === yesterday.toDateString()) {
    return '昨天';
  }
  if (date.getFullYear() === now.getFullYear()) {
    return `${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
  }
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function formatMessageTime(iso?: string): string {
  if (iso === undefined || iso.length === 0) {
    return '';
  }
  const date = new Date(iso);
  if (isNaN(date.getTime())) {
    return '';
  }
  const now = new Date();
  const hm = `${pad(date.getHours())}:${pad(date.getMinutes())}`;
  if (date.toDateString() === now.toDateString()) {
    return hm;
  }
  if (date.getFullYear() === now.getFullYear()) {
    return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${hm}`;
  }
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${hm}`;
}