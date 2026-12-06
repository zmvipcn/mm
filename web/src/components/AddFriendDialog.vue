<template>
  <el-dialog v-model="visible" title="添加好友" width="480px">
    <div class="search-box">
      <el-input
        v-model="keyword"
        size="large"
        placeholder="搜索用户名 / 昵称 / 用户 ID"
        :prefix-icon="Search"
        @keyup.enter="search"
      />
      <el-button type="primary" size="large" :loading="loading" @click="search">搜索</el-button>
    </div>

    <div class="result-list">
      <div v-if="!results.length && searched" class="empty">没有找到相关用户</div>
      <div v-for="u in results" :key="u.uid" class="result-row">
        <AppAvatar :src="u.avatar" :name="u.nickname" :uid="u.uid" :size="44" :radius="14" :online="u.online" />
        <div class="result-info">
          <b>{{ u.nickname }}</b>
          <span>ID {{ u.uid }} · @{{ u.username }}</span>
          <small>{{ u.bio || '暂无签名' }}</small>
        </div>
        <el-button
          v-if="!sent.has(u.uid)"
          size="small"
          type="primary"
          plain
          @click="send(u.uid)"
        >
          加好友
        </el-button>
        <el-tag v-else size="small" type="success">已发送</el-tag>
      </div>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { userApi } from '../api'
import type { ContactUser } from '../api/types'
import { useChatStore } from '../stores/chat'
import AppAvatar from './AppAvatar.vue'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void }>()

const chat = useChatStore()
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})
const keyword = ref('')
const loading = ref(false)
const searched = ref(false)
const results = ref<ContactUser[]>([])
const sent = ref(new Set<number>())

async function search() {
  const q = keyword.value.trim()
  if (!q) {
    ElMessage.warning('请输入搜索关键词')
    return
  }
  loading.value = true
  try {
    results.value = await userApi.search(q)
    searched.value = true
  } finally {
    loading.value = false
  }
}

async function send(uid: number) {
  const res = await chat.sendFriendRequest(uid, '你好，我想加你为好友')
  sent.value.add(uid)
  if (res.status === 'accepted') {
    ElMessage.success('对方也向你发送了申请，已自动成为好友')
    await chat.loadFriends()
  } else {
    ElMessage.success('好友申请已发送')
  }
}
</script>

<style scoped>
.search-box {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
}

.result-list {
  max-height: 400px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.result-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px;
  border-radius: 14px;
  border: 1px solid #f1f5f9;
}

.result-row:hover {
  background: #f8faff;
  border-color: #e0e7ff;
}

.result-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.result-info b {
  font-size: 14px;
}

.result-info span {
  font-size: 11px;
  color: #94a3b8;
}

.result-info small {
  font-size: 11px;
  color: #a8b3c7;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.empty {
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
  padding: 30px 0;
}
</style>