import http from '@ohos.net.http';
import util from '@ohos.util';
import {
  ApiEnvelope,
  AuthResult,
  ContactUser,
  Conversation,
  CreateDirectBody,
  FriendRequests,
  LoginBody,
  MeResult,
  Message,
  RegisterBody,
  SendFriendRequestBody,
  SendMessageBody,
  TransferResult,
  UpdateProfileBody,
  UploadResult,
  User,
  Wallet,
  WalletPage
} from './Models';

export const ORIGIN: string = 'https://mm.zmvip.cn';
export const BASE_URL: string = `${ORIGIN}/api`;
export const WS_URL: string = 'wss://mm.zmvip.cn/api/ws';

let authToken: string = '';

export function setToken(token: string): void {
  authToken = token;
}

export function getToken(): string {
  return authToken;
}

export function absoluteUrl(url?: string): string {
  if (url === undefined || url.length === 0) {
    return '';
  }
  if (url.startsWith('http://') || url.startsWith('https://')) {
    return url;
  }
  return `${ORIGIN}${url}`;
}

async function request<T>(
  method: http.RequestMethod,
  path: string,
  body?: Object,
  auth: boolean = true
): Promise<T> {
  const client = http.createHttp();
  const header: Record<string, string> = {
    'Content-Type': 'application/json'
  };
  if (auth && authToken.length > 0) {
    header['Authorization'] = `Bearer ${authToken}`;
  }
  const options: http.HttpRequestOptions = {
    method: method,
    header: header,
    connectTimeout: 15000,
    readTimeout: 30000
  };
  if (body !== undefined) {
    options.extraData = JSON.stringify(body);
  }
  try {
    const response = await client.request(BASE_URL + path, options);
    const text = response.result as string;
    if (text.length === 0) {
      throw new Error(`网络请求失败 (${response.responseCode})`);
    }
    const envelope = JSON.parse(text) as ApiEnvelope<T>;
    if (envelope.code !== 0) {
      throw new Error(envelope.message);
    }
    return envelope.data;
  } finally {
    client.destroy();
  }
}

export async function login(account: string, password: string): Promise<AuthResult> {
  const body: LoginBody = { account: account, password: password };
  return request<AuthResult>(http.RequestMethod.POST, '/auth/login', body, false);
}

export async function register(
  username: string,
  password: string,
  nickname: string
): Promise<AuthResult> {
  const body: RegisterBody = {
    username: username,
    password: password,
    nickname: nickname
  };
  return request<AuthResult>(http.RequestMethod.POST, '/auth/register', body, false);
}

export async function me(): Promise<MeResult> {
  return request<MeResult>(http.RequestMethod.GET, '/auth/me');
}

export async function logout(): Promise<void> {
  try {
    await request<Object>(http.RequestMethod.POST, '/auth/logout');
  } catch (error) {
    // ignore network errors while logging out
  }
}

export async function updateProfile(
  nickname: string,
  avatar: string,
  bio: string
): Promise<User> {
  const body: UpdateProfileBody = {
    nickname: nickname,
    avatar: avatar,
    bio: bio
  };
  const result = await request<Record<string, User>>(http.RequestMethod.PUT, '/users/me', body);
  return result['user'];
}

export async function conversations(): Promise<Conversation[]> {
  return request<Conversation[]>(http.RequestMethod.GET, '/conversations');
}

export async function conversation(id: number): Promise<Conversation> {
  return request<Conversation>(http.RequestMethod.GET, `/conversations/${id}`);
}

export async function messages(id: number): Promise<Message[]> {
  return request<Message[]>(
    http.RequestMethod.GET,
    `/conversations/${id}/messages?before_id=0&limit=50`
  );
}

export async function sendMessage(
  id: number,
  type: string,
  content: string,
  extra?: Object
): Promise<Message> {
  const body: SendMessageBody = {
    type: type,
    content: content
  };
  if (extra !== undefined) {
    body.extra = extra;
  }
  return request<Message>(http.RequestMethod.POST, `/conversations/${id}/messages`, body);
}

export async function markRead(id: number, messageId: number): Promise<void> {
  const body: Record<string, number> = { message_id: messageId };
  await request<Object>(http.RequestMethod.POST, `/conversations/${id}/read`, body);
}

export async function friends(): Promise<ContactUser[]> {
  return request<ContactUser[]>(http.RequestMethod.GET, '/friends');
}

export async function friendRequests(): Promise<FriendRequests> {
  return request<FriendRequests>(http.RequestMethod.GET, '/friends/requests');
}

export async function sendFriendRequest(toUid: number, message: string): Promise<void> {
  const body: SendFriendRequestBody = { to_uid: toUid, message: message };
  await request<Object>(http.RequestMethod.POST, '/friends/requests', body);
}

export async function acceptFriendRequest(id: number): Promise<void> {
  await request<Object>(http.RequestMethod.POST, `/friends/requests/${id}/accept`);
}

export async function rejectFriendRequest(id: number): Promise<void> {
  await request<Object>(http.RequestMethod.POST, `/friends/requests/${id}/reject`);
}

export async function searchUsers(keyword: string): Promise<ContactUser[]> {
  return request<ContactUser[]>(
    http.RequestMethod.GET,
    `/users/search?q=${encodeURIComponent(keyword)}`
  );
}

export async function createDirect(peerUid: number): Promise<Conversation> {
  const body: CreateDirectBody = { peer_uid: peerUid };
  return request<Conversation>(http.RequestMethod.POST, '/conversations/direct', body);
}

export async function presence(uids: number[]): Promise<Record<string, boolean>> {
  if (uids.length === 0) {
    return {};
  }
  return request<Record<string, boolean>>(
    http.RequestMethod.GET,
    `/presence?uids=${uids.join(',')}`
  );
}

export async function upload(
  data: ArrayBuffer,
  fileName: string,
  mime: string
): Promise<UploadResult> {
  const client = http.createHttp();
  const boundary = `----MMBoundary${Date.now()}`;
  const encoder = new util.TextEncoder();
  const head = encoder.encodeInto(
    `--${boundary}\r\nContent-Disposition: form-data; name="file"; filename="${fileName}"\r\n` +
    `Content-Type: ${mime}\r\n\r\n`
  );
  const tail = encoder.encodeInto(`\r\n--${boundary}--\r\n`);
  const payload = new Uint8Array(head.length + data.byteLength + tail.length);
  payload.set(head, 0);
  payload.set(new Uint8Array(data), head.length);
  payload.set(tail, head.length + data.byteLength);

  const header: Record<string, string> = {
    'Content-Type': `multipart/form-data; boundary=${boundary}`
  };
  if (authToken.length > 0) {
    header['Authorization'] = `Bearer ${authToken}`;
  }
  const options: http.HttpRequestOptions = {
    method: http.RequestMethod.POST,
    header: header,
    connectTimeout: 30000,
    readTimeout: 60000,
    extraData: payload.buffer as ArrayBuffer
  };
  try {
    const response = await client.request(`${BASE_URL}/upload`, options);
    const text = response.result as string;
    if (text.length === 0) {
      throw new Error(`上传失败 (${response.responseCode})`);
    }
    const envelope = JSON.parse(text) as ApiEnvelope<UploadResult>;
    if (envelope.code !== 0) {
      throw new Error(envelope.message);
    }
    return envelope.data;
  } finally {
    client.destroy();
  }
}

export async function wallet(): Promise<Wallet> {
  return request<Wallet>(http.RequestMethod.GET, '/wallet');
}

export async function walletTransactions(page: number, size: number): Promise<WalletPage> {
  return request<WalletPage>(
    http.RequestMethod.GET,
    `/wallet/transactions?page=${page}&size=${size}`
  );
}

export async function setTradePassword(newPassword: string, oldPassword: string): Promise<void> {
  const body: Record<string, string> = {
    new_password: newPassword,
    old_password: oldPassword
  };
  await request<Object>(http.RequestMethod.PUT, '/wallet/trade-password', body);
}

export async function transfer(
  toUid: number,
  amount: number,
  password: string,
  remark: string
): Promise<TransferResult> {
  const body: Record<string, string | number> = {
    to_uid: toUid,
    amount: amount,
    password: password,
    remark: remark
  };
  return request<TransferResult>(http.RequestMethod.POST, '/wallet/transfer', body);
}
