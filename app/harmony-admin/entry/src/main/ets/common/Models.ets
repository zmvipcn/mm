export interface User {
  id?: number;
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

export interface AuthResult {
  token: string;
  expires_at: string;
  user: User;
}

export interface MeResult {
  user: User;
  online: boolean;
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

export interface AdminStats {
  users: number;
  disabled: number;
  admins: number;
  messages: number;
  conversations: number;
  online: number;
  groups: Record<string, number>;
  apps: number;
  feedback_pending: number;
}

export interface UserPage {
  list: User[];
  total: number;
  page: number;
  size: number;
}

export interface Feedback {
  id: number;
  user_uid: number;
  type: string;
  content: string;
  contact: string;
  status: string;
  reply: string;
  created_at: string;
  updated_at: string;
  nickname?: string;
  username?: string;
}

export interface FeedbackPage {
  list: Feedback[];
  total: number;
  page: number;
  size: number;
}

export interface AppRelease {
  id: number;
  platform: string;
  version: string;
  build: number;
  file_name: string;
  file_url: string;
  file_size: number;
  changelog: string;
  force_update: boolean;
  target_group: string;
  status: string;
  downloads: number;
  created_by: number;
  created_at: string;
  updated_at: string;
  published_at?: string;
}

export interface AppPage {
  list: AppRelease[];
  total: number;
  page: number;
  size: number;
}

export interface UpdateUserBody {
  role?: string;
  user_group?: string;
  status?: number;
}

export interface UpdateFeedbackBody {
  status?: string;
  reply?: string;
}

export interface PushAppBody {
  target_group: string;
}

export function displayName(user: User): string {
  return user.nickname.length > 0 ? user.nickname : user.username;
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

export function statusLabel(status: string): string {
  if (status === 'processing') {
    return '处理中';
  }
  if (status === 'done') {
    return '已完成';
  }
  return '待处理';
}

export function platformLabel(platform: string): string {
  if (platform === 'android') {
    return 'Android';
  }
  if (platform === 'android-admin') {
    return 'Android 管理端';
  }
  if (platform === 'harmony') {
    return 'HarmonyOS';
  }
  if (platform === 'harmony-admin') {
    return 'HarmonyOS 管理端';
  }
  if (platform === 'ios') {
    return 'iOS';
  }
  if (platform === 'windows') {
    return 'Windows';
  }
  return platform;
}

export function isAdminRole(role: string): boolean {
  return role === 'admin' || role === 'super_admin';
}

function pad(value: number): string {
  return value < 10 ? `0${value}` : `${value}`;
}

export function formatTime(iso?: string): string {
  if (iso === undefined || iso.length === 0) {
    return '';
  }
  const date = new Date(iso);
  if (isNaN(date.getTime())) {
    return '';
  }
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}
