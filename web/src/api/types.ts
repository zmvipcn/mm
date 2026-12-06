export interface User {
  id?: number
  uid: number
  username: string
  nickname: string
  avatar: string
  bio: string
  role: 'super_admin' | 'admin' | 'user'
  user_group: 'test' | 'trial' | 'formal'
  status: number
  created_at: string
  last_seen_at?: string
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
  type: 'text' | 'image' | 'file' | 'system'
  content: string
  extra?: Record<string, any>
  created_at: string
}

export interface Conversation {
  id: number
  type: 'direct' | 'group'
  name: string
  avatar: string
  owner_uid: number
  announcement: string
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

export interface AuthResult {
  token: string
  expires_at: string
  user: User
}

export interface MessageExtra {
  [key: string]: any
}