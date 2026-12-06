import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { conversationApi, friendApi, userApi } from '../api'
import type { ContactUser, Conversation, FriendRequest, Message } from '../api/types'
import { useAuthStore } from './auth'

export const useChatStore = defineStore('chat', () => {
  const auth = useAuthStore()

  const conversations = ref<Conversation[]>([])
  const friends = ref<ContactUser[]>([])
  const incomingRequests = ref<FriendRequest[]>([])
  const activeId = ref<number | null>(null)
  const activeConversation = ref<Conversation | null>(null)
  const messages = ref<Message[]>([])
  const presence = ref<Record<number, boolean>>({})
  const typing = ref<Record<number, number>>({})
  const wsConnected = ref(false)
  const loadingMessages = ref(false)
  const hasMore = ref(true)
  const initialized = ref(false)

  let socket: WebSocket | null = null
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null
  let heartbeatTimer: ReturnType<typeof setInterval> | null = null
  let presenceTimer: ReturnType<typeof setInterval> | null = null
  const typingTimers: Record<number, ReturnType<typeof setTimeout>> = {}
  let lastTypingAt = 0

  const totalUnread = computed(() =>
    conversations.value.reduce((sum, c) => sum + (c.unread_count || 0), 0)
  )

  function sortConversations() {
    conversations.value.sort((a, b) => {
      const ta = new Date(a.updated_at).getTime()
      const tb = new Date(b.updated_at).getTime()
      return tb - ta
    })
  }

  function upsertConversation(conv: Conversation) {
    const idx = conversations.value.findIndex((c) => c.id === conv.id)
    if (idx >= 0) conversations.value[idx] = { ...conversations.value[idx], ...conv }
    else conversations.value.unshift(conv)
    sortConversations()
  }

  async function loadConversations() {
    conversations.value = await conversationApi.list()
    sortConversations()
  }

  async function loadFriends() {
    friends.value = await friendApi.list()
  }

  async function loadRequests() {
    const res = await friendApi.requests()
    incomingRequests.value = res.incoming
  }

  async function init() {
    if (!auth.token) return
    await Promise.all([loadConversations(), loadFriends(), loadRequests()])
    initPresence()
    connectWS()
    initialized.value = true
  }

  function connectWS() {
    if (!auth.token || socket) return
    const proto = location.protocol === 'https:' ? 'wss' : 'ws'
    socket = new WebSocket(`${proto}://${location.host}/api/ws?token=${encodeURIComponent(auth.token)}`)
    socket.onopen = () => {
      wsConnected.value = true
      if (heartbeatTimer) clearInterval(heartbeatTimer)
      heartbeatTimer = setInterval(() => {
        if (socket?.readyState === WebSocket.OPEN) {
          socket.send(JSON.stringify({ type: 'ping' }))
        }
      }, 30000)
    }
    socket.onmessage = (event) => {
      try {
        handleEvent(JSON.parse(event.data))
      } catch {
        // ignore malformed event
      }
    }
    socket.onclose = () => {
      wsConnected.value = false
      socket = null
      if (heartbeatTimer) clearInterval(heartbeatTimer)
      if (auth.token) {
        if (reconnectTimer) clearTimeout(reconnectTimer)
        reconnectTimer = setTimeout(connectWS, 3000)
      }
    }
    socket.onerror = () => socket?.close()
  }

  function handleEvent(event: { type: string; data?: any }) {
    const me = auth.user?.uid
    switch (event.type) {
      case 'ready':
        wsConnected.value = true
        break
      case 'message': {
        const msg = event.data as Message
        if (!msg) break
        if (activeId.value === msg.conversation_id) {
          insertMessage(msg)
          if (msg.sender_uid !== me) markRead(msg.conversation_id, msg.id)
        }
        const conv = conversations.value.find((c) => c.id === msg.conversation_id)
        if (conv) {
          conv.last_message = msg
          conv.updated_at = msg.created_at
          if (msg.sender_uid !== me && activeId.value !== msg.conversation_id) {
            conv.unread_count = (conv.unread_count || 0) + 1
          }
          if (activeId.value === msg.conversation_id) conv.unread_count = 0
          sortConversations()
        } else {
          loadConversations()
        }
        break
      }
      case 'conversation':
        loadConversations()
        break
      case 'conversation_updated':
        loadConversations()
        if (activeId.value === event.data?.conversation_id) {
          conversationApi.get(activeId.value).then((conv) => {
            activeConversation.value = conv
          })
        }
        break
      case 'friend_request':
        loadRequests()
        break
      case 'friend_accepted':
        loadFriends()
        loadConversations()
        loadRequests()
        break
      case 'typing': {
        const convId = event.data?.conversation_id
        if (convId && event.data?.user_uid !== me) {
          typing.value[convId] = event.data.user_uid
          if (typingTimers[convId]) clearTimeout(typingTimers[convId])
          typingTimers[convId] = setTimeout(() => {
            delete typing.value[convId]
          }, 3500)
        }
        break
      }
      case 'read':
        break
    }
  }

  function insertMessage(msg: Message) {
    if (messages.value.some((m) => m.id === msg.id)) return
    messages.value.push(msg)
    messages.value.sort((a, b) => a.id - b.id)
  }

  async function openConversation(id: number) {
    activeId.value = id
    let conv = conversations.value.find((c) => c.id === id) || null
    if (!conv) {
      conv = await conversationApi.get(id)
      upsertConversation(conv)
    }
    activeConversation.value = conv
    messages.value = []
    hasMore.value = true
    loadingMessages.value = true
    try {
      const list = await conversationApi.messages(id, 0, 30)
      messages.value = list
      hasMore.value = list.length >= 30
      if (list.length) await markRead(id, list[list.length - 1].id)
    } finally {
      loadingMessages.value = false
    }
  }

  async function loadMore() {
    if (!activeId.value || !hasMore.value || loadingMessages.value) return
    const first = messages.value[0]
    if (!first) return
    loadingMessages.value = true
    try {
      const list = await conversationApi.messages(activeId.value, first.id, 30)
      hasMore.value = list.length >= 30
      messages.value = [...list, ...messages.value]
    } finally {
      loadingMessages.value = false
    }
  }

  async function markRead(convId: number, messageId: number) {
    const conv = conversations.value.find((c) => c.id === convId)
    if (conv) conv.unread_count = 0
    if (activeConversation.value?.id === convId) {
      activeConversation.value.last_read_message_id = messageId
    }
    try {
      await conversationApi.read(convId, messageId)
    } catch {
      // ignore
    }
  }

  async function sendMessage(type: string, content: string, extra?: Record<string, any>) {
    if (!activeId.value) return null
    const msg = await conversationApi.send(activeId.value, type, content, extra)
    insertMessage(msg)
    const conv = conversations.value.find((c) => c.id === msg.conversation_id)
    if (conv) {
      conv.last_message = msg
      conv.updated_at = msg.created_at
      sortConversations()
    }
    return msg
  }

  function sendTyping() {
    if (!activeId.value || socket?.readyState !== WebSocket.OPEN) return
    const now = Date.now()
    if (now - lastTypingAt < 1800) return
    lastTypingAt = now
    socket.send(JSON.stringify({ type: 'typing', conversation_id: activeId.value }))
  }

  async function createDirect(peerUid: number) {
    const conv = await conversationApi.direct(peerUid)
    upsertConversation(conv)
    await openConversation(conv.id)
    return conv
  }

  async function createGroup(name: string, memberUids: number[]) {
    const conv = await conversationApi.group(name, memberUids)
    upsertConversation(conv)
    await openConversation(conv.id)
    return conv
  }

  async function sendFriendRequest(uid: number, message: string) {
    const res = await friendApi.send(uid, message)
    await loadRequests()
    return res
  }

  async function acceptRequest(id: number) {
    await friendApi.accept(id)
    await Promise.all([loadFriends(), loadRequests(), loadConversations()])
  }

  async function rejectRequest(id: number) {
    await friendApi.reject(id)
    await loadRequests()
  }

  async function removeFriend(uid: number) {
    await friendApi.remove(uid)
    await loadFriends()
  }

  async function refreshPresence() {
    const uids = new Set<number>()
    friends.value.forEach((f) => uids.add(f.uid))
    activeConversation.value?.members?.forEach((m) => uids.add(m.uid))
    if (!uids.size) return
    const res = await userApi.presence(Array.from(uids))
    const next: Record<number, boolean> = {}
    Object.entries(res).forEach(([uid, online]) => {
      next[Number(uid)] = online
    })
    presence.value = next
  }

  function initPresence() {
    refreshPresence()
    if (!presenceTimer) {
      presenceTimer = setInterval(refreshPresence, 45000)
    }
  }

  function closeActive() {
    activeId.value = null
    activeConversation.value = null
    messages.value = []
  }

  function reset() {
    if (reconnectTimer) clearTimeout(reconnectTimer)
    if (heartbeatTimer) clearInterval(heartbeatTimer)
    if (presenceTimer) clearInterval(presenceTimer)
    Object.values(typingTimers).forEach((timer) => clearTimeout(timer))
    reconnectTimer = null
    heartbeatTimer = null
    presenceTimer = null
    socket?.close()
    socket = null
    wsConnected.value = false
    conversations.value = []
    friends.value = []
    incomingRequests.value = []
    activeId.value = null
    activeConversation.value = null
    messages.value = []
    presence.value = {}
    initialized.value = false
  }

  return {
    conversations,
    friends,
    incomingRequests,
    activeId,
    activeConversation,
    messages,
    presence,
    typing,
    wsConnected,
    loadingMessages,
    hasMore,
    initialized,
    totalUnread,
    init,
    loadConversations,
    loadFriends,
    loadRequests,
    openConversation,
    loadMore,
    sendMessage,
    sendTyping,
    createDirect,
    createGroup,
    sendFriendRequest,
    acceptRequest,
    rejectRequest,
    removeFriend,
    refreshPresence,
    closeActive,
    reset
  }
})