import http from '@ohos.net.http';
import {
  AdminStats,
  ApiEnvelope,
  AppPage,
  AuthResult,
  FeedbackPage,
  LoginBody,
  MeResult,
  PushAppBody,
  UpdateFeedbackBody,
  UpdateUserBody,
  User,
  UserPage
} from './Models';

export const ORIGIN: string = 'https://mm.zmvip.cn';
export const BASE_URL: string = `${ORIGIN}/api`;

let authToken: string = '';

export function setToken(token: string): void {
  authToken = token;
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

export async function stats(): Promise<AdminStats> {
  return request<AdminStats>(http.RequestMethod.GET, '/admin/stats');
}

export async function users(
  page: number,
  size: number,
  q: string,
  status: string
): Promise<UserPage> {
  let path = `/admin/users?page=${page}&size=${size}`;
  if (q.length > 0) {
    path += `&q=${encodeURIComponent(q)}`;
  }
  if (status.length > 0) {
    path += `&status=${status}`;
  }
  return request<UserPage>(http.RequestMethod.GET, path);
}

export async function updateUser(uid: number, body: UpdateUserBody): Promise<User> {
  return request<User>(http.RequestMethod.PUT, `/admin/users/${uid}`, body);
}

export async function feedback(
  page: number,
  size: number,
  status: string
): Promise<FeedbackPage> {
  let path = `/admin/feedback?page=${page}&size=${size}`;
  if (status.length > 0) {
    path += `&status=${status}`;
  }
  return request<FeedbackPage>(http.RequestMethod.GET, path);
}

export async function updateFeedback(id: number, body: UpdateFeedbackBody): Promise<void> {
  await request<Object>(http.RequestMethod.PUT, `/admin/feedback/${id}`, body);
}

export async function deleteFeedback(id: number): Promise<void> {
  await request<Object>(http.RequestMethod.DELETE, `/admin/feedback/${id}`);
}

export async function apps(page: number, size: number): Promise<AppPage> {
  return request<AppPage>(http.RequestMethod.GET, `/admin/apps?page=${page}&size=${size}`);
}

export async function pushApp(id: number, targetGroup: string): Promise<void> {
  const body: PushAppBody = { target_group: targetGroup };
  await request<Object>(http.RequestMethod.POST, `/admin/apps/${id}/push`, body);
}

export async function offlineApp(id: number): Promise<void> {
  await request<Object>(http.RequestMethod.POST, `/admin/apps/${id}/offline`);
}
