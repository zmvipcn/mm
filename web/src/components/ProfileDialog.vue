<template>
  <el-dialog v-model="visible" title="个人资料" width="min(460px, 92vw)">
    <div class="profile-head">
      <AppAvatar :src="form.avatar" :name="form.nickname" :uid="auth.user?.uid" :size="72" :radius="22" />
      <div class="profile-id">
        <b>{{ auth.user?.nickname }}</b>
        <span>ID {{ auth.user?.uid }} · @{{ auth.user?.username }}</span>
        <el-upload
          :show-file-list="false"
          :http-request="uploadAvatar"
          accept="image/*"
          class="avatar-upload"
        >
          <el-button size="small" text type="primary">更换头像</el-button>
        </el-upload>
      </div>
    </div>

    <el-tabs v-model="tab" class="profile-tabs">
      <el-tab-pane label="基本资料" name="profile">
        <label class="label">昵称</label>
        <el-input v-model="form.nickname" maxlength="32" show-word-limit />
        <label class="label">个性签名</label>
        <el-input v-model="form.bio" type="textarea" :rows="3" maxlength="120" show-word-limit />
        <el-button type="primary" class="save-btn" :loading="saving" @click="saveProfile">
          保存资料
        </el-button>
      </el-tab-pane>
      <el-tab-pane label="修改密码" name="password">
        <label class="label">原密码</label>
        <el-input v-model="pwd.old" type="password" show-password />
        <label class="label">新密码</label>
        <el-input v-model="pwd.next" type="password" show-password placeholder="至少 6 位" />
        <label class="label">确认新密码</label>
        <el-input v-model="pwd.confirm" type="password" show-password />
        <el-button type="primary" class="save-btn" :loading="changing" @click="changePassword">
          更新密码
        </el-button>
      </el-tab-pane>
    </el-tabs>

    <div class="profile-footer">
      <el-button text type="danger" @click="requestLogout">退出登录</el-button>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { authApi, uploadApi } from '../api'
import { useAuthStore } from '../stores/auth'
import AppAvatar from './AppAvatar.vue'

const props = defineProps<{
  modelValue: boolean
  initialTab?: 'profile' | 'password'
}>()
const emit = defineEmits<{
  (e: 'update:modelValue', v: boolean): void
  (e: 'logout'): void
}>()

const auth = useAuthStore()
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})

const tab = ref('profile')
const saving = ref(false)
const changing = ref(false)
const form = reactive({ nickname: '', bio: '', avatar: '' })
const pwd = reactive({ old: '', next: '', confirm: '' })

watch(
  () => props.modelValue,
  (open) => {
    if (open && auth.user) {
      tab.value = props.initialTab || 'profile'
      form.nickname = auth.user.nickname
      form.bio = auth.user.bio
      form.avatar = auth.user.avatar
    }
  }
)

async function uploadAvatar(options: any) {
  try {
    const res = await uploadApi.upload(options.file)
    form.avatar = res.url
    ElMessage.success('头像已上传，请保存资料')
  } catch {
    // handled by interceptor
  }
}

async function saveProfile() {
  if (!form.nickname.trim()) {
    ElMessage.warning('昵称不能为空')
    return
  }
  saving.value = true
  try {
    await auth.updateProfile({
      nickname: form.nickname.trim(),
      avatar: form.avatar,
      bio: form.bio.trim()
    })
    ElMessage.success('资料已更新')
    visible.value = false
  } finally {
    saving.value = false
  }
}

function requestLogout() {
  visible.value = false
  emit('logout')
}

async function changePassword() {
  if (!pwd.old || pwd.next.length < 6) {
    ElMessage.warning('请填写原密码，新密码至少 6 位')
    return
  }
  if (pwd.next !== pwd.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  changing.value = true
  try {
    await authApi.changePassword(pwd.old, pwd.next)
    ElMessage.success('密码已更新')
    pwd.old = ''
    pwd.next = ''
    pwd.confirm = ''
  } finally {
    changing.value = false
  }
}
</script>

<style scoped>
.profile-head {
  display: flex;
  gap: 16px;
  align-items: center;
  padding: 6px 0 14px;
}

.profile-id {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.profile-id b {
  font-size: 17px;
}

.profile-id span {
  font-size: 12px;
  color: var(--mm-muted);
}

.avatar-upload {
  margin-top: 2px;
}

.label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  margin: 16px 0 7px;
}

.label:first-child {
  margin-top: 4px;
}

.save-btn {
  width: 100%;
  margin-top: 20px;
  height: 42px;
  border: none;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
}

.profile-tabs :deep(.el-tabs__item) {
  font-weight: 600;
}

.profile-footer {
  margin-top: 8px;
  padding-top: 12px;
  border-top: 1px solid var(--mm-line);
  text-align: center;
}

</style>