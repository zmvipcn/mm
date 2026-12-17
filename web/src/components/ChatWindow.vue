<template>
  <div class="chat-window" v-if="conversation">
    <header class="chat-head">
      <div class="head-left">
        <button class="icon-btn mobile-back" @click="chat.closeActive()">
          <el-icon><ArrowLeft /></el-icon>
        </button>
        <AppAvatar
          :src="conversation.avatar"
          :text="conversation.subscription?.avatar_text"
          :name="conversation.name"
          :uid="conversation.type === 'direct' ? conversation.peer?.uid : conversation.id"
          :size="44"
          :radius="14"
          :online="conversation.type === 'direct' ? peerOnline : undefined"
        />
        <div class="head-info">
          <div class="head-name">
            {{ conversation.name || '未命名会话' }}
            <span v-if="conversation.type === 'group'" class="member-pill">
              {{ conversation.member_count }} 人
            </span>
          </div>
          <div class="head-sub">
            <template v-if="typingName">
              <span class="typing-text">{{ typingName }} 正在输入…</span>
            </template>
            <template v-else-if="conversation.type === 'direct'">
              <span :class="['status-dot', peerOnline ? 'on' : '']" />
              {{ peerOnline ? '在线' : '离线' }}
            </template>
            <template v-else>
              <span class="status-dot on" />
              {{ conversation.member_count }} 位成员 · {{ wsConnected ? '实时连接' : '连接中' }}
            </template>
          </div>
        </div>
      </div>
      <div class="head-actions">
        <el-tooltip content="刷新会话" placement="bottom">
          <button class="icon-btn" @click="refresh"><el-icon><Refresh /></el-icon></button>
        </el-tooltip>
        <el-tooltip content="会话信息" placement="bottom">
          <button class="icon-btn" @click="showInfo = true"><el-icon><MoreFilled /></el-icon></button>
        </el-tooltip>
      </div>
    </header>

    <div ref="scrollRef" class="message-area" @scroll="onScroll">
      <div v-if="hasMore" class="load-more">
        <el-button text :loading="loadingMessages" @click="loadMore">加载更多消息</el-button>
      </div>
      <div v-else class="history-start">已经到最早的对话了</div>

      <div v-for="item in renderItems" :key="item.key">
        <div v-if="item.kind === 'day'" class="day-divider"><span>{{ item.label }}</span></div>
        <div
          v-else
          :class="['message-row', item.msg.sender_uid === me?.uid ? 'mine' : '']"
        >
          <AppAvatar
            v-if="item.msg.sender_uid !== me?.uid"
            :src="messageAvatar(item.msg)"
            :text="messageAvatarText(item.msg)"
            :name="messageSenderName(item.msg)"
            :uid="messageSenderUid(item.msg)"
            :size="36"
            :radius="12"
            class="msg-avatar"
          />
          <div class="message-main">
            <div
              v-if="conversation.type === 'group' && item.msg.sender_uid !== me?.uid"
              class="sender-name"
            >
              {{ item.msg.sender_name || '用户 ' + item.msg.sender_uid }}
            </div>
            <div
              :class="[
                'bubble',
                item.msg.sender_uid === me?.uid ? 'bubble-mine' : 'bubble-other',
                item.msg.type === 'sticker' ? 'bubble-sticker' : ''
              ]"
            >
              <template v-if="item.msg.type === 'image'">
                <el-image
                  class="msg-image"
                  :src="item.msg.content"
                  :preview-src-list="[item.msg.content]"
                  fit="cover"
                  preview-teleported
                />
              </template>
              <template v-else-if="item.msg.type === 'video'">
                <video
                  class="msg-video"
                  :src="item.msg.content"
                  controls
                  playsinline
                  preload="metadata"
                />
              </template>
              <template v-else-if="item.msg.type === 'sticker'">
                <span class="msg-sticker">{{ item.msg.content }}</span>
              </template>
              <template v-else-if="item.msg.type === 'file'">
                <a class="file-card" :href="item.msg.content" target="_blank">
                  <span class="file-icon"><el-icon><Document /></el-icon></span>
                  <span class="file-meta">
                    <b>{{ item.msg.extra?.name || '文件' }}</b>
                    <small>{{ fileSize(item.msg.extra?.size) }}</small>
                  </span>
                  <el-icon class="file-dl"><Download /></el-icon>
                </a>
              </template>
              <template v-else>
                <span class="bubble-text">{{ item.msg.content }}</span>
              </template>
            </div>
            <div class="msg-time">
              {{ formatMessageTime(item.msg.created_at) }}
              <span v-if="item.msg.sender_uid === me?.uid" class="sent-check">✓</span>
            </div>
          </div>
        </div>
      </div>

      <div v-if="typingName" class="typing-bubble">
        <span /><span /><span />
        {{ typingName }} 正在输入
      </div>
    </div>

    <footer class="composer">
      <div class="composer-tools">
        <el-tooltip content="相册（图片/视频）" placement="top">
          <button class="tool-btn" :disabled="uploading" @click="pickMedia"><el-icon><Picture /></el-icon></button>
        </el-tooltip>
        <el-tooltip content="拍照" placement="top">
          <button class="tool-btn" :disabled="uploading" @click="pickCamera"><el-icon><Camera /></el-icon></button>
        </el-tooltip>
        <el-tooltip content="发送文件" placement="top">
          <button class="tool-btn" :disabled="uploading" @click="pickFile"><el-icon><FolderOpened /></el-icon></button>
        </el-tooltip>
        <el-popover placement="top-start" :width="320" trigger="click">
          <template #reference>
            <button class="tool-btn"><el-icon><Sunny /></el-icon></button>
          </template>
          <div class="sticker-panel">
            <div class="sticker-tabs">
              <button
                v-for="tab in stickerTabs"
                :key="tab.key"
                :class="['sticker-tab', activeStickerTab === tab.key ? 'active' : '']"
                @click="activeStickerTab = tab.key"
              >
                {{ tab.name }}
              </button>
            </div>
            <div v-if="activeStickerTab === 'emoji'" class="emoji-grid">
              <button v-for="e in emojis" :key="e" @click="appendEmoji(e)">{{ e }}</button>
            </div>
            <div v-else class="sticker-grid">
              <button
                v-for="s in currentStickers"
                :key="s"
                class="sticker-item"
                @click="sendSticker(s)"
              >
                {{ s }}
              </button>
            </div>
          </div>
        </el-popover>
        <span v-if="uploading" class="tool-hint upload-hint">正在上传…</span>
        <span v-else class="tool-hint">Enter 发送 · Shift+Enter 换行</span>
      </div>
      <div class="composer-box">
        <el-input
          v-model="draft"
          type="textarea"
          :autosize="{ minRows: 1, maxRows: 4 }"
          resize="none"
          placeholder="输入消息…"
          @keydown="onKeydown"
          @input="onInput"
        />
        <el-button class="send-btn" type="primary" :disabled="!draft.trim()" @click="sendText">
          <el-icon><Promotion /></el-icon>
          发送
        </el-button>
      </div>
      <input
        ref="mediaInput"
        type="file"
        accept="image/*,video/*"
        multiple
        hidden
        @change="onMediaPicked"
      />
      <input
        ref="cameraInput"
        type="file"
        accept="image/*"
        capture="environment"
        hidden
        @change="onCameraPicked"
      />
      <input ref="fileInput" type="file" hidden @change="onFilePicked" />
    </footer>

    <el-drawer v-model="showInfo" title="会话信息" size="380px">
      <div v-if="conversation.type === 'group'" class="info-panel">
        <div class="info-group-head">
          <AppAvatar :name="conversation.name" :uid="conversation.id" :size="64" :radius="18" />
          <div>
            <h3>{{ conversation.name }}</h3>
            <p>{{ conversation.member_count }} 位成员 · 群主 {{ ownerName }}</p>
          </div>
        </div>
        <el-divider />
        <div class="info-section-title">群成员</div>
        <div class="member-list">
          <div v-for="m in conversation.members" :key="m.uid" class="member-row">
            <AppAvatar :src="m.avatar" :name="m.nickname" :uid="m.uid" :size="38" :radius="12" :online="m.online" />
            <div class="member-meta">
              <b>{{ m.nickname }}</b>
              <small>ID {{ m.uid }} · {{ m.username }}</small>
            </div>
            <el-tag v-if="m.uid === conversation.owner_uid" size="small" type="warning">群主</el-tag>
          </div>
        </div>
        <div v-if="invitableFriends.length" class="info-section-title">邀请好友</div>
        <div v-if="invitableFriends.length" class="invite-list">
          <el-checkbox-group v-model="inviteSelected">
            <el-checkbox v-for="f in invitableFriends" :key="f.uid" :value="f.uid">
              {{ f.nickname }}
            </el-checkbox>
          </el-checkbox-group>
          <el-button size="small" type="primary" :loading="inviting" @click="invite">
            邀请所选
          </el-button>
        </div>
        <el-divider />
        <el-button type="danger" plain class="leave-btn" @click="leaveGroup">
          退出群聊
        </el-button>
      </div>
      <div v-else class="info-panel">
        <div class="info-group-head">
          <AppAvatar
            :src="conversation.peer?.avatar"
            :name="conversation.peer?.nickname"
            :uid="conversation.peer?.uid"
            :size="64"
            :radius="18"
            :online="peerOnline"
          />
          <div>
            <h3>{{ conversation.peer?.nickname }}</h3>
            <p>ID {{ conversation.peer?.uid }} · {{ conversation.peer?.username }}</p>
          </div>
        </div>
        <el-divider />
        <p class="peer-bio">{{ conversation.peer?.bio || '这个人很神秘，还没有填写个性签名。' }}</p>
      </div>
    </el-drawer>
  </div>

  <div v-else class="chat-empty">
    <div class="empty-art">
      <div class="empty-ring ring-a" />
      <div class="empty-ring ring-b" />
      <el-icon><ChatDotRound /></el-icon>
    </div>
    <h3>选择一个会话开始聊天</h3>
    <p>或者从左侧联系人中发起新的对话</p>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowLeft,
  Camera,
  ChatDotRound,
  Document,
  Download,
  FolderOpened,
  MoreFilled,
  Picture,
  Promotion,
  Refresh,
  Sunny
} from '@element-plus/icons-vue'
import { storeToRefs } from 'pinia'
import dayjs from 'dayjs'
import { useAuthStore } from '../stores/auth'
import { useChatStore } from '../stores/chat'
import { conversationApi, uploadApi } from '../api'
import type { Message } from '../api/types'
import { dayLabel, formatMessageTime } from '../utils/format'
import AppAvatar from './AppAvatar.vue'

const auth = useAuthStore()
const chat = useChatStore()
const { activeConversation: conversation, messages, typing, hasMore, loadingMessages, wsConnected } =
  storeToRefs(chat)
const me = computed(() => auth.user)

const scrollRef = ref<HTMLElement>()
const mediaInput = ref<HTMLInputElement>()
const cameraInput = ref<HTMLInputElement>()
const fileInput = ref<HTMLInputElement>()
const draft = ref('')
const showInfo = ref(false)
const inviteSelected = ref<number[]>([])
const inviting = ref(false)
const uploading = ref(false)

const emojis = ['😀', '😄', '😁', '😆', '😅', '😂', '🙂', '😉', '😊', '😍', '🥰', '😘', '😜', '🤔', '🤗', '😎', '😢', '😭', '😡', '🥳', '👍', '👏', '🙏', '💪', '🎉', '❤️', '🔥', '🌟', '💯', '☕']

const stickerTabs = [
  { key: 'emoji', name: '表情' },
  { key: 'cute', name: '可爱' },
  { key: 'fun', name: '搞怪' },
  { key: 'cheer', name: '庆祝' }
]
const stickerPacks: Record<string, string[]> = {
  cute: ['🐰', '🐱', '🐶', '🐼', '🦊', '🐻', '🐨', '🐯', '🦁', '🐸', '🐧', '🐳', '🌸', '🌈', '🍓', '🧸'],
  fun: ['🤪', '😜', '🤡', '👻', '💩', '🙈', '🙉', '🙊', '🤣', '😹', '🫠', '🤯', '🥴', '😵‍💫', '🫣', '🤭'],
  cheer: ['🎉', '🎊', '🥳', '🎂', '🍾', '🏆', '💯', '🔥', '✨', '🌟', '💖', '🎁', '👏', '🙌', '💪', '🚀']
}
const activeStickerTab = ref('emoji')
const currentStickers = computed(() => stickerPacks[activeStickerTab.value] || [])

const peerOnline = computed(() => {
  const peer = conversation.value?.peer
  if (!peer) return false
  return chat.presence[peer.uid] ?? peer.online
})

function messageAvatar(msg: Message) {
  const sub = conversation.value?.subscription
  return sub ? sub.avatar : msg.sender_avatar
}

function messageAvatarText(msg: Message) {
  const sub = conversation.value?.subscription
  return sub ? sub.avatar_text : undefined
}

function messageSenderName(msg: Message) {
  return conversation.value?.subscription?.name || msg.sender_name
}

function messageSenderUid(msg: Message) {
  const sub = conversation.value?.subscription
  return sub ? 200000 + sub.id : msg.sender_uid
}

const typingName = computed(() => {
  const uid = conversation.value ? typing.value[conversation.value.id] : undefined
  if (!uid) return ''
  const member = conversation.value?.members?.find((m) => m.uid === uid)
  return member?.nickname || `用户 ${uid}`
})

const ownerName = computed(() => {
  const owner = conversation.value?.members?.find((m) => m.uid === conversation.value?.owner_uid)
  return owner?.nickname || '未知'
})

const invitableFriends = computed(() => {
  const memberIds = new Set((conversation.value?.members || []).map((m) => m.uid))
  return chat.friends.filter((f) => !memberIds.has(f.uid))
})

const renderItems = computed(() => {
  const items: any[] = []
  let lastDay = ''
  for (const msg of messages.value) {
    const day = dayjs(msg.created_at).format('YYYY-MM-DD')
    if (day !== lastDay) {
      items.push({ kind: 'day', key: `day-${day}`, label: dayLabel(msg.created_at) })
      lastDay = day
    }
    items.push({ kind: 'msg', key: msg.id, msg })
  }
  return items
})

function scrollToBottom() {
  nextTick(() => {
    const el = scrollRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

watch(
  () => conversation.value?.id,
  () => {
    scrollToBottom()
  }
)

watch(
  () => messages.value.length,
  (next, prev) => {
    const el = scrollRef.value
    if (!el) return
    const nearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 160
    if (next > prev && (nearBottom || prev === 0)) scrollToBottom()
  }
)

function onScroll() {
  const el = scrollRef.value
  if (el && el.scrollTop < 40) chat.loadMore()
}

function loadMore() {
  chat.loadMore()
}

function refresh() {
  if (conversation.value) {
    chat.openConversation(conversation.value.id)
  }
}

function onInput() {
  chat.sendTyping()
}

function onKeydown(e: KeyboardEvent) {
  if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) {
    e.preventDefault()
    sendText()
  }
}

async function sendText() {
  const text = draft.value.trim()
  if (!text) return
  draft.value = ''
  await chat.sendMessage('text', text)
  scrollToBottom()
}

function appendEmoji(e: string) {
  draft.value += e
}

function pickMedia() {
  mediaInput.value?.click()
}

function pickCamera() {
  cameraInput.value?.click()
}

function pickFile() {
  fileInput.value?.click()
}

async function sendSticker(sticker: string) {
  if (!sticker) return
  await chat.sendMessage('sticker', sticker)
  scrollToBottom()
}

async function uploadAndSend(file: File, type: 'image' | 'video' | 'file') {
  const res = await uploadApi.upload(file)
  await chat.sendMessage(type, res.url, { name: res.name, size: res.size, mime: file.type })
}

async function uploadBatch(files: File[], forcedType?: 'file') {
  if (!files.length || uploading.value) return
  uploading.value = true
  let failed = 0
  try {
    for (const file of files) {
      const type = forcedType || (file.type.startsWith('video/') ? 'video' : 'image')
      try {
        await uploadAndSend(file, type)
      } catch {
        failed += 1
      }
    }
    if (failed) ElMessage.error(`${failed} 个文件发送失败`)
    scrollToBottom()
  } finally {
    uploading.value = false
  }
}

async function onMediaPicked(e: Event) {
  const input = e.target as HTMLInputElement
  await uploadBatch(Array.from(input.files || []))
  input.value = ''
}

async function onCameraPicked(e: Event) {
  const input = e.target as HTMLInputElement
  await uploadBatch(Array.from(input.files || []))
  input.value = ''
}

async function onFilePicked(e: Event) {
  const input = e.target as HTMLInputElement
  await uploadBatch(Array.from(input.files || []), 'file')
  input.value = ''
}

function fileSize(size?: number) {
  if (!size) return ''
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(1)} MB`
}

async function invite() {
  if (!conversation.value || !inviteSelected.value.length) return
  inviting.value = true
  try {
    await conversationApi.addMembers(conversation.value.id, inviteSelected.value)
    ElMessage.success('邀请成功')
    inviteSelected.value = []
    await chat.openConversation(conversation.value.id)
  } finally {
    inviting.value = false
  }
}

async function leaveGroup() {
  if (!conversation.value) return
  await ElMessageBox.confirm('退出后将从会话列表移除，确认退出？', '退出群聊', {
    type: 'warning',
    confirmButtonText: '退出',
    cancelButtonText: '取消'
  })
  await conversationApi.leave(conversation.value.id)
  showInfo.value = false
  chat.closeActive()
  await chat.loadConversations()
  ElMessage.success('已退出群聊')
}
</script>

<style scoped>
.chat-window {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #fff;
}

.chat-head {
  height: 74px;
  padding: 0 26px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--mm-line);
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(10px);
  flex-shrink: 0;
}

.mobile-back {
  display: none;
}

.head-left {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.head-info {
  min-width: 0;
}

.head-name {
  font-size: 16px;
  font-weight: 700;
  display: flex;
  align-items: center;
  gap: 8px;
}

.member-pill {
  font-size: 11px;
  font-weight: 600;
  color: var(--mm-primary);
  background: var(--mm-primary-soft);
  padding: 2px 8px;
  border-radius: 20px;
}

.head-sub {
  margin-top: 4px;
  font-size: 12px;
  color: var(--mm-muted);
  display: flex;
  align-items: center;
  gap: 6px;
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #cbd5e1;
}

.status-dot.on {
  background: #22c55e;
}

.typing-text {
  color: var(--mm-primary);
}

.head-actions {
  display: flex;
  gap: 8px;
}

.icon-btn {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  border: 1px solid var(--mm-line);
  background: #fff;
  color: #64748b;
  cursor: pointer;
  display: grid;
  place-items: center;
  font-size: 17px;
  transition: all 0.18s ease;
}

.icon-btn:hover {
  color: var(--mm-primary);
  border-color: #c7d2fe;
  background: #f5f7ff;
}

.message-area {
  flex: 1;
  overflow-y: auto;
  padding: 22px 30px 10px;
  background:
    radial-gradient(circle at 20% 0%, #f6f7ff 0%, transparent 40%),
    linear-gradient(180deg, #fbfcff 0%, #f7f9fd 100%);
}

.load-more {
  text-align: center;
  padding: 4px 0 12px;
}

.history-start {
  text-align: center;
  padding: 10px 0 16px;
  font-size: 12px;
  color: #a8b3c7;
}

.day-divider {
  text-align: center;
  margin: 16px 0;
}

.day-divider span {
  font-size: 11px;
  color: #94a3b8;
  background: rgba(255, 255, 255, 0.8);
  padding: 4px 12px;
  border-radius: 20px;
  border: 1px solid #eef2f7;
}

.message-row {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
  align-items: flex-start;
}

.message-row.mine {
  flex-direction: row-reverse;
}

.msg-avatar {
  margin-top: 2px;
}

.message-main {
  max-width: min(68%, 620px);
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}

.message-row.mine .message-main {
  align-items: flex-end;
}

.sender-name {
  font-size: 11px;
  color: #94a3b8;
  margin: 0 2px 4px;
}

.bubble {
  padding: 11px 15px;
  border-radius: 16px;
  font-size: 14px;
  line-height: 1.55;
  word-break: break-word;
  white-space: pre-wrap;
  position: relative;
}

.bubble-other {
  background: #fff;
  border: 1px solid #edf1f7;
  color: #1e293b;
  border-top-left-radius: 5px;
  box-shadow: 0 4px 14px rgba(15, 23, 42, 0.04);
}

.bubble-mine {
  background: linear-gradient(135deg, #6366f1, #7c3aed);
  color: #fff;
  border-top-right-radius: 5px;
  box-shadow: 0 8px 22px rgba(99, 102, 241, 0.28);
}

.bubble-text {
  white-space: pre-wrap;
}

.msg-time {
  font-size: 10px;
  color: #b0bacd;
  margin: 4px 2px 0;
  display: flex;
  gap: 4px;
  align-items: center;
}

.sent-check {
  color: #a5b4fc;
}

.msg-image {
  max-width: 260px;
  max-height: 260px;
  border-radius: 10px;
  display: block;
}

.msg-video {
  max-width: 280px;
  max-height: 300px;
  border-radius: 10px;
  display: block;
  background: #000;
}

.bubble-sticker {
  background: transparent;
  border: none;
  box-shadow: none;
  padding: 0;
}

.msg-sticker {
  display: inline-block;
  font-size: 64px;
  line-height: 1.1;
  filter: drop-shadow(0 6px 14px rgba(15, 23, 42, 0.16));
}

.file-card {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 200px;
  color: inherit;
}

.file-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: rgba(99, 102, 241, 0.12);
  color: #6366f1;
  display: grid;
  place-items: center;
  font-size: 18px;
}

.bubble-mine .file-icon {
  background: rgba(255, 255, 255, 0.2);
  color: #fff;
}

.file-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.file-meta b {
  font-size: 13px;
  max-width: 170px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-meta small {
  font-size: 11px;
  opacity: 0.7;
}

.file-dl {
  margin-left: auto;
  opacity: 0.8;
}

.typing-bubble {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 8px 14px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #edf1f7;
  font-size: 12px;
  color: #94a3b8;
  margin-left: 46px;
}

.typing-bubble span {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #a5b4fc;
  animation: blink 1.2s infinite;
}

.typing-bubble span:nth-child(2) {
  animation-delay: 0.2s;
}

.typing-bubble span:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes blink {
  0%,
  60%,
  100% {
    opacity: 0.3;
  }
  30% {
    opacity: 1;
  }
}

.composer {
  border-top: 1px solid var(--mm-line);
  padding: 12px 22px 18px;
  background: #fff;
  flex-shrink: 0;
}

.composer-tools {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 8px;
}

.tool-btn {
  width: 32px;
  height: 32px;
  border: none;
  background: transparent;
  border-radius: 9px;
  color: #64748b;
  cursor: pointer;
  display: grid;
  place-items: center;
  font-size: 17px;
  transition: all 0.16s ease;
}

.tool-btn:hover {
  background: #f1f5ff;
  color: var(--mm-primary);
}

.tool-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.upload-hint {
  color: var(--mm-primary);
}

.tool-hint {
  margin-left: auto;
  font-size: 11px;
  color: #b0bacd;
}

.composer-box {
  display: flex;
  gap: 12px;
  align-items: flex-end;
  background: #f7f9fd;
  border: 1px solid #e8eef8;
  border-radius: 16px;
  padding: 8px 8px 8px 14px;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.composer-box:focus-within {
  border-color: #c7d2fe;
  box-shadow: 0 0 0 4px rgba(99, 102, 241, 0.08);
}

.composer-box :deep(.el-textarea__inner) {
  background: transparent;
  box-shadow: none;
  padding: 6px 0;
  font-size: 14px;
}

.send-btn {
  height: 40px;
  padding: 0 20px;
  border: none;
  border-radius: 12px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  box-shadow: 0 8px 18px rgba(99, 102, 241, 0.3);
  flex-shrink: 0;
}

.emoji-grid {
  display: grid;
  grid-template-columns: repeat(8, 1fr);
  gap: 4px;
}

.emoji-grid button {
  border: none;
  background: transparent;
  font-size: 20px;
  padding: 4px;
  border-radius: 8px;
  cursor: pointer;
}

.emoji-grid button:hover {
  background: #f1f5ff;
}

.sticker-panel {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.sticker-tabs {
  display: flex;
  gap: 6px;
}

.sticker-tab {
  border: none;
  background: #f3f5fb;
  color: #64748b;
  font-size: 12px;
  padding: 5px 12px;
  border-radius: 20px;
  cursor: pointer;
}

.sticker-tab.active {
  background: var(--mm-primary-soft);
  color: var(--mm-primary);
  font-weight: 600;
}

.sticker-grid {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 4px;
}

.sticker-item {
  border: none;
  background: transparent;
  font-size: 30px;
  line-height: 1;
  padding: 8px 4px;
  border-radius: 12px;
  cursor: pointer;
  transition: transform 0.12s ease, background 0.12s ease;
}

.sticker-item:hover {
  background: #f1f5ff;
  transform: scale(1.12);
}

.chat-empty {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background:
    radial-gradient(circle at 50% 30%, #eef2ff 0%, transparent 45%),
    #fbfcff;
  color: #94a3b8;
}

.empty-art {
  position: relative;
  width: 150px;
  height: 150px;
  display: grid;
  place-items: center;
  margin-bottom: 20px;
}

.empty-art > .el-icon {
  font-size: 46px;
  color: #6366f1;
  z-index: 1;
}

.empty-ring {
  position: absolute;
  border-radius: 50%;
  border: 1px solid #dbe2ff;
}

.ring-a {
  inset: 10px;
  animation: spin 14s linear infinite;
  border-style: dashed;
}

.ring-b {
  inset: 32px;
  background: #fff;
  box-shadow: 0 18px 40px rgba(99, 102, 241, 0.12);
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.chat-empty h3 {
  margin: 0 0 8px;
  color: #334155;
}

.chat-empty p {
  margin: 0;
  font-size: 13px;
}

.info-panel {
  padding: 4px 2px;
}

.info-group-head {
  display: flex;
  gap: 14px;
  align-items: center;
}

.info-group-head h3 {
  margin: 0 0 4px;
  font-size: 18px;
}

.info-group-head p {
  margin: 0;
  font-size: 12px;
  color: var(--mm-muted);
}

.info-section-title {
  font-size: 13px;
  font-weight: 700;
  color: #475569;
  margin: 18px 0 10px;
}

.member-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 300px;
  overflow-y: auto;
}

.member-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px;
  border-radius: 12px;
}

.member-row:hover {
  background: #f8faff;
}

.member-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}

.member-meta b {
  font-size: 13px;
}

.member-meta small {
  font-size: 11px;
  color: #94a3b8;
}

.invite-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.leave-btn {
  width: 100%;
}

.peer-bio {
  font-size: 13px;
  color: var(--mm-muted);
  line-height: 1.7;
}

@media (max-width: 768px) {
  .mobile-back {
    display: grid;
  }
  .message-area {
    padding: 16px 14px 6px;
  }
  .message-main {
    max-width: 78%;
  }
  .chat-head {
    padding: 0 14px;
  }
  .composer {
    padding: 10px 12px 12px;
  }
  .tool-hint {
    display: none;
  }
  .msg-image {
    max-width: 200px;
  }
}
</style>