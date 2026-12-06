import http from './http'
import type {
  AuthResult,
  ContactUser,
  Conversation,
  FriendRequest,
  Message,
  User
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

export const adminApi = {
  users: (params: Record<string, any>) =>
    http.get<any, { list: User[]; total: number; page: number; size: number }>(
      '/admin/users',
      { params }
    ),
  create: (payload: Record<string, any>) => http.post<any, User>('/admin/users', payload),
  update: (uid: number, payload: Record<string, any>) =>
    http.put<any, User>(`/admin/users/${uid}`, payload),
  remove: (uid: number) => http.delete(`/admin/users/${uid}`),
  resetPassword: (uid: number, password: string) =>
    http.post(`/admin/users/${uid}/reset-password`, { password }),
  stats: () =>
    http.get<any, {
      users: number
      disabled: number
      admins: number
      messages: number
      conversations: number
      online: number
      groups: Record<string, number>
    }>('/admin/stats')
}