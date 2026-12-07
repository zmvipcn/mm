<template>
  <aside class="rail">
    <div class="rail-logo" @click="go('chats')">M</div>

    <nav class="rail-nav">
      <button :class="['rail-btn', { active: active === 'chats' }]" @click="go('chats')">
        <el-icon><ChatDotRound /></el-icon>
        <span>消息</span>
        <i v-if="chat.totalUnread" class="rail-badge">{{ chat.totalUnread }}</i>
      </button>
      <button :class="['rail-btn', { active: active === 'contacts' }]" @click="go('contacts')">
        <el-icon><User /></el-icon>
        <span>联系人</span>
        <i v-if="chat.incomingRequests.length" class="rail-badge">
          {{ chat.incomingRequests.length }}
        </i>
      </button>
    </nav>

    <div class="rail-bottom">
      <button :class="['rail-me', { active: active === 'me' }]" @click="go('me')">
        <AppAvatar
          :src="auth.user?.avatar"
          :name="auth.user?.nickname"
          :uid="auth.user?.uid"
          :size="40"
          :radius="13"
        />
        <span>我的</span>
      </button>
    </div>
  </aside>
</template>

<script setup lang="ts">
import { ChatDotRound, User } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { useChatStore } from '../stores/chat'
import AppAvatar from './AppAvatar.vue'

type RailTab = 'chats' | 'contacts' | 'me'

defineProps<{ active: RailTab }>()

const router = useRouter()
const auth = useAuthStore()
const chat = useChatStore()

function go(next: RailTab) {
  if (next === 'me') {
    router.push('/me')
    return
  }
  if (next === 'contacts') {
    if (chat.activeId) chat.closeActive()
    router.push({ path: '/', query: { tab: 'contacts' } })
    return
  }
  if (chat.activeId) chat.closeActive()
  router.push('/')
}
</script>

<style scoped>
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
  cursor: pointer;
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

.rail-me {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  padding: 6px 4px 4px;
  border: none;
  border-radius: 15px;
  background: transparent;
  color: #8b97b8;
  font-size: 11px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.rail-me:hover {
  color: #c7d2fe;
  background: rgba(255, 255, 255, 0.06);
}

.rail-me.active {
  color: #fff;
  background: linear-gradient(135deg, rgba(99, 102, 241, 0.9), rgba(139, 92, 246, 0.75));
  box-shadow: 0 10px 24px rgba(99, 102, 241, 0.35);
}

.rail-me :deep(.avatar) {
  box-shadow: 0 0 0 2px rgba(165, 180, 252, 0.28);
}

@media (max-width: 768px) {
  .rail {
    display: none;
  }
}
</style>
