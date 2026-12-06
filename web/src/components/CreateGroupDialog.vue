<template>
  <el-dialog v-model="visible" title="创建群聊" width="480px">
    <label class="label">群名称</label>
    <el-input v-model="name" size="large" maxlength="64" show-word-limit placeholder="给群聊起个名字" />

    <label class="label">选择成员</label>
    <el-input v-model="keyword" size="small" placeholder="筛选好友" :prefix-icon="Search" clearable />
    <div class="friend-picker">
      <el-checkbox-group v-model="selected">
        <div v-for="f in filteredFriends" :key="f.uid" class="friend-row">
          <el-checkbox :value="f.uid">
            <div class="friend-inner">
              <AppAvatar :src="f.avatar" :name="f.nickname" :uid="f.uid" :size="36" :radius="11" :online="f.online" />
              <div>
                <b>{{ f.nickname }}</b>
                <small>ID {{ f.uid }}</small>
              </div>
            </div>
          </el-checkbox>
        </div>
      </el-checkbox-group>
      <div v-if="!filteredFriends.length" class="empty">还没有好友，先去添加好友吧</div>
    </div>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="creating" @click="create">
        创建群聊（{{ selected.length + 1 }} 人）
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { useChatStore } from '../stores/chat'
import AppAvatar from './AppAvatar.vue'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void }>()

const chat = useChatStore()
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})
const name = ref('')
const keyword = ref('')
const selected = ref<number[]>([])
const creating = ref(false)

const filteredFriends = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return chat.friends
  return chat.friends.filter(
    (f) => f.nickname.toLowerCase().includes(k) || f.username.toLowerCase().includes(k)
  )
})

async function create() {
  if (!name.value.trim()) {
    ElMessage.warning('请输入群名称')
    return
  }
  if (!selected.value.length) {
    ElMessage.warning('请至少选择一位好友')
    return
  }
  creating.value = true
  try {
    await chat.createGroup(name.value.trim(), selected.value)
    ElMessage.success('群聊已创建')
    name.value = ''
    selected.value = []
    keyword.value = ''
    visible.value = false
  } finally {
    creating.value = false
  }
}
</script>

<style scoped>
.label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  margin: 14px 0 8px;
}

.label:first-child {
  margin-top: 4px;
}

.friend-picker {
  margin-top: 10px;
  max-height: 300px;
  overflow-y: auto;
  border: 1px solid #f1f5f9;
  border-radius: 12px;
  padding: 6px;
}

.friend-row {
  padding: 6px 8px;
  border-radius: 10px;
}

.friend-row:hover {
  background: #f8faff;
}

.friend-inner {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  margin-left: 4px;
  vertical-align: middle;
}

.friend-inner div {
  display: flex;
  flex-direction: column;
}

.friend-inner b {
  font-size: 13px;
}

.friend-inner small {
  font-size: 11px;
  color: #94a3b8;
}

.empty {
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
  padding: 26px 0;
}
</style>