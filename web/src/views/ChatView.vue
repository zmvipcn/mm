<template>
  <div class="chat-app">
    <aside class="rail">
      <div class="rail-logo">M</div>

      <nav class="rail-nav">
        <button
          :class="['rail-btn', { active: tab === 'chats' }]"
          @click="tab = 'chats'"
        >
          <el-icon><ChatDotRound /></el-icon>
          <span>消息</span>
          <i v-if="chat.totalUnread" class="rail-badge">{{ chat.totalUnread }}</i>
        </button>
        <button
          :class="['rail-btn', { active: tab === 'contacts' }]"
          @click="tab = 'contacts'"
        >
          <el-icon><User /></el-icon>
          <span>联系人</span>
          <i v-if="chat.incomingRequests.length" class="rail-badge">
            {{ chat.incomingRequests.length }}
          </i>
        </button>
        <button v-if="auth.isAdmin" class="rail-btn" @click="router.push('/admin')">
          <el-icon><DataAnalysis /></el-icon>
          <span>管理</span>
        </button>
        <button class="rail-btn" @click="router.push('/download')">
          <el-icon><Download /></el-icon>
          <span>下载</span>
        </button>
      </nav>

      <div class="rail-bottom">
        <button class="rail-avatar" @click="showProfile = true">
          <AppAvatar
            :src="auth.user?.avatar"
            :name="auth.user?.nickname"
            :uid="auth.user?.uid"
            :size="42"
            :radius="14"
          />
        </button>
        <button class="rail-btn rail-logout" @click="logout">
          <el-icon><SwitchButton /></el-icon>
          <span>退出</span>
        </button>
      </div>
    </aside>

    <main class="workspace" :class="{ 'has-active': !!chat.activeId }">
      <section class="panel-list">
        <header class="list-head">
          <div class="list-title">
            <h2>{{ tab === 'chats' ? '消息' : '联系人' }}</h2>
            <span v-if="tab === 'chats'" class="count-pill">{{ chat.conversations.length }}</span>
            <span v-else class="count-pill">{{ chat.friends.length }}</span>
          </div>
          <div class="list-actions">
            <el-tooltip v-if="tab === 'chats'" content="发起群聊" placement="bottom">
              <button class="round-btn" @click="showGroup = true">
                <el-icon><Plus /></el-icon>
              </button>
            </el-tooltip>
            <el-tooltip v-else content="添加好友" placement="bottom">
              <button class="round-btn" @click="showAddFriend = true">
                <el-icon><Plus /></el-icon>
              </button>
            </el-tooltip>
          </div>
        </header>

        <div class="search-wrap">
          <el-input
            v-model="keyword"
            :placeholder="tab === 'chats' ? '搜索会话' : '搜索好友'"
            :prefix-icon="Search"
            clearable
          />
        </div>

        <div class="list-body">
          <template v-if="tab === 'chats'">
            <div v-if="!filteredConversations.length" class="list-empty">
              <el-icon><ChatDotRound /></el-icon>
              <p>还没有会话</p>
              <span>去联系人中发起第一段对话吧</span>
            </div>
            <button
              v-for="conv in filteredConversations"
              :key="conv.id"
              :class="['conv-item', { active: chat.activeId === conv.id }]"
              @click="chat.openConversation(conv.id)"
            >
              <AppAvatar
                :src="conv.avatar"
                :name="conv.name"
                :uid="conv.type === 'direct' ? conv.peer?.uid : conv.id"
                :size="50"
                :radius="16"
                :online="conv.type === 'direct' ? onlineOf(conv.peer?.uid) : undefined"
              />
              <div class="conv-body">
                <div class="conv-top">
                  <span class="conv-name ellipsis">{{ conv.name }}</span>
                  <span class="conv-time">{{ formatTime(conv.updated_at) }}</span>
                </div>
                <div class="conv-bottom">
                  <span class="conv-preview ellipsis">{{ previewOf(conv) }}</span>
                  <span v-if="conv.unread_count" class="unread-badge">
                    {{ conv.unread_count > 99 ? '99+' : conv.unread_count }}
                  </span>
                </div>
              </div>
            </button>
          </template>

          <template v-else>
            <div v-if="chat.incomingRequests.length" class="request-block">
              <div class="block-title">
                好友申请
                <span class="req-count">{{ chat.incomingRequests.length }}</span>
              </div>
              <div v-for="req in chat.incomingRequests" :key="req.id" class="request-row">
                <AppAvatar
                  :src="req.from_user?.avatar"
                  :name="req.from_user?.nickname"
                  :uid="req.from_uid"
                  :size="42"
                  :radius="13"
                />
                <div class="request-info">
                  <b>{{ req.from_user?.nickname || '用户 ' + req.from_uid }}</b>
                  <span>{{ req.message || '请求添加你为好友' }}</span>
                </div>
                <div class="request-actions">
                  <el-button size="small" type="primary" @click="chat.acceptRequest(req.id)">
                    同意
                  </el-button>
                  <el-button size="small" text @click="chat.rejectRequest(req.id)">拒绝</el-button>
                </div>
              </div>
            </div>

            <div class="block-title friends-title">我的好友</div>
            <div v-if="!filteredFriends.length" class="list-empty small">
              <el-icon><User /></el-icon>
              <p>还没有好友</p>
              <span>点击右上角 + 添加好友</span>
            </div>
            <button
              v-for="friend in filteredFriends"
              :key="friend.uid"
              class="friend-item"
              @click="openFriend(friend.uid)"
            >
              <AppAvatar
                :src="friend.avatar"
                :name="friend.nickname"
                :uid="friend.uid"
                :size="46"
                :radius="15"
                :online="onlineOf(friend.uid)"
              />
              <div class="friend-body">
                <b class="ellipsis">{{ friend.nickname }}</b>
                <span class="ellipsis">
                  {{ onlineOf(friend.uid) ? '在线' : '离线' }} · ID {{ friend.uid }}
                </span>
              </div>
              <el-icon class="friend-go"><ChatDotRound /></el-icon>
            </button>
          </template>
        </div>

        <footer class="me-card" @click="showProfile = true">
          <AppAvatar
            :src="auth.user?.avatar"
            :name="auth.user?.nickname"
            :uid="auth.user?.uid"
            :size="42"
            :radius="14"
            :online="true"
          />
          <div class="me-info">
            <b class="ellipsis">{{ auth.user?.nickname }}</b>
            <span>ID {{ auth.user?.uid }} · {{ roleText }}</span>
          </div>
          <span class="conn-dot" :class="{ on: chat.wsConnected }" />
        </footer>
      </section>

      <section class="panel-main">
        <ChatWindow />
      </section>
    </main>

    <nav class="mobile-nav">
      <button :class="['mnav-btn', { active: tab === 'chats' && !chat.activeId }]" @click="switchTab('chats')">
        <el-icon><ChatDotRound /></el-icon>
        <span>消息</span>
        <i v-if="chat.totalUnread" class="mnav-badge">
          {{ chat.totalUnread > 99 ? '99+' : chat.totalUnread }}
        </i>
      </button>
      <button :class="['mnav-btn', { active: tab === 'contacts' && !chat.activeId }]" @click="switchTab('contacts')">
        <el-icon><User /></el-icon>
        <span>通讯录</span>
        <i v-if="chat.incomingRequests.length" class="mnav-badge">
          {{ chat.incomingRequests.length }}
        </i>
      </button>
      <button v-if="auth.isAdmin" class="mnav-btn" @click="router.push('/admin')">
        <el-icon><DataAnalysis /></el-icon>
        <span>管理</span>
      </button>
      <button class="mnav-btn" @click="router.push('/download')">
        <el-icon><Download /></el-icon>
        <span>下载</span>
      </button>
      <button :class="['mnav-btn', { active: showProfile }]" @click="showProfile = true">
        <AppAvatar
          :src="auth.user?.avatar"
          :name="auth.user?.nickname"
          :uid="auth.user?.uid"
          :size="22"
          :radius="7"
        />
        <span>我的</span>
      </button>
    </nav>

    <ProfileDialog v-model="showProfile" @logout="logout" />
    <AddFriendDialog v-model="showAddFriend" />
    <CreateGroupDialog v-model="showGroup" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  ChatDotRound,
  DataAnalysis,
  Download,
  Plus,
  Search,
  SwitchButton,
  User
} from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import { useChatStore } from '../stores/chat'
import { formatTime, roleLabel } from '../utils/format'
import type { Conversation } from '../api/types'
import AppAvatar from '../components/AppAvatar.vue'
import ChatWindow from '../components/ChatWindow.vue'
import ProfileDialog from '../components/ProfileDialog.vue'
import AddFriendDialog from '../components/AddFriendDialog.vue'
import CreateGroupDialog from '../components/CreateGroupDialog.vue'

const router = useRouter()
const auth = useAuthStore()
const chat = useChatStore()

const tab = ref<'chats' | 'contacts'>('chats')
const keyword = ref('')
const showProfile = ref(false)
const showAddFriend = ref(false)
const showGroup = ref(false)

const roleText = computed(() => roleLabel(auth.user?.role))

const filteredConversations = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return chat.conversations
  return chat.conversations.filter(
    (c) => c.name.toLowerCase().includes(k) || previewOf(c).toLowerCase().includes(k)
  )
})

const filteredFriends = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return chat.friends
  return chat.friends.filter(
    (f) =>
      f.nickname.toLowerCase().includes(k) ||
      f.username.toLowerCase().includes(k) ||
      String(f.uid).includes(k)
  )
})

function onlineOf(uid?: number) {
  if (!uid) return false
  const v = chat.presence[uid]
  if (typeof v === 'boolean') return v
  return chat.friends.find((f) => f.uid === uid)?.online ?? false
}

function previewOf(conv: Conversation) {
  const msg = conv.last_message
  if (!msg) return '点击开始聊天'
  if (msg.type === 'image') return '[图片]'
  if (msg.type === 'file') return '[文件] ' + (msg.extra?.name || '')
  const prefix = msg.sender_uid === auth.user?.uid ? '我: ' : ''
  return prefix + msg.content
}

function switchTab(next: 'chats' | 'contacts') {
  tab.value = next
  if (chat.activeId) chat.closeActive()
}

async function openFriend(uid: number) {
  await chat.createDirect(uid)
}

async function logout() {
  try {
    await ElMessageBox.confirm('确定退出当前账号？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  await auth.logout()
  chat.reset()
  router.replace('/login')
}

onMounted(async () => {
  try {
    await auth.fetchMe()
    await chat.init()
  } catch {
    router.replace('/login')
  }
})
</script>

<style scoped>
.chat-app {
  height: 100%;
  display: flex;
  background: var(--mm-bg);
  overflow: hidden;
}

.rail {
  width: 82px;
  background:
    radial-gradient(circle at 50% 0%, rgba(99, 102, 241, 0.35), transparent 50%),
    linear-gradient(180deg, #0c1329 0%, #131c3d 100%);
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 20px 0 18px;
  gap: 22px;
  flex-shrink: 0;
}

.rail-logo {
  width: 46px;
  height: 46px;
  border-radius: 15px;
  display: grid;
  place-items: center;
  font-size: 22px;
  font-weight: 800;
  color: #fff;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  box-shadow: 0 10px 26px rgba(99, 102, 241, 0.5);
}

.rail-nav {
  display: flex;
  flex-direction: column;
  gap: 10px;
  width: 100%;
  align-items: center;
}

.rail-btn {
  position: relative;
  width: 62px;
  height: 58px;
  border: none;
  background: transparent;
  color: #8b97b8;
  border-radius: 16px;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  font-size: 11px;
  transition: all 0.18s ease;
}

.rail-btn .el-icon {
  font-size: 20px;
}

.rail-btn:hover {
  color: #c7d2fe;
  background: rgba(255, 255, 255, 0.06);
}

.rail-btn.active {
  color: #fff;
  background: linear-gradient(135deg, rgba(99, 102, 241, 0.9), rgba(139, 92, 246, 0.75));
  box-shadow: 0 10px 24px rgba(99, 102, 241, 0.35);
}

.rail-badge {
  position: absolute;
  top: 6px;
  right: 8px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 9px;
  background: #ef4444;
  color: #fff;
  font-size: 10px;
  font-style: normal;
  display: grid;
  place-items: center;
}

.rail-bottom {
  margin-top: auto;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
}

.rail-avatar {
  border: none;
  background: transparent;
  padding: 0;
  cursor: pointer;
  border-radius: 14px;
}

.rail-avatar:hover {
  outline: 2px solid rgba(165, 180, 252, 0.5);
}

.rail-logout {
  color: #7b88a8;
}

.workspace {
  flex: 1;
  display: flex;
  min-width: 0;
  padding: 14px;
  gap: 14px;
}

.panel-list {
  width: 350px;
  background: #fff;
  border-radius: 22px;
  box-shadow: var(--mm-shadow);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  flex-shrink: 0;
}

.list-head {
  padding: 22px 22px 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.list-title {
  display: flex;
  align-items: center;
  gap: 9px;
}

.list-title h2 {
  margin: 0;
  font-size: 20px;
  letter-spacing: -0.4px;
}

.count-pill {
  font-size: 11px;
  font-weight: 700;
  color: var(--mm-primary);
  background: var(--mm-primary-soft);
  padding: 2px 8px;
  border-radius: 20px;
}

.round-btn {
  width: 36px;
  height: 36px;
  border-radius: 12px;
  border: none;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  cursor: pointer;
  display: grid;
  place-items: center;
  font-size: 17px;
  box-shadow: 0 8px 18px rgba(99, 102, 241, 0.3);
  transition: transform 0.15s ease;
}

.round-btn:hover {
  transform: translateY(-1px) scale(1.03);
}

.search-wrap {
  padding: 0 18px 12px;
}

.list-body {
  flex: 1;
  overflow-y: auto;
  padding: 4px 12px 12px;
}

.conv-item {
  width: 100%;
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 11px;
  border: none;
  background: transparent;
  border-radius: 16px;
  cursor: pointer;
  text-align: left;
  transition: background 0.16s ease;
}

.conv-item:hover {
  background: #f7f9ff;
}

.conv-item.active {
  background: linear-gradient(135deg, #eef2ff, #f5f3ff);
}

.conv-body {
  flex: 1;
  min-width: 0;
}

.conv-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.conv-name {
  font-size: 14px;
  font-weight: 600;
  color: #0f172a;
}

.conv-time {
  font-size: 11px;
  color: #a8b3c7;
  flex-shrink: 0;
}

.conv-bottom {
  margin-top: 4px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.conv-preview {
  font-size: 12px;
  color: #8b97b8;
}

.unread-badge {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.list-empty {
  text-align: center;
  padding: 70px 20px;
  color: #94a3b8;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.list-empty .el-icon {
  font-size: 38px;
  color: #c7d2fe;
  margin-bottom: 6px;
}

.list-empty p {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: #64748b;
}

.list-empty span {
  font-size: 12px;
}

.list-empty.small {
  padding: 40px 20px;
}

.request-block {
  background: #fffbeb;
  border: 1px solid #fef3c7;
  border-radius: 16px;
  padding: 10px;
  margin-bottom: 12px;
}

.block-title {
  font-size: 12px;
  font-weight: 700;
  color: #475569;
  padding: 4px 6px 8px;
  display: flex;
  align-items: center;
  gap: 6px;
}

.req-count {
  background: #ef4444;
  color: #fff;
  border-radius: 10px;
  padding: 0 6px;
  font-size: 10px;
}

.request-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px;
  background: #fff;
  border-radius: 12px;
  margin-bottom: 6px;
}

.request-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.request-info b {
  font-size: 13px;
}

.request-info span {
  font-size: 11px;
  color: #94a3b8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.request-actions {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.friends-title {
  padding-left: 8px;
}

.friend-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 11px;
  border: none;
  background: transparent;
  border-radius: 16px;
  cursor: pointer;
  text-align: left;
}

.friend-item:hover {
  background: #f7f9ff;
}

.friend-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.friend-body b {
  font-size: 14px;
}

.friend-body span {
  font-size: 11px;
  color: #94a3b8;
}

.friend-go {
  color: #c7d2fe;
  font-size: 18px;
}

.me-card {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 14px 18px;
  border-top: 1px solid var(--mm-line);
  cursor: pointer;
  background: #fcfdff;
}

.me-card:hover {
  background: #f7f9ff;
}

.me-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.me-info b {
  font-size: 13px;
}

.me-info span {
  font-size: 11px;
  color: #94a3b8;
}

.conn-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #cbd5e1;
}

.conn-dot.on {
  background: #22c55e;
  box-shadow: 0 0 0 3px rgba(34, 197, 94, 0.16);
}

.panel-main {
  flex: 1;
  min-width: 0;
  border-radius: 22px;
  overflow: hidden;
  box-shadow: var(--mm-shadow);
  background: #fff;
}

.mobile-nav {
  display: none;
}

.mnav-btn {
  position: relative;
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  color: #94a3b8;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  padding: 7px 2px 5px;
  font-size: 10.5px;
  cursor: pointer;
  transition: color 0.16s ease;
}

.mnav-btn .el-icon {
  font-size: 21px;
}

.mnav-btn.active {
  color: var(--mm-primary);
}

.mnav-btn.active .el-icon {
  transform: translateY(-1px);
}

.mnav-badge {
  position: absolute;
  top: 2px;
  left: calc(50% + 5px);
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 8px;
  background: #ef4444;
  color: #fff;
  font-size: 9px;
  font-style: normal;
  font-weight: 700;
  display: grid;
  place-items: center;
}

@media (max-width: 900px) {
  .panel-list {
    width: 310px;
  }
}

@media (max-width: 768px) {
  .chat-app {
    flex-direction: column;
  }
  .rail {
    display: none;
  }
  .workspace {
    flex: 1;
    min-height: 0;
    padding: 0;
    gap: 0;
  }
  .me-card {
    display: none;
  }
  .mobile-nav {
    display: flex;
    flex-shrink: 0;
    align-items: stretch;
    background: rgba(255, 255, 255, 0.97);
    border-top: 1px solid var(--mm-line);
    padding: 4px 6px calc(4px + env(safe-area-inset-bottom, 0px));
    backdrop-filter: blur(16px);
    z-index: 20;
  }
  .panel-list {
    width: 100%;
    border-radius: 0;
    box-shadow: none;
  }
  .panel-main {
    display: none;
    border-radius: 0;
    box-shadow: none;
  }
  .workspace.has-active .panel-list {
    display: none;
  }
  .workspace.has-active .panel-main {
    display: block;
  }
}
</style>